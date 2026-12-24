package com.moaz.fareek

import org.json.JSONObject

/** تنضيف رد الموديل: Qwen3 بيطلّع بلوك تفكير قبل الجواب. */
object BrainText {

    // مكتوبة بـunicode escapes عشان مفيش أداة تبلع الأقواس
    const val OPEN_TAG = "\u003cthink\u003e"
    const val CLOSE_TAG = "\u003c/think\u003e"

    fun stripThinking(raw: String): String {
        var t = raw
        var guard = 0
        while (guard++ < 8) {
            val start = t.indexOf(OPEN_TAG)
            if (start < 0) break
            val end = t.indexOf(CLOSE_TAG, start)
            if (end < 0) {
                t = t.substring(0, start)
                break
            }
            t = t.removeRange(start, end + CLOSE_TAG.length)
        }
        return t.trim()
    }

    /** أول JSON object في النص، أو null. */
    fun firstJson(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return raw.substring(start, end + 1)
    }
}

/** خطوة واحدة من الدماغ المحلي. */
data class BrainAction(val type: String, val node: Int, val text: String, val reason: String)

/**
 * بيفك JSON الخطوة بصرامة: أي حاجة غير الخمس أشكال المسموحة بترفض،
 * وأي JSON مش سليم بيرجّع null.
 */
object ActionParser {

    val allowed = setOf("TAP", "SET_TEXT", "WAIT", "DONE", "FAIL")

    fun parse(raw: String): BrainAction? {
        if (raw.isBlank()) return null
        val body = BrainText.firstJson(BrainText.stripThinking(raw)) ?: return null
        val json = try {
            JSONObject(body)
        } catch (e: Exception) {
            return null
        }
        val type = json.optString("action", "").trim().uppercase()
        if (type !in allowed) return null
        val node = if (json.has("node")) json.optInt("node", -1) else -1
        val text = json.optString("text", "")
        val reason = json.optString("reason", "")
        if (type == "TAP" || type == "SET_TEXT") {
            if (node < 0) return null
        }
        return BrainAction(type, node, text, reason)
    }
}

/** قواعد الحلقة، منفصلة عن الـEngine عشان تتختبر لوحدها. */
enum class LoopDecision { PASS, FIX, EXHAUSTED }

object LoopRules {
    fun afterReview(round: Int, maxRounds: Int, passed: Boolean): LoopDecision = when {
        passed -> LoopDecision.PASS
        round >= maxRounds -> LoopDecision.EXHAUSTED
        else -> LoopDecision.FIX
    }
}

/** قراية حكم المراجع من نصه. */
/** هل المراجع شايف إن الخطة نفسها غلط؟ */
object PlanVerdict {
    private val badRe = Regex("plan\\s*[:：]\\s*bad")

    fun bad(review: String): Boolean {
        val t = review.lowercase()
        if (badRe.containsMatchIn(t)) return true
        if (t.contains("الخطة: غلط") || t.contains("الخطة غلط")) return true
        return false
    }
}

object Verdict {
    private val passRe = Regex("verdict\\s*[:：]\\s*pass")
    private val failRe = Regex("verdict\\s*[:：]\\s*fail")

    fun passed(review: String): Boolean {
        val t = review.lowercase()
        if (passRe.containsMatchIn(t)) return true
        if (failRe.containsMatchIn(t)) return false
        if (t.contains("الحكم: ناجح")) return true
        if (t.contains("الحكم: فاشل")) return false
        return false
    }
}
