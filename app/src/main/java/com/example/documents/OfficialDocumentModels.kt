package com.example.documents

import com.example.data.db.BillEntryEntity
import com.example.data.db.MonthlyBillEntity
import com.example.data.db.PmuBillLineEntity
import com.example.data.db.SchoolEntity
import com.example.data.db.TaxSettingsEntity
import com.example.domain.BillFinancialSummary
import java.io.File

enum class OfficialDocumentType(
    val code: String,
    val displayName: String,
    val filePrefix: String,
    val subtitle: String
) {
    PROCEEDINGS_FINANCE_OFFICER(
        code = "POA",
        displayName = "Proceedings of the Finance Officer",
        filePrefix = "Proceedings_Finance_Officer",
        subtitle = "Sanction order, vendor beneficiary table, Head of Account & PAO copy"
    ),
    CONSOLIDATED_STATEMENT(
        code = "CONSOLIDATED",
        displayName = "Consolidated Statement of Accounts",
        filePrefix = "Consolidated_Statement_of_Accounts",
        subtitle = "9-column bank, IFSC, branch, PAN & payable summary"
    ),
    STATEMENT_OF_BILLS(
        code = "BILLS_CLAIMED",
        displayName = "Statement of Bills Information and Amount Claimed",
        filePrefix = "Statement_of_Bills_Claimed",
        subtitle = "Invoice numbers, bill dates, Gross, IT 1%/2%, GST & Net claimed"
    ),
    NON_DRAWL_CERTIFICATE(
        code = "NON_DRAWL",
        displayName = "Non-Drawl Certificate",
        filePrefix = "Non_Drawl_Certificate",
        subtitle = "Official non-drawl declaration with amount in figures & words"
    ),
    ADVANCE_STAMPED_RECEIPT(
        code = "ADVANCE_RECEIPT",
        displayName = "Advance Stamped Receipt",
        filePrefix = "Advance_Stamped_Receipt",
        subtitle = "PAO receipt for LPG, Rice & Mutton advance with Revenue Stamp & Seal area"
    ),
    KIRANA_PMU_BILL(
        code = "KIRANA_PMU",
        displayName = "Kirana Bill Entry – PMU Bill Format",
        filePrefix = "Kirana_PMU_Bill",
        subtitle = "Itemized MRP, Discount %, Rate After Discount, Qty & Amount"
    ),
    NACOF_STOCK_RECEIVED(
        code = "NACOF_STOCK",
        displayName = "NACOF Stock Received Statement",
        filePrefix = "NACOF_Stock_Received",
        subtitle = "Provisions stock received from NACOF Hyderabad (multi-page A4)"
    )
}

data class BillDocumentPackage(
    val school: SchoolEntity,
    val bill: MonthlyBillEntity,
    val entries: List<BillEntryEntity>,
    val pmuLines: List<PmuBillLineEntity>,
    val taxSettings: TaxSettingsEntity,
    val summary: BillFinancialSummary
) {
    val monthTitleCase: String
        get() = bill.billMonth.lowercase().replaceFirstChar { it.uppercase() }

    val monthUpper: String
        get() = bill.billMonth.uppercase()

    fun safeFileTag(): String {
        val month = bill.billMonth.uppercase().replace(Regex("[^A-Z0-9]"), "_")
        return "${month}_${bill.billYear}"
    }
}

data class GeneratedFileResult(
    val docType: OfficialDocumentType?,
    val format: String, // "PDF", "XLSX", "ZIP"
    val file: File
)
