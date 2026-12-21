package com.mdfcut.app

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/** Real-size vector exports. Coordinates and DXF units are millimetres. */
internal object VectorCutExporter {
    private val palette = CutListVisualStyle.PANEL_PALETTE_HEX

    fun shareSvg(
        context: Context,
        projectName: String,
        sheet: SheetResult,
        unit: String = MeasurementUnits.CM,
        decimals: Int = 2,
        denominator: Int = 16
    ) {
        share(
            context,
            svgDocument(sheet, projectName, unit, decimals, denominator),
            "${safeName(projectName)}-sheet-${sheet.index}.svg",
            "image/svg+xml",
            "Share SVG cutting layout"
        )
    }

    fun shareDxf(
        context: Context,
        projectName: String,
        sheet: SheetResult,
        unit: String = MeasurementUnits.CM,
        decimals: Int = 2,
        denominator: Int = 16
    ) {
        share(
            context,
            dxfDocument(sheet, projectName, unit, decimals, denominator),
            "${safeName(projectName)}-sheet-${sheet.index}.dxf",
            "application/dxf",
            "Share DXF cutting layout"
        )
    }

    internal fun svgDocument(
        sheet: SheetResult,
        projectName: String = "MDFCut",
        unit: String = MeasurementUnits.CM,
        decimals: Int = 2,
        denominator: Int = 16
    ): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine(
            """<svg xmlns="http://www.w3.org/2000/svg" width="${sheet.sheetWidth}mm" height="${sheet.sheetHeight}mm" viewBox="0 0 ${sheet.sheetWidth} ${sheet.sheetHeight}">"""
        )
        appendLine("""<title>${xmlEscape(projectName)} · Sheet ${sheet.index}</title>""")
        appendLine("""<desc>${sheet.sheetWidth} × ${sheet.sheetHeight} mm; ${sheet.placements.size} panels; ${sheet.cutSteps.size} cuts</desc>""")
        appendLine("""<g id="sheet" fill="#ffffff" stroke="#263238" stroke-width="2">""")
        appendLine("""<rect x="0" y="0" width="${sheet.sheetWidth}" height="${sheet.sheetHeight}"/>""")
        appendLine("</g>")

        appendLine("""<g id="offcuts" fill="#ffffff" stroke="#cbd3d7" stroke-width="1.2">""")
        sheet.offcuts.forEach { offcut ->
            appendLine("""<rect x="${offcut.x}" y="${offcut.y}" width="${offcut.width}" height="${offcut.height}"/>""")
        }
        appendLine("</g>")

        appendLine("""<g id="offcut-labels" fill="#949da2" font-family="sans-serif" text-anchor="middle" dominant-baseline="middle">""")
        sheet.offcuts.forEach { offcut ->
            if (minOf(offcut.width, offcut.height) >= 100) {
                val fontSize = (minOf(offcut.width, offcut.height) / 10.0).coerceIn(12.0, 48.0)
                val label = MeasurementUnits.panelDimensionsLabel(offcut.width, offcut.height, unit, decimals, denominator) + unitSuffix(unit)
                appendLine(
                    """<text x="${offcut.x + offcut.width / 2}" y="${offcut.y + offcut.height / 2}" font-size="${fmt(fontSize)}">${xmlEscape(label)}</text>"""
                )
            }
        }
        appendLine("</g>")

        appendLine("""<g id="panels" stroke="#455a64" stroke-width="1.5">""")
        sheet.placements.forEach { placement ->
            val colorIndex = Math.floorMod(placement.part.id, palette.size.toLong()).toInt()
            val fill = palette[colorIndex]
            appendLine(
                """<rect x="${placement.x}" y="${placement.y}" width="${placement.width}" height="${placement.height}" fill="$fill"/>"""
            )
        }
        appendLine("</g>")

        appendLine("""<g id="panel-dimensions" fill="#37474F" font-family="sans-serif" text-anchor="middle" dominant-baseline="middle">""")
        sheet.placements.forEach { placement ->
            val font = (minOf(placement.width, placement.height) / 8).coerceIn(4, 28)
            val widthLabel = MeasurementUnits.fromMillimetresForSheetLabel(placement.width, unit, decimals, denominator)
            val heightLabel = MeasurementUnits.fromMillimetresForSheetLabel(placement.height, unit, decimals, denominator)
            appendLine("""<text x="${placement.x + placement.width / 2}" y="${placement.y + font + 6}" font-size="$font">${xmlEscape(widthLabel)}</text>""")
            val sideX = placement.x + font + 6
            val sideY = placement.y + placement.height / 2
            appendLine("""<text x="$sideX" y="$sideY" font-size="$font" transform="rotate(-90 $sideX $sideY)">${xmlEscape(heightLabel)}</text>""")
        }
        appendLine("</g>")

        appendLine("""<g id="edge-banding" fill="none" stroke="#35458A" stroke-width="3" stroke-linecap="square" stroke-dasharray="6 4">""")
        sheet.placements.forEach { placement ->
            val bands = rotateEdgeBandingForSheetDisplay(placement.part, if (placement.rotated) 1 else 0)
            val x = placement.x
            val y = placement.y
            val right = x + placement.width
            val bottom = y + placement.height
            if (bands.top.isNotBlank()) appendLine("""<line x1="$x" y1="$y" x2="$right" y2="$y"/>""")
            if (bands.bottom.isNotBlank()) appendLine("""<line x1="$x" y1="$bottom" x2="$right" y2="$bottom"/>""")
            if (bands.left.isNotBlank()) appendLine("""<line x1="$x" y1="$y" x2="$x" y2="$bottom"/>""")
            if (bands.right.isNotBlank()) appendLine("""<line x1="$right" y1="$y" x2="$right" y2="$bottom"/>""")
        }
        appendLine("</g>")

        appendLine("""<g id="cut-lines" fill="none" stroke="#d32f2f" stroke-width="1.5" stroke-dasharray="8 5">""")
        sheet.cutSteps.forEach { cut ->
            appendLine("""<line x1="${fmt(cut.x1Mm)}" y1="${fmt(cut.y1Mm)}" x2="${fmt(cut.x2Mm)}" y2="${fmt(cut.y2Mm)}"/>""")
        }
        appendLine("</g>")

        appendLine("""<g id="labels" fill="#263238" font-family="sans-serif" text-anchor="middle" dominant-baseline="middle">""")
        sheet.placements.forEach { placement ->
            val label = panelLabelForOutput(placement.part.label)
            if (label.isNotBlank()) {
                val fontSize = minOf(placement.width, placement.height).div(8).coerceIn(3, 32)
                appendLine(
                    """<text x="${placement.x + placement.width / 2}" y="${placement.y + placement.height / 2}" font-size="$fontSize">${xmlEscape(label)}</text>"""
                )
            }
        }
        sheet.cutSteps.forEach { cut ->
            val x = (cut.x1Mm + cut.x2Mm) / 2.0
            val y = (cut.y1Mm + cut.y2Mm) / 2.0
            appendLine("""<text x="${fmt(x)}" y="${fmt(y)}" font-size="18" fill="#b71c1c">${cut.number}</text>""")
        }
        appendLine("</g>")
        appendLine("</svg>")
    }

    internal fun dxfDocument(
        sheet: SheetResult,
        projectName: String = "MDFCut",
        unit: String = MeasurementUnits.CM,
        decimals: Int = 2,
        denominator: Int = 16
    ): String = buildString {
        fun group(code: Int, value: String) {
            append(code).append('\n').append(value).append('\n')
        }
        fun number(value: Double): String = String.format(Locale.US, "%.3f", value)
        fun addLine(layer: String, x1: Double, y1: Double, x2: Double, y2: Double) {
            group(0, "LINE")
            group(8, layer)
            group(10, number(x1))
            group(20, number(y1))
            group(30, "0.0")
            group(11, number(x2))
            group(21, number(y2))
            group(31, "0.0")
        }
        fun rectangle(layer: String, x: Int, top: Int, width: Int, height: Int) {
            val bottom = sheet.sheetHeight - top - height
            val right = x + width
            val upper = bottom + height
            addLine(layer, x.toDouble(), bottom.toDouble(), right.toDouble(), bottom.toDouble())
            addLine(layer, right.toDouble(), bottom.toDouble(), right.toDouble(), upper.toDouble())
            addLine(layer, right.toDouble(), upper.toDouble(), x.toDouble(), upper.toDouble())
            addLine(layer, x.toDouble(), upper.toDouble(), x.toDouble(), bottom.toDouble())
        }
        fun addText(
            layer: String,
            x: Double,
            y: Double,
            height: Double,
            value: String,
            rotation: Double = 0.0
        ) {
            group(0, "TEXT")
            group(8, layer)
            group(10, number(x))
            group(20, number(y))
            group(30, "0.0")
            group(40, number(height.coerceAtLeast(1.0)))
            if (rotation != 0.0) group(50, number(rotation))
            group(1, asciiText(value))
        }

        group(0, "SECTION")
        group(2, "HEADER")
        group(9, "\$ACADVER")
        group(1, "AC1009")
        group(9, "\$INSUNITS")
        group(70, "4")
        group(0, "ENDSEC")

        group(0, "SECTION")
        group(2, "TABLES")
        group(0, "TABLE")
        group(2, "LAYER")
        group(70, "8")
        listOf(
            "SHEET" to "7",
            "PANELS" to "3",
            "OFFCUTS" to "8",
            "CUTS" to "1",
            "LABELS" to "7",
            "OFFCUT_LABELS" to "8",
            "BANDING" to "5",
            "DIMENSIONS" to "4"
        ).forEach { (name, color) ->
            group(0, "LAYER")
            group(2, name)
            group(70, "0")
            group(62, color)
            group(6, "CONTINUOUS")
        }
        group(0, "ENDTAB")
        group(0, "ENDSEC")

        group(0, "SECTION")
        group(2, "ENTITIES")
        rectangle("SHEET", 0, 0, sheet.sheetWidth, sheet.sheetHeight)
        sheet.offcuts.forEach { offcut ->
            rectangle("OFFCUTS", offcut.x, offcut.y, offcut.width, offcut.height)
            if (minOf(offcut.width, offcut.height) >= 100) {
                val bottom = sheet.sheetHeight - offcut.y - offcut.height
                val label = MeasurementUnits.panelDimensionsLabel(offcut.width, offcut.height, unit, decimals, denominator)
                    .replace("×", " x ") + unitSuffix(unit)
                addText(
                    "OFFCUT_LABELS",
                    offcut.x + offcut.width / 2.0,
                    bottom + offcut.height / 2.0,
                    (minOf(offcut.width, offcut.height) / 10.0).coerceIn(12.0, 48.0),
                    label
                )
            }
        }
        sheet.placements.forEach { placement ->
            rectangle("PANELS", placement.x, placement.y, placement.width, placement.height)
            val label = panelLabelForOutput(placement.part.label)
            if (label.isNotBlank()) {
                val bottom = sheet.sheetHeight - placement.y - placement.height
                addText(
                    "LABELS",
                    placement.x + placement.width / 2.0,
                    bottom + placement.height / 2.0,
                    minOf(placement.width, placement.height) / 10.0,
                    label
                )
            }

            val font = (minOf(placement.width, placement.height) / 10.0).coerceIn(8.0, 32.0)
            val widthText = MeasurementUnits.fromMillimetresForSheetLabel(placement.width, unit, decimals, denominator)
            val heightText = MeasurementUnits.fromMillimetresForSheetLabel(placement.height, unit, decimals, denominator)
            val centerX = placement.x + placement.width / 2.0
            val bottom = sheet.sheetHeight - placement.y - placement.height
            val centerY = bottom + placement.height / 2.0
            addText("DIMENSIONS", centerX, bottom + placement.height - font * 1.6, font, widthText)
            addText("DIMENSIONS", placement.x + font * 1.6, centerY, font, heightText, 90.0)

            val bands = rotateEdgeBandingForSheetDisplay(placement.part, if (placement.rotated) 1 else 0)
            val xLeft = placement.x + 1.5
            val xRight = placement.x + placement.width - 1.5
            val yTop = (sheet.sheetHeight - placement.y).toDouble() - 1.5
            val yBottom = bottom.toDouble() + 1.5
            if (bands.top.isNotBlank()) addLine("BANDING", xLeft, yTop, xRight, yTop)
            if (bands.bottom.isNotBlank()) addLine("BANDING", xLeft, yBottom, xRight, yBottom)
            if (bands.left.isNotBlank()) addLine("BANDING", xLeft, yBottom, xLeft, yTop)
            if (bands.right.isNotBlank()) addLine("BANDING", xRight, yBottom, xRight, yTop)
        }
        sheet.cutSteps.forEachIndexed { index, cut ->
            addLine(
                "CUTS",
                cut.x1Mm,
                sheet.sheetHeight - cut.y1Mm,
                cut.x2Mm,
                sheet.sheetHeight - cut.y2Mm
            )
            addText(
                "LABELS",
                (cut.x1Mm + cut.x2Mm) / 2.0,
                sheet.sheetHeight - (cut.y1Mm + cut.y2Mm) / 2.0,
                12.0,
                (index + 1).toString()
            )
        }
        addText(
            "LABELS",
            0.0,
            sheet.sheetHeight.toDouble() + 20.0,
            12.0,
            projectName + " · Sheet " + sheet.index + " · mm"
        )
        group(0, "ENDSEC")
        group(0, "EOF")
    }

    private fun share(
        context: Context,
        content: String,
        fileName: String,
        mimeType: String,
        chooserTitle: String
    ) {
        val folder = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(folder, fileName)
        FileOutputStream(file).use { it.write(content.toByteArray(Charsets.UTF_8)) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun unitSuffix(unit: String): String = when (unit) {
        MeasurementUnits.MM -> " mm"
        MeasurementUnits.CM -> " cm"
        MeasurementUnits.INCHES, MeasurementUnits.INCHES_FRAC -> " in"
        MeasurementUnits.FEET_INCHES, MeasurementUnits.FEET_INCHES_FRAC -> " ft/in"
        else -> ""
    }

    private fun fmt(value: Double): String = String.format(Locale.US, "%.3f", value)

    private fun xmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun asciiText(value: String): String = value
        .replace('\r', ' ')
        .replace('\n', ' ')
        .map { if (it.code in 32..126) it else '_' }
        .joinToString("")
        .take(80)
        .ifBlank { "Panel" }

    private fun safeName(value: String): String =
        value.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").take(40).ifBlank { "project" }
}
