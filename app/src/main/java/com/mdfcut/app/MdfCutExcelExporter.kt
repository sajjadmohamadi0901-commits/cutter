package com.mdfcut.app

import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.sqrt

/**
 * Creates a standards-compliant XLSX workbook without a network or third-party runtime dependency.
 * Dimensions and coordinates are exported as exact millimetre values.
 */
object MdfCutExcelExporter {
    private data class WorkbookSheet(
        val name: String,
        val headers: List<String>,
        val rows: List<List<Any?>>
    )

    fun createWorkbook(
        projectName: String,
        result: CuttingResult,
        parts: List<Part>,
        bandingTotals: Map<String, Double> = emptyMap()
    ): ByteArray {
        val placedCount = result.sheets.sumOf { it.placements.size }
        val unplacedCount = result.unplaced.sumOf { it.quantity }
        val cutLength = result.sheets.sumOf { sheet ->
            sheet.cutSteps.sumOf { cut ->
                sqrt(
                    (cut.x2Mm - cut.x1Mm) * (cut.x2Mm - cut.x1Mm) +
                        (cut.y2Mm - cut.y1Mm) * (cut.y2Mm - cut.y1Mm)
                )
            }
        }

        val summaryRows = mutableListOf<List<Any?>>(
            listOf("پروژه", projectName),
            listOf("زمان تهیه گزارش", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())),
            listOf("تعداد ورق مصرفی", result.sheets.size),
            listOf("تعداد قطعات چیده‌شده", placedCount),
            listOf("تعداد قطعات چیده‌نشده", unplacedCount),
            listOf("مساحت کل ورق خام (mm²)", result.totalArea),
            listOf("مساحت قطعات (mm²)", result.usedArea),
            listOf("مساحت پرت قابل استفاده (mm²)", result.reusableOffcutArea),
            listOf("مساحت پرت غیرقابل استفاده و تیغ (mm²)", result.wasteArea),
            listOf("درصد پرت غیرقابل استفاده", result.wastePercent),
            listOf("ضخامت تیغ (mm)", result.kerf),
            listOf("تعداد کل برش‌ها", result.sheets.sumOf { it.cutSteps.size }),
            listOf("طول کل مسیر برش (mm)", cutLength)
        )
        if (bandingTotals.isNotEmpty()) {
            summaryRows += listOf("نوع نوار لبه", "متراژ (m)")
            bandingTotals.toSortedMap().forEach { (type, metres) ->
                summaryRows += listOf(type, metres)
            }
        }

        val cutListRows = parts.map { part ->
            listOf(
                part.id, part.name, panelLabelForOutput(part.label), part.material, part.thicknessMm,
                part.grainDirection, part.width, part.height, part.quantity,
                if (part.canRotate) "بله" else "خیر",
                if (part.enabled) "فعال" else "غیرفعال",
                part.edgeTop, part.edgeRight, part.edgeBottom, part.edgeLeft
            )
        }

        val panelRows = result.sheets.flatMap { sheet ->
            sheet.placements.map { placement ->
                val part = placement.part
                listOf(
                    sheet.index, part.id, part.name, panelLabelForOutput(part.label), sheet.material,
                    sheet.thicknessMm, part.grainDirection,
                    part.width, part.height, placement.width, placement.height,
                    placement.x, placement.y, if (placement.rotated) "بله" else "خیر",
                    part.edgeTop, part.edgeRight, part.edgeBottom, part.edgeLeft,
                    sheet.sourceStockId.orEmpty()
                )
            }
        }

        val cutRows = result.sheets.flatMap { sheet ->
            sheet.cutSteps.map { cut ->
                val length = sqrt(
                    (cut.x2Mm - cut.x1Mm) * (cut.x2Mm - cut.x1Mm) +
                        (cut.y2Mm - cut.y1Mm) * (cut.y2Mm - cut.y1Mm)
                )
                listOf(
                    sheet.index, cut.number,
                    if (cut.axis == CutAxis.VERTICAL) "عمودی" else "افقی",
                    cut.x1Mm, cut.y1Mm, cut.x2Mm, cut.y2Mm, length, cut.partName
                )
            }
        }

        val offcutRows = result.sheets.flatMap { sheet ->
            sheet.offcuts.map { offcut ->
                listOf(
                    sheet.index, offcut.x, offcut.y, offcut.width, offcut.height,
                    offcut.width.toLong() * offcut.height, sheet.material,
                    sheet.thicknessMm, sheet.grainDirection, sheet.sourceStockId.orEmpty()
                )
            }
        }

        val unplacedRows = result.unplaced.map { part ->
            listOf(
                part.id, part.name, panelLabelForOutput(part.label), part.material, part.thicknessMm,
                part.grainDirection, part.width, part.height, part.quantity,
                part.edgeTop, part.edgeRight, part.edgeBottom, part.edgeLeft
            )
        }

        val sheets = listOf(
            WorkbookSheet("Summary", listOf("شاخص", "مقدار"), summaryRows),
            WorkbookSheet(
                "CutList",
                listOf(
                    "شناسه قطعه", "نام قطعه", "برچسب", "جنس", "ضخامت (mm)", "جهت رگه",
                    "عرض (mm)", "ارتفاع (mm)", "تعداد", "چرخش مجاز", "وضعیت",
                    "نوار بالا", "نوار راست", "نوار پایین", "نوار چپ"
                ),
                cutListRows
            ),
            WorkbookSheet(
                "Panels",
                listOf(
                    "ورق", "شناسه قطعه", "نام قطعه", "برچسب", "جنس ورق", "ضخامت (mm)",
                    "جهت رگه", "عرض اصلی (mm)", "ارتفاع اصلی (mm)", "عرض برش (mm)",
                    "ارتفاع برش (mm)", "موقعیت X (mm)", "موقعیت Y (mm)", "چرخش ۹۰ درجه",
                    "نوار بالا", "نوار راست", "نوار پایین", "نوار چپ", "شناسه موجودی"
                ),
                panelRows
            ),
            WorkbookSheet(
                "Cuts",
                listOf(
                    "ورق", "شماره برش", "جهت", "X شروع (mm)", "Y شروع (mm)",
                    "X پایان (mm)", "Y پایان (mm)", "طول برش (mm)", "نام قطعه"
                ),
                cutRows
            ),
            WorkbookSheet(
                "Offcuts",
                listOf(
                    "ورق", "موقعیت X (mm)", "موقعیت Y (mm)", "عرض (mm)", "ارتفاع (mm)",
                    "مساحت (mm²)", "جنس", "ضخامت (mm)", "جهت رگه", "شناسه موجودی"
                ),
                offcutRows
            ),
            WorkbookSheet(
                "Unplaced",
                listOf(
                    "شناسه قطعه", "نام قطعه", "برچسب", "جنس", "ضخامت (mm)", "جهت رگه",
                    "عرض (mm)", "ارتفاع (mm)", "تعداد", "نوار بالا", "نوار راست",
                    "نوار پایین", "نوار چپ"
                ),
                unplacedRows
            )
        )

        return ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                putText(zip, "[Content_Types].xml", contentTypes(sheets.size))
                putText(zip, "_rels/.rels", rootRelationships())
                putText(zip, "xl/workbook.xml", workbookXml(sheets))
                putText(zip, "xl/_rels/workbook.xml.rels", workbookRelationships(sheets.size))
                putText(zip, "xl/styles.xml", stylesXml())
                sheets.forEachIndexed { index, sheet ->
                    putText(zip, "xl/worksheets/sheet${index + 1}.xml", worksheetXml(sheet))
                }
            }
            output.toByteArray()
        }
    }

    private fun contentTypes(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        repeat(sheetCount) { index ->
            append("""<Override PartName="/xl/worksheets/sheet${index + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun rootRelationships(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    private fun workbookXml(sheets: List<WorkbookSheet>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><bookViews><workbookView/></bookViews><sheets>""")
        sheets.forEachIndexed { index, sheet ->
            append("""<sheet name="${xml(sheet.name)}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRelationships(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        repeat(sheetCount) { index ->
            append("""<Relationship Id="rId${index + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${index + 1}.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun stylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><color rgb="FFFFFFFF"/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF1F4E78"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="1" borderId="0" xfId="0" applyFont="1" applyFill="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""

    private fun worksheetXml(sheet: WorkbookSheet): String {
        val allRows = listOf(sheet.headers) + sheet.rows
        val maxColumns = sheet.headers.size.coerceAtLeast(allRows.maxOfOrNull { it.size } ?: 1)
        val lastColumn = columnName(maxColumns)
        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><sheetFormatPr defaultRowHeight="18"/><sheetData>""")
            allRows.forEachIndexed { rowIndex, row ->
                append("""<row r="${rowIndex + 1}">""")
                row.forEachIndexed { columnIndex, value ->
                    if (value != null) {
                        val reference = "${columnName(columnIndex + 1)}${rowIndex + 1}"
                        val style = if (rowIndex == 0) """ s="1"""" else ""
                        when (value) {
                            is Number -> {
                                val number = value.toString()
                                append("""<c r="$reference"$style><v>${xml(number)}</v></c>""")
                            }
                            is Boolean -> append("""<c r="$reference" t="b"$style><v>${if (value) 1 else 0}</v></c>""")
                            else -> append("""<c r="$reference" t="inlineStr"$style><is><t xml:space="preserve">${xml(value.toString())}</t></is></c>""")
                        }
                    }
                }
                append("</row>")
            }
            append("</sheetData>")
            if (allRows.size > 1) append("""<autoFilter ref="A1:$lastColumn${allRows.size}"/>""")
            append("</worksheet>")
        }
    }

    private fun columnName(number: Int): String {
        var value = number
        val result = StringBuilder()
        while (value > 0) {
            val remainder = (value - 1) % 26
            result.append(('A'.code + remainder).toChar())
            value = (value - 1) / 26
        }
        return result.reverse().toString()
    }

    private fun xml(value: String): String = buildString(value.length) {
        value.forEach { character ->
            when (character) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (character == '\t' || character == '\n' || character == '\r' || character.code >= 0x20) append(character)
            }
        }
    }

    private fun putText(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }
}
