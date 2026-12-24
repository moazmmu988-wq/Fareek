package com.moaz.fareek

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerdictTest {

    @Test fun englishPass() {
        assertTrue(Verdict.passed("كله تمام\nVERDICT: PASS"))
        assertTrue(Verdict.passed("verdict:pass"))
        assertTrue(Verdict.passed("VERDICT :  PASS"))
    }

    @Test fun englishFail() {
        assertFalse(Verdict.passed("فيه مشاكل\nVERDICT: FAIL\n1- كذا"))
        assertFalse(Verdict.passed("verdict:fail"))
    }

    @Test fun arabicVerdict() {
        assertTrue(Verdict.passed("الحكم: ناجح"))
        assertFalse(Verdict.passed("الحكم: فاشل"))
    }

    @Test fun noMarkerCountsAsFail() {
        assertFalse(Verdict.passed("الكود حلو بس محتاج تعديل بسيط"))
        assertFalse(Verdict.passed(""))
    }

    @Test fun passWinsWhenBothMentioned() {
        // لو الاتنين موجودين، PASS هو اللي بيتاخد
        assertTrue(Verdict.passed("VERDICT: PASS\n(مش FAIL)"))
    }
}
