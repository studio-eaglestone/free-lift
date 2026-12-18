package com.studioeaglestone.freelift.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.AppDataCodec
import com.studioeaglestone.freelift.core.CycleMath
import com.studioeaglestone.freelift.core.DEFAULT_PROGRAM_ID
import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.Achievement
import com.studioeaglestone.freelift.core.ExerciseProgress
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.HistoryStats
import com.studioeaglestone.freelift.core.ProgramDay
import com.studioeaglestone.freelift.core.ProgramSummary
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.RecordStatus
import com.studioeaglestone.freelift.core.RestTimerRules
import com.studioeaglestone.freelift.core.ScheduleMode
import com.studioeaglestone.freelift.core.TemplateError
import com.studioeaglestone.freelift.core.UserProfile
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutEngine
import com.studioeaglestone.freelift.core.WorkoutProgram
import com.studioeaglestone.freelift.core.WorkoutScheduleSettings
import com.studioeaglestone.freelift.core.WorkoutSession
import com.studioeaglestone.freelift.data.AppDataStore
import com.studioeaglestone.freelift.data.ProgramTemplateRepository
import com.studioeaglestone.freelift.data.ReminderScheduler
import com.studioeaglestone.freelift.data.RestNotifier
import com.studioeaglestone.freelift.data.SettingsStore
import com.studioeaglestone.freelift.data.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ProgramSaveResult(
    val id: String?,
    val errors: List<TemplateError>,
) {
    val success: Boolean get() = id != null
}

class FreeLiftViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = AppDataStore(application)
    private val settingsStore = SettingsStore(application)
    private val templateRepository = ProgramTemplateRepository(application)
    private val restNotifier = RestNotifier(application)
    private val engine = WorkoutEngine()

    private var activeLocale: String = "kr"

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
    var summaryPrExerciseIds: Set<String> by mutableStateOf(emptySet())
        private set

    private var restJob: Job? = null
    private var restEndAtMillis: Long? = null

    init {
        restoreRestTimer()
        syncReminder()
    }

    fun setLocale(locale: String) {
        activeLocale = locale
    }

    fun availablePrograms(locale: String): List<ProgramSummary> =
        templateRepository.summaries(data.customPrograms, locale)

    fun program(id: String, locale: String): WorkoutProgram? {
        val text = data.customPrograms[id] ?: templateRepository.builtInTexts[id] ?: return null
        return ProgramTemplateParser.parse(id, text, locale).program
    }

    fun activeProgram(locale: String = activeLocale): WorkoutProgram {
        return program(data.activeProgramId, locale)
            ?: program(DEFAULT_PROGRAM_ID, locale)
            ?: WorkoutProgram(id = DEFAULT_PROGRAM_ID, name = "StrongLifts 5×5", description = "", days = emptyList())
    }

    fun baseProgram(id: String, locale: String): WorkoutProgram =
        program(id, locale) ?: activeProgram(locale)

    fun templateText(id: String): String? =
        data.customPrograms[id] ?: templateRepository.builtInTexts[id]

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
                cycle = CycleMath.newCycle(now(), startDay = ProgramDay.A, startWeightsKg = startWeights),
            ),
        )
        syncReminder()
    }

    fun skipOnboarding() {
        update(CycleMath.ensureCycle(data.copy(onboardingDone = true), now()))
        syncReminder()
    }

    fun saveCustomProgram(existingId: String?, text: String, locale: String): ProgramSaveResult {
        val id = existingId?.takeIf { data.customPrograms.containsKey(it) } ?: "custom-${now()}"
        val result = ProgramTemplateParser.parse(id, text, locale)
        if (!result.isValid) return ProgramSaveResult(id = null, errors = result.errors)
        update(data.copy(customPrograms = data.customPrograms + (id to text)))
        return ProgramSaveResult(id = id, errors = emptyList())
    }

    fun deleteCustomProgram(id: String) {
        if (id !in data.customPrograms) return
        val wasActive = data.activeProgramId == id
        update(
            data.copy(
                customPrograms = data.customPrograms - id,
                activeProgramId = if (wasActive) DEFAULT_PROGRAM_ID else data.activeProgramId,
                nextDayIndex = if (wasActive) 0 else data.nextDayIndex,
            ),
        )
        syncReminder()
    }

    fun activateProgram(id: String, locale: String): Boolean {
        if (data.activeWorkout != null) return false
        val parsed = program(id, locale) ?: return false
        val progress = data.progress + parsed.allExercises()
            .filter { it.id !in data.progress }
            .associate { exercise -> exercise.id to ExerciseProgress(exercise.defaultWeightKg) }
        update(
            data.copy(
                activeProgramId = id,
                nextDayIndex = 0,
                progress = progress,
                schedule = parsed.schedule ?: data.schedule,
            ),
        )
        syncReminder()
        return true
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
        update(data.copy(schedule = transform(data.schedule)))
        syncReminder()
    }

    fun resetAll() {
        stopRestTimer()
        lastFinishedSession = null
        newlyUnlockedAchievements = emptyList()
        summaryPrExerciseIds = emptySet()
        settingsStore.clear()
        settings = UserSettings()
        update(AppData())
        syncReminder()
    }

    fun startWorkout() {
        update(engine.startWorkout(data, now()))
    }

    fun completeSet(exerciseId: String) {
        val program = activeProgram()
        val before = data.activeWorkout?.completedSets?.get(exerciseId) ?: 0
        val updated = engine.completeSet(data, exerciseId, now(), program)
        val after = updated.activeWorkout?.completedSets?.get(exerciseId) ?: 0
        update(updated)
        if (after > before) {
            val active = updated.activeWorkout
            val exercise = program.exercisesFor(active?.dayIndex ?: 0).firstOrNull { it.id == exerciseId }
            val afterFailed = exerciseId in (active?.failedExercises ?: emptySet())
            val baseRest = exercise?.restSeconds ?: settings.restSeconds
            val seconds = RestTimerRules.durationSeconds(baseRest, afterFailed)
            startRestTimer(seconds, afterFailed)
        }
    }

    fun toggleFailed(exerciseId: String) {
        update(engine.toggleFailed(data, exerciseId, now(), activeProgram()))
    }

    fun adjustWeight(exerciseId: String, direction: Int) {
        val exercise: Exercise = activeProgram().allExercises().firstOrNull { it.id == exerciseId }
            ?: Exercises.byId(exerciseId)
            ?: return
        val delta = direction * WeightMath.incrementKg(settings.unit)
        update(engine.adjustWeight(data, exercise, delta, settings.unit))
    }

    fun finishWorkout() {
        val finishedAt = now()
        val finished = engine.finishWorkout(data, finishedAt, settings.unit, activeProgram())
        if (finished == data) return
        stopRestTimer()
        update(finished)
        val session = finished.history.first()
        lastFinishedSession = session
        summaryPrExerciseIds = session.entries
            .filter { entry ->
                HistoryStats.entryRecordStatus(entry, session, finished.history) == RecordStatus.NEW_PR
            }
            .map { it.exerciseId }
            .toSet()
        newlyUnlockedAchievements = HistoryStats.achievements(finished, finishedAt)
            .filter { it.unlocked && it.id !in finished.seenAchievements }
        syncReminder()
    }

    fun dismissSummary() {
        lastFinishedSession = null
        val unlockedIds = newlyUnlockedAchievements.map { it.id }.toSet()
        if (unlockedIds.isNotEmpty()) {
            update(data.copy(seenAchievements = data.seenAchievements + unlockedIds))
        }
        newlyUnlockedAchievements = emptyList()
        summaryPrExerciseIds = emptySet()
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

    fun exportJson(): String = AppDataCodec.encode(data)

    fun importJson(json: String): Boolean {
        val decoded = runCatching { AppDataCodec.decode(json) }.getOrNull() ?: return false
        stopRestTimer()
        lastFinishedSession = null
        newlyUnlockedAchievements = emptyList()
        summaryPrExerciseIds = emptySet()
        update(normalizeActiveProgram(CycleMath.ensureCycle(decoded, now())))
        syncReminder()
        return true
    }

    private fun loadData(): AppData {
        val stored = dataStore.load()
        val hasRecords = stored.history.isNotEmpty() || stored.activeWorkout != null
        val withOnboarding = if (!stored.onboardingDone && stored.profile == null && hasRecords) {
            stored.copy(onboardingDone = true)
        } else {
            stored
        }
        val migrated = normalizeActiveProgram(CycleMath.ensureCycle(withOnboarding, now()))
        val normalized = if (migrated.seenAchievements.isEmpty() && migrated.history.isNotEmpty()) {
            migrated.copy(seenAchievements = HistoryStats.unlockedAchievementIds(migrated, now()))
        } else {
            migrated
        }
        if (normalized != stored) dataStore.save(normalized)
        return normalized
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
        val text = source.customPrograms[id] ?: templateRepository.builtInTexts[id] ?: return null
        return ProgramTemplateParser.parse(id, text, locale).program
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
        launchRestTicker(endAt)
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
        launchRestTicker(endAt)
    }

    private fun launchRestTicker(endAt: Long) {
        restJob?.cancel()
        restJob = viewModelScope.launch {
            while (true) {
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
            restNotifier.vibrateFinished()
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
