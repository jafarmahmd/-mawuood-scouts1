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
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.CareerEvent
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.MonthlyReport
import com.example.data.model.ORG_NAME_AR
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutBadge
import com.example.data.model.ScoutChallenge
import com.example.data.model.ScoutEvaluation
import com.example.data.model.ScoutTask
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

    private fun autoBackupsDir(context: Context): File {
        val dir = File(context.filesDir, "auto_backups")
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

    /**
     * Full Backup v2: preserves original document IDs, includes attendanceRecords,
     * all new optional fields, and all 5 new growth collections.
     */
    fun buildBackupJsonObject(
        scouts: List<Scout>,
        sessions: List<AttendanceSession>,
        attendanceRecords: List<AttendanceRecord>,
        activities: List<ScoutActivity>,
        payments: List<FundPayment>,
        expenses: List<FundExpense>,
        badges: List<ScoutBadge> = emptyList(),
        evaluations: List<ScoutEvaluation> = emptyList(),
        careerEvents: List<CareerEvent> = emptyList(),
        challenges: List<ScoutChallenge> = emptyList(),
        tasks: List<ScoutTask> = emptyList()
    ): JSONObject {
        return JSONObject().apply {
            put("app", ORG_NAME_AR)
            put("exportedAt", FormatUtils.todayIso())
            put("version", 2)
            put("scouts", JSONArray().apply {
                scouts.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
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
                        put("categoryId", s.categoryId)
                        put("specialty", s.specialty)
                        put("notes", s.notes)
                        put("status", s.status)
                        put("previousGroups", JSONArray(s.previousGroups))
                        put("previousLevels", JSONArray(s.previousLevels))
                        put("transferDates", JSONArray(s.transferDates))
                    })
                }
            })
            put("attendanceSessions", JSONArray().apply {
                sessions.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("groupId", s.groupId)
                        put("title", s.title)
                        put("sessionDate", s.sessionDate)
                        put("sessionTime", s.sessionTime)
                        put("location", s.location)
                        put("notes", s.notes)
                        put("sessionType", s.sessionType)
                        put("activityId", s.activityId)
                        put("categoryId", s.categoryId)
                        put("presentCount", s.presentCount)
                        put("absentCount", s.absentCount)
                        put("excusedCount", s.excusedCount)
                    })
                }
            })
            put("attendanceRecords", JSONArray().apply {
                attendanceRecords.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("sessionId", r.sessionId)
                        put("groupId", r.groupId)
                        put("scoutId", r.scoutId)
                        put("scoutName", r.scoutName)
                        put("sessionDate", r.sessionDate)
                        put("status", r.status)
                        put("notes", r.notes)
                        put("excuseReason", r.excuseReason)
                        put("rating", r.rating)
                        put("activityId", r.activityId)
                        put("categoryId", r.categoryId)
                    })
                }
            })
            put("activities", JSONArray().apply {
                activities.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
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
                        put("status", a.status)
                        put("phase", a.phase)
                        put("categoryId", a.categoryId)
                        put("linkedSessionId", a.linkedSessionId)
                        put("presentCount", a.presentCount)
                        put("absentCount", a.absentCount)
                        put("excusedCount", a.excusedCount)
                        put("pdfReportUrl", a.pdfReportUrl)
                        put("pdfReportTitle", a.pdfReportTitle)
                    })
                }
            })
            put("fundPayments", JSONArray().apply {
                payments.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("groupId", p.groupId)
                        put("scoutId", p.scoutId)
                        put("scoutName", p.scoutName)
                        put("year", p.year)
                        put("month", p.month)
                        put("week", p.week)
                        put("amountIqd", p.amountIqd)
                        put("status", p.status)
                        put("paymentDate", p.paymentDate)
                        put("periodKey", p.periodKey)
                        put("correctionOfId", p.correctionOfId)
                        put("notes", p.notes)
                        put("voided", p.voided)
                        put("voidReason", p.voidReason)
                        put("receiptNumber", p.receiptNumber)
                        put("pdfReportUrl", p.pdfReportUrl)
                        put("categoryId", p.categoryId)
                    })
                }
            })
            put("fundExpenses", JSONArray().apply {
                expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("groupId", e.groupId)
                        put("reason", e.reason)
                        put("amountIqd", e.amountIqd)
                        put("expenseDate", e.expenseDate)
                        put("responsibleName", e.responsibleName)
                        put("receiptUrl", e.receiptUrl)
                        put("pdfReportUrl", e.pdfReportUrl)
                        put("pdfReportTitle", e.pdfReportTitle)
                        put("correctionOfId", e.correctionOfId)
                        put("notes", e.notes)
                        put("voided", e.voided)
                        put("voidReason", e.voidReason)
                        put("categoryId", e.categoryId)
                    })
                }
            })
            put("scoutBadges", JSONArray().apply {
                badges.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("groupId", b.groupId)
                        put("scoutId", b.scoutId)
                        put("scoutName", b.scoutName)
                        put("badgeTitle", b.badgeTitle)
                        put("category", b.category)
                        put("earnedDate", b.earnedDate)
                        put("notes", b.notes)
                        put("categoryId", b.categoryId)
                    })
                }
            })
            put("scoutEvaluations", JSONArray().apply {
                evaluations.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("groupId", e.groupId)
                        put("scoutId", e.scoutId)
                        put("scoutName", e.scoutName)
                        put("year", e.year)
                        put("month", e.month)
                        put("commitmentScore", e.commitmentScore)
                        put("disciplineScore", e.disciplineScore)
                        put("participationScore", e.participationScore)
                        put("overallRating", e.overallRating)
                        put("notes", e.notes)
                        put("categoryId", e.categoryId)
                    })
                }
            })
            put("careerEvents", JSONArray().apply {
                careerEvents.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("groupId", c.groupId)
                        put("scoutId", c.scoutId)
                        put("scoutName", c.scoutName)
                        put("eventType", c.eventType)
                        put("title", c.title)
                        put("description", c.description)
                        put("eventDate", c.eventDate)
                        put("categoryId", c.categoryId)
                    })
                }
            })
            put("scoutChallenges", JSONArray().apply {
                challenges.forEach { ch ->
                    put(JSONObject().apply {
                        put("id", ch.id)
                        put("groupId", ch.groupId)
                        put("title", ch.title)
                        put("description", ch.description)
                        put("points", ch.points)
                        put("dueDate", ch.dueDate)
                        put("completedScoutIds", JSONArray(ch.completedScoutIds))
                        put("status", ch.status)
                        put("categoryId", ch.categoryId)
                    })
                }
            })
            put("scoutTasks", JSONArray().apply {
                tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("groupId", t.groupId)
                        put("title", t.title)
                        put("description", t.description)
                        put("assigneeName", t.assigneeName)
                        put("dueDate", t.dueDate)
                        put("priority", t.priority)
                        put("phase", t.phase)
                        put("linkedActivityId", t.linkedActivityId)
                        put("notes", t.notes)
                        put("categoryId", t.categoryId)
                    })
                }
            })
        }
    }

    fun exportFullBackupJson(
        context: Context,
        scouts: List<Scout>,
        sessions: List<AttendanceSession>,
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        activities: List<ScoutActivity>,
        payments: List<FundPayment>,
        expenses: List<FundExpense>,
        badges: List<ScoutBadge> = emptyList(),
        evaluations: List<ScoutEvaluation> = emptyList(),
        careerEvents: List<CareerEvent> = emptyList(),
        challenges: List<ScoutChallenge> = emptyList(),
        tasks: List<ScoutTask> = emptyList()
    ): File {
        val root = buildBackupJsonObject(
            scouts, sessions, attendanceRecords, activities, payments, expenses,
            badges, evaluations, careerEvents, challenges, tasks
        )
        val file = File(exportsDir(context), "mawuood_backup_v2_${FormatUtils.todayIso()}.json")
        file.writeText(root.toString(2), Charsets.UTF_8)
        return file
    }

    /** Saves a local daily backup inside app-private filesDir/auto_backups/ and keeps the last 7 files. */
    fun saveAutoDailyBackup(
        context: Context,
        scouts: List<Scout>,
        sessions: List<AttendanceSession>,
        attendanceRecords: List<AttendanceRecord>,
        activities: List<ScoutActivity>,
        payments: List<FundPayment>,
        expenses: List<FundExpense>,
        badges: List<ScoutBadge>,
        evaluations: List<ScoutEvaluation>,
        careerEvents: List<CareerEvent>,
        challenges: List<ScoutChallenge>,
        tasks: List<ScoutTask>
    ): File {
        val root = buildBackupJsonObject(
            scouts, sessions, attendanceRecords, activities, payments, expenses,
            badges, evaluations, careerEvents, challenges, tasks
        )
        val dir = autoBackupsDir(context)
        val file = File(dir, "auto_backup_${FormatUtils.todayIso()}.json")
        file.writeText(root.toString(), Charsets.UTF_8)
        val sorted = dir.listFiles { f -> f.name.startsWith("auto_backup_") && f.name.endsWith(".json") }
            ?.sortedByDescending { it.name }
            ?: emptyList()
        sorted.drop(7).forEach { runCatching { it.delete() } }
        return file
    }

    fun listAutoBackups(context: Context): List<File> {
        return autoBackupsDir(context)
            .listFiles { f -> f.name.startsWith("auto_backup_") && f.name.endsWith(".json") }
            ?.sortedByDescending { it.name }
            ?: emptyList()
    }

    data class BackupPreview(
        val version: Int,
        val exportedAt: String,
        val scouts: Int,
        val sessions: Int,
        val attendanceRecords: Int,
        val activities: Int,
        val payments: Int,
        val expenses: Int,
        val badges: Int,
        val evaluations: Int,
        val careerEvents: Int,
        val challenges: Int,
        val tasks: Int
    ) {
        val total: Int
            get() = scouts + sessions + attendanceRecords + activities + payments +
                expenses + badges + evaluations + careerEvents + challenges + tasks
    }

    fun parseBackupPreview(jsonText: String): Result<BackupPreview> = runCatching {
        val root = JSONObject(jsonText)
        BackupPreview(
            version = root.optInt("version", 1),
            exportedAt = root.optString("exportedAt", "غير محدد"),
            scouts = root.optJSONArray("scouts")?.length() ?: 0,
            sessions = root.optJSONArray("attendanceSessions")?.length() ?: 0,
            attendanceRecords = root.optJSONArray("attendanceRecords")?.length() ?: 0,
            activities = root.optJSONArray("activities")?.length() ?: 0,
            payments = root.optJSONArray("fundPayments")?.length() ?: 0,
            expenses = root.optJSONArray("fundExpenses")?.length() ?: 0,
            badges = root.optJSONArray("scoutBadges")?.length() ?: 0,
            evaluations = root.optJSONArray("scoutEvaluations")?.length() ?: 0,
            careerEvents = root.optJSONArray("careerEvents")?.length() ?: 0,
            challenges = root.optJSONArray("scoutChallenges")?.length() ?: 0,
            tasks = root.optJSONArray("scoutTasks")?.length() ?: 0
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
