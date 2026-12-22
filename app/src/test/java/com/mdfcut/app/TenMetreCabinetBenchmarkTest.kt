package com.mdfcut.app

import java.security.MessageDigest
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Workshop-style carcass benchmarks for three separate 10,000 mm runs:
 * base cabinets, upper cabinets and a 10,000 mm wardrobe run.
 *
 * All panels are 18 mm MDF. Stock: 20 sheets, each 2800 x 2100 mm.
 * Kerf: 3 mm. Rotation allowed, grain/material/thickness matching off.
 *
 * This is a declared comparison model, not a final manufacturing drawing:
 * backs, doors, drawer fronts, plinths, legs, countertop and hardware are excluded.
 */
class TenMetreCabinetBenchmarkTest {
    private data class Job(
        val key: String,
        val resource: String,
        val expectedPanels: Int
    )

    private val jobs = listOf(
        Job("base-10m", "/cabinet-10m-base.csv", 70),
        Job("upper-10m", "/cabinet-10m-upper.csv", 70),
        Job("wardrobe-10m", "/cabinet-10m-wardrobe.csv", 90)
    )

    @Test
    fun tenMetresBaseCabinets() { runJob(jobs[0]) }

    @Test
    fun tenMetresUpperCabinets() { runJob(jobs[1]) }

    @Test
    fun tenMetresWardrobe() { runJob(jobs[2]) }

    @Test
    fun reversingPartRowsDoesNotChangeAnyOfTheThreePlans() {
        jobs.forEach { job ->
            val original = runJob(job, reverseRows = false)
            val reversed = runJob(job, reverseRows = true)
            assertEquals(job.key + " must not depend on CSV row order", original, reversed)
        }
    }

    @Test
    fun compareEveryOptimizationPriorityAndCutOrientationForCabinetJobs() {
        jobs.forEach { job ->
            val csv = requireNotNull(javaClass.getResourceAsStream(job.resource)) {
                "Missing cabinet benchmark: " + job.resource
            }.bufferedReader().use { it.readText() }
            val rows = CsvExchange.decode(csv).drop(1)
            val parts = rows.map { row ->
                val length = row[0].toInt()
                val width = row[1].toInt()
                Part(
                    id = length.toLong() * 1_000_000L + width,
                    name = job.key + "-" + length + "x" + width,
                    width = length,
                    height = width,
                    quantity = row[2].toInt(),
                    canRotate = true,
                    material = "MDF",
                    thicknessMm = 18
                )
            }
            val stock = (1..20).map { index ->
                StoredOffcut(
                    id = job.key + "-strategy-stock-" + index,
                    widthMm = 2100,
                    heightMm = 2800,
                    material = "MDF",
                    thicknessMm = 18,
                    grainDirection = "UNKNOWN",
                    label = "280 x 210 cm"
                )
            }

            val results = mutableListOf<Pair<String, CuttingResult>>()
            for (priority in 0..3) {
                for (orientation in 0..2) {
                    val key = "priority=" + priority + ",orientation=" + orientation + ",rotate=true"
                    val result = optimizeFromInventory(
                        inventory = stock.map { it.copy(id = job.key + "-" + key + "-" + it.id) },
                        parts = parts,
                        kerfMm = 3,
                        onlyOneSheet = false,
                        optimizationPriority = priority,
                        cuttingOptions = CuttingOptions(
                            cutOrientationPreference = orientation,
                            optimizationPriority = priority
                        ),
                        considerMaterials = false,
                        considerGrainDirection = false,
                        considerThickness = false
                    )
                    assertEquals(job.key + " " + key + " physical panel accounting", job.expectedPanels,
                        result.sheets.sumOf { it.placements.size } + result.unplaced.sumOf { it.quantity })
                    assertTrue(job.key + " " + key + " cannot consume more than 20 sheets", result.sheets.size <= 20)
                    validateGeometry(job.key + " " + key, result)
                    results += key to result
                    println(
                        "MDFCUT_CABINET_STRATEGY job=" + job.key +
                            " " + key +
                            " sheets=" + result.sheets.size +
                            " panels=" + result.sheets.sumOf { it.placements.size } +
                            " unplaced=" + result.unplaced.sumOf { it.quantity } +
                            " cuts=" + totalCutCount(result) +
                            " cutLengthMm=" + "%.0f".format(Locale.US, totalCutLengthMm(result)) +
                            " unusedStockAreaMm2=" + totalUnusedStockArea(result) +
                            " wasteAreaMm2=" + result.wasteArea
                    )
                }
            }

            val noRotation = optimizeFromInventory(
                inventory = stock.map { it.copy(id = job.key + "-no-rotation-" + it.id) },
                parts = parts.map { it.copy(canRotate = false) },
                kerfMm = 3,
                onlyOneSheet = false,
                optimizationPriority = 0,
                cuttingOptions = CuttingOptions(cutOrientationPreference = 0, optimizationPriority = 0),
                considerMaterials = false,
                considerGrainDirection = false,
                considerThickness = false
            )
            assertEquals(job.expectedPanels,
                noRotation.sheets.sumOf { it.placements.size } + noRotation.unplaced.sumOf { it.quantity })
            assertTrue(job.key + " no-rotation strategy cannot consume more than 20 sheets", noRotation.sheets.size <= 20)
            validateGeometry(job.key + " no rotation", noRotation)
            println(
                "MDFCUT_CABINET_STRATEGY job=" + job.key +
                    " priority=0,orientation=0,rotate=false" +
                    " sheets=" + noRotation.sheets.size +
                    " panels=" + noRotation.sheets.sumOf { it.placements.size } +
                    " unplaced=" + noRotation.unplaced.sumOf { it.quantity } +
                    " cuts=" + totalCutCount(noRotation) +
                    " cutLengthMm=" + "%.0f".format(Locale.US, totalCutLengthMm(noRotation)) +
                    " unusedStockAreaMm2=" + totalUnusedStockArea(noRotation) +
                    " wasteAreaMm2=" + noRotation.wasteArea
            )

            val minimizeRotationPreference = optimizeFromInventory(
                inventory = stock.map { it.copy(id = job.key + "-minimize-rotation-" + it.id) },
                parts = parts,
                kerfMm = 3,
                onlyOneSheet = false,
                optimizationPriority = 0,
                cuttingOptions = CuttingOptions(
                    cutOrientationPreference = 0,
                    optimizationPriority = 0,
                    minimizeRotations = true
                ),
                considerMaterials = false,
                considerGrainDirection = false,
                considerThickness = false
            )
            assertEquals(job.expectedPanels,
                minimizeRotationPreference.sheets.sumOf { it.placements.size } +
                    minimizeRotationPreference.unplaced.sumOf { it.quantity })
            assertTrue(job.key + " minimize-rotation preference cannot consume more than 20 sheets",
                minimizeRotationPreference.sheets.size <= 20)
            validateGeometry(job.key + " minimize rotations", minimizeRotationPreference)
            val minimizeRotationKey = "priority=0,orientation=0,minimizeRotations=true"
            results += minimizeRotationKey to minimizeRotationPreference
            println(
                "MDFCUT_CABINET_STRATEGY job=" + job.key +
                    " " + minimizeRotationKey +
                    " sheets=" + minimizeRotationPreference.sheets.size +
                    " panels=" + minimizeRotationPreference.sheets.sumOf { it.placements.size } +
                    " unplaced=" + minimizeRotationPreference.unplaced.sumOf { it.quantity } +
                    " cuts=" + totalCutCount(minimizeRotationPreference) +
                    " cutLengthMm=" + "%.0f".format(Locale.US, totalCutLengthMm(minimizeRotationPreference)) +
                    " unusedStockAreaMm2=" + totalUnusedStockArea(minimizeRotationPreference) +
                    " wasteAreaMm2=" + minimizeRotationPreference.wasteArea
            )

            val bestByStockCount = (results + listOf("priority=0,orientation=0,rotate=false" to noRotation))
                .minWithOrNull(
                    compareBy<Pair<String, CuttingResult>> { it.second.unplaced.sumOf { part -> part.quantity } }
                        .thenBy { it.second.sheets.size }
                        .thenBy { totalUnusedStockArea(it.second) }
                        .thenBy { it.second.wasteArea }
                        .thenBy { totalCutLengthMm(it.second) }
                        .thenBy { totalCutCount(it.second) }
                )!!
            println(
                "MDFCUT_CABINET_STRATEGY_BEST job=" + job.key +
                    " strategy=" + bestByStockCount.first +
                    " sheets=" + bestByStockCount.second.sheets.size +
                    " unplaced=" + bestByStockCount.second.unplaced.sumOf { it.quantity } +
                    " cuts=" + totalCutCount(bestByStockCount.second) +
                    " cutLengthMm=" + "%.0f".format(Locale.US, totalCutLengthMm(bestByStockCount.second)) +
                    " wasteAreaMm2=" + bestByStockCount.second.wasteArea
            )
        }
    }

    private fun runJob(job: Job, reverseRows: Boolean = false): String {
        val csv = requireNotNull(javaClass.getResourceAsStream(job.resource)) {
            "Missing cabinet benchmark: " + job.resource
        }.bufferedReader().use { it.readText() }
        val rows = CsvExchange.decode(csv)
        assertTrue("CSV must include header and at least one panel row.", rows.size > 1)
        assertEquals(listOf("Length", "Width", "Quantity"), rows.first().take(3))

        val sourceRows = if (reverseRows) rows.drop(1).asReversed() else rows.drop(1)
        val parts = sourceRows.map { row ->
            val length = row[0].toInt()
            val width = row[1].toInt()
            val quantity = row[2].toInt()
            assertTrue(length > 0 && width > 0 && quantity > 0)
            Part(
                id = length.toLong() * 1_000_000L + width,
                name = job.key + "-" + length + "x" + width,
                width = length,
                height = width,
                quantity = quantity,
                canRotate = true,
                material = "MDF",
                thicknessMm = 18
            )
        }
        assertEquals(job.key + " physical panel count", job.expectedPanels, parts.sumOf { it.quantity })

        // Inventory table uses Width x Length. StockGeometry maps this
        // to the optimizer's Length x Width axes: 2800 x 2100 mm.
        val stock = (1..20).map { index ->
            StoredOffcut(
                id = job.key + "-stock-" + index,
                widthMm = 2100,
                heightMm = 2800,
                material = "MDF",
                thicknessMm = 18,
                grainDirection = "UNKNOWN",
                label = "280 x 210 cm / 18mm"
            )
        }

        val startedAt = System.nanoTime()
        val result = optimizeFromInventory(
            inventory = stock,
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
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
        val placed = result.sheets.sumOf { it.placements.size }
        val unplaced = result.unplaced.sumOf { it.quantity }

        assertTrue(job.key + " must place at least one panel", placed > 0)
        assertTrue(job.key + " cannot consume more stock than available", result.sheets.size <= stock.size)
        assertEquals(job.key + " must account for every physical panel", job.expectedPanels, placed + unplaced)
        assertTrue(job.key + " stock orientation must be correct", result.sheets.all {
            it.sheetWidth == 2800 && it.sheetHeight == 2100
        })
        assertEquals(
            job.key + " cannot consume a physical stock sheet twice",
            result.sheets.size,
            result.sheets.mapNotNull { it.sourceStockId }.distinct().size
        )
        assertTrue(job.key + " must retain source stock IDs", result.sheets.all {
            !it.sourceStockId.isNullOrBlank()
        })

        validateGeometry(job.key, result)
        val signature = geometrySignature(result)
        println(
            "MDFCUT_CABINET_10M_BENCHMARK job=" + job.key +
                " panels=" + job.expectedPanels +
                " placed=" + placed +
                " unplaced=" + unplaced +
                " placementPercent=" + "%.2f".format(Locale.US, 100.0 * placed / job.expectedPanels) +
                " sheets=" + result.sheets.size +
                " stock=2800x2100mm stockAvailable=20 kerf=3mm material=18mm-MDF" +
                " cuts=" + totalCutCount(result) +
                " cutLengthMm=" + "%.0f".format(Locale.US, totalCutLengthMm(result)) +
                " panelAreaMm2=" + totalPlacedPanelArea(result) +
                " unusedStockAreaMm2=" + totalUnusedStockArea(result) +
                " wasteAreaMm2=" + result.wasteArea +
                " reusableOffcutAreaMm2=" + result.reusableOffcutArea +
                " signatureSha256=" + signature +
                " elapsedMs=" + elapsedMs +
                " inputOrder=" + (if (reverseRows) "reversed" else "original")
        )
        return signature
    }

    private fun validateGeometry(job: String, result: CuttingResult) {
        result.sheets.forEach { sheet ->
            sheet.placements.forEachIndexed { index, placement ->
                assertTrue(job + ": negative panel coordinate", placement.x >= 0 && placement.y >= 0)
                assertTrue(job + ": panel exceeds sheet width", placement.x + placement.width <= sheet.sheetWidth)
                assertTrue(job + ": panel exceeds sheet height", placement.y + placement.height <= sheet.sheetHeight)
                for (otherIndex in 0 until index) {
                    val other = sheet.placements[otherIndex]
                    val overlaps = placement.x < other.x + other.width &&
                        placement.x + placement.width > other.x &&
                        placement.y < other.y + other.height &&
                        placement.y + placement.height > other.y
                    assertFalse(job + ": overlapping panels on sheet " + sheet.index, overlaps)
                }
            }
            sheet.offcuts.forEach { offcut ->
                assertTrue(job + ": invalid offcut", offcut.x >= 0 && offcut.y >= 0 && offcut.width > 0 && offcut.height > 0)
                assertTrue(job + ": offcut exceeds sheet width", offcut.x + offcut.width <= sheet.sheetWidth)
                assertTrue(job + ": offcut exceeds sheet height", offcut.y + offcut.height <= sheet.sheetHeight)
                sheet.placements.forEach { placement ->
                    val overlaps = offcut.x < placement.x + placement.width &&
                        offcut.x + offcut.width > placement.x &&
                        offcut.y < placement.y + placement.height &&
                        offcut.y + offcut.height > placement.y
                    assertFalse(job + ": offcut overlaps a panel on sheet " + sheet.index, overlaps)
                }
            }
        }
    }

    private fun geometrySignature(result: CuttingResult): String {
        val canonical = result.sheets.map { sheet ->
            sheet.placements.map { placement ->
                listOf(
                    placement.part.name,
                    placement.x.toString(),
                    placement.y.toString(),
                    placement.width.toString(),
                    placement.height.toString(),
                    placement.rotated.toString()
                ).joinToString(",")
            }.sorted().joinToString(";")
        }.joinToString("||")
        return MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
