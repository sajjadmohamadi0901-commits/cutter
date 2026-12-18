package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Test

class StockGeometryTest {
    @Test fun offcutKeepsItsOriginalWidthAndHeightWhenSavedToInventory() {
        val stored = Offcut(x = 25, y = 40, width = 860, height = 430).toStoredOffcut(
            material = "MDF",
            thicknessMm = 18,
            grainDirection = "HORIZONTAL",
            sourceProjectId = "project-1",
            label = "Offcut A"
        )
        assertEquals(430, stored.widthMm)
        assertEquals(860, stored.heightMm)
        assertEquals("HORIZONTAL", stored.grainDirection)
        assertEquals(18, stored.thicknessMm)
    }

    @Test fun storedOffcutDimensionsRoundTripToTheSameCuttingAxes() {
        val offcut = Offcut(x = 100, y = 200, width = 1234, height = 567)
        val stock = offcut.toStoredOffcut()
        val restored = Offcut(x = 0, y = 0, width = stock.heightMm, height = stock.widthMm)
        assertEquals(offcut.width, restored.width)
        assertEquals(offcut.height, restored.height)
    }
}
