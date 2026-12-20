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

/** CutList-style least-unused-area objective, after every source panel is accounted for. */
internal fun materialEfficiencyComparator(): Comparator<CuttingResult> =
 compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
  .thenBy { totalUnusedStockArea(it) }
  .thenBy { it.wasteArea }
  .thenByDescending { totalPlacedPanelArea(it) }
  .thenByDescending { reusableOffcutQuality(it) }
  .thenBy { totalCutCount(it) }
  .thenBy { it.sheets.size }

/** Fit all physical panels first, then prefer more distinct part rows and more placed area. */
internal fun fitAllPartsComparator(): Comparator<CuttingResult> =
 compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
  .thenByDescending { result ->
   result.sheets.flatMap { sheet -> sheet.placements }
    .map { placement -> placement.part.id }.distinct().size
  }
  .thenByDescending { totalPlacedPanelArea(it) }
  .thenBy { totalUnusedStockArea(it) }
  .thenBy { it.wasteArea }
  .thenBy { totalCutCount(it) }
  .thenByDescending { reusableOffcutQuality(it) }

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

internal fun highVolumeTransposeModes(cutOrientationPreference: Int): List<Boolean> = when (cutOrientationPreference) {
 0 -> listOf(false, true) // Optimal: compare horizontal-first and vertical-first shelf layouts.
 1 -> listOf(false) // Prefer horizontal cut lines.
 2 -> listOf(true) // Prefer vertical cut lines.
 else -> throw IllegalArgumentException("جهت برش انتخاب‌شده معتبر نیست.")
}

private data class FreeRect(val x: Int, val y: Int, val w: Int, val h: Int)

internal fun placementScoringModesFor(totalPieces: Long): List<Int> = when {
 totalPieces <= 100L -> listOf(0, 1, 2, 3, 4, 5)
 totalPieces <= 1_000L -> listOf(0, 1, 2, 4)
 else -> listOf(0, 2, 4)
}

/**
 * Deterministic guillotine optimizer. It evaluates several part orderings and, when the
 * operator has no cut-direction preference, all three split-direction strategies.
 * The selected plan is still a heuristic result, not a proof of global optimality.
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
   "تعداد کل قطعات از سقف مجاز ۱٬۰۰۰٬۰۰۰ عدد بیشتر است."
  }
  if (totalPieces > HIGH_VOLUME_THRESHOLD) {
   val largeResult = optimizeHighVolume(stockW, stockH, kerf, activeInput, options, maxSheets, onProgress)
   val placedCount = largeResult.sheets.sumOf { it.placements.size.toLong() }
   if (placedCount <= HIGH_VOLUME_FULL_VALIDATION_LIMIT) {
    validateCuttingResultGeometry(largeResult, options.edgeTrim)
   } else {
    validateHighVolumeResultGeometry(largeResult, options.edgeTrim, options.cutOrientationPreference == 2, kerf)
   }
   return largeResult
  }
  val area: (Part) -> Long = { it.width.toLong() * it.height }
  val longest: (Part) -> Int = { maxOf(it.width, it.height) }
  val shortest: (Part) -> Int = { minOf(it.width, it.height) }
  val byArea = compareByDescending<Part> { area(it) }
   .thenByDescending { longest(it) }
   .thenByDescending { shortest(it) }
   .thenBy { it.id }

  // Different deterministic orderings matter for guillotine packing: the first split
  // changes the free rectangles available to every later part.
  val orderings = listOf(
   activeInput.sortedWith(byArea),
   activeInput.sortedWith(compareByDescending<Part> { longest(it) }.thenByDescending { area(it) }.thenBy { it.id }),
   activeInput.sortedWith(compareByDescending<Part> { shortest(it) }.thenByDescending { area(it) }.thenBy { it.id }),
   activeInput.sortedWith(compareByDescending<Part> { it.width }.thenByDescending { it.height }.thenBy { it.id }),
   activeInput.sortedWith(compareByDescending<Part> { it.height }.thenByDescending { it.width }.thenBy { it.id }),
   activeInput.sortedWith(compareByDescending<Part> { it.width.toLong() + it.height }.thenByDescending { area(it) }.thenBy { it.id }),
   activeInput.sortedWith(compareByDescending<Part> { it.width.toDouble() / it.height.coerceAtLeast(1) }.thenByDescending { area(it) }.thenBy { it.id }),
   activeInput.sortedWith(compareByDescending<Part> { it.height.toDouble() / it.width.coerceAtLeast(1) }.thenByDescending { area(it) }.thenBy { it.id }),
   activeInput.sortedWith(compareBy<Part> { area(it) }.thenByDescending { longest(it) }.thenBy { it.id }),
   activeInput.sortedWith(compareBy<Part> { longest(it) }.thenByDescending { area(it) }.thenBy { it.id }),
   activeInput.sortedWith(compareByDescending<Part> { !it.canRotate }.thenByDescending { area(it) }.thenBy { it.id }),
   activeInput.asReversed()
  ).distinctBy { ordered -> ordered.joinToString("|") { it.id.toString() } }

  // With no preference, compare horizontal-first, vertical-first and the balanced split.
  // An explicit user preference is respected and is never overridden by the search.
  val splitStrategies = if (options.cutOrientationPreference == 0) listOf(0, 1, 2)
   else listOf(options.cutOrientationPreference)
  // Compare free-rectangle scoring heuristics as well as part order and cut direction.
  // Large jobs use fewer modes to keep calculation time bounded.
  val scoringModes = placementScoringModesFor(totalPieces)
  val comparator = cuttingResultComparator(options.optimizationPriority)
  // Keep only the best candidate instead of retaining every full layout in memory.
  // Expand quantities once per part ordering, then reuse that immutable list for each
  // split and scoring mode. This removes repeated thousands-of-object allocations.
  var bestResult: CuttingResult? = null
  val totalCandidates = (orderings.size * splitStrategies.size * scoringModes.size).coerceAtLeast(1)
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
  for (ordered in orderings) {
   val expandedOrder = ordered.flatMap { part ->
    List(part.quantity) { part.copy(quantity = 1) }
   }
   for (strategy in splitStrategies) {
    val strategyOptions = options.copy(cutOrientationPreference = strategy)
    for (scoringMode in scoringModes) {
     val candidate = optimizeSingleOrder(
      stockW,
      stockH,
      kerf,
      expandedOrder,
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
   }
  }
  val best = checkNotNull(bestResult)
  validateCuttingResultGeometry(best, options.edgeTrim)
  onProgress?.invoke(100)
  return best
 }

 /**
  * Linear-memory validation for shelf layouts with very large placement counts.
  * The packer emits placements in row-major shelf order; checking the monotonic
  * row and in-row cursors proves panel separation without allocating the O(n)
  * rectangle/event/index collections used by the general sweep-line validator.
  * Offcuts are also bounds-checked here; their disjointness follows from the
  * shelf/column partition used to create them.
  */
 private fun validateHighVolumeResultGeometry(
  result: CuttingResult,
  trim: SheetEdgeTrim,
  transposed: Boolean,
  kerf: Int
 ) {
  for (sheet in result.sheets) {
   val left = trim.left.toLong()
   val top = trim.top.toLong()
   val right = sheet.sheetWidth.toLong() - trim.right
   val bottom = sheet.sheetHeight.toLong() - trim.bottom
   check(left >= 0L && top >= 0L && left < right && top < bottom) {
    "محدوده قابل برش در نقشه بزرگ معتبر نیست."
   }

   var measuredArea = 0L
   var rowKey: Long? = null
   var rowExtent = 0L
   var rowAdvanceEnd = if (transposed) top else left

   for (placement in sheet.placements) {
    check(placement.width > 0 && placement.height > 0) { "ابعاد یکی از قطعات در نقشه بزرگ معتبر نیست." }
    val x = placement.x.toLong()
    val y = placement.y.toLong()
    val panelRight = x + placement.width
    val panelBottom = y + placement.height
    check(x >= left && y >= top && panelRight <= right && panelBottom <= bottom) {
     "یکی از قطعات نقشه بزرگ از محدوده قابل برش خارج شده است."
    }

    val expectedWidth = if (placement.rotated) placement.part.height else placement.part.width
    val expectedHeight = if (placement.rotated) placement.part.width else placement.part.height
    check(placement.width == expectedWidth && placement.height == expectedHeight) {
     "ابعاد یا جهت چرخش یکی از قطعات نقشه بزرگ نادرست است."
    }

    val key = if (transposed) x else y
    val advance = if (transposed) y else x
    val advanceSize = if (transposed) placement.height.toLong() else placement.width.toLong()
    val extent = if (transposed) placement.width.toLong() else placement.height.toLong()
    if (rowKey == null || rowKey != key) {
     val priorKey = rowKey
     if (priorKey != null) {
      check(key >= priorKey + rowExtent + kerf) { "ردیف‌های نقشه بزرگ با هم تداخل دارند." }
     }
     rowKey = key
     rowExtent = 0L
     rowAdvanceEnd = if (transposed) top else left
    }
    check(advance >= rowAdvanceEnd) { "قطعات یک ردیف در نقشه بزرگ با هم تداخل دارند." }
    rowAdvanceEnd = advance + advanceSize + kerf
    rowExtent = maxOf(rowExtent, extent)
    measuredArea += placement.width.toLong() * placement.height
   }

   for (offcut in sheet.offcuts) {
    check(offcut.width > 0 && offcut.height > 0) { "ابعاد یکی از پرت‌های نقشه بزرگ معتبر نیست." }
    val x = offcut.x.toLong()
    val y = offcut.y.toLong()
    check(x >= left && y >= top && x + offcut.width <= right && y + offcut.height <= bottom) {
     "یکی از پرت‌های نقشه بزرگ از محدوده قابل استفاده خارج شده است."
    }
   }
   check(measuredArea == sheet.usedArea) { "مساحت قطعات نقشه بزرگ با مساحت مصرفی برابر نیست." }

   val rawArea = sheet.sheetWidth.toLong() * sheet.sheetHeight
   val usableArea = (right - left) * (bottom - top)
   check(sheet.trimmedAreaMm2 == rawArea - usableArea) { "مساحت لبه‌گیری نقشه بزرگ نادرست است." }

   sheet.cutSteps.forEachIndexed { index, cut ->
    check(cut.number == index + 1) { "شماره‌گذاری خطوط برش نقشه بزرگ پیوسته نیست." }
    check(cut.x1Mm.isFinite() && cut.y1Mm.isFinite() && cut.x2Mm.isFinite() && cut.y2Mm.isFinite()) {
     "مختصات یکی از خطوط برش نقشه بزرگ نامعتبر است."
    }
    check(
     cut.x1Mm >= left && cut.x1Mm <= right && cut.x2Mm >= left && cut.x2Mm <= right &&
      cut.y1Mm >= top && cut.y1Mm <= bottom && cut.y2Mm >= top && cut.y2Mm <= bottom
    ) { "یکی از خطوط برش نقشه بزرگ از محدوده قابل برش خارج شده است." }
    val validAxis = when (cut.axis) {
     CutAxis.VERTICAL -> kotlin.math.abs(cut.x1Mm - cut.x2Mm) < 0.000001 && cut.y2Mm > cut.y1Mm
     CutAxis.HORIZONTAL -> kotlin.math.abs(cut.y1Mm - cut.y2Mm) < 0.000001 && cut.x2Mm > cut.x1Mm
    }
    check(validAxis) { "جهت یا طول یکی از خطوط برش نقشه بزرگ نادرست است." }
   }
  }
 }

 private data class ShelfPlacement(
  val part: Part, val x: Int, val y: Int, val width: Int, val height: Int, val rotated: Boolean
 )
 private data class ShelfRow(
  val y: Int, val height: Int, var cursorX: Int = 0,
  val placements: MutableList<ShelfPlacement> = mutableListOf()
 )
 private data class ShelfSheet(val rows: MutableList<ShelfRow> = mutableListOf())

 /**
  * Quantity-compressed, bounded-memory fallback for very large jobs. Small and medium
  * jobs retain the deeper multi-start search. Large jobs use guillotine-compatible
  * shelves and evaluate both permitted panel orientations without expanding quantity
  * into a second million-element Part list or rescanning a growing free-rectangle list.
  */
 private fun optimizeHighVolume(
  stockW: Int, stockH: Int, kerf: Int, input: List<Part>, options: CuttingOptions,
  maxSheets: Int?, onProgress: ((Int) -> Unit)?
 ): CuttingResult {
  val active = input.filter { it.enabled && it.quantity > 0 }
  val area = compareByDescending<Part> { it.width.toLong() * it.height }
   .thenByDescending { maxOf(it.width, it.height) }
   .thenByDescending { minOf(it.width, it.height) }
   .thenBy { it.id }
  val totalPieces = active.sumOf { it.quantity.toLong() }
  val allOrderings = listOf(
   active.sortedWith(area),
   active.sortedWith(compareByDescending<Part> { maxOf(it.width, it.height) }
    .thenByDescending { it.width.toLong() * it.height }.thenBy { it.id }),
   active.sortedWith(compareByDescending<Part> { minOf(it.width, it.height) }
    .thenByDescending { it.width.toLong() * it.height }.thenBy { it.id }),
   active.sortedWith(compareByDescending<Part> { it.width }.thenByDescending { it.height }.thenBy { it.id }),
   active.sortedWith(compareByDescending<Part> { it.height }.thenByDescending { it.width }.thenBy { it.id }),
   active.sortedWith(compareByDescending<Part> { it.width.toLong() + it.height }
    .thenByDescending { it.width.toLong() * it.height }.thenBy { it.id }),
   active.sortedWith(compareByDescending<Part> { it.width.toDouble() / it.height.coerceAtLeast(1) }
    .thenByDescending { it.width.toLong() * it.height }.thenBy { it.id }),
   active.sortedWith(compareBy<Part> { it.width.toLong() * it.height }
    .thenByDescending { maxOf(it.width, it.height) }.thenBy { it.id })
  ).distinctBy { order -> order.joinToString("|") { it.id.toString() } }
  // Keep the highest-cost million-panel run bounded; medium large jobs can afford
  // a broader set of deterministic orderings and both cut-axis orientations.
  val orderings = allOrderings.take(if (totalPieces > 100_000L) 4 else 8)
  val transposeModes = highVolumeTransposeModes(options.cutOrientationPreference)
  val candidateCount = (orderings.size * transposeModes.size).coerceAtLeast(1)
  val comparator = cuttingResultComparator(options.optimizationPriority)
  var best: CuttingResult? = null
  var candidateIndex = 0
  orderings.forEach { ordering ->
   transposeModes.forEach { transpose ->
    val candidate = optimizeHighVolumeOrder(
     stockW, stockH, kerf, ordering, options, transpose, maxSheets
    ) { progress ->
     val scaled = ((candidateIndex * 100L + progress.coerceIn(0, 100)) / candidateCount)
      .toInt().coerceIn(0, 99)
     onProgress?.invoke(scaled)
    }
    candidateIndex++
    val current = best
    if (current == null || comparator.compare(candidate, current) < 0) best = candidate
   }
  }
  onProgress?.invoke(100)
  return checkNotNull(best)
 }

 private fun optimizeHighVolumeOrder(
  stockW: Int, stockH: Int, kerf: Int, ordered: List<Part>, options: CuttingOptions,
  transpose: Boolean, maxSheets: Int?, onProgress: ((Int) -> Unit)?
 ): CuttingResult {
  val trim = options.edgeTrim
  val layoutW = if (transpose) stockH - trim.top - trim.bottom else stockW - trim.left - trim.right
  val layoutH = if (transpose) stockW - trim.left - trim.right else stockH - trim.top - trim.bottom
  val minRemnant = options.minimumTrimDimensionMm
  fun validRemainder(gap: Int): Boolean = gap == 0 || (gap >= kerf && gap - kerf >= minRemnant)

  data class Orientation(val width: Int, val height: Int, val rotated: Boolean, val score: Long)
  fun orientations(part: Part): List<Triple<Int, Int, Boolean>> {
   val normal = if (transpose) Triple(part.height, part.width, false) else Triple(part.width, part.height, false)
   val choices = mutableListOf(normal)
   if (part.canRotate && part.width != part.height) {
    choices += if (transpose) Triple(part.width, part.height, true) else Triple(part.height, part.width, true)
   }
   return choices
  }
  fun chooseForRow(part: Part, row: ShelfRow): Orientation? {
   var best: Orientation? = null
   for ((w, h, rotated) in orientations(part)) {
    if (w > layoutW - row.cursorX || h > row.height) continue
    val gap = layoutW - row.cursorX - w
    if (!validRemainder(gap) || !validRemainder(row.height - h)) continue
    val base = gap.toLong() * row.height + (row.height - h).toLong() * w
    val score = base + if (options.minimizeRotations && rotated) 1_000_000_000_000L else 0L
    if (best == null || score < best.score) best = Orientation(w, h, rotated, score)
   }
   return best
  }
  fun chooseForNewRow(part: Part, y: Int): Orientation? {
   val availableH = layoutH - y
   var best: Orientation? = null
   for ((w, h, rotated) in orientations(part)) {
    if (w > layoutW || h > availableH) continue
    if (!validRemainder(layoutW - w) || !validRemainder(availableH - h)) continue
    val base = h.toLong() * 1_000_000_000L + (layoutW - w).toLong() * 1_000L
    val score = base + if (options.minimizeRotations && rotated) 1_000_000_000_000_000L else 0L
    if (best == null || score < best.score) best = Orientation(w, h, rotated, score)
   }
   return best
  }

  val builtSheets = mutableListOf<ShelfSheet>()
  var currentSheet: ShelfSheet? = null
  var currentRow: ShelfRow? = null
  val unplacedCounts = mutableMapOf<Long, Int>()
  val total = ordered.sumOf { it.quantity.toLong() }
  var processed = 0L
  var nextProgress = maxOf(1L, total / 100L)
  onProgress?.invoke(0)

  fun ensureSheet(): ShelfSheet? {
   if (currentSheet != null) return currentSheet
   if (maxSheets != null && builtSheets.size >= maxSheets) return null
   return ShelfSheet().also { builtSheets += it; currentSheet = it; currentRow = null }
  }
  fun countUnplaced(part: Part, quantity: Int) {
   if (quantity > 0) unplacedCounts[part.id] = (unplacedCounts[part.id] ?: 0) + quantity
  }

  outer@ for ((partIndex, part) in ordered.withIndex()) {
   var quantityLeft = part.quantity
   val unitPart = part.copy(quantity = 1)
   while (quantityLeft > 0) {
    val initialSheet = ensureSheet()
    if (initialSheet == null) {
     countUnplaced(part, quantityLeft)
     for (later in partIndex + 1 until ordered.size) countUnplaced(ordered[later], ordered[later].quantity)
     break@outer
    }
    var activeSheet = initialSheet

    var row = currentRow
    var orientation = row?.let { chooseForRow(part, it) }
    if (row == null || orientation == null) {
     val nextY = row?.let { it.y + it.height + kerf } ?: activeSheet.rows.lastOrNull()?.let { it.y + it.height + kerf } ?: 0
     orientation = chooseForNewRow(part, nextY)
     if (orientation == null) {
      val freshOrientation = chooseForNewRow(part, 0)
      if (freshOrientation == null) {
       if (activeSheet.rows.isEmpty()) {
        builtSheets.remove(activeSheet)
        currentSheet = null
        currentRow = null
       }
       countUnplaced(part, quantityLeft)
       processed += quantityLeft
       quantityLeft = 0
       continue
      }
      currentSheet = null
      currentRow = null
      val freshSheet = ensureSheet()
      if (freshSheet == null) {
       countUnplaced(part, quantityLeft)
       for (later in partIndex + 1 until ordered.size) countUnplaced(ordered[later], ordered[later].quantity)
       break@outer
      }
      activeSheet = freshSheet
      orientation = freshOrientation
      row = ShelfRow(0, orientation.height)
      activeSheet.rows += row
      currentRow = row
     } else {
      row = ShelfRow(nextY, orientation.height)
      activeSheet.rows += row
      currentRow = row
     }
    }

    val activeRow = checkNotNull(row)
    val selected = checkNotNull(orientation)
    activeRow.placements += ShelfPlacement(
     unitPart, activeRow.cursorX, activeRow.y, selected.width, selected.height, selected.rotated
    )
    activeRow.cursorX += selected.width + kerf
    quantityLeft--
    processed++
    if (processed >= nextProgress) {
     onProgress?.invoke((processed * 100L / total.coerceAtLeast(1L)).toInt().coerceIn(0, 99))
     nextProgress = processed + maxOf(1L, total / 100L)
    }
   }
   if (quantityLeft > 0) countUnplaced(part, quantityLeft)
  }

  val results = builtSheets.mapIndexed { sheetIndex, sheet ->
   val finalPlacements = mutableListOf<Placement>()
   val finalCuts = mutableListOf<CutStep>()
   val finalOffcuts = mutableListOf<Offcut>()
   fun addCut(axis: CutAxis, x1: Double, y1: Double, x2: Double, y2: Double, partName: String) {
    finalCuts += CutStep(finalCuts.size + 1, axis, x1, y1, x2, y2, partName)
   }

   sheet.rows.forEachIndexed { rowIndex, shelf ->
    val rowBottom = shelf.y + shelf.height
    val spaceAbove = layoutH - rowBottom
    val rowHasSeparation = rowIndex < sheet.rows.lastIndex || (spaceAbove > 0 && validRemainder(spaceAbove))
    if (rowHasSeparation) {
     if (!transpose) {
      addCut(CutAxis.HORIZONTAL, trim.left.toDouble(), rowBottom + trim.top + kerf / 2.0,
       (stockW - trim.right).toDouble(), rowBottom + trim.top + kerf / 2.0, "ردیف ${rowIndex + 1}")
     } else {
      addCut(CutAxis.VERTICAL, rowBottom + trim.left + kerf / 2.0, trim.top.toDouble(),
       rowBottom + trim.left + kerf / 2.0, (stockH - trim.bottom).toDouble(), "ردیف ${rowIndex + 1}")
     }
    }

    shelf.placements.forEach { item ->
     val actual = if (!transpose) {
      Placement(item.part, item.x + trim.left, item.y + trim.top, item.width, item.height, item.rotated)
     } else {
      Placement(item.part, item.y + trim.left, item.x + trim.top, item.height, item.width, item.rotated)
     }
     finalPlacements += actual

     val itemRight = item.x + item.width
     if (itemRight < layoutW) {
      val cutX = itemRight + kerf / 2.0
      if (!transpose) {
       addCut(CutAxis.VERTICAL, cutX + trim.left, shelf.y + trim.top.toDouble(),
        cutX + trim.left, rowBottom + trim.top.toDouble(), item.part.name)
      } else {
       addCut(CutAxis.HORIZONTAL, shelf.y + trim.left.toDouble(), cutX + trim.top,
        rowBottom + trim.left.toDouble(), cutX + trim.top, item.part.name)
      }
     }

     val topGap = shelf.height - item.height
     if (topGap > 0 && validRemainder(topGap)) {
      val remHeight = topGap - kerf
      if (!transpose) {
       if (remHeight > 0) finalOffcuts += Offcut(item.x + trim.left, item.y + item.height + kerf + trim.top, item.width, remHeight)
       val cutY = item.y + item.height + kerf / 2.0 + trim.top
       addCut(CutAxis.HORIZONTAL, item.x + trim.left.toDouble(), cutY,
        item.x + item.width + trim.left.toDouble(), cutY, item.part.name)
      } else {
       if (remHeight > 0) finalOffcuts += Offcut(item.y + item.height + kerf + trim.left, item.x + trim.top, remHeight, item.width)
       val cutX = item.y + item.height + kerf / 2.0 + trim.left
       addCut(CutAxis.VERTICAL, cutX, item.x + trim.top.toDouble(),
        cutX, item.x + item.width + trim.top.toDouble(), item.part.name)
      }
     }
    }

    val last = shelf.placements.lastOrNull()
    if (last != null) {
     val rawRightGap = layoutW - last.x - last.width
     if (rawRightGap > kerf && validRemainder(rawRightGap)) {
      val rightOffcut = rawRightGap - kerf
      if (!transpose) {
       finalOffcuts += Offcut(last.x + last.width + kerf + trim.left, shelf.y + trim.top, rightOffcut, shelf.height)
      } else {
       finalOffcuts += Offcut(shelf.y + trim.left, last.x + last.width + kerf + trim.top, shelf.height, rightOffcut)
      }
     }
    }
   }

   val lastRow = sheet.rows.lastOrNull()
   if (lastRow != null) {
    val rawTopGap = layoutH - lastRow.y - lastRow.height
    if (rawTopGap > kerf && validRemainder(rawTopGap)) {
     val topOffcut = rawTopGap - kerf
     if (!transpose) {
      finalOffcuts += Offcut(trim.left, lastRow.y + lastRow.height + kerf + trim.top, layoutW, topOffcut)
     } else {
      finalOffcuts += Offcut(lastRow.y + lastRow.height + kerf + trim.left, trim.top, topOffcut, layoutW)
     }
    }
   }

   val used = finalPlacements.sumOf { it.width.toLong() * it.height }
   val trimmedArea = stockW.toLong() * stockH -
    (stockW - trim.left - trim.right).toLong() * (stockH - trim.top - trim.bottom)
   val outputSheet = SheetResult(
    sheetIndex + 1, finalPlacements, stockW, stockH, used, finalCuts, finalOffcuts, trimmedArea
   )
   // Drop temporary shelf-placement objects as soon as the immutable output for this sheet is built.
   sheet.rows.forEach { row -> row.placements.clear() }
   outputSheet
  }
  val unplaced = ordered.mapNotNull { part ->
   val quantity = unplacedCounts[part.id] ?: 0
   if (quantity == 0) null else part.copy(quantity = quantity)
  }
  onProgress?.invoke(100)
  return CuttingResult(results, unplaced, kerf)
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
  require(placementScoringMode in 0..5) { "روش امتیازدهی چیدمان معتبر نیست." }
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
      val fitScore = placementScore(placementScoringMode, r, w, h, usableW, usableH)
      val rotationPenalty = if (options.minimizeRotations && rot) 1_000_000_000_000L else 0L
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
     val base = placementScore(placementScoringMode, initialFreeRect, width, height, usableW, usableH)
     return base + if (options.minimizeRotations && rotatedCandidate) 1_000_000_000_000L else 0L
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
    else -> rw > 0 && (rh <= 0 || rw.toLong()*r.h >= r.w.toLong()*rh)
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
  usableH: Int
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
  return when (mode) {
   1 -> unusedArea
   2 -> longSide.toLong() * 1_000_000L + shortSide
   3 -> (rect.y + height).toLong() * 1_000_000L + rect.x
   4 -> -edgeContact.toLong() * 1_000_000_000L +
    (rect.y + height).toLong() * 1_000L + rect.x
   5 -> kotlin.math.abs(gapW - gapH).toLong() * 1_000_000_000L +
    unusedArea * 1_000L + (rect.y + height)
   else -> shortSide.toLong() * 1_000_000L + longSide
  }
 }

 private const val MAX_DIMENSION_MM = 100_000
 internal const val MAX_TOTAL_PARTS = 1_000_000
 internal const val HIGH_VOLUME_THRESHOLD = 5_000
 internal const val HIGH_VOLUME_FULL_VALIDATION_LIMIT = 10_000
}
