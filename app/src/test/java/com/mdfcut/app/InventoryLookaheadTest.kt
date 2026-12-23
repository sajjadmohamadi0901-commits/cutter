package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryLookaheadTest {
    @Test
    fun usesSmallerAvailableSheetForTheFinalPanelAfterTwoFullSheets() {
        val inventory = listOf(
            StoredOffcut(id = "large-1", widthMm = 2800, heightMm = 2070),
            StoredOffcut(id = "large-2", widthMm = 2800, heightMm = 2070),
            StoredOffcut(id = "medium-1", widthMm = 1600, heightMm = 2070),
            StoredOffcut(id = "small-1", widthMm = 1500, heightMm = 2070)
        )
        val parts = listOf(
            Part(
                id = 1701,
                name = "Full-length half-width panel",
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

        assertEquals(5, result.sheets.sumOf { it.placements.size })
        assertTrue(result.unplaced.isEmpty())
        assertEquals(listOf(2, 2, 1), result.sheets.map { it.placements.size })
        assertEquals(listOf(2800, 2800, 1500), result.sheets.map { it.sheetWidth })
        assertEquals(
            listOf("large-1", "large-2", "small-1"),
            result.sheets.mapNotNull { it.sourceStockId }
        )
        assertEquals("The last sheet should leave a 100 mm reusable strip.", 1, result.sheets.last().offcuts.size)
        assertEquals(100, result.sheets.last().offcuts.single().width)
        assertEquals(2070, result.sheets.last().offcuts.single().height)
        assertEquals(207_000L, result.sheets.last().offcutArea)
    }

    @Test
    fun preservesLargeSheetWhenOnlyItCanFitARemainingPanel() {
        val inventory = listOf(
            StoredOffcut(id = "large-only", widthMm = 2800, heightMm = 2070),
            StoredOffcut(id = "small-1", widthMm = 1500, heightMm = 2070),
            StoredOffcut(id = "small-2", widthMm = 1500, heightMm = 2070)
        )
        val parts = listOf(
            Part(
                id = 1710,
                name = "Small panel",
                width = 1397,
                height = 2070,
                quantity = 2,
                canRotate = false
            ),
            Part(
                id = 1711,
                name = "Large panel",
                width = 2000,
                height = 1400,
                quantity = 1,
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

        assertTrue("Every panel must be placed using the available stock.", result.unplaced.isEmpty())
        assertEquals(3, result.sheets.sumOf { it.placements.size })
        assertEquals(
            listOf("small-1", "small-2", "large-only"),
            result.sheets.mapNotNull { it.sourceStockId }
        )
        assertEquals(listOf(1500, 1500, 2800), result.sheets.map { it.sheetWidth })
        assertEquals(listOf(1, 1, 1), result.sheets.map { it.placements.size })
        assertTrue(result.sheets.last().placements.any { it.part.id == 1711L })
    }
}
