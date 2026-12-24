package com.moaz.fareek

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import com.moaz.fareek.Art.drawBrain
import com.moaz.fareek.Art.drawRobotHead

/**
 * كل الرسومات هنا vector بالكود (مسارات حقيقية)، عشان الأنيميشن يبقى نضيف على أي مقاس شاشة.
 * الأرقام دي هي نفسها اللي اترندرت واتأكدت منها قبل الشحن.
 */
object Art {

    // مخ: مسار مغلق بفصوص + خط نص + طيات + نقط عصبية
    const val BRAIN = "M60 22 C48 12 33 16 30 28 C17 30 11 43 18 53 C11 63 18 76 31 77 " +
        "C36 89 50 92 60 84 C70 92 84 89 89 77 C102 76 109 63 102 53 C109 43 103 30 90 28 " +
        "C87 16 72 12 60 22 Z"
    const val BRAIN_MID = "M60 24 L60 84"
    const val FOLD_A = "M60 34 C50 34 44 42 46 50"
    const val FOLD_B = "M60 52 C52 52 47 58 49 65"
    const val FOLD_C = "M60 34 C70 34 76 42 74 50"
    const val FOLD_D = "M60 52 C68 52 73 58 71 65"

    val BRAIN_FILL = Color(0xFFF2EAD6)
    val BRAIN_LINE = Color(0xFFC8B995)
    val NEURON_BLUE = Color(0xFF60A5FA)
    val NEURON_GREEN = Color(0xFF4ADE80)
    val NEURON_AMBER = Color(0xFFFBBF24)
    val ROBOT = Color(0xFF4ADE80)
    val ROBOT_DARK = Color(0xFF22A75A)
    val EYE = Color(0xFF0E1116)

    private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

    /** بيرسم المخ جوه مربع 120x120 محوّل للمقاس المطلوب. */
    fun DrawScope.drawBrain(center: Offset, sizePx: Float, scaleFactor: Float = 1f, alpha: Float = 1f) {
        val k = (sizePx / 120f) * scaleFactor
        translate(center.x - 60f * k, center.y - 60f * k) {
            scale(k, k, pivot = Offset.Zero) {
                drawPath(path(BRAIN), color = BRAIN_FILL, alpha = alpha)
                drawPath(path(BRAIN), color = BRAIN_LINE, alpha = alpha, style = Stroke(width = 2.5f))
                drawPath(path(BRAIN_MID), color = BRAIN_LINE, alpha = alpha, style = Stroke(width = 2.5f))
                for (f in listOf(FOLD_A, FOLD_B, FOLD_C, FOLD_D)) {
                    drawPath(path(f), color = BRAIN_LINE, alpha = alpha, style = Stroke(width = 2.2f))
                }
                drawCircle(NEURON_BLUE, radius = 3f, center = Offset(44f, 40f), alpha = alpha)
                drawCircle(NEURON_GREEN, radius = 3f, center = Offset(76f, 58f), alpha = alpha)
                drawCircle(NEURON_AMBER, radius = 3f, center = Offset(52f, 70f), alpha = alpha)
            }
        }
    }

    /** رأس الروبوت: نصفين بيتفتحوا + عيون + إريال. */
    fun DrawScope.drawRobotHead(
        center: Offset,
        widthPx: Float,
        gap: Float,
        eyeAlpha: Float,
        antennaRise: Float
    ) {
        val w = widthPx
        val h = w * 0.44f
        val halfH = h / 2f
        val radius = CornerRadius(w * 0.17f, w * 0.17f)
        drawRoundRect(
            color = ROBOT,
            topLeft = Offset(center.x - w / 2f, center.y - halfH - gap),
            size = Size(w, halfH),
            cornerRadius = radius
        )
        drawRoundRect(
            color = ROBOT,
            topLeft = Offset(center.x - w / 2f, center.y + gap),
            size = Size(w, halfH),
            cornerRadius = radius
        )
        // إريال
        drawRoundRect(
            color = ROBOT_DARK,
            topLeft = Offset(center.x - w * 0.028f, center.y - halfH - gap - w * 0.24f * antennaRise - w * 0.02f),
            size = Size(w * 0.056f, w * 0.22f),
            cornerRadius = CornerRadius(w * 0.028f, w * 0.028f)
        )
        if (eyeAlpha > 0.01f) {
            val r = w * 0.055f
            drawCircle(EYE, radius = r, center = Offset(center.x - w * 0.19f, center.y), alpha = eyeAlpha)
            drawCircle(EYE, radius = r, center = Offset(center.x + w * 0.19f, center.y), alpha = eyeAlpha)
        }
    }
}

/** أنيميشن البداية: الرأس بيتفتح والمخ بيبان. 1.6 ثانية كحد أقصى. */
@Composable
fun SplashArt(modifier: Modifier = Modifier, durationMs: Int = 1500) {
    val ctx = LocalContext.current
    val reduce = remember { reduceMotion(ctx) }
    var t by remember { mutableStateOf(if (reduce) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        val steps = 45
        val stepMs = (durationMs / steps).coerceAtLeast(16)
        for (i in 0..steps) {
            t = i / steps.toFloat()
            delay(stepMs.toLong())
        }
        t = 1f
    }

    // منحنى الحركة: أول 40% فتح الرأس، وبعدها المخ بيكبر
    val open = (t / 0.55f).coerceIn(0f, 1f)
    val brainIn = ((t - 0.25f) / 0.75f).coerceIn(0f, 1f)

    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val w = size.minDimension * 0.62f
        val gap = w * 0.14f * open
        val eyeAlpha = (1f - open * 1.6f).coerceIn(0f, 1f)
        Art.drawRobotHead(c, w, gap, eyeAlpha, 1f + open * 0.6f)
        if (brainIn > 0.01f) {
            Art.drawBrain(c, size.minDimension * 0.50f, scaleFactor = 0.55f + 0.45f * brainIn, alpha = brainIn)
        }
    }
}

/** ترحيب أول مرة: المخ بيكبر وثلاث نقط بتلف حواليه. */
@Composable
fun WelcomeArt(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val reduce = remember { reduceMotion(ctx) }
    var t by remember { mutableStateOf(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        val steps = 60
        for (i in 0..steps) {
            t = i / steps.toFloat()
            delay(32)
        }
        t = 1f
    }
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val grow = (t / 0.5f).coerceIn(0f, 1f)
        Art.drawBrain(c, size.minDimension * 0.52f, scaleFactor = 0.5f + 0.5f * grow, alpha = grow)
        val orbit = size.minDimension * 0.42f
        val colors = listOf(Art.NEURON_GREEN, Art.NEURON_BLUE, Art.NEURON_AMBER)
        colors.forEachIndexed { i, color ->
            val angle = t * 6.0f + i * 2.09f
            val appear = ((t - 0.15f - i * 0.08f) / 0.35f).coerceIn(0f, 1f)
            if (appear > 0.01f) {
                val p = Offset(
                    c.x + kotlin.math.cos(angle) * orbit,
                    c.y + kotlin.math.sin(angle) * orbit
                )
                drawCircle(color, radius = size.minDimension * 0.035f, center = p, alpha = appear)
            }
        }
    }
}

/** ثلاث نقط بتنبض: الشغل شغال. */
@Composable
fun WorkingDots(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val reduce = remember { reduceMotion(ctx) }
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        while (true) {
            t = (t + 0.06f) % 1f
            delay(40)
        }
    }
    Canvas(modifier) {
        val r = size.minDimension * 0.13f
        val y = size.height / 2f
        for (i in 0 until 3) {
            val phase = (t + i * 0.22f) % 1f
            val bump = 0.6f + 0.4f * kotlin.math.abs(kotlin.math.sin(phase * Math.PI.toFloat()))
            val x = size.width * (0.25f + 0.25f * i)
            drawCircle(Art.NEURON_BLUE, radius = r * bump, center = Offset(x, y), alpha = 0.5f + 0.5f * bump)
        }
    }
}

/** علامة صح بتترسم من الأول. */
@Composable
fun DoneCheck(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val reduce = remember { reduceMotion(ctx) }
    var t by remember { mutableStateOf(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        for (i in 0..20) {
            t = i / 20f
            delay(30)
        }
        t = 1f
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.11f
        val p = Path().apply {
            moveTo(w * 0.22f, h * 0.55f)
            lineTo(w * 0.42f, h * 0.74f)
            lineTo(w * 0.80f, h * 0.28f)
        }
        val shown = androidx.compose.ui.graphics.PathMeasure().apply { setPath(p, false) }
        val len = shown.length
        val partial = Path()
        shown.getSegment(0f, len * t, partial, true)
        drawPath(partial, color = Art.NEURON_GREEN, style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}
