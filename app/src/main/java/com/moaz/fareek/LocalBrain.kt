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
import java.util.Locale

data class ModelSpec(
    val id: String,
    val label: String,
    val fileName: String,
    val url: String,
    val bytes: Long,
    val speedNote: String
)

data class GenResult(
    val ok: Boolean = false,
    val text: String = "",
    val error: String = "",
    val stage: String = "",
    val promptTokens: Int = 0,
    val genTokens: Int = 0,
    val ms: Long = 0,
    val truncated: Boolean = false
)

data class BrainState(
    val enabled: Boolean = false,
    val libOk: Boolean = false,
    val selectedId: String = "1.7b",
    val downloadedIds: Set<String> = emptySet(),
    val downloadingId: String = "",
    val progress: Int = 0,
    val gotBytes: Long = 0,
    val totalBytes: Long = 0,
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val lastMillis: Long = 0,
    val lastTokens: Int = 0,
    val lastPromptTokens: Int = 0,
    val lastTruncated: Boolean = false,
    val lastError: String = "",
    val lastStage: String = "",
    val note: String = ""
) {
    val tokPerSec: Double
        get() = if (lastMillis > 0) lastTokens * 1000.0 / lastMillis else 0.0
}

/**
 * الدماغ المحلي: Qwen3 بـGGUF عبر llama.cpp (CPU).
 * بيختار خطوة الشاشة بس. لو أي حاجة ناقصة، التطبيق بيكمّل بطرقه العادية.
 */
object LocalBrain {

    const val N_CTX = 2048
    const val TREE_CHARS = 900

    val MODELS = listOf(
        ModelSpec(
            id = "1.7b",
            label = "Qwen3 1.7B (أذكى)",
            fileName = "Qwen3-1.7B-Q4_K_M.gguf",
            url = "https://huggingface.co/unsloth/Qwen3-1.7B-GGUF/resolve/d7f544eead698dbd1f15126ef60b45a1e1933222/Qwen3-1.7B-Q4_K_M.gguf",
            bytes = 1_107_409_472L,
            speedNote = "أذكى واحد، وأبطأهم"
        ),
        ModelSpec(
            id = "1b",
            label = "Llama 3.2 1B (متوازن)",
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            url = "https://huggingface.co/unsloth/Llama-3.2-1B-Instruct-GGUF/resolve/b69aef112e9f895e6f98d7ae0949f72ff09aa401/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            bytes = 807_694_368L,
            speedNote = "أسرع من 1.7B بحوالي الضعف"
        ),
        ModelSpec(
            id = "0.6b",
            label = "Qwen3 0.6B (أسرع)",
            fileName = "Qwen3-0.6B-Q4_K_M.gguf",
            url = "https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/50968a4468ef4233ed78cd7c3de230dd1d61a56b/Qwen3-0.6B-Q4_K_M.gguf",
            bytes = 396_705_472L,
            speedNote = "الأسرع والأخف"
        )
    )

    external fun nativeLoad(path: String): Boolean
    external fun nativeReady(): Boolean
    external fun nativeGenerate(prompt: String, maxTokens: Int, threads: Int, nCtx: Int): String
    external fun nativeFormatChat(system: String, user: String): String
    external fun nativeLastTokens(): Int
    external fun nativeLastMillis(): Long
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

    fun modelDir(ctx: Context): File {
        val d = File(ctx.filesDir, "models")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun selected(ctx: Context): ModelSpec {
        val id = prefs(ctx).getString("brain_model", "1.7b") ?: "1.7b"
        return MODELS.firstOrNull { it.id == id } ?: MODELS[0]
    }

    fun fileFor(ctx: Context, spec: ModelSpec): File = File(modelDir(ctx), spec.fileName)

    fun isDownloaded(ctx: Context, spec: ModelSpec = selected(ctx)): Boolean {
        val f = fileFor(ctx, spec)
        return f.exists() && f.length() >= spec.bytes - 8L * 1024 * 1024
    }

    fun isEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean("local_brain", false)

    fun isReady(ctx: Context): Boolean = libOk && isDownloaded(ctx) && nativeReady()

    fun refresh(ctx: Context) {
        val downloaded = MODELS.filter { isDownloaded(ctx, it) }.map { it.id }.toSet()
        val sel = selected(ctx)
        _state.value = _state.value.copy(
            enabled = isEnabled(ctx),
            libOk = libOk,
            selectedId = sel.id,
            downloadedIds = downloaded,
            loaded = libOk && nativeReady(),
            totalBytes = if (isDownloaded(ctx, sel)) fileFor(ctx, sel).length() else 0L
        )
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("local_brain", on).apply()
        _state.value = _state.value.copy(enabled = on)
    }

    fun selectModel(ctx: Context, spec: ModelSpec) {
        unload()
        prefs(ctx).edit().putString("brain_model", spec.id).apply()
        _state.value = _state.value.copy(selectedId = spec.id, loaded = false, note = "الموديل المختار: ${spec.label}")
        refresh(ctx)
    }

    fun download(ctx: Context, spec: ModelSpec = selected(ctx)) {
        if (_state.value.downloadingId.isNotBlank()) return
        scope.launch {
            val target = fileFor(ctx, spec)
            val part = File(target.parentFile, "${spec.fileName}.part")
            _state.value = _state.value.copy(
                downloadingId = spec.id, progress = 0, gotBytes = 0,
                totalBytes = spec.bytes, note = "بنزّل ${spec.label}…"
            )
            try {
                val conn = (URL(spec.url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Fareek/2.0")
                }
                conn.connect()
                val code = conn.responseCode
                if (code !in 200..299) {
                    _state.value = _state.value.copy(downloadingId = "", note = "السيرفر رجّع $code")
                    return@launch
                }
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: spec.bytes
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
                    _state.value = _state.value.copy(downloadingId = "", note = "الملف ناقص ($got من $total)")
                    return@launch
                }
                val head = ByteArray(4)
                part.inputStream().use { it.read(head) }
                if (String(head) != "GGUF") {
                    part.delete()
                    _state.value = _state.value.copy(downloadingId = "", note = "الملف مش GGUF صالح")
                    return@launch
                }
                if (target.exists()) target.delete()
                part.renameTo(target)
                _state.value = _state.value.copy(
                    downloadingId = "", progress = 100, gotBytes = got,
                    downloadedIds = _state.value.downloadedIds + spec.id,
                    note = "اتحمّل ${spec.label} (${OutputFiles.human(got)})"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(downloadingId = "", note = "التحميل وقف: ${e.message}")
            }
        }
    }

    fun deleteModel(ctx: Context, spec: ModelSpec = selected(ctx)) {
        unload()
        fileFor(ctx, spec).delete()
        _state.value = _state.value.copy(
            downloadedIds = _state.value.downloadedIds - spec.id,
            progress = 0, gotBytes = 0, note = "اتمسح ${spec.label}"
        )
    }

    fun load(ctx: Context) {
        if (!libOk) {
            _state.value = _state.value.copy(note = "المكتبة الأصلية مش موجودة في النسخة دي")
            return
        }
        val spec = selected(ctx)
        if (!isDownloaded(ctx, spec)) {
            _state.value = _state.value.copy(note = "نزّل ${spec.label} الأول")
            return
        }
        if (nativeReady()) {
            _state.value = _state.value.copy(loaded = true)
            return
        }
        scope.launch {
            _state.value = _state.value.copy(loading = true, note = "بحمّل ${spec.label}…")
            val ok = withContext(Dispatchers.Default) { nativeLoad(fileFor(ctx, spec).absolutePath) }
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

    /** بيولّد نص من الموديل ويرجّع كل التفاصيل (نجاح، خطأ، توكنز، وقت). */
    suspend fun generate(prompt: String, maxTokens: Int = 128): GenResult {
        if (!libOk) return GenResult(error = "المكتبة الأصلية مش موجودة في النسخة دي", stage = "lib")
        if (!nativeReady()) return GenResult(error = "الموديل مش محمّل في الرام", stage = "model")
        if (prompt.isBlank()) return GenResult(error = "البرومبت فاضي", stage = "prompt")

        val raw = try {
            withTimeout(180_000) {
                withContext(Dispatchers.Default) { nativeGenerate(prompt, maxTokens, threads(), N_CTX) }
            }
        } catch (e: Exception) {
            val g = GenResult(error = "التوليد اتأخر أو وقع: ${e.message}", stage = "timeout")
            _state.value = _state.value.copy(lastError = g.error, lastStage = g.stage)
            return g
        }
        val g = parseGen(raw)
        _state.value = _state.value.copy(
            lastMillis = g.ms, lastTokens = g.genTokens, lastPromptTokens = g.promptTokens,
            lastTruncated = g.truncated, lastError = g.error, lastStage = g.stage
        )
        Log.i("FareekBrain", "gen ok=${g.ok} stage=${g.stage} prompt=${g.promptTokens} gen=${g.genTokens} ms=${g.ms} trunc=${g.truncated} err=${g.error}")
        return g
    }

    /** عدد أنوية الجهاز، بحد أقصى 8 عشان متسخنش الموبايل على الفاضي. */
    fun threads(): Int = try {
        Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
    } catch (e: Exception) {
        4
    }

    private fun parseGen(raw: String): GenResult {
        if (raw.isBlank()) return GenResult(error = "الطبقة الأصلية مرجّعتش أي حاجة", stage = "native_empty")
        return try {
            val o = JSONObject(raw)
            GenResult(
                ok = o.optBoolean("ok", false),
                text = o.optString("text", ""),
                error = o.optString("error", ""),
                stage = o.optString("stage", ""),
                promptTokens = o.optInt("promptTokens", 0),
                genTokens = o.optInt("genTokens", 0),
                ms = o.optLong("ms", 0),
                truncated = o.optBoolean("truncated", false)
            )
        } catch (e: Exception) {
            GenResult(error = "رد الطبقة الأصلية مش مفهوم: ${raw.take(200)}", stage = "native_parse")
        }
    }

    /** قرار واحد للدماغ: بيرجّع النص الخام، والتفاصيل بتتحفظ في الحالة. */
    suspend fun rawDecide(goal: String, tree: String, history: List<String>, maxTokens: Int = 64): String {
        if (!libOk || !nativeReady()) return ""
        val sys = "انت طبقة قرار جوه تطبيق أندرويد. بتشوف شجرة الشاشة وبتختار خطوة واحدة بس. " +
            "ممنوع أي كلام غير JSON. ممنوع شرح. ممنوع markdown. /no_think"
        val user = buildString {
            append("الهدف: ").append(goal).append("\n\n")
            append("الشجرة (كل سطر: رقم: وصف):\n").append(tree.take(TREE_CHARS)).append("\n\n")
            append("الخطوات اللي عملتها: ")
            append(if (history.isEmpty()) "مفيش" else history.takeLast(6).joinToString(" | "))
            append("\n\nاختار خطوة واحدة. الأشكال المسموحة:\n")
            append("{\"action\":\"TAP\",\"node\":رقم}\n")
            append("{\"action\":\"SET_TEXT\",\"node\":رقم,\"text\":\"@PROMPT\"}\n")
            append("{\"action\":\"WAIT\"}\n")
            append("{\"action\":\"DONE\"}\n")
            append("{\"action\":\"FAIL\",\"reason\":\"...\"}\n")
            append("رد بـJSON بس.")
        }
        val templated = try {
            nativeFormatChat(sys, user)
        } catch (e: Exception) {
            ""
        }
        val prompt = if (templated.isNotBlank()) templated
        else "<|im_start|>system\n$sys<|im_end|>\n<|im_start|>user\n$user<|im_end|>\n<|im_start|>assistant\n"
        val g = generate(prompt, maxTokens)
        if (!g.ok) return ""
        val cleaned = BrainText.stripThinking(g.text)
        if (cleaned != g.text.trim()) Log.i("FareekBrain", "thinking block stripped (${g.text.length} -> ${cleaned.length})")
        return cleaned
    }

    /** توليد نص عادي لدور في الفريق (مخطط/مبرمج/مراجع) لما يتحط عليه الدماغ المحلي. */
    suspend fun roleText(prompt: String, maxTokens: Int = 512): String {
        val g = generate(prompt, maxTokens)
        if (!g.ok) {
            throw AdapterException(
                "الدماغ المحلي فشل (${g.stage}): ${g.error.ifBlank { "مفيش تفاصيل" }}\n" +
                    "برومبت ${g.promptTokens} توكن، اتولّد ${g.genTokens} توكن، ${g.ms} مللي" +
                    (if (g.truncated) "، والبرومبت اتقص عشان يدخل السياق" else "")
            )
        }
        return g.text
    }

    fun detailLine(): String {
        val s = _state.value
        if (s.lastStage.isBlank() && s.lastMillis == 0L) return "لسه مفيش محاولة"
        val err = if (s.lastError.isNotBlank()) " • ${s.lastStage}: ${s.lastError}" else ""
        return String.format(
            Locale.US,
            "برومبت %d توكن • توليد %d توكن • %d مللي%s%s",
            s.lastPromptTokens, s.lastTokens, s.lastMillis,
            if (s.lastTruncated) " • البرومبت اتقص" else "", err
        )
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

    fun speedLine(): String {
        val s = _state.value
        return if (s.lastMillis <= 0) "لسه مفيش قياس"
        else String.format(Locale.US, "آخر قرار: %d مللي، %d توكن، %.1f توكن/ث", s.lastMillis, s.lastTokens, s.tokPerSec)
    }
}
