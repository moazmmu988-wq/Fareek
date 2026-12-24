package com.moaz.fareek

import android.content.Context
import kotlinx.coroutines.delay

/**
 * لما الدماغ المحلي يكون شغال، هو اللي بيختار الخطوات بدل التخمين الثابت.
 * كل خطوة: TAP أو SET_TEXT أو WAIT أو DONE أو FAIL، وأي حاجة تانية بترفض.
 */
object BrainNavigator {

    private val allowed = setOf("TAP", "SET_TEXT", "WAIT", "DONE", "FAIL")

    suspend fun run(
        ctx: Context,
        goal: String,
        promptText: String,
        log: (String) -> Unit,
        maxSteps: Int = 18
    ) {
        if (!LocalBrain.isReady(ctx)) throw AdapterException("الدماغ المحلي مش جاهز.")
        val history = ArrayList<String>()
        var lastKey = ""
        var repeats = 0

        for (step in 1..maxSteps) {
            val tree = Nodes.brainTree()
            if (tree.nodes.isEmpty()) throw AdapterException("مفيش شجرة شاشة مقروءة. الخدمة شغالة؟")

            val json = LocalBrain.decide(goal, tree.text, history)
                ?: throw AdapterException("الدماغ المحلي مردّش JSON مفهوم. جرّب تقفله وتشتغل بالطريقة العادية.")

            val action = json.optString("action", "").uppercase()
            if (action !in allowed) {
                throw AdapterException("الدماغ طلب خطوة مش مسموحة: «$action». وقفت.")
            }
            val nodeIdx = if (json.has("node")) json.optInt("node", -1) else -1

            val sp = LocalBrain.state.value
            val speed = if (sp.lastMillis > 0) String.format(java.util.Locale.US, " • %d مللي، %.1f توكن/ث", sp.lastMillis, sp.tokPerSec) else ""
            val key = "$action:$nodeIdx"
            if (key == lastKey) repeats++ else {
                repeats = 0
                lastKey = key
            }
            if (repeats >= 3) throw AdapterException("الدماغ بيكرر نفس الخطوة ($action #$nodeIdx) 3 مرات. وقفت.")

            when (action) {
                "TAP" -> {
                    val node = tree.nodes.getOrNull(nodeIdx)
                        ?: throw AdapterException("الدماغ طلب TAP على عنصر مش موجود (#$nodeIdx).")
                    val ok = Nodes.click(node)
                    log("دماغ [$step]: TAP #$nodeIdx ${if (ok) "✓" else "✗"}$speed")
                }
                "SET_TEXT" -> {
                    val node = tree.nodes.getOrNull(nodeIdx)
                        ?: throw AdapterException("الدماغ طلب SET_TEXT على عنصر مش موجود (#$nodeIdx).")
                    val text = json.optString("text", "")
                    val value = if (text == "@PROMPT") promptText else text
                    val ok = Nodes.setText(node, value)
                    log("دماغ [$step]: SET_TEXT #$nodeIdx (${value.length} حرف) ${if (ok) "✓" else "✗"}$speed")
                    delay(400)
                }
                "WAIT" -> {
                    log("دماغ [$step]: WAIT$speed")
                    delay(1200)
                }
                "DONE" -> {
                    log("دماغ [$step]: DONE — خلّص$speed")
                    return
                }
                "FAIL" -> {
                    val reason = json.optString("reason", "مفيش سبب")
                    throw AdapterException("الدماغ وقف: $reason")
                }
            }
            history.add("$action${if (nodeIdx >= 0) "#$nodeIdx" else ""}")
            delay(700)
        }
        throw AdapterException("الدماغ وصل لـ$maxSteps خطوة وما خلّصش. وقفت.")
    }
}
