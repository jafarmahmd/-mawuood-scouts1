package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityEvaluation
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceSessionType
import com.example.data.model.AttendanceStatus
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.util.AttendancePeriodUtils
import com.example.data.util.AttendanceTab
import com.example.data.util.FormatUtils
import com.example.data.util.PeriodAttendanceReport
import com.example.data.util.ScoutPeriodStats
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UnifiedDialogHeader
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceScreen(
    activeGroupId: String,
    canDelete: Boolean,
    scouts: List<Scout>,
    activities: List<ScoutActivity>,
    sessions: List<AttendanceSession>,
    records: List<AttendanceRecord>,
    onSaveSession: (
        groupId: String,
        title: String,
        date: String,
        time: String,
        location: String,
        notes: String,
        entries: List<Triple<Scout, String, String>>,
        existingSessionId: String?,
        sessionType: String,
        activityId: String,
        excuseReasons: Map<String, String>,
        ratings: Map<String, String>
    ) -> Unit,
    onDeleteSession: (AttendanceSession) -> Unit
) {
    var activeTab by remember { mutableStateOf(AttendanceTab.DAILY) }
    val today = remember { AttendancePeriodUtils.today() }
    var selectedDay by remember { mutableStateOf(today) }
    var weekAnchor by remember { mutableStateOf(today) }
    var selectedMonthYear by remember { mutableStateOf(today.year to today.month) }

    var typeFilter by remember { mutableStateOf<AttendanceSessionType?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<AttendanceSession?>(null) }
    var deletingSession by remember { mutableStateOf<AttendanceSession?>(null) }

    val groupActiveScouts = remember(scouts, activeGroupId) {
        scouts.filter { !it.archived && it.groupId == activeGroupId }
    }
    val groupActivities = remember(activities, activeGroupId) {
        activities.filter { !it.archived && it.groupId == activeGroupId }
    }

    val periodBounds = remember(activeTab, selectedDay, weekAnchor, selectedMonthYear) {
        when (activeTab) {
            AttendanceTab.DAILY -> selectedDay to selectedDay
            AttendanceTab.WEEKLY -> AttendancePeriodUtils.weekRangeSaturdayToFriday(weekAnchor)
            AttendanceTab.MONTHLY -> AttendancePeriodUtils.monthRange(selectedMonthYear.first, selectedMonthYear.second)
        }
    }

    val periodHeaderText = remember(activeTab, selectedDay, periodBounds, selectedMonthYear) {
        when (activeTab) {
            AttendanceTab.DAILY -> AttendancePeriodUtils.formatDailyHeader(selectedDay)
            AttendanceTab.WEEKLY -> AttendancePeriodUtils.formatWeeklyHeader(periodBounds.first, periodBounds.second)
            AttendanceTab.MONTHLY -> AttendancePeriodUtils.formatMonthlyHeader(selectedMonthYear.first, selectedMonthYear.second)
        }
    }

    val periodSubLabel = remember(activeTab, selectedDay, periodBounds) {
        when (activeTab) {
            AttendanceTab.DAILY -> selectedDay.toIso()
            AttendanceTab.WEEKLY -> "السبت إلى الجمعة (${periodBounds.first.toIso()} — ${periodBounds.second.toIso()})"
            AttendanceTab.MONTHLY -> "من ${periodBounds.first.toIso()} إلى ${periodBounds.second.toIso()}"
        }
    }

    val isCurrentPeriod = remember(activeTab, selectedDay, weekAnchor, selectedMonthYear, today) {
        when (activeTab) {
            AttendanceTab.DAILY -> selectedDay == today
            AttendanceTab.WEEKLY -> AttendancePeriodUtils.weekRangeSaturdayToFriday(weekAnchor) ==
                AttendancePeriodUtils.weekRangeSaturdayToFriday(today)
            AttendanceTab.MONTHLY -> selectedMonthYear == (today.year to today.month)
        }
    }

    val report: PeriodAttendanceReport = remember(sessions, records, groupActiveScouts, periodBounds, typeFilter) {
        AttendancePeriodUtils.buildReport(
            sessions = sessions,
            records = records,
            activeScouts = groupActiveScouts,
            startDate = periodBounds.first,
            endDate = periodBounds.second,
            sessionTypeFilter = typeFilter
        )
    }

    val onPrevPeriod: () -> Unit = {
        when (activeTab) {
            AttendanceTab.DAILY -> selectedDay = AttendancePeriodUtils.shiftDays(selectedDay, -1)
            AttendanceTab.WEEKLY -> weekAnchor = AttendancePeriodUtils.shiftDays(weekAnchor, -7)
            AttendanceTab.MONTHLY -> selectedMonthYear = AttendancePeriodUtils.shiftMonth(selectedMonthYear.first, selectedMonthYear.second, -1)
        }
    }
    val onNextPeriod: () -> Unit = {
        when (activeTab) {
            AttendanceTab.DAILY -> selectedDay = AttendancePeriodUtils.shiftDays(selectedDay, 1)
            AttendanceTab.WEEKLY -> weekAnchor = AttendancePeriodUtils.shiftDays(weekAnchor, 7)
            AttendanceTab.MONTHLY -> selectedMonthYear = AttendancePeriodUtils.shiftMonth(selectedMonthYear.first, selectedMonthYear.second, 1)
        }
    }
    val onJumpToCurrent: () -> Unit = {
        when (activeTab) {
            AttendanceTab.DAILY -> selectedDay = today
            AttendanceTab.WEEKLY -> weekAnchor = today
            AttendanceTab.MONTHLY -> selectedMonthYear = today.year to today.month
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_attendance_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "تسجيل اجتماع وحضور")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Strictly separated 3 tabs: يومي | أسبوعي | شهري
            TabRow(
                selectedTabIndex = activeTab.ordinal,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                AttendanceTab.entries.forEach { tab ->
                    Tab(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (activeTab == tab) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("attendance_tab_${tab.name.lowercase()}")
                    )
                }
            }

            // Clear Period Navigator Bar with السابق / التالي
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // In RTL, first button sits on the RIGHT ("السابق")
                        OutlinedButton(
                            onClick = onPrevPeriod,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("attendance_prev_period_button")
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "السابق", modifier = Modifier.size(18.dp))
                            Text("السابق", style = MaterialTheme.typography.labelMedium)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = periodHeaderText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = periodSubLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onNextPeriod,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("attendance_next_period_button")
                        ) {
                            Text("التالي", style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "التالي", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (!isCurrentPeriod) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = onJumpToCurrent,
                                modifier = Modifier.height(48.dp).testTag("attendance_jump_current_button")
                            ) {
                                Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    when (activeTab) {
                                        AttendanceTab.DAILY -> "العودة لليوم الحالي"
                                        AttendanceTab.WEEKLY -> "العودة للأسبوع الحالي"
                                        AttendanceTab.MONTHLY -> "العودة للشهر الحالي"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Session type filter
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                item {
                    FilterChip(
                        selected = typeFilter == null,
                        onClick = { typeFilter = null },
                        label = { Text("الكل") }
                    )
                }
                item {
                    FilterChip(
                        selected = typeFilter == AttendanceSessionType.MEETING,
                        onClick = { typeFilter = AttendanceSessionType.MEETING },
                        label = { Text("اجتماع مستقل") }
                    )
                }
                item {
                    FilterChip(
                        selected = typeFilter == AttendanceSessionType.ACTIVITY,
                        onClick = { typeFilter = AttendanceSessionType.ACTIVITY },
                        label = { Text("نشاط كشفي") }
                    )
                }
            }

            AnimatedContent(
                targetState = Triple(activeTab, periodBounds, typeFilter),
                transitionSpec = {
                    fadeIn(tween(150)).togetherWith(fadeOut(tween(100)))
                },
                label = "attendance_period_content",
                modifier = Modifier.weight(1f)
            ) { (tab, _, _) ->
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Summary KPI Card
                    item {
                        PeriodSummaryCard(tab = tab, report = report)
                    }

                    if (tab == AttendanceTab.WEEKLY || tab == AttendanceTab.MONTHLY) {
                        item {
                            SectionHeader(
                                title = "ملخص الحضور لكل فرد (${report.perScoutStats.size})"
                            )
                        }
                        if (report.perScoutStats.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Rounded.People,
                                    title = "لا توجد بيانات حضور في هذه الفترة",
                                    subtitle = "ستظهر إحصائيات كل فرد ونسبه بدقة هنا فور تسجيل حضور في هذه الفترة."
                                )
                            }
                        } else {
                            items(report.perScoutStats, key = { "stat_${it.scoutId}" }) { stat ->
                                ScoutPeriodStatsCard(stats = stat)
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = if (tab == AttendanceTab.DAILY) {
                                "جلسات هذا اليوم (${report.sessions.size})"
                            } else {
                                "الجلسات المسجلة ضمن الفترة (${report.sessions.size})"
                            }
                        )
                    }

                    if (report.sessions.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = if (tab == AttendanceTab.MONTHLY) Icons.Rounded.CalendarMonth else Icons.Rounded.EventNote,
                                title = "لا توجد جلسات مسجلة في هذه الفترة",
                                subtitle = "استخدم أزرار «السابق» و«التالي» لتصفح الفترات الأخرى أو اضغط (+) لتسجيل جلسة جديدة."
                            )
                        }
                    } else {
                        items(report.sessions, key = { it.id }) { session ->
                            SessionSummaryCard(
                                session = session,
                                onClick = { editingSession = session }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AttendanceSessionDialog(
            scouts = groupActiveScouts,
            activities = groupActivities,
            defaultDate = selectedDay.toIso(),
            existingSession = null,
            existingRecords = emptyList(),
            canDelete = false,
            onRequestDelete = {},
            onDismiss = { showCreate = false },
            onSave = { title, date, time, location, notes, entries, sessionType, activityId, excuseReasons, ratings ->
                onSaveSession(activeGroupId, title, date, time, location, notes, entries, null, sessionType, activityId, excuseReasons, ratings)
                AttendancePeriodUtils.parseIsoDate(date)?.let {
                    selectedDay = it
                    weekAnchor = it
                    selectedMonthYear = it.year to it.month
                }
                showCreate = false
            }
        )
    }

    editingSession?.let { target ->
        val sessionRecords = remember(records, target.id) { records.filter { it.sessionId == target.id } }
        val sessionScouts = remember(scouts, sessionRecords, target.groupId) {
            val activeInGroup = scouts.filter { !it.archived && it.groupId == target.groupId }
            val existingIds = sessionRecords.map { it.scoutId }.toSet()
            val extraFromRecords = scouts.filter { it.id in existingIds && activeInGroup.none { a -> a.id == it.id } }
            val missingSynthetic = sessionRecords
                .filter { rec -> activeInGroup.none { it.id == rec.scoutId } && extraFromRecords.none { it.id == rec.scoutId } }
                .map { rec -> Scout(id = rec.scoutId, fullName = rec.scoutName, groupId = rec.groupId) }
            activeInGroup + extraFromRecords + missingSynthetic
        }
        AttendanceSessionDialog(
            scouts = sessionScouts,
            activities = groupActivities,
            defaultDate = target.sessionDate,
            existingSession = target,
            existingRecords = sessionRecords,
            canDelete = canDelete,
            onRequestDelete = {
                editingSession = null
                deletingSession = target
            },
            onDismiss = { editingSession = null },
            onSave = { title, date, time, location, notes, entries, sessionType, activityId, excuseReasons, ratings ->
                onSaveSession(target.groupId, title, date, time, location, notes, entries, target.id, sessionType, activityId, excuseReasons, ratings)
                editingSession = null
            }
        )
    }

    deletingSession?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSession = null },
            shape = RoundedCornerShape(24.dp),
            title = {
                UnifiedDialogHeader(
                    title = "تأكيد حذف جلسة الحضور",
                    onDismiss = { deletingSession = null }
                )
            },
            text = { Text("هل أنت متأكد من حذف «${target.title}» بتاريخ ${target.sessionDate} مع جميع سجلات الحضور المرتبطة بها؟ سيتم توثيق العملية في سجل التدقيق.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    shape = RoundedCornerShape(12.dp),
                    onClick = { onDeleteSession(target); deletingSession = null }
                ) { Text("حذف نهائي") }
            },
            dismissButton = { TextButton(onClick = { deletingSession = null }) { Text("إلغاء") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodSummaryCard(tab: AttendanceTab, report: PeriodAttendanceReport) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ملخص الحضور ${tab.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                StatusPill(
                    text = "${"%.0f".format(report.overallRate)}%",
                    color = if (report.overallRate >= 75.0) StatusPresent else StatusExcused
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusCountTile("حاضر", report.totalPresent, StatusPresent, Modifier.weight(1f))
                StatusCountTile("غائب", report.totalAbsent, StatusAbsent, Modifier.weight(1f))
                StatusCountTile("مجاز", report.totalExcused, StatusExcused, Modifier.weight(1f))
            }
            Text(
                text = "عدد الجلسات المحتسبة في هذه الفترة: ${report.sessions.size}  •  إجمالي التسجيلات: ${report.totalMarked}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusCountTile(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(vertical = 10.dp, horizontal = 6.dp)
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoutPeriodStatsCard(stats: ScoutPeriodStats) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scout_period_stats_${stats.scoutId}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stats.scoutName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (stats.total > 0) "${stats.total} جلسة" else "لا توجد سجلات",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill("حاضر: ${stats.presentCount} (${stats.presentPct}%)", StatusPresent)
                StatusPill("غائب: ${stats.absentCount} (${stats.absentPct}%)", StatusAbsent)
                StatusPill("مجاز: ${stats.excusedCount} (${stats.excusedPct}%)", StatusExcused)
            }
        }
    }
}

@Composable
private fun SessionSummaryCard(session: AttendanceSession, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("attendance_session_card_${session.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    session.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(session.sessionDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Rounded.Edit, contentDescription = "عرض وتعديل الحضور", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(session.parsedSessionType.arabicLabel, ScoutGreenPrimary)
                StatusPill("${"%.0f".format(session.attendanceRate)}%", if (session.attendanceRate >= 75.0) StatusPresent else StatusExcused)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "الوقت: ${session.sessionTime}  •  المكان: ${session.location.ifBlank { "المقر" }}  •  بواسطة: ${session.recordedByName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("حاضر: ${session.presentCount}", StatusPresent)
                StatusPill("غائب: ${session.absentCount}", StatusAbsent)
                StatusPill("مجاز: ${session.excusedCount}", StatusExcused)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AttendanceSessionDialog(
    scouts: List<Scout>,
    activities: List<ScoutActivity>,
    defaultDate: String,
    existingSession: AttendanceSession?,
    existingRecords: List<AttendanceRecord>,
    canDelete: Boolean,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, List<Triple<Scout, String, String>>, String, String, Map<String, String>, Map<String, String>) -> Unit
) {
    var title by remember(existingSession?.id) { mutableStateOf(existingSession?.title ?: "الاجتماع الأسبوعي") }
    var date by remember(existingSession?.id, defaultDate) { mutableStateOf(existingSession?.sessionDate ?: defaultDate.ifBlank { FormatUtils.todayIso() }) }
    var time by remember(existingSession?.id) { mutableStateOf(existingSession?.sessionTime ?: "16:00") }
    var location by remember(existingSession?.id) { mutableStateOf(existingSession?.location ?: "مقر الفرقة") }
    var notes by remember(existingSession?.id) { mutableStateOf(existingSession?.notes ?: "") }
    var selectedActivityId by remember(existingSession?.id) { mutableStateOf(existingSession?.activityId ?: "") }
    var actExpanded by remember { mutableStateOf(false) }

    val statusMap = remember(existingSession?.id, scouts, existingRecords) {
        val prevByScout = existingRecords.associateBy { it.scoutId }
        mutableStateMapOf<String, String>().apply {
            scouts.forEach { scout -> put(scout.id, prevByScout[scout.id]?.status ?: AttendanceStatus.PRESENT.raw) }
        }
    }
    val excuseMap = remember(existingSession?.id, scouts, existingRecords) {
        val prevByScout = existingRecords.associateBy { it.scoutId }
        mutableStateMapOf<String, String>().apply {
            scouts.forEach { scout ->
                val prev = prevByScout[scout.id]
                put(scout.id, prev?.excuseReason?.ifBlank { prev.notes } ?: "")
            }
        }
    }
    val ratingMap = remember(existingSession?.id, scouts, existingRecords) {
        val prevByScout = existingRecords.associateBy { it.scoutId }
        mutableStateMapOf<String, String>().apply {
            scouts.forEach { scout ->
                put(scout.id, prevByScout[scout.id]?.rating ?: "")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            UnifiedDialogHeader(
                title = if (existingSession == null) "تسجيل اجتماع / حضور نشاط" else "عرض وتعديل سجل الحضور",
                subtitle = date,
                onDismiss = onDismiss,
                closeTestTag = "attendance_dialog_close_button"
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                if (activities.isNotEmpty()) {
                    val selectedAct = activities.firstOrNull { it.id == selectedActivityId }
                    ExposedDropdownMenuBox(expanded = actExpanded, onExpandedChange = { actExpanded = !actExpanded }) {
                        OutlinedTextField(
                            value = selectedAct?.let { "نشاط: ${it.title}" } ?: "اجتماع مستقل (غير مرتبط بنشاط)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("ربط بنشاط كشفي (اختياري)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = actExpanded) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = actExpanded, onDismissRequest = { actExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("اجتماع مستقل (غير مرتبط بنشاط)") },
                                onClick = { selectedActivityId = ""; actExpanded = false }
                            )
                            activities.forEach { act ->
                                DropdownMenuItem(
                                    text = { Text("${act.title} (${act.activityDate})") },
                                    onClick = {
                                        selectedActivityId = act.id
                                        if (existingSession == null) title = "حضور نشاط: ${act.title}"
                                        actExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("التاريخ (YYYY-MM-DD)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("الوقت") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(0.8f))
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("المكان") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("أفراد الفرقة (${scouts.size}):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (scouts.isEmpty()) {
                    Text("لا يوجد كشافون نشطون في هذه الفرقة حالياً.", style = MaterialTheme.typography.bodySmall, color = StatusExcused)
                } else {
                    scouts.forEach { scout ->
                        val current = statusMap[scout.id] ?: AttendanceStatus.PRESENT.raw
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(scout.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            val currentRating = ratingMap[scout.id] ?: ""
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                listOf(
                                    Triple(AttendanceStatus.PRESENT, "حاضر", StatusPresent),
                                    Triple(AttendanceStatus.ABSENT, "غائب", StatusAbsent),
                                    Triple(AttendanceStatus.EXCUSED, "مجاز", StatusExcused)
                                ).forEach { (st, label, accent) ->
                                    FilterChip(
                                        selected = current == st.raw,
                                        onClick = { statusMap[scout.id] = st.raw },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent.copy(alpha = 0.2f),
                                            selectedLabelColor = accent
                                        )
                                    )
                                }
                            }
                            AnimatedVisibility(visible = current == AttendanceStatus.PRESENT.raw) {
                                Column(modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)) {
                                    Text(
                                        "السلوك والتقييم:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        listOf(
                                            Triple(ActivityEvaluation.GOOD, "جيد", StatusPresent),
                                            Triple(ActivityEvaluation.AVERAGE, "متوسط", StatusPending),
                                            Triple(ActivityEvaluation.POOR, "سيء", StatusAbsent)
                                        ).forEach { (ev, label, accent) ->
                                            FilterChip(
                                                selected = currentRating == ev.raw,
                                                onClick = { ratingMap[scout.id] = if (currentRating == ev.raw) "" else ev.raw },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = accent.copy(alpha = 0.2f),
                                                    selectedLabelColor = accent
                                                ),
                                                modifier = Modifier.testTag("att_behavior_${scout.id}_${ev.raw}")
                                            )
                                        }
                                    }
                                }
                            }
                            AnimatedVisibility(visible = current == AttendanceStatus.EXCUSED.raw) {
                                OutlinedTextField(
                                    value = excuseMap[scout.id] ?: "",
                                    onValueChange = { excuseMap[scout.id] = it },
                                    label = { Text("اكتب السبب") },
                                    placeholder = { Text("سبب الإجازة أو الاعتذار...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
                if (canDelete && existingSession != null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onRequestDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAbsent),
                        border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حذف جلسة الحضور")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().length >= 2 && AttendancePeriodUtils.parseIsoDate(date) != null,
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    val entries = scouts.map { s ->
                        val st = statusMap[s.id] ?: AttendanceStatus.PRESENT.raw
                        val reason = if (st == AttendanceStatus.EXCUSED.raw) (excuseMap[s.id] ?: "") else ""
                        Triple(s, st, reason)
                    }
                    val filteredRatings = scouts.associate { s ->
                        val st = statusMap[s.id] ?: AttendanceStatus.PRESENT.raw
                        s.id to if (st == AttendanceStatus.PRESENT.raw) (ratingMap[s.id] ?: "") else ""
                    }
                    val typeRaw = if (selectedActivityId.isNotBlank()) AttendanceSessionType.ACTIVITY.raw else AttendanceSessionType.MEETING.raw
                    onSave(title.trim(), date.trim(), time.trim(), location.trim(), notes.trim(), entries, typeRaw, selectedActivityId, excuseMap.toMap(), filteredRatings)
                }
            ) { Text("حفظ ومزامنة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
