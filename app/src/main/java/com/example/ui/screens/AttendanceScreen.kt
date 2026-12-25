package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AttendanceStatus
import com.example.data.model.Scout
import com.example.data.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPresent

@Composable
fun AttendanceScreen(
    activeGroupId: String,
    scouts: List<Scout>,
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
        existingSessionId: String?
    ) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<AttendanceSession?>(null) }
    var periodFilter by remember { mutableStateOf("الكل") }
    val periods = listOf("الكل", "يومي", "أسبوعي", "شهري", "نصف سنوي", "سنوي")

    val groupActiveScouts = remember(scouts, activeGroupId) {
        scouts.filter { !it.archived && it.groupId == activeGroupId }
    }

    val filteredSessions = remember(sessions, periodFilter) {
        val today = FormatUtils.todayIso()
        val yearMonth = today.take(7)
        val year = today.take(4)
        when (periodFilter) {
            "يومي" -> sessions.filter { it.sessionDate == today }
            "أسبوعي" -> sessions.take(4)
            "شهري" -> sessions.filter { it.sessionDate.startsWith(yearMonth) }
            "نصف سنوي" -> sessions.filter { it.sessionDate.startsWith(year) }.take(26)
            "سنوي" -> sessions.filter { it.sessionDate.startsWith(year) }
            else -> sessions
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(periods) { p ->
                        FilterChip(
                            selected = periodFilter == p,
                            onClick = { periodFilter = p },
                            label = { Text(p) }
                        )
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
                            StatusPill("معتذر: $totalE", StatusExcused)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "نسبة الالتزام الإجمالية: ${"%.1f".format(rate)}%  (${filteredSessions.size} اجتماع)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item { SectionHeader(title = "سجل الاجتماعات") }

            if (filteredSessions.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.EventNote,
                        title = "لا توجد اجتماعات مسجلة",
                        subtitle = "اضغط على زر (+) لإنشاء اجتماع وتسجيل حضور الكشافين فوراً."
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
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "عرض وتعديل الحضور",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "الوقت: ${session.sessionTime}  •  المكان: ${session.location.ifBlank { "المقر" }}  •  بواسطة: ${session.recordedByName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill("حاضر: ${session.presentCount}", StatusPresent)
                                StatusPill("غائب: ${session.absentCount}", StatusAbsent)
                                StatusPill("معتذر: ${session.excusedCount}", StatusExcused)
                            }
                        }
                    }
                }
            }

            if (groupActiveScouts.isNotEmpty() && records.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(title = "نسبة التزام الكشافين")
                }
                items(groupActiveScouts.take(30), key = { "rate_${it.id}" }) { scout ->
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
            existingSession = null,
            existingRecords = emptyList(),
            onDismiss = { showCreate = false },
            onSave = { title, date, time, location, notes, entries ->
                onSaveSession(activeGroupId, title, date, time, location, notes, entries, null)
                showCreate = false
            }
        )
    }

    editingSession?.let { target ->
        val sessionRecords = remember(records, target.id) {
            records.filter { it.sessionId == target.id }
        }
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
            existingSession = target,
            existingRecords = sessionRecords,
            onDismiss = { editingSession = null },
            onSave = { title, date, time, location, notes, entries ->
                onSaveSession(target.groupId, title, date, time, location, notes, entries, target.id)
                editingSession = null
            }
        )
    }
}

@Composable
private fun AttendanceSessionDialog(
    scouts: List<Scout>,
    existingSession: AttendanceSession?,
    existingRecords: List<AttendanceRecord>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, List<Triple<Scout, String, String>>) -> Unit
) {
    var title by remember(existingSession?.id) { mutableStateOf(existingSession?.title ?: "الاجتماع الأسبوعي") }
    var date by remember(existingSession?.id) { mutableStateOf(existingSession?.sessionDate ?: FormatUtils.todayIso()) }
    var time by remember(existingSession?.id) { mutableStateOf(existingSession?.sessionTime ?: "16:00") }
    var location by remember(existingSession?.id) { mutableStateOf(existingSession?.location ?: "مقر الفرقة") }
    var notes by remember(existingSession?.id) { mutableStateOf(existingSession?.notes ?: "") }
    val statusMap = remember(existingSession?.id, scouts, existingRecords) {
        val prevByScout = existingRecords.associateBy { it.scoutId }
        mutableStateMapOf<String, String>().apply {
            scouts.forEach { scout ->
                put(scout.id, prevByScout[scout.id]?.status ?: AttendanceStatus.PRESENT.raw)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingSession == null) "تسجيل اجتماع وحضور وغياب" else "عرض وتعديل سجل الاجتماع") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الاجتماع") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("التاريخ") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("الوقت") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("المكان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("أفراد الفرقة (${scouts.size}):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (scouts.isEmpty()) {
                    Text("لا يوجد كشافون نشطون في هذه الفرقة حالياً. أضف كشافين أولاً من قسم الأفراد.", style = MaterialTheme.typography.bodySmall, color = StatusExcused)
                } else {
                    scouts.forEach { scout ->
                        val current = statusMap[scout.id] ?: AttendanceStatus.PRESENT.raw
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(scout.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AttendanceStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = current == st.raw,
                                        onClick = { statusMap[scout.id] = st.raw },
                                        label = { Text(st.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().length >= 2,
                onClick = {
                    val entries = scouts.map { s -> Triple(s, statusMap[s.id] ?: AttendanceStatus.PRESENT.raw, "") }
                    onSave(title, date, time, location, notes, entries)
                }
            ) { Text("حفظ ومزامنة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
