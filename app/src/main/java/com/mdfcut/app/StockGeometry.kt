package com.mdfcut.app

/**
 * Stock rows store their displayed Width in widthMm and displayed Length in heightMm.
 * The cutting engine's X axis follows displayed Length, so this adapter intentionally
 * swaps the geometric X/Y sizes when a remnant returns to the inventory table.
 */
/**
 * Inventory stores the visible table columns (Width, Length), while the
 * cutting engine's X/Y axes follow the part table's Length/Width order.
 * Convert at the inventory boundary so fit checks and actual placement agree.
 */
internal data class CuttingSheetDimensions(val widthMm: Int, val heightMm: Int)

internal fun StoredOffcut.toCuttingSheetDimensions(): CuttingSheetDimensions =
    CuttingSheetDimensions(widthMm = heightMm, heightMm = widthMm)

internal fun Offcut.toStoredOffcut(
    material: String = "MDF",
    thicknessMm: Int = 16,
    grainDirection: String = "UNKNOWN",
    sourceProjectId: String? = null,
    label: String = ""
): StoredOffcut = StoredOffcut(
    widthMm = height,
    heightMm = width,
    material = material,
    thicknessMm = thicknessMm,
    grainDirection = grainDirection,
    sourceProjectId = sourceProjectId,
    label = label
)
