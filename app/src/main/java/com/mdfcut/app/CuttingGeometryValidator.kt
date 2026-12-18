package com.mdfcut.app

import kotlin.math.abs

private data class GeometryRectangle(
    val left: Long,
    val top: Long,
    val right: Long,
    val bottom: Long
)

private data class RectangleSweepEvent(
    val x: Long,
    val isStart: Boolean,
    val yStartIndex: Int,
    val yEndIndex: Int
)

/**
 * A segment tree over compressed Y intervals. It tracks how many rectangles are
 * active at each interval while the sweep line moves from left to right.
 */
private class RangeMaximumTree(size: Int) {
    private val maximum = IntArray(size * 4)
    private val lazy = IntArray(size * 4)

    fun add(from: Int, to: Int, delta: Int) {
        if (from <= to) update(1, 0, maximumIntervals - 1, from, to, delta)
    }

    fun queryMaximum(from: Int, to: Int): Int =
        if (from <= to) query(1, 0, maximumIntervals - 1, from, to) else 0

    private val maximumIntervals = size

    private fun apply(node: Int, delta: Int) {
        maximum[node] += delta
        lazy[node] += delta
    }

    private fun push(node: Int) {
        val pending = lazy[node]
        if (pending != 0) {
            apply(node * 2, pending)
            apply(node * 2 + 1, pending)
            lazy[node] = 0
        }
    }

    private fun update(node: Int, left: Int, right: Int, from: Int, to: Int, delta: Int) {
        if (from <= left && right <= to) {
            apply(node, delta)
            return
        }
        push(node)
        val middle = (left + right) ushr 1
        if (from <= middle) update(node * 2, left, middle, from, to, delta)
        if (to > middle) update(node * 2 + 1, middle + 1, right, from, to, delta)
        maximum[node] = maxOf(maximum[node * 2], maximum[node * 2 + 1])
    }

    private fun query(node: Int, left: Int, right: Int, from: Int, to: Int): Int {
        if (from <= left && right <= to) return maximum[node]
        push(node)
        val middle = (left + right) ushr 1
        var result = 0
        if (from <= middle) result = maxOf(result, query(node * 2, left, middle, from, to))
        if (to > middle) result = maxOf(result, query(node * 2 + 1, middle + 1, right, from, to))
        return result
    }
}

/**
 * Returns diagnostic messages for invalid sheet geometry.
 *
 * Panels and reusable offcuts are treated as one set of disjoint rectangles.
 * Overlap detection uses a sweep line and compressed-Y range tree in O(n log n),
 * rather than comparing every pair of rectangles.
 */
internal fun cuttingSheetGeometryIssues(
    sheet: SheetResult,
    edgeTrim: SheetEdgeTrim = SheetEdgeTrim()
): List<String> {
    val issues = mutableListOf<String>()
    if (sheet.sheetWidth <= 0 || sheet.sheetHeight <= 0) {
        return listOf("ابعاد ورق در نتیجه معتبر نیست.")
    }

    val usableLeft = edgeTrim.left.toLong()
    val usableTop = edgeTrim.top.toLong()
    val usableRight = sheet.sheetWidth.toLong() - edgeTrim.right
    val usableBottom = sheet.sheetHeight.toLong() - edgeTrim.bottom
    if (usableLeft < 0L || usableTop < 0L ||
        usableRight > sheet.sheetWidth.toLong() || usableBottom > sheet.sheetHeight.toLong() ||
        usableLeft >= usableRight || usableTop >= usableBottom
    ) {
        return listOf("محدوده قابل برش پس از لبه‌گیری معتبر نیست.")
    }

    val rectangles = mutableListOf<GeometryRectangle>()
    sheet.placements.forEachIndexed { index, placement ->
        if (placement.width <= 0 || placement.height <= 0) {
            issues += "ابعاد قطعه شماره ${index + 1} مثبت نیست."
            return@forEachIndexed
        }
        val left = placement.x.toLong()
        val top = placement.y.toLong()
        val right = left + placement.width
        val bottom = top + placement.height
        if (left < usableLeft || top < usableTop || right > usableRight || bottom > usableBottom) {
            issues += "قطعه شماره ${index + 1} از محدوده قابل برش ورق خارج شده است."
        }
        val expectedWidth = if (placement.rotated) placement.part.height else placement.part.width
        val expectedHeight = if (placement.rotated) placement.part.width else placement.part.height
        if (placement.width != expectedWidth || placement.height != expectedHeight) {
            issues += "ابعاد یا وضعیت چرخش قطعه شماره ${index + 1} با مشخصات آن سازگار نیست."
        }
        rectangles += GeometryRectangle(left, top, right, bottom)
    }

    sheet.offcuts.forEachIndexed { index, offcut ->
        if (offcut.width <= 0 || offcut.height <= 0) {
            issues += "ابعاد پرت شماره ${index + 1} مثبت نیست."
            return@forEachIndexed
        }
        val left = offcut.x.toLong()
        val top = offcut.y.toLong()
        val right = left + offcut.width
        val bottom = top + offcut.height
        if (left < usableLeft || top < usableTop || right > usableRight || bottom > usableBottom) {
            issues += "پرت شماره ${index + 1} از محدوده قابل برش ورق خارج شده است."
        }
        rectangles += GeometryRectangle(left, top, right, bottom)
    }

    if (hasRectangleOverlap(rectangles)) {
        issues += "بین قطعات یا پرت‌های قابل استفاده هم‌پوشانی وجود دارد."
    }

    val measuredUsedArea = sheet.placements.sumOf { it.width.toLong() * it.height }
    if (measuredUsedArea != sheet.usedArea) {
        issues += "مساحت مصرفی با مجموع مساحت قطعات مطابقت ندارد."
    }

    val rawArea = sheet.sheetWidth.toLong() * sheet.sheetHeight
    val usableArea = (usableRight - usableLeft) * (usableBottom - usableTop)
    val expectedTrimmedArea = rawArea - usableArea
    if (sheet.trimmedAreaMm2 != expectedTrimmedArea) {
        issues += "مساحت لبه‌گیری با ابعاد ورق مطابقت ندارد."
    }

    sheet.cutSteps.forEachIndexed { index, cut ->
        if (cut.number != index + 1) {
            issues += "شماره‌گذاری خطوط برش پیوسته نیست."
        }
        val values = listOf(cut.x1Mm, cut.y1Mm, cut.x2Mm, cut.y2Mm)
        if (values.any { !it.isFinite() }) {
            issues += "مختصات یکی از خطوط برش معتبر نیست."
            return@forEachIndexed
        }
        val withinSheet = values[0] >= usableLeft && values[0] <= usableRight &&
            values[2] >= usableLeft && values[2] <= usableRight &&
            values[1] >= usableTop && values[1] <= usableBottom &&
            values[3] >= usableTop && values[3] <= usableBottom
        if (!withinSheet) {
            issues += "یکی از خطوط برش از محدوده قابل برش خارج شده است."
        }
        val validAxis = when (cut.axis) {
            CutAxis.VERTICAL -> abs(cut.x1Mm - cut.x2Mm) < 0.000001 && cut.y2Mm > cut.y1Mm
            CutAxis.HORIZONTAL -> abs(cut.y1Mm - cut.y2Mm) < 0.000001 && cut.x2Mm > cut.x1Mm
        }
        if (!validAxis) {
            issues += "جهت یا طول یکی از خطوط برش با محور آن سازگار نیست."
        }
    }

    return issues.distinct()
}

internal fun validateCuttingResultGeometry(
    result: CuttingResult,
    edgeTrim: SheetEdgeTrim = SheetEdgeTrim()
) {
    val issues = result.sheets.flatMapIndexed { index, sheet ->
        cuttingSheetGeometryIssues(sheet, edgeTrim).map { "ورق ${index + 1}: $it" }
    }
    check(issues.isEmpty()) {
        "اعتبارسنجی هندسه نقشه برش ناموفق بود: ${issues.joinToString(" ")}"
    }
}

private fun hasRectangleOverlap(rectangles: List<GeometryRectangle>): Boolean {
    if (rectangles.size < 2) return false
    val yCoordinates = rectangles.flatMap { listOf(it.top, it.bottom) }.distinct().sorted()
    if (yCoordinates.size < 2) return false
    val events = rectangles.flatMap { rectangle ->
        val start = yCoordinates.binarySearch(rectangle.top)
        val end = yCoordinates.binarySearch(rectangle.bottom) - 1
        listOf(
            RectangleSweepEvent(rectangle.left, true, start, end),
            RectangleSweepEvent(rectangle.right, false, start, end)
        )
    }.sortedWith(compareBy<RectangleSweepEvent> { it.x }.thenBy { it.isStart })

    val tree = RangeMaximumTree(yCoordinates.size - 1)
    for (event in events) {
        if (event.isStart) {
            if (tree.queryMaximum(event.yStartIndex, event.yEndIndex) > 0) return true
            tree.add(event.yStartIndex, event.yEndIndex, 1)
        } else {
            tree.add(event.yStartIndex, event.yEndIndex, -1)
        }
    }
    return false
}
