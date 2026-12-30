package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.data.util.ActivityPhotoStore
import com.example.data.util.FormatUtils
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent
import androidx.compose.material.icons.rounded.CloudUpload
import com.example.data.repository.GoogleDriveRepository
import com.example.ui.components.rememberDriveAuthController
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ActivitySummaryStrip(
    activityCount: Int,
    attendanceRate: Double,
    presentCount: Long,
    absentCount: Long,
    excusedCount: Long
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 10.dp, horizontal = 8.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = activityCount.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "نشاط",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            VerticalDivider(modifier = Modifier.fillMaxHeight(0.7f))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "${"%.0f".format(attendanceRate)}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (attendanceRate >= 75.0) StatusPresent else ScoutGold
                )
                Text(
                    text = "نسبة الحضور",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            VerticalDivider(modifier = Modifier.fillMaxHeight(0.7f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1.6f).padding(horizontal = 6.dp)
            ) {
                MiniStatCount(value = presentCount, label = "حاضر", color = StatusPresent, modifier = Modifier.weight(1f))
                MiniStatCount(value = absentCount, label = "غائب", color = StatusAbsent, modifier = Modifier.weight(1f))
                MiniStatCount(value = excusedCount, label = "مجاز", color = StatusExcused, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MiniStatCount(
    value: Long,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
internal fun ActivitySectionHeader(title: String, count: Int, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp, start = 2.dp, end = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "($count)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ActivityListCard(
    activity: ScoutActivity,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val phaseColor = when (activity.parsedPhase) {
        ActivityPhase.PLANNING -> ScoutGold
        ActivityPhase.ACTIVE -> ScoutGreenPrimary
        ActivityPhase.COMPLETED -> StatusPresent
        ActivityPhase.CANCELLED -> StatusAbsent
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("activity_card_${activity.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Subtle phase indicator bar on start edge
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(phaseColor)
            )
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .testTag("activity_checkbox_${activity.id}")
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activity.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(text = activity.parsedPhase.arabicLabel, color = phaseColor)
                }

                Text(
                    text = activity.activityType,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = activity.location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "${activity.activityDate} • ${activity.startTime}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (activity.parsedPhase == ActivityPhase.PLANNING && activity.effectiveMonth in 1..12) {
                        val mName = FormatUtils.arabicMonths[activity.effectiveMonth - 1]
                        StatusPill("شهر ${activity.effectiveMonth} — $mName", ScoutGold)
                    }
                    if (activity.participantIds.isNotEmpty() || activity.parsedPhase != ActivityPhase.PLANNING) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.People, contentDescription = null, tint = StatusPending, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                "${activity.participantIds.size} مشارك",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusPending,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (activity.totalAttendanceMarked > 0) {
                        StatusPill(
                            "حضور ${"%.0f".format(activity.attendanceRate)}%",
                            if (activity.attendanceRate >= 75.0) StatusPresent else StatusExcused
                        )
                    }
                    if (activity.photoUrls.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = ScoutGreenPrimary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                "${activity.photoUrls.size} صور",
                                style = MaterialTheme.typography.labelSmall,
                                color = ScoutGreenPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ActivityExportTypeDialog(
    onDismiss: () -> Unit,
    onExportPlanned: () -> Unit,
    onExportExecuted: () -> Unit,
    onStartSelection: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصدير تقارير النشاطات PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "اختر نوع التقرير الشهري على الورقة الرسمية A4 (الأعداد فقط بدون أسماء الأفراد)، أو حدّد أنشطة معيّنة يدوياً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onExportPlanned,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("كل النشاطات المخططة لشهر")
                }
                Button(
                    onClick = onExportExecuted,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("كل النشاطات المنفذة لشهر (مع الصور)")
                }
                TextButton(
                    onClick = onStartSelection,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("أو: تحديد أنشطة معيّنة يدوياً للتصدير")
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
internal fun ActivityDetailsDialog(
    activity: ScoutActivity,
    user: UserAccount,
    actRecords: List<AttendanceRecord>,
    exportingPdf: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onExportSinglePdf: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(activity.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(activity.activityType, ScoutGreenPrimary)
                    StatusPill(activity.parsedPhase.arabicLabel, ScoutGold)
                    if (activity.parsedPhase == ActivityPhase.PLANNING && activity.effectiveMonth in 1..12) {
                        StatusPill("شهر ${activity.effectiveMonth}", ScoutGold)
                    }
                }
                Text("المكان: ${activity.location}", style = MaterialTheme.typography.bodyMedium)
                Text("التاريخ: ${activity.activityDate}  |  الوقت: ${activity.startTime} - ${activity.endTime}", style = MaterialTheme.typography.bodyMedium)
                if (activity.totalAttendanceMarked > 0) {
                    Text(
                        "نسبة الحضور: ${"%.1f".format(activity.attendanceRate)}% (حاضر ${activity.presentCount} | غائب ${activity.absentCount} | مجاز ${activity.excusedCount})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (activity.description.isNotBlank()) Text("الوصف: ${activity.description}", style = MaterialTheme.typography.bodySmall)
                if (activity.notes.isNotBlank()) Text("ملاحظات: ${activity.notes}", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("الحضور والتقييم (${actRecords.size.takeIf { it > 0 } ?: activity.participantNames.size}):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                } else if (activity.participantNames.isNotEmpty()) {
                    Text(activity.participantNames.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("لم يُسجّل مشاركون بعد.", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    enabled = !exportingPdf,
                    onClick = onExportSinglePdf,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تصدير تقرير النشاط PDF")
                }
                if (activity.pdfReportUrl.isNotBlank() && SafeUrlUtils.isAllowedPdfUrl(activity.pdfReportUrl)) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activity.pdfReportUrl)))
                            }.onFailure { onMessage("تعذّر فتح رابط التقرير.") }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(activity.pdfReportTitle.ifBlank { "فتح تقرير PDF المرفق" })
                    }
                }
                if (user.parsedRole.canManageScouts) {
                    if (!activity.archived) {
                        OutlinedButton(
                            onClick = onArchive,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("أرشفة النشاط")
                        }
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAbsent),
                        border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حذف النشاط")
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onEdit) { Text("تعديل") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthYearReportDialog(
    title: String,
    subtitle: String = "سيتم إنشاء ملف PDF بالورقة الرسمية A4 مع الأعداد فقط دون أسماء الأفراد.",
    initialMonth: Int = FormatUtils.currentMonth(),
    initialYear: Int = FormatUtils.currentYear(),
    onDismiss: () -> Unit,
    onConfirm: (year: Int, month: Int) -> Unit
) {
    var selectedMonth by remember(initialMonth) { mutableIntStateOf(initialMonth.coerceIn(1, 12)) }
    var yearText by remember(initialYear) { mutableStateOf(initialYear.toString()) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = "$selectedMonth — ${FormatUtils.arabicMonths[(selectedMonth - 1).coerceIn(0, 11)]}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("الشهر (1 إلى 12)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth().testTag("report_month_dropdown")
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        (1..12).forEach { m ->
                            DropdownMenuItem(
                                text = { Text("$m — ${FormatUtils.arabicMonths[m - 1]}") },
                                onClick = { selectedMonth = m; expanded = false }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                    label = { Text("السنة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val y = yearText.toIntOrNull()?.takeIf { it in 2020..2100 } ?: FormatUtils.currentYear()
                    onConfirm(y, selectedMonth)
                },
                modifier = Modifier.testTag("confirm_export_monthly_pdf_button")
            ) {
                Text("إنشاء ومشاركة PDF")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ActivityEditorDialog(
    initial: ScoutActivity?,
    existingRecords: List<AttendanceRecord>,
    groupId: String,
    groupScouts: List<Scout>,
    driveMediaFolderId: String = "",
    onMessage: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (ScoutActivity, List<ActivityAttendanceEntry>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val driveAuth = rememberDriveAuthController(onMessage)
    var uploadingPhotosToDrive by remember { mutableStateOf(false) }
    var activityType by remember { mutableStateOf(initial?.activityType ?: SCOUT_ACTIVITY_TYPES.first()) }
    var phase by remember { mutableStateOf(initial?.parsedPhase ?: ActivityPhase.ACTIVE) }
    var plannedMonth by remember {
        val m = initial?.plannedMonth?.toInt()?.takeIf { it in 1..12 }
            ?: initial?.effectiveMonth?.takeIf { it in 1..12 }
            ?: FormatUtils.currentMonth()
        mutableIntStateOf(m)
    }
    var monthExpanded by remember { mutableStateOf(false) }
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
    var savingPhotos by remember { mutableStateOf(false) }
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

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        savingPhotos = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                ActivityPhotoStore.persistPickedPhotos(context, uris)
            }
            saved.forEach { path ->
                if (photos.size < 10) photos.add(path)
            }
            savingPhotos = false
        }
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
                AnimatedVisibility(visible = phase == ActivityPhase.PLANNING) {
                    ExposedDropdownMenuBox(
                        expanded = monthExpanded,
                        onExpandedChange = { monthExpanded = !monthExpanded }
                    ) {
                        OutlinedTextField(
                            value = "$plannedMonth — ${FormatUtils.arabicMonths[(plannedMonth - 1).coerceIn(0, 11)]}",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("شهر النشاط المخطط (1 إلى 12)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("planned_month_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = monthExpanded,
                            onDismissRequest = { monthExpanded = false }
                        ) {
                            (1..12).forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("$m — ${FormatUtils.arabicMonths[m - 1]}") },
                                    onClick = {
                                        plannedMonth = m
                                        monthExpanded = false
                                    }
                                )
                            }
                        }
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        enabled = !savingPhotos && photos.size < 10,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        if (savingPhotos) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("جاري حفظ الصور...")
                        } else {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إرفاق صور النشاط (${photos.size}/10)")
                        }
                    }
                    if (photos.isNotEmpty()) {
                        IconButton(onClick = { photos.clear() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "مسح الصور المرفقة", tint = StatusAbsent)
                        }
                    }
                }
                val localPhotosCount = photos.count { it.startsWith("file://", ignoreCase = true) || it.startsWith("/") }
                if (driveMediaFolderId.isNotBlank() && localPhotosCount > 0) {
                    OutlinedButton(
                        enabled = !uploadingPhotosToDrive && !savingPhotos,
                        onClick = {
                            driveAuth.requestToken { token ->
                                uploadingPhotosToDrive = true
                                scope.launch {
                                    var uploadedCount = 0
                                    val updatedList = photos.toMutableList()
                                    for (idx in updatedList.indices) {
                                        val raw = updatedList[idx]
                                        val filePath = when {
                                            raw.startsWith("file://", ignoreCase = true) -> Uri.parse(raw).path
                                            raw.startsWith("/") -> raw
                                            else -> null
                                        } ?: continue
                                        val f = File(filePath)
                                        if (!f.exists()) continue
                                        val res = GoogleDriveRepository.uploadFile(
                                            accessToken = token,
                                            file = f,
                                            mimeType = "image/jpeg",
                                            targetFolderId = driveMediaFolderId,
                                            displayName = "act_${groupId}_${System.currentTimeMillis()}_${idx + 1}.jpg"
                                        )
                                        res.onSuccess { uploaded ->
                                            updatedList[idx] = uploaded.directViewUrl
                                            uploadedCount++
                                        }
                                    }
                                    photos.clear()
                                    photos.addAll(updatedList)
                                    uploadingPhotosToDrive = false
                                    if (uploadedCount > 0) {
                                        onMessage("تم رفع $uploadedCount صورة إلى Google Drive ومشاركتها مع قادة الفرقة.")
                                    } else {
                                        onMessage("تعذّر رفع الصور إلى Google Drive.")
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("upload_activity_photos_drive_button")
                    ) {
                        if (uploadingPhotosToDrive) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("جاري رفع الصور إلى Drive...")
                        } else {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("رفع الصور ($localPhotosCount) إلى Google Drive")
                        }
                    }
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
                            plannedMonth = if (phase == ActivityPhase.PLANNING) plannedMonth.toLong() else 0L,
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
