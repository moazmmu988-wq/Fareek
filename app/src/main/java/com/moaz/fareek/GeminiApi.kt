package com.moaz.fareek

import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/** نتيجة نداء واحد للموديل. */
data class ApiResult(
    val ok: Boolean = false,
    val keyIndex: Int = -1,
    val model: String = "",
    val note: String = "",
    val text: String = "",
    val promptTokens: Int = 0,
    val outputTokens: Int = 0,
    val latencyMs: Long = 0,
    val attempts: Int = 1,
    val errorKind: ApiErrorKind = ApiErrorKind.NONE,
    val errorMessage: String = ""
)

enum class ApiErrorKind { NONE, BAD_KEY, QUOTA, NOT_FOUND, NETWORK, TIMEOUT, BAD_REQUEST, SERVER, EMPTY }

data class HttpResponse(val code: Int, val body: String)

/** طبقة الاتصال، متبدلة في الاختبارات. */
interface HttpTransport {
    suspend fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int): HttpResponse
}

class UrlConnectionTransport : HttpTransport {
    override suspend fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int): HttpResponse {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).readText()
            } ?: ""
            return HttpResponse(code, text)
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * عميل Gemini API. كل المنطق هنا نقي (بدون أندرويد) عشان يتختبر من غير جهاز.
 */
object GeminiApi {

    const val BASE = "https://generativelanguage.googleapis.com/v1beta/models/"
    const val DEFAULT_MODEL = "gemini-2.5-flash"
    const val FALLBACK_MODEL = "gemini-2.5-flash-lite"
    const val MAX_RETRIES = 2

    fun buildRequest(system: String, user: String, maxTokens: Int, temperature: Double = 0.2): String {
        val root = JSONObject()
        val sys = JSONObject()
        sys.put("parts", JSONArray().put(JSONObject().put("text", system)))
        root.put("systemInstruction", sys)
        val contents = JSONArray()
        val msg = JSONObject()
        msg.put("role", "user")
        msg.put("parts", JSONArray().put(JSONObject().put("text", user)))
        contents.put(msg)
        root.put("contents", contents)
        val gen = JSONObject()
        gen.put("maxOutputTokens", maxTokens)
        gen.put("temperature", temperature)
        root.put("generationConfig", gen)
        return root.toString()
    }

    fun url(model: String, key: String): String =
        BASE + model.trim() + ":generateContent?key=" + key.trim()

    fun parseSuccess(body: String): ApiResult {
        val root = try {
            JSONObject(body)
        } catch (e: Exception) {
            return ApiResult(errorKind = ApiErrorKind.SERVER, errorMessage = "رد غير مفهوم من السيرفر")
        }
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            return ApiResult(
                errorKind = ApiErrorKind.EMPTY,
                errorMessage = if (blockReason.isNotBlank()) "الطلب اترفض من فلتر المحتوى ($blockReason)" else "السيرفر رجّع رد فاضي"
            )
        }
        val first = candidates.optJSONObject(0)
        val parts = first?.optJSONObject("content")?.optJSONArray("parts")
        val sb = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (t.isNotEmpty()) sb.append(t)
            }
        }
        val usage = root.optJSONObject("usageMetadata")
        val text = sb.toString()
        if (text.isBlank()) {
            val finish = first?.optString("finishReason").orEmpty()
            return ApiResult(
                errorKind = ApiErrorKind.EMPTY,
                errorMessage = "الموديل مرجّعش نص" + if (finish.isNotBlank()) " (finishReason=$finish)" else "",
                promptTokens = usage?.optInt("promptTokenCount", 0) ?: 0
            )
        }
        return ApiResult(
            ok = true,
            text = text,
            promptTokens = usage?.optInt("promptTokenCount", 0) ?: 0,
            outputTokens = usage?.optInt("candidatesTokenCount", 0) ?: 0
        )
    }

    fun mapError(code: Int, body: String): ApiResult {
        val message = try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (e: Exception) {
            ""
        }
        val status = try {
            JSONObject(body).optJSONObject("error")?.optString("status").orEmpty()
        } catch (e: Exception) {
            ""
        }
        val kind = when {
            code == 400 && (status == "INVALID_ARGUMENT" || message.contains("API key", true)) -> ApiErrorKind.BAD_KEY
            code == 401 || code == 403 -> ApiErrorKind.BAD_KEY
            code == 404 -> ApiErrorKind.NOT_FOUND
            code == 429 -> ApiErrorKind.QUOTA
            code in 500..599 -> ApiErrorKind.SERVER
            code == 400 -> ApiErrorKind.BAD_REQUEST
            else -> ApiErrorKind.SERVER
        }
        val human = when (kind) {
            ApiErrorKind.BAD_KEY -> "المفتاح مش مقبول (HTTP $code). راجع المفتاح في تاب API."
            ApiErrorKind.NOT_FOUND -> "الموديل مش موجود (HTTP 404). جرّب اسم موديل تاني زي gemini-2.5-flash."
            ApiErrorKind.QUOTA -> "خلصت الحصة أو عدّيت الحد (HTTP 429). استنى شوية أو استخدم مفتاح تاني."
            ApiErrorKind.BAD_REQUEST -> "الطلب نفسه غلط (HTTP 400)" + if (message.isNotBlank()) ": $message" else ""
            ApiErrorKind.SERVER -> "السيرفر رجّع خطأ (HTTP $code)" + if (message.isNotBlank()) ": $message" else ""
            else -> "خطأ غير متوقع (HTTP $code)"
        }
        return ApiResult(errorKind = kind, errorMessage = human)
    }

    /**
     * بيلف على المفاتيح: لو مفتاح رجّع حصة/مرفوض/خطأ سيرفر، يروح للي بعده.
     * ولو الموديل مش موجود، بيجرّب موديل احتياطي معروف.
     */
    suspend fun generateRotating(
        transport: HttpTransport,
        keys: List<String>,
        startIndex: Int,
        model: String,
        system: String,
        user: String,
        maxTokens: Int,
        timeoutMs: Int = 90_000,
        sleep: suspend (Long) -> Unit = { delay(it) },
        onNote: (String) -> Unit = {}
    ): ApiResult {
        val usable = keys.indices.filter { keys[it].isNotBlank() }
        if (usable.isEmpty()) {
            return ApiResult(errorKind = ApiErrorKind.BAD_KEY, errorMessage = "مفيش أي مفتاح متسجل. حط مفتاح في تاب API.")
        }
        val order = (0 until keys.size).map { (startIndex + it) % keys.size }.filter { usable.contains(it) }
        val failures = ArrayList<String>()
        var last = ApiResult()

        for (idx in order) {
            var r = generate(transport, keys[idx], model, system, user, maxTokens, timeoutMs, 1, sleep)
            r = r.copy(keyIndex = idx, model = model)
            if (!r.ok && r.errorKind == ApiErrorKind.NOT_FOUND && model != FALLBACK_MODEL) {
                onNote("الموديل $model مش موجود، بجرّب $FALLBACK_MODEL")
                val alt = generate(transport, keys[idx], FALLBACK_MODEL, system, user, maxTokens, timeoutMs, 1, sleep)
                if (alt.ok) {
                    return alt.copy(keyIndex = idx, model = FALLBACK_MODEL, note = "الموديل $model مش موجود، اشتغلت بـ$FALLBACK_MODEL")
                }
                r = alt.copy(keyIndex = idx, model = FALLBACK_MODEL)
            }
            if (r.ok) return r
            failures.add("#${idx + 1} ${shortReason(r.errorKind)}")
            last = r
            if (r.errorKind == ApiErrorKind.NETWORK || r.errorKind == ApiErrorKind.TIMEOUT) {
                // لو النت قاطع، مش هيفرق نلف على مفاتيح تانية
                break
            }
        }

        val summary = failures.joinToString("، ")
        return last.copy(
            ok = false,
            errorMessage = when (last.errorKind) {
                ApiErrorKind.NETWORK, ApiErrorKind.TIMEOUT -> last.errorMessage
                else -> "كل المفاتيح فشلت: $summary. ${last.errorMessage}"
            }
        )
    }

    private fun shortReason(kind: ApiErrorKind): String = when (kind) {
        ApiErrorKind.BAD_KEY -> "المفتاح مرفوض"
        ApiErrorKind.QUOTA -> "الحصة خلصت"
        ApiErrorKind.NOT_FOUND -> "الموديل مش موجود"
        ApiErrorKind.NETWORK -> "مفيش نت"
        ApiErrorKind.TIMEOUT -> "مردّش في الوقت"
        ApiErrorKind.BAD_REQUEST -> "الطلب غلط"
        ApiErrorKind.SERVER -> "خطأ سيرفر"
        ApiErrorKind.EMPTY -> "رد فاضي"
        ApiErrorKind.NONE -> "خطأ"
    }

    /** نداء واحد، مع إعادة محاولة على 429/5xx بانتظار متزايد. */
    suspend fun generate(
        transport: HttpTransport,
        key: String,
        model: String,
        system: String,
        user: String,
        maxTokens: Int,
        timeoutMs: Int = 90_000,
        maxAttempts: Int = MAX_RETRIES,
        sleep: suspend (Long) -> Unit = { delay(it) }
    ): ApiResult {
        if (key.isBlank()) {
            return ApiResult(errorKind = ApiErrorKind.BAD_KEY, errorMessage = "مفيش مفتاح. حطه في تاب API.")
        }
        if (model.isBlank()) {
            return ApiResult(errorKind = ApiErrorKind.NOT_FOUND, errorMessage = "مفيش اسم موديل.")
        }
        val body = buildRequest(system, user, maxTokens)
        val started = System.currentTimeMillis()
        var attempt = 0
        var last = ApiResult()
        val limit = maxAttempts.coerceAtLeast(1)
        while (attempt < limit) {
            attempt++
            val resp = try {
                transport.post(url(model, key), emptyMap(), body, timeoutMs)
            } catch (e: SocketTimeoutException) {
                last = ApiResult(
                    errorKind = ApiErrorKind.TIMEOUT,
                    errorMessage = "السيرفر مردّش في ${timeoutMs / 1000} ثانية. جرّب تاني.",
                    attempts = attempt
                )
                continue
            } catch (e: Exception) {
                last = ApiResult(
                    errorKind = ApiErrorKind.NETWORK,
                    errorMessage = "مفيش نت أو الاتصال اتقطع: ${e.message}",
                    attempts = attempt
                )
                continue
            }
            val elapsed = System.currentTimeMillis() - started
            if (resp.code in 200..299) {
                val parsed = parseSuccess(resp.body)
                return parsed.copy(latencyMs = elapsed, attempts = attempt)
            }
            val err = mapError(resp.code, resp.body).copy(latencyMs = elapsed, attempts = attempt)
            last = err
            val retryable = resp.code == 429 || resp.code in 500..599
            if (!retryable || attempt >= limit) return err
            sleep(1500L * attempt)
        }
        return last
    }
}
