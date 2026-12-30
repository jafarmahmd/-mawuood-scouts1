package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityPhase
import com.example.data.model.AttendanceRecord
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.UserAccount
import com.example.data.repository.ActivityAttendanceEntry
import com.example.data.repository.ScoutsRepository
import com.example.data.util.ExportUtils
import com.example.data.util.FormatUtils
import com.example.data.util.PdfExportUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusPresent
import com.example.data.model.ScoutGroup
import com.example.ui.components.PdfReadyDriveDialog
import com.example.ui.components.PendingPdfDriveAction
import com.example.ui.components.rememberDriveAuthController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ActivityTabFilter(val label: String) {
    ALL("الكل"),
    PLANNED("مخططة"),
    EXECUTED("منفذة"),
    CANCELLED("ملغية")
}

private data class PendingMonthlyExport(
    val isPlanned: Boolean,
    val selectedOnly: Boolean,
    val initialMonth: Int,
    val initialYear: Int
)

@Composable
fun ActivitiesScreen(
    user: UserAccount,
    activeGroupId: String,
    activeGroup: ScoutGroup? = null,
    scouts: List<Scout>,
    activities: List<ScoutActivity>,
    attendanceRecords: List<AttendanceRecord>,
    onSaveActivityWithAttendance: (ScoutActivity, List<ActivityAttendanceEntry>, Boolean) -> Unit,
    onDeleteActivity: (ScoutActivity) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val driveAuth = rememberDriveAuthController(onMessage)
    val driveMediaFolderId = activeGroup?.driveMediaFolderId.orEmpty()
    var search by remember { mutableStateOf("") }
    var tabFilter by remember { mutableStateOf(ActivityTabFilter.ALL) }
    var selectionMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    var showEditor by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<ScoutActivity?>(null) }
    var viewingActivity by remember { mutableStateOf<ScoutActivity?>(null) }
    var deletingActivity by remember { mutableStateOf<ScoutActivity?>(null) }
    var showExportChoiceDialog by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<PendingMonthlyExport?>(null) }
    var pendingPdfDrive by remember { mutableStateOf<PendingPdfDriveAction?>(null) }
    var pendingPdfLinkTarget by remember { mutableStateOf<ScoutActivity?>(null) }
    var exportingPdf by remember { mutableStateOf(false) }

    // Pressing Back exits multi-select mode cleanly before navigating away.
    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selectedIds.clear()
    }

    val groupScouts = remember(scouts, activeGroupId) {
        scouts.filter { !it.archived && it.groupId == activeGroupId }
    }

    val plannedCount = remember(activities) { activities.count { it.parsedPhase == ActivityPhase.PLANNING } }
    val executedCount = remember(activities) {
        activities.count { it.parsedPhase == ActivityPhase.ACTIVE || it.parsedPhase == ActivityPhase.COMPLETED }
    }
    val cancelledCount = remember(activities) { activities.count { it.parsedPhase == ActivityPhase.CANCELLED } }

    val filtered = remember(activities, search, tabFilter) {
        activities.filter { a ->
            val matchesSearch = search.isBlank() ||
                a.title.contains(search, ignoreCase = true) ||
                a.activityType.contains(search, ignoreCase = true) ||
                a.location.contains(search, ignoreCase = true)
            val matchesTab = when (tabFilter) {
                ActivityTabFilter.ALL -> true
                ActivityTabFilter.PLANNED -> a.parsedPhase == ActivityPhase.PLANNING
                ActivityTabFilter.EXECUTED -> a.parsedPhase == ActivityPhase.ACTIVE || a.parsedPhase == ActivityPhase.COMPLETED
                ActivityTabFilter.CANCELLED -> a.parsedPhase == ActivityPhase.CANCELLED
            }
            matchesSearch && matchesTab
        }
    }

    val plannedList = remember(filtered) {
        filtered.filter { it.parsedPhase == ActivityPhase.PLANNING }
            .sortedWith(compareBy({ if (it.effectiveMonth in 1..12) it.effectiveMonth else 99 }, { it.activityDate }))
    }
    val executedList = remember(filtered) {
        filtered.filter { it.parsedPhase == ActivityPhase.ACTIVE || it.parsedPhase == ActivityPhase.COMPLETED }
            .sortedByDescending { it.activityDate }
    }
    val cancelledList = remember(filtered) {
        filtered.filter { it.parsedPhase == ActivityPhase.CANCELLED }
            .sortedByDescending { it.activityDate }
    }

    val totalActPresent = filtered.sumOf { it.presentCount }
    val totalActAbsent = filtered.sumOf { it.absentCount }
    val totalActExcused = filtered.sumOf { it.excusedCount }
    val totalActMarked = totalActPresent + totalActAbsent + totalActExcused
    val overallActRate = if (totalActMarked > 0) (totalActPresent * 100.0) / totalActMarked else 0.0

    fun toggleSelection(id: String) {
        if (id in selectedIds) selectedIds.remove(id) else selectedIds.add(id)
    }

    fun startMonthlyExport(isPlanned: Boolean, selectedOnly: Boolean) {
        val chosen = if (selectedOnly) activities.filter { it.id in selectedIds } else emptyList()
        val first = chosen.firstOrNull()
        val initMonth = first?.effectiveMonth?.takeIf { it in 1..12 } ?: FormatUtils.currentMonth()
        val initYear = first?.effectiveYear?.takeIf { it in 2020..2100 } ?: FormatUtils.currentYear()
        pendingExport = PendingMonthlyExport(
            isPlanned = isPlanned,
            selectedOnly = selectedOnly,
            initialMonth = initMonth,
            initialYear = initYear
        )
    }

    Scaffold(
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(
                    onClick = { editingActivity = null; showEditor = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_activity_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة نشاط كشفي")
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = selectionMode,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = if (selectedIds.isEmpty()) {
                                "اضغط على الأنشطة التي تريد تضمينها في التقرير"
                            } else {
                                "تصدير (${selectedIds.size}) نشاط محدد على الورقة الرسمية:"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                enabled = selectedIds.isNotEmpty() && !exportingPdf,
                                onClick = { startMonthlyExport(isPlanned = true, selectedOnly = true) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_selected_planned_pdf_button")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مخطط شهري", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                enabled = selectedIds.isNotEmpty() && !exportingPdf,
                                onClick = { startMonthlyExport(isPlanned = false, selectedOnly = true) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_selected_executed_pdf_button")
                            ) {
                                if (exportingPdf) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("منفذ شهري", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // Row 1: Compact Search + Selection Mode toggle button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("ابحث باسم النشاط أو مكانه...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "بحث") },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectionMode) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            selectionMode = !selectionMode
                            if (!selectionMode) selectedIds.clear()
                        }
                        .testTag("toggle_activity_selection_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (selectionMode) Icons.Rounded.Close else Icons.Rounded.Checklist,
                            contentDescription = if (selectionMode) "إغلاق وضع التحديد" else "تحديد أنشطة للتصدير",
                            tint = if (selectionMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Row 2: Clean Segmented Phase Tabs with counts
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                ) {
                    ActivityTabFilter.entries.forEach { tab ->
                        val count = when (tab) {
                            ActivityTabFilter.ALL -> activities.size
                            ActivityTabFilter.PLANNED -> plannedCount
                            ActivityTabFilter.EXECUTED -> executedCount
                            ActivityTabFilter.CANCELLED -> cancelledCount
                        }
                        val isSelected = tabFilter == tab
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                )
                                .clickable { tabFilter = tab }
                                .testTag("activities_tab_${tab.name.lowercase()}")
                        ) {
                            Text(
                                text = "${tab.label} ($count)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Row 3: Slim, tidy stats strip
            ActivitySummaryStrip(
                activityCount = filtered.size,
                attendanceRate = overallActRate,
                presentCount = totalActPresent,
                absentCount = totalActAbsent,
                excusedCount = totalActExcused
            )

            Spacer(Modifier.height(6.dp))

            // Row 4: Contextual action row (Normal Export vs Selection Controls)
            if (selectionMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        text = "المحدد: ${selectedIds.size} من ${filtered.size}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val allVisibleSelected = filtered.isNotEmpty() && filtered.all { it.id in selectedIds }
                        TextButton(
                            onClick = {
                                if (allVisibleSelected) {
                                    selectedIds.removeAll(filtered.map { it.id }.toSet())
                                } else {
                                    filtered.forEach { if (it.id !in selectedIds) selectedIds.add(it.id) }
                                }
                            },
                            modifier = Modifier.testTag("select_all_activities_button")
                        ) {
                            Text(if (allVisibleSelected) "إلغاء الكل" else "تحديد الكل")
                        }
                        TextButton(
                            onClick = {
                                selectionMode = false
                                selectedIds.clear()
                            }
                        ) {
                            Text("إلغاء")
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = {
                            if (filtered.isEmpty()) {
                                onMessage("لا توجد أنشطة متاحة للتحديد.")
                            } else {
                                selectionMode = true
                            }
                        },
                        modifier = Modifier.testTag("start_select_activities_button")
                    ) {
                        Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تحديد أنشطة للتصدير")
                    }
                    OutlinedButton(
                        enabled = !exportingPdf,
                        onClick = { showExportChoiceDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_monthly_pdf_menu_button")
                    ) {
                        if (exportingPdf) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("تقرير شهري PDF", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.EventAvailable,
                    title = "لا توجد أنشطة مطابقة",
                    subtitle = "أضف نشاطاً جديداً من زر (+) أو غيّر تبويب التصفية بالأعلى."
                )
            } else {
                val showGroupedHeaders = tabFilter == ActivityTabFilter.ALL && search.isBlank()
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = if (selectionMode) 24.dp else 88.dp)
                ) {
                    if (showGroupedHeaders) {
                        if (plannedList.isNotEmpty()) {
                            item(key = "hdr_planned") {
                                ActivitySectionHeader("النشاطات المخططة", plannedList.size, ScoutGold)
                            }
                            items(plannedList, key = { it.id }) { act ->
                                ActivityListCard(
                                    activity = act,
                                    selectionMode = selectionMode,
                                    isSelected = act.id in selectedIds,
                                    onClick = {
                                        if (selectionMode) toggleSelection(act.id) else viewingActivity = act
                                    },
                                    onLongClick = {
                                        selectionMode = true
                                        if (act.id !in selectedIds) selectedIds.add(act.id)
                                    }
                                )
                            }
                        }
                        if (executedList.isNotEmpty()) {
                            item(key = "hdr_executed") {
                                ActivitySectionHeader("قيد التنفيذ والمكتملة", executedList.size, ScoutGreenPrimary)
                            }
                            items(executedList, key = { it.id }) { act ->
                                ActivityListCard(
                                    activity = act,
                                    selectionMode = selectionMode,
                                    isSelected = act.id in selectedIds,
                                    onClick = {
                                        if (selectionMode) toggleSelection(act.id) else viewingActivity = act
                                    },
                                    onLongClick = {
                                        selectionMode = true
                                        if (act.id !in selectedIds) selectedIds.add(act.id)
                                    }
                                )
                            }
                        }
                        if (cancelledList.isNotEmpty()) {
                            item(key = "hdr_cancelled") {
                                ActivitySectionHeader("النشاطات الملغية", cancelledList.size, StatusAbsent)
                            }
                            items(cancelledList, key = { it.id }) { act ->
                                ActivityListCard(
                                    activity = act,
                                    selectionMode = selectionMode,
                                    isSelected = act.id in selectedIds,
                                    onClick = {
                                        if (selectionMode) toggleSelection(act.id) else viewingActivity = act
                                    },
                                    onLongClick = {
                                        selectionMode = true
                                        if (act.id !in selectedIds) selectedIds.add(act.id)
                                    }
                                )
                            }
                        }
                    } else {
                        val flatList = when (tabFilter) {
                            ActivityTabFilter.PLANNED -> plannedList
                            ActivityTabFilter.EXECUTED -> executedList
                            ActivityTabFilter.CANCELLED -> cancelledList
                            ActivityTabFilter.ALL -> filtered
                        }
                        items(flatList, key = { it.id }) { act ->
                            ActivityListCard(
                                activity = act,
                                selectionMode = selectionMode,
                                isSelected = act.id in selectedIds,
                                onClick = {
                                    if (selectionMode) toggleSelection(act.id) else viewingActivity = act
                                },
                                onLongClick = {
                                    selectionMode = true
                                    if (act.id !in selectedIds) selectedIds.add(act.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportChoiceDialog) {
        ActivityExportTypeDialog(
            onDismiss = { showExportChoiceDialog = false },
            onExportPlanned = {
                showExportChoiceDialog = false
                startMonthlyExport(isPlanned = true, selectedOnly = false)
            },
            onExportExecuted = {
                showExportChoiceDialog = false
                startMonthlyExport(isPlanned = false, selectedOnly = false)
            },
            onStartSelection = {
                showExportChoiceDialog = false
                if (filtered.isEmpty()) onMessage("لا توجد أنشطة للتحديد.")
                else selectionMode = true
            }
        )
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
            driveMediaFolderId = driveMediaFolderId,
            onMessage = onMessage,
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
        ActivityDetailsDialog(
            activity = act,
            user = user,
            actRecords = actRecords,
            exportingPdf = exportingPdf,
            onDismiss = { viewingActivity = null },
            onEdit = {
                editingActivity = act
                viewingActivity = null
                showEditor = true
            },
            onExportSinglePdf = {
                exportingPdf = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            PdfExportUtils.exportActivityPdf(
                                context,
                                act,
                                ScoutsRepository.groupDisplayName(act.groupId),
                                actRecords
                            )
                        }
                    }
                    exportingPdf = false
                    result.onSuccess { file ->
                        if (driveMediaFolderId.isNotBlank()) {
                            pendingPdfLinkTarget = act
                            pendingPdfDrive = PendingPdfDriveAction(
                                file = file,
                                title = "تقرير نشاط: ${act.title}",
                                shareTitle = "مشاركة تقرير النشاط PDF",
                                targetFolderId = driveMediaFolderId,
                                folderLabel = "صور الأنشطة والتقارير العامة"
                            )
                        } else {
                            ExportUtils.shareFile(context, file, "application/pdf", "مشاركة تقرير النشاط PDF")
                        }
                    }.onFailure {
                        onMessage("تعذّر تصدير تقرير النشاط PDF.")
                    }
                }
            },
            onArchive = {
                onSaveActivityWithAttendance(act.copy(status = "archived"), emptyList(), false)
                viewingActivity = null
            },
            onDelete = {
                viewingActivity = null
                deletingActivity = act
            },
            onMessage = onMessage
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

    pendingExport?.let { req ->
        val selectedActs = remember(req, activities, selectedIds.size) {
            if (req.selectedOnly) activities.filter { it.id in selectedIds } else activities.filter { it.groupId == activeGroupId }
        }
        val dialogTitle = when {
            req.selectedOnly && req.isPlanned -> "تصدير (${selectedActs.size}) نشاط محدد كمخطط شهري"
            req.selectedOnly && !req.isPlanned -> "تصدير (${selectedActs.size}) نشاط محدد كمنفذ شهري"
            req.isPlanned -> "تقرير النشاطات المخططة الشهري PDF"
            else -> "تقرير النشاطات المنفذة الشهري PDF (مع الصور)"
        }
        val dialogSubtitle = if (req.selectedOnly) {
            "سيُدرج التقرير الأنشطة التي حددتها فقط (${selectedActs.size} نشاط) على الورقة الرسمية A4 مع الأعداد دون أسماء."
        } else {
            "سيتم إنشاء ملف PDF بالورقة الرسمية A4 مع الأعداد فقط دون أسماء الأفراد."
        }
        MonthYearReportDialog(
            title = dialogTitle,
            subtitle = dialogSubtitle,
            initialMonth = req.initialMonth,
            initialYear = req.initialYear,
            onDismiss = { pendingExport = null },
            onConfirm = { selectedYear, selectedMonth ->
                pendingExport = null
                exportingPdf = true
                val gName = ScoutsRepository.groupDisplayName(activeGroupId)
                val targetActs = if (req.selectedOnly) {
                    activities.filter { it.id in selectedIds }
                } else {
                    activities.filter { it.groupId == activeGroupId }
                }
                val groupRecs = attendanceRecords.filter { it.groupId == activeGroupId }
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            if (req.isPlanned) {
                                PdfExportUtils.exportPlannedActivitiesMonthlyPdf(
                                    context = context,
                                    groupName = gName,
                                    year = selectedYear,
                                    month = selectedMonth,
                                    allActivities = targetActs,
                                    useProvidedAsIs = req.selectedOnly
                                )
                            } else {
                                PdfExportUtils.exportExecutedActivitiesMonthlyPdf(
                                    context = context,
                                    groupName = gName,
                                    year = selectedYear,
                                    month = selectedMonth,
                                    allActivities = targetActs,
                                    allRecords = groupRecs,
                                    useProvidedAsIs = req.selectedOnly
                                )
                            }
                        }
                    }
                    exportingPdf = false
                    result.onSuccess { file ->
                        if (req.selectedOnly) {
                            selectionMode = false
                            selectedIds.clear()
                        }
                        val shareTitle = if (req.isPlanned) "مشاركة تقرير النشاطات المخططة PDF" else "مشاركة تقرير النشاطات المنفذة PDF"
                        if (driveMediaFolderId.isNotBlank()) {
                            pendingPdfLinkTarget = null
                            pendingPdfDrive = PendingPdfDriveAction(
                                file = file,
                                title = if (req.isPlanned) "تقرير النشاطات المخططة — $selectedMonth/$selectedYear" else "تقرير النشاطات المنفذة — $selectedMonth/$selectedYear",
                                shareTitle = shareTitle,
                                targetFolderId = driveMediaFolderId,
                                folderLabel = "صور الأنشطة والتقارير العامة"
                            )
                        } else {
                            ExportUtils.shareFile(context, file, "application/pdf", shareTitle)
                        }
                    }.onFailure { err ->
                        onMessage("تعذّر إنشاء التقرير: ${err.localizedMessage ?: "خطأ غير متوقع"}")
                    }
                }
            }
        )
    }

    pendingPdfDrive?.let { pdfAction ->
        val linkTarget = pendingPdfLinkTarget
        PdfReadyDriveDialog(
            action = pdfAction,
            driveAuth = driveAuth,
            onDismiss = {
                pendingPdfDrive = null
                pendingPdfLinkTarget = null
            },
            onMessage = onMessage,
            onUploaded = { uploaded ->
                if (linkTarget != null) {
                    onSaveActivityWithAttendance(
                        linkTarget.copy(
                            pdfReportUrl = uploaded.webViewLink,
                            pdfReportTitle = "تقرير النشاط على Google Drive"
                        ),
                        emptyList(),
                        false
                    )
                }
            }
        )
    }
}
