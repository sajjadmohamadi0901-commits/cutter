package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetDimensionLabelTest {
    @Test fun wholeCentimetresOmitDecimal() {
        assertEquals("40", sheetDimensionLabel(400))
        assertEquals("60", sheetDimensionLabel(600))
    }

    @Test fun fractionalCentimetresKeepOneDecimalPlace() {
        assertEquals("40.2", sheetDimensionLabel(402))
        assertEquals("40.5", sheetDimensionLabel(405))
        assertEquals("60.1", sheetDimensionLabel(601))
    }
}
