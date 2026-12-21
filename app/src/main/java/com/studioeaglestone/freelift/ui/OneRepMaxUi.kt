package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.OneRepMaxCalculator
import com.studioeaglestone.freelift.core.OneRepMaxSource
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.i18n.AppStrings

/** Stored one-rep max records, automatic estimate toggle, and manual entry dialog. */
@Composable
fun OneRepMaxSection(
    data: AppData,
    settings: UserSettings,
    strings: AppStrings,
    onAutoEstimate: (Boolean) -> Unit,
    onSaveManual: (Map<String, Double>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = settings.unit
    var showManualDialog by rememberSaveable { mutableStateOf(false) }
    val lifts = remember {
        listOf(Exercises.Squat, Exercises.BenchPress, Exercises.Deadlift, Exercises.OverheadPress)
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = strings["one_rep_max.title"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = strings["one_rep_max.description"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings["one_rep_max.auto_label"],
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = strings[if (settings.oneRepMaxAutoEstimate) {
                            "one_rep_max.auto_on_hint"
                        } else {
                            "one_rep_max.auto_off_hint"
                        }],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.oneRepMaxAutoEstimate,
                    onCheckedChange = onAutoEstimate,
                )
            }
            Text(
                text = strings["one_rep_max.method"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            lifts.forEach { exercise ->
                val record = data.oneRepMaxes[exercise.id]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = exercise.displayName(strings),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (record != null) {
                                WeightMath.format(record.weightKg, unit)
                            } else {
                                strings["one_rep_max.none"]
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (record != null) {
                            Text(
                                text = strings[
                                    if (record.source == OneRepMaxSource.USER_INPUT) {
                                        "one_rep_max.source_user_input"
                                    } else {
                                        "one_rep_max.source_estimate"
                                    }
                                ],
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            if (!settings.oneRepMaxAutoEstimate) {
                Button(
                    onClick = { showManualDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings["one_rep_max.manual_button"])
                }
            }
        }
    }
    if (showManualDialog) {
        OneRepMaxInputDialog(
            data = data,
            settings = settings,
            strings = strings,
            onDismiss = { showManualDialog = false },
            onSave = { values ->
                onSaveManual(values)
                showManualDialog = false
            },
        )
    }
}

@Composable
private fun OneRepMaxInputDialog(
    data: AppData,
    settings: UserSettings,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (Map<String, Double>) -> Unit,
) {
    val unit = settings.unit
    val lifts = OneRepMaxCalculator.LIFTS.mapNotNull { id ->
        when (id) {
            "squat" -> Exercises.Squat
            "bench" -> Exercises.BenchPress
            "deadlift" -> Exercises.Deadlift
            "ohp" -> Exercises.OverheadPress
            else -> null
        }
    }
    var values by remember {
        mutableStateOf(
            lifts.associate { exercise ->
                val existing = data.oneRepMaxes[exercise.id]?.weightKg
                exercise.id to if (existing != null) WeightMath.formatValue(existing, unit) else ""
            },
        )
    }
    val parsed = lifts.associate { exercise ->
        val raw = values[exercise.id].orEmpty().trim().replace(',', '.')
        exercise.id to if (raw.isEmpty()) null else raw.toDoubleOrNull()
    }
    val hasInvalid = parsed.values.any { value -> value != null && (!value.isFinite() || value <= 0.0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings["one_rep_max.manual_title"]) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = strings["one_rep_max.manual_hint"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                lifts.forEach { exercise ->
                    OutlinedTextField(
                        value = values[exercise.id].orEmpty(),
                        onValueChange = { input ->
                            if (input.length <= 6 && input.all { it.isDigit() || it == '.' || it == ',' }) {
                                values = values + (exercise.id to input)
                            }
                        },
                        label = { Text(exercise.displayName(strings)) },
                        suffix = { Text(unit.code) },
                        singleLine = true,
                        isError = parsed[exercise.id]?.let { it <= 0.0 } == true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = mutableMapOf<String, Double>()
                    for ((id, value) in parsed) {
                        if (value == null || !value.isFinite() || value <= 0.0) continue
                        result[id] = WeightMath.roundToIncrement(WeightMath.toKg(value, unit), unit)
                    }
                    onSave(result)
                },
                enabled = !hasInvalid && parsed.values.any { it != null },
            ) {
                Text(strings["one_rep_max.manual_save"])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.cancel"])
            }
        },
    )
}
