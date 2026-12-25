package com.mdfcut.app

data class Part(
    val id: Long,
    val name: String,
    val width: Int,
    val height: Int,
    val quantity: Int,
    val canRotate: Boolean = true,
    val label: String = "",
    val material: String = "MDF",
    val grainDirection: String = "NONE",
    val edgeTop: String = "",
    val edgeLeft: String = "",
    val edgeBottom: String = "",
    val edgeRight: String = "",
    val edgeBandingConfigured: Boolean = false,
    val thicknessMm: Int = 16,
    val enabled: Boolean = true
)
data class Placement(val part: Part, val x: Int, val y: Int, val width: Int, val height: Int, val rotated: Boolean)
data class Offcut(val x: Int, val y: Int, val width: Int, val height: Int)
data class SheetEdgeTrim(val top: Int = 0, val right: Int = 0, val bottom: Int = 0, val left: Int = 0)
data class CuttingOptions(
    val minimumTrimDimensionMm: Int = 0,
    /** 0=optimal, 1=prefer cuts along width (horizontal lines), 2=prefer cuts along length (vertical lines). */
    val cutOrientationPreference: Int = 0,
    val edgeTrim: SheetEdgeTrim = SheetEdgeTrim(),
    /** 0=minimise waste; 1=minimise cuts; 2=prefer smaller stock sheets first. */
    val optimizationPriority: Int = 0,
    /** Prefer the original panel orientation unless rotation is required to fit. */
    val minimizeRotations: Boolean = false
)
enum class CutAxis { VERTICAL, HORIZONTAL }
data class CutStep(val number: Int, val axis: CutAxis, val x1Mm: Double, val y1Mm: Double, val x2Mm: Double, val y2Mm: Double, val partName: String)
data class SheetResult(
    val index: Int,
    val placements: List<Placement>,
    val sheetWidth: Int,
    val sheetHeight: Int,
    val usedArea: Long,
    val cutSteps: List<CutStep>,
    val offcuts: List<Offcut>,
    val trimmedAreaMm2: Long = 0L,
    val material: String = "MDF",
    val grainDirection: String = "UNKNOWN",
    val thicknessMm: Int = 16,
    /** ID of the physical inventory sheet consumed to produce this layout. */
    val sourceStockId: String? = null
) {
 val sheetArea get() = sheetWidth.toLong() * sheetHeight
 val offcutArea get() = offcuts.sumOf { it.width.toLong() * it.height }
 val kerfAndScrapArea get() = (sheetArea - usedArea - offcutArea).coerceAtLeast(0L)
 val wasteArea get() = kerfAndScrapArea
}
data class CuttingResult(val sheets: List<SheetResult>, val unplaced: List<Part>, val kerf: Int) {
 val totalArea get() = sheets.sumOf { it.sheetArea }
 val usedArea get() = sheets.sumOf { it.usedArea }
 val wasteArea get() = sheets.sumOf { it.wasteArea }
 val reusableOffcutArea get() = sheets.sumOf { it.offcutArea }
 val wastePercent get() = if (totalArea == 0L) 0.0 else 100.0 * wasteArea / totalArea
}

/**
 * Secondary layout quality used only after the selected optimization objectives tie.
 * Larger and squarer reusable remnants are easier to store and reuse in later jobs.
 */
internal data class ReusableOffcutQuality(
 val largestAreaMm2: Long,
 val largestShortSideMm: Int
) : Comparable<ReusableOffcutQuality> {
 override fun compareTo(other: ReusableOffcutQuality): Int {
  val areaComparison = largestAreaMm2.compareTo(other.largestAreaMm2)
  if (areaComparison != 0) return areaComparison
  return largestShortSideMm.compareTo(other.largestShortSideMm)
 }
}

internal fun reusableOffcutQuality(result: CuttingResult): ReusableOffcutQuality {
 val largest = result.sheets.asSequence()
  .flatMap { it.offcuts.asSequence() }
  .maxWithOrNull(
   compareBy<Offcut> { it.width.toLong() * it.height }
    .thenBy { minOf(it.width, it.height) }
  )
 return ReusableOffcutQuality(
  largestAreaMm2 = largest?.let { it.width.toLong() * it.height } ?: 0L,
  largestShortSideMm = largest?.let { minOf(it.width, it.height) } ?: 0
 )
}
internal fun totalPlacedPanelArea(result: CuttingResult): Long =
 result.sheets.sumOf { sheet ->
  sheet.placements.sumOf { placement -> placement.width.toLong() * placement.height }
 }

internal fun totalUnusedStockArea(result: CuttingResult): Long =
 result.sheets.sumOf { sheet -> (sheet.sheetArea - sheet.usedArea).coerceAtLeast(0L) }

internal fun totalCutCount(result: CuttingResult): Int =
 result.sheets.sumOf { it.cutSteps.size }

/** Sum the actual lengths of a single sheet's generated saw paths. */
internal fun totalCutLengthMm(sheet: SheetResult): Double =
    sheet.cutSteps.sumOf { step ->
        kotlin.math.abs(step.x2Mm - step.x1Mm) + kotlin.math.abs(step.y2Mm - step.y1Mm)
    }

/** Sum the actual lengths of all generated saw paths, retaining half-millimetre kerf centres. */
internal fun totalCutLengthMm(result: CuttingResult): Double =
    result.sheets.sumOf { sheet -> totalCutLengthMm(sheet) }

/** Least-unused-stock-area objective; shorter saw travel precedes cut count when stock use ties. */
internal fun materialEfficiencyComparator(): Comparator<CuttingResult> =
 compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
  .thenBy { it.sheets.size }
  .thenBy { totalUnusedStockArea(it) }
  .thenBy { totalCutLengthMm(it) }
  .thenBy { totalCutCount(it) }
  .thenBy { it.wasteArea }
  .thenByDescending { reusableOffcutQuality(it) }

/** Count distinct source rows represented in a candidate layout. */
internal fun distinctPlacedPartRows(result: CuttingResult): Int =
 result.sheets.asSequence()
  .flatMap { sheet -> sheet.placements.asSequence() }
  .map { placement -> placement.part.id }
  .distinct()
  .count()

/** Fit all physical panels first, then prefer more distinct part rows and more placed area. */
internal fun fitAllPartsComparator(): Comparator<CuttingResult> =
 compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
  .thenBy { it.sheets.size }
  .thenByDescending { distinctPlacedPartRows(it) }
  .thenByDescending { totalPlacedPanelArea(it) }
  .thenByDescending { reusableOffcutQuality(it) }
  .thenByDescending { it.reusableOffcutArea }
  .thenBy { it.wasteArea }
  .thenBy { totalCutCount(it) }
  .thenBy { totalUnusedStockArea(it) }

/** Priorities exposed in MDFCut mirror the public CutList concepts. */
internal fun cuttingResultComparator(priority: Int): Comparator<CuttingResult> = when (priority) {
  1 -> compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
   .thenBy { totalCutCount(it) }
   .thenBy { totalUnusedStockArea(it) }
   .thenBy { it.wasteArea }
   .thenByDescending { reusableOffcutQuality(it) }
  2 -> compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
   .thenBy { it.sheets.sumOf { sheet -> sheet.sheetArea } }
   .thenBy { totalUnusedStockArea(it) }
   .thenBy { it.wasteArea }
   .thenBy { totalCutCount(it) }
  3 -> fitAllPartsComparator()
  else -> materialEfficiencyComparator()
}

/** Return the shorter local guillotine split, or null when both cut orders tie. */
internal fun shortestSawPathPrefersVerticalFirst(
 rectWidth: Int,
 rectHeight: Int,
 placedWidth: Int,
 placedHeight: Int
): Boolean? {
 val verticalFirstLength = rectHeight.toLong() + placedWidth
 val horizontalFirstLength = rectWidth.toLong() + placedHeight
 return when {
  verticalFirstLength < horizontalFirstLength -> true
  horizontalFirstLength < verticalFirstLength -> false
  else -> null
 }
}

/** Actual incremental saw travel for one guillotine placement and its selected split order. */
internal fun localSawPathLengthMm(
 rectWidth: Int,
 rectHeight: Int,
 placedWidth: Int,
 placedHeight: Int,
 verticalFirst: Boolean
): Long {
 val gapW = rectWidth - placedWidth
 val gapH = rectHeight - placedHeight
 return when {
  gapW > 0 && gapH > 0 -> if (verticalFirst) {
   rectHeight.toLong() + placedWidth
  } else {
   rectWidth.toLong() + placedHeight
  }
  gapW > 0 -> rectHeight.toLong()
  gapH > 0 -> rectWidth.toLong()
  else -> 0L
 }
}

private data class FreeRect(val x: Int, val y: Int, val w: Int, val h: Int)

/**
 * Local quality of the largest reusable remnant produced by one guillotine placement.
 * This mirrors the final reusable-offcut comparator, but is available while choosing
 * a location so a greedy placement can preserve a useful remainder for later panels.
 */
internal data class PlacementRemnantQuality(
 val largestAreaMm2: Long,
 val largestShortSideMm: Int
)

internal fun placementRemnantQuality(
 rectWidth: Int,
 rectHeight: Int,
 placedWidth: Int,
 placedHeight: Int,
 kerf: Int,
 verticalFirst: Boolean
): PlacementRemnantQuality {
 val gapW = (rectWidth - placedWidth).coerceAtLeast(0)
 val gapH = (rectHeight - placedHeight).coerceAtLeast(0)
 val remainingW = (gapW - kerf).coerceAtLeast(0)
 val remainingH = (gapH - kerf).coerceAtLeast(0)

 var largestArea = 0L
 var largestShortSide = 0
 fun consider(width: Int, height: Int) {
  if (width <= 0 || height <= 0) return
  val area = width.toLong() * height
  val shortSide = minOf(width, height)
  if (area > largestArea || (area == largestArea && shortSide > largestShortSide)) {
   largestArea = area
   largestShortSide = shortSide
  }
 }

 when {
  gapW > 0 && gapH > 0 -> if (verticalFirst) {
   consider(remainingW, rectHeight)
   consider(placedWidth, remainingH)
  } else {
   consider(rectWidth, remainingH)
   consider(remainingW, placedHeight)
  }
  gapW > 0 -> consider(remainingW, rectHeight)
  gapH > 0 -> consider(rectWidth, remainingH)
 }
 return PlacementRemnantQuality(largestArea, largestShortSide)
}

/**
 * 0..120 preserve every established score pair. The appended ranges rank the
 * largest reusable remnant by area and then by its short side.
 */
internal fun placementScoreFeaturePair(mode: Int): Pair<Int, Int> {
 require(mode in 0..172) { "Placement score mode is outside the supported range." }
 if (mode < 100) return (mode / 10) to (mode % 10)
 return when (mode) {
  in 100..109 -> 10 to (mode - 100)
  in 110..119 -> (mode - 110) to 10
  120 -> 10 to 10
  in 121..133 -> 11 to (mode - 121)
  in 134..146 -> (mode - 134) to 11
  in 147..159 -> 12 to (mode - 147)
  in 160..172 -> (mode - 160) to 12
  else -> error("Validated score mode is not mapped.")
 }
}

/**
 * Adaptive, bounded score schedule:
 * - Up to 500 panels: keep the established 224 evaluations and use 48 supplemental
 *   saw-path/remnant pairs to refine the strongest split strategy.
 * - Larger jobs: keep 100 evaluations, sampling 60 legacy, 20 saw-path and
 *   20 remnant-aware score pairs.
 */
internal fun placementScoringModesFor(totalPieces: Long): List<Int> {
 if (totalPieces > 500L) {
  val legacyCandidates = List(59) { index -> (index * 13) % 100 } + 6
  val sawPathCandidates = List(10) { 100 + it } + List(10) { 110 + it }
  val remnantCandidates = List(20) { index ->
   if (index % 2 == 0) 121 + index / 2 else 147 + index / 2
  }
  return legacyCandidates + sawPathCandidates + remnantCandidates
 }
 // Preserve the first 224 candidate scores exactly so the known search baseline
 // remains represented; the additional 48 candidates balance saw path and reusable remnants.
 val legacyCandidates = List(168) { index -> index % 100 }
 val sawPathCandidates = List(56) { index -> 100 + (index % 21) }
 // Balance saw-path-first scores with remnant-first scores. Every one of
 // the three supplemental orderings receives four candidates from each group.
 val remnantCandidates = List(48) { index ->
  val offset = index % 12
  when (index / 12) {
   0 -> if (offset < 10) 100 + offset else if (offset == 10) 120 else 170
   1 -> 121 + offset
   2 -> 147 + offset
   else -> 134 + offset
  }
 }
 return legacyCandidates + sawPathCandidates + remnantCandidates
}

/* Start with 13, then choose the next coprime stride for the current search-space size. */
private const val ORDERING_SPLIT_SAMPLING_STRIDE = 13

private fun greatestCommonDivisor(first: Int, second: Int): Int {
 var a = first
 var b = second
 while (b != 0) {
  val remainder = a % b
  a = b
  b = remainder
 }
 return a
}

/** Map each candidate round-robin across every part-ordering / split-direction pair. */
internal fun placementOrderingAndSplitFor(
 strategyIndex: Int,
 orderingCount: Int,
 splitCount: Int
): Pair<Int, Int> {
 require(strategyIndex >= 0) { "Strategy index cannot be negative." }
 require(orderingCount > 0 && splitCount > 0) { "Ordering and split counts must be positive." }
 val pairCount = orderingCount * splitCount
 var stride = ORDERING_SPLIT_SAMPLING_STRIDE
 while (greatestCommonDivisor(stride, pairCount) != 1) stride++
 val pairIndex = (strategyIndex * stride) % pairCount
 return (pairIndex / splitCount) to (pairIndex % splitCount)
}

/** Distribute remnant-aware refinement across every supplemental ordering on a winning split. */
internal fun placementSupplementalOrderingAndSplitFor(
 strategyIndex: Int,
 orderingCount: Int,
 preferredSplitIndex: Int
): Pair<Int, Int> {
 require(strategyIndex >= 0) { "Strategy index cannot be negative." }
 require(orderingCount > 0) { "Ordering count must be positive." }
 require(preferredSplitIndex >= 0) { "Preferred split index cannot be negative." }
 return (strategyIndex % orderingCount) to preferredSplitIndex
}

internal fun preferredPlacementSplitIndex(
 splitResults: List<CuttingResult?>,
 comparator: Comparator<CuttingResult>
): Int {
 require(splitResults.isNotEmpty()) { "At least one split result is required." }
 return splitResults.indices.minWithOrNull { left, right ->
  val leftResult = splitResults[left]
  val rightResult = splitResults[right]
  when {
   leftResult == null && rightResult == null -> left.compareTo(right)
   leftResult == null -> 1
   rightResult == null -> -1
   else -> comparator.compare(leftResult, rightResult).takeIf { it != 0 }
    ?: left.compareTo(right)
  }
 } ?: 0
}

/**
 * Deterministic guillotine optimizer. It evaluates several part orderings and, when the
 * operator has no cut-direction preference, four split strategies including the locally
 * shortest saw path. Fourteen ordering families are derived from a canonical source-label/name
 * sequence, so the tested original and reverse row patterns remain available without making
 * the result depend on incoming row order. Small and medium jobs receive broader search
 * coverage; larger jobs retain a bounded 100-candidate search. The selected plan is heuristic,
 * not a proof of global optimality.
 */
object CuttingEngine {
 fun optimize(
  stockW: Int,
  stockH: Int,
  kerf: Int,
  input: List<Part>,
  options: CuttingOptions = CuttingOptions(),
  maxSheets: Int? = null,
  onProgress: ((Int) -> Unit)? = null
 ): CuttingResult {
  require(stockW in 1..MAX_DIMENSION_MM && stockH in 1..MAX_DIMENSION_MM) {
   "ابعاد ورق باید بین ۱ تا ۱۰۰٬۰۰۰ میلی‌متر باشد."
  }
  require(kerf in 0 until 100) { "ضخامت تیغ باید بین صفر تا ۹۹ میلی‌متر باشد." }
  require(maxSheets == null || maxSheets > 0) { "حداکثر تعداد ورق باید بزرگ‌تر از صفر باشد." }
  require(options.cutOrientationPreference in 0..2) { "جهت برش انتخاب‌شده معتبر نیست." }
  require(options.optimizationPriority in 0..3) { "اولویت بهینه‌سازی معتبر نیست." }
  require(options.minimumTrimDimensionMm in 0..MAX_DIMENSION_MM) { "حداقل اندازه دورریز معتبر نیست." }
  val trim = options.edgeTrim
  require(listOf(trim.top, trim.right, trim.bottom, trim.left).all { it in 0..MAX_DIMENSION_MM }) {
   "مقدار لبه‌گیری باید بین صفر تا ۱۰۰٬۰۰۰ میلی‌متر باشد."
  }
  require(stockW.toLong() - trim.left - trim.right > 0L &&
   stockH.toLong() - trim.top - trim.bottom > 0L) {
   "لبه‌گیری انتخاب‌شده فضای قابل برش ورق را از بین می‌برد."
  }
  val activeInput = input.filter { it.enabled && it.quantity > 0 }
  require(activeInput.all {
   it.width in 1..MAX_DIMENSION_MM && it.height in 1..MAX_DIMENSION_MM &&
    it.quantity in 1..MAX_TOTAL_PARTS && it.thicknessMm in 1..100
  }) { "ابعاد یا ضخامت قطعات خارج از محدوده است؛ تعداد هر ردیف باید بین ۱ تا ۵٬۰۰۰ باشد." }
  require(activeInput.map { it.id }.toSet().size == activeInput.size) {
   "شناسه ردیف قطعات تکراری است؛ فایل ورودی را بررسی کنید."
  }
  val totalPieces = activeInput.sumOf { it.quantity.toLong() }
  require(totalPieces <= MAX_TOTAL_PARTS) {
   "تعداد کل قطعات از سقف مجاز ۵٬۰۰۰ عدد بیشتر است."
  }
  val area: (Part) -> Long = { it.width.toLong() * it.height }
  val longest: (Part) -> Int = { maxOf(it.width, it.height) }
  val shortest: (Part) -> Int = { minOf(it.width, it.height) }

  // Canonicalize source rows before creating heuristic orderings. This keeps the
  // candidate set and sampling schedule independent of CSV / UI row order.
  // The source ID is only the final tie-breaker for otherwise identical records.
  val canonicalInput = activeInput.sortedWith(
   compareBy<Part> { it.label.ifBlank { it.name } }
    .thenBy { it.name }
    .thenBy { it.width }
    .thenBy { it.height }
    .thenBy { it.canRotate }
    .thenBy { it.quantity }
    .thenBy { it.material }
    .thenBy { it.thicknessMm }
    .thenBy { it.grainDirection }
    .thenBy { it.edgeBandingConfigured }
    .thenBy { it.edgeTop }
    .thenBy { it.edgeLeft }
    .thenBy { it.edgeBottom }
    .thenBy { it.edgeRight }
    .thenBy { it.id }
  )
  val canonicalRankById = canonicalInput.mapIndexed { index, part -> part.id to index }.toMap()
  val canonicalRank: (Part) -> Int = { part -> canonicalRankById.getValue(part.id) }
  val usableStockW = stockW - trim.left - trim.right
  val usableStockH = stockH - trim.top - trim.bottom
  val byArea = compareByDescending<Part> { area(it) }
   .thenByDescending { longest(it) }
   .thenByDescending { shortest(it) }
   .thenBy { canonicalRank(it) }

  // Different deterministic orderings matter for guillotine packing: the first split
  // changes the free rectangles available to every later part. Every tie is resolved
  // with the same canonical row rank; no candidate uses the caller's incoming order.
  val stockFitSlackById = canonicalInput.associate { part ->
   val fits = listOfNotNull(
    if (part.width <= usableStockW && part.height <= usableStockH) {
     (usableStockW - part.width).toLong() + (usableStockH - part.height)
    } else null,
    if (part.canRotate && part.height <= usableStockW && part.width <= usableStockH) {
     (usableStockW - part.height).toLong() + (usableStockH - part.width)
    } else null
   )
   part.id to (fits.minOrNull() ?: Long.MAX_VALUE)
  }
  val stockAspectRatio = usableStockW.toDouble() / usableStockH.coerceAtLeast(1)
  val stockAspectDifferenceById = canonicalInput.associate { part ->
   val direct = kotlin.math.abs(part.width.toDouble() / part.height.coerceAtLeast(1) - stockAspectRatio)
   val rotated = if (part.canRotate) {
    kotlin.math.abs(part.height.toDouble() / part.width.coerceAtLeast(1) - stockAspectRatio)
   } else Double.POSITIVE_INFINITY
   part.id to minOf(direct, rotated)
  }

  fun fitsWholeStock(width: Int, height: Int): Boolean {
   val gapW = usableStockW - width
   val gapH = usableStockH - height
   return width <= usableStockW && height <= usableStockH &&
    (gapW == 0 || (gapW >= kerf && gapW - kerf >= options.minimumTrimDimensionMm)) &&
    (gapH == 0 || (gapH >= kerf && gapH - kerf >= options.minimumTrimDimensionMm))
  }
  val feasibleOrientationCountById = canonicalInput.associate { part ->
   val directFits = fitsWholeStock(part.width, part.height)
   val rotatedFits = part.canRotate && part.width != part.height &&
    fitsWholeStock(part.height, part.width)
   part.id to ((if (directFits) 1 else 0) + (if (rotatedFits) 1 else 0))
  }

  val legacyOrderings = listOf(
   canonicalInput.sortedWith(byArea),
   canonicalInput.sortedWith(compareByDescending<Part> { longest(it) }.thenByDescending { area(it) }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareByDescending<Part> { shortest(it) }.thenByDescending { area(it) }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareByDescending<Part> { it.width }.thenByDescending { it.height }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareByDescending<Part> { it.height }.thenByDescending { it.width }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareByDescending<Part> { it.width.toLong() + it.height }.thenByDescending { area(it) }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareByDescending<Part> { it.width.toDouble() / it.height.coerceAtLeast(1) }.thenByDescending { area(it) }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareByDescending<Part> { it.height.toDouble() / it.width.coerceAtLeast(1) }.thenByDescending { area(it) }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareBy<Part> { area(it) }.thenByDescending { longest(it) }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareBy<Part> { longest(it) }.thenByDescending { area(it) }.thenBy { canonicalRank(it) }),
   canonicalInput.sortedWith(compareByDescending<Part> { !it.canRotate }.thenByDescending { area(it) }.thenBy { canonicalRank(it) }),
   canonicalInput.asReversed(),
   // Tightest stock-fit slack first: useful panels that nearly span the stock
   // are placed before flexible pieces consume the critical free rectangles.
   canonicalInput.sortedWith(compareBy<Part> { stockFitSlackById.getValue(it.id) }
    .thenByDescending { area(it) }.thenBy { canonicalRank(it) }),
   // Match panel aspect ratio to the stock sheet aspect ratio in either
   // permitted orientation so similar shapes can share long free rectangles.
   canonicalInput.sortedWith(compareBy<Part> { stockAspectDifferenceById.getValue(it.id) }
    .thenByDescending { area(it) }.thenBy { canonicalRank(it) })
  ).distinctBy { ordered -> ordered.joinToString("|") { it.id.toString() } }

  fun orderingKey(ordered: List<Part>) =
   ordered.joinToString("|") { it.id.toString() }
  val legacyOrderingKeys = legacyOrderings.map(::orderingKey).toSet()

  // Supplemental sortings: prefer the most constrained panel orientations first,
  // then test both descending and ascending repeated-row quantities. For identical
  // panels, quantity order changes the first-sheet packing opportunities.
  val supplementalOrderings = listOf(
   canonicalInput.sortedWith(
    compareBy<Part> { feasibleOrientationCountById.getValue(it.id) }
     .thenBy { stockFitSlackById.getValue(it.id) }
     .thenByDescending { area(it) }
     .thenBy { canonicalRank(it) }
   ),
   canonicalInput.sortedWith(
    compareByDescending<Part> { it.quantity }
     .thenByDescending { area(it) }
     .thenBy { canonicalRank(it) }
   ),
   canonicalInput.sortedWith(
    compareBy<Part> { it.quantity }
     .thenByDescending { area(it) }
     .thenBy { canonicalRank(it) }
   )
  ).distinctBy(::orderingKey)
   .filterNot { ordered -> orderingKey(ordered) in legacyOrderingKeys }
  val orderings = legacyOrderings + supplementalOrderings

  // With no preference, compare balanced, horizontal-first, vertical-first and a
  // shortest-local-saw-path split. Explicit user preferences remain unchanged.
  // The established 224-candidate schedule first compares all split strategies; the
  // final 48 remnant-aware candidates focus on the best split. Jobs over 500 panels
  // retain the established 100-candidate cap.
  val splitStrategies = if (options.cutOrientationPreference == 0) listOf(0, 1, 2, 3)
   else listOf(options.cutOrientationPreference)
  val scoringModes = placementScoringModesFor(totalPieces)
  val comparator = cuttingResultComparator(options.optimizationPriority)
  val expandedOrderings = orderings.map { ordered ->
   ordered.flatMap { part -> List(part.quantity) { part.copy(quantity = 1) } }
  }
  var bestResult: CuttingResult? = null
  val bestResultBySplit = arrayOfNulls<CuttingResult>(splitStrategies.size)
  val totalCandidates = scoringModes.size.coerceAtLeast(1)
  var completedCandidates = 0
  var lastReportedProgress = 0
  fun reportProgress(candidateFraction: Double) {
   val percent = (((completedCandidates + candidateFraction.coerceIn(0.0, 1.0)) / totalCandidates) * 100.0)
    .toInt().coerceIn(lastReportedProgress, 100)
   if (percent > lastReportedProgress) {
    lastReportedProgress = percent
    onProgress?.invoke(percent)
   }
  }
  onProgress?.invoke(0)
  // The final 48 remnant-aware candidates refine the strongest split found in the baseline round.
  val legacyCandidateCount = minOf(scoringModes.size, 224)
  for ((strategyIndex, scoringMode) in scoringModes.withIndex()) {
   val (orderIndex, splitIndex) = if (strategyIndex < legacyCandidateCount) {
    placementOrderingAndSplitFor(
     strategyIndex, legacyOrderings.size, splitStrategies.size
    )
   } else if (supplementalOrderings.isNotEmpty()) {
    val preferredSplitIndex = preferredPlacementSplitIndex(bestResultBySplit.toList(), comparator)
    val (supplementalOrderIndex, supplementalSplitIndex) =
     placementSupplementalOrderingAndSplitFor(
      strategyIndex - legacyCandidateCount,
      supplementalOrderings.size,
      preferredSplitIndex
     )
    (legacyOrderings.size + supplementalOrderIndex) to supplementalSplitIndex
   } else {
    placementOrderingAndSplitFor(
     strategyIndex, legacyOrderings.size, splitStrategies.size
    )
   }
   val strategyOptions = options.copy(cutOrientationPreference = splitStrategies[splitIndex])
   val candidate = optimizeSingleOrder(
    stockW,
    stockH,
    kerf,
    expandedOrderings[orderIndex],
    strategyOptions,
    scoringMode,
    maxSheets
   ) { partFraction -> reportProgress(partFraction) }
   completedCandidates++
   reportProgress(1.0)
   val currentBestForSplit = bestResultBySplit[splitIndex]
   if (currentBestForSplit == null || comparator.compare(candidate, currentBestForSplit) < 0) {
    bestResultBySplit[splitIndex] = candidate
   }
   val currentBest = bestResult
   if (currentBest == null || comparator.compare(candidate, currentBest) < 0) {
    bestResult = candidate
   }
  }
  val best = checkNotNull(bestResult)
  validateCuttingResultGeometry(best, options.edgeTrim)
  onProgress?.invoke(100)
  return best
 }

 private fun optimizeSingleOrder(
  stockW: Int,
  stockH: Int,
  kerf: Int,
  input: List<Part>,
  options: CuttingOptions,
  placementScoringMode: Int,
  maxSheets: Int?,
  onPartProgress: ((Double) -> Unit)? = null
 ): CuttingResult {
  require(placementScoringMode in 0..172) { "روش امتیازدهی چیدمان معتبر نیست." }
  require(stockW > 0 && stockH > 0) { "ابعاد ورق باید مثبت باشند." }
  require(kerf >= 0) { "ضخامت تیغ نمی‌تواند منفی باشد." }
  require(options.minimumTrimDimensionMm >= 0) { "حداقل اندازه دورریز نمی‌تواند منفی باشد." }
  val trim = options.edgeTrim
  require(trim.top >= 0 && trim.right >= 0 && trim.bottom >= 0 && trim.left >= 0) { "لبه‌گیری نمی‌تواند منفی باشد." }
  val usableW = stockW - trim.left - trim.right
  val usableH = stockH - trim.top - trim.bottom
  require(usableW > 0 && usableH > 0) { "لبه‌گیری انتخاب‌شده فضای قابل برش ورق را از بین می‌برد." }
  require(input.all { it.width > 0 && it.height > 0 && it.quantity == 1 }) {
   "لیست داخلی بهینه‌ساز باید شامل قطعات فیزیکی با تعداد یک باشد."
  }
  // The caller expands source-row quantities once per ordering; every search candidate
  // reuses that same physical-panel list.
  val expanded = input
  val placements = mutableListOf<MutableList<Placement>>()
  val free = mutableListOf<MutableList<FreeRect>>()
  val cuts = mutableListOf<MutableList<CutStep>>()
  val unplaced = mutableListOf<Part>()
  for ((partIndex, part) in expanded.withIndex()) {
   fun reportPartCompleted() {
    onPartProgress?.invoke((partIndex + 1).toDouble() / expanded.size)
   }
   data class Candidate(val s: Int, val r: Int, val rot: Boolean, val score: Long)
   var best: Candidate? = null
   for (si in free.indices) for (ri in free[si].indices) {
    val r = free[si][ri]
    for (rot in if (part.canRotate && part.width != part.height) listOf(false, true) else listOf(false)) {
     val w = if (rot) part.height else part.width
     val h = if (rot) part.width else part.height
     val gw = r.w - w; val gh = r.h - h
     val validW = gw == 0 || (gw >= kerf && gw - kerf >= options.minimumTrimDimensionMm)
     val validH = gh == 0 || (gh >= kerf && gh - kerf >= options.minimumTrimDimensionMm)
     if (w <= r.w && h <= r.h && validW && validH) {
      val fitScore = placementScore(
       placementScoringMode, r, w, h, usableW, usableH,
       options.cutOrientationPreference, kerf
      )
      val rotationPenalty = if (options.minimizeRotations && rot) {
       2_000_000_000_000_000_000L
      } else 0L
      val score = fitScore + rotationPenalty
      if (best == null || score < best!!.score) best = Candidate(si, ri, rot, score)
     }
    }
   }
   if (best == null) {
    val normalGw = usableW - part.width
    val normalGh = usableH - part.height
    val normal = part.width <= usableW && part.height <= usableH &&
        (normalGw == 0 || (normalGw >= kerf && normalGw - kerf >= options.minimumTrimDimensionMm)) &&
        (normalGh == 0 || (normalGh >= kerf && normalGh - kerf >= options.minimumTrimDimensionMm))
    val rotatedGw = usableW - part.height
    val rotatedGh = usableH - part.width
    val rotated = part.canRotate && part.height <= usableW && part.width <= usableH &&
        (rotatedGw == 0 || (rotatedGw >= kerf && rotatedGw - kerf >= options.minimumTrimDimensionMm)) &&
        (rotatedGh == 0 || (rotatedGh >= kerf && rotatedGh - kerf >= options.minimumTrimDimensionMm))
    if (!normal && !rotated) {
     unplaced += part
     reportPartCompleted()
     continue
    }
    // Inventory selection only needs a candidate's first sheet. Once that sheet
    // exists, panels that do not fit its remaining free rectangles stay unplaced
    // instead of triggering expensive simulations of later sheets.
    if (maxSheets != null && placements.size >= maxSheets) {
     unplaced += part
     reportPartCompleted()
     continue
    }
    val initialFreeRect = FreeRect(0, 0, usableW, usableH)
    fun fitScore(width: Int, height: Int, rotatedCandidate: Boolean): Long {
     val base = placementScore(
      placementScoringMode, initialFreeRect, width, height, usableW, usableH,
      options.cutOrientationPreference, kerf
     )
     val rotationPenalty = if (options.minimizeRotations && rotatedCandidate) {
      2_000_000_000_000_000_000L
     } else 0L
     return base + rotationPenalty
    }
    val normalScore = if (normal) fitScore(part.width, part.height, false) else Long.MAX_VALUE
    val rotatedScore = if (rotated) fitScore(part.height, part.width, true) else Long.MAX_VALUE
    val chooseRotated = rotatedScore < normalScore
    placements.add(mutableListOf()); free.add(mutableListOf(FreeRect(0,0,usableW,usableH))); cuts.add(mutableListOf())
    best = Candidate(placements.lastIndex,0,chooseRotated,minOf(normalScore, rotatedScore))
   }
   val c = best!!; val r = free[c.s].removeAt(c.r)
   val w = if (c.rot) part.height else part.width
   val h = if (c.rot) part.width else part.height
   placements[c.s] += Placement(part,r.x + trim.left,r.y + trim.top,w,h,c.rot)
   val gw = r.w-w; val gh = r.h-h; val rw = gw-kerf; val rh = gh-kerf
   val verticalFirst = when (options.cutOrientationPreference) {
    1 -> false // Prefer a horizontal cut line that runs along the sheet width.
    2 -> true  // Prefer a vertical cut line that runs along the sheet length.
    3 -> shortestSawPathPrefersVerticalFirst(r.w, r.h, w, h)
     ?: (rw > 0 && (rh <= 0 || rw.toLong() * r.h >= r.w.toLong() * rh))
    else -> rw > 0 && (rh <= 0 || rw.toLong() * r.h >= r.w.toLong() * rh)
   }
   val list = cuts[c.s]
   fun add(axis: CutAxis,x1:Double,y1:Double,x2:Double,y2:Double) {
    list += CutStep(list.size+1,axis,x1 + trim.left,y1 + trim.top,x2 + trim.left,y2 + trim.top,part.name)
   }
   if (gw > 0 && gh > 0) {
    if (verticalFirst) {
     add(CutAxis.VERTICAL,r.x+w+kerf/2.0,r.y.toDouble(),r.x+w+kerf/2.0,(r.y+r.h).toDouble())
     add(CutAxis.HORIZONTAL,r.x.toDouble(),r.y+h+kerf/2.0,(r.x+w).toDouble(),r.y+h+kerf/2.0)
     if (rw>0) free[c.s] += FreeRect(r.x+w+kerf,r.y,rw,r.h)
     if (rh>0) free[c.s] += FreeRect(r.x,r.y+h+kerf,w,rh)
    } else {
     add(CutAxis.HORIZONTAL,r.x.toDouble(),r.y+h+kerf/2.0,(r.x+r.w).toDouble(),r.y+h+kerf/2.0)
     add(CutAxis.VERTICAL,r.x+w+kerf/2.0,r.y.toDouble(),r.x+w+kerf/2.0,(r.y+h).toDouble())
     if (rh>0) free[c.s] += FreeRect(r.x,r.y+h+kerf,r.w,rh)
     if (rw>0) free[c.s] += FreeRect(r.x+w+kerf,r.y,rw,h)
    }
   } else if (gw>0) {
    add(CutAxis.VERTICAL,r.x+w+kerf/2.0,r.y.toDouble(),r.x+w+kerf/2.0,(r.y+r.h).toDouble())
    if (rw>0) free[c.s] += FreeRect(r.x+w+kerf,r.y,rw,r.h)
   } else if (gh>0) {
    add(CutAxis.HORIZONTAL,r.x.toDouble(),r.y+h+kerf/2.0,(r.x+r.w).toDouble(),r.y+h+kerf/2.0)
    if (rh>0) free[c.s] += FreeRect(r.x,r.y+h+kerf,r.w,rh)
   }
   reportPartCompleted()
  }
  val sheets = placements.mapIndexed { i, ps ->
   val offcuts = free[i].filter {
    it.w >= options.minimumTrimDimensionMm && it.h >= options.minimumTrimDimensionMm
   }.map { Offcut(it.x + trim.left,it.y + trim.top,it.w,it.h) }
   val trimmedArea = stockW.toLong() * stockH - usableW.toLong() * usableH
   SheetResult(i+1,ps.toList(),stockW,stockH,ps.sumOf { it.width.toLong()*it.height },cuts[i].toList(),offcuts,trimmedArea)
  }
  val unplacedSummary = unplaced.groupBy { it.id }.map { (_, samePart) ->
   samePart.first().copy(quantity = samePart.size)
  }
  return CuttingResult(sheets,unplacedSummary,kerf)
 }

 private fun placementScore(
  mode: Int,
  rect: FreeRect,
  width: Int,
  height: Int,
  usableW: Int,
  usableH: Int,
  cutOrientationPreference: Int,
  kerf: Int
 ): Long {
  val gapW = rect.w - width
  val gapH = rect.h - height
  val shortSide = minOf(gapW, gapH)
  val longSide = maxOf(gapW, gapH)
  val unusedArea = rect.w.toLong() * rect.h - width.toLong() * height
  val edgeContact = (if (rect.x == 0) height else 0) +
   (if (rect.y == 0) width else 0) +
   (if (rect.x + width == usableW) height else 0) +
   (if (rect.y + height == usableH) width else 0)
  // Modes 0..99 retain the original 10×10 pairs; modes 100..120 add saw-path pairs.
  // Every feature is normalized to 0..1,000,000 so lexicographic priority is stable
  // and the score remains far below the separate rotation penalty.
  fun normalized(value: Long, maximum: Long): Long =
   ((value.coerceAtLeast(0L) * 1_000_000L) / maximum.coerceAtLeast(1L))
    .coerceIn(0L, 1_000_000L)
  val rectArea = rect.w.toLong() * rect.h
  val sheetArea = usableW.toLong() * usableH
  val shapeMismatch = kotlin.math.abs(gapW.toLong() * height - gapH.toLong() * width)
  val remainingW = gapW - kerf
  val remainingH = gapH - kerf
  val defaultVerticalFirst = remainingW > 0 &&
   (remainingH <= 0 || remainingW.toLong() * rect.h >= rect.w.toLong() * remainingH)
  val verticalFirst = when (cutOrientationPreference) {
   1 -> false
   2 -> true
   3 -> shortestSawPathPrefersVerticalFirst(rect.w, rect.h, width, height)
    ?: defaultVerticalFirst
   else -> defaultVerticalFirst
  }
  val localSawPath = localSawPathLengthMm(rect.w, rect.h, width, height, verticalFirst)
  val (primaryFeature, secondaryFeature) = placementScoreFeaturePair(mode)
  val remnantQuality = if (primaryFeature >= 11 || secondaryFeature >= 11) {
   placementRemnantQuality(rect.w, rect.h, width, height, kerf, verticalFirst)
  } else {
   null
  }
  val features = longArrayOf(
   normalized(shortSide.toLong(), maxOf(usableW, usableH).toLong()),
   normalized(longSide.toLong(), maxOf(usableW, usableH).toLong()),
   normalized(unusedArea, rectArea),
   normalized(kotlin.math.abs(gapW - gapH).toLong(), maxOf(usableW, usableH).toLong()),
   normalized((rect.y + height).toLong(), (usableH.toLong() + maxOf(usableW, usableH)).coerceAtLeast(1L)),
   1_000_000L - normalized(edgeContact.toLong(), (2L * (usableW + usableH)).coerceAtLeast(1L)),
   1_000_000L - normalized(rectArea, sheetArea),
   normalized(gapW.toLong(), maxOf(usableW, usableH).toLong()),
   normalized(gapH.toLong(), maxOf(usableW, usableH).toLong()),
   normalized(shapeMismatch, rectArea * 2L),
   normalized(localSawPath, (usableW.toLong() + usableH).coerceAtLeast(1L)),
   1_000_000L - normalized(remnantQuality?.largestAreaMm2 ?: 0L, sheetArea),
   1_000_000L - normalized((remnantQuality?.largestShortSideMm ?: 0).toLong(), maxOf(usableW, usableH).toLong())
  )
  val primary = features[primaryFeature]
  val secondary = features[secondaryFeature]
  return primary * 1_000_001L + secondary
 }

 private const val MAX_DIMENSION_MM = 100_000
 internal const val MAX_TOTAL_PARTS = 5_000
}
