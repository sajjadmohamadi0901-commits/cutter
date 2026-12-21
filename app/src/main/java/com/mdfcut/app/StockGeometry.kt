package com.mdfcut.app

/**
 * Inventory rows store the visible table columns (Width, Length). The cutting
 * engine uses the part table's Length/Width as its X/Y axes, so inventory
 * dimensions are swapped once at the boundary for both fit checks and placement.
 * Offcuts use the inverse mapping when returned to the inventory table.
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
