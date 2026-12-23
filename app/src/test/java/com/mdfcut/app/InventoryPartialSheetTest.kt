package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryPartialSheetTest {
    @Test
    fun threeStockSheetsFillTwoAndLeaveHalfOfTheThirdReusable() {
        val inventory = (1..3).map { index ->
            StoredOffcut(
                id = "half-sheet-stock-$index",
                widthMm = 2800,
                heightMm = 2070
            )
        }
        val parts = listOf(
            Part(
                id = 1601,
                name = "Half-width full-length panel",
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

        assertEquals("All five panels must be placed.", 5, result.sheets.sumOf { it.placements.size })
        assertTrue("No panel should remain unplaced.", result.unplaced.isEmpty())
        assertEquals("Exactly three physical stock sheets should be consumed.", 3, result.sheets.size)
        assertEquals(
            "The first two sheets should be full and the third should contain one panel.",
            listOf(2, 2, 1),
            result.sheets.map { it.placements.size }
        )
        assertEquals(
            "Each result sheet must retain the identity of its physical inventory sheet.",
            setOf("half-sheet-stock-1", "half-sheet-stock-2", "half-sheet-stock-3"),
            result.sheets.mapNotNull { it.sourceStockId }.toSet()
        )
        assertTrue("The first two sheets should have no reusable offcut.", result.sheets.take(2).all { it.offcuts.isEmpty() })

        val thirdSheet = result.sheets[2]
        assertEquals("The third sheet should leave one rectangular half-sheet.", 1, thirdSheet.offcuts.size)
        val remainder = thirdSheet.offcuts.single()
        assertEquals(1400, remainder.width)
        assertEquals(2070, remainder.height)
        assertEquals(2_898_000L, thirdSheet.offcutArea)
        assertEquals("Only the third sheet should contribute reusable offcut area.", 2_898_000L, result.reusableOffcutArea)
    }
}
