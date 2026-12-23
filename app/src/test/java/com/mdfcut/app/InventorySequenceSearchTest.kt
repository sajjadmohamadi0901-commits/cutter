package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InventorySequenceSearchTest {
    @Test
    fun beamSearchFindsTheCompleteThreeSheetSequenceAndKeepsTheSmallSheetForLast() {
        val inventory = listOf(
            StoredOffcut(id = "large-a", widthMm = 2800, heightMm = 2070),
            StoredOffcut(id = "large-b", widthMm = 2800, heightMm = 2070),
            StoredOffcut(id = "medium", widthMm = 1600, heightMm = 2070),
            StoredOffcut(id = "small", widthMm = 1500, heightMm = 2070)
        )
        val parts = listOf(
            Part(
                id = 1801,
                name = "Long half-width panel",
                width = 1397,
                height = 2070,
                quantity = 5,
                canRotate = false
            )
        )

        val result = optimizeFromInventory(
            inventory = inventory,
            parts = parts,
            kerfMm = 3,
            onlyOneSheet = false,
            optimizationPriority = 0
        )

        assertTrue("The planner must find a complete sequence.", result.unplaced.isEmpty())
        assertEquals(5, result.sheets.sumOf { it.placements.size })
        assertEquals(listOf(2, 2, 1), result.sheets.map { it.placements.size })
        assertEquals(listOf(2800, 2800, 1500), result.sheets.map { it.sheetWidth })
        assertEquals(listOf("large-a", "large-b", "small"), result.sheets.mapNotNull { it.sourceStockId })
        assertEquals(207_000L, result.sheets.last().offcutArea)
    }

    @Test
    fun plannerStillPlacesTheBestPartialOrderWhenTheInventoryIsTooSmall() {
        val inventory = listOf(
            StoredOffcut(id = "limited-a", widthMm = 500, heightMm = 500),
            StoredOffcut(id = "limited-b", widthMm = 500, heightMm = 500)
        )
        val parts = listOf(
            Part(1810, "Shelf", 400, 400, 3, false)
        )

        val result = optimizeFromInventory(
            inventory = inventory,
            parts = parts,
            kerfMm = 3,
            onlyOneSheet = false
        )

        assertEquals(2, result.sheets.size)
        assertEquals(2, result.sheets.sumOf { it.placements.size })
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }
}
