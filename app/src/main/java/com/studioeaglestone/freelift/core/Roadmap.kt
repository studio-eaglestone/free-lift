package com.studioeaglestone.freelift.core

/** A step on the 5×5 Strength roadmap, ordered by how often weight goes up. */
enum class RoadmapStage(val rank: Int) {
    /** Add weight every workout (StrongLifts-style linear 5×5). */
    BEGINNER(1),

    /** Add weight once a week (Madcow 5×5, Phase 2). */
    INTERMEDIATE(2),

    /** Add weight once per cycle (5/3/1-style cycle, Phase 3). */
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

/** Programs that belong to the 5×5 roadmap. */
fun isRoadmapProgram(programId: String): Boolean = programId == DEFAULT_PROGRAM_ID
