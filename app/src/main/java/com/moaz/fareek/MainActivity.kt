package com.moaz.fareek

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

// كل الألوان بقت من الپاليت (بتتغير مع الثيم ولون التمييز)
private val Bg: Color @Composable get() = palette().background
private val Panel: Color @Composable get() = palette().glass
private val Accent: Color @Composable get() = palette().accent
private val Blue: Color @Composable get() = palette().accentSoft
private val Warn: Color @Composable get() = palette().warning
private val Red: Color @Composable get() = palette().error
private val Dim: Color @Composable get() = palette().textSecondary
private val Body: Color @Composable get() = palette().textPrimary

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(UiPrefs.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashGuard.install(this)
        setContent {
            var themeMode by remember { mutableStateOf(UiPrefs.theme(this)) }
            var accentId by remember { mutableStateOf(UiPrefs.accent(this)) }
            var lang by remember { mutableStateOf(UiPrefs.language(this)) }
            var backgroundId by remember { mutableStateOf(UiPrefs.background(this)) }
            val dir = if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
            FareekTheme(themeMode = themeMode, accentId = accentId, backgroundId = backgroundId) {
                CompositionLocalProvider(LocalLayoutDirection provides dir) {
                    Surface(color = palette().background, modifier = Modifier.fillMaxSize()) {
                        FareekApp(onUiChanged = {
                            themeMode = UiPrefs.theme(this)
                            accentId = UiPrefs.accent(this)
                            backgroundId = UiPrefs.background(this)
                            val newLang = UiPrefs.language(this)
                            if (newLang != lang) {
                                recreate()
                            } else {
                                lang = newLang
                            }
                        })
                    }
                }
            }
        }
    }
}

@Composable
fun FareekApp(onUiChanged: () -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var sub by remember { mutableStateOf(0) }          // 0 = settings list, 1 = API, 2 = diagnostics
    var splash by remember { mutableStateOf(true) }
    var welcome by remember { mutableStateOf(!ApiKeyStore.welcomeSeen(ctx)) }

    LaunchedEffect(Unit) {
        bootstrapSelection(ctx)
        Engine.setPlatform(Sel.platform(ctx))
    }

    if (splash) {
        FareekSplash { splash = false }
        return
    }
    if (welcome) {
        WelcomeScreen(onDone = {
            ApiKeyStore.markWelcomeSeen(ctx)
            welcome = false
        })
        return
    }

    val pal = palette()
    val hazeState = remember { HazeState() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.app_name),
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = pal.textPrimary
            )
            Spacer(Modifier.weight(1f))
            if (tab == 3 && sub == 0) {
                Text(
                    "API",
                    color = pal.accent,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { sub = 1 }
                )
            }
            if (sub != 0) {
                Text(
                    if (sub == 1) "API" else stringResource(R.string.settings_diagnostics),
                    color = pal.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { sub = 0 }
                )
            }
        }
        Box(Modifier.weight(1f).padding(horizontal = 12.dp).hazeSource(state = hazeState)) {
            AmbientBackdrop()
            when (tab) {
                0 -> WorkScreen()
                1 -> AppsScreen()
                2 -> BrainScreen()
                else -> when (sub) {
                    1 -> ApiScreen()
                    2 -> DebugScreen()
                    else -> SettingsScreen(onDiagnostics = { sub = 2 }, onChanged = onUiChanged)
                }
            }
        }
        GlassBottomBar(
            selected = tab,
            onSelect = { tab = it; sub = 0 },
            hazeState = hazeState,
            modifier = Modifier.navigationBarsPadding()
        )
    }
}

/** نص الحالة بيتبني من الموارد، والمحرّك مبقى بيبعت مفتاح بدل نص جاهز. */
@Composable
private fun statusText(state: RunState): String {
    val res = when (state.statusKey) {
        "starting" -> R.string.status_starting
        "planning" -> R.string.status_planning
        "coding" -> R.string.status_coding
        "reviewing" -> R.string.status_reviewing
        "replanning" -> R.string.status_replanning
        "done" -> R.string.status_done
        "exhausted" -> R.string.status_exhausted
        "stopped" -> R.string.status_stopped
        "failed" -> R.string.status_failed
        else -> R.string.status_ready
    }
    if (state.statusKey == "failed" && state.statusDetail.isNotBlank()) return state.statusDetail
    return if (state.statusRound > 0) stringResource(res, state.statusRound) else stringResource(res)
}

@Composable
private fun ServiceBanner() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(FareekService.isRunning()) }
    LaunchedEffect(Unit) {
        while (true) {
            on = FareekService.isRunning()
            delay(1000)
        }
    }
    val pal = palette()
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (on) pal.success.copy(alpha = 0.12f) else pal.warnTint.copy(alpha = 0.92f)
        ),
        border = BorderStroke(1.dp, if (on) pal.success.copy(alpha = 0.35f) else pal.warnInk.copy(alpha = 0.45f))
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(
                stringResource(if (on) R.string.banner_service_on else R.string.banner_service_off),
                color = if (on) pal.success else pal.warnInk, fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(if (on) R.string.banner_on_body else R.string.banner_off_body),
                color = Dim, fontSize = 11.sp
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = {
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(stringResource(if (on) R.string.banner_settings else R.string.banner_enable)) }
        }
    }
}

@Composable
private fun RoleRow(
    title: String,
    cfg: RoleCfg,
    role: AgentRole,
    active: Boolean,
    phase: Float,
    onChange: () -> Unit
) {
    val ctx = LocalContext.current
    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().testTag("role_card")) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // شخصية الوكيل بدل الأيقونة: نفس الرسمة اللي بتتحرك
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                AgentFigure(
                    role = role,
                    pose = if (!active) AgentPose.IDLE else when (role) {
                        AgentRole.PLANNER -> AgentPose.THINKING
                        AgentRole.CODER -> AgentPose.TYPING
                        AgentRole.REVIEWER -> AgentPose.REVIEWING
                    },
                    phase = phase,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (cfg.mode == MODE_BRAIN) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF12281C)),
                    contentAlignment = Alignment.Center
                ) { Text("🧠", fontSize = 16.sp) }
            } else if (cfg.pkg.isNotBlank()) AppIcon(ctx, cfg.pkg, 34) else Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF2A3340))
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Dim, fontSize = 10.sp)
                Text(
                    cfg.display(),
                    color = if (cfg.configured()) Color.White else Warn,
                    fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
                if (cfg.mode == MODE_APP && cfg.pkg.isNotBlank()) {
                    Text(cfg.pkg, color = Dim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }
            TextButton(onClick = onChange) { Text(stringResource(R.string.work_change)) }
        }
    }
}

@Composable
internal fun WorkScreen() {
    val ctx = LocalContext.current
    val state by Engine.state.collectAsState()
    var task by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf("") }
    val logState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    // حركة واحدة بتغذي كل الشخصيات: تنفّس، رمش، وضرب الصوابع
    val reduceMotion = remember { UiPrefs.motionReduced(ctx) }
    val agentTransition = rememberInfiniteTransition(label = "agents")
    val charPhase by agentTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 7000, easing = LinearEasing)),
        label = "charPhase"
    )
    val phaseValue = if (reduceMotion) 0.15f else charPhase

    LaunchedEffect(state.log.size) {
        if (state.log.isNotEmpty()) logState.animateScrollToItem(state.log.size - 1)
    }

    if (picking.isNotBlank()) {
        val role = picking
        AppPickerDialog(
            title = when (role) {
                "planner" -> stringResource(R.string.pick_planner)
                "coder" -> stringResource(R.string.pick_coder)
                else -> stringResource(R.string.pick_reviewer)
            },
            onPick = { e ->
                applyRole(ctx, role, RoleCfg(pkg = e.pkg, label = e.label, mode = MODE_APP))
                picking = ""
            },
            onBrain = {
                applyRole(ctx, role, RoleCfg(mode = MODE_BRAIN))
                picking = ""
            },
            onApi = {
                applyRole(ctx, role, RoleCfg(mode = MODE_API))
                picking = ""
            },
            onDismiss = { picking = "" }
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("work_root")) {
        ServiceBanner()
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = task,
            onValueChange = { task = it },
            label = { Text(stringResource(R.string.work_task)) },
            placeholder = { Text(stringResource(R.string.work_task_hint)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
            enabled = !state.running,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
        )
        Spacer(Modifier.height(10.dp))

        Text(stringResource(R.string.work_platform), color = Dim, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "auto" to stringResource(R.string.platform_auto),
                "android" to stringResource(R.string.platform_android),
                "web" to stringResource(R.string.platform_web)
            ).forEach { (id, label) ->
                FilterChip(
                    selected = state.platform == id,
                    onClick = { Engine.setPlatform(id); Sel.setPlatform(ctx, id) },
                    enabled = !state.running,
                    label = { Text(label, fontSize = 11.sp) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        RoleRow(
            stringResource(R.string.role_planner), state.planner, AgentRole.PLANNER,
            active = state.phase == Phase.PLANNING, phase = phaseValue
        ) { picking = "planner" }
        Spacer(Modifier.height(6.dp))
        RoleRow(
            stringResource(R.string.role_coder), state.coder, AgentRole.CODER,
            active = state.phase == Phase.CODING, phase = phaseValue
        ) { picking = "coder" }
        Spacer(Modifier.height(6.dp))
        RoleRow(
            stringResource(R.string.role_reviewer), state.reviewer, AgentRole.REVIEWER,
            active = state.phase == Phase.REVIEWING, phase = phaseValue
        ) { picking = "reviewer" }
        Spacer(Modifier.height(6.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.work_rounds), color = Dim, fontSize = 11.sp)
            Spacer(Modifier.width(6.dp))
            OutlinedButton(onClick = { Engine.setMaxRounds(state.maxRounds - 1) }, enabled = !state.running) { Text("−") }
            Text(" ${state.maxRounds} ", color = Color.White, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { Engine.setMaxRounds(state.maxRounds + 1) }, enabled = !state.running) { Text("+") }
        }
        Spacer(Modifier.height(8.dp))

        if (state.running) {
            Button(onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                Engine.stop()
            }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Red)) { Text(stringResource(R.string.work_stop)) }
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Tokens.rMedium))
                    .background(Brush.horizontalGradient(listOf(palette().accent, palette().accentSoft)))
            ) {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        Engine.start(ctx, task, state.maxRounds)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = palette().onAccent
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) { Text(stringResource(R.string.work_start), fontWeight = FontWeight.Bold) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.running) WorkingIndicator(Modifier.size(34.dp))
            if (state.phase == Phase.DONE) DoneMark(Modifier.size(34.dp))
            Spacer(Modifier.width(4.dp))
            Text(statusText(state), color = if (state.phase == Phase.FAILED) Red else Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        if (state.plan.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.work_plan), color = Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                SelectionContainer {
                    Text(
                        state.plan,
                        modifier = Modifier.fillMaxWidth().padding(8.dp).heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
                        color = Body, fontSize = 11.sp
                    )
                }
            }
        }

        if (state.log.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                LazyColumn(state = logState, modifier = Modifier.fillMaxWidth().height(210.dp).padding(8.dp)) {
                    items(state.log) { line ->
                        Text(line, color = Color(0xFFCBD5E1), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { copy(ctx, state.log.joinToString("\n")) }) { Text(stringResource(R.string.work_copy_log)) }
        }

        if (state.code.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.work_final_code), color = Accent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { copy(ctx, state.code) }) { Text(stringResource(R.string.work_copy)) }
                TextButton(onClick = { share(ctx, state.code) }) { Text(stringResource(R.string.work_send_text)) }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                SelectionContainer {
                    Text(
                        state.code,
                        modifier = Modifier.fillMaxWidth().padding(10.dp).heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        color = Body, fontSize = 11.sp, fontFamily = FontFamily.Monospace
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { Engine.saveNow(ctx, task) }) { Text(stringResource(R.string.work_save_files), fontSize = 12.sp) }
                if (state.files.isNotEmpty()) {
                    Button(onClick = {
                        if (state.zipPath.isNotBlank()) shareFile(ctx, state.zipPath)
                        else if (state.files.size == 1) shareFile(ctx, state.files[0].path)
                        else state.files.forEach { shareFile(ctx, it.path) }
                    }) { Text(stringResource(if (state.files.size > 1) R.string.work_send_zip else R.string.work_send_file), fontSize = 12.sp) }
                    OutlinedButton(onClick = { openFile(ctx, state.files[0].path) }) { Text(stringResource(R.string.work_open_file), fontSize = 12.sp) }
                }
            }
            if (state.files.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.work_files, state.files.size), color = Dim, fontSize = 11.sp)
                state.files.forEach { f ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            f.name, color = Body, fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
                        )
                        Text(OutputFiles.human(f.size), color = Dim, fontSize = 10.sp)
                    }
                }
                if (state.zipPath.isNotBlank()) {
                    Text(state.zipPath, color = Dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        if (state.review.isNotBlank() && state.phase != Phase.DONE) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.work_reviewer_notes), color = Warn, fontWeight = FontWeight.Bold)
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                SelectionContainer {
                    Text(
                        state.review,
                        modifier = Modifier.fillMaxWidth().padding(10.dp).heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                        color = Body, fontSize = 11.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AppPickerDialog(
    title: String,
    onPick: (Apps.Entry) -> Unit,
    onBrain: () -> Unit,
    onApi: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val all = remember { Apps.launcherApps(ctx) }
    val filtered = remember(query, all) {
        if (query.isBlank()) all
        else all.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(max = 580.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text(title, color = Accent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Button(onClick = onApi, modifier = Modifier.fillMaxWidth()) {
                    Text("Gemini API (الأساسي والأسرع)", fontSize = 12.sp)
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = onBrain, modifier = Modifier.fillMaxWidth()) {
                    Text("🧠 الدماغ المحلي (بدون نت، أبطأ)", fontSize = 12.sp)
                }
                Text("الدماغ المحلي أضعف من التطبيقات، بس شغال من غير نت.", color = Dim, fontSize = 10.sp)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text("دوّر") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Spacer(Modifier.height(6.dp))
                if (all.isEmpty()) {
                    Text("مفيش تطبيقات ظاهرة. جرّب تاب «التطبيقات».", color = Dim, fontSize = 11.sp)
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(filtered, key = { it.pkg }) { e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(e) }.padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(ctx, e.pkg, 38)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(e.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    if (Adapters.isKnown(e.pkg)) {
                                        Spacer(Modifier.width(6.dp))
                                        Text("AI", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(e.pkg, color = Dim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                        HorizontalDivider(color = Color(0xFF232A34))
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppsScreen() {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val entries = remember(showAll) { if (showAll) Apps.allPackages(ctx) else Apps.launcherApps(ctx) }
    val filtered = remember(query, entries) {
        if (query.isBlank()) entries
        else entries.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }
    }

    Column(Modifier.fillMaxSize()) {
        Text("كل التطبيقات باسم الحزمة. دوس تطبيق تحطه مبرمج أو مراجع على طول.", color = Dim, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("دوّر بالاسم أو الحزمة") }, modifier = Modifier.fillMaxWidth(), singleLine = true
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = showAll, onCheckedChange = { showAll = it })
            Text("اعرض كل الحزم (حتى اللي من غير أيقونة)", color = Dim, fontSize = 11.sp)
        }
        if (note.isNotBlank()) Text(note, color = Accent, fontSize = 11.sp)
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(filtered, key = { it.pkg }) { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(ctx, e.pkg, 34)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            if (Adapters.isKnown(e.pkg)) {
                                Spacer(Modifier.width(6.dp))
                                Text("AI", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            e.pkg + if (e.hasLauncher) "" else "  (من غير أيقونة)",
                            color = Dim, fontSize = 10.sp, fontFamily = FontFamily.Monospace
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { copy(ctx, e.pkg); note = "اتنسخ: ${e.pkg}" }) { Text("انسخ", fontSize = 11.sp) }
                    TextButton(onClick = {
                        applyRole(ctx, "planner", RoleCfg(pkg = e.pkg, label = e.label, mode = MODE_APP))
                        note = "المخطط بقى ${e.label}"
                    }) { Text("مخطط", fontSize = 11.sp) }
                    TextButton(onClick = {
                        applyRole(ctx, "coder", RoleCfg(pkg = e.pkg, label = e.label, mode = MODE_APP))
                        note = "المبرمج بقى ${e.label}"
                    }) { Text("مبرمج", fontSize = 11.sp) }
                    TextButton(onClick = {
                        applyRole(ctx, "reviewer", RoleCfg(pkg = e.pkg, label = e.label, mode = MODE_APP))
                        note = "المراجع بقى ${e.label}"
                    }) { Text("مراجع", fontSize = 11.sp) }
                }
                HorizontalDivider(color = Color(0xFF232A34))
            }
        }
    }
}


@Composable
private fun ModelRow(
    spec: ModelSpec,
    selected: Boolean,
    downloaded: Boolean,
    downloading: Boolean,
    progress: Int,
    gotBytes: Long,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF12281C) else Panel),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selected, onClick = onSelect)
                Column(Modifier.weight(1f)) {
                    Text(spec.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(spec.speedNote, color = Blue, fontSize = 10.sp)
                    Text(
                        "${spec.fileName} • ${OutputFiles.human(spec.bytes)}" + if (downloaded) " • متحمّل ✓" else "",
                        color = if (downloaded) Accent else Dim, fontSize = 10.sp, fontFamily = FontFamily.Monospace
                    )
                }
            }
            if (downloading) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                Text("$progress% • ${OutputFiles.human(gotBytes)}", color = Dim, fontSize = 10.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onDownload, enabled = !downloading) {
                    Text(if (downloaded) "نزّل تاني" else "نزّل", fontSize = 12.sp)
                }
                if (downloaded) OutlinedButton(onClick = onDelete) { Text("امسح", fontSize = 12.sp) }
            }
        }
    }
}

@Composable
internal fun ApiScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var model by remember { mutableStateOf(ApiKeyStore.model(ctx)) }
    val keys = remember { mutableStateListOf(*Array(ApiKeys.SLOTS) { ApiKeys.key(ctx, it) }) }
    val results = remember { mutableStateListOf(*Array(ApiKeys.SLOTS) { "" }) }
    var busySlot by remember { mutableStateOf(-1) }
    val roles = listOf("المخطط", "المبرمج", "المراجع")
    val slots = remember { mutableStateListOf(*Array(3) { ApiKeys.slotFor(ctx, roles[it]) }) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(10.dp)) {
                Text("Gemini API", color = Accent, fontWeight = FontWeight.Bold)
                Text(
                    "المسار الأساسي: التطبيق بينادي Gemini بمفاتيحك المجانية. أسرع بكتير من الكتابة جوه التطبيقات، " +
                        "ومحتاج نت. المفاتيح بتتخزن مشفّرة على الجهاز، ومش بتظهر في أي لوج ولا في أي ملف بيتشارك.",
                    color = Dim, fontSize = 11.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it; ApiKeyStore.setModel(ctx, it) },
                    label = { Text("الموديل") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                )
                Text(
                    "الاحتياطي لو الموديل مش موجود: ${GeminiApi.FALLBACK_MODEL}",
                    color = Dim, fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("المفاتيح (${ApiKeys.SLOTS})", color = Dim, fontSize = 11.sp)
        for (i in 0 until ApiKeys.SLOTS) {
            Spacer(Modifier.height(6.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("مفتاح #${i + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                        Text(ApiKeys.masked(ctx, i), color = Dim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    OutlinedTextField(
                        value = keys[i],
                        onValueChange = { keys[i] = it; ApiKeys.setKey(ctx, i, it) },
                        label = { Text("المفتاح") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                busySlot = i
                                results[i] = "بجرّب…"
                                scope.launch {
                                    val r = GeminiApi.generate(
                                        UrlConnectionTransport(),
                                        keys[i],
                                        model,
                                        "انت مساعد مختصر.",
                                        "اكتب كلمة: تمام",
                                        16
                                    )
                                    results[i] = if (r.ok) {
                                        "شغال ✓ • ${r.latencyMs} مللي • برومبت ${r.promptTokens} • رد ${r.outputTokens}"
                                    } else {
                                        "فشل: ${r.errorMessage}"
                                    }
                                    busySlot = -1
                                }
                            },
                            enabled = busySlot == -1
                        ) { Text(if (busySlot == i) "…" else "جرّب", fontSize = 12.sp) }
                        Spacer(Modifier.width(8.dp))
                        if (results[i].isNotBlank()) {
                            Text(
                                results[i],
                                color = if (results[i].startsWith("شغال")) Accent else Warn,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("كل دور على أنهي مفتاح", color = Dim, fontSize = 11.sp)
        roles.forEachIndexed { ri, role ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(role, color = Body, fontSize = 12.sp, modifier = Modifier.width(70.dp))
                for (s in 0 until ApiKeys.SLOTS) {
                    FilterChip(
                        selected = slots[ri] == s,
                        onClick = {
                            slots[ri] = s
                            ApiKeys.setSlotFor(ctx, role, s)
                        },
                        label = { Text("#${s + 1}", fontSize = 11.sp) },
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }
        Text(
            "لو مفتاح رجّع حصة خلصت، التطبيق بيلف على اللي بعده لوحده، واللوج بيقول أنهي مفتاح خدم.",
            color = Dim, fontSize = 10.sp
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun BrainScreen() {
    val ctx = LocalContext.current
    val st by LocalBrain.state.collectAsState()
    val scope = rememberCoroutineScope()
    var test by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ModelSpec?>(null) }

    LaunchedEffect(Unit) { LocalBrain.refresh(ctx) }

    pendingDelete?.let { spec ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("تمسح ${spec.label}؟") },
            text = { Text("الملف ${spec.fileName} (${OutputFiles.human(spec.bytes)}) هيتشال من التخزين. تقدر تنزّله تاني بعدين.") },
            confirmButton = {
                TextButton(onClick = {
                    LocalBrain.deleteModel(ctx, spec)
                    pendingDelete = null
                }) { Text("امسح") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("إلغاء") } }
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(10.dp)) {
                Text("الدماغ المحلي", color = Accent, fontWeight = FontWeight.Bold)
                Text(
                    "موديل Qwen3 بـ4-bit جوه التطبيق على llama.cpp (CPU، من غير NPU). " +
                        "شغله إنه يختار خطوة الشاشة الجاية بس، مش يكتب كود. " +
                        "لو مش محمّل أو مش شغال، فريق بيكمّل بطريقته العادية.",
                    color = Dim, fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "المكتبة الأصلية: ${if (st.libOk) "موجودة ✓" else "مش موجودة ✗"}",
                    color = if (st.libOk) Accent else Red, fontSize = 12.sp
                )
                Text(
                    "الحالة: " + when {
                        st.loading -> "بيتحمّل…"
                        st.loaded -> "شغال ✓"
                        else -> "واقف"
                    },
                    color = if (st.loaded) Accent else Dim, fontSize = 12.sp
                )
                Text(LocalBrain.speedLine(), color = Dim, fontSize = 11.sp)
                Text(LocalBrain.detailLine(), color = Dim, fontSize = 10.sp)
                if (st.note.isNotBlank()) Text(st.note, color = Warn, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = st.enabled, onCheckedChange = { LocalBrain.setEnabled(ctx, it) })
                    Spacer(Modifier.width(6.dp))
                    Text("استخدم الدماغ المحلي في اختيار الخطوات", color = Body, fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("اختار موديل", color = Dim, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        LocalBrain.MODELS.forEach { spec ->
            ModelRow(
                spec = spec,
                selected = st.selectedId == spec.id,
                downloaded = st.downloadedIds.contains(spec.id),
                downloading = st.downloadingId == spec.id,
                progress = if (st.downloadingId == spec.id) st.progress else 0,
                gotBytes = if (st.downloadingId == spec.id) st.gotBytes else 0,
                onSelect = { LocalBrain.selectModel(ctx, spec) },
                onDownload = { LocalBrain.download(ctx, spec) },
                onDelete = { pendingDelete = spec }
            )
            Spacer(Modifier.height(6.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = { LocalBrain.load(ctx) },
                enabled = st.libOk && st.downloadedIds.contains(st.selectedId) && !st.loaded && !st.loading
            ) { Text(if (st.loaded) "الموديل شغال" else "حمّل الموديل في الرام", fontSize = 12.sp) }
            if (st.loaded) OutlinedButton(onClick = { LocalBrain.unload() }) { Text("اقفله", fontSize = 12.sp) }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                busy = true
                scope.launch {
                    val tree = withContext(Dispatchers.Default) { Nodes.brainTree() }
                    val out = LocalBrain.rawDecide(
                        "اختار خطوة واحدة عشان أكتب رسالة في خانة الكتابة وأضغط إرسال", tree.text, emptyList()
                    )
                    test = if (out.isBlank()) {
                        "مفيش رد.\n${LocalBrain.detailLine()}"
                    } else {
                        "النص:\n$out\n\nالتفاصيل: ${LocalBrain.detailLine()}"
                    }
                    busy = false
                }
            },
            enabled = st.loaded && !busy
        ) { Text(if (busy) "…" else "جرّب الدماغ على الشاشة الحالية", fontSize = 12.sp) }

        Spacer(Modifier.height(10.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF2A1D12))) {
            Column(Modifier.padding(10.dp)) {
                Text("التكلفة", color = Warn, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(
                    "1.7B: 1.03 جيجا تخزين + حوالي 1.4–1.8 جيجا رام وقت الشغل.\n" +
                        "0.6B: 0.37 جيجا تخزين + حوالي 0.8–1.0 جيجا رام.\n" +
                        "على 6 جيجا رام ومع جيمناي مفتوح، 1.7B ممكن يخلي النظام يقتل التطبيق. " +
                        "لو حصل كده، استخدم 0.6B أو اقفل الدماغ المحلي.",
                    color = Dim, fontSize = 11.sp
                )
            }
        }

        if (test.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text("رد الموديل الخام", color = Accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                SelectionContainer {
                    Text(test, modifier = Modifier.fillMaxWidth().padding(8.dp), color = Body, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun DebugScreen() {
    val ctx = LocalContext.current
    val shot by Capture.shot.collectAsState()
    val countdown by Capture.countdown.collectAsState()
    var instant by remember { mutableStateOf("") }
    var nonce by remember { mutableStateOf(0) }

    LaunchedEffect(nonce) {
        if (nonce == 0) return@LaunchedEffect
        instant = withContext(Dispatchers.Default) { Foreground.refresh() + "\n\n" + Nodes.dump() }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(10.dp)) {
                Text("تشخيص الشاشة", color = Accent, fontWeight = FontWeight.Bold)
                Text(
                    "دوس «صوّر بعد 5 ثواني»، وانت بتروح تفتح التطبيق اللي عايزه وتسيب الموبايل. " +
                        "في آخر العد بنصوّر الشاشة اللي قدامك، وترجع هنا تلاقي الشجرة باسم الحزمة.",
                    color = Dim, fontSize = 11.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { Capture.start(5) }, enabled = countdown == 0) {
                        Text(if (countdown > 0) "استنى… $countdown" else "صوّر بعد 5 ثواني")
                    }
                    OutlinedButton(onClick = { nonce++ }) { Text("صوّر فورًا") }
                }
                if (countdown > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text("افتح التطبيق التاني دلوقتي. فاضل $countdown ثانية.", color = Warn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        val current = shot
        if (current != null) {
            Text("آخر تصوير: ${current.at} • الحزمة: ${current.pkg}", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { copy(ctx, current.dump) }) { Text("انسخ الشجرة") }
                TextButton(onClick = { copy(ctx, current.pkg) }) { Text("انسخ الحزمة") }
                TextButton(onClick = { Capture.clear() }) { Text("امسح") }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                SelectionContainer {
                    Text(
                        current.dump,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(8.dp).verticalScroll(rememberScrollState()),
                        color = Color(0xFFCBD5E1), fontSize = 10.sp, fontFamily = FontFamily.Monospace
                    )
                }
            }
        } else {
            Text("مفيش تصوير لسه. «صوّر فورًا» بيصوّر فريق نفسه، فاستخدم زرار الخمس ثواني.", color = Dim, fontSize = 11.sp)
        }

        if (instant.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text("تصوير فوري", color = Warn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                SelectionContainer {
                    Text(
                        instant,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).padding(8.dp).verticalScroll(rememberScrollState()),
                        color = Color(0xFFCBD5E1), fontSize = 10.sp, fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AppIcon(ctx: Context, pkg: String, size: Int) {
    val bmp by produceState<ImageBitmap?>(initialValue = Icons.cached(pkg), key1 = pkg) {
        if (value == null) value = Icons.load(ctx, pkg)
    }
    val b = bmp
    if (b != null) {
        Image(bitmap = b, contentDescription = pkg, modifier = Modifier.size(size.dp).clip(RoundedCornerShape(8.dp)))
    } else {
        Box(Modifier.size(size.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF2A3340)))
    }
}

object Icons {
    private val cache = android.util.LruCache<String, ImageBitmap>(400)

    fun cached(pkg: String): ImageBitmap? = cache.get(pkg)

    suspend fun load(ctx: Context, pkg: String): ImageBitmap? {
        cache.get(pkg)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val d = ctx.packageManager.getApplicationIcon(pkg)
                val bmp = d.toBitmap(96, 96).asImageBitmap()
                cache.put(pkg, bmp)
                bmp
            } catch (e: Exception) {
                null
            }
        }
    }
}

private fun installed(ctx: Context, pkg: String): Boolean = try {
    ctx.packageManager.getPackageInfo(pkg, 0)
    true
} catch (e: Exception) {
    false
}

private fun applyRole(ctx: Context, role: String, cfg: RoleCfg) {
    when (role) {
        "planner" -> Engine.setPlanner(cfg)
        "coder" -> Engine.setCoder(cfg)
        "reviewer" -> Engine.setReviewer(cfg)
    }
    Sel.set(ctx, role, cfg)
}

private fun pkgOf(id: String): String = Adapters.known.firstOrNull { it.id == id }?.packageName ?: ""

private fun bootstrapSelection(ctx: Context) {
    val st = Engine.state.value
    if (!st.planner.configured()) {
        val saved = Sel.get(ctx, "planner")
        Engine.setPlanner(if (saved.configured() && saved.mode.isNotBlank()) saved else RoleCfg(mode = MODE_API))
    }
    if (!st.coder.configured()) {
        val saved = Sel.get(ctx, "coder")
        Engine.setCoder(if (saved.configured() && saved.mode.isNotBlank()) saved else RoleCfg(mode = MODE_API))
    }
    if (!Engine.state.value.reviewer.configured()) {
        val saved = Sel.get(ctx, "reviewer")
        Engine.setReviewer(if (saved.configured() && saved.mode.isNotBlank()) saved else RoleCfg(mode = MODE_API))
    }
}

private fun copy(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("fareek", text))
}

private fun share(ctx: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(i, "ابعت الكود").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun shareFile(ctx: Context, path: String) {
    val f = File(path)
    if (!f.exists()) return
    try {
        val uri = OutputFiles.uri(ctx, f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = OutputFiles.mime(f)
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, f.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "ابعت الملف").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
    }
}

private fun openFile(ctx: Context, path: String) {
    val f = File(path)
    if (!f.exists()) return
    try {
        val uri = OutputFiles.uri(ctx, f)
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, OutputFiles.mime(f))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(Intent.createChooser(i, "افتح بـ").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
    }
}
