package com.mdfcut.app

import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import kotlin.math.min

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = LocalProjectStore(applicationContext)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF155E75),
                    secondary = Color(0xFF0F766E),
                    surface = Color(0xFFF8FAFC)
                )
            ) {
                MdfCutScreen(store)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MdfCutScreen(store: LocalProjectStore) {
    val initialProjects = remember {
        store.loadProjects().ifEmpty { listOf(store.createProject("پروژه اول")) }
    }
    var projects by remember { mutableStateOf(initialProjects) }
    var activeProjectId by remember { mutableStateOf(initialProjects.first().id) }
    val activeProject = projects.firstOrNull { it.id == activeProjectId } ?: projects.first()

    var parts by remember { mutableStateOf(activeProject.parts) }
    var stockW by remember { mutableStateOf(activeProject.stockWidthMm.toString()) }
    var stockH by remember { mutableStateOf(activeProject.stockHeightMm.toString()) }
    var kerf by remember { mutableStateOf(activeProject.kerfMm.toString()) }
    var partName by remember { mutableStateOf("") }
    var partWidth by remember { mutableStateOf("") }
    var partHeight by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var rotate by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<CuttingResult?>(null) }
    var error by remember { mutableStateOf("") }

    var showProjectMenu by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var newProjectName by remember { mutableStateOf("") }

    var offcuts by remember { mutableStateOf(store.loadOffcuts()) }
    var showInventoryDialog by remember { mutableStateOf(false) }
    var offcutWidth by remember { mutableStateOf("") }
    var offcutHeight by remember { mutableStateOf("") }
    var offcutThickness by remember { mutableStateOf("16") }
    var offcutMaterial by remember { mutableStateOf("MDF") }

    LaunchedEffect(activeProjectId) {
        val selected = projects.firstOrNull { it.id == activeProjectId } ?: return@LaunchedEffect
        parts = selected.parts
        stockW = selected.stockWidthMm.toString()
        stockH = selected.stockHeightMm.toString()
        kerf = selected.kerfMm.toString()
        result = null
        error = ""
    }

    fun persistCurrentProject(partsToSave: List<Part> = parts) {
        val updated = activeProject.copy(
            stockWidthMm = stockW.toIntOrNull() ?: activeProject.stockWidthMm,
            stockHeightMm = stockH.toIntOrNull() ?: activeProject.stockHeightMm,
            kerfMm = kerf.toIntOrNull() ?: activeProject.kerfMm,
            parts = partsToSave,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        store.saveProject(updated)
        projects = projects.map { if (it.id == updated.id) updated else it }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("MDFCut", fontWeight = FontWeight.Bold)
                            Text("پروژه: ${activeProject.name}", fontSize = 11.sp)
                        }
                    },
                    actions = {
                        TextButton(onClick = { showProjectMenu = true }) { Text("پروژه‌ها") }
                        DropdownMenu(expanded = showProjectMenu, onDismissRequest = { showProjectMenu = false }) {
                            projects.forEach { project ->
                                DropdownMenuItem(
                                    text = { Text(project.name) },
                                    onClick = { activeProjectId = project.id; showProjectMenu = false }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("ساخت پروژه جدید") },
                                onClick = { showProjectMenu = false; newProjectName = ""; showNewProjectDialog = true }
                            )
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE6F2F5))) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("مدیریت برش ورق", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("اندازه‌ها به میلی‌متر هستند؛ اطلاعات پروژه و انبار روی همین گوشی ذخیره می‌شوند.", fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { newProjectName = ""; showNewProjectDialog = true }, modifier = Modifier.weight(1f)) {
                                    Text("پروژه جدید")
                                }
                                OutlinedButton(onClick = { offcuts = store.loadOffcuts(); showInventoryDialog = true }, modifier = Modifier.weight(1f)) {
                                    Text("انبار تکه‌ها (${offcuts.size})")
                                }
                            }
                        }
                    }
                }
                item { Text("ابعاد ورق خام", fontWeight = FontWeight.Bold) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        NumberField("طول", stockW, { stockW = it }, Modifier.weight(1f))
                        NumberField("عرض", stockH, { stockH = it }, Modifier.weight(1f))
                        NumberField("تیغ", kerf, { kerf = it }, Modifier.weight(0.8f))
                    }
                }
                item { HorizontalDivider() }
                item { Text("افزودن قطعه", fontWeight = FontWeight.Bold) }
                item {
                    OutlinedTextField(
                        value = partName,
                        onValueChange = { partName = it },
                        label = { Text("نام یا کد قطعه") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        NumberField("طول", partWidth, { partWidth = it }, Modifier.weight(1f))
                        NumberField("عرض", partHeight, { partHeight = it }, Modifier.weight(1f))
                        NumberField("تعداد", quantity, { quantity = it }, Modifier.weight(0.8f))
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = rotate, onCheckedChange = { rotate = it })
                        Text("چرخش ۹۰ درجه مجاز است", fontSize = 13.sp)
                    }
                }
                item {
                    Button(
                        onClick = {
                            val w = partWidth.toIntOrNull()
                            val h = partHeight.toIntOrNull()
                            val q = quantity.toIntOrNull()
                            if (w == null || h == null || q == null || w <= 0 || h <= 0 || q <= 0) {
                                error = "ابعاد و تعداد باید عدد صحیح مثبت باشند."
                            } else {
                                val newParts = parts + Part(
                                    id = System.currentTimeMillis(),
                                    name = partName.ifBlank { "قطعه ${parts.size + 1}" },
                                    width = w,
                                    height = h,
                                    quantity = q,
                                    canRotate = rotate
                                )
                                parts = newParts
                                persistCurrentProject(newParts)
                                partName = ""; partWidth = ""; partHeight = ""; quantity = "1"
                                result = null; error = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("افزودن قطعه به پروژه") }
                }
                if (error.isNotBlank()) item { Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("فهرست قطعات پروژه", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${parts.sumOf { it.quantity }} عدد", color = Color.Gray, fontSize = 12.sp)
                    }
                }
                if (parts.isEmpty()) item { Text("هنوز قطعه‌ای در این پروژه ثبت نشده است.", color = Color.Gray) }
                items(parts, key = { it.id }) { part ->
                    Card {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(part.name, fontWeight = FontWeight.SemiBold)
                                Text("${part.width} × ${part.height} mm  |  تعداد: ${part.quantity}", fontSize = 12.sp, color = Color.Gray)
                                Text(if (part.canRotate) "چرخش مجاز" else "بدون چرخش", fontSize = 10.sp, color = Color.Gray)
                            }
                            TextButton(onClick = {
                                val newParts = parts.filterNot { it.id == part.id }
                                parts = newParts
                                persistCurrentProject(newParts)
                                result = null
                            }) { Text("حذف") }
                        }
                    }
                }
                item {
                    Button(
                        enabled = parts.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val sw = stockW.toIntOrNull()
                            val sh = stockH.toIntOrNull()
                            val blade = kerf.toIntOrNull()
                            if (sw == null || sh == null || blade == null || sw <= 0 || sh <= 0 || blade < 0) {
                                error = "ابعاد ورق و ضخامت تیغ را بررسی کنید."
                            } else {
                                persistCurrentProject()
                                result = runCatching { CuttingEngine.optimize(sw, sh, blade, parts) }
                                    .onFailure { error = it.message ?: "خطا در محاسبه" }.getOrNull()
                                if (result != null) error = ""
                            }
                        }
                    ) { Text("محاسبه نقشه برش") }
                }
                result?.let { output ->
                    item { HorizontalDivider(thickness = 1.dp) }
                    item { Text("گزارش محاسبه", fontWeight = FontWeight.Bold, fontSize = 19.sp) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Metric("تعداد ورق", output.sheets.size.toString(), Modifier.weight(1f))
                            Metric("دورریز کل", "${"%.1f".format(output.wastePercent)}٪", Modifier.weight(1f))
                            Metric("قطعات جا نشده", output.unplaced.size.toString(), Modifier.weight(1f))
                        }
                    }
                    items(output.sheets, key = { it.index }) { sheet ->
                        Card {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("ورق ${sheet.index} · ${sheet.sheetWidth} × ${sheet.sheetHeight} mm", fontWeight = FontWeight.Bold)
                                SheetPreview(sheet, Modifier.fillMaxWidth().height(205.dp))
                                Text("ترتیب برش", fontWeight = FontWeight.SemiBold)
                                sheet.cutSteps.forEach { cut ->
                                    Text(
                                        "${cut.number}. ${if (cut.axis == CutAxis.VERTICAL) "عمودی" else "افقی"} · X=${cut.x1Mm} · Y=${cut.y1Mm} تا ${cut.y2Mm}",
                                        fontSize = 11.sp
                                    )
                                }
                                Text("قطعات روی ورق", fontWeight = FontWeight.SemiBold)
                                sheet.placements.forEachIndexed { i, p ->
                                    Text("P${i + 1}: ${p.part.name} · ${p.width} × ${p.height} mm · (${p.x}, ${p.y})", fontSize = 11.sp)
                                }
                                Text("تکه‌های باقی‌مانده", fontWeight = FontWeight.SemiBold)
                                sheet.offcuts.forEachIndexed { i, o ->
                                    Text("${i + 1}: ${o.width} × ${o.height} mm · (${o.x}, ${o.y})", fontSize = 11.sp)
                                }
                                Text(
                                    "سطح قطعات: ${sheet.usedArea} mm² | باقی‌مانده: ${sheet.offcutArea} mm² | پرت تیغ و ضایعات: ${sheet.kerfAndScrapArea} mm²",
                                    fontSize = 10.sp, color = Color.Gray
                                )
                            }
                        }
                    }
                    if (output.unplaced.isNotEmpty()) item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEEEE))) {
                            Column(Modifier.padding(12.dp)) {
                                Text("قطعات جا نشده", color = Color(0xFFB3261E), fontWeight = FontWeight.Bold)
                                output.unplaced.forEach { Text("${it.name}: ${it.width} × ${it.height} mm") }
                            }
                        }
                    }
                    item {
                        Text(
                            "هشدار: این نقشه یک برنامه نظری گیوتینی است. پیش از برش واقعی، لبه‌گیری، گیره‌ها، خطای دستگاه و روش ایمن کار با پنل‌بر باید توسط اپراتور بررسی شود.",
                            color = Color(0xFF8A5A16), fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            title = { Text("ساخت پروژه جدید") },
            text = {
                OutlinedTextField(
                    value = newProjectName,
                    onValueChange = { newProjectName = it },
                    label = { Text("نام پروژه یا سفارش") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newProjectName.isNotBlank(),
                    onClick = {
                        val created = store.createProject(newProjectName)
                        projects = store.loadProjects()
                        activeProjectId = created.id
                        showNewProjectDialog = false
                        result = null
                    }
                ) { Text("ساخت") }
            },
            dismissButton = { TextButton(onClick = { showNewProjectDialog = false }) { Text("انصراف") } }
        )
    }

    if (showInventoryDialog) {
        AlertDialog(
            onDismissRequest = { showInventoryDialog = false },
            title = { Text("انبار تکه‌های باقی‌مانده") },
            text = {
                Column(
                    Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("تکه‌ای را که از نظر فیزیکی اندازه‌گیری کرده‌ای ثبت کن. استفاده خودکار در محاسبه سفارش، در مرحله بعد اضافه می‌شود.", fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NumberField("طول", offcutWidth, { offcutWidth = it }, Modifier.weight(1f))
                        NumberField("عرض", offcutHeight, { offcutHeight = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(offcutMaterial, { offcutMaterial = it }, label = { Text("جنس/رنگ") }, modifier = Modifier.weight(1f), singleLine = true)
                        NumberField("ضخامت", offcutThickness, { offcutThickness = it }, Modifier.weight(1f))
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val w = offcutWidth.toIntOrNull()
                            val h = offcutHeight.toIntOrNull()
                            val t = offcutThickness.toIntOrNull()
                            if (w != null && h != null && t != null && w > 0 && h > 0 && t > 0 && offcutMaterial.isNotBlank()) {
                                store.saveOffcut(StoredOffcut(widthMm = w, heightMm = h, material = offcutMaterial.trim(), thicknessMm = t, sourceProjectId = activeProjectId))
                                offcuts = store.loadOffcuts()
                                offcutWidth = ""; offcutHeight = ""
                            }
                        }
                    ) { Text("ثبت تکه در انبار") }
                    HorizontalDivider()
                    Text("موجودی انبار: ${offcuts.size} تکه", fontWeight = FontWeight.Bold)
                    if (offcuts.isEmpty()) Text("هنوز تکه‌ای ثبت نشده است.", color = Color.Gray, fontSize = 12.sp)
                    offcuts.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${item.widthMm} × ${item.heightMm} mm", fontWeight = FontWeight.SemiBold)
                                Text("${item.material} · ضخامت ${item.thicknessMm} mm", fontSize = 11.sp, color = Color.Gray)
                            }
                            TextButton(onClick = {
                                store.deleteOffcut(item.id)
                                offcuts = store.loadOffcuts()
                            }) { Text("حذف") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showInventoryDialog = false }) { Text("بستن") } }
        )
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.all(Char::isDigit)) onChange(it) },
        label = { Text(label, fontSize = 11.sp) },
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(10.dp)) {
            Text(label, fontSize = 10.sp, color = Color.Gray)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
    }
}

@Composable
private fun SheetPreview(sheet: SheetResult, modifier: Modifier = Modifier) {
    Canvas(modifier.background(Color(0xFFF1F3F4)).padding(5.dp)) {
        val scale = min(size.width / sheet.sheetWidth, size.height / sheet.sheetHeight)
        val ox = (size.width - sheet.sheetWidth * scale) / 2f
        val oy = (size.height - sheet.sheetHeight * scale) / 2f
        drawRect(Color.White, Offset(ox, oy), Size(sheet.sheetWidth * scale, sheet.sheetHeight * scale))
        sheet.offcuts.forEach {
            drawRect(Color(0xFFDDE5E8), Offset(ox + it.x * scale, oy + it.y * scale), Size(it.width * scale, it.height * scale))
        }
        val colors = listOf(Color(0xFFD6EAF5), Color(0xFFCDE8D5), Color(0xFFFFE5BF), Color(0xFFE2D7F2), Color(0xFFF5D5D5))
        sheet.placements.forEachIndexed { index, placement ->
            val x = ox + placement.x * scale
            val y = oy + placement.y * scale
            val w = placement.width * scale
            val h = placement.height * scale
            drawRect(colors[index % colors.size], Offset(x, y), Size(w, h))
            drawRect(Color(0xFF455A64), Offset(x, y), Size(w, h), style = Stroke(1f))
        }
        sheet.cutSteps.forEach { cut ->
            drawLine(
                Color(0xFFD34B4B),
                Offset(ox + cut.x1Mm.toFloat() * scale, oy + cut.y1Mm.toFloat() * scale),
                Offset(ox + cut.x2Mm.toFloat() * scale, oy + cut.y2Mm.toFloat() * scale),
                1.2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f))
            )
        }
        drawRect(Color(0xFF263238), Offset(ox, oy), Size(sheet.sheetWidth * scale, sheet.sheetHeight * scale), style = Stroke(2f))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.DKGRAY
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        sheet.placements.forEachIndexed { index, placement ->
            val w = placement.width * scale
            val h = placement.height * scale
            if (w > 24 && h > 18) {
                paint.textSize = min(13f, min(w, h) * .25f).coerceAtLeast(7f)
                drawContext.canvas.nativeCanvas.drawText(
                    "P${index + 1}",
                    ox + (placement.x + placement.width / 2f) * scale,
                    oy + (placement.y + placement.height / 2f) * scale,
                    paint
                )
            }
        }
        paint.color = android.graphics.Color.RED
        paint.textSize = 9f
        sheet.cutSteps.forEach { cut ->
            drawContext.canvas.nativeCanvas.drawText(
                cut.number.toString(),
                ox + ((cut.x1Mm + cut.x2Mm) / 2).toFloat() * scale + 5f,
                oy + ((cut.y1Mm + cut.y2Mm) / 2).toFloat() * scale - 4f,
                paint
            )
        }
    }
}
