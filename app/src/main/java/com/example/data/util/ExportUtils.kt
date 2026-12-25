package com.example.data.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.AttendanceSession
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.MonthlyReport
import com.example.data.model.ORG_NAME_AR
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

object ExportUtils {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportReportPdf(
        context: Context,
        report: MonthlyReport,
        periodTitle: String
    ): File {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint().apply {
            color = Color.rgb(14, 90, 54)
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, 595f, 110f, headerPaint)

        val whiteTitle = TextPaint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteSub = TextPaint().apply {
            color = Color.rgb(220, 242, 229)
            textSize = 13f
            isAntiAlias = true
        }

        drawRtlText(canvas, ORG_NAME_AR, whiteTitle, 535, 30f, 22f)
        drawRtlText(canvas, "تقرير: ${report.groupName} — $periodTitle", whiteSub, 535, 30f, 64f)

        val bodyPaint = TextPaint().apply {
            color = Color.rgb(15, 31, 22)
            textSize = 13f
            isAntiAlias = true
        }
        val sectionPaint = TextPaint().apply {
            color = Color.rgb(14, 90, 54)
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        var y = 135f
        val lines = listOf(
            "SECTION" to "ملخص الأفراد والكشافين",
            "ITEM" to "إجمالي الكشافين: ${report.totalScouts}   |   النشطون: ${report.activeScouts}   |   المؤرشفون: ${report.archivedScouts}",
            "SECTION" to "ملخص الحضور والالتزام",
            "ITEM" to "عدد الاجتماعات: ${report.totalMeetings}   |   نسبة الحضور: ${"%.1f".format(report.attendanceRate)}%",
            "SECTION" to "ملخص الأنشطة الكشفية",
            "ITEM" to "إجمالي الأنشطة المسجلة: ${report.totalActivities}",
            "SECTION" to "الملخص المالي لصندوق الفرقة (د.ع)",
            "ITEM" to "إجمالي الإيرادات: ${FormatUtils.formatIqd(report.totalIncomeIqd)}",
            "ITEM" to "إجمالي المصروفات: ${FormatUtils.formatIqd(report.totalExpenseIqd)}",
            "ITEM" to "الرصيد النهائي: ${FormatUtils.formatIqd(report.balanceIqd)}",
            "ITEM" to "المسددون: ${report.paidCount}   |   غير المسددين: ${report.unpaidCount}",
            "SECTION" to "بيانات الاعتماد",
            "ITEM" to "أُصدر بواسطة: ${report.generatedByName}",
            "ITEM" to "تاريخ الإصدار: ${FormatUtils.todayIso()}"
        )

        lines.forEach { (kind, text) ->
            if (kind == "SECTION") {
                y += 14f
                drawRtlText(canvas, text, sectionPaint, 535, 30f, y)
                y += 28f
            } else {
                drawRtlText(canvas, text, bodyPaint, 535, 30f, y)
                y += 24f
            }
        }

        pdfDocument.finishPage(page)
        val file = File(exportsDir(context), "report_${FormatUtils.sanitizeId(report.groupId)}_${report.year}_${report.month}.pdf")
        FileOutputStream(file).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return file
    }

    private fun drawRtlText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        width: Int,
        x: Float,
        y: Float
    ) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
            .setLineSpacing(2f, 1.1f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    fun exportCsvForExcel(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val file = File(exportsDir(context), "$fileName.csv")
        file.outputStream().bufferedWriter(Charsets.UTF_8).use { writer ->
            // UTF-8 BOM ensures Microsoft Excel opens Arabic RTL text cleanly without mojibake
            writer.write("\uFEFF")
            writer.appendLine(headers.joinToString(",") { escapeCsv(it) })
            rows.forEach { row ->
                writer.appendLine(row.joinToString(",") { escapeCsv(it) })
            }
        }
        return file
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$clean\""
    }

    fun exportFullBackupJson(
        context: Context,
        scouts: List<Scout>,
        sessions: List<AttendanceSession>,
        activities: List<ScoutActivity>,
        payments: List<FundPayment>,
        expenses: List<FundExpense>
    ): File {
        val root = JSONObject().apply {
            put("app", ORG_NAME_AR)
            put("exportedAt", FormatUtils.todayIso())
            put("version", 1)
            put("scouts", JSONArray().apply {
                scouts.forEach { s ->
                    put(JSONObject().apply {
                        put("scoutCode", s.scoutCode)
                        put("fullName", s.fullName)
                        put("birthDate", s.birthDate)
                        put("phone", s.phone)
                        put("guardianName", s.guardianName)
                        put("guardianPhone", s.guardianPhone)
                        put("joinDate", s.joinDate)
                        put("groupId", s.groupId)
                        put("groupName", s.groupName)
                        put("scoutLevel", s.scoutLevel)
                        put("specialty", s.specialty)
                        put("notes", s.notes)
                        put("status", s.status)
                    })
                }
            })
            put("attendanceSessions", JSONArray().apply {
                sessions.forEach { s ->
                    put(JSONObject().apply {
                        put("groupId", s.groupId)
                        put("title", s.title)
                        put("sessionDate", s.sessionDate)
                        put("sessionTime", s.sessionTime)
                        put("location", s.location)
                        put("notes", s.notes)
                        put("presentCount", s.presentCount)
                        put("absentCount", s.absentCount)
                        put("excusedCount", s.excusedCount)
                    })
                }
            })
            put("activities", JSONArray().apply {
                activities.forEach { a ->
                    put(JSONObject().apply {
                        put("groupId", a.groupId)
                        put("activityType", a.activityType)
                        put("title", a.title)
                        put("location", a.location)
                        put("activityDate", a.activityDate)
                        put("startTime", a.startTime)
                        put("endTime", a.endTime)
                        put("description", a.description)
                        put("notes", a.notes)
                        put("participantIds", JSONArray(a.participantIds))
                        put("participantNames", JSONArray(a.participantNames))
                        put("participantCount", a.participantIds.size)
                        put("status", a.status)
                    })
                }
            })
            put("fundPayments", JSONArray().apply {
                payments.forEach { p ->
                    put(JSONObject().apply {
                        put("groupId", p.groupId)
                        put("scoutId", p.scoutId)
                        put("scoutName", p.scoutName)
                        put("year", p.year)
                        put("month", p.month)
                        put("week", p.week)
                        put("amountIqd", p.amountIqd)
                        put("status", p.status)
                        put("paymentDate", p.paymentDate)
                        put("notes", p.notes)
                    })
                }
            })
            put("fundExpenses", JSONArray().apply {
                expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("groupId", e.groupId)
                        put("reason", e.reason)
                        put("amountIqd", e.amountIqd)
                        put("expenseDate", e.expenseDate)
                        put("responsibleName", e.responsibleName)
                        put("notes", e.notes)
                    })
                }
            })
        }
        val file = File(exportsDir(context), "mawuood_backup_${FormatUtils.todayIso()}.json")
        file.writeText(root.toString(2), Charsets.UTF_8)
        return file
    }

    data class BackupPreview(
        val exportedAt: String,
        val scouts: Int,
        val sessions: Int,
        val activities: Int,
        val payments: Int,
        val expenses: Int
    ) {
        val total: Int get() = scouts + sessions + activities + payments + expenses
    }

    fun parseBackupPreview(jsonText: String): Result<BackupPreview> = runCatching {
        val root = JSONObject(jsonText)
        BackupPreview(
            exportedAt = root.optString("exportedAt", "غير محدد"),
            scouts = root.optJSONArray("scouts")?.length() ?: 0,
            sessions = root.optJSONArray("attendanceSessions")?.length() ?: 0,
            activities = root.optJSONArray("activities")?.length() ?: 0,
            payments = root.optJSONArray("fundPayments")?.length() ?: 0,
            expenses = root.optJSONArray("fundExpenses")?.length() ?: 0
        )
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
