package com.moaz.fareek

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.runtime.getValue

/**
 * خلفية هادية: غسيل متدرّج + توهج شعاعي + كرات بتطفو ببطء.
 * كل الرسم على Canvas، من غير أي تخصيص في كل فريم، وبيتوقف لو التطبيق مش في المقدمة
 * أو لو المستخدم قافل الحركة.
 */
@Composable
fun AmbientBackdrop(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val pal = palette()
    val reduce = remember { reduceMotion(ctx) || UiPrefs.motionReduced(ctx) }
    val owner = LocalLifecycleOwner.current
    val lifecycle by owner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val resumed = lifecycle == Lifecycle.State.RESUMED && !reduce

    val transition = rememberInfiniteTransition(label = "ambient")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 34000, easing = LinearEasing)),
        label = "drift"
    )

    Canvas(modifier.fillMaxSize()) {
        // الأساس: عيلة البني الدافي #271F12 — قاعدة، وغسيل أفتح، وركن أغمق
        val base = Color(0xFF271F12)
        val warmLight = Color(0xFF4A3A22)
        val deep = Color(0xFF120E08)
        drawRect(brush = Brush.verticalGradient(listOf(base, base, deep)), size = size)
        // غسيل دافي أفتح من فوق (بيخلق عمق بدل لون مسطّح)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(warmLight.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.06f),
                radius = size.minDimension * 0.95f
            ),
            size = size
        )
        // ركن أغمق تحت-يمين
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(deep.copy(alpha = 0.9f), Color.Transparent),
                center = Offset(size.width, size.height),
                radius = size.minDimension * 0.85f
            ),
            size = size
        )
        // توهج أزرق خفيف ورا منطقة الإجراء، بيربط الأزرار بالخلفية
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(pal.accent.copy(alpha = 0.05f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.82f),
                radius = size.minDimension * 0.45f
            ),
            size = size
        )
        if (!resumed) return@Canvas
        // كرات بطيئة
        val t = if (Build.VERSION.SDK_INT >= 31) drift else drift * 0.6f
        val blobs = listOf(
            Triple(0.22f, 0.18f, Color(0xFF8A6A3A)),
            Triple(0.78f, 0.34f, Color(0xFF6B4A6E)),
            Triple(0.38f, 0.72f, pal.accent)
        )
        blobs.forEachIndexed { i, (fx, fy, color) ->
            val phase = (t + i * 0.33f) % 1f
            val x = size.width * (fx + 0.05f * kotlin.math.sin(phase * 2f * Math.PI.toFloat()))
            val y = size.height * (fy + 0.04f * kotlin.math.cos(phase * 2f * Math.PI.toFloat()))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(x, y),
                    radius = size.minDimension * 0.34f
                ),
                radius = size.minDimension * 0.34f,
                center = Offset(x, y)
            )
        }
    }
}
