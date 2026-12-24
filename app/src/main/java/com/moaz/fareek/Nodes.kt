package com.moaz.fareek

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

/** أدوات قراءة وكتابة على شجرة الشاشة. */
object Nodes {

    /** كلمات واجهة معروفة مش جزء من رد الموديل. */
    private val chrome = listOf(
        "إرسال", "ارسال", "Send", "نسخ", "Copy", "تعديل", "Edit", "رجوع", "Back",
        "محادثة جديدة", "New chat", "جيمناي", "Gemini", "ChatGPT", "DeepSeek",
        "إعادة", "Regenerate", "تحميل", "Share", "مشاركة", "بحث", "Search",
        "المزيد", "More", "إعدادات", "Settings"
    )

    private val generatingHints = listOf(
        "إيقاف", "Stop", "جارٍ", "جاري", "Generating", "Searching", "بيكتب", "Thinking", "Responding"
    )

    fun root(): AccessibilityNodeInfo? = try {
        FareekService.instance?.rootInActiveWindow
    } catch (e: Exception) {
        null
    }

    fun walk(root: AccessibilityNodeInfo?, limit: Int = 4000): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        if (root == null) return out
        val stack = java.util.ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(root)
        while (stack.isNotEmpty() && out.size < limit) {
            val n = stack.removeLast()
            out.add(n)
            val count = try { n.childCount } catch (e: Exception) { 0 }
            for (i in count - 1 downTo 0) {
                val c = try { n.getChild(i) } catch (e: Exception) { null }
                if (c != null) stack.addLast(c)
            }
        }
        return out
    }

    fun label(n: AccessibilityNodeInfo): String {
        val parts = ArrayList<String>(3)
        try { n.text?.toString()?.let { if (it.isNotBlank()) parts.add(it) } } catch (e: Exception) {}
        try { n.contentDescription?.toString()?.let { if (it.isNotBlank()) parts.add(it) } } catch (e: Exception) {}
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                n.hintText?.toString()?.let { if (it.isNotBlank()) parts.add(it) }
            }
        } catch (e: Exception) {}
        return parts.joinToString(" ").trim()
    }

    fun bounds(n: AccessibilityNodeInfo): Rect? = try {
        val r = Rect()
        n.getBoundsInScreen(r)
        r
    } catch (e: Exception) {
        null
    }

    fun isEditable(n: AccessibilityNodeInfo): Boolean = try {
        n.isEditable || (n.className?.toString()?.contains("EditText") == true)
    } catch (e: Exception) {
        false
    }

    fun editables(): List<AccessibilityNodeInfo> = walk(root()).filter { isEditable(it) }

    fun firstEditable(): AccessibilityNodeInfo? = editables().firstOrNull()

    fun setText(node: AccessibilityNodeInfo, text: String): Boolean {
        try {
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        } catch (e: Exception) {}
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = try {
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } catch (e: Exception) {
            false
        }
        if (ok) return true
        // خطة بديلة: نسخ للحافظة ولزق
        val svc = FareekService.instance ?: return false
        return try {
            val cm = svc.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("fareek", text))
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        } catch (e: Exception) {
            false
        }
    }

    fun click(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 6) {
            val ok = try {
                if (cur.isClickable) cur.performAction(AccessibilityNodeInfo.ACTION_CLICK) else false
            } catch (e: Exception) {
                false
            }
            if (ok) return true
            cur = try { cur.parent } catch (e: Exception) { null }
            depth++
        }
        return false
    }

    /** بيدور على زرار بالنص أو الوصف ويضغطه. بيرجّع هل نجح. */
    fun clickByText(hints: List<String>): Boolean {
        val all = walk(root())
        for (h in hints) {
            val hit = all.firstOrNull { n ->
                val l = label(n).lowercase()
                l.isNotBlank() && l.contains(h.lowercase()) &&
                    (try { n.isClickable } catch (e: Exception) { false } || hasClickableParent(n))
            }
            if (hit != null && click(hit)) return true
        }
        return false
    }

    private fun hasClickableParent(n: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = try { n.parent } catch (e: Exception) { null }
        var depth = 0
        while (cur != null && depth < 4) {
            if (try { cur.isClickable } catch (e: Exception) { false }) return true
            cur = try { cur.parent } catch (e: Exception) { null }
            depth++
        }
        return false
    }

    fun hasAnyText(hints: List<String>): Boolean {
        val all = walk(root())
        for (n in all) {
            val l = label(n).lowercase()
            if (l.isBlank()) continue
            for (h in hints) if (l.contains(h.lowercase())) return true
        }
        return false
    }

    /** نص الشاشة كله من غير شريط الحالة وشريط الكتابة تحت. */
    fun screenText(): String {
        val all = walk(root())
        val rects = all.mapNotNull { n -> bounds(n)?.let { r -> Pair(n, r) } }
        if (rects.isEmpty()) return ""
        val maxBottom = rects.maxOf { it.second.bottom }.coerceAtLeast(1)
        val sb = StringBuilder()
        for ((n, r) in rects) {
            val l = label(n)
            if (l.isBlank()) continue
            if (r.top > maxBottom * 0.82) continue      // شريط الكتابة تحت
            if (r.bottom < maxBottom * 0.06) continue   // شريط الحالة فوق
            sb.append(l).append('\n')
        }
        return sb.toString().trim()
    }

    /** رد الموديل: أطول الكتل النصية اللي مش واجهة. */
    fun replyText(): String {
        val all = walk(root())
        val rects = all.mapNotNull { n -> bounds(n)?.let { r -> Triple(n, r, label(n)) } }
        if (rects.isEmpty()) return ""
        val maxBottom = rects.maxOf { it.second.bottom }.coerceAtLeast(1)
        val kept = rects.filter { (_, r, l) ->
            l.isNotBlank() && r.top <= maxBottom * 0.82 && r.bottom >= maxBottom * 0.06 && !isChrome(l)
        }.sortedBy { it.second.top }
        if (kept.isEmpty()) return ""
        val long = kept.filter { it.third.length >= 24 || it.third.contains("\n") }
        val picked = if (long.isNotEmpty()) long else kept.takeLast(4)
        return picked.joinToString("\n") { it.third }.trim()
    }

    private fun isChrome(text: String): Boolean {
        val t = text.trim()
        if (t.length > 40) return false
        return chrome.any { c -> t.equals(c, ignoreCase = true) }
    }

    fun generating(): Boolean = hasAnyText(generatingHints)

    /** تفريغ الشجرة للنصوص، للشاشة التشخيصية. */
    fun dump(): String {
        val sb = StringBuilder()
        val all = walk(root(), 1200)
        if (all.isEmpty()) return "مفيش شجرة مقروءة. الخدمة شغالة؟"
        for (n in all) {
            val b = bounds(n)
            val flags = StringBuilder()
            if (try { n.isClickable } catch (e: Exception) { false }) flags.append("CLICK ")
            if (isEditable(n)) flags.append("EDIT ")
            if (try { n.isScrollable } catch (e: Exception) { false }) flags.append("SCROLL ")
            val l = label(n)
            sb.append(n.className?.toString()?.substringAfterLast('.') ?: "?")
            if (flags.isNotEmpty()) sb.append(" [").append(flags.toString().trim()).append("]")
            if (b != null) sb.append(" (").append(b.left).append(",").append(b.top).append(",")
                .append(b.right).append(",").append(b.bottom).append(")")
            val id = try { n.viewIdResourceName } catch (e: Exception) { null }
            if (!id.isNullOrBlank()) sb.append(" #").append(id)
            if (l.isNotBlank()) sb.append("  \"").append(l.replace("\n", "\\n").take(200)).append("\"")
            sb.append('\n')
        }
        return sb.toString()
    }

    data class BrainTree(val text: String, val nodes: List<AccessibilityNodeInfo>)

    /** شجرة مرقّمة صغيرة تتناسب مع موديل 1.5B: العناصر اللي ينفع تتلمس أو تتكتب فيها أو ليها نص. */
    fun brainTree(): BrainTree {
        val all = walk(root(), 2000)
        val picked = ArrayList<AccessibilityNodeInfo>()
        for (n in all) {
            val l = label(n)
            val clickable = try { n.isClickable } catch (e: Exception) { false }
            val scrollable = try { n.isScrollable } catch (e: Exception) { false }
            if (!(isEditable(n) || clickable || scrollable || l.isNotBlank())) continue
            picked.add(n)
            if (picked.size >= 70) break
        }
        val sb = StringBuilder()
        picked.forEachIndexed { i, n ->
            val flags = StringBuilder()
            if (isEditable(n)) flags.append("WRITE ")
            if (try { n.isClickable } catch (e: Exception) { false }) flags.append("TAP ")
            if (try { n.isScrollable } catch (e: Exception) { false }) flags.append("SCROLL ")
            val l = label(n).replace("\n", " ").take(70)
            sb.append(i).append(": ")
            if (flags.isNotEmpty()) sb.append("[").append(flags.toString().trim()).append("] ")
            sb.append(if (l.isBlank()) "(بدون نص)" else l)
            sb.append('\n')
        }
        return BrainTree(sb.toString(), picked)
    }
}
