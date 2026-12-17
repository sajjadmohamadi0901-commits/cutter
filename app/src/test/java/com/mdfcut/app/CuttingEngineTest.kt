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
 @Test fun cabinetPartsFit() {
  val p=listOf(Part(1,"Side",720,560,2),Part(2,"Shelf",680,300,3,false),Part(3,"Rail",1000,100,2))
  val r=CuttingEngine.optimize(2800,2070,3,p)
  assertTrue(r.sheets.isNotEmpty()); assertTrue(r.unplaced.isEmpty())
  assertEquals(p.sumOf { it.quantity },r.sheets.sumOf { it.placements.size }); validate(r)
 }
 @Test fun rejectsOversizeAndKerfGap() {
  assertEquals(1,CuttingEngine.optimize(100,100,3,listOf(Part(1,"Big",120,90,1,false))).unplaced.size)
  assertEquals(1,CuttingEngine.optimize(1000,500,3,listOf(Part(2,"Tight",998,500,1,false))).unplaced.size)
 }
 @Test fun fullSheetHasNoInternalCut() {
  val r=CuttingEngine.optimize(1000,500,3,listOf(Part(1,"Full",1000,500,1,false)))
  assertTrue(r.sheets.single().cutSteps.isEmpty())
 }
 @Test fun fiveHundredRandomLayoutsRemainValid() {
  val random=Random(20261217)
  repeat(500) {
   val p=List(random.nextInt(1,11)) { i -> Part(i.toLong(),"R"+i,random.nextInt(80,1101),random.nextInt(50,801),random.nextInt(1,4),random.nextBoolean()) }
   val r=CuttingEngine.optimize(random.nextInt(600,1601),random.nextInt(400,1201),random.nextInt(0,7),p)
   assertEquals(p.sumOf { it.quantity },r.sheets.sumOf { it.placements.size }+r.unplaced.size); validate(r)
  }
 }
}
