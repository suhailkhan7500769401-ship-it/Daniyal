package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ShareAndExportHelper {

    fun buildInvoiceShareText(invoice: Invoice, businessName: String, isHindi: Boolean): String {
        val sb = StringBuilder()
        if (isHindi) {
            sb.appendLine("*$businessName* — बिल / इनवॉइस")
            sb.appendLine("इनवॉइस नं.: ${invoice.invoiceNumber}")
            sb.appendLine("ग्राहक: ${invoice.customerName}")
            sb.appendLine("दिनांक: ${Formatters.formatDateTime(invoice.createdAt)}")
            sb.appendLine("---")
            invoice.items.forEach { item ->
                sb.appendLine("• ${item.productName} x${item.quantity} = ${Formatters.formatInr(item.lineTotal)}")
            }
            sb.appendLine("---")
            sb.appendLine("उप-योग: ${Formatters.formatInr(invoice.subtotal)}")
            if (invoice.discountAmount > 0) sb.appendLine("छूट: -${Formatters.formatInr(invoice.discountAmount)}")
            if (invoice.gstRatePercent > 0) sb.appendLine("GST (${invoice.gstRatePercent.toInt()}%): ${Formatters.formatInr(invoice.gstAmount)}")
            sb.appendLine("*कुल राशि: ${Formatters.formatInr(invoice.totalAmount)}*")
            sb.appendLine("भुगतान स्थिति: ${invoice.paymentStatus} | ऑर्डर: ${invoice.orderStatus}")
            sb.appendLine("धन्यवाद!")
        } else {
            sb.appendLine("*$businessName* — Invoice")
            sb.appendLine("Invoice No: ${invoice.invoiceNumber}")
            sb.appendLine("Customer: ${invoice.customerName}")
            sb.appendLine("Date: ${Formatters.formatDateTime(invoice.createdAt)}")
            sb.appendLine("---")
            invoice.items.forEach { item ->
                sb.appendLine("• ${item.productName} x${item.quantity} = ${Formatters.formatInr(item.lineTotal)}")
            }
            sb.appendLine("---")
            sb.appendLine("Subtotal: ${Formatters.formatInr(invoice.subtotal)}")
            if (invoice.discountAmount > 0) sb.appendLine("Discount: -${Formatters.formatInr(invoice.discountAmount)}")
            if (invoice.gstRatePercent > 0) sb.appendLine("GST (${invoice.gstRatePercent.toInt()}%): ${Formatters.formatInr(invoice.gstAmount)}")
            sb.appendLine("*Grand Total: ${Formatters.formatInr(invoice.totalAmount)}*")
            sb.appendLine("Payment: ${invoice.paymentStatus} | Status: ${invoice.orderStatus}")
            sb.appendLine("Thank you for your business!")
        }
        return sb.toString()
    }

    fun shareTextViaWhatsAppOrChooser(context: Context, text: String, phone: String? = null) {
        val cleanPhone = phone.orEmpty().filter { it.isDigit() }
        if (cleanPhone.length >= 10) {
            val formatted = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
            val waUri = Uri.parse("https://wa.me/$formatted?text=${Uri.encode(text)}")
            val waIntent = Intent(Intent.ACTION_VIEW, waUri)
            if (waIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(waIntent)
                return
            }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share via WhatsApp or App"))
    }

    fun generateInvoicePdf(context: Context, invoice: Invoice, profile: BusinessProfile?): File {
        val dir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
        val file = File(dir, "${invoice.invoiceNumber.replace("/", "-")}.pdf")

        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0A1128")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val goldLinePaint = Paint().apply {
            color = Color.parseColor("#C59B27")
            strokeWidth = 3f
        }
        val headerPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 11.5f
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 10f
        }

        var y = 52f
        val left = 42f
        val right = 553f

        canvas.drawText(profile?.businessName ?: "DukaanGrow Store", left, y, titlePaint)
        y += 18f
        if (!profile?.businessAddress.isNullOrBlank()) {
            canvas.drawText(profile!!.businessAddress, left, y, bodyPaint)
            y += 15f
        }
        val contactLine = listOfNotNull(
            profile?.phone?.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
            profile?.gstin?.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
        ).joinToString("  |  ")
        if (contactLine.isNotBlank()) {
            canvas.drawText(contactLine, left, y, bodyPaint)
            y += 16f
        }
        canvas.drawLine(left, y, right, y, goldLinePaint)
        y += 26f

        canvas.drawText("TAX / RETAIL INVOICE", left, y, headerPaint)
        canvas.drawText("Invoice #: ${invoice.invoiceNumber}", 360f, y, headerPaint)
        y += 18f
        canvas.drawText("Bill To: ${invoice.customerName}", left, y, bodyPaint)
        canvas.drawText("Date: ${Formatters.formatDateTime(invoice.createdAt)}", 360f, y, bodyPaint)
        y += 15f
        if (invoice.customerPhone.isNotBlank()) {
            canvas.drawText("Phone: ${invoice.customerPhone}", left, y, bodyPaint)
            y += 15f
        }
        if (invoice.customerGstin.isNotBlank()) {
            canvas.drawText("Customer GSTIN: ${invoice.customerGstin}", left, y, bodyPaint)
            y += 15f
        }

        y += 16f
        canvas.drawLine(left, y, right, y, bodyPaint)
        y += 16f
        canvas.drawText("Item", left, y, headerPaint)
        canvas.drawText("Qty", 330f, y, headerPaint)
        canvas.drawText("Rate", 390f, y, headerPaint)
        canvas.drawText("Amount", 475f, y, headerPaint)
        y += 8f
        canvas.drawLine(left, y, right, y, bodyPaint)
        y += 18f

        for (item in invoice.items) {
            canvas.drawText(item.productName.take(36), left, y, bodyPaint)
            canvas.drawText(item.quantity.toString(), 332f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(item.unitPrice), 390f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(item.lineTotal), 475f, y, bodyPaint)
            y += 18f
            if (y > 740f) break
        }

        y += 10f
        canvas.drawLine(left, y, right, y, bodyPaint)
        y += 20f
        canvas.drawText("Subtotal:", 360f, y, bodyPaint)
        canvas.drawText(Formatters.formatInr(invoice.subtotal), 475f, y, bodyPaint)
        y += 16f
        if (invoice.discountAmount > 0.0) {
            canvas.drawText("Discount:", 360f, y, bodyPaint)
            canvas.drawText("-${Formatters.formatInr(invoice.discountAmount)}", 475f, y, bodyPaint)
            y += 16f
        }
        if (invoice.gstRatePercent > 0.0) {
            canvas.drawText("GST (${invoice.gstRatePercent.toInt()}%):", 360f, y, bodyPaint)
            canvas.drawText(Formatters.formatInr(invoice.gstAmount), 475f, y, bodyPaint)
            y += 16f
        }
        canvas.drawText("Grand Total:", 360f, y, headerPaint)
        canvas.drawText(Formatters.formatInr(invoice.totalAmount), 475f, y, headerPaint)
        y += 18f
        canvas.drawText("Paid: ${Formatters.formatInr(invoice.paidAmount)} (${invoice.paymentStatus})", left, y, bodyPaint)
        canvas.drawText("Order: ${invoice.orderStatus}", 360f, y, bodyPaint)
        y += 28f
        canvas.drawText("Generated with DukaanGrow AI. Please verify GST details with your tax advisor.", left, y, mutedPaint)

        pdfDocument.finishPage(page)
        FileOutputStream(file).use { out -> pdfDocument.writeTo(out) }
        pdfDocument.close()
        return file
    }

    fun sharePdfFile(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun exportBusinessReportCsv(
        context: Context,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        businessName: String
    ): File {
        val dir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
        val file = File(dir, "DukaanGrow_Report_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.appendLine("Business,$businessName")
        sb.appendLine("Type,Date,Reference,Category_Or_Customer,Status,Amount_INR")
        invoices.filter { !it.sampleData }.forEach { inv ->
            sb.appendLine("INVOICE,\"${Formatters.formatDateTime(inv.createdAt)}\",${inv.invoiceNumber},\"${inv.customerName}\",${inv.orderStatus}/${inv.paymentStatus},${inv.totalAmount}")
        }
        expenses.filter { !it.sampleData }.forEach { exp ->
            sb.appendLine("EXPENSE,\"${Formatters.formatDate(exp.expenseDateMillis)}\",\"${exp.title}\",\"${exp.category}\",RECORDED,-${exp.amount}")
        }
        file.writeText(sb.toString())
        return file
    }

    fun shareCsvFile(context: Context, csvFile: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
