package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceSessionType
import com.example.data.model.Scout
import com.example.data.util.AttendancePeriodUtils
import com.example.data.util.SimpleDate
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AttendancePeriodUtilsTest {

    @Test
    fun parseIsoDate_validatesStrictCalendarDates() {
        assertNotNull(AttendancePeriodUtils.parseIsoDate("2024-02-29")) // leap year
        assertNull(AttendancePeriodUtils.parseIsoDate("2026-02-29")) // non-leap year
        assertNull(AttendancePeriodUtils.parseIsoDate("2026-02-30"))
        assertNull(AttendancePeriodUtils.parseIsoDate("2026-13-01"))
        assertNull(AttendancePeriodUtils.parseIsoDate("bad-date"))
        assertEquals(SimpleDate(2026, 12, 29), AttendancePeriodUtils.parseIsoDate("2026-12-29"))
    }

    @Test
    fun weekRangeSaturdayToFriday_handlesWeekAndMonthRollover() {
        // 2026-12-29 is Tuesday -> week starts Sat 2026-12-26, ends Fri 2027-01-01
        val (startTue, endTue) = AttendancePeriodUtils.weekRangeSaturdayToFriday(SimpleDate(2026, 12, 29))
        assertEquals(SimpleDate(2026, 12, 26), startTue)
        assertEquals(SimpleDate(2027, 1, 1), endTue)

        // Saturday itself stays start of week
        val (startSat, endSat) = AttendancePeriodUtils.weekRangeSaturdayToFriday(SimpleDate(2026, 12, 26))
        assertEquals(SimpleDate(2026, 12, 26), startSat)
        assertEquals(SimpleDate(2027, 1, 1), endSat)

        // Friday itself stays end of week
        val (startFri, endFri) = AttendancePeriodUtils.weekRangeSaturdayToFriday(SimpleDate(2027, 1, 1))
        assertEquals(SimpleDate(2026, 12, 26), startFri)
        assertEquals(SimpleDate(2027, 1, 1), endFri)
    }

    @Test
    fun monthRange_handlesLeapAndNonLeapMonths() {
        assertEquals(
            SimpleDate(2024, 2, 1) to SimpleDate(2024, 2, 29),
            AttendancePeriodUtils.monthRange(2024, 2)
        )
        assertEquals(
            SimpleDate(2026, 2, 1) to SimpleDate(2026, 2, 28),
            AttendancePeriodUtils.monthRange(2026, 2)
        )
        assertEquals(
            SimpleDate(2026, 4, 1) to SimpleDate(2026, 4, 30),
            AttendancePeriodUtils.monthRange(2026, 4)
        )
        assertEquals(
            SimpleDate(2026, 12, 1) to SimpleDate(2026, 12, 31),
            AttendancePeriodUtils.monthRange(2026, 12)
        )
        assertEquals(2027 to 1, AttendancePeriodUtils.shiftMonth(2026, 12, 1))
        assertEquals(2025 to 12, AttendancePeriodUtils.shiftMonth(2026, 1, -1))
    }

    @Test
    fun buildReport_separatesPeriodsStrictlyWithoutMixing() {
        val scouts = listOf(
            Scout(id = "s1", fullName = "علي حسين"),
            Scout(id = "s2", fullName = "أحمد كريم")
        )
        val sessions = listOf(
            AttendanceSession(id = "d_prev", groupId = "g1", title = "جلسة الأسبوع السابق", sessionDate = "2026-12-25"),
            AttendanceSession(id = "d_sat", groupId = "g1", title = "جلسة السبت", sessionDate = "2026-12-26"),
            AttendanceSession(id = "d_tue", groupId = "g1", title = "جلسة الثلاثاء", sessionDate = "2026-12-29"),
            AttendanceSession(id = "d_next", groupId = "g1", title = "جلسة يناير", sessionDate = "2027-01-02")
        )
        val records = listOf(
            AttendanceRecord(sessionId = "d_prev", scoutId = "s1", scoutName = "علي حسين", sessionDate = "2026-12-25", status = "absent"),
            AttendanceRecord(sessionId = "d_sat", scoutId = "s1", scoutName = "علي حسين", sessionDate = "2026-12-26", status = "present"),
            AttendanceRecord(sessionId = "d_tue", scoutId = "s1", scoutName = "علي حسين", sessionDate = "2026-12-29", status = "excused"),
            AttendanceRecord(sessionId = "d_tue", scoutId = "s2", scoutName = "أحمد كريم", sessionDate = "2026-12-29", status = "present"),
            AttendanceRecord(sessionId = "d_next", scoutId = "s1", scoutName = "علي حسين", sessionDate = "2027-01-02", status = "absent")
        )

        // Daily: 2026-12-29 only
        val daily = AttendancePeriodUtils.buildReport(
            sessions, records, scouts, SimpleDate(2026, 12, 29), SimpleDate(2026, 12, 29)
        )
        assertEquals(listOf("d_tue"), daily.sessions.map { it.id })
        assertEquals(1, daily.totalPresent)
        assertEquals(0, daily.totalAbsent)
        assertEquals(1, daily.totalExcused)

        // Weekly: 2026-12-26 .. 2027-01-01
        val (wStart, wEnd) = AttendancePeriodUtils.weekRangeSaturdayToFriday(SimpleDate(2026, 12, 29))
        val weekly = AttendancePeriodUtils.buildReport(sessions, records, scouts, wStart, wEnd)
        assertEquals(setOf("d_sat", "d_tue"), weekly.sessions.map { it.id }.toSet())
        assertEquals(2, weekly.totalPresent)
        assertEquals(0, weekly.totalAbsent)
        assertEquals(1, weekly.totalExcused)

        // Monthly: Dec 2026 (excludes 2027-01-02)
        val (mStart, mEnd) = AttendancePeriodUtils.monthRange(2026, 12)
        val monthly = AttendancePeriodUtils.buildReport(sessions, records, scouts, mStart, mEnd)
        assertEquals(setOf("d_prev", "d_sat", "d_tue"), monthly.sessions.map { it.id }.toSet())
        assertEquals(2, monthly.totalPresent)
        assertEquals(1, monthly.totalAbsent)
        assertEquals(1, monthly.totalExcused)
    }

    @Test
    fun buildReport_deduplicatesRecordsAndComputesAccuratePerScoutPercentages() {
        val scouts = listOf(
            Scout(id = "s2", fullName = "باسم علي"),
            Scout(id = "s1", fullName = "أحمد حسين")
        )
        val sessions = listOf(
            AttendanceSession(id = "sess1", groupId = "g1", title = "جلسة 1", sessionDate = "2026-12-26", sessionType = AttendanceSessionType.ACTIVITY.raw),
            AttendanceSession(id = "sess2", groupId = "g1", title = "جلسة 2", sessionDate = "2026-12-27", sessionType = AttendanceSessionType.MEETING.raw),
            AttendanceSession(id = "sess3", groupId = "g1", title = "جلسة 3", sessionDate = "2026-12-28", sessionType = AttendanceSessionType.MEETING.raw),
            AttendanceSession(id = "sess4", groupId = "g1", title = "جلسة 4", sessionDate = "2026-12-29", sessionType = AttendanceSessionType.MEETING.raw),
            // Duplicate session object should be ignored
            AttendanceSession(id = "sess1", groupId = "g1", title = "جلسة 1 مكرر", sessionDate = "2026-12-26")
        )
        val records = listOf(
            // Duplicate record for (sess1, s1): newer status=present should win over older status=absent
            AttendanceRecord(
                sessionId = "sess1", scoutId = "s1", scoutName = "أحمد حسين",
                sessionDate = "2026-12-26", status = "absent", updatedAt = Timestamp(100, 0)
            ),
            AttendanceRecord(
                sessionId = "sess1", scoutId = "s1", scoutName = "أحمد حسين",
                sessionDate = "2026-12-26", status = "present", updatedAt = Timestamp(200, 0)
            ),
            AttendanceRecord(sessionId = "sess2", scoutId = "s1", scoutName = "أحمد حسين", sessionDate = "2026-12-27", status = "present"),
            AttendanceRecord(sessionId = "sess3", scoutId = "s1", scoutName = "أحمد حسين", sessionDate = "2026-12-28", status = "absent"),
            AttendanceRecord(sessionId = "sess4", scoutId = "s1", scoutName = "أحمد حسين", sessionDate = "2026-12-29", status = "excused"),
            AttendanceRecord(sessionId = "sess1", scoutId = "s2", scoutName = "باسم علي", sessionDate = "2026-12-26", status = "present")
        )

        val report = AttendancePeriodUtils.buildReport(
            sessions, records, scouts, SimpleDate(2026, 12, 26), SimpleDate(2026, 12, 31)
        )
        assertEquals(4, report.sessions.size)
        assertEquals(3, report.totalPresent)
        assertEquals(1, report.totalAbsent)
        assertEquals(1, report.totalExcused)

        // Sorted alphabetically: أحمد حسين before باسم علي
        assertEquals(listOf("أحمد حسين", "باسم علي"), report.perScoutStats.map { it.scoutName })

        val s1 = report.perScoutStats[0]
        assertEquals(2, s1.presentCount)
        assertEquals(1, s1.absentCount)
        assertEquals(1, s1.excusedCount)
        assertEquals(4, s1.total)
        assertEquals(50, s1.presentPct)
        assertEquals(25, s1.absentPct)
        assertEquals(25, s1.excusedPct)

        val s2 = report.perScoutStats[1]
        assertEquals(1, s2.presentCount)
        assertEquals(100, s2.presentPct)

        // Session type filter works strictly
        val onlyActivities = AttendancePeriodUtils.buildReport(
            sessions, records, scouts, SimpleDate(2026, 12, 26), SimpleDate(2026, 12, 31),
            sessionTypeFilter = AttendanceSessionType.ACTIVITY
        )
        assertEquals(listOf("sess1"), onlyActivities.sessions.map { it.id })
        assertEquals(2, onlyActivities.totalPresent)
        assertEquals(0, onlyActivities.totalAbsent)
    }

    @Test
    fun buildReport_fallsBackToSummaryCountsOnlyWhenNoLinkedRecordsExist() {
        val sessions = listOf(
            // Has linked record -> use record (1 present, not summary 99)
            AttendanceSession(
                id = "with_recs", groupId = "g1", title = "موثّقة", sessionDate = "2026-12-26",
                presentCount = 99, absentCount = 99, excusedCount = 99
            ),
            // Zero linked records -> fall back to summary counts (3 present, 1 absent, 2 excused)
            AttendanceSession(
                id = "summary_only", groupId = "g1", title = "ملخص فقط", sessionDate = "2026-12-27",
                presentCount = 3, absentCount = 1, excusedCount = 2
            )
        )
        val records = listOf(
            AttendanceRecord(sessionId = "with_recs", scoutId = "s1", scoutName = "علي", sessionDate = "2026-12-26", status = "present")
        )

        val report = AttendancePeriodUtils.buildReport(
            sessions, records, emptyList(), SimpleDate(2026, 12, 26), SimpleDate(2026, 12, 31)
        )
        assertEquals(4, report.totalPresent)
        assertEquals(1, report.totalAbsent)
        assertEquals(2, report.totalExcused)
    }
}
