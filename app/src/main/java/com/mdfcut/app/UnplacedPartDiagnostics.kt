package com.mdfcut.app

/**
 * Explains why a remaining panel could not be assigned from the current stock inventory.
 * The checks intentionally mirror the material, thickness, grain and first-sheet fit
 * rules used by [optimizeFromInventory] and [CuttingEngine].
 */
internal enum class UnplacedPartReason {
    NO_ACTIVE_STOCK,
    NO_COMPATIBLE_STOCK,
    DOES_NOT_FIT,
    SINGLE_SHEET_LIMIT,
    INSUFFICIENT_STOCK
}

internal fun diagnoseUnplacedPart(
    part: Part,
    inventory: List<StoredOffcut>,
    kerfMm: Int,
    edgeTrim: SheetEdgeTrim = SheetEdgeTrim(),
    considerMaterials: Boolean = false,
    considerGrainDirection: Boolean = false,
    considerThickness: Boolean = false,
    onlyOneSheet: Boolean = false,
    usedSheetCount: Int = 0
): UnplacedPartReason {
    val activeStock = inventory.filter { it.enabled }
    if (activeStock.isEmpty()) return UnplacedPartReason.NO_ACTIVE_STOCK

    val compatibleStock = activeStock.filter { stock ->
        val materialMatches = !considerMaterials ||
            part.material.equals(stock.material, ignoreCase = true)
        val grainMatches = !considerGrainDirection ||
            part.grainDirection == "NONE" ||
            stock.grainDirection == "UNKNOWN" ||
            part.grainDirection == stock.grainDirection
        val thicknessMatches = !considerThickness || part.thicknessMm == stock.thicknessMm
        materialMatches && grainMatches && thicknessMatches
    }
    if (compatibleStock.isEmpty()) return UnplacedPartReason.NO_COMPATIBLE_STOCK

    fun fitsStock(stock: StoredOffcut): Boolean {
        // Inventory dimensions use widthMm as sheet height and heightMm as sheet width
        // to preserve MDFCut's established length-first coordinate convention.
        val usableWidth = stock.heightMm.toLong() - edgeTrim.left - edgeTrim.right
        val usableHeight = stock.widthMm.toLong() - edgeTrim.top - edgeTrim.bottom
        if (usableWidth <= 0L || usableHeight <= 0L) return false

        fun fitsOrientation(width: Int, height: Int): Boolean {
            if (width.toLong() > usableWidth || height.toLong() > usableHeight) return false
            val remainingWidth = usableWidth - width
            val remainingHeight = usableHeight - height
            return (remainingWidth == 0L || remainingWidth >= kerfMm) &&
                (remainingHeight == 0L || remainingHeight >= kerfMm)
        }

        return fitsOrientation(part.width, part.height) ||
            (part.canRotate && part.width != part.height &&
                fitsOrientation(part.height, part.width))
    }

    if (compatibleStock.none(::fitsStock)) return UnplacedPartReason.DOES_NOT_FIT
    if (onlyOneSheet && usedSheetCount > 0) return UnplacedPartReason.SINGLE_SHEET_LIMIT
    return UnplacedPartReason.INSUFFICIENT_STOCK
}
