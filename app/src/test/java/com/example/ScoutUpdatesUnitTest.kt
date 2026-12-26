package com.example

import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutExperience
import com.example.data.model.ScoutResponsibility
import com.example.data.util.HijriDateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar

class ScoutUpdatesUnitTest {

    @Test
    fun scoutResponsibilities_coverAllRequiredRoles() {
        val labels = ScoutResponsibility.selectable.map { it.arabicLabel }
        assertEquals(6, labels.size)
        assertTrue(labels.contains("عريف أول"))
        assertTrue(labels.contains("عريف طليعة"))
        assertTrue(labels.contains("مسؤول الميرة"))
        assertTrue(labels.contains("مسؤول الصندوق"))
        assertTrue(labels.contains("مسؤول النشاطات"))
        assertTrue(labels.contains("مسؤول إعلام الفرقة"))
        assertEquals(ScoutResponsibility.NONE, ScoutResponsibility.fromRaw("unknown"))
        assertEquals(ScoutResponsibility.TREASURER, ScoutResponsibility.fromRaw("treasurer"))
    }

    @Test
    fun scoutExperience_defaultsToNewAndParsesExperienced() {
        assertEquals(ScoutExperience.NEW, ScoutExperience.fromRaw(null))
        assertEquals(ScoutExperience.NEW, ScoutExperience.fromRaw(""))
        assertEquals(ScoutExperience.NEW, ScoutExperience.fromRaw("new"))
        assertEquals("جديد", ScoutExperience.NEW.arabicLabel)
        assertEquals(ScoutExperience.EXPERIENCED, ScoutExperience.fromRaw("experienced"))
        assertEquals("متمرس", ScoutExperience.EXPERIENCED.arabicLabel)
    }

    @Test
    fun scoutActivity_effectiveMonthPrefersPlannedMonth() {
        val planned = ScoutActivity(activityDate = "2026-01-15", plannedMonth = 8L)
        assertEquals(8, planned.effectiveMonth)
        assertEquals(2026, planned.effectiveYear)

        val fallback = ScoutActivity(activityDate = "2026-11-03", plannedMonth = 0L)
        assertEquals(11, fallback.effectiveMonth)
        assertEquals(2026, fallback.effectiveYear)
    }

    @Test
    fun hijriDateUtils_formatsGregorianAndHijriDates() {
        val sampleDate = GregorianCalendar(2026, 11, 26).time // 2026-12-26
        assertEquals("2026/12/26", HijriDateUtils.formatGregorian(sampleDate))
        val hijri = HijriDateUtils.formatHijriArabic(sampleDate)
        assertTrue("Expected Hijri suffix هـ but got: $hijri", hijri.endsWith("هـ"))
    }
}
