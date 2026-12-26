package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityEvaluation
import com.example.data.model.ActivityPhase
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SCOUT_ACTIVITY_TYPES
import com.example.data.model.SafeUrlUtils
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.UserAccount
import com.example.data.repository.ActivityAttendanceEntry
import com.example.data.repository.ScoutsRepository
import com.example.data.util.ExportUtils
import com.example.data.util.FormatUtils
import com.example.data.util.PdfExportUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent

@Composable
fun ActivitiesScreen(
    user: UserAccount,
    activeGroupId: String,
    scouts: List<Scout>,
    activities: List<ScoutActivity>,
    attendanceRecords: List<AttendanceRecord>,
    onSaveActivityWithAttendance: (ScoutActivity, List<ActivityAttendanceEntry>, Boolean) -> Unit,
    onDeleteActivity: (ScoutActivity) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var phaseFilter by remember { mutableStateOf("الكل") }
    var showEditor by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<ScoutActivity?>(null) }
    var viewingActivity by remember { mutableStateOf<ScoutActivity?>(null) }
    var deletingActivity by remember { mutableStateOf<ScoutActivity?>(null) }

    val groupScouts = remember(scouts, activeGroupId) {
        scouts.filter { !it.archived && it.groupId == activeGroupId }
    }
    val filtered = remember(activities, search, phaseFilter) {
        activities.filter { a ->
            val matchesSearch = search.isBlank() ||
                a.title.contains(search, ignoreCase = true) ||
                a.activityType.contains(search, ignoreCase = true) ||
                a.location.contains(search, ignoreCase = true)
            val matchesPhase = phaseFilter == "الكل" || a.parsedPhase.arabicLabel == phaseFilter
            matchesSearch && matchesPhase
        }
    }

    val totalActPresent = filtered.sumOf { it.presentCount }
    val totalActAbsent = filtered.sumOf { it.absentCount }
    val totalActExcused = filtered.sumOf { it.excusedCount }
    val totalActMarked = totalActPresent + totalActAbsent + totalActExcused
    val overallActRate = if (totalActMarked > 0) (totalActPresent * 100.0) / totalActMarked else 0.0

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingActivity = null; showEditor = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_activity_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "إضافة نشاط كشفي")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("ابحث عن نشاط بالاسم أو النوع أو المكان...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "بحث") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = phaseFilter == "الكل", onClick = { phaseFilter = "الكل" }, label = { Text("الكل") })
                }
                items(ActivityPhase.entries) { ph ->
                    FilterChip(selected = phaseFilter == ph.arabicLabel, onClick = { phaseFilter = ph.arabicLabel }, label = { Text(ph.arabicLabel) })
                }
            }
            Spacer(Modifier.height(8.dp))

            // Overall Activities Attendance Summary
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "نسبة الحضور العامة للنشاطات: ${"%.1f".format(overallActRate)}% (${filtered.size} نشاط)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("حاضر: $totalActPresent", StatusPresent)
                        StatusPill("غائب: $totalActAbsent", StatusAbsent)
                        StatusPill("مجاز/معتذر: $totalActExcused", StatusExcused)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.EventAvailable,
                    title = "لا توجد أنشطة مسجلة",
                    subtitle = "أضف نشاطاً مع تسجيل حضور وتقييم كل فرد (جيد/متوسط/سيء)."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { act ->
                        val phaseColor = when (act.parsedPhase) {
                            ActivityPhase.PLANNING -> ScoutGold
                            ActivityPhase.ACTIVE -> ScoutGreenPrimary
                            ActivityPhase.COMPLETED -> StatusPresent
                            ActivityPhase.CANCELLED -> StatusAbsent
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingActivity = act }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(act.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    StatusPill(text = act.parsedPhase.arabicLabel, color = phaseColor)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${act.location}  •  ${act.activityDate} (${act.startTime} - ${act.endTime})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.People, contentDescription = null, tint = StatusPending, modifier = Modifier.size(16.dp))
                                    Text("المشاركون: ${act.participantIds.size}", style = MaterialTheme.typography.labelMedium, color = StatusPending)
                                    if (act.totalAttendanceMarked > 0) {
                                        StatusPill("حضور ${"%.0f".format(act.attendanceRate)}%", if (act.attendanceRate >= 75.0) StatusPresent else StatusExcused)
                                    }
                                    if (act.pdfReportUrl.isNotBlank()) {
                                        StatusPill("PDF مرفق", ScoutGreenPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val existingRecs = remember(editingActivity?.id, attendanceRecords) {
            val target = editingActivity
            if (target == null) emptyList()
            else attendanceRecords.filter {
                it.activityId == target.id || (target.linkedSessionId.isNotBlank() && it.sessionId == target.linkedSessionId)
            }
        }
        ActivityEditorDialog(
            initial = editingActivity,
            existingRecords = existingRecs,
            groupId = activeGroupId,
            groupScouts = groupScouts,
            onDismiss = { showEditor = false },
            onSave = { act, entries ->
                onSaveActivityWithAttendance(act, entries, editingActivity == null)
                showEditor = false
            }
        )
    }

    viewingActivity?.let { act ->
        val actRecords = remember(act.id, attendanceRecords) {
            attendanceRecords.filter { it.activityId == act.id || (act.linkedSessionId.isNotBlank() && it.sessionId == act.linkedSessionId) }
        }
        AlertDialog(
            onDismissRequest = { viewingActivity = null },
            title = { Text(act.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(act.activityType, ScoutGreenPrimary)
                        StatusPill(act.parsedPhase.arabicLabel, ScoutGold)
                    }
                    Text("المكان: ${act.location}", style = MaterialTheme.typography.bodyMedium)
                    Text("التاريخ: ${act.activityDate}  |  الوقت: ${act.startTime} - ${act.endTime}", style = MaterialTheme.typography.bodyMedium)
                    if (act.totalAttendanceMarked > 0) {
                        Text(
                            "نسبة الحضور: ${"%.1f".format(act.attendanceRate)}% (حاضر ${act.presentCount} | غائب ${act.absentCount} | مجاز ${act.excusedCount})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (act.description.isNotBlank()) Text("الوصف: ${act.description}", style = MaterialTheme.typography.bodySmall)
                    if (act.notes.isNotBlank()) Text("ملاحظات: ${act.notes}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("الحضور والتقييم (${actRecords.size.takeIf { it > 0 } ?: act.participantNames.size}):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (actRecords.isNotEmpty()) {
                        actRecords.forEach { rec ->
                            val eStr = if (rec.excuseReason.isNotBlank()) " (السبب: ${rec.excuseReason})" else ""
                            val behaviorInfo = when (rec.parsedRating) {
                                ActivityEvaluation.GOOD -> "جيدة" to StatusPresent
                                ActivityEvaluation.AVERAGE -> "متوسطة" to StatusPending
                                ActivityEvaluation.POOR -> "سيئة" to StatusAbsent
                                ActivityEvaluation.NONE -> null
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                                Text("• ${rec.scoutName} — ${rec.parsedStatus.arabicLabel}$eStr", style = MaterialTheme.typography.bodySmall)
                                if (behaviorInfo != null) {
                                    Row(modifier = Modifier.padding(start = 10.dp)) {
                                        StatusPill("أسلوبه وتصرفاته: ${behaviorInfo.first}", behaviorInfo.second)
                                    }
                                }
                            }
                        }
                    } else if (act.participantNames.isNotEmpty()) {
                        Text(act.participantNames.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("لم يُسجّل مشاركون بعد.", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val file = PdfExportUtils.exportActivityPdf(context, act, ScoutsRepository.groupDisplayName(act.groupId), actRecords)
                                ExportUtils.shareFile(context, file, "application/pdf", "مشاركة تقرير النشاط PDF")
                            }.onFailure { onMessage("تعذّر تصدير تقرير النشاط PDF.") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تصدير تقرير النشاط PDF")
                    }
                    if (act.pdfReportUrl.isNotBlank() && SafeUrlUtils.isAllowedPdfUrl(act.pdfReportUrl)) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(act.pdfReportUrl)))
                                }.onFailure { onMessage("تعذّر فتح رابط التقرير.") }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(act.pdfReportTitle.ifBlank { "فتح تقرير PDF المرفق" })
                        }
                    }
                    if (user.parsedRole.canManageScouts) {
                        if (!act.archived) {
                            OutlinedButton(
                                onClick = {
                                    onSaveActivityWithAttendance(act.copy(status = "archived"), emptyList(), false)
                                    viewingActivity = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("أرشفة النشاط")
                            }
                        }
                        OutlinedButton(
                            onClick = { viewingActivity = null; deletingActivity = act },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAbsent),
                            border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حذف النشاط")
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    editingActivity = act
                    viewingActivity = null
                    showEditor = true
                }) { Text("تعديل") }
            },
            dismissButton = { TextButton(onClick = { viewingActivity = null }) { Text("إغلاق") } }
        )
    }

    deletingActivity?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingActivity = null },
            title = { Text("تأكيد حذف النشاط") },
            text = { Text("هل أنت متأكد من حذف نشاط «${target.title}» وسجل الحضور المرتبط به؟ سيتم توثيق العملية في سجل التدقيق.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    onClick = { onDeleteActivity(target); deletingActivity = null }
                ) { Text("حذف نهائي") }
            },
            dismissButton = { TextButton(onClick = { deletingActivity = null }) { Text("إلغاء") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActivityEditorDialog(
    initial: ScoutActivity?,
    existingRecords: List<AttendanceRecord>,
    groupId: String,
    groupScouts: List<Scout>,
    onDismiss: () -> Unit,
    onSave: (ScoutActivity, List<ActivityAttendanceEntry>) -> Unit
) {
    var activityType by remember { mutableStateOf(initial?.activityType ?: SCOUT_ACTIVITY_TYPES.first()) }
    var phase by remember { mutableStateOf(initial?.parsedPhase ?: ActivityPhase.ACTIVE) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var date by remember { mutableStateOf(initial?.activityDate ?: FormatUtils.todayIso()) }
    var startTime by remember { mutableStateOf(initial?.startTime ?: "15:00") }
    var endTime by remember { mutableStateOf(initial?.endTime ?: "18:00") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var pdfReportUrl by remember { mutableStateOf(initial?.pdfReportUrl ?: "") }
    var pdfReportTitle by remember { mutableStateOf(initial?.pdfReportTitle ?: "") }
    var typeExpanded by remember { mutableStateOf(false) }
    val photos = remember { mutableStateListOf<String>().apply { addAll(initial?.photoUrls ?: emptyList()) } }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val statusMap = remember(initial?.id, groupScouts, existingRecords) {
        val recByScout = existingRecords.associateBy { it.scoutId }
        val prevIds = initial?.participantIds?.toSet() ?: emptySet()
        mutableStateMapOf<String, String>().apply {
            groupScouts.forEach { s ->
                val defaultStatus = recByScout[s.id]?.status ?: if (s.id in prevIds || initial == null) AttendanceStatus.PRESENT.raw else AttendanceStatus.ABSENT.raw
                put(s.id, defaultStatus)
            }
        }
    }
    val excuseMap = remember(initial?.id, groupScouts, existingRecords) {
        val recByScout = existingRecords.associateBy { it.scoutId }
        mutableStateMapOf<String, String>().apply {
            groupScouts.forEach { s -> put(s.id, recByScout[s.id]?.excuseReason ?: "") }
        }
    }
    val ratingMap = remember(initial?.id, groupScouts, existingRecords) {
        val recByScout = existingRecords.associateBy { it.scoutId }
        mutableStateMapOf<String, String>().apply {
            groupScouts.forEach { s -> put(s.id, recByScout[s.id]?.rating ?: "") }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris: List<Uri> ->
        uris.forEach { if (photos.size < 10) photos.add(it.toString()) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة نشاط مع حضور وتقييم" else "تعديل النشاط والحضور والتقييم") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = !typeExpanded }) {
                    OutlinedTextField(
                        value = activityType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("نوع النشاط") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        SCOUT_ACTIVITY_TYPES.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { activityType = t; typeExpanded = false })
                        }
                    }
                }
                Text("مرحلة النشاط:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ActivityPhase.entries) { ph ->
                        FilterChip(selected = phase == ph, onClick = { phase = ph }, label = { Text(ph.arabicLabel) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم النشاط *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("مكان النشاط *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("تاريخ النشاط") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("البداية") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("النهاية") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("وصف النشاط") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات إضافية") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pdfReportTitle, onValueChange = { pdfReportTitle = it }, label = { Text("عنوان تقرير PDF خارجي (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pdfReportUrl, onValueChange = { pdfReportUrl = it }, label = { Text("رابط تقرير PDF (https://...)") }, placeholder = { Text("رابط Google Drive أو موقع آمن") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إرفاق صور النشاط (${photos.size})")
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("الحضور وتقييم كل فرد (${groupScouts.size}):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (groupScouts.isEmpty()) {
                    Text("لا يوجد كشافون نشطون في الفرقة حالياً.", style = MaterialTheme.typography.bodySmall, color = StatusExcused)
                } else {
                    groupScouts.forEach { scout ->
                        val st = statusMap[scout.id] ?: AttendanceStatus.PRESENT.raw
                        val rt = ratingMap[scout.id] ?: ""
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(scout.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    AttendanceStatus.entries.forEach { opt ->
                                        FilterChip(
                                            selected = st == opt.raw,
                                            onClick = { statusMap[scout.id] = opt.raw },
                                            label = { Text(opt.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                AnimatedVisibility(visible = st == AttendanceStatus.EXCUSED.raw) {
                                    OutlinedTextField(
                                        value = excuseMap[scout.id] ?: "",
                                        onValueChange = { excuseMap[scout.id] = it },
                                        label = { Text("اكتب السبب") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                    )
                                }
                                AnimatedVisibility(visible = st == AttendanceStatus.PRESENT.raw) {
                                    Column(modifier = Modifier.padding(top = 6.dp)) {
                                        Text(
                                            "أسلوبه وتصرفاته في النشاط:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            listOf(
                                                Triple(ActivityEvaluation.GOOD, "جيدة", StatusPresent),
                                                Triple(ActivityEvaluation.AVERAGE, "متوسطة", StatusPending),
                                                Triple(ActivityEvaluation.POOR, "سيئة", StatusAbsent)
                                            ).forEach { (ev, behaviorLabel, accent) ->
                                                FilterChip(
                                                    selected = rt == ev.raw,
                                                    onClick = { ratingMap[scout.id] = if (rt == ev.raw) "" else ev.raw },
                                                    label = { Text(behaviorLabel, style = MaterialTheme.typography.labelSmall) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = accent.copy(alpha = 0.2f),
                                                        selectedLabelColor = accent
                                                    ),
                                                    modifier = Modifier.testTag("behavior_${scout.id}_${ev.raw}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg ?: "", color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length < 2 || location.trim().isEmpty()) {
                        errorMsg = "يرجى إدخال اسم ومكان النشاط."
                        return@Button
                    }
                    if (!SafeUrlUtils.isAllowedPdfUrl(pdfReportUrl)) {
                        errorMsg = "رابط تقرير PDF يجب أن يبدأ بـ https://"
                        return@Button
                    }
                    val entries = groupScouts.map { s ->
                        val st = statusMap[s.id] ?: AttendanceStatus.PRESENT.raw
                        ActivityAttendanceEntry(
                            scout = s,
                            statusRaw = st,
                            excuseReason = if (st == AttendanceStatus.EXCUSED.raw) (excuseMap[s.id] ?: "") else "",
                            rating = if (st == AttendanceStatus.PRESENT.raw) (ratingMap[s.id] ?: "") else ""
                        )
                    }
                    onSave(
                        (initial ?: ScoutActivity()).copy(
                            groupId = groupId,
                            activityType = activityType,
                            phase = phase.raw,
                            title = title.trim(),
                            location = location.trim(),
                            activityDate = date.trim(),
                            startTime = startTime.trim(),
                            endTime = endTime.trim(),
                            description = description.trim(),
                            notes = notes.trim(),
                            pdfReportUrl = pdfReportUrl.trim(),
                            pdfReportTitle = pdfReportTitle.trim(),
                            photoUrls = photos.toList()
                        ),
                        entries
                    )
                }
            ) { Text("حفظ ومزامنة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
