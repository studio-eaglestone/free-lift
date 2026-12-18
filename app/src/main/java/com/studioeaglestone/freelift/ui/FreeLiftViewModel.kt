package com.studioeaglestone.freelift.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.AppDataCodec
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutEngine
import com.studioeaglestone.freelift.data.AppDataStore
import com.studioeaglestone.freelift.data.SettingsStore
import com.studioeaglestone.freelift.data.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FreeLiftViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = AppDataStore(application)
    private val settingsStore = SettingsStore(application)
    private val engine = WorkoutEngine()

    var data: AppData by mutableStateOf(dataStore.load())
        private set
    var settings: UserSettings by mutableStateOf(settingsStore.load())
        private set
    var restRemainingSeconds: Int? by mutableStateOf(null)
        private set
    var lastFinishedSessionId: Long? by mutableStateOf(null)
        private set

    val exercises = engine

    private var restJob: Job? = null

    fun startWorkout() {
        update(engine.startWorkout(data, System.currentTimeMillis()))
    }

    fun completeSet(exerciseId: String) {
        val before = data.activeWorkout?.completedSets?.get(exerciseId) ?: 0
        val updated = engine.completeSet(data, exerciseId, System.currentTimeMillis())
        val after = updated.activeWorkout?.completedSets?.get(exerciseId) ?: 0
        update(updated)
        if (after > before) startRestTimer()
    }

    fun toggleFailed(exerciseId: String) {
        update(engine.toggleFailed(data, exerciseId, System.currentTimeMillis()))
    }

    fun adjustWeight(exerciseId: String, direction: Int) {
        val delta = direction * WeightMath.incrementKg(settings.unit)
        update(engine.adjustWeight(data, exerciseId, delta, settings.unit))
    }

    fun finishWorkout() {
        val finished = engine.finishWorkout(data, System.currentTimeMillis(), settings.unit)
        if (finished == data) return
        stopRestTimer()
        update(finished)
        lastFinishedSessionId = finished.history.firstOrNull()?.id
    }

    fun dismissSummary() {
        lastFinishedSessionId = null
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
        val remaining = restRemainingSeconds ?: return
        restRemainingSeconds = (remaining + seconds).coerceAtLeast(0)
    }

    fun skipRest() {
        stopRestTimer()
    }

    fun exportJson(): String = AppDataCodec.encode(data)

    fun importJson(json: String): Boolean {
        val decoded = runCatching { AppDataCodec.decode(json) }.getOrNull() ?: return false
        stopRestTimer()
        lastFinishedSessionId = null
        update(decoded)
        return true
    }

    private fun update(newData: AppData) {
        data = newData
        dataStore.save(newData)
    }

    private fun startRestTimer() {
        restJob?.cancel()
        restRemainingSeconds = settings.restSeconds
        restJob = viewModelScope.launch {
            var remaining = settings.restSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                restRemainingSeconds = remaining
            }
            restRemainingSeconds = null
        }
    }

    private fun stopRestTimer() {
        restJob?.cancel()
        restJob = null
        restRemainingSeconds = null
    }
}
