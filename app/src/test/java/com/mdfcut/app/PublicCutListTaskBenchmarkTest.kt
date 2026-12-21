package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Captured public black-box reference case:
 * https://www.cutlistoptimizer.com/?taskId=20260916140821530
 *
 * The public page identifies its web build as 1.13.10. Its published result is
 * retained as a comparison fingerprint, not as evidence of the private source code.
 */
class PublicCutListTaskBenchmarkTest {
    @Test
    fun publiclySharedEightPanelTaskProducesACompleteInventoryPlan() {
        val inventory = buildList {
            val stockSizes = listOf(
                3000 to 1000,
                2000 to 1000,
                3000 to 1200,
                2000 to 1200
            )
            stockSizes.forEachIndexed { sizeIndex, (width, height) ->
                repeat(10) { quantityIndex ->
                    add(
                        StoredOffcut(
                            id = "public-task-stock-$sizeIndex-$quantityIndex",
                            widthMm = width,
                            heightMm = height,
                            material = "MDF",
                            thicknessMm = 16,
                            grainDirection = "UNKNOWN"
                        )
                    )
                }
            }
        }

        val parts = listOf(
            Part(id = 1L, name = "320x3000", width = 3000, height = 320, quantity = 2),
            Part(id = 2L, name = "320x700", width = 700, height = 320, quantity = 2),
            Part(id = 3L, name = "600x3000", width = 3000, height = 600, quantity = 3),
            Part(id = 4L, name = "600x2000", width = 2000, height = 600, quantity = 1)
        )

        val result = optimizeFromInventory(
            inventory = inventory,
            parts = parts,
            kerfMm = 0,
            onlyOneSheet = false,
            optimizationPriority = 0
        )

        val placedCount = result.sheets.sumOf { sheet -> sheet.placements.size }
        val unplacedCount = result.unplaced.sumOf { it.quantity }
        assertEquals("No panel may disappear in the public reference task.", 8, placedCount + unplacedCount)
        assertEquals("All eight panels fit in the public reference stock inventory.", 0, unplacedCount)
        assertEquals("MDFCUT must not use more sheets than the public reference.", 3, result.sheets.size)
        assertEquals("MDFCUT must not need more cuts than the public reference.", 9, totalCutCount(result))
        assertEquals(8_968_000L, result.usedArea)
        assertEquals(1_232_000L, result.totalArea - result.usedArea)
        assertTrue(
            "Saw travel must not exceed the public reference's 14960 mm.",
            totalCutLengthMm(result) <= 14_960.0
        )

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
                    assertTrue("Panels must not overlap.", !overlaps)
                }
            }
        }

        val sheetSizes = result.sheets.joinToString(",") { "${it.sheetWidth}x${it.sheetHeight}" }
        val cutLength = totalCutLengthMm(result)
        println(
            "PUBLIC_CUTLIST_TASK_20260916140821530 " +
                "referenceSheets=3 referenceCuts=9 referenceCutLengthMm=14960 " +
                "referencePanelAreaMm2=8968000 referenceOffcutAreaMm2=1232000 " +
                "mdfcutSheets=${result.sheets.size} mdfcutSheetSizes=$sheetSizes " +
                "mdfcutPlaced=$placedCount mdfcutCuts=${totalCutCount(result)} " +
                "mdfcutCutLengthMm=${"%.0f".format(java.util.Locale.US, cutLength)} " +
                "mdfcutPanelAreaMm2=${result.usedArea} " +
                "mdfcutUnusedStockAreaMm2=${result.totalArea - result.usedArea}"
        )
    }
}
