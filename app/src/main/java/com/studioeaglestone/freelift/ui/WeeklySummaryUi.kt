package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.core.WeekDayStatus
import com.studioeaglestone.freelift.core.WeekSummary
import com.studioeaglestone.freelift.core.WeekSummaryDay
import com.studioeaglestone.freelift.i18n.AppStrings

private val DAY_KEYS = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

@Composable
fun WeeklySummaryCard(
    summary: WeekSummary,
    strings: AppStrings,
    modifier: Modifier = Modifier,
) {
    val dayNames = DAY_KEYS.map { suffix -> strings["week.$suffix"] }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings["week.summary_title"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings.format(
                        "week.summary_progress",
                        "done" to summary.done.toString(),
                        "target" to summary.target.toString(),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                summary.days.forEach { day ->
                    WeeklyDayCell(
                        day = day,
                        weekdayLabel = dayNames[day.weekdayIndex],
                        strings = strings,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyDayCell(
    day: WeekSummaryDay,
    weekdayLabel: String,
    strings: AppStrings,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val statusKey = when (day.status) {
        WeekDayStatus.DONE -> "week.status_done"
        WeekDayStatus.FAILED -> "week.status_failed"
        WeekDayStatus.OVER -> "week.status_over"
        WeekDayStatus.IN_PROGRESS -> "week.status_in_progress"
        WeekDayStatus.PLANNED -> "week.status_planned"
        WeekDayStatus.MISSED -> "week.status_missed"
        WeekDayStatus.REST -> "week.status_rest"
    }
    val circleColor: Color = when (day.status) {
        WeekDayStatus.DONE -> accent
        WeekDayStatus.FAILED -> colors.error
        WeekDayStatus.OVER -> colors.tertiary
        WeekDayStatus.IN_PROGRESS -> colors.primaryContainer
        WeekDayStatus.PLANNED -> colors.surface
        WeekDayStatus.MISSED -> colors.surfaceVariant
        WeekDayStatus.REST -> colors.surfaceVariant
    }
    val numberColor: Color = when (day.status) {
        WeekDayStatus.DONE -> colors.onPrimary
        WeekDayStatus.FAILED -> colors.onError
        WeekDayStatus.OVER -> colors.onTertiary
        WeekDayStatus.IN_PROGRESS -> colors.onPrimaryContainer
        WeekDayStatus.PLANNED -> accent
        WeekDayStatus.MISSED, WeekDayStatus.REST -> colors.onSurfaceVariant
    }
    val pillBackground: Color = when (day.status) {
        WeekDayStatus.DONE -> accent.copy(alpha = 0.14f)
        WeekDayStatus.FAILED -> colors.error.copy(alpha = 0.16f)
        WeekDayStatus.OVER -> colors.tertiary.copy(alpha = 0.18f)
        WeekDayStatus.IN_PROGRESS -> colors.primaryContainer
        WeekDayStatus.PLANNED -> accent.copy(alpha = 0.10f)
        WeekDayStatus.MISSED -> colors.error.copy(alpha = 0.08f)
        WeekDayStatus.REST -> colors.surfaceVariant.copy(alpha = 0.7f)
    }
    val pillContent: Color = when (day.status) {
        WeekDayStatus.DONE -> accent
        WeekDayStatus.FAILED -> colors.error
        WeekDayStatus.OVER -> colors.tertiary
        WeekDayStatus.IN_PROGRESS -> colors.onPrimaryContainer
        WeekDayStatus.PLANNED -> accent
        WeekDayStatus.MISSED -> colors.error
        WeekDayStatus.REST -> colors.onSurfaceVariant
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = weekdayLabel,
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
                textAlign = TextAlign.Center,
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
