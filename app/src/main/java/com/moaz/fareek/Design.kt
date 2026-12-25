package com.moaz.fareek

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ألوان الثيم الغامق والفاتح، ومقاسات المسافات والحواف. */
data class Palette(
    val background: Color,
    val glass: Color,
    val surface: Color,
    val elevated: Color,
    val hairline: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val success: Color,
    val warning: Color,
    val warnTint: Color,
    val warnInk: Color,
    val error: Color
)

object Tokens {
    val Dark = Palette(
        background = Color(0xFF08090E),
        glass = Color(0x1AFFFFFF),
        surface = Color(0xFF12161F),
        elevated = Color(0xFF1A2030),
        hairline = Color(0x14FFFFFF),          // 8% white
        accent = Color(0xFF2563EB),
        accentSoft = Color(0xFF3B82F6),
        onAccent = Color(0xFF0A0C10),
        textPrimary = Color(0xFFE9ECF5),
        textSecondary = Color(0xFF8A93A8),
        success = Color(0xFF34D399),
        warning = Color(0xFFFBBF24),
        warnTint = Color(0xFF232A33),   // سطح أفتح من الخلفية
        warnInk = Color(0xFFF5C46B),
        error = Color(0xFFF87171)
    )

    /** أسود محايد: من غير أي مسحة زرقا في الأسطح. */
    val Black = Palette(
        background = Color(0xFF08090E),
        glass = Color(0x1AFFFFFF),
        surface = Color(0xFF16171A),
        elevated = Color(0xFF1F2024),
        hairline = Color(0x14FFFFFF),
        accent = Color(0xFF2563EB),
        accentSoft = Color(0xFF3B82F6),
        onAccent = Color(0xFF0A0C10),
        textPrimary = Color(0xFFEDEDEF),
        textSecondary = Color(0xFF9A9AA1),
        success = Color(0xFF34D399),
        warning = Color(0xFFFBBF24),
        warnTint = Color(0xFF232326),
        warnInk = Color(0xFFF5C46B),
        error = Color(0xFFF87171)
    )

    /** خلفية بني دافي #271F12، اللي المستخدم دايرها. */
    val Brown = Palette(
        background = Color(0xFF271F12),
        glass = Color(0x1AFFFFFF),
        surface = Color(0xFF2A2318),
        elevated = Color(0xFF352C1D),
        hairline = Color(0x14FFFFFF),
        accent = Color(0xFF2563EB),
        accentSoft = Color(0xFF3B82F6),
        onAccent = Color(0xFF0A0C10),
        textPrimary = Color(0xFFF0E8DA),
        textSecondary = Color(0xFFA99C88),
        success = Color(0xFF34D399),
        warning = Color(0xFFFBBF24),
        warnTint = Color(0xFF4A3B22),
        warnInk = Color(0xFFF5C46B),
        error = Color(0xFFF87171)
    )

    val Light = Palette(
        background = Color(0xFFF6F2EA),
        glass = Color(0xB3FFFFFF),
        surface = Color(0xFFFFFFFF),
        elevated = Color(0xFFF0F2F9),
        hairline = Color(0x14000000),
        accent = Color(0xFF1D4ED8),
        accentSoft = Color(0xFF3B82F6),
        onAccent = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF111827),
        textSecondary = Color(0xFF5B6478),
        success = Color(0xFF059669),
        warning = Color(0xFFB45309),
        warnTint = Color(0xFFFBEED2),
        warnInk = Color(0xFF8A5A00),
        error = Color(0xFFDC2626)
    )

    val accents = listOf(
        "blue" to Color(0xFF2563EB),
        "violet" to Color(0xFFA855F7),
        "indigo" to Color(0xFF6366F1),
        "emerald" to Color(0xFF34D399)
    )

    fun accentOf(id: String): Color = accents.firstOrNull { it.first == id }?.second ?: accents[0].second

    // مقياس المسافات
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    // الحواف
    val rSmall = 10.dp
    val rMedium = 14.dp
    val rLarge = 20.dp
}

val LocalPalette = staticCompositionLocalOf { Tokens.Dark }

/** الخلفية المختارة، عشان الغسيل والبالِت يفضلوا متطابقين. */
val LocalBackgroundId = staticCompositionLocalOf { "midnight" }

val FareekTypography = Typography(
    displaySmall = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun FareekTheme(
    themeMode: String,
    accentId: String,
    backgroundId: String = "midnight",
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val base = when {
        !dark -> Tokens.Light
        backgroundId == "brown" -> Tokens.Brown
        backgroundId == "black" -> Tokens.Black
        else -> Tokens.Dark
    }
    val accent = Tokens.accentOf(accentId)
    val palette = base.copy(accent = accent)
    val scheme = if (dark) {
        darkColorScheme(
            primary = accent, onPrimary = base.onAccent,
            background = palette.background, onBackground = palette.textPrimary,
            surface = palette.surface, onSurface = palette.textPrimary,
            surfaceVariant = palette.elevated, onSurfaceVariant = palette.textSecondary,
            error = palette.error
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = base.onAccent,
            background = palette.background, onBackground = palette.textPrimary,
            surface = palette.surface, onSurface = palette.textPrimary,
            surfaceVariant = palette.elevated, onSurfaceVariant = palette.textSecondary,
            error = palette.error
        )
    }
    // اتجاه الفقرة بيتبع أول حرف قوي، فالجملة الإنجليزية بتفضل LTR جوه واجهة عربية
    val baseStyle = androidx.compose.material3.LocalTextStyle.current
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalBackgroundId provides backgroundId,
        androidx.compose.material3.LocalTextStyle provides
            baseStyle.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content)
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = FareekTypography,
            shapes = androidx.compose.material3.Shapes(
                extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                medium = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
            ),
            content = content
        )
    }
}

@Composable
fun palette(): Palette = LocalPalette.current

fun resolveTheme(ctx: Context, mode: String, systemDark: Boolean): Boolean = when (mode) {
    "light" -> false
    "dark" -> true
    else -> systemDark
}
