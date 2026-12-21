package com.mdfcut.app

/**
 * Shared visual tokens for the cut-plan preview and exported diagrams.
 * The default six panel colours mirror the muted pastel palette in the reference layout.
 */
internal object CutListVisualStyle {
    const val EDGE_BANDING_COLOR_HEX = "#35458A"
    const val EDGE_BANDING_COLOR_ARGB: Long = 0xFF35458AL

    val PANEL_PALETTE_HEX = listOf(
        "#F0D5D4",
        "#D5E7F0",
        "#F1E8CF",
        "#E4DDF0",
        "#DCE9D9",
        "#F0DFCD"
    )
}
