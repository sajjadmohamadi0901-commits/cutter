package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MdfOptionsTest {
    @Test
    fun bandingLengthCalculatesChosenEdgesAndQuantity() {
        val parts = listOf(Part(1, "Door", 500, 300, 2, false))
        assertEquals(3.2, bandingLengthMeters(parts, "ALL_EDGES"), 0.0001)
        assertEquals(2.0, bandingLengthMeters(parts, "LONG_EDGES"), 0.0001)
        assertEquals(1.2, bandingLengthMeters(parts, "SHORT_EDGES"), 0.0001)
    }

    @Test
    fun onlyOneSheetOptionNeverReturnsMoreThanOneSheet() {
        val inventory = listOf(
            StoredOffcut(widthMm = 500, heightMm = 500),
            StoredOffcut(widthMm = 500, heightMm = 500)
        )
        val parts = listOf(Part(1, "Shelf", 400, 400, 2, false))

        val result = optimizeFromInventory(inventory, parts, 3, true)

        assertEquals(1, result.sheets.size)
        assertEquals(1, result.sheets.sumOf { it.placements.size })
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }

    @Test
    fun inventoryQuantityLimitsNumberOfSheets() {
        val inventory = listOf(
            StoredOffcut(widthMm = 500, heightMm = 500),
            StoredOffcut(widthMm = 500, heightMm = 500)
        )
        val parts = listOf(Part(1, "Shelf", 400, 400, 3, false))

        val result = optimizeFromInventory(inventory, parts, 3, false)

        assertEquals(2, result.sheets.size)
        assertEquals(2, result.sheets.sumOf { it.placements.size })
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }

    @Test
    fun inventoryWithNoFittingPanelKeepsAllPartsUnplaced() {
        val inventory = listOf(StoredOffcut(widthMm = 100, heightMm = 100))
        val parts = listOf(Part(1, "Large", 300, 300, 1, false))

        val result = optimizeFromInventory(inventory, parts, 3, true)

        assertTrue(result.sheets.isEmpty())
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }
}
