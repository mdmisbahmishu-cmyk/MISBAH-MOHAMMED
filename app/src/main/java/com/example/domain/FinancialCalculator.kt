package com.example.domain

import com.example.data.db.BillEntryEntity
import com.example.data.db.PmuBillLineEntity
import com.example.data.db.TaxSettingsEntity
import java.math.BigDecimal
import java.math.RoundingMode

data class PmuLineCalculation(
    val mrp: BigDecimal,
    val discountPercent: BigDecimal,
    val discountAmount: BigDecimal,
    val rateAfterDiscount: BigDecimal,
    val quantity: BigDecimal,
    val amount: BigDecimal
)

data class BillEntryCalculation(
    val grossAmount: BigDecimal,
    val itPercent: BigDecimal,
    val itAmount: BigDecimal,
    val gstAmount: BigDecimal,
    val otherDeductions: BigDecimal,
    val adjustmentAmount: BigDecimal,
    val netPayableAmount: BigDecimal
)

data class BillFinancialSummary(
    val vendorCount: Int,
    val totalGross: BigDecimal,
    val totalItDeduction: BigDecimal,
    val totalGst: BigDecimal,
    val totalOtherDeductions: BigDecimal,
    val totalAdjustments: BigDecimal,
    val totalNetPayable: BigDecimal,
    val totalAdvance: BigDecimal,
    val balanceAfterAdvance: BigDecimal,
    val pmuItemCount: Int,
    val pmuTotalAmount: BigDecimal,
    val grossInWords: String,
    val itInWords: String,
    val netInWords: String,
    val advanceInWords: String,
    val pmuTotalInWords: String
)

/**
 * Decimal-safe financial calculation service using BigDecimal and HALF_UP rounding.
 */
object FinancialCalculator {

    private val HUNDRED = BigDecimal("100")

    fun parseDecimal(value: String?): BigDecimal {
        if (value.isNullOrBlank()) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        val cleaned = value.trim().replace(",", "").replace("₹", "").replace("Rs.", "").replace("Rs", "").trim()
        return cleaned.toBigDecimalOrNull() ?: BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    }

    /**
     * Safely evaluates simple addition breakdown expressions like "24420+1800+13400" used on Principal Advance bills.
     * Returns null if blank or invalid.
     */
    fun evaluateAdditionExpression(expression: String?): BigDecimal? {
        if (expression.isNullOrBlank()) return null
        val trimmed = expression.trim()
        val parts = trimmed.split("+")
        if (parts.isEmpty()) return null
        var sum = BigDecimal.ZERO
        for (part in parts) {
            val num = part.trim().replace(",", "").toBigDecimalOrNull() ?: return null
            if (num < BigDecimal.ZERO) return null
            sum = sum.add(num)
        }
        return sum.setScale(2, RoundingMode.HALF_UP)
    }

    /**
     * PMU / Kirana item math:
     * Discount Amount = MRP * Discount% / 100
     * Rate After Discount = MRP - Discount Amount (rounded HALF_UP to 2 decimals)
     * Amount = Rate After Discount * Quantity (rounded HALF_UP to 2 decimals)
     */
    fun calculatePmuLine(
        mrp: BigDecimal,
        discountPercent: BigDecimal,
        quantity: BigDecimal
    ): PmuLineCalculation {
        val safeMrp = mrp.max(BigDecimal.ZERO)
        val safeDisc = discountPercent.max(BigDecimal.ZERO).min(HUNDRED)
        val safeQty = quantity.max(BigDecimal.ZERO)

        val exactDiscount = safeMrp.multiply(safeDisc).divide(HUNDRED, 6, RoundingMode.HALF_UP)
        val discountAmount = exactDiscount.setScale(2, RoundingMode.HALF_UP)
        val rateAfterDiscount = safeMrp.subtract(exactDiscount).setScale(2, RoundingMode.HALF_UP)
        val amount = rateAfterDiscount.multiply(safeQty).setScale(2, RoundingMode.HALF_UP)

        return PmuLineCalculation(
            mrp = safeMrp.setScale(2, RoundingMode.HALF_UP),
            discountPercent = safeDisc,
            discountAmount = discountAmount,
            rateAfterDiscount = rateAfterDiscount,
            quantity = safeQty.setScale(2, RoundingMode.HALF_UP),
            amount = amount
        )
    }

    /**
     * Vendor Diet Bill Tax & Net Payable math:
     * IT Deduction = Gross * IT% / 100 (rounded to nearest rupee when roundItToNearestRupee is true, matching TGMREIS POA)
     * GST is separately recorded and NEVER deducted or added unless explicitly configured in TaxSettingsEntity.
     * Net Payable = Gross - IT - OtherDeductions + Adjustments (+/- GST only if configured)
     */
    fun calculateBillEntry(
        gross: BigDecimal,
        itPercent: BigDecimal,
        gst: BigDecimal = BigDecimal.ZERO,
        otherDeductions: BigDecimal = BigDecimal.ZERO,
        adjustment: BigDecimal = BigDecimal.ZERO,
        settings: TaxSettingsEntity = TaxSettingsEntity()
    ): BillEntryCalculation {
        val safeGross = gross.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val safeItPct = itPercent.max(BigDecimal.ZERO)
        val safeGst = gst.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val safeOther = otherDeductions.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val safeAdj = adjustment.setScale(2, RoundingMode.HALF_UP)

        val rawIt = safeGross.multiply(safeItPct).divide(HUNDRED, 6, RoundingMode.HALF_UP)
        val itAmount = if (settings.roundItToNearestRupee) {
            rawIt.setScale(0, RoundingMode.HALF_UP).setScale(2, RoundingMode.HALF_UP)
        } else {
            rawIt.setScale(2, RoundingMode.HALF_UP)
        }

        var net = safeGross.subtract(itAmount).subtract(safeOther).add(safeAdj)
        if (settings.deductGstFromNet) {
            net = net.subtract(safeGst)
        } else if (settings.addGstToNet) {
            net = net.add(safeGst)
        }
        net = net.setScale(2, RoundingMode.HALF_UP)

        return BillEntryCalculation(
            grossAmount = safeGross,
            itPercent = safeItPct,
            itAmount = itAmount,
            gstAmount = safeGst,
            otherDeductions = safeOther,
            adjustmentAmount = safeAdj,
            netPayableAmount = net
        )
    }

    fun summarizeBill(
        entries: List<BillEntryEntity>,
        pmuLines: List<PmuBillLineEntity>
    ): BillFinancialSummary {
        var totalGross = BigDecimal.ZERO
        var totalIt = BigDecimal.ZERO
        var totalGst = BigDecimal.ZERO
        var totalOther = BigDecimal.ZERO
        var totalAdj = BigDecimal.ZERO
        var totalNet = BigDecimal.ZERO
        var totalAdvance = BigDecimal.ZERO

        for (entry in entries) {
            val gross = parseDecimal(entry.grossAmount)
            val itAmt = parseDecimal(entry.itAmount)
            val gstAmt = parseDecimal(entry.gstAmount)
            val otherAmt = parseDecimal(entry.otherDeductions)
            val adjAmt = parseDecimal(entry.adjustmentAmount)
            val netAmt = parseDecimal(entry.netPayableAmount)
            val advAmt = if (entry.isAdvanceEntry) {
                val explicitAdv = parseDecimal(entry.advanceAmount)
                if (explicitAdv > BigDecimal.ZERO) explicitAdv else netAmt
            } else {
                parseDecimal(entry.advanceAmount)
            }

            totalGross = totalGross.add(gross)
            totalIt = totalIt.add(itAmt)
            totalGst = totalGst.add(gstAmt)
            totalOther = totalOther.add(otherAmt)
            totalAdj = totalAdj.add(adjAmt)
            totalNet = totalNet.add(netAmt)
            totalAdvance = totalAdvance.add(advAmt)
        }

        var pmuTotal = BigDecimal.ZERO
        for (line in pmuLines) {
            pmuTotal = pmuTotal.add(parseDecimal(line.amount))
        }

        totalGross = totalGross.setScale(2, RoundingMode.HALF_UP)
        totalIt = totalIt.setScale(2, RoundingMode.HALF_UP)
        totalGst = totalGst.setScale(2, RoundingMode.HALF_UP)
        totalOther = totalOther.setScale(2, RoundingMode.HALF_UP)
        totalAdj = totalAdj.setScale(2, RoundingMode.HALF_UP)
        totalNet = totalNet.setScale(2, RoundingMode.HALF_UP)
        totalAdvance = totalAdvance.setScale(2, RoundingMode.HALF_UP)
        pmuTotal = pmuTotal.setScale(2, RoundingMode.HALF_UP)

        val balanceAfterAdvance = totalNet.subtract(totalAdvance).setScale(2, RoundingMode.HALF_UP)

        return BillFinancialSummary(
            vendorCount = entries.size,
            totalGross = totalGross,
            totalItDeduction = totalIt,
            totalGst = totalGst,
            totalOtherDeductions = totalOther,
            totalAdjustments = totalAdj,
            totalNetPayable = totalNet,
            totalAdvance = totalAdvance,
            balanceAfterAdvance = balanceAfterAdvance,
            pmuItemCount = pmuLines.size,
            pmuTotalAmount = pmuTotal,
            grossInWords = IndianNumberToWords.toRupeesWords(totalGross),
            itInWords = IndianNumberToWords.toRupeesWords(totalIt),
            netInWords = IndianNumberToWords.toRupeesWords(totalNet),
            advanceInWords = IndianNumberToWords.toRupeesWords(totalAdvance),
            pmuTotalInWords = IndianNumberToWords.toRupeesWords(pmuTotal)
        )
    }
}
