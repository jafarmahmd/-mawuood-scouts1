package com.example.data.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.AttendanceRecord
import com.example.data.model.CareerEvent
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.ORG_NAME_AR
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutBadge
import com.example.data.model.ScoutEvaluation
import java.io.File
import java.io.FileOutputStream

/**
 * Multi-page Arabic RTL PDF generator for receipts, scout account statements,
 * activity reports, and fund reports.
 */
object PdfExportUtils {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 30f
    private const val CONTENT_WIDTH = 535
    private const val MAX_Y = 785f

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private val headerPaint = Paint().apply {
        color = Color.rgb(14, 90, 54)
        style = Paint.Style.FILL
    }
    private val goldLinePaint = Paint().apply {
        color = Color.rgb(184, 137, 38)
        strokeWidth = 2.5f
    }
    private val dividerPaint = Paint().apply {
        color = Color.rgb(218, 228, 222)
        strokeWidth = 1f
    }
    private val whiteTitlePaint = TextPaint().apply {
        color = Color.WHITE
        textSize = 19f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }
    private val whiteSubPaint = TextPaint().apply {
        color = Color.rgb(225, 244, 232)
        textSize = 12f
        isAntiAlias = true
    }
    private val sectionPaint = TextPaint().apply {
        color = Color.rgb(14, 90, 54)
        textSize = 14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }
    private val bodyPaint = TextPaint().apply {
        color = Color.rgb(20, 36, 26)
        textSize = 11.5f
        isAntiAlias = true
    }
    private val mutedPaint = TextPaint().apply {
        color = Color.rgb(92, 108, 98)
        textSize = 9.5f
        isAntiAlias = true
    }

    private class PagedWriter(
        private val doc: PdfDocument,
        private val title: String,
        private val subtitle: String
    ) {
        private var pageNumber = 0
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        var y = 0f

        init {
            startNewPage()
        }

        private fun startNewPage() {
            page?.let {
                drawFooter(it.canvas, pageNumber)
                doc.finishPage(it)
            }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = doc.startPage(info)
            canvas = page!!.canvas
            if (pageNumber == 1) {
                canvas!!.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 102f, headerPaint)
                canvas!!.drawLine(0f, 102f, PAGE_WIDTH.toFloat(), 102f, goldLinePaint)
                drawRtl(canvas!!, ORG_NAME_AR, whiteTitlePaint, CONTENT_WIDTH, MARGIN_X, 20f)
                drawRtl(canvas!!, title, whiteSubPaint, CONTENT_WIDTH, MARGIN_X, 52f)
                drawRtl(canvas!!, subtitle, whiteSubPaint, CONTENT_WIDTH, MARGIN_X, 74f)
                y = 122f
            } else {
                canvas!!.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, headerPaint)
                drawRtl(canvas!!, "$ORG_NAME_AR — $title", whiteSubPaint, CONTENT_WIDTH, MARGIN_X, 14f)
                y = 64f
            }
        }

        private fun ensureSpace(heightNeeded: Float) {
            if (y + heightNeeded > MAX_Y) startNewPage()
        }

        fun section(text: String) {
            val h = measureHeight(text, sectionPaint) + 14f
            ensureSpace(h + 24f)
            y += 8f
            drawRtl(canvas!!, text, sectionPaint, CONTENT_WIDTH, MARGIN_X, y)
            y += h - 4f
            canvas!!.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, goldLinePaint)
            y += 10f
        }

        fun line(text: String, paint: TextPaint = bodyPaint, extraGap: Float = 5f) {
            val h = measureHeight(text, paint) + extraGap
            ensureSpace(h)
            drawRtl(canvas!!, text, paint, CONTENT_WIDTH, MARGIN_X, y)
            y += h
        }

        fun divider() {
            ensureSpace(10f)
            canvas!!.drawLine(MARGIN_X, y + 2f, PAGE_WIDTH - MARGIN_X, y + 2f, dividerPaint)
            y += 8f
        }

        fun finish() {
            page?.let {
                drawFooter(it.canvas, pageNumber)
                doc.finishPage(it)
                page = null
            }
        }

        private fun drawFooter(c: Canvas, num: Int) {
            c.drawLine(MARGIN_X, 804f, PAGE_WIDTH - MARGIN_X, 804f, dividerPaint)
            drawRtl(c, "تاريخ الإصدار: ${FormatUtils.todayIso()}  |  صفحة $num", mutedPaint, CONTENT_WIDTH, MARGIN_X, 812f)
        }
    }

    private fun measureHeight(text: String, paint: TextPaint): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, CONTENT_WIDTH)
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
            .setLineSpacing(2f, 1.12f)
            .build()
        return layout.height.toFloat()
    }

    private fun drawRtl(canvas: Canvas, text: String, paint: TextPaint, width: Int, x: Float, y: Float) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
            .setLineSpacing(2f, 1.12f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun writePdf(context: Context, doc: PdfDocument, fileName: String): File {
        val file = File(exportsDir(context), "$fileName.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /** Generates an official single-payment receipt (وصل قبض) PDF. */
    fun exportReceiptPdf(
        context: Context,
        payment: FundPayment,
        groupName: String
    ): File {
        val doc = PdfDocument()
        val receiptNo = payment.receiptNumber.ifBlank { "RCP-${payment.id.take(8).uppercase()}" }
        val writer = PagedWriter(
            doc = doc,
            title = "وصل قبض اشتراك كشفي — رقم: $receiptNo",
            subtitle = "الفرقة: $groupName  |  التاريخ: ${payment.paymentDate}"
        )
        writer.section("تفاصيل الوصل المالي")
        writer.line("رقم الوصل: $receiptNo")
        writer.line("اسم الكشاف: ${payment.scoutName}")
        writer.line("الفرقة: $groupName")
        val periodLabel = if (payment.week > 0) {
            "سنة ${payment.year} — شهر ${payment.month} — الأسبوع ${payment.week}"
        } else {
            "سنة ${payment.year} — شهر ${payment.month} (اشتراك شهري)"
        }
        writer.line("الفترة: $periodLabel")
        writer.line("المبلغ المستلم: ${FormatUtils.formatIqd(payment.amountIqd)}")
        writer.line("الحالة: ${payment.parsedStatus.arabicLabel}" + if (payment.voided) " (ملغي: ${payment.voidReason})" else "")
        if (payment.notes.isNotBlank()) writer.line("ملاحظات: ${payment.notes}")
        writer.divider()
        writer.section("بيانات الاعتماد والاستلام")
        writer.line("المسجِّل / القائد المستلم: ${payment.recordedByName}")
        writer.line("تاريخ الدفع: ${payment.paymentDate}")
        writer.line("توقيع القائد: ______________________", mutedPaint, 16f)
        writer.finish()
        return writePdf(context, doc, "receipt_${FormatUtils.sanitizeId(receiptNo)}")
    }

    /** Generates a complete scout account & profile statement (كشف حساب وملف كشاف) PDF. */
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

        val writer = PagedWriter(
            doc = doc,
            title = "كشف حساب وملف كشاف: ${scout.fullName}",
            subtitle = "${scout.groupName}  |  الرمز: ${scout.scoutCode}"
        )
        writer.section("الملخص العام")
        writer.line("الحالة: ${if (scout.archived) "مؤرشف" else "نشط"}  |  الفئة: كشاف  |  تاريخ الانضمام: ${scout.joinDate}")
        writer.line("نسبة الحضور العامة: ${"%.1f".format(rate)}% (حاضر: $present | غائب: $absent | مجاز/معتذر: $excused)")
        writer.line("إجمالي الاشتراكات المسددة: ${FormatUtils.formatIqd(totalPaid)} (${activePayments.size} عملية)")
        writer.line("عدد الشارات: ${badges.size}  |  التقييمات الشهرية: ${evaluations.size}")

        writer.section("سجل الاشتراكات والدفعات")
        if (payments.isEmpty()) {
            writer.line("لا توجد دفعات مسجلة لهذا الكشاف.", mutedPaint)
        } else {
            payments.sortedByDescending { it.paymentDate }.forEach { p ->
                val period = if (p.week > 0) "${p.year}/${p.month} (أسبوع ${p.week})" else "${p.year}/${p.month} (شهري)"
                val statusTag = if (p.voided) "ملغي (${p.voidReason})" else p.parsedStatus.arabicLabel
                writer.line("• ${p.paymentDate} | $period | ${FormatUtils.formatIqd(p.amountIqd)} | $statusTag")
            }
        }

        writer.section("الشارات والمهارات")
        if (badges.isEmpty()) {
            writer.line("لا توجد شارات مسجلة بعد.", mutedPaint)
        } else {
            badges.forEach { b ->
                writer.line("• ${b.badgeTitle} (${b.category}) — ${b.earnedDate}")
            }
        }

        writer.section("التقييمات الشهرية")
        if (evaluations.isEmpty()) {
            writer.line("لا توجد تقييمات شهرية مسجلة بعد.", mutedPaint)
        } else {
            evaluations.forEach { e ->
                writer.line("• ${e.year}/${e.month} | التقييم: ${e.parsedRating.arabicLabel} | التزام ${e.commitmentScore}/3، انضباط ${e.disciplineScore}/3، مشاركة ${e.participationScore}/3")
            }
        }

        writer.section("سجل المسيرة الكشفية")
        if (careerEvents.isEmpty()) {
            writer.line("لا توجد أحداث مسجلة في المسيرة الكشفية بعد.", mutedPaint)
        } else {
            careerEvents.forEach { c ->
                writer.line("• ${c.eventDate} — ${c.title}" + if (c.description.isNotBlank()) ": ${c.description}" else "")
            }
        }

        writer.finish()
        return writePdf(context, doc, "statement_${FormatUtils.sanitizeId(scout.scoutCode)}")
    }

    /** Generates a multi-page PDF report for a single Scout Activity including attendance & evaluations. */
    fun exportActivityPdf(
        context: Context,
        activity: ScoutActivity,
        groupName: String,
        records: List<AttendanceRecord>
    ): File {
        val doc = PdfDocument()
        val writer = PagedWriter(
            doc = doc,
            title = "تقرير نشاط: ${activity.title}",
            subtitle = "$groupName  |  ${activity.activityDate}  |  ${activity.activityType}"
        )
        writer.section("بيانات النشاط")
        writer.line("المرحلة: ${activity.parsedPhase.arabicLabel}  |  المكان: ${activity.location}")
        writer.line("الوقت: من ${activity.startTime} إلى ${activity.endTime}")
        if (activity.description.isNotBlank()) writer.line("الوصف: ${activity.description}")
        if (activity.notes.isNotBlank()) writer.line("ملاحظات: ${activity.notes}")
        if (activity.pdfReportUrl.isNotBlank()) writer.line("رابط تقرير خارجي: ${activity.pdfReportUrl}", mutedPaint)

        val present = records.count { it.status == "present" }.takeIf { records.isNotEmpty() } ?: activity.presentCount.toInt()
        val absent = records.count { it.status == "absent" }.takeIf { records.isNotEmpty() } ?: activity.absentCount.toInt()
        val excused = records.count { it.status == "excused" }.takeIf { records.isNotEmpty() } ?: activity.excusedCount.toInt()
        val total = present + absent + excused
        val rate = if (total > 0) (present * 100.0) / total else 0.0

        writer.section("إحصائية حضور النشاط")
        writer.line("نسبة الحضور: ${"%.1f".format(rate)}%  |  حاضر: $present  |  غائب: $absent  |  مجاز/معتذر: $excused")

        writer.section("قائمة المشاركين والتقييمات")
        if (records.isNotEmpty()) {
            records.sortedBy { it.scoutName }.forEachIndexed { index, r ->
                val reason = if (r.excuseReason.isNotBlank()) " — السبب: ${r.excuseReason}" else ""
                val behaviorLabel = when (r.rating) {
                    "good" -> "جيدة"
                    "average" -> "متوسطة"
                    "poor" -> "سيئة"
                    else -> ""
                }
                val rating = if (behaviorLabel.isNotBlank()) " | أسلوبه وتصرفاته: $behaviorLabel" else ""
                writer.line("${index + 1}. ${r.scoutName} — ${r.parsedStatus.arabicLabel}$reason$rating")
            }
        } else if (activity.participantNames.isNotEmpty()) {
            activity.participantNames.forEachIndexed { index, name ->
                writer.line("${index + 1}. $name")
            }
        } else {
            writer.line("لا يوجد مشاركون مسجلون.", mutedPaint)
        }
        writer.finish()
        return writePdf(context, doc, "activity_${FormatUtils.sanitizeId(activity.id.ifBlank { activity.activityDate })}")
    }

    /** Generates a multi-page financial PDF report for a group fund. */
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

        val writer = PagedWriter(
            doc = doc,
            title = "التقرير المالي لصندوق $groupName",
            subtitle = "الفترة: $periodTitle"
        )
        writer.section("الملخص المالي")
        writer.line("إجمالي الإيرادات (الفعالة): ${FormatUtils.formatIqd(income)}")
        writer.line("إجمالي المصروفات (الفعالة): ${FormatUtils.formatIqd(spent)}")
        writer.line("الرصيد الصافي: ${FormatUtils.formatIqd(balance)}")

        writer.section("تفاصيل الإيرادات والدفعات (${payments.size})")
        if (payments.isEmpty()) {
            writer.line("لا توجد دفعات.", mutedPaint)
        } else {
            payments.sortedByDescending { it.paymentDate }.forEach { p ->
                val voidTag = if (p.voided) " [ملغي: ${p.voidReason}]" else ""
                writer.line("• ${p.paymentDate} | ${p.scoutName} | ${FormatUtils.formatIqd(p.amountIqd)} | ${p.parsedStatus.arabicLabel}$voidTag")
            }
        }

        writer.section("تفاصيل المصروفات (${expenses.size})")
        if (expenses.isEmpty()) {
            writer.line("لا توجد مصروفات.", mutedPaint)
        } else {
            expenses.sortedByDescending { it.expenseDate }.forEach { e ->
                val voidTag = if (e.voided) " [ملغي: ${e.voidReason}]" else ""
                writer.line("• ${e.expenseDate} | ${e.reason} | ${FormatUtils.formatIqd(e.amountIqd)} | المسؤول: ${e.responsibleName}$voidTag")
            }
        }
        writer.finish()
        return writePdf(context, doc, "fund_${FormatUtils.sanitizeId(groupName)}_${FormatUtils.todayIso()}")
    }
}
