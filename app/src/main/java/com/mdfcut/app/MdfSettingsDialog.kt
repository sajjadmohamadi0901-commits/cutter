package com.mdfcut.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MdfSettingsDialog(
    project: MdfProject,
    onDismiss: () -> Unit,
    onSave: (MdfProject) -> Unit
) {
    var language by remember(project.id) { mutableStateOf(project.languageCode) }
    var units by remember(project.id) { mutableStateOf(project.unitSystem) }
    var widthFirst by remember(project.id) { mutableStateOf(project.widthFirst) }
    var decimals by remember(project.id) { mutableIntStateOf(project.decimalPlaces) }
    var fractionDenominator by remember(project.id) { mutableIntStateOf(project.fractionDenominator) }
    var priority by remember(project.id) { mutableIntStateOf(project.optimizationPriority) }
    var cutOrientation by remember(project.id) { mutableIntStateOf(project.cutOrientationPreference) }
    var minTrim by remember(project.id) {
        mutableStateOf(MeasurementUnits.fromMillimetres(project.minimumTrimDimensionMm, project.unitSystem, project.decimalPlaces, project.fractionDenominator))
    }
    var stackMode by remember(project.id) { mutableIntStateOf(project.stackEqualLayouts) }
    var trimTop by remember(project.id) {
        mutableStateOf(MeasurementUnits.fromMillimetres(project.edgeTrimTopMm, project.unitSystem, project.decimalPlaces, project.fractionDenominator))
    }
    var trimRight by remember(project.id) {
        mutableStateOf(MeasurementUnits.fromMillimetres(project.edgeTrimRightMm, project.unitSystem, project.decimalPlaces, project.fractionDenominator))
    }
    var trimBottom by remember(project.id) {
        mutableStateOf(MeasurementUnits.fromMillimetres(project.edgeTrimBottomMm, project.unitSystem, project.decimalPlaces, project.fractionDenominator))
    }
    var trimLeft by remember(project.id) {
        mutableStateOf(MeasurementUnits.fromMillimetres(project.edgeTrimLeftMm, project.unitSystem, project.decimalPlaces, project.fractionDenominator))
    }

    fun convertValue(value: String, oldUnit: String, newUnit: String): String {
        val mm = MeasurementUnits.toMillimetres(value, oldUnit, fractionDenominator, allowZero = true) ?: return value
        return MeasurementUnits.fromMillimetres(mm, newUnit, decimals, fractionDenominator)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (language == "en") "Settings" else "تنظیمات") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                SettingDropdownRow(
                    label = if (language == "en") "Language" else "زبان",
                    value = language,
                    options = listOf("fa" to "فارسی", "en" to "English")
                ) { language = it }

                HorizontalDivider()
                Text(if (language == "en") "Optimization" else "بهینه‌سازی", style = MaterialTheme.typography.titleSmall)
                SettingDropdownRow(
                    if (language == "en") "Optimization priority" else "اولویت بهینه‌سازی",
                    priority.toString(),
                    listOf(
                        "0" to if (language == "en") "Least wasted area" else "کمترین پرت ورق",
                        "1" to if (language == "en") "Fewest cuts" else "کمترین تعداد برش",
                        "2" to if (language == "en") "Smaller stock sheets first" else "ابتدا ورق‌های کوچک‌تر"
                    )
                ) { priority = it.toIntOrNull() ?: 0 }
                SettingDropdownRow(
                    if (language == "en") "Cut orientation preference" else "ترجیح جهت برش",
                    cutOrientation.toString(),
                    listOf(
                        "0" to if (language == "en") "Optimal / no preference" else "بهینه / بدون ترجیح",
                        "1" to if (language == "en") "Along sheet width (horizontal)" else "در امتداد عرض ورق (افقی)",
                        "2" to if (language == "en") "Along sheet length (vertical)" else "در امتداد طول ورق (عمودی)"
                    )
                ) { cutOrientation = it.toIntOrNull() ?: 0 }

                HorizontalDivider()
                Text(if (language == "en") "Dimensions and units" else "اندازه‌ها و واحدها", style = MaterialTheme.typography.titleSmall)
                SettingDropdownRow(
                    if (language == "en") "Units" else "واحدها",
                    units,
                    MeasurementUnits.options.map { it.id to if (language == "en") it.titleEn else it.titleFa }
                ) { newUnit ->
                    val oldUnit = units
                    minTrim = convertValue(minTrim, oldUnit, newUnit)
                    trimTop = convertValue(trimTop, oldUnit, newUnit)
                    trimRight = convertValue(trimRight, oldUnit, newUnit)
                    trimBottom = convertValue(trimBottom, oldUnit, newUnit)
                    trimLeft = convertValue(trimLeft, oldUnit, newUnit)
                    units = newUnit
                }
                SettingSwitchRow(
                    if (language == "en") "Show width before length" else "نمایش عرض قبل از طول",
                    widthFirst
                ) { widthFirst = it }
                SettingNumberRow(
                    if (language == "en") "Decimal places (0–10)" else "تعداد رقم اعشار (۰ تا ۱۰)",
                    decimals.toString(),
                    onChange = { decimals = (it.toIntOrNull() ?: decimals).coerceIn(0, 10) }
                )
                SettingDropdownRow(
                    if (language == "en") "Fraction precision" else "دقت کسر اینچ",
                    fractionDenominator.toString(),
                    listOf(2, 4, 8, 16, 32, 64).map { it.toString() to ("1/" + it) }
                ) {
                    fractionDenominator = it.toIntOrNull() ?: 16
                }

                HorizontalDivider()
                Text(if (language == "en") "Cutting and offcuts" else "برش و دورریز", style = MaterialTheme.typography.titleSmall)
                SettingNumberRow(
                    if (language == "en") "Minimum trim dimension" else "حداقل اندازه دورریز",
                    minTrim,
                    onChange = { minTrim = it }
                )
                SettingDropdownRow(
                    if (language == "en") "Group identical sheet layouts" else "گروه‌بندی چیدمان‌های یکسان",
                    stackMode.toString(),
                    listOf(
                        "0" to if (language == "en") "Auto" else "خودکار",
                        "1" to if (language == "en") "Always" else "همیشه",
                        "2" to if (language == "en") "Never" else "هرگز"
                    )
                ) { stackMode = it.toIntOrNull() ?: 0 }

                HorizontalDivider()
                Text(if (language == "en") "Sheet edge trim" else "لبه‌گیری ورق خام", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (language == "en") "Remove unusable or damaged margins before cutting. Values are saved in the selected unit." else "برای حذف لبه‌های آسیب‌دیده یا ناصاف ورق، مقدار هر طرف را وارد کنید. اندازه‌ها با واحد انتخاب‌شده ثبت می‌شوند.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    SettingNumberRow(if (language == "en") "Top" else "بالا", trimTop, { trimTop = it }, Modifier.weight(1f))
                    SettingNumberRow(if (language == "en") "Right" else "راست", trimRight, { trimRight = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    SettingNumberRow(if (language == "en") "Bottom" else "پایین", trimBottom, { trimBottom = it }, Modifier.weight(1f))
                    SettingNumberRow(if (language == "en") "Left" else "چپ", trimLeft, { trimLeft = it }, Modifier.weight(1f))
                }

                HorizontalDivider()
                Text(
                    if (language == "en") "MDFCut runs calculations locally on this device. Cloud/server calculation is not available in offline mode." else "محاسبات MDFCut به‌صورت آفلاین روی همین گوشی انجام می‌شود؛ محاسبه سروری در این نسخه وجود ندارد.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minTrimMm = MeasurementUnits.toMillimetres(minTrim, units, fractionDenominator, allowZero = true) ?: 0
                val topMm = MeasurementUnits.toMillimetres(trimTop, units, fractionDenominator, allowZero = true) ?: 0
                val rightMm = MeasurementUnits.toMillimetres(trimRight, units, fractionDenominator, allowZero = true) ?: 0
                val bottomMm = MeasurementUnits.toMillimetres(trimBottom, units, fractionDenominator, allowZero = true) ?: 0
                val leftMm = MeasurementUnits.toMillimetres(trimLeft, units, fractionDenominator, allowZero = true) ?: 0
                onSave(
                    project.copy(
                        languageCode = language,
                        unitSystem = units,
                        widthFirst = widthFirst,
                        decimalPlaces = decimals.coerceIn(0, 10),
                        fractionDenominator = fractionDenominator,
                        optimizationPriority = priority,
                        cutOrientationPreference = cutOrientation,
                        minimumTrimDimensionMm = minTrimMm,
                        stackEqualLayouts = stackMode,
                        edgeTrimTopMm = topMm,
                        edgeTrimRightMm = rightMm,
                        edgeTrimBottomMm = bottomMm,
                        edgeTrimLeftMm = leftMm
                    )
                )
            }) { Text(if (language == "en") "Save" else "ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (language == "en") "Cancel" else "انصراف") }
        }
    )
}

@Composable
private fun SettingDropdownRow(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var expanded by remember(label) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Box {
            TextButton(onClick = { expanded = true }) {
                Text(options.firstOrNull { it.first == value }?.second ?: value, fontSize = 12.sp)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.second) },
                        onClick = { onSelect(option.first); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingNumberRow(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next -> if (next.all { it.isDigit() || it == '.' || it == '/' || it == '-' || it == ' ' }) onChange(next) },
        modifier = modifier,
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}
