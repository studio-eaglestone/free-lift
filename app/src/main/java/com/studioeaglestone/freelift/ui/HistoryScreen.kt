package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutSession
import com.studioeaglestone.freelift.i18n.AppStrings
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: FreeLiftViewModel,
    strings: AppStrings,
    modifier: Modifier = Modifier,
) {
    val history = viewModel.data.history
    val unit = viewModel.settings.unit

    if (history.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = strings["history.empty"],
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        history.forEach { session ->
            SessionCard(session = session, strings = strings, unit = unit)
        }
    }
}

@Composable
private fun SessionCard(
    session: WorkoutSession,
    strings: AppStrings,
    unit: WeightUnit,
) {
    val dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
    val totalDisplay = session.entries.sumOf { entry ->
        WeightMath.displayWeight(entry.weightKg, unit) * entry.completedSets * entry.targetReps
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = session.dayTitle.ifBlank {
                        strings.format(
                            "history.day_format",
                            "day" to if (session.dayIndex % 2 == 0) "A" else "B",
                        )
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = dateFormat.format(Date(session.finishedAt)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            session.entries.forEach { entry ->
                val exerciseName = entry.exerciseNameKey?.let { strings[it] }
                    ?: entry.exerciseName.ifBlank {
                        Exercises.byId(entry.exerciseId)?.nameKey?.let { strings[it] } ?: entry.exerciseId
                    }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = exerciseName,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = strings.format(
                                "history.sets_summary",
                                "sets" to "${entry.completedSets}/${entry.targetSets}",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = WeightMath.format(entry.weightKg, unit),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Text(
                text = "${strings["history.total_volume"]}: ${String.format(Locale.US, "%.0f", totalDisplay)} ${unit.code}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
