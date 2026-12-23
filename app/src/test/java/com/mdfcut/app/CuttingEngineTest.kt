package com.mdfcut.app
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CuttingEngineTest {
 private fun overlaps(a: Placement,b: Placement) = a.x < b.x+b.width && a.x+a.width>b.x && a.y<b.y+b.height && a.y+a.height>b.y
 private fun validate(r: CuttingResult) {
  r.sheets.forEach { s ->
   s.placements.forEach { p -> assertTrue(p.x>=0 && p.y>=0 && p.x+p.width<=s.sheetWidth && p.y+p.height<=s.sheetHeight) }
   for (i in s.placements.indices) for (j in i+1 until s.placements.size) assertFalse(overlaps(s.placements[i],s.placements[j]))
   s.offcuts.forEach { o ->
    assertTrue(o.x>=0 && o.y>=0 && o.width>0 && o.height>0)
    assertTrue(o.x+o.width<=s.sheetWidth && o.y+o.height<=s.sheetHeight)
    s.placements.forEach { p -> assertFalse(o.x<p.x+p.width && o.x+o.width>p.x && o.y<p.y+p.height && o.y+o.height>p.y) }
   }
   assertTrue(s.kerfAndScrapArea>=0)
  }
 }
 
 @Test fun repeatedUnplacedPartQuantityIsAggregatedExactlyOnce() {
  val result = CuttingEngine.optimize(
   100, 100, 3,
   listOf(Part(41, "Oversize panel", 120, 90, 4, false))
  )
  assertTrue(result.sheets.isEmpty())
  assertEquals(1, result.unplaced.size)
  assertEquals(4, result.unplaced.single().quantity)
 }

 @Test fun disabledPartsAreNotIncludedInCuttingOrUnplacedResults() {
  val result = CuttingEngine.optimize(
   1000, 500, 3,
   listOf(Part(1, "Disabled", 200, 200, 5, enabled = false))
  )
  assertTrue(result.sheets.isEmpty())
  assertTrue(result.unplaced.isEmpty())
 }

 @Test fun rejectsUnsafeDimensionsAndDuplicateSourceIds() {
  assertThrows(IllegalArgumentException::class.java) {
   CuttingEngine.optimize(100001, 500, 3, emptyList())
  }
  assertThrows(IllegalArgumentException::class.java) {
   CuttingEngine.optimize(
    1000, 500, 3,
    listOf(Part(7, "A", 100, 100, 1), Part(7, "B", 100, 100, 1))
   )
  }
 }

   @Test fun stockFitBoundaryCasesRespectKerfAndBothAllowedOrientations() {
   data class FitCase(val width: Int, val height: Int, val canRotate: Boolean, val expectedToFit: Boolean)
   val cases = listOf(
    FitCase(2790, 80, false, true),
    FitCase(2797, 80, false, true),
    FitCase(2800, 80, false, true),
    FitCase(80, 2790, true, true),
    FitCase(2798, 80, false, false),
    FitCase(2801, 80, true, false)
   )
   cases.forEachIndexed { index, case ->
    val result = CuttingEngine.optimize(
     2800, 2070, 3,
     listOf(Part(9800L + index, "Boundary ${case.width}x${case.height}", case.width, case.height, 1, case.canRotate))
    )
    val placed = result.sheets.sumOf { it.placements.size }
    assertEquals(
     "Fit result for ${case.width}x${case.height}, rotation=${case.canRotate}",
     case.expectedToFit,
     placed == 1
    )
    assertEquals(1, placed + result.unplaced.sumOf { it.quantity })
    validate(result)
   }
  }

@Test fun rejectsMoreThanFiveThousandPhysicalPartsBeforeExpansion() {
  assertThrows(IllegalArgumentException::class.java) {
   CuttingEngine.optimize(1000, 1000, 3, listOf(Part(1, "Large order", 10, 10, 5001)))
  }
 }

 @Test fun rejectsOneHundredMillionRequestedPanelsBeforeExpansionWithoutHanging() {
  val startedAt = System.nanoTime()
  val error = assertThrows(IllegalArgumentException::class.java) {
   CuttingEngine.optimize(
    2800, 2070, 3,
    listOf(Part(2, "Extreme quantity", 600, 400, 100_000_000, false))
   )
  }
  val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000L
  assertTrue(error.message.orEmpty().contains("۵٬۰۰۰"))
  assertTrue("100-million quantity input must be rejected before expansion; took ${elapsedMillis}ms", elapsedMillis < 2_000)
  println("MDFCUT_STRESS_REJECT quantity=100000000 elapsedMs=$elapsedMillis rejectedBeforeExpansion=true")
 }

 @Test fun maximumSupportedFiveThousandPanelQuantityCompletesWithinBudget() {
  val startedAt = System.nanoTime()
  val result = CuttingEngine.optimize(
   2800, 2070, 3,
   listOf(Part(3, "Full sheet", 2800, 2070, 5_000, false)),
   maxSheets = 1
  )
  val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000L
  assertEquals(1, result.sheets.sumOf { it.placements.size })
  assertEquals(4_999, result.unplaced.sumOf { it.quantity })
  assertEquals(5_000, result.sheets.sumOf { it.placements.size } + result.unplaced.sumOf { it.quantity })
  assertTrue("5,000-panel limit test must complete within 20 seconds; took ${elapsedMillis}ms", elapsedMillis < 20_000)
  println("MDFCUT_STRESS_MAX panels=5000 placed=1 unplaced=4999 elapsedMs=$elapsedMillis")
  validate(result)
 }

 @Test fun cabinetPartsFit() {
  val p=listOf(Part(1,"Side",720,560,2),Part(2,"Shelf",680,300,3,false),Part(3,"Rail",1000,100,2))
  val r=CuttingEngine.optimize(2800,2070,3,p)
  assertTrue(r.sheets.isNotEmpty()); assertTrue(r.unplaced.isEmpty())
  assertEquals(p.sumOf { it.quantity },r.sheets.sumOf { it.placements.size }); validate(r)
 }

 @Test fun adjacentPanelsHaveOnlyTheConfiguredKerfGapLikeCutList() {
  val result = CuttingEngine.optimize(
   1000, 500, 3,
   listOf(
    Part(91, "Wide panel", 600, 500, 1, false),
    Part(92, "Narrow panel", 397, 500, 1, false)
   )
  )
  assertTrue(result.unplaced.isEmpty())
  assertEquals(1, result.sheets.size)
  val placements = result.sheets.single().placements.sortedBy { it.x }
  assertEquals(2, placements.size)
  assertEquals(0, placements[0].x)
  assertEquals(3, placements[1].x - (placements[0].x + placements[0].width))
  assertEquals(1000, placements[1].x + placements[1].width)
  assertEquals(997, placements.sumOf { it.width })
  validate(result)
 }

 @Test fun largestFreeSpaceFirstHeuristicIsSearchedForEveryJobSize() {
  assertTrue(placementScoringModesFor(25).contains(6))
  assertTrue(placementScoringModesFor(500).contains(6))
  assertTrue(placementScoringModesFor(2500).contains(6))
 }

 @Test fun twoHundredTwentyFourSearchRunsCoverAllFourteenOrderingsAndFourSplits() {
  val pairs = (0 until 224).map { placementOrderingAndSplitFor(it, 14, 4) }
  val firstRound = pairs.take(56)
  assertEquals("The first round must visit every ordering/split pair.", 56, firstRound.toSet().size)
  assertEquals((0 until 14).toSet(), firstRound.map { it.first }.toSet())
  assertEquals((0 until 4).toSet(), firstRound.map { it.second }.toSet())
  assertTrue("Every ordering/split pair must receive exactly four candidates.", pairs.groupingBy { it }.eachCount().values.all { it == 4 })
 }

 @Test fun samplingStrideCoversAvailablePairsAndDistributesEachScoringGroup() {
  for (orderingCount in 1..17) {
   for (splitCount in listOf(1, 3, 4)) {
    val pairCount = orderingCount * splitCount
    val visited = (0 until pairCount).map { strategyIndex ->
     val (ordering, split) = placementOrderingAndSplitFor(strategyIndex, orderingCount, splitCount)
     ordering * splitCount + split
    }
    assertEquals(
     "The first pairCount strategies must visit every available ordering/split pair.",
     pairCount,
     visited.toSet().size
    )
   }
  }

  val orderingCount = 14
  val splitCount = 3
  val pairCount = orderingCount * splitCount
  for (primaryObjective in 0 until 10) {
   val pairIndices = (primaryObjective * 10 until (primaryObjective + 1) * 10).map { strategyIndex ->
    val (ordering, split) = placementOrderingAndSplitFor(strategyIndex, orderingCount, splitCount)
    ordering * splitCount + split
   }
   assertEquals("Each primary objective must sample ten distinct pairs.", 10, pairIndices.toSet().size)
   val sorted = pairIndices.sorted()
   val gaps = sorted.zipWithNext { left, right -> right - left } +
    listOf(pairCount - sorted.last() + sorted.first())
   assertTrue(
    "Each scoring group should spread across the 42-pair search space; gaps=$gaps",
    gaps.maxOrNull()!! <= 7
   )
  }
 }

 @Test fun reusableOffcutQualityBreaksTiesOnlyAfterEveryPanelIsPlaced() {
  fun candidate(offcut: Offcut, unplaced: List<Part> = emptyList()): CuttingResult {
   val part = Part(590, "Panel", 700, 700, 1, false)
   val sheet = SheetResult(
    index = 1,
    placements = listOf(Placement(part, 0, 0, 700, 700, false)),
    sheetWidth = 1000,
    sheetHeight = 1000,
    usedArea = 490_000L,
    cutSteps = emptyList(),
    offcuts = listOf(offcut)
   )
   return CuttingResult(listOf(sheet), unplaced, 3)
  }
  val square = candidate(Offcut(700, 0, 300, 300))
  val narrow = candidate(Offcut(700, 0, 100, 900))
  val incomplete = candidate(
   Offcut(700, 0, 300, 300),
   listOf(Part(591, "Missing", 50, 50, 1, false))
  )
  val comparator = materialEfficiencyComparator()
  assertTrue("A square remnant is more reusable than an equal-area strip.", comparator.compare(square, narrow) < 0)
  assertTrue("A plan leaving a panel unplaced must always lose.", comparator.compare(square, incomplete) < 0)
 }

 @Test fun leastWasteComparatorUsesCutCountBeforeOffcutShapeAfterPathTies() {
  val part = Part(592, "Panel", 700, 700, 1, false)
  fun candidate(offcut: Offcut, cutLengths: List<Double>): CuttingResult {
   val cuts = cutLengths.mapIndexed { index, length ->
    CutStep(index + 1, CutAxis.VERTICAL, 700.0, 0.0, 700.0, length, part.name)
   }
   val sheet = SheetResult(
    index = 1,
    placements = listOf(Placement(part, 0, 0, 700, 700, false)),
    sheetWidth = 1000,
    sheetHeight = 1000,
    usedArea = 490_000L,
    cutSteps = cuts,
    offcuts = listOf(offcut)
   )
   return CuttingResult(listOf(sheet), emptyList(), 3)
  }
  val squareWithMoreCuts = candidate(Offcut(700, 0, 300, 300), listOf(350.0, 350.0, 350.0, 350.0))
  val narrowWithFewerCuts = candidate(Offcut(700, 0, 100, 900), listOf(700.0, 700.0))
  assertEquals(totalCutLengthMm(squareWithMoreCuts), totalCutLengthMm(narrowWithFewerCuts), 0.0)
  assertTrue(
   "Cut count breaks a saw-path tie before offcut shape.",
   materialEfficiencyComparator().compare(narrowWithFewerCuts, squareWithMoreCuts) < 0
  )
 }

 @Test fun largestFreeSpaceFirstSearchKeepsEveryPanelAndValidGeometry() {
  val parts = listOf(
   Part(601, "Main side", 1450, 720, 2, true),
   Part(602, "Wide shelf", 1100, 360, 3, true),
   Part(603, "Divider", 680, 320, 4, true),
   Part(604, "Narrow rail", 1000, 80, 6, true),
   Part(605, "Small filler", 240, 180, 12, true)
  )
  val result = CuttingEngine.optimize(2800, 2070, 3, parts)
  val expected = parts.sumOf { it.quantity }
  val accounted = result.sheets.sumOf { it.placements.size } +
   result.unplaced.sumOf { it.quantity }
  assertEquals("Every physical panel must be placed or reported unplaced.", expected, accounted)
  assertTrue("All panels in this fixture should fit.", result.unplaced.isEmpty())
  validate(result)
 }
 @Test fun rejectsOversizeAndKerfGap() {
  assertEquals(1,CuttingEngine.optimize(100,100,3,listOf(Part(1,"Big",120,90,1,false))).unplaced.size)
  assertEquals(1,CuttingEngine.optimize(1000,500,3,listOf(Part(2,"Tight",998,500,1,false))).unplaced.size)
 }
 @Test fun invalidStockIsRejectedEvenWhenPartsListIsEmpty() {
  try {
   CuttingEngine.optimize(0, 500, 3, emptyList())
   fail("Expected invalid stock dimensions to be rejected")
  } catch (_: IllegalArgumentException) {
   // Expected validation.
  }
 }

 

 @Test fun leastWastePriorityMinimizesUnusedAreaAfterAccountingForAllParts() {
  val part = Part(7, "Panel", 90, 95, 1, false)
  fun result(width: Int, height: Int): CuttingResult {
   val placement = Placement(part, 0, 0, 90, 95, false)
   val sheet = SheetResult(
    index = 1,
    placements = listOf(placement),
    sheetWidth = width,
    sheetHeight = height,
    usedArea = 8_550L,
    cutSteps = emptyList(),
    offcuts = emptyList()
   )
   return CuttingResult(listOf(sheet), emptyList(), 3)
  }
  val lessEfficient = result(100, 100)
  val moreEfficient = result(100, 95)
  val resultWithUnplaced = CuttingResult(
   listOf(moreEfficient.sheets.single()),
   listOf(Part(8, "Missing", 10, 10, 1)),
   3
  )
  val comparator = materialEfficiencyComparator()
  assertTrue(comparator.compare(moreEfficient, lessEfficient) < 0)
  assertTrue(comparator.compare(moreEfficient, resultWithUnplaced) < 0)
 }

 @Test fun publicOptimizationPrioritiesUseTheExpectedTieBreakOrder() {
  val part = Part(70, "Panel", 400, 300, 1, false)
  fun candidate(sheetWidth: Int, sheetHeight: Int, cutCount: Int): CuttingResult {
   val cuts = List(cutCount) { number ->
    CutStep(number + 1, CutAxis.VERTICAL, 400.0, 0.0, 400.0, 300.0, part.name)
   }
   val sheet = SheetResult(
    index = 1,
    placements = listOf(Placement(part, 0, 0, 400, 300, false)),
    sheetWidth = sheetWidth,
    sheetHeight = sheetHeight,
    usedArea = 120_000L,
    cutSteps = cuts,
    offcuts = emptyList()
   )
   return CuttingResult(listOf(sheet), emptyList(), 3)
  }
  val fewerCuts = candidate(1000, 800, 1)
  val lessUnusedArea = candidate(500, 600, 2)
  val smallerStock = candidate(600, 500, 2)

  assertTrue(cuttingResultComparator(1).compare(fewerCuts, lessUnusedArea) < 0)
  assertTrue(cuttingResultComparator(0).compare(lessUnusedArea, fewerCuts) < 0)
  assertTrue(cuttingResultComparator(2).compare(smallerStock, fewerCuts) < 0)
 }

 @Test fun thirdPriorityIsAcceptedByDirectOptimizerAndPreservesAllParts() {
  val parts = listOf(
   Part(1, "A", 400, 400, 2, false),
   Part(2, "B", 600, 200, 2, false)
  )
  val result = CuttingEngine.optimize(
   1000, 800, 3, parts,
   CuttingOptions(optimizationPriority = 2)
  )
  assertEquals(4, result.sheets.sumOf { it.placements.size } + result.unplaced.sumOf { it.quantity })
  validate(result)
 }

 @Test fun fitAllPartsPriorityIsAcceptedAndRejectsUnknownValues() {
  val parts = listOf(
   Part(11, "Wide", 400, 400, 2, false),
   Part(12, "Rail", 600, 200, 2, false)
  )
  val result = CuttingEngine.optimize(
   1000, 800, 3, parts,
   CuttingOptions(optimizationPriority = 3)
  )
  assertEquals(
   parts.sumOf { it.quantity },
   result.sheets.sumOf { it.placements.size } + result.unplaced.sumOf { it.quantity }
  )
  validate(result)

  assertThrows(IllegalArgumentException::class.java) {
   CuttingEngine.optimize(1000, 800, 3, parts, CuttingOptions(optimizationPriority = 4))
  }
 }

 @Test fun fitAllPartsComparatorPrefersMorePlacedPanelAreaAfterMaximizingCount() {
  fun result(part: Part, area: Long, unplaced: List<Part> = emptyList()): CuttingResult {
   val placement = Placement(part, 0, 0, part.width, part.height, false)
   val sheet = SheetResult(
    index = 1,
    placements = listOf(placement),
    sheetWidth = 100,
    sheetHeight = 100,
    usedArea = area,
    cutSteps = emptyList(),
    offcuts = emptyList()
   )
   return CuttingResult(listOf(sheet), unplaced, 3)
  }
  val smallerPanel = result(Part(21, "Small", 40, 40, 1, false), 1_600L)
  val largerPanel = result(Part(22, "Large", 80, 50, 1, false), 4_000L)
  val largerPanelWithMissingPart = result(
   Part(23, "Placed", 90, 90, 1, false),
   8_100L,
   listOf(Part(24, "Missing", 10, 10, 1, false))
  )
  val comparator = fitAllPartsComparator()

  assertTrue(comparator.compare(largerPanel, smallerPanel) < 0)
  assertTrue(comparator.compare(smallerPanel, largerPanelWithMissingPart) < 0)
 }


 @Test fun leastWasteComparatorPrefersFewerCutsBeforeInternalScrapOnUnusedAreaTies() {
  val part = Part(593, "Panel", 700, 700, 1, false)
  fun candidate(offcut: Offcut, cutCount: Int): CuttingResult {
   val cuts = List(cutCount) { number ->
    CutStep(number + 1, CutAxis.VERTICAL, 700.0, 0.0, 700.0, 700.0, part.name)
   }
   val sheet = SheetResult(
    index = 1,
    placements = listOf(Placement(part, 0, 0, 700, 700, false)),
    sheetWidth = 1000,
    sheetHeight = 1000,
    usedArea = 490_000L,
    cutSteps = cuts,
    offcuts = listOf(offcut)
   )
   return CuttingResult(listOf(sheet), emptyList(), 3)
  }

  val moreCutsLessScrap = candidate(Offcut(700, 0, 300, 300), 4)
  val fewerCutsMoreScrap = candidate(Offcut(700, 0, 200, 300), 2)
  assertEquals(totalUnusedStockArea(moreCutsLessScrap), totalUnusedStockArea(fewerCutsMoreScrap))
  assertTrue(fewerCutsMoreScrap.wasteArea > moreCutsLessScrap.wasteArea)
  assertTrue(totalCutCount(fewerCutsMoreScrap) < totalCutCount(moreCutsLessScrap))
  assertTrue(
   "The least-waste priority should use fewer cuts before MDFCut's scrap classification when total unused stock ties.",
   materialEfficiencyComparator().compare(fewerCutsMoreScrap, moreCutsLessScrap) < 0
  )
 }

 @Test fun leastWasteComparatorPrefersShorterSawPathBeforeCutCount() {
  val part = Part(595, "Panel", 700, 700, 1, false)
  fun candidate(cuts: List<CutStep>): CuttingResult {
   val sheet = SheetResult(
    index = 1,
    placements = listOf(Placement(part, 0, 0, 700, 700, false)),
    sheetWidth = 1000,
    sheetHeight = 1000,
    usedArea = 490_000L,
    cutSteps = cuts,
    offcuts = listOf(Offcut(700, 0, 300, 300))
   )
   return CuttingResult(listOf(sheet), emptyList(), 3)
  }
  val fewerCutsLongerPath = candidate(
   listOf(CutStep(1, CutAxis.VERTICAL, 0.0, 0.0, 0.0, 900.0, part.name))
  )
  val moreCutsShorterPath = candidate(
   listOf(
    CutStep(1, CutAxis.VERTICAL, 0.0, 0.0, 0.0, 400.0, part.name),
    CutStep(2, CutAxis.HORIZONTAL, 0.0, 0.0, 400.0, 0.0, part.name)
   )
  )
  assertEquals(totalUnusedStockArea(fewerCutsLongerPath), totalUnusedStockArea(moreCutsShorterPath))
  assertTrue(totalCutCount(fewerCutsLongerPath) < totalCutCount(moreCutsShorterPath))
  assertTrue(totalCutLengthMm(fewerCutsLongerPath) > totalCutLengthMm(moreCutsShorterPath))
  assertTrue(
   "The default least-waste objective should prefer a shorter saw path over one fewer cut.",
   materialEfficiencyComparator().compare(moreCutsShorterPath, fewerCutsLongerPath) < 0
  )
  assertTrue(
   "The dedicated fewest-cuts priority must still select the one-cut candidate.",
   cuttingResultComparator(1).compare(fewerCutsLongerPath, moreCutsShorterPath) < 0
  )
 }

 @Test fun leastWasteComparatorUsesTotalCutLengthAfterCutCountTies() {
  val part = Part(594, "Panel", 700, 700, 1, false)
  fun candidate(cutSegmentLengthMm: Double): CuttingResult {
   val cuts = listOf(
    CutStep(1, CutAxis.VERTICAL, 0.0, 0.0, 0.0, cutSegmentLengthMm, part.name),
    CutStep(2, CutAxis.HORIZONTAL, 0.0, 0.0, cutSegmentLengthMm, 0.0, part.name)
   )
   val sheet = SheetResult(
    index = 1,
    placements = listOf(Placement(part, 0, 0, 700, 700, false)),
    sheetWidth = 1000,
    sheetHeight = 1000,
    usedArea = 490_000L,
    cutSteps = cuts,
    offcuts = listOf(Offcut(700, 0, 300, 300))
   )
   return CuttingResult(listOf(sheet), emptyList(), 3)
  }

  val shorterPath = candidate(500.0)
  val longerPath = candidate(700.0)
  assertEquals(totalUnusedStockArea(shorterPath), totalUnusedStockArea(longerPath))
  assertEquals(totalCutCount(shorterPath), totalCutCount(longerPath))
  assertEquals(shorterPath.wasteArea, longerPath.wasteArea)
  assertTrue(totalCutLengthMm(shorterPath) < totalCutLengthMm(longerPath))
  assertTrue(
   "When sheet use and cut count tie, the plan with shorter total saw path should win.",
   materialEfficiencyComparator().compare(shorterPath, longerPath) < 0
  )
 }

 @Test fun automaticShortestPathSplitChoosesTheShorterSawTravel() {
  assertEquals(true, shortestSawPathPrefersVerticalFirst(1000, 500, 300, 200))
  assertEquals(false, shortestSawPathPrefersVerticalFirst(1000, 500, 800, 100))
  assertEquals(null, shortestSawPathPrefersVerticalFirst(1000, 500, 600, 100))
 }

 @Test fun localSawPathScoreUsesTheActualTwoCutTravelLengths() {
  assertEquals(800L, localSawPathLengthMm(1000, 500, 300, 200, true))
  assertEquals(1200L, localSawPathLengthMm(1000, 500, 300, 200, false))
  assertEquals(500L, localSawPathLengthMm(1000, 500, 300, 500, true))
  assertEquals(0L, localSawPathLengthMm(1000, 500, 1000, 500, false))
 }


 @Test fun localRemnantQualityRanksTheLargestReusableOffcutForEachSplit() {
  val verticalFirst = placementRemnantQuality(1000, 700, 600, 300, 3, true)
  val horizontalFirst = placementRemnantQuality(1000, 700, 600, 300, 3, false)

  assertEquals(277_900L, verticalFirst.largestAreaMm2)
  assertEquals(397, verticalFirst.largestShortSideMm)
  assertEquals(397_000L, horizontalFirst.largestAreaMm2)
  assertEquals(397, horizontalFirst.largestShortSideMm)
  assertTrue(
   "Horizontal-first keeps the larger single reusable remnant for this geometry.",
   horizontalFirst.largestAreaMm2 > verticalFirst.largestAreaMm2
  )
  assertEquals(
   PlacementRemnantQuality(0L, 0),
   placementRemnantQuality(1000, 700, 1000, 700, 3, true)
  )
 }

 @Test fun supplementalFortyEightSearchRunsRefineTheWinningSplitAcrossThreeOrderings() {
  for (preferredSplit in 0..3) {
   val pairs = (0 until 48).map {
    placementSupplementalOrderingAndSplitFor(it, 3, preferredSplit)
   }
   assertEquals((0 until 3).toSet(), pairs.map { it.first }.toSet())
   assertEquals(setOf(preferredSplit), pairs.map { it.second }.toSet())
   assertEquals(3, pairs.toSet().size)
   assertTrue(pairs.groupingBy { it }.eachCount().values.all { it == 16 })
  }
 }

 @Test fun remnantAwareRefinementChoosesTheBestBaselineSplitDeterministically() {
  fun candidate(sheetCount: Int): CuttingResult {
   val sheets = (1..sheetCount).map { index ->
    SheetResult(
     index = index,
     placements = emptyList(),
     sheetWidth = 1000,
     sheetHeight = 1000,
     usedArea = 0L,
     cutSteps = emptyList(),
     offcuts = emptyList()
    )
   }
   return CuttingResult(sheets, emptyList(), kerf = 3)
  }

  assertEquals(
   1,
   preferredPlacementSplitIndex(
    listOf(candidate(3), candidate(1), candidate(2)),
    materialEfficiencyComparator()
   )
  )
  assertEquals(
   0,
   preferredPlacementSplitIndex(
    listOf(candidate(2), candidate(2)),
    materialEfficiencyComparator()
   )
  )
  assertThrows(IllegalArgumentException::class.java) {
   preferredPlacementSplitIndex(emptyList(), materialEfficiencyComparator())
  }
 }

 @Test fun sawPathAndRemnantScoreModesPreserveLegacyPairsAndRefineOffcutPairs() {
  assertEquals(0 to 0, placementScoreFeaturePair(0))
  assertEquals(9 to 9, placementScoreFeaturePair(99))
  assertEquals(10 to 0, placementScoreFeaturePair(100))
  assertEquals(0 to 10, placementScoreFeaturePair(110))
  assertEquals(10 to 10, placementScoreFeaturePair(120))
  assertEquals(11 to 0, placementScoreFeaturePair(121))
  assertEquals(0 to 12, placementScoreFeaturePair(160))
  assertEquals(0 to 11, placementScoreFeaturePair(134))
  assertEquals(11 to 10, placementScoreFeaturePair(131))
  assertEquals(12 to 10, placementScoreFeaturePair(157))
  assertEquals(10 to 11, placementScoreFeaturePair(144))
  assertEquals(10 to 12, placementScoreFeaturePair(170))
  assertEquals(12 to 12, placementScoreFeaturePair(172))
  assertThrows(IllegalArgumentException::class.java) { placementScoreFeaturePair(173) }
 }

 @Test fun placementSearchExpandsSmallJobsAndCapsLargeJobRuntime() {
  val smallJobModes = placementScoringModesFor(100)
  val expectedRemnantModes = List(48) { index ->
   val offset = index % 12
   when (index / 12) {
    0 -> if (offset < 10) 100 + offset else if (offset == 10) 120 else 170
    1 -> 121 + offset
    2 -> 147 + offset
    else -> 134 + offset
   }
  }
  assertEquals(272, smallJobModes.size)
  assertEquals((0 until 168).map { it % 100 }, smallJobModes.take(168))
  assertEquals((0 until 56).map { 100 + (it % 21) }, smallJobModes.slice(168 until 224))
  assertEquals(expectedRemnantModes, smallJobModes.drop(224))
  assertEquals(158, smallJobModes.toSet().size)
  assertEquals(272, placementScoringModesFor(500).size)

  val largeJobModes = placementScoringModesFor(501)
  val expectedLargeModes =
   List(59) { (it * 13) % 100 } + 6 +
    (100..109).toList() +
    (110..119).toList() +
    List(20) { index -> if (index % 2 == 0) 121 + index / 2 else 147 + index / 2 }
  assertEquals(100, largeJobModes.size)
  assertEquals(100, largeJobModes.toSet().size)
  assertEquals(expectedLargeModes, largeJobModes)
  assertEquals(100, placementScoringModesFor(1000).size)
  assertEquals(100, placementScoringModesFor(5000).size)

  val largeJobFeatures = largeJobModes.map(::placementScoreFeaturePair)
  val largeLegacyFeatures = largeJobFeatures.take(60)
  assertEquals((0..9).toSet(), largeLegacyFeatures.map { it.first }.toSet())
  assertEquals((0..9).toSet(), largeLegacyFeatures.map { it.second }.toSet())
  assertTrue((0..9).all { feature ->
   largeLegacyFeatures.count { it.first == feature } in 5..7
  })
  assertTrue((0..9).all { feature ->
   largeLegacyFeatures.count { it.second == feature } in 5..7
  })
  assertEquals((0..12).toSet(), largeJobFeatures.map { it.first }.toSet())
  assertEquals((0..10).toSet(), largeJobFeatures.map { it.second }.toSet())

  val firstRound = (0 until 56).map { placementOrderingAndSplitFor(it, 14, 4) }
  assertEquals(56, firstRound.toSet().size)
 }
 @Test fun minimumTrimDimensionRejectsNarrowStripsDuringPlacement() {
  val panel = listOf(Part(990, "Panel with narrow remainder", 900, 400, 1, false))
  val rejected = CuttingEngine.optimize(
   1000, 500, 3, panel,
   CuttingOptions(minimumTrimDimensionMm = 100)
  )
  assertTrue(rejected.sheets.isEmpty())
  assertEquals(1, rejected.unplaced.sumOf { it.quantity })

  val accepted = CuttingEngine.optimize(
   1000, 500, 3, panel,
   CuttingOptions(minimumTrimDimensionMm = 97)
  )
  assertEquals(1, accepted.sheets.sumOf { it.placements.size })
  validate(accepted)
 }

 @Test fun expandedPlacementSearchIsDeterministicForTheSameOrder() {
  val parts = listOf(
   Part(1, "Side", 720, 560, 2, true),
   Part(2, "Shelf", 680, 300, 3, false),
   Part(3, "Rail", 1000, 100, 2, true),
   Part(4, "Drawer", 450, 250, 4, true)
  )
  val first = CuttingEngine.optimize(2800, 2070, 3, parts)
  val second = CuttingEngine.optimize(2800, 2070, 3, parts)
  fun layout(result: CuttingResult) = result.sheets.map { sheet ->
   sheet.placements.map { listOf(it.part.id.toString(), it.x.toString(), it.y.toString(), it.width.toString(), it.height.toString(), it.rotated.toString()) }
  }
  assertEquals(layout(first), layout(second))
  assertEquals(parts.sumOf { it.quantity }, first.sheets.sumOf { it.placements.size } + first.unplaced.sumOf { it.quantity })
  validate(first)
 }

 @Test fun streamingSearchPreservesEveryPhysicalPanelForRepeatedRows() {
  val parts = listOf(
   Part(101, "Side", 720, 560, 12, true),
   Part(102, "Shelf", 680, 300, 9, false),
   Part(103, "Rail", 1000, 100, 15, true),
   Part(104, "Drawer", 450, 250, 11, true),
   Part(105, "Back", 500, 400, 8, false)
  )
  val expected = parts.associate { it.id to it.quantity }
  val result = CuttingEngine.optimize(2800, 2070, 3, parts)
  val actual = (result.sheets.flatMap { it.placements.map { placement -> placement.part.id } } +
   result.unplaced.flatMap { part -> List(part.quantity) { part.id } }).groupingBy { it }.eachCount()
  assertEquals(expected, actual.mapValues { it.value })
  assertEquals(parts.sumOf { it.quantity }, result.sheets.sumOf { it.placements.size } + result.unplaced.sumOf { it.quantity })
  validate(result)
 }


 @Test fun maxSheetLimitKeepsTheFirstSheetAndReportsAllRemainingPanels() {
  val parts = listOf(Part(71, "Full sheet panel", 100, 100, 5, false))
  val firstSheetOnly = CuttingEngine.optimize(100, 100, 0, parts, maxSheets = 1)
  assertEquals(1, firstSheetOnly.sheets.size)
  assertEquals(1, firstSheetOnly.sheets.single().placements.size)
  assertEquals(4, firstSheetOnly.unplaced.single().quantity)
  assertEquals(5, firstSheetOnly.sheets.sumOf { it.placements.size } + firstSheetOnly.unplaced.sumOf { it.quantity })
  validate(firstSheetOnly)

  val unrestricted = CuttingEngine.optimize(100, 100, 0, parts)
  assertEquals(5, unrestricted.sheets.size)
  assertTrue(unrestricted.unplaced.isEmpty())
  assertThrows(IllegalArgumentException::class.java) {
   CuttingEngine.optimize(100, 100, 0, parts, maxSheets = 0)
  }
 }


 @Test fun geometryValidatorAcceptsTouchingPanelsAndOffcuts() {
  val first = Part(301, "A", 50, 100, 1, false)
  val second = Part(302, "B", 50, 100, 1, false)
  val sheet = SheetResult(
   index = 1,
   placements = listOf(
    Placement(first, 0, 0, 50, 100, false),
    Placement(second, 50, 0, 50, 100, false)
   ),
   sheetWidth = 100,
   sheetHeight = 100,
   usedArea = 10000,
   cutSteps = emptyList(),
   offcuts = emptyList()
  )
  assertTrue(cuttingSheetGeometryIssues(sheet).isEmpty())
 }

 @Test fun geometryValidatorDetectsOverlappingPanelsAndOffcuts() {
  val part = Part(311, "Panel", 60, 50, 1, false)
  val sheet = SheetResult(
   index = 1,
   placements = listOf(Placement(part, 0, 0, 60, 50, false)),
   sheetWidth = 100,
   sheetHeight = 100,
   usedArea = 3000,
   cutSteps = emptyList(),
   offcuts = listOf(Offcut(50, 0, 50, 100))
  )
  val issues = cuttingSheetGeometryIssues(sheet)
  assertTrue(issues.any { it.contains("هم‌پوشانی") })
 }

 @Test fun geometryValidatorDetectsPlacementOutsideTrimmedArea() {
  val part = Part(321, "Panel", 50, 50, 1, false)
  val sheet = SheetResult(
   index = 1,
   placements = listOf(Placement(part, 0, 10, 50, 50, false)),
   sheetWidth = 100,
   sheetHeight = 100,
   usedArea = 2500,
   cutSteps = emptyList(),
   offcuts = emptyList(),
   trimmedAreaMm2 = 1900
  )
  val issues = cuttingSheetGeometryIssues(sheet, SheetEdgeTrim(left = 10, right = 10))
  assertTrue(issues.any { it.contains("خارج شده") })
 }

 @Test fun geometryValidatorDetectsInvalidCutAxisAndNumbering() {
  val part = Part(331, "Panel", 50, 50, 1, false)
  val sheet = SheetResult(
   index = 1,
   placements = listOf(Placement(part, 0, 0, 50, 50, false)),
   sheetWidth = 100,
   sheetHeight = 100,
   usedArea = 2500,
   cutSteps = listOf(CutStep(2, CutAxis.VERTICAL, 10.0, 10.0, 20.0, 80.0, "Panel")),
   offcuts = emptyList()
  )
  val issues = cuttingSheetGeometryIssues(sheet)
  assertTrue(issues.any { it.contains("شماره‌گذاری") })
  assertTrue(issues.any { it.contains("جهت یا طول") })
 }

 @Test fun generatedPlansPassRuntimeGeometryValidationWithAndWithoutEdgeTrim() {
  val parts = listOf(
   Part(341, "Side", 720, 560, 2, true),
   Part(342, "Shelf", 680, 300, 3, false),
   Part(343, "Rail", 1000, 100, 2, true),
   Part(344, "Drawer", 450, 250, 4, true)
  )
  val standard = CuttingEngine.optimize(2800, 2070, 3, parts)
  validateCuttingResultGeometry(standard)
  val trimmed = CuttingEngine.optimize(
   2800, 2070, 3, parts,
   CuttingOptions(edgeTrim = SheetEdgeTrim(top = 10, right = 12, bottom = 8, left = 15))
  )
  validateCuttingResultGeometry(trimmed, SheetEdgeTrim(top = 10, right = 12, bottom = 8, left = 15))
 }


 @Test fun fullSheetHasNoInternalCut() {
  val r=CuttingEngine.optimize(1000,500,3,listOf(Part(1,"Full",1000,500,1,false)))
  assertTrue(r.sheets.single().cutSteps.isEmpty())
 }


 @Test fun equalAreaOffcutsPreferTheLargerAndSquarerReusableRemnant() {
  fun result(offcut: Offcut) = CuttingResult(
   sheets = listOf(
    SheetResult(
     index = 1,
     placements = emptyList(),
     sheetWidth = 1000,
     sheetHeight = 1000,
     usedArea = 0L,
     cutSteps = emptyList(),
     offcuts = listOf(offcut)
    )
   ),
   unplaced = emptyList(),
   kerf = 3
  )

  val square = reusableOffcutQuality(result(Offcut(0, 0, 300, 300)))
  val narrowStrip = reusableOffcutQuality(result(Offcut(0, 0, 100, 900)))

  assertEquals(90_000L, square.largestAreaMm2)
  assertEquals(square.largestAreaMm2, narrowStrip.largestAreaMm2)
  assertEquals(300, square.largestShortSideMm)
  assertEquals(100, narrowStrip.largestShortSideMm)
  assertTrue(square > narrowStrip)
 }

 @Test fun layoutsWithoutReusableOffcutsHaveNeutralQuality() {
  val result = CuttingResult(sheets = emptyList(), unplaced = emptyList(), kerf = 3)
  assertEquals(ReusableOffcutQuality(0L, 0), reusableOffcutQuality(result))
 }

 @Test fun reusableOffcutsAreNotCountedAsUnrecoverableWaste() {
  val result = CuttingEngine.optimize(1000, 500, 0, listOf(Part(10, "Half sheet", 500, 500, 1, false)))
  assertEquals(1, result.sheets.size)
  assertEquals(250000L, result.usedArea)
  assertEquals(250000L, result.reusableOffcutArea)
  assertEquals(0L, result.wasteArea)
  assertEquals(0.0, result.wastePercent, 0.0001)
  validate(result)
 }

 @Test fun multiOrderSearchNeverDropsAPlaceablePart() {
  val parts = listOf(
   Part(1, "Tall", 180, 900, 2, true),
   Part(2, "Wide", 900, 180, 2, true),
   Part(3, "Square", 450, 450, 2, true),
   Part(4, "Narrow", 120, 700, 3, true)
  )
  val result = CuttingEngine.optimize(1000, 1000, 3, parts)
  assertEquals(parts.sumOf { it.quantity }, result.sheets.sumOf { it.placements.size } + result.unplaced.sumOf { it.quantity })
  validate(result)
 }

 @Test fun oneThousandFractionalCentimetrePanelsCompleteWithoutDroppingPieces() {
  val dimensionsInCentimetres = listOf(
   "35.5" to "55.2",
   "36.1" to "54.7",
   "34.8" to "56.3",
   "37.2" to "52.5",
   "33.9" to "57.1"
  )
  val parts = dimensionsInCentimetres.mapIndexed { index, (widthCm, heightCm) ->
   val widthMm = requireNotNull(MeasurementUnits.toMillimetres(widthCm, MeasurementUnits.CM))
   val heightMm = requireNotNull(MeasurementUnits.toMillimetres(heightCm, MeasurementUnits.CM))
   Part(1500L + index, "Decimal panel $index", widthMm, heightMm, 200, canRotate = false)
  }

  assertEquals(355, parts.first().width)
  assertEquals(552, parts.first().height)
  val startedAt = System.nanoTime()
  val result = CuttingEngine.optimize(2800, 2070, 3, parts)
  val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000L

  val placedCount = result.sheets.sumOf { it.placements.size }
  val unplacedCount = result.unplaced.sumOf { it.quantity }
  assertEquals(1_000, placedCount + unplacedCount)
  assertTrue("The 1,000-panel stress run must complete within 30 seconds; took ${elapsedMillis}ms", elapsedMillis < 30_000)
  assertTrue(result.sheets.isNotEmpty())
  println(
   "MDFCUT_LARGE_JOB_BENCHMARK panels=1000 placed=$placedCount unplaced=$unplacedCount" +
    " sheets=${result.sheets.size} cuts=${totalCutCount(result)}" +
    " cutLengthMm=${"%.0f".format(java.util.Locale.US, totalCutLengthMm(result))}" +
    " wasteArea=${result.wasteArea} reusableOffcutArea=${result.reusableOffcutArea}" +
    " elapsedMs=$elapsedMillis"
  )
  validate(result)
 }

 @Test fun fiveHundredRandomLayoutsRemainValid() {
  val random=Random(20261217)
  repeat(500) {
   val p=List(random.nextInt(1,11)) { i -> Part(i.toLong(),"R"+i,random.nextInt(80,1101),random.nextInt(50,801),random.nextInt(1,4),random.nextBoolean()) }
   val r=CuttingEngine.optimize(random.nextInt(600,1601),random.nextInt(400,1201),random.nextInt(0,7),p)
   assertEquals(p.sumOf { it.quantity },r.sheets.sumOf { it.placements.size }+r.unplaced.sumOf { it.quantity }); validate(r)
  }
 }
 @Test fun inventoryLayoutsKeepTheExactPhysicalStockIdTheyConsume() {
  val first = StoredOffcut(id = "stock-a", widthMm = 500, heightMm = 1000)
  val second = StoredOffcut(id = "stock-b", widthMm = 500, heightMm = 1000)
  val parts = listOf(Part(901, "Full sheet", 1000, 500, 2, false))

  val result = optimizeFromInventory(
   inventory = listOf(first, second),
   parts = parts,
   kerfMm = 0,
   onlyOneSheet = false
  )

  assertEquals(2, result.sheets.size)
  assertEquals(setOf("stock-a", "stock-b"), result.sheets.mapNotNull { it.sourceStockId }.toSet())
  assertTrue(result.unplaced.isEmpty())
 }

 @Test fun oneSheetModeMarksOnlyTheSelectedInventorySheetAsConsumed() {
  // Inventory stores visible Width × Length; the engine consumes Length × Width.
  val inventory = listOf(
   StoredOffcut(id = "stock-a", widthMm = 500, heightMm = 1000),
   StoredOffcut(id = "stock-b", widthMm = 500, heightMm = 1000)
  )
  val result = optimizeFromInventory(
   inventory = inventory,
   parts = listOf(Part(902, "Full sheet", 1000, 500, 2, false)),
   kerfMm = 0,
   onlyOneSheet = true
  )

  assertEquals(1, result.sheets.size)
  assertTrue(inventory.any { it.id == result.sheets.single().sourceStockId })
  assertEquals(1, result.unplaced.single().quantity)
 }




 @Test fun benchmarkOneHundredUniquePanelsFromSharedCutListOptimizerCsv() {
  val csv = requireNotNull(javaClass.getResourceAsStream("/benchmark100parts.csv")) {
   "Missing shared 100-panel benchmark CSV."
  }.bufferedReader().use { it.readText() }
  val rows = CsvExchange.decode(csv)
  assertEquals(101, rows.size)
  assertEquals(listOf("Length", "Width", "Quantity"), rows.first())
  val parts = rows.drop(1).mapIndexed { index, row ->
   Part(index + 1L, "P%03d".format(index + 1), row[0].toInt(), row[1].toInt(), row[2].toInt(), canRotate = true)
  }
  assertEquals(100, parts.size)
  assertEquals(100, parts.map { "${it.width}x${it.height}" }.toSet().size)
  assertEquals(100, parts.sumOf { it.quantity })
  val result = CuttingEngine.optimize(
   2800, 2070, 3, parts,
   CuttingOptions(optimizationPriority = 0),
   maxSheets = 10
  )
  val placed = result.sheets.sumOf { it.placements.size }
  val unplaced = result.unplaced.sumOf { it.quantity }
  assertEquals("Every input panel must be accounted for.", 100, placed + unplaced)
  assertEquals("The 100 reference panels should fit on ten stock sheets.", 0, unplaced)
  validate(result)
  val offcutArea = result.reusableOffcutArea
  val panelPercent = if (result.totalArea == 0L) 0.0 else 100.0 * result.usedArea / result.totalArea
  val offcutPercent = if (result.totalArea == 0L) 0.0 else 100.0 * offcutArea / result.totalArea
  val cutLengthMm = result.sheets.sumOf { sheet ->
   sheet.cutSteps.sumOf { step ->
    kotlin.math.abs(step.x2Mm - step.x1Mm) + kotlin.math.abs(step.y2Mm - step.y1Mm)
   }
  }
  println(
   "MDFCUT_BENCHMARK_100 sheets=${result.sheets.size} placed=$placed unplaced=$unplaced" +
    " cuts=${result.sheets.sumOf { it.cutSteps.size }}" +
    " cutLengthMm=${"%.0f".format(java.util.Locale.US, cutLengthMm)}" +
    " panelArea=${result.usedArea} panelPercent=${"%.2f".format(java.util.Locale.US, panelPercent)}" +
    " offcutArea=$offcutArea offcutPercent=${"%.2f".format(java.util.Locale.US, offcutPercent)}" +
    " reusableOffcuts=${result.sheets.sumOf { it.offcuts.size }}" +
    " kerfAndScrapArea=${result.wasteArea}" +
    " wastePercent=${"%.2f".format(java.util.Locale.US, result.wastePercent)}"
  )
 }

 @Test fun optimizerReportsMonotonicProgressAndFinishesAtOneHundredPercent() {
  val progress = mutableListOf<Int>()
  val parts = listOf(
   Part(801, "Side", 720, 560, 2, true),
   Part(802, "Shelf", 680, 300, 3, false),
   Part(803, "Rail", 1000, 100, 2, true)
  )

  val result = CuttingEngine.optimize(
   2800, 2070, 3, parts,
   onProgress = { progress += it }
  )

  assertTrue(progress.isNotEmpty())
  assertEquals(100, progress.last())
  assertTrue(progress.all { it in 0..100 })
  assertTrue(
   "Optimizer progress must never move backwards.",
   progress.zipWithNext().all { (previous, next) -> next >= previous }
  )
  assertTrue(result.sheets.isNotEmpty())
  assertEquals(
   parts.sumOf { it.quantity },
   result.sheets.sumOf { it.placements.size } + result.unplaced.sumOf { it.quantity }
  )
  validate(result)
 }

 @Test fun inventoryOptimizerReportsMonotonicProgressAndFinishesAtOneHundredPercent() {
  val progress = mutableListOf<Int>()
  val inventory = listOf(
   StoredOffcut(id = "progress-stock-1", widthMm = 500, heightMm = 1000),
   StoredOffcut(id = "progress-stock-2", widthMm = 500, heightMm = 1000)
  )
  val parts = listOf(Part(811, "Full sheet panel", 1000, 500, 2, false))

  val result = optimizeFromInventory(
   inventory = inventory,
   parts = parts,
   kerfMm = 0,
   onlyOneSheet = false,
   onProgress = { progress += it }
  )

  assertTrue(progress.isNotEmpty())
  assertEquals(100, progress.last())
  assertTrue(progress.all { it in 0..100 })
  assertTrue(
   "Inventory-search progress must never move backwards.",
   progress.zipWithNext().all { (previous, next) -> next >= previous }
  )
  assertEquals(2, result.sheets.size)
  assertTrue(result.unplaced.isEmpty())
 }
 @Test fun oneHundredSeededRandomWorkshopDatasetsRemainGeometricallyValid() {
  val random = Random(20261221)
  val stockSizes = listOf(
   1220 to 1220,
   1830 to 1220,
   2440 to 1830,
   2800 to 2070
  )
  var datasetsCompleted = 0
  var totalPanels = 0
  var totalPlaced = 0
  var totalUnplaced = 0
  var totalSheets = 0

  repeat(100) { caseIndex ->
   val (stockW, stockH) = stockSizes[random.nextInt(stockSizes.size)]
   val rowCount = random.nextInt(8, 18)
   val parts = List(rowCount) { row ->
    val (width, height) = when (caseIndex % 5) {
     0 -> random.nextInt(120, minOf(1200, stockW) + 1) to
      random.nextInt(100, minOf(900, stockH) + 1)
     1 -> random.nextInt(25, minOf(180, stockW) + 1) to
      random.nextInt(400, minOf(1700, stockH) + 1)
     2 -> random.nextInt(80, minOf(500, stockW) + 1) to
      random.nextInt(60, minOf(350, stockH) + 1)
     3 -> random.nextInt(700, minOf(2200, stockW) + 1) to
      random.nextInt(35, minOf(160, stockH) + 1)
     else -> random.nextInt(150, minOf(1500, stockW) + 1) to
      random.nextInt(120, minOf(1000, stockH) + 1)
    }
    Part(
     id = 100_000L + caseIndex * 100L + row,
     name = "Random ${caseIndex + 1}-${row + 1}",
     width = width,
     height = height,
     quantity = random.nextInt(1, 5),
     canRotate = random.nextBoolean()
    )
   }
   val kerf = listOf(0, 3, 4, 5)[random.nextInt(4)]
   val options = CuttingOptions(
    minimumTrimDimensionMm = listOf(0, 30, 50)[random.nextInt(3)],
    cutOrientationPreference = random.nextInt(0, 3)
   )

   val result = CuttingEngine.optimize(stockW, stockH, kerf, parts, options)
   val expectedPanels = parts.sumOf { it.quantity }
   val placedPanels = result.sheets.sumOf { it.placements.size }
   val unplacedPanels = result.unplaced.sumOf { it.quantity }

   assertEquals(
    "Dataset ${caseIndex + 1} must account for every physical panel.",
    expectedPanels,
    placedPanels + unplacedPanels
   )
   assertTrue(
    "Dataset ${caseIndex + 1} must not contain invalid sheet geometry.",
    result.sheets.all { cuttingSheetGeometryIssues(it, options.edgeTrim).isEmpty() }
   )
   validate(result)

   datasetsCompleted++
   totalPanels += expectedPanels
   totalPlaced += placedPanels
   totalUnplaced += unplacedPanels
   totalSheets += result.sheets.size
  }

  assertEquals(100, datasetsCompleted)
  assertTrue(totalPanels >= 1_000)
  assertEquals(totalPanels, totalPlaced + totalUnplaced)
  println(
   "MDFCUT_RANDOM_BENCHMARK datasets=100 panels=$totalPanels placed=$totalPlaced" +
    " unplaced=$totalUnplaced sheets=$totalSheets"
  )
 }

 @Test fun benchmarkSameHundredPanelsAcrossFiveDeterministicInputOrders() {
  val csv = requireNotNull(javaClass.getResourceAsStream("/benchmark100parts.csv")) {
   "Missing shared 100-panel benchmark CSV."
  }.bufferedReader().use { it.readText() }
  val rows = CsvExchange.decode(csv)
  assertEquals(101, rows.size)
  val source = rows.drop(1).mapIndexed { index, row ->
   index to Part(index + 1L, "P%03d".format(index + 1), row[0].toInt(), row[1].toInt(), row[2].toInt(), canRotate = true)
  }
  val variants = listOf(
   "01-original" to source,
   "02-reversed" to source.reversed(),
   "03-rotate-20" to (source.drop(20) + source.take(20)),
   "04-area-ascending" to source.sortedWith(
    compareBy<Pair<Int, Part>> { it.second.width.toLong() * it.second.height }.thenBy { it.first }
   ),
   "05-long-side-descending" to source.sortedWith(
    compareByDescending<Pair<Int, Part>> { maxOf(it.second.width, it.second.height) }
     .thenByDescending { it.second.width.toLong() * it.second.height }
     .thenBy { it.first }
   )
  )
  assertEquals(5, variants.map { it.second.map { entry -> entry.first } }.toSet().size)
  val results = mutableListOf<CuttingResult>()

  for ((runIndex, variant) in variants.withIndex()) {
   val (orderName, ordered) = variant
   val parts = ordered.map { it.second }
   val startedAt = System.nanoTime()
   val result = CuttingEngine.optimize(
    2800, 2070, 3, parts,
    CuttingOptions(optimizationPriority = 0),
    maxSheets = 10
   )
   val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
   val placed = result.sheets.sumOf { it.placements.size }
   val unplaced = result.unplaced.sumOf { it.quantity }
   assertEquals("Run ${runIndex + 1} must account for every physical panel.", 100, placed + unplaced)
   assertEquals("Run ${runIndex + 1} should place all 100 panels.", 0, unplaced)
   validate(result)
   results += result
   println(
    "MDFCUT_FIVE_ORDER_BENCHMARK run=${runIndex + 1} order=$orderName" +
     " sheets=${result.sheets.size} placed=$placed unplaced=$unplaced" +
     " cuts=${totalCutCount(result)}" +
     " cutLengthMm=${"%.0f".format(java.util.Locale.US, totalCutLengthMm(result))}" +
     " panelArea=${result.usedArea} offcutArea=${result.reusableOffcutArea}" +
     " kerfAndScrapArea=${result.wasteArea}" +
     " reusableOffcuts=${result.sheets.sumOf { it.offcuts.size }}" +
     " elapsedMs=$elapsedMs"
   )
  }

  val canonicalResult = results.first()
  for ((index, candidate) in results.drop(1).withIndex()) {
   assertEquals(
    "Run ${index + 2} must return the same canonical sheet plan regardless of input row order.",
    canonicalResult.sheets,
    candidate.sheets
   )
   assertEquals(
    "Run ${index + 2} must preserve the same total saw-path length.",
    totalCutLengthMm(canonicalResult),
    totalCutLengthMm(candidate),
    0.0
   )
  }
  assertTrue(
   "The saw-path-aware search must not regress from the verified 164,462 mm benchmark plan.",
   totalCutLengthMm(canonicalResult) <= 164462.0
  )
 }


 @Test fun inventoryStockAxisAdapterPlaces279By8PanelInBothVisibleStockOrientations() {
  val part = Part(27908, "279 x 8 panel", 2790, 80, 1, false)

  // Visible inventory columns Width=2070, Length=2800 become engine X=2800, Y=2070.
  val lengthwiseStock = StoredOffcut(
   id = "stock-279x8-lengthwise",
   widthMm = 2070,
   heightMm = 2800
  )
  val lengthwiseResult = optimizeFromInventory(
   inventory = listOf(lengthwiseStock),
   parts = listOf(part),
   kerfMm = 3,
   onlyOneSheet = false
  )
  assertEquals("2790 x 80 mm must fit on a 2800 x 2070 mm sheet.", 1,
   lengthwiseResult.sheets.sumOf { it.placements.size })
  assertTrue(lengthwiseResult.unplaced.isEmpty())
  validate(lengthwiseResult)

  // Reversing the visible stock axes must still work when the part may rotate.
  val crosswiseStock = StoredOffcut(
   id = "stock-279x8-crosswise",
   widthMm = 2800,
   heightMm = 2070
  )
  val rotatablePart = part.copy(id = 27909, canRotate = true)
  val crosswiseResult = optimizeFromInventory(
   inventory = listOf(crosswiseStock),
   parts = listOf(rotatablePart),
   kerfMm = 3,
   onlyOneSheet = false
  )
  assertEquals("A rotatable 2790 x 80 mm panel must fit after the stock axes are reversed.", 1,
   crosswiseResult.sheets.sumOf { it.placements.size })
  assertTrue(crosswiseResult.unplaced.isEmpty())
  validate(crosswiseResult)
 }

}
