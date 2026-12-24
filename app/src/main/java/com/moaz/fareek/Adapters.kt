package com.moaz.fareek

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.delay

class AdapterException(message: String) : Exception(message)

/** تخزين اسم الحزمة اليدوي لكل محوّل، عشان نغيّره من الشاشة من غير بيلد جديد. */
object PkgOverrides {
    private const val FILE = "fareek_prefs"
    private fun key(id: String) = "pkg_$id"

    fun get(ctx: Context, id: String): String? {
        val v = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(key(id), null)
        return if (v.isNullOrBlank()) null else v.trim()
    }

    fun set(ctx: Context, id: String, pkg: String) {
        val e = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        if (pkg.isBlank()) e.remove(key(id)) else e.putString(key(id), pkg.trim())
        e.apply()
    }
}

/**
 * محوّل لكل تطبيق. عشان تضيف تطبيق جديد: كلاس بيورّث BaseAdapter + سطر في Targets.list.
 */
interface AppAdapter {
    val id: String
    val displayName: String
    /** الحزمة الأصلية اللي المحوّل اتبنى عليها. */
    val defaultPackage: String
    /** false = المحوّل لسه مش متظبط على واجهة التطبيق الحقيقية. */
    val wired: Boolean
    /** الحزمة الفعّالة: اليدوية لو المستخدم كتبها، وإلا الأصلية. */
    fun pkg(ctx: Context): String
    fun isInstalled(ctx: Context): Boolean
    suspend fun sendPrompt(ctx: Context, prompt: String, log: (String) -> Unit)
    suspend fun awaitReply(ctx: Context, log: (String) -> Unit, timeoutMs: Long = 240_000L): String
}

abstract class BaseAdapter : AppAdapter {

    protected open val sendHints: List<String> = listOf("إرسال", "ارسال", "Send", "send")
    protected open val newChatHints: List<String> = listOf("محادثة جديدة", "New chat", "جديد")

    override fun pkg(ctx: Context): String = PkgOverrides.get(ctx, id) ?: defaultPackage

    override fun isInstalled(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(pkg(ctx), 0)
        true
    } catch (e: Exception) {
        false
    }

    override suspend fun sendPrompt(ctx: Context, prompt: String, log: (String) -> Unit) {
        if (!wired) throw AdapterException("محوّل ${displayName} لسه مش موصّل. هنظبطه على شاشتك بعدين.")
        if (!FareekService.isRunning()) throw AdapterException("خدمة إمكانية الوصول مش شغالة. فعّلها من فوق.")

        val target = pkg(ctx)
        val installed = try {
            ctx.packageManager.getPackageInfo(target, 0)
            true
        } catch (e: Exception) {
            false
        }
        if (!installed) {
            throw AdapterException(
                "الحزمة $target مش متسطّبة على الموبايل، فمفيش حاجة تفتح.\n" +
                    "افتح تاب «التطبيقات»، دوّر على ${displayName}، وخد اسم الحزمة الصح وحطه في خانة الحزمة فوق."
            )
        }
        val launch = try {
            ctx.packageManager.getLaunchIntentForPackage(target)
        } catch (e: Exception) {
            null
        }
        if (launch == null) {
            throw AdapterException(
                "الحزمة $target متسطّبة بس ملهاش شاشة تشغيل (زي التطبيقات اللي جوه تطبيق تاني).\n" +
                    "افتح ${displayName} بإيدك، وبعدها ارجع لفريق ودوس ابدأ."
            )
        }

        log("بفتح ${displayName} • $target")
        log("الشاشة اللي هتفتح: ${launch.component?.flattenToShortString() ?: target}")
        try {
            ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
        } catch (e: Exception) {
            throw AdapterException("فشل فتح $target: ${e.message}")
        }
        waitForForeground(log, target, 20_000L)
        delay(1200)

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
        throw AdapterException(
            "مفيش خانة كتابة ظهرت في ${displayName}. الشاشة اللي شوفتها:\n" + Nodes.dump().take(1200)
        )
    }

    protected suspend fun waitForForeground(log: (String) -> Unit, target: String, timeoutMs: Long) {
        val start = System.currentTimeMillis()
        var lastSeen = ""
        while (System.currentTimeMillis() - start < timeoutMs) {
            val fg = Foreground.refresh()
            if (fg == target) {
                log("${displayName} بقى في المقدمة")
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
                "اللي قدامي دلوقتي: ${fg.ifBlank { "مش معروف" }}\n" +
                "لو التطبيق فتح بحزمة تانية، اكتب اسم الحزمة الصح في خانة الحزمة فوق، أو خدها من تاب «التطبيقات»."
        )
    }

    override suspend fun awaitReply(ctx: Context, log: (String) -> Unit, timeoutMs: Long): String {
        val target = pkg(ctx)
        val start = System.currentTimeMillis()
        var last = ""
        var stable = 0
        var announced = false
        var away = 0
        while (System.currentTimeMillis() - start < timeoutMs) {
            delay(1200)
            val fg = Foreground.refresh()
            if (fg != target) {
                away++
                if (away >= 2) {
                    throw AdapterException("التطبيق اللي في المقدمة بقى $fg بدل $target. وقفت عشان مش هكتب في تطبيق غلط.")
                }
            } else {
                away = 0
            }
            val now = Nodes.replyText()
            if (now.isNotBlank() && !announced) {
                announced = true
                log("الرد بيظهر…")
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

/** جيمناي — المحوّل المتظبط. */
class GeminiAdapter : BaseAdapter() {
    override val id = "gemini"
    override val displayName = "جيمناي"
    override val defaultPackage = "com.google.android.apps.bard"
    override val wired = true
    override val sendHints = listOf("إرسال", "ارسال", "Send")
    override val newChatHints = listOf("محادثة جديدة", "New chat", "New")
}

/** شات جيبتي — نفس الواجهة، لسه محتاج تظبيط على شاشتك. */
class ChatGptAdapter : BaseAdapter() {
    override val id = "chatgpt"
    override val displayName = "شات جيبتي"
    override val defaultPackage = "com.openai.chatgpt"
    override val wired = false
}

/** ديب سيك — نفس الواجهة، لسه محتاج تظبيط على شاشتك. */
class DeepSeekAdapter : BaseAdapter() {
    override val id = "deepseek"
    override val displayName = "ديب سيك"
    override val defaultPackage = "com.deepseek.chat"
    override val wired = false
}

object Targets {
    val list: List<AppAdapter> = listOf(GeminiAdapter(), ChatGptAdapter(), DeepSeekAdapter())
    fun byId(id: String): AppAdapter = list.first { it.id == id }
    val coderDefault = "gemini"
    val reviewerDefault = "chatgpt"
}
