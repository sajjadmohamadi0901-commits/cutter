package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartTableBehaviorTest {
    @Test
    fun newRowsLeaveQuantityBlankUntilEntered() {
        assertEquals("", TableRowDraft(id = -1).quantity)
        assertEquals("", TableRowDraft(id = -2).quantity)
    }

    @Test
    fun aUniformBandingChoiceIsVisibleInTheCompactRow() {
        val part = Part(
            id = 1,
            name = "Door",
            width = 600,
            height = 400,
            quantity = 1,
            edgeTop = "PVC 1 mm",
            edgeLeft = "PVC 1 mm",
            edgeBottom = "PVC 1 mm",
            edgeRight = "PVC 1 mm",
            edgeBandingConfigured = true
        )
        assertEquals("PVC 1 mm", commonEdgeBandingValue(part))
    }

    @Test
    fun differentEdgeBandingTypesRemainEditablePerSide() {
        val part = Part(
            id = 2,
            name = "Door",
            width = 600,
            height = 400,
            quantity = 1,
            edgeTop = "PVC 1 mm",
            edgeLeft = "ABS 2 mm",
            edgeBottom = "PVC 1 mm",
            edgeRight = ""
        )
        assertEquals(null, commonEdgeBandingValue(part))
        assertEquals("PVC 1 mm", part.edgeTop)
        assertEquals("ABS 2 mm", part.edgeLeft)
        assertEquals("", part.edgeRight)
    }

    @Test
    fun inlineBandingChoiceAppliesToAllFourEdges() {
        val original = Part(3, "Shelf", 500, 300, 2)
        val changed = applyUniformEdgeBanding(original, "ABS 2 mm")
        assertEquals("ABS 2 mm", changed.edgeTop)
        assertEquals("ABS 2 mm", changed.edgeLeft)
        assertEquals("ABS 2 mm", changed.edgeBottom)
        assertEquals("ABS 2 mm", changed.edgeRight)
        assertTrue(changed.edgeBandingConfigured)
    }

    @Test
    fun clearingInlineBandingExplicitlyClearsEveryEdge() {
        val original = Part(
            4, "Panel", 500, 300, 1,
            edgeTop = "PVC 1 mm",
            edgeLeft = "PVC 1 mm"
        )
        val changed = applyUniformEdgeBanding(original, "")
        assertEquals("", changed.edgeTop)
        assertEquals("", changed.edgeLeft)
        assertEquals("", changed.edgeBottom)
        assertEquals("", changed.edgeRight)
        assertTrue(changed.edgeBandingConfigured)
        assertFalse(bandingLengthsByType(listOf(changed), "ALL_EDGES").isNotEmpty())
    }

    @Test
    fun tableStartsWithAtLeastFiveRowsAndGrowsWhenLastRowIsCompleted() {
        val initial = (0 until 5).map { TableRowDraft(-it.toLong() - 1, grainDirection = "NONE") }
        val completed = initial.last().copy(length = "200", width = "100", quantity = "2")

        val updated = updatePartTableRow(initial, 4, completed)

        assertEquals(6, updated.size)
        assertEquals(completed, updated[4])
        assertTrue(updated[5].length.isBlank())
        assertTrue(updated[5].width.isBlank())
        assertTrue(updated[5].quantity.isBlank())
    }

    @Test
    fun tableDoesNotGrowUntilAllRequiredFieldsAreEntered() {
        val initial = (0 until 5).map { TableRowDraft(-it.toLong() - 1, grainDirection = "NONE") }
        val partial = initial.last().copy(length = "200", width = "100")

        val updated = updatePartTableRow(initial, 4, partial)

        assertEquals(5, updated.size)
    }

    @Test
    fun tableKeepsFiveRowsWhenAnEarlierRowIsCompleted() {
        val initial = (0 until 5).map { TableRowDraft(-it.toLong() - 1, grainDirection = "NONE") }
        val completed = initial.first().copy(length = "200", width = "100", quantity = "1")

        val updated = updatePartTableRow(initial, 0, completed)

        assertEquals(5, updated.size)
        assertEquals(completed, updated.first())
    }

}
