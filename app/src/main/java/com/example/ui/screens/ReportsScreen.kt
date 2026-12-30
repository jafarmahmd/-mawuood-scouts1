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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.MonthlyReport
import com.example.data.model.PaymentStatus
import com.example.data.model.ReportPeriodType
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.UserAccount
import com.example.data.repository.ScoutsRepository
import com.example.data.util.ExportUtils
import com.example.data.util.FormatUtils
import com.example.data.util.PdfExportUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusPresent

import com.example.data.model.ScoutGroup
import com.example.ui.components.PdfReadyDriveDialog
import com.example.ui.components.PendingPdfDriveAction
import com.example.ui.components.rememberDriveAuthController

@Composable
fun ReportsScreen(
    user: UserAccount,
    activeGroupId: String,
    activeGroup: ScoutGroup? = null,
    scouts: List<Scout>,
    sessions: List<AttendanceSession>,
    attendanceRecords: List<AttendanceRecord>,
    activities: List<ScoutActivity>,
    payments: List<FundPayment>,
    expenses: List<FundExpense>,
    savedReports: List<MonthlyReport>,
    onSaveReport: (MonthlyReport) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val driveAuth = rememberDriveAuthController(onMessage)
    val driveMediaFolderId = activeGroup?.driveMediaFolderId.orEmpty()
    val driveFundFolderId = activeGroup?.driveFundFolderId.orEmpty()
    var pendingPdfDrive by remember { mutableStateOf<PendingPdfDriveAction?>(null) }
    var periodType by remember { mutableStateOf(ReportPeriodType.MONTHLY) }
    var monthReportMode by remember { mutableStateOf<Boolean?>(null) } // true=planned, false=executed
    var exportingPdf by remember { mutableStateOf(false) }
    val year = FormatUtils.currentYear()
    val month = FormatUtils.currentMonth()
    val half = if (month <= 6) 1 else 2

    val groupName = ScoutsRepository.groupDisplayName(activeGroupId)
    val gScouts = scouts.filter { it.groupId == activeGroupId }
    val gSessions = sessions.filter { it.groupId == activeGroupId }
    val gActivities = activities.filter { it.groupId == activeGroupId }
    val gPayments = payments.filter { it.groupId == activeGroupId && !it.voided }
    val gExpenses = expenses.filter { it.groupId == activeGroupId && !it.voided }

    val activeScouts = gScouts.count { !it.archived }
    val archivedScouts = gScouts.count { it.archived }
    val totalP = gSessions.sumOf { it.presentCount }
    val totalMarked = gSessions.sumOf { it.presentCount + it.absentCount + it.excusedCount }
    val attRate = if (totalMarked > 0) (totalP * 100.0 / totalMarked) else 0.0
    val totalIncome = gPayments.filter { it.parsedStatus == PaymentStatus.PAID || it.parsedStatus == PaymentStatus.PARTIAL }.sumOf { it.amountIqd }
    val totalExpense = gExpenses.sumOf { it.amountIqd }
    val balance = totalIncome - totalExpense
    val paidCount = gPayments.filter { it.parsedStatus == PaymentStatus.PAID }.map { it.scoutId }.distinct().size
    val unpaidCount = (activeScouts - paidCount).coerceAtLeast(0)

    val liveReport = MonthlyReport(
        groupId = activeGroupId,
        groupName = groupName,
        periodType = periodType.raw,
        year = year.toLong(),
        month = if (periodType == ReportPeriodType.MONTHLY) month.toLong() else 0L,
        half = if (periodType == ReportPeriodType.SEMI_ANNUAL) half.toLong() else 0L,
        totalScouts = gScouts.size.toLong(),
        activeScouts = activeScouts.toLong(),
        archivedScouts = archivedScouts.toLong(),
        totalMeetings = gSessions.size.toLong(),
        attendanceRate = attRate,
        totalActivities = gActivities.size.toLong(),
        totalIncomeIqd = totalIncome,
        totalExpenseIqd = totalExpense,
        balanceIqd = balance,
        paidCount = paidCount.toLong(),
        unpaidCount = unpaidCount.toLong(),
        generatedBy = user.uid,
        generatedByName = user.displayName.ifBlank { user.email }
    )

    val periodLabel = when (periodType) {
        ReportPeriodType.MONTHLY -> "${FormatUtils.arabicMonths[month - 1]} $year"
        ReportPeriodType.SEMI_ANNUAL -> "النصف ${if (half == 1) "الأول" else "الثاني"} - $year"
        ReportPeriodType.ANNUAL -> "التقرير السنوي $year"
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SectionHeader(title = "تقارير: $groupName")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportPeriodType.entries.forEach { pt ->
                    FilterChip(
                        selected = periodType == pt,
                        onClick = { periodType = pt },
                        label = { Text(pt.arabicLabel) }
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                    Text("معاينة التقرير ($periodLabel)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("• الأفراد: إجمالي ${gScouts.size} | نشط $activeScouts | مؤرشف $archivedScouts", style = MaterialTheme.typography.bodyMedium)
                    Text("• الحضور: ${gSessions.size} اجتماع | نسبة الالتزام ${"%.1f".format(attRate)}%", style = MaterialTheme.typography.bodyMedium)
                    Text("• الأنشطة: ${gActivities.size} نشاط كشفي مسجل", style = MaterialTheme.typography.bodyMedium)
                    if (user.parsedRole.canManageFund) {
                        Text("• الإيرادات: ${FormatUtils.formatIqd(totalIncome)}", style = MaterialTheme.typography.bodyMedium, color = StatusPresent)
                        Text("• المصروفات: ${FormatUtils.formatIqd(totalExpense)}", style = MaterialTheme.typography.bodyMedium, color = StatusAbsent)
                        Text("• الرصيد النهائي: ${FormatUtils.formatIqd(balance)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ScoutGreenPrimary)
                        Text("• المسددون: $paidCount | غير المسددين: $unpaidCount", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        try {
                            val file = ExportUtils.exportReportPdf(context, liveReport, periodLabel)
                            if (driveFundFolderId.isNotBlank()) {
                                pendingPdfDrive = PendingPdfDriveAction(
                                    file = file,
                                    title = "التقرير الشامل والمالي — $periodLabel",
                                    shareTitle = "مشاركة تقرير PDF",
                                    targetFolderId = driveFundFolderId,
                                    folderLabel = "التقارير المالية للصندوق"
                                )
                            } else {
                                ExportUtils.shareFile(context, file, "application/pdf", "مشاركة تقرير PDF")
                            }
                        } catch (e: Exception) {
                            onMessage("تعذّر تصدير ملف PDF: ${e.localizedMessage}")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تصدير PDF")
                }
                OutlinedButton(
                    onClick = {
                        try {
                            val rows = gScouts.map { s ->
                                listOf(
                                    s.scoutCode,
                                    s.fullName,
                                    s.parsedLevel.arabicLabel,
                                    s.parsedResponsibility.arabicLabel,
                                    s.parsedExperience.arabicLabel,
                                    FormatUtils.calculateAge(s.birthDate).toString(),
                                    s.phone,
                                    s.guardianPhone,
                                    if (s.archived) "مؤرشف" else "نشط"
                                )
                            }
                            val file = ExportUtils.exportCsvForExcel(
                                context,
                                "scouts_${activeGroupId}_$year",
                                listOf("الرمز", "الاسم الكامل", "المستوى", "المسؤولية", "حالة الفرد", "العمر", "الهاتف", "هاتف ولي الأمر", "الحالة"),
                                rows
                            )
                            ExportUtils.shareFile(context, file, "text/csv", "تصدير كشف الكشافين Excel")
                        } catch (e: Exception) {
                            onMessage("تعذّر تصدير Excel: ${e.localizedMessage}")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_excel_scouts_button")
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel الكشافين")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    enabled = !exportingPdf,
                    onClick = { monthReportMode = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reports_planned_monthly_pdf_button")
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("المخطط الشهري PDF", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    enabled = !exportingPdf,
                    onClick = { monthReportMode = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reports_executed_monthly_pdf_button")
                ) {
                    if (exportingPdf) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("المنفذ مع الصور PDF", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text("تصدير باقي الجداول بصيغة Excel (CSV عربي):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    val rows = gSessions.map { s ->
                                        listOf(s.title, s.sessionDate, s.sessionTime, s.location, s.presentCount.toString(), s.absentCount.toString(), s.excusedCount.toString(), s.recordedByName)
                                    }
                                    val file = ExportUtils.exportCsvForExcel(
                                        context,
                                        "attendance_${activeGroupId}_$year",
                                        listOf("العنوان", "التاريخ", "الوقت", "المكان", "حاضر", "غائب", "معتذر", "المسجّل"),
                                        rows
                                    )
                                    ExportUtils.shareFile(context, file, "text/csv", "تصدير الحضور Excel")
                                } catch (e: Exception) {
                                    onMessage("تعذّر تصدير الحضور: ${e.localizedMessage}")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_excel_attendance_button")
                        ) {
                            Text("الحضور")
                        }
                        OutlinedButton(
                            onClick = {
                                try {
                                    val rows = gActivities.map { a ->
                                        listOf(a.title, a.activityType, a.activityDate, a.location, a.startTime, a.endTime, a.participantIds.size.toString(), if (a.archived) "مؤرشف" else "نشط")
                                    }
                                    val file = ExportUtils.exportCsvForExcel(
                                        context,
                                        "activities_${activeGroupId}_$year",
                                        listOf("النشاط", "النوع", "التاريخ", "المكان", "البداية", "النهاية", "عدد المشاركين", "الحالة"),
                                        rows
                                    )
                                    ExportUtils.shareFile(context, file, "text/csv", "تصدير الأنشطة Excel")
                                } catch (e: Exception) {
                                    onMessage("تعذّر تصدير الأنشطة: ${e.localizedMessage}")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_excel_activities_button")
                        ) {
                            Text("الأنشطة")
                        }
                    }
                    if (user.parsedRole.canManageFund) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    try {
                                        val rows = gPayments.map { p ->
                                            listOf(p.scoutName, "${p.year}/${p.month}", if (p.week == 0L) "شهري" else "أسبوع ${p.week}", p.amountIqd.toString(), p.parsedStatus.arabicLabel, p.paymentDate, p.recordedByName)
                                        }
                                        val file = ExportUtils.exportCsvForExcel(
                                            context,
                                            "payments_${activeGroupId}_$year",
                                            listOf("الكشاف", "الشهر", "الفترة", "المبلغ (د.ع)", "الحالة", "التاريخ", "المسجّل"),
                                            rows
                                        )
                                        ExportUtils.shareFile(context, file, "text/csv", "تصدير الاشتراكات Excel")
                                    } catch (e: Exception) {
                                        onMessage("تعذّر تصدير الاشتراكات: ${e.localizedMessage}")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_excel_payments_button")
                            ) {
                                Text("الاشتراكات")
                            }
                            OutlinedButton(
                                onClick = {
                                    try {
                                        val rows = gExpenses.map { e ->
                                            listOf(e.reason, e.amountIqd.toString(), e.expenseDate, e.responsibleName, e.notes, e.recordedByName)
                                        }
                                        val file = ExportUtils.exportCsvForExcel(
                                            context,
                                            "expenses_${activeGroupId}_$year",
                                            listOf("السبب", "المبلغ (د.ع)", "التاريخ", "المسؤول", "ملاحظات", "المسجّل"),
                                            rows
                                        )
                                        ExportUtils.shareFile(context, file, "text/csv", "تصدير المصروفات Excel")
                                    } catch (e: Exception) {
                                        onMessage("تعذّر تصدير المصروفات: ${e.localizedMessage}")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_excel_expenses_button")
                            ) {
                                Text("المصروفات")
                            }
                        }
                    }
                }
            }
            if (user.parsedRole.canManageFund) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onSaveReport(liveReport) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_report_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("اعتماد وحفظ التقرير في السحابة وإشعار القادة")
                }
            }
        }

        item { SectionHeader(title = "التقارير المحفوظة") }

        if (savedReports.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.Assessment,
                    title = "لا توجد تقارير محفوظة بعد",
                    subtitle = "اضغط «اعتماد وحفظ التقرير» لتوثيقه وإرساله إلى المشرف العام وقائد الفئة."
                )
            }
        } else {
            items(savedReports, key = { it.id }) { rep ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(rep.groupName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusPill(ReportPeriodType.fromRaw(rep.periodType).arabicLabel, ScoutGold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("السنة: ${rep.year}  |  الرصيد: ${FormatUtils.formatIqd(rep.balanceIqd)}  |  الحضور: ${"%.1f".format(rep.attendanceRate)}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    monthReportMode?.let { isPlanned ->
        MonthYearReportDialog(
            title = if (isPlanned) "تقرير النشاطات المخططة الشهري PDF" else "تقرير النشاطات المنفذة الشهري PDF (مع الصور)",
            onDismiss = { monthReportMode = null },
            onConfirm = { selectedYear, selectedMonth ->
                monthReportMode = null
                exportingPdf = true
                val gRecs = attendanceRecords.filter { it.groupId == activeGroupId }
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            if (isPlanned) {
                                PdfExportUtils.exportPlannedActivitiesMonthlyPdf(
                                    context = context,
                                    groupName = groupName,
                                    year = selectedYear,
                                    month = selectedMonth,
                                    allActivities = gActivities
                                )
                            } else {
                                PdfExportUtils.exportExecutedActivitiesMonthlyPdf(
                                    context = context,
                                    groupName = groupName,
                                    year = selectedYear,
                                    month = selectedMonth,
                                    allActivities = gActivities,
                                    allRecords = gRecs
                                )
                            }
                        }
                    }
                    exportingPdf = false
                    result.onSuccess { file ->
                        val shareTitle = if (isPlanned) "مشاركة تقرير النشاطات المخططة PDF" else "مشاركة تقرير النشاطات المنفذة PDF"
                        if (driveMediaFolderId.isNotBlank()) {
                            pendingPdfDrive = PendingPdfDriveAction(
                                file = file,
                                title = if (isPlanned) "تقرير النشاطات المخططة — $selectedMonth/$selectedYear" else "تقرير النشاطات المنفذة — $selectedMonth/$selectedYear",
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
        PdfReadyDriveDialog(
            action = pdfAction,
            driveAuth = driveAuth,
            onDismiss = { pendingPdfDrive = null },
            onMessage = onMessage
        )
    }
}
