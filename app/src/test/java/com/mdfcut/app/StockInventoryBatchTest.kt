package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StockInventoryBatchTest {
    private fun stock(
        id: String,
        width: Int = 2440,
        height: Int = 1220,
        material: String = "MDF",
        thickness: Int = 16,
        grain: String = "UNKNOWN",
        sourceProject: String? = "project-a",
        enabled: Boolean = true,
        label: String = ""
    ) = StoredOffcut(
        id = id,
        widthMm = width,
        heightMm = height,
        material = material,
        thicknessMm = thickness,
        grainDirection = grain,
        sourceProjectId = sourceProject,
        enabled = enabled,
        label = label
    )

    @Test
    fun groupsPhysicallyIdenticalSheetsAndKeepsDifferentStockSeparate() {
        val first = stock("one")
        val second = stock("two")
        val otherThickness = stock("three", thickness = 18)
        val otherSize = stock("four", width = 1830)

        val groups = groupStockInventoryBatches(listOf(first, otherThickness, second, otherSize))

        assertEquals(3, groups.size)
        assertEquals(2, groups.first().quantity)
        assertEquals(setOf("one", "two"), groups.first().items.map { it.id }.toSet())
        assertEquals(1, groups[1].quantity)
        assertEquals(1, groups[2].quantity)
    }

    @Test
    fun increasingSavedInventoryQuantityCreatesAdditionalPhysicalSheets() {
        val first = stock("one", label = "Stock A")
        var nextId = 0
        val resized = resizeStockInventoryBatch(listOf(first), 3) {
            nextId++
            "created-$nextId"
        }

        assertEquals(3, resized.size)
        assertEquals(setOf("one", "created-1", "created-2"), resized.map { it.id }.toSet())
        assertTrue(resized.all {
            it.widthMm == first.widthMm &&
                it.heightMm == first.heightMm &&
                it.material == first.material &&
                it.thicknessMm == first.thicknessMm &&
                it.label == first.label &&
                it.sourceProjectId == first.sourceProjectId
        })
    }

    @Test
    fun decreasingSavedInventoryQuantityRemovesOnlyExcessSheets() {
        val batch = listOf(stock("one"), stock("two"), stock("three"))
        val resized = resizeStockInventoryBatch(batch, 1)

        assertEquals(1, resized.size)
        assertEquals("one", resized.single().id)
    }

    @Test
    fun quantityCannotBeZeroOrExceedInventoryLimit() {
        val batch = listOf(stock("one"))

        assertThrows(IllegalArgumentException::class.java) {
            resizeStockInventoryBatch(batch, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            resizeStockInventoryBatch(batch, 10_001)
        }
        assertThrows(IllegalArgumentException::class.java) {
            resizeStockInventoryBatch(emptyList(), 1)
        }
    }
}
