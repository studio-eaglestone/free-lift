package com.studioeaglestone.freelift.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.BuildConfig
import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.Experience
import com.studioeaglestone.freelift.core.Sex
import com.studioeaglestone.freelift.core.StartingWeightCalculator
import com.studioeaglestone.freelift.core.UserProfile
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.i18n.AppStrings
import com.studioeaglestone.freelift.i18n.LanguagePack
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val STEP_WELCOME = 0
private const val STEP_BASIC = 1
private const val STEP_EXPERIENCE = 2
private const val STEP_RESULT = 3
private const val TOTAL_STEPS = 4
private const val TEAM_NAME = "Studio Eagle Stone"

@Composable
fun OnboardingScreen(
    viewModel: FreeLiftViewModel,
    strings: AppStrings,
    languages: List<LanguagePack>,
    currentLocale: String,
    onSelectLocale: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = viewModel.settings.unit
    var step by rememberSaveable { mutableStateOf(STEP_WELCOME) }
    var ageText by rememberSaveable { mutableStateOf("") }
    var weightText by rememberSaveable { mutableStateOf("") }
    var heightText by rememberSaveable { mutableStateOf("") }
    var sex by rememberSaveable { mutableStateOf(Sex.UNSPECIFIED) }
    var experience by rememberSaveable { mutableStateOf(Experience.NEW) }
    var recentTexts by remember { mutableStateOf(Exercises.all.associate { it.id to "" }) }
    var profileForResult by remember { mutableStateOf<UserProfile?>(null) }
    var suggestions by remember { mutableStateOf<Map<String, StartingWeightCalculator.Suggestion>>(emptyMap()) }
    var editedTexts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    BackHandler(enabled = step > STEP_WELCOME) {
        step -= 1
    }

    val ageValid = ageText.toIntOrNull()?.let { it in 14..80 } == true
    val weightKg = parseDecimal(weightText)?.let {
        if (unit == WeightUnit.KG) it else WeightMath.toKg(it, unit)
    }
    val weightValid = weightKg != null && weightKg in 30.0..250.0
    val heightValue = parseDecimal(heightText)
    val heightValid = heightText.isBlank() || (heightValue != null && heightValue in 100.0..250.0)
    val basicValid = ageValid && weightValid && heightValid

    fun recentValid(text: String): Boolean = text.isBlank() || parseDecimal(text)?.let { it > 0.0 } == true
    val recentValidAll = experience != Experience.REGULAR ||
        Exercises.all.all { recentValid(recentTexts[it.id].orEmpty()) }

    val minDisplay = WeightMath.toDisplay(WeightMath.barKg(unit), unit)
    val resultValid = step == STEP_RESULT && Exercises.all.all { exercise ->
        parseDecimal(editedTexts[exercise.id].orEmpty())?.let { it >= minDisplay } == true
    }

    fun createProfile(): UserProfile? {
        val age = ageText.toIntOrNull()?.takeIf { it in 14..80 } ?: return null
        val bodyWeightKg = weightKg?.takeIf { it in 30.0..250.0 } ?: return null
        val heightCm = if (heightText.isBlank()) 0.0 else heightValue?.takeIf { it in 100.0..250.0 } ?: return null
        val recent = if (experience == Experience.REGULAR) {
            Exercises.all.mapNotNull { exercise ->
                val raw = recentTexts[exercise.id].orEmpty()
                if (raw.isBlank()) return@mapNotNull null
                val value = parseDecimal(raw)?.takeIf { it > 0.0 } ?: return@mapNotNull null
                exercise.id to if (unit == WeightUnit.KG) value else WeightMath.toKg(value, unit)
            }.toMap()
        } else {
            emptyMap()
        }
        return UserProfile(
            age = age,
            sex = sex,
            bodyWeightKg = bodyWeightKg,
            heightCm = heightCm,
            experience = experience,
            recentLiftsKg = recent,
        )
    }

    fun showResult() {
        val profile = createProfile() ?: return
        val result = StartingWeightCalculator.recommend(profile, unit)
        profileForResult = profile
        suggestions = result
        editedTexts = result.mapValues { (_, suggestion) ->
            formatDisplayNumber(WeightMath.displayWeight(suggestion.weightKg, unit))
        }
        step = STEP_RESULT
    }

    fun adjustWeight(exerciseId: String, direction: Int) {
        val suggestion = suggestions[exerciseId] ?: return
        val stepValue = if (unit == WeightUnit.KG) 2.5 else 5.0
        val current = parseDecimal(editedTexts[exerciseId].orEmpty())
            ?: WeightMath.displayWeight(suggestion.weightKg, unit)
        val next = (current + direction * stepValue).coerceAtLeast(minDisplay)
        editedTexts = editedTexts + (exerciseId to formatDisplayNumber(next))
    }

    if (step == STEP_WELCOME) {
        WelcomeStep(
            strings = strings,
            languages = languages,
            currentLocale = currentLocale,
            onSelectLocale = onSelectLocale,
            onStart = { step = STEP_BASIC },
            onSkip = viewModel::skipOnboarding,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = strings.format(
                "onboarding.step_progress",
                "current" to (step + 1).toString(),
                "total" to TOTAL_STEPS.toString(),
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )

        when (step) {
            STEP_BASIC -> {
                StepHeader(
                    title = strings["onboarding.step_basic_title"],
                    description = strings["onboarding.step_basic_description"],
                )

                OutlinedTextField(
                    value = ageText,
                    onValueChange = { input -> ageText = input.filter(Char::isDigit).take(3) },
                    label = { Text(strings["onboarding.age"]) },
                    isError = ageText.isNotEmpty() && !ageValid,
                    supportingText = if (ageText.isNotEmpty() && !ageValid) {
                        { Text(strings["onboarding.age_invalid"]) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = strings["onboarding.sex"],
                    style = MaterialTheme.typography.titleMedium,
                )
                SelectableCard(
                    title = strings["onboarding.sex_male"],
                    selected = sex == Sex.MALE,
                    onClick = { sex = Sex.MALE },
                )
                SelectableCard(
                    title = strings["onboarding.sex_female"],
                    selected = sex == Sex.FEMALE,
                    onClick = { sex = Sex.FEMALE },
                )
                SelectableCard(
                    title = strings["onboarding.sex_unspecified"],
                    selected = sex == Sex.UNSPECIFIED,
                    onClick = { sex = Sex.UNSPECIFIED },
                )

                OutlinedTextField(
                    value = heightText,
                    onValueChange = { input -> heightText = filterDecimalInput(input) },
                    label = { Text(strings["onboarding.height"]) },
                    isError = heightText.isNotEmpty() && !heightValid,
                    supportingText = if (heightText.isNotEmpty() && !heightValid) {
                        { Text(strings["onboarding.height_invalid"]) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = weightText,
                    onValueChange = { input -> weightText = filterDecimalInput(input) },
                    label = { Text(strings["onboarding.weight"]) },
                    suffix = { Text(unit.code) },
                    isError = weightText.isNotEmpty() && !weightValid,
                    supportingText = if (weightText.isNotEmpty() && !weightValid) {
                        { Text(strings["onboarding.weight_invalid"]) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            STEP_EXPERIENCE -> {
                StepHeader(
                    title = strings["onboarding.step_experience_title"],
                    description = strings["onboarding.step_experience_description"],
                )
                SelectableCard(
                    title = strings["onboarding.experience_new"],
                    description = strings["onboarding.experience_new_description"],
                    selected = experience == Experience.NEW,
                    onClick = { experience = Experience.NEW },
                )
                SelectableCard(
                    title = strings["onboarding.experience_some"],
                    description = strings["onboarding.experience_some_description"],
                    selected = experience == Experience.SOME,
                    onClick = { experience = Experience.SOME },
                )
                SelectableCard(
                    title = strings["onboarding.experience_regular"],
                    description = strings["onboarding.experience_regular_description"],
                    selected = experience == Experience.REGULAR,
                    onClick = { experience = Experience.REGULAR },
                )

                if (experience == Experience.REGULAR) {
                    Text(
                        text = strings["onboarding.recent_10rm_title"],
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = strings["onboarding.recent_10rm_description"],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Exercises.all.forEach { exercise ->
                        val text = recentTexts[exercise.id].orEmpty()
                        OutlinedTextField(
                            value = text,
                            onValueChange = { input ->
                                recentTexts = recentTexts + (exercise.id to filterDecimalInput(input))
                            },
                            label = { Text(strings[exercise.nameKey]) },
                            suffix = { Text(unit.code) },
                            isError = !recentValid(text),
                            supportingText = if (!recentValid(text)) {
                                { Text(strings["onboarding.recent_10rm_invalid"]) }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Text(
                    text = strings["onboarding.safety_note"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            STEP_RESULT -> {
                val profile = profileForResult
                StepHeader(
                    title = strings["onboarding.step_result_title"],
                    description = strings["onboarding.step_result_description"],
                )
                if (profile != null) {
                    Exercises.all.forEach { exercise ->
                        val suggestion = suggestions[exercise.id]
                        if (suggestion != null) {
                            ResultCard(
                                exercise = exercise,
                                weightText = editedTexts[exercise.id].orEmpty(),
                                isValid = parseDecimal(editedTexts[exercise.id].orEmpty())?.let { it >= minDisplay } == true,
                                reason = resultReason(exercise, suggestion, profile, strings, unit),
                                unit = unit,
                                strings = strings,
                                onWeightTextChange = { input ->
                                    editedTexts = editedTexts + (exercise.id to filterDecimalInput(input))
                                },
                                onAdjust = { direction -> adjustWeight(exercise.id, direction) },
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = { step -= 1 },
                modifier = Modifier.weight(1f),
            ) {
                Text(strings["onboarding.back"])
            }
            Button(
                onClick = {
                    when (step) {
                        STEP_BASIC -> step = STEP_EXPERIENCE
                        STEP_EXPERIENCE -> showResult()
                        STEP_RESULT -> {
                            val profile = profileForResult ?: return@Button
                            val weightsKg = Exercises.all.associate { exercise ->
                                val display = parseDecimal(editedTexts[exercise.id].orEmpty()) ?: 0.0
                                exercise.id to WeightMath.toKg(display, unit)
                            }
                            viewModel.completeOnboarding(profile, weightsKg)
                        }
                    }
                },
                enabled = when (step) {
                    STEP_BASIC -> basicValid
                    STEP_EXPERIENCE -> recentValidAll
                    STEP_RESULT -> resultValid
                    else -> false
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    if (step == STEP_RESULT) strings["onboarding.confirm"] else strings["onboarding.next"],
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    strings: AppStrings,
    languages: List<LanguagePack>,
    currentLocale: String,
    onSelectLocale: (String) -> Unit,
    onStart: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings["app_name"],
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                languages.forEach { pack ->
                    FilterChip(
                        selected = pack.locale == currentLocale,
                        onClick = { onSelectLocale(pack.locale) },
                        label = { Text(pack.name) },
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = strings["onboarding.welcome_title"],
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = strings["onboarding.welcome_description"],
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = strings["onboarding.privacy_note"],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(strings["onboarding.start"])
        }
        TextButton(
            onClick = onSkip,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(strings["onboarding.skip"])
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = strings.format("onboarding.presented_by", "team" to TEAM_NAME),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = strings.format("onboarding.version", "version" to BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepHeader(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SelectableCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    description: String? = null,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ResultCard(
    exercise: Exercise,
    weightText: String,
    isValid: Boolean,
    reason: String,
    unit: WeightUnit,
    strings: AppStrings,
    onWeightTextChange: (String) -> Unit,
    onAdjust: (Int) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                Text(
                    text = strings[exercise.nameKey],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings.format(
                        "workout.sets_format",
                        "sets" to exercise.sets.toString(),
                        "reps" to exercise.reps.toString(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onAdjust(-1) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp),
                ) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
                OutlinedTextField(
                    value = weightText,
                    onValueChange = onWeightTextChange,
                    suffix = { Text(unit.code) },
                    isError = !isValid,
                    supportingText = if (!isValid) {
                        { Text(strings["onboarding.invalid_weight"]) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { onAdjust(1) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp),
                ) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
            }
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun resultReason(
    exercise: Exercise,
    suggestion: StartingWeightCalculator.Suggestion,
    profile: UserProfile,
    strings: AppStrings,
    unit: WeightUnit,
): String {
    if (suggestion.fromRecent10Rm) return strings["onboarding.reason_recent"]
    return strings.format(
        "onboarding.reason_formula",
        "bodyweight" to WeightMath.formatExact(profile.bodyWeightKg, unit),
        "factor" to String.format(Locale.US, "%.2f", suggestion.factor),
        "weight" to WeightMath.format(suggestion.weightKg, unit),
    )
}

private fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

private fun filterDecimalInput(input: String): String =
    input.filter { it.isDigit() || it == '.' || it == ',' }.take(7)

private fun formatDisplayNumber(value: Double): String {
    return if (abs(value - value.roundToInt()) < 1e-6) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}
