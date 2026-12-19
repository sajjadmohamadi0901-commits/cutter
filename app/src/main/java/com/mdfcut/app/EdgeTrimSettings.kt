package com.mdfcut.app

/** Editable edge-trim values shown in the project's selected measurement unit. */
internal data class EdgeTrimDraft(
    val top: String = "0",
    val right: String = "0",
    val bottom: String = "0",
    val left: String = "0"
) {
    fun converted(
        fromUnit: String,
        toUnit: String,
        fromFractionDenominator: Int,
        toFractionDenominator: Int,
        decimalPlaces: Int
    ): EdgeTrimDraft {
        fun convert(value: String): String {
            val millimetres = MeasurementUnits.toMillimetres(
                value, fromUnit, fromFractionDenominator, allowZero = true
            ) ?: return value
            return MeasurementUnits.fromMillimetres(
                millimetres, toUnit, decimalPlaces, toFractionDenominator
            )
        }
        return EdgeTrimDraft(
            top = convert(top),
            right = convert(right),
            bottom = convert(bottom),
            left = convert(left)
        )
    }

    fun toMillimetres(unit: String, fractionDenominator: Int): SheetEdgeTrim? {
        val topMm = MeasurementUnits.toMillimetres(top, unit, fractionDenominator, allowZero = true) ?: return null
        val rightMm = MeasurementUnits.toMillimetres(right, unit, fractionDenominator, allowZero = true) ?: return null
        val bottomMm = MeasurementUnits.toMillimetres(bottom, unit, fractionDenominator, allowZero = true) ?: return null
        val leftMm = MeasurementUnits.toMillimetres(left, unit, fractionDenominator, allowZero = true) ?: return null
        return SheetEdgeTrim(top = topMm, right = rightMm, bottom = bottomMm, left = leftMm)
    }
}

internal fun edgeTrimDraftFromMillimetres(
    trim: SheetEdgeTrim,
    unit: String,
    decimalPlaces: Int,
    fractionDenominator: Int
): EdgeTrimDraft = EdgeTrimDraft(
    top = MeasurementUnits.fromMillimetres(trim.top, unit, decimalPlaces, fractionDenominator),
    right = MeasurementUnits.fromMillimetres(trim.right, unit, decimalPlaces, fractionDenominator),
    bottom = MeasurementUnits.fromMillimetres(trim.bottom, unit, decimalPlaces, fractionDenominator),
    left = MeasurementUnits.fromMillimetres(trim.left, unit, decimalPlaces, fractionDenominator)
)

internal fun edgeTrimDraftFromProject(
    project: MdfProject,
    unit: String,
    decimalPlaces: Int,
    fractionDenominator: Int
): EdgeTrimDraft = edgeTrimDraftFromMillimetres(
    SheetEdgeTrim(
        top = project.edgeTrimTopMm,
        right = project.edgeTrimRightMm,
        bottom = project.edgeTrimBottomMm,
        left = project.edgeTrimLeftMm
    ),
    unit,
    decimalPlaces,
    fractionDenominator
)
