package com.example.documents

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.domain.FinancialCalculator
import com.example.domain.IndianNumberToWords
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal

/**
 * Generates exact black-and-white A4 searchable vector PDFs matching the uploaded TGMREIS master templates.
 * Standard A4 size at 72 DPI: 595 x 842 points.
 */
object OfficialPdfGenerator {

    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842

    fun generate(
        docType: OfficialDocumentType,
        pkg: BillDocumentPackage,
        outputFile: File
    ): File {
        outputFile.parentFile?.mkdirs()
        val pdf = PdfDocument()
        try {
            when (docType) {
                OfficialDocumentType.PROCEEDINGS_FINANCE_OFFICER -> drawProceedings(pdf, pkg)
                OfficialDocumentType.CONSOLIDATED_STATEMENT -> drawConsolidatedStatement(pdf, pkg)
                OfficialDocumentType.STATEMENT_OF_BILLS -> drawStatementOfBills(pdf, pkg)
                OfficialDocumentType.NON_DRAWL_CERTIFICATE -> drawNonDrawlCertificate(pdf, pkg)
                OfficialDocumentType.ADVANCE_STAMPED_RECEIPT -> drawAdvanceStampedReceipt(pdf, pkg)
                OfficialDocumentType.KIRANA_PMU_BILL -> drawNacofPmuStatement(pdf, pkg, isKiranaFormat = true)
                OfficialDocumentType.NACOF_STOCK_RECEIVED -> drawNacofPmuStatement(pdf, pkg, isKiranaFormat = false)
            }
            FileOutputStream(outputFile).use { out ->
                pdf.writeTo(out)
            }
        } finally {
            pdf.close()
        }
        return outputFile
    }

    // -------------------------------------------------------------------------
    // 1. PROCEEDINGS OF THE FINANCE OFFICER (Exact match to POA_NOVEMBER_2026)
    // -------------------------------------------------------------------------
    private fun drawProceedings(pdf: PdfDocument, pkg: BillDocumentPackage) {
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val marginL = 28f
        val marginR = A4_WIDTH - 28f
        val contentW = marginR - marginL

        val titleBold = serifPaint(10.5f, bold = true, align = Paint.Align.CENTER)
        val subTitleBold = serifPaint(9.5f, bold = true, align = Paint.Align.CENTER)
        val italicBold = serifPaint(9.5f, bold = true, italic = true, align = Paint.Align.CENTER)
        val bodyBold = serifPaint(8.8f, bold = true)
        val bodySmallBold = serifPaint(8.2f, bold = true)
        val bodyOrderBold = serifPaint(9.2f, bold = true)
        val tableHeaderPaint = serifPaint(8.8f, bold = true, align = Paint.Align.CENTER)
        val tableCellPaint = sansPaint(8.5f, bold = true, align = Paint.Align.CENTER)
        val borderPaint = strokePaint(0.9f)

        var y = 44f
        c.drawText("PROCEEDINGS OF THE FINANCE OFFICER", A4_WIDTH / 2f, y, titleBold)
        y += 14f
        c.drawText(
            "TELANGANA MINORITIES RESIDENTIAL EDUCATIONAL INSTITUTIONS SOCIETY (TGMREIS), HYDERABAD",
            A4_WIDTH / 2f, y, subTitleBold
        )
        y += 13f
        c.drawText("Present: Sri. FINANCE OFFICER TGMREIS", A4_WIDTH / 2f, y, italicBold)
        y += 14f

        val procGap = if (pkg.bill.procNumber.isBlank()) "               " else " ${pkg.bill.procNumber} "
        val procLine = "${pkg.school.procPrefix}$procGap${pkg.school.procSuffix}${pkg.bill.billYear} :"
        val datedText = "Dated: ${pkg.bill.procDate}"
        val procPaint = serifPaint(9f, bold = true).apply { isUnderlineText = true }
        c.drawText(procLine, marginL + 8f, y, procPaint)
        c.drawText(datedText, marginR - 140f, y, procPaint)
        c.drawLine(marginL + 8f, y + 2f, marginR - 55f, y + 2f, strokePaint(0.7f))

        y += 16f
        val labelX = marginL + 4f
        val textX = marginL + 52f
        val wrapW = marginR - textX - 4f

        c.drawText("Sub:-", labelX, y, bodySmallBold)
        val subText = "TGMREIS- Payment of the Diet charges of ${pkg.school.shortName} ${pkg.school.district} Dist for the month of ${pkg.monthUpper} ${pkg.bill.billYear} sanction of Diet charges – orders –issued-Reg."
        y = drawWrappedText(c, subText, textX, y, wrapW, bodySmallBold, 11.5f)

        y += 4f
        c.drawText("Read:-", labelX, y, bodySmallBold)
        val reads = listOf(pkg.school.readRef1, pkg.school.readRef2, pkg.school.readRef3, pkg.school.readRef4)
            .filter { it.isNotBlank() }
        reads.forEach { ref ->
            y = drawWrappedText(c, ref, textX, y, wrapW, bodySmallBold, 11.5f)
            y += 1.5f
        }

        y += 12f
        val orderHeading = serifPaint(9.5f, bold = true).apply { isUnderlineText = true }
        c.drawText("ORDER:", marginL + 16f, y, orderHeading)
        y += 13f

        val grossCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalGross)
        val grossWords = IndianNumberToWords.toRupeesWords(pkg.summary.totalGross, includePeriod = false)
        val itCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalItDeduction)
        val itWords = IndianNumberToWords.toRupeesWords(pkg.summary.totalItDeduction, includePeriod = false)
        val netCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalNetPayable)
        val netWords = IndianNumberToWords.toRupeesWords(pkg.summary.totalNetPayable, includePeriod = false)

        val p1 = "        Vide reference 1st cited, the District Purchase Committee (DPC) has fixed the prices of the items supplied to the Residential Schools in the District."
        y = drawWrappedText(c, p1, marginL + 16f, y, contentW - 20f, bodyOrderBold, 12.5f)
        y += 3f
        val p2 = "Hence, sanction is hereby accorded for an amount of Rs. $grossCompact/- ($grossWords) towards the payment of Diet Charges of ${pkg.school.name}, for the month of ${pkg.monthTitleCase} ${pkg.bill.billYear}."
        y = drawWrappedText(c, p2, marginL + 16f, y, contentW - 20f, bodyOrderBold, 12.5f)
        y += 3f
        val gstClause = if (pkg.summary.totalGst > BigDecimal.ZERO) {
            " GST of Rs. ${IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalGst)}/- is recorded separately."
        } else ""
        val p3 = "Out of the above amount, IT of Rs. $itCompact/- ($itWords) is deducted,$gstClause and the balance amount of Rs. $netCompact/- ($netWords) is payable to the concerned vendors."
        y = drawWrappedText(c, p3, marginL + 16f, y, contentW - 20f, bodyOrderBold, 12.5f)
        y += 3f
        val p4 = "The payment shall be made to the following beneficiaries as shown below:"
        y = drawWrappedText(c, p4, marginL + 16f, y, contentW - 20f, bodyOrderBold, 12.5f)
        y += 10f

        // 8-Column Official Beneficiaries Table
        val colWidths = floatArrayOf(30f, 118f, 92f, 64f, 70f, 48f, 38f, contentW - 460f)
        val headers = listOf("S. No", "Name of the vendors", "Account number", "IFS Code", "Gross\nAmount", "IT 1%/\n2%", "GST", "Net Amount\nin Rs.")

        val headerH = 30f
        drawTableRow(c, marginL, y, colWidths, headerH, headers, tableHeaderPaint, borderPaint)
        y += headerH

        pkg.entries.forEach { e ->
            val grossDisplay = if (e.grossBreakdownExpression.isNotBlank()) {
                e.grossBreakdownExpression
            } else {
                IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(e.grossAmount))
            }
            val itDisplay = IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(e.itAmount))
            val gstDisplay = IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(e.gstAmount))
            val netDisplay = IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(e.netPayableAmount))

            val cells = listOf(
                e.serialNo.toString(),
                e.vendorName,
                e.accountNumber,
                e.ifscCode,
                grossDisplay,
                itDisplay,
                gstDisplay,
                netDisplay
            )
            val rowH = computeRowHeight(cells, colWidths, tableCellPaint, minHeight = 32f, lineHeight = 11.5f)
            drawTableRow(c, marginL, y, colWidths, rowH, cells, tableCellPaint, borderPaint)
            y += rowH
        }

        // Total Row (cols 1-4 merged for "Total")
        val totalH = 24f
        val mergedW = colWidths[0] + colWidths[1] + colWidths[2] + colWidths[3]
        c.drawRect(marginL, y, marginL + mergedW, y + totalH, borderPaint)
        drawCenteredCellText(c, "Total", marginL, y, mergedW, totalH, tableHeaderPaint)

        var x = marginL + mergedW
        val totals = listOf(
            IndianNumberToWords.formatStandardDecimal(pkg.summary.totalGross, 2),
            IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalItDeduction).replace(",", ""),
            IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalGst),
            IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalNetPayable).replace(",", "")
        )
        for (i in 0..3) {
            val w = colWidths[4 + i]
            c.drawRect(x, y, x + w, y + totalH, borderPaint)
            drawCenteredCellText(c, totals[i], x, y, w, totalH, tableCellPaint)
            x += w
        }
        y += totalH

        // Optional Row 7 DDO row if enabled in settings
        if (pkg.taxSettings.includeDdoRowInPoa) {
            val ddoCells = listOf(
                (pkg.entries.size + 1).toString(),
                pkg.school.ddoName,
                pkg.school.ddoAccountNumber,
                pkg.school.ddoIfsc,
                "",
                "",
                IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalGst),
                IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalNetPayable)
            )
            val ddoH = computeRowHeight(ddoCells, colWidths, tableCellPaint, minHeight = 32f, lineHeight = 11f)
            drawTableRow(c, marginL, y, colWidths, ddoH, ddoCells, tableCellPaint, borderPaint)
            y += ddoH
        }

        y += 14f
        c.drawText("Certified that no part of the amount has not been claimed previously.", marginL + 16f, y, bodyBold)
        y += 14f
        c.drawText("The above sanctioned amount shall be debited to the following Head of Account", marginL + 46f, y, bodySmallBold)
        y += 14f

        val headLines = listOf(
            pkg.school.headLine1,
            pkg.school.headLine2,
            pkg.school.headLine3,
            pkg.school.headLine4,
            pkg.school.headLine5
        )
        headLines.forEachIndexed { idx, line ->
            c.drawText(line, marginL + 16f, y, bodyBold)
            if (idx == 4) {
                c.drawText("Finance Officer", marginR - 135f, y, serifPaint(9.5f, bold = true))
            }
            y += 13f
        }
        c.drawText("TGMREIS", marginR - 95f, y, serifPaint(9.5f, bold = true))
        y += 10f
        c.drawText("TO", marginL + 22f, y, serifPaint(9.5f, bold = true))
        y += 13f
        c.drawText("The PAO, Hyderabad for necessary action", marginL + 22f, y, serifPaint(9.5f, bold = true))
        y += 13f
        val copyPrefix = "Copy to the Principal "
        val copyPaint = serifPaint(9.5f, bold = true)
        c.drawText(copyPrefix, marginL + 22f, y, copyPaint)
        val underPaint = serifPaint(9.5f, bold = true).apply { isUnderlineText = true }
        c.drawText("${pkg.school.shortName} .", marginL + 22f + copyPaint.measureText(copyPrefix), y, underPaint)

        pdf.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // 2. CONSOLIDATED STATEMENT OF ACCOUNTS (Exact match to Balkonda Nov 2026)
    // -------------------------------------------------------------------------
    private fun drawConsolidatedStatement(pdf: PdfDocument, pkg: BillDocumentPackage) {
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val marginL = 24f
        val contentW = A4_WIDTH - 48f

        val h1 = serifPaint(12f, bold = true, align = Paint.Align.CENTER)
        val h2 = serifPaint(11.5f, bold = true, align = Paint.Align.CENTER)
        val h3 = serifPaint(12.5f, bold = true, align = Paint.Align.CENTER)
        val thPaint = serifPaint(8.8f, bold = true, align = Paint.Align.CENTER)
        val tdPaint = sansPaint(8.2f, bold = true, align = Paint.Align.CENTER)
        val borderPaint = strokePaint(0.9f)

        var y = 42f
        c.drawText(pkg.school.collegeHeaderName, A4_WIDTH / 2f, y, h1)
        y += 16f
        c.drawText("DISTRICT. ${pkg.school.district}          ${pkg.monthUpper}, ${pkg.bill.billYear}", A4_WIDTH / 2f, y, h2)
        y += 18f
        c.drawText("CONSOLIDATED  STATEMENT OF ACCOUNTS", A4_WIDTH / 2f, y, h3)
        y += 16f

        // 9 exact columns
        val colWidths = floatArrayOf(24f, 66f, 76f, 76f, 66f, 38f, 66f, 64f, contentW - 476f)
        val headers = listOf(
            "SI.\nNO",
            "Name Of the\nParty",
            "Bank Account\nName",
            "Account\nNumber",
            "IFSC Code",
            "Name\nof the\nBank",
            "Bank\nBranch",
            "PAN NO",
            "Amount in\nRs.Payable"
        )
        val headerH = 56f
        drawTableRow(c, marginL, y, colWidths, headerH, headers, thPaint, borderPaint)
        y += headerH

        pkg.entries.forEach { e ->
            val amt = IndianNumberToWords.formatIndianEqualsPaise(FinancialCalculator.parseDecimal(e.grossAmount))
            val cells = listOf(
                e.serialNo.toString(),
                e.consolidatedPartyName.ifBlank { e.vendorName },
                e.bankAccountName,
                e.accountNumber,
                e.ifscCode,
                e.bankName,
                e.branchName,
                e.panNumber,
                amt
            )
            val rowH = computeRowHeight(cells, colWidths, tdPaint, minHeight = 56f, lineHeight = 12f)
            drawTableRow(c, marginL, y, colWidths, rowH, cells, tdPaint, borderPaint)
            y += rowH
        }

        // Bottom TOTAL AMOUNT summary box under columns 7-8 & 9
        y += 4f
        val boxStartX = marginL + colWidths.slice(0..5).sum()
        val labelW = colWidths[6] + colWidths[7]
        val valueW = colWidths[8]
        val boxH = 34f
        c.drawRect(boxStartX, y, boxStartX + labelW, y + boxH, borderPaint)
        c.drawRect(boxStartX + labelW, y, boxStartX + labelW + valueW, y + boxH, borderPaint)
        drawCenteredCellText(c, "TOTAL AMOUNT", boxStartX, y, labelW, boxH, sansPaint(10f, bold = true, align = Paint.Align.CENTER))
        drawCenteredCellText(
            c,
            IndianNumberToWords.formatIndianEqualsPaise(pkg.summary.totalGross),
            boxStartX + labelW, y, valueW, boxH,
            sansPaint(9.5f, bold = true, align = Paint.Align.CENTER)
        )

        pdf.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // 3. STATEMENT OF BILLS INFORMATION AND AMOUNT CLAIMED
    // -------------------------------------------------------------------------
    private fun drawStatementOfBills(pdf: PdfDocument, pkg: BillDocumentPackage) {
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val marginL = 56f
        val contentW = A4_WIDTH - 112f

        val heading = serifPaint(11.5f, bold = true, align = Paint.Align.CENTER)
        val thPaint = serifPaint(8.5f, bold = true, align = Paint.Align.CENTER)
        val tdPaint = sansPaint(9f, bold = true, align = Paint.Align.CENTER)
        val borderPaint = strokePaint(1.0f)
        val outerBorder = strokePaint(2.0f)

        var y = 84f
        c.drawText("STATEMENT OF BILLS INFORMTION AND AMOUNT CLAIMED", A4_WIDTH / 2f, y, heading)
        y += 14f
        c.drawText(
            "${pkg.school.shortName} - ${pkg.monthUpper} ${pkg.bill.billYear}",
            A4_WIDTH / 2f, y, serifPaint(9f, bold = true, align = Paint.Align.CENTER)
        )
        y += 38f

        val tableTop = y
        val colWidths = floatArrayOf(34f, 108f, 56f, 66f, 64f, 52f, 38f, contentW - 418f)
        val headers = listOf(
            "S.NO",
            "NAME OF THE\nVENDOR",
            "INVOICE\nBILL NO",
            "DATE",
            "GROSS\nAMOUNT",
            "IT 1%&2%",
            "GST",
            "NET\nAMOUNT IN\nRS"
        )
        val headerH = 42f
        drawTableRow(c, marginL, y, colWidths, headerH, headers, thPaint, borderPaint)
        y += headerH

        pkg.entries.forEach { e ->
            val cells = listOf(
                e.serialNo.toString(),
                e.vendorName,
                e.invoiceNumber,
                e.billDate,
                IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(e.grossAmount)),
                IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(e.itAmount)),
                if (FinancialCalculator.parseDecimal(e.gstAmount).compareTo(BigDecimal.ZERO) == 0) "0.0"
                else IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(e.gstAmount)),
                IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(e.netPayableAmount)).replace(",", "")
            )
            val rowH = computeRowHeight(cells, colWidths, tdPaint, minHeight = 46f, lineHeight = 12f)
            drawTableRow(c, marginL, y, colWidths, rowH, cells, tdPaint, borderPaint)
            y += rowH
        }

        // TOTAL row
        val totalH = 28f
        val mergedW = colWidths[0] + colWidths[1] + colWidths[2] + colWidths[3]
        c.drawRect(marginL, y, marginL + mergedW, y + totalH, borderPaint)
        drawCenteredCellText(c, "TOTAL", marginL, y, mergedW, totalH, tdPaint)
        var x = marginL + mergedW
        val totalVals = listOf(
            IndianNumberToWords.formatIndianEqualsPaise(pkg.summary.totalGross),
            IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalItDeduction),
            if (pkg.summary.totalGst.compareTo(BigDecimal.ZERO) == 0) "0.0"
            else IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalGst),
            IndianNumberToWords.formatIndianEqualsPaise(pkg.summary.totalNetPayable)
        )
        for (i in 0..3) {
            val w = colWidths[4 + i]
            c.drawRect(x, y, x + w, y + totalH, borderPaint)
            drawCenteredCellText(c, totalVals[i], x, y, w, totalH, tdPaint)
            x += w
        }
        y += totalH

        // Thick outer frame matching reference
        c.drawRect(marginL, tableTop, marginL + contentW, y, outerBorder)

        pdf.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // 4. NON-DRAWL CERTIFICATE (Exact match to Non-Drawl_Certificate_NOV_2026)
    // -------------------------------------------------------------------------
    private fun drawNonDrawlCertificate(pdf: PdfDocument, pkg: BillDocumentPackage) {
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val headPaint = sansPaint(13f, bold = true, align = Paint.Align.CENTER)
        val titlePaint = sansPaint(14.5f, bold = true, align = Paint.Align.CENTER).apply { isUnderlineText = true }
        val bodyPaint = sansPaint(13.5f, bold = false)
        val bodyBoldUnder = sansPaint(14f, bold = true).apply { isUnderlineText = true }

        var y = 94f
        c.drawText(pkg.school.nonDrawlSchoolLine, A4_WIDTH / 2f, y, headPaint)
        y += 28f
        c.drawText(
            "${pkg.school.nonDrawlPlaceLine}                 DISTRICT:${pkg.school.district}",
            A4_WIDTH / 2f, y, headPaint
        )

        y += 88f
        c.drawText("Non-Drawl Certificate", A4_WIDTH / 2f, y, titlePaint)

        y += 42f
        val leftX = 68f
        val maxW = A4_WIDTH - 136f
        val grossCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalGross)
        val words = IndianNumberToWords.toNonDrawlWords(pkg.summary.totalGross)

        c.drawText("This is to certified that the Diet Bill preferred for the month of", leftX, y, bodyPaint)
        y += 32f
        val prefix = "${pkg.monthUpper} ${pkg.bill.billYear} for an amount of Rs "
        c.drawText(prefix, leftX, y, bodyPaint)
        c.drawText("$grossCompact/-", leftX + bodyPaint.measureText(prefix), y, bodyBoldUnder)
        y += 32f
        drawWrappedText(c, "($words) Is not drawn and claimed previously.", leftX, y, maxW, bodyPaint, 32f)

        pdf.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // 5. ADVANCE STAMPED RECEIPT (Exact match to ADVANCE_STAMPED_RECEIPT_Revised_Nov)
    // -------------------------------------------------------------------------
    private fun drawAdvanceStampedReceipt(pdf: PdfDocument, pkg: BillDocumentPackage) {
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val marginL = 72f
        val marginR = A4_WIDTH - 72f
        val linePaint = strokePaint(1.1f)

        // Top decorative horizontal rule matching reference
        c.drawLine(148f, 64f, A4_WIDTH - 148f, 64f, linePaint)

        val headUnder = serifPaint(16f, bold = true, align = Paint.Align.CENTER).apply { isUnderlineText = true }
        val titleUnder = serifPaint(15f, bold = true, align = Paint.Align.CENTER).apply { isUnderlineText = true }
        val bodySerif = serifPaint(13.5f, bold = false)
        val bodySerifBold = serifPaint(13.5f, bold = true)
        val rightNormal = serifPaint(13.5f, bold = false, align = Paint.Align.RIGHT)
        val rightBold = serifPaint(13.5f, bold = true, align = Paint.Align.RIGHT)
        val rightBoldUnder = serifPaint(13.5f, bold = true, align = Paint.Align.RIGHT).apply { isUnderlineText = true }

        var y = 104f
        c.drawText(pkg.school.principalReceiptTitle, A4_WIDTH / 2f, y, headUnder)
        y += 32f
        val distTitleCase = pkg.school.district.lowercase().replaceFirstChar { it.uppercase() }
        c.drawText("$distTitleCase :Dist", A4_WIDTH / 2f, y, headUnder)

        y += 92f
        c.drawText("ADVANCE STAMPED RECEIPT", A4_WIDTH / 2f, y, titleUnder)

        y += 52f
        val advCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalAdvance)
        val advWords = IndianNumberToWords.toAdvanceReceiptWords(pkg.summary.totalAdvance)
        val purpose = pkg.bill.advancePurpose.ifBlank { "LPG-RICE& MUTTON" }

        val fullParagraph = "        Received an amount of Rs.$advCompact/- ($advWords) from the P.A.O., Hyderabad towards $purpose charges for the month of ${pkg.monthTitleCase}, ${pkg.bill.billYear}."
        y = drawWrappedText(
            c, fullParagraph, marginL, y, marginR - marginL, bodySerif, 26f,
            boldTokens = listOf("Rs.$advCompact/-", "($advWords)", "P.A.O.,", purpose, pkg.monthTitleCase),
            boldPaint = bodySerifBold
        )

        // Revenue Stamp section
        val stampY = 488f
        c.drawText("Revenue Stamp", marginR, stampY, rightNormal)

        // Principal Signature section
        var sigY = 584f
        c.drawText("Signature of the Principal", marginR, sigY, rightNormal)
        sigY += 22f
        c.drawText("TGMRS/JC", marginR, sigY, rightNormal)
        sigY += 22f
        c.drawText(pkg.school.principalShortPlace, marginR, sigY, rightBold)
        sigY += 22f
        c.drawText("With seal", marginR, sigY, rightBoldUnder)

        // Bottom horizontal rule matching reference
        c.drawLine(148f, 756f, A4_WIDTH - 148f, 756f, linePaint)

        pdf.finishPage(page)
    }

    // -------------------------------------------------------------------------
    // 6 & 7. NACOF STOCK RECEIVED / KIRANA PMU BILL (Multi-page exact match)
    // -------------------------------------------------------------------------
    private fun drawNacofPmuStatement(
        pdf: PdfDocument,
        pkg: BillDocumentPackage,
        isKiranaFormat: Boolean
    ) {
        val marginL = 20f
        val contentW = A4_WIDTH - 40f
        val colWidths = floatArrayOf(34f, 154f, 58f, 52f, 66f, 62f, contentW - 426f)
        val headers = listOf(
            "Sl.No",
            "Name of the Item",
            "MRP Rate",
            "Discount",
            "Rate After\nDiscount",
            "Quantity",
            "Amount"
        )

        val borderPaint = strokePaint(0.9f)
        val boxPaint = strokePaint(1.1f)
        val thPaint = sansPaint(9f, bold = true, align = Paint.Align.CENTER)
        val tdCenter = sansPaint(8.8f, bold = false, align = Paint.Align.CENTER)
        val tdLeft = sansPaint(8.8f, bold = false, align = Paint.Align.LEFT)
        val tdAmtBold = sansPaint(9f, bold = true, align = Paint.Align.CENTER)
        val footerPaint = sansPaint(8f, bold = false, align = Paint.Align.CENTER)

        val lines = pkg.pmuLines
        // First page fits up to 23 rows matching reference, subsequent pages fit up to 24 rows
        val pagesData = mutableListOf<List<com.example.data.db.PmuBillLineEntity>>()
        if (lines.isEmpty()) {
            pagesData.add(emptyList())
        } else {
            var idx = 0
            var pageIdx = 0
            while (idx < lines.size) {
                val cap = if (pageIdx == 0) 23 else 24
                val end = minOf(idx + cap, lines.size)
                pagesData.add(lines.subList(idx, end))
                idx = end
                pageIdx++
            }
        }
        val totalPages = pagesData.size

        pagesData.forEachIndexed { pageIndex, pageLines ->
            val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageIndex + 1).create()
            val page = pdf.startPage(pageInfo)
            val c = page.canvas
            c.drawColor(Color.WHITE)

            var y = 34f
            if (pageIndex == 0) {
                y = 62f
                val schoolHeading = pkg.school.shortName.replace("&", "").replace("  ", " ").uppercase()
                c.drawText(schoolHeading, A4_WIDTH / 2f, y, sansPaint(15f, bold = true, align = Paint.Align.CENTER))
                y += 18f

                // Boxed title rectangle matching reference
                val boxTop = y
                val boxBottom = y + 48f
                c.drawRect(marginL, boxTop, marginL + contentW, boxBottom, boxPaint)
                val boxTitle = if (isKiranaFormat) {
                    "KIRANA BILL ENTRY - PMU BILL FORMAT (NACOF HYDERABAD)"
                } else {
                    "PROVISIONS STOCK RECEIVED FROM NACOF HYDERABAD"
                }
                c.drawText(boxTitle, A4_WIDTH / 2f, boxTop + 20f, sansPaint(12.5f, bold = true, align = Paint.Align.CENTER))
                c.drawText("${pkg.monthUpper},${pkg.bill.billYear}", A4_WIDTH / 2f, boxTop + 40f, sansPaint(12.5f, bold = true, align = Paint.Align.CENTER))

                y = boxBottom + 24f
                val indentText = "Indent IR   ${pkg.bill.indentNumber}"
                val metaPaint = sansPaint(10f, bold = true)
                c.drawText(indentText, marginL + 22f, y, metaPaint)
                c.drawLine(marginL + 4f, y + 3f, marginL + 195f, y + 3f, strokePaint(1.1f))
                c.drawText("Date: ${pkg.bill.indentDate}", marginL + contentW - 155f, y, metaPaint)
                y += 14f
            }

            // Repeating Table Header on every page
            val headerH = 38f
            drawTableRow(c, marginL, y, colWidths, headerH, headers, thPaint, borderPaint)
            y += headerH

            pageLines.forEach { item ->
                val mrpStr = IndianNumberToWords.formatStandardDecimal(FinancialCalculator.parseDecimal(item.mrpRate), 2)
                val discVal = FinancialCalculator.parseDecimal(item.discountPercent).stripTrailingZeros().toPlainString()
                val rateStr = IndianNumberToWords.formatStandardDecimal(FinancialCalculator.parseDecimal(item.rateAfterDiscount), 2)
                val qtyStr = IndianNumberToWords.formatStandardDecimal(FinancialCalculator.parseDecimal(item.quantity), 2)
                val amtStr = IndianNumberToWords.formatStandardDecimal(FinancialCalculator.parseDecimal(item.amount), 2)

                val rowH = 22.5f
                var x = marginL
                val values = listOf(item.slNo.toString(), item.itemName, mrpStr, "$discVal%", rateStr, qtyStr, amtStr)
                for (col in values.indices) {
                    val w = colWidths[col]
                    c.drawRect(x, y, x + w, y + rowH, borderPaint)
                    when (col) {
                        1 -> drawLeftAlignedCellText(c, values[col], x + 4f, y, w - 8f, rowH, tdLeft)
                        6 -> drawCenteredCellText(c, values[col], x, y, w, rowH, tdAmtBold)
                        else -> drawCenteredCellText(c, values[col], x, y, w, rowH, tdCenter)
                    }
                    x += w
                }
                y += rowH
            }

            // TOTAL AMOUNT Row on final page
            if (pageIndex == totalPages - 1) {
                val totalH = 24f
                val mergedW = colWidths.slice(0..5).sum()
                c.drawRect(marginL, y, marginL + mergedW, y + totalH, borderPaint)
                c.drawRect(marginL + mergedW, y, marginL + contentW, y + totalH, borderPaint)
                drawCenteredCellText(c, "TOTAL AMOUNT", marginL, y, mergedW, totalH, sansPaint(9.5f, bold = true, align = Paint.Align.CENTER))
                drawCenteredCellText(
                    c,
                    IndianNumberToWords.formatStandardDecimal(pkg.summary.pmuTotalAmount, 2),
                    marginL + mergedW, y, colWidths[6], totalH,
                    sansPaint(9.5f, bold = true, align = Paint.Align.CENTER)
                )
            }

            // Page X of Y footer matching reference
            c.drawText("Page ${pageIndex + 1} of $totalPages", A4_WIDTH / 2f, A4_HEIGHT - 18f, footerPaint)
            pdf.finishPage(page)
        }
    }

    // -------------------------------------------------------------------------
    // Drawing & Typography Helpers
    // -------------------------------------------------------------------------
    private fun serifPaint(size: Float, bold: Boolean = false, italic: Boolean = false, align: Paint.Align = Paint.Align.LEFT): Paint {
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = size
            typeface = Typeface.create(Typeface.SERIF, style)
            textAlign = align
        }
    }

    private fun sansPaint(size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = size
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            textAlign = align
        }
    }

    private fun strokePaint(width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = width
    }

    private fun wrapText(text: String, maxWidth: Float, paint: Paint): List<String> {
        val out = mutableListOf<String>()
        text.split("\n").forEach { rawLine ->
            val words = rawLine.split(" ")
            var current = ""
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) out.add(current)
                    // Break ultra-long tokens (like 15-digit account numbers if narrow)
                    if (paint.measureText(word) > maxWidth) {
                        var rem = word
                        while (rem.isNotEmpty()) {
                            val count = paint.breakText(rem, true, maxWidth, null).coerceAtLeast(1)
                            out.add(rem.substring(0, count))
                            rem = rem.substring(count)
                        }
                        current = ""
                    } else {
                        current = word
                    }
                }
            }
            if (current.isNotEmpty() || rawLine.isEmpty()) out.add(current)
        }
        return out
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float,
        boldTokens: List<String> = emptyList(),
        boldPaint: Paint? = null
    ): Float {
        val lines = wrapText(text, maxWidth, paint)
        var y = startY
        lines.forEach { line ->
            if (boldTokens.isEmpty() || boldPaint == null) {
                canvas.drawText(line, x, y, paint)
            } else {
                // Draw line with highlighted bold tokens
                var cursorX = x
                var idx = 0
                while (idx < line.length) {
                    val match = boldTokens
                        .mapNotNull { tok ->
                            val pos = line.indexOf(tok, idx)
                            if (pos >= 0) pos to tok else null
                        }
                        .minByOrNull { it.first }
                    if (match == null) {
                        canvas.drawText(line.substring(idx), cursorX, y, paint)
                        break
                    } else {
                        if (match.first > idx) {
                            val normalSeg = line.substring(idx, match.first)
                            canvas.drawText(normalSeg, cursorX, y, paint)
                            cursorX += paint.measureText(normalSeg)
                        }
                        canvas.drawText(match.second, cursorX, y, boldPaint)
                        cursorX += boldPaint.measureText(match.second)
                        idx = match.first + match.second.length
                    }
                }
            }
            y += lineHeight
        }
        return y
    }

    private fun computeRowHeight(
        cells: List<String>,
        colWidths: FloatArray,
        paint: Paint,
        minHeight: Float,
        lineHeight: Float
    ): Float {
        var maxLines = 1
        for (i in cells.indices) {
            val lines = wrapText(cells[i], (colWidths[i] - 6f).coerceAtLeast(10f), paint)
            if (lines.size > maxLines) maxLines = lines.size
        }
        return maxOf(minHeight, maxLines * lineHeight + 10f)
    }

    private fun drawTableRow(
        canvas: Canvas,
        startX: Float,
        topY: Float,
        colWidths: FloatArray,
        rowHeight: Float,
        cells: List<String>,
        textPaint: Paint,
        borderPaint: Paint
    ) {
        var x = startX
        for (i in cells.indices) {
            val w = colWidths[i]
            canvas.drawRect(x, topY, x + w, topY + rowHeight, borderPaint)
            drawCenteredCellText(canvas, cells[i], x, topY, w, rowHeight, textPaint)
            x += w
        }
    }

    private fun drawCenteredCellText(
        canvas: Canvas,
        text: String,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        paint: Paint
    ) {
        val lines = wrapText(text, (width - 6f).coerceAtLeast(10f), paint)
        val lineH = paint.textSize + 2.5f
        val totalTextH = lines.size * lineH
        var y = top + (height - totalTextH) / 2f + paint.textSize - 1f
        val centerX = left + width / 2f
        val prevAlign = paint.textAlign
        paint.textAlign = Paint.Align.CENTER
        lines.forEach { line ->
            canvas.drawText(line, centerX, y, paint)
            y += lineH
        }
        paint.textAlign = prevAlign
    }

    private fun drawLeftAlignedCellText(
        canvas: Canvas,
        text: String,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        paint: Paint
    ) {
        val lines = wrapText(text, width.coerceAtLeast(10f), paint)
        val lineH = paint.textSize + 2f
        val totalTextH = lines.size * lineH
        var y = top + (height - totalTextH) / 2f + paint.textSize - 1f
        val prevAlign = paint.textAlign
        paint.textAlign = Paint.Align.LEFT
        lines.forEach { line ->
            canvas.drawText(line, left, y, paint)
            y += lineH
        }
        paint.textAlign = prevAlign
    }
}
