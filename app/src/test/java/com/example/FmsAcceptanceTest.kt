package com.example

import com.example.data.db.SeedData
import com.example.data.db.TaxSettingsEntity
import com.example.documents.BillDocumentPackage
import com.example.documents.OfficialDocumentType
import com.example.documents.OfficialExcelGenerator
import com.example.domain.FinancialCalculator
import com.example.domain.IndianNumberToWords
import com.example.domain.PasswordHasher
import com.example.domain.VerificationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import java.util.zip.ZipFile

class FmsAcceptanceTest {

    @Test
    fun `indian number to words matches all required examples and edge cases`() {
        assertEquals(
            "Rupees One Thousand Eight Hundred Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("1800"))
        )
        assertEquals(
            "Rupees Eighteen Thousand Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("18000"))
        )
        assertEquals(
            "Rupees Twenty-One Thousand Three Hundred and Eighty Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("21380"))
        )
        assertEquals(
            "Rupees Seventy-Three Thousand Six Hundred and Fifty-Five Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("73655"))
        )
        assertEquals(
            "Rupees One Lakh Sixty-Seven Thousand Seven Hundred and Ninety Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("167790"))
        )
        assertEquals(
            "Rupees One Thousand Eight Hundred and Twenty-Two Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("1822"))
        )
        assertEquals(
            "Rupees One Lakh Sixty-Five Thousand Nine Hundred and Sixty-Eight Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("165968"))
        )
        assertEquals(
            "Rupees Zero Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal.ZERO)
        )
        assertEquals(
            "Rupees One Lakh Eighty-Four Thousand Seven Hundred and Ninety-Eight and Twenty-One Paise Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("184798.21"))
        )
        assertEquals(
            "Rupees One Crore Twenty-Five Lakh Only.",
            IndianNumberToWords.toRupeesWords(BigDecimal("12500000"))
        )
    }

    @Test
    fun `november 2026 reference diet bill and nacof pmu totals match to the exact paise`() {
        val entries = SeedData.defaultNovemberDietEntries()
        val pmuLines = SeedData.defaultNovemberNacofLines()
        val summary = FinancialCalculator.summarizeBill(entries, pmuLines)

        assertEquals(BigDecimal("167790.00"), summary.totalGross)
        assertEquals(BigDecimal("1822.00"), summary.totalItDeduction)
        assertEquals(BigDecimal("0.00"), summary.totalGst)
        assertEquals(BigDecimal("165968.00"), summary.totalNetPayable)
        assertEquals(BigDecimal("39620.00"), summary.totalAdvance)
        assertEquals(45, summary.pmuItemCount)
        assertEquals(BigDecimal("184798.21"), summary.pmuTotalAmount)

        // Verify breakdown expression parser (24420+1800+13400 = 39620)
        assertEquals(BigDecimal("39620.00"), FinancialCalculator.evaluateAdditionExpression("24420+1800+13400"))

        // Verify PMU Boost discount calculation (553.33 @ 4% = 531.20 * 20 = 10624.00)
        val boost = FinancialCalculator.calculatePmuLine(BigDecimal("553.33"), BigDecimal("4"), BigDecimal("20.00"))
        assertEquals(BigDecimal("531.20"), boost.rateAfterDiscount)
        assertEquals(BigDecimal("10624.00"), boost.amount)
    }

    @Test
    fun `compulsory verification engine passes clean reference data and flags unconfirmed IT or bad IFSC`() {
        val school = SeedData.defaultSchool()
        val bill = SeedData.defaultNovemberBill()
        val entries = SeedData.defaultNovemberDietEntries()
        val pmuLines = SeedData.defaultNovemberNacofLines()
        val vendors = SeedData.defaultVendors()
        val settings = TaxSettingsEntity()

        val cleanReport = VerificationEngine.verify(school, bill, entries, pmuLines, vendors, settings)
        assertTrue("Expected clean November 2026 reference report, got: ${cleanReport.checks}", cleanReport.isCompletelyClean)

        // Introduce unconfirmed IT & invalid IFSC; verification must catch both without mutating source
        val brokenEntries = entries.mapIndexed { idx, e ->
            if (idx == 0) e.copy(itConfirmed = false, ifscCode = "BADIFSC") else e
        }
        val flaggedReport = VerificationEngine.verify(school, bill, brokenEntries, pmuLines, vendors, settings)
        assertFalse(flaggedReport.isCompletelyClean)
        assertTrue(flaggedReport.errorCount >= 2)
    }

    @Test
    fun `all 7 official excel workbooks generate valid ooxml with formulas text accounts and a4 print setup`() {
        val school = SeedData.defaultSchool()
        val bill = SeedData.defaultNovemberBill()
        val entries = SeedData.defaultNovemberDietEntries()
        val pmuLines = SeedData.defaultNovemberNacofLines()
        val settings = TaxSettingsEntity()
        val summary = FinancialCalculator.summarizeBill(entries, pmuLines)
        val pkg = BillDocumentPackage(school, bill, entries, pmuLines, settings, summary)

        val tempDir = File(System.getProperty("java.io.tmpdir"), "tgmreis_xlsx_test").apply { mkdirs() }
        OfficialDocumentType.entries.forEach { docType ->
            val outFile = File(tempDir, "${docType.filePrefix}_NOV_2026.xlsx")
            OfficialExcelGenerator.generate(docType, pkg, outFile)
            assertTrue("Missing ${outFile.name}", outFile.exists() && outFile.length() > 1000)

            ZipFile(outFile).use { zip ->
                val sheetXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
                assertTrue("A4 paperSize=9 required in ${docType.code}", sheetXml.contains("paperSize=\"9\""))
                assertTrue("Sheet protection required in ${docType.code}", sheetXml.contains("sheetProtection"))
                if (docType == OfficialDocumentType.PROCEEDINGS_FINANCE_OFFICER) {
                    assertTrue(sheetXml.contains("PROCEEDINGS OF THE FINANCE OFFICER"))
                    assertTrue(sheetXml.contains("188902000001047"))
                    assertTrue(sheetXml.contains("SUM(E"))
                }
                if (docType == OfficialDocumentType.NACOF_STOCK_RECEIVED) {
                    assertTrue(sheetXml.contains("PROVISIONS STOCK RECEIVED FROM NACOF HYDERABAD"))
                    assertTrue(sheetXml.contains("ROUND(C"))
                    assertTrue(sheetXml.contains("184798.21"))
                }
            }
        }
    }

    @Test
    fun `password hasher verifies valid and rejects invalid credentials`() {
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword("admin123", salt)
        assertTrue(PasswordHasher.verifyPassword("admin123", salt, hash))
        assertFalse(PasswordHasher.verifyPassword("wrong", salt, hash))
    }

    @Test
    fun `default seeded desk accounts authenticate cleanly with username and password`() {
        val seededUsers = SeedData.defaultUsers()
        val admin = seededUsers.first { it.username == "admin" }
        val operator = seededUsers.first { it.username == "operator" }
        val officer = seededUsers.first { it.username == "officer" }

        assertTrue(PasswordHasher.verifyPassword("admin123", admin.passwordSalt, admin.passwordHash))
        assertTrue(PasswordHasher.verifyPassword("oper123", operator.passwordSalt, operator.passwordHash))
        assertTrue(PasswordHasher.verifyPassword("off123", officer.passwordSalt, officer.passwordHash))
        assertFalse(PasswordHasher.verifyPassword("invalid", admin.passwordSalt, admin.passwordHash))
    }

    @Test
    fun `mobile otp helper normalizes indian phone numbers and masks safely`() {
        assertEquals("+919876543210", com.example.ui.PhoneOtpAuthHelper.normalizeIndianPhoneE164("9876543210"))
        assertEquals("+919876543210", com.example.ui.PhoneOtpAuthHelper.normalizeIndianPhoneE164("+91 98765-43210"))
        assertEquals("+919876543210", com.example.ui.PhoneOtpAuthHelper.normalizeIndianPhoneE164("919876543210"))
        assertEquals(null, com.example.ui.PhoneOtpAuthHelper.normalizeIndianPhoneE164("12345"))
        assertEquals(null, com.example.ui.PhoneOtpAuthHelper.normalizeIndianPhoneE164("5123456789"))
        assertEquals("+91 ******3210", com.example.ui.PhoneOtpAuthHelper.maskPhone("+919876543210"))
    }

    @Test
    fun `editable commodity row recomputes revised rate times quantity accurately`() {
        val row = com.example.ui.EditableCommodityRow(
            localKey = 1L,
            itemName = "Sunflower Oil",
            scheduleRate = "222.00",
            revisedRate = "195.36",
            quantity = "272"
        ).recomputeAmount()
        assertEquals("53137.92", row.amount)

        val entity = row.toEntity(billId = 1L, slNo = 1)
        assertEquals("195.36", entity.rateAfterDiscount)
        assertEquals("53137.92", entity.amount)
        assertEquals("12", entity.discountPercent)
    }
}
