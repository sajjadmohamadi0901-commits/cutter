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

internal fun reusableOffcutQuality(sheet: SheetResult): ReusableOffcutQuality =
 reusableOffcutQuality(sheet.offcuts.asSequence())

internal fun reusableOffcutQuality(result: CuttingResult): ReusableOffcutQuality =
 reusableOffcutQuality(result.sheets.asSequence().flatMap { it.offcuts.asSequence() })

private fun reusableOffcutQuality(offcuts: Sequence<Offcut>): ReusableOffcutQuality {
 val largest = offcuts.maxWithOrNull(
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

internal fun totalCutCount(sheet: SheetResult): Int = sheet.cutSteps.size

internal fun totalCutCount(result: CuttingResult): Int =
 result.sheets.sumOf { totalCutCount(it) }

/** Sum the actual lengths of all generated saw paths, retaining half-millimetre kerf centres. */
internal fun totalCutLengthMm(sheet: SheetResult): Double =
 sheet.cutSteps.sumOf { step ->
  kotlin.math.abs(step.x2Mm - step.x1Mm) + kotlin.math.abs(step.y2Mm - step.y1Mm)
 }

internal fun totalCutLengthMm(result: CuttingResult): Double =
 result.sheets.sumOf { totalCutLengthMm(it) }

/** Least-unused-stock-area objective after accounting for every source panel. Cut count precedes MDFCut's internal scrap classification. */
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

/**
 * Select the next physical stock sheet using the same objectives as the full-plan
 * comparator. Inventory optimization evaluates one sheet at a time, so these
 * metrics must be compared at the same per-sheet level before the next round.
 */
internal fun inventorySheetSelectionComparator(priority: Int): Comparator<SheetResult> = when (priority) {
  1 -> compareByDescending<SheetResult> { it.placements.size }
   .thenBy { totalCutCount(it) }
   .thenBy { (it.sheetArea - it.usedArea).coerceAtLeast(0L) }
   .thenBy { it.wasteArea }
   .thenByDescending { reusableOffcutQuality(it) }
   .thenBy { it.sheetArea }
  2 -> compareByDescending<SheetResult> { it.placements.size }
   .thenBy { it.sheetArea }
   .thenBy { (it.sheetArea - it.usedArea).coerceAtLeast(0L) }
   .thenBy { it.wasteArea }
   .thenBy { totalCutCount(it) }
  3 -> compareByDescending<SheetResult> { it.placements.size }
   .thenByDescending { sheet -> sheet.placements.map { it.part.id }.distinct().size }
   .thenByDescending { it.usedArea }
   .thenByDescending { reusableOffcutQuality(it) }
   .thenByDescending { it.offcutArea }
   .thenBy { it.wasteArea }
   .thenBy { totalCutCount(it) }
   .thenBy { (it.sheetArea - it.usedArea).coerceAtLeast(0L) }
  else -> compareByDescending<SheetResult> { it.placements.size }
   .thenBy { (it.sheetArea - it.usedArea).coerceAtLeast(0L) }
   .thenBy { totalCutLengthMm(it) }
   .thenBy { totalCutCount(it) }
   .thenBy { it.wasteArea }
   .thenByDescending { reusableOffcutQuality(it) }
   .thenBy { it.sheetArea }
}

/** Stock-area samples used by the bounded second-sheet lookahead. */
internal data class InventoryLookaheadBatchCandidate(
 val batchIndex: Int,
 val sheetAreaMm2: Long
)

/**
 * Return deterministic samples spanning the available stock-size range.
 * The first and last samples are always the smallest and largest areas.
 */
internal fun sampleInventoryLookaheadBatchIndices(
 candidates: List<InventoryLookaheadBatchCandidate>,
 maximumCandidates: Int = 4
): List<Int> {
 require(maximumCandidates > 0) { "Lookahead candidate limit must be positive." }
 val sorted = candidates
  .distinctBy { it.batchIndex }
  .sortedWith(compareBy<InventoryLookaheadBatchCandidate> { it.sheetAreaMm2 }.thenBy { it.batchIndex })
 if (sorted.size <= maximumCandidates) return sorted.map { it.batchIndex }
 if (maximumCandidates == 1) return listOf(sorted[sorted.size / 2].batchIndex)
 val selected = linkedSetOf<Int>()
 for (slot in 0 until maximumCandidates) {
  val index = if (slot == maximumCandidates - 1) sorted.lastIndex
  else slot * sorted.size / (maximumCandidates - 1)
  selected += sorted[index].batchIndex
 }
 return selected.toList()
}

private fun sequencePlacedPanelCount(sheets: List<SheetResult>): Int =
 sheets.sumOf { it.placements.size }

private fun sequenceDistinctPartRows(sheets: List<SheetResult>): Int =
 sheets.asSequence().flatMap { it.placements.asSequence() }.map { it.part.id }.distinct().count()

private fun sequencePlacedArea(sheets: List<SheetResult>): Long =
 sheets.sumOf { sheet -> sheet.placements.sumOf { it.width.toLong() * it.height } }

private fun sequenceUnusedStockArea(sheets: List<SheetResult>): Long =
 sheets.sumOf { (it.sheetArea - it.usedArea).coerceAtLeast(0L) }

private fun sequenceCutLengthMm(sheets: List<SheetResult>): Double =
 sheets.sumOf { totalCutLengthMm(it) }

private fun sequenceCutCount(sheets: List<SheetResult>): Int =
 sheets.sumOf { totalCutCount(it) }

private fun sequenceWasteArea(sheets: List<SheetResult>): Long =
 sheets.sumOf { it.wasteArea }

private fun sequenceOffcutArea(sheets: List<SheetResult>): Long =
 sheets.sumOf { it.offcutArea }

private fun reusableOffcutQuality(sheets: List<SheetResult>): ReusableOffcutQuality =
 reusableOffcutQuality(sheets.asSequence().flatMap { it.offcuts.asSequence() })

/** Compare short inventory sequences by the selected optimization priority. */
internal fun inventorySequenceComparator(priority: Int): Comparator<List<SheetResult>> {
 val placedFirst = compareByDescending<List<SheetResult>> { sequencePlacedPanelCount(it) }
 return when (priority) {
  1 -> placedFirst
   .thenBy { sequenceCutCount(it) }
   .thenBy { sequenceUnusedStockArea(it) }
   .thenBy { sequenceWasteArea(it) }
   .thenByDescending { reusableOffcutQuality(it) }
   .thenBy { it.sumOf { sheet -> sheet.sheetArea } }
   .thenBy { it.size }
  2 -> placedFirst
   .thenBy { it.sumOf { sheet -> sheet.sheetArea } }
   .thenBy { sequenceUnusedStockArea(it) }
   .thenBy { sequenceWasteArea(it) }
   .thenBy { sequenceCutCount(it) }
   .thenBy { it.size }
  3 -> placedFirst
   .thenByDescending { sequenceDistinctPartRows(it) }
   .thenByDescending { sequencePlacedArea(it) }
   .thenByDescending { reusableOffcutQuality(it) }
   .thenByDescending { sequenceOffcutArea(it) }
   .thenBy { sequenceWasteArea(it) }
   .thenBy { sequenceCutCount(it) }
   .thenBy { sequenceUnusedStockArea(it) }
   .thenBy { it.size }
  else -> placedFirst
   .thenBy { it.size }
   .thenBy { sequenceUnusedStockArea(it) }
   .thenBy { sequenceCutLengthMm(it) }
   .thenBy { sequenceCutCount(it) }
   .thenBy { sequenceWasteArea(it) }
   .thenByDescending { reusableOffcutQuality(it) }
 }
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

internal fun localSawPathCutCount(rectWidth: Int, rectHeight: Int, placedWidth: Int, placedHeight: Int): Int =
 (if (rectWidth > placedWidth) 1 else 0) + (if (rectHeight > placedHeight) 1 else 0)

internal fun shouldCutVerticalFirst(
 rectWidth: Int, rectHeight: Int, placedWidth: Int, placedHeight: Int,
 kerf: Int, cutOrientationPreference: Int
): Boolean {
 require(rectWidth > 0 && rectHeight > 0 && placedWidth > 0 && placedHeight > 0)
 require(placedWidth <= rectWidth && placedHeight <= rectHeight && kerf >= 0)
 require(cutOrientationPreference in 0..3)
 val remainingWidth = rectWidth - placedWidth - kerf
 val remainingHeight = rectHeight - placedHeight - kerf
 fun areaBalancedFallback(): Boolean =
  remainingWidth > 0 &&
   (remainingHeight <= 0 ||
    remainingWidth.toLong() * rectHeight >= rectWidth.toLong() * remainingHeight)
 return when (cutOrientationPreference) {
  1 -> false
  2 -> true
  3 -> shortestSawPathPrefersVerticalFirst(rectWidth, rectHeight, placedWidth, placedHeight)
   ?: areaBalancedFallback()
  else -> areaBalancedFallback()
 }
}

internal fun localSawPathLengthMm(
 rectWidth: Int, rectHeight: Int, placedWidth: Int, placedHeight: Int,
 kerf: Int, cutOrientationPreference: Int
): Int {
 require(rectWidth > 0 && rectHeight > 0 && placedWidth > 0 && placedHeight > 0)
 require(placedWidth <= rectWidth && placedHeight <= rectHeight && kerf >= 0)
 val gapWidth = rectWidth - placedWidth
 val gapHeight = rectHeight - placedHeight
 return when {
  gapWidth == 0 && gapHeight == 0 -> 0
  gapWidth == 0 -> rectWidth
  gapHeight == 0 -> rectHeight
  shouldCutVerticalFirst(rectWidth, rectHeight, placedWidth, placedHeight, kerf, cutOrientationPreference) ->
   rectHeight + placedWidth
  else -> rectWidth + placedHeight
 }
}

private data class FreeRect(val x: Int, val y: Int, val w: Int, val h: Int)

/**
 * Preserve the verified 144-candidate schedule for jobs up to 500 panels, then append
 * 44 objectives for local saw-pass count and local saw-path length. Large jobs retain
 * the original 100-candidate cap to bound latency.
 */
internal fun placementScoringModesFor(totalPieces: Long): List<Int> {
 if (totalPieces > 500L) return (0 until 100).toList()
 val verifiedCandidates = List(144) { index -> index % 100 }
 val sawAwareCandidates = (100..143).toList()
 return verifiedCandidates + sawAwareCandidates
}

/* Coprime with all supported ordering / split products (up to 12 orderings × 4 directions). */
private const val ORDERING_SPLIT_SAMPLING_STRIDE = 13

/** Map each candidate round-robin across every part-ordering / split-direction pair. */
internal fun placementOrderingAndSplitFor(
 strategyIndex: Int,
 orderingCount: Int,
 splitCount: Int
): Pair<Int, Int> {
 require(strategyIndex >= 0) { "Strategy index cannot be negative." }
 require(orderingCount > 0 && splitCount > 0) { "Ordering and split counts must be positive." }
 val pairCount = orderingCount * splitCount
 val pairIndex = (strategyIndex * ORDERING_SPLIT_SAMPLING_STRIDE) % pairCount
 return (pairIndex / splitCount) to (pairIndex % splitCount)
}

/**
 * Deterministic guillotine optimizer. It evaluates twelve canonical part orderings and four
 * split strategies. Jobs up to 500 panels retain the verified 144-candidate schedule and add
 * 44 saw-aware placement objectives that score local cut count and actual local saw travel.
 * The canonical order keeps every candidate independent of incoming row order. Larger jobs
 * retain a bounded 100-candidate search. The selected plan is heuristic, not a proof of global
 * optimality.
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
  }) { "ابعاد، تعداد یا ضخامت قطعات خارج از محدوده مجاز است." }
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
  val byArea = compareByDescending<Part> { area(it) }
   .thenByDescending { longest(it) }
   .thenByDescending { shortest(it) }
   .thenBy { canonicalRank(it) }

  // Different deterministic orderings matter for guillotine packing: the first split
  // changes the free rectangles available to every later part. Every tie is resolved
  // with the same canonical row rank; no candidate uses the caller's incoming order.
  val orderings = listOf(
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
   canonicalInput.asReversed()
  ).distinctBy { ordered -> ordered.joinToString("|") { it.id.toString() } }

  // With no preference, compare balanced, horizontal-first, vertical-first and a
  // shortest-local-saw-path split. Explicit user preferences remain unchanged.
  // The first 144 candidates remain compatible with the verified search; 44 extra
  // candidates explicitly score local cut count and local saw travel.
  val splitStrategies = if (options.cutOrientationPreference == 0) listOf(0, 1, 2, 3)
   else listOf(options.cutOrientationPreference)
  val scoringModes = placementScoringModesFor(totalPieces)
  val comparator = cuttingResultComparator(options.optimizationPriority)
  val expandedOrderings = orderings.map { ordered ->
   ordered.flatMap { part -> List(part.quantity) { part.copy(quantity = 1) } }
  }
  var bestResult: CuttingResult? = null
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
  for ((strategyIndex, scoringMode) in scoringModes.withIndex()) {
   val (orderIndex, splitIndex) = placementOrderingAndSplitFor(
    strategyIndex, orderings.size, splitStrategies.size
   )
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
  require(placementScoringMode in 0..143) { "روش امتیازدهی چیدمان معتبر نیست." }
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
      val fitScore = placementScore(placementScoringMode, r, w, h, usableW, usableH, options.cutOrientationPreference, kerf)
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
     val base = placementScore(placementScoringMode, initialFreeRect, width, height, usableW, usableH, options.cutOrientationPreference, kerf)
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
  // Modes 0..99 are 10 primary fit objectives x 10 secondary tie-breakers.
  // Every feature is normalized to 0..1,000,000 so lexicographic priority is stable
  // and the score remains far below the separate rotation penalty.
  fun normalized(value: Long, maximum: Long): Long =
   ((value.coerceAtLeast(0L) * 1_000_000L) / maximum.coerceAtLeast(1L))
    .coerceIn(0L, 1_000_000L)
  val rectArea = rect.w.toLong() * rect.h
  val sheetArea = usableW.toLong() * usableH
  val shapeMismatch = kotlin.math.abs(gapW.toLong() * height - gapH.toLong() * width)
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
   normalized(localSawPathCutCount(rect.w, rect.h, width, height).toLong(), 2L),
   normalized(
    localSawPathLengthMm(rect.w, rect.h, width, height, kerf, cutOrientationPreference).toLong(),
    (usableW.toLong() + usableH).coerceAtLeast(1L)
   )
  )
  // Modes 0..99 preserve the original 10×10 objective matrix.
  // Modes 100..143 add local cut-count and saw-path length as primary / secondary objectives.
  val (primary, secondary) = when (mode) {
   in 0..99 -> features[mode / 10] to features[mode % 10]
   in 100..111 -> features[11] to features[mode - 100]
   in 112..123 -> features[10] to features[mode - 112]
   in 124..133 -> features[mode - 124] to features[11]
   else -> features[mode - 134] to features[10]
  }
  return primary * 1_000_001L + secondary
 }

 private const val MAX_DIMENSION_MM = 100_000
 internal const val MAX_TOTAL_PARTS = 5_000
}
