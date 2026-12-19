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
internal fun materialEfficiencyComparator(): Comparator<CuttingResult> =
 compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
  .thenBy { it.sheets.size }
  .thenBy { it.wasteArea }
  .thenByDescending { reusableOffcutQuality(it) }
  .thenBy { result -> result.sheets.sumOf { it.cutSteps.size } }

/**
 * Explicit "fit all parts" objective: first maximize the number of physical panels
 * placed, then prefer layouts that place more panel area before considering sheet
 * count, waste and cut count.
 */
internal fun fitAllPartsComparator(): Comparator<CuttingResult> =
 compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
  .thenByDescending { result ->
   result.sheets.flatMap { sheet -> sheet.placements }
    .map { placement -> placement.part.id }.distinct().size
  }
  .thenByDescending { result ->
   result.sheets.sumOf { sheet ->
    sheet.placements.sumOf { placement -> placement.width.toLong() * placement.height }
   }
  }
  .thenBy { it.sheets.size }
  .thenBy { it.wasteArea }
  .thenByDescending { reusableOffcutQuality(it) }
  .thenBy { result -> result.sheets.sumOf { it.cutSteps.size } }

private data class FreeRect(val x: Int, val y: Int, val w: Int, val h: Int)

internal fun placementScoringModesFor(totalPieces: Long): List<Int> = when {
 totalPieces <= 100L -> listOf(0, 1, 2, 3)
 totalPieces <= 1_000L -> listOf(0, 1, 2)
 else -> listOf(0, 2)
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
  maxSheets: Int? = null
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
  val priority = options.optimizationPriority.coerceIn(0, 3)
  val comparator = when (priority) {
   1 -> compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
    .thenBy { result -> result.sheets.sumOf { it.cutSteps.size } }
    .thenBy { it.sheets.size }
    .thenBy { it.wasteArea }
    .thenByDescending { reusableOffcutQuality(it) }
   2 -> compareBy<CuttingResult> { it.unplaced.sumOf(Part::quantity) }
    .thenBy { result -> result.sheets.sumOf { it.sheetArea } }
    .thenBy { it.wasteArea }
    .thenBy { result -> result.sheets.sumOf { it.cutSteps.size } }
    .thenByDescending { reusableOffcutQuality(it) }
   3 -> fitAllPartsComparator()
   else -> materialEfficiencyComparator()
  }
  // Keep only the best candidate instead of retaining every full layout in memory.
  // Expand quantities once per part ordering, then reuse that immutable list for each
  // split and scoring mode. This removes repeated thousands-of-object allocations.
  var bestResult: CuttingResult? = null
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
     )
     val transposedOptions = strategyOptions.copy(
      cutOrientationPreference = when (strategyOptions.cutOrientationPreference) {
       1 -> 2
       2 -> 1
       else -> 0
      },
      edgeTrim = SheetEdgeTrim(
       top = strategyOptions.edgeTrim.left,
       right = strategyOptions.edgeTrim.bottom,
       bottom = strategyOptions.edgeTrim.right,
       left = strategyOptions.edgeTrim.top
      )
     )
     val transposedCandidate = transposeCuttingResult(
      optimizeSingleOrder(
       stockH,
       stockW,
       kerf,
       expandedOrder,
       transposedOptions,
       scoringMode,
       maxSheets
      )
     )
     for (evaluated in listOf(candidate, transposedCandidate)) {
      val currentBest = bestResult
      if (currentBest == null || comparator.compare(evaluated, currentBest) < 0) {
       bestResult = evaluated
      }
     }
    }
   }
  }
  val best = checkNotNull(bestResult)
  validateCuttingResultGeometry(best, options.edgeTrim)
  return best
 }

 /**
  * Search the same physical stock with its axes exchanged, then map the plan back
  * to the entered sheet orientation. This explores layouts that are missed when
  * the first guillotine split is constrained by the original width/height order.
  * Part rotation flags remain unchanged: only the sheet coordinate system is transposed.
  */
 internal fun transposeCuttingResult(result: CuttingResult): CuttingResult {
  val sheets = result.sheets.map { sheet ->
   SheetResult(
    index = sheet.index,
    placements = sheet.placements.map { placement ->
     Placement(
      part = placement.part,
      x = placement.y,
      y = placement.x,
      width = placement.height,
      height = placement.width,
      rotated = placement.rotated
     )
    },
    sheetWidth = sheet.sheetHeight,
    sheetHeight = sheet.sheetWidth,
    usedArea = sheet.usedArea,
    cutSteps = sheet.cutSteps.map { cut ->
     CutStep(
      number = cut.number,
      axis = if (cut.axis == CutAxis.VERTICAL) CutAxis.HORIZONTAL else CutAxis.VERTICAL,
      x1Mm = cut.y1Mm,
      y1Mm = cut.x1Mm,
      x2Mm = cut.y2Mm,
      y2Mm = cut.x2Mm,
      partName = cut.partName
     )
    },
    offcuts = sheet.offcuts.map { Offcut(it.y, it.x, it.height, it.width) },
    trimmedAreaMm2 = sheet.trimmedAreaMm2,
    material = sheet.material,
    grainDirection = sheet.grainDirection,
    thicknessMm = sheet.thicknessMm,
    sourceStockId = sheet.sourceStockId
   )
  }
  return CuttingResult(sheets, result.unplaced, result.kerf)
 }

 private fun optimizeSingleOrder(
  stockW: Int,
  stockH: Int,
  kerf: Int,
  input: List<Part>,
  options: CuttingOptions,
  placementScoringMode: Int,
  maxSheets: Int?
 ): CuttingResult {
  require(placementScoringMode in 0..3) { "روش امتیازدهی چیدمان معتبر نیست." }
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
  for (part in expanded) {
   data class Candidate(val s: Int, val r: Int, val rot: Boolean, val score: Long)
   var best: Candidate? = null
   for (si in free.indices) for (ri in free[si].indices) {
    val r = free[si][ri]
    for (rot in if (part.canRotate && part.width != part.height) listOf(false, true) else listOf(false)) {
     val w = if (rot) part.height else part.width
     val h = if (rot) part.width else part.height
     val gw = r.w - w; val gh = r.h - h
     val validW = gw == 0 || gw >= kerf
     val validH = gh == 0 || gh >= kerf
     if (w <= r.w && h <= r.h && validW && validH) {
      val fitScore = placementScore(placementScoringMode, r, w, h)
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
        (normalGw == 0 || normalGw >= kerf) &&
        (normalGh == 0 || normalGh >= kerf)
    val rotatedGw = usableW - part.height
    val rotatedGh = usableH - part.width
    val rotated = part.canRotate && part.height <= usableW && part.width <= usableH &&
        (rotatedGw == 0 || rotatedGw >= kerf) &&
        (rotatedGh == 0 || rotatedGh >= kerf)
    if (!normal && !rotated) { unplaced += part; continue }
    // Inventory selection only needs a candidate's first sheet. Once that sheet
    // exists, panels that do not fit its remaining free rectangles stay unplaced
    // instead of triggering expensive simulations of later sheets.
    if (maxSheets != null && placements.size >= maxSheets) { unplaced += part; continue }
    val initialFreeRect = FreeRect(0, 0, usableW, usableH)
    fun fitScore(width: Int, height: Int, rotatedCandidate: Boolean): Long {
     val base = placementScore(placementScoringMode, initialFreeRect, width, height)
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

 private fun placementScore(mode: Int, rect: FreeRect, width: Int, height: Int): Long {
  val gapW = rect.w - width
  val gapH = rect.h - height
  val shortSide = minOf(gapW, gapH)
  val longSide = maxOf(gapW, gapH)
  return when (mode) {
   1 -> rect.w.toLong() * rect.h - width.toLong() * height
   2 -> longSide.toLong() * 1_000_000L + shortSide
   3 -> (rect.y + height).toLong() * 1_000_000L + rect.x
   else -> shortSide.toLong() * 1_000_000L + longSide
  }
 }

 private const val MAX_DIMENSION_MM = 100_000
 internal const val MAX_TOTAL_PARTS = 5_000
}
