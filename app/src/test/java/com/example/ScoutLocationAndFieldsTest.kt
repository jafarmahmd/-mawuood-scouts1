package com.example

import com.example.data.model.SafeUrlUtils
import com.example.data.model.Scout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutLocationAndFieldsTest {

    @Test
    fun scout_optionalSchoolAndLocationFields_defaultToEmptyStrings() {
        val scout = Scout(id = "sc_1", fullName = "كشاف تجريبي", groupId = "liwa_al_hamd")
        assertEquals("", scout.schoolName)
        assertEquals("", scout.schoolGrade)
        assertEquals("", scout.schoolSection)
        assertEquals("", scout.schoolLocation)
        assertEquals("", scout.homeLocation)
    }

    @Test
    fun safeLocationUrl_acceptsHttpsHttpAndGeoUrls() {
        assertTrue(SafeUrlUtils.isSafeLocationUrl("https://maps.google.com/?q=33.3152,44.3661"))
        assertTrue(SafeUrlUtils.isSafeLocationUrl("  https://maps.app.goo.gl/abc123  "))
        assertTrue(SafeUrlUtils.isSafeLocationUrl("http://maps.example.org/place"))
        assertTrue(SafeUrlUtils.isSafeLocationUrl("geo:33.3152,44.3661?q=baghdad"))
        assertEquals(
            "https://maps.google.com/?q=33.3,44.4",
            SafeUrlUtils.normalizeLocationUrl("  https://maps.google.com/?q=33.3,44.4  ")
        )
    }

    @Test
    fun safeLocationUrl_rejectsPlainAddressesAndUnsafeSchemes() {
        assertFalse(SafeUrlUtils.isSafeLocationUrl(""))
        assertFalse(SafeUrlUtils.isSafeLocationUrl("   "))
        assertFalse(SafeUrlUtils.isSafeLocationUrl("بغداد - الكرادة الشرقية قرب الساحة"))
        assertFalse(SafeUrlUtils.isSafeLocationUrl("javascript:alert(1)"))
        assertFalse(SafeUrlUtils.isSafeLocationUrl("file:///etc/passwd"))
        assertFalse(SafeUrlUtils.isSafeLocationUrl("content://media/external/images/1"))
        assertFalse(SafeUrlUtils.isSafeLocationUrl("data:text/html,<h1>hi</h1>"))
        assertFalse(SafeUrlUtils.isSafeLocationUrl("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(SafeUrlUtils.isSafeLocationUrl("https://localhost"))
        assertEquals("", SafeUrlUtils.normalizeLocationUrl("javascript:alert(1)"))
        assertEquals("", SafeUrlUtils.normalizeLocationUrl("شارع فلسطين قرب الجامعة"))
    }
}
