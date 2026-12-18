package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetDimensionLabelTest {
    @Test fun trimsUnneededDecimalZeroAndKeepsOneDecimal() {
        assertEquals("40", MeasurementUnits.fromMillimetresForSheetLabel(400, MeasurementUnits.CM))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.CM))
        assertEquals("40.5", MeasurementUnits.fromMillimetresForSheetLabel(405, MeasurementUnits.CM))
        assertEquals("40.3", MeasurementUnits.fromMillimetresForSheetLabel(403, MeasurementUnits.CM))
    }

    @Test fun preservesSelectedMeasurementUnit() {
        assertEquals("402", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.MM))
        assertEquals("10.1", MeasurementUnits.fromMillimetresForSheetLabel(257, MeasurementUnits.INCHES))
    }

    @Test fun keepsFractionalInchAndFeetInchStyles() {
        assertEquals("10", MeasurementUnits.fromMillimetresForSheetLabel(254, MeasurementUnits.INCHES_FRAC))
        assertEquals("1' 0\"", MeasurementUnits.fromMillimetresForSheetLabel(3048, MeasurementUnits.FEET_INCHES))
    }
}
