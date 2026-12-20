package com.studioeaglestone.freelift.data

import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.AppDataCodec
import com.studioeaglestone.freelift.core.BarOption
import com.studioeaglestone.freelift.core.CycleWeightMode
import com.studioeaglestone.freelift.core.EquipmentProfile
import com.studioeaglestone.freelift.core.PlateStock
import com.studioeaglestone.freelift.core.TestExercises
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutImport
import com.studioeaglestone.freelift.core.WorkoutImportResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSettingsCodecTest {

    @Test
    fun `round trip keeps user settings and selected language`() {
        val settings = UserSettings(
            unit = WeightUnit.LB,
            restSeconds = 300,
            reminderEnabled = true,
            reminderMinuteOfDay = 20 * 60,
            warmupEnabled = false,
            failureIncreaseEnabled = true,
            failureDeloadEnabled = false,
            progressionSteps = 3,
            nextCycleIncreaseEnabled = true,
            cycleIncreaseSteps = 2,
            cycleWeightMode = CycleWeightMode.CYCLE_START,
        )
        val json = BackupSettingsCodec.encode(
            dataJson = AppDataCodec.encode(AppData(onboardingDone = true)),
            settings = settings,
            followSystem = false,
            locale = "ko",
        )

        val decoded = BackupSettingsCodec.decode(json)!!

        assertEquals(settings, decoded.settings)
        assertEquals(BackupLanguage(followSystem = false, locale = "ko"), decoded.language)
    }

    @Test
    fun `follow system language omits locale`() {
        val json = BackupSettingsCodec.encode(
            dataJson = AppDataCodec.encode(AppData(onboardingDone = true)),
            settings = UserSettings(),
            followSystem = true,
            locale = "ko",
        )

        assertFalse(JSONObject(json).getJSONObject("language").has("locale"))
        assertEquals(BackupLanguage(followSystem = true, locale = null), BackupSettingsCodec.decode(json)!!.language)
    }

    @Test
    fun `older backups without settings keep current preferences`() {
        val decoded = BackupSettingsCodec.decode(AppDataCodec.encode(AppData(onboardingDone = true)))!!

        assertNull(decoded.settings)
        assertNull(decoded.language)
    }

    @Test
    fun `invalid settings values fall back safely`() {
        val json = JSONObject(AppDataCodec.encode(AppData(onboardingDone = true))).apply {
            put(
                "settings",
                JSONObject().apply {
                    put("unit", "stone")
                    put("restSeconds", 999)
                    put("reminderEnabled", true)
                    put("reminderMinuteOfDay", 99_999)
                    put("warmupEnabled", false)
                    put("progressionSteps", 99)
                    put("cycleIncreaseSteps", 99)
                    put("cycleWeightMode", "moon")
                },
            )
            put(
                "language",
                JSONObject().apply {
                    put("followSystem", true)
                    put("locale", "ko")
                },
            )
        }.toString()

        val decoded = BackupSettingsCodec.decode(json)!!

        assertEquals(
            UserSettings(
                unit = WeightUnit.KG,
                restSeconds = UserSettings.DEFAULT_REST_SECONDS,
                reminderEnabled = true,
                reminderMinuteOfDay = 23 * 60 + 59,
                warmupEnabled = false,
                progressionSteps = UserSettings.MAX_PROGRESSION_STEPS,
                cycleIncreaseSteps = UserSettings.MAX_CYCLE_INCREASE_STEPS,
            ),
            decoded.settings,
        )
        assertEquals(BackupLanguage(followSystem = true, locale = null), decoded.language)
    }

    @Test
    fun `older failure increase steps map to progression steps`() {
        val json = JSONObject(AppDataCodec.encode(AppData(onboardingDone = true))).apply {
            put(
                "settings",
                JSONObject().apply {
                    put("failureIncreaseSteps", 3)
                },
            )
        }.toString()

        val decoded = BackupSettingsCodec.decode(json)!!

        val settings = decoded.settings!!
        assertEquals(3, settings.progressionSteps)
        assertTrue(settings.failureDeloadEnabled)
        assertEquals(CycleWeightMode.PREVIOUS, settings.cycleWeightMode)
    }

    @Test
    fun `training presets apply their rules and match back`() {
        assertEquals(TrainingPreset.BEGINNER_5X5, UserSettings().trainingPreset())
        val wave = UserSettings().withPreset(TrainingPreset.WAVE_5X5)
        assertTrue(wave.periodicDeloadEnabled)
        assertTrue(wave.nextCycleIncreaseEnabled)
        assertEquals(CycleWeightMode.CYCLE_START, wave.cycleWeightMode)
        assertEquals(8, wave.trainingWeeks)
        assertEquals(1, wave.deloadWeeks)
        assertEquals(TrainingPreset.WAVE_5X5, wave.trainingPreset())
        assertEquals(TrainingPreset.DELOAD_8_1, wave.withPreset(TrainingPreset.DELOAD_8_1).trainingPreset())
        assertEquals(TrainingPreset.BEGINNER_5X5, wave.withPreset(TrainingPreset.BEGINNER_5X5).trainingPreset())
        assertEquals(TrainingPreset.CUSTOM, wave.copy(progressionSteps = 2).trainingPreset())
        assertEquals(FailureMode.REPEAT_DELOAD, wave.failureMode())
        assertEquals(FailureMode.REPEAT, wave.copy(failureDeloadEnabled = false).failureMode())
        assertEquals(FailureMode.INCREASE, wave.copy(failureIncreaseEnabled = true).failureMode())
    }

    @Test
    fun `equipment profiles round trip and old or invalid backups fall back to typical`() {
        val customKg = EquipmentProfile.typical(WeightUnit.KG).copy(
            defaultBarId = "custom-bar-1",
            bars = EquipmentProfile.standardBars(WeightUnit.KG) + BarOption("custom-bar-1", "Home", 12.5),
            plates = EquipmentProfile.typical(WeightUnit.KG).plates + PlateStock(0.5, 2),
            customized = true,
        )
        val settings = UserSettings(equipmentKg = customKg)
        val json = BackupSettingsCodec.encode(
            dataJson = AppDataCodec.encode(AppData(onboardingDone = true)),
            settings = settings,
            followSystem = false,
            locale = "en",
        )

        assertEquals(customKg, BackupSettingsCodec.decode(json)!!.settings!!.equipmentKg)
        assertEquals(
            EquipmentProfile.typical(WeightUnit.LB),
            BackupSettingsCodec.decode(json)!!.settings!!.equipmentLb,
        )

        val oldJson = JSONObject(AppDataCodec.encode(AppData(onboardingDone = true))).apply {
            put("settings", JSONObject().apply { put("unit", "kg") })
        }.toString()
        val oldSettings = BackupSettingsCodec.decode(oldJson)!!.settings!!
        assertEquals(EquipmentProfile.typical(WeightUnit.KG), oldSettings.equipmentKg)
        assertEquals(EquipmentProfile.typical(WeightUnit.LB), oldSettings.equipmentLb)

        val invalidJson = JSONObject(AppDataCodec.encode(AppData(onboardingDone = true))).apply {
            put(
                "settings",
                JSONObject().apply {
                    put("equipment", JSONObject().apply {
                        put("kg", JSONObject().apply {
                            put("bars", org.json.JSONArray().put(JSONObject().apply { put("weight", -5.0) }))
                            put("plates", org.json.JSONArray().put(JSONObject().apply { put("weight", 20.0); put("pairsPerSide", 99) }))
                        })
                        put("lb", "broken")
                    })
                },
            )
        }.toString()
        val invalidSettings = BackupSettingsCodec.decode(invalidJson)!!.settings!!
        assertEquals(EquipmentProfile.standardBars(WeightUnit.KG), invalidSettings.equipmentKg.bars)
        assertTrue(invalidSettings.equipmentKg.plates.any { it.weight == 20.0 && it.pairsPerSide == 10 })
        assertEquals(EquipmentProfile.typical(WeightUnit.LB), invalidSettings.equipmentLb)
    }

    @Test
    fun `backup with settings is still detected as a FreeLift backup`() {
        val backup = BackupSettingsCodec.encode(
            dataJson = AppDataCodec.encode(AppData(onboardingDone = true)),
            settings = UserSettings(unit = WeightUnit.LB),
            followSystem = false,
            locale = "en",
        )

        assertTrue(WorkoutImport.classify(backup, TestExercises.catalog) is WorkoutImportResult.FreeLiftBackup)
    }
}
