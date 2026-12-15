package com.sultan.ledger.ui

import android.content.Context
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

    private fun paint(size: Float, color: Int, bold: Boolean): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.textSize = size
        p.color = color
        p.isFakeBoldText = bold
        return p
    }

    private fun outFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "pdf")
        dir.mkdirs()
        return File(dir, name)
    }

    fun createStatement(
        context: Context,
        customer: Customer,
        txns: List<LedgerTxn>,
        balance: Long,
        currency: String,
        shopName: String
    ): File {
        val doc = PdfDocument()

        val titlePaint = paint(24f, 0xFF0F766E.toInt(), true)
        val balancePaint = paint(16f, 0xFF0F766E.toInt(), true)
        val shopPaint = paint(15f, 0xFF374151.toInt(), true)
        val bodyPaint = paint(13f, 0xFF1F2937.toInt(), false)
        val boldPaint = paint(13f, 0xFF1F2937.toInt(), true)
        val dimPaint = paint(11f, 0xFF6B7280.toInt(), false)

        val headerFill = Paint()
        headerFill.color = 0xFFE6F2F1.toInt()
        val linePaint = Paint()
        linePaint.color = 0xFFE5E7EB.toInt()
        linePaint.strokeWidth = 1f

        val rightEdge = PAGE_W - MARGIN
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
        var canvas = page.canvas

        fun drawRight(text: String, rightX: Float, y: Float, p: Paint) {
            val w = p.measureText(text)
            canvas.drawTextRun(text, 0, text.length, 0, text.length, rightX - w, y, true, p)
        }

        fun drawLeft(text: String, leftX: Float, y: Float, p: Paint) {
            canvas.drawTextRun(text, 0, text.length, 0, text.length, leftX, y, true, p)
        }

        fun drawTableHeader(y: Float) {
            canvas.drawRect(MARGIN, y - 16f, rightEdge, y + 8f, headerFill)
            drawRight("التاريخ", rightEdge - 6f, y, boldPaint)
            drawRight("النوع", rightEdge - 90f, y, boldPaint)
            drawRight("الملاحظة", rightEdge - 150f, y, boldPaint)
            drawLeft("المبلغ", MARGIN + 6f, y, boldPaint)
        }

        var y = 60f
        if (shopName.isNotBlank()) {
            drawRight(shopName, rightEdge, y, shopPaint)
            y += 26f
        }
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
        drawRight(balanceLabel, rightEdge, y, balancePaint)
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

        val file = outFile(context, "statement-" + customer.id + ".pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // سند قبض: a small receipt for one payment
    fun createReceipt(
        context: Context,
        customer: Customer,
        txn: LedgerTxn,
        balanceAfter: Long,
        currency: String,
        shopName: String
    ): File {
        val w = 420
        val h = 520
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        val canvas = page.canvas

        val titlePaint = paint(26f, 0xFF0F766E.toInt(), true)
        val shopPaint = paint(16f, 0xFF374151.toInt(), true)
        val bodyPaint = paint(14f, 0xFF1F2937.toInt(), false)
        val boldPaint = paint(15f, 0xFF1F2937.toInt(), true)
        val amountPaint = paint(26f, 0xFF16A34A.toInt(), true)
        val dimPaint = paint(11f, 0xFF6B7280.toInt(), false)

        val border = Paint()
        border.style = Paint.Style.STROKE
        border.strokeWidth = 2f
        border.color = 0xFF0F766E.toInt()
        val line = Paint()
        line.color = 0xFFD1D5DB.toInt()
        line.strokeWidth = 1f

        val rightEdge = w - 36f
        val leftEdge = 36f

        fun drawRight(text: String, y: Float, p: Paint) {
            val tw = p.measureText(text)
            canvas.drawTextRun(text, 0, text.length, 0, text.length, rightEdge - tw, y, true, p)
        }

        fun drawLeft(text: String, y: Float, p: Paint) {
            canvas.drawTextRun(text, 0, text.length, 0, text.length, leftEdge, y, true, p)
        }

        canvas.drawRect(20f, 20f, w - 20f, h - 20f, border)

        var y = 62f
        if (shopName.isNotBlank()) {
            drawRight(shopName, y, shopPaint)
            y += 30f
        }
        drawRight("سند قبض", y, titlePaint)
        drawLeft("رقم: " + txn.id.toString().padStart(6, '0'), y, bodyPaint)
        y += 22f
        drawLeft("التاريخ: " + formatDate(txn.date), y, bodyPaint)
        y += 14f
        canvas.drawLine(leftEdge, y, rightEdge, y, line)
        y += 34f

        drawRight("استلمنا من: " + customer.name, y, boldPaint)
        y += 44f
        drawRight("مبلغًا وقدره", y, bodyPaint)
        y += 36f
        drawRight(formatMoney(txn.amount, currency), y, amountPaint)
        y += 36f
        if (txn.note.isNotBlank()) {
            val note = if (txn.note.length > 40) txn.note.take(40) + "…" else txn.note
            drawRight("عن: " + note, y, bodyPaint)
            y += 30f
        }
        canvas.drawLine(leftEdge, y, rightEdge, y, line)
        y += 30f
        val remaining = if (balanceAfter > 0) {
            "المتبقي في الحساب: " + formatMoney(balanceAfter, currency)
        } else if (balanceAfter < 0) {
            "له رصيد: " + formatMoney(-balanceAfter, currency)
        } else {
            "تم سداد الحساب بالكامل"
        }
        drawRight(remaining, y, boldPaint)

        y = h - 90f
        drawRight("المستلم:", y, bodyPaint)
        canvas.drawLine(leftEdge + 120f, y + 4f, rightEdge - 70f, y + 4f, line)
        drawLeft("دفتر الديون", h - 34f, dimPaint)

        doc.finishPage(page)
        val file = outFile(context, "receipt-" + txn.id + ".pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
