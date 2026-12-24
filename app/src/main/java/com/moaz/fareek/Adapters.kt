package com.moaz.fareek

import android.content.Context
import kotlinx.coroutines.delay

class AdapterException(message: String) : Exception(message)

/**
 * محوّل لكل تطبيق. عشان تضيف تطبيق جديد: اعمل كلاس جديد بيورّث BaseAdapter
 * وحطه في Targets.list. مفيش حاجة تانية في التطبيق محتاجة تتغير.
 */
interface AppAdapter {
    val id: String
    val displayName: String
    val packageName: String
    /** false = المحوّل لسه مش متظبط على واجهة التطبيق الحقيقية. */
    val wired: Boolean
    fun isInstalled(ctx: Context): Boolean
    suspend fun sendPrompt(ctx: Context, prompt: String, log: (String) -> Unit)
    suspend fun awaitReply(log: (String) -> Unit, timeoutMs: Long = 240_000L): String
}

abstract class BaseAdapter : AppAdapter {

    /** كلمات زرار الإرسال في التطبيق ده. */
    protected open val sendHints: List<String> = listOf("إرسال", "ارسال", "Send", "send")

    /** كلمات محادثة جديدة. */
    protected open val newChatHints: List<String> = listOf("محادثة جديدة", "New chat", "جديد")

    override fun isInstalled(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (e: Exception) {
        false
    }

    override suspend fun sendPrompt(ctx: Context, prompt: String, log: (String) -> Unit) {
        if (!wired) throw AdapterException("محوّل ${displayName} لسه مش موصّل. هنظبطه على شاشتك بعدين.")
        if (!FareekService.isRunning()) throw AdapterException("خدمة إمكانية الوصول مش شغالة. فعّلها من إعدادات التطبيق.")
        if (!isInstalled(ctx)) throw AdapterException("تطبيق ${displayName} مش متسطّب على الموبايل.")

        log("بفتح ${displayName}")
        Foreground.bringToFront(ctx, packageName)
        waitForForeground(log, 15_000L)
        delay(1200)

        // لو فيه شاشة ترحيب أو محادثة قديمة، نحاول نبدأ محادثة جديدة
        if (Nodes.firstEditable() == null) {
            Nodes.clickByText(newChatHints)
            delay(1500)
        }

        val input = waitForInput(log, 20_000L)
        log("لقيت خانة الكتابة، بكتب المهمة (${prompt.length} حرف)")
        if (!Nodes.setText(input, prompt)) throw AdapterException("مقدرتش أكتب في خانة ${displayName}.")
        delay(700)

        val left = inputLabelNow()
        if (left.isNotEmpty() && !left.contains(prompt.take(20))) {
            log("تحذير: خانة الكتابة شكلها مش فيها النص، هجرّب اللزق")
        }

        if (!Nodes.clickByText(sendHints)) {
            throw AdapterException("ملقيتش زرار الإرسال في ${displayName}. افتح الشاشة التشخيصية وابعتلي الشجرة.")
        }
        log("دوست إرسال")
        delay(1500)

        val stillThere = inputLabelNow()
        if (stillThere.contains(prompt.take(24)) && prompt.length > 24) {
            throw AdapterException("النص لسه في خانة الكتابة في ${displayName}، يبدو إن الرسالة مااتبعتتش.")
        }
    }

    private fun inputLabelNow(): String = Nodes.firstEditable()?.let { Nodes.label(it) } ?: ""

    protected suspend fun waitForInput(log: (String) -> Unit, timeoutMs: Long): android.view.accessibility.AccessibilityNodeInfo {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            Nodes.firstEditable()?.let { return it }
            delay(500)
        }
        throw AdapterException("مفيش خانة كتابة ظهرت في ${displayName}. الشاشة اللي شوفتها:\n" + Nodes.dump().take(1500))
    }

    protected suspend fun waitForForeground(log: (String) -> Unit, timeoutMs: Long) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            if (Foreground.refresh() == packageName) return
            delay(400)
        }
        throw AdapterException("${displayName} مفتحش. اتأكد إن التطبيق متسطّب ومفتوح.")
    }

    override suspend fun awaitReply(log: (String) -> Unit, timeoutMs: Long): String {
        val start = System.currentTimeMillis()
        var last = ""
        var stable = 0
        var announced = false
        var awayCount = 0
        while (System.currentTimeMillis() - start < timeoutMs) {
            delay(1200)
            val fg = Foreground.refresh()
            if (fg != packageName) {
                awayCount++
                if (awayCount >= 2) {
                    throw AdapterException("التطبيق اللي في المقدمة اتغيّر لـ $fg. الشغل وقف عشان مش هكتب في تطبيق غلط.")
                }
            } else {
                awayCount = 0
            }
            val now = Nodes.replyText()
            if (now.isNotBlank() && !announced) {
                announced = true
                log("الرد بيظهر…")
            }
            if (now.isNotBlank() && now == last) {
                stable++
            } else {
                stable = 0
            }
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
        throw AdapterException("مفيش رد ظهر من ${displayName} خلال ${timeoutMs / 1000} ثانية. الشاشة اللي شوفتها:\n" + Nodes.dump().take(1500))
    }
}

/** جيمناي — المحوّل الوحيد المتظبط. */
class GeminiAdapter : BaseAdapter() {
    override val id = "gemini"
    override val displayName = "جيمناي"
    override val packageName = "com.google.android.apps.bard"
    override val wired = true
    override val sendHints = listOf("إرسال", "ارسال", "Send")
    override val newChatHints = listOf("محادثة جديدة", "New chat", "New")
}

/** شات جيبتي — نفس الواجهة، لسه محتاج تظبيط على شاشتك. */
class ChatGptAdapter : BaseAdapter() {
    override val id = "chatgpt"
    override val displayName = "شات جيبتي"
    override val packageName = "com.openai.chatgpt"
    override val wired = false
}

/** ديب سيك — نفس الواجهة، لسه محتاج تظبيط على شاشتك. */
class DeepSeekAdapter : BaseAdapter() {
    override val id = "deepseek"
    override val displayName = "ديب سيك"
    override val packageName = "com.deepseek.chat"
    override val wired = false
}

object Targets {
    val list: List<AppAdapter> = listOf(GeminiAdapter(), ChatGptAdapter(), DeepSeekAdapter())
    fun byId(id: String): AppAdapter = list.first { it.id == id }
    val coderDefault = "gemini"
    val reviewerDefault = "chatgpt"
}
