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

enum class Phase { IDLE, PLANNING, CODING, REVIEWING, DONE, FAILED, STOPPED }

const val MODE_API = "api"
const val MODE_APP = "app"
const val MODE_BRAIN = "brain"

/** دور في الفريق: Gemini API (الأساسي)، تطبيق على الموبايل، أو الدماغ المحلي. */
data class RoleCfg(val pkg: String = "", val label: String = "", val mode: String = MODE_API) {
    fun configured(): Boolean = mode != MODE_APP || pkg.isNotBlank()

    fun display(): String = when (mode) {
        MODE_API -> "Gemini API"
        MODE_BRAIN -> "الدماغ المحلي"
        else -> label.ifBlank { pkg.ifBlank { "مش مختار" } }
    }
}

data class RunState(
    val running: Boolean = false,
    val phase: Phase = Phase.IDLE,
    val round: Int = 0,
    val maxRounds: Int = 3,
    val statusKey: String = "ready",
    val statusRound: Int = 0,
    val statusDetail: String = "",
    val log: List<String> = emptyList(),
    val plan: String = "",
    val code: String = "",
    val review: String = "",
    val platform: String = "auto",
    val planner: RoleCfg = RoleCfg(),
    val coder: RoleCfg = RoleCfg(),
    val reviewer: RoleCfg = RoleCfg(),
    val files: List<OutFile> = emptyList(),
    val zipPath: String = "",
    val runDir: String = ""
)

/**
 * الفريق: مخطط → مبرمج → مراجع. لو المراجع رفض، الملاحظات ترجع للمبرمج،
 * ولو المشكلة في الخطة نفسها، ترجع للمخطط يصلّحها الأول.
 */
object Engine {

    private val _state = MutableStateFlow(RunState())
    val state: StateFlow<RunState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val transport: HttpTransport = UrlConnectionTransport()

    fun log(line: String) {
        val stamp = clock.format(Date())
        _state.value = _state.value.copy(log = (_state.value.log + "[$stamp] $line").takeLast(400))
    }

    fun setMaxRounds(n: Int) { _state.value = _state.value.copy(maxRounds = n.coerceIn(1, 10)) }
    fun setPlatform(id: String) { _state.value = _state.value.copy(platform = id) }
    fun setPlanner(cfg: RoleCfg) { _state.value = _state.value.copy(planner = cfg) }
    fun setCoder(cfg: RoleCfg) { _state.value = _state.value.copy(coder = cfg) }
    fun setReviewer(cfg: RoleCfg) { _state.value = _state.value.copy(reviewer = cfg) }

    fun stop() {
        job?.cancel()
        job = null
        _state.value = _state.value.copy(running = false, phase = Phase.STOPPED, statusKey = "stopped")
        log("وقفت")
    }

    fun start(ctx: Context, task: String, maxRounds: Int) {
        val cur = _state.value
        if (cur.running) return
        _state.value = cur.copy(
            running = true, phase = Phase.IDLE, round = 0, log = emptyList(), plan = "", code = "",
            review = "", statusKey = "starting", maxRounds = maxRounds.coerceIn(1, 10),
            files = emptyList(), zipPath = "", runDir = ""
        )
        val appCtx = ctx.applicationContext

        job = scope.launch {
            var plan = ""
            var code = ""
            try {
                check(task.isNotBlank()) { "المهمة فاضية. اكتب المطلوب الأول." }
                check(FareekService.isRunning()) { "خدمة إمكانية الوصول مش شغالة. فعّلها من فوق." }
                check(cur.planner.configured()) { "اختار مين يخطط." }
                check(cur.coder.configured()) { "اختار مين يكتب الكود." }
                check(cur.reviewer.configured()) { "اختار مين يراجع." }
                checkBrainReady(appCtx, cur)

                log("المهمة: ${task.take(80)}${if (task.length > 80) "…" else ""}")
                log("المخطط: ${cur.planner.display()} • المبرمج: ${cur.coder.display()} • المراجع: ${cur.reviewer.display()} • الجولات: ${cur.maxRounds}")

                _state.value = _state.value.copy(phase = Phase.PLANNING, statusKey = "planning")
                log("— المخطط بيحضّر الخطة")
                plan = ask(appCtx, "المخطط", cur.planner, plannerPrompt(task), ::log)
                _state.value = _state.value.copy(plan = plan)
                log("الخطة (${plan.length} حرف): ${plan.take(160).replace("\n", " ")}…")

                var round = 0
                val maxRounds = cur.maxRounds
                while (round < maxRounds) {
                    if (!FareekService.isRunning()) error("خدمة إمكانية الوصول اتقفلت في نص الشغل. شغّلها وابدأ تاني.")
                    round++
                    _state.value = _state.value.copy(round = round, phase = Phase.CODING, statusKey = "coding", statusRound = round)
                    log("— جولة $round: المبرمج بيكتب على الخطة")
                    code = ask(appCtx, "المبرمج", cur.coder, coderPrompt(task, plan), ::log)
                    if (code.isBlank()) error("المبرمج رجّع رد فاضي.")
                    _state.value = _state.value.copy(code = code)
                    log("استلمت كود ${code.length} حرف")

                    _state.value = _state.value.copy(phase = Phase.REVIEWING, statusKey = "reviewing", statusRound = round)
                    log("— المراجع بيراجع الكود والخطة")
                    val review = ask(appCtx, "المراجع", cur.reviewer, reviewPrompt(task, plan, code, round), ::log)
                    _state.value = _state.value.copy(review = review)
                    log("رأي المراجع: ${review.take(100).replace("\n", " ")}…")

                    val passed = Verdict.passed(review)
                    val planBad = PlanVerdict.bad(review)
                    when (LoopRules.afterReview(round, maxRounds, passed)) {
                        LoopDecision.PASS -> {
                            log("المراجع عدّى الكود ✅")
                            saveFiles(appCtx, task, code)
                            _state.value = _state.value.copy(running = false, phase = Phase.DONE, statusKey = "done")
                            return@launch
                        }
                        LoopDecision.FIX -> {
                            if (planBad) {
                                log("المراجع شايف إن الخطة نفسها غلط، هرجّعها للمخطط")
                                _state.value = _state.value.copy(phase = Phase.PLANNING, statusKey = "replanning", statusRound = round)
                                plan = ask(appCtx, "المخطط", cur.planner, replanPrompt(task, plan, review), ::log)
                                _state.value = _state.value.copy(plan = plan)
                                log("الخطة الجديدة: ${plan.take(140).replace("\n", " ")}…")
                            } else {
                                log("المراجع رفض الكود، الملاحظات هترجع للمبرمج")
                            }
                        }
                        LoopDecision.EXHAUSTED -> {
                            log("ده آخر جولة، والمراجع لسه رافض.")
                            round = maxRounds
                        }
                    }
                }

                log("خلصت الجولات ($maxRounds) والكود لسه مش عدّي.")
                if (code.isNotBlank()) saveFiles(appCtx, task, code)
                _state.value = _state.value.copy(running = false, phase = Phase.FAILED, statusKey = "exhausted")
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                val msg = e.message ?: e.javaClass.simpleName
                log("وقفت: $msg")
                if (code.isNotBlank()) saveFiles(appCtx, task, code)
                _state.value = _state.value.copy(running = false, phase = Phase.FAILED, statusKey = "failed", statusDetail = msg.take(160))
            }
        }
    }

    private fun checkBrainReady(ctx: Context, st: RunState) {
        val anyApi = listOf(st.planner, st.coder, st.reviewer).any { it.mode == MODE_API }
        if (anyApi) {
            check(ApiKeys.all(ctx).any { it.isNotBlank() }) {
                "مفيش أي مفتاح Gemini متسجل. حط مفتاح في تاب API الأول (مجاني من AI Studio)."
            }
        }
        val anyBrain = listOf(st.planner, st.coder, st.reviewer).any { it.mode == MODE_BRAIN }
        if (!anyBrain) return
        check(LocalBrain.isDownloaded(ctx)) { "دور متحوّل على الدماغ المحلي، ومفيش موديل متحمّل. نزّله من تاب الدماغ." }
        check(LocalBrain.isReady(ctx)) { "الدماغ المحلي مش محمّل في الرام. افتح تاب الدماغ ودوس «حمّل الموديل في الرام»." }
    }

    /** بيسأل دور واحد: يا تطبيق، يا الدماغ المحلي. */
    private suspend fun ask(
        ctx: Context,
        role: String,
        cfg: RoleCfg,
        prompt: String,
        log: (String) -> Unit
    ): String {
        if (cfg.mode == MODE_BRAIN) {
            log("$role: الدماغ المحلي")
            val out = LocalBrain.roleText(prompt, if (role == "المبرمج") 700 else 420)
            log("$role (دماغ): ${out.length} حرف • ${LocalBrain.detailLine()}")
            return out
        }
        if (cfg.mode == MODE_API) {
            val keys = ApiKeys.all(ctx)
            val start = ApiKeys.slotFor(ctx, role)
            val model = ApiKeyStore.model(ctx)
            val maxTokens = if (role == "المبرمج") 4096 else 1024
            val r = GeminiApi.generateRotating(
                transport = transport,
                keys = keys,
                startIndex = start,
                model = model,
                system = roleSystem(role, _state.value.platform),
                user = prompt,
                maxTokens = maxTokens,
                onNote = { log(it) }
            )
            if (!r.ok) throw AdapterException("$role (API) وقف: ${r.errorMessage}")
            log(
                "$role (API • ${r.model.ifBlank { model }} • مفتاح #${r.keyIndex + 1}): ${r.latencyMs} مللي • " +
                    "برومبت ${r.promptTokens} • رد ${r.outputTokens} توكن" +
                    (if (r.attempts > 1) " • محاولات ${r.attempts}" else "") +
                    (if (r.note.isNotBlank()) " • ${r.note}" else "")
            )
            return r.text
        }
        val adapter = Adapters.forPackage(cfg.pkg, cfg.label)
        if (!adapter.isInstalled(ctx)) throw AdapterException("تطبيق $role (${adapter.displayName}) مش متسطّب.")
        log("$role: ${adapter.displayName}")
        adapter.sendPrompt(ctx, prompt, log)
        return adapter.awaitReply(ctx, log)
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
            _state.value = _state.value.copy(files = run.files, zipPath = run.zip, runDir = run.dir)
            log("اتحفظ ${run.files.size} ملف في ${run.dir}")
            run.files.forEach { log("  • ${it.name} (${OutputFiles.human(it.size)})") }
            log("ZIP: ${run.zip}")
        } catch (e: Exception) {
            log("مقدرتش أحفظ الملفات: ${e.message}")
        }
    }

    /** تعليمات كل دور، متخصّصة لتطوير الموبايل والويب. */
    private fun roleSystem(role: String, platform: String): String {
        val target = when (platform) {
            "android" -> "المنصة: تطبيق أندرويد بـKotlin وJetpack Compose (minSdk 26)، وFirebase لو المهمة محتاجة تخزين أو دخول."
            "web" -> "المنصة: موقع ويب بـHTML وCSS وJavaScript عادي بدون فريمورك، وFirebase (Firestore/Auth) لو المهمة محتاجة باك اند."
            else -> "المنصة: مش محددة. لو المهمة مش واضحة، اسأل سؤال واحد قصير عن المنصة (أندرويد أم ويب) وبعدها كمّل. " +
                "لو واضحة، افترض الأنسب وقول افتراضك في سطر."
        }
        return when (role) {
            "المخطط" -> "$target\n\nانت المخطط في فريق برمجة. بتاخد المهمة وترجّع خطة عملية مرقّمة: " +
                "اسم كل ملف هيتعمل، الخطوات بالترتيب، المكتبات والإصدارات، وأي قرار مهم (تخزين، صلاحيات، شاشات). " +
                "لو المنصة مش واضحة اسأل سؤال واحد بس في أول سطر وبعدها اقترح الخطة للأنسب. " +
                "مفيش كود، مفيش كلام عام، في حدود 12 سطر."
            "المبرمج" -> "$target\n\nانت المبرمج في فريق برمجة. بتاخد المهمة والخطة وترجّع ملفات كاملة جاهزة للتشغيل. " +
                "كل ملف في بلوك كود لوحده، واسم الملف قبل البلوك أو في أول سطر تعليق جواه. " +
                "ممنوع placeholders زي «هنا تكمل» أو «...» أو كود ناقص: كل دالة وكل استيراد مكتوب بالكامل. " +
                "التزم بالخطة، ولو غيّرت حاجة قول السبب في سطر واحد في الآخر."
            else -> "$target\n\nانت المراجع في فريق برمجة. بتراجع المهمة والخطة والكود بصرامة هندسية: " +
                "أخطاء بتوقف الترجمة أو التشغيل، استيرادات ناقصة، مراجع لدوال أو ملفات مش موجودة، " +
                "صلاحيات ناقصة في المنيفست، ووعود API غلط. متخترعش مشاكل ومتعلّقش على التنسيق. " +
                "في آخر ردك اكتب سطر لوحده: VERDICT: PASS أو VERDICT: FAIL، ولو الخطة نفسها غلط اكتب كمان: PLAN: BAD. " +
                "ولو FAIL اكتب المشاكل مرقّمة، كل واحدة بمكانها والإصلاح المطلوب."
        }
    }

    private fun plannerPrompt(task: String): String = buildString {
        append("انت المخطط في فريق برمجة. المهمة:\n")
        append(task.trim())
        append("\n\nاكتب خطة قصيرة مرقّمة: الملفات اللي هتتعمل، الخطوات بالترتيب، وأي مكتبات أو قرارات مهمة.")
        append(" مفيش كود في الخطة. مفيش مقدمات. خلّيها في حدود 10 أسطر.")
    }

    private fun replanPrompt(task: String, plan: String, review: String): String = buildString {
        append("المراجع قال إن الخطة نفسها فيها مشكلة.\n\nالمهمة:\n")
        append(task.trim())
        append("\n\nالخطة القديمة:\n")
        append(plan.take(3000))
        append("\n\nملاحظات المراجع:\n")
        append(review.take(3000))
        append("\n\nاكتب خطة مصححة قصيرة مرقّمة. مفيش كود.")
    }

    private fun coderPrompt(task: String, plan: String): String = buildString {
        append("انت المبرمج في فريق. المهمة:\n")
        append(task.trim())
        append("\n\nخطة الفريق:\n")
        append(plan.take(3000))
        append("\n\nاكتب الكود كامل وجاهز للتشغيل، في بلوكات كود، وكل بلوك يبقى ملف لوحده.")
        append(" حط اسم الملف قبل كل بلوك أو في أول سطر تعليق جواه.")
        append(" متسألش أسئلة ولا تستنى توضيح: اختار الحل المعقول وكمّل.")
    }

    private fun reviewPrompt(task: String, plan: String, code: String, round: Int): String = buildString {
        append("انت المراجع في فريق. دي جولة $round.\n\nالمهمة:\n")
        append(task.trim())
        append("\n\nالخطة:\n")
        append(plan.take(2500))
        append("\n\nالكود:\n```\n")
        append(code.take(10000))
        append("\n```\n\nراجعه بجدية: أخطاء منطق، أخطاء بتوقف التشغيل، حاجات ناقصة من المهمة.")
        append(" متخترعش مشاكل. لو الكود شغال ومكمّل المهمة، عدّيه.")
        append("\n\nفي آخر ردك اكتب سطر لوحده بالظبط واحد من الاتنين:\nVERDICT: PASS\nأو\nVERDICT: FAIL")
        append("\nولو الخطة نفسها هي اللي غلط (مش الكود)، اكتب كمان سطر لوحده:\nPLAN: BAD")
        append("\nولو FAIL، اكتب المشاكل مرقّمة، كل واحدة مع الإصلاح المطلوب.")
    }
}
