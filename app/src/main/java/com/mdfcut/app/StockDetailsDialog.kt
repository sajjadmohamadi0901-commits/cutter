package com.mdfcut.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun StockDetailsDialog(
    row: TableRowDraft,
    languageCode: String,
    onDismiss: () -> Unit,
    onSave: (TableRowDraft) -> Unit,
    showDimensions: Boolean = false
) {
    val en = languageCode == "en"
    var material by remember(row.id) { mutableStateOf(row.material) }
    var width by remember(row.id) { mutableStateOf(row.width) }
    var length by remember(row.id) { mutableStateOf(row.length) }
    var label by remember(row.id) { mutableStateOf(row.label) }
    var thickness by remember(row.id) { mutableStateOf(row.thickness) }
    var grain by remember(row.id) { mutableStateOf(row.grainDirection) }
    var validationError by remember(row.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appText(languageCode, "مشخصات ورق موجودی", "Stock sheet details")) },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showDimensions) {
                    OutlinedTextField(
                        value = width,
                        onValueChange = { next -> if (next.all { it.isDigit() }) { width = next; validationError = "" } },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(appText(languageCode, "عرض (میلی‌متر)", "Width (mm)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = length,
                        onValueChange = { next -> if (next.all { it.isDigit() }) { length = next; validationError = "" } },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(appText(languageCode, "طول (میلی‌متر)", "Length (mm)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(appText(languageCode, "برچسب", "Label")) },
                    singleLine = true
                )
                StockChoiceRow(
                    label = appText(languageCode, "جنس ورق", "Material"),
                    value = material,
                    options = listOf("MDF", "HDF", "نئوپان", "پلای‌وود", "PVC", "Other"),
                    onSelect = { material = it }
                )
                OutlinedTextField(
                    value = thickness,
                    onValueChange = { next ->
                        if (next.all { it.isDigit() }) {
                            thickness = next
                            validationError = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(appText(languageCode, "ضخامت (میلی‌متر)", "Thickness (mm)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                StockChoiceRow(
                    label = appText(languageCode, "جهت رگه", "Grain direction"),
                    value = grain,
                    options = listOf("UNKNOWN", "HORIZONTAL", "VERTICAL"),
                    labels = listOf(
                        appText(languageCode, "نامشخص", "Unknown / no record"),
                        appText(languageCode, "افقی", "Horizontal"),
                        appText(languageCode, "عمودی", "Vertical")
                    ),
                    onSelect = { grain = it }
                )
                if (validationError.isNotBlank()) {
                    Text(validationError, color = androidx.compose.material3.MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }
                Text(
                    appText(languageCode, "این مشخصات همراه همین ردیف موجودی ذخیره می‌شوند و در فیلتر جنس، ضخامت و جهت رگه استفاده خواهند شد.", "These details are saved with this stock row and are used by material, thickness and grain filters."),
                    fontSize = 11.sp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = thickness.toIntOrNull()
                val parsedWidth = width.toIntOrNull()
                val parsedLength = length.toIntOrNull()
                when {
                    parsed == null || parsed !in 1..100 -> validationError = appText(languageCode, "ضخامت باید بین ۱ تا ۱۰۰ میلی‌متر باشد.", "Enter a thickness from 1 to 100 mm.")
                    showDimensions && (parsedWidth == null || parsedLength == null || parsedWidth !in 1..100000 || parsedLength !in 1..100000) -> validationError = appText(languageCode, "عرض و طول باید بین ۱ تا ۱۰۰٬۰۰۰ میلی‌متر باشند.", "Width and length must be from 1 to 100,000 mm.")
                    else -> onSave(row.copy(width = if (showDimensions) parsedWidth.toString() else row.width, length = if (showDimensions) parsedLength.toString() else row.length, label = label, material = material, thickness = parsed.toString(), grainDirection = grain))
                }
            }) { Text(appText(languageCode, "ذخیره", "Save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(appText(languageCode, "انصراف", "Cancel")) }
        }
    )
}

@Composable
private fun StockChoiceRow(
    label: String,
    value: String,
    options: List<String>,
    labels: List<String> = options,
    onSelect: (String) -> Unit
) {
    var expanded by remember(label) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        androidx.compose.foundation.layout.Box {
            TextButton(onClick = { expanded = true }) {
                val index = options.indexOf(value)
                Text(labels.getOrNull(index) ?: value, fontSize = 12.sp)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        text = { Text(labels.getOrNull(index) ?: option) },
                        onClick = { onSelect(option); expanded = false }
                    )
                }
            }
        }
    }
}
