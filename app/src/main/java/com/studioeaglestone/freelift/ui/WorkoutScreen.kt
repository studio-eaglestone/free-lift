package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studioeaglestone.freelift.core.Achievement
import com.studioeaglestone.freelift.core.ActiveWorkout
import com.studioeaglestone.freelift.core.CycleMath
import com.studioeaglestone.freelift.core.DEFAULT_PROGRAM_ID
import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.PlateCalculator
import com.studioeaglestone.freelift.core.SessionEntry
import com.studioeaglestone.freelift.core.WarmupCalculator
import com.studioeaglestone.freelift.core.WarmupSet
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutSchedule
import com.studioeaglestone.freelift.core.WorkoutSession
import com.studioeaglestone.freelift.core.dayAnchorMillis
import com.studioeaglestone.freelift.core.targetFor
import com.studioeaglestone.freelift.core.weightFor
import com.studioeaglestone.freelift.data.CelebrationSound
import com.studioeaglestone.freelift.data.FailureMode
import com.studioeaglestone.freelift.data.failureMode
import com.studioeaglestone.freelift.i18n.AppStrings
import java.util.Locale

@Composable
fun WorkoutScreen(
    viewModel: FreeLiftViewModel,
    strings: AppStrings,
    modifier: Modifier = Modifier,
) {
    val data = viewModel.data
    val unit = viewModel.settings.unit
    val active = data.activeWorkout
    val program = viewModel.program(data.activeProgramId, strings.current.locale)
        ?: viewModel.activeProgram(strings.current.locale)
    val dayIndex = active?.dayIndex ?: data.nextDayIndex
    val dayTitle = program.dayTitle(dayIndex)
    val exercises = viewModel.displayExercises(program, dayIndex)
    val deloadActive = viewModel.isDeloadActive()
    val showCycle = data.activeProgramId == DEFAULT_PROGRAM_ID
    val showStarterCycle = showCycle && !viewModel.settings.periodicDeloadEnabled
    val failureDeloadActive = viewModel.settings.failureMode() == FailureMode.REPEAT_DELOAD

    var plateExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var showFinishConfirm by rememberSaveable { mutableStateOf(false) }
    var showCancelConfirm by rememberSaveable { mutableStateOf(false) }
    var showEarlyDeloadConfirm by rememberSaveable { mutableStateOf(false) }

    val allSetsDone = active != null && exercises.all { exercise ->
        (active.completedSets[exercise.id] ?: 0) >= exercise.sets
    }
    val now = System.currentTimeMillis()
    val todayStart = CycleMath.startOfDayMillis(now)
    val finishedToday = data.history.any { session -> session.dayAnchorMillis() >= todayStart }
    val nextDate = WorkoutSchedule.nextDate(data, now)
    val nextDateLabel = if (nextDate == todayStart) {
        strings["workout.today_label"]
    } else {
        formatDateWithWeekday(nextDate, strings.current.locale)
    }
    val daysUntilNext = WorkoutSchedule.daysUntil(todayStart, nextDate)
    val nextSubline: String? = when {
        active != null -> null
        finishedToday -> {
            if (daysUntilNext <= 1) {
                strings["workout.after_done_tomorrow"]
            } else {
                strings.format("workout.after_done_days", "days" to daysUntilNext.toString())
            }
        }
        nextDate > todayStart -> {
            if (daysUntilNext <= 1) {
                strings["workout.rest_today_tomorrow"]
            } else {
                strings.format("workout.rest_today_days", "days" to daysUntilNext.toString())
            }
        }
        else -> null
    }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = if (viewModel.restRemainingSeconds != null) 88.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (active == null) {
                WeekStrip(data = data, strings = strings, now = now)
                if (showStarterCycle) {
                    CycleCard(
                        data = data,
                        unit = unit,
                        strings = strings,
                        now = now,
                        showWeekDaysLeft = viewModel.settings.periodicDeloadEnabled,
                    )
                }
            } else {
                WeekStrip(data = data, strings = strings, now = now, compact = true)
            }

            val periodizationDeloadSets = maxDeloadSetsFor(
                program.days.flatMap { it.exercises }.maxOfOrNull { it.sets } ?: 5,
            )
            PeriodizationCard(
                data = data,
                settings = viewModel.settings,
                strings = strings,
                now = now,
                activeWorkout = active != null,
                deloadSets = periodizationDeloadSets,
                onStartEarly = { showEarlyDeloadConfirm = true },
            )

            if (active == null) {
                Text(
                    text = strings["workout.next"],
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings["workout.in_progress"],
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { showCancelConfirm = true }) {
                        Text(
                            text = strings["workout.cancel"],
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            Text(
                text = if (active == null) {
                    strings.format(
                        "workout.next_date",
                        "date" to nextDateLabel,
                        "day" to dayTitle,
                    )
                } else {
                    dayTitle
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            nextSubline?.let { subline ->
                Text(
                    text = subline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (active != null && showStarterCycle) {
                Text(
                    text = cycleActiveSummary(data, strings, now),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (active == null) {
                exercises.forEach { exercise ->
                    PreviewExerciseCard(
                        exercise = exercise,
                        weightKg = viewModel.workingWeightKg(exercise),
                        targetValue = data.targetFor(exercise),
                        failureCount = if (exercise.type == ExerciseType.WEIGHT_REPS && failureDeloadActive) {
                            data.progress[exercise.id]?.consecutiveFailures ?: 0
                        } else {
                            0
                        },
                        unit = unit,
                        strings = strings,
                    )
                }
                Button(
                    onClick = viewModel::startWorkout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Text(strings["workout.start"])
                }
            } else {
                val currentExercise = exercises.firstOrNull { exercise ->
                    (active.completedSets[exercise.id] ?: 0) < exercise.sets
                }

                exercises.forEach { exercise ->
                    ExerciseCard(
                        exercise = exercise,
                        activeWorkout = active,
                        weightKg = viewModel.workingWeightKg(exercise),
                        targetValue = data.targetFor(exercise),
                        failureCount = if (exercise.type == ExerciseType.WEIGHT_REPS && failureDeloadActive) {
                            data.progress[exercise.id]?.consecutiveFailures ?: 0
                        } else {
                            0
                        },
                        isCurrent = exercise.id == currentExercise?.id,
                        unit = unit,
                        strings = strings,
                        onCompleteSet = { viewModel.completeSet(exercise.id) },
                        onCompleteWarmup = { viewModel.completeWarmupSet(exercise.id) },
                        onToggleFailed = { viewModel.toggleFailed(exercise.id) },
                        onAdjustWeight = { direction -> viewModel.adjustWeight(exercise.id, direction) },
                        warmupEnabled = viewModel.settings.warmupEnabled,
                        weightAdjustEnabled = !deloadActive,
                        onOpenPlate = { plateExerciseId = exercise.id },
                    )
                }

                if (allSetsDone) {
                    Text(
                        text = strings["workout.all_done"],
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Button(
                    onClick = {
                        if (allSetsDone) viewModel.finishWorkout() else showFinishConfirm = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Text(strings["workout.finish"])
                }
            }
        }

        viewModel.restRemainingSeconds?.let { seconds ->
            RestTimerBar(
                seconds = seconds,
                afterFailed = viewModel.restAfterFailed,
                strings = strings,
                onSubtract = { viewModel.addRestTime(-15) },
                onAdd = { viewModel.addRestTime(15) },
                onSkip = viewModel::skipRest,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    plateExerciseId?.let { id ->
        val exercise = program.allExercises().firstOrNull { it.id == id } ?: return@let
        val weightKg = viewModel.workingWeightKg(exercise)
        AlertDialog(
            onDismissRequest = { plateExerciseId = null },
            title = { Text("${strings["workout.plate_calculator"]} · ${exercise.displayName(strings)}") },
            text = {
                val result = PlateCalculator.calculate(weightKg, unit)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        strings.format(
                            "workout.plate_bar",
                            "weight" to WeightMath.format(result.barKg, unit),
                        ),
                    )
                    if (result.perSideKg.isEmpty()) {
                        Text(strings["workout.plate_none"])
                    } else {
                        Text(
                            "${strings["workout.plate_per_side"]}: " +
                                result.perSideKg.joinToString(" + ") {
                                    WeightMath.formatValue(it, unit)
                                } +
                                " ${unit.code}",
                        )
                    }
                    if (WeightMath.toDisplay(result.leftoverKg, unit) > 0.01) {
                        Text(
                            strings.format(
                                "workout.plate_leftover",
                                "weight" to WeightMath.format(result.leftoverKg, unit),
                            ),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { plateExerciseId = null }) {
                    Text(strings["common.close"])
                }
            },
        )
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text(strings["workout.cancel_confirm_title"]) },
            text = { Text(strings["workout.cancel_confirm_message"]) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelConfirm = false
                        viewModel.cancelWorkout()
                    },
                ) {
                    Text(
                        text = strings["workout.cancel_confirm_action"],
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text(strings["workout.cancel_confirm_keep"])
                }
            },
        )
    }

    if (showFinishConfirm) {
        AlertDialog(
            onDismissRequest = { showFinishConfirm = false },
            title = { Text(strings["workout.finish_confirm_title"]) },
            text = { Text(strings["workout.finish_incomplete"]) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFinishConfirm = false
                        viewModel.finishWorkout()
                    },
                ) {
                    Text(strings["workout.finish"])
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishConfirm = false }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }

    if (showEarlyDeloadConfirm) {
        val load = com.studioeaglestone.freelift.core.PeriodizationCalculator.DELOAD_LOAD_PERCENT
        AlertDialog(
            onDismissRequest = { showEarlyDeloadConfirm = false },
            title = { Text(strings["periodization.start_early_confirm_title"]) },
            text = {
                Text(
                    strings.format(
                        "periodization.start_early_confirm_body",
                        "load" to load.toString(),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEarlyDeloadConfirm = false
                        viewModel.startDeloadEarly()
                    },
                ) {
                    Text(strings["periodization.start_early_action"])
                }
            },
            dismissButton = {
                TextButton(onClick = { showEarlyDeloadConfirm = false }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }
}

@Composable
private fun PreviewExerciseCard(
    exercise: Exercise,
    weightKg: Double,
    targetValue: Int,
    failureCount: Int,
    unit: WeightUnit,
    strings: AppStrings,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise.displayName(strings),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = exerciseSetsLabel(exercise, targetValue, strings),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (failureCount > 0) {
                    Text(
                        text = failureHint(failureCount, strings),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Text(
                text = if (exercise.type == ExerciseType.WEIGHT_REPS) {
                    WeightMath.format(weightKg, unit)
                } else {
                    exerciseTypeLabel(exercise.type, strings).orEmpty()
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ExerciseCard(
    exercise: Exercise,
    activeWorkout: ActiveWorkout,
    weightKg: Double,
    targetValue: Int,
    failureCount: Int,
    isCurrent: Boolean,
    unit: WeightUnit,
    strings: AppStrings,
    onCompleteSet: () -> Unit,
    onCompleteWarmup: () -> Unit,
    onToggleFailed: () -> Unit,
    onAdjustWeight: (Int) -> Unit,
    warmupEnabled: Boolean,
    weightAdjustEnabled: Boolean = true,
    onOpenPlate: () -> Unit,
) {
    val completedSets = activeWorkout.completedSets[exercise.id] ?: 0
    val failed = exercise.id in activeWorkout.failedExercises

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ),
        border = if (isCurrent) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.displayName(strings),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = exerciseSetsLabel(exercise, targetValue, strings),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (failureCount > 0) {
                        Text(
                            text = failureHint(failureCount, strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Text(
                    text = strings.format(
                        "workout.set_progress",
                        "done" to completedSets.toString(),
                        "total" to exercise.sets.toString(),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (warmupEnabled && exercise.type == ExerciseType.WEIGHT_REPS) {
                val warmups = WarmupCalculator.calculate(weightKg, unit, exercise.id)
                val completedWarmups = activeWorkout.completedWarmupSets[exercise.id] ?: 0
                if (warmups.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings["workout.warmup_title"],
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        warmups.forEachIndexed { index, set ->
                            WarmupRow(
                                index = index,
                                set = set,
                                done = index < completedWarmups,
                                current = isCurrent && index == completedWarmups,
                                enabled = isCurrent && index == completedWarmups,
                                unit = unit,
                                strings = strings,
                                onClick = onCompleteWarmup,
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(exercise.sets) { index ->
                    val done = index < completedSets
                    val current = isCurrent && index == completedSets
                    SetCircle(
                        index = index,
                        done = done,
                        current = current,
                        onClick = onCompleteSet,
                    )
                }
            }

            if (exercise.type == ExerciseType.WEIGHT_REPS) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SquareButton(label = "−", enabled = isCurrent && weightAdjustEnabled, onClick = { onAdjustWeight(-1) })
                    Text(
                        text = WeightMath.format(weightKg, unit),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    SquareButton(label = "+", enabled = isCurrent && weightAdjustEnabled, onClick = { onAdjustWeight(1) })
                }
            }

            if (failed) {
                Text(
                    text = strings["workout.failed_marked"],
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (isCurrent) {
                if (completedSets < exercise.sets) {
                    Button(
                        onClick = onCompleteSet,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        Text(strings["workout.complete_set"])
                    }
                }
                OutlinedButton(
                    onClick = onToggleFailed,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings[if (failed) "workout.clear_failed" else "workout.failed_set"])
                }
                if (exercise.type == ExerciseType.WEIGHT_REPS) {
                    OutlinedButton(
                        onClick = onOpenPlate,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(strings["workout.plate_calculator"])
                    }
                }
            }
        }
    }
}

@Composable
private fun WarmupRow(
    index: Int,
    set: WarmupSet,
    done: Boolean,
    current: Boolean,
    enabled: Boolean,
    unit: WeightUnit,
    strings: AppStrings,
    onClick: () -> Unit,
) {
    val weightText = WeightMath.format(set.weightKg, unit)
    val label = "$weightText × ${set.reps}"
    val a11y = if (done) {
        strings.format("workout.warmup_done_a11y", "index" to (index + 1).toString())
    } else {
        strings.format(
            "workout.warmup_a11y",
            "index" to (index + 1).toString(),
            "weight" to weightText,
            "reps" to set.reps.toString(),
        )
    }
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (current) 1.5.dp else 1.dp,
            color = when {
                current -> accent
                done -> accent.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = a11y },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (done) accent.copy(alpha = 0.25f) else accent,
                contentColor = if (done) accent else MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "W",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                color = if (done) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = if (done) accent else MaterialTheme.colorScheme.surface,
                contentColor = if (done) MaterialTheme.colorScheme.onPrimary else accent,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (done || current) accent else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (done) "✓" else "",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SetCircle(
    index: Int,
    done: Boolean,
    current: Boolean,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        enabled = current,
        shape = CircleShape,
        color = if (done) accent else MaterialTheme.colorScheme.surface,
        contentColor = when {
            done -> MaterialTheme.colorScheme.onPrimary
            current -> accent
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            width = 2.dp,
            color = if (done || current) accent else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = if (done) "✓" else "${index + 1}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SquareButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(48.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun RestTimerBar(
    seconds: Int,
    afterFailed: Boolean,
    strings: AppStrings,
    onSubtract: () -> Unit,
    onAdd: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings[if (afterFailed) "workout.rest_after_failed" else "workout.rest_remaining"],
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = formatRestTime(seconds),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            TextButton(onClick = onSubtract) { Text(strings["workout.rest_sub"]) }
            TextButton(onClick = onAdd) { Text(strings["workout.rest_add"]) }
            TextButton(onClick = onSkip) { Text(strings["workout.rest_skip"]) }
        }
    }
}

@Composable
fun WorkoutSummaryDialog(
    session: WorkoutSession,
    strings: AppStrings,
    unit: WeightUnit,
    nextDayTitle: String = "",
    cycleLine: String? = null,
    periodizationLine: String? = null,
    recoveryWeek: Boolean = false,
    celebrationEnabled: Boolean = true,
    newAchievements: List<Achievement> = emptyList(),
    failureCounts: Map<String, Int> = emptyMap(),
    onDismiss: () -> Unit,
) {
    var celebrationVisible by remember(session.finishedAt) { mutableStateOf(true) }
    val context = LocalContext.current
    LaunchedEffect(session.finishedAt, celebrationEnabled) {
        if (celebrationEnabled) {
            CelebrationSound.play(context)
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
            CelebrationOverlay(
                visible = celebrationVisible,
                enabled = celebrationEnabled,
                onFinished = { celebrationVisible = false },
                modifier = Modifier.fillMaxSize(),
            )
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp, vertical = 32.dp)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = strings["workout.summary_title"],
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    session.entries.forEach { entry ->
                        SummaryEntryRow(
                            entry = entry,
                            strings = strings,
                            unit = unit,
                            failureCount = failureCounts[entry.exerciseId] ?: 0,
                            recoveryWeek = recoveryWeek,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.format(
                            "workout.summary_next_day",
                            "day" to nextDayTitle.ifBlank {
                                if (session.dayIndex % 2 == 0) "B" else "A"
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (cycleLine != null) {
                        Text(
                            text = cycleLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (periodizationLine != null) {
                        Text(
                            text = periodizationLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (newAchievements.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.format(
                                "workout.summary_new_badges",
                                "count" to newAchievements.size.toString(),
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        newAchievements.forEach { achievement ->
                            Text(
                                text = "· ${strings[achievement.titleKey]}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(strings["common.done"])
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryEntryRow(
    entry: SessionEntry,
    strings: AppStrings,
    unit: WeightUnit,
    failureCount: Int = 0,
    recoveryWeek: Boolean = false,
) {
    val exerciseName = entry.displayName(strings)
    val failedIncreased = entry.failed && !recoveryWeek &&
        entry.exerciseType == ExerciseType.WEIGHT_REPS && entry.nextWeightKg > entry.weightKg
    val statusKey = when {
        recoveryWeek -> "workout.summary_recovery"
        entry.deloaded -> "workout.summary_deloaded"
        failedIncreased -> "workout.summary_failed_increased"
        entry.exerciseType != ExerciseType.WEIGHT_REPS && !entry.failed -> "history.record_success"
        entry.failed -> "workout.summary_failed"
        else -> "workout.summary_increased"
    }
    val statusColor = when {
        entry.deloaded -> MaterialTheme.colorScheme.error
        failedIncreased -> MaterialTheme.colorScheme.primary
        entry.failed -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = exerciseName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = strings[statusKey],
                style = MaterialTheme.typography.labelLarge,
                color = statusColor,
            )
        }
        Text(
            text = if (entry.exerciseType == ExerciseType.WEIGHT_REPS) {
                strings.format(
                    "workout.next_weight",
                    "weight" to WeightMath.format(entry.nextWeightKg, unit),
                )
            } else {
                strings.format(
                    "workout.next_target",
                    "target" to targetValueLabel(
                        entry.exerciseType,
                        entry.nextTargetValue ?: entry.targetReps,
                        strings,
                    ),
                )
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (entry.failed && !entry.deloaded && !recoveryWeek && failureCount > 0) {
            Text(
                text = failureHint(failureCount, strings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

internal fun formatRestTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", safe / 60, safe % 60)
}
