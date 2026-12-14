package com.barath.gceshostelserver.service.billing

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.pdfbox.util.Matrix
import java.awt.Color
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Draws the official student-wise mess bill in the layout of the reference
 * report: A4 portrait, the college and hostel title on the first page, the
 * column header (vertical where the reference is vertical) repeated on every
 * page, vacated students shaded grey, and "PAGE n" at the foot of each page.
 */
object MessBillPdfRenderer {

    private val regular = PDType1Font(Standard14Fonts.FontName.HELVETICA)
    private val bold = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)

    private const val TOP = 22f
    private const val BOTTOM = 34f
    private const val HEADER_HEIGHT = 94f
    private const val ROW_HEIGHT = 18f
    private const val NOTE_WIDTH = 540f
    private const val CELL_FONT = 7.2f
    private const val HEADER_FONT = 6.4f
    private val SHADE = Color(0.82f, 0.82f, 0.82f)

    fun render(report: BillReport): ByteArray {
        val columns = MessBillReportColumns.columns(report)
        val tableWidth = columns.sumOf { it.pdfWidth.toDouble() }.toFloat()
        PDDocument().use { doc ->
            val pageSize = PDRectangle.A4
            val left = (pageSize.width - tableWidth) / 2f
            var index = 0
            var pageNo = 0
            do {
                pageNo++
                val page = PDPage(pageSize)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    var y = pageSize.height - TOP
                    if (pageNo == 1) y = drawTitle(cs, report, pageSize.width, y)
                    drawHeader(cs, columns, left, y)
                    y -= HEADER_HEIGHT
                    val rowsThatFit = ((y - BOTTOM) / ROW_HEIGHT).toInt()
                    val end = minOf(report.lines.size, index + rowsThatFit)
                    for (i in index until end) {
                        drawRow(cs, report, columns, report.lines[i], left, y)
                        y -= ROW_HEIGHT
                    }
                    index = end
                    centered(cs, "PAGE $pageNo", bold, 9f, pageSize.width, BOTTOM - 20f)
                }
            } while (index < report.lines.size)

            doc.documentInformation.apply {
                title = MessBillReportColumns.title(report).last()
                author = "GCES Hostel Office"
                creator = "GCES Hostel mess billing"
                subject = if (report.finalized) "Finalized, revision ${report.revision}" else "Draft"
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    private fun drawTitle(cs: PDPageContentStream, report: BillReport, pageWidth: Float, top: Float): Float {
        val (college, city, heading) = MessBillReportColumns.title(report)
        var y = top - 13f
        centered(cs, college, bold, 13f, pageWidth, y)
        y -= 14f
        centered(cs, city, bold, 12f, pageWidth, y)
        y -= 14f
        centered(cs, heading, regular, 11f, pageWidth, y)
        MessBillReportColumns.draftNote(report)?.let {
            y -= 12f
            val stamp = "Prepared " + LocalDateTime.now(ZoneId.of("Asia/Kolkata")).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
            centered(cs, "$it $stamp", bold, 8f, pageWidth, y)
        }
        // Every halt is printed (wrapped, never cut): the bill must show why each group's days were reduced.
        MessBillReportColumns.haltNote(report)?.let { note ->
            y -= 2f
            for (line in wrap(note, regular, 7f, NOTE_WIDTH)) {
                y -= 9f
                centered(cs, line, regular, 7f, pageWidth, y)
            }
        }
        return y - 7f
    }

    private fun drawHeader(cs: PDPageContentStream, columns: List<BillColumn>, left: Float, top: Float) {
        var x = left
        cs.setLineWidth(0.6f)
        for (c in columns) {
            cs.addRect(x, top - HEADER_HEIGHT, c.pdfWidth, HEADER_HEIGHT)
            cs.stroke()
            if (c.vertical) verticalLabel(cs, c.label, x, top, c.pdfWidth) else horizontalLabel(cs, c.label, x, top, c.pdfWidth)
            x += c.pdfWidth
        }
    }

    private fun horizontalLabel(cs: PDPageContentStream, label: String, x: Float, top: Float, width: Float) {
        val size = 7.4f
        val lines = wrap(label, bold, size, width - 3f)
        val lineHeight = size + 1.5f
        var y = top - HEADER_HEIGHT / 2f + (lines.size * lineHeight) / 2f - size
        for (line in lines) {
            text(cs, line, bold, size, x + (width - textWidth(line, bold, size)) / 2f, y)
            y -= lineHeight
        }
    }

    /** Text read bottom to top, wrapped into as many lines as the column is wide enough for. */
    private fun verticalLabel(cs: PDPageContentStream, label: String, x: Float, top: Float, width: Float) {
        val lineHeight = HEADER_FONT + 1.2f
        val maxLines = maxOf(1, ((width - 2f) / lineHeight).toInt())
        var size = HEADER_FONT
        var lines = wrap(label, bold, size, HEADER_HEIGHT - 6f)
        while (lines.size > maxLines && size > 4.6f) {
            size -= 0.4f
            lines = wrap(label, bold, size, HEADER_HEIGHT - 6f)
        }
        val step = size + 1.2f
        val block = lines.size * step
        var baseX = x + (width - block) / 2f + size * 0.85f
        for (line in lines.take(maxLines)) {
            val w = textWidth(line, bold, size)
            val y = top - HEADER_HEIGHT + (HEADER_HEIGHT - w) / 2f
            cs.beginText()
            cs.setFont(bold, size)
            cs.setTextMatrix(Matrix.getRotateInstance(Math.PI / 2, baseX, y))
            cs.showText(safe(line, bold))
            cs.endText()
            baseX += step
        }
    }

    private fun drawRow(cs: PDPageContentStream, report: BillReport, columns: List<BillColumn>, line: LineView, left: Float, top: Float) {
        val shaded = MessBillReportColumns.shaded(report, line)
        var x = left
        for (c in columns) {
            if (shaded) {
                cs.setNonStrokingColor(SHADE)
                cs.addRect(x, top - ROW_HEIGHT, c.pdfWidth, ROW_HEIGHT)
                cs.fill()
                cs.setNonStrokingColor(Color.BLACK)
            }
            cs.addRect(x, top - ROW_HEIGHT, c.pdfWidth, ROW_HEIGHT)
            cs.stroke()
            val value = c.display(line)
            if (value.isNotEmpty()) {
                val font = if (c.key == "name" && shaded) bold else regular
                var size = CELL_FONT
                var lines = wrap(value, font, size, c.pdfWidth - 3f)
                while ((lines.size > 2 || lines.any { textWidth(it, font, size) > c.pdfWidth - 3f }) && size > 5f) {
                    size -= 0.4f
                    lines = wrap(value, font, size, c.pdfWidth - 3f)
                }
                val lineHeight = size + 1f
                var y = top - ROW_HEIGHT / 2f + (lines.size * lineHeight) / 2f - size + 0.8f
                for (l in lines.take(2)) {
                    val w = textWidth(l, font, size)
                    val tx = when {
                        c.key == "name" -> x + 2f
                        c.kind == ColumnKind.NUMBER -> x + c.pdfWidth - w - 2f
                        else -> x + (c.pdfWidth - w) / 2f
                    }
                    text(cs, l, font, size, tx, y)
                    y -= lineHeight
                }
            }
            x += c.pdfWidth
        }
    }

    private fun wrap(text: String, font: PDType1Font, size: Float, width: Float): List<String> {
        val words = text.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (current.isNotEmpty() && textWidth(candidate, font, size) > width) {
                lines += current
                current = w
            } else {
                current = candidate
            }
        }
        lines += current
        return lines
    }

    private fun centered(cs: PDPageContentStream, s: String, font: PDType1Font, size: Float, pageWidth: Float, y: Float) =
        text(cs, s, font, size, (pageWidth - textWidth(s, font, size)) / 2f, y)

    private fun text(cs: PDPageContentStream, s: String, font: PDType1Font, size: Float, x: Float, y: Float) {
        cs.beginText()
        cs.setFont(font, size)
        cs.newLineAtOffset(x, y)
        cs.showText(safe(s, font))
        cs.endText()
    }

    private fun textWidth(s: String, font: PDType1Font, size: Float): Float = font.getStringWidth(safe(s, font)) / 1000f * size

    /** The standard PDF fonts cover Latin text only; anything else prints as '?' rather than failing the report. */
    private fun safe(s: String, font: PDType1Font): String = buildString {
        for (ch in s) {
            val printable = try { font.encode(ch.toString()); true } catch (e: Exception) { false }
            append(if (printable) ch else '?')
        }
    }
}
