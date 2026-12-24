package com.moaz.fareek

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Bg = Color(0xFF0E1116)
private val Panel = Color(0xFF171C24)
private val Accent = Color(0xFF4ADE80)
private val Blue = Color(0xFF60A5FA)
private val Warn = Color(0xFFFBBF24)
private val Red = Color(0xFFF87171)
private val Dim = Color(0xFF9AA4B2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme(primary = Accent, surface = Panel, background = Bg)) {
                    Surface(color = Bg, modifier = Modifier.fillMaxSize()) {
                        FareekApp()
                    }
                }
            }
        }
    }
}

@Composable
fun FareekApp() {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("فريق", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Accent)
            Spacer(Modifier.width(8.dp))
            Text("وكلاء بيتكلموا مع بعض", fontSize = 13.sp, color = Dim)
        }
        Spacer(Modifier.height(12.dp))
        TabRow(selectedTabIndex = tab, containerColor = Panel, contentColor = Accent) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("الشغل") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("تشخيص") })
        }
        Spacer(Modifier.height(12.dp))
        if (tab == 0) WorkScreen() else DebugScreen()
    }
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
    Card(colors = CardDefaults.cardColors(containerColor = if (on) Color(0xFF12281C) else Color(0xFF2A1D12))) {
        Column(Modifier.padding(12.dp)) {
            Text(
                if (on) "خدمة إمكانية الوصول شغالة" else "خدمة إمكانية الوصول مقفولة",
                color = if (on) Accent else Warn, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (on) "فريق يقدر يقرا الشاشة ويكتب فيها."
                else "من غيرها التطبيق مش هيقدر يكتب في جيمناي. دوس الزرار واختار فريق من القائمة.",
                color = Dim, fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(if (on) "إعدادات إمكانية الوصول" else "فعّل الخدمة") }
        }
    }
}

@Composable
private fun WorkScreen() {
    val ctx = LocalContext.current
    val state by Engine.state.collectAsState()
    var task by remember { mutableStateOf("") }
    val logState = rememberLazyListState()

    LaunchedEffect(state.log.size) {
        if (state.log.isNotEmpty()) logState.animateScrollToItem(state.log.size - 1)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ServiceBanner()
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = task,
            onValueChange = { task = it },
            label = { Text("المهمة") },
            placeholder = { Text("مثال: اكتب تطبيق آلة حاسبة بـ Python") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
            enabled = !state.running
        )
        Spacer(Modifier.height(12.dp))

        Text("مين يكتب الكود", color = Dim, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Targets.list.forEach { a ->
                FilterChip(
                    selected = state.coderId == a.id,
                    onClick = { Engine.setCoder(a.id) },
                    enabled = !state.running,
                    label = { Text(a.displayName + if (a.wired) "" else " (لسه)") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("مين يراجع", color = Dim, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Targets.list.forEach { a ->
                FilterChip(
                    selected = state.reviewerId == a.id,
                    onClick = { Engine.setReviewer(a.id) },
                    enabled = !state.running,
                    label = { Text(a.displayName + if (a.wired) "" else " (لسه)") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("عدد الجولات", color = Dim, fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { Engine.setMaxRounds(state.maxRounds - 1) }, enabled = !state.running) { Text("−") }
            Text("  ${state.maxRounds}  ", color = Color.White, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { Engine.setMaxRounds(state.maxRounds + 1) }, enabled = !state.running) { Text("+") }
        }
        Spacer(Modifier.height(12.dp))

        if (state.running) {
            Button(
                onClick = { Engine.stop() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Red)
            ) { Text("وقّف") }
        } else {
            Button(
                onClick = { Engine.start(ctx, task, state.coderId, state.reviewerId, state.maxRounds) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06210F))
            ) { Text("ابدأ", fontWeight = FontWeight.Bold) }
        }

        Spacer(Modifier.height(10.dp))
        Text(state.status, color = if (state.phase == Phase.FAILED) Red else Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)

        if (state.log.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("اللوج", color = Dim, fontSize = 12.sp)
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                LazyColumn(state = logState, modifier = Modifier.fillMaxWidth().height(220.dp).padding(8.dp)) {
                    items(state.log) { line ->
                        Text(line, color = Color(0xFFCBD5E1), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        if (state.code.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("الكود النهائي", color = Accent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { copy(ctx, state.code) }) { Text("انسخ") }
                TextButton(onClick = { share(ctx, state.code) }) { Text("ابعت") }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                SelectionContainer {
                    Text(
                        state.code,
                        modifier = Modifier.fillMaxWidth().padding(10.dp).heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                        color = Color(0xFFE2E8F0), fontSize = 11.sp, fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        if (state.review.isNotBlank() && state.phase != Phase.DONE) {
            Spacer(Modifier.height(14.dp))
            Text("ملاحظات المراجع", color = Warn, fontWeight = FontWeight.Bold)
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                SelectionContainer {
                    Text(
                        state.review,
                        modifier = Modifier.fillMaxWidth().padding(10.dp).heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                        color = Color(0xFFE2E8F0), fontSize = 11.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DebugScreen() {
    val ctx = LocalContext.current
    var dump by remember { mutableStateOf("دوس تحديث بعد ما تفتح التطبيق اللي عايزه.") }
    var pkg by remember { mutableStateOf(Foreground.packageName) }
    var busy by remember { mutableStateOf(false) }
    var nonce by remember { mutableStateOf(0) }

    LaunchedEffect(nonce) {
        busy = true
        dump = withContext(Dispatchers.Default) {
            pkg = Foreground.refresh()
            Nodes.dump()
        }
        busy = false
    }

    Column(Modifier.fillMaxSize()) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(12.dp)) {
                Text("شاشة تشخيص", color = Accent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("التطبيق اللي في المقدمة: ${pkg.ifBlank { "مش معروف" }}", color = Dim, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { nonce++ }, enabled = !busy) { Text(if (busy) "…" else "تحديث") }
                    OutlinedButton(onClick = { copy(ctx, dump) }) { Text("انسخ الشجرة") }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("افتح جيمناي، وارجع هنا، ودوس تحديث. الشجرة دي هي اللي بتبني عليها المحوّلات.", color = Dim, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            SelectionContainer {
                Text(
                    dump,
                    modifier = Modifier.fillMaxSize().padding(8.dp).verticalScroll(rememberScrollState()),
                    color = Color(0xFFCBD5E1), fontSize = 10.sp, fontFamily = FontFamily.Monospace
                )
            }
        }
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
