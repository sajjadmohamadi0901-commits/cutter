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

    @Test
    fun lookaheadCanRejectTheGreedyFirstSheetToCompleteTheWholeJob() {
        val initial = ToyPlan(remaining = 10, sheetsUsed = 0, firstChoice = "", path = "")
        val greedyFirstStep = listOf(
            ToyPlan(remaining = 4, sheetsUsed = 1, firstChoice = "A", path = "A"),
            ToyPlan(remaining = 5, sheetsUsed = 1, firstChoice = "B", path = "B")
        )
        assertEquals("A", greedyFirstStep.minWith(compareBy<ToyPlan> { it.remaining }).firstChoice)

        val chosen = boundedInventoryLookahead(
            initial = initial,
            maxDepth = 2,
            beamWidth = 2,
            comparator = compareBy<ToyPlan> { it.remaining }.thenBy { it.sheetsUsed },
            fingerprint = { it.path },
            expand = { plan ->
                when (plan.path) {
                    "" -> greedyFirstStep
                    "A" -> emptyList()
                    "B" -> listOf(
                        ToyPlan(remaining = 0, sheetsUsed = 2, firstChoice = "B", path = "B>B2")
                    )
                    else -> emptyList()
                }
            }
        )

        assertEquals("B", chosen.firstChoice)
        assertEquals(0, chosen.remaining)
        assertEquals("B>B2", chosen.path)
    }

    @Test
    fun lookaheadKeepsTheBestRepresentativeForDuplicateStates() {
        val initial = ToyPlan(remaining = 10, sheetsUsed = 0, firstChoice = "", path = "root")
        val chosen = boundedInventoryLookahead(
            initial = initial,
            maxDepth = 1,
            beamWidth = 2,
            comparator = compareBy<ToyPlan> { it.remaining }.thenBy { it.sheetsUsed },
            fingerprint = { "same-state" },
            expand = {
                listOf(
                    ToyPlan(remaining = 6, sheetsUsed = 1, firstChoice = "worse", path = "x"),
                    ToyPlan(remaining = 3, sheetsUsed = 1, firstChoice = "better", path = "y")
                )
            }
        )

        assertEquals("better", chosen.firstChoice)
        assertEquals(3, chosen.remaining)
    }

    @Test
    fun inventoryComparatorFillsEarlierSheetsFirstWhenOverallProgressTies() {
        val parts = (1L..10L).map { Part(it, "P$it", 10, 10, 1, false) }
        fun sheet(index: Int, from: Int, to: Int): SheetResult {
            val placements = (from..to).map { partIndex ->
                val part = parts[partIndex - 1]
                Placement(part, (partIndex - from) * 10, 0, 10, 10, false)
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
        val evenlyLoaded = InventorySearchNode(
            remainingParts = emptyList(),
            remainingStockCounts = listOf(0, 0),
            sheets = listOf(sheet(1, 1, 5), sheet(2, 6, 10))
        )

        assertTrue(inventorySearchComparator(0).compare(frontLoaded, evenlyLoaded) < 0)
    }

    @Test
    fun thin279By8PanelIsFoundInTheCorrectMixedInventorySheet() {
        val result = optimizeFromInventory(
            inventory = listOf(
                StoredOffcut(id = "too-small", widthMm = 100, heightMm = 100),
                StoredOffcut(id = "correct-sheet", widthMm = 283, heightMm = 210)
            ),
            parts = listOf(Part(279, "Thin panel", 279, 8, 1, true)),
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
    fun lookaheadReservesVersatileStockForThePanelThatNeedsIt() {
        val stock = listOf(
            StoredOffcut(id = "versatile", widthMm = 200, heightMm = 100),
            StoredOffcut(id = "specialized", widthMm = 300, heightMm = 80)
        )
        val panels = listOf(
            Part(1, "Common panel", 200, 80, 1, false),
            Part(2, "Tall panel", 180, 85, 1, false)
        )

        val greedy = optimizeFromInventory(
            inventory = stock,
            parts = panels,
            kerfMm = 3,
            onlyOneSheet = true
        )
        assertEquals("versatile", greedy.sheets.single().sourceStockId)
        assertEquals(1, greedy.unplaced.sumOf { it.quantity })

        val planned = optimizeFromInventory(
            inventory = stock,
            parts = panels,
            kerfMm = 3,
            onlyOneSheet = false
        )

        assertTrue(planned.unplaced.isEmpty())
        assertEquals(2, planned.sheets.size)
        assertEquals("specialized", planned.sheets[0].sourceStockId)
        assertEquals("versatile", planned.sheets[1].sourceStockId)
        assertEquals(1L, planned.sheets[0].placements.single().part.id)
        assertEquals(2L, planned.sheets[1].placements.single().part.id)
    }

    @Test
    fun inventoryLookaheadUsesThreeSheetsForSmallMixedInventories() {
        assertEquals(3, inventoryLookaheadDepth(false, 3, 10))
        assertEquals(2, inventoryLookaheadDepth(false, 4, 10))
        assertEquals(2, inventoryLookaheadDepth(false, 6, 3))
        assertEquals(2, inventoryLookaheadDepth(false, 12, 2))
        assertEquals(1, inventoryLookaheadDepth(false, 3, 1))
        assertEquals(1, inventoryLookaheadDepth(true, 3, 10))
        assertEquals(1, inventoryLookaheadDepth(false, 0, 0))
    }

    @Test
    fun optimizerUsesThreeDistinctStockSheetsToPlaceAllThreePanels() {
        val result = optimizeFromInventory(
            inventory = listOf(
                StoredOffcut(id = "stock-a", widthMm = 283, heightMm = 90),
                StoredOffcut(id = "stock-b", widthMm = 310, heightMm = 120),
                StoredOffcut(id = "stock-c", widthMm = 230, heightMm = 210)
            ),
            parts = listOf(
                Part(11, "Panel A", 279, 80, 1, false),
                Part(12, "Panel B", 300, 110, 1, false),
                Part(13, "Panel C", 220, 200, 1, false)
            ),
            kerfMm = 3,
            onlyOneSheet = false
        )

        assertTrue(result.unplaced.isEmpty())
        assertEquals(3, result.sheets.size)
        assertEquals(setOf("stock-a", "stock-b", "stock-c"), result.sheets.mapNotNull { it.sourceStockId }.toSet())
        assertEquals(setOf(11L, 12L, 13L), result.sheets.flatMap { sheet ->
            sheet.placements.map { it.part.id }
        }.toSet())
        assertEquals(3, result.sheets.sumOf { it.placements.size })
    }

    @Test
    fun threeSheetLookaheadFindsACompletionBeyondTheBestTwoSheetPrefix() {
        val initial = ToyPlan(remaining = 3, sheetsUsed = 0, firstChoice = "", path = "")
        val chosen = boundedInventoryLookahead(
            initial = initial,
            maxDepth = 3,
            beamWidth = 2,
            comparator = compareBy<ToyPlan> { it.remaining }.thenBy { it.sheetsUsed },
            fingerprint = { it.path },
            expand = { plan ->
                when (plan.path) {
                    "" -> listOf(
                        ToyPlan(remaining = 2, sheetsUsed = 1, firstChoice = "A", path = "A"),
                        ToyPlan(remaining = 2, sheetsUsed = 1, firstChoice = "B", path = "B")
                    )
                    "A" -> listOf(
                        ToyPlan(remaining = 1, sheetsUsed = 2, firstChoice = "A", path = "A>A2")
                    )
                    "B" -> listOf(
                        ToyPlan(remaining = 1, sheetsUsed = 2, firstChoice = "B", path = "B>B2")
                    )
                    "A>A2" -> emptyList()
                    "B>B2" -> listOf(
                        ToyPlan(remaining = 0, sheetsUsed = 3, firstChoice = "B", path = "B>B2>B3")
                    )
                    else -> emptyList()
                }
            }
        )

        assertEquals("B", chosen.firstChoice)
        assertEquals(0, chosen.remaining)
        assertEquals("B>B2>B3", chosen.path)
    }

    @Test
    fun identicalStockRowsAreConsumedInStableIdOrderRegardlessOfInputOrder() {
        val parts = listOf(Part(901, "Panel", 200, 50, 1, false))
        val stock = listOf(
            StoredOffcut(id = "stock-z", widthMm = 300, heightMm = 100),
            StoredOffcut(id = "stock-a", widthMm = 300, heightMm = 100)
        )

        val originalOrder = optimizeFromInventory(stock, parts, kerfMm = 3, onlyOneSheet = true)
        val reversedOrder = optimizeFromInventory(stock.reversed(), parts, kerfMm = 3, onlyOneSheet = true)

        assertEquals("stock-a", originalOrder.sheets.single().sourceStockId)
        assertEquals(originalOrder.sheets.single(), reversedOrder.sheets.single())
    }

    @Test
    fun inventorySearchProgressBudgetMatchesExpandedBeamFrontier() {
        assertEquals(1, inventoryLookaheadNodeBudget(1, 3))
        assertEquals(4, inventoryLookaheadNodeBudget(2, 3))
        assertEquals(7, inventoryLookaheadNodeBudget(3, 3))
        assertEquals(9, inventoryLookaheadNodeBudget(3, 4))
    }
}
