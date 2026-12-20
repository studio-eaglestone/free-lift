package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studioeaglestone.freelift.core.BarOption
import com.studioeaglestone.freelift.core.EquipmentProfile
import com.studioeaglestone.freelift.core.PlateCalculator
import com.studioeaglestone.freelift.core.PlateLoad
import com.studioeaglestone.freelift.core.PlateResult
import com.studioeaglestone.freelift.core.PlateStatus
import com.studioeaglestone.freelift.core.PlateStock
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.i18n.AppStrings
import kotlin.math.abs
import kotlin.math.roundToLong

internal fun barDisplayName(bar: BarOption, strings: AppStrings): String = when (bar.id) {
    EquipmentProfile.OLYMPIC_BAR_ID -> strings["equipment.bar_olympic"]
    EquipmentProfile.BAR_15_KG_ID -> strings["equipment.bar_15kg"]
    EquipmentProfile.BAR_35_LB_ID -> strings["equipment.bar_35lb"]
    else -> bar.name.ifBlank { strings["equipment.custom_bar"] }
}

internal fun equipmentSummaryLine(profile: EquipmentProfile, unit: WeightUnit, strings: AppStrings): String =
    strings.format(
        "settings.plate_calculator_summary",
        "bar" to "${barDisplayName(profile.defaultBar, strings)} ${WeightMath.formatDisplay(profile.defaultBar.weight, unit)}",
        "sizes" to profile.availableSizeCount.toString(),
    )

private fun parseDisplayWeight(text: String): Double? {
    val normalized = text.trim().replace(',', '.')
    if (!Regex("^\\d{1,5}(\\.\\d{1,2})?$").matches(normalized)) return null
    val value = normalized.toDoubleOrNull() ?: return null
    return value.takeIf { it.isFinite() && it > 0.0 }
}

private fun normalizeWeightInput(raw: String): String? {
    val replaced = raw.replace(',', '.')
    if (!Regex("^\\d{0,5}(\\.\\d{0,2})?$").matches(replaced)) return null
    return replaced
}

private fun roundToHundredths(value: Double): Double = (value * 100.0).roundToLong() / 100.0

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PlateCalculatorSheet(
    exerciseName: String,
    workingWeightKg: Double,
    unit: WeightUnit,
    profile: EquipmentProfile,
    strings: AppStrings,
    onSelectBar: (String) -> Unit,
    onEditEquipment: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val workingDisplay = remember(workingWeightKg, unit) {
        roundToHundredths(WeightMath.toDisplay(workingWeightKg, unit))
    }
    var targetText by remember(workingWeightKg, unit) {
        mutableStateOf(WeightMath.formatDisplayValue(workingDisplay, unit))
    }
    var target by remember(workingWeightKg, unit) { mutableStateOf(workingDisplay) }
    var selectedChoice by remember { mutableStateOf<CandidateChoice?>(null) }
    var barPickerOpen by rememberSaveable { mutableStateOf(false) }

    val result = remember(target, unit, profile) {
        PlateCalculator.calculate(target, unit, profile)
    }
    LaunchedEffect(result.status, result.target, result.bar, result.lower?.total, result.upper?.total) {
        selectedChoice = null
    }

    val selectedLoad: PlateLoad? = when (result.status) {
        PlateStatus.EXACT, PlateStatus.BAR_ONLY, PlateStatus.ABOVE_MAX -> result.selected
        PlateStatus.CLOSEST -> when (selectedChoice) {
            CandidateChoice.LOWER -> result.lower ?: result.selected
            CandidateChoice.UPPER -> result.upper ?: result.selected
            null -> result.selected
        }
        PlateStatus.BELOW_BAR, PlateStatus.NO_PLATES -> null
    }

    val smallestPlate = profile.plates
        .filter { it.pairsPerSide > 0 && it.weight > 0.0 }
        .minOfOrNull { it.weight }
    val baseStep = if (unit == WeightUnit.KG) 2.5 else 5.0
    val targetStep = minOf(baseStep, smallestPlate ?: baseStep)

    fun setTarget(value: Double) {
        val safe = roundToHundredths(value.coerceAtLeast(0.0))
        target = safe
        targetText = WeightMath.formatDisplayValue(safe, unit)
        selectedChoice = null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings["workout.plate_calculator"],
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (exerciseName.isNotBlank()) {
                    Text(
                        text = exerciseName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            PlateResultBlock(
                result = result,
                selectedLoad = selectedLoad,
                unit = unit,
                strings = strings,
                onEditEquipment = onEditEquipment,
            )

            if (result.status == PlateStatus.CLOSEST && (result.lower != null || result.upper != null)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    result.lower?.let { lower ->
                        FilterChip(
                            selected = selectedLoad == lower,
                            onClick = { selectedChoice = CandidateChoice.LOWER },
                            label = {
                                Text(
                                    strings.format(
                                        "workout.plate_chip_lower",
                                        "weight" to WeightMath.formatDisplay(lower.total, unit),
                                    ),
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                    result.upper?.let { upper ->
                        val delta = WeightMath.formatDisplay(abs(upper.total - target), unit)
                        FilterChip(
                            selected = selectedLoad == upper,
                            onClick = { selectedChoice = CandidateChoice.UPPER },
                            label = {
                                Text(
                                    strings.format(
                                        "workout.plate_chip_upper",
                                        "weight" to WeightMath.formatDisplay(upper.total, unit),
                                        "delta" to "+$delta",
                                    ),
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings["workout.plate_target_label"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TargetStepButton(
                        label = "−",
                        contentDescription = strings["workout.plate_decrease_target"],
                        enabled = target > 0.0,
                        onClick = { setTarget(target - targetStep) },
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { raw ->
                            val normalized = normalizeWeightInput(raw) ?: return@OutlinedTextField
                            targetText = normalized
                            val parsed = normalized.replace(',', '.').toDoubleOrNull()
                            if (parsed != null && parsed > 0.0) {
                                target = roundToHundredths(parsed)
                                selectedChoice = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        isError = result.status == PlateStatus.BELOW_BAR,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val parsed = targetText.replace(',', '.').toDoubleOrNull()
                                if (parsed != null && parsed > 0.0) {
                                    setTarget(parsed)
                                }
                                focusManager.clearFocus()
                            },
                        ),
                        suffix = { Text(unit.code) },
                    )
                    TargetStepButton(
                        label = "+",
                        contentDescription = strings["workout.plate_increase_target"],
                        enabled = true,
                        onClick = { setTarget(target + targetStep) },
                    )
                }
                if (result.status == PlateStatus.BELOW_BAR) {
                    Text(
                        text = strings.format(
                            "workout.plate_below_bar",
                            "bar" to WeightMath.formatDisplay(result.bar, unit),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    text = strings["workout.plate_includes_bar"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    TextButton(
                        onClick = { setTarget(workingDisplay) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        val workingText = WeightMath.formatDisplay(workingDisplay, unit)
                        Text(
                            strings.format("workout.plate_working_weight", "weight" to workingText) +
                                " · " + strings["workout.plate_reset_target"],
                        )
                    }
                }
                Text(
                    text = strings["workout.plate_no_weight_change"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = strings["workout.plate_bar_row"],
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${barDisplayName(profile.defaultBar, strings)} " +
                                WeightMath.formatDisplay(profile.defaultBar.weight, unit),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { barPickerOpen = !barPickerOpen },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(strings["workout.plate_change"])
                        }
                    }
                    if (barPickerOpen) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            profile.bars.forEach { bar ->
                                FilterChip(
                                    selected = bar.id == profile.defaultBarId,
                                    onClick = {
                                        onSelectBar(bar.id)
                                        barPickerOpen = false
                                    },
                                    label = {
                                        Text(
                                            "${barDisplayName(bar, strings)} " +
                                                WeightMath.formatDisplay(bar.weight, unit),
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings["equipment.plates"],
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = strings.format(
                                    "workout.plate_stock_summary",
                                    "sizes" to profile.availableSizeCount.toString(),
                                    "pairs" to profile.availablePairCount.toString(),
                                ) + " · " + strings[
                                    if (profile.customized) {
                                        "workout.plate_equipment_mine"
                                    } else {
                                        "workout.plate_equipment_typical"
                                    }
                                ],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = onEditEquipment,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(strings["workout.plate_edit"])
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(strings["common.done"])
            }
        }
    }
}

private enum class CandidateChoice { LOWER, UPPER }

@Composable
private fun TargetStepButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PlateResultBlock(
    result: PlateResult,
    selectedLoad: PlateLoad?,
    unit: WeightUnit,
    strings: AppStrings,
    onEditEquipment: () -> Unit,
) {
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    Surface(
        shape = MaterialTheme.shapes.large,
        color = surfaceColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (result.status == PlateStatus.NO_PLATES) {
                Text(
                    text = strings["workout.plate_no_plates"],
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = onEditEquipment,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(strings["workout.plate_edit_equipment"])
                }
                return@Column
            }

            val barText = strings.format(
                "workout.plate_bar",
                "weight" to WeightMath.formatDisplay(result.bar, unit),
            )
            val selectedTotal = selectedLoad?.total
            val totalText = selectedTotal?.let { WeightMath.formatDisplay(it, unit) }
            val perSideText = perSideLine(selectedLoad, unit, strings)
            val deltaText = if (
                result.status == PlateStatus.CLOSEST || result.status == PlateStatus.ABOVE_MAX
            ) {
                selectedTotal?.let { total ->
                    val diff = abs(total - result.target)
                    if (diff > 1e-6) {
                        val key = if (total < result.target) {
                            "workout.plate_below_target"
                        } else {
                            "workout.plate_above_target"
                        }
                        strings.format(key, "delta" to WeightMath.formatDisplay(diff, unit))
                    } else {
                        null
                    }
                }
            } else {
                null
            }
            val statusLabel = when (result.status) {
                PlateStatus.EXACT -> "✓ " + strings["workout.plate_exact"]
                PlateStatus.BAR_ONLY -> "✓ " + strings["workout.plate_bar_only"]
                PlateStatus.CLOSEST, PlateStatus.ABOVE_MAX -> "! " + strings["workout.plate_closest"]
                PlateStatus.BELOW_BAR -> "! " + strings.format(
                    "workout.plate_below_bar",
                    "bar" to WeightMath.formatDisplay(result.bar, unit),
                )
                PlateStatus.NO_PLATES -> ""
            }
            val maxText = if (result.status == PlateStatus.ABOVE_MAX) {
                strings.format(
                    "workout.plate_above_max",
                    "max" to WeightMath.formatDisplay(result.maxLoadable ?: result.bar, unit),
                )
            } else {
                null
            }
            val a11y = listOfNotNull(
                statusLabel.takeIf { it.isNotBlank() },
                totalText,
                deltaText,
                maxText,
                barText,
                perSideText.takeIf { selectedLoad != null },
            ).joinToString(". ")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = a11y },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (statusLabel.isNotBlank()) {
                    val statusColor = when (result.status) {
                        PlateStatus.EXACT, PlateStatus.BAR_ONLY -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.error
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                    )
                }
                when (result.status) {
                    PlateStatus.BELOW_BAR -> {
                        Text(
                            text = barText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    else -> {
                        if (totalText != null) {
                            Text(
                                text = totalText,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (deltaText != null) {
                            Text(
                                text = deltaText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (maxText != null) {
                            Text(
                                text = maxText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = barText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (selectedLoad != null) {
                            val perSideWeights = selectedLoad.perSide
                            if (perSideWeights.isNotEmpty()) {
                                PlateDiagram(perSideWeights, unit)
                            }
                            Text(
                                text = perSideText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun perSideLine(load: PlateLoad?, unit: WeightUnit, strings: AppStrings): String {
    if (load == null) return ""
    val value = if (load.perSide.isEmpty()) {
        strings["workout.plate_none"]
    } else {
        load.perSide.joinToString(" + ") { plate ->
            WeightMath.formatDisplayValue(plate, unit)
        } + " ${unit.code}"
    }
    return "${strings["workout.plate_per_side"]}: $value"
}

@Composable
private fun PlateDiagram(perSide: List<Double>, unit: WeightUnit) {
    if (perSide.isEmpty()) return
    val maxPlate = perSide.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Bar sleeve on the left: the heaviest plate sits nearest the bar.
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(8.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)),
        )
        perSide.forEach { plate ->
            val fraction = (plate / maxPlate).coerceIn(0.0, 1.0)
            val plateHeight = (30.0 + 44.0 * fraction).dp
            val plateWidth = (26.0 + 14.0 * fraction).dp
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .width(plateWidth)
                    .height(plateHeight),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = WeightMath.formatDisplayValue(plate, unit),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EquipmentEditorDialog(
    unit: WeightUnit,
    profile: EquipmentProfile,
    strings: AppStrings,
    onSetDefaultBar: (String) -> Unit,
    onAddBar: (String, Double) -> Unit,
    onRemoveBar: (String) -> Unit,
    onSetPlatePairs: (Double, Int) -> Unit,
    onAddPlate: (Double, Int) -> Unit,
    onRemovePlate: (Double) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showAddBar by rememberSaveable { mutableStateOf(false) }
    var showAddPlate by rememberSaveable { mutableStateOf(false) }
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("← " + strings["common.back"])
                    }
                    Text(
                        text = strings["equipment.title"],
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(strings["common.done"])
                    }
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = strings.format("equipment.unit_note", "unit" to unit.code),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        text = strings["equipment.bars"],
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    profile.bars.forEach { bar ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = profile.defaultBarId == bar.id,
                                    role = Role.RadioButton,
                                    onClick = { onSetDefaultBar(bar.id) },
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RadioButton(
                                selected = profile.defaultBarId == bar.id,
                                onClick = null,
                            )
                            Text(
                                text = barDisplayName(bar, strings),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = WeightMath.formatDisplay(bar.weight, unit),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            if (!EquipmentProfile.isStandardBar(bar.id)) {
                                val removeLabel = strings.format(
                                    "equipment.remove_bar",
                                    "name" to barDisplayName(bar, strings),
                                )
                                TextButton(
                                    onClick = { onRemoveBar(bar.id) },
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .semantics { contentDescription = removeLabel },
                                ) {
                                    Text("✕")
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddBar = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("+ " + strings["equipment.add_bar"])
                    }

                    HorizontalDivider()

                    Text(
                        text = strings["equipment.plates"],
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = strings["equipment.pairs_help"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val standardMilli = remember(unit) {
                        EquipmentProfile.standardPlateWeights(unit)
                            .map { EquipmentProfile.toMilli(it) }
                            .toSet()
                    }
                    profile.plates.forEach { stock ->
                        val weightText = WeightMath.formatDisplay(stock.weight, unit)
                        val isCustom = EquipmentProfile.toMilli(stock.weight) !in standardMilli
                        val summary = if (stock.pairsPerSide == 1) {
                            strings["equipment.pair_summary_one"]
                        } else {
                            strings.format(
                                "equipment.pairs_summary",
                                "pairs" to stock.pairsPerSide.toString(),
                                "plates" to (stock.pairsPerSide * 2).toString(),
                            )
                        }
                        val decreaseLabel = strings.format(
                            "equipment.decrease_pairs",
                            "weight" to weightText,
                        )
                        val increaseLabel = strings.format(
                            "equipment.increase_pairs",
                            "weight" to weightText,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = weightText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = if (stock.pairsPerSide == 0) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isCustom) {
                                    val removeLabel = strings.format("equipment.remove", "weight" to weightText)
                                    TextButton(
                                        onClick = { onRemovePlate(stock.weight) },
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .semantics { contentDescription = removeLabel },
                                    ) {
                                        Text("✕")
                                    }
                                }
                            }
                            PlateStepButton(
                                label = "−",
                                contentDescription = decreaseLabel,
                                stateDescription = summary,
                                enabled = stock.pairsPerSide > 0,
                                onClick = { onSetPlatePairs(stock.weight, stock.pairsPerSide - 1) },
                            )
                            Text(
                                text = stock.pairsPerSide.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(min = 24.dp),
                            )
                            PlateStepButton(
                                label = "+",
                                contentDescription = increaseLabel,
                                stateDescription = summary,
                                enabled = stock.pairsPerSide < EquipmentProfile.MAX_PAIRS_PER_SIDE,
                                onClick = { onSetPlatePairs(stock.weight, stock.pairsPerSide + 1) },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddPlate = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("+ " + strings["equipment.add_plate"])
                    }
                    TextButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(strings["equipment.reset"])
                    }
                    Text(
                        text = strings["equipment.saved_note"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    if (showAddBar) {
        AddBarDialog(
            unit = unit,
            strings = strings,
            onDismiss = { showAddBar = false },
            onConfirm = { name, weight ->
                onAddBar(name, weight)
                showAddBar = false
            },
        )
    }

    if (showAddPlate) {
        AddPlateDialog(
            unit = unit,
            profile = profile,
            strings = strings,
            onDismiss = { showAddPlate = false },
            onConfirm = { weight, pairs ->
                onAddPlate(weight, pairs)
                showAddPlate = false
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(strings["equipment.reset"]) },
            text = { Text(strings["equipment.reset_confirm"]) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onReset()
                    },
                ) {
                    Text(strings["equipment.reset"])
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }
}

@Composable
private fun PlateStepButton(
    label: String,
    contentDescription: String,
    stateDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .size(48.dp)
            .semantics {
                this.contentDescription = contentDescription
                this.stateDescription = stateDescription
            },
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun AddBarDialog(
    unit: WeightUnit,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: (String, Double) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var weightText by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings["equipment.add_bar"]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text(strings["equipment.bar_name"]) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        val normalized = normalizeWeightInput(raw) ?: return@OutlinedTextField
                        weightText = normalized
                        error = null
                    },
                    label = { Text(strings["equipment.weight"]) },
                    singleLine = true,
                    suffix = { Text(unit.code) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val weight = parseDisplayWeight(weightText)
                    if (weight == null) {
                        error = strings["equipment.invalid_value"]
                    } else {
                        onConfirm(name.trim(), weight)
                    }
                },
            ) {
                Text(strings["equipment.add"])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.cancel"])
            }
        },
    )
}

@Composable
private fun AddPlateDialog(
    unit: WeightUnit,
    profile: EquipmentProfile,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: (Double, Int) -> Unit,
) {
    var weightText by rememberSaveable { mutableStateOf("") }
    var pairsText by rememberSaveable { mutableStateOf("1") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings["equipment.add_plate"]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        val normalized = normalizeWeightInput(raw) ?: return@OutlinedTextField
                        weightText = normalized
                        error = null
                    },
                    label = { Text(strings["equipment.weight"]) },
                    singleLine = true,
                    suffix = { Text(unit.code) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pairsText,
                    onValueChange = { raw ->
                        if (raw.length <= 2 && raw.all { it.isDigit() }) {
                            pairsText = raw
                            error = null
                        }
                    },
                    label = { Text(strings["equipment.pairs_per_side"]) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val weight = parseDisplayWeight(weightText)
                    val pairs = pairsText.toIntOrNull()
                    val targetMilli = weight?.let { EquipmentProfile.toMilli(it) }
                    when {
                        weight == null -> error = strings["equipment.invalid_value"]
                        pairs == null || pairs !in 0..EquipmentProfile.MAX_PAIRS_PER_SIDE ->
                            error = strings["equipment.invalid_pairs"]
                        targetMilli != null && profile.plates.any {
                            EquipmentProfile.toMilli(it.weight) == targetMilli
                        } -> error = strings["equipment.duplicate_plate"]
                        else -> onConfirm(weight, pairs)
                    }
                },
            ) {
                Text(strings["equipment.add"])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.cancel"])
            }
        },
    )
}
