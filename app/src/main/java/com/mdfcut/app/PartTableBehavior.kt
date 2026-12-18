package com.mdfcut.app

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
