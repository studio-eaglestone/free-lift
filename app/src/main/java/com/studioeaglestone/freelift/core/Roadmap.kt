package com.studioeaglestone.freelift.core

import kotlin.math.abs

/** A step on the 5×5 Strength roadmap, ordered by how often weight goes up. */
enum class RoadmapStage(val rank: Int) {
    /** Add weight every workout (StrongLifts-style linear 5×5). */
    BEGINNER(1),

    /** Add weight once a week (Madcow 5×5). */
    INTERMEDIATE(2),

    /** Add weight once per cycle (5/3/1-style cycle). */
    ADVANCED(3),
    ;

    /** The next stage after this one, or null for the last stage. */
    fun next(): RoadmapStage? = entries.firstOrNull { it.rank == rank + 1 }

    companion object {
        fun fromCode(code: String?): RoadmapStage =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: BEGINNER

        /** Returns the higher-ranked of the two stages. */
        fun highest(first: RoadmapStage, second: RoadmapStage): RoadmapStage =
            if (first.rank >= second.rank) first else second
    }
}

/** Built-in program that belongs to each implemented roadmap stage, or null while planned. */
fun roadmapStageProgramId(stage: RoadmapStage): String? = when (stage) {
    RoadmapStage.BEGINNER -> DEFAULT_PROGRAM_ID
    RoadmapStage.INTERMEDIATE -> MADCOW_PROGRAM_ID
    RoadmapStage.ADVANCED -> ADVANCED_PROGRAM_ID
}

fun isStageAvailable(stage: RoadmapStage): Boolean = roadmapStageProgramId(stage) != null

/** Programs that belong to the 5×5 roadmap, including user copies of a roadmap program. */
fun isRoadmapProgram(
    programId: String,
    customProgramOrigins: Map<String, String> = emptyMap(),
): Boolean {
    val ids = setOf(DEFAULT_PROGRAM_ID, MADCOW_PROGRAM_ID, ADVANCED_PROGRAM_ID)
    return programId in ids || customProgramOrigins[programId] in ids
}

/** True for Base 5×5 and user copies made from it (the starter-cycle program). */
fun isBaseRoadmapProgram(
    programId: String,
    customProgramOrigins: Map<String, String> = emptyMap(),
): Boolean = programId == DEFAULT_PROGRAM_ID || customProgramOrigins[programId] == DEFAULT_PROGRAM_ID

/** True for the 4-week cycle program and user copies made from it. */
fun isAdvancedProgram(
    programId: String,
    customProgramOrigins: Map<String, String> = emptyMap(),
): Boolean = programId == ADVANCED_PROGRAM_ID || customProgramOrigins[programId] == ADVANCED_PROGRAM_ID

/** How close the current stage is to the next one: sessions at the same top-set weight. */
data class RoadmapProgress(val exercise: Exercise?, val done: Int, val target: Int) {
    val remaining: Int get() = (target - done).coerceAtLeast(0)
    val fraction: Float get() = if (target <= 0) 1f else (done.toFloat() / target).coerceIn(0f, 1f)
    val ready: Boolean get() = done >= target
}

/** History-based advice for moving to the next roadmap stage. It only suggests; it never switches. */
object RoadmapAdvisor {
    const val STALL_SESSIONS = 3

    /** Returns the first stalled weighted exercise in program order, or null when there is no stall. */
    fun stalledExercise(data: AppData, program: WorkoutProgram): Exercise? {
        val exercises = program.allExercises().filter { it.type == ExerciseType.WEIGHT_REPS }
        for (exercise in exercises) {
            val (count, anyFailed) = recentSessionsAtCurrentWeight(data, program, exercise)
            if (count >= STALL_SESSIONS && anyFailed) return exercise
        }
        return null
    }

    /**
     * Progress toward the next stage: the exercise closest to the stall rule, as a
     * count of recent sessions at its current top-set weight. Null on the last stage.
     */
    fun progress(data: AppData, program: WorkoutProgram, stage: RoadmapStage): RoadmapProgress? {
        if (suggestedNextStage(stage) == null) return null
        val exercises = program.allExercises().filter { it.type == ExerciseType.WEIGHT_REPS }
        var bestExercise: Exercise? = null
        var bestCount = -1
        for (exercise in exercises) {
            val (count, _) = recentSessionsAtCurrentWeight(data, program, exercise)
            if (count > bestCount) {
                bestCount = count
                bestExercise = exercise
            }
        }
        val exercise = bestExercise ?: return null
        return RoadmapProgress(exercise, bestCount.coerceIn(0, STALL_SESSIONS), STALL_SESSIONS)
    }

    /** Consecutive non-deload sessions at the current weight, plus whether one failed. */
    private fun recentSessionsAtCurrentWeight(
        data: AppData,
        program: WorkoutProgram,
        exercise: Exercise,
    ): Pair<Int, Boolean> {
        val current = data.weightFor(exercise)
        var count = 0
        var anyFailed = false
        val sessions = data.history.sortedByDescending { it.finishedAt }
        for (session in sessions) {
            if (session.recoveryWeek) continue
            val dayExercise = program.days.getOrNull(session.dayIndex)
                ?.exercises
                ?.firstOrNull { it.id == exercise.id }
            // Skip light or medium days; they use a percent of the top-set weight.
            if (dayExercise != null && dayExercise.loadPercent < 99.999) continue
            val entry = session.entries.firstOrNull { it.exerciseId == exercise.id } ?: continue
            if (abs(entry.weightKg - current) <= 0.001) {
                count += 1
                if (entry.failed) anyFailed = true
            } else {
                break
            }
        }
        return count to anyFailed
    }

    /** The next stage to suggest when the current stage stalls, or null when nothing is available. */
    fun suggestedNextStage(stage: RoadmapStage): RoadmapStage? {
        val next = stage.next() ?: return null
        return next.takeIf { isStageAvailable(it) }
    }
}
