package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeTrimSettingsTest {
    @Test
    fun edgeTrimDraftConvertsEachSideFromCentimetresToMillimetres() {
        val parsed = EdgeTrimDraft(top = "1.2", right = "2", bottom = "0", left = "0.5")
            .toMillimetres(MeasurementUnits.CM, 16)

        assertEquals(SheetEdgeTrim(top = 12, right = 20, bottom = 0, left = 5), parsed)
    }

    @Test
    fun edgeTrimDraftRejectsMissingNegativeAndMalformedValues() {
        assertNull(EdgeTrimDraft(top = "", right = "0", bottom = "0", left = "0")
            .toMillimetres(MeasurementUnits.MM, 16))
        assertNull(EdgeTrimDraft(top = "-1", right = "0", bottom = "0", left = "0")
            .toMillimetres(MeasurementUnits.MM, 16))
        assertNull(EdgeTrimDraft(top = "0", right = "abc", bottom = "0", left = "0")
            .toMillimetres(MeasurementUnits.MM, 16))
    }

    @Test
    fun formattingAndUnitConversionPreservePhysicalEdgeMargins() {
        val stored = SheetEdgeTrim(top = 12, right = 25, bottom = 0, left = 7)
        val centimetres = edgeTrimDraftFromMillimetres(stored, MeasurementUnits.CM, 1, 16)

        assertEquals("1.2", centimetres.top)
        assertEquals("2.5", centimetres.right)
        assertEquals("0.0", centimetres.bottom)
        assertEquals("0.7", centimetres.left)
        assertEquals(stored, centimetres.toMillimetres(MeasurementUnits.CM, 16))
    }

    @Test
    fun centimetreFormattingKeepsMillimetrePrecisionEvenWhenProjectDecimalsAreZero() {
        val draft = edgeTrimDraftFromMillimetres(
            SheetEdgeTrim(top = 5, right = 1, bottom = 10, left = 0),
            MeasurementUnits.CM,
            decimalPlaces = 0,
            fractionDenominator = 16
        )

        assertEquals("0.5", draft.top)
        assertEquals("0.1", draft.right)
        assertEquals("1.0", draft.bottom)
        assertEquals("0.0", draft.left)
        assertEquals(SheetEdgeTrim(top = 5, right = 1, bottom = 10, left = 0),
            draft.toMillimetres(MeasurementUnits.CM, 16))
    }

    @Test
    fun changingUnitsPreservesValidSidesEvenWhileAnotherFieldIsBeingEdited() {
        val entered = EdgeTrimDraft(top = "10", right = "", bottom = "25", left = "5")

        val converted = entered.converted(
            fromUnit = MeasurementUnits.MM,
            toUnit = MeasurementUnits.CM,
            fromFractionDenominator = 16,
            toFractionDenominator = 16,
            decimalPlaces = 0
        )

        assertEquals("1.0", converted.top)
        assertEquals("", converted.right)
        assertEquals("2.5", converted.bottom)
        assertEquals("0.5", converted.left)
    }

    @Test
    fun projectEdgeTrimIsLoadedIntoCurrentUnit() {
        val project = MdfProject(
            id = "trim-project",
            name = "Trim",
            edgeTrimTopMm = 10,
            edgeTrimRightMm = 20,
            edgeTrimBottomMm = 30,
            edgeTrimLeftMm = 40
        )

        val draft = edgeTrimDraftFromProject(project, MeasurementUnits.CM, 1, 16)

        assertEquals("1.0", draft.top)
        assertEquals("2.0", draft.right)
        assertEquals("3.0", draft.bottom)
        assertEquals("4.0", draft.left)
        assertTrue(draft.toMillimetres(MeasurementUnits.CM, 16) != null)
    }
}
