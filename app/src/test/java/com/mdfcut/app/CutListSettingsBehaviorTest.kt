package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CutListSettingsBehaviorTest {
    private fun singlePart(): List<Part> = listOf(Part(1, "Panel", 600, 400, 1, false))

    @Test fun cutOrientationPreferenceChangesFirstCutDirection() {
        val stockW = 1000
        val stockH = 800
        val horizontal = CuttingEngine.optimize(
            stockW, stockH, 3, singlePart(),
            CuttingOptions(cutOrientationPreference = 1)
        )
        val vertical = CuttingEngine.optimize(
            stockW, stockH, 3, singlePart(),
            CuttingOptions(cutOrientationPreference = 2)
        )
        assertEquals(CutAxis.HORIZONTAL, horizontal.sheets.single().cutSteps.first().axis)
        assertEquals(CutAxis.VERTICAL, vertical.sheets.single().cutSteps.first().axis)
    }

    @Test fun edgeTrimOffsetsTheUsableCuttingArea() {
        val options = CuttingOptions(edgeTrim = SheetEdgeTrim(top = 20, right = 10, bottom = 10, left = 10))
        val result = CuttingEngine.optimize(
            1000, 500, 3,
            listOf(Part(1, "Exact", 980, 470, 1, false)),
            options
        )
        val placement = result.sheets.single().placements.single()
        assertEquals(10, placement.x)
        assertEquals(20, placement.y)
        assertEquals(39400L, result.sheets.single().trimmedAreaMm2)
    }

    @Test fun minimumTrimOnlyFiltersSmallReusableOffcuts() {
        val result = CuttingEngine.optimize(
            1000, 500, 3,
            listOf(Part(1, "Fits", 800, 400, 1, false)),
            CuttingOptions(minimumTrimDimensionMm = 250)
        )
        assertEquals(1, result.sheets.single().placements.size)
        assertTrue(result.sheets.single().offcuts.isEmpty())
    }

    @Test fun bandingIsCalculatedForEachSelectedEdgeAndType() {
        val part = Part(
            1, "Door", 500, 300, 2, false,
            edgeTop = "PVC 1 mm",
            edgeLeft = "ABS 2 mm"
        )
        val totals = bandingLengthsByType(listOf(part), "ALL_EDGES")
        assertEquals(1.0, totals["PVC 1 mm"] ?: 0.0, 0.0001)
        assertEquals(0.6, totals["ABS 2 mm"] ?: 0.0, 0.0001)
    }

    @Test fun identicalLayoutsAreGroupedOnlyWhenRequested() {
        val one = CuttingEngine.optimize(
            1000, 800, 3, singlePart()
        ).sheets.single()
        val sheets = listOf(
            one.copy(index = 1),
            one.copy(index = 2),
            one.copy(index = 3),
            one.copy(index = 4),
            one.copy(index = 5),
            one.copy(index = 6)
        )
        assertEquals(6, displaySheetGroups(sheets, 2).size)
        assertEquals(1, displaySheetGroups(sheets, 1).size)
        assertEquals(6, displaySheetGroups(sheets, 0).first().count)
    }
}
