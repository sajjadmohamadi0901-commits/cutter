package com.mdfcut.app

/**
 * Stock rows store their displayed Width in widthMm and displayed Length in heightMm.
 * The cutting engine's X axis follows displayed Length, so this adapter intentionally
 * swaps the geometric X/Y sizes when a remnant returns to the inventory table.
 */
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
