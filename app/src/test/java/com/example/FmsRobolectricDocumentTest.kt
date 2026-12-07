package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.SeedData
import com.example.data.db.TaxSettingsEntity
import com.example.documents.BillDocumentPackage
import com.example.documents.DocumentExportManager
import com.example.documents.OfficialDocumentType
import com.example.domain.FinancialCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FmsRobolectricDocumentTest {

    @Test
    fun `app name and all 7 official PDFs, Excel workbooks, and ZIP bundle generate cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("TGMREIS FMS", context.getString(R.string.app_name))

        val school = SeedData.defaultSchool()
        val bill = SeedData.defaultNovemberBill()
        val entries = SeedData.defaultNovemberDietEntries()
        val pmuLines = SeedData.defaultNovemberNacofLines()
        val settings = TaxSettingsEntity()
        val summary = FinancialCalculator.summarizeBill(entries, pmuLines)
        val pkg = BillDocumentPackage(school, bill, entries, pmuLines, settings, summary)

        val (zipFile, generatedList) = DocumentExportManager.generateAllAsZip(context, pkg)
        assertEquals(OfficialDocumentType.entries.size * 2, generatedList.size)
        assertTrue("ZIP file must exist and be non-empty", zipFile.exists() && zipFile.length() > 5000)

        generatedList.forEach { res ->
            assertTrue("${res.file.name} must exist", res.file.exists() && res.file.length() > 500)
            if (res.format == "PDF") {
                val header = res.file.inputStream().use { ins ->
                    ByteArray(5).also { ins.read(it) }.toString(Charsets.US_ASCII)
                }
                assertEquals("PDF header check for ${res.file.name}", "%PDF-", header)
            }
        }

        ZipFile(zipFile).use { zf ->
            assertEquals(14, zf.size())
        }
    }
}
