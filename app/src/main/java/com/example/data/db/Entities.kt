package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class UserRole(val displayName: String) {
    ADMIN("Administrator"),
    OPERATOR("Data Entry Operator"),
    OFFICER("Officer / Reviewer")
}

enum class BillType(val label: String) {
    DIET("Diet Bill"),
    KIRANA_PMU("Kirana / PMU Bill"),
    DAILY("Daily Bill")
}

enum class BillStatus(val label: String) {
    DRAFT("Draft"),
    VERIFIED("Verified"),
    APPROVED("Approved")
}

@Entity(tableName = "schools")
data class SchoolEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shortName: String,
    val collegeHeaderName: String,
    val nonDrawlSchoolLine: String,
    val nonDrawlPlaceLine: String,
    val principalReceiptTitle: String,
    val principalShortPlace: String,
    val district: String,
    val category: String = "Residential School & Junior College",
    val financialYear: String = "2026-27",
    val procPrefix: String = "Proc.No.G/",
    val procSuffix: String = "/TGMREIS/HYD/",
    val readRef1: String = "1.G.O.Ms.No.9, Schedule caste development department, Dt: 31.10.2024.",
    val readRef2: String = "2. Secretary TGMREIS Hyderabad, vide circular Rc.No J/9/06/2019, Dt: 14-11-24.",
    val readRef3: String = "3. U. O Note No.37021178-B/61/SCSDF/2026 Dated: 16-04-2026.",
    val readRef4: String = "4. Memo. No B/10869/TGMREIS/2026 Dt: 18-05-26.",
    val ddoName: String = "Finance Officer TGMREIS (DDO)36HYDT07014 A1DC",
    val ddoAccountNumber: String = "52040101937826",
    val ddoIfsc: String = "UBIN090590",
    val headLine1: String = "2225     -       TG-Minorities Department",
    val headLine2: String = "   04    -       Sub Major Head",
    val headLine3: String = "2777     -       TGMREIS Establishment",
    val headLine4: String = "43       -       TGMREISHYDERABAD",
    val headLine5: String = "230      –       000 Diet Charges."
)

/**
 * Unified Vendor + Bank Account + IFSC + PAN Master.
 * Account Number, IFSC Code, and PAN are stored strictly as TEXT to prevent scientific notation or zero-stripping.
 */
@Entity(tableName = "vendors")
data class VendorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vendorName: String,
    val consolidatedPartyName: String,
    val bankAccountName: String,
    val accountNumber: String,
    val ifscCode: String,
    val bankName: String,
    val branchName: String,
    val panNumber: String,
    val defaultItPercent: String = "", // Blank requires explicit confirmation; e.g. "1", "2", "0"
    val vendorCategory: String = "Diet Vendor",
    val isPrincipalAdvanceAccount: Boolean = false,
    val remarks: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "monthly_bills",
    foreignKeys = [
        ForeignKey(
            entity = SchoolEntity::class,
            parentColumns = ["id"],
            childColumns = ["schoolId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("schoolId")]
)
data class MonthlyBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val schoolId: Long,
    val billType: String = BillType.DIET.name,
    val financialYear: String = "2026-27",
    val billMonth: String = "NOVEMBER",
    val billYear: Int = 2026,
    val procNumber: String = "",
    val procDate: String = "05-12-2026",
    val indentNumber: String = "IR202600012511",
    val indentDate: String = "20-11-2026",
    val advancePurpose: String = "LPG-RICE& MUTTON",
    val status: String = BillStatus.DRAFT.name,
    val verifiedBy: String = "",
    val verifiedAt: Long = 0L,
    val discrepancyApproved: Boolean = false,
    val discrepancyNotes: String = "",
    val remarks: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bill_entries",
    foreignKeys = [
        ForeignKey(
            entity = MonthlyBillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("billId"), Index("vendorId")]
)
data class BillEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    val serialNo: Int,
    val vendorId: Long? = null,
    val vendorName: String,
    val consolidatedPartyName: String,
    val bankAccountName: String,
    val accountNumber: String, // Stored strictly as TEXT
    val ifscCode: String,      // Stored strictly as TEXT
    val bankName: String,
    val branchName: String,
    val panNumber: String,     // Stored strictly as TEXT
    val invoiceNumber: String = "", // Stored strictly as TEXT
    val billDate: String = "",
    val grossAmount: String = "0.00",
    val grossBreakdownExpression: String = "", // Optional e.g. "24420+1800+13400"
    val itPercent: String = "1",
    val itConfirmed: Boolean = false,
    val itAmount: String = "0.00",
    val gstAmount: String = "0.00",
    val otherDeductions: String = "0.00",
    val adjustmentAmount: String = "0.00",
    val netPayableAmount: String = "0.00",
    val advanceAmount: String = "0.00",
    val isAdvanceEntry: Boolean = false,
    val remarks: String = ""
)

@Entity(tableName = "pmu_item_master")
data class PmuItemMasterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryCode: String, // "A", "B", "C"
    val categoryLabel: String,
    val itemType: String,
    val itemName: String,
    val brand: String = "",
    val unit: String = "Kg",
    val mrpRate: String = "0.00",
    val discountPercent: String = "0",
    val finalRate: String = "0.00",
    val rateMonth: String = "OCTOBER-2026"
)

@Entity(
    tableName = "pmu_bill_lines",
    foreignKeys = [
        ForeignKey(
            entity = MonthlyBillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("billId")]
)
data class PmuBillLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    val slNo: Int,
    val itemMasterId: Long? = null,
    val itemName: String,
    val unit: String = "Kg",
    val mrpRate: String = "0.00",
    val discountPercent: String = "0",
    val rateAfterDiscount: String = "0.00",
    val quantity: String = "0.00",
    val amount: String = "0.00",
    val remarks: String = ""
)

@Entity(tableName = "tax_settings")
data class TaxSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val defaultIndividualItPercent: String = "1",
    val defaultFirmItPercent: String = "2",
    val requireExplicitItConfirmation: Boolean = true,
    val deductGstFromNet: Boolean = false,
    val addGstToNet: Boolean = false,
    val roundItToNearestRupee: Boolean = true,
    val includeDdoRowInPoa: Boolean = false
)

@Entity(tableName = "document_history")
data class DocumentHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    val documentType: String,
    val format: String, // PDF, XLSX, ZIP
    val fileName: String,
    val filePath: String,
    val billMonth: String,
    val billYear: Int,
    val grossTotal: String,
    val netTotal: String,
    val generatedBy: String,
    val generatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "users", indices = [Index(value = ["username"], unique = true), Index(value = ["assignedSchoolId"])])
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val fullName: String,
    val role: String, // ADMIN, OPERATOR, OFFICER
    val passwordHash: String,
    val passwordSalt: String,
    val assignedSchoolId: Long = 1L,
    val assignedSchoolName: String = "TGMRSJC BALKONDA BOYS-1",
    val assignedDistrict: String = "NIZAMABAD",
    val designation: String = "",
    val phoneOrEmail: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val username: String,
    val role: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val details: String
)
