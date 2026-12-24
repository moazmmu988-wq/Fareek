package com.moaz.fareek

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.sin

/**
 * شخصيات الوكلاء: جسم كامل (راس، دراعات، رجلين) مش أيقونات.
 * كل وكيل ليه لونه وطابع مختلف، والحركة بتتغير حسب الدور:
 * تنفّس في الوقوف، إيد على الدقن في التخطيط، ضرب على الكيبورد في الكتابة،
 * وقراءة في المراجعة. phase من 0 لـ1 بيلف مع الوقت، فالفريم ثابت في السكرين شوت.
 */
enum class AgentRole { PLANNER, CODER, REVIEWER }
enum class AgentPose { IDLE, THINKING, TYPING, REVIEWING }

private data class Skin(val main: Color, val shade: Color, val glow: Color)

private fun skinOf(role: AgentRole): Skin = when (role) {
    AgentRole.PLANNER -> Skin(Color(0xFFA855F7), Color(0xFF6D28D9), Color(0x66A855F7))
    AgentRole.CODER -> Skin(Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0x663B82F6))
    AgentRole.REVIEWER -> Skin(Color(0xFFB0334F), Color(0xFF7A1230), Color(0x66B0334F))
}

@Composable
fun AgentFigure(
    role: AgentRole,
    pose: AgentPose,
    phase: Float,
    modifier: Modifier = Modifier
) {
    val skin = skinOf(role)
    Canvas(modifier) { drawAgent(skin, role, pose, phase) }
}

private fun DrawScope.drawAgent(skin: Skin, role: AgentRole, pose: AgentPose, phase: Float) {
    val w = size.width
    val h = size.height
    val t = phase * 2f * PI.toFloat()
    val breath = sin(t) * 0.012f          // تنفّس: بيكبر ويصغر بسيط
    val sway = sin(t * 0.5f) * 0.008f

    fun p(x: Float, y: Float) = Offset(w * x, h * (y + sway * 0.3f))

    val limb = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
    val legStroke = Stroke(width = w * 0.065f, cap = StrokeCap.Round)

    // هالة خفيفة حوالين الشخصية
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(skin.glow, Color.Transparent),
            center = p(0.5f, 0.45f),
            radius = w * 0.46f
        ),
        radius = w * 0.46f,
        center = p(0.5f, 0.45f)
    )

    // ظل تحت الأرجل
    drawOval(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(w * 0.28f, h * 0.90f),
        size = Size(w * 0.44f, h * 0.035f)
    )

    // الرجلين
    val hipY = 0.62f + breath
    drawLine(skin.shade, p(0.44f, hipY), p(0.40f, 0.90f), legStroke.width, StrokeCap.Round)
    drawLine(skin.shade, p(0.56f, hipY), p(0.60f, 0.90f), legStroke.width, StrokeCap.Round)
    // أقدام
    drawLine(skin.main, p(0.40f, 0.90f), p(0.34f, 0.905f), legStroke.width, StrokeCap.Round)
    drawLine(skin.main, p(0.60f, 0.90f), p(0.66f, 0.905f), legStroke.width, StrokeCap.Round)

    // الجسم
    val torsoTop = 0.34f + breath
    val torsoH = 0.29f - breath
    // صدر واسع + وسط أضيق: شكل جسم مش بالونة
    val shoulderY = h * (torsoTop + 0.035f)
    val waistY = h * (torsoTop + torsoH - 0.03f)
    val torso = Path().apply {
        moveTo(w * 0.355f, shoulderY)
        cubicTo(w * 0.355f, h * torsoTop, w * 0.645f, h * torsoTop, w * 0.645f, shoulderY)
        lineTo(w * 0.588f, waistY)
        cubicTo(w * 0.588f, h * (torsoTop + torsoH), w * 0.412f, h * (torsoTop + torsoH), w * 0.412f, waistY)
        close()
    }
    drawPath(
        torso,
        brush = Brush.verticalGradient(
            listOf(skin.main, skin.shade),
            startY = h * torsoTop,
            endY = h * (torsoTop + torsoH)
        )
    )
    // لمعة على الصدر
    drawCircle(
        color = Color.White.copy(alpha = 0.22f),
        radius = w * 0.055f,
        center = p(0.5f, torsoTop + 0.10f)
    )

    // الرقبة
    drawLine(skin.shade, p(0.5f, 0.32f + breath), p(0.5f, torsoTop + 0.01f), w * 0.05f, StrokeCap.Round)

    // الراس
    val headC = p(0.5f, 0.21f + breath)
    val headR = w * 0.125f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(skin.main, skin.shade),
            center = Offset(headC.x - headR * 0.3f, headC.y - headR * 0.35f),
            radius = headR * 1.6f
        ),
        radius = headR,
        center = headC
    )

    // العينين: بترمش كل دورة
    val blink = if (phase > 0.86f) ((phase - 0.86f) / 0.14f) else 0f
    val eyeH = headR * 0.30f * (1f - blink)
    val eyeW = headR * 0.20f
    listOf(0.42f, 0.58f).forEach { fx ->
        drawOval(
            color = Color(0xFF0B0B10),
            topLeft = Offset(w * fx - eyeW / 2f, headC.y - eyeH / 2f),
            size = Size(eyeW, eyeH.coerceAtLeast(w * 0.004f))
        )
    }

    // تفاصيل حسب الدور: هوائي للمخطط، شاشة للمبرمج، نظارة للمراجع
    when (role) {
        AgentRole.PLANNER -> {
            drawLine(skin.main, Offset(headC.x, headC.y - headR), Offset(headC.x + headR * 0.35f, headC.y - headR * 1.7f), w * 0.018f, StrokeCap.Round)
            drawCircle(skin.main, w * 0.022f, Offset(headC.x + headR * 0.35f, headC.y - headR * 1.75f))
        }
        AgentRole.CODER -> {
            drawRoundRect(
                color = Color(0xFF0B0B10).copy(alpha = 0.55f),
                topLeft = Offset(headC.x - headR * 0.72f, headC.y - headR * 0.34f),
                size = Size(headR * 1.44f, headR * 0.62f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(headR * 0.2f)
            )
            drawLine(skin.glow, Offset(headC.x - headR * 0.5f, headC.y - headR * 0.05f), Offset(headC.x - headR * 0.2f, headC.y - headR * 0.05f), w * 0.010f)
            drawLine(skin.glow, Offset(headC.x + headR * 0.1f, headC.y - headR * 0.05f), Offset(headC.x + headR * 0.5f, headC.y - headR * 0.05f), w * 0.010f)
        }
        AgentRole.REVIEWER -> {
            drawCircle(Color(0xFF0B0B10), headR * 0.34f, Offset(headC.x - headR * 0.38f, headC.y), style = Stroke(w * 0.012f))
            drawCircle(Color(0xFF0B0B10), headR * 0.34f, Offset(headC.x + headR * 0.38f, headC.y), style = Stroke(w * 0.012f))
            drawLine(Color(0xFF0B0B10), Offset(headC.x - headR * 0.06f, headC.y), Offset(headC.x + headR * 0.06f, headC.y), w * 0.010f)
        }
    }

    // الدراعات: الوضع بيتحدد حسب الpose
    val shoulderL = p(0.35f, 0.37f + breath)
    val shoulderR = p(0.65f, 0.37f + breath)
    when (pose) {
        AgentPose.IDLE -> {
            val swing = sin(t) * 0.012f
            drawLine(skin.main, shoulderL, p(0.28f, 0.56f + swing), limb.width, StrokeCap.Round)
            drawLine(skin.main, p(0.28f, 0.56f + swing), p(0.30f, 0.66f + swing), limb.width, StrokeCap.Round)
            drawLine(skin.main, shoulderR, p(0.72f, 0.56f - swing), limb.width, StrokeCap.Round)
            drawLine(skin.main, p(0.72f, 0.56f - swing), p(0.70f, 0.66f - swing), limb.width, StrokeCap.Round)
        }
        AgentPose.THINKING -> {
            // الإيد اليمين على الدقن، والشمال مسنودة على الوسط
            drawLine(skin.main, shoulderR, p(0.72f, 0.52f), limb.width, StrokeCap.Round)
            drawLine(skin.main, p(0.72f, 0.52f), p(0.665f, 0.345f + breath), limb.width, StrokeCap.Round)
            drawCircle(skin.main, w * 0.038f, p(0.655f, 0.325f + breath))
            drawLine(skin.main, shoulderL, p(0.30f, 0.55f), limb.width, StrokeCap.Round)
            drawLine(skin.main, p(0.30f, 0.55f), p(0.40f, 0.62f), limb.width, StrokeCap.Round)
        }
        AgentPose.TYPING -> {
            val tapL = sin(t * 3f) * 0.012f
            val tapR = sin(t * 3f + PI.toFloat()) * 0.012f
            drawLine(skin.main, shoulderL, p(0.30f, 0.52f), limb.width, StrokeCap.Round)
            drawLine(skin.main, p(0.30f, 0.52f), p(0.38f, 0.62f + tapL), limb.width, StrokeCap.Round)
            drawLine(skin.main, shoulderR, p(0.70f, 0.52f), limb.width, StrokeCap.Round)
            drawLine(skin.main, p(0.70f, 0.52f), p(0.62f, 0.62f + tapR), limb.width, StrokeCap.Round)
        }
        AgentPose.REVIEWING -> {
            // حامل ورقة قدامه
            drawLine(skin.main, shoulderL, p(0.32f, 0.50f), limb.width, StrokeCap.Round)
            drawLine(skin.main, shoulderR, p(0.68f, 0.50f), limb.width, StrokeCap.Round)
            drawLine(skin.main, p(0.32f, 0.50f), p(0.42f, 0.56f), limb.width, StrokeCap.Round)
            drawLine(skin.main, p(0.68f, 0.50f), p(0.58f, 0.56f), limb.width, StrokeCap.Round)
            rotate(4f, pivot = p(0.5f, 0.50f)) {
                drawRoundRect(
                    color = Color(0xFFF0E8DA).copy(alpha = 0.9f),
                    topLeft = p(0.40f, 0.44f),
                    size = Size(w * 0.20f, h * 0.13f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.012f)
                )
                repeat(4) { i ->
                    drawLine(
                        color = Color(0xFF5B6478),
                        start = p(0.43f, 0.47f + i * 0.022f),
                        end = p(0.57f, 0.47f + i * 0.022f),
                        strokeWidth = w * 0.008f
                    )
                }
            }
        }
    }
}
