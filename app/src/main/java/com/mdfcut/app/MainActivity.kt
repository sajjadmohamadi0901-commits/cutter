package com.mdfcut.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import kotlin.math.min
import kotlin.math.sqrt

private val HeaderDark = Color(0xFF263238)
private val SectionGray = Color(0xFFD6D6D6)
private val LineGray = Color(0xFFBDBDBD)
private val Blue = Color(0xFF1976D2)
private val Red = Color(0xFFC62828)


internal data class TableRowDraft(
    val id: Long,
    val length: String = "",
    val width: String = "",
    val quantity: String = "",
    val bandingType: String = "",
    val bandingEdited: Boolean = false,
    val edgeTop: String = "",
    val edgeLeft: String = "",
    val edgeBottom: String = "",
    val edgeRight: String = "",
    val edgeBandingConfigured: Boolean = false,
    val material: String = "",
    val thickness: String = "",
    val grainDirection: String = "UNKNOWN",
    val enabled: Boolean = true,
    val label: String = ""
)


internal data class StockInventoryBatchKey(
    val widthMm: Int,
    val heightMm: Int,
    val material: String,
    val thicknessMm: Int,
    val grainDirection: String,
    val sourceProjectId: String?,
    val enabled: Boolean,
    val label: String
)

internal data class StockInventoryBatch(val items: List<StoredOffcut>) {
    val representative: StoredOffcut get() = items.first()
    val quantity: Int get() = items.size
}

internal fun groupStockInventoryBatches(items: List<StoredOffcut>): List<StockInventoryBatch> {
    val grouped = linkedMapOf<StockInventoryBatchKey, MutableList<StoredOffcut>>()
    items.forEach { item ->
        val key = StockInventoryBatchKey(
            widthMm = item.widthMm,
            heightMm = item.heightMm,
            material = item.material,
            thicknessMm = item.thicknessMm,
            grainDirection = item.grainDirection,
            sourceProjectId = item.sourceProjectId,
            enabled = item.enabled,
            label = item.label
        )
        grouped.getOrPut(key) { mutableListOf() }.add(item)
    }
    return grouped.values.map { StockInventoryBatch(it.toList()) }
}

internal fun resizeStockInventoryBatch(
    batch: List<StoredOffcut>,
    requestedQuantity: Int,
    idFactory: () -> String = { java.util.UUID.randomUUID().toString() }
): List<StoredOffcut> {
    require(batch.isNotEmpty()) { "ردیف موجودی برای ویرایش پیدا نشد." }
    require(requestedQuantity in 1..10_000) { "تعداد باید بین ۱ تا ۱۰٬۰۰۰ باشد." }
    if (requestedQuantity <= batch.size) return batch.take(requestedQuantity)
    val template = batch.first()
    val additions = List(requestedQuantity - batch.size) { index ->
        template.copy(
            id = idFactory(),
            createdAtEpochMs = System.currentTimeMillis() + index + 1
        )
    }
    return batch + additions
}

class MainActivity : ComponentActivity() {
    private val approvedInstallers = setOf(
        "com.farsitel.bazaar", // کافه‌بازار
        "ir.mservices.market", // مایکت
        "com.android.vending" // Google Play
    )

    private fun isInstalledFromApprovedStore(): Boolean {
        val installer = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                packageManager.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstallerPackageName(packageName)
            }
        }.getOrNull()
        return installer in approvedInstallers
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // نسخه‌های Debug برای توسعه و تست آزاد هستند؛ نسخه انتشار فقط از فروشگاه‌های مجاز اجرا می‌شود.
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0 && !isInstalledFromApprovedStore()) {
            setContent {
                MaterialTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xFFF5F5F5)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "نصب غیرمجاز",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Red
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "برای استفاده از MDFCut، برنامه را فقط از کافه‌بازار، مایکت یا Google Play نصب کنید.",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(onClick = { finish() }) {
                                Text("خروج")
                            }
                        }
                    }
                }
            }
            return
        }

        val store = LocalProjectStore(applicationContext)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = HeaderDark, surface = Color(0xFFF5F5F5))) {
                MdfCutScreen(store)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MdfCutScreen(store: LocalProjectStore) {
    val context = LocalContext.current
    val calculationScope = rememberCoroutineScope()
    val initial = remember { store.loadProjects().ifEmpty { listOf(store.createProject("پروژه اول")) } }
    var projects by remember { mutableStateOf(initial) }
    var activeId by remember { mutableStateOf(initial.first().id) }
    var projectReloadKey by remember { mutableIntStateOf(0) }
    val active = projects.firstOrNull { it.id == activeId } ?: projects.first()
    var parts by remember { mutableStateOf(active.parts) }
    var kerf by remember { mutableStateOf(active.kerfMm.toString()) }
    var languageCode by remember { mutableStateOf(active.languageCode) }
    var unitSystem by remember { mutableStateOf(MeasurementUnits.supportedUnit(active.unitSystem)) }
    var widthFirst by remember { mutableStateOf(active.widthFirst) }
    var decimalPlaces by remember { mutableStateOf(active.decimalPlaces) }
    var fractionDenominator by remember { mutableStateOf(active.fractionDenominator) }
    var optimizationPriority by remember { mutableIntStateOf(0) }
    var cutOrientationPreference by remember { mutableStateOf(active.cutOrientationPreference) }
    var minimumTrimValue by remember { mutableStateOf(active.minimumTrimDimensionMm.toString()) }
    var stackEqualLayouts by remember { mutableStateOf(active.stackEqualLayouts) }
    var edgeTrimTop by remember { mutableStateOf(active.edgeTrimTopMm.toString()) }
    var edgeTrimRight by remember { mutableStateOf(active.edgeTrimRightMm.toString()) }
    var edgeTrimBottom by remember { mutableStateOf(active.edgeTrimBottomMm.toString()) }
    var edgeTrimLeft by remember { mutableStateOf(active.edgeTrimLeftMm.toString()) }
    var selectedMaterial by remember { mutableStateOf(active.material) }
    var considerMaterials by remember { mutableStateOf(active.considerMaterials) }
    var considerThickness by remember { mutableStateOf(active.considerThickness) }
    var minimizeRotations by remember { mutableStateOf(active.minimizeRotations) }
    var showPanelLabels by remember { mutableStateOf(active.showPanelLabels) }
    var showPanelDimensions by remember { mutableStateOf(active.showPanelDimensions) }
    var colorFilledPanels by remember { mutableStateOf(active.colorFilledPanels) }
    var showCutOrder by remember { mutableStateOf(active.showCutOrder) }
    var showBandingMarkers by remember { mutableStateOf(active.showBandingMarkers) }
    var onlyOneStockSheet by remember { mutableStateOf(active.onlyOneStockSheet) }
    var bandingEnabled by remember { mutableStateOf(active.bandingEnabled) }
    var bandingDirection by remember { mutableStateOf(active.bandingDirection) }
    var considerGrainDirection by remember { mutableStateOf(active.considerGrainDirection) }
    var grainOrientation by remember { mutableStateOf(active.grainOrientation) }
    var showMaterialMenu by remember { mutableStateOf(false) }
    var partRows by remember { mutableStateOf((0 until 5).map { TableRowDraft(-it.toLong()-1, grainDirection = "NONE") }) }
    var stockRows by remember { mutableStateOf(initialStockEntryRows()) }
    var result by remember { mutableStateOf<CuttingResult?>(null) }
    var showDedicatedResultsPage by remember { mutableStateOf(false) }
    var visibleSheetIndex by remember { mutableIntStateOf(0) }
    var overallStatsExpanded by remember { mutableStateOf(true) }
    var sheetStatsExpanded by remember { mutableStateOf(true) }
    var noFitExpanded by remember { mutableStateOf(true) }
    var cutListExpanded by remember { mutableStateOf(true) }
    var showWorkshopMode by remember { mutableStateOf(false) }
    var workshopSheetPosition by remember { mutableIntStateOf(0) }
    var workshopCutIndex by remember { mutableIntStateOf(0) }
    var completedWorkshopCuts by remember { mutableStateOf<Set<String>>(emptySet()) }
    val workshopPlanFingerprint = remember(result) { result?.let(::cuttingPlanFingerprint).orEmpty() }
    LaunchedEffect(activeId, workshopPlanFingerprint) {
        completedWorkshopCuts = if (workshopPlanFingerprint.isBlank()) emptySet()
        else store.loadWorkshopProgress(activeId, workshopPlanFingerprint)
    }
    var offcutsSavedForResult by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var isCalculating by remember { mutableStateOf(false) }
    var optimizationProgress by remember { mutableIntStateOf(0) }

    fun invalidateCuttingResult() {
        result = null
        showDedicatedResultsPage = false
        offcutsSavedForResult = false
    }

    var showVoicePartConfirmation by remember { mutableStateOf(false) }
    var recognizedPartSpeech by remember { mutableStateOf("") }
    var voicePartDraft by remember { mutableStateOf<List<SpokenPartDimension>>(emptyList()) }

    val voicePartInputLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { speechResult ->
        if (speechResult.resultCode == Activity.RESULT_OK) {
            val spokenText = speechResult.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            val parsed = SpokenPartInputParser.parse(spokenText)
            if (parsed.isEmpty()) {
                error = "اندازه‌ای تشخیص داده نشد. مثلاً بگویید: ۱۰۰ در ۵۷ یک عدد."
            } else {
                recognizedPartSpeech = spokenText
                voicePartDraft = parsed
                showVoicePartConfirmation = true
                error = ""
            }
        }
    }

    fun startVoicePartInput() {
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (languageCode.startsWith("en")) "en-US" else "fa-IR")
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (languageCode.startsWith("en")) "Say a part size, for example: 100 by 57, one piece"
                else "اندازه قطعه را بگویید؛ مثلاً ۱۰۰ در ۵۷ یک عدد"
            )
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        try {
            voicePartInputLauncher.launch(speechIntent)
        } catch (_: ActivityNotFoundException) {
            error = "سرویس تشخیص گفتار روی این گوشی در دسترس نیست."
        } catch (failure: Exception) {
            error = failure.message ?: "بازکردن تشخیص گفتار ممکن نشد."
        }
    }

    fun insertRecognizedPartRows() {
        if (voicePartDraft.isEmpty()) return
        val updatedRows = partRows.toMutableList()
        voicePartDraft.forEachIndexed { index, spokenPart ->
            var targetIndex = updatedRows.indexOfFirst {
                it.length.isBlank() && it.width.isBlank() && it.quantity.isBlank()
            }
            if (targetIndex < 0) {
                updatedRows.add(
                    TableRowDraft(
                        id = -(System.currentTimeMillis() * 1000L + index + 1L),
                        grainDirection = "NONE"
                    )
                )
                targetIndex = updatedRows.lastIndex
            }
            val target = updatedRows[targetIndex]
            updatedRows[targetIndex] = target.copy(
                length = spokenPart.length,
                width = spokenPart.width,
                quantity = spokenPart.quantity.toString()
            )
        }
        partRows = updatedRows
        invalidateCuttingResult()
        showVoicePartConfirmation = false
        error = "${voicePartDraft.size} ردیف اندازه به جدول صفحه‌ها وارد شد."
        voicePartDraft = emptyList()
        recognizedPartSpeech = ""
    }

    var pagesExpanded by remember { mutableStateOf(true) }
    var inventoryExpanded by remember { mutableStateOf(true) }
    var optionsExpanded by remember { mutableStateOf(true) }
    var diagramOptionsExpanded by remember { mutableStateOf(true) }
    var showPartsMenu by remember { mutableStateOf(false) }
    var showInventoryMenu by remember { mutableStateOf(false) }
    var showProjects by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showSafetyRestoreConfirm by remember { mutableStateOf(false) }
    var showEncryptedBackupExportDialog by remember { mutableStateOf(false) }
    var showEncryptedBackupImportDialog by remember { mutableStateOf(false) }
    var encryptedBackupPassword by remember { mutableStateOf("") }
    var encryptedBackupPasswordConfirm by remember { mutableStateOf("") }
    var encryptedBackupPayload by remember { mutableStateOf("") }
    var editingPartId by remember { mutableStateOf<Long?>(null) }
    var editingBandingRowIndex by remember { mutableIntStateOf(-1) }
    var editingStockRowIndex by remember { mutableStateOf<Int?>(null) }
    var editingOffcutId by remember { mutableStateOf<String?>(null) }
    var editingOffcutBatch by remember { mutableStateOf<List<StoredOffcut>?>(null) }
    var showOffcutQuantityDialog by remember { mutableStateOf(false) }
    var offcutBatchQuantityDraft by remember { mutableStateOf("1") }
    var showNewProject by remember { mutableStateOf(false) }
    var showRenameProject by remember { mutableStateOf(false) }
    var showDeleteProjectConfirm by remember { mutableStateOf(false) }
    var projectNameDraft by remember { mutableStateOf(active.name) }
    var newName by remember { mutableStateOf("") }
    var showInventory by remember { mutableStateOf(false) }
    var offcuts by remember { mutableStateOf(store.loadOffcuts()) }
    val offcutGroups = remember(offcuts) { groupStockInventoryBatches(offcuts) }
    var csvContentToExport by remember { mutableStateOf("") }
    var excelWorkbookToExport by remember { mutableStateOf(byteArrayOf()) }
    val excelExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(excelWorkbookToExport) }
                ?: throw IllegalStateException("امکان نوشتن فایل Excel وجود ندارد.")
            error = "گزارش Excel ذخیره شد."
        }.onFailure { error = it.message ?: "خطا در ذخیره فایل Excel" }
    }
    var csvImportTarget by remember { mutableStateOf("parts") }
    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(csvContentToExport.toByteArray(Charsets.UTF_8)) }
                ?: throw IllegalStateException("امکان نوشتن فایل CSV وجود ندارد.")
            error = "فایل CSV ذخیره شد."
        }.onFailure { error = it.message ?: "خطا در ذخیره CSV" }
    }
    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val source = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalStateException("امکان خواندن فایل CSV وجود ندارد.")
            val rows = CsvExchange.decode(source)
            require(rows.size > 1) { "فایل CSV داده‌ای برای ورود ندارد." }
            val headers = rows.first().map { it.trim().lowercase() }
            fun cell(values: List<String>, vararg names: String): String {
                val index = headers.indexOfFirst { header -> names.any { it == header } }
                return values.getOrNull(index)?.trim().orEmpty()
            }
            fun isEnabled(values: List<String>): Boolean = when (cell(values, "enabled", "active", "فعال").lowercase()) {
                "false", "0", "no", "disabled", "غیرفعال" -> false
                else -> true
            }
            when (csvImportTarget) {
                "parts" -> {
                    val imported = rows.drop(1).mapIndexedNotNull { index, values ->
                        val length = MeasurementUnits.toMillimetres(cell(values, "length", "height", "طول"), unitSystem, fractionDenominator)
                        val width = MeasurementUnits.toMillimetres(cell(values, "width", "عرض"), unitSystem, fractionDenominator)
                        val quantity = cell(values, "quantity", "count", "qty", "تعداد").toIntOrNull()
                        if (length == null || width == null || quantity == null || length <= 0 || width <= 0 || quantity !in 1..CuttingEngine.MAX_TOTAL_PARTS) {
                            null
                        } else {
                            val top = cell(values, "edgetop", "top")
                            val left = cell(values, "edgeleft", "left")
                            val bottom = cell(values, "edgebottom", "bottom")
                            val right = cell(values, "edgeright", "right")
                            val grain = cell(values, "graindirection", "grain", "orientation", "جهت رگه")
                                .uppercase().ifBlank { "NONE" }
                            val thickness = cell(values, "thickness", "thicknessmm", "ضخامت").toIntOrNull()?.coerceIn(1, 100) ?: 16
                            val dimensions = partTableDimensions(length, width)
                            Part(
                                id = System.currentTimeMillis() + index,
                                name = cell(values, "label", "name", "کد", "برچسب").ifBlank { "قطعه ${index + 1}" },
                                width = dimensions.widthMm,
                                height = dimensions.heightMm,
                                quantity = quantity,
                                label = cell(values, "label", "name", "کد", "برچسب"),
                                material = cell(values, "material", "جنس").ifBlank { selectedMaterial },
                                grainDirection = grain,
                                edgeTop = top,
                                edgeLeft = left,
                                edgeBottom = bottom,
                                edgeRight = right,
                                edgeBandingConfigured = listOf(top, left, bottom, right).any { it.isNotBlank() },
                                thicknessMm = thickness,
                                enabled = isEnabled(values)
                            )
                        }
                    }
                    require(imported.isNotEmpty()) { "هیچ ردیف معتبر قطعه‌ای در CSV پیدا نشد." }
                    require(imported.sumOf { it.quantity.toLong() } <= CuttingEngine.MAX_TOTAL_PARTS) {
                        "تعداد کل قطعات CSV از سقف مجاز ۵٬۰۰۰ عدد بیشتر است."
                    }
                    parts = imported
                    partRows = imported.map {
                        TableRowDraft(
                            id = it.id,
                            length = MeasurementUnits.fromMillimetres(it.width, unitSystem, decimalPlaces, fractionDenominator),
                            width = MeasurementUnits.fromMillimetres(it.height, unitSystem, decimalPlaces, fractionDenominator),
                            quantity = it.quantity.toString(),
                            material = it.material,
                            thickness = it.thicknessMm.toString(),
                            grainDirection = it.grainDirection,
                            enabled = it.enabled,
                            label = it.label,
                            bandingType = commonEdgeBandingValue(it).orEmpty(),
                            edgeTop = it.edgeTop,
                            edgeLeft = it.edgeLeft,
                            edgeBottom = it.edgeBottom,
                            edgeRight = it.edgeRight,
                            edgeBandingConfigured = it.edgeBandingConfigured
                        )
                    } + (0 until 5).map { TableRowDraft(-System.currentTimeMillis() - it.toLong(), grainDirection = "NONE") }
                    val updatedProject = active.copy(parts = imported, updatedAtEpochMs = System.currentTimeMillis())
                    store.saveProject(updatedProject)
                    projects = projects.map { if (it.id == updatedProject.id) updatedProject else it }
                    result = null
                }
                "stock" -> {
                    val importedStock = buildList {
                        rows.drop(1).forEach { values ->
                            val length = MeasurementUnits.toMillimetres(cell(values, "length", "height", "طول"), unitSystem, fractionDenominator)
                            val width = MeasurementUnits.toMillimetres(cell(values, "width", "عرض"), unitSystem, fractionDenominator)
                            val quantity = cell(values, "quantity", "count", "qty", "تعداد").toIntOrNull()
                            val thickness = cell(values, "thickness", "thicknessmm", "ضخامت").toIntOrNull()?.coerceIn(1, 100) ?: 16
                            if (length != null && width != null && quantity != null && length > 0 && width > 0 && quantity in 1..1000) {
                                require(size + quantity <= 10_000) { "تعداد کل ورق‌های CSV از سقف مجاز ۱۰٬۰۰۰ عدد بیشتر است." }
                                repeat(quantity) {
                                    add(
                                        StoredOffcut(
                                            widthMm = width,
                                            heightMm = length,
                                            material = cell(values, "material", "جنس").ifBlank { active.material },
                                            thicknessMm = thickness,
                                            grainDirection = cell(values, "graindirection", "grain", "orientation").uppercase().ifBlank { "UNKNOWN" },
                                            sourceProjectId = activeId,
                                            enabled = isEnabled(values),
                                            label = cell(values, "label", "name", "برچسب", "کد")
                                        )
                                    )
                                }
                            }
                        }
                    }
                    require(importedStock.isNotEmpty()) { "هیچ ردیف معتبر ورقی در CSV پیدا نشد." }
                    store.saveOffcuts(importedStock)
                    offcuts = store.loadOffcuts()
                    result = null
                }
            }
            error = if (csvImportTarget == "parts") "ورود قطعات از CSV با موفقیت انجام شد." else "ورود موجودی از CSV با موفقیت انجام شد."
        }.onFailure { error = it.message ?: "فایل CSV معتبر نیست." }
    }
    val safetyBackupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(store.exportSafetyBackup().toByteArray(Charsets.UTF_8)) }
                ?: throw IllegalStateException("امکان نوشتن نسخه ایمن وجود ندارد.")
            error = "نسخه پشتیبان ایمن ذخیره شد."
        }.onFailure { error = it.message ?: "خطا در ذخیره نسخه ایمن" }
    }
    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(store.exportBackup().toByteArray(Charsets.UTF_8)) }
                ?: throw IllegalStateException("امکان نوشتن فایل پشتیبان وجود ندارد.")
        }.onFailure { error = it.message ?: "خطا در تهیه پشتیبان" }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalStateException("امکان خواندن فایل پشتیبان وجود ندارد.")
            store.importBackup(json)
            projects = store.loadProjects()
            activeId = projects.first().id
            projectReloadKey++
            offcuts = store.loadOffcuts()
            result = null
            error = "بازیابی پشتیبان با موفقیت انجام شد."
        }.onFailure { error = it.message ?: "فایل پشتیبان معتبر نیست." }
    }
    val encryptedBackupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) runCatching {
            val encrypted = BackupCrypto.encrypt(store.exportBackup(), encryptedBackupPassword)
            context.contentResolver.openOutputStream(uri)?.use { it.write(encrypted.toByteArray(Charsets.UTF_8)) }
                ?: throw IllegalStateException("امکان نوشتن نسخه رمزگذاری‌شده وجود ندارد.")
            error = "نسخه پشتیبان رمزگذاری‌شده ذخیره شد."
        }.onFailure { error = it.message ?: "خطا در رمزگذاری پشتیبان" }
        encryptedBackupPassword = ""
        encryptedBackupPasswordConfirm = ""
    }
    val encryptedBackupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            encryptedBackupPayload = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalStateException("امکان خواندن فایل رمزگذاری‌شده وجود ندارد.")
            require(encryptedBackupPayload.startsWith(BackupCrypto.HEADER)) {
                "فایل انتخاب‌شده نسخه پشتیبان رمزگذاری‌شده MDFCut نیست."
            }
            encryptedBackupPassword = ""
            showEncryptedBackupImportDialog = true
        }.onFailure { error = it.message ?: "فایل رمزگذاری‌شده معتبر نیست." }
    }
    var offW by remember { mutableStateOf("") }
    var offH by remember { mutableStateOf("") }
    var offT by remember { mutableStateOf("16") }
    var offMaterial by remember { mutableStateOf("MDF") }

    LaunchedEffect(activeId, projectReloadKey) {
        val p = projects.firstOrNull { it.id == activeId } ?: return@LaunchedEffect
        val simpleUnit = MeasurementUnits.supportedUnit(p.unitSystem)
        parts = p.parts
        stockRows = initialStockEntryRows()
        partRows = p.parts.map { TableRowDraft(
            it.id,
            MeasurementUnits.fromMillimetres(it.width, simpleUnit, p.decimalPlaces, p.fractionDenominator),
            MeasurementUnits.fromMillimetres(it.height, simpleUnit, p.decimalPlaces, p.fractionDenominator),
            it.quantity.toString(),
            material = it.material,
            thickness = it.thicknessMm.toString(),
            grainDirection = it.grainDirection,
            enabled = it.enabled,
            label = it.label,
            bandingType = commonEdgeBandingValue(it).orEmpty(),
            edgeTop = it.edgeTop,
            edgeLeft = it.edgeLeft,
            edgeBottom = it.edgeBottom,
            edgeRight = it.edgeRight,
            edgeBandingConfigured = it.edgeBandingConfigured
        ) } + (0 until 5).map { TableRowDraft(-System.currentTimeMillis()-it.toLong(), grainDirection = "NONE") }
        kerf = MeasurementUnits.fromMillimetres(p.kerfMm, simpleUnit, p.decimalPlaces, p.fractionDenominator)
        languageCode = p.languageCode
        unitSystem = simpleUnit
        widthFirst = p.widthFirst
        decimalPlaces = p.decimalPlaces
        fractionDenominator = p.fractionDenominator
        optimizationPriority = p.optimizationPriority
        cutOrientationPreference = p.cutOrientationPreference
        minimumTrimValue = MeasurementUnits.fromMillimetres(p.minimumTrimDimensionMm, simpleUnit, p.decimalPlaces, p.fractionDenominator)
        stackEqualLayouts = p.stackEqualLayouts
        edgeTrimTop = MeasurementUnits.fromMillimetres(p.edgeTrimTopMm, simpleUnit, p.decimalPlaces, p.fractionDenominator)
        edgeTrimRight = MeasurementUnits.fromMillimetres(p.edgeTrimRightMm, simpleUnit, p.decimalPlaces, p.fractionDenominator)
        edgeTrimBottom = MeasurementUnits.fromMillimetres(p.edgeTrimBottomMm, simpleUnit, p.decimalPlaces, p.fractionDenominator)
        edgeTrimLeft = MeasurementUnits.fromMillimetres(p.edgeTrimLeftMm, simpleUnit, p.decimalPlaces, p.fractionDenominator)
        selectedMaterial = p.material
        considerMaterials = p.considerMaterials
        considerThickness = p.considerThickness
        minimizeRotations = p.minimizeRotations
        showPanelLabels = p.showPanelLabels
        showPanelDimensions = p.showPanelDimensions
        colorFilledPanels = p.colorFilledPanels
        showCutOrder = p.showCutOrder
        showBandingMarkers = p.showBandingMarkers
        onlyOneStockSheet = p.onlyOneStockSheet
        bandingEnabled = p.bandingEnabled
        bandingDirection = p.bandingDirection
        considerGrainDirection = p.considerGrainDirection
        grainOrientation = p.grainOrientation
        result = null; showDedicatedResultsPage = false; error = ""
    }

    fun save(
        partsToSave: List<Part> = parts,
        kerfValue: String = kerf,
        materialValue: String = selectedMaterial,
        considerMaterialsValue: Boolean = considerMaterials,
        considerThicknessValue: Boolean = considerThickness,
        showPanelLabelsValue: Boolean = showPanelLabels,
        showPanelDimensionsValue: Boolean = showPanelDimensions,
        colorFilledPanelsValue: Boolean = colorFilledPanels,
        showCutOrderValue: Boolean = showCutOrder,
        showBandingMarkersValue: Boolean = showBandingMarkers,
        onlyOneStockSheetValue: Boolean = onlyOneStockSheet,
        bandingEnabledValue: Boolean = bandingEnabled,
        bandingDirectionValue: String = bandingDirection,
        considerGrainDirectionValue: Boolean = considerGrainDirection,
        grainOrientationValue: String = grainOrientation,
        languageCodeValue: String = languageCode,
        unitSystemValue: String = unitSystem,
        widthFirstValue: Boolean = widthFirst,
        decimalPlacesValue: Int = decimalPlaces,
        fractionDenominatorValue: Int = fractionDenominator,
        optimizationPriorityValue: Int = optimizationPriority,
        minimizeRotationsValue: Boolean = minimizeRotations,
        cutOrientationPreferenceValue: Int = cutOrientationPreference,
        minimumTrimValueMm: Int = MeasurementUnits.toMillimetres(minimumTrimValue, unitSystemValue, fractionDenominatorValue, allowZero = true) ?: active.minimumTrimDimensionMm,
        stackEqualLayoutsValue: Int = stackEqualLayouts,
        edgeTrimTopValueMm: Int = MeasurementUnits.toMillimetres(edgeTrimTop, unitSystemValue, fractionDenominatorValue, allowZero = true) ?: active.edgeTrimTopMm,
        edgeTrimRightValueMm: Int = MeasurementUnits.toMillimetres(edgeTrimRight, unitSystemValue, fractionDenominatorValue, allowZero = true) ?: active.edgeTrimRightMm,
        edgeTrimBottomValueMm: Int = MeasurementUnits.toMillimetres(edgeTrimBottom, unitSystemValue, fractionDenominatorValue, allowZero = true) ?: active.edgeTrimBottomMm,
        edgeTrimLeftValueMm: Int = MeasurementUnits.toMillimetres(edgeTrimLeft, unitSystemValue, fractionDenominatorValue, allowZero = true) ?: active.edgeTrimLeftMm
    ) {
        val updated = active.copy(
            kerfMm = MeasurementUnits.parseKerfToMillimetres(kerfValue, unitSystemValue, fractionDenominatorValue) ?: active.kerfMm,
            parts = partsToSave,
            updatedAtEpochMs = System.currentTimeMillis(),
            material = materialValue,
            considerMaterials = considerMaterialsValue,
            considerThickness = considerThicknessValue,
            showPanelLabels = showPanelLabelsValue,
            showPanelDimensions = showPanelDimensionsValue,
            colorFilledPanels = colorFilledPanelsValue,
            showCutOrder = showCutOrderValue,
            showBandingMarkers = showBandingMarkersValue,
            onlyOneStockSheet = onlyOneStockSheetValue,
            bandingEnabled = bandingEnabledValue,
            bandingDirection = bandingDirectionValue,
            considerGrainDirection = considerGrainDirectionValue,
            grainOrientation = grainOrientationValue,
            languageCode = languageCodeValue,
            unitSystem = unitSystemValue,
            widthFirst = widthFirstValue,
            decimalPlaces = decimalPlacesValue.coerceIn(0, 10),
            fractionDenominator = fractionDenominatorValue,
            optimizationPriority = optimizationPriorityValue.coerceIn(0, 3),
            minimizeRotations = minimizeRotationsValue,
            cutOrientationPreference = cutOrientationPreferenceValue.coerceIn(0, 2),
            minimumTrimDimensionMm = minimumTrimValueMm.coerceAtLeast(0),
            stackEqualLayouts = stackEqualLayoutsValue.coerceIn(0, 2),
            edgeTrimTopMm = edgeTrimTopValueMm.coerceAtLeast(0),
            edgeTrimRightMm = edgeTrimRightValueMm.coerceAtLeast(0),
            edgeTrimBottomMm = edgeTrimBottomValueMm.coerceAtLeast(0),
            edgeTrimLeftMm = edgeTrimLeftValueMm.coerceAtLeast(0)
        )
        store.saveProject(updated)
        projects = projects.map { if (it.id == updated.id) updated else it }
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (isRightToLeftLanguage(languageCode)) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Scaffold(
            topBar = {
                if (showDedicatedResultsPage && result != null) {
                    val resultGroups = displaySheetGroups(result!!.sheets, stackEqualLayouts)
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { showDedicatedResultsPage = false }) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "بازگشت به ورود اطلاعات")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = HeaderDark,
                            titleContentColor = Color.White,
                            actionIconContentColor = Color.White
                        ),
                        title = {
                            Text(
                                appText(languageCode, "نقشه برش · ${active.name}", "Cut plan · ${active.name}"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                maxLines = 1
                            )
                        },
                        actions = {
                            if (resultGroups.size > 1) {
                                IconButton(
                                    enabled = visibleSheetIndex < resultGroups.lastIndex,
                                    onClick = { visibleSheetIndex = (visibleSheetIndex + 1).coerceAtMost(resultGroups.lastIndex) }
                                ) { Icon(Icons.Default.ChevronLeft, contentDescription = "ورق بعدی") }
                                Text(
                                    "${visibleSheetIndex.coerceIn(0, resultGroups.lastIndex) + 1} / ${resultGroups.size}",
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                                IconButton(
                                    enabled = visibleSheetIndex > 0,
                                    onClick = { visibleSheetIndex = (visibleSheetIndex - 1).coerceAtLeast(0) }
                                ) { Icon(Icons.Default.ChevronRight, contentDescription = "ورق قبلی") }
                            }
                        }
                    )
                } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = HeaderDark, titleContentColor = Color.White, actionIconContentColor = Color.White),
                    title = { Text("MDFCut", fontWeight = FontWeight.Bold, fontSize = 21.sp) },
                    actions = {
                        Box {
                            IconButton(onClick = { showProjects = true }) { Icon(Icons.Default.Menu, "پروژه‌ها") }
                            DropdownMenu(expanded = showProjects, onDismissRequest = { showProjects = false }) {
                                projects.forEach { p ->
                                    DropdownMenuItem(text = { Text(p.name) }, onClick = { activeId = p.id; showProjects = false })
                                }
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text(appText(languageCode, "پروژه جدید", "New project")) }, onClick = { showProjects = false; newName = ""; showNewProject = true })
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "تهیه نسخه پشتیبان", "Export backup")) },
                                    onClick = { showProjects = false; backupExportLauncher.launch("MDFCut-backup.json") }
                                )
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "بازیابی نسخه پشتیبان", "Restore backup")) },
                                    onClick = { showProjects = false; backupImportLauncher.launch(arrayOf("application/json", "text/json")) }
                                )
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "خروجی نسخه ایمن خودکار", "Export safety snapshot")) },
                                    onClick = { showProjects = false; safetyBackupExportLauncher.launch("MDFCut-safety-backup.json") }
                                )
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "بازگردانی نسخه ایمن خودکار", "Restore safety snapshot")) },
                                    onClick = { showProjects = false; showSafetyRestoreConfirm = true }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "پشتیبان رمزگذاری‌شده", "Encrypted backup")) },
                                    onClick = {
                                        showProjects = false
                                        encryptedBackupPassword = ""
                                        encryptedBackupPasswordConfirm = ""
                                        showEncryptedBackupExportDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "بازیابی پشتیبان رمزگذاری‌شده", "Restore encrypted backup")) },
                                    onClick = {
                                        showProjects = false
                                        encryptedBackupImportLauncher.launch(arrayOf("application/octet-stream", "text/plain"))
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "ساخت کپی از پروژه فعلی", "Duplicate current project")) },
                                    onClick = {
                                        showProjects = false
                                        val duplicate = active.copy(
                                            id = java.util.UUID.randomUUID().toString(),
                                            name = "${active.name} - ${appText(languageCode, "کپی", "copy")}",
                                            updatedAtEpochMs = System.currentTimeMillis()
                                        )
                                        store.saveProject(duplicate)
                                        projects = store.loadProjects()
                                        activeId = duplicate.id
                                        projectReloadKey++
                                        result = null
                                        error = ""
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "تغییر نام پروژه فعلی", "Rename current project")) },
                                    onClick = { showProjects = false; projectNameDraft = active.name; showRenameProject = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(appText(languageCode, "حذف پروژه فعلی", "Delete current project")) },
                                    enabled = projects.size > 1,
                                    onClick = { showProjects = false; showDeleteProjectConfirm = true }
                                )
                            }
                        }
                        if (result != null) {
                            IconButton(onClick = { showDedicatedResultsPage = true }) {
                                Icon(Icons.Default.Assessment, contentDescription = "نمایش نتایج برش")
                            }
                        }
                        IconButton(onClick = { showSettingsDialog = true }) { Icon(Icons.Default.Settings, "تنظیمات") }
                    }
                )
                }
            },
            floatingActionButton = {
                if (!showDedicatedResultsPage) {
                FloatingActionButton(
                    onClick = {
                        if (isCalculating) return@FloatingActionButton
                        // Save every complete, non-empty part row automatically before calculating.
                        val parsedRows = partRows.mapIndexedNotNull { index, row ->
                            if (row.length.isBlank() && row.width.isBlank()) return@mapIndexedNotNull null
                            val w = MeasurementUnits.toMillimetres(row.length, unitSystem, fractionDenominator)
                            val h = MeasurementUnits.toMillimetres(row.width, unitSystem, fractionDenominator)
                            val q = row.quantity.toIntOrNull()
                            if (w == null || h == null || q == null || w <= 0 || h <= 0 || q !in 1..1000) {
                                error = "اطلاعات ردیف ${index + 1} کامل نیست یا تعداد آن باید بین ۱ تا ۱۰۰۰ باشد."
                                return@FloatingActionButton
                            }
                            val dimensions = partTableDimensions(w, h)
                            val existing = parts.firstOrNull { it.id == row.id }
                            val id = existing?.id ?: (maxOf(parts.maxOfOrNull { it.id } ?: 0L, System.currentTimeMillis()) + index)
                            val basePart = existing?.copy(
                                width = dimensions.widthMm,
                                height = dimensions.heightMm,
                                quantity = q,
                                enabled = row.enabled,
                                label = row.label,
                                material = row.material.ifBlank { selectedMaterial },
                                grainDirection = row.grainDirection,
                                canRotate = row.grainDirection == "NONE"
                            ) ?: Part(
                                id, "قطعه ${index + 1}", dimensions.widthMm, dimensions.heightMm, q, row.grainDirection == "NONE",
                                label = row.label,
                                material = row.material.ifBlank { selectedMaterial },
                                grainDirection = row.grainDirection,
                                enabled = row.enabled
                            )
                            val savedPart = applyRowBanding(basePart, row)
                            index to savedPart
                        }
                        val enteredParts = parsedRows.map { it.second }
                        if (enteredParts.sumOf { it.quantity.toLong() } > CuttingEngine.MAX_TOTAL_PARTS) {
                            error = "تعداد کل قطعات از سقف مجاز ۵٬۰۰۰ عدد بیشتر است."
                            return@FloatingActionButton
                        }
                        if (enteredParts.isNotEmpty()) {
                            parts = enteredParts
                            partRows = partRows.mapIndexed { index, row ->
                                parsedRows.firstOrNull { it.first == index }?.second?.let { savedPart ->
                                    row.copy(
                                        id = savedPart.id,
                                        bandingType = commonEdgeBandingValue(savedPart).orEmpty(),
                                        bandingEdited = false,
                                        edgeTop = savedPart.edgeTop,
                                        edgeLeft = savedPart.edgeLeft,
                                        edgeBottom = savedPart.edgeBottom,
                                        edgeRight = savedPart.edgeRight,
                                        edgeBandingConfigured = savedPart.edgeBandingConfigured
                                    )
                                } ?: row
                            }
                            save(enteredParts)
                        }
                        val blade = MeasurementUnits.parseKerfToMillimetres(kerf, unitSystem, fractionDenominator)
                        if (enteredParts.isEmpty()) {
                            error = "ابتدا ابعاد قطعات را در جدول صفحه‌ها وارد کنید."
                        } else if (blade == null || blade < 0) {
                            error = "ضخامت برش را به میلی‌متر وارد کنید."
                        } else {
                            save()
                            var stockInputError = ""
                            val validStockRows = stockRows.mapIndexedNotNull { index, row ->
                                if (row.length.isBlank() && row.width.isBlank()) return@mapIndexedNotNull null
                                val widthMm = MeasurementUnits.toMillimetres(row.width, unitSystem, fractionDenominator)
                                val lengthMm = MeasurementUnits.toMillimetres(row.length, unitSystem, fractionDenominator)
                                val quantity = row.quantity.toIntOrNull()
                                val thickness = row.thickness.toIntOrNull() ?: if (considerThickness) null else 16
                                val material = row.material.ifBlank { selectedMaterial }
                                if (widthMm == null || lengthMm == null || quantity == null || thickness == null ||
                                    widthMm <= 0 || lengthMm <= 0 || quantity !in 1..1000 || thickness !in 1..100 || material.isBlank()) {
                                    stockInputError = "اطلاعات ردیف موجودی ${index + 1} کامل یا معتبر نیست."
                                    return@mapIndexedNotNull null
                                }
                                row to listOf(widthMm, lengthMm, quantity, thickness)
                            }
                            if (stockInputError.isNotBlank()) {
                                error = stockInputError
                                result = null
                                return@FloatingActionButton
                            }
                            if (validStockRows.isNotEmpty()) {
                                val newStockSheets = buildList {
                                    validStockRows.forEach { (row, dimensions) ->
                                        val (widthMm, lengthMm, quantity, thickness) = dimensions
                                        repeat(quantity) {
                                            add(
                                                StoredOffcut(
                                                    widthMm = widthMm,
                                                    heightMm = lengthMm,
                                                    material = row.material.ifBlank { selectedMaterial },
                                                    thicknessMm = thickness,
                                                    grainDirection = row.grainDirection,
                                                    sourceProjectId = activeId,
                                                    enabled = row.enabled,
                                                    label = row.label
                                                )
                                            )
                                        }
                                    }
                                }
                                store.saveOffcuts(newStockSheets)
                                stockRows = initialStockEntryRows(-System.currentTimeMillis())
                                offcuts = store.loadOffcuts()
                            }
                            val available = store.loadOffcuts()
                            if (available.isEmpty()) {
                                error = if (considerMaterials) "در موجودی، ورقی با جنس انتخاب‌شده پیدا نشد." else "ابتدا ابعاد ورق خام را در جدول موجودی وارد کنید."
                                result = null
                            } else {
                                val engineParts = parts.filter { it.enabled }.map { part ->
                                    val hasGrainConstraint = considerGrainDirection && part.grainDirection != "NONE"
                                    // Edge-band sides rotate with the physical panel; only grain direction forbids rotation.
                                    part.copy(canRotate = !hasGrainConstraint)
                                }
                                if (engineParts.isEmpty()) {
                                    error = "همه قطعات غیرفعال هستند؛ حداقل یک ردیف را فعال کنید."
                                    return@FloatingActionButton
                                }
                                offcutsSavedForResult = false
                                result = null
                                error = ""
                                val calculationOptions = CuttingOptions(
                                    minimumTrimDimensionMm = MeasurementUnits.toMillimetres(minimumTrimValue, unitSystem, fractionDenominator) ?: 0,
                                    cutOrientationPreference = cutOrientationPreference,
                                    optimizationPriority = optimizationPriority,
                                    minimizeRotations = minimizeRotations,
                                    edgeTrim = SheetEdgeTrim(
                                        top = MeasurementUnits.toMillimetres(edgeTrimTop, unitSystem, fractionDenominator) ?: 0,
                                        right = MeasurementUnits.toMillimetres(edgeTrimRight, unitSystem, fractionDenominator) ?: 0,
                                        bottom = MeasurementUnits.toMillimetres(edgeTrimBottom, unitSystem, fractionDenominator) ?: 0,
                                        left = MeasurementUnits.toMillimetres(edgeTrimLeft, unitSystem, fractionDenominator) ?: 0
                                    )
                                )
                                val calculationStock = available.toList()
                                val calculationParts = engineParts.toList()
                                val calculationKerf = blade
                                val calculationUseOneSheet = onlyOneStockSheet
                                val calculationPriority = optimizationPriority
                                val calculationMatchMaterials = considerMaterials
                                val calculationMatchGrain = considerGrainDirection
                                val calculationMatchThickness = considerThickness
                                isCalculating = true
                                optimizationProgress = 0
                                calculationScope.launch {
                                    try {
                                        val calculation = withContext(Dispatchers.Default) {
                                            runCatching {
                                                optimizeFromInventory(
                                                    calculationStock,
                                                    calculationParts,
                                                    calculationKerf,
                                                    calculationUseOneSheet,
                                                    calculationPriority,
                                                    calculationOptions,
                                                    considerMaterials = calculationMatchMaterials,
                                                    considerGrainDirection = calculationMatchGrain,
                                                    considerThickness = calculationMatchThickness,
                                                    onProgress = { progress ->
                                                        calculationScope.launch {
                                                            if (isCalculating) optimizationProgress = progress
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                        calculation.fold(
                                            onSuccess = { output ->
                                                optimizationProgress = 100
                                                result = output
                                                visibleSheetIndex = 0
                                                showDedicatedResultsPage = true
                                                error = ""
                                            },
                                            onFailure = { failure ->
                                                optimizationProgress = 0
                                                result = null
                                                error = failure.message ?: "خطا در محاسبه"
                                            }
                                        )
                                    } finally {
                                        isCalculating = false
                                    }
                                }
                            }
                        }
                    },
                    containerColor = Blue,
                    contentColor = Color.White
                ) {
                    if (isCalculating) {
                        Column(
                            modifier = Modifier.size(40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                progress = optimizationProgress / 100f,
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                "$optimizationProgress٪",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 10.sp
                            )
                        }
                    } else {
                        Icon(Icons.Default.PlayArrow, "محاسبه", modifier = Modifier.size(38.dp))
                    }
                }
                }
            }
        ) { padding ->
            if (showDedicatedResultsPage && result != null) {
                FullScreenCuttingResultsPage(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    output = result!!,
                    projectName = active.name,
                    selectedSheetIndex = visibleSheetIndex,
                    stackEqualLayouts = stackEqualLayouts,
                    showLabels = showPanelLabels,
                    unitSystem = unitSystem,
                    decimalPlaces = decimalPlaces,
                    fractionDenominator = fractionDenominator,
                    showDimensions = showPanelDimensions,
                    filledPanels = colorFilledPanels,
                    showCutOrder = showCutOrder,
                    showBandingMarkers = showBandingMarkers,
                    bandingEnabled = bandingEnabled,
                    bandingDirection = bandingDirection,
                    offcutsSaved = offcutsSavedForResult,
                    onExportImage = { sheet ->
                        runCatching {
                            MdfCutPdfExporter.shareSheetImage(context, active.name, sheet, unitSystem, decimalPlaces, fractionDenominator)
                        }.onFailure { error = it.message ?: "خطا در ساخت تصویر ورق" }
                    },
                    onPrint = { sheet ->
                        runCatching {
                            MdfCutPdfExporter.printSheet(context, active.name, sheet, unitSystem, decimalPlaces, fractionDenominator)
                        }.onFailure { error = it.message ?: "خطا در ارسال نقشه به چاپگر" }
                    },
                    onExportSvg = { sheet ->
                        runCatching {
                            VectorCutExporter.shareSvg(context, active.name, sheet, unitSystem, decimalPlaces, fractionDenominator)
                        }.onFailure { error = it.message ?: "خطا در خروجی SVG" }
                    },
                    onExportDxf = { sheet ->
                        runCatching {
                            VectorCutExporter.shareDxf(context, active.name, sheet, unitSystem, decimalPlaces, fractionDenominator)
                        }.onFailure { error = it.message ?: "خطا در خروجی DXF" }
                    },
                    onSaveOffcuts = {
                        val output = result!!
                        val newOffcuts = output.sheets.flatMap { sourceSheet ->
                            sourceSheet.offcuts.map { offcut ->
                                offcut.toStoredOffcut(
                                    material = sourceSheet.material,
                                    thicknessMm = sourceSheet.thicknessMm,
                                    grainDirection = sourceSheet.grainDirection,
                                    sourceProjectId = activeId,
                                    label = appText(languageCode, "پرت ورق ${sourceSheet.index}", "Offcut sheet ${sourceSheet.index}")
                                )
                            }
                        }
                        store.replaceConsumedOffcuts(output.sheets.mapNotNull { it.sourceStockId }.toSet(), newOffcuts)
                        offcuts = store.loadOffcuts()
                        offcutsSavedForResult = true
                    },
                    onExportExcel = {
                        runCatching {
                            excelWorkbookToExport = MdfCutExcelExporter.createWorkbook(
                                active.name,
                                result!!,
                                parts,
                                bandingLengthsByType(parts, bandingDirection)
                            )
                            excelExportLauncher.launch("MDFCut-report.xlsx")
                        }.onFailure { error = it.message ?: "خطا در ساخت گزارش Excel" }
                    },
                    errorText = error,
                    onStartWorkshop = { selectedSheet ->
                        val physicalCutSheets = displaySheetGroups(result!!.sheets, 2)
                            .filter { it.sheet.cutSteps.isNotEmpty() }
                        workshopSheetPosition = physicalCutSheets.indexOfFirst {
                            it.sheet.index == selectedSheet.index
                        }.coerceAtLeast(0)
                        workshopCutIndex = selectedSheet.cutSteps.indexOfFirst { cut ->
                            "${selectedSheet.index}:${cut.number}" !in completedWorkshopCuts
                        }.coerceAtLeast(0)
                        showDedicatedResultsPage = false
                        showWorkshopMode = true
                    }
                )
            } else {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).background(Color(0xFFF2F2F2)),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().background(SectionGray).clickable { pagesExpanded = !pagesExpanded }.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${appText(languageCode, "صفحه‌ها", "Parts")}  ·  ${active.name}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), color = Color(0xFF444444))
                    IconButton(
                        onClick = { startVoicePartInput() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = appText(languageCode, "ورود گفتاری اندازه‌ها", "Speak part dimensions"),
                            tint = Blue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box {
                        TextButton(onClick = { showPartsMenu = true }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) {
                            Icon(Icons.Default.Menu, contentDescription = appText(languageCode, "منوی جدول", "Grid menu"), tint = Color(0xFF455A64))
                        }
                        DropdownMenu(expanded = showPartsMenu, onDismissRequest = { showPartsMenu = false }) {
                            DropdownMenuItem(text = { Text(appText(languageCode, "افزودن ردیف", "Add row")) }, onClick = {
                                partRows = partRows + TableRowDraft(-System.currentTimeMillis(), grainDirection = "NONE")
                                showPartsMenu = false
                            })
                            DropdownMenuItem(text = { Text(appText(languageCode, "فعال/غیرفعال کردن همه", "Enable/disable all")) }, onClick = {
                                val enableAll = partRows.any { !it.enabled }
                                partRows = partRows.map { it.copy(enabled = enableAll) }
                                val updated = parts.map { it.copy(enabled = enableAll) }
                                parts = updated
                                save(updated)
                                result = null
                                showPartsMenu = false
                            })
                            DropdownMenuItem(text = { Text(appText(languageCode, "تبدیل ابعاد به برچسب", "Dimensions to labels")) }, onClick = {
                                val updated = parts.map { part ->
                                    part.copy(label = MeasurementUnits.fromMillimetres(part.width, unitSystem, decimalPlaces, fractionDenominator) + " × " +
                                        MeasurementUnits.fromMillimetres(part.height, unitSystem, decimalPlaces, fractionDenominator))
                                }
                                parts = updated
                                save(updated, showPanelLabelsValue = true)
                                showPanelLabels = true
                                result = null
                                showPartsMenu = false
                            })
                            DropdownMenuItem(text = { Text(appText(languageCode, "حذف همه قطعات", "Delete all parts"), color = Red) }, onClick = {
                                parts = emptyList()
                                save(emptyList())
                                partRows = (0 until 5).map { TableRowDraft(-System.currentTimeMillis() - it.toLong(), grainDirection = "NONE") }
                                result = null
                                showPartsMenu = false
                            })
                            DropdownMenuItem(text = { Text(appText(languageCode, "خروجی CSV قطعات", "Export parts CSV")) }, onClick = {
                                val header = listOf("length", "width", "quantity", "label", "material", "thickness", "grainDirection", "edgeTop", "edgeLeft", "edgeBottom", "edgeRight", "enabled")
                                val data = partRows.filter { it.length.isNotBlank() || it.width.isNotBlank() }.map { row ->
                                    val saved = parts.firstOrNull { it.id == row.id }
                                    listOf(
                                        row.length, row.width, row.quantity,
                                        panelLabelForOutput(saved?.label.orEmpty()),
                                        saved?.material ?: row.material,
                                        saved?.thicknessMm?.toString() ?: row.thickness,
                                        saved?.grainDirection ?: row.grainDirection,
                                        row.edgeTop,
                                        row.edgeLeft,
                                        row.edgeBottom,
                                        row.edgeRight,
                                        row.enabled.toString()
                                    )
                                }
                                csvContentToExport = CsvExchange.encode(listOf(header) + data)
                                showPartsMenu = false
                                csvExportLauncher.launch("MDFCut-parts.csv")
                            })
                            DropdownMenuItem(text = { Text(appText(languageCode, "ورود CSV قطعات", "Import parts CSV")) }, onClick = {
                                csvImportTarget = "parts"
                                showPartsMenu = false
                                csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel", "text/*"))
                            })
                        }
                    }
                    Icon(Icons.Default.ArrowDropDown, null)
                }
                if (pagesExpanded) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        // Measure the available phone width, then stack the header and every part row vertically.
                        // BoxWithConstraints itself is a Box, so all grid content must live inside this Column.
                        val actionWidth = 54.dp
                        val materialWeight = if (considerMaterials) 0.42f else 0f
                        val dividerModifier = Modifier.width(1.dp).fillMaxHeight().background(LineGray)

                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Column(Modifier.fillMaxWidth()) {

                        Row(
                            Modifier.fillMaxWidth().height(31.dp).background(Color(0xFFE5E5E5)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (widthFirst) appText(languageCode, "عرض", "Width") else appText(languageCode, "طول", "Length"),
                                Modifier.weight(1f).padding(horizontal = 3.dp),
                                fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false
                            )
                            Box(dividerModifier)
                            Text(
                                if (widthFirst) appText(languageCode, "طول", "Length") else appText(languageCode, "عرض", "Width"),
                                Modifier.weight(1f).padding(horizontal = 3.dp),
                                fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false
                            )
                            Box(dividerModifier)
                            Text(appText(languageCode, "تعداد", "Qty"), Modifier.weight(.48f).padding(horizontal = 2.dp),
                                fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false)
                            Box(dividerModifier)
                            Text(appText(languageCode, "نوار", "Banding"), Modifier.weight(.85f).padding(horizontal = 2.dp),
                                fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false)
                            if (showPanelLabels) {
                                Box(dividerModifier)
                                Text(appText(languageCode, "برچسب", "Label"), Modifier.weight(.72f).padding(horizontal = 2.dp),
                                    fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false)
                            }
                            if (considerMaterials) {
                                Box(dividerModifier)
                                Text(appText(languageCode, "جنس", "Material"), Modifier.weight(materialWeight).padding(horizontal = 2.dp),
                                    fontWeight = FontWeight.Bold, fontSize = 9.sp, maxLines = 1, softWrap = false)
                            }
                            if (considerThickness) {
                                Box(dividerModifier)
                                Text(appText(languageCode, "ضخامت", "Thick."), Modifier.weight(.48f).padding(horizontal = 2.dp),
                                    fontWeight = FontWeight.Bold, fontSize = 8.sp, maxLines = 1, softWrap = false)
                            }
                            Box(dividerModifier)
                            Text(
                                appText(languageCode, "رگه", "Grain"),
                                Modifier.width(actionWidth),
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        partRows.forEachIndexed { index, row ->
                            var rowMenuExpanded by remember(row.id) { mutableStateOf(false) }
                            Row(
                                Modifier.fillMaxWidth().height(32.dp).background(
                                    if (!row.enabled) Color(0xFFE7E7E7)
                                    else if (index % 2 == 0) Color.White else Color(0xFFF7F7F7)
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (widthFirst) {
                                    TableCell(row.width, { value ->
                                        partRows = updatePartTableRow(partRows, index, row.copy(width = value))
                                        invalidateCuttingResult()
                                    }, Modifier.weight(1f))
                                    Box(dividerModifier)
                                    TableCell(row.length, { value ->
                                        partRows = updatePartTableRow(partRows, index, row.copy(length = value))
                                        invalidateCuttingResult()
                                    }, Modifier.weight(1f))
                                } else {
                                    TableCell(row.length, { value ->
                                        partRows = updatePartTableRow(partRows, index, row.copy(length = value))
                                        invalidateCuttingResult()
                                    }, Modifier.weight(1f))
                                    Box(dividerModifier)
                                    TableCell(row.width, { value ->
                                        partRows = updatePartTableRow(partRows, index, row.copy(width = value))
                                        invalidateCuttingResult()
                                    }, Modifier.weight(1f))
                                }
                                Box(dividerModifier)
                                TableCell(
                                    row.quantity,
                                    { value -> partRows = updatePartTableRow(partRows, index, row.copy(quantity = value))
                                        invalidateCuttingResult() },
                                    Modifier.weight(.48f),
                                    keyboardType = KeyboardType.Number
                                )
                                Box(dividerModifier)
                                Box(
                                    Modifier.weight(.85f).fillMaxHeight()
                                        .clickable { editingBandingRowIndex = index },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val hasBanding = listOf(row.edgeTop, row.edgeLeft, row.edgeBottom, row.edgeRight)
                                        .any { it.isNotBlank() }
                                    if (hasBanding) {
                                        Canvas(Modifier.size(width = 18.dp, height = 11.dp)) {
                                            val edgeColor = Color(0xFFE08A36)
                                            val edgeStroke = 1.dp.toPx()
                                            val edgeDash = PathEffect.dashPathEffect(floatArrayOf(1.1.dp.toPx(), 1.5.dp.toPx()))
                                            val l = 1.dp.toPx()
                                            val t = 1.dp.toPx()
                                            val rr = size.width - l
                                            val b = size.height - t
                                            drawRect(Color(0xFFB0B9BE), Offset(l, t), Size(rr-l, b-t), style = Stroke(width = 0.55.dp.toPx()))
                                            if (row.edgeTop.isNotBlank()) drawLine(edgeColor, Offset(l, t), Offset(rr, t), edgeStroke, pathEffect = edgeDash)
                                            if (row.edgeBottom.isNotBlank()) drawLine(edgeColor, Offset(l, b), Offset(rr, b), edgeStroke, pathEffect = edgeDash)
                                            if (row.edgeLeft.isNotBlank()) drawLine(edgeColor, Offset(l, t), Offset(l, b), edgeStroke, pathEffect = edgeDash)
                                            if (row.edgeRight.isNotBlank()) drawLine(edgeColor, Offset(rr, t), Offset(rr, b), edgeStroke, pathEffect = edgeDash)
                                        }
                                    }
                                }
                                if (showPanelLabels) {
                                    Box(dividerModifier)
                                    TextCell(
                                        row.label,
                                        { value -> partRows = partRows.toMutableList().also { it[index] = row.copy(label = value) }
                                            invalidateCuttingResult() },
                                        Modifier.weight(.72f),
                                        fontSizeSp = 10
                                    )
                                }
                                if (considerMaterials) {
                                    Box(dividerModifier)
                                    TextCell(
                                        row.material,
                                        { value -> partRows = partRows.toMutableList().also { it[index] = row.copy(material = value) }
                                            invalidateCuttingResult() },
                                        Modifier.weight(materialWeight),
                                        fontSizeSp = 9
                                    )
                                }
                                if (considerThickness) {
                                    Box(dividerModifier)
                                    TableCell(
                                        row.thickness,
                                        { value -> partRows = partRows.toMutableList().also { it[index] = row.copy(thickness = value) }
                                            invalidateCuttingResult() },
                                        Modifier.weight(.48f),
                                        keyboardType = KeyboardType.Number
                                    )
                                }
                                Box(dividerModifier)
                                Row(Modifier.width(actionWidth), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = {
                                            val nextGrain = nextPartGrainDirection(row.grainDirection)
                                            partRows = partRows.toMutableList().also { it[index] = row.copy(grainDirection = nextGrain) }
                                            if (nextGrain != "NONE" && !considerGrainDirection) {
                                                considerGrainDirection = true
                                                save(considerGrainDirectionValue = true)
                                            }
                                            if (row.id > 0) {
                                                val updated = parts.map {
                                                    if (it.id == row.id) it.copy(grainDirection = nextGrain, canRotate = nextGrain == "NONE") else it
                                                }
                                                parts = updated
                                                save(updated, considerGrainDirectionValue = considerGrainDirection)
                                            }
                                            result = null
                                        },
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.width(22.dp).focusProperties { canFocus = false }
                                    ) {
                                        Text(when (row.grainDirection) {
                                            "HORIZONTAL" -> "↔"
                                            "VERTICAL" -> "↕"
                                            else -> "✳"
                                        }, color = Color(0xFF607D8B), fontSize = 16.sp)
                                    }
                                    Box(Modifier.width(30.dp)) {
                                        IconButton(
                                            onClick = { rowMenuExpanded = true },
                                            modifier = Modifier.size(28.dp).focusProperties { canFocus = false }
                                        ) {
                                            Icon(Icons.Default.MoreVert, contentDescription = appText(languageCode, "عملیات ردیف", "Row actions"),
                                                tint = Color(0xFF455A64), modifier = Modifier.size(19.dp))
                                        }
                                        DropdownMenu(
                                            expanded = rowMenuExpanded,
                                            onDismissRequest = { rowMenuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(appText(languageCode, "مشخصات قطعه و اضلاع نوار", "Part details / edge banding")) },
                                                enabled = row.id > 0,
                                                onClick = {
                                                    rowMenuExpanded = false
                                                    editingPartId = row.id.takeIf { it > 0 }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (row.enabled) appText(languageCode, "غیرفعال کردن ردیف", "Disable row")
                                                        else appText(languageCode, "فعال کردن ردیف", "Enable row")
                                                    )
                                                },
                                                onClick = {
                                                    rowMenuExpanded = false
                                                    val changedRow = row.copy(enabled = !row.enabled)
                                                    partRows = partRows.toMutableList().also { it[index] = changedRow }
                                                    if (row.id > 0) {
                                                        val updated = parts.map { if (it.id == row.id) it.copy(enabled = changedRow.enabled) else it }
                                                        parts = updated
                                                        save(updated)
                                                    }
                                                    result = null
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(appText(languageCode, "حذف این ردیف", "Delete this row"), color = Red) },
                                                onClick = {
                                                    rowMenuExpanded = false
                                                    if (row.id > 0) {
                                                        val updated = parts.filterNot { it.id == row.id }
                                                        parts = updated
                                                        save(updated)
                                                    }
                                                    partRows = partRows.toMutableList().also {
                                                        it[index] = TableRowDraft(-System.currentTimeMillis() - index, grainDirection = "NONE")
                                                    }
                                                    result = null
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = LineGray)
                        }
                    }
                            }
                        }
                    }

                SectionBar(
                    appText(languageCode, "موجودی", "Stock inventory"),
                    inventoryExpanded,
                    onClick = { inventoryExpanded = !inventoryExpanded },
                    actions = {
                        Box {
                            TextButton(onClick = { showInventoryMenu = true }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) {
                                Icon(Icons.Default.MoreVert, contentDescription = appText(languageCode, "منوی موجودی", "Stock inventory menu"), tint = Color(0xFF455A64))
                            }
                            DropdownMenu(expanded = showInventoryMenu, onDismissRequest = { showInventoryMenu = false }) {
                                DropdownMenuItem(text = { Text(appText(languageCode, "افزودن ردیف موجودی", "Add stock row")) }, onClick = {
                                    stockRows = stockRows + TableRowDraft(-System.currentTimeMillis())
                                    showInventoryMenu = false
                                })
                                DropdownMenuItem(text = { Text(appText(languageCode, "فعال/غیرفعال کردن همه", "Enable/disable all")) }, onClick = {
                                    val enableAll = offcuts.any { !it.enabled } || stockRows.any { !it.enabled }
                                    store.saveOffcuts(offcuts.map { it.copy(enabled = enableAll) })
                                    stockRows = stockRows.map { it.copy(enabled = enableAll) }
                                    offcuts = store.loadOffcuts()
                                    result = null
                                    showInventoryMenu = false
                                })
                                DropdownMenuItem(text = { Text(appText(languageCode, "حذف همه موجودی", "Delete all stock"), color = Red) }, onClick = {
                                    store.deleteAllOffcuts()
                                    offcuts = store.loadOffcuts()
                                    stockRows = initialStockEntryRows(-System.currentTimeMillis())
                                    result = null
                                    showInventoryMenu = false
                                })
                                DropdownMenuItem(text = { Text(appText(languageCode, "خروجی CSV موجودی", "Export stock CSV")) }, onClick = {
                                    val header = listOf("length", "width", "quantity", "label", "material", "thickness", "grainDirection", "enabled")
                                    val data = offcutGroups.map { batch ->
                                        val item = batch.representative
                                        listOf(
                                            MeasurementUnits.fromMillimetres(item.heightMm, unitSystem, decimalPlaces, fractionDenominator),
                                            MeasurementUnits.fromMillimetres(item.widthMm, unitSystem, decimalPlaces, fractionDenominator),
                                            batch.quantity.toString(), item.label, item.material, item.thicknessMm.toString(), item.grainDirection, item.enabled.toString()
                                        )
                                    }
                                    csvContentToExport = CsvExchange.encode(listOf(header) + data)
                                    showInventoryMenu = false
                                    csvExportLauncher.launch("MDFCut-stock.csv")
                                })
                                DropdownMenuItem(text = { Text(appText(languageCode, "ورود CSV موجودی", "Import stock CSV")) }, onClick = {
                                    csvImportTarget = "stock"
                                    showInventoryMenu = false
                                    csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel", "text/*"))
                                })
                            }
                        }
                    }
                )
                if (inventoryExpanded) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        val stockActionWidth = 76.dp
                        val stockDivider = Modifier.width(1.dp).fillMaxHeight().background(LineGray)
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().height(30.dp).background(Color(0xFFE5E5E5)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (widthFirst) appText(languageCode, "عرض", "Width") else appText(languageCode, "طول", "Length"),
                                    Modifier.weight(.95f).padding(horizontal = 2.dp),
                                    fontWeight = FontWeight.Bold, fontSize = 9.sp, maxLines = 1, softWrap = false
                                )
                                Box(stockDivider)
                                Text(
                                    if (widthFirst) appText(languageCode, "طول", "Length") else appText(languageCode, "عرض", "Width"),
                                    Modifier.weight(.95f).padding(horizontal = 2.dp),
                                    fontWeight = FontWeight.Bold, fontSize = 9.sp, maxLines = 1, softWrap = false
                                )
                                Box(stockDivider)
                                Text(appText(languageCode, "تعداد", "Qty"), Modifier.weight(.45f).padding(horizontal = 2.dp),
                                    fontWeight = FontWeight.Bold, fontSize = 9.sp, maxLines = 1, softWrap = false)
                                if (considerMaterials) {
                                    Box(stockDivider)
                                    Text(appText(languageCode, "جنس", "Material"), Modifier.weight(.58f).padding(horizontal = 2.dp),
                                        fontWeight = FontWeight.Bold, fontSize = 9.sp, maxLines = 1, softWrap = false)
                                }
                                if (considerThickness) {
                                    Box(stockDivider)
                                    Text(appText(languageCode, "ضخامت", "Thick."), Modifier.weight(.48f).padding(horizontal = 2.dp),
                                        fontWeight = FontWeight.Bold, fontSize = 8.sp, maxLines = 1, softWrap = false)
                                }
                                if (showPanelLabels) {
                                    Box(stockDivider)
                                    Text(appText(languageCode, "برچسب", "Label"), Modifier.weight(.68f).padding(horizontal = 2.dp),
                                        fontWeight = FontWeight.Bold, fontSize = 9.sp, maxLines = 1, softWrap = false)
                                }
                                Box(stockDivider)
                                Text(appText(languageCode, "رگه / عملیات", "Grain / actions"), Modifier.width(stockActionWidth),
                                    fontWeight = FontWeight.Bold, fontSize = 8.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, softWrap = false)
                            }

                            offcutGroups.forEach { batch ->
                                val item = batch.representative
                                val batchIds = batch.items.map { it.id }.toSet()
                                Column {
                                    Row(
                                        Modifier.fillMaxWidth().height(32.dp).background(
                                            if (item.enabled) Color(0xFFE0E5E8) else Color(0xFFECECEC)
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            MeasurementUnits.fromMillimetres(if (widthFirst) item.widthMm else item.heightMm, unitSystem, decimalPlaces, fractionDenominator),
                                            Modifier.weight(.95f).padding(horizontal = 2.dp),
                                            style = androidx.compose.ui.text.TextStyle(
                                                fontSize = 12.sp,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                                textDirection = androidx.compose.ui.text.style.TextDirection.Ltr
                                            ),
                                            maxLines = 1, softWrap = false
                                        )
                                        Box(stockDivider)
                                        Text(
                                            MeasurementUnits.fromMillimetres(if (widthFirst) item.heightMm else item.widthMm, unitSystem, decimalPlaces, fractionDenominator),
                                            Modifier.weight(.95f).padding(horizontal = 2.dp),
                                            style = androidx.compose.ui.text.TextStyle(
                                                fontSize = 12.sp,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                                textDirection = androidx.compose.ui.text.style.TextDirection.Ltr
                                            ),
                                            maxLines = 1, softWrap = false
                                        )
                                        Box(stockDivider)
                                        StockInventoryBatchQuantityCell(
                                            quantity = batch.quantity,
                                            modifier = Modifier.weight(.45f).fillMaxHeight(),
                                            testTag = "stock-batch-quantity-${item.id}",
                                            onClick = {
                                                editingOffcutBatch = batch.items
                                                offcutBatchQuantityDraft = batch.quantity.toString()
                                                showOffcutQuantityDialog = true
                                            }
                                        )
                                        if (considerMaterials) {
                                            Box(stockDivider)
                                            Text(item.material, Modifier.weight(.58f).padding(horizontal = 2.dp),
                                                fontSize = 9.sp, maxLines = 1, softWrap = false)
                                        }
                                        if (considerThickness) {
                                            Box(stockDivider)
                                            Text(item.thicknessMm.toString(), Modifier.weight(.48f).padding(horizontal = 2.dp),
                                                fontSize = 10.sp, maxLines = 1, softWrap = false)
                                        }
                                        if (showPanelLabels) {
                                            Box(stockDivider)
                                            Text(item.label, Modifier.weight(.68f).padding(horizontal = 2.dp),
                                                fontSize = 9.sp, maxLines = 1, softWrap = false)
                                        }
                                        Box(stockDivider)
                                        Row(Modifier.width(stockActionWidth), verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(
                                                onClick = {
                                                    val nextGrain = nextStockGrainDirection(item.grainDirection)
                                                    store.replaceConsumedOffcuts(batchIds, batch.items.map { it.copy(grainDirection = nextGrain) })
                                                    offcuts = store.loadOffcuts()
                                                    if (nextGrain != "UNKNOWN" && !considerGrainDirection) {
                                                        considerGrainDirection = true
                                                        save(considerGrainDirectionValue = true)
                                                    }
                                                    result = null
                                                },
                                                modifier = Modifier.width(22.dp),
                                                contentPadding = PaddingValues(0.dp)
                                            ) { Text(when (item.grainDirection) { "HORIZONTAL" -> "↔"; "VERTICAL" -> "↕"; else -> "✳" }, color = Color(0xFF607D8B), fontSize = 14.sp) }
                                            TextButton(
                                                onClick = {
                                                    store.replaceConsumedOffcuts(batchIds, batch.items.map { it.copy(enabled = !item.enabled) })
                                                    offcuts = store.loadOffcuts()
                                                    result = null
                                                },
                                                modifier = Modifier.width(18.dp),
                                                contentPadding = PaddingValues(0.dp)
                                            ) { Text(if (item.enabled) "✓" else "□", color = Blue, fontSize = 15.sp) }
                                            TextButton(
                                                onClick = { store.replaceConsumedOffcuts(batchIds, emptyList()); offcuts = store.loadOffcuts(); invalidateCuttingResult() },
                                                modifier = Modifier.width(18.dp),
                                                contentPadding = PaddingValues(0.dp)
                                            ) { Text("✖", color = Red, fontSize = 14.sp) }
                                            TextButton(
                                                onClick = { editingOffcutBatch = batch.items; editingOffcutId = item.id },
                                                modifier = Modifier.width(18.dp),
                                                contentPadding = PaddingValues(0.dp)
                                            ) { Text("⚙", color = Color(0xFF455A64), fontSize = 14.sp) }
                                        }
                                    }
                                    val offcutMetadata = listOfNotNull(
                                        if (!considerMaterials) item.material else null,
                                        if (!considerThickness) item.thicknessMm.toString() + " mm" else null,
                                        if (item.grainDirection != "UNKNOWN") when (item.grainDirection) {
                                            "HORIZONTAL" -> appText(languageCode, "رگه افقی", "Horizontal grain")
                                            "VERTICAL" -> appText(languageCode, "رگه عمودی", "Vertical grain")
                                            else -> appText(languageCode, "جهت رگه نامشخص", "Grain unknown")
                                        } else null
                                    ).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (offcutMetadata.isNotBlank()) {
                                        Text(
                                            offcutMetadata,
                                            Modifier.fillMaxWidth().background(Color(0xFFE0E5E8)).padding(start = 8.dp, bottom = 3.dp),
                                            fontSize = 9.sp, color = Color.Gray, maxLines = 1, softWrap = false
                                        )
                                    }
                                    HorizontalDivider(color = LineGray)
                                }
                            }

                            stockRows.forEachIndexed { index, row ->
                                val stockGrainLabel = when (row.grainDirection) {
                                    "HORIZONTAL" -> appText(languageCode, "رگه افقی", "Horizontal grain")
                                    "VERTICAL" -> appText(languageCode, "رگه عمودی", "Vertical grain")
                                    else -> appText(languageCode, "رگه نامشخص", "Grain unknown")
                                }
                                Row(
                                    Modifier.fillMaxWidth().height(32.dp).background(Color(0xFFF8F8F8)),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (widthFirst) {
                                        TableCell(row.width, { v -> stockRows = updateStockTableRow(stockRows, index, row.copy(width = v))
                                            invalidateCuttingResult() },
                                            Modifier.weight(.95f))
                                        Box(stockDivider)
                                        TableCell(row.length, { v -> stockRows = updateStockTableRow(stockRows, index, row.copy(length = v))
                                            invalidateCuttingResult() },
                                            Modifier.weight(.95f))
                                    } else {
                                        TableCell(row.length, { v ->
                                            stockRows = updateStockTableRow(stockRows, index, row.copy(length = v))
                                            invalidateCuttingResult()
                                        }, Modifier.weight(.95f))
                                        Box(stockDivider)
                                        TableCell(row.width, { v ->
                                            stockRows = updateStockTableRow(stockRows, index, row.copy(width = v))
                                            invalidateCuttingResult()
                                        }, Modifier.weight(.95f))
                                    }
                                    Box(stockDivider)
                                    TableCell(row.quantity, { v -> stockRows = updateStockTableRow(stockRows, index, row.copy(quantity = v))
                                            invalidateCuttingResult() },
                                        Modifier.weight(.45f), keyboardType = KeyboardType.Number)
                                    if (considerMaterials) {
                                        Box(stockDivider)
                                        TextCell(row.material, { v -> stockRows = updateStockTableRow(stockRows, index, row.copy(material = v))
                                            invalidateCuttingResult() },
                                            Modifier.weight(.58f), fontSizeSp = 9)
                                    }
                                    if (considerThickness) {
                                        Box(stockDivider)
                                        TableCell(row.thickness, { v -> stockRows = updateStockTableRow(stockRows, index, row.copy(thickness = v))
                                            invalidateCuttingResult() },
                                            Modifier.weight(.48f), keyboardType = KeyboardType.Number)
                                    }
                                    if (showPanelLabels) {
                                        Box(stockDivider)
                                        TextCell(row.label, { v -> stockRows = updateStockTableRow(stockRows, index, row.copy(label = v))
                                            invalidateCuttingResult() },
                                            Modifier.weight(.68f), fontSizeSp = 9)
                                    }
                                    Box(stockDivider)
                                    Row(Modifier.width(stockActionWidth), verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(
                                            onClick = {
                                                val nextGrain = nextStockGrainDirection(row.grainDirection)
                                                stockRows = updateStockTableRow(stockRows, index, row.copy(grainDirection = nextGrain))
                                                if (nextGrain != "UNKNOWN" && !considerGrainDirection) {
                                                    considerGrainDirection = true
                                                    save(considerGrainDirectionValue = true)
                                                }
                                                result = null
                                            },
                                            modifier = Modifier.width(22.dp),
                                            contentPadding = PaddingValues(0.dp)
                                        ) { Text(when (row.grainDirection) { "HORIZONTAL" -> "↔"; "VERTICAL" -> "↕"; else -> "✳" }, color = Color(0xFF607D8B), fontSize = 14.sp) }
                                        TextButton(
                                            onClick = {
                                                stockRows = updateStockTableRow(stockRows, index, row.copy(enabled = !row.enabled))
                                                result = null
                                            },
                                            contentPadding = PaddingValues(0.dp),
                                            modifier = Modifier.width(24.dp)
                                        ) { Text(if (row.enabled) "✓" else "□", color = Blue, fontSize = 16.sp) }
                                        TextButton(
                                            onClick = {
                                                stockRows = stockRows.toMutableList().also {
                                                    it[index] = TableRowDraft(-System.currentTimeMillis() - index)
                                                }
                                                result = null
                                            },
                                            contentPadding = PaddingValues(0.dp),
                                            modifier = Modifier.width(22.dp)
                                        ) { Text("✖", color = Red, fontSize = 15.sp) }
                                    }
                                }
                                HorizontalDivider(color = LineGray)
                            }
                        }
                    }
                }
                SectionBar(appText(languageCode, "گزینه‌ها", "Options"), optionsExpanded) { optionsExpanded = !optionsExpanded }
                if (optionsExpanded) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(appText(languageCode, "ضخامت برش", "Cut thickness"), Modifier.weight(1f), fontSize = 12.sp)
                            SimpleNumber(unitLabel(unitSystem), kerf, { kerf = it; invalidateCuttingResult() }, Modifier.width(82.dp))
                        }
                        SettingsToggle(appText(languageCode, "تنها یک ورق از موجودی استفاده شود", "Use only one stock sheet"), onlyOneStockSheet) {
                            onlyOneStockSheet = it
                            save(onlyOneStockSheetValue = it)
                            invalidateCuttingResult()
                        }
                        SettingsToggle(appText(languageCode, "مواد را در نظر بگیرد", "Consider materials"), considerMaterials) {
                            considerMaterials = it
                            save(considerMaterialsValue = it)
                            invalidateCuttingResult()
                        }
                        SettingsToggle(appText(languageCode, "ضخامت را در نظر بگیرد", "Consider thickness"), considerThickness) {
                            considerThickness = it
                            save(considerThicknessValue = it)
                            invalidateCuttingResult()
                        }
                        if (considerThickness) {
                            Text(
                                appText(languageCode, "ضخامت هر قطعه را از مشخصات همان قطعه و ضخامت هر ورق را در ستون ضخامت موجودی (میلی‌متر) وارد کنید.", "Set each part thickness in its details and each stock-sheet thickness in the inventory Thickness (mm) column."),
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                        SettingsToggle(appText(languageCode, "نوار PVC", "PVC edge banding"), bandingEnabled) {
                            bandingEnabled = it
                            save(bandingEnabledValue = it)
                            invalidateCuttingResult()
                        }
                        if (bandingEnabled) {
                            Text(
                                appText(languageCode, "نوع نوار لبه هر قطعه را از دکمه لبه در همان ردیف تعیین کنید.", "Choose the edge-banding type for each part from its row action."),
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                        SettingsToggle(appText(languageCode, "جهت رگه را در نظر بگیرد", "Orientation matters"), considerGrainDirection) {
                            considerGrainDirection = it
                            save(considerGrainDirectionValue = it)
                            invalidateCuttingResult()
                        }
                        if (considerGrainDirection) {
                            Text(
                                appText(languageCode, "جهت رگه هر قطعه و هر ورق را با دکمه جهت در همان ردیف تغییر دهید.", "Set the grain direction for each part and stock sheet from its row action."),
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }

                SectionBar(
                    appText(languageCode, "گزینه‌های نقشه", "Diagram options"),
                    diagramOptionsExpanded
                ) { diagramOptionsExpanded = !diagramOptionsExpanded }
                if (diagramOptionsExpanded) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SettingsToggle(
                            appText(languageCode, "نمایش اندازه قطعات روی نقشه", "Panel dimensions"),
                            showPanelDimensions
                        ) {
                            showPanelDimensions = it
                            save(showPanelDimensionsValue = it)
                        }
                        SettingsToggle(
                            appText(languageCode, "رنگی نمایش دادن قطعات", "Color-filled panels"),
                            colorFilledPanels
                        ) {
                            colorFilledPanels = it
                            save(colorFilledPanelsValue = it)
                        }
                        SettingsToggle(
                            appText(languageCode, "نمایش برچسب روی قطعات", "Labels on panels"),
                            showPanelLabels
                        ) {
                            showPanelLabels = it
                            // Only labels explicitly entered by the user are drawn.
                            save(showPanelLabelsValue = it)
                        }
                        SettingsToggle(
                            appText(languageCode, "نمایش ترتیب برش روی نقشه", "Cuts order"),
                            showCutOrder
                        ) {
                            showCutOrder = it
                            save(showCutOrderValue = it)
                        }
                        SettingsToggle(
                            appText(languageCode, "علامت‌گذاری لبه‌های بانداژ", "Show edge-banding marks"),
                            showBandingMarkers
                        ) {
                            showBandingMarkers = it
                            save(showBandingMarkersValue = it)
                        }
                        if (bandingEnabled) {
                            Text(
                                appText(
                                    languageCode,
                                    "اضلاع نوارخورده با خط نقطه‌چین نارنجی روی نقشه مشخص می‌شوند.",
                                    "Banded sides are marked with compact orange dotted lines."
                                ),
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }

                if (error.isNotBlank()) Text(error, color = Red, modifier = Modifier.padding(12.dp))
                result?.let { output ->
                    SectionBar(appText(languageCode, "نتیجه برش", "Cutting results"), true) {}
                    val sheetGroups = displaySheetGroups(output.sheets, stackEqualLayouts)
                    // Workshop mode always walks every physical sheet, even when result view groups identical layouts.
                    val cuttingGroups = displaySheetGroups(output.sheets, 2).filter { it.sheet.cutSteps.isNotEmpty() }
                    val totalWorkshopCuts = output.sheets.sumOf { it.cutSteps.size }
                    val completedWorkshopCutCount = completedWorkshopCuts.size.coerceAtMost(totalWorkshopCuts)
                    val selectedGroupIndex = visibleSheetIndex.coerceIn(0, (sheetGroups.size - 1).coerceAtLeast(0))
                    val selectedGroup = sheetGroups.getOrNull(selectedGroupIndex)
                    if (selectedGroup != null) {
                        val sheet = selectedGroup.sheet
                        val sheetCutLength = sheet.cutSteps.sumOf { cut ->
                            val dx = cut.x2Mm - cut.x1Mm
                            val dy = cut.y2Mm - cut.y1Mm
                            sqrt(dx * dx + dy * dy)
                        }
                        SectionBar(
                            appText(languageCode, "آمار ورق", "Sheet statistics"),
                            sheetStatsExpanded,
                            actions = {
                                if (sheetGroups.size > 1) {
                                    TextButton(
                                        onClick = { visibleSheetIndex = (selectedGroupIndex - 1).coerceAtLeast(0) },
                                        enabled = selectedGroupIndex > 0,
                                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)
                                    ) { Text("‹", fontSize = 23.sp) }
                                    Text(
                                        "${selectedGroupIndex + 1} / ${sheetGroups.size}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 3.dp)
                                    )
                                    TextButton(
                                        onClick = { visibleSheetIndex = (selectedGroupIndex + 1).coerceAtMost(sheetGroups.lastIndex) },
                                        enabled = selectedGroupIndex < sheetGroups.lastIndex,
                                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)
                                    ) { Text("›", fontSize = 23.sp) }
                                }
                            },
                            onClick = { sheetStatsExpanded = !sheetStatsExpanded }
                        )
                        if (sheetStatsExpanded) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    appText(languageCode, "ورق", "Sheet") + " ${sheet.index}" +
                                        (if (selectedGroup.count > 1) "  × ${selectedGroup.count}" else ""),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                val sheetUsedRatio = if (sheet.sheetArea == 0L) 0 else (100.0 * sheet.usedArea / sheet.sheetArea).toInt()
                                val sheetWasteRatio = if (sheet.sheetArea == 0L) 0 else (100.0 * sheet.wasteArea / sheet.sheetArea).toInt()
                                val sheetBandingStats = if (bandingEnabled) bandingLengthsByType(
                                    sheet.placements.map { it.part.copy(quantity = 1) },
                                    bandingDirection
                                ) else emptyMap()
                                StatisticsTable(
                                    title = appText(languageCode, "مشخصات و آمار", "Details and statistics"),
                                    rows = buildList {
                                        add(appText(languageCode, "ابعاد ورق", "Stock sheet") to
                                            "طول: ${MeasurementUnits.fromMillimetres(maxOf(sheet.sheetWidth, sheet.sheetHeight), unitSystem, decimalPlaces, fractionDenominator)}   عرض: ${MeasurementUnits.fromMillimetres(minOf(sheet.sheetWidth, sheet.sheetHeight), unitSystem, decimalPlaces, fractionDenominator)}")
                                        if (considerMaterials) add(appText(languageCode, "جنس", "Material") to sheet.material)
                                        add(appText(languageCode, "ضخامت", "Thickness") to "${sheet.thicknessMm} mm")
                                        if (selectedGroup.count > 1) add(appText(languageCode, "تعداد ورق مشابه", "Matching sheets") to selectedGroup.count.toString())
                                        add(appText(languageCode, "تعداد قطعات", "Placed parts") to sheet.placements.size.toString())
                                        add(appText(languageCode, "مساحت مصرفی", "Used area") to "${MeasurementUnits.formatAreaFromSquareMillimetres(sheet.usedArea, unitSystem, decimalPlaces)} · $sheetUsedRatio%")
                                        add(appText(languageCode, "مساحت پرت غیرقابل استفاده", "Unrecoverable waste area") to "${MeasurementUnits.formatAreaFromSquareMillimetres(sheet.wasteArea, unitSystem, decimalPlaces)} · $sheetWasteRatio%")
                                        add(appText(languageCode, "مساحت دورریز قابل استفاده", "Reusable offcut area") to MeasurementUnits.formatAreaFromSquareMillimetres(sheet.offcutArea, unitSystem, decimalPlaces))
                                        add(appText(languageCode, "مساحت لبه‌گیری", "Trimmed area") to MeasurementUnits.formatAreaFromSquareMillimetres(sheet.trimmedAreaMm2, unitSystem, decimalPlaces))
                                        add(appText(languageCode, "تعداد برش‌ها", "Cuts") to sheet.cutSteps.size.toString())
                                        add(appText(languageCode, "طول برش", "Cut length") to MeasurementUnits.fromMillimetres(sheetCutLength, unitSystem, decimalPlaces, fractionDenominator))
                                        add(appText(languageCode, "قطعات دورریز/باقی‌مانده", "Remaining panels") to sheet.offcuts.size.toString())
                                        sheetBandingStats.forEach { (type, meters) ->
                                            add(type to "${String.format("%.2f", meters)} m")
                                        }
                                    }
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                MdfCutPdfExporter.shareSheetImage(
                                                    context, active.name, sheet, unitSystem, decimalPlaces, fractionDenominator
                                                )
                                            }.onFailure { error = it.message ?: "خطا در ساخت تصویر ورق" }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text(appText(languageCode, "خروجی تصویر", "Export image"), fontSize = 12.sp) }
                                    OutlinedButton(
                                        enabled = !offcutsSavedForResult && output.sheets.isNotEmpty(),
                                        onClick = {
                                            val newOffcuts = output.sheets.flatMap { sourceSheet ->
                                                sourceSheet.offcuts.map { offcut ->
                                                    offcut.toStoredOffcut(
                                                        material = sourceSheet.material,
                                                        thicknessMm = sourceSheet.thicknessMm,
                                                        grainDirection = sourceSheet.grainDirection,
                                                        sourceProjectId = activeId,
                                                        label = appText(languageCode, "پرت ورق ${sourceSheet.index}", "Offcut sheet ${sourceSheet.index}")
                                                    )
                                                }
                                            }
                                            store.replaceConsumedOffcuts(output.sheets.mapNotNull { it.sourceStockId }.toSet(), newOffcuts)
                                            offcuts = store.loadOffcuts()
                                            offcutsSavedForResult = true
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text(appText(languageCode, "ثبت مصرف و ذخیره پرت‌ها", "Confirm use & save offcuts"), fontSize = 12.sp) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                VectorCutExporter.shareSvg(context, active.name, sheet, unitSystem, decimalPlaces, fractionDenominator)
                                            }.onFailure { error = it.message ?: "خطا در خروجی SVG" }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("SVG", fontSize = 12.sp) }
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                VectorCutExporter.shareDxf(context, active.name, sheet, unitSystem, decimalPlaces, fractionDenominator)
                                            }.onFailure { error = it.message ?: "خطا در خروجی DXF" }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("DXF", fontSize = 12.sp) }
                                }
                            }
                        }

                        Card(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 5.dp)) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                SheetPreview(
                                    sheet,
                                    Modifier.fillMaxWidth().height(300.dp),
                                    showPanelLabels,
                                    unitSystem,
                                    decimalPlaces,
                                    fractionDenominator,
                                    showDimensions = showPanelDimensions,
                                    filledPanels = colorFilledPanels,
                                    showCutOrder = showCutOrder,
                                    showBandingMarkers = showBandingMarkers
                                )
                                OutlinedButton(
                            onClick = {
                                runCatching {
                                    MdfCutPdfExporter.printSheet(context, active.name, sheet, unitSystem, decimalPlaces, fractionDenominator)
                                }.onFailure { error = it.message ?: "خطا در ارسال نقشه به چاپگر" }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appText(languageCode, "چاپ مستقیم نقشه این ورق", "Print this sheet"))
                        }
                    }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    excelWorkbookToExport = MdfCutExcelExporter.createWorkbook(
                                        active.name,
                                        output,
                                        parts,
                                        bandingLengthsByType(parts, bandingDirection)
                                    )
                                    excelExportLauncher.launch("MDFCut-report.xlsx")
                                }.onFailure { error = it.message ?: "خطا در ساخت گزارش Excel" }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(appText(languageCode, "خروجی Excel کامل", "Full Excel workbook"), fontSize = 12.sp) }
                    }

                    val totalCutLength = output.sheets.sumOf { sheet ->
                        sheet.cutSteps.sumOf { cut ->
                            val dx = cut.x2Mm - cut.x1Mm
                            val dy = cut.y2Mm - cut.y1Mm
                            sqrt(dx * dx + dy * dy)
                        }
                    }
                    SectionBar(
                        appText(languageCode, "آمار کلی", "Overall statistics"),
                        overallStatsExpanded,
                        onClick = { overallStatsExpanded = !overallStatsExpanded }
                    )
                    if (overallStatsExpanded) {
                        val stockSummary = output.sheets
                            .groupBy { "${it.sheetWidth}x${it.sheetHeight}" }
                            .entries
                            .joinToString("\n") { (dimensions, sheets) ->
                                "${sheets.size} × ${dimensions.replace("x", " × ")}"
                            }
                        val usedRatio = if (output.totalArea == 0L) 0 else (100.0 * output.usedArea / output.totalArea).toInt()
                        val usedPartsForBanding = output.sheets.flatMap { it.placements }.map { it.part.copy(quantity = 1) }
                        val globalBandingStats = if (bandingEnabled) bandingLengthsByType(usedPartsForBanding, bandingDirection) else emptyMap()
                        StatisticsTable(
                            title = appText(languageCode, "آمار", "Statistics"),
                            rows = listOf(
                                appText(languageCode, "تعداد ورق", "Stock sheets") to stockSummary,
                                appText(languageCode, "مساحت مصرفی", "Total used area") to "${MeasurementUnits.formatAreaFromSquareMillimetres(output.usedArea, unitSystem, decimalPlaces)} · $usedRatio%",
                                appText(languageCode, "مساحت پرت غیرقابل استفاده", "Unrecoverable waste area") to "${MeasurementUnits.formatAreaFromSquareMillimetres(output.wasteArea, unitSystem, decimalPlaces)} · ${"%.1f".format(output.wastePercent)}%",
                                appText(languageCode, "مساحت دورریز قابل استفاده", "Reusable offcut area") to MeasurementUnits.formatAreaFromSquareMillimetres(output.reusableOffcutArea, unitSystem, decimalPlaces),
                                appText(languageCode, "مساحت لبه‌گیری", "Trimmed area") to MeasurementUnits.formatAreaFromSquareMillimetres(output.sheets.sumOf { it.trimmedAreaMm2 }, unitSystem, decimalPlaces),
                                appText(languageCode, "تعداد قطعات برش‌خورده", "Placed panels") to output.sheets.sumOf { it.placements.size }.toString(),
                                appText(languageCode, "تعداد تکه‌های باقی‌مانده", "Reusable offcut pieces") to output.sheets.sumOf { it.offcuts.size }.toString(),
                                appText(languageCode, "تعداد برش‌ها", "Total cuts") to output.sheets.sumOf { it.cutSteps.size }.toString(),
                                appText(languageCode, "طول کل برش", "Total cut length") to MeasurementUnits.fromMillimetres(totalCutLength, unitSystem, decimalPlaces, fractionDenominator),
                                appText(languageCode, "ضخامت تیغ", "Saw kerf") to MeasurementUnits.fromMillimetres(output.kerf, unitSystem, decimalPlaces, fractionDenominator),
                                appText(languageCode, "هدف چیدمان", "Layout goal") to appText(languageCode, "بیشترین استفاده از ورق", "Maximum sheet utilization")
                            ) + globalBandingStats.map { (type, meters) ->
                                type to "${String.format("%.2f", meters)} m"
                            }
                        )
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    MdfCutPdfExporter.shareReport(
                                        context, active.name, output, parts, unitSystem,
                                        decimalPlaces, fractionDenominator, bandingEnabled,
                                        bandingLengthsByType(parts, bandingDirection)
                                    )
                                }.onFailure { error = it.message ?: "خطا در ساخت گزارش PDF" }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(appText(languageCode, "گزارش PDF", "PDF report"), fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    MdfCutPdfExporter.shareLabels(
                                        context, active.name, parts, unitSystem,
                                        decimalPlaces, fractionDenominator
                                    )
                                }.onFailure { error = it.message ?: "خطا در ساخت لیبل‌ها" }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(appText(languageCode, "لیبل قطعات", "Part labels"), fontSize = 12.sp) }
                        OutlinedButton(
                            enabled = !offcutsSavedForResult && output.sheets.isNotEmpty(),
                            onClick = {
                                val newOffcuts = output.sheets.flatMap { sheet ->
                                    sheet.offcuts.map { offcut ->
                                        offcut.toStoredOffcut(
                                            material = sheet.material,
                                            thicknessMm = sheet.thicknessMm,
                                            grainDirection = sheet.grainDirection,
                                            sourceProjectId = activeId
                                        )
                                    }
                                }
                                store.replaceConsumedOffcuts(output.sheets.mapNotNull { it.sourceStockId }.toSet(), newOffcuts)
                                offcuts = store.loadOffcuts()
                                offcutsSavedForResult = true
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(appText(languageCode, "ثبت مصرف / ذخیره پرت", "Confirm use / save offcuts"), fontSize = 11.sp) }
                    }

                    if (output.unplaced.isNotEmpty()) {
                        SectionBar(
                            appText(languageCode, "قطعات جا نشده", "Unable to fit"),
                            noFitExpanded,
                            onClick = { noFitExpanded = !noFitExpanded }
                        )
                        if (noFitExpanded) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)) {
                                output.unplaced.forEach { part ->
                                    val reason = diagnoseUnplacedPart(
                                        part = part,
                                        inventory = offcuts,
                                        kerfMm = output.kerf,
                                        edgeTrim = SheetEdgeTrim(
                                            top = MeasurementUnits.toMillimetres(edgeTrimTop, unitSystem, fractionDenominator) ?: 0,
                                            right = MeasurementUnits.toMillimetres(edgeTrimRight, unitSystem, fractionDenominator) ?: 0,
                                            bottom = MeasurementUnits.toMillimetres(edgeTrimBottom, unitSystem, fractionDenominator) ?: 0,
                                            left = MeasurementUnits.toMillimetres(edgeTrimLeft, unitSystem, fractionDenominator) ?: 0
                                        ),
                                        considerMaterials = considerMaterials,
                                        considerGrainDirection = considerGrainDirection,
                                        considerThickness = considerThickness,
                                        onlyOneSheet = onlyOneStockSheet,
                                        usedSheetCount = output.sheets.size
                                    )
                                    val reasonText = when (reason) {
                                        UnplacedPartReason.NO_ACTIVE_STOCK -> appText(languageCode,
                                            "هیچ ورق فعالی در موجودی وجود ندارد.",
                                            "No enabled stock sheets are available.")
                                        UnplacedPartReason.NO_COMPATIBLE_STOCK -> appText(languageCode,
                                            "ورق سازگار از نظر جنس، ضخامت یا جهت رگه در موجودی نیست.",
                                            "No stock sheet matches this part's material, thickness or grain direction.")
                                        UnplacedPartReason.DOES_NOT_FIT -> appText(languageCode,
                                            "ابعاد قطعه با هیچ ورق موجود، پس از لبه‌گیری و درنظرگرفتن ضخامت تیغ، جا نمی‌شود.",
                                            "The part does not fit any compatible sheet after edge trimming and saw kerf.")
                                        UnplacedPartReason.SINGLE_SHEET_LIMIT -> appText(languageCode,
                                            "حالت «فقط یک ورق» فعال است؛ قطعات باقی‌مانده روی ورق‌های بعدی بررسی نشده‌اند.",
                                            "Single-sheet mode is enabled; remaining parts were not checked against additional sheets.")
                                        UnplacedPartReason.INSUFFICIENT_STOCK -> appText(languageCode,
                                            "ورق‌های سازگار موجودی برای قطعات باقی‌مانده کافی نیست.",
                                            "Compatible stock has been used up; there are not enough sheets for all remaining parts.")
                                    }
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${MeasurementUnits.fromMillimetres(part.width, unitSystem, decimalPlaces, fractionDenominator)} × ${MeasurementUnits.fromMillimetres(part.height, unitSystem, decimalPlaces, fractionDenominator)}",
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                "${appText(languageCode, "علت", "Reason")}: $reasonText",
                                                modifier = Modifier.fillMaxWidth(),
                                                fontSize = 10.sp,
                                                color = Color(0xFF8A5A00)
                                            )
                                        }
                                        if (showPanelLabels && panelLabelForOutput(part.label).isNotBlank()) Text(panelLabelForOutput(part.label), Modifier.weight(1f), fontSize = 12.sp)
                                        if (considerMaterials) Text(part.material, Modifier.weight(1f), fontSize = 12.sp)
                                        Text("× ${part.quantity}", fontSize = 12.sp, color = Red)
                                    }
                                    HorizontalDivider(color = Color(0xFFE6E6E6))
                                }
                            }
                        }
                    }

                    if (output.sheets.any { it.cutSteps.isNotEmpty() }) {
                        SectionBar(
                            appText(languageCode, "ترتیب برش", "Cuts"),
                            cutListExpanded,
                            onClick = { cutListExpanded = !cutListExpanded }
                        )
                        if (cutListExpanded) {
                            val sheetForCuts = selectedGroup?.sheet
                            if (sheetForCuts != null) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)) {
                                    if (cuttingGroups.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                val currentPosition = cuttingGroups.indexOfFirst { it.sheet.index == sheetForCuts.index }
                                                val startAt = (currentPosition.coerceAtLeast(0)..cuttingGroups.lastIndex)
                                                    .firstOrNull { position ->
                                                        cuttingGroups[position].sheet.cutSteps.any { cut ->
                                                            "${cuttingGroups[position].sheet.index}:${cut.number}" !in completedWorkshopCuts
                                                        }
                                                    } ?: 0
                                                workshopSheetPosition = startAt
                                                workshopCutIndex = cuttingGroups[startAt].sheet.cutSteps.indexOfFirst { cut ->
                                                    "${cuttingGroups[startAt].sheet.index}:${cut.number}" !in completedWorkshopCuts
                                                }.coerceAtLeast(0)
                                                showWorkshopMode = true
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(appText(languageCode, "شروع راهنمای برش مرحله‌به‌مرحله", "Start step-by-step cutting guide"))
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth().background(Color(0xFFEAEAEA)).padding(vertical = 5.dp)) {
                                        Text("#", Modifier.width(28.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(appText(languageCode, "قطعه", "Part"), Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(appText(languageCode, "برش", "Cut"), Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(appText(languageCode, "نتیجه", "Result"), Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    sheetForCuts.cutSteps.forEach { cut ->
                                        val axisLabel = if (cut.axis == CutAxis.VERTICAL) appText(languageCode, "عمودی", "Vertical") else appText(languageCode, "افقی", "Horizontal")
                                        val coordinate = if (cut.axis == CutAxis.VERTICAL) cut.x1Mm else cut.y1Mm
                                        val part = sheetForCuts.placements.firstOrNull { it.part.name == cut.partName }?.part
                                        val panelDimension = part?.let {
                                            "${MeasurementUnits.fromMillimetres(it.width, unitSystem, decimalPlaces, fractionDenominator)} × ${MeasurementUnits.fromMillimetres(it.height, unitSystem, decimalPlaces, fractionDenominator)}"
                                        } ?: cut.partName
                                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(cut.number.toString(), Modifier.width(28.dp), fontSize = 11.sp)
                                            Text(panelDimension, Modifier.weight(1f), fontSize = 11.sp, maxLines = 1)
                                            Text("$axisLabel · ${MeasurementUnits.fromMillimetres(coordinate, unitSystem, decimalPlaces, fractionDenominator)}", Modifier.weight(1f), fontSize = 11.sp, maxLines = 1)
                                            Text(cut.partName, Modifier.weight(1f), fontSize = 11.sp, maxLines = 1)
                                        }
                                        HorizontalDivider(color = Color(0xFFE6E6E6), thickness = 0.5.dp)
                                    }
                                }
                            }
                        }
                    }
                    val safeWorkshopPosition = workshopSheetPosition.coerceIn(0, (cuttingGroups.size - 1).coerceAtLeast(0))
                    val workshopSheet = cuttingGroups.getOrNull(safeWorkshopPosition)?.sheet
                    if (showWorkshopMode && workshopSheet != null) {
                        val workshopCut = workshopSheet.cutSteps.getOrNull(workshopCutIndex)
                        val workshopCutKey = workshopCut?.let { "${workshopSheet.index}:${it.number}" }
                        val activeCutCompleted = workshopCutKey?.let { it in completedWorkshopCuts } == true
                        AlertDialog(
                            onDismissRequest = { showWorkshopMode = false },
                            title = { Text(appText(languageCode, "راهنمای برش کارگاهی", "Workshop cutting guide")) },
                            text = {
                                Column(
                                    Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        appText(languageCode, "ورق", "Sheet") + " ${workshopSheet.index} · " +
                                            appText(languageCode, "برش", "Cut") + " ${workshopCutIndex + 1} / ${workshopSheet.cutSteps.size}",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        appText(languageCode, "پیشرفت کل", "Overall progress") +
                                            ": $completedWorkshopCutCount / $totalWorkshopCuts  ·  " +
                                            "${if (totalWorkshopCuts == 0) 100 else (completedWorkshopCutCount * 100 / totalWorkshopCuts)}%",
                                        fontSize = 12.sp,
                                        color = Blue
                                    )
                                    LinearProgressIndicator(
                                        progress = if (totalWorkshopCuts == 0) 1f else completedWorkshopCutCount.toFloat() / totalWorkshopCuts,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (activeCutCompleted) {
                                        Text(
                                            appText(languageCode, "این برش قبلاً انجام و ثبت شده است.", "This cut has already been marked complete."),
                                            color = Blue,
                                            fontSize = 12.sp
                                        )
                                    }
                                    SheetPreview(
                                        workshopSheet,
                                        Modifier.fillMaxWidth().height(230.dp),
                                        showPanelLabels,
                                        unitSystem,
                                        decimalPlaces,
                                        fractionDenominator,
                                        showDimensions = showPanelDimensions,
                                        filledPanels = colorFilledPanels,
                                        showCutOrder = showCutOrder,
                                        showBandingMarkers = showBandingMarkers,
                                        highlightedCutNumber = workshopCutIndex + 1
                                    )
                                    if (workshopCut != null) {
                                        val axisLabel = if (workshopCut.axis == CutAxis.VERTICAL)
                                            appText(languageCode, "برش عمودی", "Vertical cut")
                                        else appText(languageCode, "برش افقی", "Horizontal cut")
                                        val coordinate = if (workshopCut.axis == CutAxis.VERTICAL) workshopCut.x1Mm else workshopCut.y1Mm
                                        val cutLength = sqrt(
                                            (workshopCut.x2Mm - workshopCut.x1Mm) * (workshopCut.x2Mm - workshopCut.x1Mm) +
                                                (workshopCut.y2Mm - workshopCut.y1Mm) * (workshopCut.y2Mm - workshopCut.y1Mm)
                                        )
                                        StatisticsTable(
                                            appText(languageCode, "دستور برش فعلی", "Current cut instruction"),
                                            listOf(
                                                appText(languageCode, "قطعه", "Part") to workshopCut.partName,
                                                appText(languageCode, "جهت", "Direction") to axisLabel,
                                                appText(languageCode, "محل تیغ", "Blade position") to MeasurementUnits.fromMillimetres(coordinate, unitSystem, decimalPlaces, fractionDenominator),
                                                appText(languageCode, "طول حرکت", "Cut length") to MeasurementUnits.fromMillimetres(cutLength, unitSystem, decimalPlaces, fractionDenominator)
                                            )
                                        )
                                    }
                                    Text(
                                        appText(languageCode, "خط نارنجی، برش فعال را نشان می‌دهد. قبل از اجرا، اندازه و وضعیت گیره‌ها و حفاظ دستگاه را بررسی کنید.", "The orange line marks the active cut. Verify dimensions, clamps and machine guards before cutting."),
                                        fontSize = 11.sp,
                                        color = Color(0xFF8A5A16)
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val updatedCompleted = workshopCutKey?.let { completedWorkshopCuts + it } ?: completedWorkshopCuts
                                    completedWorkshopCuts = updatedCompleted
                                    runCatching {
                                        store.saveWorkshopProgress(activeId, workshopPlanFingerprint, updatedCompleted)
                                    }.onFailure { error = it.message ?: "خطا در ذخیره پیشرفت برش" }

                                    val nextPosition = (safeWorkshopPosition..cuttingGroups.lastIndex).firstOrNull { position ->
                                        cuttingGroups[position].sheet.cutSteps.any { cut ->
                                            "${cuttingGroups[position].sheet.index}:${cut.number}" !in updatedCompleted
                                        }
                                    }
                                    if (nextPosition != null) {
                                        workshopSheetPosition = nextPosition
                                        workshopCutIndex = cuttingGroups[nextPosition].sheet.cutSteps.indexOfFirst { cut ->
                                            "${cuttingGroups[nextPosition].sheet.index}:${cut.number}" !in updatedCompleted
                                        }.coerceAtLeast(0)
                                    } else {
                                        showWorkshopMode = false
                                    }
                                }) {
                                    Text(
                                        if ((completedWorkshopCutCount + (if (activeCutCompleted) 0 else 1)) >= totalWorkshopCuts)
                                            appText(languageCode, "ثبت و پایان", "Mark done & finish")
                                        else appText(languageCode, "ثبت برش و بعدی", "Mark done & next")
                                    )
                                }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(
                                        enabled = workshopCutIndex > 0 || safeWorkshopPosition > 0,
                                        onClick = {
                                            if (workshopCutIndex > 0) {
                                                workshopCutIndex--
                                            } else if (safeWorkshopPosition > 0) {
                                                workshopSheetPosition = safeWorkshopPosition - 1
                                                workshopCutIndex = cuttingGroups[safeWorkshopPosition - 1].sheet.cutSteps.lastIndex
                                            }
                                        }
                                    ) { Text(appText(languageCode, "قبلی", "Previous")) }
                                    TextButton(onClick = { showWorkshopMode = false }) {
                                        Text(appText(languageCode, "بستن", "Close"))
                                    }
                                }
                            }
                        )
                    }
                    Text("این نقشه قبل از برش واقعی باید با شرایط دستگاه و اپراتور بررسی شود.", color = Color(0xFF8A5A16), fontSize = 11.sp, modifier = Modifier.padding(12.dp))
                }
                Spacer(Modifier.height(85.dp))
            }
            }
        }
    }

    if (showVoicePartConfirmation) {
        AlertDialog(
            onDismissRequest = { showVoicePartConfirmation = false },
            title = { Text(appText(languageCode, "تأیید اندازه‌های شنیده‌شده", "Confirm spoken dimensions")) },
            text = {
                Column(
                    Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        appText(languageCode, "متن تشخیص‌داده‌شده:", "Recognized speech:") + " " + recognizedPartSpeech,
                        fontSize = 12.sp,
                        color = Color(0xFF455A64)
                    )
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFFE9EEF1)).padding(7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(appText(languageCode, "طول", "Length"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(appText(languageCode, "عرض", "Width"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(appText(languageCode, "تعداد", "Qty"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    voicePartDraft.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.length, fontSize = 13.sp)
                            Text(item.width, fontSize = 13.sp)
                            Text(item.quantity.toString(), fontSize = 13.sp)
                        }
                    }
                    Text(
                        appText(
                            languageCode,
                            "اعداد بر اساس واحد فعلی پروژه وارد می‌شوند. در صورت درست بودن، ثبت را بزنید.",
                            "Values use the project's current unit. Review them, then add them to the table."
                        ),
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { insertRecognizedPartRows() }) {
                    Text(appText(languageCode, "ثبت در صفحه‌ها", "Add to parts"))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showVoicePartConfirmation = false
                        voicePartDraft = emptyList()
                    }) {
                        Text(appText(languageCode, "لغو", "Cancel"))
                    }
                    TextButton(onClick = {
                        showVoicePartConfirmation = false
                        startVoicePartInput()
                    }) {
                        Text(appText(languageCode, "دوباره گفتن", "Try again"))
                    }
                }
            }
        )
    }

    if (showEncryptedBackupExportDialog) {
        AlertDialog(
            onDismissRequest = {
                showEncryptedBackupExportDialog = false
                encryptedBackupPassword = ""
                encryptedBackupPasswordConfirm = ""
            },
            title = { Text(appText(languageCode, "ساخت پشتیبان رمزگذاری‌شده", "Create encrypted backup")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        appText(
                            languageCode,
                            "گذرواژه حداقل ۱۰ نویسه باشد. این گذرواژه را جداگانه نگه دارید؛ بدون آن بازیابی فایل ممکن نیست.",
                            "Use at least 10 characters. Keep this password separately; the backup cannot be restored without it."
                        ),
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = encryptedBackupPassword,
                        onValueChange = { encryptedBackupPassword = it },
                        label = { Text(appText(languageCode, "گذرواژه", "Password")) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    OutlinedTextField(
                        value = encryptedBackupPasswordConfirm,
                        onValueChange = { encryptedBackupPasswordConfirm = it },
                        label = { Text(appText(languageCode, "تکرار گذرواژه", "Confirm password")) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (encryptedBackupPasswordConfirm.isNotEmpty() &&
                        encryptedBackupPassword != encryptedBackupPasswordConfirm
                    ) {
                        Text(appText(languageCode, "گذرواژه‌ها یکسان نیستند.", "Passwords do not match."), color = Red, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = encryptedBackupPassword.length >= BackupCrypto.MIN_PASSWORD_LENGTH &&
                        encryptedBackupPassword == encryptedBackupPasswordConfirm,
                    onClick = {
                        showEncryptedBackupExportDialog = false
                        encryptedBackupExportLauncher.launch("MDFCut-encrypted-backup.mdfcut.enc")
                    }
                ) { Text(appText(languageCode, "ذخیره فایل", "Save file")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEncryptedBackupExportDialog = false
                    encryptedBackupPassword = ""
                    encryptedBackupPasswordConfirm = ""
                }) { Text(appText(languageCode, "انصراف", "Cancel")) }
            }
        )
    }

    if (showEncryptedBackupImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showEncryptedBackupImportDialog = false
                encryptedBackupPassword = ""
                encryptedBackupPayload = ""
            },
            title = { Text(appText(languageCode, "بازیابی پشتیبان رمزگذاری‌شده", "Restore encrypted backup")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        appText(
                            languageCode,
                            "گذرواژه‌ای را وارد کنید که هنگام ساخت این فایل استفاده شده است.",
                            "Enter the password used when this backup was created."
                        ),
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = encryptedBackupPassword,
                        onValueChange = { encryptedBackupPassword = it },
                        label = { Text(appText(languageCode, "گذرواژه پشتیبان", "Backup password")) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = encryptedBackupPassword.length >= BackupCrypto.MIN_PASSWORD_LENGTH,
                    onClick = {
                        runCatching {
                            val json = BackupCrypto.decrypt(encryptedBackupPayload, encryptedBackupPassword)
                            store.importBackup(json)
                            projects = store.loadProjects()
                            activeId = projects.first().id
                            projectReloadKey++
                            offcuts = store.loadOffcuts()
                            result = null
                            error = appText(languageCode, "پشتیبان رمزگذاری‌شده بازیابی شد.", "Encrypted backup restored.")
                            showEncryptedBackupImportDialog = false
                            encryptedBackupPayload = ""
                            encryptedBackupPassword = ""
                        }.onFailure { error = it.message ?: appText(languageCode, "گذرواژه نادرست است یا فایل آسیب دیده.", "Wrong password or damaged backup.") }
                    }
                ) { Text(appText(languageCode, "بازیابی", "Restore")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEncryptedBackupImportDialog = false
                    encryptedBackupPayload = ""
                    encryptedBackupPassword = ""
                }) { Text(appText(languageCode, "انصراف", "Cancel")) }
            }
        )
    }

    if (showSafetyRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showSafetyRestoreConfirm = false },
            title = { Text(appText(languageCode, "بازگردانی نسخه ایمن", "Restore safety snapshot")) },
            text = { Text(appText(languageCode, "اطلاعات فعلی پروژه‌ها و موجودی با نسخه ذخیره‌شده قبل از آخرین تغییر جایگزین می‌شود. ادامه می‌دهید؟", "Current projects and stock inventory will be replaced with the saved pre-change snapshot. Continue?")) },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        store.restoreSafetyBackup()
                        projects = store.loadProjects()
                        if (projects.isNotEmpty()) activeId = projects.first().id
                        projectReloadKey++
                        offcuts = store.loadOffcuts()
                        result = null
                        error = appText(languageCode, "نسخه ایمن بازیابی شد.", "Safety snapshot restored.")
                    }.onFailure { error = it.message ?: "خطا در بازیابی نسخه ایمن" }
                    showSafetyRestoreConfirm = false
                }) { Text(appText(languageCode, "بازیابی", "Restore")) }
            },
            dismissButton = {
                TextButton(onClick = { showSafetyRestoreConfirm = false }) { Text(appText(languageCode, "انصراف", "Cancel")) }
            }
        )
    }

    if (showSettingsDialog) {
        MdfSettingsDialog(
            project = active,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated ->
                val oldUnit = unitSystem
                val oldFraction = fractionDenominator
                val newUnit = updated.unitSystem
                fun convertCell(value: String): String {
                    if (value.isBlank()) return value
                    val mm = MeasurementUnits.toMillimetres(value, oldUnit, oldFraction, allowZero = true) ?: return value
                    return MeasurementUnits.fromMillimetres(mm, newUnit, updated.decimalPlaces, updated.fractionDenominator)
                }
                val convertedPartsRows = partRows.map { it.copy(length = convertCell(it.length), width = convertCell(it.width)) }
                val convertedStockRows = stockRows.map { it.copy(length = convertCell(it.length), width = convertCell(it.width)) }
                val oldKerfMm = MeasurementUnits.parseKerfToMillimetres(kerf, oldUnit, oldFraction) ?: active.kerfMm
                val newKerf = MeasurementUnits.fromMillimetres(oldKerfMm, newUnit, updated.decimalPlaces, updated.fractionDenominator)
                partRows = convertedPartsRows
                stockRows = convertedStockRows
                kerf = newKerf
                languageCode = updated.languageCode
                unitSystem = updated.unitSystem
                widthFirst = updated.widthFirst
                decimalPlaces = updated.decimalPlaces
                fractionDenominator = updated.fractionDenominator
                optimizationPriority = updated.optimizationPriority
                minimizeRotations = updated.minimizeRotations
                cutOrientationPreference = updated.cutOrientationPreference
                minimumTrimValue = MeasurementUnits.fromMillimetres(updated.minimumTrimDimensionMm, newUnit, updated.decimalPlaces, updated.fractionDenominator)
                stackEqualLayouts = updated.stackEqualLayouts
                edgeTrimTop = MeasurementUnits.fromMillimetres(updated.edgeTrimTopMm, newUnit, updated.decimalPlaces, updated.fractionDenominator)
                edgeTrimRight = MeasurementUnits.fromMillimetres(updated.edgeTrimRightMm, newUnit, updated.decimalPlaces, updated.fractionDenominator)
                edgeTrimBottom = MeasurementUnits.fromMillimetres(updated.edgeTrimBottomMm, newUnit, updated.decimalPlaces, updated.fractionDenominator)
                edgeTrimLeft = MeasurementUnits.fromMillimetres(updated.edgeTrimLeftMm, newUnit, updated.decimalPlaces, updated.fractionDenominator)
                save(
                    partsToSave = parts,
                    kerfValue = newKerf,
                    languageCodeValue = updated.languageCode,
                    unitSystemValue = updated.unitSystem,
                    widthFirstValue = updated.widthFirst,
                    decimalPlacesValue = updated.decimalPlaces,
                    fractionDenominatorValue = updated.fractionDenominator,
                    optimizationPriorityValue = updated.optimizationPriority,
                    minimizeRotationsValue = updated.minimizeRotations,
                    cutOrientationPreferenceValue = updated.cutOrientationPreference,
                    minimumTrimValueMm = updated.minimumTrimDimensionMm,
                    stackEqualLayoutsValue = updated.stackEqualLayouts,
                    edgeTrimTopValueMm = updated.edgeTrimTopMm,
                    edgeTrimRightValueMm = updated.edgeTrimRightMm,
                    edgeTrimBottomValueMm = updated.edgeTrimBottomMm,
                    edgeTrimLeftValueMm = updated.edgeTrimLeftMm
                )
                invalidateCuttingResult()
                showSettingsDialog = false
            }
        )
    }

    val editingStockRow = editingStockRowIndex?.let(stockRows::getOrNull)
    if (editingStockRow != null) {
        val rowIndex = editingStockRowIndex!!
        StockDetailsDialog(
            row = editingStockRow,
            languageCode = languageCode,
            onDismiss = { editingStockRowIndex = null },
            onSave = { updated ->
                stockRows = stockRows.toMutableList().also { it[rowIndex] = updated }
                invalidateCuttingResult()
                editingStockRowIndex = null
            }
        )
    }

    if (showOffcutQuantityDialog && !editingOffcutBatch.isNullOrEmpty()) {
        val batch = editingOffcutBatch!!
        val quantityValue = offcutBatchQuantityDraft.toIntOrNull()
        AlertDialog(
            onDismissRequest = {
                showOffcutQuantityDialog = false
                editingOffcutBatch = null
            },
            title = { Text(appText(languageCode, "ویرایش تعداد ورق", "Edit sheet quantity")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        appText(
                            languageCode,
                            "ابعاد این ردیف: ${MeasurementUnits.fromMillimetres(batch.first().widthMm, unitSystem, decimalPlaces, fractionDenominator)} × ${MeasurementUnits.fromMillimetres(batch.first().heightMm, unitSystem, decimalPlaces, fractionDenominator)}",
                            "Dimensions: ${MeasurementUnits.fromMillimetres(batch.first().widthMm, unitSystem, decimalPlaces, fractionDenominator)} × ${MeasurementUnits.fromMillimetres(batch.first().heightMm, unitSystem, decimalPlaces, fractionDenominator)}"
                        ),
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                    OutlinedTextField(
                        value = offcutBatchQuantityDraft,
                        onValueChange = { next -> if (next.all(Char::isDigit)) offcutBatchQuantityDraft = next },
                        label = { Text(appText(languageCode, "تعداد ورق", "Sheet quantity")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = quantityValue == null || quantityValue !in 1..10_000,
                        modifier = Modifier.testTag("stock-batch-quantity-input")
                    )
                    Text(
                        appText(
                            languageCode,
                            "مقدار جدید جایگزین تعداد فعلی ${batch.size} می‌شود.",
                            "This replaces the current quantity of ${batch.size}."
                        ),
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.testTag("stock-batch-quantity-save"),
                    enabled = quantityValue != null && quantityValue in 1..10_000,
                    onClick = {
                        val currentBatch = editingOffcutBatch ?: return@TextButton
                        val updatedBatch = resizeStockInventoryBatch(currentBatch, quantityValue!!)
                        store.replaceConsumedOffcuts(currentBatch.map { it.id }.toSet(), updatedBatch)
                        offcuts = store.loadOffcuts()
                        showOffcutQuantityDialog = false
                        editingOffcutBatch = null
                        invalidateCuttingResult()
                    }
                ) { Text(appText(languageCode, "ذخیره", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showOffcutQuantityDialog = false
                    editingOffcutBatch = null
                }) { Text(appText(languageCode, "انصراف", "Cancel")) }
            }
        )
    }

    val editingOffcut = editingOffcutId?.let { id -> offcuts.firstOrNull { it.id == id } }
    if (editingOffcut != null) {
        StockDetailsDialog(
            row = TableRowDraft(
                id = editingOffcut.id.hashCode().toLong(),
                width = editingOffcut.widthMm.toString(),
                length = editingOffcut.heightMm.toString(),
                material = editingOffcut.material,
                thickness = editingOffcut.thicknessMm.toString(),
                grainDirection = editingOffcut.grainDirection,
                label = editingOffcut.label
            ),
            languageCode = languageCode,
            showDimensions = true,
            onDismiss = { editingOffcutId = null; editingOffcutBatch = null },
            onSave = { updated ->
                val batchItems = editingOffcutBatch ?: listOf(editingOffcut)
                val updatedBatch = batchItems.map { stock ->
                    stock.copy(
                        widthMm = updated.width.toInt(),
                        heightMm = updated.length.toInt(),
                        material = updated.material,
                        thicknessMm = updated.thickness.toInt(),
                        grainDirection = updated.grainDirection,
                        label = updated.label
                    )
                }
                store.replaceConsumedOffcuts(batchItems.map { it.id }.toSet(), updatedBatch)
                offcuts = store.loadOffcuts()
                editingOffcutId = null
                editingOffcutBatch = null
                invalidateCuttingResult()
            }
        )
    }

    val bandingRow = partRows.getOrNull(editingBandingRowIndex)
    if (bandingRow != null) {
        PartBandingDialog(
            languageCode = languageCode,
            initialTop = bandingRow.edgeTop,
            initialLeft = bandingRow.edgeLeft,
            initialBottom = bandingRow.edgeBottom,
            initialRight = bandingRow.edgeRight,
            onDismiss = { editingBandingRowIndex = -1 },
            onSave = { top, left, bottom, right ->
                val changed = bandingRow.copy(
                    edgeTop = top,
                    edgeLeft = left,
                    edgeBottom = bottom,
                    edgeRight = right,
                    edgeBandingConfigured = true,
                    bandingType = partRowBandingSummary(top, left, bottom, right),
                    bandingEdited = true
                )
                partRows = partRows.toMutableList().also { it[editingBandingRowIndex] = changed }
                if (listOf(top, left, bottom, right).any { it.isNotBlank() } && !bandingEnabled) {
                    bandingEnabled = true
                    save(bandingEnabledValue = true)
                }
                result = null
                editingBandingRowIndex = -1
            }
        )
    }

    val editingPart = parts.firstOrNull { it.id == editingPartId }
    if (editingPart != null) {
        PartDetailsDialog(
            part = editingPart,
            languageCode = languageCode,
            considerMaterials = considerMaterials,
            considerGrainDirection = considerGrainDirection,
            considerThickness = considerThickness,
            bandingEnabled = bandingEnabled,
            onDismiss = { editingPartId = null },
            onSave = { changedPart ->
                val updated = parts.map { if (it.id == changedPart.id) changedPart else it }
                parts = updated
                partRows = partRows.map { row ->
                    if (row.id == changedPart.id) row.copy(
                        label = changedPart.label,
                        material = changedPart.material,
                        grainDirection = changedPart.grainDirection,
                        bandingType = commonEdgeBandingValue(changedPart).orEmpty(),
                        bandingEdited = false,
                        edgeTop = changedPart.edgeTop,
                        edgeLeft = changedPart.edgeLeft,
                        edgeBottom = changedPart.edgeBottom,
                        edgeRight = changedPart.edgeRight,
                        edgeBandingConfigured = changedPart.edgeBandingConfigured
                    ) else row
                }
                save(updated)
                editingPartId = null
                result = null
            }
        )
    }

    if (showRenameProject) {
        AlertDialog(
            onDismissRequest = { showRenameProject = false },
            title = { Text(appText(languageCode, "تغییر نام پروژه", "Rename project")) },
            text = {
                OutlinedTextField(
                    value = projectNameDraft,
                    onValueChange = { projectNameDraft = it },
                    label = { Text(appText(languageCode, "نام پروژه", "Project name")) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(enabled = projectNameDraft.isNotBlank(), onClick = {
                    val renamed = active.copy(name = projectNameDraft.trim())
                    store.saveProject(renamed)
                    projects = store.loadProjects()
                    showRenameProject = false
                }) { Text(appText(languageCode, "ذخیره", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showRenameProject = false }) { Text(appText(languageCode, "انصراف", "Cancel")) } }
        )
    }

    if (showDeleteProjectConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteProjectConfirm = false },
            title = { Text(appText(languageCode, "حذف پروژه", "Delete project")) },
            text = { Text(appText(languageCode, "پروژه «${active.name}» حذف شود؟ این کار قابل بازگشت نیست.", "Delete project “${active.name}”? This cannot be undone.")) },
            confirmButton = {
                TextButton(onClick = {
                    store.deleteProject(activeId)
                    projects = store.loadProjects()
                    activeId = projects.first().id
                    showDeleteProjectConfirm = false
                    result = null
                }) { Text(appText(languageCode, "حذف", "Delete"), color = Red) }
            },
            dismissButton = { TextButton(onClick = { showDeleteProjectConfirm = false }) { Text(appText(languageCode, "انصراف", "Cancel")) } }
        )
    }

    if (showNewProject) {
        AlertDialog(onDismissRequest = { showNewProject = false }, title = { Text("پروژه جدید") },
            text = { OutlinedTextField(newName, { newName = it }, label = { Text("نام پروژه یا سفارش") }, singleLine = true) },
            confirmButton = { TextButton(enabled = newName.isNotBlank(), onClick = {
                val created = store.createProject(newName); projects = store.loadProjects(); activeId = created.id; showNewProject = false; result = null
            }) { Text("ساخت") } },
            dismissButton = { TextButton(onClick = { showNewProject = false }) { Text("انصراف") } })
    }

}


@Composable
internal fun FullScreenCuttingResultsPage(
    output: CuttingResult,
    projectName: String,
    selectedSheetIndex: Int,
    stackEqualLayouts: Int,
    showLabels: Boolean,
    unitSystem: String,
    decimalPlaces: Int,
    fractionDenominator: Int,
    showDimensions: Boolean,
    filledPanels: Boolean,
    showCutOrder: Boolean,
    showBandingMarkers: Boolean,
    bandingEnabled: Boolean,
    bandingDirection: String,
    offcutsSaved: Boolean,
    errorText: String,
    modifier: Modifier = Modifier,
    onExportImage: (SheetResult) -> Unit,
    onPrint: (SheetResult) -> Unit,
    onExportSvg: (SheetResult) -> Unit,
    onExportDxf: (SheetResult) -> Unit,
    onSaveOffcuts: () -> Unit,
    onExportExcel: () -> Unit,
    onStartWorkshop: (SheetResult) -> Unit
) {
    val sheetGroups = remember(output, stackEqualLayouts) {
        displaySheetGroups(output.sheets, stackEqualLayouts)
    }
    val safeIndex = selectedSheetIndex.coerceIn(0, (sheetGroups.size - 1).coerceAtLeast(0))
    val selectedGroup = sheetGroups.getOrNull(safeIndex)
    val sheet = selectedGroup?.sheet
    var activeDialog by remember(output) { mutableStateOf("") }
    val placedParts = output.sheets.sumOf { it.placements.size }
    val totalCuts = output.sheets.sumOf { it.cutSteps.size }
    val usedPercent = if (output.totalArea > 0L) (output.usedArea * 100.0 / output.totalArea).toInt() else 0
    val currentSheetUsedPercent = sheet?.let {
        if (it.sheetArea > 0L) (it.usedArea * 100.0 / it.sheetArea).toInt() else 0
    } ?: 0
    val currentSheetCutLength = sheet?.cutSteps?.sumOf { cut ->
        val dx = cut.x2Mm - cut.x1Mm
        val dy = cut.y2Mm - cut.y1Mm
        sqrt(dx * dx + dy * dy)
    } ?: 0.0
    val currentBandingStats = if (bandingEnabled && sheet != null) {
        bandingLengthsByType(
            sheet.placements.map { it.part.copy(quantity = 1) },
            bandingDirection
        )
    } else emptyMap()

    Column(
        modifier
            .fillMaxSize()
            .background(Color(0xFFF2F2F2))
            .testTag("mdfcut-dedicated-results"),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        if (sheet != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(Color.White)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ورق ${sheet.index}" +
                        (if (selectedGroup.count > 1) " × ${selectedGroup.count}" else ""),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color(0xFF263238)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${sheet.placements.size} قطعه  |  ${sheet.offcuts.size} پرت",
                    fontSize = 11.sp,
                    color = Color(0xFF52616A)
                )
            }

            SheetPreview(
                sheet = sheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                showLabels = showLabels,
                unitSystem = unitSystem,
                decimalPlaces = decimalPlaces,
                fractionDenominator = fractionDenominator,
                showDimensions = showDimensions,
                filledPanels = filledPanels,
                showCutOrder = showCutOrder,
                showBandingMarkers = showBandingMarkers,
                allowFullScreen = false,
                fullScreenMode = true
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 26.dp)
                    .background(Color.White)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ورق ${safeIndex + 1} از ${sheetGroups.size}  ·  بهره‌وری ${currentSheetUsedPercent}٪",
                    fontSize = 10.sp,
                    color = Color(0xFF455A64),
                    modifier = Modifier.weight(1f)
                )
                if (output.unplaced.isNotEmpty()) {
                    Text(
                        "${output.unplaced.sumOf { it.quantity }} قطعه جا نشده",
                        fontSize = 10.sp,
                        color = Red
                    )
                }
            }
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = Red, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("برای این ورودی هیچ قطعه‌ای روی ورق موجود جاگذاری نشد.", fontWeight = FontWeight.SemiBold)
                    Text("از بخش قطعات جا نشده، علت هر مورد را ببینید.", fontSize = 12.sp, color = Color.Gray)
                }
            }
        }

        if (errorText.isNotBlank()) {
            Text(
                errorText,
                Modifier.fillMaxWidth().background(Color(0xFFFFF3E0)).padding(horizontal = 10.dp, vertical = 5.dp),
                color = Color(0xFF8A5A16),
                fontSize = 11.sp
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .background(Color.White)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            TextButton(onClick = { activeDialog = "stats" }) {
                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("آمار", fontSize = 11.sp)
            }
            TextButton(onClick = { activeDialog = "cuts" }, enabled = sheet?.cutSteps?.isNotEmpty() == true) {
                Icon(Icons.Default.FormatListNumbered, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("ترتیب برش", fontSize = 11.sp)
            }
            TextButton(onClick = { activeDialog = "unplaced" }, enabled = output.unplaced.isNotEmpty()) {
                Icon(Icons.Default.WarningAmber, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("جا نشده‌ها", fontSize = 11.sp)
            }
            TextButton(onClick = { sheet?.let(onExportImage) }, enabled = sheet != null) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("تصویر", fontSize = 11.sp)
            }
            TextButton(onClick = { sheet?.let(onPrint) }, enabled = sheet != null) {
                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("چاپ", fontSize = 11.sp)
            }
            TextButton(onClick = { sheet?.let(onExportSvg) }, enabled = sheet != null) {
                Text("SVG", fontSize = 11.sp)
            }
            TextButton(onClick = { sheet?.let(onExportDxf) }, enabled = sheet != null) {
                Text("DXF", fontSize = 11.sp)
            }
            TextButton(onClick = onSaveOffcuts, enabled = !offcutsSaved && output.sheets.any { it.offcuts.isNotEmpty() }) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("ذخیره پرت‌ها", fontSize = 11.sp)
            }
            TextButton(onClick = onExportExcel) {
                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("Excel", fontSize = 11.sp)
            }
            TextButton(onClick = { sheet?.let(onStartWorkshop) }, enabled = sheet?.cutSteps?.isNotEmpty() == true) {
                Text("راهنمای برش", fontSize = 11.sp)
            }
        }
    }

    if (activeDialog == "stats") {
        AlertDialog(
            onDismissRequest = { activeDialog = "" },
            title = { Text("آمار برش · $projectName") },
            text = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatisticsTable(
                        "آمار کلی پروژه",
                        listOf(
                            "تعداد ورق مصرف‌شده" to output.sheets.size.toString(),
                            "تعداد قطعات جاگذاری‌شده" to placedParts.toString(),
                            "قطعات جا نشده" to output.unplaced.sumOf { it.quantity }.toString(),
                            "مساحت مصرفی" to MeasurementUnits.formatAreaFromSquareMillimetres(output.usedArea, unitSystem, decimalPlaces),
                            "درصد بهره‌وری" to "$usedPercent٪",
                            "تعداد کل برش‌ها" to totalCuts.toString(),
                            "ضخامت تیغ" to MeasurementUnits.fromMillimetres(output.kerf, unitSystem, decimalPlaces, fractionDenominator)
                        )
                    )
                    if (sheet != null) {
                        StatisticsTable(
                            "مشخصات ورق ${sheet.index}",
                            buildList {
                                add("طول ورق" to MeasurementUnits.fromMillimetres(maxOf(sheet.sheetWidth, sheet.sheetHeight), unitSystem, decimalPlaces, fractionDenominator))
                                add("عرض ورق" to MeasurementUnits.fromMillimetres(minOf(sheet.sheetWidth, sheet.sheetHeight), unitSystem, decimalPlaces, fractionDenominator))
                                add("تعداد قطعات" to sheet.placements.size.toString())
                                add("مساحت مصرفی" to MeasurementUnits.formatAreaFromSquareMillimetres(sheet.usedArea, unitSystem, decimalPlaces))
                                add("درصد بهره‌وری" to "$currentSheetUsedPercent٪")
                                add("پرت غیرقابل استفاده" to MeasurementUnits.formatAreaFromSquareMillimetres(sheet.wasteArea, unitSystem, decimalPlaces))
                                add("پرت قابل استفاده" to MeasurementUnits.formatAreaFromSquareMillimetres(sheet.offcutArea, unitSystem, decimalPlaces))
                                add("تعداد برش‌ها" to sheet.cutSteps.size.toString())
                                add("طول کل برش" to MeasurementUnits.fromMillimetres(currentSheetCutLength, unitSystem, decimalPlaces, fractionDenominator))
                                currentBandingStats.forEach { (type, length) -> add(type to String.format("%.2f m", length)) }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeDialog = "" }) { Text("بستن") }
            }
        )
    }

    if (activeDialog == "cuts") {
        AlertDialog(
            onDismissRequest = { activeDialog = "" },
            title = { Text("ترتیب برش · ورق ${sheet?.index ?: 0}") },
            text = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    sheet?.cutSteps?.forEach { cut ->
                        val axis = if (cut.axis == CutAxis.VERTICAL) "عمودی" else "افقی"
                        val coordinate = if (cut.axis == CutAxis.VERTICAL) cut.x1Mm else cut.y1Mm
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(cut.number.toString(), Modifier.width(28.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(cut.partName, Modifier.weight(1f), fontSize = 11.sp, maxLines = 1)
                            Text("$axis · " + MeasurementUnits.fromMillimetres(coordinate, unitSystem, decimalPlaces, fractionDenominator), fontSize = 11.sp)
                        }
                        HorizontalDivider(color = Color(0xFFE6E6E6), thickness = 0.5.dp)
                    }
                    sheet?.let {
                        OutlinedButton(
                            onClick = { activeDialog = ""; onStartWorkshop(it) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) { Text("شروع راهنمای برش مرحله‌به‌مرحله") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeDialog = "" }) { Text("بستن") }
            }
        )
    }

    if (activeDialog == "unplaced") {
        AlertDialog(
            onDismissRequest = { activeDialog = "" },
            title = { Text("قطعات جا نشده") },
            text = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (output.unplaced.isEmpty()) {
                        Text("تمام قطعات جاگذاری شده‌اند.")
                    } else {
                        output.unplaced.forEach { part ->
                            Text(
                                part.name + " · " +
                                    MeasurementUnits.fromMillimetres(part.width, unitSystem, decimalPlaces, fractionDenominator) +
                                    " × " +
                                    MeasurementUnits.fromMillimetres(part.height, unitSystem, decimalPlaces, fractionDenominator) +
                                    " · تعداد " + part.quantity,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                            HorizontalDivider(color = Color(0xFFE6E6E6), thickness = 0.5.dp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeDialog = "" }) { Text("بستن") }
            }
        )
    }
}



@Composable
internal fun StockInventoryBatchQuantityCell(
    quantity: Int,
    modifier: Modifier = Modifier,
    testTag: String = "stock-batch-quantity",
    onClick: () -> Unit
) {
    Box(
        modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Text(
            quantity.toString(),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Blue,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                textDirection = androidx.compose.ui.text.style.TextDirection.Ltr
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TableCell(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Decimal
) {
    val focusManager = LocalFocusManager.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = modifier.fillMaxHeight().background(Color.Transparent).padding(horizontal = 3.dp), contentAlignment = Alignment.CenterEnd) {
            BasicTextField(
                value = value,
                onValueChange = { next ->
                    if (next.all { it.isDigit() || it in "./- " || it == 39.toChar() || it == 34.toChar() }) onValueChange(next)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    textDirection = androidx.compose.ui.text.style.TextDirection.Ltr,
                    color = Color(0xFF222222)
                ),
                decorationBox = { inner -> inner() }
            )
        }
    }
}

@Composable
private fun TextCell(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 12
) {
    val focusManager = LocalFocusManager.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(modifier = modifier.fillMaxHeight().background(Color.Transparent).padding(horizontal = 3.dp), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = fontSizeSp.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                    color = Color(0xFF222222)
                ),
                decorationBox = { inner -> inner() }
            )
        }
    }
}


private fun unitLabel(unit: String, languageCode: String = "fa"): String = when (unit) {
    MeasurementUnits.GENERIC -> appText(languageCode, "عمومی", "Generic")
    MeasurementUnits.MM -> appText(languageCode, "میلی‌متر", "mm")
    MeasurementUnits.CM -> appText(languageCode, "سانتی‌متر", "cm")
    MeasurementUnits.INCHES -> appText(languageCode, "اینچ", "in")
    MeasurementUnits.INCHES_FRAC -> appText(languageCode, "اینچ کسری", "in (fraction)")
    MeasurementUnits.FEET_INCHES -> appText(languageCode, "فوت/اینچ", "ft/in")
    MeasurementUnits.FEET_INCHES_FRAC -> appText(languageCode, "فوت/اینچ کسری", "ft/in (fraction)")
    else -> "mm"
}

@Composable
private fun SettingsToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 30.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            Modifier.weight(1f).clickable { onCheckedChange(!checked) },
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.size(28.dp),
            colors = CheckboxDefaults.colors(
                checkedColor = Blue,
                uncheckedColor = Color(0xFF9AA5AA),
                checkmarkColor = Color.White
            )
        )
    }
}

 
internal fun cuttingPlanFingerprint(result: CuttingResult): String {
    val canonical = buildString {
        append("kerf=").append(result.kerf).append(';')
        result.sheets.sortedBy { it.index }.forEach { sheet ->
            append("S:").append(sheet.index).append(':')
                .append(sheet.sheetWidth).append('x').append(sheet.sheetHeight).append(':')
                .append(sheet.material).append(':').append(sheet.thicknessMm).append(':')
                .append(sheet.grainDirection).append(';')
            sheet.placements.sortedWith(compareBy<Placement> { it.y }.thenBy { it.x }.thenBy { it.part.id }).forEach { placement ->
                append("P:").append(placement.part.id).append(':')
                    .append(placement.x).append(',').append(placement.y).append(',')
                    .append(placement.width).append('x').append(placement.height).append(',')
                    .append(placement.rotated).append(';')
            }
            sheet.cutSteps.forEach { cut ->
                append("C:").append(cut.number).append(':').append(cut.axis).append(':')
                    .append(cut.x1Mm).append(',').append(cut.y1Mm).append(',')
                    .append(cut.x2Mm).append(',').append(cut.y2Mm).append(';')
            }
        }
    }
    return MessageDigest.getInstance("SHA-256")
        .digest(canonical.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

internal data class SheetDisplayGroup(val sheet: SheetResult, val count: Int)

internal fun displaySheetGroups(sheets: List<SheetResult>, mode: Int): List<SheetDisplayGroup> {
    if (sheets.isEmpty() || mode == 2) return sheets.map { SheetDisplayGroup(it, 1) }
    fun signature(sheet: SheetResult): String {
        val placements = sheet.placements.sortedWith(compareBy<Placement> { it.y }.thenBy { it.x })
            .joinToString(";") { p ->
                "${p.part.name}:${p.part.label}:${p.part.material}:${p.part.grainDirection}:" +
                    "${p.part.edgeTop},${p.part.edgeLeft},${p.part.edgeBottom},${p.part.edgeRight}:" +
                    "${p.part.width}x${p.part.height}x${p.part.thicknessMm}@${p.x},${p.y}:${p.width}x${p.height}:${p.rotated}"
            }
        val cuts = sheet.cutSteps.joinToString(";") { "${it.axis}:${it.x1Mm},${it.y1Mm},${it.x2Mm},${it.y2Mm}" }
        return "${sheet.sheetWidth}x${sheet.sheetHeight}|${sheet.material}|${sheet.thicknessMm}|${sheet.grainDirection}|$placements|$cuts"
    }
    val grouped = sheets.groupBy(::signature)
    val shouldStack = mode == 1 || (mode == 0 && sheets.size > 5 && grouped.values.any { it.size > 2 })
    if (!shouldStack) return sheets.map { SheetDisplayGroup(it, 1) }
    return grouped.values.map { group -> SheetDisplayGroup(group.first(), group.size) }
}

internal fun bandingLengthsByType(parts: List<Part>, defaultMode: String): Map<String, Double> {
    val totals = linkedMapOf<String, Long>()
    fun add(type: String, length: Long, quantity: Int) {
        if (type.isNotBlank() && length > 0) totals[type] = (totals[type] ?: 0L) + length * quantity
    }
    parts.forEach { part ->
        val hasIndividualEdges = part.edgeBandingConfigured ||
            listOf(part.edgeTop, part.edgeLeft, part.edgeBottom, part.edgeRight).any { it.isNotBlank() }
        if (hasIndividualEdges) {
            add(part.edgeTop, part.width.toLong(), part.quantity)
            add(part.edgeBottom, part.width.toLong(), part.quantity)
            add(part.edgeLeft, part.height.toLong(), part.quantity)
            add(part.edgeRight, part.height.toLong(), part.quantity)
        } else {
            val longSide = maxOf(part.width, part.height).toLong()
            val shortSide = minOf(part.width, part.height).toLong()
            when (defaultMode) {
                "LONG_EDGES" -> add("PVC 1 mm", longSide * 2L, part.quantity)
                "SHORT_EDGES" -> add("PVC 1 mm", shortSide * 2L, part.quantity)
                else -> add("PVC 1 mm", 2L * (longSide + shortSide), part.quantity)
            }
        }
    }
    return totals.mapValues { it.value / 1000.0 }
}

internal fun bandingLengthMeters(parts: List<Part>, mode: String): Double =
    bandingLengthsByType(parts, mode).values.sum()

internal fun optimizeFromInventory(
    inventory: List<StoredOffcut>,
    parts: List<Part>,
    kerfMm: Int,
    onlyOneSheet: Boolean,
    optimizationPriority: Int = 0,
    cuttingOptions: CuttingOptions = CuttingOptions(),
    considerMaterials: Boolean = false,
    considerGrainDirection: Boolean = false,
    considerThickness: Boolean = false,
    onProgress: ((Int) -> Unit)? = null
): CuttingResult {
    require(inventory.any { it.enabled }) { "هیچ ورق فعالی در موجودی وجود ندارد." }

    data class StockKey(
        val width: Int,
        val height: Int,
        val material: String,
        val grain: String,
        val thickness: Int
    )
    data class StockBatch(
        val width: Int,
        val height: Int,
        val material: String,
        val grain: String,
        val thickness: Int,
        val stockIds: MutableList<String>,
        var quantity: Int
    )
    data class PlannedSheet(
        val batchIndex: Int,
        val sheet: SheetResult,
        val remaining: List<Part>,
        val placedCount: Int
    )
    data class SearchState(
        val remaining: List<Part>,
        val stockCounts: List<Int>,
        val path: List<PlannedSheet>
    )

    val batches = inventory.filter { it.enabled }
        .groupBy { StockKey(it.widthMm, it.heightMm, it.material, it.grainDirection, it.thicknessMm) }
        .map { entry ->
            StockBatch(
                entry.key.width,
                entry.key.height,
                entry.key.material,
                entry.key.grain,
                entry.key.thickness,
                entry.value.map { it.id }.toMutableList(),
                entry.value.size
            )
        }
        .toMutableList()

    var remaining = parts.filter { it.enabled }
    val chosenSheets = mutableListOf<SheetResult>()
    val priority = optimizationPriority.coerceIn(0, 3)
    val maximumRounds = batches.sumOf { it.quantity }.coerceAtLeast(1)
    val maximumAvailableSheets = batches.sumOf { it.quantity }.coerceAtLeast(1)
    val lookAheadDepth = if (onlyOneSheet) 1 else minOf(3, maximumAvailableSheets)
    val beamWidth = when {
        batches.size <= 3 -> 8
        batches.size <= 6 -> 5
        batches.size <= 12 -> 3
        else -> 1
    }
    val estimatedEvaluationsPerRound =
        (lookAheadDepth * (beamWidth + 1) * batches.size).coerceAtLeast(1)
    var completedEvaluations = 0
    var completedRounds = 0
    var lastReportedProgress = 0

    fun reportProgress(fraction: Double) {
        val percent = (fraction.coerceIn(0.0, 1.0) * 100.0)
            .toInt()
            .coerceIn(lastReportedProgress, 100)
        if (percent > lastReportedProgress) {
            lastReportedProgress = percent
            onProgress?.invoke(percent)
        }
    }

    fun compatible(part: Part, batch: StockBatch): Boolean {
        val materialMatches = !considerMaterials || part.material.equals(batch.material, ignoreCase = true)
        val grainMatches = !considerGrainDirection || part.grainDirection == "NONE" ||
            batch.grain == "UNKNOWN" || part.grainDirection == batch.grain
        val thicknessMatches = !considerThickness || part.thicknessMm == batch.thickness
        return materialMatches && grainMatches && thicknessMatches
    }

    fun usableSize(batch: StockBatch): Pair<Int, Int> =
        (batch.width - cuttingOptions.edgeTrim.left - cuttingOptions.edgeTrim.right) to
            (batch.height - cuttingOptions.edgeTrim.top - cuttingOptions.edgeTrim.bottom)

    fun canFitOnOneSheet(part: Part, batch: StockBatch): Boolean {
        val (usableW, usableH) = usableSize(batch)
        if (usableW <= 0 || usableH <= 0) return false
        fun validGap(gap: Int): Boolean =
            gap == 0 || (gap >= kerfMm && gap - kerfMm >= cuttingOptions.minimumTrimDimensionMm)
        fun fits(width: Int, height: Int): Boolean =
            width <= usableW && height <= usableH &&
                validGap(usableW - width) && validGap(usableH - height)

        if (fits(part.width, part.height)) return true
        val rotationAllowed = part.canRotate &&
            !(considerGrainDirection && part.grainDirection != "NONE")
        return rotationAllowed && fits(part.height, part.width)
    }

    /*
     * This is an optimistic feasibility bound. It can reject a choice only when
     * remaining area or per-row sheet capacity is mathematically insufficient.
     * It deliberately does not pretend that area alone proves a complete layout.
     */
    fun remainingPanelsCanStillFit(
        remainingParts: List<Part>,
        stockCounts: List<Int>
    ): Boolean {
        if (remainingParts.isEmpty()) return true
        val availableIndices = batches.indices.filter { stockCounts[it] > 0 }
        if (availableIndices.isEmpty()) return false

        val requiredArea = remainingParts.sumOf { part ->
            part.width.toLong() * part.height * part.quantity
        }
        val availableArea = availableIndices.sumOf { index ->
            val (usableW, usableH) = usableSize(batches[index])
            usableW.coerceAtLeast(0).toLong() * usableH.coerceAtLeast(0) * stockCounts[index]
        }
        if (requiredArea > availableArea) return false

        for (part in remainingParts) {
            var optimisticCapacity = 0L
            for (index in availableIndices) {
                val batch = batches[index]
                if (!compatible(part, batch) || !canFitOnOneSheet(part, batch)) continue
                val (usableW, usableH) = usableSize(batch)
                val panelArea = part.width.toLong() * part.height
                val perSheetUpperBound =
                    (usableW.toLong() * usableH / panelArea).coerceAtLeast(0L)
                optimisticCapacity += perSheetUpperBound * stockCounts[index]
            }
            if (optimisticCapacity < part.quantity.toLong()) return false
        }
        return true
    }

    fun stateSignature(state: SearchState): String {
        val stock = state.stockCounts.joinToString(",")
        val panels = state.remaining.sortedBy { it.id }
            .joinToString(",") { "${it.id}:${it.quantity}" }
        return "$stock|$panels"
    }

    fun remainingCount(state: SearchState): Int =
        state.remaining.sumOf { it.quantity }

    fun totalSheetArea(state: SearchState): Long =
        state.path.sumOf { it.sheet.sheetArea }

    fun totalUnusedArea(state: SearchState): Long =
        state.path.sumOf { (it.sheet.sheetArea - it.sheet.usedArea).coerceAtLeast(0L) }

    fun totalPanelArea(state: SearchState): Long =
        state.path.sumOf { it.sheet.usedArea }

    fun totalCutCount(state: SearchState): Int =
        state.path.sumOf { it.sheet.cutSteps.size }

    fun totalSawLength(state: SearchState): Double =
        state.path.sumOf { totalCutLengthMm(it.sheet) }

    fun totalScrapArea(state: SearchState): Long =
        state.path.sumOf { it.sheet.wasteArea }

    fun distinctPartRows(state: SearchState): Int =
        state.path.asSequence()
            .flatMap { it.sheet.placements.asSequence() }
            .map { it.part.id }
            .distinct()
            .count()

    fun stateReusableOffcutQuality(state: SearchState): ReusableOffcutQuality {
        val finalSheetOffcuts = state.path.lastOrNull()?.sheet?.offcuts.orEmpty()
        val largest = finalSheetOffcuts.asSequence()
            .maxWithOrNull(
                compareBy<Offcut> { it.width.toLong() * it.height }
                    .thenBy { minOf(it.width, it.height) }
            )
        return ReusableOffcutQuality(
            largestAreaMm2 = largest?.let { it.width.toLong() * it.height } ?: 0L,
            largestShortSideMm = largest?.let { minOf(it.width, it.height) } ?: 0
        )
    }

    fun compareStates(a: SearchState, b: SearchState): Int {
        var comparison = remainingCount(a).compareTo(remainingCount(b))
        if (comparison != 0) return comparison

        when (priority) {
            1 -> {
                comparison = totalCutCount(a).compareTo(totalCutCount(b))
                if (comparison != 0) return comparison
                comparison = totalSawLength(a).compareTo(totalSawLength(b))
                if (comparison != 0) return comparison
                comparison = totalUnusedArea(a).compareTo(totalUnusedArea(b))
                if (comparison != 0) return comparison
            }
            2 -> {
                comparison = totalSheetArea(a).compareTo(totalSheetArea(b))
                if (comparison != 0) return comparison
                comparison = totalUnusedArea(a).compareTo(totalUnusedArea(b))
                if (comparison != 0) return comparison
            }
            3 -> {
                comparison = distinctPartRows(b).compareTo(distinctPartRows(a))
                if (comparison != 0) return comparison
                comparison = totalPanelArea(b).compareTo(totalPanelArea(a))
                if (comparison != 0) return comparison
                comparison = totalUnusedArea(a).compareTo(totalUnusedArea(b))
                if (comparison != 0) return comparison
            }
            else -> {
                comparison = totalUnusedArea(a).compareTo(totalUnusedArea(b))
                if (comparison != 0) return comparison
                comparison = totalSawLength(a).compareTo(totalSawLength(b))
                if (comparison != 0) return comparison
                comparison = totalCutCount(a).compareTo(totalCutCount(b))
                if (comparison != 0) return comparison
            }
        }

        comparison = totalScrapArea(a).compareTo(totalScrapArea(b))
        if (comparison != 0) return comparison
        comparison = totalSheetArea(a).compareTo(totalSheetArea(b))
        if (comparison != 0) return comparison
        comparison = a.path.size.compareTo(b.path.size)
        if (comparison != 0) return comparison

        // When all cumulative objectives tie, prefer the route whose final sheet
        // leaves the largest reusable rectangular remnant; ignore input stock order.
        comparison = stateReusableOffcutQuality(b).compareTo(stateReusableOffcutQuality(a))
        if (comparison != 0) return comparison

        // Stable tie-break: when complete sequences have equal aggregate quality,
        // consume the larger required boards earlier and leave the smaller board last.
        val sharedDepth = minOf(a.path.size, b.path.size)
        for (index in 0 until sharedDepth) {
            val areaA = a.path[index].sheet.sheetArea
            val areaB = b.path[index].sheet.sheetArea
            comparison = areaB.compareTo(areaA)
            if (comparison != 0) return comparison
            comparison = a.path[index].batchIndex.compareTo(b.path[index].batchIndex)
            if (comparison != 0) return comparison
        }
        return 0
    }

    fun generateNextStates(state: SearchState, depthIndex: Int): List<SearchState> {
        val activeIndices = batches.indices.filter { state.stockCounts[it] > 0 }
        if (activeIndices.isEmpty()) return emptyList()
        val generated = mutableListOf<SearchState>()

        for ((candidatePosition, index) in activeIndices.withIndex()) {
            val batch = batches[index]
            val eligibleParts = state.remaining.filter { part ->
                compatible(part, batch)
            }.map { part ->
                // A defined grain direction forbids a 90° rotation while grain matching is enabled.
                if (considerGrainDirection && part.grainDirection != "NONE") {
                    part.copy(canRotate = false)
                } else {
                    part
                }
            }
            if (eligibleParts.isEmpty()) continue

            fun reportCandidateProgress(candidatePercent: Int) {
                if (depthIndex != 0) return
                val withinRound = (
                    completedEvaluations + candidatePercent.coerceIn(0, 100) / 100.0
                ) / estimatedEvaluationsPerRound.toDouble()
                reportProgress(
                    (completedRounds + withinRound) / maximumRounds.toDouble()
                )
            }

            val packed = runCatching {
                CuttingEngine.optimize(
                    batch.width,
                    batch.height,
                    kerfMm,
                    eligibleParts,
                    cuttingOptions.copy(optimizationPriority = priority),
                    maxSheets = 1,
                    onProgress = if (depthIndex == 0) ::reportCandidateProgress else null
                )
            }.getOrNull()
            completedEvaluations++
            reportCandidateProgress(100)
            val firstSheet = packed?.sheets?.firstOrNull() ?: continue

            val after = subtractPlacedParts(state.remaining, listOf(firstSheet))
            val beforeCount = state.remaining.sumOf { it.quantity }
            val afterCount = after.sumOf { it.quantity }
            if (afterCount >= beforeCount) continue

            val nextCounts = state.stockCounts.toMutableList()
            nextCounts[index]--
            val planned = PlannedSheet(
                batchIndex = index,
                sheet = firstSheet,
                remaining = after,
                placedCount = beforeCount - afterCount
            )
            generated += SearchState(
                remaining = after,
                stockCounts = nextCounts,
                path = state.path + planned
            )
        }

        if (generated.isEmpty() || onlyOneSheet) return generated

        // If at least one choice preserves a feasible route for all remaining panels,
        // discard choices that already make the remaining inventory insufficient.
        // When the job is larger than the stock available, retain the best partial path.
        val feasible = generated.filter { child ->
            remainingPanelsCanStillFit(child.remaining, child.stockCounts)
        }
        return feasible.ifEmpty { generated }
    }

    onProgress?.invoke(0)

    while (remaining.isNotEmpty()) {
        val initialState = SearchState(
            remaining = remaining,
            stockCounts = batches.map { it.quantity },
            path = emptyList()
        )
        var frontier = listOf(initialState)
        val terminalStates = mutableListOf<SearchState>()
        var depthIndex = 0

        while (depthIndex < lookAheadDepth && frontier.isNotEmpty()) {
            val expanded = frontier.flatMap { state ->
                if (state.remaining.isEmpty()) emptyList()
                else generateNextStates(state, depthIndex)
            }
            if (expanded.isEmpty()) break

            // Several paths can reach the same remaining parts and stock counts,
            // yet leave different reusable offcuts. Rank those equivalent states
            // before deduplication so input inventory order cannot discard the better path.
            val unique = expanded.groupBy(::stateSignature).values
                .mapNotNull { equivalentStates -> equivalentStates.minWithOrNull(::compareStates) }
                .sortedWith(::compareStates)
            terminalStates += unique.filter { it.remaining.isEmpty() }
            frontier = unique.filter { it.remaining.isNotEmpty() }.take(beamWidth)
            depthIndex++
        }

        val bestState = (terminalStates + frontier).minWithOrNull(::compareStates) ?: break
        val bestStep = bestState.path.firstOrNull() ?: break
        val selectedBatch = batches[bestStep.batchIndex]
        if (selectedBatch.quantity <= 0 || selectedBatch.stockIds.isEmpty()) break

        val consumedStockId = selectedBatch.stockIds.removeAt(0)
        chosenSheets += bestStep.sheet.copy(
            index = chosenSheets.size + 1,
            material = selectedBatch.material,
            grainDirection = selectedBatch.grain,
            thicknessMm = selectedBatch.thickness,
            sourceStockId = consumedStockId
        )
        selectedBatch.quantity--
        completedRounds++
        remaining = bestStep.remaining
        reportProgress(completedRounds.toDouble() / maximumRounds.toDouble())
        if (onlyOneSheet) break
    }

    reportProgress(1.0)
    return CuttingResult(chosenSheets, remaining, kerfMm)
}
private fun subtractPlacedParts(parts: List<Part>, sheets: List<SheetResult>): List<Part> {
    val placed = sheets.flatMap { it.placements }.groupingBy { it.part.id }.eachCount()
    return parts.mapNotNull { part ->
        val left = (part.quantity - (placed[part.id] ?: 0)).coerceAtLeast(0)
        if (left == 0) null else part.copy(quantity = left)
    }
}


@Composable
private fun SectionBar(
    title: String,
    expanded: Boolean,
    actions: @Composable () -> Unit = {},
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(SectionGray).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("◆  $title", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF444444))
        actions()
        Text(if (expanded) "⌄" else "›", fontSize = 22.sp, color = Color.DarkGray)
    }
}

@Composable
private fun SimpleNumber(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value, { next -> if (next.all { it.isDigit() || it == '.' || it == '/' || it == '-' || it == ' ' }) onChange(next) },
        label = { Text(label, fontSize = 11.sp) }, modifier = modifier, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

@Composable
private fun SummaryBox(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) { Column(Modifier.padding(9.dp)) {
        Text(label, fontSize = 10.sp, color = Color.Gray)
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    } }
}

@Composable
private fun StatisticsTable(title: String, rows: List<Pair<String, String>>) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 4.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = LineGray)
            rows.forEachIndexed { index, row ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(row.first, Modifier.weight(1f), fontSize = 12.sp, color = Color(0xFF555555))
                    Text(row.second, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                if (index != rows.lastIndex) HorizontalDivider(color = Color(0xFFE6E6E6), thickness = 0.5.dp)
            }
        }
    }
}

@Composable
internal fun SheetPreview(
    sheet: SheetResult,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
    unitSystem: String = MeasurementUnits.MM,
    decimalPlaces: Int = 2,
    fractionDenominator: Int = 16,
    showDimensions: Boolean = true,
    filledPanels: Boolean = true,
    showCutOrder: Boolean = false,
    showBandingMarkers: Boolean = true,
    highlightedCutNumber: Int? = null,
    allowFullScreen: Boolean = true,
    onExitFullScreen: (() -> Unit)? = null,
    fullScreenMode: Boolean = false
) {
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.toFloat().coerceAtLeast(1f)
    val screenHeightDp = configuration.screenHeightDp.toFloat().coerceAtLeast(1f)
    val normalFitScale = min(
        screenWidthDp / sheet.sheetWidth.coerceAtLeast(1),
        screenHeightDp / sheet.sheetHeight.coerceAtLeast(1)
    )
    val rotatedFitScale = min(
        screenWidthDp / sheet.sheetHeight.coerceAtLeast(1),
        screenHeightDp / sheet.sheetWidth.coerceAtLeast(1)
    )
    val bestFullscreenRotation = fullScreenMode && rotatedFitScale > normalFitScale
    var zoom by remember(sheet.index, fullScreenMode) { mutableFloatStateOf(1f) }
    var labelScale by remember(sheet.index) { mutableFloatStateOf(1f) }
    var panZoomEnabled by remember(sheet.index) { mutableStateOf(false) }
    var paletteIndex by remember(sheet.index) { mutableIntStateOf(0) }
    var dimensionsVisible by remember(sheet.index, showDimensions) { mutableStateOf(showDimensions) }
    var cutOrderVisible by remember(sheet.index, showCutOrder) { mutableStateOf(showCutOrder) }
    var rotated90 by remember(sheet.index, fullScreenMode, configuration.screenWidthDp, configuration.screenHeightDp) {
        mutableStateOf(bestFullscreenRotation)
    }
    var panX by remember(sheet.index) { mutableFloatStateOf(0f) }
    var panY by remember(sheet.index) { mutableFloatStateOf(0f) }
    var fullScreenPreview by remember(sheet.index) { mutableStateOf(false) }
    if (allowFullScreen && fullScreenPreview) {
        Dialog(
            onDismissRequest = { fullScreenPreview = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                Modifier.fillMaxSize().testTag("mdfcut-fullscreen-sheet"),
                color = Color(0xFFF1F2F3)
            ) {
                SheetPreview(
                    sheet = sheet,
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    showLabels = showLabels,
                    unitSystem = unitSystem,
                    decimalPlaces = decimalPlaces,
                    fractionDenominator = fractionDenominator,
                    showDimensions = showDimensions,
                    filledPanels = filledPanels,
                    showCutOrder = showCutOrder,
                    showBandingMarkers = showBandingMarkers,
                    highlightedCutNumber = highlightedCutNumber,
                    allowFullScreen = false,
                    onExitFullScreen = { fullScreenPreview = false },
                    fullScreenMode = true
                )
            }
        }
    }

    // Muted, colour-filled panels inspired by Cut List Optimizer.
    // A panel keeps the same colour for every copy of the same part ID.
    val palettes = listOf(
        listOf(
            Color(0xFFF0D5D4), Color(0xFFD5E7F0), Color(0xFFF1E8CF),
            Color(0xFFE4DDF0), Color(0xFFDCE9D9), Color(0xFFF0DFCD)
        ),
        listOf(
            Color(0xFFEAD8E5), Color(0xFFD6E7E8), Color(0xFFF3E4D5),
            Color(0xFFDFE5F2), Color(0xFFE3EBD5), Color(0xFFF1E0DF)
        ),
        listOf(
            Color(0xFFE8DFD0), Color(0xFFD4E3ED), Color(0xFFE9DCE0),
            Color(0xFFDDE8DD), Color(0xFFE7E1F0), Color(0xFFF2E8D3)
        )
    )
    val resetEnabled = zoom != 1f || labelScale != 1f || panX != 0f || panY != 0f
    val toolbarTint = Color(0xFF455A64)

    Column(modifier.background(Color(0xFFF1F2F3))) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(Color.White)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "ورق " + sheet.index,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF263238)
            )
            Spacer(Modifier.weight(1f))
            if (showBandingMarkers && sheet.placements.any { placement ->
                    listOf(
                        placement.part.edgeTop,
                        placement.part.edgeLeft,
                        placement.part.edgeBottom,
                        placement.part.edgeRight
                    ).any(String::isNotBlank)
                }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Canvas(Modifier.width(13.dp).height(3.dp)) { drawLine(Color(0xFFE08A36), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.1.dp.toPx(), 1.4.dp.toPx()))) }
                    Text("نوار PVC", fontSize = 9.sp, color = Color(0xFF9A632B))
                }
                Spacer(Modifier.width(7.dp))
            }
            Text(
                sheet.placements.size.toString() + " قطعه",
                fontSize = 11.sp,
                color = Color(0xFF52616A)
            )
            Spacer(
                Modifier
                    .padding(horizontal = 8.dp)
                    .width(1.dp)
                    .height(14.dp)
                    .background(Color(0xFFD9DEE2))
            )
            Text(
                sheet.offcuts.size.toString() + " پرت",
                fontSize = 11.sp,
                color = Color(0xFF8B8374)
            )
        }

        HorizontalDivider(color = Color(0xFFDCE1E4), thickness = 0.7.dp)
        // Keep all diagram controls in a fixed strip outside the drawing area.
        // This is the CutList Optimizer interaction order: lock, reset, zoom,
        // text size, palette, dimensions, cut order and orientation.
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(Color.White)
                .padding(horizontal = 3.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Scrollable diagram actions stay separate from the pinned full-screen action.
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            IconButton(onClick = { panZoomEnabled = !panZoomEnabled }, modifier = Modifier.size(34.dp)) {
                Icon(if (panZoomEnabled) Icons.Filled.LockOpen else Icons.Filled.Lock, contentDescription = "فعال‌سازی جابه‌جایی و بزرگ‌نمایی", tint = if (panZoomEnabled) Blue else toolbarTint, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { zoom = 1f; labelScale = 1f; panX = 0f; panY = 0f }, enabled = resetEnabled, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.RestartAlt, contentDescription = "بازنشانی نمایش", tint = if (resetEnabled) toolbarTint else Color(0xFFBFC7CB), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { zoom = (zoom + 0.2f).coerceAtMost(3.5f) }, enabled = zoom < 3.5f, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.ZoomIn, contentDescription = "بزرگ‌نمایی", tint = if (zoom < 3.5f) toolbarTint else Color(0xFFBFC7CB), modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = { zoom = (zoom - 0.2f).coerceAtLeast(0.55f) }, enabled = zoom > 0.55f, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.ZoomOut, contentDescription = "کوچک‌نمایی", tint = if (zoom > 0.55f) toolbarTint else Color(0xFFBFC7CB), modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = { labelScale = (labelScale + 0.15f).coerceAtMost(2.50f) }, enabled = labelScale < 2.50f, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.TextIncrease, contentDescription = "افزایش اندازه نوشته‌ها", tint = if (labelScale < 2.50f) toolbarTint else Color(0xFFBFC7CB), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { labelScale = (labelScale - 0.15f).coerceAtLeast(0.60f) }, enabled = labelScale > 0.60f, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.TextDecrease, contentDescription = "کاهش اندازه نوشته‌ها", tint = if (labelScale > 0.60f) toolbarTint else Color(0xFFBFC7CB), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { paletteIndex = (paletteIndex + 1) % palettes.size }, enabled = filledPanels, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Palette, contentDescription = "تغییر رنگ قطعات", tint = if (filledPanels) Blue else Color(0xFFBFC7CB), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { dimensionsVisible = !dimensionsVisible }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Straighten, contentDescription = "نمایش ابعاد", tint = if (dimensionsVisible) Blue else toolbarTint, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { cutOrderVisible = !cutOrderVisible }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.FormatListNumbered, contentDescription = "نمایش ترتیب برش", tint = if (cutOrderVisible) Blue else toolbarTint, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { rotated90 = !rotated90; panX = 0f; panY = 0f }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Rotate90DegreesCcw, contentDescription = "چرخش ۹۰ درجه", tint = if (rotated90) Blue else toolbarTint, modifier = Modifier.size(18.dp))
            }
            }
            if (allowFullScreen) {
                IconButton(
                    onClick = { fullScreenPreview = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Filled.Fullscreen,
                        contentDescription = "نمایش تمام‌صفحه",
                        tint = toolbarTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            } else if (onExitFullScreen != null) {
                IconButton(
                    onClick = onExitFullScreen,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "بستن تمام‌صفحه",
                        tint = toolbarTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 5.dp, vertical = 4.dp)
                .clipToBounds()
                .background(Color(0xFFF0F1F2))
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(panZoomEnabled) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            if (panZoomEnabled) {
                                zoom = (zoom * gestureZoom).coerceIn(0.55f, 3.5f)
                                panX += pan.x
                                panY += pan.y
                            }
                        }
                    }
            ) {
                val displayWidth = if (rotated90) sheet.sheetHeight else sheet.sheetWidth
                val displayHeight = if (rotated90) sheet.sheetWidth else sheet.sheetHeight

                // Reserve space on the bottom and right for the total sheet dimensions,
                // as in the reference optimizer. The drawing surface itself remains clipped.
                val leftMargin = if (dimensionsVisible) 12.dp.toPx() else 10.dp.toPx()
                val topMargin = if (dimensionsVisible) 12.dp.toPx() else 10.dp.toPx()
                val rightMargin = if (dimensionsVisible) 58.dp.toPx() else 12.dp.toPx()
                val bottomMargin = if (dimensionsVisible) 42.dp.toPx() else 12.dp.toPx()
                val availableWidth = (size.width - leftMargin - rightMargin).coerceAtLeast(1f)
                val availableHeight = (size.height - topMargin - bottomMargin).coerceAtLeast(1f)
                val fitScale = min(
                    availableWidth / displayWidth.coerceAtLeast(1),
                    availableHeight / displayHeight.coerceAtLeast(1)
                )
                val scale = fitScale * zoom
                val sheetPixelWidth = displayWidth * scale
                val sheetPixelHeight = displayHeight * scale
                val ox = leftMargin + (availableWidth - sheetPixelWidth) / 2f + panX
                val oy = topMargin + (availableHeight - sheetPixelHeight) / 2f + panY

                fun mappedRect(x: Int, y: Int, width: Int, height: Int): Pair<Offset, Size> {
                    val left = if (rotated90) y else x
                    val top = if (rotated90) sheet.sheetWidth - x - width else y
                    val mappedWidth = if (rotated90) height else width
                    val mappedHeight = if (rotated90) width else height
                    return Pair(
                        Offset(ox + left * scale, oy + top * scale),
                        Size(mappedWidth * scale, mappedHeight * scale)
                    )
                }

                fun mappedPoint(x: Double, y: Double): Offset {
                    return if (rotated90) {
                        Offset(
                            ox + (y * scale).toFloat(),
                            oy + ((sheet.sheetWidth - x) * scale).toFloat()
                        )
                    } else {
                        Offset(ox + (x * scale).toFloat(), oy + (y * scale).toFloat())
                    }
                }

                val native = drawContext.canvas.nativeCanvas
                val sheetRect = Size(sheetPixelWidth, sheetPixelHeight)
                val shadow = 2.dp.toPx()

                // White stock sheet on a neutral grey work surface.
                drawRect(Color(0xFFF0F1F2), size = size)
                drawRect(
                    Color(0x18000000),
                    Offset(ox + shadow, oy + shadow),
                    sheetRect
                )
                drawRect(Color.White, Offset(ox, oy), sheetRect)

                // Offcuts are intentionally quieter than usable panels, with warm pale fill.
                val offcutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(145, 145, 131, 103)
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                }
                val hatchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(24, 118, 132, 140)
                    strokeWidth = 0.8.dp.toPx()
                }
                sheet.offcuts.forEach { offcut ->
                    val (origin, rectSize) = mappedRect(offcut.x, offcut.y, offcut.width, offcut.height)
                    drawRect(Color.White, origin, rectSize)
                    drawRect(
                        Color(0xFFD4DADD),
                        origin,
                        rectSize,
                        style = Stroke(width = 0.75.dp.toPx())
                    )

                    if (rectSize.width > 18.dp.toPx() && rectSize.height > 18.dp.toPx()) {
                        native.save()
                        native.clipRect(
                            origin.x,
                            origin.y,
                            origin.x + rectSize.width,
                            origin.y + rectSize.height
                        )
                        var hatchX = origin.x - rectSize.height
                        while (hatchX < origin.x + rectSize.width) {
                            native.drawLine(
                                hatchX,
                                origin.y + rectSize.height,
                                hatchX + rectSize.height,
                                origin.y,
                                hatchPaint
                            )
                            hatchX += 12.dp.toPx()
                        }
                        native.restore()
                    }

                    if (dimensionsVisible &&
                        rectSize.width >= 34.dp.toPx() &&
                        rectSize.height >= 22.dp.toPx()
                    ) {
                        val offcutWidth = if (rotated90) offcut.height else offcut.width
                        val offcutHeight = if (rotated90) offcut.width else offcut.height
                        val offcutLabel = MeasurementUnits.panelDimensionsLabel(offcutWidth, offcutHeight, unitSystem, decimalPlaces, fractionDenominator)
                        offcutPaint.textSize = (min(rectSize.width, rectSize.height) * 0.13f)
                            .coerceIn(7.sp.toPx(), 9.sp.toPx())
                            .times(labelScale)
                            .coerceAtMost(22.sp.toPx())
                        if (offcutPaint.measureText(offcutLabel) <= rectSize.width - 6.dp.toPx()) {
                            native.drawText(
                                offcutLabel,
                                origin.x + rectSize.width / 2f,
                                origin.y + rectSize.height / 2f + offcutPaint.textSize * 0.35f,
                                offcutPaint
                            )
                        }
                    }
                }

                val panelDimensionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(52, 61, 67)
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
                val panelLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(62, 72, 78)
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                }

                sheet.placements.forEach { placement ->
                    val (origin, rectSize) = mappedRect(
                        placement.x,
                        placement.y,
                        placement.width,
                        placement.height
                    )
                    val partColorIndex = Math.floorMod(
                        placement.part.id,
                        palettes[paletteIndex].size.toLong()
                    ).toInt()
                    val fill = if (filledPanels) palettes[paletteIndex][partColorIndex] else Color.White
                    drawRect(fill, origin, rectSize)
                    drawRect(
                        Color(0xFF4D5960),
                        origin,
                        rectSize,
                        style = Stroke(width = 0.85.dp.toPx())
                    )

                    // Mark selected edge-banding directly on the cut plan.
                    if (showBandingMarkers) {
                        val turns = (if (placement.rotated) 1 else 0) + (if (rotated90) 1 else 0)
                        val bands = rotateEdgeBandingForSheetDisplay(placement.part, turns)
                        val bandStroke = (min(rectSize.width, rectSize.height) * 0.012f)
                            .coerceIn(0.8.dp.toPx(), 1.2.dp.toPx())
                        val inset = bandStroke * 1.2f
                        val bandColor = Color(0xFFE08A36)
                        val bandPathEffect = PathEffect.dashPathEffect(floatArrayOf(1.2.dp.toPx(), 1.8.dp.toPx()))
                        if (bands.top.isNotBlank()) {
                            drawLine(
                                bandColor,
                                Offset(origin.x + inset, origin.y + inset),
                                Offset(origin.x + rectSize.width - inset, origin.y + inset),
                                strokeWidth = bandStroke,
                                pathEffect = bandPathEffect
                            )
                        }
                        if (bands.bottom.isNotBlank()) {
                            drawLine(
                                bandColor,
                                Offset(origin.x + inset, origin.y + rectSize.height - inset),
                                Offset(origin.x + rectSize.width - inset, origin.y + rectSize.height - inset),
                                strokeWidth = bandStroke,
                                pathEffect = bandPathEffect
                            )
                        }
                        if (bands.left.isNotBlank()) {
                            drawLine(
                                bandColor,
                                Offset(origin.x + inset, origin.y + inset),
                                Offset(origin.x + inset, origin.y + rectSize.height - inset),
                                strokeWidth = bandStroke,
                                pathEffect = bandPathEffect
                            )
                        }
                        if (bands.right.isNotBlank()) {
                            drawLine(
                                bandColor,
                                Offset(origin.x + rectSize.width - inset, origin.y + inset),
                                Offset(origin.x + rectSize.width - inset, origin.y + rectSize.height - inset),
                                strokeWidth = bandStroke,
                                pathEffect = bandPathEffect
                            )
                        }
                    }

                    val panelWidthMm = if (rotated90) placement.height else placement.width
                    val panelHeightMm = if (rotated90) placement.width else placement.height
                    val widthLabel = MeasurementUnits.fromMillimetresForSheetLabel(
                        panelWidthMm,
                        unitSystem,
                        decimalPlaces,
                        fractionDenominator
                    )
                    val heightLabel = MeasurementUnits.fromMillimetresForSheetLabel(
                        panelHeightMm,
                        unitSystem,
                        decimalPlaces,
                        fractionDenominator
                    )
                    val centerX = origin.x + rectSize.width / 2f
                    val centerY = origin.y + rectSize.height / 2f
                    val preferredTextSize = (min(rectSize.width, rectSize.height) * 0.13f)
                        .coerceIn(7.sp.toPx(), 10.sp.toPx())
                        .times(labelScale)
                        .coerceAtMost(24.sp.toPx())
                    var widthTextDrawn = false
                    var heightTextDrawn = false

                    if (dimensionsVisible) {
                        // Width is printed horizontally just inside the top edge.
                        panelDimensionPaint.textSize = preferredTextSize
                        while (
                            panelDimensionPaint.measureText(widthLabel) > rectSize.width - 8.dp.toPx() &&
                            panelDimensionPaint.textSize > 6.sp.toPx()
                        ) {
                            panelDimensionPaint.textSize -= 0.5f.sp.toPx()
                        }
                        if (
                            rectSize.width >= 20.dp.toPx() &&
                            rectSize.height >= 14.dp.toPx() &&
                            panelDimensionPaint.measureText(widthLabel) <= rectSize.width - 6.dp.toPx()
                        ) {
                            native.drawText(
                                widthLabel,
                                centerX,
                                origin.y + panelDimensionPaint.textSize + 2.dp.toPx(),
                                panelDimensionPaint
                            )
                            widthTextDrawn = true
                        }

                        // Height is printed vertically just inside the left edge.
                        panelDimensionPaint.textSize = preferredTextSize
                        while (
                            panelDimensionPaint.measureText(heightLabel) > rectSize.height - 8.dp.toPx() &&
                            panelDimensionPaint.textSize > 6.sp.toPx()
                        ) {
                            panelDimensionPaint.textSize -= 0.5f.sp.toPx()
                        }
                        if (
                            rectSize.height >= 20.dp.toPx() &&
                            rectSize.width >= 14.dp.toPx() &&
                            panelDimensionPaint.measureText(heightLabel) <= rectSize.height - 6.dp.toPx()
                        ) {
                            val verticalTextX = origin.x + panelDimensionPaint.textSize + 2.dp.toPx()
                            native.save()
                            native.rotate(-90f, verticalTextX, centerY)
                            native.drawText(heightLabel, verticalTextX, centerY, panelDimensionPaint)
                            native.restore()
                            heightTextDrawn = true
                        }

                        // Very small panels fall back to a compact combined size rather than
                        // silently losing their measurements.
                        if (!widthTextDrawn || !heightTextDrawn) {
                            val compactLabel = MeasurementUnits.panelDimensionsLabel(
                                panelWidthMm,
                                panelHeightMm,
                                unitSystem,
                                decimalPlaces,
                                fractionDenominator
                            )
                            val shortSide = min(rectSize.width, rectSize.height)
                            val longSide = maxOf(rectSize.width, rectSize.height)
                            panelDimensionPaint.textSize = (shortSide * 0.72f).coerceAtMost(5.sp.toPx() * labelScale)
                            while (
                                panelDimensionPaint.measureText(compactLabel) > longSide - 2.dp.toPx() &&
                                panelDimensionPaint.textSize > 1.2.sp.toPx()
                            ) {
                                panelDimensionPaint.textSize -= 0.25f.sp.toPx()
                            }
                            if (longSide >= 8.dp.toPx() && shortSide >= 1.2.dp.toPx() &&
                                panelDimensionPaint.measureText(compactLabel) <= longSide - 1.dp.toPx()) {
                                if (rectSize.width >= rectSize.height) {
                                    native.drawText(compactLabel, centerX, centerY + panelDimensionPaint.textSize * 0.35f, panelDimensionPaint)
                                } else {
                                    native.save()
                                    native.rotate(-90f, centerX, centerY)
                                    native.drawText(compactLabel, centerX, centerY + panelDimensionPaint.textSize * 0.35f, panelDimensionPaint)
                                    native.restore()
                                }
                            }
                        }
                    }

                    val labelText = if (showLabels) panelLabelForOutput(placement.part.label) else ""
                    if (
                        labelText.isNotBlank() &&
                        rectSize.width >= 12.dp.toPx() &&
                        rectSize.height >= 4.dp.toPx()
                    ) {
                        panelLabelPaint.textSize = (preferredTextSize * 0.75f).coerceAtMost(18.sp.toPx())
                        while (
                            panelLabelPaint.measureText(labelText) > rectSize.width - 2.dp.toPx() &&
                            panelLabelPaint.textSize > 2.5.sp.toPx()
                        ) {
                            panelLabelPaint.textSize -= 0.5f.sp.toPx()
                        }
                        if (panelLabelPaint.measureText(labelText) <= rectSize.width - 1.dp.toPx()) {
                            native.drawText(
                                labelText,
                                centerX,
                                centerY + panelLabelPaint.textSize * 0.35f,
                                panelLabelPaint
                            )
                        }
                    }
                }

                val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create("sans-serif-bold", Typeface.NORMAL)
                }
                if (cutOrderVisible || highlightedCutNumber != null) {
                    sheet.cutSteps.forEachIndexed { index, cut ->
                        val start = mappedPoint(cut.x1Mm, cut.y1Mm)
                        val end = mappedPoint(cut.x2Mm, cut.y2Mm)
                        val isHighlighted = highlightedCutNumber == index + 1
                        val cutColor = if (isHighlighted) Color(0xFFFF8F00)
                        else if (cut.axis == CutAxis.VERTICAL) Color(0xFFD45151)
                        else Color(0xFF426C9A)
                        drawLine(
                            cutColor,
                            start,
                            end,
                            strokeWidth = if (isHighlighted) 3.dp.toPx() else 1.4.dp.toPx()
                        )
                        cutPaint.color = if (isHighlighted) android.graphics.Color.rgb(230, 126, 0)
                        else if (cut.axis == CutAxis.VERTICAL) android.graphics.Color.rgb(190, 65, 65)
                        else android.graphics.Color.rgb(55, 96, 145)
                        cutPaint.textSize = ((if (isHighlighted) 11.sp.toPx() else 9.sp.toPx()) * labelScale)
                            .coerceAtMost(22.sp.toPx())
                        native.drawText(
                            (index + 1).toString(),
                            (start.x + end.x) / 2f,
                            (start.y + end.y) / 2f - 4.dp.toPx(),
                            cutPaint
                        )
                    }
                }

                // Crisp outline around the full stock sheet.
                drawRect(
                    Color(0xFF37474F),
                    Offset(ox, oy),
                    sheetRect,
                    style = Stroke(width = 1.25.dp.toPx())
                )

                if (dimensionsVisible) {
                    val dimensionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.rgb(192, 91, 91)
                        strokeWidth = 1.dp.toPx()
                        textSize = (9.sp.toPx() * labelScale).coerceAtMost(22.sp.toPx())
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    }
                    val horizontalDimensionName = if (displayWidth >= displayHeight) "طول" else "عرض"
                    val verticalDimensionName = if (displayHeight >= displayWidth) "طول" else "عرض"
                    val horizontalValue = MeasurementUnits.fromMillimetres(
                        displayWidth,
                        unitSystem,
                        decimalPlaces,
                        fractionDenominator
                    )
                    val verticalValue = MeasurementUnits.fromMillimetres(
                        displayHeight,
                        unitSystem,
                        decimalPlaces,
                        fractionDenominator
                    )
                    val rightEdge = ox + sheetPixelWidth
                    val bottomEdge = oy + sheetPixelHeight
                    val bottomDimensionY = bottomEdge + 17.dp.toPx()
                    val rightDimensionX = rightEdge + 19.dp.toPx()

                    // Total sheet length along the bottom edge.
                    native.drawLine(ox, bottomDimensionY, rightEdge, bottomDimensionY, dimensionPaint)
                    native.drawLine(ox, bottomDimensionY - 3.dp.toPx(), ox, bottomDimensionY + 3.dp.toPx(), dimensionPaint)
                    native.drawLine(rightEdge, bottomDimensionY - 3.dp.toPx(), rightEdge, bottomDimensionY + 3.dp.toPx(), dimensionPaint)
                    native.drawLine(ox, bottomEdge + 2.dp.toPx(), ox, bottomDimensionY, dimensionPaint)
                    native.drawLine(rightEdge, bottomEdge + 2.dp.toPx(), rightEdge, bottomDimensionY, dimensionPaint)
                    native.drawText(
                        horizontalDimensionName + ": " + horizontalValue,
                        (ox + rightEdge) / 2f,
                        bottomDimensionY + dimensionPaint.textSize + 4.dp.toPx(),
                        dimensionPaint
                    )

                    // Total sheet width/height along the right edge.
                    native.drawLine(rightDimensionX, oy, rightDimensionX, bottomEdge, dimensionPaint)
                    native.drawLine(rightDimensionX - 3.dp.toPx(), oy, rightDimensionX + 3.dp.toPx(), oy, dimensionPaint)
                    native.drawLine(rightDimensionX - 3.dp.toPx(), bottomEdge, rightDimensionX + 3.dp.toPx(), bottomEdge, dimensionPaint)
                    native.drawLine(rightEdge + 2.dp.toPx(), oy, rightDimensionX, oy, dimensionPaint)
                    native.drawLine(rightEdge + 2.dp.toPx(), bottomEdge, rightDimensionX, bottomEdge, dimensionPaint)
                    val verticalTextX = rightDimensionX + 9.dp.toPx()
                    native.save()
                    native.rotate(-90f, verticalTextX, (oy + bottomEdge) / 2f)
                    native.drawText(
                        verticalDimensionName + ": " + verticalValue,
                        verticalTextX,
                        (oy + bottomEdge) / 2f,
                        dimensionPaint
                    )
                    native.restore()
                }
            }
        }


    }
}

