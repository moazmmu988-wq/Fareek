package com.moaz.fareek

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.delay

class AdapterException(message: String) : Exception(message)

/**
 * محوّل لكل تطبيق. المعروفين ليهم كلماتهم الخاصة، وأي تطبيق تاني بياخد المحوّل العام.
 * عشان تظبط تطبيق جديد: ضيفه في Adapters.known.
 */
interface AppAdapter {
    val id: String
    val displayName: String
    /** الحزمة اللي بنفتحها. */
    val packageName: String
    /** كل الحزم اللي ينفع تكون في المقدمة وتبقى "التطبيق ده" (زي جوجل اللي بيستضيف جيمناي). */
    val hosts: List<String>
    val known: Boolean
    fun isHost(pkg: String): Boolean = hosts.contains(pkg)
    fun isInstalled(ctx: Context): Boolean
    suspend fun sendPrompt(ctx: Context, prompt: String, log: (String) -> Unit)
    suspend fun awaitReply(ctx: Context, log: (String) -> Unit, timeoutMs: Long = 240_000L): String
}

abstract class BaseAdapter : AppAdapter {

    override val hosts: List<String> get() = listOf(packageName)

    protected open val sendHints: List<String> = listOf("إرسال", "ارسال", "Send", "send", "أرسل")
    protected open val newChatHints: List<String> = listOf("محادثة جديدة", "New chat", "جديد", "New")

    override fun isInstalled(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (e: Exception) {
        false
    }

    override suspend fun sendPrompt(ctx: Context, prompt: String, log: (String) -> Unit) {
        if (!FareekService.isRunning()) throw AdapterException("خدمة إمكانية الوصول مش شغالة. فعّلها من فوق.")
        val target = packageName
        val installed = isInstalled(ctx)
        if (!installed) {
            throw AdapterException(
                "الحزمة $target مش متسطّبة على الموبايل.\n" +
                    "افتح تاب «التطبيقات»، دوّر على ${displayName}، وخد اسم الحزمة الصح."
            )
        }
        val launch = try {
            ctx.packageManager.getLaunchIntentForPackage(target)
        } catch (e: Exception) {
            null
        }
        if (launch == null) {
            throw AdapterException(
                "الحزمة $target متسطّبة بس ملهاش شاشة تشغيل لوحدها.\n" +
                    "افتح ${displayName} بإيدك، وبعدها ارجع لفريق ودوس ابدأ."
            )
        }

        log("بفتح ${displayName} • $target")
        log("التقاط #${ScreenCapture.current() + 1} جاي بعد الفتح")
        log("الشاشة: ${launch.component?.flattenToShortString() ?: target}")
        try {
            ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
        } catch (e: Exception) {
            throw AdapterException("فشل فتح $target: ${e.message}")
        }
        waitForForeground(log, target, 20_000L)
        delay(1200)

        if (LocalBrain.isEnabled(ctx) && LocalBrain.isReady(ctx)) {
            log("الدماغ المحلي شغال — هو اللي هيختار الخطوات")
            BrainNavigator.run(
                ctx = ctx,
                goal = "اكتب الرسالة المحفوظة (@PROMPT) في خانة الكتابة، وبعدها اضغط زرار الإرسال، وبعد ما تتبعت قول DONE",
                promptText = prompt,
                log = log
            )
            delay(1200)
            val stillThere = Nodes.firstEditable()?.let { Nodes.label(it) } ?: ""
            if (prompt.length > 24 && stillThere.contains(prompt.take(24))) {
                throw AdapterException(
                    "الدماغ قال خلّص، بس النص لسه في خانة الكتابة في ${displayName} — يعني الرسالة مااتبعتتش.\n" +
                        "اقفل الدماغ المحلي وجرّب تاني، أو ابعتلي شجرة الشاشة من تاب تشخيص."
                )
            }
            log("الدماغ خلّص الكتابة والإرسال")
            return
        }

        if (Nodes.firstEditable() == null) {
            Nodes.clickByText(newChatHints)
            delay(1500)
        }

        val input = waitForInput(log, 20_000L)
        log("لقيت خانة الكتابة، بكتب (${prompt.length} حرف)")
        if (!Nodes.setText(input, prompt)) throw AdapterException("مقدرتش أكتب في خانة ${displayName}.")
        delay(700)

        if (!Nodes.clickByText(sendHints)) {
            throw AdapterException("ملقيتش زرار الإرسال في ${displayName}. افتح تاب تشخيص وابعتلي الشجرة.")
        }
        log("دوست إرسال")
        delay(1500)

        val left = Nodes.firstEditable()?.let { Nodes.label(it) } ?: ""
        if (prompt.length > 24 && left.contains(prompt.take(24))) {
            throw AdapterException("النص لسه في خانة الكتابة في ${displayName}، الرسالة مااتبعتتش.")
        }
    }

    protected suspend fun waitForInput(log: (String) -> Unit, timeoutMs: Long): android.view.accessibility.AccessibilityNodeInfo {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            Nodes.firstEditable()?.let { return it }
            delay(500)
        }
        throw AdapterException("مفيش خانة كتابة ظهرت في ${displayName}. اللي شوفته:\n" + Nodes.dump().take(1200))
    }

    protected suspend fun waitForForeground(log: (String) -> Unit, target: String, timeoutMs: Long) {
        val start = System.currentTimeMillis()
        var lastSeen = ""
        while (System.currentTimeMillis() - start < timeoutMs) {
            val fg = Foreground.refresh()
            if (isHost(fg)) {
                if (fg == target) log("${displayName} بقى في المقدمة")
                else log("مطابقة: ${displayName} شغال جوه $fg (مستضيف مقبول)")
                return
            }
            if (fg != lastSeen) {
                log("اللي قدامي دلوقتي: ${fg.ifBlank { "مش معروف" }}")
                lastSeen = fg
            }
            delay(400)
        }
        val fg = Foreground.refresh()
        throw AdapterException(
            "${displayName} مفتحش في ${timeoutMs / 1000} ثانية.\n" +
                "الحزمة المطلوبة: $target (متسطّبة ✓)\n" +
                "المستضيفين المقبولين: ${hosts.joinToString(", ")}\n" +
                "اللي قدامي دلوقتي: ${fg.ifBlank { "مش معروف" }}\n" +
                "لو التطبيق فتح بحزمة تانية، اختاره من قايمة التطبيقات في تاب «التطبيقات»."
        )
    }

    override suspend fun awaitReply(ctx: Context, log: (String) -> Unit, timeoutMs: Long): String {
        val target = packageName
        val start = System.currentTimeMillis()
        var last = ""
        var stable = 0
        var announced = false
        var away = 0
        while (System.currentTimeMillis() - start < timeoutMs) {
            delay(1200)
            val fg = Foreground.refresh()
            if (!isHost(fg)) {
                away++
                if (away >= 2) {
                    throw AdapterException("التطبيق اللي في المقدمة بقى $fg، وده مش من مستضيفين $target. وقفت عشان مش هكتب في تطبيق غلط.")
                }
            } else {
                away = 0
            }
            val shot = ScreenCapture.take()
            val now = Nodes.replyText()
            if (now.isNotBlank() && !announced) {
                announced = true
                log("الرد بيظهر… (${ScreenCapture.describe(shot)})")
            }
            if (now.isNotBlank() && now == last) stable++ else stable = 0
            last = now
            if (stable >= 3 && now.isNotBlank() && !Nodes.generating()) {
                log("الرد خلص (${now.length} حرف)")
                return now
            }
        }
        if (last.isNotBlank()) {
            log("المهلة خلصت والرد لسه بيتغيّر، هرجع آخر نسخة")
            return last
        }
        throw AdapterException("مفيش رد ظهر من ${displayName} خلال ${timeoutMs / 1000} ثانية.")
    }
}

/** تطبيق معروف: كلمات أزراره متظبطة، وممكن يستضيفه تطبيق تاني. */
class KnownAdapter(
    override val id: String,
    override val displayName: String,
    override val packageName: String,
    override val hosts: List<String>,
    override val sendHints: List<String>,
    override val newChatHints: List<String>
) : BaseAdapter() {
    override val known = true
}

/** أي تطبيق تاني: نفس المحاولات الافتراضية. */
class GenericAdapter(override val packageName: String, label: String) : BaseAdapter() {
    override val id = "generic"
    override val displayName = label.ifBlank { packageName }
    override val known = false
}

object Adapters {

    /** تطبيق جوجل بيستضيف جيمناي على سامسونج. */
    const val GOOGLE_APP = "com.google.android.googlequicksearchbox"
    const val GEMINI_APP = "com.google.android.apps.bard"

    val known: List<KnownAdapter> = listOf(
        KnownAdapter(
            id = "gemini", displayName = "جيمناي", packageName = GEMINI_APP,
            hosts = listOf(GEMINI_APP, GOOGLE_APP),
            sendHints = listOf("إرسال", "ارسال", "Send", "أرسل"),
            newChatHints = listOf("محادثة جديدة", "New chat", "New")
        ),
        KnownAdapter(
            id = "chatgpt", displayName = "شات جيبتي", packageName = "com.openai.chatgpt",
            hosts = listOf("com.openai.chatgpt"),
            sendHints = listOf("Send", "إرسال", "ارسال", "Send message", "أرسل"),
            newChatHints = listOf("New chat", "محادثة جديدة", "Chat", "New")
        ),
        KnownAdapter(
            id = "deepseek", displayName = "ديب سيك", packageName = "com.deepseek.chat",
            hosts = listOf("com.deepseek.chat"),
            sendHints = listOf("Send", "إرسال", "ارسال", "أرسل"),
            newChatHints = listOf("New chat", "محادثة جديدة", "New")
        )
    )

    fun knownPackages(): Set<String> = known.map { it.packageName }.toSet()

    fun forPackage(pkg: String, label: String): AppAdapter {
        val exact = known.firstOrNull { it.packageName == pkg }
        if (exact != null) return exact
        val hostOf = known.firstOrNull { it.hosts.contains(pkg) }
        if (hostOf != null) {
            // اختار تطبيق مستضيف (زي جوجل) → بنستخدم محوّل جيمناي، وبنفتح اللي هو اختاره
            return KnownAdapter(
                id = hostOf.id,
                displayName = hostOf.displayName,
                packageName = pkg,
                hosts = hostOf.hosts,
                sendHints = hostOf.sendHints,
                newChatHints = hostOf.newChatHints
            )
        }
        return GenericAdapter(pkg, label)
    }

    fun isKnown(pkg: String): Boolean = known.any { it.packageName == pkg || it.hosts.contains(pkg) }
}
