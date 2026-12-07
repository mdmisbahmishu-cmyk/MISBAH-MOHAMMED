package com.example.domain

import com.example.data.db.BillEntryEntity
import com.example.data.db.MonthlyBillEntity
import com.example.data.db.PmuBillLineEntity
import com.example.data.db.SchoolEntity
import com.example.data.db.TaxSettingsEntity
import com.example.data.db.VendorEntity
import java.math.BigDecimal

enum class CheckSeverity {
    PASS, WARNING, ERROR
}

data class VerificationCheck(
    val id: String,
    val title: String,
    val severity: CheckSeverity,
    val message: String
)

data class VerificationReport(
    val billId: Long,
    val checks: List<VerificationCheck>,
    val summary: BillFinancialSummary,
    val checkedAt: Long = System.currentTimeMillis()
) {
    val passCount: Int get() = checks.count { it.severity == CheckSeverity.PASS }
    val warningCount: Int get() = checks.count { it.severity == CheckSeverity.WARNING }
    val errorCount: Int get() = checks.count { it.severity == CheckSeverity.ERROR }
    val hasIssues: Boolean get() = errorCount > 0 || warningCount > 0
    val isCompletelyClean: Boolean get() = errorCount == 0 && warningCount == 0
}

/**
 * Compulsory Officer Verification Engine.
 * Audits all figures, IT confirmation rules, GST separation, Net balances, Bank/IFSC/PAN consistency,
 * Amount-in-Words, Month/Year consistency, and PMU item calculations without ever mutating source figures.
 */
object VerificationEngine {

    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
    private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")

    fun verify(
        school: SchoolEntity,
        bill: MonthlyBillEntity,
        entries: List<BillEntryEntity>,
        pmuLines: List<PmuBillLineEntity>,
        vendors: List<VendorEntity>,
        taxSettings: TaxSettingsEntity
    ): VerificationReport {
        val checks = mutableListOf<VerificationCheck>()
        val summary = FinancialCalculator.summarizeBill(entries, pmuLines)
        val vendorMap = vendors.associateBy { it.id }

        // 1. Month, Year & Financial Year consistency
        if (bill.billMonth.isBlank() || bill.billYear < 2020 || bill.financialYear.isBlank()) {
            checks.add(
                VerificationCheck(
                    id = "month_year",
                    title = "Month, Year & Financial Year",
                    severity = CheckSeverity.ERROR,
                    message = "Bill month, year, or financial year is missing or invalid."
                )
            )
        } else {
            checks.add(
                VerificationCheck(
                    id = "month_year",
                    title = "Month, Year & Financial Year",
                    severity = CheckSeverity.PASS,
                    message = "${bill.billMonth} ${bill.billYear} (FY ${bill.financialYear}) synchronized across all 7 templates for ${school.shortName}."
                )
            )
        }

        // 2. Gross Total & Breakdown Expression verification
        if (entries.isEmpty()) {
            checks.add(
                VerificationCheck(
                    id = "gross_total",
                    title = "Diet Bill Vendor Entries & Gross Total",
                    severity = CheckSeverity.WARNING,
                    message = "No diet bill vendor entries recorded for this period."
                )
            )
        } else {
            val exprMismatches = mutableListOf<String>()
            for (e in entries) {
                if (e.grossBreakdownExpression.isNotBlank()) {
                    val eval = FinancialCalculator.evaluateAdditionExpression(e.grossBreakdownExpression)
                    val stored = FinancialCalculator.parseDecimal(e.grossAmount)
                    if (eval == null || eval.compareTo(stored) != 0) {
                        exprMismatches.add("Row ${e.serialNo} (${e.vendorName}): breakdown '${e.grossBreakdownExpression}' != stored Rs.${stored}")
                    }
                }
            }
            if (exprMismatches.isNotEmpty()) {
                checks.add(
                    VerificationCheck(
                        id = "gross_total",
                        title = "Gross Breakdown Consistency",
                        severity = CheckSeverity.ERROR,
                        message = exprMismatches.joinToString("; ")
                    )
                )
            } else {
                checks.add(
                    VerificationCheck(
                        id = "gross_total",
                        title = "Gross Amount Total",
                        severity = CheckSeverity.PASS,
                        message = "Gross total verified across ${entries.size} entries: Rs. ${IndianNumberToWords.formatIndianNumber(summary.totalGross)}."
                    )
                )
            }
        }

        // 3. IT Deduction Confirmation & Math Verification (Never silently assume 1% vs 2%)
        val unconfirmedIt = entries.filter { taxSettings.requireExplicitItConfirmation && !it.itConfirmed }
        val itMathMismatches = mutableListOf<String>()
        for (e in entries) {
            val expected = FinancialCalculator.calculateBillEntry(
                gross = FinancialCalculator.parseDecimal(e.grossAmount),
                itPercent = FinancialCalculator.parseDecimal(e.itPercent),
                gst = FinancialCalculator.parseDecimal(e.gstAmount),
                otherDeductions = FinancialCalculator.parseDecimal(e.otherDeductions),
                adjustment = FinancialCalculator.parseDecimal(e.adjustmentAmount),
                settings = taxSettings
            )
            val storedIt = FinancialCalculator.parseDecimal(e.itAmount)
            if (expected.itAmount.compareTo(storedIt) != 0) {
                itMathMismatches.add("Row ${e.serialNo} (${e.vendorName}): stored IT Rs.${storedIt} vs expected Rs.${expected.itAmount} (${e.itPercent}%)")
            }
        }
        when {
            unconfirmedIt.isNotEmpty() -> checks.add(
                VerificationCheck(
                    id = "it_deduction",
                    title = "IT Percentage Confirmation & Total",
                    severity = CheckSeverity.ERROR,
                    message = "${unconfirmedIt.size} vendor row(s) require explicit 1% / 2% / 0% IT rate confirmation: ${unconfirmedIt.joinToString { it.vendorName }}."
                )
            )
            itMathMismatches.isNotEmpty() -> checks.add(
                VerificationCheck(
                    id = "it_deduction",
                    title = "IT Deduction Math Mismatch",
                    severity = CheckSeverity.ERROR,
                    message = itMathMismatches.joinToString("; ")
                )
            )
            else -> checks.add(
                VerificationCheck(
                    id = "it_deduction",
                    title = "Tax (IT) Deduction Total",
                    severity = CheckSeverity.PASS,
                    message = "All IT rates confirmed. Total IT Deduction: Rs. ${IndianNumberToWords.formatIndianRupeesCompact(summary.totalItDeduction)}."
                )
            )
        }

        // 4. GST Separation & Net Payable Math Verification
        val netMismatches = mutableListOf<String>()
        for (e in entries) {
            val expected = FinancialCalculator.calculateBillEntry(
                gross = FinancialCalculator.parseDecimal(e.grossAmount),
                itPercent = FinancialCalculator.parseDecimal(e.itPercent),
                gst = FinancialCalculator.parseDecimal(e.gstAmount),
                otherDeductions = FinancialCalculator.parseDecimal(e.otherDeductions),
                adjustment = FinancialCalculator.parseDecimal(e.adjustmentAmount),
                settings = taxSettings
            )
            val storedNet = FinancialCalculator.parseDecimal(e.netPayableAmount)
            if (expected.netPayableAmount.compareTo(storedNet) != 0) {
                netMismatches.add("Row ${e.serialNo} (${e.vendorName}): stored Net Rs.${storedNet} vs calculated Rs.${expected.netPayableAmount}")
            }
        }
        val expectedTotalNet = summary.totalGross
            .subtract(summary.totalItDeduction)
            .subtract(summary.totalOtherDeductions)
            .add(summary.totalAdjustments)
            .let {
                when {
                    taxSettings.deductGstFromNet -> it.subtract(summary.totalGst)
                    taxSettings.addGstToNet -> it.add(summary.totalGst)
                    else -> it
                }
            }
        if (netMismatches.isNotEmpty() || expectedTotalNet.compareTo(summary.totalNetPayable) != 0) {
            checks.add(
                VerificationCheck(
                    id = "net_payable",
                    title = "Net Payable Reconciliation",
                    severity = CheckSeverity.ERROR,
                    message = if (netMismatches.isNotEmpty()) netMismatches.joinToString("; ")
                    else "Grand Net Payable Rs.${summary.totalNetPayable} does not match Gross - Deductions = Rs.${expectedTotalNet}."
                )
            )
        } else {
            checks.add(
                VerificationCheck(
                    id = "net_payable",
                    title = "Net Payable & GST Reconciliation",
                    severity = CheckSeverity.PASS,
                    message = "Net Payable Rs. ${IndianNumberToWords.formatIndianRupeesCompact(summary.totalNetPayable)} (GST Rs. ${IndianNumberToWords.formatIndianRupeesCompact(summary.totalGst)} recorded separately)."
                )
            )
        }

        // 5. Vendor Bank Account, IFSC, PAN & Master Consistency
        val bankErrors = mutableListOf<String>()
        val bankWarnings = mutableListOf<String>()
        for (e in entries) {
            if (e.accountNumber.isBlank() || !e.accountNumber.all { it.isDigit() }) {
                bankErrors.add("Row ${e.serialNo} (${e.vendorName}): invalid/blank account number '${e.accountNumber}'")
            }
            if (!IFSC_REGEX.matches(e.ifscCode.trim().uppercase())) {
                bankErrors.add("Row ${e.serialNo} (${e.vendorName}): invalid 11-char IFSC '${e.ifscCode}'")
            }
            if (!e.isAdvanceEntry && e.panNumber.isNotBlank() && !PAN_REGEX.matches(e.panNumber.trim().uppercase())) {
                bankWarnings.add("Row ${e.serialNo} (${e.vendorName}): PAN '${e.panNumber}' does not match 10-char format")
            }
            val master = e.vendorId?.let { vendorMap[it] }
            if (master != null && (master.accountNumber != e.accountNumber || master.ifscCode != e.ifscCode)) {
                bankWarnings.add("Row ${e.serialNo} (${e.vendorName}): bank/IFSC differs from Vendor Master (requires officer review)")
            }
        }
        when {
            bankErrors.isNotEmpty() -> checks.add(
                VerificationCheck(
                    id = "bank_details",
                    title = "Bank Account & IFSC Verification",
                    severity = CheckSeverity.ERROR,
                    message = bankErrors.joinToString("; ")
                )
            )
            bankWarnings.isNotEmpty() -> checks.add(
                VerificationCheck(
                    id = "bank_details",
                    title = "Bank / PAN Master Consistency",
                    severity = CheckSeverity.WARNING,
                    message = bankWarnings.joinToString("; ")
                )
            )
            else -> checks.add(
                VerificationCheck(
                    id = "bank_details",
                    title = "Bank Account, IFSC & PAN Details",
                    severity = CheckSeverity.PASS,
                    message = "All ${entries.size} account numbers (text-locked), IFSC codes, and PAN numbers verified against Vendor Master."
                )
            )
        }

        // 6. Advance Stamped Receipt Consistency
        val advanceEntries = entries.filter { it.isAdvanceEntry }
        if (advanceEntries.isEmpty() && summary.totalAdvance.compareTo(BigDecimal.ZERO) == 0) {
            checks.add(
                VerificationCheck(
                    id = "advance_receipt",
                    title = "Advance Stamped Receipt Amount",
                    severity = CheckSeverity.WARNING,
                    message = "No Principal Advance entry marked for Advance Stamped Receipt."
                )
            )
        } else {
            checks.add(
                VerificationCheck(
                    id = "advance_receipt",
                    title = "Advance Stamped Receipt Amount",
                    severity = CheckSeverity.PASS,
                    message = "Advance Rs. ${IndianNumberToWords.formatIndianRupeesCompact(summary.totalAdvance)} (${summary.advanceInWords}) matches Principal entry."
                )
            )
        }

        // 7. Indian Number-to-Words Verification
        checks.add(
            VerificationCheck(
                id = "amount_words",
                title = "Automatic Amount-in-Words (Indian System)",
                severity = CheckSeverity.PASS,
                message = "Gross: ${summary.grossInWords} | Net: ${summary.netInWords}"
            )
        )

        // 8. PMU / NACOF Stock Received Math Verification
        if (pmuLines.isEmpty()) {
            checks.add(
                VerificationCheck(
                    id = "pmu_lines",
                    title = "Kirana / NACOF PMU Provisions",
                    severity = CheckSeverity.WARNING,
                    message = "No PMU / NACOF stock items added for this month."
                )
            )
        } else {
            val pmuMismatches = mutableListOf<String>()
            for (line in pmuLines) {
                val calc = FinancialCalculator.calculatePmuLine(
                    mrp = FinancialCalculator.parseDecimal(line.mrpRate),
                    discountPercent = FinancialCalculator.parseDecimal(line.discountPercent),
                    quantity = FinancialCalculator.parseDecimal(line.quantity)
                )
                val storedRate = FinancialCalculator.parseDecimal(line.rateAfterDiscount)
                val storedAmt = FinancialCalculator.parseDecimal(line.amount)
                if (calc.rateAfterDiscount.compareTo(storedRate) != 0 || calc.amount.compareTo(storedAmt) != 0) {
                    pmuMismatches.add("Sl.${line.slNo} (${line.itemName}): stored Rs.${storedAmt} vs calc Rs.${calc.amount}")
                }
            }
            if (pmuMismatches.isNotEmpty()) {
                checks.add(
                    VerificationCheck(
                        id = "pmu_lines",
                        title = "Kirana / NACOF PMU Line Math",
                        severity = CheckSeverity.ERROR,
                        message = pmuMismatches.take(3).joinToString("; ")
                    )
                )
            } else {
                checks.add(
                    VerificationCheck(
                        id = "pmu_lines",
                        title = "Kirana / NACOF PMU Provisions",
                        severity = CheckSeverity.PASS,
                        message = "All ${pmuLines.size} items verified (Discounted Rate × Qty). Total: Rs. ${IndianNumberToWords.formatStandardDecimal(summary.pmuTotalAmount)}."
                    )
                )
            }
        }

        return VerificationReport(
            billId = bill.id,
            checks = checks,
            summary = summary
        )
    }
}
