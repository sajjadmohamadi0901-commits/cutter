package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetDimensionLabelTest {
    @Test fun panelDimensionsUseMillimetresWhenProjectUnitIsMillimetres() {
        assertEquals("2790×2070", MeasurementUnits.panelDimensionsLabel(2790, 2070, MeasurementUnits.MM))
        assertEquals("402×205", MeasurementUnits.panelDimensionsLabel(402, 205, MeasurementUnits.MM))
        assertEquals("1000×550", MeasurementUnits.panelDimensionsLabel(1000, 550, MeasurementUnits.MM))
    }

    @Test fun panelDimensionsUseCentimetresWhenProjectUnitIsCentimetres() {
        assertEquals("279×207", MeasurementUnits.panelDimensionsLabel(2790, 2070, MeasurementUnits.CM))
        assertEquals("40.2×20.5", MeasurementUnits.panelDimensionsLabel(402, 205, MeasurementUnits.CM))
    }

    @Test fun selectedImperialUnitIsPreservedOnDiagramLabels() {
        assertEquals("15.83", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.INCHES))
        assertEquals("15 13/16", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.INCHES_FRAC))
        assertEquals("1' 3.83\"", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.FEET_INCHES))
    }

    @Test fun removesTrailingZeroesWithoutChangingMillimetreScale() {
        assertEquals("400", MeasurementUnits.fromMillimetresForSheetLabel(400, MeasurementUnits.MM))
        assertEquals("2790", MeasurementUnits.fromMillimetresForSheetLabel(2790, MeasurementUnits.MM))
        assertEquals("402", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.MM))
        assertEquals("40", MeasurementUnits.fromMillimetresForSheetLabel(400, MeasurementUnits.CM))
        assertEquals("279", MeasurementUnits.fromMillimetresForSheetLabel(2790, MeasurementUnits.CM))
        assertEquals("40.2", MeasurementUnits.fromMillimetresForSheetLabel(402, MeasurementUnits.CM))
        assertEquals("0.1", MeasurementUnits.fromMillimetresForSheetLabel(1, MeasurementUnits.CM))
    }
}
