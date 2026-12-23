package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Repeatable inventory-level benchmark:
 * 100 physical panels, exactly three 280 x 210 cm sheets, 3 mm kerf.
 * Sheet dimensions are stored in millimetres as 2800 x 2100.
 */
class ThreeSheetHundredPartBenchmarkTest {
    @Test
    fun oneHundredPanelsAreOptimizedAgainstExactlyThreeSheets() {
        val csv = requireNotNull(javaClass.getResourceAsStream("/benchmark100parts.csv")) {
            "Missing 100-panel benchmark CSV."
        }.bufferedReader().use { it.readText() }
        val rows = CsvExchange.decode(csv)
        assertTrue("Benchmark CSV must contain 100 panel rows.", rows.size > 1)
        assertEquals(listOf("Length", "Width", "Quantity"), rows.first().take(3))

        val parts = rows.drop(1).mapIndexed { index, row ->
            val length = row[0].toInt()
            val width = row[1].toInt()
            val quantity = row[2].toInt()
            assertTrue(length > 0 && width > 0 && quantity > 0)
            Part(
                id = index + 1L,
                name = "Benchmark-" + (index + 1),
                width = length,
                height = width,
                quantity = quantity,
                canRotate = true
            )
        }
        assertEquals("The fixture must contain exactly 100 physical panels.", 100, parts.sumOf { it.quantity })

        // Inventory table stores Width first and Length second. StockGeometry
        // maps these to the cutting engine's 2800 x 2100 mm axes.
        val inventory = (1..3).map { index ->
            StoredOffcut(
                id = "benchmark-stock-" + index,
                widthMm = 2100,
                heightMm = 2800,
                material = "MDF",
                thicknessMm = 16,
                grainDirection = "UNKNOWN",
                enabled = true,
                label = "280 x 210 cm benchmark sheet " + index
            )
        }
        assertEquals(3, inventory.size)

        val startedAt = System.nanoTime()
        val result = optimizeFromInventory(
            inventory = inventory,
            parts = parts,
            kerfMm = 3,
            onlyOneSheet = false,
            optimizationPriority = 0,
            cuttingOptions = CuttingOptions(
                cutOrientationPreference = 0,
                optimizationPriority = 0
            )
        )
        val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000L
        val placed = result.sheets.sumOf { it.placements.size }
        val unplaced = result.unplaced.sumOf { it.quantity }

        assertTrue("The optimizer must not consume more than the three available sheets.", result.sheets.size <= 3)
        assertTrue("At least one panel must fit on the available stock.", placed > 0)
        assertEquals("Every one of the 100 physical panels must be placed or reported unplaced.", 100, placed + unplaced)
        assertTrue("Every consumed sheet must be 2800 x 2100 mm.", result.sheets.all {
            it.sheetWidth == 2800 && it.sheetHeight == 2100
        })
        assertTrue("Each used inventory record must have a source ID.", result.sheets.all {
            !it.sourceStockId.isNullOrBlank()
        })
        assertEquals(
            "A physical stock sheet must not be consumed twice.",
            result.sheets.size,
            result.sheets.mapNotNull { it.sourceStockId }.distinct().size
        )
        validateGeometry(result)

        println(
            "MDFCUT_100_PART_3_SHEET_BENCHMARK panels=100 placed=" + placed +
                " unplaced=" + unplaced + " sheets=" + result.sheets.size +
                " stock=2800x2100mm quantity=3 kerf=3mm" +
                " cuts=" + totalCutCount(result) +
                " cutLengthMm=" + "%.0f".format(java.util.Locale.US, totalCutLengthMm(result)) +
                " unusedStockArea=" + totalUnusedStockArea(result) +
                " wasteArea=" + result.wasteArea +
                " elapsedMs=" + elapsedMillis
        )
    }

    @Test
    fun oneHundredPanelsAreComparedAgainstTenSheetsLikeThePublicReference() {
        val parts = referenceParts()
        assertEquals("The public reference fixture must contain 100 physical panels.", 100,
            parts.sumOf { it.quantity })

        val inventory = referenceInventory(quantity = 10)
        val startedAt = System.nanoTime()
        val result = optimizeFromInventory(
            inventory = inventory,
            parts = parts,
            kerfMm = 3,
            onlyOneSheet = false,
            optimizationPriority = 0,
            cuttingOptions = CuttingOptions(
                cutOrientationPreference = 0,
                optimizationPriority = 0
            ),
            considerMaterials = false,
            considerGrainDirection = false,
            considerThickness = false
        )
        val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000L
        val placed = result.sheets.sumOf { it.placements.size }
        val unplaced = result.unplaced.sumOf { it.quantity }

        assertEquals("All 100 reference panels must be placed with ten 2800 x 2100 mm sheets.",
            100, placed)
        assertEquals(0, unplaced)
        assertTrue("No more than ten physical stock sheets may be consumed.", result.sheets.size <= 10)
        assertEquals(result.sheets.size,
            result.sheets.mapNotNull { it.sourceStockId }.distinct().size)
        assertTrue(result.sheets.all { it.sheetWidth == 2800 && it.sheetHeight == 2100 })
        validateGeometry(result)

        // The public app's five-run probe changes only input row order. MDFCut must
        // keep its physical result independent of that ordering for the same panels.
        val reversed = optimizeFromInventory(
            inventory = referenceInventory(quantity = 10),
            parts = parts.reversed(),
            kerfMm = 3,
            onlyOneSheet = false,
            optimizationPriority = 0,
            cuttingOptions = CuttingOptions(
                cutOrientationPreference = 0,
                optimizationPriority = 0
            ),
            considerMaterials = false,
            considerGrainDirection = false,
            considerThickness = false
        )
        assertEquals("The same physical panels must produce the same layout when rows are reversed.",
            layoutSignature(result), layoutSignature(reversed))
        assertEquals(totalCutCount(result), totalCutCount(reversed))
        assertEquals(totalCutLengthMm(result), totalCutLengthMm(reversed), 0.0)

        println(
            "MDFCUT_100_PART_10_SHEET_REFERENCE_BENCHMARK panels=100 placed=" + placed +
                " unplaced=" + unplaced + " sheets=" + result.sheets.size +
                " stock=2800x2100mm quantity=10 kerf=3mm" +
                " cuts=" + totalCutCount(result) +
                " cutLengthMm=" + "%.0f".format(java.util.Locale.US, totalCutLengthMm(result)) +
                " unusedStockAreaMm2=" + totalUnusedStockArea(result) +
                " wasteAreaMm2=" + result.wasteArea +
                " reusableOffcutAreaMm2=" + result.reusableOffcutArea +
                " elapsedMs=" + elapsedMillis
        )
    }

    private fun referenceParts(): List<Part> {
        val csv = requireNotNull(javaClass.getResourceAsStream("/benchmark100parts.csv")) {
            "Missing 100-panel public-reference CSV."
        }.bufferedReader().use { it.readText() }
        return CsvExchange.decode(csv).drop(1).map { row ->
            val length = row[0].toInt()
            val width = row[1].toInt()
            Part(
                id = length.toLong() * 1_000L + width,
                name = "Reference-" + length + "x" + width,
                width = length,
                height = width,
                quantity = row[2].toInt(),
                canRotate = true
            )
        }
    }

    private fun referenceInventory(quantity: Int): List<StoredOffcut> =
        (1..quantity).map { index ->
            StoredOffcut(
                id = "public-reference-stock-" + index,
                widthMm = 2100,
                heightMm = 2800,
                material = "MDF",
                thicknessMm = 16,
                grainDirection = "UNKNOWN",
                enabled = true,
                label = "280 x 210 cm public-reference sheet " + index
            )
        }

    private fun layoutSignature(result: CuttingResult): List<String> =
        result.sheets.map { sheet ->
            sheet.placements.map { placement ->
                listOf(
                    placement.part.id.toString(),
                    placement.x.toString(),
                    placement.y.toString(),
                    placement.width.toString(),
                    placement.height.toString(),
                    placement.rotated.toString()
                ).joinToString(",")
            }.sorted().joinToString(";")
        }

    private fun validateGeometry(result: CuttingResult) {
        result.sheets.forEach { sheet ->
            sheet.placements.forEachIndexed { index, placement ->
                assertTrue(placement.x >= 0 && placement.y >= 0)
                assertTrue(placement.x + placement.width <= sheet.sheetWidth)
                assertTrue(placement.y + placement.height <= sheet.sheetHeight)
                for (otherIndex in 0 until index) {
                    val other = sheet.placements[otherIndex]
                    val overlaps = placement.x < other.x + other.width &&
                        placement.x + placement.width > other.x &&
                        placement.y < other.y + other.height &&
                        placement.y + placement.height > other.y
                    assertFalse("Panels must not overlap on sheet " + sheet.index, overlaps)
                }
            }
            sheet.offcuts.forEach { offcut ->
                assertTrue(offcut.x >= 0 && offcut.y >= 0 && offcut.width > 0 && offcut.height > 0)
                assertTrue(offcut.x + offcut.width <= sheet.sheetWidth)
                assertTrue(offcut.y + offcut.height <= sheet.sheetHeight)
                sheet.placements.forEach { placement ->
                    val overlaps = offcut.x < placement.x + placement.width &&
                        offcut.x + offcut.width > placement.x &&
                        offcut.y < placement.y + placement.height &&
                        offcut.y + offcut.height > placement.y
                    assertFalse("Offcuts must not overlap panels on sheet " + sheet.index, overlaps)
                }
            }
        }
    }
}
