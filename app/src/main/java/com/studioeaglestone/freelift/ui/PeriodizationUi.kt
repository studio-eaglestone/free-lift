package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.CycleMath
import com.studioeaglestone.freelift.core.CycleWeightMode
import com.studioeaglestone.freelift.core.DeloadPhase
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutEngine
import com.studioeaglestone.freelift.core.WorkoutProgram
import com.studioeaglestone.freelift.core.WorkoutSchedule
import com.studioeaglestone.freelift.core.dayAnchorMillis
import com.studioeaglestone.freelift.core.weightFor
import com.studioeaglestone.freelift.data.FailureMode
import com.studioeaglestone.freelift.data.TrainingPreset
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.data.failureMode
import com.studioeaglestone.freelift.data.trainingPreset
import com.studioeaglestone.freelift.i18n.AppStrings
import java.util.Calendar
import java.util.TimeZone

@Composable
fun PeriodizationCard(
    data: AppData,
    settings: UserSettings,
    strings: AppStrings,
    now: Long,
    activeWorkout: Boolean,
    deloadSets: Int,
    onStartEarly: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!settings.periodicDeloadEnabled) {
        if (activeWorkout) return
        Card(
            modifier = modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = strings["periodization.style_title"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = trainingRuleSummary(settings, strings, settings.unit, deloadSets),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    val status = PeriodizationCalculator.status(
        data = data,
        periodicDeloadEnabled = settings.periodicDeloadEnabled,
        trainingWeeks = settings.trainingWeeks,
        deloadWeeks = settings.deloadWeeks,
    )
    if (activeWorkout && status.phase != DeloadPhase.DELOAD) return
    val load = PeriodizationCalculator.DELOAD_LOAD_PERCENT
    if (activeWorkout && status.phase == DeloadPhase.DELOAD) {
        val current = (status.deloadCompleted + 1).coerceAtMost(status.deloadTarget)
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = strings["periodization.deload_now_title"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings.format(
                        "periodization.deload_banner",
                        "done" to current.toString(),
                        "total" to status.deloadTarget.toString(),
                        "load" to load.toString(),
                        "sets" to deloadSets.toString(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = periodizationWeekLine(data, strings, now, deload = true),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        return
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings["periodization.title"],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings.format(
                        "periodization.block_format",
                        "block" to status.blockNumber.toString(),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (status.phase != DeloadPhase.COMPLETE) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings["periodization.week_goal_label"],
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = periodizationWeekLine(
                                data = data,
                                strings = strings,
                                now = now,
                                deload = status.phase == DeloadPhase.DELOAD,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            when (status.phase) {
                DeloadPhase.TRAINING -> {
                    val progress = if (status.trainingTarget == 0) {
                        0f
                    } else {
                        status.trainingCompleted.toFloat() / status.trainingTarget
                    }
                    PeriodizationProgress(progress = progress)
                    Text(
                        text = if (status.trainingRemaining > 0) {
                            strings.format(
                                "periodization.training_progress",
                                "done" to status.trainingCompleted.toString(),
                                "total" to status.trainingTarget.toString(),
                                "remaining" to status.trainingRemaining.toString(),
                                "time" to periodizationTimeLabel(
                                    PeriodizationCalculator.estimatedDays(
                                        status.trainingRemaining,
                                        data.schedule.weeklyTarget(),
                                    ),
                                    strings,
                                ),
                            )
                        } else {
                            strings.format(
                                "periodization.training_progress_done",
                                "done" to status.trainingCompleted.toString(),
                                "total" to status.trainingTarget.toString(),
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = trainingRuleSummary(settings, strings, settings.unit, deloadSets),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val lastSession = data.history.maxByOrNull { it.finishedAt }
                    if (lastSession != null && WorkoutSchedule.daysUntil(lastSession.dayAnchorMillis(), now) >= 7) {
                        Text(
                            text = strings.format("periodization.overdue_hint", "load" to load.toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (!activeWorkout) {
                        TextButton(
                            onClick = onStartEarly,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                        ) {
                            Text(strings["periodization.start_early"])
                        }
                    }
                }
                DeloadPhase.DELOAD -> {
                    val current = (status.deloadCompleted + 1).coerceAtMost(status.deloadTarget)
                    val progress = if (status.deloadTarget == 0) {
                        0f
                    } else {
                        status.deloadCompleted.toFloat() / status.deloadTarget
                    }
                    Text(
                        text = strings["periodization.deload_now_title"],
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    PeriodizationProgress(progress = progress)
                    Text(
                        text = strings.format(
                            "periodization.deload_banner",
                            "done" to current.toString(),
                            "total" to status.deloadTarget.toString(),
                            "load" to load.toString(),
                            "sets" to deloadSets.toString(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = strings["periodization.deload_not_rest"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = trainingRuleSummary(settings, strings, settings.unit, deloadSets),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DeloadPhase.COMPLETE -> {
                    Text(
                        text = strings["periodization.complete"],
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodizationProgress(progress: Float) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp)),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        drawStopIndicator = {},
    )
}

/** Recovery-week settings and live block status shown in the Programs tab. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodizationProgramSection(
    data: AppData,
    program: WorkoutProgram,
    settings: UserSettings,
    strings: AppStrings,
    now: Long,
    onToggle: (Boolean) -> Unit,
    onTrainingWeeks: (Int) -> Unit,
    onDeloadWeeks: (Int) -> Unit,
    onCustomTraining: () -> Unit,
    onCustomDeload: () -> Unit,
    onProgressionSteps: (Int) -> Unit,
    onStartDate: () -> Unit,
    onNextCycleIncrease: (Boolean) -> Unit,
    onCycleIncreaseSteps: (Int) -> Unit,
    onFailureMode: (FailureMode) -> Unit,
    onCycleWeightMode: (CycleWeightMode) -> Unit,
    onPreset: (TrainingPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = settings.unit
    val status = PeriodizationCalculator.status(
        data = data,
        periodicDeloadEnabled = settings.periodicDeloadEnabled,
        trainingWeeks = settings.trainingWeeks,
        deloadWeeks = settings.deloadWeeks,
    )
    val weekly = data.schedule.weeklyTarget()
    val deloadSets = maxDeloadSetsFor(program.days.flatMap { it.exercises }.maxOfOrNull { it.sets } ?: 5)
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    val preset = settings.trainingPreset()
    val failureMode = settings.failureMode()
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = strings["periodization.style_title"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = strings["periodization.style_description"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TrainingPreset.entries.forEach { option ->
                    if (option == TrainingPreset.CUSTOM) return@forEach
                    FilterChip(
                        selected = preset == option,
                        onClick = { onPreset(option) },
                        label = { Text(presetLabel(option, strings)) },
                    )
                }
                if (preset == TrainingPreset.CUSTOM) {
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = { Text(strings["periodization.preset_custom"]) },
                    )
                }
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = strings["periodization.recipe_title"],
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    trainingRuleLines(settings, strings, unit, deloadSets).forEach { line ->
                        Text(
                            text = "· $line",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            TextButton(
                onClick = { detailsExpanded = !detailsExpanded },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            ) {
                Text(
                    strings[if (detailsExpanded) "periodization.details_hide" else "periodization.details_show"] +
                        if (detailsExpanded) " ▴" else " ▾",
                )
            }
            if (detailsExpanded) {
                val steps = settings.progressionSteps
                    .coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS)
                val increaseKg = steps * WeightMath.incrementKg(unit)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = strings["periodization.progression_increase"],
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    WeightStepButton(label = "−", onClick = { onProgressionSteps(steps - 1) })
                    Text(
                        text = WeightMath.format(increaseKg, unit),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.widthIn(min = 72.dp),
                    )
                    WeightStepButton(label = "+", onClick = { onProgressionSteps(steps + 1) })
                }
                Text(
                    text = strings["periodization.progression_hint"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = strings["periodization.failure_rule_label"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FailureMode.entries.forEach { mode ->
                        FilterChip(
                            selected = failureMode == mode,
                            onClick = { onFailureMode(mode) },
                            label = { Text(failureModeLabel(mode, strings)) },
                        )
                    }
                }
                Text(
                    text = failureModeHint(failureMode, strings),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings["periodization.periodic_deload_label"],
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = settings.periodicDeloadEnabled,
                        onCheckedChange = onToggle,
                    )
                }
                if (settings.periodicDeloadEnabled) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        when (status.phase) {
                            DeloadPhase.TRAINING -> {
                                val time = periodizationTimeLabel(
                                    PeriodizationCalculator.estimatedDays(status.trainingRemaining, weekly),
                                    strings,
                                )
                                Text(
                                    text = strings.format(
                                        "periodization.until_deload",
                                        "remaining" to status.trainingRemaining.toString(),
                                        "time" to time,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                PeriodizationProgress(
                                    progress = if (status.trainingTarget == 0) {
                                        0f
                                    } else {
                                        status.trainingCompleted.toFloat() / status.trainingTarget
                                    },
                                )
                                Text(
                                    text = strings.format(
                                        "periodization.training_count",
                                        "done" to status.trainingCompleted.toString(),
                                        "total" to status.trainingTarget.toString(),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DeloadPhase.DELOAD -> {
                                val time = periodizationTimeLabel(
                                    PeriodizationCalculator.estimatedDays(status.deloadRemaining, weekly),
                                    strings,
                                )
                                Text(
                                    text = strings["periodization.deload_now_title"],
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                PeriodizationProgress(
                                    progress = if (status.deloadTarget == 0) {
                                        0f
                                    } else {
                                        status.deloadCompleted.toFloat() / status.deloadTarget
                                    },
                                )
                                Text(
                                    text = strings.format(
                                        "periodization.deload_remaining",
                                        "done" to status.deloadCompleted.toString(),
                                        "total" to status.deloadTarget.toString(),
                                        "time" to time,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = strings["periodization.deload_not_rest"],
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DeloadPhase.COMPLETE -> {
                                Text(
                                    text = strings["periodization.complete"],
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        val startedAt = data.deloadBlock?.startedAt ?: now
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings["periodization.start_date_label"],
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatDateWithYear(
                                    startedAt,
                                    strings.current.locale,
                                    withYear = true,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            TextButton(onClick = onStartDate) {
                                Text(strings["periodization.start_date_change"])
                            }
                        }
                        val lastSession = data.history.maxByOrNull { it.finishedAt }
                        if (lastSession != null) {
                            Text(
                                text = strings.format(
                                    "periodization.last_workout",
                                    "date" to formatShortDate(lastSession.finishedAt, strings.current.locale),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = lastSessionWeights(lastSession, strings, unit),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                Text(
                    text = strings["settings.periodization_training_weeks"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                val trainingWeeks = settings.trainingWeeks
                val customTraining = trainingWeeks !in PeriodizationCalculator.PRESET_TRAINING_WEEKS
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PeriodizationCalculator.PRESET_TRAINING_WEEKS.forEach { weeks ->
                        FilterChip(
                            selected = trainingWeeks == weeks,
                            onClick = { onTrainingWeeks(weeks) },
                            label = { Text(weeksCountLabel(weeks, strings)) },
                        )
                    }
                    FilterChip(
                        selected = customTraining,
                        onClick = onCustomTraining,
                        label = {
                            Text(
                                if (customTraining) {
                                    weeksCountLabel(trainingWeeks, strings)
                                } else {
                                    strings["settings.periodization_custom"]
                                },
                            )
                        },
                    )
                }

                Text(
                    text = strings["settings.periodization_deload_weeks"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                val deloadWeeks = settings.deloadWeeks
                val customDeload = deloadWeeks !in PeriodizationCalculator.PRESET_DELOAD_WEEKS
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PeriodizationCalculator.PRESET_DELOAD_WEEKS.forEach { weeks ->
                        FilterChip(
                            selected = deloadWeeks == weeks,
                            onClick = { onDeloadWeeks(weeks) },
                            label = { Text(weeksCountLabel(weeks, strings)) },
                        )
                    }
                    FilterChip(
                        selected = customDeload,
                        onClick = onCustomDeload,
                        label = {
                            Text(
                                if (customDeload) {
                                    weeksCountLabel(deloadWeeks, strings)
                                } else {
                                    strings["settings.periodization_custom"]
                                },
                            )
                        },
                    )
                }

                Text(
                    text = strings["periodization.cycle_start_label"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CycleWeightMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.cycleWeightMode == mode,
                            onClick = { onCycleWeightMode(mode) },
                            label = { Text(cycleWeightLabel(mode, strings)) },
                        )
                    }
                }
                Text(
                    text = strings["periodization.cycle_start_hint"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                cycleStartPreview(data, program, settings, strings)?.let { preview ->
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings["periodization.next_cycle_increase"],
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = settings.nextCycleIncreaseEnabled,
                        onCheckedChange = onNextCycleIncrease,
                    )
                }
                if (settings.nextCycleIncreaseEnabled) {
                    val cycleSteps = settings.cycleIncreaseSteps
                        .coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS)
                    val cycleIncreaseKg = cycleSteps * WeightMath.incrementKg(unit)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = strings["periodization.cycle_increase_amount"],
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        WeightStepButton(
                            label = "−",
                            onClick = { onCycleIncreaseSteps(cycleSteps - 1) },
                        )
                        Text(
                            text = WeightMath.format(cycleIncreaseKg, unit),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.widthIn(min = 72.dp),
                        )
                        WeightStepButton(
                            label = "+",
                            onClick = { onCycleIncreaseSteps(cycleSteps + 1) },
                        )
                    }
                    Text(
                        text = strings["periodization.next_cycle_increase_hint"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = strings.format(
                        "settings.periodization_plan",
                        "training" to PeriodizationCalculator.trainingTarget(
                            settings.trainingWeeks,
                            weekly,
                        ).toString(),
                        "deload" to PeriodizationCalculator.deloadTarget(
                            settings.deloadWeeks,
                            weekly,
                        ).toString(),
                        "load" to PeriodizationCalculator.DELOAD_LOAD_PERCENT.toString(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = strings["settings.periodization_change_hint"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                }
            }
        }
    }
}

internal fun presetLabel(preset: TrainingPreset, strings: AppStrings): String = strings[
    when (preset) {
        TrainingPreset.BEGINNER_5X5 -> "periodization.preset_beginner"
        TrainingPreset.DELOAD_8_1 -> "periodization.preset_deload"
        TrainingPreset.WAVE_5X5 -> "periodization.preset_wave"
        TrainingPreset.CUSTOM -> "periodization.preset_custom"
    }
]

internal fun failureModeLabel(mode: FailureMode, strings: AppStrings): String = strings[
    when (mode) {
        FailureMode.REPEAT_DELOAD -> "periodization.failure_mode_deload"
        FailureMode.REPEAT -> "periodization.failure_mode_repeat"
        FailureMode.INCREASE -> "periodization.failure_mode_increase"
    }
]

internal fun failureModeHint(mode: FailureMode, strings: AppStrings): String = strings[
    when (mode) {
        FailureMode.REPEAT_DELOAD -> "periodization.failure_mode_hint_deload"
        FailureMode.REPEAT -> "periodization.failure_mode_hint_repeat"
        FailureMode.INCREASE -> "periodization.failure_mode_hint_increase"
    }
]

internal fun cycleWeightLabel(mode: CycleWeightMode, strings: AppStrings): String = strings[
    when (mode) {
        CycleWeightMode.PREVIOUS -> "periodization.cycle_start_previous"
        CycleWeightMode.CYCLE_START -> "periodization.cycle_start_wave"
    }
]

/** Short rule text for the Workout tab. */
fun trainingRuleSummary(
    settings: UserSettings,
    strings: AppStrings,
    unit: WeightUnit,
    deloadSets: Int,
): String {
    val increase = WeightMath.format(
        settings.progressionSteps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS) *
            WeightMath.incrementKg(unit),
        unit,
    )
    val parts = mutableListOf<String>()
    parts += strings.format("periodization.compact_increase", "increase" to increase)
    parts += when (settings.failureMode()) {
        FailureMode.REPEAT_DELOAD -> strings.format(
            "periodization.compact_failure_deload",
            "count" to WorkoutEngine.MAX_CONSECUTIVE_FAILURES.toString(),
            "percent" to "10",
        )
        FailureMode.REPEAT -> strings["periodization.compact_failure_repeat"]
        FailureMode.INCREASE -> strings.format("periodization.compact_failure_increase", "increase" to increase)
    }
    if (settings.periodicDeloadEnabled) {
        parts += strings.format(
            "periodization.compact_deload",
            "training" to PeriodizationCalculator.normalizedTrainingWeeks(settings.trainingWeeks).toString(),
            "deload" to PeriodizationCalculator.normalizedDeloadWeeks(settings.deloadWeeks).toString(),
            "load" to PeriodizationCalculator.DELOAD_LOAD_PERCENT.toString(),
            "sets" to deloadSets.toString(),
        )
        val wave = settings.cycleWeightMode == CycleWeightMode.CYCLE_START
        val cycleIncrease = WeightMath.format(
            settings.cycleIncreaseSteps.coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS) *
                WeightMath.incrementKg(unit),
            unit,
        )
        parts += when {
            wave && settings.nextCycleIncreaseEnabled ->
                strings.format("periodization.compact_cycle_wave_increase", "increase" to cycleIncrease)
            wave -> strings["periodization.compact_cycle_wave"]
            settings.nextCycleIncreaseEnabled ->
                strings.format("periodization.compact_cycle_previous_increase", "increase" to cycleIncrease)
            else -> strings["periodization.compact_cycle_previous"]
        }
    } else {
        parts += strings["periodization.compact_no_deload"]
    }
    return parts.joinToString(" · ")
}

/** Plain-language rules shown in the Programs tab and the Workout tab. */
fun trainingRuleLines(
    settings: UserSettings,
    strings: AppStrings,
    unit: WeightUnit,
    deloadSets: Int,
): List<String> {
    val increase = WeightMath.format(
        settings.progressionSteps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS) *
            WeightMath.incrementKg(unit),
        unit,
    )
    val lines = mutableListOf<String>()
    lines += strings.format("periodization.rule_increase", "increase" to increase)
    lines += when (settings.failureMode()) {
        FailureMode.REPEAT_DELOAD -> strings.format(
            "periodization.rule_failure_deload",
            "count" to WorkoutEngine.MAX_CONSECUTIVE_FAILURES.toString(),
            "percent" to "10",
        )
        FailureMode.REPEAT -> strings["periodization.rule_failure_repeat"]
        FailureMode.INCREASE -> strings.format("periodization.rule_failure_increase", "increase" to increase)
    }
    if (settings.periodicDeloadEnabled) {
        lines += strings.format(
            "periodization.rule_deload",
            "training" to PeriodizationCalculator.normalizedTrainingWeeks(settings.trainingWeeks).toString(),
            "deload" to PeriodizationCalculator.normalizedDeloadWeeks(settings.deloadWeeks).toString(),
            "load" to PeriodizationCalculator.DELOAD_LOAD_PERCENT.toString(),
            "sets" to deloadSets.toString(),
        )
        val wave = settings.cycleWeightMode == CycleWeightMode.CYCLE_START
        val cycleIncrease = WeightMath.format(
            settings.cycleIncreaseSteps.coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS) *
                WeightMath.incrementKg(unit),
            unit,
        )
        lines += when {
            wave && settings.nextCycleIncreaseEnabled ->
                strings.format("periodization.rule_cycle_wave_increase", "increase" to cycleIncrease)
            wave -> strings["periodization.rule_cycle_wave"]
            settings.nextCycleIncreaseEnabled ->
                strings.format("periodization.rule_cycle_previous_increase", "increase" to cycleIncrease)
            else -> strings["periodization.rule_cycle_previous"]
        }
    } else {
        lines += strings["periodization.rule_no_deload"]
    }
    return lines
}

private fun cycleStartPreview(
    data: AppData,
    program: WorkoutProgram,
    settings: UserSettings,
    strings: AppStrings,
): String? {
    val block = data.deloadBlock ?: return null
    val exercise = program.exercisesFor(data.nextDayIndex)
        .firstOrNull { it.type == ExerciseType.WEIGHT_REPS }
        ?: program.allExercises().firstOrNull { it.type == ExerciseType.WEIGHT_REPS }
        ?: return null
    val current = data.weightFor(exercise)
    val start = block.startWeightsKg[exercise.id]
        ?: PeriodizationCalculator.cycleStartWeights(data, block)[exercise.id]
        ?: current
    val base = if (settings.cycleWeightMode == CycleWeightMode.CYCLE_START) start else current
    val increaseKg = if (settings.nextCycleIncreaseEnabled) {
        settings.cycleIncreaseSteps.coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS) *
            WeightMath.incrementKg(settings.unit)
    } else {
        0.0
    }
    val next = WeightMath.roundToIncrement(base + increaseKg, settings.unit)
    return strings.format(
        "periodization.cycle_preview",
        "name" to exercise.displayName(strings),
        "from" to WeightMath.format(base, settings.unit),
        "to" to WeightMath.format(next, settings.unit),
    )
}

internal fun weeksCountLabel(weeks: Int, strings: AppStrings): String =
    if (weeks == 1) {
        strings["settings.periodization_weeks_count_one"]
    } else {
        strings.format("settings.periodization_weeks_count", "weeks" to weeks.toString())
    }

internal fun periodizationTimeLabel(days: Int, strings: AppStrings): String =
    if (days >= 14) {
        strings.format("periodization.weeks_left", "weeks" to ((days + 6) / 7).toString())
    } else {
        strings.format("periodization.days_left", "days" to days.coerceAtLeast(1).toString())
    }

private fun lastSessionWeights(
    session: com.studioeaglestone.freelift.core.WorkoutSession,
    strings: AppStrings,
    unit: WeightUnit,
): String = session.entries.joinToString(" · ") { entry ->
    val value = if (entry.exerciseType == ExerciseType.WEIGHT_REPS) {
        WeightMath.format(entry.weightKg, unit)
    } else {
        targetValueLabel(entry.exerciseType, entry.targetReps, strings)
    }
    "${entry.displayName(strings)} $value"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PeriodizationStartDateDialog(
    initialDayMillis: Long,
    now: Long,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val maxUtcMillis = remember(now) { localDayToUtcMillis(CycleMath.startOfDayMillis(now)) }
    val initialUtcMillis = remember(initialDayMillis) {
        localDayToUtcMillis(CycleMath.startOfDayMillis(initialDayMillis))
    }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialUtcMillis,
        selectableDates = remember(maxUtcMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= maxUtcMillis
            }
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { utc -> onConfirm(utcMillisToLocalDay(utc)) }
                },
                enabled = state.selectedDateMillis != null,
            ) {
                Text(strings["periodization.start_date_apply"])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.cancel"])
            }
        },
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = strings["periodization.start_date_title"],
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = strings["periodization.start_date_hint"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DatePicker(state = state, showModeToggle = false)
        }
    }
}

private fun localDayToUtcMillis(localStartOfDayMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localStartOfDayMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

private fun utcMillisToLocalDay(utcMillis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Calendar.getInstance().apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

@Composable
internal fun WeeksInputDialog(
    title: String,
    initialWeeks: Int,
    min: Int,
    max: Int,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialWeeks.toString()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in min..max
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { input ->
                    if (input.length <= 2 && input.all { it.isDigit() }) text = input
                },
                singleLine = true,
                isError = text.isNotEmpty() && !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                suffix = { Text(strings["settings.periodization_weeks_unit"]) },
                supportingText = {
                    Text(
                        strings.format(
                            "settings.periodization_custom_range",
                            "min" to min.toString(),
                            "max" to max.toString(),
                        ),
                    )
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (value != null && valid) onConfirm(value) },
                enabled = valid,
            ) {
                Text(strings["settings.periodization_custom_save"])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.cancel"])
            }
        },
    )
}

fun periodizationWeekLine(data: AppData, strings: AppStrings, now: Long, deload: Boolean): String {
    val week = CycleMath.progress(data, now)
    val daysLeft = CycleMath.daysLeftInWeek(now)
    val remaining = if (daysLeft <= 0) {
        strings["periodization.week_last_day"]
    } else {
        strings.format("periodization.days_left", "days" to daysLeft.toString())
    }
    return strings.format(
        if (deload) "periodization.week_deload" else "periodization.week_training",
        "done" to week.thisWeekCompleted.toString(),
        "target" to week.targetThisWeek.toString(),
        "remaining" to remaining,
    )
}

fun periodizationSummaryLine(data: AppData, settings: UserSettings, strings: AppStrings): String? {
    if (!settings.periodicDeloadEnabled) return null
    val block = data.deloadBlock ?: return null
    val status = PeriodizationCalculator.status(
        data = data,
        periodicDeloadEnabled = true,
        trainingWeeks = settings.trainingWeeks,
        deloadWeeks = settings.deloadWeeks,
    )
    val load = PeriodizationCalculator.DELOAD_LOAD_PERCENT
    return when (block.phase) {
        DeloadPhase.TRAINING -> null
        DeloadPhase.DELOAD -> if (block.completedDeloadSessions == 0) {
            strings.format(
                "periodization.summary_next_deload",
                "weeks" to PeriodizationCalculator.normalizedDeloadWeeks(settings.deloadWeeks).toString(),
                "load" to load.toString(),
            )
        } else {
            strings.format(
                "periodization.summary_deload_progress",
                "done" to block.completedDeloadSessions.toString(),
                "total" to status.deloadTarget.toString(),
                "load" to load.toString(),
            )
        }
        DeloadPhase.COMPLETE -> strings["periodization.summary_complete"]
    }
}

fun wasRecoverySession(data: AppData, settings: UserSettings): Boolean {
    if (!settings.periodicDeloadEnabled) return false
    val block = data.deloadBlock ?: return false
    return block.phase == DeloadPhase.COMPLETE ||
        (block.phase == DeloadPhase.DELOAD && block.completedDeloadSessions > 0)
}

fun maxDeloadSetsFor(worstSets: Int): Int = PeriodizationCalculator.deloadSets(worstSets)
