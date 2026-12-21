package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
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
import com.studioeaglestone.freelift.core.DeloadPhase
import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.HistoryStats
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.SessionBonus
import com.studioeaglestone.freelift.core.SessionEntry
import com.studioeaglestone.freelift.core.WarmupCalculator
import com.studioeaglestone.freelift.core.WarmupSet
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutEngine
import com.studioeaglestone.freelift.core.WorkoutInsights
import com.studioeaglestone.freelift.core.WorkoutOutcome
import com.studioeaglestone.freelift.core.WorkoutSchedule
import com.studioeaglestone.freelift.core.WorkoutSession
import com.studioeaglestone.freelift.core.dayAnchorMillis
import com.studioeaglestone.freelift.core.isBaseRoadmapProgram
import com.studioeaglestone.freelift.core.isRoadmapProgram
import com.studioeaglestone.freelift.core.RoadmapStage
import com.studioeaglestone.freelift.core.targetFor
import com.studioeaglestone.freelift.core.weightFor
import com.studioeaglestone.freelift.data.CelebrationSound
import com.studioeaglestone.freelift.data.FailureMode
import com.studioeaglestone.freelift.data.cycleWeeksFor
import com.studioeaglestone.freelift.data.failureMode
import com.studioeaglestone.freelift.i18n.AppStrings
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(
    viewModel: FreeLiftViewModel,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    onOpenPrograms: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val data = viewModel.data
    val unit = viewModel.settings.unit
    val barWeightKg = viewModel.equipmentBarKg(unit)
    val active = data.activeWorkout
    val program = viewModel.program(data.activeProgramId, strings.current.locale)
        ?: viewModel.activeProgram(strings.current.locale)
    val dayIndex = active?.dayIndex ?: data.nextDayIndex
    val dayTitle = program.dayTitle(dayIndex)
    val exercises = viewModel.displayExercises(program, dayIndex)
    val deloadActive = viewModel.isDeloadActive()
    val isRoadmap = isRoadmapProgram(data.activeProgramId, data.customProgramOrigins)
    val failureDeloadActive = viewModel.settings.failureMode() == FailureMode.REPEAT_DELOAD
    val failureIncreases = viewModel.settings.failureMode() == FailureMode.INCREASE

    var plateExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnPlateExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var equipmentReturnToPlate by rememberSaveable { mutableStateOf(false) }
    var showEquipmentEditor by rememberSaveable { mutableStateOf(false) }
    var showFinishConfirm by rememberSaveable { mutableStateOf(false) }
    var showCancelConfirm by rememberSaveable { mutableStateOf(false) }
    var showEarlyDeloadConfirm by rememberSaveable { mutableStateOf(false) }
    var showLevelDetail by rememberSaveable { mutableStateOf(false) }
    var repsDialogExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var repsDialogSetIndex by rememberSaveable { mutableStateOf(-1) }
    var pendingRepsKey by rememberSaveable { mutableStateOf("") }
    var pendingRepsValue by rememberSaveable { mutableStateOf(0) }
    var expandedDoneId by rememberSaveable { mutableStateOf("") }
    val scrollState = rememberScrollState()
    val exerciseTops = remember { mutableStateMapOf<String, Int>() }
    val scrollTopPaddingPx = with(LocalDensity.current) { 8.dp.roundToPx() }

    val allSetsDone = active != null && !WorkoutInsights.hasRemainingSets(exercises, active)
    val progress = active?.let { WorkoutInsights.setProgress(exercises, it) }
    val currentExercise = active?.let { workout ->
        exercises.firstOrNull { exercise ->
            (workout.completedSets[exercise.id] ?: 0) < workout.totalSets(exercise)
        }
    }
    val currentExerciseId = currentExercise?.id
    LaunchedEffect(active?.startedAt, currentExerciseId) {
        expandedDoneId = ""
        val id = currentExerciseId ?: return@LaunchedEffect
        if (active == null) return@LaunchedEffect
        var target = exerciseTops[id]
        var attempts = 0
        while (target == null && attempts < 8) {
            withFrameNanos { }
            target = exerciseTops[id]
            attempts++
        }
        target ?: return@LaunchedEffect
        // Wait for completed cards to collapse so the target position is final.
        repeat(2) { withFrameNanos { } }
        val settled = exerciseTops[id] ?: target
        val targetScroll = if (exercises.firstOrNull()?.id == id) {
            0
        } else {
            (settled - scrollTopPaddingPx).coerceAtLeast(0)
        }
        scrollState.animateScrollTo(targetScroll)
    }
    val currentSetKey = currentExercise?.let { exercise ->
        "${exercise.id}#${active.startedAt}#${active.completedSets[exercise.id] ?: 0}"
    }
    val currentTargetValue = currentExercise?.let { data.targetFor(it) } ?: 0
    val currentPendingValue = if (currentSetKey != null && pendingRepsKey == currentSetKey && pendingRepsValue > 0) {
        pendingRepsValue.coerceIn(1, WorkoutEngine.MAX_SET_VALUE)
    } else {
        currentTargetValue
    }
    val restTarget = active?.let { workout ->
        WorkoutInsights.nextRestTarget(
            exercises = exercises,
            active = workout,
            warmupEnabled = viewModel.settings.warmupEnabled,
            unit = unit,
            weightFor = { exercise -> viewModel.workingWeightKg(exercise) },
            targetFor = { exercise -> data.targetFor(exercise) },
            barWeightKg = barWeightKg,
        )
    }
    val restSeconds = viewModel.restRemainingSeconds
    val showRestPanel = active != null && restSeconds != null && !allSetsDone && restTarget != null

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
    val lastFinished = data.history.maxByOrNull { it.finishedAt }
    val showOverdueHint = active == null &&
        lastFinished != null &&
        WorkoutSchedule.daysUntil(lastFinished.dayAnchorMillis(), now) >= 7
    val lastResultLines = exercises.associate { exercise ->
        exercise.id to WorkoutInsights.lastNormalEntry(data.history, exercise.id)
            ?.let { entry -> lastResultLine(entry, strings, unit) }
    }
    val periodizationDeloadSets = maxDeloadSetsFor(
        program.days.flatMap { it.exercises }.maxOfOrNull { it.sets } ?: 5,
    )
    val periodizationStatus = if (viewModel.settings.periodicDeloadEnabled) {
        PeriodizationCalculator.status(
            data = data,
            periodicDeloadEnabled = true,
            trainingWeeks = viewModel.settings.cycleWeeksFor(data.activeProgramId),
            deloadWeeks = viewModel.settings.deloadWeeks,
        )
    } else {
        null
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (active == null) {
                WeekStrip(data = data, program = program, strings = strings, now = now)
                periodizationStatus?.let { status ->
                    val planLine = when (status.phase) {
                        DeloadPhase.TRAINING -> {
                            val remaining = status.trainingRemaining
                            val weekly = data.schedule.weeklyTarget().coerceAtLeast(1)
                            val key = if (remaining in 1..weekly) {
                                "periodization.week_plan_next"
                            } else {
                                "periodization.week_plan_training"
                            }
                            strings.format(key, "remaining" to remaining.toString())
                        }
                        DeloadPhase.DELOAD -> strings.format(
                            "periodization.week_plan_deload",
                            "load" to PeriodizationCalculator.DELOAD_LOAD_PERCENT.toString(),
                        )
                        DeloadPhase.COMPLETE -> strings["periodization.week_plan_complete"]
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = planLine,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                val level = viewModel.strengthLevel()
                GuideCard(
                    level = level,
                    strings = strings,
                    onOpenLevel = {
                        if (viewModel.data.profile == null) onOpenSettings() else showLevelDetail = true
                    },
                )

                Text(
                    text = if (nextDate == todayStart) strings["workout.today_title"] else strings["workout.next"],
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = strings.format(
                        "workout.next_date",
                        "date" to nextDateLabel,
                        "day" to dayTitle,
                    ),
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
                if (showOverdueHint) {
                    val load = PeriodizationCalculator.DELOAD_LOAD_PERCENT
                    Text(
                        text = strings.format("periodization.overdue_hint", "load" to load.toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                exercises.forEach { exercise ->
                    PreviewExerciseCard(
                        exercise = exercise,
                        weightKg = viewModel.workingWeightKg(exercise),
                        targetValue = data.targetFor(exercise),
                        lastResultText = lastResultLines[exercise.id],
                        failureCount = if (exercise.type == ExerciseType.WEIGHT_REPS && failureDeloadActive) {
                            data.progress[exercise.id]?.consecutiveFailures ?: 0
                        } else {
                            0
                        },
                        unit = unit,
                        strings = strings,
                    )
                }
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
                val setsDone = strings.format(
                    "workout.sets_done",
                    "done" to (progress?.done ?: 0).toString(),
                    "total" to (progress?.total ?: 0).toString(),
                )
                Text(
                    text = if (dayTitle.isBlank()) setsDone else "$dayTitle · $setsDone",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                exercises.forEach { exercise ->
                    val isCurrent = exercise.id == currentExercise?.id
                    val weightKg = viewModel.workingWeightKg(exercise)
                    val goalText = if (isCurrent) {
                        WorkoutInsights.goalRemainingKg(data.goalWeightsKg[exercise.id], weightKg)?.let { remaining ->
                            strings.format(
                                "workout.goal_remaining",
                                "goal" to WeightMath.format(data.goalWeightsKg.getValue(exercise.id), unit),
                                "remaining" to WeightMath.formatPrecise(remaining, unit),
                            )
                        }
                    } else {
                        null
                    }
                    val completedSets = active.completedSets[exercise.id] ?: 0
                    val totalSets = active.totalSets(exercise)
                    val isDone = completedSets >= totalSets
                    val collapsed = isDone && !isCurrent && expandedDoneId != exercise.id
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coordinates ->
                                val top = coordinates.positionInParent().y.roundToInt()
                                if (exerciseTops[exercise.id] != top) {
                                    exerciseTops[exercise.id] = top
                                }
                            },
                    ) {
                    ExerciseCard(
                        exercise = exercise,
                        activeWorkout = active,
                        weightKg = weightKg,
                        targetValue = data.targetFor(exercise),
                        failureCount = if (exercise.type == ExerciseType.WEIGHT_REPS && failureDeloadActive) {
                            data.progress[exercise.id]?.consecutiveFailures ?: 0
                        } else {
                            0
                        },
                        isCurrent = isCurrent,
                        collapsed = collapsed,
                        onToggleCollapsed = {
                            expandedDoneId = if (expandedDoneId == exercise.id) "" else exercise.id
                        },
                        unit = unit,
                        strings = strings,
                        lastResultText = if (isCurrent) lastResultLines[exercise.id] else null,
                        goalText = goalText,
                        pendingValue = if (isCurrent) currentPendingValue else data.targetFor(exercise),
                        increasesOnFailure = failureIncreases,
                        onAdjustPendingReps = { direction ->
                            val key = "${exercise.id}#${active.startedAt}#${active.completedSets[exercise.id] ?: 0}"
                            val target = data.targetFor(exercise)
                            val base = if (pendingRepsKey == key && pendingRepsValue > 0) {
                                pendingRepsValue
                            } else {
                                target
                            }
                            val step = if (exercise.type == ExerciseType.TIME) 5 else 1
                            pendingRepsKey = key
                            pendingRepsValue = (base + direction * step).coerceIn(1, WorkoutEngine.MAX_SET_VALUE)
                        },
                        onCompleteSet = { viewModel.completeSet(exercise.id, currentPendingValue) },
                        onEditSetReps = { index ->
                            repsDialogExerciseId = exercise.id
                            repsDialogSetIndex = index
                        },
                        onAddExtraSet = { viewModel.addExtraSet(exercise.id) },
                        onRemoveExtraSet = { viewModel.removeExtraSet(exercise.id) },
                        onCompleteWarmup = { viewModel.completeWarmupSet(exercise.id) },
                        onToggleFailed = { viewModel.toggleFailed(exercise.id) },
                        onAdjustWeight = { direction -> viewModel.adjustWeight(exercise.id, direction) },
                        warmupEnabled = viewModel.settings.warmupEnabled,
                        barWeightKg = barWeightKg,
                        weightAdjustEnabled = !deloadActive,
                        onOpenPlate = { plateExerciseId = exercise.id },
                    )
                    }
                }

                if (!allSetsDone) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        TextButton(
                            onClick = { showFinishConfirm = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = strings["workout.finish_early"],
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (showRestPanel) {
            RestPanel(
                seconds = restSeconds,
                afterFailed = viewModel.restAfterFailed,
                target = restTarget,
                unit = unit,
                strings = strings,
                onSubtract = { viewModel.addRestTime(-15) },
                onAdd = { viewModel.addRestTime(15) },
                onSkip = viewModel::skipRest,
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when {
                            active == null -> {
                                Button(
                                    onClick = viewModel::startWorkout,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp),
                                ) {
                                    Text(strings["workout.start"])
                                }
                            }
                            allSetsDone -> {
                                Text(
                                    text = strings["workout.all_done"],
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Button(
                                    onClick = viewModel::finishWorkout,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp),
                                ) {
                                    Text(strings["workout.finish"])
                                }
                            }
                            currentExercise != null -> {
                                Text(
                                    text = actionContext(
                                        exercise = currentExercise,
                                        activeWorkout = active,
                                        weightKg = viewModel.workingWeightKg(currentExercise),
                                        targetValue = currentPendingValue,
                                        unit = unit,
                                        strings = strings,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = { viewModel.completeSet(currentExercise.id, currentPendingValue) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp),
                                ) {
                                    Text(
                                        strings.format(
                                            if (currentExercise.type == ExerciseType.TIME) {
                                                "workout.complete_set_with_seconds"
                                            } else {
                                                "workout.complete_set_with_reps"
                                            },
                                            "value" to currentPendingValue.toString(),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    plateExerciseId?.let { id ->
        val exercise = program.allExercises().firstOrNull { it.id == id } ?: return@let
        PlateCalculatorSheet(
            exerciseName = exercise.displayName(strings),
            workingWeightKg = viewModel.workingWeightKg(exercise),
            unit = unit,
            profile = viewModel.equipmentProfile(unit),
            strings = strings,
            onSetBarWeight = { weight -> viewModel.setBarWeight(unit, weight) },
            onEditEquipment = {
                returnPlateExerciseId = id
                equipmentReturnToPlate = true
                plateExerciseId = null
                showEquipmentEditor = true
            },
            onDismiss = { plateExerciseId = null },
        )
    }

    if (showEquipmentEditor) {
        EquipmentEditorDialog(
            unit = unit,
            profile = viewModel.equipmentProfile(unit),
            strings = strings,
            onSetBarWeight = { weight -> viewModel.setBarWeight(unit, weight) },
            onSetPlatePairs = { weight, pairs -> viewModel.setPlatePairs(unit, weight, pairs) },
            onAddPlate = { weight, pairs -> viewModel.addPlateSize(unit, weight, pairs) },
            onRemovePlate = { weight -> viewModel.removePlateSize(unit, weight) },
            onReset = { viewModel.resetEquipment(unit) },
            onDismiss = {
                showEquipmentEditor = false
                if (equipmentReturnToPlate) {
                    equipmentReturnToPlate = false
                    plateExerciseId = returnPlateExerciseId
                    returnPlateExerciseId = null
                }
            },
        )
    }

    repsDialogExerciseId?.let { id ->
        val exercise = program.allExercises().firstOrNull { it.id == id }
        if (exercise != null) {
            val activeNow = data.activeWorkout
            val target = data.targetFor(exercise)
            val isEdit = repsDialogSetIndex >= 0
            val completed = activeNow?.completedSets?.get(id) ?: 0
            val setNumber = if (isEdit) repsDialogSetIndex + 1 else completed + 1
            val initial = if (isEdit) {
                activeNow?.completedReps?.get(id)?.getOrNull(repsDialogSetIndex) ?: target
            } else {
                target
            }
            RepsInputDialog(
                title = strings.format(
                    if (exercise.type == ExerciseType.TIME) "workout.time_dialog_title" else "workout.reps_dialog_title",
                    "set" to setNumber.toString(),
                ),
                initial = initial,
                target = target,
                isTime = exercise.type == ExerciseType.TIME,
                isEdit = isEdit,
                canDelete = isEdit && repsDialogSetIndex >= exercise.sets,
                increasesOnFailure = failureIncreases,
                strings = strings,
                onConfirm = { value ->
                    if (isEdit) {
                        viewModel.setCompletedReps(id, repsDialogSetIndex, value)
                    } else {
                        viewModel.completeSet(id, value)
                    }
                    repsDialogExerciseId = null
                },
                onDelete = {
                    viewModel.removeCompletedExtraSet(id, repsDialogSetIndex)
                    repsDialogExerciseId = null
                },
                onDismiss = { repsDialogExerciseId = null },
            )
        }
    }

    if (showLevelDetail) {
        LevelDetailDialog(
            level = viewModel.strengthLevel(),
            profile = viewModel.data.profile,
            unit = unit,
            strings = strings,
            onDismiss = { showLevelDetail = false },
            onEditProfile = {
                showLevelDetail = false
                onOpenSettings()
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
            text = {
                Text(
                    strings[
                        if (failureIncreases) {
                            "workout.finish_incomplete_increase"
                        } else {
                            "workout.finish_incomplete"
                        }
                    ],
                )
            },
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
        val status = periodizationStatus
        if (status != null) {
            val load = PeriodizationCalculator.DELOAD_LOAD_PERCENT
            AlertDialog(
                onDismissRequest = { showEarlyDeloadConfirm = false },
                title = { Text(strings["periodization.start_early_confirm_title"]) },
                text = {
                    Text(
                        strings.format(
                            "periodization.start_early_confirm_body",
                            "done" to status.trainingCompleted.toString(),
                            "total" to status.trainingTarget.toString(),
                            "remaining" to status.trainingRemaining.toString(),
                            "deloadTotal" to status.deloadTarget.toString(),
                            "load" to load.toString(),
                            "sets" to periodizationDeloadSets.toString(),
                            "next" to (status.blockNumber + 1).toString(),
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
                        Text(strings["periodization.keep_training"])
                    }
                },
            )
        }
    }
}

private fun lastResultLine(entry: SessionEntry, strings: AppStrings, unit: WeightUnit): String? {
    val done = entry.completedSets.toString()
    val total = entry.targetSets.toString()
    return when (entry.exerciseType) {
        ExerciseType.WEIGHT_REPS -> strings.format(
            "workout.last_result_weight",
            "weight" to WeightMath.formatPrecise(entry.weightKg, unit),
            "done" to done,
            "total" to total,
        )
        ExerciseType.REPS -> strings.format(
            "workout.last_result_reps",
            "done" to done,
            "total" to total,
            "reps" to entry.targetReps.toString(),
        )
        ExerciseType.TIME -> strings.format(
            "workout.last_result_time",
            "done" to done,
            "total" to total,
            "seconds" to entry.targetReps.toString(),
        )
    }
}

private fun actionContext(
    exercise: Exercise,
    activeWorkout: ActiveWorkout,
    weightKg: Double,
    targetValue: Int,
    unit: WeightUnit,
    strings: AppStrings,
): String {
    val total = activeWorkout.totalSets(exercise)
    val nextSet = ((activeWorkout.completedSets[exercise.id] ?: 0) + 1).coerceAtMost(total)
    return if (exercise.type == ExerciseType.WEIGHT_REPS) {
        strings.format(
            "workout.action_context_weight",
            "exercise" to exercise.displayName(strings),
            "set" to nextSet.toString(),
            "total" to total.toString(),
            "weight" to WeightMath.format(weightKg, unit),
            "reps" to targetValue.toString(),
        )
    } else {
        strings.format(
            "workout.action_context_value",
            "exercise" to exercise.displayName(strings),
            "set" to nextSet.toString(),
            "total" to total.toString(),
            "target" to targetValueLabel(exercise.type, targetValue, strings),
        )
    }
}

private fun restTargetLine(
    target: WorkoutInsights.RestTarget,
    unit: WeightUnit,
    strings: AppStrings,
): String = when (target) {
    is WorkoutInsights.RestTarget.Warmup -> strings.format(
        "workout.rest_next_warmup",
        "set" to target.setNumber.toString(),
        "total" to target.totalSets.toString(),
        "weight" to WeightMath.format(target.weightKg, unit),
        "reps" to target.reps.toString(),
    )
    is WorkoutInsights.RestTarget.WorkingSet -> {
        if (target.weightKg != null) {
            strings.format(
                "workout.rest_next_set_weight",
                "set" to target.setNumber.toString(),
                "total" to target.totalSets.toString(),
                "exercise" to target.exercise.displayName(strings),
                "weight" to WeightMath.format(target.weightKg, unit),
                "reps" to target.targetValue.toString(),
            )
        } else {
            strings.format(
                "workout.rest_next_set_value",
                "set" to target.setNumber.toString(),
                "total" to target.totalSets.toString(),
                "exercise" to target.exercise.displayName(strings),
                "target" to targetValueLabel(target.exercise.type, target.targetValue, strings),
            )
        }
    }
    is WorkoutInsights.RestTarget.NextExercise -> {
        if (target.weightKg != null) {
            strings.format(
                "workout.rest_next_exercise_weight",
                "exercise" to target.exercise.displayName(strings),
                "weight" to WeightMath.format(target.weightKg, unit),
            )
        } else {
            strings.format(
                "workout.rest_next_exercise_value",
                "exercise" to target.exercise.displayName(strings),
                "target" to targetValueLabel(target.exercise.type, target.targetValue, strings),
            )
        }
    }
}

@Composable
private fun PreviewExerciseCard(
    exercise: Exercise,
    weightKg: Double,
    targetValue: Int,
    lastResultText: String?,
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
                lastResultText?.let { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    unit: WeightUnit,
    strings: AppStrings,
    lastResultText: String?,
    goalText: String?,
    pendingValue: Int,
    increasesOnFailure: Boolean,
    onAdjustPendingReps: (Int) -> Unit,
    onCompleteSet: () -> Unit,
    onEditSetReps: (Int) -> Unit,
    onAddExtraSet: () -> Unit,
    onRemoveExtraSet: () -> Unit,
    onCompleteWarmup: () -> Unit,
    onToggleFailed: () -> Unit,
    onAdjustWeight: (Int) -> Unit,
    warmupEnabled: Boolean,
    barWeightKg: Double = WeightMath.barKg(unit),
    weightAdjustEnabled: Boolean = true,
    onOpenPlate: () -> Unit,
) {
    val completedSets = activeWorkout.completedSets[exercise.id] ?: 0
    val totalSets = activeWorkout.totalSets(exercise)
    val completedReps = activeWorkout.completedReps[exercise.id].orEmpty()
    val failed = exercise.id in activeWorkout.failedExercises
    val canToggle = completedSets >= totalSets && !isCurrent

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (canToggle) {
                            Modifier.clickable(
                                role = Role.Button,
                                onClickLabel = strings[
                                    if (collapsed) "workout.expand_done_a11y" else "workout.collapse_done_a11y"
                                ],
                                onClick = onToggleCollapsed,
                            )
                        } else {
                            Modifier
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                    if (collapsed) {
                        Text(
                            text = doneSummaryLine(exercise, weightKg, completedReps, unit, strings),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (failed) {
                            Text(
                                text = strings["workout.failed_marked"],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    lastResultText?.let { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    goalText?.let { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (failureCount > 0) {
                        Text(
                            text = failureHint(failureCount, strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = strings.format(
                            "workout.set_progress",
                            "done" to completedSets.toString(),
                            "total" to totalSets.toString(),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (canToggle) {
                        Text(
                            text = if (collapsed) "▾" else "▴",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!collapsed) {
            if (isCurrent && completedSets == 0 && warmupEnabled && exercise.type == ExerciseType.WEIGHT_REPS) {
                val warmups = WarmupCalculator.calculate(
                    weightKg,
                    unit,
                    exercise.id,
                    barWeightKg = barWeightKg,
                )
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
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(totalSets) { index ->
                    val done = index < completedSets
                    val current = isCurrent && index == completedSets
                    SetCircle(
                        setNumber = index + 1,
                        totalSets = totalSets,
                        done = done,
                        current = current,
                        reps = if (done) completedReps.getOrNull(index) else null,
                        targetValue = if (current && !done) pendingValue else targetValue,
                        isTime = exercise.type == ExerciseType.TIME,
                        strings = strings,
                        onClick = {
                            if (done) onEditSetReps(index) else onCompleteSet()
                        },
                    )
                }
            }

            if (isCurrent && completedSets < totalSets) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SquareButton(
                        label = "−",
                        enabled = pendingValue > 1,
                        a11yLabel = strings["workout.value_decrease_a11y"],
                        onClick = { onAdjustPendingReps(-1) },
                    )
                    Text(
                        text = if (exercise.type == ExerciseType.TIME) {
                            strings.format("workout.seconds_value", "seconds" to pendingValue.toString())
                        } else {
                            strings.format("workout.reps_value", "reps" to pendingValue.toString())
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    SquareButton(
                        label = "+",
                        enabled = pendingValue < WorkoutEngine.MAX_SET_VALUE,
                        a11yLabel = strings["workout.value_increase_a11y"],
                        onClick = { onAdjustPendingReps(1) },
                    )
                }
                ValueDiffHint(
                    value = pendingValue,
                    target = targetValue,
                    isTime = exercise.type == ExerciseType.TIME,
                    increasesOnFailure = increasesOnFailure,
                    strings = strings,
                )
            }

            val hasUncompletedExtraSet = totalSets > exercise.sets && completedSets < totalSets
            if (hasUncompletedExtraSet) {
                TextButton(
                    onClick = onRemoveExtraSet,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp),
                ) {
                    Text(strings["workout.remove_extra_set"])
                }
            }
            if (completedSets >= totalSets) {
                TextButton(
                    onClick = onAddExtraSet,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp),
                ) {
                    Text(strings["workout.add_set"])
                }
            }

            if (exercise.type == ExerciseType.WEIGHT_REPS) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SquareButton(
                        label = "−",
                        enabled = isCurrent && weightAdjustEnabled,
                        onClick = { onAdjustWeight(-1) },
                    )
                    Text(
                        text = WeightMath.format(weightKg, unit),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    SquareButton(
                        label = "+",
                        enabled = isCurrent && weightAdjustEnabled,
                        onClick = { onAdjustWeight(1) },
                    )
                }
            }

            if (isCurrent && exercise.type == ExerciseType.WEIGHT_REPS) {
                OutlinedButton(
                    onClick = onOpenPlate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(strings["workout.plate_calculator"])
                }
            }

            if (failed && isCurrent) {
                Text(
                    text = strings["workout.failed_marked"],
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (isCurrent) {
                OutlinedButton(
                    onClick = onToggleFailed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(strings[if (failed) "workout.clear_failed" else "workout.failed_set"])
                }
            }
            }
        }
    }
}

private fun doneSummaryLine(
    exercise: Exercise,
    weightKg: Double,
    completedReps: List<Int>,
    unit: WeightUnit,
    strings: AppStrings,
): String {
    val reps = completedReps.joinToString(" · ") { value ->
        if (exercise.type == ExerciseType.TIME) {
            strings.format("workout.seconds_value", "seconds" to value.toString())
        } else {
            strings.format("workout.reps_value", "reps" to value.toString())
        }
    }
    return if (exercise.type == ExerciseType.WEIGHT_REPS) {
        "${WeightMath.format(weightKg, unit)} · $reps"
    } else {
        reps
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
    val weightText = WeightMath.formatDisplay(WeightMath.toDisplay(set.weightKg, unit), unit)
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
            .heightIn(min = 48.dp)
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
                modifier = Modifier.size(32.dp),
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
    setNumber: Int,
    totalSets: Int,
    done: Boolean,
    current: Boolean,
    reps: Int?,
    targetValue: Int,
    isTime: Boolean,
    strings: AppStrings,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error
    val belowTarget = done && reps != null && reps < targetValue
    val label = if (done) {
        strings.format(
            if (isTime) "workout.time_a11y_done" else "workout.reps_a11y_done",
            "set" to setNumber.toString(),
            "total" to totalSets.toString(),
            "value" to (reps ?: targetValue).toString(),
        )
    } else {
        strings.format(
            "workout.set_a11y_pending",
            "set" to setNumber.toString(),
            "total" to totalSets.toString(),
        )
    }
    val clickEnabled = done || current
    val circleColor = when {
        belowTarget -> error
        done -> accent
        else -> MaterialTheme.colorScheme.surface
    }
    val circleText = (if (done) reps ?: targetValue else targetValue).toString()
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(
                enabled = clickEnabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = label
                if (!clickEnabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = circleColor,
            contentColor = when {
                done -> MaterialTheme.colorScheme.onPrimary
                current -> accent
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            border = BorderStroke(
                width = 2.dp,
                color = when {
                    belowTarget -> error
                    done || current -> accent
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
            ),
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = circleText,
                    style = if (circleText.length > 2) {
                        MaterialTheme.typography.labelMedium
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RepsInputDialog(
    title: String,
    initial: Int,
    target: Int,
    isTime: Boolean,
    isEdit: Boolean,
    canDelete: Boolean = false,
    increasesOnFailure: Boolean = false,
    strings: AppStrings,
    onConfirm: (Int) -> Unit,
    onDelete: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(initial, target) { mutableStateOf(initial) }
    val step = if (isTime) 5 else 1
    val unitLabel = { number: Int ->
        if (isTime) {
            strings.format("workout.seconds_value", "seconds" to number.toString())
        } else {
            strings.format("workout.reps_value", "reps" to number.toString())
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = strings.format("workout.reps_target_hint", "target" to unitLabel(target)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { value = (value - step).coerceAtLeast(1) },
                        enabled = value > 1,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .size(56.dp)
                            .semantics { contentDescription = strings["workout.value_decrease_a11y"] },
                    ) {
                        Text("−", style = MaterialTheme.typography.headlineSmall)
                    }
                    Text(
                        text = unitLabel(value),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { value = (value + step).coerceAtMost(WorkoutEngine.MAX_SET_VALUE) },
                        enabled = value < WorkoutEngine.MAX_SET_VALUE,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .size(56.dp)
                            .semantics { contentDescription = strings["workout.value_increase_a11y"] },
                    ) {
                        Text("+", style = MaterialTheme.typography.headlineSmall)
                    }
                }
                ValueDiffHint(
                    value = value,
                    target = target,
                    isTime = isTime,
                    increasesOnFailure = increasesOnFailure,
                    strings = strings,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) {
                Text(
                    if (isEdit) {
                        strings["workout.reps_save"]
                    } else {
                        strings.format(
                            if (isTime) "workout.complete_set_with_seconds" else "workout.complete_set_with_reps",
                            "value" to value.toString(),
                        )
                    },
                )
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canDelete) {
                    TextButton(onClick = onDelete) {
                        Text(
                            text = strings["workout.delete_set"],
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(strings["common.cancel"])
                }
            }
        },
    )
}

@Composable
private fun ValueDiffHint(
    value: Int,
    target: Int,
    isTime: Boolean,
    increasesOnFailure: Boolean,
    strings: AppStrings,
) {
    val diff = value - target
    when {
        diff < 0 -> Text(
            text = strings.format(
                when {
                    isTime && increasesOnFailure -> "workout.time_below_target_increase"
                    isTime -> "workout.time_below_target"
                    increasesOnFailure -> "workout.reps_below_target_increase"
                    else -> "workout.reps_below_target"
                },
                "count" to (-diff).toString(),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        diff > 0 -> Text(
            text = strings.format(
                if (isTime) "workout.time_above_target" else "workout.reps_above_target",
                "count" to diff.toString(),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SquareButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    a11yLabel: String? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .size(48.dp)
            .then(
                if (a11yLabel != null) {
                    Modifier.semantics { contentDescription = a11yLabel }
                } else {
                    Modifier
                },
            ),
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestPanel(
    seconds: Int,
    afterFailed: Boolean,
    target: WorkoutInsights.RestTarget,
    unit: WeightUnit,
    strings: AppStrings,
    onSubtract: () -> Unit,
    onAdd: () -> Unit,
    onSkip: () -> Unit,
) {
    val statusLabel = strings[if (afterFailed) "workout.rest_after_failed" else "workout.rest_remaining"]
    val timeText = formatRestTime(seconds)
    val nextLine = restTargetLine(target, unit, strings)
    val panelA11y = "$statusLabel. $timeText. $nextLine"

    Surface(
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = panelA11y },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = nextLine,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = onSubtract,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = strings["workout.rest_sub_a11y"] },
                ) {
                    Text(strings["workout.rest_sub"])
                }
                TextButton(
                    onClick = onAdd,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = strings["workout.rest_add_a11y"] },
                ) {
                    Text(strings["workout.rest_add"])
                }
                Button(
                    onClick = onSkip,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(strings["workout.rest_skip"])
                }
            }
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
    levelUpLine: String? = null,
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
    val stats = remember(session) { WorkoutInsights.summaryStats(session) }
    val sessionBonus = remember(session) { WorkoutInsights.sessionBonus(session) }
    val abovePlan = sessionBonus.hasBonus
    val bonusDetail = if (abovePlan) sessionBonusDetail(sessionBonus, strings, unit) else null
    val statsLine = if (stats.volumeKg > 0.0) {
        strings.format(
            "workout.summary_stats_time_volume",
            "minutes" to stats.minutes.toString(),
            "volume" to formatSummaryVolume(stats.volumeKg, unit),
        )
    } else {
        strings.format(
            "workout.summary_stats_time_sets",
            "minutes" to stats.minutes.toString(),
            "sets" to stats.sets.toString(),
        )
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
                tier = if (abovePlan) CelebrationTier.ABOVE_PLAN else CelebrationTier.STANDARD,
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
                    Text(
                        text = statsLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (abovePlan && bonusDetail != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = strings["workout.summary_above_plan"],
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = bonusDetail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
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
                    if (levelUpLine != null) {
                        Text(
                            text = levelUpLine,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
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
                                text = "· ${achievement.title}",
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

private fun formatSummaryVolume(kg: Double, unit: WeightUnit): String =
    "${String.format(Locale.US, "%.0f", WeightMath.toDisplay(kg, unit))} ${unit.code}"

private fun sessionBonusDetail(bonus: SessionBonus, strings: AppStrings, unit: WeightUnit): String {
    val parts = buildList {
        if (bonus.bonusReps > 0) {
            add(strings.format("workout.summary_bonus_reps", "count" to bonus.bonusReps.toString()))
        }
        if (bonus.bonusSeconds > 0) {
            add(strings.format("workout.summary_bonus_seconds", "count" to bonus.bonusSeconds.toString()))
        }
        if (bonus.bonusVolumeKg > 0.0) {
            add(
                strings.format(
                    "workout.summary_bonus_volume",
                    "volume" to WeightMath.formatPrecise(bonus.bonusVolumeKg, unit),
                ),
            )
        }
    }
    return parts.joinToString(" · ")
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
    val result = remember(entry) { WorkoutInsights.entryOutcome(entry) }
    val failedOutcome = result.outcome == WorkoutOutcome.INCOMPLETE ||
        result.outcome == WorkoutOutcome.MISSED_REPS ||
        result.outcome == WorkoutOutcome.MARKED_FAILED
    val failedIncreased = entry.failed && !recoveryWeek &&
        entry.exerciseType == ExerciseType.WEIGHT_REPS && entry.nextWeightKg > entry.weightKg
    val statusKey = when {
        recoveryWeek -> "workout.summary_recovery"
        entry.deloaded -> "workout.summary_deloaded"
        failedIncreased -> "workout.summary_failed_increased"
        result.outcome == WorkoutOutcome.INCOMPLETE -> "workout.summary_incomplete"
        result.outcome == WorkoutOutcome.MISSED_REPS -> "workout.summary_missed_target"
        result.outcome == WorkoutOutcome.MARKED_FAILED -> "workout.summary_marked_failed"
        result.outcome == WorkoutOutcome.ABOVE_PLAN -> "workout.summary_above_plan"
        entry.exerciseType != ExerciseType.WEIGHT_REPS && !entry.failed -> "history.record_success"
        entry.failed -> "workout.summary_failed"
        else -> "workout.summary_increased"
    }
    val statusColor = when {
        entry.deloaded -> MaterialTheme.colorScheme.error
        failedIncreased -> MaterialTheme.colorScheme.primary
        entry.failed || failedOutcome -> MaterialTheme.colorScheme.onSurfaceVariant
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
        if (!recoveryWeek && result.outcome == WorkoutOutcome.MISSED_REPS) {
            Text(
                text = strings.format(
                    if (entry.exerciseType == ExerciseType.TIME) {
                        "workout.summary_planned_actual_seconds"
                    } else {
                        "workout.summary_planned_actual_reps"
                    },
                    "actual" to result.actualValue.toString(),
                    "planned" to result.plannedValue.toString(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!recoveryWeek && result.outcome == WorkoutOutcome.INCOMPLETE) {
            Text(
                text = strings.format(
                    "workout.summary_incomplete_sets",
                    "actual" to entry.completedSets.coerceAtLeast(0).toString(),
                    "planned" to entry.targetSets.toString(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!recoveryWeek && result.completedExtraSets > 0) {
            Text(
                text = strings.format(
                    "workout.summary_extra_sets",
                    "sets" to entry.completedSets.toString(),
                    "extra" to result.completedExtraSets.toString(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (HistoryStats.hasCustomReps(entry)) {
            val perSet = HistoryStats.repsPerSet(entry).joinToString(" · ")
            Text(
                text = if (entry.exerciseType == ExerciseType.TIME) {
                    strings.format("history.seconds_per_set", "values" to perSet)
                } else {
                    strings.format("history.reps_per_set", "values" to perSet)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if ((entry.failed || failedOutcome) && !entry.deloaded && !recoveryWeek && failureCount > 0) {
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
