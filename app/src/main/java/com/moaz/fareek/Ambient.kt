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
        // غسيل رأسي: إنديجو غامق جداً → أسود
        val cyan = Color(0xFF22D3EE)
        val violet = Color(0xFFA855F7)
        // غسيل إنديجو → بنفسجي مع لمسة سيان في الركن
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    pal.accent.copy(alpha = 0.18f),
                    violet.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height * 0.9f)
            ),
            size = size
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(cyan.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.04f),
                radius = size.minDimension * 0.7f
            ),
            size = size
        )
        // توهج شعاعي خفيف ورا منطقة الإجراء
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(pal.accent.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.78f),
                radius = size.minDimension * 0.75f
            ),
            size = size
        )
        if (!resumed) return@Canvas
        // كرات بطيئة
        val t = if (Build.VERSION.SDK_INT >= 31) drift else drift * 0.6f
        val blobs = listOf(
            Triple(0.22f, 0.18f, pal.accent),
            Triple(0.78f, 0.34f, pal.accentSoft),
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
