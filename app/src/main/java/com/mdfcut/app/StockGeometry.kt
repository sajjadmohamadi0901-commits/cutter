package com.mdfcut.app

/** Preserve the cutting-plan coordinate orientation when a reusable offcut returns to stock. */
internal fun Offcut.toStoredOffcut(
    material: String = "MDF",
    thicknessMm: Int = 16,
    grainDirection: String = "UNKNOWN",
    sourceProjectId: String? = null,
    label: String = ""
): StoredOffcut = StoredOffcut(
    widthMm = width,
    heightMm = height,
    material = material,
    thicknessMm = thicknessMm,
    grainDirection = grainDirection,
    sourceProjectId = sourceProjectId,
    label = label
)
