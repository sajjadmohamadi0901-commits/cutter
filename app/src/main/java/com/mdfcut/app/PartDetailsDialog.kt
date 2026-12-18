package com.mdfcut.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardType

private val edgeBandTypes = listOf(
    "" to "بدون نوار",
    "PVC 0.4 mm" to "PVC ۰٫۴ میلی‌متر",
    "PVC 1 mm" to "PVC ۱ میلی‌متر",
    "PVC 2 mm" to "PVC ۲ میلی‌متر",
    "PVC 3 mm" to "PVC ۳ میلی‌متر",
    "ABS 1 mm" to "ABS ۱ میلی‌متر",
    "ABS 2 mm" to "ABS ۲ میلی‌متر"
)

@Composable
fun PartDetailsDialog(
    part: Part,
    languageCode: String,
    considerMaterials: Boolean,
    considerGrainDirection: Boolean,
    considerThickness: Boolean,
    bandingEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (Part) -> Unit
) {
    var label by remember(part.id) { mutableStateOf(part.label) }
    var thickness by remember(part.id) { mutableStateOf(part.thicknessMm.toString()) }
    var thicknessError by remember(part.id) { mutableStateOf("") }
    var material by remember(part.id) { mutableStateOf(part.material) }
    var grain by remember(part.id) { mutableStateOf(part.grainDirection) }
    var canRotate by remember(part.id) { mutableStateOf(part.canRotate) }
    var top by remember(part.id) { mutableStateOf(part.edgeTop) }
    var left by remember(part.id) { mutableStateOf(part.edgeLeft) }
    var bottom by remember(part.id) { mutableStateOf(part.edgeBottom) }
    var right by remember(part.id) { mutableStateOf(part.edgeRight) }

    val rotationLockedByGrain = considerGrainDirection && grain != "NONE"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appText(languageCode, "مشخصات قطعه", "Part details")) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${part.width} × ${part.height} mm  ·  ${part.quantity}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(appText(languageCode, "برچسب یا کد قطعه", "Panel label / code")) },
                    singleLine = true
                )

                if (considerThickness) {
                    OutlinedTextField(
                        value = thickness,
                        onValueChange = { next ->
                            if (next.all { it.isDigit() }) {
                                thickness = next
                                thicknessError = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(appText(languageCode, "ضخامت ورق قطعه (میلی‌متر)", "Panel thickness (mm)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    if (thicknessError.isNotBlank()) {
                        Text(thicknessError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                    }
                }

                if (considerMaterials) {
                    Text(appText(languageCode, "جنس قطعه", "Material"), style = MaterialTheme.typography.titleSmall)
                    ChoiceRow(
                        label = appText(languageCode, "نوع متریال", "Material type"),
                        value = material,
                        options = listOf("MDF", "HDF", "نئوپان", "پلای‌وود", "PVC", "Other")
                    ) { material = it }
                }

                if (considerGrainDirection) {
                    Text(appText(languageCode, "جهت رگه قطعه", "Grain direction"), style = MaterialTheme.typography.titleSmall)
                    ChoiceRow(
                        label = appText(languageCode, "جهت", "Direction"),
                        value = grain,
                        options = listOf("NONE", "HORIZONTAL", "VERTICAL"),
                        labels = listOf(
                            appText(languageCode, "بدون رگه", "No grain"),
                            appText(languageCode, "افقی", "Horizontal"),
                            appText(languageCode, "عمودی", "Vertical")
                        )
                    ) { grain = it }
                }

                HorizontalDivider()
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(appText(languageCode, "اجازه چرخش ۹۰ درجه", "Allow 90° rotation"), fontSize = 13.sp)
                        Text(
                            if (rotationLockedByGrain)
                                appText(languageCode, "به‌دلیل فعال بودن جهت رگه، چرخش قفل است.", "Locked while grain direction is active.")
                            else appText(languageCode, "اجازه بده قطعه هنگام چیدمان ۹۰ درجه بچرخد.", "Allow this part to rotate during layout."),
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = canRotate && !rotationLockedByGrain,
                        enabled = !rotationLockedByGrain,
                        onCheckedChange = { canRotate = it }
                    )
                }

                if (bandingEnabled) {
                    HorizontalDivider()
                    Text(appText(languageCode, "نوار لبه به تفکیک ضلع", "Edge banding by side"), style = MaterialTheme.typography.titleSmall)
                    BandingEdgeChoice(appText(languageCode, "لبه بالا", "Top edge"), top, languageCode) { top = it }
                    BandingEdgeChoice(appText(languageCode, "لبه چپ", "Left edge"), left, languageCode) { left = it }
                    BandingEdgeChoice(appText(languageCode, "لبه پایین", "Bottom edge"), bottom, languageCode) { bottom = it }
                    BandingEdgeChoice(appText(languageCode, "لبه راست", "Right edge"), right, languageCode) { right = it }
                    Text(
                        appText(languageCode, "برای هر ضلع نوع نوار را انتخاب کن؛ برای ضلع بدون نوار، گزینه «بدون نوار» را بزن.", "Choose a banding type for each edge. Choose No band for edges that remain unbanded."),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedThickness = thickness.toIntOrNull()
                if (considerThickness && (parsedThickness == null || parsedThickness !in 1..100)) {
                    thicknessError = appText(languageCode, "ضخامت باید بین ۱ تا ۱۰۰ میلی‌متر باشد.", "Enter a thickness from 1 to 100 mm.")
                } else {
                    onSave(part.copy(
                        label = label.trim(),
                        material = material,
                        grainDirection = grain,
                        edgeTop = top,
                        edgeLeft = left,
                        edgeBottom = bottom,
                        edgeRight = right,
                        edgeBandingConfigured = bandingEnabled || part.edgeBandingConfigured,
                        canRotate = if (rotationLockedByGrain) false else canRotate,
                        thicknessMm = if (considerThickness) parsedThickness!! else part.thicknessMm
                    ))
                }
            }) { Text(appText(languageCode, "ذخیره", "Save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(appText(languageCode, "انصراف", "Cancel")) }
        }
    )
}

@Composable
private fun BandingEdgeChoice(label: String, value: String, languageCode: String, onChange: (String) -> Unit) {
    ChoiceRow(
        label = label,
        value = value,
        options = edgeBandTypes.map { it.first },
        labels = edgeBandTypes.map { appText(languageCode, it.second, it.first.ifBlank { "No band" }) },
        onChange = onChange
    )
}

@Composable
private fun ChoiceRow(
    label: String,
    value: String,
    options: List<String>,
    labels: List<String> = options,
    onChange: (String) -> Unit
) {
    var expanded by remember(label) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Box {
            TextButton(onClick = { expanded = true }) {
                val index = options.indexOf(value)
                Text(labels.getOrNull(index) ?: value.ifBlank { "—" }, fontSize = 12.sp)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        text = { Text(labels.getOrNull(index) ?: option) },
                        onClick = { onChange(option); expanded = false }
                    )
                }
            }
        }
    }
}


/** Compact CutList-style editor available directly from an unsaved table row. */
@Composable
fun PartBandingDialog(
    languageCode: String,
    initialTop: String,
    initialLeft: String,
    initialBottom: String,
    initialRight: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var top by remember(initialTop, initialLeft, initialBottom, initialRight) { mutableStateOf(initialTop) }
    var left by remember(initialTop, initialLeft, initialBottom, initialRight) { mutableStateOf(initialLeft) }
    var bottom by remember(initialTop, initialLeft, initialBottom, initialRight) { mutableStateOf(initialBottom) }
    var right by remember(initialTop, initialLeft, initialBottom, initialRight) { mutableStateOf(initialRight) }
    val allValues = listOf(top, left, bottom, right)
    val common = allValues.firstOrNull()?.takeIf { value -> allValues.all { it == value } } ?: "MIXED"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appText(languageCode, "بانداژ چهار ضلع قطعه", "Panel edge banding")) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ChoiceRow(
                    label = appText(languageCode, "اعمال یکسان به چهار ضلع", "Apply to all four edges"),
                    value = common,
                    options = listOf("MIXED") + edgeBandTypes.map { it.first },
                    labels = listOf(appText(languageCode, "متفاوت", "Mixed")) +
                        edgeBandTypes.map { appText(languageCode, it.second, it.first.ifBlank { "No band" }) }
                ) { selected ->
                    if (selected != "MIXED") {
                        top = selected
                        left = selected
                        bottom = selected
                        right = selected
                    }
                }
                HorizontalDivider()
                Text(appText(languageCode, "تنظیم جداگانه هر ضلع", "Set each edge separately"), style = MaterialTheme.typography.titleSmall)
                BandingEdgeChoice(appText(languageCode, "لبه بالا", "Top edge"), top, languageCode) { top = it }
                BandingEdgeChoice(appText(languageCode, "لبه چپ", "Left edge"), left, languageCode) { left = it }
                BandingEdgeChoice(appText(languageCode, "لبه پایین", "Bottom edge"), bottom, languageCode) { bottom = it }
                BandingEdgeChoice(appText(languageCode, "لبه راست", "Right edge"), right, languageCode) { right = it }
                Text(
                    appText(languageCode, "برای هر ضلع می‌توانی نوع و ضخامت نوار را جدا انتخاب کنی یا یک نوع را به هر چهار ضلع اعمال کنی.", "Choose a band type and thickness for each edge, or apply one type to all four edges."),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(top, left, bottom, right) }) {
                Text(appText(languageCode, "ذخیره", "Save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(appText(languageCode, "انصراف", "Cancel")) }
        }
    )
}
