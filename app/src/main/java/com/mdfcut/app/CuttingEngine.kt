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
    val edgeRight: String = ""
)
data class Placement(val part: Part, val x: Int, val y: Int, val width: Int, val height: Int, val rotated: Boolean)
data class Offcut(val x: Int, val y: Int, val width: Int, val height: Int)
enum class CutAxis { VERTICAL, HORIZONTAL }
data class CutStep(val number: Int, val axis: CutAxis, val x1Mm: Double, val y1Mm: Double, val x2Mm: Double, val y2Mm: Double, val partName: String)
data class SheetResult(val index: Int, val placements: List<Placement>, val sheetWidth: Int, val sheetHeight: Int, val usedArea: Long, val cutSteps: List<CutStep>, val offcuts: List<Offcut>) {
 val sheetArea get() = sheetWidth.toLong() * sheetHeight
 val offcutArea get() = offcuts.sumOf { it.width.toLong() * it.height }
 val wasteArea get() = sheetArea - usedArea
 val kerfAndScrapArea get() = (sheetArea - usedArea - offcutArea).coerceAtLeast(0L)
}
data class CuttingResult(val sheets: List<SheetResult>, val unplaced: List<Part>, val kerf: Int) {
 val totalArea get() = sheets.sumOf { it.sheetArea }
 val usedArea get() = sheets.sumOf { it.usedArea }
 val wastePercent get() = if (totalArea == 0L) 0.0 else 100.0 * (totalArea - usedArea) / totalArea
}
private data class FreeRect(val x: Int, val y: Int, val w: Int, val h: Int)

/** First-fit guillotine MVP. The cut list is theoretical and must be checked against the actual saw. */
object CuttingEngine {
 fun optimize(stockW: Int, stockH: Int, kerf: Int, input: List<Part>): CuttingResult {
  require(stockW > 0 && stockH > 0) { "ابعاد ورق باید مثبت باشند." }
  require(kerf >= 0) { "ضخامت تیغ نمی‌تواند منفی باشد." }
  require(input.all { it.width > 0 && it.height > 0 && it.quantity >= 0 }) { "ابعاد قطعات باید مثبت و تعداد غیرمنفی باشد." }
  val expanded = input.flatMap { p -> (0 until p.quantity).map { p.copy(id = p.id * 1000003L + it + 1L) } }.sortedByDescending { it.width.toLong() * it.height }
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
     if (w <= r.w && h <= r.h && (gw == 0 || gw >= kerf) && (gh == 0 || gh >= kerf)) {
      val score = minOf(gw, gh).toLong() * 1000000L + maxOf(gw, gh)
      if (best == null || score < best!!.score) best = Candidate(si, ri, rot, score)
     }
    }
   }
   if (best == null) {
    val normal = part.width <= stockW && part.height <= stockH && (stockW-part.width == 0 || stockW-part.width >= kerf) && (stockH-part.height == 0 || stockH-part.height >= kerf)
    val rotated = part.canRotate && part.height <= stockW && part.width <= stockH && (stockW-part.height == 0 || stockW-part.height >= kerf) && (stockH-part.width == 0 || stockH-part.width >= kerf)
    if (!normal && !rotated) { unplaced += part; continue }
    placements.add(mutableListOf()); free.add(mutableListOf(FreeRect(0,0,stockW,stockH))); cuts.add(mutableListOf())
    best = Candidate(placements.lastIndex,0,!normal && rotated,0)
   }
   val c = best!!; val r = free[c.s].removeAt(c.r)
   val w = if (c.rot) part.height else part.width
   val h = if (c.rot) part.width else part.height
   placements[c.s] += Placement(part,r.x,r.y,w,h,c.rot)
   val gw = r.w-w; val gh = r.h-h; val rw = gw-kerf; val rh = gh-kerf
   val verticalFirst = rw > 0 && (rh <= 0 || rw.toLong()*r.h >= r.w.toLong()*rh)
   val list = cuts[c.s]
   fun add(axis: CutAxis,x1:Double,y1:Double,x2:Double,y2:Double) { list += CutStep(list.size+1,axis,x1,y1,x2,y2,part.name) }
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
   val offcuts = free[i].map { Offcut(it.x,it.y,it.w,it.h) }
   SheetResult(i+1,ps.toList(),stockW,stockH,ps.sumOf { it.width.toLong()*it.height },cuts[i].toList(),offcuts)
  }
  return CuttingResult(sheets,unplaced,kerf)
 }
}
