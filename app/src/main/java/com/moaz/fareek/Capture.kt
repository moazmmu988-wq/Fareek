package com.moaz.fareek

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * التقاط شجرة الشاشة بتاعة أي تطبيق تاني.
 * بتدوس التقاط، بيبدأ عد 5 ثواني، وانت بتروح للتطبيق التاني، وفي آخر العد بنصوّر اللي في المقدمة.
 * الصورة بتتحفظ هنا، فتلاقيها لما ترجع لفريق.
 */
object Capture {

    data class Shot(val pkg: String, val dump: String, val at: String)

    private val _shot = MutableStateFlow<Shot?>(null)
    val shot: StateFlow<Shot?> = _shot.asStateFlow()

    private val _countdown = MutableStateFlow(0)
    val countdown: StateFlow<Int> = _countdown.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun start(seconds: Int = 5) {
        if (_countdown.value > 0) return
        scope.launch {
            for (s in seconds downTo 1) {
                _countdown.value = s
                delay(1000)
            }
            _countdown.value = 0
            val pkg = Foreground.refresh()
            val dump = Nodes.dump()
            _shot.value = Shot(
                pkg = pkg.ifBlank { "مش معروف" },
                dump = dump,
                at = clock.format(Date())
            )
        }
    }

    fun clear() {
        _shot.value = null
    }
}

/** قايمة التطبيقات المتسطّبة: الاسم + اسم الحزمة. */
object Apps {

    data class Entry(val label: String, val pkg: String, val hasLauncher: Boolean)

    fun launcherApps(ctx: Context): List<Entry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = LinkedHashMap<String, Entry>()
        try {
            val list = pm.queryIntentActivities(intent, 0)
            for (ri in list) {
                val pkg = ri.activityInfo?.packageName ?: continue
                val label = try { ri.loadLabel(pm).toString() } catch (e: Exception) { pkg }
                found[pkg] = Entry(label, pkg, true)
            }
        } catch (e: Exception) {
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun allPackages(ctx: Context): List<Entry> {
        val pm = ctx.packageManager
        val withLauncher = launcherApps(ctx).associateBy { it.pkg }
        val out = ArrayList<Entry>()
        try {
            for (pi in pm.getInstalledPackages(0)) {
                val pkg = pi.packageName ?: continue
                val existing = withLauncher[pkg]
                if (existing != null) {
                    out.add(existing)
                } else {
                    val label = try { pi.applicationInfo?.let { pm.getApplicationLabel(it).toString() } ?: pkg } catch (e: Exception) { pkg }
                    out.add(Entry(label, pkg, false))
                }
            }
        } catch (e: Exception) {
        }
        return out.sortedWith(compareByDescending<Entry> { it.hasLauncher }.thenBy { it.label.lowercase() })
    }
}
