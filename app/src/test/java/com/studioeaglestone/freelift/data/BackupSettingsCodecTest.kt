package com.studioeaglestone.freelift.data

import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.AppDataCodec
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
            progressionSteps = 3,
            nextCycleIncreaseEnabled = true,
            cycleIncreaseSteps = 2,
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

        assertEquals(3, decoded.settings!!.progressionSteps)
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
