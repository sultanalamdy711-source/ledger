package com.sultan.ledger.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.sultan.ledger.data.Customer
import com.sultan.ledger.data.LedgerTxn
import java.io.File
import java.io.FileOutputStream

object PdfExporter {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 40f

    fun createStatement(
        context: Context,
        customer: Customer,
        txns: List<LedgerTxn>,
        balance: Long,
        currency: String
    ): File {
        val doc = PdfDocument()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        titlePaint.textSize = 24f
        titlePaint.isFakeBoldText = true
        titlePaint.color = 0xFF0F766E.toInt()

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        bodyPaint.textSize = 13f
        bodyPaint.color = 0xFF1F2937.toInt()

        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        boldPaint.textSize = 13f
        boldPaint.isFakeBoldText = true
        boldPaint.color = 0xFF1F2937.toInt()

        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        dimPaint.textSize = 11f
        dimPaint.color = 0xFF6B7280.toInt()

        val headerFill = Paint()
        headerFill.color = 0xFFE6F2F1.toInt()

        val linePaint = Paint()
        linePaint.color = 0xFFE5E7EB.toInt()
        linePaint.strokeWidth = 1f

        val rightEdge = PAGE_W - MARGIN
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
        var canvas = page.canvas

        // Draws an Arabic/mixed text run so that its right edge is at rightX
        fun drawRight(text: String, rightX: Float, y: Float, paint: Paint) {
            val w = paint.measureText(text)
            canvas.drawTextRun(text, 0, text.length, 0, text.length, rightX - w, y, true, paint)
        }

        fun drawLeft(text: String, leftX: Float, y: Float, paint: Paint) {
            canvas.drawTextRun(text, 0, text.length, 0, text.length, leftX, y, true, paint)
        }

        fun drawTableHeader(y: Float) {
            canvas.drawRect(MARGIN, y - 16f, rightEdge, y + 8f, headerFill)
            drawRight("التاريخ", rightEdge - 6f, y, boldPaint)
            drawRight("النوع", rightEdge - 90f, y, boldPaint)
            drawRight("الملاحظة", rightEdge - 150f, y, boldPaint)
            drawLeft("المبلغ", MARGIN + 6f, y, boldPaint)
        }

        var y = 60f
        drawRight("كشف حساب", rightEdge, y, titlePaint)
        y += 30f
        drawRight("العميل: " + customer.name, rightEdge, y, boldPaint)
        y += 20f
        if (customer.phone.isNotBlank()) {
            drawRight("الجوال: " + customer.phone, rightEdge, y, bodyPaint)
            y += 20f
        }
        drawRight("تاريخ الكشف: " + formatDate(System.currentTimeMillis()), rightEdge, y, bodyPaint)
        y += 24f
        val balanceLabel = when {
            balance > 0 -> "الرصيد المستحق: " + formatMoney(balance, currency)
            balance < 0 -> "له رصيد: " + formatMoney(-balance, currency)
            else -> "الحساب مسدد"
        }
        drawRight(balanceLabel, rightEdge, y, titlePaint.also { it.textSize = 16f })
        y += 30f

        drawTableHeader(y)
        y += 26f

        for (t in txns.sortedBy { it.date }) {
            if (y > PAGE_H - 70f) {
                drawLeft("دفتر الديون", MARGIN, PAGE_H - 30f, dimPaint)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
                canvas = page.canvas
                y = 60f
                drawTableHeader(y)
                y += 26f
            }
            val note = if (t.note.length > 26) t.note.take(26) + "…" else t.note
            drawRight(formatDate(t.date), rightEdge - 6f, y, bodyPaint)
            drawRight(if (t.isDebt) "دين" else "دفعة", rightEdge - 90f, y, bodyPaint)
            drawRight(note, rightEdge - 150f, y, bodyPaint)
            val sign = if (t.isDebt) "+ " else "− "
            drawLeft(sign + formatMoney(t.amount, currency), MARGIN + 6f, y, bodyPaint)
            canvas.drawLine(MARGIN, y + 8f, rightEdge, y + 8f, linePaint)
            y += 24f
        }

        drawLeft("دفتر الديون", MARGIN, PAGE_H - 30f, dimPaint)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdf")
        dir.mkdirs()
        val file = File(dir, "statement-" + customer.id + ".pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
