package com.moaz.fareek

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

data class Destination(val id: Int, val labelRes: Int, val glyph: String)

val destinations = listOf(
    Destination(0, R.string.nav_work, "◆"),
    Destination(1, R.string.nav_apps, "▦"),
    Destination(2, R.string.nav_brain, "◉"),
    Destination(3, R.string.nav_settings, "⚙")
)

/**
 * شريط سفلي بزجاج مصنفر: سطح شبه شفاف + بلور خلفي (على أندرويد 12+) + حافة علوية خفيفة،
 * ومؤشر واحد بيتزحلق بين الوجهات بحركة سبرينج.
 */
@Composable
fun GlassBottomBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val pal = palette()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val barHeight = 66.dp
        val itemWidth = maxWidth / destinations.size
        val pillWidth = 52.dp
        val pillHeight = 30.dp
        val pillOffset by animateDpAsState(
            targetValue = itemWidth * selected + (itemWidth - pillWidth) / 2,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "pill"
        )
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .height(barHeight)
                .shadow(18.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(RoundedCornerShape(26.dp))
                .hazeEffect(state = hazeState)
                .background(pal.surface.copy(alpha = 0.28f))
        ) {
            // بلور حقيقي على 12+ (خلفية ضبابية للطبقة اللي ورا الشريط)
            if (Build.VERSION.SDK_INT >= 31) {
                Box(
                    Modifier
                        .matchParentSize()
                        .blur(18.dp)
                        .background(pal.surface.copy(alpha = 0.35f))
                )
            }
            // حافة علوية خفيفة
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent)))
            )
            // وهج بلوري جوّه الشريط (بيدي إحساس الزجاج)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .blur(26.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                pal.accent.copy(alpha = 0.20f),
                                Color.Transparent,
                                pal.accentSoft.copy(alpha = 0.16f)
                            )
                        )
                    )
            )
            // المؤشر: كبسولة رفيعة حوالين الأيقونة
            Box(
                Modifier
                    .offset(x = pillOffset, y = (barHeight / 2 - pillHeight) / 2)
                    .align(Alignment.TopStart)
                    .size(width = pillWidth, height = pillHeight)
                    .clip(RoundedCornerShape(pillHeight / 2))
                    .background(Brush.verticalGradient(listOf(pal.accent, pal.accentSoft)))
            )
            Row(Modifier.matchParentSize(), verticalAlignment = Alignment.CenterVertically) {
                destinations.forEach { d ->
                    val isSelected = d.id == selected
                    Column(
                        modifier = Modifier
                            .size(width = itemWidth, height = barHeight)
                            .clickable { onSelect(d.id) }
                            .semantics { contentDescription = "destination ${d.id}" },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.height(barHeight / 2), contentAlignment = Alignment.BottomCenter) {
                            Text(
                                d.glyph,
                                fontSize = if (isSelected) 19.sp else 17.sp,
                                color = if (isSelected) Color.White else pal.textPrimary.copy(alpha = 0.78f)
                            )
                        }
                        Box(Modifier.height(barHeight / 2), contentAlignment = Alignment.TopCenter) {
                            Text(
                                androidx.compose.ui.res.stringResource(d.labelRes),
                                fontSize = 11.sp,
                                color = if (isSelected) Color.White else pal.textPrimary.copy(alpha = 0.72f),
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}
