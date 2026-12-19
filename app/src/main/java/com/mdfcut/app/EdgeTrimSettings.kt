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
            val safePrecision = maxOf(decimalPlaces.coerceIn(0, 10), if (toUnit == MeasurementUnits.CM) 1 else 0)
            return MeasurementUnits.fromMillimetres(
                millimetres, toUnit, safePrecision, toFractionDenominator, trimTrailingZeros = false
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
): EdgeTrimDraft {
    // Centimetres need at least one decimal place to represent whole-millimetre margins.
    val safePrecision = maxOf(decimalPlaces.coerceIn(0, 10), if (unit == MeasurementUnits.CM) 1 else 0)
    return EdgeTrimDraft(
        top = MeasurementUnits.fromMillimetres(trim.top, unit, safePrecision, fractionDenominator, trimTrailingZeros = false),
        right = MeasurementUnits.fromMillimetres(trim.right, unit, safePrecision, fractionDenominator, trimTrailingZeros = false),
        bottom = MeasurementUnits.fromMillimetres(trim.bottom, unit, safePrecision, fractionDenominator, trimTrailingZeros = false),
        left = MeasurementUnits.fromMillimetres(trim.left, unit, safePrecision, fractionDenominator, trimTrailingZeros = false)
    )
}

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
