package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.icu.util.IslamicCalendar
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object HijriDateUtils {
    private val hijriMonthsAr = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )

    fun formatGregorian(date: Date = Date()): String =
        SimpleDateFormat("yyyy/MM/dd", Locale.US).format(date)

    fun formatHijriArabic(date: Date = Date()): String {
        return try {
            val islamic = IslamicCalendar(date)
            val year = islamic.get(IslamicCalendar.YEAR)
            val monthIndex = islamic.get(IslamicCalendar.MONTH).coerceIn(0, 11)
            val day = islamic.get(IslamicCalendar.DAY_OF_MONTH)
            "$day ${hijriMonthsAr[monthIndex]} $year هـ"
        } catch (_: Exception) {
            fallbackTabularHijri(date)
        }
    }

    /** Mathematical tabular Hijri fallback (safe on any JVM). */
    private fun fallbackTabularHijri(date: Date): String {
        val cal = Calendar.getInstance().apply { time = date }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val a = (14 - m) / 12
        val yr = y + 4800 - a
        val mo = m + 12 * a - 3
        val jdn = d + (153 * mo + 2) / 5 + 365 * yr + yr / 4 - yr / 100 + yr / 400 - 32045
        val l = jdn - 1948440 + 10632
        val n = (l - 1) / 10631
        val rem = l - 10631 * n + 354
        val j = ((10985 - rem) / 5316) * ((50 * rem) / 17719) + (rem / 5670) * ((43 * rem) / 15238)
        val rem2 = rem - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val hMonth = ((24 * rem2) / 709).coerceIn(1, 12)
        val hDay = rem2 - (709 * hMonth) / 24
        val hYear = 30 * n + j - 30
        return "$hDay ${hijriMonthsAr[hMonth - 1]} $hYear هـ"
    }
}

object ActivityPhotoStore {
    private fun photosDir(context: Context): File {
        val dir = File(context.filesDir, "activity_photos")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Copies picked images into app-internal storage so they remain readable for future PDF exports. */
    fun persistPickedPhotos(context: Context, uris: List<Uri>): List<String> {
        val out = mutableListOf<String>()
        val dir = photosDir(context)
        uris.forEach { uri ->
            runCatching {
                val bmp = decodeSampledFromUri(context, uri, 1024) ?: return@runCatching
                val target = File(dir, "act_img_${UUID.randomUUID().toString().replace("-", "").take(12)}.jpg")
                FileOutputStream(target).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                bmp.recycle()
                out.add(Uri.fromFile(target).toString())
            }
        }
        return out
    }

    fun loadBitmap(context: Context, rawUrl: String, maxSizePx: Int = 640): Bitmap? {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return null
        return runCatching {
            when {
                clean.startsWith("file://", ignoreCase = true) -> {
                    val path = Uri.parse(clean).path ?: return null
                    decodeSampledFromFile(File(path), maxSizePx)
                }
                clean.startsWith("/") -> decodeSampledFromFile(File(clean), maxSizePx)
                clean.startsWith("content://", ignoreCase = true) -> {
                    decodeSampledFromUri(context, Uri.parse(clean), maxSizePx)
                }
                clean.startsWith("https://", ignoreCase = true) -> {
                    val driveId = com.example.data.repository.GoogleDriveRepository.extractDriveFileId(clean)
                    val cachedToken = com.example.data.repository.DriveAuthHelper.currentCachedToken()
                    if (!driveId.isNullOrBlank() && !cachedToken.isNullOrBlank()) {
                        val driveBytes = com.example.data.repository.GoogleDriveRepository.downloadAuthorizedBytes(cachedToken, driveId)
                        if (driveBytes != null) {
                            return@runCatching decodeSampledFromBytes(driveBytes, maxSizePx)
                        }
                    }
                    val conn = (URL(clean).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 7000
                    }
                    try {
                        conn.inputStream.use { input ->
                            val bytes = input.readBytes()
                            decodeSampledFromBytes(bytes, maxSizePx)
                        }
                    } finally {
                        conn.disconnect()
                    }
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun decodeSampledFromFile(file: File, maxSizePx: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val opts = BitmapFactory.Options().apply { inSampleSize = computeInSampleSize(bounds, maxSizePx) }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun decodeSampledFromUri(context: Context, uri: Uri, maxSizePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        val opts = BitmapFactory.Options().apply { inSampleSize = computeInSampleSize(bounds, maxSizePx) }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun decodeSampledFromBytes(bytes: ByteArray, maxSizePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply { inSampleSize = computeInSampleSize(bounds, maxSizePx) }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun computeInSampleSize(options: BitmapFactory.Options, maxDim: Int): Int {
        val height = options.outHeight
        val width = options.outWidth
        var sample = 1
        while (height / sample > maxDim * 2 || width / sample > maxDim * 2) {
            sample *= 2
        }
        return sample
    }
}

/**
 * Reusable A4 Official Letterhead renderer matching the Mawuood Islamic Scout Association
 * template (clean purple Arabic/English header, centered logo & motto, automatic Hijri/Gregorian dates,
 * scout-green rule, faint Islamic geometric lattice + logo watermark, and official slate footer)
 * repeated cleanly on every page with zero Word editor artifacts.
 */
object OfficialLetterheadPdf {
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842
    const val MARGIN_X = 34f
    const val CONTENT_WIDTH = 527
    const val CONTENT_TOP = 132f
    const val CONTENT_BOTTOM = 736f

    private val PURPLE_HEADER = Color.rgb(94, 42, 132)
    private val SCOUT_GREEN = Color.rgb(46, 139, 61)
    private val SCOUT_GREEN_DARK = Color.rgb(14, 90, 54)
    private val GOLD_ACCENT = Color.rgb(184, 137, 38)
    private val FOOTER_SLATE = Color.rgb(142, 150, 154)
    private val INK_DARK = Color.rgb(24, 34, 28)
    private val INK_MUTED = Color.rgb(88, 102, 94)

    @Volatile
    private var cachedLogo: Bitmap? = null
    @Volatile
    private var cachedWatermarkLogo: Bitmap? = null

    private fun getLogo(context: Context): Bitmap? {
        cachedLogo?.let { if (!it.isRecycled) return it }
        val loaded = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo_mawuood)
        }.getOrNull()
        cachedLogo = loaded
        return loaded
    }

    /** Produces a transparent-background watermark copy of the official logo (white pixels -> alpha 0). */
    private fun getWatermarkLogo(context: Context): Bitmap? {
        cachedWatermarkLogo?.let { if (!it.isRecycled) return it }
        val src = getLogo(context) ?: return null
        val scaled = Bitmap.createScaledBitmap(src, 320, 320, true)
        val out = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            if (r > 236 && g > 236 && b > 236) {
                pixels[i] = Color.TRANSPARENT
            } else {
                // Soft faded watermark (~18% opacity)
                pixels[i] = Color.argb(46, r, g, b)
            }
        }
        out.setPixels(pixels, 0, out.width, 0, 0, out.width, out.height)
        if (scaled != src) scaled.recycle()
        cachedWatermarkLogo = out
        return out
    }

    private fun drawGeometricLatticeWatermark(canvas: Canvas) {
        val cx = PAGE_WIDTH / 2f
        val cy = 432f
        val outerR = 238f
        val paint = Paint().apply {
            color = Color.argb(30, 110, 120, 125)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            isAntiAlias = true
        }
        // Subtle Islamic geometric interlaced rings & star web matching letterhead texture
        val rings = listOf(115f, 155f, 195f, outerR)
        val spokes = 12
        canvas.save()
        rings.forEachIndexed { idx, radius ->
            val path = Path()
            val offset = if (idx % 2 == 0) 0.0 else (Math.PI / spokes)
            for (i in 0 until spokes) {
                val angle = (2.0 * Math.PI * i / spokes) + offset
                val x = cx + (radius * cos(angle)).toFloat()
                val y = cy + (radius * sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            canvas.drawPath(path, paint)
        }
        // Overlapping 12-point star chords
        for (i in 0 until spokes) {
            val a1 = 2.0 * Math.PI * i / spokes
            val a2 = 2.0 * Math.PI * ((i + 5) % spokes) / spokes
            val x1 = cx + (outerR * cos(a1)).toFloat()
            val y1 = cy + (outerR * sin(a1)).toFloat()
            val x2 = cx + (outerR * cos(a2)).toFloat()
            val y2 = cy + (outerR * sin(a2)).toFloat()
            canvas.drawLine(x1, y1, x2, y2, paint)

            val a3 = 2.0 * Math.PI * ((i + 4) % spokes) / spokes
            val mx = cx + (175f * cos(a1 + Math.PI / spokes)).toFloat()
            val my = cy + (175f * sin(a1 + Math.PI / spokes)).toFloat()
            val x3 = cx + (175f * cos(a3)).toFloat()
            val y3 = cy + (175f * sin(a3)).toFloat()
            canvas.drawLine(mx, my, x3, y3, paint)
        }
        // Radial inner ticks
        for (i in 0 until spokes * 2) {
            val a = Math.PI * i / spokes
            canvas.drawLine(
                cx + (115f * cos(a)).toFloat(),
                cy + (115f * sin(a)).toFloat(),
                cx + (outerR * cos(a)).toFloat(),
                cy + (outerR * sin(a)).toFloat(),
                paint
            )
        }
        canvas.restore()
    }

    private fun drawLetterheadChrome(context: Context, canvas: Canvas, pageNum: Int, hijriDate: String, gregorianDate: String) {
        // Pure white page background
        canvas.drawColor(Color.WHITE)

        // 1. Center Watermark (lattice + transparent logo)
        drawGeometricLatticeWatermark(canvas)
        getWatermarkLogo(context)?.let { wm ->
            val wmSize = 278f
            val left = (PAGE_WIDTH - wmSize) / 2f
            val top = 432f - wmSize / 2f
            canvas.drawBitmap(wm, null, RectF(left, top, left + wmSize, top + wmSize), Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // 2. Header: Top-Left English (Purple, NO red spellcheck squiggle)
        val enPaint = TextPaint().apply {
            color = PURPLE_HEADER
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Mawuood", 120f, 38f, enPaint)
        enPaint.textSize = 12.8f
        canvas.drawText("Islamic Scout Association", 120f, 58f, enPaint)

        // 3. Header: Top-Center Logo
        getLogo(context)?.let { logo ->
            val logoSize = 68f
            val left = (PAGE_WIDTH - logoSize) / 2f
            val top = 12f
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(logo, null, RectF(left, top, left + logoSize, top + logoSize), paint)
        }

        // Motto centered directly beneath the logo
        val mottoPaint = TextPaint().apply {
            color = INK_DARK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }
        drawTextAligned(canvas, "اعملوا فما كان لله ينمو", mottoPaint, 240, (PAGE_WIDTH - 240) / 2f, 82f, Layout.Alignment.ALIGN_CENTER)

        // 4. Header: Top-Right Arabic (Purple, Bold)
        val arHeaderPaint = TextPaint().apply {
            color = PURPLE_HEADER
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        drawTextAligned(canvas, "جمعية\nكشافة الموعود الإسلامية", arHeaderPaint, 185, PAGE_WIDTH - 210f, 22f, Layout.Alignment.ALIGN_CENTER)

        // 5. Date row (Hijri after التاريخ: / Gregorian after DATE:)
        val dateLabelPaint = TextPaint().apply {
            color = INK_DARK
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        // Left: Gregorian
        canvas.drawText("DATE: $gregorianDate", MARGIN_X, 111f, dateLabelPaint)
        // Right: Hijri (RTL shaped)
        drawRtl(canvas, "التاريخ: $hijriDate", dateLabelPaint, 245, PAGE_WIDTH - MARGIN_X - 245f, 99f)

        // 6. Solid Scout Green horizontal bar (replaces Word dashed header line)
        val greenBarPaint = Paint().apply {
            color = SCOUT_GREEN
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRect(MARGIN_X - 6f, 115f, PAGE_WIDTH - MARGIN_X + 6f, 118.2f, greenBarPaint)

        // 7. Footer (clean official contact details in slate grey, NO Word dashed line or box)
        val footerLinePaint = Paint().apply {
            color = Color.argb(90, 46, 139, 61)
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_X, 746f, PAGE_WIDTH - MARGIN_X, 746f, footerLinePaint)

        val footerPaint = TextPaint().apply {
            color = FOOTER_SLATE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        drawRtl(canvas, "فيس بوك: كشافة الموعود الإسلامية", footerPaint, CONTENT_WIDTH, MARGIN_X, 753f)
        drawRtl(canvas, "العنوان: بغداد – مدينة الصدر – الاورفلي – مقابل جامع المصطفى (الاورفلي القديم)", footerPaint, CONTENT_WIDTH, MARGIN_X, 767f)
        // Email row: Arabic label right, English email left
        drawRtl(canvas, "البريد الالكتروني", footerPaint, 160, PAGE_WIDTH - MARGIN_X - 160f, 781f)
        val enFooterPaint = TextPaint().apply {
            color = FOOTER_SLATE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Email: almawuoodscout@gmail.com", MARGIN_X, 791f, enFooterPaint)
        drawRtl(canvas, "هاتف / 07717949116", footerPaint, 240, PAGE_WIDTH - MARGIN_X - 240f, 795f)
        drawRtl(canvas, "هاتف / 07717635130", footerPaint, 240, PAGE_WIDTH - MARGIN_X - 240f, 809f)

        // Subtle page number bottom-left
        val pagePaint = TextPaint().apply {
            color = FOOTER_SLATE
            textSize = 8.2f
            isAntiAlias = true
        }
        canvas.drawText("صفحة $pageNum", MARGIN_X, 819f, pagePaint)
    }

    fun drawRtl(canvas: Canvas, text: String, paint: TextPaint, width: Int, x: Float, y: Float) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.14f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawTextAligned(canvas: Canvas, text: String, paint: TextPaint, width: Int, x: Float, y: Float, align: Layout.Alignment) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setAlignment(align)
            .setLineSpacing(1.5f, 1.08f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    class PagedWriter(
        private val context: Context,
        private val doc: PdfDocument,
        private val reportTitle: String,
        private val reportSubtitle: String,
        private val date: Date = Date()
    ) {
        private val hijri = HijriDateUtils.formatHijriArabic(date)
        private val gregorian = HijriDateUtils.formatGregorian(date)

        private var pageNumber = 0
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        var y = CONTENT_TOP

        val titlePaint = TextPaint().apply {
            color = SCOUT_GREEN_DARK
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = TextPaint().apply {
            color = INK_MUTED
            textSize = 10f
            isAntiAlias = true
        }
        val sectionPaint = TextPaint().apply {
            color = PURPLE_HEADER
            textSize = 12.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = INK_DARK
            textSize = 10.2f
            isAntiAlias = true
        }
        val bodyBoldPaint = TextPaint().apply {
            color = INK_DARK
            textSize = 10.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val mutedPaint = TextPaint().apply {
            color = INK_MUTED
            textSize = 9.1f
            isAntiAlias = true
        }
        private val goldLinePaint = Paint().apply {
            color = GOLD_ACCENT
            strokeWidth = 1.4f
        }
        private val dividerPaint = Paint().apply {
            color = Color.argb(90, 140, 160, 150)
            strokeWidth = 0.7f
        }
        private val cardBgPaint = Paint().apply {
            color = Color.argb(215, 246, 250, 247)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        private val cardBorderPaint = Paint().apply {
            color = Color.argb(120, 46, 139, 61)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            isAntiAlias = true
        }
        private val titleBgPaint = Paint().apply {
            color = Color.argb(210, 244, 240, 249)
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        init {
            startNewPage()
            drawTitleBanner()
        }

        private fun startNewPage() {
            page?.let { doc.finishPage(it) }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = doc.startPage(info)
            canvas = page!!.canvas
            drawLetterheadChrome(context, canvas!!, pageNumber, hijri, gregorian)
            y = CONTENT_TOP
            if (pageNumber > 1) {
                drawRtl(canvas!!, "$reportTitle (تابع)", mutedPaint, CONTENT_WIDTH, MARGIN_X, y)
                y += 18f
                canvas!!.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, dividerPaint)
                y += 8f
            }
        }

        private fun drawTitleBanner() {
            val tH = measureHeight(reportTitle, titlePaint, CONTENT_WIDTH - 20)
            val sH = if (reportSubtitle.isNotBlank()) measureHeight(reportSubtitle, subtitlePaint, CONTENT_WIDTH - 20) else 0f
            val boxH = tH + (if (sH > 0f) sH + 4f else 0f) + 16f
            val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH)
            canvas!!.drawRoundRect(rect, 8f, 8f, titleBgPaint)
            canvas!!.drawRoundRect(rect, 8f, 8f, Paint(cardBorderPaint).apply { color = Color.argb(110, 94, 42, 132) })
            drawTextAligned(canvas!!, reportTitle, titlePaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)
            if (reportSubtitle.isNotBlank()) {
                drawTextAligned(canvas!!, reportSubtitle, subtitlePaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 10f + tH, Layout.Alignment.ALIGN_CENTER)
            }
            y += boxH + 12f
        }

        fun ensureSpace(heightNeeded: Float) {
            if (y + heightNeeded > CONTENT_BOTTOM) startNewPage()
        }

        fun section(text: String) {
            val h = measureHeight(text, sectionPaint, CONTENT_WIDTH)
            ensureSpace(h + 30f)
            y += 6f
            drawRtl(canvas!!, text, sectionPaint, CONTENT_WIDTH, MARGIN_X, y)
            y += h + 3f
            canvas!!.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, goldLinePaint)
            y += 8f
        }

        fun line(text: String, paint: TextPaint = bodyPaint, extraGap: Float = 4f) {
            val h = measureHeight(text, paint, CONTENT_WIDTH)
            ensureSpace(h + extraGap)
            drawRtl(canvas!!, text, paint, CONTENT_WIDTH, MARGIN_X, y)
            y += h + extraGap
        }

        fun statsRow(items: List<Pair<String, String>>) {
            if (items.isEmpty()) return
            val boxH = 44f
            ensureSpace(boxH + 10f)
            val gap = 8f
            val cardW = (CONTENT_WIDTH - gap * (items.size - 1)) / items.size.toFloat()
            val labelPaint = TextPaint().apply {
                color = INK_MUTED
                textSize = 8.4f
                isAntiAlias = true
            }
            val valPaint = TextPaint().apply {
                color = SCOUT_GREEN_DARK
                textSize = 11.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            // Drawn right-to-left so the first item appears on the right
            items.forEachIndexed { idx, (label, value) ->
                val rightX = PAGE_WIDTH - MARGIN_X - idx * (cardW + gap)
                val rect = RectF(rightX - cardW, y, rightX, y + boxH)
                canvas!!.drawRoundRect(rect, 6f, 6f, cardBgPaint)
                canvas!!.drawRoundRect(rect, 6f, 6f, cardBorderPaint)
                drawTextAligned(canvas!!, label, labelPaint, (cardW - 8f).toInt(), rect.left + 4f, y + 7f, Layout.Alignment.ALIGN_CENTER)
                drawTextAligned(canvas!!, value, valPaint, (cardW - 8f).toInt(), rect.left + 4f, y + 21f, Layout.Alignment.ALIGN_CENTER)
            }
            y += boxH + 10f
        }

        fun card(title: String, lines: List<String>) {
            val innerW = CONTENT_WIDTH - 20
            val titleH = measureHeight(title, bodyBoldPaint, innerW)
            val linesH = lines.sumOf { (measureHeight(it, bodyPaint, innerW) + 3f).toDouble() }.toFloat()
            val totalH = titleH + linesH + 18f
            ensureSpace(min(totalH, 260f))
            if (y + totalH <= CONTENT_BOTTOM) {
                val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + totalH)
                canvas!!.drawRoundRect(rect, 7f, 7f, cardBgPaint)
                canvas!!.drawRoundRect(rect, 7f, 7f, cardBorderPaint)
                drawRtl(canvas!!, title, bodyBoldPaint, innerW, MARGIN_X + 10f, y + 7f)
                var cy = y + 10f + titleH
                lines.forEach { ln ->
                    val lh = measureHeight(ln, bodyPaint, innerW)
                    drawRtl(canvas!!, ln, bodyPaint, innerW, MARGIN_X + 10f, cy)
                    cy += lh + 3f
                }
                y += totalH + 8f
            } else {
                // Fallback for very tall cards: flow cleanly across pages
                line(title, bodyBoldPaint, 3f)
                lines.forEach { line(it, bodyPaint, 3f) }
                divider()
            }
        }

        /** Draws a clean 2-column grid of activity photos, automatically paginating as needed. */
        fun photoGrid(bitmaps: List<Bitmap>, captionPrefix: String = "صورة النشاط") {
            if (bitmaps.isEmpty()) return
            val gap = 10f
            val cellW = (CONTENT_WIDTH - gap) / 2f
            val cellH = 148f
            val framePaint = Paint().apply {
                color = Color.argb(140, 46, 139, 61)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
                isAntiAlias = true
            }
            val bgPaint = Paint().apply {
                color = Color.rgb(248, 250, 248)
                style = Paint.Style.FILL
            }
            val imgPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            var idx = 0
            while (idx < bitmaps.size) {
                ensureSpace(cellH + 18f)
                val rowCount = min(2, bitmaps.size - idx)
                for (col in 0 until rowCount) {
                    val bmp = bitmaps[idx + col]
                    val rightX = PAGE_WIDTH - MARGIN_X - col * (cellW + gap)
                    val dst = RectF(rightX - cellW, y, rightX, y + cellH)
                    canvas!!.drawRoundRect(dst, 6f, 6f, bgPaint)
                    // Center-fit photo inside cell preserving aspect ratio
                    val srcW = bmp.width.toFloat().coerceAtLeast(1f)
                    val srcH = bmp.height.toFloat().coerceAtLeast(1f)
                    val scale = min((cellW - 4f) / srcW, (cellH - 4f) / srcH)
                    val drawW = srcW * scale
                    val drawH = srcH * scale
                    val imgLeft = dst.left + (cellW - drawW) / 2f
                    val imgTop = dst.top + (cellH - drawH) / 2f
                    canvas!!.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(imgLeft, imgTop, imgLeft + drawW, imgTop + drawH), imgPaint)
                    canvas!!.drawRoundRect(dst, 6f, 6f, framePaint)
                    drawTextAligned(canvas!!, "$captionPrefix ${idx + col + 1}", mutedPaint, cellW.toInt(), dst.left, y + cellH + 2f, Layout.Alignment.ALIGN_CENTER)
                }
                y += cellH + 20f
                idx += rowCount
            }
        }

        fun divider() {
            ensureSpace(10f)
            canvas!!.drawLine(MARGIN_X, y + 3f, PAGE_WIDTH - MARGIN_X, y + 3f, dividerPaint)
            y += 9f
        }

        fun finish() {
            page?.let {
                doc.finishPage(it)
                page = null
            }
        }

        private fun measureHeight(text: String, paint: TextPaint, width: Int): Float {
            if (text.isEmpty()) return 0f
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.14f)
                .build()
            return layout.height.toFloat()
        }
    }
}
