package com.studioeaglestone.freelift.ui

import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.ScheduleMode
import com.studioeaglestone.freelift.core.SessionEntry
import com.studioeaglestone.freelift.core.WorkoutScheduleSettings
import com.studioeaglestone.freelift.i18n.AppStrings

private val WEEKDAY_SUFFIXES = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

internal fun Exercise.displayName(strings: AppStrings): String =
    nameKey?.let { strings[it] } ?: name.ifBlank { id }

/** One short localized line for built-in exercises, for example "Barbell · Chest". */
internal fun Exercise.summaryLine(strings: AppStrings): String? {
    val parts = listOfNotNull(
        equipment?.let { strings["exercise.equipment.${it.code}"] },
        primaryMuscle?.let { strings["exercise.muscle.${it.code}"] },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

internal fun SessionEntry.displayName(strings: AppStrings): String =
    exerciseNameKey?.let { strings[it] }
        ?: exerciseName.ifBlank {
            Exercises.byId(exerciseId)?.let { it.displayName(strings) } ?: exerciseId
        }

internal fun weekdayLabel(isoDay: Int, strings: AppStrings): String =
    strings["week." + WEEKDAY_SUFFIXES[(isoDay - 1).coerceIn(0, 6)]]

internal fun intervalLabel(days: Int, strings: AppStrings): String = when (days) {
    1 -> strings["settings.schedule_every_day"]
    2 -> strings["settings.schedule_every_other_day"]
    else -> strings.format("settings.schedule_rest_days", "days" to (days - 1).toString())
}

internal fun failureHint(count: Int, strings: AppStrings): String =
    if (count >= 2) {
        strings.format("workout.deload_next_hint", "count" to count.toString())
    } else {
        strings.format("workout.failure_streak_hint", "count" to count.toString())
    }

internal fun targetValueLabel(type: ExerciseType, value: Int, strings: AppStrings): String =
    when (type) {
        ExerciseType.TIME -> strings.format("workout.seconds_value", "seconds" to value.toString())
        else -> strings.format("workout.reps_value", "reps" to value.toString())
    }

internal fun exerciseSetsLabel(exercise: Exercise, targetValue: Int, strings: AppStrings): String =
    if (exercise.type == ExerciseType.TIME) {
        strings.format(
            "workout.sets_seconds_format",
            "sets" to exercise.sets.toString(),
            "seconds" to targetValue.toString(),
        )
    } else {
        strings.format(
            "workout.sets_format",
            "sets" to exercise.sets.toString(),
            "reps" to targetValue.toString(),
        )
    }

internal fun exerciseTypeLabel(type: ExerciseType, strings: AppStrings): String? = when (type) {
    ExerciseType.WEIGHT_REPS -> null
    ExerciseType.REPS -> strings["workout.type_bodyweight"]
    ExerciseType.TIME -> strings["workout.type_timed"]
}

internal fun scheduleLabel(schedule: WorkoutScheduleSettings, strings: AppStrings): String =
    when (schedule.mode) {
        ScheduleMode.WEEKDAYS -> schedule.normalizedWeekdays.sorted()
            .joinToString(" · ") { weekdayLabel(it, strings) }
        ScheduleMode.INTERVAL -> intervalLabel(schedule.normalizedIntervalDays, strings)
    }
