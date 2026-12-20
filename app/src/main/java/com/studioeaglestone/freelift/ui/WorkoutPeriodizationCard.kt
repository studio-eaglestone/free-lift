package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.CycleWeightMode
import com.studioeaglestone.freelift.core.DeloadPhase
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.i18n.AppStrings

/** Compact cycle strip for the Workout tab, with details behind an expandable surface. */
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
    if (!settings.periodicDeloadEnabled) return

    val status = PeriodizationCalculator.status(
        data = data,
        periodicDeloadEnabled = settings.periodicDeloadEnabled,
        trainingWeeks = settings.trainingWeeks,
        deloadWeeks = settings.deloadWeeks,
    )
    val weekly = data.schedule.weeklyTarget()
    val unit = settings.unit
    val load = PeriodizationCalculator.DELOAD_LOAD_PERCENT
    var expanded by rememberSaveable { mutableStateOf(false) }

    when (status.phase) {
        DeloadPhase.TRAINING -> {
            if (activeWorkout) return
            val time = periodizationTimeLabel(
                PeriodizationCalculator.estimatedDays(status.trainingRemaining, weekly),
                strings,
            )
            val progress = if (status.trainingTarget == 0) {
                0f
            } else {
                status.trainingCompleted.toFloat() / status.trainingTarget
            }
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = strings.format(
                                    "periodization.strip_training_title",
                                    "remaining" to status.trainingRemaining.toString(),
                                    "time" to time,
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = strings[
                                    if (expanded) "periodization.details_hide" else "periodization.details_show"
                                ] + if (expanded) " ▴" else " ▾",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = strings.format(
                                "periodization.strip_training_count",
                                "cycle" to status.blockNumber.toString(),
                                "done" to status.trainingCompleted.toString(),
                                "total" to status.trainingTarget.toString(),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                }

                if (expanded) {
                    val timeAtPace = periodizationTimeLabel(
                        PeriodizationCalculator.estimatedDays(status.trainingRemaining, weekly),
                        strings,
                    )
                    val deloadWeeks = PeriodizationCalculator.normalizedDeloadWeeks(settings.deloadWeeks)
                    val nextCycle = status.blockNumber + 1
                    val increaseKg = settings.cycleIncreaseSteps
                        .coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS) *
                        WeightMath.incrementKg(unit)
                    val increaseText = WeightMath.format(increaseKg, unit)
                    val wave = settings.cycleWeightMode == CycleWeightMode.CYCLE_START
                    val cycleLine = when {
                        wave && settings.nextCycleIncreaseEnabled -> strings.format(
                            "periodization.expanded_cycle_wave_increase",
                            "next" to nextCycle.toString(),
                            "increase" to increaseText,
                        )
                        wave -> strings.format(
                            "periodization.expanded_cycle_wave",
                            "next" to nextCycle.toString(),
                        )
                        settings.nextCycleIncreaseEnabled -> strings.format(
                            "periodization.expanded_cycle_previous_increase",
                            "next" to nextCycle.toString(),
                            "increase" to increaseText,
                        )
                        else -> strings.format(
                            "periodization.expanded_cycle_previous",
                            "next" to nextCycle.toString(),
                        )
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = strings.format(
                                    "periodization.expanded_cycle_title",
                                    "cycle" to status.blockNumber.toString(),
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = strings.format(
                                    "periodization.expanded_progress",
                                    "done" to status.trainingCompleted.toString(),
                                    "total" to status.trainingTarget.toString(),
                                    "time" to timeAtPace,
                                    "weekly" to weekly.toString(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = strings.format(
                                    "periodization.expanded_deload_line",
                                    "weeks" to deloadWeeks.toString(),
                                    "load" to load.toString(),
                                    "sets" to deloadSets.toString(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = cycleLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = strings["periodization.view_rules"],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = onStartEarly,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = strings["periodization.end_cycle_early"] + "  ›",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }

        DeloadPhase.DELOAD -> {
            val progress = if (status.deloadTarget == 0) {
                0f
            } else {
                status.deloadCompleted.toFloat() / status.deloadTarget
            }
            if (activeWorkout) {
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
                            text = strings["periodization.strip_deload_title"],
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = strings.format(
                                "periodization.strip_deload_active",
                                "done" to status.deloadCompleted.toString(),
                                "total" to status.deloadTarget.toString(),
                                "load" to load.toString(),
                                "sets" to deloadSets.toString(),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            } else {
                Column(
                    modifier = modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = !expanded },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = strings["periodization.strip_deload_title"],
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = strings.format(
                                        "periodization.strip_deload_count",
                                        "done" to status.deloadCompleted.toString(),
                                        "total" to status.deloadTarget.toString(),
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = strings.format(
                                        "periodization.strip_deload_sub",
                                        "load" to load.toString(),
                                        "sets" to deloadSets.toString(),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = strings[
                                        if (expanded) "periodization.details_hide" else "periodization.details_show"
                                    ] + if (expanded) " ▴" else " ▾",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f),
                                drawStopIndicator = {},
                            )
                        }
                    }
                    if (expanded) {
                        val time = periodizationTimeLabel(
                            PeriodizationCalculator.estimatedDays(status.deloadRemaining, weekly),
                            strings,
                        )
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = strings.format(
                                        "periodization.deload_not_rest",
                                        "load" to load.toString(),
                                        "sets" to deloadSets.toString(),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = strings.format(
                                        "periodization.deload_remaining",
                                        "done" to status.deloadCompleted.toString(),
                                        "total" to status.deloadTarget.toString(),
                                        "time" to time,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        DeloadPhase.COMPLETE -> {
            if (activeWorkout) return
            val nextCycle = status.blockNumber + 1
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = modifier.fillMaxWidth(),
            ) {
                Text(
                    text = strings.format(
                        "periodization.strip_complete",
                        "cycle" to nextCycle.toString(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}
