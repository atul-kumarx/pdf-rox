package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withTranslation
import java.io.File
import java.io.FileOutputStream

object BuiltInManualGenerator {

    private const val DIR_NAME = "built_in_docs"
    const val MANUAL_FILE_NAME = "PDF_Rox_User_Manual.pdf"
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN * 2).toInt()

    private val COLOR_BG_DARK = Color.parseColor("#0B1120")
    private val COLOR_CYAN = Color.parseColor("#06B6D4")
    private val COLOR_CYAN_DARK = Color.parseColor("#0E7490")
    private val COLOR_TEXT_PRIMARY = Color.parseColor("#0F172A")
    private val COLOR_TEXT_SECONDARY = Color.parseColor("#475569")
    private val COLOR_CARD_BG = Color.parseColor("#F1F5F9")
    private val COLOR_CARD_BORDER = Color.parseColor("#CBD5E1")
    private val COLOR_ACCENT_SOFT = Color.parseColor("#ECFEFF")

    fun getManualFile(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return File(dir, MANUAL_FILE_NAME)
    }

    fun isBuiltInManualPath(filePath: String): Boolean {
        return filePath.contains(DIR_NAME) || filePath.endsWith(MANUAL_FILE_NAME)
    }

    fun ensureManualExists(context: Context, forceRecreate: Boolean = false): File {
        val targetFile = getManualFile(context)
        if (!forceRecreate && targetFile.exists() && targetFile.length() > 1024L) {
            return targetFile
        }

        val document = PdfDocument()
        try {
            drawPage1(document)
            drawPage2(document)
            drawPage3(document)

            FileOutputStream(targetFile).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
        return targetFile
    }

    private fun drawPage1(document: PdfDocument) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawColor(Color.WHITE)

        // Hero Banner
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG_DARK }
        canvas.drawRoundRect(
            RectF(MARGIN, 36f, PAGE_WIDTH - MARGIN, 178f),
            16f,
            16f,
            bannerPaint
        )

        val accentBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CYAN }
        canvas.drawRoundRect(
            RectF(MARGIN + 18f, 56f, MARGIN + 24f, 158f),
            3f,
            3f,
            accentBarPaint
        )

        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CYAN
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("OFFICIAL USER MANUAL", MARGIN + 36f, 70f, badgePaint)

        val heroTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("PDF Rox", MARGIN + 36f, 106f, heroTitlePaint)

        val heroSubtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("Your PDFs. All in One Place.", MARGIN + 36f, 130f, heroSubtitlePaint)

        val devTagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 10.5f
        }
        canvas.drawText("Developed by Atul Kumar  •  Offline-First & Private", MARGIN + 36f, 154f, devTagPaint)

        var y = 204f

        // About Section
        y = drawSectionHeading(canvas, "Welcome to PDF Rox", y)
        y = drawParagraph(
            canvas,
            "PDF Rox is a fast, clean, and private PDF file management application built to make reading and organizing PDF documents effortless. Instead of searching through multiple folders across your phone, PDF Rox brings all your PDF documents together into one streamlined workspace.",
            y
        )
        y += 14f

        // Core Features Card
        y = drawSectionHeading(canvas, "Core Features", y)
        val features = listOf(
            "All PDFs in One Place" to "Automatically discovers PDF files across Downloads, Documents, and device folders.",
            "Favourite Documents" to "Star important PDFs for one-tap access in the Favorites tab.",
            "Instant Rename" to "Keep your library tidy by renaming PDF files directly from the document menu.",
            "Smooth PDF Reader" to "Crisp page rendering with pinch-to-zoom, jump-to-page, and Dark / Sepia modes.",
            "File Details" to "Inspect exact file size, page count, modified date, and storage path anytime.",
            "Safe Delete & Share" to "Remove unwanted files or share documents seamlessly with other apps."
        )

        features.forEach { (title, desc) ->
            y = drawFeatureRow(canvas, title, desc, y)
        }

        drawFooter(canvas, pageNumber = 1, totalPages = 3)
        document.finishPage(page)
    }

    private fun drawPage2(document: PdfDocument) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawColor(Color.WHITE)
        drawTopMiniHeader(canvas, "PDF Rox User Manual", "Quick Start & Reader Controls")

        var y = 92f
        y = drawSectionHeading(canvas, "1. Getting Started", y)

        val steps = listOf(
            "Step 1 — Grant Storage Access: Allow file access on launch so PDF Rox can scan Downloads, Documents, and internal folders.",
            "Step 2 — Browse & Filter: Use the Home dashboard for Recently Opened files, or open the Library tab to filter by All Files, Large (>2 MB), or Recently Added.",
            "Step 3 — Search & Sort: Type any filename or folder name in the search bar, and sort by Date, Name, Size, or Recent.",
            "Step 4 — Manage Files: Tap the 3-dot menu on any PDF card to Open, Favourite, Share, Rename, view File Details, or Delete."
        )
        steps.forEach { step ->
            y = drawBulletItem(canvas, step, y)
        }

        y += 12f
        y = drawSectionHeading(canvas, "2. Built-In PDF Reader Controls", y)

        val readerControls = listOf(
            "Pinch-to-Zoom & Pan: Use two fingers to zoom smoothly up to 3.5x and pan around diagrams or fine text.",
            "Reading Modes: Tap the book icon in the top bar to switch between Normal, Dark Invert, Sepia, and High Contrast modes.",
            "In-Document Search: Tap the search icon inside the reader to locate keywords and jump between matches.",
            "Jump to Page: Tap the page pill at the bottom (e.g., 1 / 3) to jump straight to any page number.",
            "Fullscreen Mode: Tap anywhere on a page or tap the fullscreen button to hide toolbars for distraction-free reading.",
            "Auto-Resume: PDF Rox remembers your last read page so you can pick up right where you left off."
        )
        readerControls.forEach { control ->
            y = drawBulletItem(canvas, control, y)
        }

        y += 12f
        // Privacy Box
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ACCENT_SOFT }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CYAN
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val boxRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 92f)
        canvas.drawRoundRect(boxRect, 12f, 12f, boxPaint)
        canvas.drawRoundRect(boxRect, 12f, 12f, borderPaint)

        val boxTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CYAN_DARK
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("100% Offline & Privacy-First", MARGIN + 16f, y + 26f, boxTitlePaint)

        drawParagraphAt(
            canvas,
            "Your PDF files stay strictly on your device. PDF Rox works completely offline and never uploads, tracks, or shares your personal documents with any external server.",
            MARGIN + 16f,
            y + 36f,
            (CONTENT_WIDTH - 32).coerceAtLeast(100),
            COLOR_TEXT_PRIMARY,
            11f
        )

        drawFooter(canvas, pageNumber = 2, totalPages = 3)
        document.finishPage(page)
    }

    private fun drawPage3(document: PdfDocument) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 3).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawColor(Color.WHITE)
        drawTopMiniHeader(canvas, "PDF Rox User Manual", "Tips, Support & Developer")

        var y = 92f
        y = drawSectionHeading(canvas, "3. Helpful Tips & Troubleshooting", y)

        val tips = listOf(
            "Swipe Navigation: Swipe left or right anywhere across Home, Library, Favorites, and Settings for fast navigation.",
            "Missing a New PDF? Tap 'Scan Device for PDFs' on Home or the refresh button in the top-right corner.",
            "Open External PDFs: Tap any PDF in WhatsApp, Files, or Gmail and choose 'PDF Rox' to open and index it instantly.",
            "Re-open This Manual Anytime: Go to Settings -> Open User Manual (PDF) to view this guide whenever you need."
        )
        tips.forEach { tip ->
            y = drawBulletItem(canvas, tip, y)
        }

        y += 14f
        y = drawSectionHeading(canvas, "4. Application Overview", y)

        val infoCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG }
        val infoBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val infoRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 120f)
        canvas.drawRoundRect(infoRect, 12f, 12f, infoCardPaint)
        canvas.drawRoundRect(infoRect, 12f, 12f, infoBorderPaint)

        val metaRows = listOf(
            "App Name:" to "PDF Rox",
            "Category:" to "Productivity / PDF Management",
            "Platform:" to "Android",
            "Purpose:" to "Manage your PDFs in one place"
        )
        var metaY = y + 26f
        val keyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 11.5f
        }
        metaRows.forEach { (k, v) ->
            canvas.drawText(k, MARGIN + 16f, metaY, keyPaint)
            canvas.drawText(v, MARGIN + 110f, metaY, valPaint)
            metaY += 24f
        }

        y += 142f
        y = drawSectionHeading(canvas, "5. Developer & Links", y)

        val devCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG_DARK }
        val devRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 150f)
        canvas.drawRoundRect(devRect, 14f, 14f, devCardPaint)

        val devTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CYAN
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val devSub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val devLine = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 11f
        }

        canvas.drawText("Atul Kumar", MARGIN + 18f, y + 32f, devTitle)
        canvas.drawText("Cyber Awareness Team  •  Learn • Secure • Defend", MARGIN + 18f, y + 54f, devSub)
        canvas.drawText("GitHub: https://github.com/atul-kumarx", MARGIN + 18f, y + 82f, devLine)
        canvas.drawText("YouTube: https://www.youtube.com/@Cyberawareness09", MARGIN + 18f, y + 102f, devLine)
        canvas.drawText("Instagram: @cyber_awareness_09", MARGIN + 18f, y + 122f, devLine)
        canvas.drawText("Email: CyberAwarenessxofficial@gmail.com", MARGIN + 18f, y + 140f, devLine)

        drawFooter(canvas, pageNumber = 3, totalPages = 3)
        document.finishPage(page)
    }

    private fun drawTopMiniHeader(canvas: Canvas, title: String, subtitle: String) {
        val linePaint = Paint().apply {
            color = COLOR_CARD_BORDER
            strokeWidth = 1f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CYAN_DARK
            textSize = 11f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(title, MARGIN, 48f, titlePaint)
        canvas.drawText(subtitle, PAGE_WIDTH - MARGIN, 48f, subPaint)
        canvas.drawLine(MARGIN, 60f, PAGE_WIDTH - MARGIN, 60f, linePaint)
    }

    private fun drawSectionHeading(canvas: Canvas, title: String, startY: Float): Float {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, MARGIN, startY + 14f, paint)
        val underlinePaint = Paint().apply {
            color = COLOR_CYAN
            strokeWidth = 2.5f
        }
        canvas.drawLine(MARGIN, startY + 21f, MARGIN + 48f, startY + 21f, underlinePaint)
        return startY + 34f
    }

    private fun drawParagraph(canvas: Canvas, text: String, startY: Float): Float {
        return drawParagraphAt(canvas, text, MARGIN, startY, CONTENT_WIDTH, COLOR_TEXT_SECONDARY, 11.5f) + 6f
    }

    private fun drawParagraphAt(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Int,
        textColor: Int,
        sizeSp: Float
    ): Float {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = sizeSp
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(3f, 1.15f)
            .build()
        canvas.withTranslation(x, y) {
            layout.draw(this)
        }
        return y + layout.height
    }

    private fun drawFeatureRow(canvas: Canvas, title: String, desc: String, startY: Float): Float {
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val boxHeight = 56f
        val rect = RectF(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + boxHeight)
        canvas.drawRoundRect(rect, 10f, 10f, cardPaint)
        canvas.drawRoundRect(rect, 10f, 10f, borderPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CYAN }
        canvas.drawCircle(MARGIN + 16f, startY + 20f, 4.5f, dotPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, MARGIN + 28f, startY + 23f, titlePaint)

        drawParagraphAt(
            canvas,
            desc,
            MARGIN + 28f,
            startY + 28f,
            CONTENT_WIDTH - 42,
            COLOR_TEXT_SECONDARY,
            10f
        )

        return startY + boxHeight + 8f
    }

    private fun drawBulletItem(canvas: Canvas, text: String, startY: Float): Float {
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CYAN }
        canvas.drawCircle(MARGIN + 6f, startY + 7f, 3f, dotPaint)
        val endY = drawParagraphAt(
            canvas,
            text,
            MARGIN + 18f,
            startY,
            CONTENT_WIDTH - 18,
            COLOR_TEXT_SECONDARY,
            11f
        )
        return endY + 8f
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, totalPages: Int) {
        val linePaint = Paint().apply {
            color = COLOR_CARD_BORDER
            strokeWidth = 1f
        }
        val footerY = PAGE_HEIGHT - 36f
        canvas.drawLine(MARGIN, footerY - 12f, PAGE_WIDTH - MARGIN, footerY - 12f, linePaint)

        val leftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 9.5f
        }
        val rightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("PDF Rox — Manage your PDFs in one place.", MARGIN, footerY + 4f, leftPaint)
        canvas.drawText("Page $pageNumber of $totalPages", PAGE_WIDTH - MARGIN, footerY + 4f, rightPaint)
    }
}
