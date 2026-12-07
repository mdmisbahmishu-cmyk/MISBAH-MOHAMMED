package com.example.documents

import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin OpenXML (.xlsx) workbook generator.
 * Produces spec-compliant Microsoft Excel workbooks with:
 * - Real formulas (=SUM, =ROUND, arithmetic) with pre-calculated cached values
 * - Explicit Text formatting (@) for Account Numbers, IFSC, PAN, Invoice Numbers
 * - Locked calculation/formula cells vs unlocked editable input cells with Sheet Protection
 * - Exact column widths, row heights, merged cells, thin/medium borders, fonts & alignments
 * - A4 paperSize="9", print areas, repeating header rows, and hidden gridlines for official printouts
 * - Zero unnecessary extra worksheets
 */
class OoxmlWorkbookBuilder(
    private val sheetName: String,
    private val columnWidths: List<Double>,
    private val landscape: Boolean = false,
    private val protectCalculatedCells: Boolean = true,
    private val repeatHeaderRows: String? = null
) {

    enum class StyleId(val index: Int) {
        TITLE_CENTER(0),          // 12pt Bold Center (no border)
        SUBTITLE_CENTER(1),       // 11pt Bold Center (no border)
        BODY_LEFT(2),             // 10pt Normal Left Wrap (no border)
        BODY_BOLD_LEFT(3),        // 10pt Bold Left Wrap (no border)
        BODY_BOLD_UNDER_CENTER(4),// 12pt Bold Underline Center (no border)
        TABLE_HEADER(5),          // 10pt Bold Center Wrap Thin Border Locked
        TEXT_LOCKED_CENTER(6),    // 10pt Bold Center Wrap Thin Border Text(@) Locked
        TEXT_UNLOCKED_CENTER(7),  // 10pt Normal Center Wrap Thin Border Text(@) Unlocked
        TEXT_UNLOCKED_LEFT(8),    // 10pt Normal Left Wrap Thin Border Text(@) Unlocked
        NUM_UNLOCKED_DEC2(9),     // 10pt Normal Right Thin Border #,##0.00 Unlocked
        NUM_LOCKED_DEC2(10),      // 10pt Bold Right Thin Border #,##0.00 Locked (formula)
        NUM_LOCKED_INT(11),       // 10pt Bold Center Thin Border #,##0 Locked (formula)
        NUM_LOCKED_EQ00(12),      // 10pt Bold Center Thin Border #,##0"=00" Locked
        PCT_UNLOCKED(13),         // 10pt Normal Center Thin Border 0"%" Unlocked
        BOX_TITLE_CENTER(14),     // 12pt Bold Center Medium Border
        BODY_RIGHT(15),           // 10pt Normal Right
        BODY_BOLD_RIGHT(16)       // 10pt Bold Right
    }

    sealed class CellValue {
        data class Text(val value: String) : CellValue()
        data class Number(val value: Double) : CellValue()
        data class Formula(val formula: String, val cachedNumber: Double) : CellValue()
    }

    data class CellDef(
        val col: Int, // 1-based
        val value: CellValue,
        val style: StyleId
    )

    private val rows = sortedMapOf<Int, MutableList<CellDef>>()
    private val rowHeights = mutableMapOf<Int, Double>()
    private val mergedRanges = mutableListOf<String>()
    private var maxRow = 1
    private var maxCol = columnWidths.size.coerceAtLeast(1)

    fun setRowHeight(row: Int, heightPt: Double) {
        rowHeights[row] = heightPt
        if (row > maxRow) maxRow = row
    }

    fun setCellText(row: Int, col: Int, text: String, style: StyleId) {
        addCell(row, CellDef(col, CellValue.Text(text), style))
    }

    fun setCellNumber(row: Int, col: Int, value: Double, style: StyleId) {
        addCell(row, CellDef(col, CellValue.Number(value), style))
    }

    fun setCellFormula(row: Int, col: Int, formula: String, cachedNumber: Double, style: StyleId) {
        addCell(row, CellDef(col, CellValue.Formula(formula, cachedNumber), style))
    }

    fun merge(startRow: Int, startCol: Int, endRow: Int, endCol: Int) {
        mergedRanges.add("${colLetter(startCol)}$startRow:${colLetter(endCol)}$endRow")
    }

    private fun addCell(row: Int, cell: CellDef) {
        rows.getOrPut(row) { mutableListOf() }.add(cell)
        if (row > maxRow) maxRow = row
        if (cell.col > maxCol) maxCol = cell.col
    }

    fun writeTo(file: File): File {
        file.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            writeEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeEntry(zip, "_rels/.rels", rootRelsXml())
            writeEntry(zip, "xl/workbook.xml", workbookXml())
            writeEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeEntry(zip, "xl/styles.xml", stylesXml())
            writeEntry(zip, "xl/worksheets/sheet1.xml", sheetXml())
        }
        return file
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(): String {
        val safeName = xmlEscape(sheetName.take(31))
        val printArea = "'$safeName'!\$A\$1:\$${colLetter(maxCol)}\$$maxRow"
        val repeatDef = if (repeatHeaderRows != null) {
            "\n    <definedName name=\"_xlnm.Print_Titles\" localSheetId=\"0\">'$safeName'!$repeatHeaderRows</definedName>"
        } else ""
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$safeName" sheetId="1" r:id="rId1"/>
  </sheets>
  <definedNames>
    <definedName name="_xlnm.Print_Area" localSheetId="0">$printArea</definedName>$repeatDef
  </definedNames>
</workbook>"""
    }

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="3">
    <numFmt numFmtId="164" formatCode="#,##0.00"/>
    <numFmt numFmtId="165" formatCode="#,##0&quot;=00&quot;"/>
    <numFmt numFmtId="166" formatCode="0&quot;%&quot;"/>
  </numFmts>
  <fonts count="5">
    <font><sz val="10"/><name val="Times New Roman"/></font>
    <font><b/><sz val="10"/><name val="Times New Roman"/></font>
    <font><b/><sz val="12"/><name val="Times New Roman"/></font>
    <font><b/><sz val="11"/><name val="Times New Roman"/></font>
    <font><b/><u/><sz val="12"/><name val="Times New Roman"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="3">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FF000000"/></left>
      <right style="thin"><color rgb="FF000000"/></right>
      <top style="thin"><color rgb="FF000000"/></top>
      <bottom style="thin"><color rgb="FF000000"/></bottom>
      <diagonal/>
    </border>
    <border>
      <left style="medium"><color rgb="FF000000"/></left>
      <right style="medium"><color rgb="FF000000"/></right>
      <top style="medium"><color rgb="FF000000"/></top>
      <bottom style="medium"><color rgb="FF000000"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="17">
    <!-- 0: TITLE_CENTER -->
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <!-- 1: SUBTITLE_CENTER -->
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <!-- 2: BODY_LEFT -->
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
    <!-- 3: BODY_BOLD_LEFT -->
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
    <!-- 4: BODY_BOLD_UNDER_CENTER -->
    <xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <!-- 5: TABLE_HEADER -->
    <xf numFmtId="0" fontId="1" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="center" vertical="center" wrapText="1"/><protection locked="1"/></xf>
    <!-- 6: TEXT_LOCKED_CENTER (@) -->
    <xf numFmtId="49" fontId="1" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="center" vertical="center" wrapText="1"/><protection locked="1"/></xf>
    <!-- 7: TEXT_UNLOCKED_CENTER (@) -->
    <xf numFmtId="49" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="center" vertical="center" wrapText="1"/><protection locked="0"/></xf>
    <!-- 8: TEXT_UNLOCKED_LEFT (@) -->
    <xf numFmtId="49" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="left" vertical="center" wrapText="1"/><protection locked="0"/></xf>
    <!-- 9: NUM_UNLOCKED_DEC2 -->
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="right" vertical="center"/><protection locked="0"/></xf>
    <!-- 10: NUM_LOCKED_DEC2 -->
    <xf numFmtId="164" fontId="1" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="right" vertical="center"/><protection locked="1" hidden="1"/></xf>
    <!-- 11: NUM_LOCKED_INT -->
    <xf numFmtId="3" fontId="1" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="center" vertical="center"/><protection locked="1" hidden="1"/></xf>
    <!-- 12: NUM_LOCKED_EQ00 -->
    <xf numFmtId="165" fontId="1" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="center" vertical="center"/><protection locked="1" hidden="1"/></xf>
    <!-- 13: PCT_UNLOCKED -->
    <xf numFmtId="166" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1" applyProtection="1"><alignment horizontal="center" vertical="center"/><protection locked="0"/></xf>
    <!-- 14: BOX_TITLE_CENTER -->
    <xf numFmtId="0" fontId="2" fillId="0" borderId="2" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <!-- 15: BODY_RIGHT -->
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <!-- 16: BODY_BOLD_RIGHT -->
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
  </cellXfs>
</styleSheet>"""

    private fun sheetXml(): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("\n<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("\n  <sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>")
        sb.append("\n  <sheetViews><sheetView showGridLines=\"0\" tabSelected=\"1\" workbookViewId=\"0\"/></sheetViews>")
        sb.append("\n  <cols>")
        columnWidths.forEachIndexed { idx, w ->
            val col = idx + 1
            sb.append("\n    <col min=\"$col\" max=\"$col\" width=\"$w\" customWidth=\"1\"/>")
        }
        sb.append("\n  </cols>")
        sb.append("\n  <sheetData>")
        for ((rowNum, cellList) in rows) {
            val ht = rowHeights[rowNum]
            val htAttr = if (ht != null) " ht=\"$ht\" customHeight=\"1\"" else ""
            sb.append("\n    <row r=\"$rowNum\"$htAttr>")
            cellList.sortedBy { it.col }.forEach { cell ->
                val ref = "${colLetter(cell.col)}$rowNum"
                val s = cell.style.index
                when (val v = cell.value) {
                    is CellValue.Text -> {
                        sb.append("<c r=\"$ref\" s=\"$s\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xmlEscape(v.value)}</t></is></c>")
                    }
                    is CellValue.Number -> {
                        sb.append("<c r=\"$ref\" s=\"$s\"><v>${v.value}</v></c>")
                    }
                    is CellValue.Formula -> {
                        sb.append("<c r=\"$ref\" s=\"$s\"><f>${xmlEscape(v.formula)}</f><v>${v.cachedNumber}</v></c>")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("\n  </sheetData>")
        if (protectCalculatedCells) {
            sb.append("\n  <sheetProtection sheet=\"1\" objects=\"1\" scenarios=\"1\"/>")
        }
        if (mergedRanges.isNotEmpty()) {
            sb.append("\n  <mergeCells count=\"${mergedRanges.size}\">")
            mergedRanges.forEach { range ->
                sb.append("\n    <mergeCell ref=\"$range\"/>")
            }
            sb.append("\n  </mergeCells>")
        }
        sb.append("\n  <printOptions gridLines=\"0\" horizontalCentered=\"1\"/>")
        sb.append("\n  <pageMargins left=\"0.4\" right=\"0.4\" top=\"0.5\" bottom=\"0.5\" header=\"0.25\" footer=\"0.25\"/>")
        val orient = if (landscape) "landscape" else "portrait"
        sb.append("\n  <pageSetup paperSize=\"9\" orientation=\"$orient\" fitToWidth=\"1\" fitToHeight=\"0\"/>")
        sb.append("\n</worksheet>")
        return sb.toString()
    }

    companion object {
        fun colLetter(col: Int): String {
            var n = col
            val sb = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                sb.append(('A'.code + rem).toChar())
                n = (n - 1) / 26
            }
            return sb.reverse().toString()
        }

        private fun xmlEscape(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
