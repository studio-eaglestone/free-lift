package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.CycleMath
import com.studioeaglestone.freelift.core.DeloadPhase
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.WorkoutSchedule
import com.studioeaglestone.freelift.core.dayAnchorMillis
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.i18n.AppStrings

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
                    Text(
                        text = if (status.trainingRemaining > 0) {
                            strings.format(
                                "periodization.training_progress",
                                "done" to status.trainingCompleted.toString(),
                                "total" to status.trainingTarget.toString(),
                                "remaining" to status.trainingRemaining.toString(),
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
                        text = strings.format(
                            "periodization.before_deload_hint",
                            "weeks" to PeriodizationCalculator.normalizedDeloadWeeks(settings.deloadWeeks).toString(),
                            "load" to load.toString(),
                        ),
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
