package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartTableBehaviorTest {
    @Test
    fun bandingSelectionOnlyTogglesAnEdgeAndUsesTheDefaultBand() {
        assertEquals(DEFAULT_EDGE_BANDING_TYPE, bandingSelectionValue("", true))
        assertEquals("ABS 2 mm", bandingSelectionValue("ABS 2 mm", true))
        assertEquals("", bandingSelectionValue("PVC 3 mm", false))
    }

    @Test
    fun generatedPanelCodesAreHiddenButUserLabelsAreKept() {
        assertEquals("", panelLabelForOutput("P1"))
        assertEquals("", panelLabelForOutput("p 12"))
        assertEquals("Door-A", panelLabelForOutput("Door-A"))
        assertEquals("", panelLabelForOutput(""))
    }

    @Test
    fun newRowsLeaveQuantityMaterialAndThicknessBlankUntilEntered() {
        val row = TableRowDraft(id = -1)
        assertEquals("", row.quantity)
        assertEquals("", row.material)
        assertEquals("", row.thickness)
    }

    @Test
    fun lengthAndWidthMapConsistentlyToCuttingEngineAxes() {
        assertEquals(PartTableDimensions(widthMm = 1200, heightMm = 600), partTableDimensions(1200, 600))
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
    fun bandingEdgesFollowPartRotationInTheSheetDiagram() {
        val part = Part(
            30, "Door", 600, 400, 1,
            edgeTop = "TOP",
            edgeLeft = "LEFT",
            edgeBottom = "BOTTOM",
            edgeRight = "RIGHT"
        )

        val oneTurn = rotateEdgeBandingForSheetDisplay(part, 1)
        assertEquals("RIGHT", oneTurn.top)
        assertEquals("TOP", oneTurn.left)
        assertEquals("LEFT", oneTurn.bottom)
        assertEquals("BOTTOM", oneTurn.right)

        val twoTurns = rotateEdgeBandingForSheetDisplay(part, 2)
        assertEquals("BOTTOM", twoTurns.top)
        assertEquals("RIGHT", twoTurns.left)
        assertEquals("TOP", twoTurns.bottom)
        assertEquals("LEFT", twoTurns.right)

        val fourTurns = rotateEdgeBandingForSheetDisplay(part, 4)
        assertEquals(part.edgeTop, fourTurns.top)
        assertEquals(part.edgeLeft, fourTurns.left)
        assertEquals(part.edgeBottom, fourTurns.bottom)
        assertEquals(part.edgeRight, fourTurns.right)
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
    fun aSingleStartingRowIsExpandedToTheFiveRowEntryGrid() {
        val initial = listOf(TableRowDraft(-1, grainDirection = "NONE"))

        val updated = updatePartTableRow(initial, 0, initial.single().copy(label = "Door"))

        assertEquals(5, updated.size)
        assertEquals("Door", updated.first().label)
        assertTrue(updated.drop(1).all { it.length.isBlank() && it.width.isBlank() && it.quantity.isBlank() })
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


    @Test
    fun rowBandingKeepsDifferentSelectionsForEachEdge() {
        val original = Part(10, "Door", 600, 400, 1)
        val row = TableRowDraft(
            id = -1,
            edgeTop = "PVC 1 mm",
            edgeLeft = "ABS 2 mm",
            edgeBottom = "",
            edgeRight = "PVC 1 mm",
            edgeBandingConfigured = true
        )

        val changed = applyRowBanding(original, row)

        assertEquals("PVC 1 mm", changed.edgeTop)
        assertEquals("ABS 2 mm", changed.edgeLeft)
        assertEquals("", changed.edgeBottom)
        assertEquals("PVC 1 mm", changed.edgeRight)
        assertTrue(changed.edgeBandingConfigured)
    }

    @Test
    fun rowBandingSummaryDistinguishesUniformMixedAndNoBand() {
        assertEquals("PVC 1 mm", partRowBandingSummary("PVC 1 mm", "PVC 1 mm", "PVC 1 mm", "PVC 1 mm"))
        assertEquals("MIXED", partRowBandingSummary("PVC 1 mm", "ABS 2 mm", "", "PVC 1 mm"))
        assertEquals("", partRowBandingSummary("", "", "", ""))
    }

    @Test
    fun partGrainDirectionCyclesThroughNoneHorizontalAndVertical() {
        assertEquals("HORIZONTAL", nextPartGrainDirection("NONE"))
        assertEquals("VERTICAL", nextPartGrainDirection("HORIZONTAL"))
        assertEquals("NONE", nextPartGrainDirection("VERTICAL"))
    }

    @Test
    fun stockGrainDirectionCyclesThroughUnknownHorizontalAndVertical() {
        assertEquals("HORIZONTAL", nextStockGrainDirection("UNKNOWN"))
        assertEquals("VERTICAL", nextStockGrainDirection("HORIZONTAL"))
        assertEquals("UNKNOWN", nextStockGrainDirection("VERTICAL"))
    }


    @Test
    fun stockTableStartsWithTwoRowsAndGrowsAfterTheLastRowIsComplete() {
        val initial = initialStockEntryRows()
        assertEquals(2, initial.size)
        assertTrue(initial.all { it.length.isBlank() && it.width.isBlank() && it.quantity.isBlank() })
        val completed = initial.last().copy(length = "279", width = "207", quantity = "3")

        val updated = updateStockTableRow(initial, initial.lastIndex, completed)

        assertEquals(3, updated.size)
        assertEquals(completed, updated[1])
        assertEquals("", updated[2].material)
        assertEquals("", updated[2].thickness)
        assertTrue(updated[2].length.isBlank())
        assertTrue(updated[2].width.isBlank())
        assertTrue(updated[2].quantity.isBlank())
    }

    @Test
    fun nextStockRowKeepsGrainAndEnabledStateButNotVisibleTextDefaults() {
        val initial = initialStockEntryRows()
        val completed = initial.last().copy(
            length = "279",
            width = "207",
            quantity = "3",
            material = "HDF",
            thickness = "18",
            grainDirection = "VERTICAL",
            enabled = false
        )

        val updated = updateStockTableRow(initial, initial.lastIndex, completed)

        assertEquals("", updated[2].material)
        assertEquals("", updated[2].thickness)
        assertEquals("VERTICAL", updated[2].grainDirection)
        assertFalse(updated[2].enabled)
        assertTrue(updated[2].length.isBlank())
        assertTrue(updated[2].width.isBlank())
        assertTrue(updated[2].quantity.isBlank())
        assertEquals(updated.size, updated.map { it.id }.toSet().size)
    }

    @Test
    fun stockTableDoesNotGrowUntilDimensionsAndQuantityAreEntered() {
        val initial = initialStockEntryRows()
        val partial = initial.last().copy(length = "279", width = "207")

        assertEquals(2, updateStockTableRow(initial, initial.lastIndex, partial).size)
    }

    @Test
    fun stockTableKeepsTwoRowsWhenTheFirstBatchIsCompleted() {
        val initial = initialStockEntryRows()
        val completed = initial.first().copy(length = "279", width = "207", quantity = "2")

        val updated = updateStockTableRow(initial, 0, completed)

        assertEquals(2, updated.size)
        assertEquals(completed, updated.first())
    }

}
