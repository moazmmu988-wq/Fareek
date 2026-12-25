package com.moaz.fareek

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.sin

/**
 * شخصيات الوكلاء: رسم فلات فيكتور لإنسان كرتوني — مش روبوت ومش أيقونة.
 * الجسم مبني على وحدة واحدة (عرض الرسمة) عشان النسب تفضل صح في أي مقاس:
 * راس، رقبة، كتفين، جذع بوسط، دراعين بمرفق وإيد، رجلين بفخذ وساق وجزمة.
 * الوش فيه حواجب وعينين ومناخير وبؤ، والهدوم هي اللي بتفرّق الوكلاء عن بعض.
 */
enum class AgentRole { PLANNER, CODER, REVIEWER }
enum class AgentPose { IDLE, THINKING, TYPING, REVIEWING }

private val Skin = Color(0xFFD7A57C)
private val SkinShade = Color(0xFFB9855E)
private val Ink = Color(0xFF2A2422)
private val Shirt = Color(0xFFE9E1D2)

private fun outfit(role: AgentRole): Triple<Color, Color, Color> = when (role) {
    AgentRole.PLANNER -> Triple(Color(0xFF454054), Color(0xFF322E3D), Color(0xFF8B7BB8))
    AgentRole.CODER -> Triple(Color(0xFF33465E), Color(0xFF26374A), Color(0xFF6E8FB8))
    AgentRole.REVIEWER -> Triple(Color(0xFF5A3A3E), Color(0xFF432B2E), Color(0xFF9C5F6B))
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
    val u = size.width                                   // وحدة القياس
    val top = (size.height - 0.90f * u) / 2f              // بداية الرسمة رأسياً
    val t = phase * 2f * PI.toFloat()
    val breath = sin(t) * 0.006f * u                      // تنفّس: حركة صغيرة في الكتف
    val (cloth, clothDark, accent) = outfit(role)
    val line = Stroke(width = u * 0.008f, cap = StrokeCap.Round)

    fun pt(x: Float, y: Float) = Offset(u * x, top + u * y)

    // ظل أرضي مسطّح
    drawOval(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(u * 0.30f, top + u * 0.855f),
        size = Size(u * 0.40f, u * 0.030f)
    )

    // ============ الأرجل ============
    val hipL = pt(0.443f, 0.470f)
    val hipR = pt(0.557f, 0.470f)
    val kneeL = pt(0.432f, 0.655f)
    val kneeR = pt(0.568f, 0.655f)
    val ankleL = pt(0.428f, 0.812f)
    val ankleR = pt(0.572f, 0.812f)
    drawLine(clothDark, hipL, kneeL, u * 0.075f, StrokeCap.Round)
    drawLine(clothDark, hipR, kneeR, u * 0.075f, StrokeCap.Round)
    drawLine(clothDark, kneeL, ankleL, u * 0.062f, StrokeCap.Round)
    drawLine(clothDark, kneeR, ankleR, u * 0.062f, StrokeCap.Round)
    // جزم
    drawRoundRect(
        color = Ink,
        topLeft = Offset(u * 0.372f, top + u * 0.800f),
        size = Size(u * 0.120f, u * 0.048f),
        cornerRadius = CornerRadius(u * 0.022f)
    )
    drawRoundRect(
        color = Ink,
        topLeft = Offset(u * 0.508f, top + u * 0.800f),
        size = Size(u * 0.120f, u * 0.048f),
        cornerRadius = CornerRadius(u * 0.022f)
    )

    // ============ الجذع ============
    val shoulderY = 0.262f + breath / u
    val waistY = 0.470f
    val torso = Path().apply {
        moveTo(u * 0.368f, top + u * shoulderY)
        cubicTo(
            u * 0.368f, top + u * (shoulderY - 0.016f),
            u * 0.632f, top + u * (shoulderY - 0.016f),
            u * 0.632f, top + u * shoulderY
        )
        cubicTo(
            u * 0.620f, top + u * 0.360f,
            u * 0.606f, top + u * 0.430f,
            u * 0.596f, top + u * waistY
        )
        lineTo(u * 0.400f, top + u * waistY)
        cubicTo(
            u * 0.394f, top + u * 0.430f,
            u * 0.380f, top + u * 0.360f,
            u * 0.368f, top + u * shoulderY
        )
        close()
    }
    drawPath(torso, color = cloth)
    drawPath(torso, color = Ink, style = line)

    // ============ هدوم كل دور ============
    when (role) {
        AgentRole.PLANNER -> {
            // قميص أبيض في فتحة البالطو + خطين ياقة
            drawPath(
                Path().apply {
                    moveTo(u * 0.470f, top + u * (shoulderY + 0.004f))
                    lineTo(u * 0.530f, top + u * (shoulderY + 0.004f))
                    lineTo(u * 0.500f, top + u * 0.396f)
                    close()
                },
                color = Shirt
            )
            drawLine(accent, pt(0.470f, shoulderY + 0.004f), pt(0.500f, 0.396f), u * 0.009f, StrokeCap.Round)
            drawLine(accent, pt(0.530f, shoulderY + 0.004f), pt(0.500f, 0.396f), u * 0.009f, StrokeCap.Round)
        }
        AgentRole.CODER -> {
            // كابوشة الهودي ورا الرقبة
            drawArc(
                color = clothDark,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = true,
                topLeft = Offset(u * 0.395f, top + u * 0.185f),
                size = Size(u * 0.210f, u * 0.140f)
            )
            // خيطين
            drawLine(accent, pt(0.478f, 0.290f), pt(0.474f, 0.352f), u * 0.008f, StrokeCap.Round)
            drawLine(accent, pt(0.522f, 0.290f), pt(0.526f, 0.352f), u * 0.008f, StrokeCap.Round)
            // جيب قدام
            drawRoundRect(
                color = clothDark,
                topLeft = Offset(u * 0.420f, top + u * 0.395f),
                size = Size(u * 0.160f, u * 0.055f),
                cornerRadius = CornerRadius(u * 0.018f)
            )
        }
        AgentRole.REVIEWER -> {
            // قميص + كرافتة
            drawPath(
                Path().apply {
                    moveTo(u * 0.452f, top + u * (shoulderY + 0.004f))
                    lineTo(u * 0.548f, top + u * (shoulderY + 0.004f))
                    lineTo(u * 0.500f, top + u * 0.400f)
                    close()
                },
                color = Shirt
            )
            drawPath(
                Path().apply {
                    moveTo(u * 0.500f, top + u * 0.292f)
                    lineTo(u * 0.478f, top + u * 0.330f)
                    lineTo(u * 0.500f, top + u * 0.390f)
                    lineTo(u * 0.522f, top + u * 0.330f)
                    close()
                },
                color = accent
            )
            // ياقة البليزر
            drawLine(Ink, pt(0.452f, shoulderY + 0.004f), pt(0.500f, 0.400f), u * 0.007f, StrokeCap.Round)
            drawLine(Ink, pt(0.548f, shoulderY + 0.004f), pt(0.500f, 0.400f), u * 0.007f, StrokeCap.Round)
        }
    }

    // حزام عند الوسط
    drawRoundRect(
        color = accent.copy(alpha = 0.75f),
        topLeft = Offset(u * 0.398f, top + u * 0.456f),
        size = Size(u * 0.204f, u * 0.018f),
        cornerRadius = CornerRadius(u * 0.005f)
    )

    // ============ الرقبة ============
    drawRoundRect(
        color = SkinShade,
        topLeft = Offset(u * 0.470f, top + u * 0.196f),
        size = Size(u * 0.060f, u * 0.075f),
        cornerRadius = CornerRadius(u * 0.018f)
    )

    // ============ الدراعات ============
    val shoulderL = pt(0.382f, shoulderY + 0.016f)
    val shoulderR = pt(0.618f, shoulderY + 0.016f)

    fun arm(from: Offset, elbow: Offset, hand: Offset) {
        drawLine(Ink, from, elbow, u * 0.070f, StrokeCap.Round)            // حد الكم
        drawLine(cloth, from, elbow, u * 0.056f, StrokeCap.Round)          // كم
        drawLine(Skin, elbow, hand, u * 0.048f, StrokeCap.Round)           // دراع
        // كف + إبهام + لمحة صوابع، عشان الدراع تنتهي بإيد مش قرص
        val dx = hand.x - elbow.x
        val dy = hand.y - elbow.y
        val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / len
        val uy = dy / len
        val palm = Offset(hand.x + ux * u * 0.012f, hand.y + uy * u * 0.012f)
        drawOval(
            Skin,
            topLeft = Offset(palm.x - u * 0.030f, palm.y - u * 0.026f),
            size = Size(u * 0.060f, u * 0.052f)
        )
        // إبهام على الجنب
        drawLine(
            Skin,
            start = Offset(palm.x - uy * u * 0.026f, palm.y + ux * u * 0.026f),
            end = Offset(palm.x - uy * u * 0.040f + ux * u * 0.016f, palm.y + ux * u * 0.040f + uy * u * 0.016f),
            strokeWidth = u * 0.020f,
            cap = StrokeCap.Round
        )
        // صوابع: تلات خطوط قصيرة على حرف الكف
        repeat(3) { i ->
            val off = (i - 1) * u * 0.016f
            drawLine(
                Skin,
                start = Offset(palm.x + ux * u * 0.014f - uy * off, palm.y + uy * u * 0.014f + ux * off),
                end = Offset(palm.x + ux * u * 0.028f - uy * off, palm.y + uy * u * 0.028f + ux * off),
                strokeWidth = u * 0.012f,
                cap = StrokeCap.Round
            )
        }
        // حد خفيف حوالين الكف
        drawOval(
            Ink,
            topLeft = Offset(palm.x - u * 0.030f, palm.y - u * 0.026f),
            size = Size(u * 0.060f, u * 0.052f),
            style = Stroke(u * 0.006f)
        )
    }

    when (pose) {
        AgentPose.IDLE -> {
            val sway = sin(t) * 0.006f
            arm(shoulderL, pt(0.330f, 0.392f + sway), pt(0.322f, 0.478f + sway))
            arm(shoulderR, pt(0.670f, 0.392f - sway), pt(0.678f, 0.478f - sway))
        }
        AgentPose.THINKING -> {
            // يمين: مرفق لتحت وإيد عند الدقن. شمال: مسنودة على الوسط.
            arm(shoulderR, pt(0.690f, 0.368f), pt(0.566f, 0.262f + breath / u))
            arm(shoulderL, pt(0.322f, 0.392f), pt(0.432f, 0.436f))
        }
        AgentPose.TYPING -> {
            val tap = sin(t * 3f) * 0.008f
            val tap2 = sin(t * 3f + PI.toFloat()) * 0.008f
            // كيبورد صغير تحت الإيدين عشان الوضع يبان كتابة
            drawRoundRect(
                color = Color(0xFF3A3F48),
                topLeft = Offset(u * 0.320f, top + u * 0.500f),
                size = Size(u * 0.360f, u * 0.070f),
                cornerRadius = CornerRadius(u * 0.012f)
            )
            drawRoundRect(
                color = Ink,
                topLeft = Offset(u * 0.320f, top + u * 0.500f),
                size = Size(u * 0.360f, u * 0.070f),
                cornerRadius = CornerRadius(u * 0.012f),
                style = Stroke(u * 0.006f)
            )
            repeat(3) { r ->
                drawLine(
                    color = Color(0xFF5B616B),
                    start = Offset(u * 0.335f, top + u * (0.516f + r * 0.016f)),
                    end = Offset(u * 0.665f, top + u * (0.516f + r * 0.016f)),
                    strokeWidth = u * 0.004f
                )
            }
            arm(shoulderL, pt(0.336f, 0.392f), pt(0.408f, 0.492f + tap))
            arm(shoulderR, pt(0.664f, 0.392f), pt(0.592f, 0.492f + tap2))
        }
        AgentPose.REVIEWING -> {
            arm(shoulderL, pt(0.336f, 0.396f), pt(0.428f, 0.412f))
            arm(shoulderR, pt(0.664f, 0.396f), pt(0.572f, 0.412f))
            drawRoundRect(
                color = Color(0xFFF2E9DA),
                topLeft = Offset(u * 0.408f, top + u * 0.340f),
                size = Size(u * 0.184f, u * 0.120f),
                cornerRadius = CornerRadius(u * 0.010f)
            )
            drawRoundRect(
                color = Ink,
                topLeft = Offset(u * 0.408f, top + u * 0.340f),
                size = Size(u * 0.184f, u * 0.120f),
                cornerRadius = CornerRadius(u * 0.010f),
                style = Stroke(u * 0.006f)
            )
            repeat(4) { i ->
                drawLine(
                    color = Color(0xFF7A6A58),
                    start = pt(0.428f, 0.365f + i * 0.024f),
                    end = pt(0.572f, 0.365f + i * 0.024f),
                    strokeWidth = u * 0.006f
                )
            }
        }
    }

    // ============ الراس ============
    val headCy = top + u * 0.135f
    val rx = u * 0.086f
    val ry = u * 0.100f
    // ودان
    drawOval(SkinShade, Offset(u * 0.5f - rx - u * 0.010f, headCy - u * 0.026f), Size(u * 0.026f, u * 0.050f))
    drawOval(SkinShade, Offset(u * 0.5f + rx - u * 0.016f, headCy - u * 0.026f), Size(u * 0.026f, u * 0.050f))
    // الراس نفسه
    drawOval(Skin, topLeft = Offset(u * 0.5f - rx, headCy - ry), size = Size(rx * 2f, ry * 2f))
    drawOval(Ink, topLeft = Offset(u * 0.5f - rx, headCy - ry), size = Size(rx * 2f, ry * 2f), style = line)

    // شعر / كابوشة حسب الدور
    when (role) {
        AgentRole.PLANNER -> {
            // شعر قصير بغرة على الجنب
            drawPath(
                Path().apply {
                    moveTo(u * 0.5f - rx, headCy - ry * 0.18f)
                    cubicTo(
                        u * 0.5f - rx * 0.95f, headCy - ry * 1.28f,
                        u * 0.5f + rx * 0.30f, headCy - ry * 1.30f,
                        u * 0.5f + rx * 0.55f, headCy - ry * 0.72f
                    )
                    cubicTo(
                        u * 0.5f + rx * 0.10f, headCy - ry * 0.92f,
                        u * 0.5f - rx * 0.45f, headCy - ry * 0.80f,
                        u * 0.5f - rx, headCy - ry * 0.18f
                    )
                    close()
                },
                color = Color(0xFF3A2E2A)
            )
        }
        AgentRole.CODER -> {
            // كابوشة مرفوعة حوالين الراس: بيدي صورة ظلية مختلفة تماماً
            drawArc(
                color = clothDark,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(u * 0.5f - rx - u * 0.020f, headCy - ry - u * 0.018f),
                size = Size((rx + u * 0.020f) * 2f, (ry + u * 0.018f) * 2f),
                style = Stroke(width = u * 0.032f, cap = StrokeCap.Round)
            )
            // غرة صغيرة باينة جوه الكابوشة
            drawArc(
                color = Color(0xFF2E2A33),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = true,
                topLeft = Offset(u * 0.5f - rx * 0.92f, headCy - ry * 0.98f),
                size = Size(rx * 1.84f, ry * 0.80f)
            )
        }
        AgentRole.REVIEWER -> {
            // شعر مفروق على الجنب
            drawPath(
                Path().apply {
                    moveTo(u * 0.5f - rx, headCy - ry * 0.10f)
                    cubicTo(
                        u * 0.5f - rx * 0.9f, headCy - ry * 1.25f,
                        u * 0.5f + rx * 0.85f, headCy - ry * 1.25f,
                        u * 0.5f + rx, headCy - ry * 0.25f
                    )
                    lineTo(u * 0.5f + rx * 0.10f, headCy - ry * 0.55f)
                    cubicTo(
                        u * 0.5f - rx * 0.35f, headCy - ry * 0.70f,
                        u * 0.5f - rx * 0.70f, headCy - ry * 0.45f,
                        u * 0.5f - rx, headCy - ry * 0.10f
                    )
                    close()
                },
                color = Color(0xFF33251C)
            )
        }
    }

    // ============ الوش ============
    val eyeY = headCy + ry * 0.06f
    val eyeDx = rx * 0.40f
    val blink = if (phase > 0.88f) ((phase - 0.88f) / 0.12f) else 0f
    val open = (1f - blink).coerceAtLeast(0.08f)

    listOf(-1f, 1f).forEach { side ->
        val cx = u * 0.5f + side * eyeDx
        // عين: بيضة مسطّحة + بؤبؤ
        drawOval(
            color = Color(0xFFFBF7F0),
            topLeft = Offset(cx - rx * 0.15f, eyeY - ry * 0.10f * open),
            size = Size(rx * 0.30f, ry * 0.20f * open)
        )
        if (open > 0.4f) {
            drawCircle(Ink, rx * 0.068f, Offset(cx + side * rx * 0.012f, eyeY))
        }
        // حاجب مائل شوية: بيدي تعبير مش وش عروسة
        drawLine(
            color = Color(0xFF3A2E2A),
            start = Offset(cx - rx * 0.17f, eyeY - ry * (if (side < 0) 0.34f else 0.30f)),
            end = Offset(cx + rx * 0.17f, eyeY - ry * (if (side < 0) 0.30f else 0.34f)),
            strokeWidth = u * 0.009f,
            cap = StrokeCap.Round
        )
    }
    // منخير
    drawLine(
        color = SkinShade,
        start = Offset(u * 0.5f + rx * 0.03f, eyeY + ry * 0.14f),
        end = Offset(u * 0.5f - rx * 0.05f, eyeY + ry * 0.30f),
        strokeWidth = u * 0.007f,
        cap = StrokeCap.Round
    )
    // بؤ: خط بسيط، بيتغير مع الوضع
    val mouthTop = eyeY + ry * (if (pose == AgentPose.THINKING) 0.40f else 0.36f)
    drawArc(
        color = Ink,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(u * 0.5f - rx * 0.22f, mouthTop),
        size = Size(rx * 0.44f, ry * 0.20f),
        style = Stroke(width = u * 0.008f, cap = StrokeCap.Round)
    )

    // نظارة رقيقة للمراجع: تفصيلة وش مختلفة
    if (role == AgentRole.REVIEWER) {
        val lensR = rx * 0.30f
        listOf(-1f, 1f).forEach { side ->
            val cx = u * 0.5f + side * rx * 0.40f
            drawCircle(Color(0xFF2A2422), lensR, Offset(cx, eyeY), style = Stroke(u * 0.007f))
        }
        drawLine(
            color = Color(0xFF2A2422),
            start = Offset(u * 0.5f - rx * 0.10f, eyeY),
            end = Offset(u * 0.5f + rx * 0.10f, eyeY),
            strokeWidth = u * 0.007f
        )
    }

    // كلكنة الدور: شارة على الصدر
    drawCircle(accent, u * 0.016f, pt(0.500f, 0.330f))
}
