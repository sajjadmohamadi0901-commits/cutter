package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryLookaheadTest {
    private data class ToyPlan(
        val remaining: Int,
        val sheetsUsed: Int,
        val firstChoice: String,
        val path: String
    )

    /** Test helper: accept cutting-engine axes and store the inverse visible inventory axes. */
    private fun stock(id: String, engineWidth: Int, engineHeight: Int): StoredOffcut =
        StoredOffcut(id = id, widthMm = engineHeight, heightMm = engineWidth)

    @Test
    fun boundedLookaheadCanRejectGreedyFirstSheetAndCompleteTheJob() {
        val chosen = boundedInventoryLookahead(
            initial = ToyPlan(10, 0, "", ""),
            maxDepth = 2,
            beamWidth = 2,
            comparator = compareBy<ToyPlan> { it.remaining }.thenBy { it.sheetsUsed },
            fingerprint = { it.path },
            expand = { plan ->
                when (plan.path) {
                    "" -> listOf(ToyPlan(4, 1, "A", "A"), ToyPlan(5, 1, "B", "B"))
                    "A" -> emptyList()
                    "B" -> listOf(ToyPlan(0, 2, "B", "B>B2"))
                    else -> emptyList()
                }
            }
        )
        assertEquals("B", chosen.firstChoice)
        assertEquals(0, chosen.remaining)
    }

    @Test
    fun boundedLookaheadKeepsTheBestRepresentativeForDuplicateStates() {
        val chosen = boundedInventoryLookahead(
            initial = ToyPlan(10, 0, "", "root"),
            maxDepth = 1,
            beamWidth = 2,
            comparator = compareBy<ToyPlan> { it.remaining }.thenBy { it.sheetsUsed },
            fingerprint = { "same-state" },
            expand = {
                listOf(ToyPlan(6, 1, "worse", "x"), ToyPlan(3, 1, "better", "y"))
            }
        )
        assertEquals("better", chosen.firstChoice)
        assertEquals(3, chosen.remaining)
    }

    @Test
    fun lookaheadDepthAndProgressBudgetAreBounded() {
        assertEquals(3, inventoryLookaheadDepth(false, 3, 10))
        assertEquals(2, inventoryLookaheadDepth(false, 4, 10))
        assertEquals(2, inventoryLookaheadDepth(false, 6, 3))
        assertEquals(1, inventoryLookaheadDepth(false, 3, 1))
        assertEquals(1, inventoryLookaheadDepth(true, 3, 10))
        assertEquals(1, inventoryLookaheadDepth(false, 0, 0))
        assertEquals(1, inventoryLookaheadNodeBudget(1, 3))
        assertEquals(4, inventoryLookaheadNodeBudget(2, 3))
        assertEquals(7, inventoryLookaheadNodeBudget(3, 3))
        assertEquals(9, inventoryLookaheadNodeBudget(3, 4))
    }

    @Test
    fun reservesVersatileStockForThePanelThatNeedsIt() {
        val inventory = listOf(stock("versatile", 200, 100), stock("specialized", 300, 80))
        val panels = listOf(
            Part(1, "Common panel", 200, 80, 1, false),
            Part(2, "Tall panel", 180, 85, 1, false)
        )
        val oneSheet = optimizeFromInventory(inventory, panels, kerfMm = 3, onlyOneSheet = true)
        assertEquals(1, oneSheet.sheets.size)
        assertEquals(1, oneSheet.unplaced.sumOf { it.quantity })

        val complete = optimizeFromInventory(inventory, panels, kerfMm = 3, onlyOneSheet = false)
        assertTrue(complete.unplaced.isEmpty())
        assertEquals(2, complete.sheets.size)
        assertEquals(listOf("specialized", "versatile"), complete.sheets.mapNotNull { it.sourceStockId })
        assertEquals(listOf(300, 200), complete.sheets.map { it.sheetWidth })
    }

    @Test
    fun fillsEarlierSheetsAndLeavesReusableRemainderOnTheFinalSheet() {
        val inventory = (1..3).map { index -> stock("board-$index", 2800, 2070) }
        val panels = listOf(Part(1701, "Full-length half-width panel", 1397, 2070, 5, false))
        val result = optimizeFromInventory(
            inventory = inventory,
            parts = panels,
            kerfMm = 3,
            onlyOneSheet = false,
            optimizationPriority = 0
        )
        assertTrue(result.unplaced.isEmpty())
        assertEquals(5, result.sheets.sumOf { it.placements.size })
        assertEquals(listOf(2, 2, 1), result.sheets.map { it.placements.size })
        assertEquals(listOf("board-1", "board-2", "board-3"), result.sheets.mapNotNull { it.sourceStockId })
        assertEquals(listOf(2800, 2800, 2800), result.sheets.map { it.sheetWidth })
        assertEquals(1, result.sheets.last().offcuts.size)
        assertEquals(1400, result.sheets.last().offcuts.single().width)
        assertEquals(2070, result.sheets.last().offcuts.single().height)
        assertEquals(2_898_000L, result.sheets.last().offcutArea)
        assertTrue(result.sheets.take(2).all { it.offcuts.isEmpty() })
    }

    @Test
    fun threeDifferentStockTypesCanCompleteAThreeSheetJob() {
        val inventory = listOf(
            stock("thin-stock", 283, 90),
            stock("medium-stock", 310, 120),
            stock("wide-stock", 230, 210)
        )
        val parts = listOf(
            Part(11, "Panel A", 279, 80, 1, false),
            Part(12, "Panel B", 300, 110, 1, false),
            Part(13, "Panel C", 220, 200, 1, false)
        )
        val result = optimizeFromInventory(inventory, parts, kerfMm = 3, onlyOneSheet = false)
        assertTrue(result.unplaced.isEmpty())
        assertEquals(3, result.sheets.size)
        assertEquals(setOf("thin-stock", "medium-stock", "wide-stock"), result.sheets.mapNotNull { it.sourceStockId }.toSet())
        assertEquals(setOf(11L, 12L, 13L), result.sheets.flatMap { it.placements }.map { it.part.id }.toSet())
    }

    @Test
    fun partialInventoryReturnsTheBestValidPlanWhenStockCannotFitEverything() {
        val inventory = listOf(stock("limited-a", 500, 500), stock("limited-b", 500, 500))
        val result = optimizeFromInventory(
            inventory = inventory,
            parts = listOf(Part(1810, "Shelf", 400, 400, 3, false)),
            kerfMm = 3,
            onlyOneSheet = false
        )
        assertEquals(2, result.sheets.size)
        assertEquals(2, result.sheets.sumOf { it.placements.size })
        assertEquals(1, result.unplaced.sumOf { it.quantity })
    }

    @Test
    fun thin279By8PanelFitsTheCorrectMixedInventorySheetWithoutRotation() {
        val result = optimizeFromInventory(
            inventory = listOf(
                stock("too-small", 100, 100),
                stock("correct-sheet", 283, 210)
            ),
            parts = listOf(Part(27908, "279 x 8 panel", 279, 8, 1, false)),
            kerfMm = 3,
            onlyOneSheet = false
        )
        assertTrue(result.unplaced.isEmpty())
        assertEquals(1, result.sheets.size)
        assertEquals("correct-sheet", result.sheets.single().sourceStockId)
        assertEquals(279, result.sheets.single().placements.single().width)
        assertEquals(8, result.sheets.single().placements.single().height)
    }

    @Test
    fun identicalStockRowsAreConsumedInStableIdOrderRegardlessOfInputOrder() {
        val panels = listOf(Part(901, "Panel", 200, 50, 1, false))
        val inventory = listOf(stock("stock-z", 300, 100), stock("stock-a", 300, 100))
        val original = optimizeFromInventory(inventory, panels, kerfMm = 3, onlyOneSheet = true)
        val reversed = optimizeFromInventory(inventory.reversed(), panels, kerfMm = 3, onlyOneSheet = true)
        assertEquals("stock-a", original.sheets.single().sourceStockId)
        assertEquals(original.sheets.single(), reversed.sheets.single())
    }

    @Test
    fun inventoryComparatorFillsEarlierSheetsFirstWhenOverallProgressTies() {
        val parts = (1L..10L).map { Part(it, "P" + it, 10, 10, 1, false) }
        fun sheet(index: Int, from: Int, to: Int): SheetResult {
            val placements = (from..to).map { panelIndex ->
                Placement(parts[panelIndex - 1], (panelIndex - from) * 10, 0, 10, 10, false)
            }
            return SheetResult(
                index = index,
                placements = placements,
                sheetWidth = 1000,
                sheetHeight = 1000,
                usedArea = placements.sumOf { it.width.toLong() * it.height },
                cutSteps = emptyList(),
                offcuts = emptyList()
            )
        }
        val frontLoaded = InventorySearchNode(
            remainingParts = emptyList(),
            remainingStockCounts = listOf(0, 0),
            sheets = listOf(sheet(1, 1, 6), sheet(2, 7, 10))
        )
        val balanced = InventorySearchNode(
            remainingParts = emptyList(),
            remainingStockCounts = listOf(0, 0),
            sheets = listOf(sheet(1, 1, 5), sheet(2, 6, 10))
        )
        assertTrue(inventorySearchComparator(0).compare(frontLoaded, balanced) < 0)
    }

    @Test
    fun finalSheetRemnantQualityBreaksOtherwiseEqualInventoryPlans() {
        val panel = Part(1001, "Panel", 700, 1000, 1, false)
        fun node(offcut: Offcut) = InventorySearchNode(
            remainingParts = emptyList(),
            remainingStockCounts = listOf(0),
            sheets = listOf(
                SheetResult(
                    index = 1,
                    placements = listOf(Placement(panel, 0, 0, 700, 1000, false)),
                    sheetWidth = 1000,
                    sheetHeight = 1000,
                    usedArea = 700_000L,
                    cutSteps = emptyList(),
                    offcuts = listOf(offcut)
                )
            )
        )
        val strip = node(Offcut(700, 0, 300, 1000))
        val squarer = node(Offcut(400, 0, 600, 500))
        assertTrue(inventorySearchComparator(0).compare(squarer, strip) < 0)
    }
}
