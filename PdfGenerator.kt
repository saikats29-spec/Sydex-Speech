package com.local.meetingassistant.util

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfGenerator {

    private const val PAGE_WIDTH = 595   // A4 at 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 48f

    fun create(context: Context, transcript: String, summary: String, title: String = "Meeting Notes"): File {
        val document = PdfDocument()
        val titlePaint = Paint().apply { textSize = 22f; typeface = Typeface.DEFAULT_BOLD }
        val metaPaint = Paint().apply { textSize = 11f; isFakeBoldText = false; color = 0xFF666666.toInt() }
        val headingPaint = Paint().apply { textSize = 15f; typeface = Typeface.DEFAULT_BOLD }
        val bodyPaint = Paint().apply { textSize = 11f }

        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, document.pages.size + 1).create())
        var canvas = page.canvas
        var y = MARGIN + 20f

        canvas.drawText(title, MARGIN, y, titlePaint)
        y += 24f
        val dateStr = SimpleDateFormat("MMMM d, yyyy – h:mm a", Locale.getDefault()).format(Date())
        canvas.drawText("Date: $dateStr", MARGIN, y, metaPaint)
        y += 30f

        fun newPage() {
            document.finishPage(page)
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, document.pages.size + 1).create())
            canvas = page.canvas
            y = MARGIN
        }

        fun writeWrapped(text: String, paint: Paint, lineHeight: Float) {
            val maxWidth = PAGE_WIDTH - 2 * MARGIN
            for (paragraph in text.split("\n")) {
                if (paragraph.isBlank()) { y += lineHeight; continue }
                var remaining = paragraph
                while (remaining.isNotEmpty()) {
                    var count = paint.breakText(remaining, true, maxWidth, null)
                    if (count < remaining.length) {
                        val lastSpace = remaining.lastIndexOf(' ', count - 1)
                        if (lastSpace > 0) count = lastSpace
                    }
                    val line = remaining.substring(0, count).trim()
                    if (y > PAGE_HEIGHT - MARGIN) newPage()
                    canvas.drawText(line, MARGIN, y, paint)
                    y += lineHeight
                    remaining = remaining.substring(count).trim()
                }
            }
        }

        canvas.drawText("Summary", MARGIN, y, headingPaint)
        y += 22f
        writeWrapped(summary, bodyPaint, 16f)
        y += 20f

        if (y > PAGE_HEIGHT - MARGIN - 40) newPage()
        canvas.drawText("Full Transcript", MARGIN, y, headingPaint)
        y += 22f
        writeWrapped(transcript, bodyPaint, 16f)

        document.finishPage(page)

        val dir = File(context.getExternalFilesDir(null), "Documents").apply { mkdirs() }
        val filename = "MeetingNotes_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"
        val file = File(dir, filename)
        FileOutputStream(file).use { document.writeTo(it) }
        document.close()
        return file
    }
}
