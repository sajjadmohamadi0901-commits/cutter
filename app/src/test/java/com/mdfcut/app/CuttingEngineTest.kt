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

 @Test fun rejectsMoreThanFiveThousandPhysicalPartsBeforeExpansion() {
  assertThrows(IllegalArgumentException::class.java) {
   CuttingEngine.optimize(1000, 1000, 3, listOf(Part(1, "Large order", 10, 10, 5001)))
  }
 }

 @Test fun cabinetPartsFit() {
  val p=listOf(Part(1,"Side",720,560,2),Part(2,"Shelf",680,300,3,false),Part(3,"Rail",1000,100,2))
  val r=CuttingEngine.optimize(2800,2070,3,p)
  assertTrue(r.sheets.isNotEmpty()); assertTrue(r.unplaced.isEmpty())
  assertEquals(p.sumOf { it.quantity },r.sheets.sumOf { it.placements.size }); validate(r)
 }

 @Test fun largestFreeSpaceFirstHeuristicIsSearchedForEveryJobSize() {
  assertTrue(placementScoringModesFor(25).contains(6))
  assertTrue(placementScoringModesFor(500).contains(6))
  assertTrue(placementScoringModesFor(2500).contains(6))
 }

 @Test fun oneHundredFortyFourSearchRunsCoverAllFourSplitsForEveryOrdering() {
  val pairs = (0 until 144).map { placementOrderingAndSplitFor(it, 12, 4) }
  val firstRound = pairs.take(48)
  assertEquals("The first round must visit every ordering/split pair.", 48, firstRound.toSet().size)
  assertEquals((0 until 12).toSet(), firstRound.map { it.first }.toSet())
  assertEquals((0 until 4).toSet(), firstRound.map { it.second }.toSet())
  assertTrue("Every ordering/split pair must receive exactly three candidates.", pairs.groupingBy { it }.eachCount().values.all { it == 3 })
 }

 @Test fun samplingStrideCoversAvailablePairsAndDistributesEachScoringGroup() {
  for (orderingCount in 1..12) {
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

  val orderingCount = 12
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
    "Each scoring group should spread across the 36-pair search space; gaps=$gaps",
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

 @Test fun leastWasteComparatorPrefersFewerCutsBeforeOffcutShapeOnAreaTies() {
  val part = Part(592, "Panel", 700, 700, 1, false)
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
  val squareWithMoreCuts = candidate(Offcut(700, 0, 300, 300), 4)
  val narrowWithFewerCuts = candidate(Offcut(700, 0, 100, 900), 2)
  assertTrue(
   "Cut count is the tie-break before offcut shape once unused and scrap areas tie.",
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
  val part = Part(594, "Panel", 700, 700, 1, false)
  fun candidate(cutLines: List<Pair<CutAxis, Double>>): CuttingResult {
   val cuts = cutLines.mapIndexed { index, (axis, length) ->
    if (axis == CutAxis.VERTICAL) {
     CutStep(index + 1, axis, 0.0, 0.0, 0.0, length, part.name)
    } else {
     CutStep(index + 1, axis, 0.0, 0.0, length, 0.0, part.name)
    }
   }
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

  val threeShortCuts = candidate(listOf(
   CutAxis.VERTICAL to 100.0,
   CutAxis.HORIZONTAL to 100.0,
   CutAxis.VERTICAL to 100.0
  ))
  val oneLongCut = candidate(listOf(CutAxis.VERTICAL to 400.0))
  assertEquals(totalUnusedStockArea(threeShortCuts), totalUnusedStockArea(oneLongCut))
  assertTrue(totalCutCount(threeShortCuts) > totalCutCount(oneLongCut))
  assertTrue(totalCutLengthMm(threeShortCuts) < totalCutLengthMm(oneLongCut))
  assertTrue(
   "The least-waste priority should prefer shorter total saw travel even when it requires one more cut.",
   materialEfficiencyComparator().compare(threeShortCuts, oneLongCut) < 0
  )
 } 

 @Test fun automaticShortestPathSplitChoosesTheShorterSawTravel() {
  assertEquals(true, shortestSawPathPrefersVerticalFirst(1000, 500, 300, 200))
  assertEquals(false, shortestSawPathPrefersVerticalFirst(1000, 500, 800, 100))
  assertEquals(null, shortestSawPathPrefersVerticalFirst(1000, 500, 600, 100))
 }

 @Test fun sawAwarePlacementMetricsMatchTheGeneratedLocalCuts() {
  assertEquals(2, localSawPathCutCount(1000, 500, 300, 200))
  assertEquals(800, localSawPathLengthMm(1000, 500, 300, 200, 3, 2))
  assertEquals(1200, localSawPathLengthMm(1000, 500, 300, 200, 3, 1))
  assertEquals(800, localSawPathLengthMm(1000, 500, 300, 200, 3, 3))
  assertEquals(800, localSawPathLengthMm(1000, 500, 300, 200, 3, 0))
  assertEquals(1, localSawPathCutCount(1000, 500, 1000, 200))
  assertEquals(1000, localSawPathLengthMm(1000, 500, 1000, 200, 3, 2))
  assertEquals(1, localSawPathCutCount(1000, 500, 300, 500))
  assertEquals(500, localSawPathLengthMm(1000, 500, 300, 500, 3, 1))
  assertEquals(0, localSawPathCutCount(1000, 500, 1000, 500))
  assertEquals(0, localSawPathLengthMm(1000, 500, 1000, 500, 3, 2))
 }

 @Test fun placementSearchAddsSawAwareCandidatesWithoutDroppingVerifiedModes() {
  val modes = placementScoringModesFor(100)
  assertEquals(188, modes.size)
  assertEquals((0 until 100).toList(), modes.take(100))
  assertEquals((0 until 144).map { it % 100 }, modes.take(144))
  assertEquals((100..143).toList(), modes.drop(144))
  assertEquals((0..143).toSet(), modes.toSet())
  assertEquals(188, placementScoringModesFor(500).size)
  assertEquals(100, placementScoringModesFor(501).size)
  assertEquals(100, placementScoringModesFor(1000).size)
  assertEquals(100, placementScoringModesFor(5000).size)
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
  val first = StoredOffcut(id = "stock-a", widthMm = 1000, heightMm = 500)
  val second = StoredOffcut(id = "stock-b", widthMm = 1000, heightMm = 500)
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
  val inventory = listOf(
   StoredOffcut(id = "stock-a", widthMm = 1000, heightMm = 500),
   StoredOffcut(id = "stock-b", widthMm = 1000, heightMm = 500)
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
   StoredOffcut(id = "progress-stock-1", widthMm = 1000, heightMm = 500),
   StoredOffcut(id = "progress-stock-2", widthMm = 1000, heightMm = 500)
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
  assertEquals(
   "The saw-aware search must retain the measured 123,295 mm five-order benchmark plan.",
   123295.0,
   totalCutLengthMm(canonicalResult),
   0.0
  )
 }


 @Test fun leastWasteInventorySelectionRanksActualSawTravelBeforeCutCount() {
  val panel = Part(1201, "Panel", 500, 1000, 1, canRotate = false)
  fun sheet(pathLengthMm: Double) = SheetResult(
   index = 1,
   placements = listOf(Placement(panel, 0, 0, 500, 1000, false)),
   sheetWidth = 1000,
   sheetHeight = 1000,
   usedArea = 500_000L,
   cutSteps = listOf(
    CutStep(1, CutAxis.VERTICAL, 500.0, 0.0, 500.0, pathLengthMm, "Panel")
   ),
   offcuts = listOf(Offcut(500, 0, 500, 1000))
  )

  val shorterPath = sheet(900.0)
  val longerPath = sheet(1000.0)
  assertEquals(900.0, totalCutLengthMm(shorterPath), 0.0)
  assertEquals(1000.0, totalCutLengthMm(longerPath), 0.0)
  assertTrue(inventorySheetSelectionComparator(0).compare(shorterPath, longerPath) < 0)
 }

 @Test fun leastWasteInventorySelectionPrefersSquarerReusableOffcutAfterAreaTie() {
  val panel = Part(1202, "Panel", 850, 1000, 1, canRotate = false)
  fun sheet(offcut: Offcut) = SheetResult(
   index = 1,
   placements = listOf(Placement(panel, 0, 0, 850, 1000, false)),
   sheetWidth = 1000,
   sheetHeight = 1000,
   usedArea = 850_000L,
   cutSteps = emptyList(),
   offcuts = listOf(offcut)
  )

  val squareRemnant = sheet(Offcut(700, 0, 300, 500))
  val narrowRemnant = sheet(Offcut(850, 0, 150, 1000))
  assertEquals(squareRemnant.offcutArea, narrowRemnant.offcutArea)
  assertEquals(150_000L, squareRemnant.offcutArea)
  assertTrue(reusableOffcutQuality(squareRemnant) > reusableOffcutQuality(narrowRemnant))
  assertTrue(inventorySheetSelectionComparator(0).compare(squareRemnant, narrowRemnant) < 0)
 }

 @Test fun fitAllInventorySelectionPrefersMoreDistinctPartRowsBeforeRemnantTieBreaks() {
  val first = Part(1203, "First row", 250, 500, 2, canRotate = false)
  val second = Part(1204, "Second row", 250, 500, 1, canRotate = false)
  fun sheet(placements: List<Placement>) = SheetResult(
   index = 1,
   placements = placements,
   sheetWidth = 1000,
   sheetHeight = 1000,
   usedArea = 250_000L,
   cutSteps = emptyList(),
   offcuts = emptyList()
  )

  val coversTwoRows = sheet(
   listOf(
    Placement(first, 0, 0, 250, 500, false),
    Placement(second, 250, 0, 250, 500, false)
   )
  )
  val coversOneRow = sheet(
   listOf(
    Placement(first, 0, 0, 250, 500, false),
    Placement(first, 250, 0, 250, 500, false)
   )
  )
  assertEquals(coversTwoRows.placements.size, coversOneRow.placements.size)
  assertEquals(coversTwoRows.usedArea, coversOneRow.usedArea)
  assertTrue(inventorySheetSelectionComparator(3).compare(coversTwoRows, coversOneRow) < 0)
 }

 @Test fun smallerStockPriorityStillChoosesSmallerSheetBeforeOffcutShape() {
  val panel = Part(1205, "Panel", 500, 500, 1, canRotate = false)
  fun sheet(width: Int, height: Int, offcut: Offcut) = SheetResult(
   index = 1,
   placements = listOf(Placement(panel, 0, 0, 500, 500, false)),
   sheetWidth = width,
   sheetHeight = height,
   usedArea = 250_000L,
   cutSteps = emptyList(),
   offcuts = listOf(offcut)
  )

  val smaller = sheet(800, 800, Offcut(500, 0, 300, 500))
  val larger = sheet(1000, 1000, Offcut(500, 0, 500, 500))
  assertTrue(inventorySheetSelectionComparator(2).compare(smaller, larger) < 0)
 }


 @Test fun sequentialStockOrderingsCoverEnteredLargestSmallestAndLongestSideOrders() {
  val stocks = listOf(
   SequentialStockSheet("medium", 0, 500_000L, 1300),
   SequentialStockSheet("small", 1, 200_000L, 500),
   SequentialStockSheet("large", 2, 900_000L, 1000)
  )
  val orders = sequentialStockSheetOrders(stocks)
  assertEquals(4, orders.size)
  assertEquals(listOf("medium", "small", "large"), orders[0].map { it.stockId })
  assertEquals(listOf("large", "medium", "small"), orders[1].map { it.stockId })
  assertEquals(listOf("small", "medium", "large"), orders[2].map { it.stockId })
  assertEquals(listOf("medium", "large", "small"), orders[3].map { it.stockId })
 }

 @Test fun finalSheetComparatorPrefersTheLargestReusableOffcut() {
  val panel = Part(1501, "Final panel", 500, 500, 1, canRotate = false)
  fun sheet(width: Int, height: Int, offcut: Offcut) = SheetResult(
   index = 1,
   placements = listOf(Placement(panel, 0, 0, 500, 500, false)),
   sheetWidth = width,
   sheetHeight = height,
   usedArea = 250_000L,
   cutSteps = emptyList(),
   offcuts = listOf(offcut)
  )
  val smallerOffcut = sheet(700, 600, Offcut(500, 0, 200, 600))
  val largerOffcut = sheet(1000, 800, Offcut(500, 0, 500, 800))
  assertTrue(largerOffcut.offcutArea > smallerOffcut.offcutArea)
  assertTrue(finalInventorySheetComparator().compare(largerOffcut, smallerOffcut) < 0)

  val square = sheet(700, 600, Offcut(400, 0, 300, 400))
  val strip = sheet(700, 600, Offcut(550, 0, 150, 800))
  assertEquals(square.sheetArea, strip.sheetArea)
  assertTrue(finalInventorySheetComparator().compare(square, strip) < 0)
 }

 @Test fun sequentialInventoryUsesTwoFilledSheetsAndLeavesBestRemnantOnLast() {
  val inventory = listOf(
   StoredOffcut(id = "first-small", widthMm = 700, heightMm = 600),
   StoredOffcut(id = "last-large", widthMm = 1000, heightMm = 800)
  )
  val parts = listOf(
   Part(1510, "Large panel", 800, 700, 1, canRotate = false),
   Part(1511, "Medium panel", 450, 400, 1, canRotate = false),
   Part(1512, "Small panel", 250, 300, 1, canRotate = false)
  )

  val result = optimizeFromInventory(
   inventory = inventory,
   parts = parts,
   kerfMm = 0,
   onlyOneSheet = false
  )

  assertTrue(result.unplaced.isEmpty())
  assertEquals(2, result.sheets.size)
  assertEquals(2, result.sheets.first().placements.size)
  assertEquals("last-large", result.sheets.last().sourceStockId)
  assertEquals(setOf("first-small", "last-large"), result.sheets.mapNotNull { it.sourceStockId }.toSet())
  validate(result)
 }

 @Test fun oneHundredMixedSizePvcAndGrainPanelsAreAccountedForAcrossRandomStockOrder() {
  val random = Random(20261224)
  val parts = List(100) { index ->
   val dimensions = when (index % 10) {
    0 -> 100 to 8
    1 -> random.nextInt(80, 181) to random.nextInt(500, 1001)
    2 -> random.nextInt(700, 1101) to random.nextInt(120, 301)
    3 -> random.nextInt(500, 901) to random.nextInt(400, 801)
    else -> random.nextInt(120, 751) to random.nextInt(100, 601)
   }
   val grain = when (index % 3) {
    1 -> "VERTICAL"
    2 -> "HORIZONTAL"
    else -> "NONE"
   }
   Part(
    id = 20_000L + index,
    name = "Mixed panel " + (index + 1),
    width = dimensions.first,
    height = dimensions.second,
    quantity = 1,
    canRotate = random.nextBoolean(),
    label = "P" + (index + 1),
    material = "MDF",
    grainDirection = grain,
    edgeTop = if (index % 2 == 0) "PVC" else "",
    edgeLeft = if (index % 3 == 0) "PVC" else "",
    edgeBottom = if (index % 4 == 0) "PVC" else "",
    edgeRight = if (index % 5 == 0) "PVC" else "",
    edgeBandingConfigured = true,
    thicknessMm = 16
   )
  }
  val inventory = listOf(
   StoredOffcut(id = "v-large-a", widthMm = 2800, heightMm = 2070, grainDirection = "VERTICAL"),
   StoredOffcut(id = "v-large-b", widthMm = 2800, heightMm = 2070, grainDirection = "VERTICAL"),
   StoredOffcut(id = "h-large-a", widthMm = 2800, heightMm = 2070, grainDirection = "HORIZONTAL"),
   StoredOffcut(id = "h-large-b", widthMm = 2800, heightMm = 2070, grainDirection = "HORIZONTAL"),
   StoredOffcut(id = "v-medium-a", widthMm = 2440, heightMm = 1830, grainDirection = "VERTICAL"),
   StoredOffcut(id = "v-medium-b", widthMm = 2440, heightMm = 1830, grainDirection = "VERTICAL"),
   StoredOffcut(id = "h-medium-a", widthMm = 2440, heightMm = 1830, grainDirection = "HORIZONTAL"),
   StoredOffcut(id = "h-medium-b", widthMm = 2440, heightMm = 1830, grainDirection = "HORIZONTAL"),
   StoredOffcut(id = "unknown-small-a", widthMm = 1830, heightMm = 1220, grainDirection = "UNKNOWN"),
   StoredOffcut(id = "unknown-small-b", widthMm = 1830, heightMm = 1220, grainDirection = "UNKNOWN")
  )
  val progress = mutableListOf<Int>()

  val result = optimizeFromInventory(
   inventory = inventory.shuffled(random),
   parts = parts,
   kerfMm = 3,
   onlyOneSheet = false,
   optimizationPriority = 0,
   considerMaterials = true,
   considerGrainDirection = true,
   considerThickness = true,
   onProgress = { progress += it }
  )

  val placed = result.sheets.flatMap { it.placements }
  val unplaced = result.unplaced.sumOf { it.quantity }
  assertEquals("All 100 physical panels must be accounted for.", 100, placed.size + unplaced)
  assertEquals("All 100 mixed panels should fit within the compatible stock inventory.", 0, unplaced)
  assertEquals(100, placed.size)
  assertEquals(placed.size, placed.map { it.part.id }.toSet().size)
  assertTrue(result.sheets.mapNotNull { it.sourceStockId }.toSet().size == result.sheets.size)
  assertTrue(result.sheets.all { it.sourceStockId in inventory.map { stock -> stock.id } })
  assertTrue(result.sheets.all { cuttingSheetGeometryIssues(it).isEmpty() })
  val sourceById = parts.associateBy { it.id }
  placed.forEach { placement ->
   val source = requireNotNull(sourceById[placement.part.id])
   assertEquals(source.edgeTop, placement.part.edgeTop)
   assertEquals(source.edgeLeft, placement.part.edgeLeft)
   assertEquals(source.edgeBottom, placement.part.edgeBottom)
   assertEquals(source.edgeRight, placement.part.edgeRight)
   assertEquals(source.grainDirection, placement.part.grainDirection)
   if (source.grainDirection != "NONE") assertFalse("Defined grain direction must prevent 90-degree rotation.", placement.rotated)
  }
  assertTrue(placed.any { it.part.edgeTop == "PVC" || it.part.edgeLeft == "PVC" ||
   it.part.edgeBottom == "PVC" || it.part.edgeRight == "PVC" })
  assertTrue(progress.isNotEmpty())
  assertEquals(100, progress.last())
  assertTrue(progress.zipWithNext().all { (previous, next) -> next >= previous })
  validate(result)
 }

}
