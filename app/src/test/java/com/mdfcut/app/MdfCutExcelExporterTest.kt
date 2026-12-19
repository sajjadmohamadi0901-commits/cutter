package com.mdfcut.app

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MdfCutExcelExporterTest {
    @Test
    fun createsWorkbookWithSummaryPanelsCutsOffcutsAndUnplacedSheets() {
        val part = Part(
            id = 701,
            name = "Door & shelf <A>",
            width = 500,
            height = 400,
            quantity = 2,
            label = "D-01",
            material = "MDF",
            grainDirection = "HORIZONTAL",
            edgeTop = "PVC 1 mm",
            edgeRight = "ABS 2 mm"
        )
        val result = CuttingEngine.optimize(
            1000,
            600,
            3,
            listOf(part, Part(702, "Oversize", 1200, 100, 1))
        )
        val bytes = MdfCutExcelExporter.createWorkbook(
            "Kitchen & Wardrobe",
            result,
            listOf(part),
            mapOf("PVC 1 mm" to 1.25, "ABS 2 mm" to 0.75)
        )

        val entries = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
            }
        }

        assertTrue(bytes.isNotEmpty())
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertEquals(6, entries.keys.count { it.matches(Regex("xl/worksheets/sheet[1-6].xml")) })
        assertTrue(entries.getValue("xl/workbook.xml").contains("Panels"))
        assertTrue(entries.getValue("xl/worksheets/sheet1.xml").contains("Kitchen &amp; Wardrobe"))
        assertTrue(entries.getValue("xl/worksheets/sheet2.xml").contains("Door &amp; shelf &lt;A&gt;"))
        assertTrue(entries.getValue("xl/worksheets/sheet3.xml").contains("Door &amp; shelf &lt;A&gt;"))
        assertTrue(entries.getValue("xl/worksheets/sheet3.xml").contains("PVC 1 mm"))
        assertTrue(entries.getValue("xl/worksheets/sheet4.xml").contains("شماره برش"))
        assertTrue(entries.getValue("xl/worksheets/sheet5.xml").contains("مساحت"))
        assertTrue(entries.getValue("xl/worksheets/sheet6.xml").contains("Oversize"))
    }

    @Test
    fun createsValidEmptyResultSheetsWithoutMalformedRows() {
        val bytes = MdfCutExcelExporter.createWorkbook("Empty", CuttingResult(emptyList(), emptyList(), 3), emptyList())
        val xml = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name.startsWith("xl/worksheets/")) xml += zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
            }
        }
        assertEquals(6, xml.size)
        assertTrue(xml.all { it.contains("<sheetData>") && it.contains("</sheetData>") })
    }
}
