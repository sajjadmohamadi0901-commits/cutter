package com.mdfcut.app

/**
 * A partial inventory plan. The stock-count vector is aligned with the batches supplied
 * to optimizeFromInventory; sheets preserve the exact stock IDs selected along the path.
 */
internal data class InventorySearchNode(
    val remainingParts: List<Part>,
    val remainingStockCounts: List<Int>,
    val sheets: List<SheetResult>
)

/**
 * Deterministic bounded beam search. Each level expands the current best frontier, removes
 * duplicate inventory/part states, and retains at most [beamWidth] candidates.
 * The best state seen at any depth is returned so completed plans are not penalized for
 * needing fewer than [maxDepth] sheets.
 */
internal fun <T> boundedInventoryLookahead(
    initial: T,
    maxDepth: Int,
    beamWidth: Int,
    comparator: Comparator<T>,
    fingerprint: (T) -> String,
    expand: (T) -> List<T>
): T {
    require(maxDepth > 0) { "Lookahead depth must be positive." }
    require(beamWidth > 0) { "Lookahead beam width must be positive." }

    var frontier = listOf(initial)
    var best = initial

    repeat(maxDepth) {
        val unique = linkedMapOf<String, T>()
        frontier.forEach { state ->
            expand(state).forEach { candidate ->
                val key = fingerprint(candidate)
                val previous = unique[key]
                if (previous == null || comparator.compare(candidate, previous) < 0) {
                    unique[key] = candidate
                }
            }
        }

        if (unique.isEmpty()) return best

        val ordered = unique.values.sortedWith(comparator)
        val levelBest = ordered.first()
        if (comparator.compare(levelBest, best) < 0) best = levelBest
        frontier = ordered.take(beamWidth)
    }

    return best
}

/**
 * Inventory-level objective. Complete placement and sheet count lead. When those tie,
 * earlier sheets are deliberately filled first, then the active optimization priority
 * chooses between total material, waste, saw travel, cuts, and covered part rows.
 */
internal fun inventorySearchComparator(priority: Int): Comparator<InventorySearchNode> =
    Comparator { left, right ->
        fun remainingCount(node: InventorySearchNode) = node.remainingParts.sumOf { it.quantity }
        fun result(node: InventorySearchNode) = CuttingResult(node.sheets, node.remainingParts, 0)
        fun sheetArea(node: InventorySearchNode) = node.sheets.sumOf { it.sheetArea }
        fun placedArea(node: InventorySearchNode) = node.sheets.sumOf { it.usedArea }
        fun distinctRows(node: InventorySearchNode) =
            node.sheets.asSequence().flatMap { it.placements.asSequence() }.map { it.part.id }.distinct().count()

        var comparison = compareValues(remainingCount(left), remainingCount(right))
        if (comparison != 0) return@Comparator comparison

        comparison = compareValues(left.sheets.size, right.sheets.size)
        if (comparison != 0) return@Comparator comparison

        // Front-load the work: with equal total progress, prefer more panels on sheet 1,
        // then sheet 2, and so on. This matches the requested "fill one sheet, then next" flow.
        for (index in 0 until minOf(left.sheets.size, right.sheets.size)) {
            comparison = compareValues(right.sheets[index].placements.size, left.sheets[index].placements.size)
            if (comparison != 0) return@Comparator comparison
        }

        val leftResult = result(left)
        val rightResult = result(right)
        when (priority) {
            1 -> {
                comparison = compareValues(totalCutCount(leftResult), totalCutCount(rightResult))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(totalUnusedStockArea(leftResult), totalUnusedStockArea(rightResult))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(leftResult.wasteArea, rightResult.wasteArea)
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(sheetArea(left), sheetArea(right))
                if (comparison != 0) return@Comparator comparison
            }
            2 -> {
                comparison = compareValues(sheetArea(left), sheetArea(right))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(totalUnusedStockArea(leftResult), totalUnusedStockArea(rightResult))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(leftResult.wasteArea, rightResult.wasteArea)
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(totalCutCount(leftResult), totalCutCount(rightResult))
                if (comparison != 0) return@Comparator comparison
            }
            3 -> {
                comparison = compareValues(distinctRows(right), distinctRows(left))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(placedArea(right), placedArea(left))
                if (comparison != 0) return@Comparator comparison
                comparison = reusableOffcutQuality(rightResult).compareTo(reusableOffcutQuality(leftResult))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(totalUnusedStockArea(leftResult), totalUnusedStockArea(rightResult))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(leftResult.wasteArea, rightResult.wasteArea)
                if (comparison != 0) return@Comparator comparison
            }
            else -> {
                comparison = compareValues(totalUnusedStockArea(leftResult), totalUnusedStockArea(rightResult))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(totalCutLengthMm(leftResult), totalCutLengthMm(rightResult))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(totalCutCount(leftResult), totalCutCount(rightResult))
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(leftResult.wasteArea, rightResult.wasteArea)
                if (comparison != 0) return@Comparator comparison
                comparison = compareValues(sheetArea(left), sheetArea(right))
                if (comparison != 0) return@Comparator comparison
            }
        }
        val leftFinal = finalSheetOffcutQuality(left)
        val rightFinal = finalSheetOffcutQuality(right)
        comparison = rightFinal.compareTo(leftFinal)
        if (comparison != 0) return@Comparator comparison

        0
    }


/**
 * One-sheet analysis never performs lookahead. Small mixed inventories can afford a
 * three-sheet horizon; large inventories retain a two-sheet horizon to bound work.
 */
internal fun inventoryLookaheadDepth(
    onlyOneSheet: Boolean,
    distinctStockTypes: Int,
    availableSheetCount: Int
): Int {
    require(distinctStockTypes >= 0) { "Stock type count cannot be negative." }
    require(availableSheetCount >= 0) { "Available stock count cannot be negative." }
    if (onlyOneSheet || availableSheetCount == 0) return 1
    val plannedDepth = if (distinctStockTypes in 1..3) 3 else 2
    return minOf(plannedDepth, availableSheetCount)
}


/** Upper bound on the number of frontier states expanded by the bounded beam search. */
internal fun inventoryLookaheadNodeBudget(maxDepth: Int, beamWidth: Int): Int {
    require(maxDepth > 0) { "Lookahead depth must be positive." }
    require(beamWidth > 0) { "Lookahead beam width must be positive." }
    // The root expands once; each later level expands at most beamWidth retained states.
    return 1 + (maxDepth - 1) * beamWidth
}


/** Prefer the largest and most reusable rectangular offcut on the final selected sheet. */
private fun finalSheetOffcutQuality(node: InventorySearchNode): ReusableOffcutQuality {
    val largest = node.sheets.lastOrNull()?.offcuts.orEmpty().maxWithOrNull(
        compareBy<Offcut> { it.width.toLong() * it.height }
            .thenBy { minOf(it.width, it.height) }
    )
    return ReusableOffcutQuality(
        largestAreaMm2 = largest?.let { it.width.toLong() * it.height } ?: 0L,
        largestShortSideMm = largest?.let { minOf(it.width, it.height) } ?: 0
    )
}
