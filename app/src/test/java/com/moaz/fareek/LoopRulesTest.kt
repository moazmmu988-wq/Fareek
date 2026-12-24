package com.moaz.fareek

import org.junit.Assert.assertEquals
import org.junit.Test

class LoopRulesTest {

    @Test fun passEndsTheLoop() {
        assertEquals(LoopDecision.PASS, LoopRules.afterReview(1, 3, true))
        assertEquals(LoopDecision.PASS, LoopRules.afterReview(3, 3, true))
    }

    @Test fun failBeforeLastRoundKeepsFixing() {
        assertEquals(LoopDecision.FIX, LoopRules.afterReview(1, 3, false))
        assertEquals(LoopDecision.FIX, LoopRules.afterReview(2, 3, false))
    }

    @Test fun failOnLastRoundIsExhausted() {
        assertEquals(LoopDecision.EXHAUSTED, LoopRules.afterReview(3, 3, false))
        assertEquals(LoopDecision.EXHAUSTED, LoopRules.afterReview(1, 1, false))
    }

    @Test fun roundBeyondMaxIsExhausted() {
        assertEquals(LoopDecision.EXHAUSTED, LoopRules.afterReview(5, 3, false))
    }
}
