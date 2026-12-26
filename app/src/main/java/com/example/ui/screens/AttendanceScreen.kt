package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityEvaluation
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceSessionType
import com.example.data.model.AttendanceStatus
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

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
    var showCreate by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<AttendanceSession?>(null) }
    var deletingSession by remember { mutableStateOf<AttendanceSession?>(null) }
    var periodFilter by remember { mutableStateOf("الكل") }
    var typeFilter by remember { mutableStateOf("الكل") }
    val periods = listOf("الكل", "يومي", "أسبوعي", "شهري", "نصف سنوي", "سنوي")
    val sessionTypes = listOf("الكل", "اجتماع مستقل", "نشاط كشفي")

    val groupActiveScouts = remember(scouts, activeGroupId) {
        scouts.filter { !it.archived && it.groupId == activeGroupId }
    }
    val groupActivities = remember(activities, activeGroupId) {
        activities.filter { !it.archived && it.groupId == activeGroupId }
    }

    val filteredSessions = remember(sessions, periodFilter, typeFilter) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = FormatUtils.todayIso()
        val yearMonth = today.take(7)
        val year = today.take(4)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -7)
        val weekAgo = fmt.format(cal.time)
        val calHalf = Calendar.getInstance()
        calHalf.add(Calendar.DAY_OF_YEAR, -183)
        val halfYearAgo = fmt.format(calHalf.time)

        sessions.filter { s ->
            val matchesPeriod = when (periodFilter) {
                "يومي" -> s.sessionDate == today
                "أسبوعي" -> s.sessionDate >= weekAgo
                "شهري" -> s.sessionDate.startsWith(yearMonth)
                "نصف سنوي" -> s.sessionDate >= halfYearAgo
                "سنوي" -> s.sessionDate.startsWith(year)
                else -> true
            }
            val matchesType = when (typeFilter) {
                "اجتماع مستقل" -> s.parsedSessionType == AttendanceSessionType.MEETING
                "نشاط كشفي" -> s.parsedSessionType == AttendanceSessionType.ACTIVITY
                else -> true
            }
            matchesPeriod && matchesType
        }
    }

    val totalP = filteredSessions.sumOf { it.presentCount }
    val totalA = filteredSessions.sumOf { it.absentCount }
    val totalE = filteredSessions.sumOf { it.excusedCount }
    val totalAll = totalP + totalA + totalE
    val rate = if (totalAll > 0) (totalP * 100.0 / totalAll) else 0.0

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
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(periods) { p ->
                            FilterChip(
                                selected = periodFilter == p,
                                onClick = { periodFilter = p },
                                label = { Text(p) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sessionTypes) { t ->
                            FilterChip(
                                selected = typeFilter == t,
                                onClick = { typeFilter = t },
                                label = { Text(t) }
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ملخص الحضور ($periodFilter)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusPill("حاضر: $totalP", StatusPresent)
                            StatusPill("غائب: $totalA", StatusAbsent)
                            StatusPill("مجاز/معتذر: $totalE", StatusExcused)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "نسبة الحضور العامة: ${"%.1f".format(rate)}%  (${filteredSessions.size} جلسة)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item { SectionHeader(title = "سجل الاجتماعات وحضور الأنشطة") }

            if (filteredSessions.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.EventNote,
                        title = "لا توجد جلسات حضور مطابقة",
                        subtitle = "اضغط على زر (+) لتسجيل اجتماع مستقل أو ربط الحضور بنشاط كشفي."
                    )
                }
            } else {
                items(filteredSessions, key = { it.id }) { session ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingSession = session }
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
            }

            if (groupActiveScouts.isNotEmpty() && records.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(title = "نسبة التزام جميع الكشافين (${groupActiveScouts.size})")
                }
                items(groupActiveScouts, key = { "rate_${it.id}" }) { scout ->
                    val sRecs = records.filter { it.scoutId == scout.id }
                    val sRate = if (sRecs.isNotEmpty()) (sRecs.count { it.status == "present" } * 100) / sRecs.size else 0
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(scout.fullName, style = MaterialTheme.typography.bodyMedium)
                            }
                            StatusPill("$sRate% (${sRecs.size})", if (sRate >= 75) StatusPresent else StatusExcused)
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
            existingSession = null,
            existingRecords = emptyList(),
            canDelete = false,
            onRequestDelete = {},
            onDismiss = { showCreate = false },
            onSave = { title, date, time, location, notes, entries, sessionType, activityId, excuseReasons, ratings ->
                onSaveSession(activeGroupId, title, date, time, location, notes, entries, null, sessionType, activityId, excuseReasons, ratings)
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
            title = { Text("تأكيد حذف جلسة الحضور") },
            text = { Text("هل أنت متأكد من حذف «${target.title}» بتاريخ ${target.sessionDate} مع جميع سجلات الحضور المرتبطة بها؟ سيتم توثيق العملية في سجل التدقيق.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    onClick = { onDeleteSession(target); deletingSession = null }
                ) { Text("حذف نهائي") }
            },
            dismissButton = { TextButton(onClick = { deletingSession = null }) { Text("إلغاء") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AttendanceSessionDialog(
    scouts: List<Scout>,
    activities: List<ScoutActivity>,
    existingSession: AttendanceSession?,
    existingRecords: List<AttendanceRecord>,
    canDelete: Boolean,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, List<Triple<Scout, String, String>>, String, String, Map<String, String>, Map<String, String>) -> Unit
) {
    var title by remember(existingSession?.id) { mutableStateOf(existingSession?.title ?: "الاجتماع الأسبوعي") }
    var date by remember(existingSession?.id) { mutableStateOf(existingSession?.sessionDate ?: FormatUtils.todayIso()) }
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
        title = { Text(if (existingSession == null) "تسجيل اجتماع / حضور نشاط" else "عرض وتعديل سجل الحضور") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (activities.isNotEmpty()) {
                    val selectedAct = activities.firstOrNull { it.id == selectedActivityId }
                    ExposedDropdownMenuBox(expanded = actExpanded, onExpandedChange = { actExpanded = !actExpanded }) {
                        OutlinedTextField(
                            value = selectedAct?.let { "نشاط: ${it.title}" } ?: "اجتماع مستقل (غير مرتبط بنشاط)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("ربط بنشاط كشفي (اختياري)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = actExpanded) },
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
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("التاريخ") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("الوقت") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("المكان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                                AttendanceStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = current == st.raw,
                                        onClick = { statusMap[scout.id] = st.raw },
                                        label = { Text(st.arabicLabel, style = MaterialTheme.typography.labelSmall) }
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
                        modifier = Modifier.fillMaxWidth()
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
                enabled = title.trim().length >= 2,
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
                    onSave(title, date, time, location, notes, entries, typeRaw, selectedActivityId, excuseMap.toMap(), filteredRatings)
                }
            ) { Text("حفظ ومزامنة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
