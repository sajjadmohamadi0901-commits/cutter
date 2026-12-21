package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Test

class UnplacedPartDiagnosticsTest {
    private fun stock(
        width: Int = 1220,
        height: Int = 2440,
        material: String = "MDF",
        thickness: Int = 16,
        grain: String = "UNKNOWN",
        enabled: Boolean = true
    ) = StoredOffcut(
        widthMm = width,
        heightMm = height,
        material = material,
        thicknessMm = thickness,
        grainDirection = grain,
        enabled = enabled
    )

    private fun part(
        width: Int = 1000,
        height: Int = 500,
        material: String = "MDF",
        thickness: Int = 16,
        grain: String = "NONE",
        canRotate: Boolean = true
    ) = Part(
        id = 1L,
        name = "Side",
        width = width,
        height = height,
        quantity = 1,
        material = material,
        thicknessMm = thickness,
        grainDirection = grain,
        canRotate = canRotate
    )

    @Test
    fun disabledInventoryIsReported() {
        assertEquals(
            UnplacedPartReason.NO_ACTIVE_STOCK,
            diagnoseUnplacedPart(part(), listOf(stock(enabled = false)), kerfMm = 4)
        )
    }

    @Test
    fun materialThicknessAndGrainConstraintsAreRespected() {
        assertEquals(
            UnplacedPartReason.NO_COMPATIBLE_STOCK,
            diagnoseUnplacedPart(
                part(material = "Plywood"),
                listOf(stock(material = "MDF")),
                kerfMm = 4,
                considerMaterials = true
            )
        )
        assertEquals(
            UnplacedPartReason.NO_COMPATIBLE_STOCK,
            diagnoseUnplacedPart(
                part(thickness = 18),
                listOf(stock(thickness = 16)),
                kerfMm = 4,
                considerThickness = true
            )
        )
        assertEquals(
            UnplacedPartReason.NO_COMPATIBLE_STOCK,
            diagnoseUnplacedPart(
                part(grain = "VERTICAL"),
                listOf(stock(grain = "HORIZONTAL")),
                kerfMm = 4,
                considerGrainDirection = true
            )
        )
    }

    @Test
    fun oversizedPanelAndEdgeTrimAreDetected() {
        assertEquals(
            UnplacedPartReason.DOES_NOT_FIT,
            diagnoseUnplacedPart(
                part(width = 2500, height = 1500),
                listOf(stock()),
                kerfMm = 4
            )
        )
        assertEquals(
            UnplacedPartReason.DOES_NOT_FIT,
            diagnoseUnplacedPart(
                part(width = 900, height = 500, canRotate = false),
                listOf(stock(width = 1000, height = 1000)),
                kerfMm = 4,
                edgeTrim = SheetEdgeTrim(left = 100, right = 100)
            )
        )
    }

    @Test
    fun sawKerfAndRotationRulesAreIncludedInFitCheck() {
        val squareSheet = listOf(stock(width = 1000, height = 1000))
        assertEquals(
            UnplacedPartReason.DOES_NOT_FIT,
            diagnoseUnplacedPart(part(width = 996, height = 500), squareSheet, kerfMm = 5)
        )
        val rotatedPart = part(width = 1300, height = 600)
        val narrowStock = listOf(stock(width = 1500, height = 1000))
        assertEquals(
            UnplacedPartReason.INSUFFICIENT_STOCK,
            diagnoseUnplacedPart(rotatedPart, narrowStock, kerfMm = 4)
        )
        assertEquals(
            UnplacedPartReason.DOES_NOT_FIT,
            diagnoseUnplacedPart(rotatedPart.copy(canRotate = false), narrowStock, kerfMm = 4)
        )
    }

    @Test
    fun minimumTrimDimensionMatchesTheOptimizerAfterKerf() {
        val inventory = listOf(stock(width = 1000, height = 1000))
        val panel = part(width = 990, height = 500, canRotate = false)

        assertEquals(
            UnplacedPartReason.INSUFFICIENT_STOCK,
            diagnoseUnplacedPart(
                panel,
                inventory,
                kerfMm = 3,
                minimumTrimDimensionMm = 7
            )
        )
        assertEquals(
            UnplacedPartReason.DOES_NOT_FIT,
            diagnoseUnplacedPart(
                panel,
                inventory,
                kerfMm = 3,
                minimumTrimDimensionMm = 8
            )
        )
    }

    @Test
    fun singleSheetLimitAndInventoryExhaustionAreDistinguished() {
        val inventory = listOf(stock())
        assertEquals(
            UnplacedPartReason.SINGLE_SHEET_LIMIT,
            diagnoseUnplacedPart(
                part(),
                inventory,
                kerfMm = 4,
                onlyOneSheet = true,
                usedSheetCount = 1
            )
        )
        assertEquals(
            UnplacedPartReason.INSUFFICIENT_STOCK,
            diagnoseUnplacedPart(part(), inventory, kerfMm = 4, usedSheetCount = 1)
        )
    }

    @Test
    fun longNarrow279By8PanelMatchesTheOptimizerStockAxisAdapter() {
        val panel = part(width = 2790, height = 80, canRotate = false)
        val lengthwiseInventory = listOf(stock(width = 2070, height = 2800))
        assertEquals(
            UnplacedPartReason.INSUFFICIENT_STOCK,
            diagnoseUnplacedPart(panel, lengthwiseInventory, kerfMm = 3)
        )
        // The 2800 mm stock axis leaves 10 mm; after the 3 mm kerf,
        // the reusable remainder is exactly 7 mm.
        assertEquals(
            UnplacedPartReason.INSUFFICIENT_STOCK,
            diagnoseUnplacedPart(
                panel,
                lengthwiseInventory,
                kerfMm = 3,
                minimumTrimDimensionMm = 7
            )
        )
        assertEquals(
            UnplacedPartReason.DOES_NOT_FIT,
            diagnoseUnplacedPart(
                panel,
                lengthwiseInventory,
                kerfMm = 3,
                minimumTrimDimensionMm = 8
            )
        )

        val crosswiseInventory = listOf(stock(width = 2800, height = 2070))
        assertEquals(
            UnplacedPartReason.INSUFFICIENT_STOCK,
            diagnoseUnplacedPart(panel.copy(canRotate = true), crosswiseInventory, kerfMm = 3)
        )
        assertEquals(
            UnplacedPartReason.DOES_NOT_FIT,
            diagnoseUnplacedPart(panel, crosswiseInventory, kerfMm = 3)
        )
    }

}
