package com.moaz.fareek

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanVerdictTest {

    @Test fun englishMarker() {
        assertTrue(PlanVerdict.bad("VERDICT: FAIL\nPLAN: BAD\n1- الخطة ناقصة"))
        assertTrue(PlanVerdict.bad("plan:bad"))
    }

    @Test fun arabicMarker() {
        assertTrue(PlanVerdict.bad("الحكم: فاشل\nالخطة: غلط"))
    }

    @Test fun codeOnlyFailIsNotPlanBad() {
        assertFalse(PlanVerdict.bad("VERDICT: FAIL\n1- في متغير مش معرّف"))
        assertFalse(PlanVerdict.bad("VERDICT: PASS"))
        assertFalse(PlanVerdict.bad(""))
    }
}
