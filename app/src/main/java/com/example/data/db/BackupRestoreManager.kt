package com.example.data.db

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full relational JSON backup and restore manager for TGMREIS FMS central database.
 * Preserves all account numbers, IFSC codes, PAN numbers, and invoice numbers strictly as JSON strings.
 */
object BackupRestoreManager {

    suspend fun exportToJson(db: TgmreisDatabase): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("application", "TGMREIS_FMS")

        val schoolsArr = JSONArray()
        db.schoolDao().getAll().forEach { s ->
            schoolsArr.put(JSONObject().apply {
                put("id", s.id); put("name", s.name); put("shortName", s.shortName)
                put("collegeHeaderName", s.collegeHeaderName)
                put("nonDrawlSchoolLine", s.nonDrawlSchoolLine)
                put("nonDrawlPlaceLine", s.nonDrawlPlaceLine)
                put("principalReceiptTitle", s.principalReceiptTitle)
                put("principalShortPlace", s.principalShortPlace)
                put("district", s.district); put("category", s.category)
                put("financialYear", s.financialYear)
                put("procPrefix", s.procPrefix); put("procSuffix", s.procSuffix)
                put("readRef1", s.readRef1); put("readRef2", s.readRef2)
                put("readRef3", s.readRef3); put("readRef4", s.readRef4)
                put("ddoName", s.ddoName); put("ddoAccountNumber", s.ddoAccountNumber); put("ddoIfsc", s.ddoIfsc)
                put("headLine1", s.headLine1); put("headLine2", s.headLine2)
                put("headLine3", s.headLine3); put("headLine4", s.headLine4); put("headLine5", s.headLine5)
            })
        }
        root.put("schools", schoolsArr)

        val vendorsArr = JSONArray()
        db.vendorDao().getAll().forEach { v ->
            vendorsArr.put(JSONObject().apply {
                put("id", v.id); put("vendorName", v.vendorName)
                put("consolidatedPartyName", v.consolidatedPartyName)
                put("bankAccountName", v.bankAccountName)
                put("accountNumber", v.accountNumber)
                put("ifscCode", v.ifscCode); put("bankName", v.bankName)
                put("branchName", v.branchName); put("panNumber", v.panNumber)
                put("defaultItPercent", v.defaultItPercent)
                put("vendorCategory", v.vendorCategory)
                put("isPrincipalAdvanceAccount", v.isPrincipalAdvanceAccount)
                put("remarks", v.remarks); put("updatedAt", v.updatedAt)
            })
        }
        root.put("vendors", vendorsArr)

        val billsArr = JSONArray()
        db.monthlyBillDao().getAll().forEach { b ->
            billsArr.put(JSONObject().apply {
                put("id", b.id); put("schoolId", b.schoolId); put("billType", b.billType)
                put("financialYear", b.financialYear); put("billMonth", b.billMonth); put("billYear", b.billYear)
                put("procNumber", b.procNumber); put("procDate", b.procDate)
                put("indentNumber", b.indentNumber); put("indentDate", b.indentDate)
                put("advancePurpose", b.advancePurpose); put("status", b.status)
                put("verifiedBy", b.verifiedBy); put("verifiedAt", b.verifiedAt)
                put("discrepancyApproved", b.discrepancyApproved)
                put("discrepancyNotes", b.discrepancyNotes); put("remarks", b.remarks)
                put("createdAt", b.createdAt); put("updatedAt", b.updatedAt)
            })
        }
        root.put("monthlyBills", billsArr)

        val entriesArr = JSONArray()
        db.billEntryDao().getAll().forEach { e ->
            entriesArr.put(JSONObject().apply {
                put("id", e.id); put("billId", e.billId); put("serialNo", e.serialNo)
                if (e.vendorId != null) put("vendorId", e.vendorId)
                put("vendorName", e.vendorName); put("consolidatedPartyName", e.consolidatedPartyName)
                put("bankAccountName", e.bankAccountName); put("accountNumber", e.accountNumber)
                put("ifscCode", e.ifscCode); put("bankName", e.bankName); put("branchName", e.branchName)
                put("panNumber", e.panNumber); put("invoiceNumber", e.invoiceNumber); put("billDate", e.billDate)
                put("grossAmount", e.grossAmount); put("grossBreakdownExpression", e.grossBreakdownExpression)
                put("itPercent", e.itPercent); put("itConfirmed", e.itConfirmed)
                put("itAmount", e.itAmount); put("gstAmount", e.gstAmount)
                put("otherDeductions", e.otherDeductions); put("adjustmentAmount", e.adjustmentAmount)
                put("netPayableAmount", e.netPayableAmount); put("advanceAmount", e.advanceAmount)
                put("isAdvanceEntry", e.isAdvanceEntry); put("remarks", e.remarks)
            })
        }
        root.put("billEntries", entriesArr)

        val pmuMasterArr = JSONArray()
        db.pmuItemMasterDao().getAll().forEach { m ->
            pmuMasterArr.put(JSONObject().apply {
                put("id", m.id); put("categoryCode", m.categoryCode); put("categoryLabel", m.categoryLabel)
                put("itemType", m.itemType); put("itemName", m.itemName); put("brand", m.brand)
                put("unit", m.unit); put("mrpRate", m.mrpRate); put("discountPercent", m.discountPercent)
                put("finalRate", m.finalRate); put("rateMonth", m.rateMonth)
            })
        }
        root.put("pmuItemMaster", pmuMasterArr)

        val pmuLinesArr = JSONArray()
        db.pmuBillLineDao().getAll().forEach { l ->
            pmuLinesArr.put(JSONObject().apply {
                put("id", l.id); put("billId", l.billId); put("slNo", l.slNo)
                if (l.itemMasterId != null) put("itemMasterId", l.itemMasterId)
                put("itemName", l.itemName); put("unit", l.unit)
                put("mrpRate", l.mrpRate); put("discountPercent", l.discountPercent)
                put("rateAfterDiscount", l.rateAfterDiscount)
                put("quantity", l.quantity); put("amount", l.amount); put("remarks", l.remarks)
            })
        }
        root.put("pmuBillLines", pmuLinesArr)

        db.taxSettingsDao().get()?.let { t ->
            root.put("taxSettings", JSONObject().apply {
                put("defaultIndividualItPercent", t.defaultIndividualItPercent)
                put("defaultFirmItPercent", t.defaultFirmItPercent)
                put("requireExplicitItConfirmation", t.requireExplicitItConfirmation)
                put("deductGstFromNet", t.deductGstFromNet)
                put("addGstToNet", t.addGstToNet)
                put("roundItToNearestRupee", t.roundItToNearestRupee)
                put("includeDdoRowInPoa", t.includeDdoRowInPoa)
            })
        }

        val usersArr = JSONArray()
        db.userDao().getAll().forEach { u ->
            usersArr.put(JSONObject().apply {
                put("id", u.id); put("username", u.username); put("fullName", u.fullName)
                put("role", u.role); put("passwordHash", u.passwordHash); put("passwordSalt", u.passwordSalt)
                put("assignedSchoolId", u.assignedSchoolId); put("assignedSchoolName", u.assignedSchoolName)
                put("assignedDistrict", u.assignedDistrict); put("designation", u.designation)
                put("phoneOrEmail", u.phoneOrEmail); put("isActive", u.isActive); put("createdAt", u.createdAt)
            })
        }
        root.put("users", usersArr)

        return root.toString(2)
    }

    suspend fun importFromJson(db: TgmreisDatabase, jsonContent: String): Result<String> {
        return try {
            val root = JSONObject(jsonContent)
            if (root.optString("application") != "TGMREIS_FMS") {
                return Result.failure(IllegalArgumentException("Invalid backup file format (expected TGMREIS_FMS JSON)."))
            }
            val schools = mutableListOf<SchoolEntity>()
            val schoolsArr = root.optJSONArray("schools") ?: JSONArray()
            for (i in 0 until schoolsArr.length()) {
                val o = schoolsArr.getJSONObject(i)
                schools.add(
                    SchoolEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        shortName = o.getString("shortName"),
                        collegeHeaderName = o.optString("collegeHeaderName"),
                        nonDrawlSchoolLine = o.optString("nonDrawlSchoolLine"),
                        nonDrawlPlaceLine = o.optString("nonDrawlPlaceLine"),
                        principalReceiptTitle = o.optString("principalReceiptTitle"),
                        principalShortPlace = o.optString("principalShortPlace"),
                        district = o.optString("district"),
                        category = o.optString("category"),
                        financialYear = o.optString("financialYear", "2026-27"),
                        procPrefix = o.optString("procPrefix", "Proc.No.G/"),
                        procSuffix = o.optString("procSuffix", "/TGMREIS/HYD/"),
                        readRef1 = o.optString("readRef1"),
                        readRef2 = o.optString("readRef2"),
                        readRef3 = o.optString("readRef3"),
                        readRef4 = o.optString("readRef4"),
                        ddoName = o.optString("ddoName"),
                        ddoAccountNumber = o.optString("ddoAccountNumber"),
                        ddoIfsc = o.optString("ddoIfsc"),
                        headLine1 = o.optString("headLine1"),
                        headLine2 = o.optString("headLine2"),
                        headLine3 = o.optString("headLine3"),
                        headLine4 = o.optString("headLine4"),
                        headLine5 = o.optString("headLine5")
                    )
                )
            }

            val vendors = mutableListOf<VendorEntity>()
            val vendorsArr = root.optJSONArray("vendors") ?: JSONArray()
            for (i in 0 until vendorsArr.length()) {
                val o = vendorsArr.getJSONObject(i)
                vendors.add(
                    VendorEntity(
                        id = o.getLong("id"),
                        vendorName = o.getString("vendorName"),
                        consolidatedPartyName = o.optString("consolidatedPartyName", o.getString("vendorName")),
                        bankAccountName = o.optString("bankAccountName"),
                        accountNumber = o.optString("accountNumber"),
                        ifscCode = o.optString("ifscCode"),
                        bankName = o.optString("bankName"),
                        branchName = o.optString("branchName"),
                        panNumber = o.optString("panNumber"),
                        defaultItPercent = o.optString("defaultItPercent"),
                        vendorCategory = o.optString("vendorCategory"),
                        isPrincipalAdvanceAccount = o.optBoolean("isPrincipalAdvanceAccount", false),
                        remarks = o.optString("remarks"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val bills = mutableListOf<MonthlyBillEntity>()
            val billsArr = root.optJSONArray("monthlyBills") ?: JSONArray()
            for (i in 0 until billsArr.length()) {
                val o = billsArr.getJSONObject(i)
                bills.add(
                    MonthlyBillEntity(
                        id = o.getLong("id"),
                        schoolId = o.getLong("schoolId"),
                        billType = o.optString("billType", BillType.DIET.name),
                        financialYear = o.optString("financialYear", "2026-27"),
                        billMonth = o.optString("billMonth", "NOVEMBER"),
                        billYear = o.optInt("billYear", 2026),
                        procNumber = o.optString("procNumber"),
                        procDate = o.optString("procDate"),
                        indentNumber = o.optString("indentNumber"),
                        indentDate = o.optString("indentDate"),
                        advancePurpose = o.optString("advancePurpose"),
                        status = o.optString("status", BillStatus.DRAFT.name),
                        verifiedBy = o.optString("verifiedBy"),
                        verifiedAt = o.optLong("verifiedAt", 0L),
                        discrepancyApproved = o.optBoolean("discrepancyApproved", false),
                        discrepancyNotes = o.optString("discrepancyNotes"),
                        remarks = o.optString("remarks"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val entries = mutableListOf<BillEntryEntity>()
            val entriesArr = root.optJSONArray("billEntries") ?: JSONArray()
            for (i in 0 until entriesArr.length()) {
                val o = entriesArr.getJSONObject(i)
                entries.add(
                    BillEntryEntity(
                        id = o.getLong("id"),
                        billId = o.getLong("billId"),
                        serialNo = o.optInt("serialNo", i + 1),
                        vendorId = if (o.has("vendorId")) o.getLong("vendorId") else null,
                        vendorName = o.getString("vendorName"),
                        consolidatedPartyName = o.optString("consolidatedPartyName"),
                        bankAccountName = o.optString("bankAccountName"),
                        accountNumber = o.optString("accountNumber"),
                        ifscCode = o.optString("ifscCode"),
                        bankName = o.optString("bankName"),
                        branchName = o.optString("branchName"),
                        panNumber = o.optString("panNumber"),
                        invoiceNumber = o.optString("invoiceNumber"),
                        billDate = o.optString("billDate"),
                        grossAmount = o.optString("grossAmount", "0.00"),
                        grossBreakdownExpression = o.optString("grossBreakdownExpression"),
                        itPercent = o.optString("itPercent", "1"),
                        itConfirmed = o.optBoolean("itConfirmed", true),
                        itAmount = o.optString("itAmount", "0.00"),
                        gstAmount = o.optString("gstAmount", "0.00"),
                        otherDeductions = o.optString("otherDeductions", "0.00"),
                        adjustmentAmount = o.optString("adjustmentAmount", "0.00"),
                        netPayableAmount = o.optString("netPayableAmount", "0.00"),
                        advanceAmount = o.optString("advanceAmount", "0.00"),
                        isAdvanceEntry = o.optBoolean("isAdvanceEntry", false),
                        remarks = o.optString("remarks")
                    )
                )
            }

            val pmuMaster = mutableListOf<PmuItemMasterEntity>()
            val pmuMasterArr = root.optJSONArray("pmuItemMaster") ?: JSONArray()
            for (i in 0 until pmuMasterArr.length()) {
                val o = pmuMasterArr.getJSONObject(i)
                pmuMaster.add(
                    PmuItemMasterEntity(
                        id = o.getLong("id"),
                        categoryCode = o.optString("categoryCode", "A"),
                        categoryLabel = o.optString("categoryLabel"),
                        itemType = o.optString("itemType"),
                        itemName = o.getString("itemName"),
                        brand = o.optString("brand"),
                        unit = o.optString("unit", "Kg"),
                        mrpRate = o.optString("mrpRate", "0.00"),
                        discountPercent = o.optString("discountPercent", "0"),
                        finalRate = o.optString("finalRate", "0.00"),
                        rateMonth = o.optString("rateMonth")
                    )
                )
            }

            val pmuLines = mutableListOf<PmuBillLineEntity>()
            val pmuLinesArr = root.optJSONArray("pmuBillLines") ?: JSONArray()
            for (i in 0 until pmuLinesArr.length()) {
                val o = pmuLinesArr.getJSONObject(i)
                pmuLines.add(
                    PmuBillLineEntity(
                        id = o.getLong("id"),
                        billId = o.getLong("billId"),
                        slNo = o.optInt("slNo", i + 1),
                        itemMasterId = if (o.has("itemMasterId")) o.getLong("itemMasterId") else null,
                        itemName = o.getString("itemName"),
                        unit = o.optString("unit", "Kg"),
                        mrpRate = o.optString("mrpRate", "0.00"),
                        discountPercent = o.optString("discountPercent", "0"),
                        rateAfterDiscount = o.optString("rateAfterDiscount", "0.00"),
                        quantity = o.optString("quantity", "0.00"),
                        amount = o.optString("amount", "0.00"),
                        remarks = o.optString("remarks")
                    )
                )
            }

            val usersList = mutableListOf<UserEntity>()
            val usersArr = root.optJSONArray("users") ?: JSONArray()
            for (i in 0 until usersArr.length()) {
                val o = usersArr.getJSONObject(i)
                usersList.add(
                    UserEntity(
                        id = o.getLong("id"),
                        username = o.getString("username"),
                        fullName = o.optString("fullName", o.getString("username")),
                        role = o.optString("role", UserRole.OPERATOR.name),
                        passwordHash = o.optString("passwordHash"),
                        passwordSalt = o.optString("passwordSalt"),
                        assignedSchoolId = o.optLong("assignedSchoolId", 1L),
                        assignedSchoolName = o.optString("assignedSchoolName", "TGMRSJC BALKONDA BOYS-1"),
                        assignedDistrict = o.optString("assignedDistrict", "NIZAMABAD"),
                        designation = o.optString("designation"),
                        phoneOrEmail = o.optString("phoneOrEmail"),
                        isActive = o.optBoolean("isActive", true),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            db.withTransaction {
                db.pmuBillLineDao().deleteAll()
                db.billEntryDao().deleteAll()
                db.monthlyBillDao().deleteAll()
                db.vendorDao().deleteAll()
                db.pmuItemMasterDao().deleteAll()
                db.schoolDao().deleteAll()
                if (usersList.isNotEmpty()) {
                    db.userDao().deleteAll()
                }

                schools.forEach { db.schoolDao().insert(it) }
                db.vendorDao().insertAll(vendors)
                bills.forEach { db.monthlyBillDao().insert(it) }
                db.billEntryDao().insertAll(entries)
                db.pmuItemMasterDao().insertAll(pmuMaster)
                db.pmuBillLineDao().insertAll(pmuLines)
                if (usersList.isNotEmpty()) {
                    db.userDao().insertAll(usersList)
                }

                root.optJSONObject("taxSettings")?.let { t ->
                    db.taxSettingsDao().upsert(
                        TaxSettingsEntity(
                            id = 1,
                            defaultIndividualItPercent = t.optString("defaultIndividualItPercent", "1"),
                            defaultFirmItPercent = t.optString("defaultFirmItPercent", "2"),
                            requireExplicitItConfirmation = t.optBoolean("requireExplicitItConfirmation", true),
                            deductGstFromNet = t.optBoolean("deductGstFromNet", false),
                            addGstToNet = t.optBoolean("addGstToNet", false),
                            roundItToNearestRupee = t.optBoolean("roundItToNearestRupee", true),
                            includeDdoRowInPoa = t.optBoolean("includeDdoRowInPoa", false)
                        )
                    )
                }
            }

            Result.success("Restored ${schools.size} schools, ${vendors.size} vendors, ${bills.size} bills, ${entries.size} entries, ${pmuLines.size} PMU items, and ${usersList.size} desk users.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
