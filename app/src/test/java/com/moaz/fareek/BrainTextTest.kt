package com.moaz.fareek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrainTextTest {

    @Test fun stripsThinkingBlock() {
        val raw = " thinkingالشجرة فيها خانة كتابة، هختارها.​</think>\n{\"action\":\"TAP\",\"node\":3}"
        assertEquals("{\"action\":\"TAP\",\"node\":3}", BrainText.stripThinking(raw))
    }

    @Test fun stripsMultipleThinkingBlocks() {
        val raw = " thinkingأ</think>وسط<​/think>{\"action\":\"DONE\"}"
        val out = BrainText.stripThinking(raw)
        assertTrue(out.contains("DONE"))
        assertTrue(!out.contains("think"))
    }

    @Test fun unterminatedThinkingDropped() {
        assertEquals("", BrainText.stripThinking(" thinkingلسه بيفكر ومخلصش"))
    }

    @Test fun plainTextUntouched() {
        assertEquals("{\"action\":\"WAIT\"}", BrainText.stripThinking("{\"action\":\"WAIT\"}"))
    }

    @Test fun firstJsonExtraction() {
        assertEquals("{\"a\":1}", BrainText.firstJson("كلام {\"a\":1} كلام"))
        assertNull(BrainText.firstJson("مفيش json"))
    }

    @Test fun parserWorksAfterThinking() {
        val a = ActionParser.parse(" thinkingأفكر</think>{\"action\":\"TAP\",\"node\":5}")
        assertEquals("TAP", a?.type)
        assertEquals(5, a?.node)
    }
}
