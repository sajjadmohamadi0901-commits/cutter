package com.mdfcut.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Paint
import android.graphics.Typeface
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.min

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val prefs = getSharedPreferences("mdfcut_local", MODE_PRIVATE)
  setContent {
   MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF155E75), secondary = Color(0xFF0F766E))) {
    MdfCutScreen(
     load = { decodeParts(prefs.getString("parts", "[]") ?: "[]") },
     save = { prefs.edit().putString("parts", encodeParts(it)).apply() }
    )
   }
  }
 }
}

private fun encodeParts(parts: List<Part>) = JSONArray().apply {
 parts.forEach { put(JSONObject().put("id",it.id).put("name",it.name).put("w",it.width).put("h",it.height).put("q",it.quantity).put("rotate",it.canRotate)) }
}.toString()

private fun decodeParts(json: String): List<Part> = runCatching {
 val a=JSONArray(json)
 (0 until a.length()).map { i -> a.getJSONObject(i).let { Part(it.getLong("id"),it.getString("name"),it.getInt("w"),it.getInt("h"),it.getInt("q"),it.optBoolean("rotate",true)) } }
}.getOrDefault(emptyList())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MdfCutScreen(load: () -> List<Part>, save: (List<Part>) -> Unit) {
 var parts by remember { mutableStateOf(load()) }
 var sw by remember { mutableStateOf("2800") }
 var sh by remember { mutableStateOf("2070") }
 var kerf by remember { mutableStateOf("3") }
 var name by remember { mutableStateOf("") }
 var w by remember { mutableStateOf("") }
 var h by remember { mutableStateOf("") }
 var qty by remember { mutableStateOf("1") }
 var rotate by remember { mutableStateOf(true) }
 var result by remember { mutableStateOf<CuttingResult?>(null) }
 var error by remember { mutableStateOf("") }
 CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
  Scaffold(topBar={ TopAppBar(title={ Column { Text("MDFCut",fontWeight=FontWeight.Bold); Text("بهینه‌سازی برش پنل‌بر · نسخه ۰.۱.۰",fontSize=11.sp) } }) }) { pad ->
   LazyColumn(Modifier.fillMaxSize().padding(pad).padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
    item { Card { Column(Modifier.padding(14.dp)) { Text("پروژه برش جدید",fontWeight=FontWeight.Bold,fontSize=18.sp); Text("آفلاین · تمام اندازه‌ها بر حسب میلی‌متر",fontSize=12.sp) } } }
    item { Text("ابعاد ورق خام",fontWeight=FontWeight.Bold) }
    item { Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
     Field("طول",sw,{sw=it},Modifier.weight(1f)); Field("عرض",sh,{sh=it},Modifier.weight(1f)); Field("تیغ",kerf,{kerf=it},Modifier.weight(.8f))
    } }
    item { HorizontalDivider() }
    item { Text("افزودن قطعه",fontWeight=FontWeight.Bold) }
    item { OutlinedTextField(name,{name=it},label={Text("نام یا کد قطعه")},modifier=Modifier.fillMaxWidth(),singleLine=true) }
    item { Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
     Field("طول",w,{w=it},Modifier.weight(1f)); Field("عرض",h,{h=it},Modifier.weight(1f)); Field("تعداد",qty,{qty=it},Modifier.weight(.8f))
    } }
    item { Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(rotate,{rotate=it}); Text("چرخش ۹۰ درجه مجاز است",fontSize=13.sp) } }
    item { Button(onClick={
     val wi=w.toIntOrNull(); val he=h.toIntOrNull(); val q=qty.toIntOrNull()
     if(wi==null||he==null||q==null||wi<=0||he<=0||q<=0) error="ابعاد و تعداد باید عدد مثبت باشند."
     else { parts=parts+Part(System.currentTimeMillis(),name.ifBlank{"قطعه "+(parts.size+1)},wi,he,q,rotate); save(parts); name=""; w=""; h=""; qty="1"; result=null; error="" }
    },modifier=Modifier.fillMaxWidth()) { Text("افزودن قطعه") } }
    if(error.isNotBlank()) item { Text(error,color=MaterialTheme.colorScheme.error) }
    item { Row(verticalAlignment=Alignment.CenterVertically) { Text("فهرست قطعات",fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f)); Text(parts.sumOf{it.quantity}.toString()+" عدد",fontSize=12.sp) } }
    if(parts.isEmpty()) item { Text("هنوز قطعه‌ای ثبت نشده است.",color=Color.Gray) }
    items(parts,key={it.id}) { p ->
     Card { Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) { Text(p.name,fontWeight=FontWeight.SemiBold); Text(p.width.toString()+" × "+p.height+" mm · تعداد "+p.quantity,fontSize=12.sp,color=Color.Gray) }
      TextButton(onClick={parts=parts.filterNot{it.id==p.id};save(parts);result=null}) { Text("حذف") }
     } }
    }
    item { Button(enabled=parts.isNotEmpty(),modifier=Modifier.fillMaxWidth(),onClick={
     val a=sw.toIntOrNull(); val b=sh.toIntOrNull(); val k=kerf.toIntOrNull()
     if(a==null||b==null||k==null||a<=0||b<=0||k<0) error="ابعاد ورق و ضخامت تیغ را بررسی کنید."
     else { result=runCatching{CuttingEngine.optimize(a,b,k,parts)}.onFailure{error=it.message?:"خطا در محاسبه"}.getOrNull(); if(result!=null)error="" }
    }) { Text("محاسبه نقشه برش") } }
    result?.let { out ->
     item { Text("گزارش محاسبه",fontSize=18.sp,fontWeight=FontWeight.Bold) }
     item { Text("تعداد ورق: "+out.sheets.size+" · دورریز: "+String.format("%.1f",out.wastePercent)+"% · قطعات جا نشده: "+out.unplaced.size) }
     items(out.sheets,key={it.index}) { sheet ->
      Card { Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
       Text("ورق "+sheet.index+" · "+sheet.sheetWidth+" × "+sheet.sheetHeight+" mm",fontWeight=FontWeight.Bold)
       SheetPreview(sheet,Modifier.fillMaxWidth().height(205.dp))
       Text("ترتیب برش",fontWeight=FontWeight.SemiBold)
       sheet.cutSteps.forEach { c -> Text(c.number.toString()+". "+(if(c.axis==CutAxis.VERTICAL)"عمودی" else "افقی")+" · X="+c.x1Mm+" · Y="+c.y1Mm+" تا "+c.y2Mm,fontSize=11.sp) }
       Text("قطعات",fontWeight=FontWeight.SemiBold)
       sheet.placements.forEachIndexed { i,p -> Text("P"+(i+1)+": "+p.part.name+" · "+p.width+" × "+p.height+" mm · ("+p.x+","+p.y+")",fontSize=11.sp) }
       Text("تکه‌های قابل استفاده",fontWeight=FontWeight.SemiBold)
       sheet.offcuts.forEachIndexed { i,o -> Text((i+1).toString()+": "+o.width+" × "+o.height+" mm",fontSize=11.sp) }
       Text("سطح قطعات "+sheet.usedArea+" mm² · باقی‌مانده "+sheet.offcutArea+" mm² · پرت تیغ و ضایعات "+sheet.kerfAndScrapArea+" mm²",fontSize=10.sp,color=Color.Gray)
      } }
     }
     if(out.unplaced.isNotEmpty()) item { Text("قطعات جا نشده: "+out.unplaced.joinToString { it.name },color=Color.Red) }
     item { Text("هشدار: نقشه و ترتیب برش نظری است. پیش از اجرای واقعی، اپراتور باید لبه‌گیری، گیره‌ها، محدودیت دستگاه و ایمنی را بررسی کند.",fontSize=11.sp,color=Color(0xFF8A5A16)) }
    }
   }
  }
 }
}

@Composable
private fun Field(label:String,value:String,onChange:(String)->Unit,modifier:Modifier=Modifier) {
 OutlinedTextField(value,onChange={v->if(v.all{it.isDigit()})onChange(v)},label={Text(label,fontSize=11.sp)},modifier=modifier,singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
}

@Composable
private fun SheetPreview(sheet:SheetResult,modifier:Modifier=Modifier) {
 Canvas(modifier.background(Color(0xFFF1F3F4)).padding(5.dp)) {
  val scale=min(size.width/sheet.sheetWidth,size.height/sheet.sheetHeight)
  val ox=(size.width-sheet.sheetWidth*scale)/2f; val oy=(size.height-sheet.sheetHeight*scale)/2f
  drawRect(Color.White,Offset(ox,oy),Size(sheet.sheetWidth*scale,sheet.sheetHeight*scale))
  sheet.offcuts.forEach { drawRect(Color(0xFFDDE5E8),Offset(ox+it.x*scale,oy+it.y*scale),Size(it.width*scale,it.height*scale)) }
  val colors=listOf(Color(0xFFD6EAF5),Color(0xFFCDE8D5),Color(0xFFFFE5BF),Color(0xFFE2D7F2),Color(0xFFF5D5D5))
  sheet.placements.forEachIndexed { i,p ->
   val x=ox+p.x*scale; val y=oy+p.y*scale; val pw=p.width*scale; val ph=p.height*scale
   drawRect(colors[i%colors.size],Offset(x,y),Size(pw,ph)); drawRect(Color.DarkGray,Offset(x,y),Size(pw,ph),style=Stroke(1f))
  }
  sheet.cutSteps.forEach { c -> drawLine(Color.Red,Offset(ox+c.x1Mm.toFloat()*scale,oy+c.y1Mm.toFloat()*scale),Offset(ox+c.x2Mm.toFloat()*scale,oy+c.y2Mm.toFloat()*scale),1.2f,pathEffect=PathEffect.dashPathEffect(floatArrayOf(5f,3f))) }
  drawRect(Color.DarkGray,Offset(ox,oy),Size(sheet.sheetWidth*scale,sheet.sheetHeight*scale),style=Stroke(2f))
  val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=android.graphics.Color.DKGRAY;textAlign=Paint.Align.CENTER;typeface=Typeface.DEFAULT_BOLD}
  sheet.placements.forEachIndexed { i,p ->
   val pw=p.width*scale; val ph=p.height*scale
   if(pw>24&&ph>18){paint.textSize=min(13f,min(pw,ph)*.25f).coerceAtLeast(7f);drawContext.canvas.nativeCanvas.drawText("P"+(i+1),ox+(p.x+p.width/2f)*scale,oy+(p.y+p.height/2f)*scale,paint)}
  }
 }
}
