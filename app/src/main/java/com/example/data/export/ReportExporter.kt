package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.CompanyExpense
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$cleaned\""
    }

    private fun escapeXml(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    fun buildRideReceiptText(ride: Ride): String = buildString {
        appendLine("BARBARDIYA PATHAO (बाराबर्दिया पठाओ)")
        appendLine("Official Ride Receipt • Barabardiya Municipality, Bardiya")
        appendLine("--------------------------------------------------")
        appendLine("Ride Code: ${ride.rideCode}")
        appendLine("Status: ${ride.status}")
        appendLine("Service: ${ride.vehicleType}")
        appendLine("Customer: ${ride.customerName} (${ride.customerPhone})")
        if (!ride.bookedForName.isNullOrBlank()) {
            appendLine("Passenger: ${ride.bookedForName} (${ride.bookedForPhone.orEmpty()})")
        }
        appendLine("Driver: ${ride.driverName ?: "N/A"} (${ride.vehicleNumber ?: "-"})")
        appendLine("Pickup: ${ride.pickupAddress}")
        if (!ride.stopsSummary.isNullOrBlank()) {
            appendLine("Stops: ${ride.stopsSummary}")
        }
        appendLine("Drop-off: ${ride.dropoffAddress}")
        appendLine("Distance: ${ride.distanceKm} km | Duration: ~${ride.estimatedMinutes} min")
        if (ride.returnTrip) {
            appendLine("Return Journey: Included")
        }
        if (!ride.promoCode.isNullOrBlank() && ride.discountNpr > 0.0) {
            appendLine("Promo (${ride.promoCode}): -NPR ${ride.discountNpr.toInt()}")
        }
        appendLine("Agreed Fare: NPR ${ride.finalFareNpr.toInt()}")
        appendLine("Payment Method: ${ride.paymentMethod} (${ride.paymentStatus})")
        if (!ride.paymentReference.isNullOrBlank()) {
            appendLine("Reference: ${ride.paymentReference}")
        }
        appendLine("--------------------------------------------------")
        appendLine("Thank you for riding inside Barabardiya Municipality!")
    }

    fun buildFinancialCsv(rides: List<Ride>, expenses: List<CompanyExpense>): String {
        val sb = StringBuilder()
        sb.appendLine("RideCode,Service,Status,Customer,Driver,DistanceKm,FareNPR,CommissionNPR,DriverNetNPR,PaymentMethod,PaymentStatus,Pickup,Dropoff")
        rides.forEach { r ->
            sb.appendLine(
                listOf(
                    escapeCsv(r.rideCode),
                    escapeCsv(r.vehicleType),
                    escapeCsv(r.status),
                    escapeCsv(r.customerName),
                    escapeCsv(r.driverName ?: "-"),
                    r.distanceKm.toString(),
                    r.finalFareNpr.toString(),
                    r.commissionNpr.toString(),
                    r.driverNetNpr.toString(),
                    escapeCsv(r.paymentMethod),
                    escapeCsv(r.paymentStatus),
                    escapeCsv(r.pickupAddress),
                    escapeCsv(r.dropoffAddress)
                ).joinToString(",")
            )
        }
        if (expenses.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("ExpenseTitle,Category,AmountNPR,RecordedBy")
            expenses.forEach { e ->
                sb.appendLine(
                    listOf(
                        escapeCsv(e.title),
                        escapeCsv(e.category),
                        e.amountNpr.toString(),
                        escapeCsv(e.recordedBy)
                    ).joinToString(",")
                )
            }
        }
        return sb.toString()
    }

    /**
     * Generates an Excel 2003 SpreadsheetML (.xls) XML workbook with Rides and Summary sheets.
     * Opens natively in Microsoft Excel, LibreOffice Calc, and Google Sheets without binary POI bloat.
     */
    fun buildFinancialExcelXml(rides: List<Ride>, expenses: List<CompanyExpense>): String {
        val completed = rides.filter { it.status == RideStatus.COMPLETED.name }
        val grossVolume = completed.sumOf { it.finalFareNpr }
        val totalCommission = completed.sumOf { it.commissionNpr }
        val totalExpenses = expenses.sumOf { it.amountNpr }
        val netProfit = totalCommission - totalExpenses

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<?mso-application progid="Excel.Sheet"?>""")
        sb.appendLine("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
        sb.appendLine("""  <Worksheet ss:Name="Summary">""")
        sb.appendLine("""    <Table>""")
        fun summaryRow(k: String, v: String) {
            sb.appendLine("""      <Row><Cell><Data ss:Type="String">${escapeXml(k)}</Data></Cell><Cell><Data ss:Type="String">${escapeXml(v)}</Data></Cell></Row>""")
        }
        summaryRow("Report", "BARBARDIYA PATHAO Financial Settlement")
        summaryRow("Total Rides", rides.size.toString())
        summaryRow("Completed Rides", completed.size.toString())
        summaryRow("Gross Ride Volume (NPR)", grossVolume.toInt().toString())
        summaryRow("Commission Revenue (NPR)", totalCommission.toInt().toString())
        summaryRow("Company Expenses (NPR)", totalExpenses.toInt().toString())
        summaryRow("Net Commission Profit (NPR)", netProfit.toInt().toString())
        sb.appendLine("""    </Table>""")
        sb.appendLine("""  </Worksheet>""")
        sb.appendLine("""  <Worksheet ss:Name="Rides">""")
        sb.appendLine("""    <Table>""")
        val headers = listOf("RideCode", "Service", "Status", "Customer", "Driver", "FareNPR", "CommissionNPR", "Payment")
        sb.append("      <Row>")
        headers.forEach { h -> sb.append("""<Cell><Data ss:Type="String">${escapeXml(h)}</Data></Cell>""") }
        sb.appendLine("</Row>")
        rides.forEach { r ->
            sb.append("      <Row>")
            sb.append("""<Cell><Data ss:Type="String">${escapeXml(r.rideCode)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${escapeXml(r.vehicleType)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${escapeXml(r.status)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${escapeXml(r.customerName)}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${escapeXml(r.driverName ?: "-")}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="Number">${r.finalFareNpr}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="Number">${r.commissionNpr}</Data></Cell>""")
            sb.append("""<Cell><Data ss:Type="String">${escapeXml("${r.paymentMethod} (${r.paymentStatus})")}</Data></Cell>""")
            sb.appendLine("</Row>")
        }
        sb.appendLine("""    </Table>""")
        sb.appendLine("""  </Worksheet>""")
        sb.appendLine("""</Workbook>""")
        return sb.toString()
    }

    private fun ensureExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportTextLinesToPdf(
        context: Context,
        fileName: String,
        title: String,
        lines: List<String>
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint().apply {
            color = Color.parseColor("#0E3B2E")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            isAntiAlias = true
        }

        var y = 48f
        canvas.drawText(title, 36f, y, headerPaint)
        y += 28f
        lines.take(45).forEach { line ->
            canvas.drawText(line.take(78), 36f, y, bodyPaint)
            y += 16f
        }
        doc.finishPage(page)

        val outFile = File(ensureExportDir(context), fileName)
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        return outFile
    }

    fun exportRideReceiptPdf(context: Context, ride: Ride): File {
        val lines = buildRideReceiptText(ride).lines()
        val safeCode = ride.rideCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return exportTextLinesToPdf(
            context = context,
            fileName = "receipt_$safeCode.pdf",
            title = "BARBARDIYA PATHAO • RIDE RECEIPT",
            lines = lines
        )
    }

    fun exportFinancialReportPdf(
        context: Context,
        rides: List<Ride>,
        expenses: List<CompanyExpense>
    ): File {
        val completed = rides.filter { it.status == RideStatus.COMPLETED.name }
        val gross = completed.sumOf { it.finalFareNpr }.toInt()
        val comm = completed.sumOf { it.commissionNpr }.toInt()
        val exp = expenses.sumOf { it.amountNpr }.toInt()
        val lines = buildList {
            add("Barabardiya Municipality Ride & Financial Summary")
            add("Total Rides: ${rides.size} | Completed: ${completed.size}")
            add("Gross Volume: NPR $gross | Commission: NPR $comm")
            add("Expenses: NPR $exp | Net Profit: NPR ${comm - exp}")
            add("------------------------------------------------------------")
            rides.take(30).forEach { r ->
                add("${r.rideCode} | ${r.vehicleType} | ${r.status} | NPR ${r.finalFareNpr.toInt()} | ${r.paymentMethod}")
            }
        }
        return exportTextLinesToPdf(
            context = context,
            fileName = "barbardiya_financial_report.pdf",
            title = "BARBARDIYA PATHAO • FINANCIAL REPORT",
            lines = lines
        )
    }

    fun exportFinancialReportCsv(
        context: Context,
        rides: List<Ride>,
        expenses: List<CompanyExpense>
    ): File {
        val outFile = File(ensureExportDir(context), "barbardiya_financial_report.csv")
        outFile.writeText(buildFinancialCsv(rides, expenses))
        return outFile
    }

    fun exportFinancialReportExcel(
        context: Context,
        rides: List<Ride>,
        expenses: List<CompanyExpense>
    ): File {
        val outFile = File(ensureExportDir(context), "barbardiya_financial_report.xls")
        outFile.writeText(buildFinancialExcelXml(rides, expenses))
        return outFile
    }

    fun shareExportedFile(context: Context, file: File, mimeType: String, subject: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }
}
