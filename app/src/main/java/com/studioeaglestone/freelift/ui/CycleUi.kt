package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.CycleMath
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeekDayStatus
import com.studioeaglestone.freelift.core.WeeklySummary
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutProgram
import com.studioeaglestone.freelift.core.WorkoutSchedule
import com.studioeaglestone.freelift.i18n.AppStrings

private val DAY_KEY_SUFFIXES = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

@Composable
fun WeekStrip(
    data: AppData,
    program: WorkoutProgram,
    strings: AppStrings,
    now: Long,
    modifier: Modifier = Modifier,
) {
    val weekly = WeeklySummary.build(data, program, WorkoutSchedule.nextDate(data, now), now)
    val dayNames = DAY_KEY_SUFFIXES.map { suffix -> strings["week.$suffix"] }
    val daysLeft = CycleMath.daysLeftInWeek(now)
    val weekRemaining = if (daysLeft <= 0) {
        strings["periodization.week_last_day"]
    } else {
        strings.format("periodization.days_left", "days" to daysLeft.toString())
    }
    val summary = buildString {
        append(
            strings.format(
                "week.summary_a11y",
                "done" to weekly.done.toString(),
                "target" to weekly.target.toString(),
            ),
        )
        weekly.days.forEach { day ->
            val dayName = dayNames[day.weekdayIndex]
            val stateKey = when {
                day.status == WeekDayStatus.IN_PROGRESS -> "week.day_in_progress_a11y"
                day.status == WeekDayStatus.DONE ||
                    day.status == WeekDayStatus.FAILED ||
                    day.status == WeekDayStatus.OVER -> "week.day_done_a11y"
                day.isToday -> "week.day_today_a11y"
                else -> "week.day_a11y"
            }
            append(", ")
            append(
                strings.format(
                    stateKey,
                    "day" to day.dayOfMonth.toString(),
                    "weekday" to dayName,
                ),
            )
        }
    }
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings["week.this_week"],
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = strings.format(
                    "week.this_week_days",
                    "done" to weekly.done.toString(),
                    "target" to weekly.target.toString(),
                    "remaining" to weekRemaining,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            weekly.days.forEach { day ->
                val statusKey = when (day.status) {
                    WeekDayStatus.DONE -> "week.status_done"
                    WeekDayStatus.FAILED -> "week.status_failed"
                    WeekDayStatus.OVER -> "week.status_over"
                    WeekDayStatus.IN_PROGRESS -> "week.status_in_progress"
                    WeekDayStatus.PLANNED -> "week.status_planned"
                    WeekDayStatus.MISSED -> "week.status_missed"
                    WeekDayStatus.REST -> "week.status_rest"
                }
                val circleColor = when (day.status) {
                    WeekDayStatus.DONE -> accent
                    WeekDayStatus.FAILED -> colors.error
                    WeekDayStatus.OVER -> colors.tertiary
                    WeekDayStatus.IN_PROGRESS -> colors.primaryContainer
                    WeekDayStatus.PLANNED -> colors.surface
                    WeekDayStatus.MISSED -> colors.surfaceVariant
                    WeekDayStatus.REST -> colors.surfaceVariant
                }
                val numberColor = when (day.status) {
                    WeekDayStatus.DONE -> colors.onPrimary
                    WeekDayStatus.FAILED -> colors.onError
                    WeekDayStatus.OVER -> colors.onTertiary
                    WeekDayStatus.IN_PROGRESS -> colors.onPrimaryContainer
                    WeekDayStatus.PLANNED -> accent
                    WeekDayStatus.MISSED, WeekDayStatus.REST -> colors.onSurfaceVariant
                }
                val pillBackground = when (day.status) {
                    WeekDayStatus.DONE -> accent.copy(alpha = 0.14f)
                    WeekDayStatus.FAILED -> colors.error.copy(alpha = 0.16f)
                    WeekDayStatus.OVER -> colors.tertiary.copy(alpha = 0.18f)
                    WeekDayStatus.IN_PROGRESS -> colors.primaryContainer
                    WeekDayStatus.PLANNED -> accent.copy(alpha = 0.10f)
                    WeekDayStatus.MISSED -> colors.error.copy(alpha = 0.08f)
                    WeekDayStatus.REST -> colors.surfaceVariant.copy(alpha = 0.7f)
                }
                val pillContent = when (day.status) {
                    WeekDayStatus.DONE -> accent
                    WeekDayStatus.FAILED -> colors.error
                    WeekDayStatus.OVER -> colors.tertiary
                    WeekDayStatus.IN_PROGRESS -> colors.onPrimaryContainer
                    WeekDayStatus.PLANNED -> accent
                    WeekDayStatus.MISSED -> colors.error
                    WeekDayStatus.REST -> colors.onSurfaceVariant
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = dayNames[day.weekdayIndex],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day.isToday) accent else colors.onSurfaceVariant,
                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(circleColor)
                            .border(
                                width = if (day.isToday || day.status == WeekDayStatus.PLANNED) 2.dp else 1.dp,
                                color = when {
                                    day.isToday -> accent
                                    day.status == WeekDayStatus.PLANNED -> accent
                                    day.status == WeekDayStatus.DONE -> accent
                                    day.status == WeekDayStatus.FAILED -> colors.error
                                    day.status == WeekDayStatus.OVER -> colors.tertiary
                                    else -> colors.outlineVariant
                                },
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (day.isToday || day.status == WeekDayStatus.DONE) FontWeight.Bold else FontWeight.Normal,
                            color = numberColor,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(pillBackground)
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = strings[statusKey],
                            style = MaterialTheme.typography.labelSmall,
                            color = pillContent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CycleCard(
    data: AppData,
    unit: WeightUnit,
    strings: AppStrings,
    now: Long,
    modifier: Modifier = Modifier,
) {
    val cycle = data.cycle ?: return
    val progress = CycleMath.progress(data, now)
    var expanded by rememberSaveable { mutableStateOf(false) }
    val startDate = formatShortDate(cycle.startedAt, strings.current.locale)
    val remainingText = strings.format(
        "cycle.remaining_format",
        "sessions" to progress.remainingSessions.toString(),
        "days" to progress.remainingDays.toString(),
    )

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
                    text = strings["cycle.block_title"],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings.format(
                        "cycle.sessions_format",
                        "done" to progress.completedSessions.toString(),
                        "total" to progress.targetSessions.toString(),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LinearProgressIndicator(
                    progress = {
                        if (progress.targetSessions == 0) {
                            0f
                        } else {
                            progress.completedSessions.toFloat() / progress.targetSessions
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
                Text(
                    text = "${progress.percent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = remainingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (progress.completedAll) {
                Text(
                    text = strings["cycle.complete"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            ) {
                Text(
                    text = strings.format("cycle.start_date_format", "date" to startDate) +
                        " · " + strings["cycle.goal_toggle"] +
                        if (expanded) " ▴" else " ▾",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            if (expanded) {
                Text(
                    text = strings["cycle.goal_hint"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Exercises.all.forEach { exercise ->
                    val startKg = cycle.startWeightsKg[exercise.id] ?: exercise.defaultWeightKg
                    val goalKg = CycleMath.goalWeightKg(cycle, exercise, unit)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = exercise.displayName(strings),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(0.38f),
                        )
                        Text(
                            text = strings.format(
                                "cycle.goal_format",
                                "start" to WeightMath.format(startKg, unit),
                                "goal" to WeightMath.format(goalKg, unit),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.62f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CycleInfoCard(strings: AppStrings, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = strings["onboarding.cycle_title"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = strings["onboarding.cycle_rest"],
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = strings["onboarding.cycle_two_week"],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = strings["onboarding.cycle_goal"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun cycleActiveSummary(data: AppData, strings: AppStrings, now: Long): String {
    val progress = CycleMath.progress(data, now)
    val remaining = strings.format(
        "cycle.remaining_format",
        "sessions" to progress.remainingSessions.toString(),
        "days" to progress.remainingDays.toString(),
    )
    return strings.format(
        "cycle.active_summary",
        "done" to progress.completedSessions.toString(),
        "total" to progress.targetSessions.toString(),
        "remaining" to remaining,
    )
}

fun cycleSummaryLine(data: AppData, strings: AppStrings, now: Long): String {
    val progress = CycleMath.progress(data, now)
    val sessions = strings.format(
        "cycle.sessions_format",
        "done" to progress.completedSessions.toString(),
        "total" to progress.targetSessions.toString(),
    )
    val week = strings.format(
        "cycle.this_week_format",
        "done" to progress.thisWeekCompleted.toString(),
        "target" to progress.targetThisWeek.toString(),
    )
    return "$sessions · $week"
}
