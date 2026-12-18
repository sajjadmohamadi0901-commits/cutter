package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetDimensionLabelTest {
    @Test fun removesTrailingZeroAndKeepsAtMostOneDecimal() {
        assertEquals("40", MeasurementUnits.fromMillimetresForSheetLabel(400, MeasurementUnits.CM))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.CM))
        assertEquals("40.5", MeasurementUnits.fromMillimetresForSheetLabel(405, MeasurementUnits.CM))
        assertEquals("40.3", MeasurementUnits.fromMillimetresForSheetLabel(403, MeasurementUnits.CM))
        assertEquals("0.1", MeasurementUnits.fromMillimetresForSheetLabel(1, MeasurementUnits.CM))
    }

    @Test fun alwaysUsesCentimetresRegardlessOfSelectedAppUnit() {
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.MM))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.INCHES))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.INCHES_FRAC))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.FEET_INCHES))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.FEET_INCHES_FRAC))
    }
}
