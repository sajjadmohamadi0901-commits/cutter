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
    var units by remember(project.id) { mutableStateOf(MeasurementUnits.supportedUnit(project.unitSystem)) }
    var widthFirst by remember(project.id) { mutableStateOf(project.widthFirst) }
    var decimals by remember(project.id) { mutableIntStateOf(project.decimalPlaces) }
    var fractionDenominator by remember(project.id) { mutableIntStateOf(project.fractionDenominator) }
    var minimizeRotations by remember(project.id) { mutableStateOf(project.minimizeRotations) }
    var optimizationPriority by remember(project.id) { mutableIntStateOf(project.optimizationPriority.coerceIn(0, 3)) }
    var cutOrientation by remember(project.id) { mutableIntStateOf(project.cutOrientationPreference) }
    var minTrim by remember(project.id) {
        mutableStateOf(MeasurementUnits.fromMillimetres(project.minimumTrimDimensionMm, MeasurementUnits.supportedUnit(project.unitSystem), project.decimalPlaces, project.fractionDenominator))
    }
    var stackMode by remember(project.id) { mutableIntStateOf(project.stackEqualLayouts) }
    var edgeTrim by remember(project.id) {
        mutableStateOf(edgeTrimDraftFromProject(project, units, decimals, fractionDenominator))
    }
    var validationError by remember(project.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appText(language, "تنظیمات", "Settings")) },
        text = {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp).heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SettingDropdownRow(
                    label = appText(language, "زبان", "Language"),
                    value = language,
                    options = listOf("fa" to "فارسی", "en" to "English", "ar" to "العربية", "tr" to "Türkçe")
                ) { language = it }

                HorizontalDivider()
                Text(appText(language, "بهینه‌سازی", "Optimization"), style = MaterialTheme.typography.titleSmall)
                Text(
                    appText(language, "موتور چندین ترتیب قطعه، جهت برش و روش چیدمان را مقایسه می‌کند؛ کمترین پرت، کمترین برش، ورق کوچک‌تر یا جا دادن همه قطعات را انتخاب کنید.", "The engine compares multiple part orders, cut directions and placement heuristics. Choose least waste, fewer cuts, smaller stock first, or fit all parts."),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                SettingDropdownRow(
                    appText(language, "اولویت بهینه‌سازی", "Optimization priority"),
                    optimizationPriority.toString(),
                    listOf(
                        "0" to appText(language, "کمترین پرت ورق (مانند CutList)", "Least wasted area (CutList)"),
                        "1" to appText(language, "کاهش تعداد برش‌ها", "Fewer cuts"),
                        "2" to appText(language, "استفاده از ورق کوچک‌تر اول", "Smaller stock sheets first"),
                        "3" to appText(language, "جا دادن همه قطعات", "Fit all parts")
                    )
                ) { optimizationPriority = it.toIntOrNull()?.coerceIn(0, 3) ?: 0 }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        appText(language, "کاهش چرخش قطعات", "Reduce panel rotations"),
                        Modifier.weight(1f),
                        fontSize = 11.sp
                    )
                    Switch(checked = minimizeRotations, onCheckedChange = { minimizeRotations = it })
                }
                SettingDropdownRow(
                    appText(language, "ترجیح جهت برش", "Cut orientation preference"),
                    cutOrientation.toString(),
                    listOf(
                        "0" to appText(language, "بهینه / بدون ترجیح", "Optimal / no preference"),
                        "1" to appText(language, "در امتداد عرض ورق (افقی)", "Along sheet width (horizontal)"),
                        "2" to appText(language, "در امتداد طول ورق (عمودی)", "Along sheet length (vertical)")
                    )
                ) { cutOrientation = it.toIntOrNull() ?: 0 }

                HorizontalDivider()
                Text(appText(language, "اندازه‌ها و واحدها", "Dimensions and units"), style = MaterialTheme.typography.titleSmall)
                SettingDropdownRow(
                    appText(language, "واحدها", "Units"),
                    units,
                    MeasurementUnits.options.map { it.id to if (language == "en") it.titleEn else it.titleFa }
                ) { newUnit ->
                    val oldMinTrimMm = MeasurementUnits.toMillimetres(minTrim, units, fractionDenominator, allowZero = true)
                    edgeTrim = edgeTrim.converted(
                        fromUnit = units,
                        toUnit = newUnit,
                        fromFractionDenominator = fractionDenominator,
                        toFractionDenominator = fractionDenominator,
                        decimalPlaces = decimals
                    )
                    units = newUnit
                    if (oldMinTrimMm != null) {
                        minTrim = MeasurementUnits.fromMillimetres(oldMinTrimMm, newUnit, decimals, fractionDenominator)
                    }
                    validationError = ""
                }
                SettingDropdownRow(
                    appText(language, "ابتدا عرض", "Width first"),
                    if (widthFirst) "width" else "length",
                    listOf(
                        "width" to appText(language, "عرض × طول", "Width × Length"),
                        "length" to appText(language, "طول × عرض", "Length × Width")
                    )
                ) { widthFirst = it == "width" }
                SettingDropdownRow(
                    appText(language, "تعداد رقم اعشار", "Decimal places"),
                    decimals.toString(),
                    (0..10).map { places ->
                        places.toString() to places.toString()
                    }
                ) { selected ->
                    decimals = selected.toIntOrNull()?.coerceIn(0, 10) ?: decimals
                }
                SettingDropdownRow(
                    appText(language, "دقت کسرها", "Fraction precision"),
                    fractionDenominator.toString(),
                    listOf(2, 4, 8, 16, 32, 64).map { denominator ->
                        denominator.toString() to "1/$denominator"
                    }
                ) { nextValue ->
                    val nextDenominator = nextValue.toIntOrNull()?.takeIf { it in listOf(2, 4, 8, 16, 32, 64) } ?: fractionDenominator
                    val oldMinTrimMm = MeasurementUnits.toMillimetres(minTrim, units, fractionDenominator, allowZero = true)
                    edgeTrim = edgeTrim.converted(
                        fromUnit = units,
                        toUnit = units,
                        fromFractionDenominator = fractionDenominator,
                        toFractionDenominator = nextDenominator,
                        decimalPlaces = decimals
                    )
                    fractionDenominator = nextDenominator
                    if (oldMinTrimMm != null) {
                        minTrim = MeasurementUnits.fromMillimetres(oldMinTrimMm, units, decimals, nextDenominator)
                    }
                    validationError = ""
                }

                HorizontalDivider()
                Text(appText(language, "برش و دورریز", "Cutting and offcuts"), style = MaterialTheme.typography.titleSmall)
                SettingNumberRow(
                    appText(language, "حداقل اندازه دورریز", "Minimum trim dimension"),
                    minTrim,
                    onChange = { minTrim = it }
                )
                Text(
                    appText(language, "لبه‌بری ورق", "Sheet edge trim"),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    appText(language, "مقدار حاشیه‌ای که از هر ضلع ورق خام جدا می‌شود؛ برای ضلع سالم مقدار صفر بگذارید.", "Margin removed from each edge of every stock sheet. Set a sound edge to zero."),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingNumberRow(appText(language, "لبه بالا", "Top edge"), edgeTrim.top, onChange = { edgeTrim = edgeTrim.copy(top = it) }, modifier = Modifier.weight(1f))
                    SettingNumberRow(appText(language, "لبه راست", "Right edge"), edgeTrim.right, onChange = { edgeTrim = edgeTrim.copy(right = it) }, modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingNumberRow(appText(language, "لبه پایین", "Bottom edge"), edgeTrim.bottom, onChange = { edgeTrim = edgeTrim.copy(bottom = it) }, modifier = Modifier.weight(1f))
                    SettingNumberRow(appText(language, "لبه چپ", "Left edge"), edgeTrim.left, onChange = { edgeTrim = edgeTrim.copy(left = it) }, modifier = Modifier.weight(1f))
                }
                if (validationError.isNotBlank()) {
                    Text(validationError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }
                SettingDropdownRow(
                    appText(language, "گروه‌بندی چیدمان‌های یکسان", "Group identical sheet layouts"),
                    stackMode.toString(),
                    listOf(
                        "0" to appText(language, "خودکار", "Auto"),
                        "1" to appText(language, "همیشه", "Always"),
                        "2" to appText(language, "هرگز", "Never")
                    )
                ) { stackMode = it.toIntOrNull() ?: 0 }

            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minTrimMm = MeasurementUnits.toMillimetres(minTrim, units, fractionDenominator, allowZero = true) ?: 0
                val edgeTrimMm = edgeTrim.toMillimetres(units, fractionDenominator)
                if (edgeTrimMm == null) {
                    validationError = appText(
                        language,
                        "مقدار هر چهار لبه باید عدد صفر یا بزرگ‌تر باشد.",
                        "Enter a valid zero-or-greater value for all four edges."
                    )
                } else {
                    onSave(
                        project.copy(
                            languageCode = language,
                            unitSystem = units,
                            widthFirst = widthFirst,
                            decimalPlaces = decimals.coerceIn(0, 10),
                            fractionDenominator = fractionDenominator,
                            optimizationPriority = optimizationPriority,
                            minimizeRotations = minimizeRotations,
                            cutOrientationPreference = cutOrientation,
                            minimumTrimDimensionMm = minTrimMm,
                            stackEqualLayouts = stackMode,
                            edgeTrimTopMm = edgeTrimMm.top,
                            edgeTrimRightMm = edgeTrimMm.right,
                            edgeTrimBottomMm = edgeTrimMm.bottom,
                            edgeTrimLeftMm = edgeTrimMm.left
                        )
                    )
                }
            }) { Text(appText(language, "ذخیره", "Save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(appText(language, "انصراف", "Cancel")) }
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
                Text(options.firstOrNull { it.first == value }?.second ?: value, fontSize = 11.sp)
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
