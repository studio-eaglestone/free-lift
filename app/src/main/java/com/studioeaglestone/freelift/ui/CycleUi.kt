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
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.i18n.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DAY_KEY_SUFFIXES = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

@Composable
fun WeekStrip(
    data: AppData,
    strings: AppStrings,
    now: Long,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val progress = CycleMath.progress(data, now)
    val days = CycleMath.weekDays(data, now)
    val dayNames = DAY_KEY_SUFFIXES.map { suffix -> strings["week.$suffix"] }
    val summary = buildString {
        append(
            strings.format(
                "week.summary_a11y",
                "done" to progress.thisWeekCompleted.toString(),
                "target" to progress.targetThisWeek.toString(),
            ),
        )
        days.forEach { day ->
            val dayName = dayNames[day.dayIndex]
            val stateKey = when {
                day.inProgress -> "week.day_in_progress_a11y"
                day.done -> "week.day_done_a11y"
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
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!compact) {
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
                        "cycle.this_week_format",
                        "done" to progress.thisWeekCompleted.toString(),
                        "target" to progress.targetThisWeek.toString(),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            days.forEach { day ->
                val circleSize = if (compact) 26.dp else 34.dp
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = dayNames[day.dayIndex],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day.isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                    )
                    Box(
                        modifier = Modifier
                            .size(circleSize)
                            .clip(CircleShape)
                            .background(
                                if (day.done) accent else MaterialTheme.colorScheme.surface,
                            )
                            .border(
                                width = if (day.isToday) 2.dp else 1.dp,
                                color = when {
                                    day.isToday -> accent
                                    day.done -> accent
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = if (compact) {
                                MaterialTheme.typography.labelSmall
                            } else {
                                MaterialTheme.typography.labelLarge
                            },
                            fontWeight = if (day.done || day.isToday) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                day.done -> MaterialTheme.colorScheme.onPrimary
                                day.isToday -> accent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (!compact) {
                        Box(
                            modifier = Modifier.height(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (day.inProgress) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                )
                            } else if (day.done) {
                                Text(
                                    text = "✓",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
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
    val weekText = strings.format(
        "cycle.this_week_format",
        "done" to progress.thisWeekCompleted.toString(),
        "target" to progress.targetThisWeek.toString(),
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
                text = "$weekText · $remainingText",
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

internal fun formatShortDate(millis: Long, localeCode: String): String {
    val pattern = when (localeCode) {
        "ko" -> "M월 d일"
        "vi" -> "d/M"
        else -> "MMM d"
    }
    return SimpleDateFormat(pattern, localeFor(localeCode)).format(Date(millis))
}

internal fun formatDateWithWeekday(millis: Long, localeCode: String): String {
    val pattern = when (localeCode) {
        "ko" -> "M월 d일 (E)"
        "vi" -> "EEE, d/M"
        else -> "EEE, MMM d"
    }
    return SimpleDateFormat(pattern, localeFor(localeCode)).format(Date(millis))
}

internal fun localeFor(localeCode: String): Locale = when (localeCode) {
    "ko" -> Locale.KOREAN
    "vi" -> Locale.forLanguageTag("vi")
    else -> Locale.ENGLISH
}
