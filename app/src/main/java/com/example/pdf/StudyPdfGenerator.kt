package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.PdfExportConfig
import com.example.data.PdfPackageMode
import com.example.data.StudyChapter
import com.example.data.StudyDateUtils
import java.io.File
import java.io.FileOutputStream

data class GeneratedPdfResult(
    val file: File,
    val fileName: String,
    val pageCount: Int
)

object StudyPdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 40f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - 80)

    private val purplePrimary = Color.parseColor("#5B35B5")
    private val purpleDark = Color.parseColor("#281554")
    private val lavenderSoft = Color.parseColor("#F3EEFF")
    private val borderColor = Color.parseColor("#D9CCF8")
    private val textMain = Color.parseColor("#1F1638")
    private val textMuted = Color.parseColor("#6B6380")
    private val greenCorrect = Color.parseColor("#1E9E63")

    fun generateStudyPackagePdf(
        context: Context,
        chapter: StudyChapter,
        studentName: String,
        config: PdfExportConfig
    ): GeneratedPdfResult {
        val pdfDocument = PdfDocument()
        var pageNumber = 0
        lateinit var currentPage: PdfDocument.Page
        lateinit var canvas: Canvas
        var y = 0f

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 9f
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = purplePrimary
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMain
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMain
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val answerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = greenCorrect
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        fun finishCurrentPage() {
            val linePaint = Paint().apply {
                color = borderColor
                strokeWidth = 1f
            }
            canvas.drawLine(MARGIN_H, PAGE_HEIGHT - 36f, PAGE_WIDTH - MARGIN_H, PAGE_HEIGHT - 36f, linePaint)
            canvas.drawText(
                "Doctors Study App  •  Study Smart. Stay Consistent. Become a Doctor.",
                MARGIN_H,
                PAGE_HEIGHT - 20f,
                footerPaint
            )
            val pageLabel = "Page $pageNumber"
            val labelW = footerPaint.measureText(pageLabel)
            canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN_H - labelW, PAGE_HEIGHT - 20f, footerPaint)
            pdfDocument.finishPage(currentPage)
        }

        fun startNewPage(isFirst: Boolean = false) {
            if (pageNumber > 0) finishCurrentPage()
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            currentPage = pdfDocument.startPage(pageInfo)
            canvas = currentPage.canvas
            canvas.drawColor(Color.WHITE)

            if (isFirst) {
                // Branded Header Banner
                val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = purplePrimary }
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, bannerPaint)

                val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 20f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val taglinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E6DCFF")
                    textSize = 10.5f
                }
                canvas.drawText("Doctors Study App", MARGIN_H, 42f, brandPaint)
                canvas.drawText("Study Smart. Stay Consistent. Become a Doctor.", MARGIN_H, 62f, taglinePaint)
                canvas.drawText(config.packageMode.label.uppercase(), MARGIN_H, 80f, taglinePaint)

                // Metadata Card
                val cardTop = 110f
                val cardBottom = 186f
                val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lavenderSoft }
                val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColor
                    style = Paint.Style.STROKE
                    strokeWidth = 1.2f
                }
                val rect = RectF(MARGIN_H, cardTop, PAGE_WIDTH - MARGIN_H, cardBottom)
                canvas.drawRoundRect(rect, 10f, 10f, cardBg)
                canvas.drawRoundRect(rect, 10f, 10f, cardStroke)

                val metaTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = purpleDark
                    textSize = 14f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(chapter.title.take(58), MARGIN_H + 14f, cardTop + 26f, metaTitle)

                val metaInfo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textMuted
                    textSize = 10f
                }
                val studentPart = if (config.includeStudentName && studentName.isNotBlank()) {
                    "Student: $studentName   |   "
                } else ""
                canvas.drawText(
                    "${studentPart}Subject: ${chapter.subject}   |   Date: ${StudyDateUtils.formatDisplayDate()}",
                    MARGIN_H + 14f,
                    cardTop + 48f,
                    metaInfo
                )
                canvas.drawText(
                    "Difficulty: ${config.difficultyFilter}   |   MCQs: ${chapter.mcqs.size}   |   Q&As: ${chapter.qaItems.size}",
                    MARGIN_H + 14f,
                    cardTop + 66f,
                    metaInfo
                )
                y = cardBottom + 22f
            } else {
                // Compact continuation header
                val smallHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textMuted
                    textSize = 9.5f
                }
                canvas.drawText("${chapter.subject} — ${chapter.title}", MARGIN_H, 28f, smallHeader)
                val divider = Paint().apply { color = borderColor; strokeWidth = 1f }
                canvas.drawLine(MARGIN_H, 36f, PAGE_WIDTH - MARGIN_H, 36f, divider)
                y = 54f
            }
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - 54f) {
                startNewPage(false)
            }
        }

        fun drawWrappedText(
            text: String,
            paint: TextPaint,
            indent: Float = 0f,
            spacingAfter: Float = 6f
        ) {
            val width = (CONTENT_WIDTH - indent).toInt().coerceAtLeast(100)
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2.5f, 1f)
                .build()
            ensureSpace(layout.height.toFloat() + spacingAfter)
            canvas.save()
            canvas.translate(MARGIN_H + indent, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + spacingAfter
        }

        fun drawSectionHeader(title: String) {
            ensureSpace(34f)
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = purplePrimary }
            canvas.drawRoundRect(RectF(MARGIN_H, y + 2f, MARGIN_H + 4f, y + 18f), 2f, 2f, accentPaint)
            canvas.drawText(title, MARGIN_H + 12f, y + 15f, sectionTitlePaint)
            y += 26f
        }

        startNewPage(true)

        // 1. Important Chapter Points
        val showPoints = config.includeImportantPoints &&
            (config.packageMode == PdfPackageMode.COMPLETE) &&
            chapter.importantPoints.isNotEmpty()
        if (showPoints) {
            drawSectionHeader("Important Chapter Points")
            chapter.importantPoints.forEach { point ->
                drawWrappedText("•  $point", bodyPaint, indent = 6f, spacingAfter = 5f)
            }
            y += 10f
        }

        // 2. MCQs Section
        val showMcqs = config.packageMode != PdfPackageMode.QA_ONLY
        val filteredMcqs = chapter.mcqs.filter { mcq ->
            config.difficultyFilter == "ALL" || mcq.difficulty.equals(config.difficultyFilter, ignoreCase = true)
        }.take(config.maxQuestions.coerceAtLeast(1))

        if (showMcqs && filteredMcqs.isNotEmpty()) {
            drawSectionHeader("Multiple Choice Questions (${filteredMcqs.size})")
            val letters = listOf("A", "B", "C", "D")
            filteredMcqs.forEachIndexed { idx, mcq ->
                ensureSpace(88f)
                drawWrappedText(
                    "${idx + 1}. ${mcq.question}  [${mcq.difficulty}]",
                    bodyBoldPaint,
                    spacingAfter = 4f
                )
                mcq.options.forEachIndexed { optIdx, optText ->
                    val prefix = letters.getOrElse(optIdx) { "${optIdx + 1}" }
                    drawWrappedText("$prefix)  $optText", bodyPaint, indent = 16f, spacingAfter = 3f)
                }
                y += 6f
            }

            if (config.includeAnswers) {
                y += 6f
                drawSectionHeader("MCQ Answer Key${if (config.includeExplanations) " & Explanations" else ""}")
                filteredMcqs.forEachIndexed { idx, mcq ->
                    val ansLetter = letters.getOrElse(mcq.correctIndex.toInt()) { "A" }
                    val ansText = mcq.options.getOrElse(mcq.correctIndex.toInt()) { "" }
                    drawWrappedText(
                        "Q${idx + 1}: $ansLetter — $ansText",
                        answerPaint,
                        indent = 6f,
                        spacingAfter = if (config.includeExplanations && mcq.explanation.isNotBlank()) 2f else 6f
                    )
                    if (config.includeExplanations && mcq.explanation.isNotBlank()) {
                        drawWrappedText(
                            "Explanation: ${mcq.explanation}",
                            mutedPaint,
                            indent = 16f,
                            spacingAfter = 8f
                        )
                    }
                }
                y += 10f
            }
        }

        // 3. Questions & Answers Section
        val showQa = config.packageMode != PdfPackageMode.MCQS_ONLY && chapter.qaItems.isNotEmpty()
        if (showQa) {
            val shortItems = chapter.qaItems.filter { it.category in listOf("SHORT", "DEFINITION", "CONCEPTUAL") }
            val longItems = chapter.qaItems.filter { it.category == "LONG" }

            if (shortItems.isNotEmpty()) {
                drawSectionHeader("Short, Definition & Conceptual Questions")
                shortItems.forEachIndexed { idx, qa ->
                    ensureSpace(56f)
                    drawWrappedText("Q${idx + 1} [${qa.category}]: ${qa.question}", bodyBoldPaint, spacingAfter = 3f)
                    if (config.includeAnswers) {
                        drawWrappedText("Ans: ${qa.answer}", bodyPaint, indent = 10f, spacingAfter = 9f)
                    } else {
                        y += 10f
                    }
                }
                y += 8f
            }

            if (longItems.isNotEmpty()) {
                drawSectionHeader("Long & Detailed Questions")
                longItems.forEachIndexed { idx, qa ->
                    ensureSpace(64f)
                    drawWrappedText("Q${idx + 1}: ${qa.question}", bodyBoldPaint, spacingAfter = 3f)
                    if (config.includeAnswers) {
                        drawWrappedText("Ans: ${qa.answer}", bodyPaint, indent = 10f, spacingAfter = 10f)
                    } else {
                        y += 12f
                    }
                }
                y += 8f
            }
        }

        // 4. Chapter Summary & Revision Notes
        val showSummary = config.includeSummary && config.packageMode == PdfPackageMode.COMPLETE
        if (showSummary && chapter.chapterSummary.isNotBlank()) {
            drawSectionHeader("Chapter Summary")
            drawWrappedText(chapter.chapterSummary, bodyPaint, indent = 4f, spacingAfter = 12f)
        }
        if (showSummary && chapter.revisionNotes.isNotBlank()) {
            drawSectionHeader("Important Revision Notes")
            drawWrappedText(chapter.revisionNotes, bodyPaint, indent = 4f, spacingAfter = 12f)
        }

        finishCurrentPage()

        val pdfDir = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }
        val safeBase = chapter.title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(36).ifBlank { "chapter" }
        val fileName = "DoctorsStudy_${safeBase}_${System.currentTimeMillis() % 100000}.pdf"
        val outFile = File(pdfDir, fileName)
        FileOutputStream(outFile).use { fos ->
            pdfDocument.writeTo(fos)
        }
        pdfDocument.close()

        return GeneratedPdfResult(
            file = outFile,
            fileName = fileName,
            pageCount = pageNumber
        )
    }

    fun renderPdfFileToBitmaps(file: File, maxPages: Int = 6): List<Bitmap> {
        if (!file.exists()) return emptyList()
        val bitmaps = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = minOf(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val scale = 2
                        val bmp = Bitmap.createBitmap(
                            page.width * scale,
                            page.height * scale,
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bmp)
                    }
                }
            }
        }
        return bitmaps
    }

    fun extractBitmapsFromPdfUri(context: Context, uri: Uri, maxPages: Int = 6): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = minOf(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val targetWidth = 1080
                        val ratio = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * ratio).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bmp)
                    }
                }
            }
        }
        return bitmaps
    }
}
