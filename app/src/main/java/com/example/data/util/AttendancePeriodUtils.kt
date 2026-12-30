package com.example.data.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceSessionType
import com.example.data.model.AttendanceStatus
import com.example.data.model.Scout
import java.util.Calendar
import java.util.Locale

enum class AttendanceTab(val label: String) {
    DAILY("يومي"),
    WEEKLY("أسبوعي"),
    MONTHLY("شهري")
}

data class SimpleDate(val year: Int, val month: Int, val day: Int) : Comparable<SimpleDate> {
    override fun compareTo(other: SimpleDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toIso(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toCalendar(): Calendar = Calendar.getInstance(Locale.US).apply {
        clear()
        isLenient = false
        set(year, month - 1, day, 12, 0, 0)
    }
}

data class ScoutPeriodStats(
    val scoutId: String,
    val scoutName: String,
    val presentCount: Int,
    val absentCount: Int,
    val excusedCount: Int
) {
    val total: Int get() = presentCount + absentCount + excusedCount
    val presentPct: Int get() = if (total > 0) (presentCount * 100) / total else 0
    val absentPct: Int get() = if (total > 0) (absentCount * 100) / total else 0
    val excusedPct: Int get() = if (total > 0) (excusedCount * 100) / total else 0
}

data class PeriodAttendanceReport(
    val sessions: List<AttendanceSession>,
    val deduplicatedRecords: List<AttendanceRecord>,
    val totalPresent: Int,
    val totalAbsent: Int,
    val totalExcused: Int,
    val perScoutStats: List<ScoutPeriodStats>
) {
    val totalMarked: Int get() = totalPresent + totalAbsent + totalExcused
    val overallRate: Double get() = if (totalMarked > 0) (totalPresent * 100.0) / totalMarked else 0.0
}

object AttendancePeriodUtils {

    private val isoRegex = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

    private val arabicMonths = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    fun today(): SimpleDate = parseIsoDate(FormatUtils.todayIso()) ?: run {
        val cal = Calendar.getInstance()
        SimpleDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun parseIsoDate(raw: String): SimpleDate? {
        val match = isoRegex.matchEntire(raw.trim()) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return runCatching {
            val cal = Calendar.getInstance(Locale.US).apply {
                clear()
                isLenient = false
                set(y, m - 1, d, 12, 0, 0)
            }
            val actualY = cal.get(Calendar.YEAR)
            val actualM = cal.get(Calendar.MONTH) + 1
            val actualD = cal.get(Calendar.DAY_OF_MONTH)
            if (actualY == y && actualM == m && actualD == d) SimpleDate(y, m, d) else null
        }.getOrNull()
    }

    fun shiftDays(date: SimpleDate, deltaDays: Int): SimpleDate {
        val cal = date.toCalendar()
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return SimpleDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun shiftMonth(year: Int, month: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = SimpleDate(year, month.coerceIn(1, 12), 1).toCalendar()
        cal.add(Calendar.MONTH, deltaMonths)
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    /** Week boundary: Saturday -> Friday (inclusive), aligned with Arabic/Iraqi scout week. */
    fun weekRangeSaturdayToFriday(anchor: SimpleDate): Pair<SimpleDate, SimpleDate> {
        val cal = anchor.toCalendar()
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        val daysSinceSaturday = when (dow) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
        val start = shiftDays(anchor, -daysSinceSaturday)
        val end = shiftDays(start, 6)
        return start to end
    }

    fun monthRange(year: Int, month: Int): Pair<SimpleDate, SimpleDate> {
        val safeMonth = month.coerceIn(1, 12)
        val start = SimpleDate(year, safeMonth, 1)
        val cal = start.toCalendar()
        val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val end = SimpleDate(year, safeMonth, lastDay)
        return start to end
    }

    fun arabicMonthName(month: Int): String = arabicMonths.getOrNull(month - 1) ?: "$month"

    fun arabicDayOfWeek(date: SimpleDate): String = when (date.toCalendar().get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> "السبت"
        Calendar.SUNDAY -> "الأحد"
        Calendar.MONDAY -> "الاثنين"
        Calendar.TUESDAY -> "الثلاثاء"
        Calendar.WEDNESDAY -> "الأربعاء"
        Calendar.THURSDAY -> "الخميس"
        Calendar.FRIDAY -> "الجمعة"
        else -> ""
    }

    fun formatDailyHeader(date: SimpleDate): String =
        "${arabicDayOfWeek(date)}، ${date.day} ${arabicMonthName(date.month)} ${date.year}"

    fun formatWeeklyHeader(start: SimpleDate, end: SimpleDate): String =
        if (start.month == end.month && start.year == end.year) {
            "من ${start.day} إلى ${end.day} ${arabicMonthName(start.month)} ${start.year}"
        } else {
            "من ${start.toIso()} إلى ${end.toIso()}"
        }

    fun formatMonthlyHeader(year: Int, month: Int): String =
        "${arabicMonthName(month)} $year"

    /**
     * Strictly separates periods without mixing or double-counting:
     * - Filters sessions strictly within [startDate, endDate] inclusive.
     * - Deduplicates sessions by id (fallback to groupId|date|title).
     * - Deduplicates records strictly by (sessionId, scoutId) so a scout is counted ONCE per session.
     * - Uses deduplicated records to compute exact per-scout counts and percentages.
     */
    fun buildReport(
        sessions: List<AttendanceSession>,
        records: List<AttendanceRecord>,
        activeScouts: List<Scout>,
        startDate: SimpleDate,
        endDate: SimpleDate,
        sessionTypeFilter: AttendanceSessionType? = null
    ): PeriodAttendanceReport {
        val uniqueSessions = sessions
            .filter { s ->
                val d = parseIsoDate(s.sessionDate) ?: return@filter false
                val inRange = d >= startDate && d <= endDate
                val matchesType = sessionTypeFilter == null || s.parsedSessionType == sessionTypeFilter
                inRange && matchesType
            }
            .associateBy { s -> s.id.ifBlank { "${s.groupId}|${s.sessionDate}|${s.title}" } }
            .values
            .sortedWith(compareByDescending<AttendanceSession> { it.sessionDate }.thenBy { it.sessionTime })

        val validSessionIds = uniqueSessions.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()

        // Deduplicate strictly by (sessionId, scoutId), keeping the latest record if duplicates exist
        val dedupBySessionAndScout = LinkedHashMap<String, AttendanceRecord>()
        records.forEach { rec ->
            val sid = rec.sessionId
            if (sid.isBlank() || sid !in validSessionIds || rec.scoutId.isBlank()) return@forEach
            val d = parseIsoDate(rec.sessionDate)
            if (d != null && (d < startDate || d > endDate)) return@forEach
            val key = "$sid|${rec.scoutId}"
            val existing = dedupBySessionAndScout[key]
            if (existing == null) {
                dedupBySessionAndScout[key] = rec
            } else {
                val existingTime = existing.updatedAt?.seconds ?: existing.createdAt?.seconds ?: 0L
                val incomingTime = rec.updatedAt?.seconds ?: rec.createdAt?.seconds ?: 0L
                if (incomingTime >= existingTime) {
                    dedupBySessionAndScout[key] = rec
                }
            }
        }
        val dedupRecords = dedupBySessionAndScout.values.toList()

        // Group totals: use deduplicated records per session; only fall back to session summary counts
        // if a session has zero linked record docs (prevents double-counting completely).
        val recordsBySession = dedupRecords.groupBy { it.sessionId }
        var totalP = 0
        var totalA = 0
        var totalE = 0
        uniqueSessions.forEach { s ->
            val recs = recordsBySession[s.id]
            if (!recs.isNullOrEmpty()) {
                totalP += recs.count { it.parsedStatus == AttendanceStatus.PRESENT }
                totalA += recs.count { it.parsedStatus == AttendanceStatus.ABSENT }
                totalE += recs.count { it.parsedStatus == AttendanceStatus.EXCUSED }
            } else {
                totalP += s.presentCount.toInt()
                totalA += s.absentCount.toInt()
                totalE += s.excusedCount.toInt()
            }
        }

        // Per-scout breakdown strictly from deduplicated records
        val recordsByScout = dedupRecords.groupBy { it.scoutId }
        val scoutNames = LinkedHashMap<String, String>()
        activeScouts.forEach { s -> scoutNames[s.id] = s.fullName }
        dedupRecords.forEach { r ->
            if (r.scoutId !in scoutNames && r.scoutName.isNotBlank()) {
                scoutNames[r.scoutId] = r.scoutName
            }
        }

        val perScout = scoutNames.entries.map { (scoutId, name) ->
            val sRecs = recordsByScout[scoutId].orEmpty()
            ScoutPeriodStats(
                scoutId = scoutId,
                scoutName = name,
                presentCount = sRecs.count { it.parsedStatus == AttendanceStatus.PRESENT },
                absentCount = sRecs.count { it.parsedStatus == AttendanceStatus.ABSENT },
                excusedCount = sRecs.count { it.parsedStatus == AttendanceStatus.EXCUSED }
            )
        }.sortedBy { it.scoutName.lowercase() }

        return PeriodAttendanceReport(
            sessions = uniqueSessions,
            deduplicatedRecords = dedupRecords,
            totalPresent = totalP,
            totalAbsent = totalA,
            totalExcused = totalE,
            perScoutStats = perScout
        )
    }
}
