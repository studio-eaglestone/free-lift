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
import com.studioeaglestone.freelift.core.ExerciseProgress
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.ProgramDay
import com.studioeaglestone.freelift.core.RestTimerRules
import com.studioeaglestone.freelift.core.UserProfile
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutEngine
import com.studioeaglestone.freelift.core.WorkoutSession
import com.studioeaglestone.freelift.data.AppDataStore
import com.studioeaglestone.freelift.data.RestNotifier
import com.studioeaglestone.freelift.data.SettingsStore
import com.studioeaglestone.freelift.data.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FreeLiftViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = AppDataStore(application)
    private val settingsStore = SettingsStore(application)
    private val restNotifier = RestNotifier(application)
    private val engine = WorkoutEngine()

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

    private var restJob: Job? = null
    private var restEndAtMillis: Long? = null

    init {
        restoreRestTimer()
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
                cycle = CycleMath.newCycle(now(), startDay = ProgramDay.A, startWeightsKg = startWeights),
            ),
        )
    }

    fun skipOnboarding() {
        update(CycleMath.ensureCycle(data.copy(onboardingDone = true), now()))
    }

    fun resetAll() {
        stopRestTimer()
        lastFinishedSession = null
        settingsStore.clear()
        settings = UserSettings()
        update(AppData())
    }

    fun startWorkout() {
        update(engine.startWorkout(data, now()))
    }

    fun completeSet(exerciseId: String) {
        val before = data.activeWorkout?.completedSets?.get(exerciseId) ?: 0
        val updated = engine.completeSet(data, exerciseId, now())
        val after = updated.activeWorkout?.completedSets?.get(exerciseId) ?: 0
        update(updated)
        if (after > before) {
            val afterFailed = exerciseId in (updated.activeWorkout?.failedExercises ?: emptySet())
            val seconds = RestTimerRules.durationSeconds(settings.restSeconds, afterFailed)
            startRestTimer(seconds, afterFailed)
        }
    }

    fun toggleFailed(exerciseId: String) {
        update(engine.toggleFailed(data, exerciseId, now()))
    }

    fun adjustWeight(exerciseId: String, direction: Int) {
        val delta = direction * WeightMath.incrementKg(settings.unit)
        update(engine.adjustWeight(data, exerciseId, delta, settings.unit))
    }

    fun finishWorkout() {
        val finished = engine.finishWorkout(data, now(), settings.unit)
        if (finished == data) return
        stopRestTimer()
        update(finished)
        lastFinishedSession = finished.history.first()
    }

    fun dismissSummary() {
        lastFinishedSession = null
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
        update(CycleMath.ensureCycle(decoded, now()))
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
        val migrated = CycleMath.ensureCycle(withOnboarding, now())
        if (migrated != stored) dataStore.save(migrated)
        return migrated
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
