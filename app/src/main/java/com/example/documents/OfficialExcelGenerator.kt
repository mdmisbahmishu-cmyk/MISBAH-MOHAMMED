package com.example.documents

import com.example.documents.OoxmlWorkbookBuilder.StyleId
import com.example.domain.FinancialCalculator
import com.example.domain.IndianNumberToWords
import java.io.File

/**
 * Generates exact official Excel (.xlsx) workbooks for all 7 TGMREIS master templates.
 * Preserves live formulas, text-formatted account/IFSC/PAN/invoice fields, protected calculated cells,
 * unlocked input cells, A4 print setup, and single-sheet clean print layout.
 */
object OfficialExcelGenerator {

    fun generate(
        docType: OfficialDocumentType,
        pkg: BillDocumentPackage,
        outputFile: File
    ): File {
        return when (docType) {
            OfficialDocumentType.PROCEEDINGS_FINANCE_OFFICER -> buildProceedings(pkg, outputFile)
            OfficialDocumentType.CONSOLIDATED_STATEMENT -> buildConsolidatedStatement(pkg, outputFile)
            OfficialDocumentType.STATEMENT_OF_BILLS -> buildStatementOfBills(pkg, outputFile)
            OfficialDocumentType.NON_DRAWL_CERTIFICATE -> buildNonDrawlCertificate(pkg, outputFile)
            OfficialDocumentType.ADVANCE_STAMPED_RECEIPT -> buildAdvanceStampedReceipt(pkg, outputFile)
            OfficialDocumentType.KIRANA_PMU_BILL -> buildNacofPmuWorkbook(pkg, outputFile, isKiranaFormat = true)
            OfficialDocumentType.NACOF_STOCK_RECEIVED -> buildNacofPmuWorkbook(pkg, outputFile, isKiranaFormat = false)
        }
    }

    private fun buildProceedings(pkg: BillDocumentPackage, outputFile: File): File {
        val wb = OoxmlWorkbookBuilder(
            sheetName = "Proceedings_POA",
            columnWidths = listOf(7.0, 26.0, 20.0, 15.0, 14.0, 11.0, 9.0, 14.0)
        )
        var r = 1
        wb.setCellText(r, 1, "PROCEEDINGS OF THE FINANCE OFFICER", StyleId.TITLE_CENTER); wb.merge(r, 1, r, 8); wb.setRowHeight(r, 22.0); r++
        wb.setCellText(r, 1, "TELANGANA MINORITIES RESIDENTIAL EDUCATIONAL INSTITUTIONS SOCIETY (TGMREIS), HYDERABAD", StyleId.SUBTITLE_CENTER); wb.merge(r, 1, r, 8); wb.setRowHeight(r, 20.0); r++
        wb.setCellText(r, 1, "Present: Sri. FINANCE OFFICER TGMREIS", StyleId.SUBTITLE_CENTER); wb.merge(r, 1, r, 8); r++

        val procGap = if (pkg.bill.procNumber.isBlank()) "           " else " ${pkg.bill.procNumber} "
        wb.setCellText(r, 1, "${pkg.school.procPrefix}$procGap${pkg.school.procSuffix}${pkg.bill.billYear} :", StyleId.BODY_BOLD_LEFT); wb.merge(r, 1, r, 5)
        wb.setCellText(r, 6, "Dated: ${pkg.bill.procDate}", StyleId.BODY_BOLD_RIGHT); wb.merge(r, 6, r, 8); r++

        wb.setCellText(r, 1, "Sub:-", StyleId.BODY_BOLD_LEFT)
        wb.setCellText(r, 2, "TGMREIS- Payment of the Diet charges of ${pkg.school.shortName} ${pkg.school.district} Dist for the month of ${pkg.monthUpper} ${pkg.bill.billYear} sanction of Diet charges – orders –issued-Reg.", StyleId.BODY_BOLD_LEFT)
        wb.merge(r, 2, r, 8); wb.setRowHeight(r, 30.0); r++

        listOf(pkg.school.readRef1, pkg.school.readRef2, pkg.school.readRef3, pkg.school.readRef4).forEachIndexed { idx, ref ->
            if (idx == 0) wb.setCellText(r, 1, "Read:-", StyleId.BODY_BOLD_LEFT)
            wb.setCellText(r, 2, ref, StyleId.BODY_LEFT); wb.merge(r, 2, r, 8); r++
        }

        r++
        wb.setCellText(r, 1, "ORDER:", StyleId.BODY_BOLD_LEFT); wb.merge(r, 1, r, 8); r++
        val grossCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalGross)
        val grossWords = IndianNumberToWords.toRupeesWords(pkg.summary.totalGross, includePeriod = false)
        val itCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalItDeduction)
        val itWords = IndianNumberToWords.toRupeesWords(pkg.summary.totalItDeduction, includePeriod = false)
        val netCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalNetPayable)
        val netWords = IndianNumberToWords.toRupeesWords(pkg.summary.totalNetPayable, includePeriod = false)

        wb.setCellText(
            r, 1,
            "Vide reference 1st cited, the District Purchase Committee (DPC) has fixed the prices of the items supplied to the Residential Schools in the District. Hence, sanction is hereby accorded for an amount of Rs. $grossCompact/- ($grossWords) towards the payment of Diet Charges of ${pkg.school.name}, for the month of ${pkg.monthTitleCase} ${pkg.bill.billYear}. Out of the above amount, IT of Rs. $itCompact/- ($itWords) is deducted, and the balance amount of Rs. $netCompact/- ($netWords) is payable to the concerned vendors. The payment shall be made to the following beneficiaries as shown below:",
            StyleId.BODY_BOLD_LEFT
        )
        wb.merge(r, 1, r, 8); wb.setRowHeight(r, 78.0); r += 2

        val headers = listOf("S. No", "Name of the vendors", "Account number", "IFS Code", "Gross Amount", "IT 1%/ 2%", "GST", "Net Amount in Rs.")
        headers.forEachIndexed { idx, title -> wb.setCellText(r, idx + 1, title, StyleId.TABLE_HEADER) }
        wb.setRowHeight(r, 28.0); r++

        val startDataRow = r
        pkg.entries.forEach { e ->
            val gross = FinancialCalculator.parseDecimal(e.grossAmount).toDouble()
            val itAmt = FinancialCalculator.parseDecimal(e.itAmount).toDouble()
            val gst = FinancialCalculator.parseDecimal(e.gstAmount).toDouble()
            val net = FinancialCalculator.parseDecimal(e.netPayableAmount).toDouble()

            wb.setCellText(r, 1, e.serialNo.toString(), StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 2, e.vendorName, StyleId.TEXT_UNLOCKED_LEFT)
            wb.setCellText(r, 3, e.accountNumber, StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 4, e.ifscCode, StyleId.TEXT_LOCKED_CENTER)
            wb.setCellNumber(r, 5, gross, StyleId.NUM_UNLOCKED_DEC2)
            wb.setCellNumber(r, 6, itAmt, StyleId.NUM_UNLOCKED_DEC2)
            wb.setCellNumber(r, 7, gst, StyleId.NUM_UNLOCKED_DEC2)
            wb.setCellFormula(r, 8, "ROUND(E$r-F$r,2)", net, StyleId.NUM_LOCKED_INT)
            wb.setRowHeight(r, 26.0)
            r++
        }
        val endDataRow = (r - 1).coerceAtLeast(startDataRow)

        wb.setCellText(r, 1, "Total", StyleId.TABLE_HEADER)
        for (c in 2..4) wb.setCellText(r, c, "", StyleId.TABLE_HEADER)
        wb.merge(r, 1, r, 4)
        wb.setCellFormula(r, 5, "SUM(E$startDataRow:E$endDataRow)", pkg.summary.totalGross.toDouble(), StyleId.NUM_LOCKED_DEC2)
        wb.setCellFormula(r, 6, "SUM(F$startDataRow:F$endDataRow)", pkg.summary.totalItDeduction.toDouble(), StyleId.NUM_LOCKED_INT)
        wb.setCellFormula(r, 7, "SUM(G$startDataRow:G$endDataRow)", pkg.summary.totalGst.toDouble(), StyleId.NUM_LOCKED_INT)
        wb.setCellFormula(r, 8, "SUM(H$startDataRow:H$endDataRow)", pkg.summary.totalNetPayable.toDouble(), StyleId.NUM_LOCKED_INT)
        wb.setRowHeight(r, 24.0); r += 2

        wb.setCellText(r, 1, "Certified that no part of the amount has not been claimed previously.", StyleId.BODY_BOLD_LEFT); wb.merge(r, 1, r, 8); r++
        wb.setCellText(r, 1, "The above sanctioned amount shall be debited to the following Head of Account", StyleId.BODY_BOLD_LEFT); wb.merge(r, 1, r, 8); r++
        listOf(pkg.school.headLine1, pkg.school.headLine2, pkg.school.headLine3, pkg.school.headLine4, pkg.school.headLine5).forEachIndexed { idx, line ->
            wb.setCellText(r, 1, line, StyleId.BODY_BOLD_LEFT); wb.merge(r, 1, r, 5)
            if (idx == 4) {
                wb.setCellText(r, 6, "Finance Officer", StyleId.BODY_BOLD_RIGHT); wb.merge(r, 6, r, 8)
            }
            r++
        }
        wb.setCellText(r, 6, "TGMREIS", StyleId.BODY_BOLD_RIGHT); wb.merge(r, 6, r, 8); r++
        wb.setCellText(r, 1, "TO", StyleId.BODY_BOLD_LEFT); wb.merge(r, 1, r, 8); r++
        wb.setCellText(r, 1, "The PAO, Hyderabad for necessary action", StyleId.BODY_BOLD_LEFT); wb.merge(r, 1, r, 8); r++
        wb.setCellText(r, 1, "Copy to the Principal ${pkg.school.shortName} .", StyleId.BODY_BOLD_LEFT); wb.merge(r, 1, r, 8)

        return wb.writeTo(outputFile)
    }

    private fun buildConsolidatedStatement(pkg: BillDocumentPackage, outputFile: File): File {
        val wb = OoxmlWorkbookBuilder(
            sheetName = "Consolidated_Statement",
            columnWidths = listOf(6.0, 20.0, 22.0, 20.0, 15.0, 10.0, 18.0, 14.0, 16.0)
        )
        var r = 1
        wb.setCellText(r, 1, pkg.school.collegeHeaderName, StyleId.TITLE_CENTER); wb.merge(r, 1, r, 9); wb.setRowHeight(r, 24.0); r++
        wb.setCellText(r, 1, "DISTRICT. ${pkg.school.district}          ${pkg.monthUpper}, ${pkg.bill.billYear}", StyleId.SUBTITLE_CENTER); wb.merge(r, 1, r, 9); r++
        wb.setCellText(r, 1, "CONSOLIDATED STATEMENT OF ACCOUNTS", StyleId.TITLE_CENTER); wb.merge(r, 1, r, 9); wb.setRowHeight(r, 24.0); r += 2

        val headers = listOf("SI. NO", "Name Of the Party", "Bank Account Name", "Account Number", "IFSC Code", "Name of the Bank", "Bank Branch", "PAN NO", "Amount in Rs.Payable")
        headers.forEachIndexed { idx, h -> wb.setCellText(r, idx + 1, h, StyleId.TABLE_HEADER) }
        wb.setRowHeight(r, 34.0); r++

        val startRow = r
        pkg.entries.forEach { e ->
            wb.setCellText(r, 1, e.serialNo.toString(), StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 2, e.consolidatedPartyName.ifBlank { e.vendorName }, StyleId.TEXT_UNLOCKED_CENTER)
            wb.setCellText(r, 3, e.bankAccountName, StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 4, e.accountNumber, StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 5, e.ifscCode, StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 6, e.bankName, StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 7, e.branchName, StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 8, e.panNumber, StyleId.TEXT_LOCKED_CENTER)
            wb.setCellNumber(r, 9, FinancialCalculator.parseDecimal(e.grossAmount).toDouble(), StyleId.NUM_LOCKED_EQ00)
            wb.setRowHeight(r, 34.0)
            r++
        }
        val endRow = (r - 1).coerceAtLeast(startRow)

        wb.setCellText(r, 7, "TOTAL AMOUNT", StyleId.TABLE_HEADER)
        wb.setCellText(r, 8, "", StyleId.TABLE_HEADER)
        wb.merge(r, 7, r, 8)
        wb.setCellFormula(r, 9, "SUM(I$startRow:I$endRow)", pkg.summary.totalGross.toDouble(), StyleId.NUM_LOCKED_EQ00)
        wb.setRowHeight(r, 28.0)

        return wb.writeTo(outputFile)
    }

    private fun buildStatementOfBills(pkg: BillDocumentPackage, outputFile: File): File {
        val wb = OoxmlWorkbookBuilder(
            sheetName = "Bills_Claimed",
            columnWidths = listOf(7.0, 26.0, 14.0, 14.0, 14.0, 12.0, 10.0, 16.0)
        )
        var r = 1
        wb.setCellText(r, 1, "STATEMENT OF BILLS INFORMTION AND AMOUNT CLAIMED", StyleId.TITLE_CENTER); wb.merge(r, 1, r, 8); wb.setRowHeight(r, 24.0); r++
        wb.setCellText(r, 1, "${pkg.school.shortName} - ${pkg.monthUpper} ${pkg.bill.billYear}", StyleId.SUBTITLE_CENTER); wb.merge(r, 1, r, 8); r += 2

        val headers = listOf("S.NO", "NAME OF THE VENDOR", "INVOICE BILL NO", "DATE", "GROSS AMOUNT", "IT 1%&2%", "GST", "NET AMOUNT IN RS")
        headers.forEachIndexed { idx, h -> wb.setCellText(r, idx + 1, h, StyleId.TABLE_HEADER) }
        wb.setRowHeight(r, 30.0); r++

        val startRow = r
        pkg.entries.forEach { e ->
            val gross = FinancialCalculator.parseDecimal(e.grossAmount).toDouble()
            val itAmt = FinancialCalculator.parseDecimal(e.itAmount).toDouble()
            val gst = FinancialCalculator.parseDecimal(e.gstAmount).toDouble()
            val net = FinancialCalculator.parseDecimal(e.netPayableAmount).toDouble()

            wb.setCellText(r, 1, e.serialNo.toString(), StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 2, e.vendorName, StyleId.TEXT_UNLOCKED_CENTER)
            wb.setCellText(r, 3, e.invoiceNumber, StyleId.TEXT_UNLOCKED_CENTER)
            wb.setCellText(r, 4, e.billDate, StyleId.TEXT_UNLOCKED_CENTER)
            wb.setCellNumber(r, 5, gross, StyleId.NUM_UNLOCKED_DEC2)
            wb.setCellNumber(r, 6, itAmt, StyleId.NUM_UNLOCKED_DEC2)
            wb.setCellNumber(r, 7, gst, StyleId.NUM_UNLOCKED_DEC2)
            wb.setCellFormula(r, 8, "ROUND(E$r-F$r,2)", net, StyleId.NUM_LOCKED_INT)
            wb.setRowHeight(r, 28.0)
            r++
        }
        val endRow = (r - 1).coerceAtLeast(startRow)

        wb.setCellText(r, 1, "TOTAL", StyleId.TABLE_HEADER)
        for (c in 2..4) wb.setCellText(r, c, "", StyleId.TABLE_HEADER)
        wb.merge(r, 1, r, 4)
        wb.setCellFormula(r, 5, "SUM(E$startRow:E$endRow)", pkg.summary.totalGross.toDouble(), StyleId.NUM_LOCKED_EQ00)
        wb.setCellFormula(r, 6, "SUM(F$startRow:F$endRow)", pkg.summary.totalItDeduction.toDouble(), StyleId.NUM_LOCKED_INT)
        wb.setCellFormula(r, 7, "SUM(G$startRow:G$endRow)", pkg.summary.totalGst.toDouble(), StyleId.NUM_LOCKED_DEC2)
        wb.setCellFormula(r, 8, "SUM(H$startRow:H$endRow)", pkg.summary.totalNetPayable.toDouble(), StyleId.NUM_LOCKED_EQ00)
        wb.setRowHeight(r, 26.0)

        return wb.writeTo(outputFile)
    }

    private fun buildNonDrawlCertificate(pkg: BillDocumentPackage, outputFile: File): File {
        val wb = OoxmlWorkbookBuilder(
            sheetName = "Non_Drawl_Certificate",
            columnWidths = listOf(18.0, 24.0, 24.0, 18.0)
        )
        wb.setCellText(2, 1, pkg.school.nonDrawlSchoolLine, StyleId.TITLE_CENTER); wb.merge(2, 1, 2, 4); wb.setRowHeight(2, 26.0)
        wb.setCellText(3, 1, "${pkg.school.nonDrawlPlaceLine}                 DISTRICT:${pkg.school.district}", StyleId.SUBTITLE_CENTER); wb.merge(3, 1, 3, 4); wb.setRowHeight(3, 24.0)
        wb.setCellText(6, 1, "Non-Drawl Certificate", StyleId.BODY_BOLD_UNDER_CENTER); wb.merge(6, 1, 6, 4); wb.setRowHeight(6, 28.0)

        val grossCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalGross)
        val words = IndianNumberToWords.toNonDrawlWords(pkg.summary.totalGross)
        wb.setCellText(
            8, 1,
            "This is to certified that the Diet Bill preferred for the month of ${pkg.monthUpper} ${pkg.bill.billYear} for an amount of Rs $grossCompact/- ($words) Is not drawn and claimed previously.",
            StyleId.BODY_LEFT
        )
        wb.merge(8, 1, 10, 4); wb.setRowHeight(8, 30.0); wb.setRowHeight(9, 30.0); wb.setRowHeight(10, 30.0)
        return wb.writeTo(outputFile)
    }

    private fun buildAdvanceStampedReceipt(pkg: BillDocumentPackage, outputFile: File): File {
        val wb = OoxmlWorkbookBuilder(
            sheetName = "Advance_Stamped_Receipt",
            columnWidths = listOf(18.0, 24.0, 24.0, 20.0)
        )
        val distTitleCase = pkg.school.district.lowercase().replaceFirstChar { it.uppercase() }
        wb.setCellText(2, 1, pkg.school.principalReceiptTitle, StyleId.BODY_BOLD_UNDER_CENTER); wb.merge(2, 1, 2, 4); wb.setRowHeight(2, 26.0)
        wb.setCellText(3, 1, "$distTitleCase :Dist", StyleId.BODY_BOLD_UNDER_CENTER); wb.merge(3, 1, 3, 4); wb.setRowHeight(3, 24.0)
        wb.setCellText(6, 1, "ADVANCE STAMPED RECEIPT", StyleId.BODY_BOLD_UNDER_CENTER); wb.merge(6, 1, 6, 4); wb.setRowHeight(6, 28.0)

        val advCompact = IndianNumberToWords.formatIndianRupeesCompact(pkg.summary.totalAdvance)
        val advWords = IndianNumberToWords.toAdvanceReceiptWords(pkg.summary.totalAdvance)
        val purpose = pkg.bill.advancePurpose.ifBlank { "LPG-RICE& MUTTON" }
        wb.setCellText(
            8, 1,
            "Received an amount of Rs.$advCompact/- ($advWords) from the P.A.O., Hyderabad towards $purpose charges for the month of ${pkg.monthTitleCase}, ${pkg.bill.billYear}.",
            StyleId.BODY_LEFT
        )
        wb.merge(8, 1, 10, 4); wb.setRowHeight(8, 28.0); wb.setRowHeight(9, 28.0); wb.setRowHeight(10, 28.0)

        wb.setCellText(16, 3, "Revenue Stamp", StyleId.BODY_RIGHT); wb.merge(16, 3, 16, 4)
        wb.setCellText(21, 3, "Signature of the Principal", StyleId.BODY_RIGHT); wb.merge(21, 3, 21, 4)
        wb.setCellText(22, 3, "TGMRS/JC", StyleId.BODY_RIGHT); wb.merge(22, 3, 22, 4)
        wb.setCellText(23, 3, pkg.school.principalShortPlace, StyleId.BODY_BOLD_RIGHT); wb.merge(23, 3, 23, 4)
        wb.setCellText(24, 3, "With seal", StyleId.BODY_BOLD_RIGHT); wb.merge(24, 3, 24, 4)

        return wb.writeTo(outputFile)
    }

    private fun buildNacofPmuWorkbook(
        pkg: BillDocumentPackage,
        outputFile: File,
        isKiranaFormat: Boolean
    ): File {
        val wb = OoxmlWorkbookBuilder(
            sheetName = if (isKiranaFormat) "Kirana_PMU_Bill" else "NACOF_Stock_Received",
            columnWidths = listOf(7.0, 32.0, 12.0, 11.0, 15.0, 12.0, 16.0),
            repeatHeaderRows = "\$6:\$6"
        )
        val schoolHeading = pkg.school.shortName.replace("&", "").replace("  ", " ").uppercase()
        wb.setCellText(1, 1, schoolHeading, StyleId.TITLE_CENTER); wb.merge(1, 1, 1, 7); wb.setRowHeight(1, 24.0)

        val title = if (isKiranaFormat) {
            "KIRANA BILL ENTRY - PMU BILL FORMAT (NACOF HYDERABAD)\n${pkg.monthUpper},${pkg.bill.billYear}"
        } else {
            "PROVISIONS STOCK RECEIVED FROM NACOF HYDERABAD\n${pkg.monthUpper},${pkg.bill.billYear}"
        }
        wb.setCellText(2, 1, title, StyleId.BOX_TITLE_CENTER)
        for (c in 2..7) wb.setCellText(2, c, "", StyleId.BOX_TITLE_CENTER)
        wb.merge(2, 1, 3, 7); wb.setRowHeight(2, 22.0); wb.setRowHeight(3, 22.0)

        wb.setCellText(5, 1, "Indent IR   ${pkg.bill.indentNumber}", StyleId.BODY_BOLD_LEFT); wb.merge(5, 1, 5, 4)
        wb.setCellText(5, 5, "Date: ${pkg.bill.indentDate}", StyleId.BODY_BOLD_RIGHT); wb.merge(5, 5, 5, 7); wb.setRowHeight(5, 22.0)

        val headers = listOf("Sl.No", "Name of the Item", "MRP Rate", "Discount", "Rate After Discount", "Quantity", "Amount")
        headers.forEachIndexed { idx, h -> wb.setCellText(6, idx + 1, h, StyleId.TABLE_HEADER) }
        wb.setRowHeight(6, 28.0)

        var r = 7
        val startRow = r
        pkg.pmuLines.forEach { item ->
            val mrp = FinancialCalculator.parseDecimal(item.mrpRate).toDouble()
            val disc = FinancialCalculator.parseDecimal(item.discountPercent).toDouble()
            val rateAfter = FinancialCalculator.parseDecimal(item.rateAfterDiscount).toDouble()
            val qty = FinancialCalculator.parseDecimal(item.quantity).toDouble()
            val amt = FinancialCalculator.parseDecimal(item.amount).toDouble()

            wb.setCellText(r, 1, item.slNo.toString(), StyleId.TEXT_LOCKED_CENTER)
            wb.setCellText(r, 2, item.itemName, StyleId.TEXT_UNLOCKED_LEFT)
            wb.setCellNumber(r, 3, mrp, StyleId.NUM_UNLOCKED_DEC2)
            wb.setCellNumber(r, 4, disc, StyleId.PCT_UNLOCKED)
            // Live protected Excel formulas for Rate After Discount & Amount
            wb.setCellFormula(r, 5, "ROUND(C$r-(C$r*D$r/100),2)", rateAfter, StyleId.NUM_LOCKED_DEC2)
            wb.setCellNumber(r, 6, qty, StyleId.NUM_UNLOCKED_DEC2)
            wb.setCellFormula(r, 7, "ROUND(E$r*F$r,2)", amt, StyleId.NUM_LOCKED_DEC2)
            wb.setRowHeight(r, 21.0)
            r++
        }
        val endRow = (r - 1).coerceAtLeast(startRow)

        wb.setCellText(r, 1, "TOTAL AMOUNT", StyleId.TABLE_HEADER)
        for (c in 2..6) wb.setCellText(r, c, "", StyleId.TABLE_HEADER)
        wb.merge(r, 1, r, 6)
        wb.setCellFormula(r, 7, "SUM(G$startRow:G$endRow)", pkg.summary.pmuTotalAmount.toDouble(), StyleId.NUM_LOCKED_DEC2)
        wb.setRowHeight(r, 24.0)

        return wb.writeTo(outputFile)
    }
}
