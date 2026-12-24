package com.moaz.fareek

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
    val coderPkg: String = "",
    val coderLabel: String = "",
    val reviewerPkg: String = "",
    val reviewerLabel: String = "",
    val files: List<OutFile> = emptyList(),
    val zipPath: String = "",
    val runDir: String = ""
)

/**
 * الحلقة: مبرمج → مراجع → (لو فيه أخطاء) تصليح → مراجعة تانية، لحد ما يعدّي أو تخلص الجولات.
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

    fun setMaxRounds(n: Int) { _state.value = _state.value.copy(maxRounds = n.coerceIn(1, 10)) }

    fun setCoder(pkg: String, label: String) {
        _state.value = _state.value.copy(coderPkg = pkg, coderLabel = label)
    }

    fun setReviewer(pkg: String, label: String) {
        _state.value = _state.value.copy(reviewerPkg = pkg, reviewerLabel = label)
    }

    fun stop() {
        job?.cancel()
        job = null
        _state.value = _state.value.copy(running = false, phase = Phase.STOPPED, status = "وقفت الشغل")
        log("وقفت")
    }

    fun start(ctx: Context, task: String, maxRounds: Int) {
        val cur = _state.value
        if (cur.running) return
        _state.value = cur.copy(
            running = true, phase = Phase.IDLE, round = 0, log = emptyList(), code = "",
            review = "", status = "ببدأ", maxRounds = maxRounds.coerceIn(1, 10),
            files = emptyList(), zipPath = "", runDir = ""
        )

        val appCtx = ctx.applicationContext
        val coder = Adapters.forPackage(cur.coderPkg, cur.coderLabel)
        val reviewer = Adapters.forPackage(cur.reviewerPkg, cur.reviewerLabel)

        job = scope.launch {
            var code = ""
            try {
                check(task.isNotBlank()) { "المهمة فاضية. اكتب المطلوب الأول." }
                check(cur.coderPkg.isNotBlank()) { "اختار التطبيق اللي هيكتب الكود." }
                check(cur.reviewerPkg.isNotBlank()) { "اختار التطبيق اللي هيراجع." }
                check(FareekService.isRunning()) { "خدمة إمكانية الوصول مش شغالة. فعّلها من فوق." }
                check(coder.isInstalled(appCtx)) { "تطبيق ${coder.displayName} مش متسطّب." }
                check(reviewer.isInstalled(appCtx)) { "تطبيق ${reviewer.displayName} مش متسطّب." }

                log("المهمة: ${task.take(80)}${if (task.length > 80) "…" else ""}")
                log("المبرمج: ${coder.displayName} • المراجع: ${reviewer.displayName} • الجولات: ${_state.value.maxRounds}")

                var prompt = coderPrompt(task)
                var review = ""
                var round = 0
                val maxRounds = _state.value.maxRounds

                while (round < maxRounds) {
                    if (!FareekService.isRunning()) error("خدمة إمكانية الوصول اتقفلت في نص الشغل. شغّلها وابدأ تاني.")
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
                    log("رأي المراجع: ${review.take(100).replace("\n", " ")}…")

                    when (LoopRules.afterReview(round, maxRounds, Verdict.passed(review))) {
                        LoopDecision.PASS -> {
                            log("المراجع عدّى الكود ✅")
                            saveFiles(appCtx, task, code)
                            _state.value = _state.value.copy(running = false, phase = Phase.DONE, status = "خلصنا: الكود عدّى المراجعة")
                            return@launch
                        }
                        LoopDecision.FIX -> {
                            log("المراجع رفض الكود، هرجّع الملاحظات للمبرمج")
                            prompt = fixPrompt(task, code, review)
                        }
                        LoopDecision.EXHAUSTED -> {
                            log("ده آخر جولة، والمراجع لسه رافض.")
                            round = maxRounds
                        }
                    }
                }

                log("خلصت الجولات ($maxRounds) والكود لسه مش عدّي.")
                if (code.isNotBlank()) saveFiles(appCtx, task, code)
                _state.value = _state.value.copy(running = false, phase = Phase.FAILED, status = "خلصت الجولات والمراجعة لسه فيها ملاحظات")
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                val msg = e.message ?: e.javaClass.simpleName
                log("وقفت: $msg")
                if (code.isNotBlank()) saveFiles(appCtx, task, code)
                _state.value = _state.value.copy(running = false, phase = Phase.FAILED, status = msg.take(160))
            }
        }
    }

    fun saveNow(ctx: Context, task: String) {
        val code = _state.value.code
        if (code.isBlank()) {
            log("مفيش كود يتحفظ لسه.")
            return
        }
        saveFiles(ctx.applicationContext, task, code)
    }

    private fun saveFiles(ctx: Context, task: String, code: String) {
        try {
            val run = OutputFiles.saveRun(ctx, task, code)
            _state.value = _state.value.copy(
                files = run.files,
                zipPath = run.zip,
                runDir = run.dir
            )
            log("اتحفظ ${run.files.size} ملف في ${run.dir}")
            run.files.forEach { log("  • ${it.name} (${OutputFiles.human(it.size)})") }
            log("ZIP: ${run.zip}")
        } catch (e: Exception) {
            log("مقدرتش أحفظ الملفات: ${e.message}")
        }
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
}
