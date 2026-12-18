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

    val en = languageCode == "en"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (en) "Part details" else "مشخصات قطعه") },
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
                    label = { Text(if (en) "Panel label / code" else "برچسب یا کد قطعه") },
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
                        label = { Text(if (en) "Panel thickness (mm)" else "ضخامت ورق قطعه (میلی‌متر)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    if (thicknessError.isNotBlank()) {
                        Text(thicknessError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                    }
                }

                if (considerMaterials) {
                    Text(if (en) "Material" else "جنس قطعه", style = MaterialTheme.typography.titleSmall)
                    ChoiceRow(
                        label = if (en) "Material type" else "نوع متریال",
                        value = material,
                        options = listOf("MDF", "HDF", "نئوپان", "پلای‌وود", "PVC", "Other")
                    ) { material = it }
                }

                if (considerGrainDirection) {
                    Text(if (en) "Grain direction" else "جهت رگه قطعه", style = MaterialTheme.typography.titleSmall)
                    ChoiceRow(
                        label = if (en) "Direction" else "جهت",
                        value = grain,
                        options = listOf("NONE", "HORIZONTAL", "VERTICAL"),
                        labels = listOf(
                            if (en) "No grain" else "بدون رگه",
                            if (en) "Horizontal" else "افقی",
                            if (en) "Vertical" else "عمودی"
                        )
                    ) { grain = it }
                }

                HorizontalDivider()
                val rotationLockedByGrain = considerGrainDirection && grain != "NONE"
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(if (en) "Allow 90° rotation" else "اجازه چرخش ۹۰ درجه", fontSize = 13.sp)
                        Text(
                            if (rotationLockedByGrain)
                                if (en) "Locked while grain direction is active." else "به‌دلیل فعال بودن جهت رگه، چرخش قفل است."
                            else if (en) "Allow this part to rotate during layout." else "اجازه بده قطعه هنگام چیدمان ۹۰ درجه بچرخد.",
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
                    Text(if (en) "Edge banding by side" else "نوار لبه به تفکیک ضلع", style = MaterialTheme.typography.titleSmall)
                    BandingEdgeChoice(if (en) "Top edge" else "لبه بالا", top, en) { top = it }
                    BandingEdgeChoice(if (en) "Left edge" else "لبه چپ", left, en) { left = it }
                    BandingEdgeChoice(if (en) "Bottom edge" else "لبه پایین", bottom, en) { bottom = it }
                    BandingEdgeChoice(if (en) "Right edge" else "لبه راست", right, en) { right = it }
                    Text(
                        if (en) "Choose a banding type for each edge. Choose No band for edges that remain unbanded."
                        else "برای هر ضلع نوع نوار را انتخاب کن؛ برای ضلع بدون نوار، گزینه «بدون نوار» را بزن.",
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
                    thicknessError = if (en) "Enter a thickness from 1 to 100 mm." else "ضخامت باید بین ۱ تا ۱۰۰ میلی‌متر باشد."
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
            }) { Text(if (en) "Save" else "ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (en) "Cancel" else "انصراف") }
        }
    )
}

@Composable
private fun BandingEdgeChoice(label: String, value: String, english: Boolean, onChange: (String) -> Unit) {
    ChoiceRow(
        label = label,
        value = value,
        options = edgeBandTypes.map { it.first },
        labels = edgeBandTypes.map { if (english) it.first.ifBlank { "No band" } else it.second },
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
