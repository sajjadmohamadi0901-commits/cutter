package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CutListSettingsBehaviorTest {
    private fun singlePart(): List<Part> = listOf(Part(1, "Panel", 600, 400, 1, false))

 
    @Test fun smallerStockPriorityChoosesSmallestSheetAfterMaximizingPlacedParts() {
        val inventory = listOf(
            StoredOffcut(widthMm = 1000, heightMm = 1000, material = "MDF"),
            StoredOffcut(widthMm = 600, heightMm = 600, material = "MDF")
        )
        val result = optimizeFromInventory(
            inventory,
            listOf(Part(1, "Panel", 400, 400, 1, false)),
            3,
            true,
            optimizationPriority = 2
        )
        assertEquals(1, result.sheets.size)
        assertEquals(600, result.sheets.single().sheetWidth)
        assertEquals(600, result.sheets.single().sheetHeight)
    }

    @Test fun inventoryOptimizerUsesOnePassForHomogeneousStockAndKeepsPhysicalStockIds() {
        // Stored rows keep displayed Width in widthMm and Length in heightMm; engine X follows Length.
        val inventory = listOf(
            StoredOffcut(id = "sheet-A", widthMm = 500, heightMm = 1000, material = "MDF"),
            StoredOffcut(id = "sheet-B", widthMm = 500, heightMm = 1000, material = "MDF")
        )
        val result = optimizeFromInventory(
            inventory,
            listOf(Part(801, "Full sheet", 1000, 500, 2, false)),
            kerfMm = 0,
            onlyOneSheet = false
        )
        assertEquals(2, result.sheets.size)
        assertEquals(2, result.sheets.sumOf { it.placements.size })
        assertEquals(setOf("sheet-A", "sheet-B"), result.sheets.mapNotNull { it.sourceStockId }.toSet())
        assertTrue(result.unplaced.isEmpty())
    }

    @Test fun homogeneousBatchFastPathStillHonoursOnlyOneSheetLimit() {
        val inventory = listOf(
            StoredOffcut(id = "one-sheet", widthMm = 500, heightMm = 1000, material = "MDF"),
            StoredOffcut(id = "second-sheet", widthMm = 500, heightMm = 1000, material = "MDF")
        )
        val result = optimizeFromInventory(
            inventory = inventory,
            parts = listOf(Part(802, "Full sheet", 1000, 500, 2, false)),
            kerfMm = 0,
            onlyOneSheet = true
        )
        assertEquals(1, result.sheets.size)
        assertEquals("one-sheet", result.sheets.single().sourceStockId)
        assertEquals(1, result.sheets.sumOf { it.placements.size })
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }

    @Test fun homogeneousBatchFastPathKeepsMaterialMismatchesUnplaced() {
        val inventory = listOf(
            StoredOffcut(id = "mdf-A", widthMm = 500, heightMm = 1000, material = "MDF"),
            StoredOffcut(id = "mdf-B", widthMm = 500, heightMm = 1000, material = "MDF")
        )
        val parts = listOf(
            Part(803, "MDF panel", 1000, 500, 2, false, material = "MDF"),
            Part(804, "HDF panel", 300, 200, 3, false, material = "HDF")
        )
        val result = optimizeFromInventory(
            inventory = inventory,
            parts = parts,
            kerfMm = 0,
            onlyOneSheet = false,
            considerMaterials = true
        )
        assertEquals(2, result.sheets.size)
        assertEquals(2, result.sheets.sumOf { it.placements.size })
        assertEquals(3, result.unplaced.sumOf { it.quantity })
        assertEquals("HDF", result.unplaced.single().material)
    }


    @Test fun minimizeRotationsOnlyUsesRotationWhenItImprovesFitEnough() {
        val part = listOf(Part(1, "Panel", 700, 400, 1, true))
        val normalPreference = CuttingEngine.optimize(
            1000, 700, 3, part,
            CuttingOptions(minimizeRotations = true)
        )
        val unrestricted = CuttingEngine.optimize(
            1000, 700, 3, part,
            CuttingOptions(minimizeRotations = false)
        )
        assertTrue(!normalPreference.sheets.single().placements.single().rotated)
        assertTrue(unrestricted.sheets.single().placements.single().rotated)
    }

 
    @Test fun grainMatchingDisablesRotationForPartsWithDefinedGrain() {
        // A 700 × 1000 stock sheet only fits this 1000 × 500 panel after rotation.
        // Grain-aware optimization must preserve the panel orientation and leave it unplaced.
        val inventory = listOf(
            StoredOffcut(widthMm = 1000, heightMm = 700, grainDirection = "HORIZONTAL")
        )
        val grainPart = listOf(
            Part(99, "Long grain panel", 1000, 500, 1, true, grainDirection = "HORIZONTAL")
        )
        val grainAware = optimizeFromInventory(
            inventory, grainPart, 3, true, considerGrainDirection = true
        )
        val grainIgnored = optimizeFromInventory(
            inventory, grainPart, 3, true, considerGrainDirection = false
        )
        assertTrue(grainAware.sheets.isEmpty())
        assertEquals(1, grainAware.unplaced.sumOf { it.quantity })
        assertEquals(1, grainIgnored.sheets.sumOf { it.placements.size })
        assertTrue(grainIgnored.sheets.single().placements.single().rotated)
    }

    @Test fun automaticSearchPlacesAtLeastAsManyPartsAsEitherFixedSplitDirection() {
        val stockW = 1000
        val stockH = 800
        val parts = listOf(
            Part(1, "Tall", 760, 250, 2, true),
            Part(2, "Wide", 250, 760, 2, true),
            Part(3, "Shelf", 490, 320, 2, true),
            Part(4, "Rail", 120, 620, 3, true)
        )
        val automatic = CuttingEngine.optimize(stockW, stockH, 3, parts, CuttingOptions(cutOrientationPreference = 0))
        val horizontal = CuttingEngine.optimize(stockW, stockH, 3, parts, CuttingOptions(cutOrientationPreference = 1))
        val vertical = CuttingEngine.optimize(stockW, stockH, 3, parts, CuttingOptions(cutOrientationPreference = 2))

        val automaticPlaced = automatic.sheets.sumOf { it.placements.size }
        val horizontalPlaced = horizontal.sheets.sumOf { it.placements.size }
        val verticalPlaced = vertical.sheets.sumOf { it.placements.size }
        assertTrue(automaticPlaced >= horizontalPlaced)
        assertTrue(automaticPlaced >= verticalPlaced)
        assertEquals(
            parts.sumOf { it.quantity },
            automaticPlaced + automatic.unplaced.sumOf { it.quantity }
        )
    }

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

    @Test fun inventoryChoiceFitsMorePartsBeforeApplyingFewestCutsPriority() {
        val inventory = listOf(
            StoredOffcut(widthMm = 1000, heightMm = 1000, material = "MDF"),
            StoredOffcut(widthMm = 500, heightMm = 500, material = "MDF")
        )
        val parts = listOf(Part(1, "Shelf", 400, 400, 2, false))
        val result = optimizeFromInventory(
            inventory, parts, 3, true,
            optimizationPriority = 1
        )
        assertEquals(2, result.sheets.sumOf { it.placements.size })
        assertTrue(result.unplaced.isEmpty())
    }

    @Test fun fitAllPartsPriorityPrefersMoreDistinctPanelRowsWhenPlacedCountsTie() {
        val inventory = listOf(
            StoredOffcut(widthMm = 100, heightMm = 100, material = "MDF"),
            StoredOffcut(widthMm = 100, heightMm = 150, material = "MDF")
        )
        val parts = listOf(
            Part(101, "Repeated", 50, 100, 2, false),
            Part(102, "Panel B", 75, 100, 1, false),
            Part(103, "Panel C", 75, 100, 1, false)
        )

        val result = optimizeFromInventory(
            inventory = inventory,
            parts = parts,
            kerfMm = 0,
            onlyOneSheet = true,
            optimizationPriority = 3
        )

        assertEquals(2, result.sheets.single().placements.size)
        assertEquals(150, result.sheets.single().sheetWidth)
        assertEquals(2, result.sheets.single().placements.map { it.part.id }.distinct().size)
        assertEquals(2, result.unplaced.sumOf { it.quantity })
    }

    @Test fun thicknessFilterUsesOnlyStockWithMatchingPanelThickness() {
        val inventory = listOf(
            StoredOffcut(widthMm = 500, heightMm = 500, material = "MDF", thicknessMm = 16),
            StoredOffcut(widthMm = 500, heightMm = 500, material = "MDF", thicknessMm = 18)
        )
        val parts = listOf(
            Part(16, "16 mm shelf", 300, 300, 1, false, thicknessMm = 16),
            Part(18, "18 mm shelf", 300, 300, 1, false, thicknessMm = 18)
        )
        val result = optimizeFromInventory(
            inventory, parts, 3, false,
            considerThickness = true
        )
        assertEquals(2, result.sheets.size)
        assertTrue(result.unplaced.isEmpty())
        result.sheets.forEach { sheet ->
            assertTrue(sheet.placements.all { it.part.thicknessMm == sheet.thicknessMm })
        }
        assertEquals(setOf(16, 18), result.sheets.map { it.thicknessMm }.toSet())
    }

    @Test fun thicknessFilterLeavesPartUnplacedWhenMatchingStockIsUnavailable() {
        val inventory = listOf(StoredOffcut(widthMm = 500, heightMm = 500, material = "MDF", thicknessMm = 16))
        val parts = listOf(Part(1, "18 mm panel", 300, 300, 1, false, thicknessMm = 18))
        val result = optimizeFromInventory(
            inventory, parts, 3, false,
            considerThickness = true
        )
        assertTrue(result.sheets.isEmpty())
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }

    @Test fun identicalPartRowsKeepTheirOwnIdentityWhenOnlyOneFits() {
        val inventory = listOf(StoredOffcut(widthMm = 500, heightMm = 500, material = "MDF"))
        val parts = listOf(
            Part(101, "Shelf", 300, 300, 1, false, label = "A"),
            Part(202, "Shelf", 300, 300, 1, false, label = "B")
        )
        val result = optimizeFromInventory(inventory, parts, 3, true)
        assertEquals(1, result.sheets.sumOf { it.placements.size })
        assertEquals(1, result.unplaced.sumOf { it.quantity })
        assertEquals(202L, result.unplaced.single().id)
    }

    @Test fun materialFilterMatchesPartsToTheCorrectStockType() {
        val inventory = listOf(
            StoredOffcut(widthMm = 500, heightMm = 500, material = "MDF"),
            StoredOffcut(widthMm = 500, heightMm = 500, material = "HDF")
        )
        val parts = listOf(
            Part(1, "MDF shelf", 400, 400, 1, false, material = "MDF"),
            Part(2, "HDF shelf", 300, 300, 1, false, material = "HDF")
        )
        val result = optimizeFromInventory(
            inventory, parts, 3, false,
            considerMaterials = true
        )
        assertEquals(2, result.sheets.size)
        assertTrue(result.unplaced.isEmpty())
        assertEquals(setOf("MDF", "HDF"), result.sheets.map { it.placements.single().part.material }.toSet())
    }

    @Test fun materialFilterLeavesPartsUnplacedWhenNoMatchingStockExists() {
        val inventory = listOf(StoredOffcut(widthMm = 500, heightMm = 500, material = "MDF"))
        val parts = listOf(Part(1, "HDF shelf", 300, 300, 1, false, material = "HDF"))
        val result = optimizeFromInventory(
            inventory, parts, 3, false,
            considerMaterials = true
        )
        assertTrue(result.sheets.isEmpty())
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }

    @Test fun grainFilterMatchesOnlyCompatibleStockOrUnknownGrain() {
        val inventory = listOf(
            StoredOffcut(widthMm = 500, heightMm = 500, grainDirection = "HORIZONTAL"),
            StoredOffcut(widthMm = 500, heightMm = 500, grainDirection = "UNKNOWN")
        )
        val parts = listOf(Part(1, "Vertical grain part", 300, 300, 2, false, grainDirection = "VERTICAL"))
        val result = optimizeFromInventory(
            inventory, parts, 3, false,
            considerGrainDirection = true
        )
        assertEquals(1, result.sheets.size)
        assertEquals(1, result.sheets.single().placements.size)
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }

    @Test fun explicitNoBandOnEveryEdgeOverridesGlobalBandingDefault() {
        val part = Part(
            1, "No band", 500, 300, 1, false,
            edgeBandingConfigured = true
        )
        val totals = bandingLengthsByType(listOf(part), "ALL_EDGES")
        assertTrue(totals.isEmpty())
    }

    @Test fun rectangularInventoryUsesLengthOnHorizontalAxisAndKeepsGrainLockedPanelsUnrotated() {
        // The inventory table stores Width in widthMm and Length in heightMm.
        // The cutting engine's horizontal X axis must therefore receive heightMm (Length).
        val stock = StoredOffcut(
            widthMm = 2070,
            heightMm = 2800,
            material = "MDF",
            grainDirection = "HORIZONTAL"
        )
        val panel = Part(
            id = 501,
            name = "Long grain panel",
            width = 2500,
            height = 1800,
            quantity = 1,
            canRotate = true,
            grainDirection = "HORIZONTAL"
        )

        val result = optimizeFromInventory(
            inventory = listOf(stock),
            parts = listOf(panel),
            kerfMm = 3,
            onlyOneSheet = false,
            considerGrainDirection = true
        )

        assertEquals(1, result.sheets.size)
        assertTrue(result.unplaced.isEmpty())
        val sheet = result.sheets.single()
        assertEquals(2800, sheet.sheetWidth)
        assertEquals(2070, sheet.sheetHeight)
        val placement = sheet.placements.single()
        assertEquals(2500, placement.width)
        assertEquals(1800, placement.height)
        assertTrue(!placement.rotated)
    }

    @Test fun savedRectangularOffcutCanBeReusedWithItsOriginalLengthWidthAxes() {
        val firstRun = optimizeFromInventory(
            inventory = listOf(StoredOffcut(widthMm = 300, heightMm = 1000, material = "MDF")),
            parts = listOf(Part(601, "First cut", 300, 300, 1, false)),
            kerfMm = 3,
            onlyOneSheet = true
        )
        val firstSheet = firstRun.sheets.single()
        assertEquals(1000, firstSheet.sheetWidth)
        assertEquals(300, firstSheet.sheetHeight)
        val savedOffcut = firstSheet.offcuts.single().toStoredOffcut()
        assertEquals(300, savedOffcut.widthMm)
        assertEquals(697, savedOffcut.heightMm)

        val secondRun = optimizeFromInventory(
            inventory = listOf(savedOffcut),
            parts = listOf(Part(602, "Second cut", 650, 280, 1, false)),
            kerfMm = 3,
            onlyOneSheet = false
        )
        assertEquals(1, secondRun.sheets.size)
        assertTrue(secondRun.unplaced.isEmpty())
        assertEquals(697, secondRun.sheets.single().sheetWidth)
        assertEquals(300, secondRun.sheets.single().sheetHeight)
        assertEquals(650, secondRun.sheets.single().placements.single().width)
        assertEquals(280, secondRun.sheets.single().placements.single().height)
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
