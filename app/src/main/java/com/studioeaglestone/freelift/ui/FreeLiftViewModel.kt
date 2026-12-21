package com.studioeaglestone.freelift.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.studioeaglestone.freelift.content.ContentCatalog
import com.studioeaglestone.freelift.content.ContentCheckResult
import com.studioeaglestone.freelift.content.ContentProgression
import com.studioeaglestone.freelift.content.ContentRepository
import com.studioeaglestone.freelift.content.PendingContentUpdate
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.AppDataCodec
import com.studioeaglestone.freelift.core.CycleMath
import com.studioeaglestone.freelift.core.CycleWeightMode
import com.studioeaglestone.freelift.core.DEFAULT_PROGRAM_ID
import com.studioeaglestone.freelift.core.DeloadPhase
import com.studioeaglestone.freelift.core.MADCOW_PROGRAM_ID
import com.studioeaglestone.freelift.core.EquipmentProfile
import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.ExerciseCatalog
import com.studioeaglestone.freelift.core.Achievement
import com.studioeaglestone.freelift.core.ExerciseProgress
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.HistoryStats
import com.studioeaglestone.freelift.core.LegacyBrandCleanup
import com.studioeaglestone.freelift.core.LevelCalculator
import com.studioeaglestone.freelift.core.LevelRank
import com.studioeaglestone.freelift.core.StrengthLevel
import com.studioeaglestone.freelift.core.LocaleTags
import com.studioeaglestone.freelift.core.OneRepMaxCalculator
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.ProgramScriptImport
import com.studioeaglestone.freelift.core.ProgramDay
import com.studioeaglestone.freelift.core.ProgramSummary
import com.studioeaglestone.freelift.core.ProgramTemplateEditor
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.RestTimerRules
import com.studioeaglestone.freelift.core.RoadmapAdvisor
import com.studioeaglestone.freelift.core.RoadmapProgress
import com.studioeaglestone.freelift.core.RoadmapRecommendation
import com.studioeaglestone.freelift.core.TemplateClipboard
import com.studioeaglestone.freelift.core.RoadmapStage
import com.studioeaglestone.freelift.core.ScheduleMode
import com.studioeaglestone.freelift.core.TemplateError
import com.studioeaglestone.freelift.core.UserProfile
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutEngine
import com.studioeaglestone.freelift.core.WorkoutInsights
import com.studioeaglestone.freelift.core.WorkoutImport
import com.studioeaglestone.freelift.core.WorkoutImportResult
import com.studioeaglestone.freelift.core.WorkoutProgram
import com.studioeaglestone.freelift.core.WorkoutScheduleSettings
import com.studioeaglestone.freelift.core.WorkoutSession
import com.studioeaglestone.freelift.core.incrementFor
import com.studioeaglestone.freelift.core.isAdvancedProgram
import com.studioeaglestone.freelift.core.loadAdjustedWeightKg
import com.studioeaglestone.freelift.core.roadmapStageForProgramId
import com.studioeaglestone.freelift.core.roadmapStageProgramId
import com.studioeaglestone.freelift.core.weightFor
import com.studioeaglestone.freelift.data.AppDataStore
import com.studioeaglestone.freelift.data.BackupSettingsCodec
import com.studioeaglestone.freelift.data.FailureMode
import com.studioeaglestone.freelift.data.TrainingPreset
import com.studioeaglestone.freelift.data.ProgramTemplateRepository
import com.studioeaglestone.freelift.data.ReminderScheduler
import com.studioeaglestone.freelift.data.RestNotifier
import com.studioeaglestone.freelift.data.SettingsStore
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.data.cycleWeeksFor
import com.studioeaglestone.freelift.data.effectiveCycleIncreaseKg
import com.studioeaglestone.freelift.data.withPreset
import com.studioeaglestone.freelift.i18n.LanguageRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ProgramSaveResult(
    val id: String?,
    val errors: List<TemplateError>,
) {
    val success: Boolean get() = id != null
}

/** Saved state used by Undo after a confirmed roadmap stage change. */
data class StageChangeSnapshot(
    val programId: String,
    val settings: UserSettings,
    val stage: RoadmapStage,
    val nextDayIndex: Int,
)

class FreeLiftViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = AppDataStore(application)
    private val settingsStore = SettingsStore(application)
    private val templateRepository = ProgramTemplateRepository()
    private val languageRepository = LanguageRepository.getInstance(application)
    private val contentRepository = ContentRepository.getInstance(application)
    private val exerciseCatalog: ExerciseCatalog
        get() = languageRepository.state.value.exerciseCatalog
    private val restNotifier = RestNotifier(application)
    private val engine = WorkoutEngine()

    private var activeLocale: String = LocaleTags.FALLBACK

    var contentCatalog: ContentCatalog by mutableStateOf(contentRepository.state.value)
        private set
    var data: AppData by mutableStateOf(loadData())
        private set
    var settings: UserSettings by mutableStateOf(settingsStore.load())
        private set
    var restRemainingSeconds: Int? by mutableStateOf(null)
        private set
    var restAfterFailed: Boolean by mutableStateOf(false)
        private set
    var lastFinishedSession: WorkoutSession? by mutableStateOf(null)
        private set
    var newlyUnlockedAchievements: List<Achievement> by mutableStateOf(emptyList())
        private set
    var lastStageChange: StageChangeSnapshot? by mutableStateOf(null)
        private set
    /** Set when the last finished workout moved the user to a higher strength level. */
    var justReachedLevel: LevelRank? by mutableStateOf(null)
        private set

    private var restJob: Job? = null
    private var restEndAtMillis: Long? = null

    init {
        restoreRestTimer()
        syncReminder()
        viewModelScope.launch {
            contentRepository.state.collect { catalog -> contentCatalog = catalog }
        }
    }

    fun setLocale(locale: String) {
        activeLocale = locale
    }

    fun availablePrograms(locale: String): List<ProgramSummary> =
        templateRepository.summaries(
            data.customPrograms,
            locale,
            exerciseCatalog,
            languageRepository.builtInTemplatesFor(locale),
            languageRepository.builtInTemplatesFor(LocaleTags.FALLBACK),
            contentCatalog.programs,
        )

    fun achievements(locale: String, now: Long): List<Achievement> =
        HistoryStats.achievements(data, now, contentCatalog.achievements, locale)

    suspend fun checkContentUpdate(force: Boolean = false): ContentCheckResult =
        contentRepository.checkForUpdate(force)

    suspend fun installContentUpdate(pending: PendingContentUpdate): Boolean =
        contentRepository.installUpdate(pending)

    fun declineContentUpdate(pending: PendingContentUpdate) {
        contentRepository.declineUpdate(pending)
    }

    fun program(id: String, locale: String): WorkoutProgram? {
        val custom = data.customPrograms[id]
        if (custom != null) {
            return ProgramTemplateParser.parse(id, custom, locale, exerciseCatalog).program
        }
        return parseBuiltInProgram(id, locale)
    }

    fun activeProgram(locale: String = activeLocale): WorkoutProgram {
        return program(data.activeProgramId, locale)
            ?: program(DEFAULT_PROGRAM_ID, locale)
            ?: WorkoutProgram(id = DEFAULT_PROGRAM_ID, name = "Base 5×5", description = "", days = emptyList())
    }

    fun baseProgram(id: String, locale: String): WorkoutProgram =
        program(id, locale) ?: activeProgram(locale)

    fun templateText(id: String, locale: String): String? =
        data.customPrograms[id]
            ?: languageRepository.builtInTemplatesFor(locale)[id]
            ?: contentCatalog.programs.firstOrNull { it.id == id }?.template(locale, exerciseCatalog)?.text

    /** Template text with built-in exercise names replaced by stable IDs for sharing. */
    fun portableTemplateText(id: String, locale: String): String? =
        templateText(id, locale)?.let { TemplateClipboard.toPortable(it, locale, exerciseCatalog) }

    /** Current strength level from recorded lifts (or starting weights before the first record). */
    fun strengthLevel(): StrengthLevel = LevelCalculator.evaluate(
        profile = data.profile,
        currentWeightsKg = Exercises.all.associate { exercise -> exercise.id to data.weightFor(exercise) },
        evidence = HistoryStats.liftEvidence(data),
        highestRank = data.highestLevel,
    )

    /** Provisional level preview shown on the onboarding result step. */
    fun startLevel(profile: UserProfile, weightsKg: Map<String, Double>): StrengthLevel =
        LevelCalculator.evaluate(
            profile = profile,
            currentWeightsKg = weightsKg,
            evidence = emptyMap(),
            highestRank = null,
        )

    /** Updates age, sex and bodyweight used by the level comparison. History does not change. */
    fun updateProfile(age: Int, sex: com.studioeaglestone.freelift.core.Sex, bodyWeightKg: Double): Boolean {
        if (age !in 14..80 || bodyWeightKg < 30.0 || bodyWeightKg > 250.0) return false
        val current = data.profile ?: UserProfile(
            age = age,
            sex = sex,
            bodyWeightKg = bodyWeightKg,
            experience = com.studioeaglestone.freelift.core.Experience.NEW,
        )
        val updated = current.copy(age = age, sex = sex, bodyWeightKg = bodyWeightKg)
        update(applyLevelProgress(data.copy(profile = updated)))
        return true
    }

    private fun applyLevelProgress(source: AppData): AppData {
        val weights = Exercises.all.associate { exercise -> exercise.id to source.weightFor(exercise) }
        val level = LevelCalculator.evaluate(
            profile = source.profile,
            currentWeightsKg = weights,
            evidence = HistoryStats.liftEvidence(source),
            highestRank = source.highestLevel,
        )
        if (level.insufficient) return source
        val highest = LevelRank.highest(source.highestLevel, level.rank) ?: level.rank
        return source.copy(highestLevel = highest)
    }

    fun completeOnboarding(profile: UserProfile, weightsKg: Map<String, Double>) {
        val progress = Exercises.all.associate { exercise ->
            exercise.id to ExerciseProgress(weightsKg[exercise.id] ?: exercise.defaultWeightKg)
        }
        val startWeights = Exercises.all.associate { exercise ->
            exercise.id to (weightsKg[exercise.id] ?: exercise.defaultWeightKg)
        }
        update(
            data.copy(
                profile = profile,
                onboardingDone = true,
                progress = progress,
                nextDayIndex = 0,
                activeProgramId = DEFAULT_PROGRAM_ID,
                roadmapStage = RoadmapStage.BEGINNER,
                highestStage = RoadmapStage.highest(data.highestStage, RoadmapStage.BEGINNER),
                cycle = CycleMath.newCycle(now(), startDay = ProgramDay.A, startWeightsKg = startWeights),
            ),
        )
        update(applyLevelProgress(data))
        applyOnboardingStyle()
        syncReminder()
    }

    fun skipOnboarding() {
        update(
            CycleMath.ensureCycle(
                data.copy(
                    onboardingDone = true,
                    roadmapStage = RoadmapStage.BEGINNER,
                    highestStage = RoadmapStage.highest(data.highestStage, RoadmapStage.BEGINNER),
                ),
                now(),
            ),
        )
        applyOnboardingStyle()
        syncReminder()
    }

    /** Every new user starts on the Beginner route with the default linear 5×5 rules. */
    private fun applyOnboardingStyle() {
        val updated = settings.withPreset(TrainingPreset.BEGINNER_5X5)
        settingsStore.save(updated)
        settings = updated
    }

    fun saveCustomProgram(
        existingId: String?,
        text: String,
        locale: String,
        programName: String = "",
        originProgramId: String? = null,
    ): ProgramSaveResult {
        val normalized = TemplateClipboard.normalize(text)
        if (!TemplateClipboard.fitsLimits(normalized)) {
            return ProgramSaveResult(id = null, errors = listOf(TemplateError(1, "editor.too_large")))
        }
        val existingCustomId = existingId?.takeIf { data.customPrograms.containsKey(it) }
        val id = existingCustomId ?: "custom-${now()}"
        val title = LegacyBrandCleanup.cleanText(programName.trim())
        val scriptDays = ProgramScriptImport.parse(normalized)
        val rawSourceText = if (scriptDays != null) {
            if (title.isEmpty()) {
                return ProgramSaveResult(id = null, errors = listOf(TemplateError(1, "editor.name_required")))
            }
            ProgramScriptImport.toFreeLiftTemplate(scriptDays, title, "")
        } else if (title.isNotEmpty()) {
            overrideTemplateName(normalized, title)
        } else {
            normalized
        }
        val sourceText = LegacyBrandCleanup.cleanTemplate(rawSourceText)
        val result = ProgramTemplateParser.parse(id, sourceText, locale, exerciseCatalog)
        if (!result.isValid) return ProgramSaveResult(id = null, errors = result.errors)
        val program = result.program ?: return ProgramSaveResult(id = null, errors = result.errors)
        val origins = when {
            existingCustomId != null -> data.customProgramOrigins
            originProgramId != null -> data.customProgramOrigins + (id to originProgramId)
            else -> data.customProgramOrigins
        }
        var updated = data.copy(
            customPrograms = data.customPrograms + (id to sourceText),
            customProgramOrigins = origins,
        )
        val activeWorkout = data.activeWorkout
        if (scriptDays != null) {
            val referenceDay = if (activeWorkout != null && data.activeProgramId == id) {
                activeWorkout.dayIndex
            } else {
                0
            }
            updated = withScriptWeights(updated, program, scriptDays, referenceDay)
        }
        update(updated)
        return ProgramSaveResult(id = id, errors = emptyList())
    }

    /**
     * Replaces one exercise in the active program from the Programs tab.
     * A built-in program is copied into My programs and becomes active; a custom
     * program is edited in place. History and the weights of other exercises stay.
     */
    fun swapActiveExercise(
        dayIndex: Int,
        exerciseIndex: Int,
        newName: String,
        locale: String,
    ): ProgramSaveResult {
        if (data.activeWorkout != null) return ProgramSaveResult(id = null, errors = emptyList())
        val sourceId = data.activeProgramId
        val isCustom = sourceId in data.customPrograms
        val sourceText = templateText(sourceId, locale)
        val edited = sourceText?.let {
            ProgramTemplateEditor.replaceExerciseName(it, dayIndex, exerciseIndex, newName)
        }
        if (edited == null) {
            return ProgramSaveResult(
                id = null,
                errors = listOf(
                    TemplateError(1, "template.error.exercise_format", mapOf("text" to newName)),
                ),
            )
        }
        val preview = ProgramTemplateParser.parse(
            if (isCustom) sourceId else "custom-swap-preview",
            edited,
            locale,
            exerciseCatalog,
        )
        if (!preview.isValid) return ProgramSaveResult(id = null, errors = preview.errors)
        val saved = saveCustomProgram(
            existingId = if (isCustom) sourceId else null,
            text = edited,
            locale = locale,
            programName = "",
            originProgramId = if (isCustom) null else sourceId,
        )
        if (saved.id == null) return saved
        if (!isCustom) {
            if (!activateProgram(saved.id, locale)) {
                return ProgramSaveResult(id = null, errors = emptyList())
            }
        } else {
            val parsed = program(saved.id, locale) ?: preview.program
            if (parsed != null) {
                val missing = parsed.allExercises()
                    .filter { it.id !in data.progress }
                    .associate { it.id to ExerciseProgress(it.defaultWeightKg) }
                if (missing.isNotEmpty()) update(data.copy(progress = data.progress + missing))
            }
        }
        return saved
    }

    fun deleteCustomProgram(id: String) {
        if (id !in data.customPrograms) return
        val wasActive = data.activeProgramId == id
        update(
            data.copy(
                customPrograms = data.customPrograms - id,
                customProgramOrigins = data.customProgramOrigins - id,
                activeProgramId = if (wasActive) DEFAULT_PROGRAM_ID else data.activeProgramId,
                nextDayIndex = if (wasActive) 0 else data.nextDayIndex,
            ),
        )
        syncReminder()
    }

    fun activateProgram(id: String, locale: String): Boolean {
        val activeWorkout = data.activeWorkout
        val hasActiveProgress = activeWorkout != null &&
            (activeWorkout.completedSets.isNotEmpty() || activeWorkout.failedExercises.isNotEmpty())
        if (hasActiveProgress) return false
        val parsed = program(id, locale) ?: return false
        val progress = data.progress + parsed.allExercises()
            .filter { it.id !in data.progress }
            .associate { exercise -> exercise.id to ExerciseProgress(exercise.defaultWeightKg) }
        lastStageChange = null
        val stage = roadmapStageForProgramId(id)
        update(
            data.copy(
                activeProgramId = id,
                nextDayIndex = parsed.normalizedDayIndex(data.nextDayIndex),
                progress = progress,
                activeWorkout = null,
                roadmapStage = stage ?: data.roadmapStage,
                highestStage = stage?.let { RoadmapStage.highest(data.highestStage, it) } ?: data.highestStage,
            ),
        )
        syncReminder()
        return true
    }

    /** True when the active program is weekly or 4-week cycle progression, including copies. */
    private fun usesWeeklyProgression(): Boolean {
        val activeId = data.activeProgramId
        val weeklyContentIds = contentCatalog.programs
            .filter { it.progression == ContentProgression.WEEKLY }
            .map { it.id }
            .toSet()
        return activeId == MADCOW_PROGRAM_ID ||
            data.customProgramOrigins[activeId] == MADCOW_PROGRAM_ID ||
            isAdvancedProgram(activeId, data.customProgramOrigins) ||
            activeId in weeklyContentIds ||
            data.customProgramOrigins[activeId] in weeklyContentIds
    }

    /** First stalled weighted exercise in the active program, for the roadmap hint. */
    fun stalledExercise(locale: String): Exercise? =
        RoadmapAdvisor.stalledExercise(data, activeProgram(locale))

    /** Current stage block progress and weights, for the roadmap progress bar. */
    fun roadmapProgress(locale: String, nowMillis: Long = System.currentTimeMillis()): RoadmapProgress =
        RoadmapAdvisor.progress(data, activeProgram(locale), data.roadmapStage, nowMillis)

    /** Next-stage suggestion from level, stall and block progress; null when staying is fine. */
    fun roadmapRecommendation(
        locale: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): RoadmapRecommendation? {
        val program = activeProgram(locale)
        val progress = RoadmapAdvisor.progress(data, program, data.roadmapStage, nowMillis)
        val level = strengthLevel()
        return RoadmapAdvisor.recommend(
            currentStage = data.roadmapStage,
            levelRank = level.rank.takeUnless { level.insufficient },
            stalled = RoadmapAdvisor.stalledExercise(data, program) != null,
            progress = progress,
        )
    }

    /**
     * Moves to an implemented stage after confirmation: activates its built-in program and
     * applies its rule set. History, goals, increments, custom programs, schedule, and
     * equipment stay. The previous snapshot is kept for Undo.
     */
    fun changeStage(target: RoadmapStage, locale: String): Boolean {
        val programId = roadmapStageProgramId(target) ?: return false
        val active = data.activeWorkout
        if (active != null && (active.completedSets.isNotEmpty() || active.failedExercises.isNotEmpty())) {
            return false
        }
        val parsed = program(programId, locale) ?: return false
        val snapshot = StageChangeSnapshot(
            programId = data.activeProgramId,
            settings = settings,
            stage = data.roadmapStage,
            nextDayIndex = data.nextDayIndex,
        )
        val updatedSettings = settings.withPreset(TrainingPreset.BEGINNER_5X5)
        settingsStore.save(updatedSettings)
        settings = updatedSettings
        val progress = data.progress + parsed.allExercises()
            .filter { it.id !in data.progress }
            .associate { exercise -> exercise.id to ExerciseProgress(exercise.defaultWeightKg) }
        update(
            data.copy(
                activeProgramId = programId,
                nextDayIndex = parsed.normalizedDayIndex(data.nextDayIndex),
                progress = progress,
                activeWorkout = null,
                roadmapStage = target,
                highestStage = RoadmapStage.highest(data.highestStage, target),
            ),
        )
        lastStageChange = snapshot
        syncReminder()
        return true
    }

    /** Restores the program, style settings, and stage from before the last stage change. */
    fun undoStageChange(): Boolean {
        val snapshot = lastStageChange ?: return false
        if (data.activeWorkout != null) return false
        settingsStore.save(snapshot.settings)
        settings = snapshot.settings
        update(
            data.copy(
                activeProgramId = snapshot.programId,
                roadmapStage = snapshot.stage,
                nextDayIndex = snapshot.nextDayIndex,
                activeWorkout = null,
            ),
        )
        lastStageChange = null
        syncReminder()
        return true
    }

    private fun overrideTemplateName(text: String, name: String): String {
        val lines = text.lines().toMutableList()
        val firstDay = lines.indexOfFirst { it.trim().startsWith("##") }.let { if (it < 0) lines.size else it }
        val nameIndex = (0 until firstDay).firstOrNull { lines[it].trim().lowercase().startsWith("name:") }
        if (nameIndex != null) {
            lines[nameIndex] = "name: $name"
        } else {
            lines.add(0, "name: $name")
        }
        return lines.joinToString("\n")
    }

    private fun withScriptWeights(
        source: AppData,
        program: WorkoutProgram,
        scriptDays: List<com.studioeaglestone.freelift.core.ProgramScriptDay>,
        referenceDayIndex: Int,
    ): AppData {
        val preferredDay = referenceDayIndex.coerceAtLeast(0)
        val dayOrder = listOf(preferredDay) + program.days.indices.filter { it != preferredDay }
        val weightUpdates = mutableMapOf<String, Double>()
        for (dayIndex in dayOrder) {
            val scriptDay = scriptDays.getOrNull(dayIndex) ?: continue
            val programDay = program.days.getOrNull(dayIndex) ?: continue
            programDay.exercises.forEachIndexed { exerciseIndex, exercise ->
                if (exercise.type != ExerciseType.WEIGHT_REPS) return@forEachIndexed
                if (exercise.id in weightUpdates) return@forEachIndexed
                val scriptExercise = scriptDay.exercises.getOrNull(exerciseIndex) ?: return@forEachIndexed
                val value = scriptExercise.weightValue ?: return@forEachIndexed
                val kg = WeightMath.toKg(value, WeightUnit.fromCode(scriptExercise.weightUnit))
                if (kg > 0.0) weightUpdates[exercise.id] = kg
            }
        }
        val progress = source.progress.toMutableMap()
        weightUpdates.forEach { (id, kg) ->
            val current = progress[id] ?: ExerciseProgress(kg)
            progress[id] = current.copy(weightKg = kg, consecutiveFailures = 0)
        }
        return source.copy(progress = progress)
    }

    fun setScheduleMode(mode: ScheduleMode) {
        updateSchedule { it.copy(mode = mode) }
    }

    fun toggleScheduleWeekday(day: Int) {
        if (day !in 1..7) return
        updateSchedule { schedule ->
            val current = schedule.normalizedWeekdays
            val next = if (day in current) {
                if (current.size <= 1) current else current - day
            } else {
                current + day
            }
            schedule.copy(weekdays = next)
        }
    }

    fun setScheduleIntervalDays(days: Int) {
        updateSchedule { it.copy(intervalDays = days.coerceIn(1, 7)) }
    }

    private fun updateSchedule(transform: (WorkoutScheduleSettings) -> WorkoutScheduleSettings) {
        update(reconciled(data.copy(schedule = transform(data.schedule))))
        syncReminder()
    }

    fun resetAll() {
        stopRestTimer()
        lastFinishedSession = null
        newlyUnlockedAchievements = emptyList()
        lastStageChange = null
        settingsStore.clear()
        settings = UserSettings()
        languageRepository.resetAll()
        contentRepository.resetAll()
        contentCatalog = contentRepository.state.value
        activeLocale = languageRepository.systemLocale()
        update(AppData())
        syncReminder()
    }

    fun isDeloadActive(): Boolean =
        PeriodizationCalculator.isDeloadPhase(data, settings.periodicDeloadEnabled)

    /** Current working weight shown in the workout, including the planned recovery-week load. */
    fun workingWeightKg(exercise: Exercise): Double {
        val base = if (isDeloadActive()) {
            PeriodizationCalculator.deloadWorkingWeight(data, exercise, settings.unit)
        } else {
            data.weightFor(exercise)
        }
        return loadAdjustedWeightKg(base, exercise, settings.unit)
    }

    fun displayExercises(program: WorkoutProgram, dayIndex: Int): List<Exercise> {
        val exercises = program.exercisesFor(dayIndex)
        return if (isDeloadActive()) {
            exercises.map { it.copy(sets = PeriodizationCalculator.deloadSets(it.sets)) }
        } else {
            exercises
        }
    }

    private fun workoutProgram(): WorkoutProgram =
        PeriodizationCalculator.withDeloadSets(activeProgram(), isDeloadActive())

    private fun reconciled(source: AppData): AppData = PeriodizationCalculator.reconcile(
        source,
        periodicDeloadEnabled = settings.periodicDeloadEnabled,
        trainingWeeks = settings.cycleWeeksFor(source.activeProgramId),
        deloadWeeks = settings.deloadWeeks,
        now = now(),
    )

    private fun cycleWeeks(): Int = settings.cycleWeeksFor(data.activeProgramId)

    fun startWorkout() {
        val current = reconciled(data)
        val finishedBlock = current.deloadBlock
        val startsNewCycle = settings.periodicDeloadEnabled &&
            finishedBlock?.phase == DeloadPhase.COMPLETE
        val prepared = PeriodizationCalculator.startNextBlockAfterComplete(
            current,
            settings.periodicDeloadEnabled,
            now(),
        )
        val withCycleWeights = if (startsNewCycle) {
            val previousStart = PeriodizationCalculator.cycleStartWeights(current, finishedBlock)
            val increaseKg = if (settings.cycleWeightMode == CycleWeightMode.HIGHER) {
                WeightMath.roundToIncrement(settings.effectiveCycleIncreaseKg(equipmentProfile()), settings.unit)
            } else if (settings.nextCycleIncreaseEnabled) {
                settings.cycleIncreaseSteps
                    .coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS) *
                    WeightMath.incrementKg(settings.unit)
            } else {
                0.0
            }
            val weightedIds = (Exercises.all + activeProgram().allExercises())
                .filter { it.type == ExerciseType.WEIGHT_REPS }
                .map { it.id }
                .toSet()
            PeriodizationCalculator.withCycleStartWeights(
                data = prepared,
                previousStartWeightsKg = previousStart,
                weightedExerciseIds = weightedIds,
                mode = settings.cycleWeightMode,
                increaseKg = increaseKg,
                unit = settings.unit,
            )
        } else {
            prepared
        }
        update(engine.startWorkout(withCycleWeights, now()))
    }

    fun completeSet(exerciseId: String, reps: Int? = null) {
        val program = workoutProgram()
        val before = data.activeWorkout?.completedSets?.get(exerciseId) ?: 0
        val updated = engine.completeSet(data, exerciseId, now(), program, reps)
        val after = updated.activeWorkout?.completedSets?.get(exerciseId) ?: 0
        update(updated)
        if (after > before) {
            val active = updated.activeWorkout
            if (active == null) {
                stopRestTimer()
                return
            }
            val exercises = program.exercisesFor(active.dayIndex)
            if (!WorkoutInsights.hasRemainingSets(exercises, active)) {
                stopRestTimer()
                return
            }
            val exercise = exercises.firstOrNull { it.id == exerciseId }
            val afterFailed = exerciseId in active.failedExercises
            val baseRest = exercise?.restSeconds ?: settings.restSeconds
            val seconds = RestTimerRules.durationSeconds(baseRest, afterFailed)
            startRestTimer(seconds, afterFailed)
        }
    }

    fun setCompletedReps(exerciseId: String, setIndex: Int, reps: Int) {
        val program = workoutProgram()
        val updated = engine.setCompletedReps(data, exerciseId, setIndex, reps, now(), program)
        if (updated != data) update(updated)
    }

    fun addExtraSet(exerciseId: String) {
        val program = workoutProgram()
        val updated = engine.addExtraSet(data, exerciseId, now(), program)
        if (updated == data) return
        update(updated)
        val active = updated.activeWorkout ?: return
        val exercises = program.exercisesFor(active.dayIndex)
        if (!WorkoutInsights.hasRemainingSets(exercises, active)) return
        if (restRemainingSeconds == null) {
            val exercise = exercises.firstOrNull { it.id == exerciseId }
            val afterFailed = exerciseId in active.failedExercises
            val baseRest = exercise?.restSeconds ?: settings.restSeconds
            startRestTimer(RestTimerRules.durationSeconds(baseRest, afterFailed), afterFailed)
        }
    }

    fun removeExtraSet(exerciseId: String) {
        val program = workoutProgram()
        val updated = engine.removeExtraSet(data, exerciseId, now(), program)
        if (updated == data) return
        update(updated)
        val active = updated.activeWorkout ?: run {
            stopRestTimer()
            return
        }
        val exercises = program.exercisesFor(active.dayIndex)
        if (!WorkoutInsights.hasRemainingSets(exercises, active)) stopRestTimer()
    }

    fun removeCompletedExtraSet(exerciseId: String, setIndex: Int) {
        val program = workoutProgram()
        val updated = engine.removeCompletedExtraSet(data, exerciseId, setIndex, now(), program)
        if (updated == data) return
        update(updated)
        val active = updated.activeWorkout ?: run {
            stopRestTimer()
            return
        }
        val exercises = program.exercisesFor(active.dayIndex)
        if (!WorkoutInsights.hasRemainingSets(exercises, active)) stopRestTimer()
    }

    fun completeWarmupSet(exerciseId: String) {
        val program = workoutProgram()
        val before = data.activeWorkout?.completedWarmupSets?.get(exerciseId) ?: 0
        val dayIndex = data.activeWorkout?.dayIndex ?: data.nextDayIndex
        val workingWeight = program.exercisesFor(dayIndex)
            .firstOrNull { it.id == exerciseId }
            ?.let { workingWeightKg(it) }
        val updated = engine.completeWarmupSet(
            data,
            exerciseId,
            now(),
            program,
            settings.unit,
            workingWeightKg = workingWeight,
            barWeightKg = equipmentBarKg(settings.unit),
        )
        val after = updated.activeWorkout?.completedWarmupSets?.get(exerciseId) ?: 0
        update(updated)
        if (after > before) {
            val active = updated.activeWorkout
            val exercises = program.exercisesFor(active?.dayIndex ?: dayIndex)
            if (active != null && WorkoutInsights.hasRemainingSets(exercises, active)) {
                startRestTimer(RestTimerRules.WARMUP_REST_SECONDS, afterFailed = false)
            } else {
                stopRestTimer()
            }
        }
    }

    fun toggleFailed(exerciseId: String) {
        update(engine.toggleFailed(data, exerciseId, now(), workoutProgram()))
    }

    fun adjustWeight(exerciseId: String, direction: Int) {
        val exercise: Exercise = activeProgram().allExercises().firstOrNull { it.id == exerciseId }
            ?: Exercises.byId(exerciseId)
            ?: return
        val delta = direction * WeightMath.incrementKg(settings.unit)
        update(
            engine.adjustWeight(
                data,
                exercise,
                delta,
                settings.unit,
                barWeightKg = equipmentBarKg(settings.unit),
            ),
        )
    }

    fun setExerciseIncrement(exerciseId: String, incrementKg: Double) {
        val safe = if (incrementKg.isFinite() && incrementKg > 0.0) incrementKg else 0.0
        update(data.copy(incrementOverridesKg = data.incrementOverridesKg + (exerciseId to safe)))
    }

    fun cancelWorkout() {
        if (data.activeWorkout == null) return
        stopRestTimer()
        update(engine.cancelWorkout(data))
    }

    fun finishWorkout() {
        val finishedAt = now()
        val wasDeload = isDeloadActive()
        val program = if (wasDeload) workoutProgram() else activeProgram()
        val finishedRaw = engine.finishWorkout(
            data = data,
            now = finishedAt,
            unit = settings.unit,
            program = program,
            weightFor = { exercise -> workingWeightKg(exercise) },
            advanceProgress = !wasDeload,
            increaseOnFailure = settings.failureIncreaseEnabled,
            deloadOnFailure = settings.failureDeloadEnabled,
            recoveryWeek = wasDeload,
            weeklyProgram = usesWeeklyProgression() && !wasDeload,
            advancedProgram = isAdvancedProgram(data.activeProgramId, data.customProgramOrigins),
            barWeightKg = equipmentBarKg(settings.unit),
        )
        if (finishedRaw == data) return
        val finished = PeriodizationCalculator.onWorkoutFinished(
            before = data,
            after = finishedRaw,
            periodicDeloadEnabled = settings.periodicDeloadEnabled,
            trainingWeeks = cycleWeeks(),
            deloadWeeks = settings.deloadWeeks,
        )
        val leveled = applyLevelProgress(finished)
        val latestSession = leveled.history.firstOrNull()
        // Deload sessions use lighter weights and fewer sets, so they must not lower stored 1RM records.
        val progressed = if (settings.oneRepMaxAutoEstimate && latestSession != null && !wasDeload) {
            OneRepMaxCalculator.withAutoRecords(leveled, latestSession, finishedAt)
        } else {
            leveled
        }
        justReachedLevel = if (progressed.highestLevel != finished.highestLevel) {
            progressed.highestLevel
        } else {
            null
        }
        stopRestTimer()
        update(progressed)
        lastFinishedSession = progressed.history.first()
        newlyUnlockedAchievements = HistoryStats.achievements(
            finished,
            finishedAt,
            contentCatalog.achievements,
            activeLocale,
        ).filter { it.unlocked && it.id !in finished.seenAchievements }
        syncReminder()
    }

    fun startDeloadEarly() {
        update(PeriodizationCalculator.startDeloadEarly(data, settings.periodicDeloadEnabled))
    }

    fun dismissSummary() {
        lastFinishedSession = null
        justReachedLevel = null
        val unlockedIds = newlyUnlockedAchievements.map { it.id }.toSet()
        if (unlockedIds.isNotEmpty()) {
            update(data.copy(seenAchievements = data.seenAchievements + unlockedIds))
        }
        newlyUnlockedAchievements = emptyList()
    }

    fun setGoalWeightKg(exerciseId: String, targetKg: Double?) {
        val goals = data.goalWeightsKg.toMutableMap()
        if (targetKg == null || targetKg <= 0.0) {
            goals.remove(exerciseId)
        } else {
            goals[exerciseId] = WeightMath.roundToIncrement(targetKg, settings.unit)
        }
        update(data.copy(goalWeightsKg = goals))
    }

    fun clearGoal(exerciseId: String) {
        setGoalWeightKg(exerciseId, null)
    }

    fun setReminderEnabled(enabled: Boolean) {
        settingsStore.saveReminderEnabled(enabled)
        settings = settings.copy(reminderEnabled = enabled)
        syncReminder()
    }

    fun setReminderMinuteOfDay(minuteOfDay: Int) {
        val safeMinute = minuteOfDay.coerceIn(0, 23 * 60 + 59)
        settingsStore.saveReminderMinute(safeMinute)
        settings = settings.copy(reminderMinuteOfDay = safeMinute)
        syncReminder()
    }

    fun setUnit(unit: WeightUnit) {
        settingsStore.saveUnit(unit)
        settings = settings.copy(unit = unit)
    }

    fun setRestSeconds(seconds: Int) {
        settingsStore.saveRestSeconds(seconds)
        settings = settings.copy(restSeconds = seconds)
    }

    fun equipmentProfile(unit: WeightUnit = settings.unit): EquipmentProfile =
        if (unit == WeightUnit.KG) settings.equipmentKg else settings.equipmentLb

    /** Saved bar weight in kilograms, so warm-ups and weight limits use the equipment setting. */
    fun equipmentBarKg(unit: WeightUnit = settings.unit): Double =
        WeightMath.toKg(equipmentProfile(unit).barWeight, unit)

    fun setBarWeight(unit: WeightUnit, weight: Double) {
        if (!weight.isFinite() || weight <= 0.0) return
        val profile = equipmentProfile(unit)
        val rounded = EquipmentProfile.roundMilli(weight)
        if (profile.barWeight == rounded) return
        updateEquipment(unit, profile.copy(barWeight = rounded, customized = true))
    }

    fun setPlatePairs(unit: WeightUnit, plateWeight: Double, pairsPerSide: Int) {
        val targetMilli = EquipmentProfile.toMilli(plateWeight)
        val profile = equipmentProfile(unit)
        var changed = false
        val plates = profile.plates.map { stock ->
            if (EquipmentProfile.toMilli(stock.weight) == targetMilli) {
                val pairs = pairsPerSide.coerceIn(0, EquipmentProfile.MAX_PAIRS_PER_SIDE)
                if (pairs != stock.pairsPerSide) changed = true
                stock.copy(pairsPerSide = pairs)
            } else {
                stock
            }
        }
        if (changed) updateEquipment(unit, profile.copy(plates = plates, customized = true))
    }

    fun addPlateSize(unit: WeightUnit, weight: Double, pairsPerSide: Int) {
        if (!weight.isFinite() || weight <= 0.0) return
        val targetMilli = EquipmentProfile.toMilli(weight)
        val profile = equipmentProfile(unit)
        if (profile.plates.any { EquipmentProfile.toMilli(it.weight) == targetMilli }) return
        val stock = com.studioeaglestone.freelift.core.PlateStock(
            weight = EquipmentProfile.roundMilli(weight),
            pairsPerSide = pairsPerSide.coerceIn(0, EquipmentProfile.MAX_PAIRS_PER_SIDE),
        )
        updateEquipment(unit, profile.copy(plates = profile.plates + stock, customized = true))
    }

    fun removePlateSize(unit: WeightUnit, weight: Double) {
        val targetMilli = EquipmentProfile.toMilli(weight)
        val profile = equipmentProfile(unit)
        val remaining = profile.plates.filterNot { EquipmentProfile.toMilli(it.weight) == targetMilli }
        if (remaining.size == profile.plates.size) return
        updateEquipment(unit, profile.copy(plates = remaining, customized = true))
    }

    fun resetEquipment(unit: WeightUnit) {
        updateEquipment(unit, EquipmentProfile.typical(unit))
    }

    private fun updateEquipment(unit: WeightUnit, profile: EquipmentProfile) {
        val safe = EquipmentProfile.sanitize(profile, unit)
        val updated = if (unit == WeightUnit.KG) {
            settings.copy(equipmentKg = safe)
        } else {
            settings.copy(equipmentLb = safe)
        }
        settingsStore.save(updated)
        settings = updated
    }

    fun setWarmupEnabled(enabled: Boolean) {
        settingsStore.saveWarmupEnabled(enabled)
        settings = settings.copy(warmupEnabled = enabled)
    }

    fun setPeriodicDeloadEnabled(enabled: Boolean) {
        val updated = settings.copy(periodicDeloadEnabled = enabled)
        settingsStore.save(updated)
        settings = updated
        update(reconciled(data))
    }

    fun setTrainingWeeks(weeks: Int) {
        val safe = PeriodizationCalculator.normalizedTrainingWeeks(weeks)
        val updated = settings.copy(
            trainingWeeks = safe,
            programTrainingWeeks = settings.programTrainingWeeks + (data.activeProgramId to safe),
        )
        settingsStore.save(updated)
        settings = updated
        update(reconciled(data))
    }

    fun setOneRepMaxAutoEstimate(enabled: Boolean) {
        val updated = settings.copy(oneRepMaxAutoEstimate = enabled)
        settingsStore.save(updated)
        settings = updated
    }

    /** Saves user-entered 1RM values (kg) with the user_input source. */
    fun saveOneRepMaxes(valuesKg: Map<String, Double>) {
        update(OneRepMaxCalculator.withManualRecords(data, valuesKg, now()))
    }

    fun setCycleIncreaseKg(kg: Double) {
        val safe = if (kg.isFinite() && kg > 0.0) {
            WeightMath.roundToIncrement(kg, settings.unit)
        } else {
            0.0
        }
        val updated = settings.copy(cycleIncreaseKg = safe)
        settingsStore.save(updated)
        settings = updated
    }

    fun setDeloadWeeks(weeks: Int) {
        val updated = settings.copy(
            deloadWeeks = PeriodizationCalculator.normalizedDeloadWeeks(weeks),
        )
        settingsStore.save(updated)
        settings = updated
        update(reconciled(data))
    }

    /** Sets the current cycle start date and recounts the finished training workouts since that day. */
    fun setDeloadStartDate(dayMillis: Long) {
        if (!settings.periodicDeloadEnabled || data.deloadBlock == null) return
        val startDay = CycleMath.startOfDayMillis(dayMillis)
        update(reconciled(PeriodizationCalculator.withStartDate(data, startDay)))
    }

    fun setNextCycleIncreaseEnabled(enabled: Boolean) {
        val updated = settings.copy(nextCycleIncreaseEnabled = enabled)
        settingsStore.save(updated)
        settings = updated
    }

    fun setCycleIncreaseSteps(steps: Int) {
        val updated = settings.copy(
            cycleIncreaseSteps = steps.coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS),
        )
        settingsStore.save(updated)
        settings = updated
    }

    fun setRestTimerSoundEnabled(enabled: Boolean) {
        val updated = settings.copy(restTimerSoundEnabled = enabled)
        settingsStore.save(updated)
        settings = updated
    }

    fun setCelebrationAnimationEnabled(enabled: Boolean) {
        val updated = settings.copy(celebrationAnimationEnabled = enabled)
        settingsStore.save(updated)
        settings = updated
    }

    fun setFailureIncreaseEnabled(enabled: Boolean) {
        val updated = settings.copy(failureIncreaseEnabled = enabled)
        settingsStore.save(updated)
        settings = updated
    }

    fun setFailureMode(mode: FailureMode) {
        val updated = when (mode) {
            FailureMode.REPEAT_DELOAD -> settings.copy(
                failureIncreaseEnabled = false,
                failureDeloadEnabled = true,
            )
            FailureMode.REPEAT -> settings.copy(
                failureIncreaseEnabled = false,
                failureDeloadEnabled = false,
            )
            FailureMode.INCREASE -> settings.copy(
                failureIncreaseEnabled = true,
                failureDeloadEnabled = false,
            )
        }
        settingsStore.save(updated)
        settings = updated
    }

    fun setCycleWeightMode(mode: CycleWeightMode) {
        val updated = settings.copy(cycleWeightMode = mode)
        settingsStore.save(updated)
        settings = updated
    }

    fun applyTrainingPreset(preset: TrainingPreset) {
        if (preset == TrainingPreset.CUSTOM) return
        val updated = settings.withPreset(preset)
        settingsStore.save(updated)
        settings = updated
        update(reconciled(data))
    }

    /** Sets the weight added after every workout for all weighted exercises. */
    fun setProgressionSteps(steps: Int) {
        val safe = steps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS)
        val updated = settings.copy(progressionSteps = safe)
        settingsStore.save(updated)
        settings = updated
        val incrementKg = safe * WeightMath.incrementKg(settings.unit)
        val ids = buildSet {
            addAll(Exercises.all.map { it.id })
            addAll(
                activeProgram().allExercises()
                    .filter { it.type == ExerciseType.WEIGHT_REPS }
                    .map { it.id },
            )
            addAll(data.progress.keys)
            addAll(data.incrementOverridesKg.keys)
        }
        update(data.copy(incrementOverridesKg = data.incrementOverridesKg + ids.associateWith { incrementKg }))
    }

    fun incrementKgFor(exerciseId: String): Double {
        val exercise = activeProgram().allExercises().firstOrNull { it.id == exerciseId }
            ?: Exercises.byId(exerciseId)
        return exercise?.let { data.incrementFor(it, settings.unit) } ?: WeightMath.incrementKg(settings.unit)
    }

    fun updateHistorySession(session: WorkoutSession) {
        if (data.history.none { it.id == session.id }) return
        update(
            data.copy(
                history = data.history.map { existing ->
                    if (existing.id == session.id) session else existing
                },
            ),
        )
        if (lastFinishedSession?.id == session.id) lastFinishedSession = session
    }

    fun deleteHistorySession(sessionId: Long): WorkoutSession? {
        val removed = data.history.firstOrNull { it.id == sessionId } ?: return null
        update(data.copy(history = data.history.filterNot { it.id == sessionId }))
        if (lastFinishedSession?.id == sessionId) lastFinishedSession = null
        syncReminder()
        return removed
    }

    fun restoreHistorySession(session: WorkoutSession) {
        if (data.history.any { it.id == session.id }) return
        update(
            data.copy(
                history = (data.history + session).sortedByDescending { it.finishedAt },
            ),
        )
        syncReminder()
    }

    fun addRestTime(seconds: Int) {
        val currentEnd = restEndAtMillis ?: return
        val now = now()
        val newEnd = maxOf(now, currentEnd) + seconds * 1_000L
        if (newEnd <= now) {
            stopRestTimer()
            return
        }
        restEndAtMillis = newEnd
        settingsStore.saveRestEndAt(newEnd)
        restRemainingSeconds = RestTimerRules.remainingSeconds(newEnd, now)
    }

    fun skipRest() {
        stopRestTimer()
    }

    fun exportJson(): String = BackupSettingsCodec.encode(
        dataJson = AppDataCodec.encode(data),
        settings = settings,
        followSystem = languageRepository.isFollowingSystem(),
        locale = languageRepository.savedLocale(),
    )

    fun importJson(json: String): Boolean {
        return when (val result = WorkoutImport.classify(json, exerciseCatalog)) {
            is WorkoutImportResult.Sessions -> importSessions(LegacyBrandCleanup.cleanSessions(result.sessions))
            WorkoutImportResult.FreeLiftBackup -> importBackup(json)
            WorkoutImportResult.Invalid -> false
        }
    }

    private fun importBackup(json: String): Boolean {
        val decoded = runCatching { AppDataCodec.decode(json) }.getOrNull() ?: return false
        val backupExtras = BackupSettingsCodec.decode(json)
        stopRestTimer()
        lastFinishedSession = null
        newlyUnlockedAchievements = emptyList()
        backupExtras?.settings?.let { restoredSettings ->
            settingsStore.save(restoredSettings)
            settings = restoredSettings
        }
        backupExtras?.language?.let { restoredLanguage ->
            activeLocale = languageRepository.restoreLocale(restoredLanguage.followSystem, restoredLanguage.locale)
        }
        val restored = normalizeActiveProgram(CycleMath.ensureCycle(decoded, now()))
        update(reconciled(restored))
        syncReminder()
        return true
    }

    private fun importSessions(sessions: List<WorkoutSession>): Boolean {
        if (sessions.isEmpty()) return false
        stopRestTimer()
        lastFinishedSession = null
        newlyUnlockedAchievements = emptyList()
        val existingIds = data.history.map { it.id }.toSet()
        val fresh = sessions.filter { it.id !in existingIds }
        if (fresh.isEmpty()) return true
        val mergedHistory = (fresh + data.history).sortedByDescending { it.finishedAt }
        val progress = data.progress.toMutableMap()
        fresh.sortedBy { it.finishedAt }.forEach { session ->
            session.entries.forEach { entry ->
                val current = progress[entry.exerciseId]
                progress[entry.exerciseId] = if (entry.exerciseType == ExerciseType.WEIGHT_REPS) {
                    (current ?: ExerciseProgress(entry.weightKg)).copy(
                        weightKg = entry.weightKg,
                        consecutiveFailures = 0,
                    )
                } else {
                    (current ?: ExerciseProgress(entry.weightKg)).copy(consecutiveFailures = 0)
                }
            }
        }
        val dayCount = activeProgram().days.size.coerceAtLeast(2)
        val nextDayIndex = fresh.maxByOrNull { it.finishedAt }
            ?.let { (it.dayIndex.coerceAtLeast(0) + 1) % dayCount }
            ?: data.nextDayIndex
        val updated = data.copy(
            history = mergedHistory,
            progress = progress,
            nextDayIndex = nextDayIndex,
            onboardingDone = true,
        )
        update(reconciled(normalizeActiveProgram(CycleMath.ensureCycle(updated, now()))))
        syncReminder()
        return true
    }

    private fun loadData(): AppData {
        val rawStored = LegacyBrandCleanup.cleanData(dataStore.load())
        val stored = if (rawStored.highestLevel == null && rawStored.profile != null) {
            applyLevelProgress(rawStored).also { if (it != rawStored) dataStore.save(it) }
        } else {
            rawStored
        }
        val hasRecords = stored.history.isNotEmpty() || stored.activeWorkout != null
        val withOnboarding = if (!stored.onboardingDone && stored.profile == null && hasRecords) {
            stored.copy(onboardingDone = true)
        } else {
            stored
        }
        val migrated = normalizeActiveProgram(CycleMath.ensureCycle(withOnboarding, now()))
        val normalized = if (migrated.seenAchievements.isEmpty() && migrated.history.isNotEmpty()) {
            migrated.copy(
                seenAchievements = HistoryStats.unlockedAchievementIds(
                    migrated,
                    now(),
                    contentCatalog.achievements,
                ),
            )
        } else {
            migrated
        }
        val loadedSettings = settingsStore.load()
        val reconciled = PeriodizationCalculator.reconcile(
            normalized,
            periodicDeloadEnabled = loadedSettings.periodicDeloadEnabled,
            trainingWeeks = loadedSettings.trainingWeeks,
            deloadWeeks = loadedSettings.deloadWeeks,
            now = now(),
        )
        if (reconciled != stored) dataStore.save(reconciled)
        return reconciled
    }

    private fun syncReminder() {
        ReminderScheduler(getApplication()).sync(data, settings)
    }

    private fun normalizeActiveProgram(source: AppData): AppData {
        val parsed = programFor(source, source.activeProgramId, activeLocale)
        if (parsed == null) {
            return source.copy(activeProgramId = DEFAULT_PROGRAM_ID, nextDayIndex = 0)
        }
        if (parsed.days.isNotEmpty() && source.nextDayIndex !in parsed.days.indices) {
            return source.copy(nextDayIndex = 0)
        }
        return source
    }

    private fun programFor(source: AppData, id: String, locale: String): WorkoutProgram? {
        val custom = source.customPrograms[id]
        if (custom != null) {
            return ProgramTemplateParser.parse(id, custom, locale, exerciseCatalog).program
        }
        return parseBuiltInProgram(id, locale)
    }

    private fun parseBuiltInProgram(id: String, locale: String): WorkoutProgram? {
        val englishTemplates = languageRepository.builtInTemplatesFor(LocaleTags.FALLBACK)
        val canonicalText = englishTemplates[id]
        if (canonicalText != null) {
            val text = languageRepository.builtInTemplatesFor(locale)[id] ?: canonicalText
            return templateRepository.parseBuiltIn(id, text, locale, exerciseCatalog, canonicalText).program
        }
        val contentProgram = contentCatalog.programs.firstOrNull { it.id == id } ?: return null
        val template = contentProgram.template(locale, exerciseCatalog) ?: return null
        return templateRepository.parseBuiltIn(
            id,
            template.text,
            locale,
            exerciseCatalog,
            template.canonicalEnglishText,
        ).program
    }

    private fun now(): Long = System.currentTimeMillis()

    private fun update(newData: AppData) {
        data = newData
        dataStore.save(newData)
    }

    private fun startRestTimer(seconds: Int, afterFailed: Boolean) {
        restJob?.cancel()
        val endAt = now() + seconds * 1_000L
        restEndAtMillis = endAt
        restAfterFailed = afterFailed
        settingsStore.saveRestEndAt(endAt)
        settingsStore.saveRestAfterFailed(afterFailed)
        restRemainingSeconds = seconds
        launchRestTicker()
    }

    private fun restoreRestTimer() {
        val endAt = settingsStore.loadRestEndAt() ?: return
        val remaining = RestTimerRules.remainingSeconds(endAt, now())
        if (remaining <= 0) {
            settingsStore.saveRestEndAt(null)
            settingsStore.saveRestAfterFailed(false)
            return
        }
        restEndAtMillis = endAt
        restAfterFailed = settingsStore.loadRestAfterFailed()
        restRemainingSeconds = remaining
        launchRestTicker()
    }

    private fun launchRestTicker() {
        restJob?.cancel()
        restJob = viewModelScope.launch {
            while (true) {
                val endAt = restEndAtMillis ?: return@launch
                val remaining = RestTimerRules.remainingSeconds(endAt, now())
                if (remaining <= 0) break
                restRemainingSeconds = remaining
                delay(250L)
            }
            restRemainingSeconds = null
            restAfterFailed = false
            restEndAtMillis = null
            restJob = null
            settingsStore.saveRestEndAt(null)
            settingsStore.saveRestAfterFailed(false)
            restNotifier.notifyFinished(soundEnabled = settings.restTimerSoundEnabled)
        }
    }

    private fun stopRestTimer() {
        restJob?.cancel()
        restJob = null
        restEndAtMillis = null
        restAfterFailed = false
        restRemainingSeconds = null
        settingsStore.saveRestEndAt(null)
        settingsStore.saveRestAfterFailed(false)
    }
}
