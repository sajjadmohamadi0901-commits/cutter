package com.mdfcut.app

internal data class PartTableDimensions(val widthMm: Int, val heightMm: Int)

/** Edge-banding values after rotating a rectangular panel for the displayed orientation. */
internal data class EdgeBandingSides(
    val top: String,
    val left: String,
    val bottom: String,
    val right: String
) {
    val hasAny: Boolean
        get() = top.isNotBlank() || left.isNotBlank() || bottom.isNotBlank() || right.isNotBlank()
}

/**
 * Rotates the four original panel edges into the sheet-diagram coordinate system.
 * One quarter-turn follows the same counter-clockwise transform used by SheetPreview.
 */
internal fun rotateEdgeBandingForSheetDisplay(part: Part, quarterTurns: Int): EdgeBandingSides {
    var edges = EdgeBandingSides(part.edgeTop, part.edgeLeft, part.edgeBottom, part.edgeRight)
    repeat(((quarterTurns % 4) + 4) % 4) {
        edges = EdgeBandingSides(
            top = edges.right,
            left = edges.top,
            bottom = edges.left,
            right = edges.bottom
        )
    }
    return edges
}

/** Maps displayed Length × Width to cutting-engine horizontal × vertical axes. */
internal fun partTableDimensions(lengthMm: Int, widthMm: Int): PartTableDimensions =
    PartTableDimensions(widthMm = lengthMm, heightMm = widthMm)

/**
 * Returns a common banding value when all four edges share one selection.
 * A null result means the panel has different edge-specific values.
 */
internal fun commonEdgeBandingValue(part: Part): String? {
    val values = listOf(part.edgeTop, part.edgeLeft, part.edgeBottom, part.edgeRight)
    return values.firstOrNull()?.takeIf { candidate -> values.all { it == candidate } }
}

/**
 * Applies the compact table's single banding value to all four edges.
 * A blank value is stored as an explicit no-banding choice, not an unset default.
 */
internal fun applyUniformEdgeBanding(part: Part, bandingType: String): Part = part.copy(
    edgeTop = bandingType,
    edgeLeft = bandingType,
    edgeBottom = bandingType,
    edgeRight = bandingType,
    edgeBandingConfigured = true
)


/** Returns the table label for equal or edge-specific banding choices. */
internal fun partRowBandingSummary(top: String, left: String, bottom: String, right: String): String {
    val values = listOf(top, left, bottom, right)
    val common = values.firstOrNull()?.takeIf { candidate -> values.all { it == candidate } }
    return when {
        common == null -> "MIXED"
        common.isBlank() -> ""
        else -> common
    }
}

/** Applies per-edge table selections without losing the explicit no-banding choice. */
internal fun applyRowBanding(part: Part, row: TableRowDraft): Part = part.copy(
    edgeTop = row.edgeTop,
    edgeLeft = row.edgeLeft,
    edgeBottom = row.edgeBottom,
    edgeRight = row.edgeRight,
    edgeBandingConfigured = row.edgeBandingConfigured ||
        listOf(row.edgeTop, row.edgeLeft, row.edgeBottom, row.edgeRight).any { it.isNotBlank() }
)

internal fun nextPartGrainDirection(current: String): String = when (current) {
    "NONE" -> "HORIZONTAL"
    "HORIZONTAL" -> "VERTICAL"
    else -> "NONE"
}

internal const val DEFAULT_EDGE_BANDING_TYPE = "PVC 1 mm"

/** Toggle one edge without exposing band-thickness choices in the UI. */
internal fun bandingSelectionValue(currentValue: String, selected: Boolean): String =
    if (selected) currentValue.ifBlank { DEFAULT_EDGE_BANDING_TYPE } else ""

internal fun panelLabelForOutput(label: String): String {
    val trimmed = label.trim()
    return if (Regex("P\\s*\\d+", RegexOption.IGNORE_CASE).matches(trimmed)) "" else label
}

/** Cycles inventory grain state through unknown, horizontal and vertical. */
internal fun nextStockGrainDirection(current: String): String = when (current) {
    "UNKNOWN", "NONE" -> "HORIZONTAL"
    "HORIZONTAL" -> "VERTICAL"
    else -> "UNKNOWN"
}

/** A part-table row is complete when both dimensions and a positive quantity are entered. */
internal fun TableRowDraft.hasRequiredPartInput(): Boolean =
    length.isNotBlank() && width.isNotBlank() && (quantity.toIntOrNull() ?: 0) > 0

/**
 * Updates a part row and grows the table when its final row is completed.
 * The table always keeps at least five editable rows and never appends repeatedly
 * while the user is still editing a partially completed row.
 */
internal fun updatePartTableRow(
    rows: List<TableRowDraft>,
    index: Int,
    updatedRow: TableRowDraft,
    minimumRows: Int = 5
): List<TableRowDraft> {
    require(index in rows.indices) { "Part row index is out of bounds." }
    val updated = rows.toMutableList().also { it[index] = updatedRow }
    while (updated.lastOrNull()?.hasRequiredPartInput() == true) {
        val nextId = (updated.minOfOrNull { it.id } ?: 0L) - 1L
        updated += TableRowDraft(nextId, grainDirection = "NONE")
    }
    while (updated.size < minimumRows.coerceAtLeast(1)) {
        val nextId = (updated.minOfOrNull { it.id } ?: 0L) - 1L
        updated += TableRowDraft(nextId, grainDirection = "NONE")
    }
    return updated
}


/** The stock inventory keeps two editable rows ready for entry. */
internal const val MINIMUM_STOCK_ENTRY_ROWS = 2

/** Creates the compact initial stock-entry grid. */
internal fun initialStockEntryRows(idSeed: Long = -100L): List<TableRowDraft> =
    (0 until MINIMUM_STOCK_ENTRY_ROWS).map { TableRowDraft(idSeed - it) }

/** A stock row is complete when dimensions and a positive sheet quantity are entered. */
internal fun TableRowDraft.hasRequiredStockInput(): Boolean =
    length.isNotBlank() && width.isNotBlank() && (quantity.toIntOrNull() ?: 0) > 0

/**
 * Keeps the stock-entry grid at five rows minimum and appends one blank row
 * whenever the final row becomes a complete stock batch.
 */
internal fun updateStockTableRow(
    rows: List<TableRowDraft>,
    index: Int,
    updatedRow: TableRowDraft,
    minimumRows: Int = MINIMUM_STOCK_ENTRY_ROWS
): List<TableRowDraft> {
    require(index in rows.indices) { "Stock row index is out of bounds." }
    val updated = rows.toMutableList().also { it[index] = updatedRow }
    while (updated.lastOrNull()?.hasRequiredStockInput() == true) {
        val nextId = (updated.minOfOrNull { it.id } ?: 0L) - 1L
        updated += TableRowDraft(
            nextId,
            grainDirection = updatedRow.grainDirection,
            enabled = updatedRow.enabled
        )
    }
    while (updated.size < minimumRows.coerceAtLeast(1)) {
        val nextId = (updated.minOfOrNull { it.id } ?: 0L) - 1L
        updated += TableRowDraft(nextId, grainDirection = updatedRow.grainDirection, enabled = updatedRow.enabled)
    }
    return updated
}
