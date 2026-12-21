package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Small, discriminating datasets for black-box comparison with the public
 * CutList Optimizer UI. These tests establish MDFCut's repeatable baseline;
 * they do not claim to reveal the other application's private implementation.
 */
class CutListOptimizerReferenceProbeTest {
    private val probeFiles = listOf(
        "01_order_original.csv",
        "02_order_reversed.csv",
        "03_kerf_boundary.csv",
        "04_rotation_choices.csv",
        "05_offcut_shapes.csv",
        "06_grouped_quantities.csv",
        "07_expanded_quantities.csv",
        "08_mixed_aspect.csv"
    )

    private fun readParts(fileName: String): List<Part> {
        val csv = requireNotNull(javaClass.getResourceAsStream("/reference-probes/$fileName")) {
            "Missing reference probe dataset: $fileName"
        }.bufferedReader().use { it.readText() }
        val rows = CsvExchange.decode(csv)
        assertTrue("Probe CSV must include a header and at least one panel.", rows.size > 1)
        assertEquals(listOf("Length", "Width", "Quantity"), rows.first().take(3))

        // Expand quantity into physical pieces, but give equal dimensions stable names
        // and IDs regardless of row position. This makes row-order and grouped-quantity
        // experiments genuinely comparable rather than comparing generated row IDs.
        val nextOrdinalByDimensions = mutableMapOf<Pair<Int, Int>, Int>()
        return rows.drop(1).flatMap { row ->
            val width = row[0].toInt()
            val height = row[1].toInt()
            val quantity = row[2].toInt()
            assertTrue(width > 0 && height > 0 && quantity > 0)
            List(quantity) {
                val key = width to height
                val ordinal = nextOrdinalByDimensions[key] ?: 0
                nextOrdinalByDimensions[key] = ordinal + 1
                val stableId = (width.toLong() * 1_000_003L + height.toLong()) * 10_000L + ordinal
                Part(
                    id = stableId,
                    name = "P-${width}x$height",
                    width = width,
                    height = height,
                    quantity = 1,
                    canRotate = true
                )
            }
        }
    }

    private fun optimizeProbe(fileName: String): CuttingResult {
        val parts = readParts(fileName)
        val result = CuttingEngine.optimize(
            stockW = 1000,
            stockH = 800,
            kerf = 3,
            input = parts,
            options = CuttingOptions(
                cutOrientationPreference = 0,
                optimizationPriority = 0
            ),
            maxSheets = 5
        )
        val placed = result.sheets.sumOf { it.placements.size }
        val unplaced = result.unplaced.sumOf { it.quantity }
        assertEquals("No physical panel may disappear in $fileName", parts.size, placed + unplaced)
        validateGeometry(result)
        val cutLength = totalCutLengthMm(result)
        println(
            "MDFCUT_REFERENCE_PROBE file=$fileName panels=${parts.size}" +
                " placed=$placed unplaced=$unplaced sheets=${result.sheets.size}" +
                " cuts=${totalCutCount(result)} cutLengthMm=${"%.0f".format(java.util.Locale.US, cutLength)}" +
                " wasteArea=${result.wasteArea} reusableOffcutArea=${result.reusableOffcutArea}" +
                " layout=${geometrySignature(result)}"
        )
        return result
    }

    private fun geometrySignature(result: CuttingResult): String =
        result.sheets.map { sheet ->
            sheet.placements.map { placement ->
                "${placement.x},${placement.y},${placement.width},${placement.height},${placement.rotated}"
            }.sorted().joinToString(";")
        }.sorted().joinToString("||")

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
                    assertFalse("Panels must not overlap on sheet ${sheet.index}", overlaps)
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
                    assertFalse("Offcuts must not overlap panels on sheet ${sheet.index}", overlaps)
                }
            }
        }
    }

    @Test
    fun allReferenceProbeDatasetsProduceRepeatableAndGeometricallyValidPlans() {
        probeFiles.forEach { fileName ->
            val first = optimizeProbe(fileName)
            val second = optimizeProbe(fileName)
            assertEquals(
                "The same probe must produce the same physical layout: $fileName",
                geometrySignature(first),
                geometrySignature(second)
            )
        }
    }

    @Test
    fun reversingRowsDoesNotChangeThePhysicalLayout() {
        val original = optimizeProbe("01_order_original.csv")
        val reversed = optimizeProbe("02_order_reversed.csv")
        assertEquals(geometrySignature(original), geometrySignature(reversed))
    }

    @Test
    fun groupedAndExpandedQuantitiesDescribeTheSamePhysicalPanels() {
        val grouped = optimizeProbe("06_grouped_quantities.csv")
        val expanded = optimizeProbe("07_expanded_quantities.csv")
        assertEquals(geometrySignature(grouped), geometrySignature(expanded))
        assertEquals(grouped.sheets.size, expanded.sheets.size)
        assertEquals(totalCutCount(grouped), totalCutCount(expanded))
        assertEquals(totalCutLengthMm(grouped), totalCutLengthMm(expanded), 0.001)
    }
}
