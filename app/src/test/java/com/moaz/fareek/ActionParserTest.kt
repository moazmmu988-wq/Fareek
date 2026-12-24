package com.moaz.fareek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionParserTest {

    @Test fun tapParsed() {
        val a = ActionParser.parse("""{"action":"TAP","node":12}""")
        assertEquals("TAP", a?.type)
        assertEquals(12, a?.node)
    }

    @Test fun setTextParsed() {
        val a = ActionParser.parse("""{"action":"SET_TEXT","node":3,"text":"@PROMPT"}""")
        assertEquals("SET_TEXT", a?.type)
        assertEquals("@PROMPT", a?.text)
    }

    @Test fun waitDoneFailParsed() {
        assertEquals("WAIT", ActionParser.parse("""{"action":"WAIT"}""")?.type)
        assertEquals("DONE", ActionParser.parse("""{"action":"DONE"}""")?.type)
        val f = ActionParser.parse("""{"action":"FAIL","reason":"مفيش خانة"}""")
        assertEquals("FAIL", f?.type)
        assertEquals("مفيش خانة", f?.reason)
    }

    @Test fun lowercaseActionNormalised() {
        assertEquals("TAP", ActionParser.parse("""{"action":"tap","node":1}""")?.type)
    }

    @Test fun unknownActionRejected() {
        assertNull(ActionParser.parse("""{"action":"SCROLL","node":1}"""))
        assertNull(ActionParser.parse("""{"action":"","node":1}"""))
    }

    @Test fun missingNodeRejected() {
        assertNull(ActionParser.parse("""{"action":"TAP"}"""))
        assertNull(ActionParser.parse("""{"action":"SET_TEXT","text":"hi"}"""))
        assertNull(ActionParser.parse("""{"action":"TAP","node":-2}"""))
    }

    @Test fun garbageRejected() {
        assertNull(ActionParser.parse(""))
        assertNull(ActionParser.parse("مش عارف"))
        assertNull(ActionParser.parse("{action: TAP}"))
        assertNull(ActionParser.parse("null"))
    }

    @Test fun jsonInsideProseAndFenceParsed() {
        val raw = "تمام، الخطوة:\n```json\n{\"action\":\"TAP\",\"node\":7}\n```\n"
        assertEquals(7, ActionParser.parse(raw)?.node)
    }

    @Test fun extraKeysIgnored() {
        val a = ActionParser.parse("""{"action":"TAP","node":2,"note":"whatever"}""")
        assertEquals(2, a?.node)
    }
}
