package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppDataCodecTest {

    private val program = TestTemplates.load()

    @Test
    fun `round trip keeps active workout, progress, and history`() {
        val engine = WorkoutEngine()
        var data = AppData()
        data = engine.startWorkout(data, now = 1_000L)
        repeat(5) { data = engine.completeSet(data, "squat", now = 1_000L, program = program) }
        repeat(5) { data = engine.completeSet(data, "bench", now = 1_000L, program = program) }
        repeat(5) { data = engine.completeSet(data, "row", now = 1_000L, program = program) }
        data = engine.finishWorkout(data, now = 2_000L, unit = WeightUnit.KG, program = program)
        data = engine.startWorkout(data, now = 3_000L)
        data = engine.completeSet(data, "squat", now = 3_000L, program = program)
        data = engine.toggleFailed(data, "ohp", now = 3_000L, program = program)

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(1, decoded.nextDayIndex)
        assertEquals(data.progress, decoded.progress)
        assertEquals(activeWorkout(data), activeWorkout(decoded))
        assertEquals(data.history, decoded.history)
    }

    @Test
    fun `round trip keeps exercise type, target values and typed entries`() {
        val custom = ProgramTemplateParser.parse(
            "custom-types",
            "name: Types\n## Day 1\nHanging Knee Raise / 3x8 / bw / 90s\nWall Sit / 3x30s / 60s\n",
            "en",
            TestExercises.catalog,
        ).program!!
        val engine = WorkoutEngine()
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        repeat(3) { data = engine.completeSet(data, "custom-hanging-knee-raise", now = 100L, program = custom) }
        repeat(3) { data = engine.completeSet(data, "custom-wall-sit", now = 100L, program = custom) }
        data = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = custom)

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        val pullUp = decoded.history.first().entries.first { it.exerciseId == "custom-hanging-knee-raise" }
        val plank = decoded.history.first().entries.first { it.exerciseId == "custom-wall-sit" }
        assertEquals(ExerciseType.REPS, pullUp.exerciseType)
        assertEquals(ExerciseType.TIME, plank.exerciseType)
        assertEquals(9, pullUp.nextTargetValue)
        assertEquals(35, plank.nextTargetValue)
        assertEquals(9, decoded.progress.getValue("custom-hanging-knee-raise").targetValue)
        assertEquals(35, decoded.progress.getValue("custom-wall-sit").targetValue)
    }

    @Test
    fun `round trip keeps roadmap stage and highest stage`() {
        val data = AppData(
            roadmapStage = RoadmapStage.INTERMEDIATE,
            highestStage = RoadmapStage.ADVANCED,
        )

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(RoadmapStage.INTERMEDIATE, decoded.roadmapStage)
        assertEquals(RoadmapStage.ADVANCED, decoded.highestStage)
    }

    @Test
    fun `missing or unknown roadmap stages default to beginner`() {
        val legacy = AppDataCodec.decode("""{"onboardingDone": true}""")
        assertEquals(RoadmapStage.BEGINNER, legacy.roadmapStage)
        assertEquals(RoadmapStage.BEGINNER, legacy.highestStage)

        val invalid = AppDataCodec.decode(
            """{"roadmapStage":"NOT_A_STAGE","highestStage":"???"}""",
        )
        assertEquals(RoadmapStage.BEGINNER, invalid.roadmapStage)
        assertEquals(RoadmapStage.BEGINNER, invalid.highestStage)
    }

    @Test
    fun `decoding legacy entries defaults to weight reps type`() {
        val legacy = """
            {
              "history": [
                {
                  "id": 5,
                  "dayIndex": 0,
                  "startedAt": 1,
                  "finishedAt": 2,
                  "entries": [
                    { "exerciseId": "squat", "weightKg": 20.0, "completedSets": 5, "targetSets": 5, "targetReps": 5 }
                  ]
                }
              ]
            }
        """.trimIndent()

        val decoded = AppDataCodec.decode(legacy)

        val entry = decoded.history.first().entries.first()
        assertEquals(ExerciseType.WEIGHT_REPS, entry.exerciseType)
        assertNull(entry.nextTargetValue)
        assertEquals(emptyList<Int>(), entry.repsPerSet)
        assertEquals(0, entry.extraSets)
        assertNull(decoded.progress.getValue("squat").targetValue)
    }

    @Test
    fun `round trip keeps per set reps and extra sets`() {
        val engine = WorkoutEngine()
        var data = AppData()
        data = engine.startWorkout(data, now = 100L)
        data = engine.completeSet(data, "squat", now = 100L, program = program, reps = 7)
        repeat(4) { data = engine.completeSet(data, "squat", now = 100L, program = program) }
        data = engine.addExtraSet(data, "squat", now = 100L, program = program)
        data = engine.completeSet(data, "squat", now = 100L, program = program, reps = 3)
        val finished = engine.finishWorkout(data, now = 200L, unit = WeightUnit.KG, program = program)
        var active = engine.startWorkout(finished, now = 300L)
        active = engine.completeSet(active, "squat", now = 300L, program = program, reps = 6)

        val decoded = AppDataCodec.decode(AppDataCodec.encode(active))

        val entry = decoded.history.first().entries.first { it.exerciseId == "squat" }
        assertEquals(listOf(7, 5, 5, 5, 5, 3), entry.repsPerSet)
        assertEquals(1, entry.extraSets)
        assertEquals(6, entry.completedSets)
        assertEquals(listOf(6), decoded.activeWorkout?.completedReps?.get("squat"))
    }

    @Test
    fun `round trip keeps profile and onboarding flag`() {
        val profile = UserProfile(
            age = 34,
            sex = Sex.FEMALE,
            bodyWeightKg = 62.5,
            heightCm = 168.0,
            experience = Experience.REGULAR,
            recentLiftsKg = mapOf("bench" to 42.5),
        )
        val data = AppData(profile = profile, onboardingDone = true)

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(profile, decoded.profile)
        assertEquals(true, decoded.onboardingDone)
    }

    @Test
    fun `round trip keeps program cycle`() {
        val cycle = ProgramCycle(
            startedAt = 1_234_000L,
            startDay = ProgramDay.B,
            startWeightsKg = mapOf("squat" to 20.0, "bench" to 17.5, "row" to 27.5, "ohp" to 17.5, "deadlift" to 37.5),
            targetSessions = 36,
        )
        val data = AppData(cycle = cycle, onboardingDone = true)

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(cycle, decoded.cycle)
    }

    @Test
    fun `round trip keeps active program and custom programs`() {
        val text = "name: Mine\n## Day 1\nWall Sit / 3x30 / 0kg\n"
        val data = AppData(
            activeProgramId = "custom-1",
            customPrograms = mapOf("custom-1" to text),
            nextDayIndex = 2,
            onboardingDone = true,
        )

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals("custom-1", decoded.activeProgramId)
        assertEquals(mapOf("custom-1" to text), decoded.customPrograms)
        assertEquals(2, decoded.nextDayIndex)
    }

    @Test
    fun `round trip keeps custom program origins`() {
        val data = AppData(
            onboardingDone = true,
            customPrograms = mapOf("custom-1" to "name: Mine\n## Day 1\nsquat / 5x5 / 20kg\n"),
            customProgramOrigins = mapOf("custom-1" to MADCOW_PROGRAM_ID),
        )

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(mapOf("custom-1" to MADCOW_PROGRAM_ID), decoded.customProgramOrigins)
    }

    @Test
    fun `round trip keeps workout schedule`() {
        val schedule = WorkoutScheduleSettings(
            mode = ScheduleMode.WEEKDAYS,
            weekdays = setOf(2, 4, 6),
            intervalDays = 3,
        )
        val data = AppData(schedule = schedule, onboardingDone = true)

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(schedule, decoded.schedule)
    }

    @Test
    fun `round trip keeps seen achievements and goal weights`() {
        val data = AppData(
            onboardingDone = true,
            seenAchievements = setOf("first_workout", "pr_first"),
            goalWeightsKg = mapOf("squat" to 60.0, "bench" to 45.0),
        )

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(setOf("first_workout", "pr_first"), decoded.seenAchievements)
        assertEquals(mapOf("squat" to 60.0, "bench" to 45.0), decoded.goalWeightsKg)
    }

    @Test
    fun `round trip keeps per exercise increment overrides`() {
        val data = AppData(
            onboardingDone = true,
            incrementOverridesKg = mapOf("squat" to 5.0, "bench" to 0.0),
        )

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(mapOf("squat" to 5.0, "bench" to 0.0), decoded.incrementOverridesKg)
    }

    @Test
    fun `decoding legacy data uses monday wednesday friday schedule`() {
        val decoded = AppDataCodec.decode("{}")

        assertEquals(ScheduleMode.WEEKDAYS, decoded.schedule.mode)
        assertEquals(setOf(1, 3, 5), decoded.schedule.normalizedWeekdays)
        assertEquals(emptySet<String>(), decoded.seenAchievements)
        assertEquals(emptyMap<String, Double>(), decoded.goalWeightsKg)
    }

    @Test
    fun `decoding legacy nextDay and programDay still works`() {
        val legacy = """
            {
              "nextDay": "B",
              "onboardingDone": true,
              "activeWorkout": { "programDay": "B", "startedAt": 1000 },
              "history": [
                { "id": 5, "programDay": "A", "startedAt": 1, "finishedAt": 2, "entries": [] }
              ]
            }
        """.trimIndent()

        val decoded = AppDataCodec.decode(legacy)

        assertEquals(1, decoded.nextDayIndex)
        assertEquals(1, decoded.activeWorkout?.dayIndex)
        assertEquals(0, decoded.history.first().dayIndex)
        assertEquals(DEFAULT_PROGRAM_ID, decoded.activeProgramId)
    }

    @Test
    fun `decoding empty json falls back to defaults`() {
        val decoded = AppDataCodec.decode("{}")

        assertEquals(0, decoded.nextDayIndex)
        assertEquals(DEFAULT_PROGRAM_ID, decoded.activeProgramId)
        assertEquals(emptyMap<String, String>(), decoded.customPrograms)
        assertEquals(AppData.defaultProgress(), decoded.progress)
        assertNull(decoded.activeWorkout)
        assertEquals(0, decoded.history.size)
        assertNull(decoded.profile)
        assertEquals(false, decoded.onboardingDone)
        assertNull(decoded.cycle)
    }

    @Test
    fun `legacy custom accessory ids move to the built in library ids`() {
        val data = AppData(
            onboardingDone = true,
            progress = AppData.defaultProgress() + mapOf(
                "custom-plank" to ExerciseProgress(0.0, targetValue = 45),
                "custom-dumbbell-bench-press" to ExerciseProgress(12.5),
            ),
            history = listOf(
                WorkoutSession(
                    id = 1,
                    dayIndex = 0,
                    dayTitle = "Day 1",
                    startedAt = 1,
                    finishedAt = 2,
                    entries = listOf(
                        SessionEntry(
                            exerciseId = "custom-dumbbell-bench-press",
                            weightKg = 12.5,
                            completedSets = 3,
                            targetSets = 3,
                            targetReps = 8,
                            failed = false,
                            nextWeightKg = 12.5,
                            exerciseName = "Dumbbell Bench Press",
                        ),
                    ),
                ),
            ),
            activeWorkout = ActiveWorkout(
                dayIndex = 0,
                startedAt = 10,
                completedSets = mapOf("custom-plank" to 1),
                failedExercises = setOf("custom-leg-press"),
            ),
            cycle = ProgramCycle(
                startedAt = 0,
                startDay = ProgramDay.A,
                startWeightsKg = mapOf("squat" to 20.0, "custom-dumbbell-row" to 10.0),
            ),
            goalWeightsKg = mapOf("custom-leg-press" to 80.0),
            incrementOverridesKg = mapOf("custom-dumbbell-curl" to 2.5),
        )

        val decoded = AppDataCodec.decode(AppDataCodec.encode(data))

        assertEquals(45, decoded.progress.getValue("plank").targetValue)
        assertEquals(12.5, decoded.progress.getValue("db-bench").weightKg, 0.001)
        assertNull(decoded.progress["custom-plank"])
        assertEquals("db-bench", decoded.history.first().entries.first().exerciseId)
        assertEquals("exercise.db-bench", decoded.history.first().entries.first().exerciseNameKey)
        assertEquals(setOf("plank"), decoded.activeWorkout?.completedSets?.keys)
        assertEquals(setOf("leg-press"), decoded.activeWorkout?.failedExercises)
        assertEquals(10.0, decoded.cycle?.startWeightsKg?.get("db-row") ?: 0.0, 0.001)
        assertEquals(80.0, decoded.goalWeightsKg.getValue("leg-press"), 0.001)
        assertEquals(2.5, decoded.incrementOverridesKg.getValue("db-curl"), 0.001)
    }

    private fun activeWorkout(data: AppData): ActiveWorkout? = data.activeWorkout
}
