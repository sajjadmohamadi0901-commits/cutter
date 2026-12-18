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
    onSave: (TableRowDraft) -> Unit
) {
    val en = languageCode == "en"
    var material by remember(row.id) { mutableStateOf(row.material) }
    var thickness by remember(row.id) { mutableStateOf(row.thickness) }
    var grain by remember(row.id) { mutableStateOf(row.grainDirection) }
    var validationError by remember(row.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (en) "Stock sheet details" else "مشخصات ورق موجودی") },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StockChoiceRow(
                    label = if (en) "Material" else "جنس ورق",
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
                    label = { Text(if (en) "Thickness (mm)" else "ضخامت (میلی‌متر)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                StockChoiceRow(
                    label = if (en) "Grain direction" else "جهت رگه",
                    value = grain,
                    options = listOf("UNKNOWN", "HORIZONTAL", "VERTICAL"),
                    labels = listOf(
                        if (en) "Unknown / no record" else "نامشخص",
                        if (en) "Horizontal" else "افقی",
                        if (en) "Vertical" else "عمودی"
                    ),
                    onSelect = { grain = it }
                )
                if (validationError.isNotBlank()) {
                    Text(validationError, color = androidx.compose.material3.MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }
                Text(
                    if (en) "These details are saved with this stock row and are used by material, thickness and grain filters."
                    else "این مشخصات همراه همین ردیف موجودی ذخیره می‌شوند و در فیلتر جنس، ضخامت و جهت رگه استفاده خواهند شد.",
                    fontSize = 11.sp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = thickness.toIntOrNull()
                if (parsed == null || parsed !in 1..100) {
                    validationError = if (en) "Enter a thickness from 1 to 100 mm." else "ضخامت باید بین ۱ تا ۱۰۰ میلی‌متر باشد."
                } else {
                    onSave(row.copy(material = material, thickness = parsed.toString(), grainDirection = grain))
                }
            }) { Text(if (en) "Save" else "ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (en) "Cancel" else "انصراف") }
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
