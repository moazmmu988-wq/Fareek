package com.moaz.fareek

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class BrainState(
    val enabled: Boolean = false,
    val libOk: Boolean = false,
    val downloaded: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val gotBytes: Long = 0,
    val totalBytes: Long = 0,
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val note: String = ""
)

/**
 * الدماغ المحلي: Qwen2.5-1.5B-Instruct Q4_K_M عبر llama.cpp.
 * بيشتغل بس لو الملف اتحمّل والخدمة شغالة. لو أي حاجة ناقصة، التطبيق بيكمّل بالطريقة العادية.
 */
object LocalBrain {

    const val FILE_NAME = "qwen2.5-1.5b-instruct-q4_k_m.gguf"
    const val MODEL_URL =
        "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf"
    const val TOTAL_BYTES = 1_117_320_736L

    external fun nativeLoad(path: String): Boolean
    external fun nativeReady(): Boolean
    external fun nativeGenerate(prompt: String, maxTokens: Int, threads: Int, nCtx: Int): String
    external fun nativeFree()

    private val libOk: Boolean = try {
        System.loadLibrary("fareek_llama")
        true
    } catch (t: Throwable) {
        Log.e("FareekBrain", "native library not loadable: ${t.message}")
        false
    }

    private val _state = MutableStateFlow(BrainState(libOk = libOk))
    val state = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("fareek_prefs", Context.MODE_PRIVATE)

    fun modelFile(ctx: Context): File {
        val d = File(ctx.filesDir, "models")
        if (!d.exists()) d.mkdirs()
        return File(d, FILE_NAME)
    }

    fun isDownloaded(ctx: Context): Boolean {
        val f = modelFile(ctx)
        return f.exists() && f.length() >= TOTAL_BYTES - 8L * 1024 * 1024
    }

    fun isEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean("local_brain", false)

    fun isReady(ctx: Context): Boolean = libOk && isDownloaded(ctx) && nativeReady()

    fun refresh(ctx: Context) {
        _state.value = _state.value.copy(
            enabled = isEnabled(ctx),
            libOk = libOk,
            downloaded = isDownloaded(ctx),
            loaded = libOk && nativeReady(),
            totalBytes = if (isDownloaded(ctx)) modelFile(ctx).length() else 0L
        )
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("local_brain", on).apply()
        _state.value = _state.value.copy(enabled = on)
    }

    fun download(ctx: Context) {
        if (_state.value.downloading) return
        scope.launch {
            val target = modelFile(ctx)
            val part = File(target.parentFile, "$FILE_NAME.part")
            _state.value = _state.value.copy(downloading = true, progress = 0, gotBytes = 0, note = "بنزّل…")
            try {
                val conn = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Fareek/2.0")
                }
                conn.connect()
                val code = conn.responseCode
                if (code !in 200..299) {
                    _state.value = _state.value.copy(downloading = false, note = "السيرفر رجّع $code")
                    return@launch
                }
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: TOTAL_BYTES
                var got = 0L
                var lastTick = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(part).use { out ->
                        val buf = ByteArray(256 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            got += n
                            if (got - lastTick > 4L * 1024 * 1024) {
                                lastTick = got
                                val p = ((got * 100) / total).toInt().coerceIn(0, 100)
                                _state.value = _state.value.copy(progress = p, gotBytes = got, totalBytes = total)
                            }
                        }
                    }
                }
                if (got < total - 8L * 1024 * 1024) {
                    part.delete()
                    _state.value = _state.value.copy(downloading = false, note = "الملف ناقص ($got من $total)")
                    return@launch
                }
                // تأكيد بسيط: أول 4 بايت لازم يكونوا GGUF
                val head = ByteArray(4)
                part.inputStream().use { it.read(head) }
                if (String(head) != "GGUF") {
                    part.delete()
                    _state.value = _state.value.copy(downloading = false, note = "الملف مش GGUF صالح")
                    return@launch
                }
                if (target.exists()) target.delete()
                part.renameTo(target)
                _state.value = _state.value.copy(
                    downloading = false, progress = 100, gotBytes = got, downloaded = true,
                    note = "اتحمّل (${got / (1024 * 1024)} ميجا)"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(downloading = false, note = "التحميل وقف: ${e.message}")
            }
        }
    }

    fun deleteModel(ctx: Context) {
        unload()
        modelFile(ctx).delete()
        _state.value = _state.value.copy(downloaded = false, progress = 0, gotBytes = 0, totalBytes = 0, note = "اتمسح")
    }

    fun load(ctx: Context) {
        if (!libOk) {
            _state.value = _state.value.copy(note = "المكتبة الأصلية مش موجودة في النسخة دي")
            return
        }
        if (!isDownloaded(ctx)) {
            _state.value = _state.value.copy(note = "نزّل الموديل الأول")
            return
        }
        if (nativeReady()) {
            _state.value = _state.value.copy(loaded = true)
            return
        }
        scope.launch {
            _state.value = _state.value.copy(loading = true, note = "بحمّل الموديل…")
            val ok = withContext(Dispatchers.Default) { nativeLoad(modelFile(ctx).absolutePath) }
            _state.value = _state.value.copy(
                loading = false, loaded = ok,
                note = if (ok) "الموديل شغال" else "الموديل مش راضي يتحمّل (الرام؟)"
            )
        }
    }

    fun unload() {
        if (!libOk) return
        try {
            nativeFree()
        } catch (e: Exception) {
        }
        _state.value = _state.value.copy(loaded = false)
    }

    /** بيسأل الموديل قرار واحد ويرجّع النص الخام. */
    suspend fun rawDecide(goal: String, tree: String, history: List<String>, maxTokens: Int = 96): String {
        if (!libOk || !nativeReady()) return ""
        val sys = "انت طبقة قرار جوه تطبيق أندرويد. بتشوف شجرة الشاشة وبتختار خطوة واحدة بس. " +
            "ممنوع أي كلام غير JSON. ممنوع شرح."
        val user = buildString {
            append("الهدف: ").append(goal).append("\n\n")
            append("الشجرة (كل سطر: رقم: وصف):\n").append(tree.take(2600)).append("\n\n")
            append("الخطوات اللي عملتها: ").append(if (history.isEmpty()) "مفيش" else history.takeLast(6).joinToString(" | ")).append("\n\n")
            append("اختار خطوة واحدة. الأشكال المسموحة:\n")
            append("{\"action\":\"TAP\",\"node\":رقم}\n")
            append("{\"action\":\"SET_TEXT\",\"node\":رقم,\"text\":\"@PROMPT\"}\n")
            append("{\"action\":\"WAIT\"}\n")
            append("{\"action\":\"DONE\"}\n")
            append("{\"action\":\"FAIL\",\"reason\":\"...\"}\n")
            append("رد بـJSON بس.")
        }
        val prompt = "<|im_start|>system\n$sys<|im_end|>\n<|im_start|>user\n$user<|im_end|>\n<|im_start|>assistant\n"
        return try {
            withTimeout(90_000) {
                withContext(Dispatchers.Default) { nativeGenerate(prompt, maxTokens, 4, 2048) }
            }
        } catch (e: Exception) {
            ""
        }
    }

    suspend fun decide(goal: String, tree: String, history: List<String>): JSONObject? {
        val raw = rawDecide(goal, tree, history)
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            JSONObject(raw.substring(start, end + 1))
        } catch (e: Exception) {
            null
        }
    }
}
