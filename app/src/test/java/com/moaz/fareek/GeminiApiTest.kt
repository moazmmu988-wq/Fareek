package com.moaz.fareek

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

private class FakeTransport(
    private val responses: MutableList<Any>,
    private val onPost: (() -> Unit)? = null
) : HttpTransport {
    var calls = 0
        private set
    var lastBody: String = ""
        private set

    override suspend fun post(url: String, headers: Map<String, String>, body: String, timeoutMs: Int): HttpResponse {
        calls++
        lastBody = body
        onPost?.invoke()
        val next = if (responses.isEmpty()) HttpResponse(200, "{}") else responses.removeAt(0)
        return when (next) {
            is HttpResponse -> next
            is SocketTimeoutException -> throw next
            is IOException -> throw next
            else -> HttpResponse(500, "{}")
        }
    }
}

class GeminiApiTest {

    private val okBody = """
        {"candidates":[{"content":{"parts":[{"text":"مرحبا "},{"text":"بالعالم"}]},"finishReason":"STOP"}],
         "usageMetadata":{"promptTokenCount":12,"candidatesTokenCount":7}}
    """.trimIndent()

    @Test fun requestCarriesSystemUserAndBudget() {
        val body = GeminiApi.buildRequest("انت مخطط", "مهمة: آلة حاسبة", 4096)
        val json = JSONObject(body)
        assertEquals("انت مخطط", json.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals("مهمة: آلة حاسبة", json.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals(4096, json.getJSONObject("generationConfig").getInt("maxOutputTokens"))
    }

    @Test fun requestEscapesQuotesAndNewlines() {
        val body = GeminiApi.buildRequest("a\"b", "سطر1\nسطر2", 10)
        val sysText = JSONObject(body)
            .getJSONObject("systemInstruction")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertEquals("a\"b", sysText)
        val userText = JSONObject(body)
            .getJSONArray("contents")
            .getJSONObject(0)
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertEquals("سطر1\nسطر2", userText)
    }

    @Test fun urlHasModelAndKey() {
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=abc",
            GeminiApi.url("gemini-2.5-flash", "abc")
        )
    }

    @Test fun parsesTextAndUsage() {
        val r = GeminiApi.parseSuccess(okBody)
        assertTrue(r.ok)
        assertEquals("مرحبا بالعالم", r.text)
        assertEquals(12, r.promptTokens)
        assertEquals(7, r.outputTokens)
    }

    @Test fun emptyCandidatesIsAnError() {
        val r = GeminiApi.parseSuccess("""{"candidates":[]}""")
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.EMPTY, r.errorKind)
    }

    @Test fun blockedPromptSaysSo() {
        val r = GeminiApi.parseSuccess("""{"promptFeedback":{"blockReason":"SAFETY"},"candidates":[]}""")
        assertFalse(r.ok)
        assertTrue(r.errorMessage.contains("SAFETY"))
    }

    @Test fun errorMapping() {
        assertEquals(ApiErrorKind.BAD_KEY, GeminiApi.mapError(400, """{"error":{"status":"INVALID_ARGUMENT","message":"API key not valid"}}""").errorKind)
        assertEquals(ApiErrorKind.BAD_KEY, GeminiApi.mapError(403, """{"error":{"message":"permission denied"}}""").errorKind)
        assertEquals(ApiErrorKind.NOT_FOUND, GeminiApi.mapError(404, """{"error":{"message":"model not found"}}""").errorKind)
        assertEquals(ApiErrorKind.QUOTA, GeminiApi.mapError(429, """{"error":{"message":"quota"}}""").errorKind)
        assertEquals(ApiErrorKind.SERVER, GeminiApi.mapError(503, "").errorKind)
        assertTrue(GeminiApi.mapError(429, "").errorMessage.contains("الحصة"))
    }

    @Test fun blankKeyFailsFast() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(HttpResponse(200, okBody)))
        val r = GeminiApi.generate(t, "", "m", "s", "u", 10)
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.BAD_KEY, r.errorKind)
        assertEquals(0, t.calls)
    }

    @Test fun retriesOnceOn429ThenSucceeds() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(HttpResponse(429, """{"error":{"message":"quota"}}"""), HttpResponse(200, okBody)))
        var slept = 0L
        val r = GeminiApi.generate(t, "k", "m", "s", "u", 10, sleep = { slept += it })
        assertTrue(r.ok)
        assertEquals(2, t.calls)
        assertEquals(2, r.attempts)
        assertTrue(slept > 0)
    }

    @Test fun givesUpAfterRetriesOn429() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(
            HttpResponse(429, """{"error":{"message":"quota"}}"""),
            HttpResponse(429, """{"error":{"message":"quota"}}""")
        ))
        val r = GeminiApi.generate(t, "k", "m", "s", "u", 10, sleep = { })
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.QUOTA, r.errorKind)
        assertEquals(2, t.calls)
    }

    @Test fun networkFailureIsReportedAsNetwork() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(IOException("no route"), IOException("no route")))
        val r = GeminiApi.generate(t, "k", "m", "s", "u", 10, sleep = { })
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.NETWORK, r.errorKind)
        assertTrue(r.errorMessage.contains("نت"))
    }

    @Test fun timeoutIsReportedAsTimeout() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(SocketTimeoutException("timeout"), SocketTimeoutException("timeout")))
        val r = GeminiApi.generate(t, "k", "m", "s", "u", 10, sleep = { })
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.TIMEOUT, r.errorKind)
    }

    @Test fun serverErrorDoesNotRetryForever() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(HttpResponse(500, ""), HttpResponse(500, "")))
        val r = GeminiApi.generate(t, "k", "m", "s", "u", 10, sleep = { })
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.SERVER, r.errorKind)
        assertEquals(2, t.calls)
    }

    @Test fun fourHundredIsNotRetried() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(HttpResponse(400, """{"error":{"message":"bad"}}""")))
        val r = GeminiApi.generate(t, "k", "m", "s", "u", 10, sleep = { })
        assertFalse(r.ok)
        assertEquals(1, t.calls)
    }
}

class KeyRotationTest {

    private val okBody = """{"candidates":[{"content":{"parts":[{"text":"تمام"}]}}],"usageMetadata":{"promptTokenCount":5,"candidatesTokenCount":2}}"""
    private val quota = """{"error":{"status":"RESOURCE_EXHAUSTED","message":"quota"}}"""
    private val notFound = """{"error":{"status":"NOT_FOUND","message":"model not found"}}"""

    @Test fun rotatesFromQuotaToNextKey() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(HttpResponse(429, quota), HttpResponse(200, okBody)))
        val r = GeminiApi.generateRotating(t, listOf("k0", "k1", "k2", "k3"), 0, "m", "s", "u", 10, sleep = { })
        assertTrue(r.ok)
        assertEquals(1, r.keyIndex)
        assertEquals(2, t.calls)
    }

    @Test fun startsAtTheAssignedSlot() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(HttpResponse(200, okBody)))
        val r = GeminiApi.generateRotating(t, listOf("k0", "k1", "k2", "k3"), 2, "m", "s", "u", 10, sleep = { })
        assertTrue(r.ok)
        assertEquals(2, r.keyIndex)
        assertEquals(1, t.calls)
    }

    @Test fun allKeysQuotaGivesClearMessage() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(
            HttpResponse(429, quota), HttpResponse(429, quota),
            HttpResponse(429, quota), HttpResponse(429, quota)
        ))
        val r = GeminiApi.generateRotating(t, listOf("k0", "k1", "k2", "k3"), 0, "m", "s", "u", 10, sleep = { })
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.QUOTA, r.errorKind)
        assertTrue(r.errorMessage.contains("كل المفاتيح فشلت"))
        assertTrue(r.errorMessage.contains("#1"))
    }

    @Test fun blankKeysAreSkipped() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(HttpResponse(200, okBody)))
        val r = GeminiApi.generateRotating(t, listOf("", "k1", "", ""), 0, "m", "s", "u", 10, sleep = { })
        assertTrue(r.ok)
        assertEquals(1, r.keyIndex)
    }

    @Test fun noKeysAtAllIsBadKey() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>())
        val r = GeminiApi.generateRotating(t, listOf("", "", "", ""), 0, "m", "s", "u", 10, sleep = { })
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.BAD_KEY, r.errorKind)
        assertEquals(0, t.calls)
    }

    @Test fun modelNotFoundFallsBackToKnownModel() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(HttpResponse(404, notFound), HttpResponse(200, okBody)))
        var note = ""
        val r = GeminiApi.generateRotating(
            t, listOf("k0"), 0, "gemini-9-ultra", "s", "u", 10, sleep = { }, onNote = { note = it }
        )
        assertTrue(r.ok)
        assertEquals(GeminiApi.FALLBACK_MODEL, r.model)
        assertTrue(note.contains("مش موجود"))
    }

    @Test fun networkFailureStopsRotation() = runBlocking {
        val t = FakeTransport(mutableListOf<Any>(IOException("no route")))
        val r = GeminiApi.generateRotating(t, listOf("k0", "k1", "k2"), 0, "m", "s", "u", 10, sleep = { })
        assertFalse(r.ok)
        assertEquals(ApiErrorKind.NETWORK, r.errorKind)
        assertEquals(1, t.calls)
    }
}
