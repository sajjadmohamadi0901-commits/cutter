package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetDimensionLabelTest {
    @Test fun thirtyFiveByFiftyFiveCentimetresStayTheSameOnSheetPreview() {
        val widthMm = MeasurementUnits.toMillimetres("35", MeasurementUnits.CM)
        val heightMm = MeasurementUnits.toMillimetres("55", MeasurementUnits.CM)
        assertEquals(350, widthMm)
        assertEquals(550, heightMm)
        assertEquals("35" to "55", MeasurementUnits.panelDimensionLabels(widthMm!!, heightMm!!))
    }

    @Test fun panelDimensionLabelsAreSeparateAndMatchPanelOrientation() {
        val (width, height) = MeasurementUnits.panelDimensionLabels(200, 500)
        assertEquals("20", width)
        assertEquals("50", height)

        val (rotatedWidth, rotatedHeight) = MeasurementUnits.panelDimensionLabels(500, 200)
        assertEquals("50", rotatedWidth)
        assertEquals("20", rotatedHeight)
        assertEquals("20×50", MeasurementUnits.panelDimensionsLabel(200, 500))
    }
    @Test fun panelDimensionsAreCombinedOnOneCompactLine() {
        assertEquals("279×207", MeasurementUnits.panelDimensionsLabel(2790, 2070))
        assertEquals("40.2×20.5", MeasurementUnits.panelDimensionsLabel(402, 205))
    }

    @Test fun removesTrailingZeroAndKeepsAtMostOneDecimal() {
        assertEquals("40", MeasurementUnits.fromMillimetresForSheetLabel(400, MeasurementUnits.CM))
        assertEquals("279", MeasurementUnits.fromMillimetresForSheetLabel(2790, MeasurementUnits.CM))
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
