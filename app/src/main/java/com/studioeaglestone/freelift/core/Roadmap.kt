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

/** Program that belongs to each implemented roadmap stage, or null while planned. */
fun roadmapStageProgramId(stage: RoadmapStage): String? = when (stage) {
    RoadmapStage.BEGINNER -> DEFAULT_PROGRAM_ID
    RoadmapStage.INTERMEDIATE -> MADCOW_PROGRAM_ID
    RoadmapStage.ADVANCED -> ADVANCED_PROGRAM_ID
}

fun isStageAvailable(stage: RoadmapStage): Boolean = roadmapStageProgramId(stage) != null

/** Roadmap stage for a built-in program id, or null for custom programs. */
fun roadmapStageForProgramId(programId: String): RoadmapStage? =
    RoadmapStage.entries.firstOrNull { stage -> roadmapStageProgramId(stage) == programId }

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

/** Current stage progress: sessions completed in the stage's block, plus current main-lift weights. */
data class RoadmapProgress(
    val stage: RoadmapStage,
    val done: Int,
    val target: Int,
    val weights: List<Pair<Exercise, Double>>,
) {
    val remaining: Int get() = (target - done).coerceAtLeast(0)
    val fraction: Float get() = if (target <= 0) 1f else (done.toFloat() / target).coerceIn(0f, 1f)
    val complete: Boolean get() = done >= target
    val nextStage: RoadmapStage? get() = RoadmapAdvisor.suggestedNextStage(stage)
}

/** Why the roadmap suggests the next stage. */
enum class RoadmapReason {
    LEVEL_READY,
    STALLED,
    BLOCK_COMPLETE,
}

/** Next stage suggested from the user's level, stall and block progress. It only suggests. */
data class RoadmapRecommendation(
    val stage: RoadmapStage,
    val reason: RoadmapReason,
    val rank: LevelRank? = null,
)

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

    const val INTERMEDIATE_BLOCK_SESSIONS = 24

    /**
     * Progress through the current stage block: Beginner uses the 12-week starter
     * cycle, Intermediate uses the 8-week weekly block, and Advanced uses the
     * 16-workout cycle. Also carries the current top-set weights of the program.
     */
    fun progress(
        data: AppData,
        program: WorkoutProgram,
        stage: RoadmapStage,
        now: Long,
    ): RoadmapProgress {
        val weights = program.allExercises()
            .filter { it.type == ExerciseType.WEIGHT_REPS }
            .map { exercise -> exercise to data.weightFor(exercise) }
        return when (stage) {
            RoadmapStage.BEGINNER -> {
                val cycle = CycleMath.progress(data, now)
                RoadmapProgress(stage, cycle.completedSessions, cycle.targetSessions, weights)
            }
            RoadmapStage.INTERMEDIATE -> {
                val titles = program.days.map { it.title }.toSet()
                val done = data.history.count { !it.recoveryWeek && it.dayTitle in titles }
                RoadmapProgress(stage, done, INTERMEDIATE_BLOCK_SESSIONS, weights)
            }
            RoadmapStage.ADVANCED -> {
                val done = program.normalizedDayIndex(data.nextDayIndex)
                RoadmapProgress(stage, done, program.days.size.coerceAtLeast(1), weights)
            }
        }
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

    /**
     * Next stage to recommend, or null when the user should stay on the current stage.
     * Priority: finished block, strength level above the current stage, then a stall.
     */
    fun recommend(
        currentStage: RoadmapStage,
        levelRank: LevelRank?,
        stalled: Boolean,
        progress: RoadmapProgress?,
    ): RoadmapRecommendation? {
        val next = suggestedNextStage(currentStage) ?: return null
        return when {
            progress?.complete == true -> RoadmapRecommendation(next, RoadmapReason.BLOCK_COMPLETE)
            levelRank != null && levelRank.order > currentStage.rank ->
                RoadmapRecommendation(next, RoadmapReason.LEVEL_READY, levelRank)
            stalled -> RoadmapRecommendation(next, RoadmapReason.STALLED)
            else -> null
        }
    }

    /** The next stage to suggest when the current stage stalls, or null when nothing is available. */
    fun suggestedNextStage(stage: RoadmapStage): RoadmapStage? {
        val next = stage.next() ?: return null
        return next.takeIf { isStageAvailable(it) }
    }
}
