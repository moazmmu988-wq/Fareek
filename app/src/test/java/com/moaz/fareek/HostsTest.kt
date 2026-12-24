package com.moaz.fareek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostsTest {

    @Test fun geminiAcceptsTheGoogleApp() {
        val gem = Adapters.forPackage(Adapters.GEMINI_APP, "جيمناي")
        assertTrue(gem.isHost(Adapters.GEMINI_APP))
        assertTrue(gem.isHost(Adapters.GOOGLE_APP))
        assertFalse(gem.isHost("com.openai.chatgpt"))
    }

    @Test fun pickingTheGoogleAppMapsToGemini() {
        val a = Adapters.forPackage(Adapters.GOOGLE_APP, "Google")
        assertEquals("جيمناي", a.displayName)
        assertEquals(Adapters.GOOGLE_APP, a.packageName)   // بيفتح اللي هو اختاره
        assertTrue(a.isHost(Adapters.GEMINI_APP))
        assertTrue(a.isHost(Adapters.GOOGLE_APP))
    }

    @Test fun chatGptHasNoForeignHost() {
        val a = Adapters.forPackage("com.openai.chatgpt", "ChatGPT")
        assertTrue(a.isHost("com.openai.chatgpt"))
        assertFalse(a.isHost(Adapters.GOOGLE_APP))
    }

    @Test fun unknownAppGetsGenericAdapter() {
        val a = Adapters.forPackage("com.example.whatever", "Whatever")
        assertFalse(a.known)
        assertEquals(listOf("com.example.whatever"), a.hosts)
    }

    @Test fun knownFlagsTheGoogleApp() {
        assertTrue(Adapters.isKnown(Adapters.GOOGLE_APP))
        assertTrue(Adapters.isKnown(Adapters.GEMINI_APP))
        assertFalse(Adapters.isKnown("com.example.whatever"))
    }
}
