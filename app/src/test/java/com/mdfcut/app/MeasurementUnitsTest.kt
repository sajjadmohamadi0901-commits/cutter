package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementUnitsTest {
    @Test fun millimetresAndCentimetresConvertCorrectly() {
        assertEquals(1000, MeasurementUnits.toMillimetres("100", MeasurementUnits.CM))
        assertEquals("100", MeasurementUnits.fromMillimetres(1000, MeasurementUnits.CM, 2))
        assertEquals(2790, MeasurementUnits.toMillimetres("279", MeasurementUnits.CM))
        assertEquals("279", MeasurementUnits.fromMillimetres(2790, MeasurementUnits.CM, 2))
        assertEquals("40.2", MeasurementUnits.fromMillimetres(402, MeasurementUnits.CM, 2))
        assertEquals(1000, MeasurementUnits.toMillimetres("1000", MeasurementUnits.MM))
    }

    @Test fun decimalAndFractionalInchesConvertToMillimetres() {
        assertEquals(102, MeasurementUnits.toMillimetres("4", MeasurementUnits.INCHES))
        assertEquals(13, MeasurementUnits.toMillimetres("1/2", MeasurementUnits.INCHES_FRAC))
        assertEquals("3 1/2", MeasurementUnits.fromMillimetres(89, MeasurementUnits.INCHES_FRAC, 2, 2))
    }

    @Test fun feetAndInchesAreAccepted() {
        assertEquals(1689, MeasurementUnits.toMillimetres("5' 6 1/2\"", MeasurementUnits.FEET_INCHES_FRAC))
        assertEquals("5' 6 1/2\"", MeasurementUnits.fromMillimetres(1689, MeasurementUnits.FEET_INCHES_FRAC, 2, 2))
    }

 
    @Test fun rejectsNegativeDimensionsInsteadOfTreatingThemAsPositive() {
        assertNull(MeasurementUnits.toMillimetres("-120", MeasurementUnits.MM))
        assertNull(MeasurementUnits.toMillimetres("-1/2", MeasurementUnits.INCHES_FRAC))
        assertNull(MeasurementUnits.toMillimetres("5' -2\"", MeasurementUnits.FEET_INCHES))
    }

    @Test fun acceptsPersianAndArabicNumerals() {
        assertEquals(1200, MeasurementUnits.toMillimetres("۱۲۰", MeasurementUnits.CM))
        assertEquals(1200, MeasurementUnits.toMillimetres("١٢٠", MeasurementUnits.CM))
        assertEquals(15, MeasurementUnits.toMillimetres("۱٫۵", MeasurementUnits.CM))
    }

    @Test fun optionalTrimAllowsZeroButNormalDimensionsDoNot() {
        assertEquals(0, MeasurementUnits.toMillimetres("0", MeasurementUnits.MM, allowZero = true))
        assertNull(MeasurementUnits.toMillimetres("0", MeasurementUnits.MM))
    }

    @Test fun centimetreEntry279By8FitsA207By280CentimetreStockSheet() {
        val partWidthMm = requireNotNull(MeasurementUnits.toMillimetres("279", MeasurementUnits.CM))
        val partHeightMm = requireNotNull(MeasurementUnits.toMillimetres("8", MeasurementUnits.CM))
        val stockWidthMm = requireNotNull(MeasurementUnits.toMillimetres("207", MeasurementUnits.CM))
        val stockLengthMm = requireNotNull(MeasurementUnits.toMillimetres("280", MeasurementUnits.CM))

        val result = optimizeFromInventory(
            inventory = listOf(
                StoredOffcut(
                    id = "cm-entry-279x8-stock",
                    widthMm = stockWidthMm,
                    heightMm = stockLengthMm
                )
            ),
            parts = listOf(Part(27908, "Panel 279 x 8 cm", partWidthMm, partHeightMm, 1, false)),
            kerfMm = 3,
            onlyOneSheet = false
        )

        assertEquals(1, result.sheets.sumOf { it.placements.size })
        assertTrue(result.unplaced.isEmpty())
        val placed = result.sheets.single().placements.single()
        assertEquals(2790, placed.width)
        assertEquals(80, placed.height)
        assertEquals(1, result.sheets.size)
    }

}
