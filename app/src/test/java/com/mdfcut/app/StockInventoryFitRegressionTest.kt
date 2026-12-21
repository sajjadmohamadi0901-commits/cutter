package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockInventoryFitRegressionTest {
    private fun stock(width: Int, height: Int) = StoredOffcut(
        widthMm = width,
        heightMm = height,
        material = "MDF",
        thicknessMm = 16,
        grainDirection = "UNKNOWN"
    )

    private fun panel(canRotate: Boolean) = Part(
        id = 2798L,
        name = "279 x 8 cm",
        width = 2790,
        height = 80,
        quantity = 1,
        canRotate = canRotate
    )

    @Test
    fun lengthwise280By207SheetFits279By8PanelWithoutRotation() {
        val result = optimizeFromInventory(
            inventory = listOf(stock(width = 2070, height = 2800)),
            parts = listOf(panel(canRotate = false)),
            kerfMm = 3,
            onlyOneSheet = false
        )

        assertEquals(1, result.sheets.size)
        assertTrue(result.unplaced.isEmpty())
        val placement = result.sheets.single().placements.single()
        assertEquals(2790, placement.width)
        assertEquals(80, placement.height)
        assertTrue(!placement.rotated)
    }

    @Test
    fun crosswise280By207SheetFitsOnlyWhenRotationIsAllowed() {
        val rotatedResult = optimizeFromInventory(
            inventory = listOf(stock(width = 2800, height = 2070)),
            parts = listOf(panel(canRotate = true)),
            kerfMm = 3,
            onlyOneSheet = false
        )

        assertEquals(1, rotatedResult.sheets.size)
        assertTrue(rotatedResult.unplaced.isEmpty())
        val rotatedPlacement = rotatedResult.sheets.single().placements.single()
        assertEquals(80, rotatedPlacement.width)
        assertEquals(2790, rotatedPlacement.height)
        assertTrue(rotatedPlacement.rotated)

        val fixedResult = optimizeFromInventory(
            inventory = listOf(stock(width = 2800, height = 2070)),
            parts = listOf(panel(canRotate = false)),
            kerfMm = 3,
            onlyOneSheet = false
        )

        assertTrue(fixedResult.sheets.isEmpty())
        assertEquals(1, fixedResult.unplaced.single().quantity)
    }
}
