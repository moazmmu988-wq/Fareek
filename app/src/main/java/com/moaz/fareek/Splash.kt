package com.moaz.fareek

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import kotlinx.coroutines.delay

/** هل المستخدم قافل الحركة في النظام؟ */
fun reduceMotion(context: android.content.Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (e: Exception) {
    false
}

@Composable
private fun lifecycleRunning(): Boolean {
    val owner = LocalLifecycleOwner.current
    val state by owner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    return state == Lifecycle.State.RESUMED
}

/** شاشة البداية: روبوت الأندرويد بيفتح دماغه. بتتخطى بدوسة، وبأقصى 1.6 ثانية. */
@Composable
fun FareekSplash(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val reduce = remember { reduceMotion(ctx) }
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.fareek_splash))
    val playing = lifecycleRunning() && !reduce
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = playing,
        speed = 1.1f
    )
    var done by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(if (reduce) 700 else 1600)
        if (!done) {
            done = true
            onDone()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .clickable {
                if (!done) {
                    done = true
                    onDone()
                }
            }
            .semantics { contentDescription = "شاشة البداية، دوس للتخطي" },
        contentAlignment = Alignment.Center
    ) {
        if (composition != null && !reduce) {
            LottieAnimation(composition = composition, progress = { progress }, modifier = Modifier.size(210.dp))
        } else {
            StaticRobotMark(Modifier.size(150.dp))
        }
    }
}

/** رسم بديل بالكود لو Lottie مش متاح أو الحركة مقفولة. */
@Composable
private fun StaticRobotMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = Color(0xFF4ADE80),
            topLeft = Offset(w * 0.18f, h * 0.30f),
            size = Size(w * 0.64f, h * 0.42f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f)
        )
        drawCircle(color = Color(0xFFF472B6), radius = w * 0.16f, center = Offset(w * 0.5f, h * 0.22f))
        drawCircle(color = Color(0xFF0E1116), radius = w * 0.045f, center = Offset(w * 0.38f, h * 0.48f))
        drawCircle(color = Color(0xFF0E1116), radius = w * 0.045f, center = Offset(w * 0.62f, h * 0.48f))
        drawRect(color = Color(0xFF22A75A), topLeft = Offset(w * 0.47f, h * 0.08f), size = Size(w * 0.06f, h * 0.12f))
    }
}

/** مؤشر صغير شغال: ثلاث نقط بتنبض. */
@Composable
fun WorkingIndicator(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    if (reduceMotion(ctx)) return
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.fareek_working))
    val playing = lifecycleRunning()
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        isPlaying = playing
    )
    if (composition != null) {
        LottieAnimation(composition = composition, progress = { progress }, modifier = modifier)
    }
}

/** علامة صح لما الشغل يخلص. */
@Composable
fun DoneMark(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.fareek_done))
    val reduce = remember { reduceMotion(ctx) }
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = lifecycleRunning() && !reduce
    )
    if (composition != null) {
        LottieAnimation(composition = composition, progress = { progress }, modifier = modifier)
    }
}

/** ترحيب أول مرة بس: الدماغ بيتكوّن والنقط بتيجي عليه. */
@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val reduce = remember { reduceMotion(ctx) }
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.fareek_welcome))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = lifecycleRunning() && !reduce
    )
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(if (reduce) 800 else 2000)
        if (!done) {
            done = true
            onDone()
        }
    }
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        if (composition != null && !reduce) {
            LottieAnimation(composition = composition, progress = { progress }, modifier = Modifier.size(200.dp))
        } else {
            StaticRobotMark(Modifier.size(130.dp))
        }
        androidx.compose.material3.Text(
            "فريق",
            color = Color(0xFF4ADE80),
            fontSize = androidx.compose.ui.unit.TextUnit(26f, androidx.compose.ui.unit.TextUnitType.Sp)
        )
        androidx.compose.material3.TextButton(onClick = {
            if (!done) {
                done = true
                onDone()
            }
        }) { androidx.compose.material3.Text("ابدأ") }
    }
}
