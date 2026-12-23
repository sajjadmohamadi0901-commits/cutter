package com.mdfcut.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.FileInputStream
import java.util.Locale
import kotlin.math.min
import kotlin.math.abs
import kotlin.math.roundToInt

/** Creates printable, shareable PDF reports and part labels without a network connection. */
object MdfCutPdfExporter {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 34f
    // Keep the default export palette in the same part-ID order as SheetPreview.
    private val colors = intArrayOf(
        Color.rgb(240, 213, 212), Color.rgb(213, 231, 240),
        Color.rgb(241, 232, 207), Color.rgb(228, 221, 240),
        Color.rgb(220, 233, 217), Color.rgb(240, 223, 205)
    )

    fun shareReport(
        context: Context,
        projectName: String,
        result: CuttingResult,
        parts: List<Part>,
        unit: String,
        decimals: Int,
        denominator: Int,
        bandingEnabled: Boolean,
        bandingTotals: Map<String, Double>
    ) {
        val document = PdfDocument()
        try {
            var pageNumber = 1
            val summary = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber++).create())
            drawHeader(summary.canvas, "گزارش برش MDFCut", projectName)
            var y = 112f
            y += paragraph(summary.canvas, "تعداد ورق مصرفی: ${result.sheets.size}", MARGIN, y, PAGE_W - MARGIN * 2, 17f, true) + 12f
            y += paragraph(summary.canvas, "درصد پرت غیرقابل استفاده: ${String.format(Locale.US, "%.1f", result.wastePercent)}٪", MARGIN, y, PAGE_W - MARGIN * 2, 15f) + 10f
            y += paragraph(summary.canvas, "مساحت قطعات: ${result.usedArea} mm²", MARGIN, y, PAGE_W - MARGIN * 2, 13f) + 8f
            y += paragraph(summary.canvas, "مساحت تکه‌های قابل استفاده: ${result.reusableOffcutArea} mm²", MARGIN, y, PAGE_W - MARGIN * 2, 13f) + 8f
            y += paragraph(summary.canvas, "مساحت پرت و تیغ: ${result.wasteArea} mm²", MARGIN, y, PAGE_W - MARGIN * 2, 13f) + 18f
            if (result.unplaced.isNotEmpty()) {
                y += 12f
                y += paragraph(summary.canvas, "قطعات برش‌نخورده: ${result.unplaced.sumOf { it.quantity }}", MARGIN, y, PAGE_W - MARGIN * 2, 13f, true) + 8f
            }
            if (bandingEnabled && bandingTotals.isNotEmpty()) {
                y += paragraph(summary.canvas, "جمع متراژ نوار لبه", MARGIN, y, PAGE_W - MARGIN * 2, 14f, true) + 8f
                bandingTotals.forEach { (type, meters) ->
                    y += paragraph(summary.canvas, "$type: ${String.format(Locale.US, "%.2f", meters)} متر", MARGIN, y, PAGE_W - MARGIN * 2, 12f) + 5f
                }
            }
            footer(summary.canvas, pageNumber - 1)
            document.finishPage(summary)

            // Keep the summary compact and print every part on continuation pages.
            parts.chunked(24).forEachIndexed { index, pageParts ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber++).create())
                drawHeader(page.canvas, "فهرست کامل قطعات", projectName)
                var partY = 112f
                partY += paragraph(page.canvas, "صفحه ${index + 1} از ${(parts.size + 23) / 24}", MARGIN, partY, PAGE_W - MARGIN * 2, 10f) + 12f
                pageParts.forEach { part ->
                    partY += paragraph(page.canvas, partLine(part, unit, decimals, denominator), MARGIN, partY, PAGE_W - MARGIN * 2, 10.5f) + 5f
                }
                footer(page.canvas, pageNumber - 1)
                document.finishPage(page)
            }

            // List the exact remaining panels, not only their aggregate quantity.
            result.unplaced.chunked(24).forEachIndexed { index, pageParts ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber++).create())
                drawHeader(page.canvas, "قطعات برش‌نخورده", projectName)
                var unplacedY = 112f
                unplacedY += paragraph(
                    page.canvas,
                    "این قطعات در نقشه فعلی جای‌گذاری نشده‌اند و باید پیش از تولید بررسی شوند. صفحه ${index + 1} از ${(result.unplaced.size + 23) / 24}",
                    MARGIN, unplacedY, PAGE_W - MARGIN * 2, 10f
                ) + 14f
                pageParts.forEach { part ->
                    unplacedY += paragraph(page.canvas, partLine(part, unit, decimals, denominator), MARGIN, unplacedY, PAGE_W - MARGIN * 2, 10.5f) + 5f
                }
                footer(page.canvas, pageNumber - 1)
                document.finishPage(page)
            }

            result.sheets.forEach { sheet ->
                val cutsPerPage = if (sheet.cutSteps.isEmpty()) {
                    listOf(emptyList())
                } else if (sheet.cutSteps.size <= 18) {
                    listOf(sheet.cutSteps)
                } else {
                    listOf(sheet.cutSteps.take(18)) + sheet.cutSteps.drop(18).chunked(35)
                }
                cutsPerPage.forEachIndexed { cutPage, cutChunk ->
                    val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber++).create())
                    drawHeader(page.canvas, "نقشه ورق ${sheet.index}", projectName)
                    val canvas = page.canvas
                    val top = 105f
                    val maxW = PAGE_W - MARGIN * 2
                    val maxH = if (cutPage == 0) 310f else 90f
                    if (cutPage == 0) drawSheetPreview(canvas, sheet, MARGIN, top, maxW, maxH, unit, decimals, denominator)
                    var cy = if (cutPage == 0) top + maxH + 24f else top + 12f
                    paragraph(canvas, "${sheetDimensionText(sheet, unit, decimals, denominator)} · ${sheet.material} · ${sheet.thicknessMm} mm", MARGIN, cy, maxW, 13f, true)
                    cy += 26f
                    paragraph(canvas, "ترتیب برش ${if (cutsPerPage.size > 1) "(ادامه ${cutPage + 1})" else ""}", MARGIN, cy, maxW, 14f, true)
                    cy += 25f
                    cutChunk.forEach { cut ->
                        val axis = if (cut.axis == CutAxis.VERTICAL) "عمودی" else "افقی"
                        val from = if (cut.axis == CutAxis.VERTICAL) cut.y1Mm else cut.x1Mm
                        val to = if (cut.axis == CutAxis.VERTICAL) cut.y2Mm else cut.x2Mm
                        cy += paragraph(canvas, "${cut.number}. $axis · ${fmt(from, unit, decimals, denominator)} تا ${fmt(to, unit, decimals, denominator)} · ${cut.partName}", MARGIN, cy, maxW, 11f) + 3f
                    }
                    if (sheet.offcuts.isNotEmpty() && cutPage == 0) {
                        cy += 12f
                        paragraph(canvas, "تکه‌های باقی‌مانده: ${sheet.offcuts.joinToString { "${fmt(it.width, unit, decimals, denominator)} × ${fmt(it.height, unit, decimals, denominator)}" }}", MARGIN, cy, maxW, 10f)
                    }
                    footer(canvas, pageNumber - 1)
                    document.finishPage(page)
                }
            }
            shareDocument(context, document, "MDFCut-${safeName(projectName)}-report.pdf", "گزارش برش")
        } finally {
            document.close()
        }
    }

    fun shareSheetImage(
        context: Context,
        projectName: String,
        sheet: SheetResult,
        unit: String,
        decimals: Int,
        denominator: Int
    ) {
        val bitmap = renderSheetImage(sheet, projectName, unit, decimals, denominator)
        try {
            val folder = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(folder, "MDFCut-${safeName(projectName)}-sheet-${sheet.index}.png")
            FileOutputStream(file).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "ساخت تصویر نقشه ناموفق بود."
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "MDFCut sheet ${sheet.index}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "ارسال تصویر نقشه برش"))
        } finally {
            bitmap.recycle()
        }
    }

    /** Render the same single-sheet image shared from the result screen; kept internal for emulator regression tests. */
    internal fun renderSheetImage(
        sheet: SheetResult,
        projectName: String,
        unit: String,
        decimals: Int,
        denominator: Int
    ): Bitmap {
        val metricRows = listOf(
            "ابعاد ورق" to sheetDimensionText(sheet, unit, decimals, denominator),
            "مساحت قطعات" to "${formatArea(sheet.usedArea)} mm²  ·  ${areaPercent(sheet.usedArea, sheet.sheetArea)}٪",
            "پرت قابل استفاده" to "${formatArea(sheet.offcutArea)} mm²  ·  ${areaPercent(sheet.offcutArea, sheet.sheetArea)}٪",
            "پرت تیغه و ضایعات" to "${formatArea(sheet.wasteArea)} mm²  ·  ${areaPercent(sheet.wasteArea, sheet.sheetArea)}٪",
            "تعداد قطعات" to sheet.placements.size.toString(),
            "تعداد برش" to sheet.cutSteps.size.toString(),
            "طول کل برش" to MeasurementUnits.fromMillimetres(
                totalCutLengthMm(sheet).roundToInt(), unit, decimals, denominator
            )
        )
        val shownCuts = sheet.cutSteps.take(24)
        val hasMoreCuts = sheet.cutSteps.size > shownCuts.size
        val imageHeightPoints =
            535f + 28f + metricRows.size * 22f + 12f + 28f + 24f +
                shownCuts.size * 22f + (if (hasMoreCuts) 28f else 0f) + 32f
        val bitmap = Bitmap.createBitmap(
            PAGE_W * 2,
            imageHeightPoints.toInt().coerceAtLeast(PAGE_H) * 2,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        canvas.scale(2f, 2f)
        canvas.drawColor(Color.WHITE)
        drawHeader(canvas, "نقشه برش ورق ${sheet.index}", projectName)

        // The large, to-scale sheet drawing comes first, just like the mobile result view.
        drawSheetPreview(
            canvas, sheet, MARGIN, 96f, PAGE_W - MARGIN * 2, 420f,
            unit, decimals, denominator
        )

        val contentRight = (PAGE_W - MARGIN)
        val contentWidth = PAGE_W - MARGIN * 2
        var y = 535f
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 237, 240) }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(222, 227, 230)
            strokeWidth = 0.6f
        }

        fun sectionTitle(title: String) {
            canvas.drawRect(MARGIN, y, contentRight, y + 24f, sectionPaint)
            paragraph(canvas, title, MARGIN + 9f, y + 5f, contentWidth - 18f, 12f, true, Color.rgb(47, 62, 70))
            y += 28f
        }

        sectionTitle("اطلاعات ورق")
        metricRows.forEachIndexed { index, row ->
            rowPaint.color = if (index % 2 == 0) Color.rgb(250, 251, 252) else Color.WHITE
            canvas.drawRect(MARGIN, y, contentRight, y + 22f, rowPaint)
            paragraph(
                canvas, "${row.first}: ${row.second}",
                MARGIN + 9f, y + 5f, contentWidth - 18f, 10.5f, false, Color.rgb(63, 73, 79)
            )
            canvas.drawLine(MARGIN, y + 22f, contentRight, y + 22f, rulePaint)
            y += 22f
        }

        y += 12f
        sectionTitle("ترتیب برش")
        val columnWidths = listOf(38f, 190f, 165f, contentWidth - 393f)
        val headings = listOf("#", "قطعه", "برش", "طول")
        fun drawTableRow(values: List<String>, header: Boolean, rowIndex: Int) {
            val rowHeight = 22f
            rowPaint.color = when {
                header -> Color.rgb(219, 229, 235)
                rowIndex % 2 == 0 -> Color.rgb(250, 251, 252)
                else -> Color.WHITE
            }
            canvas.drawRect(MARGIN, y, contentRight, y + rowHeight, rowPaint)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (header) Color.rgb(48, 65, 73) else Color.rgb(67, 76, 82)
                textSize = if (header) 9.5f else 9f
                textAlign = Paint.Align.CENTER
                typeface = if (header) Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    else Typeface.create("sans-serif", Typeface.NORMAL)
            }
            var x = MARGIN
            values.forEachIndexed { column, raw ->
                val cellWidth = columnWidths[column]
                canvas.save()
                canvas.clipRect(x + 2f, y, x + cellWidth - 2f, y + rowHeight)
                var value = raw
                while (textPaint.measureText(value) > cellWidth - 8f && value.length > 4) {
                    value = value.dropLast(2) + "…"
                }
                canvas.drawText(value, x + cellWidth / 2f, y + 14.5f, textPaint)
                canvas.restore()
                if (column < values.lastIndex) {
                    canvas.drawLine(x + cellWidth, y + 3f, x + cellWidth, y + rowHeight - 3f, rulePaint)
                }
                x += cellWidth
            }
            canvas.drawLine(MARGIN, y + rowHeight, contentRight, y + rowHeight, rulePaint)
            y += rowHeight
        }

        drawTableRow(headings, header = true, rowIndex = -1)
        shownCuts.forEachIndexed { index, cut ->
            val isVertical = cut.axis == CutAxis.VERTICAL
            val coordinateMm = if (isVertical) cut.x1Mm else cut.y1Mm
            val cutText = (if (isVertical) "X = " else "Y = ") +
                MeasurementUnits.fromMillimetres(coordinateMm.roundToInt(), unit, decimals, denominator)
            val spanMm = if (isVertical) kotlin.math.abs(cut.y2Mm - cut.y1Mm)
                else kotlin.math.abs(cut.x2Mm - cut.x1Mm)
            val spanText = MeasurementUnits.fromMillimetres(spanMm.roundToInt(), unit, decimals, denominator)
            drawTableRow(listOf((index + 1).toString(), cut.partName, cutText, spanText), header = false, rowIndex = index)
        }
        if (hasMoreCuts) {
            y += 5f
            paragraph(
                canvas,
                "نمایش ۲۴ برش نخست از ${sheet.cutSteps.size} برش؛ فهرست کامل در گزارش PDF موجود است.",
                MARGIN + 4f, y, contentWidth - 8f, 9.5f, false, Color.GRAY
            )
        }
        y += 24f
        paragraph(
            canvas,
            "MDFCut  ·  ${sheet.material}  ·  ${sheet.thicknessMm} mm",
            MARGIN, y, contentWidth, 9f, false, Color.GRAY
        )
        return bitmap
    }

    private fun formatArea(value: Long): String =
        String.format(Locale.US, "%,d", value)

    private fun areaPercent(area: Long, total: Long): String =
        if (total <= 0L) "0" else String.format(Locale.US, "%.1f", area * 100.0 / total)

    fun printSheet(
        context: Context,
        projectName: String,
        sheet: SheetResult,
        unit: String,
        decimals: Int,
        denominator: Int
    ) {
        val cutPages = if (sheet.cutSteps.size <= 17) listOf(sheet.cutSteps)
            else listOf(sheet.cutSteps.take(17)) + sheet.cutSteps.drop(17).chunked(42)
        val pageCount = cutPages.size.coerceAtLeast(1)
        val document = PdfDocument()
        val safe = safeName(projectName)
        val file = File(context.cacheDir, "exports/MDFCut-$safe-sheet-${sheet.index}-print.pdf")
        try {
            file.parentFile?.mkdirs()
            cutPages.forEachIndexed { pageIndex, cuts ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIndex + 1).create())
                val canvas = page.canvas
                drawHeader(canvas, "نقشه برش ورق ${sheet.index}", projectName)
                val maxW = PAGE_W - MARGIN * 2
                var y = 100f
                if (pageIndex == 0) {
                    drawSheetPreview(canvas, sheet, MARGIN, y, maxW, 390f, unit, decimals, denominator)
                    y += 410f
                    paragraph(canvas,
                        "طول ورق: ${fmt(maxOf(sheet.sheetWidth, sheet.sheetHeight), unit, decimals, denominator)}    عرض ورق: ${fmt(minOf(sheet.sheetWidth, sheet.sheetHeight), unit, decimals, denominator)}    ·    تعداد قطعات: ${sheet.placements.size}",
                        MARGIN, y, maxW, 12f, true)
                    y += 28f
                } else {
                    paragraph(canvas,
                        "طول ورق: ${fmt(maxOf(sheet.sheetWidth, sheet.sheetHeight), unit, decimals, denominator)}    عرض ورق: ${fmt(minOf(sheet.sheetWidth, sheet.sheetHeight), unit, decimals, denominator)}",
                        MARGIN, y, maxW, 12f, true)
                    y += 32f
                }
                paragraph(canvas, "ترتیب برش ${if (pageCount > 1) "(صفحه ${pageIndex + 1} از $pageCount)" else ""}", MARGIN, y, maxW, 13f, true)
                y += 22f
                cuts.forEach { cut ->
                    val axis = if (cut.axis == CutAxis.VERTICAL) "عمودی" else "افقی"
                    val from = if (cut.axis == CutAxis.VERTICAL) cut.y1Mm else cut.x1Mm
                    val to = if (cut.axis == CutAxis.VERTICAL) cut.y2Mm else cut.x2Mm
                    val line = "${cut.number}. $axis  ·  ${fmt(from, unit, decimals, denominator)} تا ${fmt(to, unit, decimals, denominator)}  ·  ${cut.partName}"
                    y += paragraph(canvas, line, MARGIN, y, maxW, 10f) + 2f
                }
                footer(canvas, pageIndex + 1)
                document.finishPage(page)
            }
            FileOutputStream(file).use { document.writeTo(it) }
        } finally {
            document.close()
        }
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        printManager.print(
            "MDFCut-$safe-sheet-${sheet.index}",
            PdfFilePrintAdapter(file, pageCount),
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
        )
    }

    fun shareLabels(
        context: Context,
        projectName: String,
        parts: List<Part>,
        unit: String,
        decimals: Int,
        denominator: Int
    ) {
        val expanded = parts.flatMap { part -> (0 until part.quantity.coerceAtLeast(0)).map { part } }
        require(expanded.isNotEmpty()) { "برای چاپ لیبل، ابتدا قطعه وارد کنید." }
        val document = PdfDocument()
        try {
            expanded.chunked(8).forEachIndexed { pageIndex, batch ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIndex + 1).create())
                drawHeader(page.canvas, "لیبل قطعات", projectName)
                val cellW = (PAGE_W - MARGIN * 2 - 14f) / 2f
                val cellH = 165f
                batch.forEachIndexed { index, part ->
                    val col = index % 2
                    val row = index / 2
                    val x = MARGIN + col * (cellW + 14f)
                    val y = 112f + row * (cellH + 10f)
                    drawLabel(page.canvas, part, x, y, cellW, cellH, unit, decimals, denominator, index + pageIndex * 8 + 1)
                }
                footer(page.canvas, pageIndex + 1)
                document.finishPage(page)
            }
            shareDocument(context, document, "MDFCut-${safeName(projectName)}-labels.pdf", "لیبل قطعات")
        } finally {
            document.close()
        }
    }

    private fun drawHeader(canvas: Canvas, title: String, subtitle: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(38, 50, 56) }
        canvas.drawRect(0f, 0f, PAGE_W.toFloat(), 82f, paint)
        paragraph(canvas, title, MARGIN, 16f, PAGE_W - MARGIN * 2, 20f, true, Color.WHITE)
        paragraph(canvas, subtitle, MARGIN, 48f, PAGE_W - MARGIN * 2, 11f, false, Color.LTGRAY)
    }

    internal fun drawSheetPreview(
        canvas: Canvas,
        sheet: SheetResult,
        x: Float,
        y: Float,
        maxW: Float,
        maxH: Float,
        unit: String,
        decimals: Int,
        denominator: Int
    ) {
        val dimensionRightSpace = 24f
        val dimensionBottomSpace = 22f
        val contentWidth = (maxW - dimensionRightSpace).coerceAtLeast(1f)
        val contentHeight = (maxH - dimensionBottomSpace).coerceAtLeast(1f)
        val scale = min(contentWidth / sheet.sheetWidth.toFloat(), contentHeight / sheet.sheetHeight.toFloat())
        val w = sheet.sheetWidth * scale
        val h = sheet.sheetHeight * scale
        val ox = x + (contentWidth - w) / 2f
        val oy = y + (contentHeight - h) / 2f
        canvas.drawRect(
            ox, oy, ox + w, oy + h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        )

        sheet.offcuts.forEach { offcut ->
            val rect = RectF(
                ox + offcut.x * scale,
                oy + offcut.y * scale,
                ox + (offcut.x + offcut.width) * scale,
                oy + (offcut.y + offcut.height) * scale
            )
            canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawRect(
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(211, 218, 222)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                }
            )
            if (rect.width() > 18f && rect.height() > 18f) {
                val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(34, 118, 132, 140)
                    strokeWidth = 0.8f
                }
                canvas.save()
                canvas.clipRect(rect)
                var hatchX = rect.left - rect.height()
                while (hatchX < rect.right) {
                    canvas.drawLine(hatchX, rect.bottom, hatchX + rect.height(), rect.top, hatch)
                    hatchX += 12f
                }
                canvas.restore()
            }
            if (rect.width() >= 30f && rect.height() >= 20f) {
                val dimensionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(148, 136, 111)
                    textAlign = Paint.Align.CENTER
                    textSize = (min(rect.width(), rect.height()) * 0.11f).coerceIn(7f, 10f)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                }
                val label = MeasurementUnits.panelDimensionsLabel(
                    offcut.width, offcut.height, unit, decimals, denominator
                )
                if (dimensionPaint.measureText(label) <= rect.width() - 6f) {
                    canvas.drawText(label, rect.centerX(), rect.centerY() + dimensionPaint.textSize * 0.35f, dimensionPaint)
                }
            }
        }

        sheet.placements.forEach { placement ->
            val rect = RectF(
                ox + placement.x * scale,
                oy + placement.y * scale,
                ox + (placement.x + placement.width) * scale,
                oy + (placement.y + placement.height) * scale
            )
            val partColorIndex = Math.floorMod(placement.part.id, colors.size.toLong()).toInt()
            canvas.drawRect(
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors[partColorIndex] }
            )
            canvas.drawRect(
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(77, 89, 96)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.9f
                }
            )

            val bands = rotateEdgeBandingForSheetDisplay(placement.part, if (placement.rotated) 1 else 0)
            val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(224, 138, 54)
                strokeWidth = (min(rect.width(), rect.height()) * 0.012f).coerceIn(0.8f, 1.2f)
                strokeCap = Paint.Cap.SQUARE
                pathEffect = DashPathEffect(floatArrayOf(2.2f, 2.8f), 0f)
            }
            val inset = bandPaint.strokeWidth * 0.6f
            if (bands.top.isNotBlank()) canvas.drawLine(rect.left + inset, rect.top + inset, rect.right - inset, rect.top + inset, bandPaint)
            if (bands.bottom.isNotBlank()) canvas.drawLine(rect.left + inset, rect.bottom - inset, rect.right - inset, rect.bottom - inset, bandPaint)
            if (bands.left.isNotBlank()) canvas.drawLine(rect.left + inset, rect.top + inset, rect.left + inset, rect.bottom - inset, bandPaint)
            if (bands.right.isNotBlank()) canvas.drawLine(rect.right - inset, rect.top + inset, rect.right - inset, rect.bottom - inset, bandPaint)

            if (rect.width() > 10f && rect.height() > 4f) {
                val label = panelLabelForOutput(placement.part.label)
                if (label.isNotBlank()) {
                    paragraph(canvas, label, rect.left + 1f, rect.centerY() - 2f, rect.width() - 2f, 5.5f, true, Color.DKGRAY)
                }
                val widthLabel = MeasurementUnits.fromMillimetresForSheetLabel(
                    placement.width, unit, decimals, denominator
                )
                val heightLabel = MeasurementUnits.fromMillimetresForSheetLabel(
                    placement.height, unit, decimals, denominator
                )
                val dimensionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(52, 61, 67)
                    textAlign = Paint.Align.CENTER
                    textSize = (min(rect.width(), rect.height()) * 0.11f).coerceIn(3.5f, 7f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
                if (rect.width() > dimensionPaint.measureText(widthLabel) + 8f &&
                    rect.height() > dimensionPaint.textSize * 2f
                ) {
                    canvas.drawText(widthLabel, rect.centerX(), rect.top + dimensionPaint.textSize + 2f, dimensionPaint)
                }
                if (rect.height() > dimensionPaint.measureText(heightLabel) + 8f &&
                    rect.width() > dimensionPaint.textSize * 2f
                ) {
                    val sideX = rect.left + dimensionPaint.textSize + 2f
                    canvas.save()
                    canvas.rotate(-90f, sideX, rect.centerY())
                    canvas.drawText(heightLabel, sideX, rect.centerY(), dimensionPaint)
                    canvas.restore()
                } else if (rect.width() > 16f && rect.height() > 3f) {
                    val fallback = MeasurementUnits.panelDimensionsLabel(
                        placement.width, placement.height, unit, decimals, denominator
                    )
                    if (dimensionPaint.measureText(fallback) <= rect.width() - 4f) {
                        canvas.drawText(fallback, rect.centerX(), rect.centerY() + dimensionPaint.textSize * 2f, dimensionPaint)
                    }
                }
            }
        }

        // Vertical and horizontal cuts use separate colours, and their paths are always
        // part of the picture; this mirrors the two-axis cutting guide in CutList.
        sheet.cutSteps.forEachIndexed { index, cut ->
            val vertical = cut.axis == CutAxis.VERTICAL
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (vertical) Color.rgb(190, 65, 65) else Color.rgb(55, 96, 145)
                strokeWidth = 1.1f
                style = Paint.Style.STROKE
            }
            val x1 = ox + cut.x1Mm.toFloat() * scale
            val y1 = oy + cut.y1Mm.toFloat() * scale
            val x2 = ox + cut.x2Mm.toFloat() * scale
            val y2 = oy + cut.y2Mm.toFloat() * scale
            canvas.drawLine(x1, y1, x2, y2, linePaint)

            if (abs(x2 - x1) + abs(y2 - y1) >= 48f) {
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (vertical) Color.rgb(165, 49, 49) else Color.rgb(44, 80, 126)
                    textAlign = Paint.Align.CENTER
                    textSize = 7f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
                canvas.drawText(
                    (index + 1).toString(),
                    (x1 + x2) / 2f,
                    (y1 + y2) / 2f - 3f,
                    labelPaint
                )
            }
        }

        canvas.drawRect(
            ox, oy, ox + w, oy + h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(55, 71, 79)
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
        )

        val dimensionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(192, 91, 91)
            strokeWidth = 1f
            textSize = 8f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val right = ox + w
        val bottom = oy + h
        val bottomDimensionY = bottom + 12f
        val rightDimensionX = right + 12f
        val horizontalValue = MeasurementUnits.fromMillimetres(sheet.sheetWidth, unit, decimals, denominator)
        val verticalValue = MeasurementUnits.fromMillimetres(sheet.sheetHeight, unit, decimals, denominator)

        canvas.drawLine(ox, bottomDimensionY, right, bottomDimensionY, dimensionPaint)
        canvas.drawLine(ox, bottomDimensionY - 3f, ox, bottomDimensionY + 3f, dimensionPaint)
        canvas.drawLine(right, bottomDimensionY - 3f, right, bottomDimensionY + 3f, dimensionPaint)
        canvas.drawLine(ox, bottom + 2f, ox, bottomDimensionY, dimensionPaint)
        canvas.drawLine(right, bottom + 2f, right, bottomDimensionY, dimensionPaint)
        canvas.drawText(horizontalValue, (ox + right) / 2f, bottomDimensionY + 10f, dimensionPaint)

        canvas.drawLine(rightDimensionX, oy, rightDimensionX, bottom, dimensionPaint)
        canvas.drawLine(rightDimensionX - 3f, oy, rightDimensionX + 3f, oy, dimensionPaint)
        canvas.drawLine(rightDimensionX - 3f, bottom, rightDimensionX + 3f, bottom, dimensionPaint)
        canvas.drawLine(right + 2f, oy, rightDimensionX, oy, dimensionPaint)
        canvas.drawLine(right + 2f, bottom, rightDimensionX, bottom, dimensionPaint)
        val verticalTextX = rightDimensionX + 8f
        canvas.save()
        canvas.rotate(-90f, verticalTextX, (oy + bottom) / 2f)
        canvas.drawText(verticalValue, verticalTextX, (oy + bottom) / 2f, dimensionPaint)
        canvas.restore()
    }

    private fun drawLabel(canvas: Canvas, part: Part, x: Float, y: Float, width: Float, height: Float, unit: String, decimals: Int, denominator: Int, serial: Int) {
        val rect = RectF(x, y, x + width, y + height)
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; style = Paint.Style.STROKE; strokeWidth = 1.2f })
        var cy = y + 12f
        cy += paragraph(canvas, panelLabelForOutput(part.label).ifBlank { part.name.ifBlank { "قطعه $serial" } }, x + 10f, cy, width - 20f, 17f, true) + 6f
        cy += paragraph(canvas, "طول ${fmt(part.width, unit, decimals, denominator)} × عرض ${fmt(part.height, unit, decimals, denominator)}", x + 10f, cy, width - 20f, 15f, true) + 5f
        cy += paragraph(canvas, "تعداد: 1    جنس: ${part.material}    ضخامت: ${part.thicknessMm} mm", x + 10f, cy, width - 20f, 11f) + 4f
        cy += paragraph(canvas, "جهت رگه: ${part.grainDirection}", x + 10f, cy, width - 20f, 10f) + 4f
        val edges = listOf("بالا" to part.edgeTop, "چپ" to part.edgeLeft, "پایین" to part.edgeBottom, "راست" to part.edgeRight)
            .filter { it.second.isNotBlank() }.joinToString("، ") { "${it.first}: ${it.second}" }
        if (edges.isNotBlank()) paragraph(canvas, "نوار: $edges", x + 10f, cy, width - 20f, 9f)
        val serialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 8f }
        canvas.drawText("#$serial", x + width - 30f, y + height - 8f, serialPaint)
    }

    private fun partLine(part: Part, unit: String, decimals: Int, denominator: Int): String =
        "${panelLabelForOutput(part.label).ifBlank { part.name }} · طول ${fmt(part.width, unit, decimals, denominator)} × عرض ${fmt(part.height, unit, decimals, denominator)} · ضخامت ${part.thicknessMm} mm · تعداد ${part.quantity} · ${part.material}"

    private fun sheetDimensionText(sheet: SheetResult, unit: String, decimals: Int, denominator: Int): String {
        val length = maxOf(sheet.sheetWidth, sheet.sheetHeight)
        val width = minOf(sheet.sheetWidth, sheet.sheetHeight)
        return "طول: ${fmt(length, unit, decimals, denominator)}    عرض: ${fmt(width, unit, decimals, denominator)}"
    }

    private fun fmt(mm: Int, unit: String, decimals: Int, denominator: Int) =
        MeasurementUnits.fromMillimetres(mm, unit, decimals, denominator)

    private fun fmt(mm: Double, unit: String, decimals: Int, denominator: Int) =
        MeasurementUnits.fromMillimetres(mm, unit, decimals, denominator)

    private fun paragraph(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        textSize: Float,
        bold: Boolean = false,
        color: Int = Color.DKGRAY
    ): Float {
        if (text.isBlank()) return 0f
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.color = color
            typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(20))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun footer(canvas: Canvas, page: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 9f }
        canvas.drawText("MDFCut  ·  $page", MARGIN, PAGE_H - 18f, paint)
    }

    private fun shareDocument(context: Context, document: PdfDocument, fileName: String, chooserTitle: String) {
        val folder = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(folder, fileName)
        FileOutputStream(file).use { document.writeTo(it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

private class PdfFilePrintAdapter(
    private val file: File,
    private val pageCount: Int
) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal.isCanceled) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(file.name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pageCount)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
        callback: WriteResultCallback
    ) {
        try {
            FileInputStream(file).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (cancellationSignal.isCanceled) {
                            callback.onWriteCancelled()
                            return
                        }
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                }
            }
            callback.onWriteFinished(arrayOf(PageRange(0, pageCount - 1)))
        } catch (error: Exception) {
            callback.onWriteFailed(error.message ?: "امکان آماده‌سازی فایل چاپ وجود ندارد.")
        }
    }

    override fun onFinish() {
        file.delete()
        super.onFinish()
    }
}


    private fun safeName(value: String): String = value.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").take(40).ifBlank { "project" }
}
