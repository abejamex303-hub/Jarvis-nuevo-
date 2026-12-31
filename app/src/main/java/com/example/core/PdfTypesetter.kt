package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TypesetResult(
    val file: File,
    val pageCount: Int,
    val chapterStartPages: Map<String, Int>,
)

/**
 * Automatic professional PDF typesetting engine.
 * Performs a real two-pass layout so the Table of Contents shows exact page numbers.
 */
object PdfTypesetter {

    private sealed interface Block {
        data class SubHeading(val text: String) : Block
        data class Bullet(val text: String) : Block
        data class Numbered(val marker: String, val text: String) : Block
        data class Callout(val isWarning: Boolean, val label: String, val text: String) : Block
        data class Paragraph(val text: String) : Block
    }

    private fun parseBlocks(raw: String, includeCallouts: Boolean): List<Block> {
        val blocks = mutableListOf<Block>()
        val paraBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paraBuffer.isNotEmpty()) {
                blocks.add(Block.Paragraph(paraBuffer.joinToString(" ")))
                paraBuffer.clear()
            }
        }

        val numberedRegex = Regex("^(\\d+[.)])\\s+(.+)$")
        for (rawLine in raw.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                flushParagraph()
                continue
            }
            when {
                line.startsWith("## ") || line.startsWith("### ") -> {
                    flushParagraph()
                    blocks.add(Block.SubHeading(line.trimStart('#').trim()))
                }
                line.startsWith("> ") -> {
                    flushParagraph()
                    val clean = line.removePrefix("> ").trim()
                    val upper = clean.uppercase(Locale.ROOT)
                    if (includeCallouts && (upper.startsWith("IMPORTANTE:") || upper.startsWith("ADVERTENCIA:") || upper.startsWith("PRECAUCIÓN:") || upper.startsWith("PRECAUCION:"))) {
                        val content = clean.substringAfter(":").trim()
                        blocks.add(Block.Callout(true, "IMPORTANTE", content))
                    } else if (includeCallouts && (upper.startsWith("TIP:") || upper.startsWith("CONSEJO:") || upper.startsWith("NOTA:"))) {
                        val content = clean.substringAfter(":").trim()
                        blocks.add(Block.Callout(false, "CONSEJO PRÁCTICO", content))
                    } else {
                        blocks.add(Block.Callout(false, "NOTA EDITORIAL", clean))
                    }
                }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") -> {
                    flushParagraph()
                    blocks.add(Block.Bullet(line.substring(2).trim()))
                }
                numberedRegex.matches(line) -> {
                    flushParagraph()
                    val m = numberedRegex.matchEntire(line)!!
                    blocks.add(Block.Numbered(m.groupValues[1], m.groupValues[2].trim()))
                }
                else -> {
                    paraBuffer.add(line)
                }
            }
        }
        flushParagraph()
        return blocks
    }

    private fun stripInlineMarkdown(text: String): String =
        text.replace("**", "").replace("__", "").replace("`", "")

    fun generate(context: Context, manual: ManualProject): TypesetResult {
        val options = manual.layout
        val preset = options.preset
        val pageW = options.pageSize.widthPt
        val pageH = options.pageSize.heightPt
        val marginX = 48f
        val marginTop = 62f
        val marginBottom = 56f
        val contentW = pageW - marginX * 2f

        val pageBg = preset.pageBgHex.toInt()
        val coverBg = preset.coverBgHex.toInt()
        val primary = preset.primaryHex.toInt()
        val accent = preset.accentHex.toInt()
        val ink = preset.inkHex.toInt()
        val muted = preset.mutedHex.toInt()
        val tipBg = preset.tipBgHex.toInt()
        val warnBg = preset.warnBgHex.toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6E0F2.toInt()
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val chapterLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 9.5f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val chapterTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHeadingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 10.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 10.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val calloutTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary
            textSize = 9f
            letterSpacing = 0.1f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // First pass: measure exact starting pages for TOC entries
        val startPages = mutableMapOf<String, Int>()
        var simulatedPage = 0
        if (options.includeCover) simulatedPage += 1
        val tocPageCount = if (options.includeToc) {
            val totalEntries = manual.chapters.size +
                (if (options.includeEditorialSummary) 1 else 0) +
                (if (options.includeSources && manual.sources.isNotEmpty()) 1 else 0)
            ((totalEntries + 15) / 16).coerceAtLeast(1)
        } else 0
        simulatedPage += tocPageCount

        fun measureChapterPages(chapter: ManualChapter, idx: Int): Int {
            var pages = 1
            var y = marginTop
            // Chapter header height
            val titleLines = BookText.wrap(chapter.title.ifBlank { "Capítulo ${idx + 1}" }, contentW) {
                chapterTitlePaint.measureText(it)
            }
            y += 18f + titleLines.size * 25f + 16f
            if (chapter.objective.isNotBlank()) {
                val objLines = BookText.wrap("Objetivo: ${chapter.objective}", contentW - 16f) {
                    metaPaint.measureText(it)
                }
                y += objLines.size * 13f + 18f
            }
            if (options.includeChapterImages && !chapter.imagePath.isNullOrBlank() && File(chapter.imagePath).exists()) {
                val imgH = (contentW * 9f / 16f).coerceAtMost(215f)
                y += imgH + 26f
            }
            val blocks = parseBlocks(chapter.body, options.includeCallouts)
            for (block in blocks) {
                val needed = when (block) {
                    is Block.SubHeading -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW) { subHeadingPaint.measureText(it) }
                        12f + lines.size * 17f + 6f
                    }
                    is Block.Bullet -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW - 18f) { bodyPaint.measureText(it) }
                        lines.size * 15.2f + 4f
                    }
                    is Block.Numbered -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW - 22f) { bodyPaint.measureText(it) }
                        lines.size * 15.2f + 5f
                    }
                    is Block.Callout -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW - 28f) { bodyPaint.measureText(it) }
                        24f + lines.size * 14.8f + 16f
                    }
                    is Block.Paragraph -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW) { bodyPaint.measureText(it) }
                        lines.size * 15.4f + 8f
                    }
                }
                if (y + needed > pageH - marginBottom) {
                    pages++
                    y = marginTop + needed
                } else {
                    y += needed
                }
            }
            return pages
        }

        manual.chapters.forEachIndexed { idx, ch ->
            simulatedPage += 1
            startPages[ch.id] = simulatedPage
            val extra = measureChapterPages(ch, idx) - 1
            simulatedPage += extra
        }
        val summaryStartPage = if (options.includeEditorialSummary) {
            simulatedPage += 1
            simulatedPage
        } else null
        val sourcesStartPage = if (options.includeSources && manual.sources.isNotEmpty()) {
            simulatedPage += 1
            simulatedPage
        } else null
        val estimatedTotalPages = simulatedPage.coerceAtLeast(1)

        // Second pass: draw real PDF
        val pdf = PdfDocument()
        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = marginTop
        var activeHeaderSection = manual.displayTitle

        fun finishCurrentPage() {
            val active = page ?: return
            val c = canvas ?: return
            // Footer line & page number
            shapePaint.color = muted
            shapePaint.alpha = 70
            shapePaint.strokeWidth = 0.6f
            c.drawLine(marginX, pageH - 36f, pageW - marginX, pageH - 36f, shapePaint)
            shapePaint.alpha = 255
            metaPaint.color = muted
            c.drawText("JARVIS 4.0 · Edición automática", marginX, pageH - 22f, metaPaint)
            val footerNum = "Página $pageNumber de $estimatedTotalPages"
            c.drawText(footerNum, pageW - marginX - metaPaint.measureText(footerNum), pageH - 22f, metaPaint)
            pdf.finishPage(active)
            page = null
            canvas = null
        }

        fun beginContentPage(sectionHeader: String) {
            pageNumber++
            activeHeaderSection = sectionHeader
            val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
            val newPage = pdf.startPage(info)
            page = newPage
            val c = newPage.canvas
            canvas = c

            // Page background
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = pageBg
            c.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), shapePaint)

            // Subtle top accent bar
            shapePaint.color = accent
            c.drawRect(0f, 0f, pageW.toFloat(), 4f, shapePaint)

            // Running header
            metaPaint.color = muted
            val leftHeader = manual.displayTitle.take(40)
            c.drawText(leftHeader, marginX, 32f, metaPaint)
            val rightHeader = sectionHeader.take(36)
            c.drawText(rightHeader, pageW - marginX - metaPaint.measureText(rightHeader), 32f, metaPaint)
            shapePaint.color = muted
            shapePaint.alpha = 65
            shapePaint.strokeWidth = 0.6f
            c.drawLine(marginX, 40f, pageW - marginX, 40f, shapePaint)
            shapePaint.alpha = 255
            y = marginTop
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageH - marginBottom) {
                finishCurrentPage()
                beginContentPage(activeHeaderSection)
            }
        }

        // 1. COVER PAGE
        if (options.includeCover) {
            pageNumber++
            val coverPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
            val c = coverPage.canvas
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = coverBg
            c.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), shapePaint)

            // Geometric accent side strip & decorative rings
            shapePaint.color = accent
            c.drawRect(0f, 0f, 18f, pageH.toFloat(), shapePaint)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 1.4f
            shapePaint.alpha = 55
            c.drawCircle(pageW - 85f, 140f, 130f, shapePaint)
            c.drawCircle(pageW - 85f, 140f, 82f, shapePaint)
            shapePaint.alpha = 255
            shapePaint.style = Paint.Style.FILL

            // Category pill
            val pillRect = RectF(58f, 118f, 232f, 144f)
            shapePaint.color = accent
            c.drawRoundRect(pillRect, 12f, 12f, shapePaint)
            val pillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 9.5f
                letterSpacing = 0.14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            c.drawText("MANUAL PRÁCTICO", 74f, 135f, pillPaint)

            // Main Title
            var cy = 225f
            val titleLines = BookText.wrap(manual.displayTitle, pageW - 116f) { titlePaint.measureText(it) }
            titleLines.take(5).forEach { line ->
                c.drawText(line, 58f, cy, titlePaint)
                cy += 36f
            }

            // Accent divider
            cy += 12f
            shapePaint.color = accent
            c.drawRect(58f, cy, 148f, cy + 4f, shapePaint)
            cy += 32f

            // Subtitle
            val subText = manual.subtitle.ifBlank { manual.researchSummary.lineSequence().firstOrNull()?.take(180).orEmpty() }
            if (subText.isNotBlank()) {
                val subLines = BookText.wrap(subText, pageW - 126f) { subtitlePaint.measureText(it) }
                subLines.take(5).forEach { line ->
                    c.drawText(line, 58f, cy, subtitlePaint)
                    cy += 20f
                }
            }

            // Bottom metadata block
            val dateStr = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-MX")).format(Date())
            val coverMeta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD9D0E8.toInt()
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val metaY = pageH - 135f
            shapePaint.color = 0xFFFFFFFF.toInt()
            shapePaint.alpha = 40
            c.drawLine(58f, metaY - 22f, pageW - 58f, metaY - 22f, shapePaint)
            shapePaint.alpha = 255

            if (manual.author.isNotBlank()) {
                c.drawText("Autoría: ${manual.author}", 58f, metaY, coverMeta)
            }
            c.drawText("Dirigido a: ${manual.audience}", 58f, metaY + 18f, coverMeta)
            c.drawText("Idioma: ${manual.language} · $dateStr", 58f, metaY + 36f, coverMeta)
            c.drawText(
                "${manual.chapters.size} capítulos · ${manual.totalWords} palabras aprox. · ${preset.label}",
                58f,
                metaY + 56f,
                coverMeta,
            )
            pdf.finishPage(coverPage)
        }

        // 2. TABLE OF CONTENTS
        if (options.includeToc) {
            beginContentPage("Tabla de Contenidos")
            val c = canvas!!
            c.drawText("ÍNDICE", marginX, y, chapterLabelPaint)
            y += 22f
            c.drawText("Tabla de Contenidos", marginX, y, chapterTitlePaint)
            y += 14f
            shapePaint.color = accent
            c.drawRect(marginX, y, marginX + 54f, y + 3f, shapePaint)
            y += 28f

            val tocEntries = mutableListOf<Pair<String, Int>>()
            manual.chapters.forEachIndexed { idx, ch ->
                tocEntries.add("${idx + 1}.  ${ch.title.ifBlank { "Capítulo ${idx + 1}" }}" to (startPages[ch.id] ?: 1))
            }
            summaryStartPage?.let { tocEntries.add("Control Editorial y Revisión" to it) }
            sourcesStartPage?.let { tocEntries.add("Fuentes y Referencias" to it) }

            tocEntries.forEach { (label, pg) ->
                ensureSpace(28f)
                val activeCanvas = canvas!!
                val pgText = pg.toString()
                val pgWidth = boldBodyPaint.measureText(pgText)
                val wrapped = BookText.wrap(label, contentW - pgWidth - 36f) { bodyPaint.measureText(it) }
                wrapped.forEachIndexed { li, line ->
                    activeCanvas.drawText(line, marginX, y, bodyPaint)
                    if (li == wrapped.lastIndex) {
                        val lineW = bodyPaint.measureText(line)
                        val dotStart = marginX + lineW + 8f
                        val dotEnd = pageW - marginX - pgWidth - 8f
                        shapePaint.color = muted
                        shapePaint.alpha = 95
                        var dx = dotStart
                        while (dx < dotEnd) {
                            activeCanvas.drawCircle(dx, y - 3f, 0.7f, shapePaint)
                            dx += 5f
                        }
                        shapePaint.alpha = 255
                        activeCanvas.drawText(pgText, pageW - marginX - pgWidth, y, boldBodyPaint)
                    }
                    y += 18f
                }
                y += 6f
            }
            finishCurrentPage()
        }

        // 3. CHAPTERS
        manual.chapters.forEachIndexed { idx, chapter ->
            val chTitle = chapter.title.ifBlank { "Capítulo ${idx + 1}" }
            beginContentPage("Capítulo ${idx + 1}")
            var c = canvas!!

            c.drawText("CAPÍTULO ${idx + 1} DE ${manual.chapters.size}", marginX, y, chapterLabelPaint)
            y += 22f
            val titleLines = BookText.wrap(chTitle, contentW) { chapterTitlePaint.measureText(it) }
            titleLines.forEach { line ->
                c.drawText(line, marginX, y, chapterTitlePaint)
                y += 25f
            }
            shapePaint.color = accent
            c.drawRect(marginX, y - 8f, marginX + 60f, y - 5f, shapePaint)
            y += 12f

            if (chapter.objective.isNotBlank()) {
                val objLines = BookText.wrap("Objetivo: ${chapter.objective}", contentW - 16f) { metaPaint.measureText(it) }
                val boxH = objLines.size * 13f + 12f
                shapePaint.color = tipBg
                c.drawRoundRect(RectF(marginX, y - 4f, pageW - marginX, y - 4f + boxH), 6f, 6f, shapePaint)
                var oy = y + 10f
                metaPaint.color = primary
                objLines.forEach { line ->
                    c.drawText(line, marginX + 10f, oy, metaPaint)
                    oy += 13f
                }
                metaPaint.color = muted
                y += boxH + 14f
            }

            if (options.includeChapterImages && !chapter.imagePath.isNullOrBlank()) {
                val imgFile = File(chapter.imagePath)
                if (imgFile.exists()) {
                    val bmp = runCatching { BitmapFactory.decodeFile(imgFile.absolutePath) }.getOrNull()
                    if (bmp != null) {
                        val imgH = (contentW * 9f / 16f).coerceAtMost(215f)
                        ensureSpace(imgH + 26f)
                        c = canvas!!
                        val destRect = RectF(marginX, y, marginX + contentW, y + imgH)
                        val clipPath = Path().apply {
                            addRoundRect(destRect, 8f, 8f, Path.Direction.CW)
                        }
                        // Compute center-crop source rect
                        val srcRatio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                        val dstRatio = contentW / imgH
                        val srcRect = if (srcRatio > dstRatio) {
                            val newW = (bmp.height * dstRatio).toInt()
                            val left = ((bmp.width - newW) / 2).coerceAtLeast(0)
                            Rect(left, 0, (left + newW).coerceAtMost(bmp.width), bmp.height)
                        } else {
                            val newH = (bmp.width / dstRatio).toInt()
                            val top = ((bmp.height - newH) / 2).coerceAtLeast(0)
                            Rect(0, top, bmp.width, (top + newH).coerceAtMost(bmp.height))
                        }
                        c.save()
                        c.clipPath(clipPath)
                        c.drawBitmap(bmp, srcRect, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                        c.restore()
                        bmp.recycle()

                        // Subtle frame around the illustration
                        shapePaint.style = Paint.Style.STROKE
                        shapePaint.strokeWidth = 0.9f
                        shapePaint.color = accent
                        shapePaint.alpha = 140
                        c.drawRoundRect(destRect, 8f, 8f, shapePaint)
                        shapePaint.alpha = 255
                        shapePaint.style = Paint.Style.FILL

                        // Caption
                        y += imgH + 12f
                        metaPaint.color = muted
                        val caption = "Figura ${idx + 1} — ${chTitle.take(68)}"
                        c.drawText(caption, marginX, y, metaPaint)
                        y += 14f
                    }
                }
            }

            val blocks = parseBlocks(chapter.body, options.includeCallouts)
            for (block in blocks) {
                when (block) {
                    is Block.SubHeading -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW) { subHeadingPaint.measureText(it) }
                        ensureSpace(12f + lines.size * 17f + 8f)
                        c = canvas!!
                        y += 10f
                        lines.forEach { line ->
                            c.drawText(line, marginX, y, subHeadingPaint)
                            y += 17f
                        }
                        y += 4f
                    }
                    is Block.Bullet -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW - 18f) { bodyPaint.measureText(it) }
                        ensureSpace(lines.size * 15.2f + 4f)
                        c = canvas!!
                        shapePaint.color = accent
                        c.drawCircle(marginX + 6f, y - 3.5f, 2.3f, shapePaint)
                        lines.forEach { line ->
                            c.drawText(line, marginX + 16f, y, bodyPaint)
                            y += 15.2f
                        }
                        y += 3f
                    }
                    is Block.Numbered -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW - 22f) { bodyPaint.measureText(it) }
                        ensureSpace(lines.size * 15.2f + 5f)
                        c = canvas!!
                        boldBodyPaint.color = accent
                        c.drawText(block.marker, marginX, y, boldBodyPaint)
                        boldBodyPaint.color = ink
                        lines.forEach { line ->
                            c.drawText(line, marginX + 20f, y, bodyPaint)
                            y += 15.2f
                        }
                        y += 4f
                    }
                    is Block.Callout -> {
                        val lines = BookText.wrap(stripInlineMarkdown(block.text), contentW - 28f) { bodyPaint.measureText(it) }
                        val boxH = 22f + lines.size * 14.8f + 10f
                        ensureSpace(boxH + 10f)
                        c = canvas!!
                        val top = y - 2f
                        val rect = RectF(marginX, top, pageW - marginX, top + boxH)
                        shapePaint.color = if (block.isWarning) warnBg else tipBg
                        c.drawRoundRect(rect, 7f, 7f, shapePaint)
                        shapePaint.color = if (block.isWarning) 0xFFD96B00.toInt() else accent
                        c.drawRect(marginX, top, marginX + 4f, top + boxH, shapePaint)
                        calloutTitlePaint.color = if (block.isWarning) 0xFF9A4600.toInt() else primary
                        c.drawText(block.label, marginX + 14f, top + 15f, calloutTitlePaint)
                        var by = top + 30f
                        lines.forEach { line ->
                            c.drawText(line, marginX + 14f, by, bodyPaint)
                            by += 14.8f
                        }
                        y = top + boxH + 12f
                    }
                    is Block.Paragraph -> {
                        val clean = stripInlineMarkdown(block.text)
                        val lines = BookText.wrap(clean, contentW) { bodyPaint.measureText(it) }
                        ensureSpace(lines.size * 15.4f + 8f)
                        c = canvas!!
                        lines.forEach { line ->
                            // Highlight [VERIFICAR] inline softly
                            if (line.contains("[VERIFICAR", ignoreCase = true)) {
                                bodyPaint.color = 0xFF9A4600.toInt()
                                c.drawText(line, marginX, y, bodyPaint)
                                bodyPaint.color = ink
                            } else {
                                c.drawText(line, marginX, y, bodyPaint)
                            }
                            y += 15.4f
                        }
                        y += 8f
                    }
                }
            }
            finishCurrentPage()
        }

        // 4. EDITORIAL CONTROL SUMMARY
        if (options.includeEditorialSummary) {
            beginContentPage("Control Editorial")
            val c = canvas!!
            c.drawText("REVISIÓN", marginX, y, chapterLabelPaint)
            y += 22f
            c.drawText("Control Editorial del Manual", marginX, y, chapterTitlePaint)
            y += 14f
            shapePaint.color = accent
            c.drawRect(marginX, y, marginX + 54f, y + 3f, shapePaint)
            y += 26f

            val stats = listOf(
                "Capítulos incluidos: ${manual.chapters.size}",
                "Capítulos aprobados por el autor: ${manual.approvedChapters} de ${manual.chapters.size}",
                "Palabras aproximadas: ${manual.totalWords}",
                "Fuentes registradas: ${manual.sources.size}",
                "Marcas [VERIFICAR] pendientes: ${manual.totalVerifyFlags}",
                "Estilo de maquetación: ${preset.label} (${options.pageSize.label})",
            )
            stats.forEach { line ->
                c.drawText("•  $line", marginX, y, bodyPaint)
                y += 19f
            }
            y += 14f
            val noteText = if (manual.totalVerifyFlags > 0) {
                "Atención: este manual todavía contiene ${manual.totalVerifyFlags} marcas [VERIFICAR]. " +
                    "Se recomienda revisar esos puntos contra fuentes primarias antes de distribuir la versión definitiva."
            } else {
                "No quedaron marcas [VERIFICAR] pendientes en el manuscrito. Se recomienda una lectura final humana " +
                    "de nombres propios, términos locales y datos técnicos antes de publicar."
            }
            BookText.wrap(noteText, contentW) { bodyPaint.measureText(it) }.forEach { line ->
                c.drawText(line, marginX, y, bodyPaint)
                y += 16f
            }
            finishCurrentPage()
        }

        // 5. SOURCES & BIBLIOGRAPHY
        if (options.includeSources && manual.sources.isNotEmpty()) {
            beginContentPage("Fuentes y Referencias")
            var c = canvas!!
            c.drawText("BIBLIOGRAFÍA", marginX, y, chapterLabelPaint)
            y += 22f
            c.drawText("Fuentes y Referencias", marginX, y, chapterTitlePaint)
            y += 14f
            shapePaint.color = accent
            c.drawRect(marginX, y, marginX + 54f, y + 3f, shapePaint)
            y += 26f

            manual.sources.forEachIndexed { idx, src ->
                val titleLines = BookText.wrap("${idx + 1}. ${src.title}", contentW) { boldBodyPaint.measureText(it) }
                val urlLines = BookText.wrap(src.url, contentW - 14f) { metaPaint.measureText(it) }
                ensureSpace(titleLines.size * 15f + urlLines.size * 12f + 12f)
                c = canvas!!
                titleLines.forEach { line ->
                    c.drawText(line, marginX, y, boldBodyPaint)
                    y += 15f
                }
                metaPaint.color = accent
                urlLines.forEach { line ->
                    c.drawText(line, marginX + 14f, y, metaPaint)
                    y += 12.5f
                }
                metaPaint.color = muted
                y += 8f
            }
            finishCurrentPage()
        }

        val exportDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val fileName = "JARVIS_${BookText.safeName(manual.displayTitle)}.pdf"
        val outFile = File(exportDir, fileName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        return TypesetResult(
            file = outFile,
            pageCount = pageNumber,
            chapterStartPages = startPages,
        )
    }

    /** Renders PDF pages into bitmaps for instant in-app preview. */
    fun renderPreviewPages(pdfFile: File, targetWidth: Int = 920): List<Bitmap> {
        val pages = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(40)
                for (i in 0 until count) {
                    renderer.openPage(i).use { p ->
                        val scale = targetWidth.toFloat() / p.width.toFloat()
                        val height = (p.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetWidth, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(0xFFFFFFFF.toInt())
                        p.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        pages.add(bitmap)
                    }
                }
            }
        }
        return pages
    }
}
