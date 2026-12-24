package com.moaz.fareek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrainTextTest {

    private val open = BrainText.OPEN_TAG
    private val close = BrainText.CLOSE_TAG

    @Test fun stripsThinkingBlock() {
        val raw = open + "الشجرة فيها خانة كتابة، هختارها." + close + "\n{\"action\":\"TAP\",\"node\":3}"
        assertEquals("{\"action\":\"TAP\",\"node\":3}", BrainText.stripThinking(raw))
    }

    @Test fun stripsMultipleThinkingBlocks() {
        val raw = open + "أ" + close + "وسط" + open + "ب" + close + "{\"action\":\"DONE\"}"
        val out = BrainText.stripThinking(raw)
        assertTrue(out.contains("DONE"))
        assertFalse(out.contains("think"))
    }

    @Test fun unterminatedThinkingDropped() {
        assertEquals("", BrainText.stripThinking(open + "لسه بيفكر ومخلصش"))
    }

    @Test fun plainTextUntouched() {
        assertEquals("{\"action\":\"WAIT\"}", BrainText.stripThinking("{\"action\":\"WAIT\"}"))
    }

    @Test fun firstJsonExtraction() {
        assertEquals("{\"a\":1}", BrainText.firstJson("كلام {\"a\":1} كلام"))
        assertNull(BrainText.firstJson("مفيش json"))
    }

    @Test fun parserWorksAfterThinking() {
        val a = ActionParser.parse(open + "أفكر" + close + "{\"action\":\"TAP\",\"node\":5}")
        assertEquals("TAP", a?.type)
        assertEquals(5, a?.node)
    }
}
