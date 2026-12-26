package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import com.example.data.model.ActivityPhase
import com.example.data.model.AttendanceRecord
import com.example.data.model.CareerEvent
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.MonthlyReport
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutBadge
import com.example.data.model.ScoutEvaluation
import java.io.File
import java.io.FileOutputStream

/**
 * Generates ALL application PDFs using the official Mawuood A4 letterhead template.
 * Reports never expose individual scout names — only counts of participants, absentees, and excused members.
 */
object PdfExportUtils {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun writePdf(context: Context, doc: PdfDocument, fileName: String): File {
        val file = File(exportsDir(context), "$fileName.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /** Generates an official periodic summary PDF report (used by ReportsScreen). */
    fun exportMonthlySummaryPdf(
        context: Context,
        report: MonthlyReport,
        periodTitle: String
    ): File {
        val doc = PdfDocument()
        val writer = OfficialLetterheadPdf.PagedWriter(
            context = context,
            doc = doc,
            reportTitle = "التقرير الإداري والمالي — ${report.groupName}",
            reportSubtitle = "الفترة: $periodTitle"
        )
        writer.section("ملخص الأفراد والكشافين")
        writer.statsRow(
            listOf(
                "إجمالي الأفراد" to report.totalScouts.toString(),
                "النشطون" to report.activeScouts.toString(),
                "المؤرشفون" to report.archivedScouts.toString()
            )
        )
        writer.section("ملخص الحضور والأنشطة")
        writer.statsRow(
            listOf(
                "عدد الجلسات" to report.totalMeetings.toString(),
                "نسبة الحضور" to "${"%.1f".format(report.attendanceRate)}%",
                "عدد الأنشطة" to report.totalActivities.toString()
            )
        )
        writer.section("الملخص المالي لصندوق الفرقة (د.ع)")
        writer.statsRow(
            listOf(
                "الإيرادات" to FormatUtils.formatIqd(report.totalIncomeIqd),
                "المصروفات" to FormatUtils.formatIqd(report.totalExpenseIqd),
                "الرصيد الصافي" to FormatUtils.formatIqd(report.balanceIqd)
            )
        )
        writer.line("عدد المسددين: ${report.paidCount}  |  عدد غير المسددين: ${report.unpaidCount}")
        writer.divider()
        writer.section("بيانات الاعتماد")
        writer.line("أُصدر بواسطة: ${report.generatedByName}")
        writer.line("توقيع القائد المسؤول: ______________________", writer.mutedPaint, 10f)
        writer.finish()
        return writePdf(context, doc, "report_${FormatUtils.sanitizeId(report.groupId)}_${report.year}_${report.month}")
    }

    /** Generates an official single-payment receipt (وصل قبض) PDF on the official letterhead. */
    fun exportReceiptPdf(
        context: Context,
        payment: FundPayment,
        groupName: String
    ): File {
        val doc = PdfDocument()
        val receiptNo = payment.receiptNumber.ifBlank { "RCP-${payment.id.take(8).uppercase()}" }
        val writer = OfficialLetterheadPdf.PagedWriter(
            context = context,
            doc = doc,
            reportTitle = "وصل قبض اشتراك كشفي",
            reportSubtitle = "الفرقة: $groupName  |  رقم الوصل: $receiptNo"
        )
        val periodLabel = if (payment.week > 0) {
            "سنة ${payment.year} — شهر ${payment.month} — الأسبوع ${payment.week}"
        } else {
            "سنة ${payment.year} — شهر ${payment.month} (اشتراك شهري)"
        }
        writer.section("تفاصيل الوصل المالي")
        writer.statsRow(
            listOf(
                "رقم الوصل" to receiptNo,
                "المبلغ المستلم" to FormatUtils.formatIqd(payment.amountIqd),
                "الحالة" to if (payment.voided) "ملغي" else payment.parsedStatus.arabicLabel
            )
        )
        writer.line("الفرقة: $groupName")
        writer.line("معرّف الفرد: ${payment.scoutId}")
        writer.line("الفترة: $periodLabel")
        writer.line("تاريخ الدفع: ${payment.paymentDate}")
        if (payment.voided && payment.voidReason.isNotBlank()) writer.line("سبب الإلغاء: ${payment.voidReason}")
        if (payment.notes.isNotBlank()) writer.line("ملاحظات: ${payment.notes}")
        writer.divider()
        writer.section("بيانات الاستلام والاعتماد")
        writer.line("القائد المستلم: ${payment.recordedByName}")
        writer.line("توقيع القائد والختم: ______________________", writer.mutedPaint, 12f)
        writer.finish()
        return writePdf(context, doc, "receipt_${FormatUtils.sanitizeId(receiptNo)}")
    }

    /** Generates a scout profile & account summary PDF on the official letterhead without listing individual names. */
    fun exportScoutStatementPdf(
        context: Context,
        scout: Scout,
        payments: List<FundPayment>,
        attendanceRecords: List<AttendanceRecord>,
        badges: List<ScoutBadge>,
        evaluations: List<ScoutEvaluation>,
        careerEvents: List<CareerEvent>
    ): File {
        val doc = PdfDocument()
        val activePayments = payments.filter { !it.voided }
        val totalPaid = activePayments.filter { it.status == "paid" || it.status == "partial" }.sumOf { it.amountIqd }
        val present = attendanceRecords.count { it.status == "present" }
        val absent = attendanceRecords.count { it.status == "absent" }
        val excused = attendanceRecords.count { it.status == "excused" }
        val rate = if (attendanceRecords.isNotEmpty()) (present * 100.0) / attendanceRecords.size else 0.0

        val writer = OfficialLetterheadPdf.PagedWriter(
            context = context,
            doc = doc,
            reportTitle = "كشف حساب وملف كشاف (رمز: ${scout.scoutCode})",
            reportSubtitle = "${scout.groupName}  |  الحالة: ${scout.parsedExperience.arabicLabel}  |  المسؤولية: ${scout.parsedResponsibility.arabicLabel}"
        )
        writer.section("الملخص العام")
        writer.statsRow(
            listOf(
                "حاضر" to present.toString(),
                "غائب" to absent.toString(),
                "مجاز/معتذر" to excused.toString(),
                "نسبة الحضور" to "${"%.1f".format(rate)}%"
            )
        )
        writer.line("الرمز الكشفي: ${scout.scoutCode}  |  الفئة: كشاف  |  الحالة الإدارية: ${if (scout.archived) "مؤرشف" else "نشط"}")
        writer.line("المسؤولية في الفرقة: ${scout.parsedResponsibility.arabicLabel}  |  مستوى الخبرة: ${scout.parsedExperience.arabicLabel}")
        writer.line("تاريخ الانضمام: ${scout.joinDate}  |  إجمالي المسدد: ${FormatUtils.formatIqd(totalPaid)} (${activePayments.size} عملية)")
        writer.line("عدد الشارات: ${badges.size}  |  عدد التقييمات الشهرية: ${evaluations.size}")

        writer.section("سجل الاشتراكات والدفعات")
        if (payments.isEmpty()) {
            writer.line("لا توجد دفعات مسجلة.", writer.mutedPaint)
        } else {
            payments.sortedByDescending { it.paymentDate }.forEach { p ->
                val period = if (p.week > 0) "${p.year}/${p.month} (أسبوع ${p.week})" else "${p.year}/${p.month} (شهري)"
                val statusTag = if (p.voided) "ملغي (${p.voidReason})" else p.parsedStatus.arabicLabel
                writer.line("• ${p.paymentDate} | $period | ${FormatUtils.formatIqd(p.amountIqd)} | $statusTag")
            }
        }

        writer.section("الشارات والمهارات")
        if (badges.isEmpty()) {
            writer.line("لا توجد شارات مسجلة بعد.", writer.mutedPaint)
        } else {
            badges.forEach { b ->
                writer.line("• ${b.badgeTitle} (${b.category}) — ${b.earnedDate}")
            }
        }

        writer.section("التقييمات الشهرية")
        if (evaluations.isEmpty()) {
            writer.line("لا توجد تقييمات شهرية مسجلة بعد.", writer.mutedPaint)
        } else {
            evaluations.forEach { e ->
                writer.line("• ${e.year}/${e.month} | التقييم: ${e.parsedRating.arabicLabel} | التزام ${e.commitmentScore}/3، انضباط ${e.disciplineScore}/3، مشاركة ${e.participationScore}/3")
            }
        }

        writer.section("سجل المسيرة الكشفية")
        if (careerEvents.isEmpty()) {
            writer.line("لا توجد أحداث مسجلة بعد.", writer.mutedPaint)
        } else {
            careerEvents.forEach { c ->
                writer.line("• ${c.eventDate} — ${c.title}" + if (c.description.isNotBlank()) ": ${c.description}" else "")
            }
        }
        writer.finish()
        return writePdf(context, doc, "statement_${FormatUtils.sanitizeId(scout.scoutCode)}")
    }

    /** Generates a single Scout Activity PDF on the official letterhead with counts ONLY (no individual names). */
    fun exportActivityPdf(
        context: Context,
        activity: ScoutActivity,
        groupName: String,
        records: List<AttendanceRecord>
    ): File {
        val doc = PdfDocument()
        val writer = OfficialLetterheadPdf.PagedWriter(
            context = context,
            doc = doc,
            reportTitle = "تقرير نشاط: ${activity.title}",
            reportSubtitle = "$groupName  |  ${activity.activityDate}  |  ${activity.activityType}"
        )
        writer.section("بيانات النشاط")
        val plannedInfo = if (activity.parsedPhase == ActivityPhase.PLANNING && activity.effectiveMonth in 1..12) {
            "  |  الشهر المخطط: ${FormatUtils.arabicMonths[activity.effectiveMonth - 1]}"
        } else ""
        writer.line("المرحلة: ${activity.parsedPhase.arabicLabel}$plannedInfo")
        writer.line("المكان: ${activity.location}  |  الوقت: من ${activity.startTime} إلى ${activity.endTime}")
        if (activity.description.isNotBlank()) writer.line("الوصف: ${activity.description}")
        if (activity.notes.isNotBlank()) writer.line("ملاحظات: ${activity.notes}")

        val counts = computeCounts(activity, records)
        writer.section("إحصائية المشاركين والحضور")
        writer.statsRow(
            listOf(
                "المشاركون/الحاضرون" to counts.present.toString(),
                "الغائبون" to counts.absent.toString(),
                "المجازون/المعتذرون" to counts.excused.toString(),
                "نسبة الحضور" to "${"%.1f".format(counts.rate)}%"
            )
        )

        if (counts.good + counts.avg + counts.poor > 0) {
            writer.section("ملخص تقييم الأسلوب والتصرفات (أعداد)")
            writer.statsRow(
                listOf(
                    "جيدة" to counts.good.toString(),
                    "متوسطة" to counts.avg.toString(),
                    "سيئة" to counts.poor.toString()
                )
            )
        }

        val bitmaps = loadActivityBitmaps(context, activity.photoUrls)
        if (bitmaps.isNotEmpty()) {
            writer.section("صور النشاط (${bitmaps.size})")
            writer.photoGrid(bitmaps, "صورة النشاط")
            bitmaps.forEach { it.recycle() }
        }

        writer.finish()
        return writePdf(context, doc, "activity_${FormatUtils.sanitizeId(activity.id.ifBlank { activity.activityDate })}")
    }

    /** Generates a monthly PDF report of PLANNED activities (or an exact user-selected list when useProvidedAsIs = true). */
    fun exportPlannedActivitiesMonthlyPdf(
        context: Context,
        groupName: String,
        year: Int,
        month: Int,
        allActivities: List<ScoutActivity>,
        useProvidedAsIs: Boolean = false
    ): File {
        val monthName = FormatUtils.arabicMonths[(month - 1).coerceIn(0, 11)]
        val planned = if (useProvidedAsIs) {
            allActivities.sortedBy { it.activityDate }
        } else {
            allActivities.filter { act ->
                !act.archived &&
                    act.parsedPhase == ActivityPhase.PLANNING &&
                    act.effectiveMonth == month &&
                    (act.effectiveYear == 0 || act.effectiveYear == year)
            }.sortedBy { it.activityDate }
        }

        val doc = PdfDocument()
        val writer = OfficialLetterheadPdf.PagedWriter(
            context = context,
            doc = doc,
            reportTitle = "تقرير النشاطات المخططة لشهر $monthName",
            reportSubtitle = "الفرقة: $groupName  |  السنة: $year"
        )
        writer.section("ملخص الخطة الشهرية")
        writer.statsRow(
            listOf(
                "إجمالي النشاطات المخططة" to planned.size.toString(),
                "الشهر" to month.toString(),
                "السنة" to year.toString()
            )
        )
        writer.section("جدول وتفاصيل النشاطات المخططة")
        if (planned.isEmpty()) {
            writer.line("لا توجد نشاطات مخططة مسجلة لهذا الشهر.", writer.mutedPaint)
        } else {
            planned.forEachIndexed { idx, act ->
                val details = buildList {
                    add("النوع: ${act.activityType}  |  التاريخ المقترح: ${act.activityDate}  |  الوقت: ${act.startTime} - ${act.endTime}")
                    add("المكان: ${act.location}")
                    if (act.description.isNotBlank()) add("الوصف والأهداف: ${act.description}")
                    if (act.notes.isNotBlank()) add("ملاحظات: ${act.notes}")
                }
                writer.card("${idx + 1}. ${act.title}", details)
            }
        }
        writer.line("اعتماد قائد الفرقة: ______________________", writer.mutedPaint, 8f)
        writer.finish()
        return writePdf(context, doc, "planned_${FormatUtils.sanitizeId(groupName)}_${year}_$month")
    }

    /** Generates a monthly PDF report of EXECUTED activities (or an exact user-selected list when useProvidedAsIs = true) with counts ONLY and embedded photos. */
    fun exportExecutedActivitiesMonthlyPdf(
        context: Context,
        groupName: String,
        year: Int,
        month: Int,
        allActivities: List<ScoutActivity>,
        allRecords: List<AttendanceRecord>,
        useProvidedAsIs: Boolean = false
    ): File {
        val monthName = FormatUtils.arabicMonths[(month - 1).coerceIn(0, 11)]
        val executed = if (useProvidedAsIs) {
            allActivities.sortedBy { it.activityDate }
        } else {
            allActivities.filter { act ->
                !act.archived &&
                    act.parsedPhase != ActivityPhase.PLANNING &&
                    act.parsedPhase != ActivityPhase.CANCELLED &&
                    act.effectiveYear == year &&
                    act.effectiveMonth == month
            }.sortedBy { it.activityDate }
        }

        val doc = PdfDocument()
        val writer = OfficialLetterheadPdf.PagedWriter(
            context = context,
            doc = doc,
            reportTitle = "تقرير النشاطات المنفذة لشهر $monthName",
            reportSubtitle = "الفرقة: $groupName  |  السنة: $year"
        )

        var totalPresent = 0
        var totalAbsent = 0
        var totalExcused = 0
        val activityCounts = executed.map { act ->
            val recs = allRecords.filter {
                it.activityId == act.id || (act.linkedSessionId.isNotBlank() && it.sessionId == act.linkedSessionId)
            }
            val c = computeCounts(act, recs)
            totalPresent += c.present
            totalAbsent += c.absent
            totalExcused += c.excused
            Triple(act, c, recs)
        }
        val grandTotal = totalPresent + totalAbsent + totalExcused
        val grandRate = if (grandTotal > 0) (totalPresent * 100.0) / grandTotal else 0.0

        writer.section("الملخص العام للنشاطات المنفذة")
        writer.statsRow(
            listOf(
                "عدد النشاطات" to executed.size.toString(),
                "المشاركون/الحاضرون" to totalPresent.toString(),
                "الغائبون" to totalAbsent.toString(),
                "المجازون" to totalExcused.toString()
            )
        )
        writer.line("متوسط نسبة الحضور للنشاطات المنفذة: ${"%.1f".format(grandRate)}%")

        if (activityCounts.isEmpty()) {
            writer.section("النشاطات المنفذة")
            writer.line("لا توجد نشاطات منفذة مسجلة خلال هذا الشهر.", writer.mutedPaint)
        } else {
            activityCounts.forEachIndexed { idx, (act, c, _) ->
                writer.section("${idx + 1}. ${act.title} (${act.activityDate})")
                writer.line("النوع: ${act.activityType}  |  المرحلة: ${act.parsedPhase.arabicLabel}  |  المكان: ${act.location}")
                writer.line("الوقت: من ${act.startTime} إلى ${act.endTime}")
                if (act.description.isNotBlank()) writer.line("الوصف: ${act.description}")
                if (act.notes.isNotBlank()) writer.line("ملاحظات: ${act.notes}")
                writer.statsRow(
                    listOf(
                        "الحاضرون" to c.present.toString(),
                        "الغائبون" to c.absent.toString(),
                        "المجازون" to c.excused.toString(),
                        "نسبة الحضور" to "${"%.1f".format(c.rate)}%"
                    )
                )
                if (c.good + c.avg + c.poor > 0) {
                    writer.line("تقييم الأسلوب والتصرفات — جيدة: ${c.good}  |  متوسطة: ${c.avg}  |  سيئة: ${c.poor}", writer.mutedPaint)
                }
                val bitmaps = loadActivityBitmaps(context, act.photoUrls)
                if (bitmaps.isNotEmpty()) {
                    writer.photoGrid(bitmaps, "صورة النشاط")
                    bitmaps.forEach { it.recycle() }
                } else if (act.photoUrls.isNotEmpty()) {
                    writer.line("ملاحظة: تعذّر تحميل ${act.photoUrls.size} صورة من هذا الجهاز.", writer.mutedPaint)
                } else {
                    writer.line("لا توجد صور مرفقة لهذا النشاط.", writer.mutedPaint)
                }
            }
        }
        writer.finish()
        return writePdf(context, doc, "executed_${FormatUtils.sanitizeId(groupName)}_${year}_$month")
    }

    /** Generates an official multi-page financial PDF report for a group fund WITHOUT individual scout names. */
    fun exportFundPdf(
        context: Context,
        groupName: String,
        periodTitle: String,
        payments: List<FundPayment>,
        expenses: List<FundExpense>
    ): File {
        val doc = PdfDocument()
        val validPayments = payments.filter { !it.voided }
        val validExpenses = expenses.filter { !it.voided }
        val income = validPayments.filter { it.status == "paid" || it.status == "partial" }.sumOf { it.amountIqd }
        val spent = validExpenses.sumOf { it.amountIqd }
        val balance = income - spent
        val paidCount = validPayments.count { it.status == "paid" }
        val partialCount = validPayments.count { it.status == "partial" }
        val exemptCount = validPayments.count { it.status == "exempt" }
        val unpaidCount = validPayments.count { it.status == "unpaid" }

        val writer = OfficialLetterheadPdf.PagedWriter(
            context = context,
            doc = doc,
            reportTitle = "التقرير المالي لصندوق $groupName",
            reportSubtitle = "الفترة: $periodTitle"
        )
        writer.section("الملخص المالي")
        writer.statsRow(
            listOf(
                "الإيرادات الفعالة" to FormatUtils.formatIqd(income),
                "المصروفات الفعالة" to FormatUtils.formatIqd(spent),
                "الرصيد الصافي" to FormatUtils.formatIqd(balance)
            )
        )
        writer.statsRow(
            listOf(
                "مسدد" to paidCount.toString(),
                "جزئي" to partialCount.toString(),
                "معفى" to exemptCount.toString(),
                "غير مسدد" to unpaidCount.toString()
            )
        )

        writer.section("تفاصيل الوصولات والإيرادات (${payments.size} عملية)")
        if (payments.isEmpty()) {
            writer.line("لا توجد دفعات مسجلة في هذه الفترة.", writer.mutedPaint)
        } else {
            payments.sortedByDescending { it.paymentDate }.forEachIndexed { idx, p ->
                val receiptNo = p.receiptNumber.ifBlank { "RCP-${p.id.take(6).uppercase()}" }
                val period = if (p.week > 0) "${p.year}/${p.month} أ${p.week}" else "${p.year}/${p.month} شهري"
                val voidTag = if (p.voided) " [ملغي]" else ""
                writer.line("${idx + 1}. وصل #$receiptNo | ${p.paymentDate} | $period | ${FormatUtils.formatIqd(p.amountIqd)} | ${p.parsedStatus.arabicLabel}$voidTag")
            }
        }

        writer.section("تفاصيل المصروفات (${expenses.size} عملية)")
        if (expenses.isEmpty()) {
            writer.line("لا توجد مصروفات مسجلة في هذه الفترة.", writer.mutedPaint)
        } else {
            expenses.sortedByDescending { it.expenseDate }.forEachIndexed { idx, e ->
                val voidTag = if (e.voided) " [ملغي]" else ""
                writer.line("${idx + 1}. ${e.expenseDate} | ${e.reason} | ${FormatUtils.formatIqd(e.amountIqd)}$voidTag")
            }
        }
        writer.divider()
        writer.line("اعتماد مسؤول الصندوق / قائد الفرقة: ______________________", writer.mutedPaint, 10f)
        writer.finish()
        return writePdf(context, doc, "fund_${FormatUtils.sanitizeId(groupName)}_${FormatUtils.todayIso()}")
    }

    private data class AttendanceCounts(
        val present: Int,
        val absent: Int,
        val excused: Int,
        val good: Int,
        val avg: Int,
        val poor: Int
    ) {
        val total: Int get() = present + absent + excused
        val rate: Double get() = if (total > 0) (present * 100.0) / total else 0.0
    }

    private fun computeCounts(activity: ScoutActivity, records: List<AttendanceRecord>): AttendanceCounts {
        val present = if (records.isNotEmpty()) records.count { it.status == "present" } else activity.presentCount.toInt()
        val absent = if (records.isNotEmpty()) records.count { it.status == "absent" } else activity.absentCount.toInt()
        val excused = if (records.isNotEmpty()) records.count { it.status == "excused" } else activity.excusedCount.toInt()
        val good = records.count { it.rating == "good" }
        val avg = records.count { it.rating == "average" }
        val poor = records.count { it.rating == "poor" }
        return AttendanceCounts(present, absent, excused, good, avg, poor)
    }

    private fun loadActivityBitmaps(context: Context, photoUrls: List<String>): List<Bitmap> {
        val out = mutableListOf<Bitmap>()
        photoUrls.take(10).forEach { url ->
            ActivityPhotoStore.loadBitmap(context, url, 640)?.let { out.add(it) }
        }
        return out
    }
}
