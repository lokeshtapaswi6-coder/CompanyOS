package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.Company
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.TaxRegime
import com.example.domain.CompanyCalculators
import java.io.File
import java.io.FileOutputStream

object InvoicePdfExporter {

    /**
     * Generates a real, GST/Tax-ready A4 PDF on-device (100% free, zero Firebase Storage usage)
     * and opens the Android system share sheet via FileProvider with zero broad storage permissions.
     */
    fun exportAndShare(
        context: Context,
        company: Company,
        invoice: Invoice,
        items: List<InvoiceItem>
    ): Result<File> = try {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val brand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#312E81") }
        val textDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
        }
        val textBold = Paint(textDark).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val textMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 10f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        // Top accent bar
        c.drawRect(0f, 0f, 595f, 10f, brand)

        textBold.textSize = 20f
        c.drawText(company.name, 40f, 52f, textBold)
        textBold.textSize = 11f

        textMuted.textSize = 10f
        var yLeft = 68f
        if (company.address.isNotBlank()) { c.drawText(company.address, 40f, yLeft, textMuted); yLeft += 14f }
        if (company.contactEmail.isNotBlank()) { c.drawText(company.contactEmail, 40f, yLeft, textMuted); yLeft += 14f }
        if (company.taxId.isNotBlank()) { c.drawText("Tax ID / GSTIN: ${company.taxId}", 40f, yLeft, textMuted); yLeft += 14f }

        val titlePaint = Paint(brand).apply {
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        c.drawText(if (invoice.taxRegime == TaxRegime.GST.name) "TAX INVOICE" else "INVOICE", 555f, 52f, titlePaint)
        val rightMuted = Paint(textMuted).apply { textAlign = Paint.Align.RIGHT }
        c.drawText("# ${invoice.invoiceNumber}", 555f, 70f, rightMuted)
        c.drawText("Issued: ${invoice.issueDate}", 555f, 84f, rightMuted)
        c.drawText("Due: ${invoice.dueDate}", 555f, 98f, rightMuted)
        c.drawText("Status: ${invoice.status}", 555f, 112f, rightMuted)

        var y = maxOf(yLeft, 128f) + 10f
        c.drawLine(40f, y, 555f, y, linePaint)
        y += 22f

        c.drawText("BILL TO", 40f, y, textMuted)
        y += 16f
        c.drawText(invoice.customerName, 40f, y, textBold); y += 14f
        if (invoice.customerAddress.isNotBlank()) { c.drawText(invoice.customerAddress, 40f, y, textMuted); y += 14f }
        if (invoice.customerTaxId.isNotBlank()) { c.drawText("Tax ID: ${invoice.customerTaxId}", 40f, y, textMuted); y += 14f }

        y += 18f
        val hdrBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        c.drawRect(40f, y - 14f, 555f, y + 10f, hdrBg)
        c.drawText("Item", 48f, y + 2f, textBold)
        c.drawText("Qty", 300f, y + 2f, textBold)
        c.drawText("Rate", 355f, y + 2f, textBold)
        c.drawText("Tax", 430f, y + 2f, textBold)
        c.drawText("Total", 495f, y + 2f, textBold)
        y += 28f

        val sym = company.currencySymbol
        val code = invoice.currencyCode

        for (item in items) {
            c.drawText(item.description.take(36), 48f, y, textDark)
            c.drawText(item.quantity.toString(), 300f, y, textDark)
            c.drawText(CompanyCalculators.formatMinor(item.unitPriceMinor, sym, code), 355f, y, textDark)
            c.drawText("${item.taxRateBps / 100.0}%", 430f, y, textDark)
            c.drawText(CompanyCalculators.formatMinor(item.lineTotalMinor, sym, code), 495f, y, textDark)
            y += 18f
            c.drawLine(40f, y - 6f, 555f, y - 6f, linePaint)
            if (y > 700f) break
        }

        y += 18f
        val labelX = 360f
        val valX = 555f
        val rightDark = Paint(textDark).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(textBold).apply { textAlign = Paint.Align.RIGHT; textSize = 13f }

        c.drawText("Subtotal", labelX, y, textMuted)
        c.drawText(CompanyCalculators.formatMinor(invoice.subtotalMinor, sym, code), valX, y, rightDark); y += 16f
        if (invoice.discountMinor > 0L) {
            c.drawText("Discount", labelX, y, textMuted)
            c.drawText("-${CompanyCalculators.formatMinor(invoice.discountMinor, sym, code)}", valX, y, rightDark); y += 16f
        }
        if (invoice.taxRegime == TaxRegime.GST.name) {
            if (invoice.interStateGst) {
                c.drawText("IGST", labelX, y, textMuted)
                c.drawText(CompanyCalculators.formatMinor(invoice.igstMinor, sym, code), valX, y, rightDark); y += 16f
            } else {
                c.drawText("CGST", labelX, y, textMuted)
                c.drawText(CompanyCalculators.formatMinor(invoice.cgstMinor, sym, code), valX, y, rightDark); y += 16f
                c.drawText("SGST", labelX, y, textMuted)
                c.drawText(CompanyCalculators.formatMinor(invoice.sgstMinor, sym, code), valX, y, rightDark); y += 16f
            }
        } else if (invoice.taxMinor > 0L) {
            c.drawText("Tax", labelX, y, textMuted)
            c.drawText(CompanyCalculators.formatMinor(invoice.taxMinor, sym, code), valX, y, rightDark); y += 16f
        }

        c.drawLine(labelX, y - 4f, valX, y - 4f, linePaint); y += 16f
        textBold.textSize = 13f
        c.drawText("Grand Total", labelX, y, textBold)
        c.drawText(CompanyCalculators.formatMinor(invoice.grandTotalMinor, sym, code), valX, y, rightBold); y += 18f
        c.drawText("Amount Paid", labelX, y, textMuted)
        c.drawText(CompanyCalculators.formatMinor(invoice.amountPaidMinor, sym, code), valX, y, rightDark); y += 16f
        val balance = (invoice.grandTotalMinor - invoice.amountPaidMinor).coerceAtLeast(0L)
        c.drawText("Balance Due", labelX, y, textMuted)
        c.drawText(CompanyCalculators.formatMinor(balance, sym, code), valX, y, rightDark)

        if (invoice.notes.isNotBlank()) {
            c.drawText("Notes: ${invoice.notes.take(100)}", 40f, 790f, textMuted)
        }
        c.drawText("Generated by CompanyOS", 40f, 816f, textMuted)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeNum = invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "Invoice_$safeNum.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Invoice ${invoice.invoiceNumber} from ${company.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Invoice PDF"))
        Result.success(file)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
