package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CuttingPlanFingerprintTest {
    private fun sampleResult(): CuttingResult {
        val part = Part(17, "Door", 600, 400, 1, false, label = "D1")
        val sheet = SheetResult(
            index = 1,
            placements = listOf(Placement(part, 0, 0, 600, 400, false)),
            sheetWidth = 1000,
            sheetHeight = 800,
            usedArea = 240000,
            cutSteps = listOf(CutStep(1, CutAxis.VERTICAL, 601.5, 0.0, 601.5, 800.0, "Door")),
            offcuts = listOf(Offcut(605, 0, 395, 800))
        )
        return CuttingResult(listOf(sheet), emptyList(), 3)
    }

    @Test fun fingerprintIsStableForTheSamePlan() {
        assertEquals(cuttingPlanFingerprint(sampleResult()), cuttingPlanFingerprint(sampleResult()))
    }

    @Test fun fingerprintChangesWhenPanelPlacementChanges() {
        val original = sampleResult()
        val moved = original.copy(
            sheets = original.sheets.map { sheet ->
                sheet.copy(placements = sheet.placements.map { it.copy(x = 10) })
            }
        )
        assertNotEquals(cuttingPlanFingerprint(original), cuttingPlanFingerprint(moved))
    }

    @Test fun fingerprintChangesWhenCutSequenceChanges() {
        val original = sampleResult()
        val changed = original.copy(
            sheets = original.sheets.map { sheet ->
                sheet.copy(cutSteps = sheet.cutSteps.map { it.copy(x1Mm = it.x1Mm + 1.0, x2Mm = it.x2Mm + 1.0) })
            }
        )
        assertNotEquals(cuttingPlanFingerprint(original), cuttingPlanFingerprint(changed))
    }
}
