package com.moaz.fareek

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.sin

/**
 * شخصيات الوكلاء: كرتون، بس جسم إنسان حقيقي — راس ورقبة وكتفين وجذع،
 * دراعين بإيدين ورجلين بجزم. الوش فيه حواجب وعينين ومناخير وبؤ،
 * وكل وكيل ليه هدومه وشكله المختلف، ولون الدور بيظهر في الهدوم مش في الجلد.
 * كل الرسم على Canvas من دالة واحدة، فالفريم الثابت والحركة نفس الرسمة.
 */
enum class AgentRole { PLANNER, CODER, REVIEWER }
enum class AgentPose { IDLE, THINKING, TYPING, REVIEWING }

private val Skin = Color(0xFFE8B48A)
private val SkinShade = Color(0xFFC98F66)
private val Ink = Color(0xFF241A16)

private fun outfit(role: AgentRole): Triple<Color, Color, Color> = when (role) {
    // (اللون الأساسي للهدوم، لون أغمق للطي، لون الدور كلكنة)
    AgentRole.PLANNER -> Triple(Color(0xFF3B3550), Color(0xFF2A2539), Color(0xFFA855F7))
    AgentRole.CODER -> Triple(Color(0xFF2C4A7A), Color(0xFF1F3557), Color(0xFF3B82F6))
    AgentRole.REVIEWER -> Triple(Color(0xFF5A2530), Color(0xFF3F1A22), Color(0xFFB0334F))
}

@Composable
fun AgentFigure(
    role: AgentRole,
    pose: AgentPose,
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) { drawHuman(role, pose, phase) }
}

private fun DrawScope.drawHuman(role: AgentRole, pose: AgentPose, phase: Float) {
    val w = size.width
    val h = size.height
    val t = phase * 2f * PI.toFloat()
    val breath = sin(t) * 0.010f
    val (cloth, clothShade, accent) = outfit(role)

    fun p(x: Float, y: Float) = Offset(w * x, h * y)

    // هالة + ظل أرضي
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
            center = p(0.5f, 0.48f),
            radius = w * 0.42f
        ),
        radius = w * 0.42f,
        center = p(0.5f, 0.48f)
    )
    drawOval(
        color = Color.Black.copy(alpha = 0.32f),
        topLeft = Offset(w * 0.27f, h * 0.905f),
        size = Size(w * 0.46f, h * 0.030f)
    )

    val hipY = 0.615f
    val shoulderY = 0.375f + breath
    val headCy = 0.205f + breath
    val headRx = w * 0.098f
    val headRy = w * 0.118f

    // ================= الأرجل =================
    val legStroke = Stroke(width = w * 0.072f, cap = StrokeCap.Round)
    // بنطلون
    drawLine(clothShade, p(0.452f, hipY), p(0.435f, 0.855f), legStroke.width, StrokeCap.Round)
    drawLine(clothShade, p(0.548f, hipY), p(0.565f, 0.855f), legStroke.width, StrokeCap.Round)
    // جزم
    drawRoundRect(
        color = Ink,
        topLeft = Offset(w * 0.365f, h * 0.845f),
        size = Size(w * 0.135f, h * 0.050f),
        cornerRadius = CornerRadius(w * 0.025f)
    )
    drawRoundRect(
        color = Ink,
        topLeft = Offset(w * 0.500f, h * 0.845f),
        size = Size(w * 0.135f, h * 0.050f),
        cornerRadius = CornerRadius(w * 0.025f)
    )

    // ================= الجذع والهدوم =================
    val waistY = hipY - 0.005f
    val torso = Path().apply {
        moveTo(w * 0.315f, shoulderY)
        cubicTo(w * 0.300f, h * (shoulderY + 0.10f), w * 0.375f, h * (waistY - 0.02f), w * 0.395f, h * waistY)
        lineTo(w * 0.605f, h * waistY)
        cubicTo(w * 0.625f, h * (waistY - 0.02f), w * 0.700f, h * (shoulderY + 0.10f), w * 0.685f, h * shoulderY)
        cubicTo(w * 0.640f, h * (shoulderY - 0.020f), w * 0.360f, h * (shoulderY - 0.020f), w * 0.315f, h * shoulderY)
        close()
    }
    drawPath(
        torso,
        brush = Brush.verticalGradient(
            listOf(cloth, clothShade),
            startY = h * shoulderY,
            endY = h * waistY
        )
    )

    // تفاصيل الهدوم: شكل مختلف لكل دور
    when (role) {
        AgentRole.PLANNER -> {
            // بالطو مفتوح: خطين طويلين + قبة تحته
            drawLine(accent, p(0.44f, shoulderY + 0.02f), p(0.455f, waistY), w * 0.010f, StrokeCap.Round)
            drawLine(accent, p(0.56f, shoulderY + 0.02f), p(0.545f, waistY), w * 0.010f, StrokeCap.Round)
            drawPath(
                Path().apply {
                    moveTo(w * 0.455f, h * (shoulderY + 0.02f))
                    lineTo(w * 0.545f, h * (shoulderY + 0.02f))
                    lineTo(w * 0.5f, h * (shoulderY + 0.085f))
                    close()
                },
                color = Color(0xFFEFE6D8)
            )
        }
        AgentRole.CODER -> {
            // هودي: كابوشة ورا الرقبة + جيب قدام + خيطين
            drawRoundRect(
                color = clothShade,
                topLeft = Offset(w * 0.375f, h * (shoulderY - 0.035f)),
                size = Size(w * 0.25f, h * 0.075f),
                cornerRadius = CornerRadius(w * 0.05f)
            )
            drawLine(accent, p(0.47f, shoulderY + 0.02f), p(0.462f, shoulderY + 0.075f), w * 0.010f, StrokeCap.Round)
            drawLine(accent, p(0.53f, shoulderY + 0.02f), p(0.538f, shoulderY + 0.075f), w * 0.010f, StrokeCap.Round)
            drawRoundRect(
                color = clothShade,
                topLeft = Offset(w * 0.415f, h * (waistY - 0.055f)),
                size = Size(w * 0.17f, h * 0.045f),
                cornerRadius = CornerRadius(w * 0.02f)
            )
        }
        AgentRole.REVIEWER -> {
            // بليزر: ياقة على شكل V + كرافتة
            drawPath(
                Path().apply {
                    moveTo(w * 0.415f, h * (shoulderY + 0.01f))
                    lineTo(w * 0.5f, h * (shoulderY + 0.10f))
                    lineTo(w * 0.585f, h * (shoulderY + 0.01f))
                    close()
                },
                color = Color(0xFFEFE6D8)
            )
            drawPath(
                Path().apply {
                    moveTo(w * 0.5f, h * (shoulderY + 0.035f))
                    lineTo(w * 0.478f, h * (shoulderY + 0.085f))
                    lineTo(w * 0.5f, h * (shoulderY + 0.105f))
                    lineTo(w * 0.522f, h * (shoulderY + 0.085f))
                    close()
                },
                color = accent
            )
        }
    }

    // ================= الرقبة والراس =================
    drawRoundRect(
        color = SkinShade,
        topLeft = Offset(w * 0.465f, h * (shoulderY - 0.055f)),
        size = Size(w * 0.07f, h * 0.070f),
        cornerRadius = CornerRadius(w * 0.02f)
    )

    val headRect = Rect(
        left = w * 0.5f - headRx,
        top = headCy - headRy,
        right = w * 0.5f + headRx,
        bottom = headCy + headRy
    )
    // ودان
    drawOval(SkinShade, Offset(headRect.left - w * 0.012f, headCy - w * 0.028f), Size(w * 0.030f, w * 0.056f))
    drawOval(SkinShade, Offset(headRect.right - w * 0.018f, headCy - w * 0.028f), Size(w * 0.030f, w * 0.056f))
    // الراس
    drawOval(
        brush = Brush.radialGradient(
            listOf(Skin, SkinShade),
            center = Offset(headRect.left + headRx * 0.7f, headRect.top + headRy * 0.6f),
            radius = headRx * 2.2f
        ),
        topLeft = Offset(headRect.left, headRect.top),
        size = Size(headRx * 2f, headRy * 2f)
    )
    // شعر حسب الدور
    when (role) {
        AgentRole.PLANNER -> {
            // شعر مرتب مع غرة
            val hair = Path().apply {
                moveTo(headRect.left, headCy - headRy * 0.15f)
                cubicTo(
                    headRect.left + headRx * 0.2f, headRect.top - headRy * 0.30f,
                    headRect.right - headRx * 0.2f, headRect.top - headRy * 0.30f,
                    headRect.right, headCy - headRy * 0.25f
                )
                lineTo(headRect.right, headCy - headRy * 0.55f)
                cubicTo(
                    headRect.right - headRx * 0.4f, headRect.top - headRy * 0.05f,
                    headRect.left + headRx * 0.4f, headRect.top - headRy * 0.05f,
                    headRect.left, headCy - headRy * 0.5f
                )
                close()
            }
            drawPath(hair, Color(0xFF2E2430))
        }
        AgentRole.CODER -> {
            // كابوشة الهودي على الراس
            drawArc(
                color = clothShade,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(headRect.left - w * 0.020f, headRect.top - w * 0.020f),
                size = Size(headRx * 2f + w * 0.040f, headRy * 2f + w * 0.030f),
                style = Stroke(width = w * 0.030f, cap = StrokeCap.Round)
            )
        }
        AgentRole.REVIEWER -> {
            // شعر قصير
            drawArc(
                color = Color(0xFF3A2A22),
                startAngle = 185f,
                sweepAngle = 170f,
                useCenter = true,
                topLeft = Offset(headRect.left - w * 0.004f, headRect.top - w * 0.006f),
                size = Size(headRx * 2f + w * 0.008f, headRy * 1.25f)
            )
        }
    }

    // ================= الوش: حواجب، عينين، مناخير، بؤ =================
    val eyeY = headCy + headRy * 0.05f
    val eyeDx = headRx * 0.40f
    val blink = if (phase > 0.88f) ((phase - 0.88f) / 0.12f) else 0f
    val open = 1f - blink

    listOf(-1f, 1f).forEach { side ->
        val cx = w * 0.5f + side * eyeDx
        // بياض العين
        drawOval(
            color = Color(0xFFFDFBF7),
            topLeft = Offset(cx - headRx * 0.20f, eyeY - headRy * 0.13f * open),
            size = Size(headRx * 0.40f, headRy * 0.26f * open.coerceAtLeast(0.10f))
        )
        // البؤبؤ
        if (open > 0.35f) {
            drawCircle(
                color = Ink,
                radius = headRx * 0.085f,
                center = Offset(cx + side * headRx * 0.02f, eyeY)
            )
        }
        // الحاجب
        drawLine(
            color = Color(0xFF2E2430),
            start = Offset(cx - headRx * 0.22f, eyeY - headRy * 0.30f),
            end = Offset(cx + headRx * 0.22f, eyeY - headRy * 0.34f),
            strokeWidth = w * 0.011f,
            cap = StrokeCap.Round
        )
    }
    // المناخير
    drawLine(
        color = SkinShade,
        start = Offset(w * 0.5f, eyeY + headRy * 0.18f),
        end = Offset(w * 0.5f - headRx * 0.05f, eyeY + headRy * 0.34f),
        strokeWidth = w * 0.008f,
        cap = StrokeCap.Round
    )
    // البؤ
    val mouth = when (pose) {
        AgentPose.THINKING -> -0.02f
        AgentPose.TYPING -> 0.04f
        else -> 0.02f
    }
    drawArc(
        color = Ink.copy(alpha = 0.85f),
        startAngle = 10f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(w * 0.5f - headRx * 0.30f, eyeY + headRy * 0.38f - headRy * mouth),
        size = Size(headRx * 0.60f, headRy * 0.30f),
        style = Stroke(width = w * 0.009f, cap = StrokeCap.Round)
    )

    // ================= الدراعات والإيدين =================
    val armStroke = Stroke(width = w * 0.062f, cap = StrokeCap.Round)
    val shoulderL = p(0.325f, shoulderY + 0.020f)
    val shoulderR = p(0.675f, shoulderY + 0.020f)
    // كم الهدوم
    val sleeve = Stroke(width = w * 0.070f, cap = StrokeCap.Round)

    fun hand(at: Offset) {
        drawCircle(Skin, w * 0.036f, at)
        drawCircle(SkinShade, w * 0.036f, at, style = Stroke(w * 0.004f))
    }

    when (pose) {
        AgentPose.IDLE -> {
            val sway = sin(t) * 0.010f
            drawLine(cloth, shoulderL, p(0.285f, 0.520f + sway), sleeve.width, StrokeCap.Round)
            drawLine(cloth, shoulderR, p(0.715f, 0.520f - sway), sleeve.width, StrokeCap.Round)
            drawLine(Skin, p(0.285f, 0.520f + sway), p(0.300f, 0.615f + sway), armStroke.width, StrokeCap.Round)
            drawLine(Skin, p(0.715f, 0.520f - sway), p(0.700f, 0.615f - sway), armStroke.width, StrokeCap.Round)
            hand(p(0.302f, 0.632f + sway))
            hand(p(0.698f, 0.632f - sway))
        }
        AgentPose.THINKING -> {
            // إيد يمين عند الدقن، وشمال على الوسط
            drawLine(cloth, shoulderR, p(0.715f, 0.510f), sleeve.width, StrokeCap.Round)
            drawLine(Skin, p(0.715f, 0.510f), p(0.640f, 0.335f + breath), armStroke.width, StrokeCap.Round)
            hand(p(0.632f, 0.318f + breath))
            drawLine(cloth, shoulderL, p(0.290f, 0.515f), sleeve.width, StrokeCap.Round)
            drawLine(Skin, p(0.290f, 0.515f), p(0.420f, 0.585f), armStroke.width, StrokeCap.Round)
            hand(p(0.432f, 0.590f))
        }
        AgentPose.TYPING -> {
            val tapL = sin(t * 3f) * 0.010f
            val tapR = sin(t * 3f + PI.toFloat()) * 0.010f
            drawLine(cloth, shoulderL, p(0.300f, 0.500f), sleeve.width, StrokeCap.Round)
            drawLine(Skin, p(0.300f, 0.500f), p(0.385f, 0.600f + tapL), armStroke.width, StrokeCap.Round)
            hand(p(0.398f, 0.607f + tapL))
            drawLine(cloth, shoulderR, p(0.700f, 0.500f), sleeve.width, StrokeCap.Round)
            drawLine(Skin, p(0.700f, 0.500f), p(0.615f, 0.600f + tapR), armStroke.width, StrokeCap.Round)
            hand(p(0.602f, 0.607f + tapR))
        }
        AgentPose.REVIEWING -> {
            drawLine(cloth, shoulderL, p(0.305f, 0.505f), sleeve.width, StrokeCap.Round)
            drawLine(cloth, shoulderR, p(0.695f, 0.505f), sleeve.width, StrokeCap.Round)
            drawLine(Skin, p(0.305f, 0.505f), p(0.420f, 0.560f), armStroke.width, StrokeCap.Round)
            drawLine(Skin, p(0.695f, 0.505f), p(0.580f, 0.560f), armStroke.width, StrokeCap.Round)
            hand(p(0.432f, 0.565f))
            hand(p(0.568f, 0.565f))
            // ورقة
            drawRoundRect(
                color = Color(0xFFF3EADB),
                topLeft = Offset(w * 0.415f, h * 0.470f),
                size = Size(w * 0.170f, h * 0.110f),
                cornerRadius = CornerRadius(w * 0.012f)
            )
            repeat(4) { i ->
                drawLine(
                    color = Color(0xFF7A6A58),
                    start = Offset(w * 0.440f, h * (0.500f + i * 0.020f)),
                    end = Offset(w * 0.560f, h * (0.500f + i * 0.020f)),
                    strokeWidth = w * 0.007f
                )
            }
        }
    }

    // كلكنة الدور: شارة صغيرة على الصدر
    drawCircle(accent, w * 0.018f, p(0.5f, waistY - 0.030f))
}
