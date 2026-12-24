package com.moaz.fareek

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Phase { IDLE, CODING, REVIEWING, DONE, FAILED, STOPPED }

data class RunState(
    val running: Boolean = false,
    val phase: Phase = Phase.IDLE,
    val round: Int = 0,
    val maxRounds: Int = 3,
    val status: String = "جاهز",
    val log: List<String> = emptyList(),
    val code: String = "",
    val review: String = "",
    val coderId: String = Targets.coderDefault,
    val reviewerId: String = Targets.reviewerDefault
)

/**
 * الحلقة: مبرمج → مراجع → (لو فيه أخطاء) تصليح → مراجعة تانية، لحد ما يعدّي أو نخلص الجولات.
 * كل خطوة بتتكتب في اللوج عشان تشوف بيعمل إيه.
 */
object Engine {

    private val _state = MutableStateFlow(RunState())
    val state: StateFlow<RunState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun log(line: String) {
        val stamp = clock.format(Date())
        _state.value = _state.value.copy(log = (_state.value.log + "[$stamp] $line").takeLast(400))
    }

    fun setStatus(s: String) {
        _state.value = _state.value.copy(status = s)
    }

    fun setCoder(id: String) { _state.value = _state.value.copy(coderId = id) }
    fun setReviewer(id: String) { _state.value = _state.value.copy(reviewerId = id) }
    fun setMaxRounds(n: Int) { _state.value = _state.value.copy(maxRounds = n.coerceIn(1, 10)) }

    fun stop() {
        job?.cancel()
        job = null
        _state.value = _state.value.copy(running = false, phase = Phase.STOPPED, status = "وقفت الشغل")
        log("وقفت")
    }

    fun start(ctx: Context, task: String, coderId: String, reviewerId: String, maxRounds: Int) {
        if (_state.value.running) return
        val st = _state.value.copy(
            running = true, phase = Phase.IDLE, round = 0, log = emptyList(),
            code = "", review = "", status = "ببدأ", coderId = coderId, reviewerId = reviewerId,
            maxRounds = maxRounds.coerceIn(1, 10)
        )
        _state.value = st

        val appCtx = ctx.applicationContext
        val coder = Targets.byId(coderId)
        val reviewer = Targets.byId(reviewerId)

        job = scope.launch {
            try {
                check(task.isNotBlank()) { "المهمة فاضية. اكتب المطلوب الأول." }
                check(FareekService.isRunning()) { "خدمة إمكانية الوصول مش شغالة. فعّلها من زرار فوق." }
                check(coder.wired) { "محوّل ${coder.displayName} لسه مش موصّل، اختار تطبيق تاني للمبرمج." }
                check(reviewer.wired) { "محوّل ${reviewer.displayName} لسه مش موصّل، اختار تطبيق تاني للمراجع." }
                check(coder.isInstalled(appCtx)) { "تطبيق ${coder.displayName} مش متسطّب." }
                check(reviewer.isInstalled(appCtx)) { "تطبيق ${reviewer.displayName} مش متسطّب." }

                log("المهمة: ${task.take(80)}${if (task.length > 80) "…" else ""}")
                log("المبرمج: ${coder.displayName} • المراجع: ${reviewer.displayName} • الجولات: ${st.maxRounds}")

                var prompt = coderPrompt(task)
                var code = ""
                var review = ""
                var round = 0

                while (round < st.maxRounds) {
                    round++
                    _state.value = _state.value.copy(round = round, phase = Phase.CODING, status = "جولة $round: بكتب")
                    log("— جولة $round: ببعت للمبرمج ${coder.displayName}")
                    coder.sendPrompt(appCtx, prompt, ::log)
                    code = coder.awaitReply(appCtx, ::log)
                    if (code.isBlank()) error("المبرمج رجّع رد فاضي.")
                    _state.value = _state.value.copy(code = code)
                    log("استلمت كود ${code.length} حرف")

                    _state.value = _state.value.copy(phase = Phase.REVIEWING, status = "جولة $round: بيراجع")
                    log("— ببعت الكود للمراجع ${reviewer.displayName}")
                    reviewer.sendPrompt(appCtx, reviewPrompt(task, code, round), ::log)
                    review = reviewer.awaitReply(appCtx, ::log)
                    _state.value = _state.value.copy(review = review)
                    log("رأي المراجع: ${review.take(120).replace("\n", " ")}…")

                    if (passed(review)) {
                        log("المراجع عدّى الكود ✅")
                        _state.value = _state.value.copy(running = false, phase = Phase.DONE, status = "خلصنا: الكود عدّى المراجعة")
                        return@launch
                    }
                    log("المراجع رفض الكود، هرجّع الملاحظات للمبرمج")
                    prompt = fixPrompt(task, code, review)
                }

                log("خلصت الجولات (${st.maxRounds}) والكود لسه مش عدّي. اقرا ملاحظات المراجع.")
                _state.value = _state.value.copy(running = false, phase = Phase.FAILED, status = "خلصت الجولات والمراجعة لسه فيها ملاحظات")
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                val msg = e.message ?: e.javaClass.simpleName
                log("وقفت: $msg")
                _state.value = _state.value.copy(running = false, phase = Phase.FAILED, status = msg.take(160))
            }
        }
    }

    private fun passed(review: String): Boolean {
        val t = review.lowercase()
        if (t.contains("verdict: pass") || t.contains("verdict:pass")) return true
        if (t.contains("verdict: fail") || t.contains("verdict:fail")) return false
        if (t.contains("الحكم: ناجح")) return true
        if (t.contains("الحكم: فاشل")) return false
        return false
    }

    private fun coderPrompt(task: String): String = buildString {
        append("انت المبرمج في فريق شغال مع مراجع.\n\nالمهمة:\n")
        append(task.trim())
        append("\n\nاكتب الكود كامل وجاهز للتشغيل، في بلوك كود واحد.")
        append(" متسألش أسئلة ولا تستنى توضيح: اختار الحل المعقول وكمّل.")
        append(" مفيش شرح طويل، الكود وبس مع سطرين توضيح لو لازم.")
    }

    private fun reviewPrompt(task: String, code: String, round: Int): String = buildString {
        append("انت المراجع في فريق. دي جولة $round.\n\nالمهمة الأصلية:\n")
        append(task.trim())
        append("\n\nالكود اللي كتبه المبرمج:\n```\n")
        append(code.take(12000))
        append("\n```\n\nراجعه بجدية: أخطاء منطق، أخطاء بتوقف التشغيل، حاجات ناقصة من المهمة.")
        append(" متخترعش مشاكل. لو الكود شغال ومكمّل المهمة، عدّيه.")
        append("\n\nفي آخر ردك اكتب سطر لوحده بالظبط واحد من الاتنين:\nVERDICT: PASS\nأو\nVERDICT: FAIL")
        append("\nولو FAIL، اكتب تحته المشاكل مرقّمة، كل واحدة مع الإصلاح المطلوب.")
    }

    private fun fixPrompt(task: String, code: String, review: String): String = buildString {
        append("المراجع رفض الكود. دي ملاحظاته:\n\n")
        append(review.take(6000))
        append("\n\nوده الكود اللي راجعه:\n```\n")
        append(code.take(12000))
        append("\n```\n\nالمهمة الأصلية:\n")
        append(task.trim())
        append("\n\nصلّح كل الملاحظات وأعد الكود كامل في بلوك كود واحد.")
    }

    /** للاستخدام من الواجهة: بينسخ الكود. */
    fun finalCode(): String = _state.value.code
}
