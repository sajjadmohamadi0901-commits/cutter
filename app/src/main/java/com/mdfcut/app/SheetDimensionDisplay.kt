package com.mdfcut.app

/** Maps the engine's horizontal Length axis and vertical Width axis onto the screen. */
internal data class SheetDimensionDisplay(
    val horizontalMm: Int,
    val verticalMm: Int,
    val horizontalLabel: String,
    val verticalLabel: String
)

/**
 * SheetResult.sheetWidth is the horizontal Length axis; sheetHeight is the vertical Width axis.
 * Rotating the preview swaps both displayed dimensions and their semantic labels.
 */
internal fun sheetDimensionDisplay(
    sheetLengthMm: Int,
    sheetWidthMm: Int,
    rotated90: Boolean = false
): SheetDimensionDisplay {
    require(sheetLengthMm > 0 && sheetWidthMm > 0) { "ابعاد ورق باید مثبت باشند." }
    return if (rotated90) {
        SheetDimensionDisplay(
            horizontalMm = sheetWidthMm,
            verticalMm = sheetLengthMm,
            horizontalLabel = "عرض",
            verticalLabel = "طول"
        )
    } else {
        SheetDimensionDisplay(
            horizontalMm = sheetLengthMm,
            verticalMm = sheetWidthMm,
            horizontalLabel = "طول",
            verticalLabel = "عرض"
        )
    }
}
