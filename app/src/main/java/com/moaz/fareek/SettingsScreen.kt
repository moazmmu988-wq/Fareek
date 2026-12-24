package com.moaz.fareek

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Opt(val id: String, val labelRes: Int)

private val languages = listOf(Opt("ar", R.string.lang_arabic), Opt("en", R.string.lang_english))
private val themes = listOf(Opt("dark", R.string.theme_dark), Opt("light", R.string.theme_light), Opt("system", R.string.theme_system))
private val backgrounds = listOf(
    Opt("midnight", R.string.bg_midnight),
    Opt("black", R.string.bg_black),
    Opt("brown", R.string.bg_brown)
)

private val motions = listOf(Opt("full", R.string.motion_full), Opt("reduced", R.string.motion_reduced))
private val platforms = listOf(Opt("android", R.string.platform_android), Opt("web", R.string.platform_web), Opt("auto", R.string.platform_auto))

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val pal = palette()
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(title, color = pal.textSecondary, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = pal.surface),
            shape = RoundedCornerShape(Tokens.rMedium)
        ) {
            Column(Modifier.padding(10.dp)) { content() }
        }
    }
}

@Composable
private fun ChipRow(options: List<Opt>, current: String, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o ->
            FilterChip(
                selected = current == o.id,
                onClick = { onPick(o.id) },
                label = { Text(stringResource(o.labelRes), fontSize = 11.sp) }
            )
        }
    }
}

@Composable
fun SettingsScreen(onDiagnostics: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val pal = palette()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Section(stringResource(R.string.settings_language)) {
            ChipRow(languages, UiPrefs.language(ctx)) { id ->
                UiPrefs.setLanguage(ctx, id)
                onChanged()
            }
        }
        Section(stringResource(R.string.settings_theme)) {
            ChipRow(themes, UiPrefs.theme(ctx)) { id ->
                UiPrefs.setTheme(ctx, id)
                onChanged()
            }
        }
        Section(stringResource(R.string.settings_accent)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tokens.accents.forEach { (id, color) ->
                    val selected = UiPrefs.accent(ctx) == id
                    Spacer(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.7f))))
                            .clickable {
                                UiPrefs.setAccent(ctx, id)
                                onChanged()
                            }
                    )
                    if (selected) {
                        Text("✓", color = pal.textPrimary, fontSize = 12.sp)
                    }
                }
            }
        }
        Section(stringResource(R.string.settings_motion)) {
            ChipRow(motions, UiPrefs.motion(ctx)) { id ->
                UiPrefs.setMotion(ctx, id)
                onChanged()
            }
        }
        Section(stringResource(R.string.settings_platform)) {
            ChipRow(platforms, UiPrefs.platform(ctx)) { id ->
                UiPrefs.setPlatform(ctx, id)
                Sel.setPlatform(ctx, id)
                Engine.setPlatform(id)
                onChanged()
            }
        }
        Section(stringResource(R.string.settings_background)) {
            ChipRow(backgrounds, UiPrefs.background(ctx)) { id ->
                UiPrefs.setBackground(ctx, id)
                onChanged()
            }
        }
        Section(stringResource(R.string.settings_diagnostics)) {
            Text(
                stringResource(R.string.settings_diagnostics_open),
                color = pal.accent,
                fontSize = 13.sp,
                modifier = Modifier.clickable { onDiagnostics() }
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}
