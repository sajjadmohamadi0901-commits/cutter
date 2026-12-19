package com.mdfcut.app

import kotlin.math.min

/** Geometry for the interactive preview, including the space used by outside dimensions. */
internal data class SheetPreviewGeometry(
    val displayWidthMm: Int,
    val displayHeightMm: Int,
    val scale: Float,
    val boardWidthPx: Float,
    val boardHeightPx: Float,
    val contentWidthPx: Float,
    val contentHeightPx: Float,
    val originX: Float,
    val originY: Float,
    val maxPanX: Float,
    val maxPanY: Float
)

/**
 * Calculates pan bounds for the complete drawing, not just the board.
 * This keeps the outer dimension annotations reachable at every zoom level.
 */
internal fun sheetPreviewGeometry(
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    sheetLengthMm: Int,
    sheetWidthMm: Int,
    zoom: Float,
    labelScale: Float,
    rotated90: Boolean,
    dimensionsVisible: Boolean,
    panX: Float,
    panY: Float
): SheetPreviewGeometry {
    require(viewportWidthPx > 0f && viewportHeightPx > 0f)
    val dimensions = sheetDimensionDisplay(sheetLengthMm, sheetWidthMm, rotated90)
    val zoomValue = zoom.coerceIn(0.5f, 4f)
    val textScale = labelScale.coerceIn(0.75f, 1.75f)
    val outerFontSize = (15f * textScale * zoomValue).coerceIn(8f, 42f)
    val rightGutter = if (dimensionsVisible) maxOf(38f, outerFontSize * 1.2f) else 0f
    val bottomGutter = if (dimensionsVisible) 20f + outerFontSize else 0f

    val baseScale = min(
        (viewportWidthPx - rightGutter).coerceAtLeast(1f) / dimensions.horizontalMm.coerceAtLeast(1),
        (viewportHeightPx - bottomGutter).coerceAtLeast(1f) / dimensions.verticalMm.coerceAtLeast(1)
    )
    val scale = baseScale * zoomValue
    val boardWidthPx = dimensions.horizontalMm * scale
    val boardHeightPx = dimensions.verticalMm * scale
    val contentWidthPx = boardWidthPx + rightGutter
    val contentHeightPx = boardHeightPx + bottomGutter
    val maxPanX = ((contentWidthPx - viewportWidthPx) / 2f).coerceAtLeast(0f)
    val maxPanY = ((contentHeightPx - viewportHeightPx) / 2f).coerceAtLeast(0f)
    val boundedPanX = panX.coerceIn(-maxPanX, maxPanX)
    val boundedPanY = panY.coerceIn(-maxPanY, maxPanY)

    return SheetPreviewGeometry(
        displayWidthMm = dimensions.horizontalMm,
        displayHeightMm = dimensions.verticalMm,
        scale = scale,
        boardWidthPx = boardWidthPx,
        boardHeightPx = boardHeightPx,
        contentWidthPx = contentWidthPx,
        contentHeightPx = contentHeightPx,
        originX = (viewportWidthPx - contentWidthPx) / 2f + boundedPanX,
        originY = (viewportHeightPx - contentHeightPx) / 2f + boundedPanY,
        maxPanX = maxPanX,
        maxPanY = maxPanY
    )
}

/** Font size grows with the measured, zoomed panel rectangle instead of stopping at 16 px. */
internal fun previewPanelDimensionFontSize(
    rectWidthPx: Float,
    rectHeightPx: Float,
    labelScale: Float
): Float = (min(rectWidthPx, rectHeightPx) * 0.13f * labelScale.coerceIn(0.75f, 1.75f))
    .coerceIn(4.5f, 38f)

/** Muted remnant labels remain visible without competing with the cut parts. */
internal const val OFFCUT_LABEL_ALPHA = 142
