package com.studioeaglestone.freelift.data

import com.studioeaglestone.freelift.core.CycleWeightMode
import com.studioeaglestone.freelift.core.EquipmentCodec
import com.studioeaglestone.freelift.core.EquipmentProfile
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.WeightUnit
import org.json.JSONObject

data class BackupLanguage(
    val followSystem: Boolean,
    val locale: String?,
)

data class BackupExtras(
    val settings: UserSettings?,
    val language: BackupLanguage?,
)

/** Adds and reads user settings and language selection in FreeLift JSON backups. */
object BackupSettingsCodec {

    fun encode(
        dataJson: String,
        settings: UserSettings,
        followSystem: Boolean,
        locale: String?,
    ): String {
        val root = JSONObject(dataJson)
        root.put(
            "settings",
            JSONObject().apply {
                put("unit", settings.unit.code)
                put("restSeconds", settings.restSeconds)
                put("reminderEnabled", settings.reminderEnabled)
                put("reminderMinuteOfDay", settings.reminderMinuteOfDay)
                put("warmupEnabled", settings.warmupEnabled)
                put("periodicDeloadEnabled", settings.periodicDeloadEnabled)
                put("trainingWeeks", PeriodizationCalculator.normalizedTrainingWeeks(settings.trainingWeeks))
                put("programTrainingWeeks", JSONObject().apply {
                    for ((id, weeks) in settings.programTrainingWeeks) {
                        put(id, PeriodizationCalculator.normalizedTrainingWeeks(weeks))
                    }
                })
                put("deloadWeeks", PeriodizationCalculator.normalizedDeloadWeeks(settings.deloadWeeks))
                put("oneRepMaxAutoEstimate", settings.oneRepMaxAutoEstimate)
                put("cycleIncreaseKg", settings.cycleIncreaseKg.coerceAtLeast(0.0))
                put("restTimerSoundEnabled", settings.restTimerSoundEnabled)
                put("celebrationAnimationEnabled", settings.celebrationAnimationEnabled)
                put("failureIncreaseEnabled", settings.failureIncreaseEnabled)
                put("failureDeloadEnabled", settings.failureDeloadEnabled)
                put(
                    "progressionSteps",
                    settings.progressionSteps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS),
                )
                put("nextCycleIncreaseEnabled", settings.nextCycleIncreaseEnabled)
                put(
                    "cycleIncreaseSteps",
                    settings.cycleIncreaseSteps.coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS),
                )
                put("cycleWeightMode", settings.cycleWeightMode.code)
                put(
                    "equipment",
                    JSONObject().apply {
                        put("kg", EquipmentCodec.toJson(settings.equipmentKg))
                        put("lb", EquipmentCodec.toJson(settings.equipmentLb))
                    },
                )
            },
        )
        root.put(
            "language",
            JSONObject().apply {
                put("followSystem", followSystem)
                if (!followSystem && !locale.isNullOrBlank()) {
                    put("locale", locale.trim())
                }
            },
        )
        return root.toString()
    }

    fun decode(json: String): BackupExtras? = runCatching {
        val root = JSONObject(json)
        BackupExtras(
            settings = root.optJSONObject("settings")?.let(::decodeSettings),
            language = root.optJSONObject("language")?.let(::decodeLanguage),
        )
    }.getOrNull()

    private fun decodeSettings(obj: JSONObject): UserSettings = UserSettings(
        unit = WeightUnit.fromCode(obj.optString("unit").takeIf { it.isNotBlank() }),
        restSeconds = obj.optInt("restSeconds", UserSettings.DEFAULT_REST_SECONDS)
            .takeIf { it in UserSettings.REST_OPTIONS }
            ?: UserSettings.DEFAULT_REST_SECONDS,
        reminderEnabled = obj.optBoolean("reminderEnabled", false),
        reminderMinuteOfDay = obj.optInt("reminderMinuteOfDay", UserSettings.DEFAULT_REMINDER_MINUTE)
            .coerceIn(0, 23 * 60 + 59),
        warmupEnabled = obj.optBoolean("warmupEnabled", true),
        periodicDeloadEnabled = obj.optBoolean("periodicDeloadEnabled", false),
        trainingWeeks = PeriodizationCalculator.normalizedTrainingWeeks(
            obj.optInt("trainingWeeks", PeriodizationCalculator.DEFAULT_TRAINING_WEEKS),
        ),
        deloadWeeks = PeriodizationCalculator.normalizedDeloadWeeks(
            obj.optInt("deloadWeeks", PeriodizationCalculator.DEFAULT_DELOAD_WEEKS),
        ),
        programTrainingWeeks = obj.optJSONObject("programTrainingWeeks")?.let { map ->
            map.keys().asSequence().mapNotNull { id ->
                val weeks = map.optInt(id, 0)
                if (id.isBlank() || weeks <= 0) null else id to PeriodizationCalculator.normalizedTrainingWeeks(weeks)
            }.toMap()
        }.orEmpty(),
        oneRepMaxAutoEstimate = obj.optBoolean("oneRepMaxAutoEstimate", true),
        cycleIncreaseKg = obj.optDouble("cycleIncreaseKg", 0.0).takeIf { it.isFinite() && it > 0.0 } ?: 0.0,
        restTimerSoundEnabled = obj.optBoolean("restTimerSoundEnabled", true),
        celebrationAnimationEnabled = obj.optBoolean("celebrationAnimationEnabled", true),
        failureIncreaseEnabled = obj.optBoolean("failureIncreaseEnabled", false),
        failureDeloadEnabled = obj.optBoolean("failureDeloadEnabled", true),
        progressionSteps = obj.optInt(
            "progressionSteps",
            obj.optInt("failureIncreaseSteps", 1),
        ).coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS),
        nextCycleIncreaseEnabled = obj.optBoolean("nextCycleIncreaseEnabled", false),
        cycleIncreaseSteps = obj.optInt("cycleIncreaseSteps", 1)
            .coerceIn(1, UserSettings.MAX_CYCLE_INCREASE_STEPS),
        cycleWeightMode = CycleWeightMode.fromCode(obj.optString("cycleWeightMode")),
        equipmentKg = decodeEquipment(obj.optJSONObject("equipment")?.optJSONObject("kg"), WeightUnit.KG),
        equipmentLb = decodeEquipment(obj.optJSONObject("equipment")?.optJSONObject("lb"), WeightUnit.LB),
    )

    private fun decodeEquipment(obj: JSONObject?, unit: WeightUnit): EquipmentProfile =
        if (obj == null) {
            EquipmentProfile.typical(unit)
        } else {
            runCatching { EquipmentCodec.fromJson(obj, unit) }.getOrNull()
                ?: EquipmentProfile.typical(unit)
        }

    private fun decodeLanguage(obj: JSONObject): BackupLanguage {
        val locale = obj.optString("locale").trim().takeIf { it.isNotEmpty() }
        val followSystem = obj.optBoolean("followSystem", locale == null)
        return if (followSystem || locale == null) {
            BackupLanguage(followSystem = true, locale = null)
        } else {
            BackupLanguage(followSystem = false, locale = locale)
        }
    }
}
