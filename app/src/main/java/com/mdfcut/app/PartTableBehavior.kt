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
