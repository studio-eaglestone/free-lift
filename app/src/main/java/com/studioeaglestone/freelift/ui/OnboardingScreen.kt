package com.studioeaglestone.freelift.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.BuildConfig
import com.studioeaglestone.freelift.R
import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.Experience
import com.studioeaglestone.freelift.core.Sex
import com.studioeaglestone.freelift.core.DEFAULT_PROGRAM_ID
import com.studioeaglestone.freelift.core.RoadmapStage
import com.studioeaglestone.freelift.core.StartingWeightCalculator
import com.studioeaglestone.freelift.core.UserProfile
import com.studioeaglestone.freelift.core.WorkoutProgram
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.i18n.AppStrings
import com.studioeaglestone.freelift.i18n.LanguageRepository
import com.studioeaglestone.freelift.i18n.buildLanguageOptions
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val STEP_WELCOME = 0
private const val STEP_EXPERIENCE = 1
private const val STEP_SEX = 2
private const val STEP_WEIGHT = 3
private const val STEP_AGE = 4
private const val STEP_RESULT = 5
private const val QUESTION_COUNT = 4
private const val TEAM_NAME = "Studio Eagle Stone"

@Composable
fun OnboardingScreen(
    viewModel: FreeLiftViewModel,
    strings: AppStrings,
    languageRepository: LanguageRepository,
    currentLocale: String,
    followSystem: Boolean,
    systemLocale: String,
    onSelectLocale: (String) -> Unit,
    onFollowSystem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = viewModel.settings.unit
    var step by rememberSaveable { mutableStateOf(STEP_WELCOME) }
    var ageText by rememberSaveable { mutableStateOf("") }
    var weightText by rememberSaveable { mutableStateOf("") }
    var selectedSex by rememberSaveable { mutableStateOf(Sex.UNSPECIFIED) }
    var sexChosen by rememberSaveable { mutableStateOf(false) }
    var experience by rememberSaveable { mutableStateOf(Experience.NEW) }
    var experienceChosen by rememberSaveable { mutableStateOf(false) }
    var recentTexts by remember { mutableStateOf(Exercises.all.associate { it.id to "" }) }
    var profileForResult by remember { mutableStateOf<UserProfile?>(null) }
    var suggestions by remember { mutableStateOf<Map<String, StartingWeightCalculator.Suggestion>>(emptyMap()) }
    var editedTexts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showRoadmap by rememberSaveable { mutableStateOf(false) }
    var showStageInfo by rememberSaveable { mutableStateOf(false) }
    var onboardingTermId by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = step > STEP_WELCOME) {
        step -= 1
    }

    if (step == STEP_WELCOME) {
        WelcomeStep(
            strings = strings,
            previewProgram = viewModel.program(DEFAULT_PROGRAM_ID, strings.current.locale),
            languageRepository = languageRepository,
            currentLocale = currentLocale,
            followSystem = followSystem,
            systemLocale = systemLocale,
            onSelectLocale = onSelectLocale,
            onFollowSystem = onFollowSystem,
            onStart = { step = STEP_EXPERIENCE },
            onSkip = viewModel::skipOnboarding,
            modifier = modifier,
        )
        return
    }

    val age = ageText.toIntOrNull()
    val ageValid = age != null && age in 14..80
    val weightKg = parseDecimal(weightText)?.let {
        if (unit == WeightUnit.KG) it else WeightMath.toKg(it, unit)
    }
    val weightValid = weightKg != null && weightKg in 30.0..250.0

    fun recentValid(text: String): Boolean = text.isBlank() || parseDecimal(text)?.let { it > 0.0 } == true
    val recentValidAll = Exercises.all.all { recentValid(recentTexts[it.id].orEmpty()) }

    val minDisplay = WeightMath.toDisplay(WeightMath.barKg(unit), unit)
    val resultValid = step == STEP_RESULT && Exercises.all.all { exercise ->
        parseDecimal(editedTexts[exercise.id].orEmpty())?.let { it >= minDisplay } == true
    }

    fun createProfile(): UserProfile? {
        val validAge = ageText.toIntOrNull()?.takeIf { it in 14..80 } ?: return null
        val validWeightKg = weightKg?.takeIf { it in 30.0..250.0 } ?: return null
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
            age = validAge,
            sex = selectedSex,
            bodyWeightKg = validWeightKg,
            heightCm = 0.0,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        QuestionTopBar(
            step = step,
            strings = strings,
            onBack = { step -= 1 },
            onSkip = viewModel::skipOnboarding,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                STEP_EXPERIENCE -> {
                    QuestionHeader(
                        title = strings["onboarding.experience_question"],
                        description = strings["onboarding.experience_question_description"],
                    )
                    SelectableCard(
                        title = strings["onboarding.experience_new"],
                        description = strings["onboarding.experience_new_description"],
                        selected = experienceChosen && experience == Experience.NEW,
                        onClick = {
                            experience = Experience.NEW
                            experienceChosen = true
                            step = STEP_SEX
                        },
                    )
                    SelectableCard(
                        title = strings["onboarding.experience_some"],
                        description = strings["onboarding.experience_some_description"],
                        selected = experienceChosen && experience == Experience.SOME,
                        onClick = {
                            experience = Experience.SOME
                            experienceChosen = true
                            step = STEP_SEX
                        },
                    )
                    SelectableCard(
                        title = strings["onboarding.experience_regular"],
                        description = strings["onboarding.experience_regular_description"],
                        selected = experienceChosen && experience == Experience.REGULAR,
                        onClick = {
                            experience = Experience.REGULAR
                            experienceChosen = true
                        },
                    )

                    if (experienceChosen && experience == Experience.REGULAR) {
                        Text(
                            text = strings["onboarding.stage_regular_hint"],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { showRoadmap = true },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            Text(strings["onboarding.stage_roadmap"])
                        }
                        Text(
                            text = strings["onboarding.recent_10rm_title"],
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp),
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
                                label = { Text(exercise.displayName(strings)) },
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
                }

                STEP_SEX -> {
                    QuestionHeader(
                        title = strings["onboarding.sex_question"],
                        description = strings["onboarding.sex_description"],
                    )
                    SelectableCard(
                        title = strings["onboarding.sex_male"],
                        selected = sexChosen && selectedSex == Sex.MALE,
                        onClick = {
                            selectedSex = Sex.MALE
                            sexChosen = true
                            step = STEP_WEIGHT
                        },
                    )
                    SelectableCard(
                        title = strings["onboarding.sex_female"],
                        selected = sexChosen && selectedSex == Sex.FEMALE,
                        onClick = {
                            selectedSex = Sex.FEMALE
                            sexChosen = true
                            step = STEP_WEIGHT
                        },
                    )
                    SelectableCard(
                        title = strings["onboarding.sex_unspecified"],
                        selected = sexChosen && selectedSex == Sex.UNSPECIFIED,
                        onClick = {
                            selectedSex = Sex.UNSPECIFIED
                            sexChosen = true
                            step = STEP_WEIGHT
                        },
                    )
                }

                STEP_WEIGHT -> {
                    QuestionHeader(
                        title = strings["onboarding.weight_question"],
                        description = strings["onboarding.weight_description"],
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

                STEP_AGE -> {
                    QuestionHeader(
                        title = strings["onboarding.age_question"],
                        description = strings["onboarding.age_description"],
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
                    if (age != null && age in 14..17) {
                        Text(
                            text = strings["onboarding.age_minor_note"],
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                STEP_RESULT -> {
                    val profile = profileForResult
                    QuestionHeader(
                        title = strings["onboarding.result_title"],
                        description = strings["onboarding.result_description"],
                    )
                    if (profile != null) {
                        OnboardingStageCard(
                            settings = viewModel.settings,
                            strings = strings,
                            onLearnMore = { showStageInfo = true },
                            onRoadmap = { showRoadmap = true },
                            onTermClick = { onboardingTermId = it },
                        )
                        Exercises.all.forEach { exercise ->
                            val suggestion = suggestions[exercise.id]
                            if (suggestion != null) {
                                ResultCard(
                                    exercise = exercise,
                                    weightText = editedTexts[exercise.id].orEmpty(),
                                    isValid = parseDecimal(editedTexts[exercise.id].orEmpty())
                                        ?.let { it >= minDisplay } == true,
                                    reason = resultReason(suggestion, profile, strings, unit),
                                    unit = unit,
                                    strings = strings,
                                    onWeightTextChange = { input ->
                                        editedTexts = editedTexts + (exercise.id to filterDecimalInput(input))
                                    },
                                    onAdjust = { direction -> adjustWeight(exercise.id, direction) },
                                )
                            }
                        }
                        Text(
                            text = strings["onboarding.result_tip"],
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = strings["onboarding.safety_note"],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        CycleInfoCard(strings = strings)
                    }
                }
            }
        }

        when {
            step == STEP_EXPERIENCE && experienceChosen && experience == Experience.REGULAR -> {
                PrimaryButton(
                    label = strings["onboarding.next"],
                    enabled = recentValidAll,
                    onClick = { step = STEP_SEX },
                )
            }

            step == STEP_WEIGHT -> {
                PrimaryButton(
                    label = strings["onboarding.next"],
                    enabled = weightValid,
                    onClick = { step = STEP_AGE },
                )
            }

            step == STEP_AGE -> {
                PrimaryButton(
                    label = strings["onboarding.next"],
                    enabled = ageValid,
                    onClick = ::showResult,
                )
            }

            step == STEP_RESULT -> {
                PrimaryButton(
                    label = strings["onboarding.confirm"],
                    enabled = resultValid,
                    onClick = {
                        val profile = profileForResult ?: return@PrimaryButton
                        val weightsKg = Exercises.all.associate { exercise ->
                            val display = parseDecimal(editedTexts[exercise.id].orEmpty()) ?: 0.0
                            exercise.id to WeightMath.toKg(display, unit)
                        }
                        viewModel.completeOnboarding(profile, weightsKg)
                    },
                )
            }
        }
    }

    if (showRoadmap) {
        RoadmapDialog(
            currentStage = RoadmapStage.BEGINNER,
            settings = viewModel.settings,
            strings = strings,
            onDismiss = { showRoadmap = false },
        )
    }
    if (showStageInfo) {
        StageDetailDialog(
            stage = RoadmapStage.BEGINNER,
            settings = viewModel.settings,
            strings = strings,
            onDismiss = { showStageInfo = false },
        )
    }
    onboardingTermId?.let { id ->
        GlossaryDialog(termId = id, strings = strings, onDismiss = { onboardingTermId = null })
    }
}

@Composable
private fun WelcomeStep(
    strings: AppStrings,
    previewProgram: WorkoutProgram?,
    languageRepository: LanguageRepository,
    currentLocale: String,
    followSystem: Boolean,
    systemLocale: String,
    onSelectLocale: (String) -> Unit,
    onFollowSystem: () -> Unit,
    onStart: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
    val languageState by languageRepository.state.collectAsState()
    val languageOptions = remember(languageState) { buildLanguageOptions(languageState) }
    val currentLanguageName = languageOptions.firstOrNull { it.locale == currentLocale }?.name ?: currentLocale
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = strings["app_name"],
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
            OutlinedButton(onClick = { showLanguagePicker = true }) {
                Text(currentLanguageName)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
        }

        if (showLanguagePicker) {
            LanguagePickerDialog(
                strings = strings,
                languageRepository = languageRepository,
                currentLocale = currentLocale,
                followSystem = followSystem,
                systemLocale = systemLocale,
                onSelectLocale = onSelectLocale,
                onFollowSystem = onFollowSystem,
                onDismiss = { showLanguagePicker = false },
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = strings["onboarding.welcome_value"],
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            WorkoutPreviewCard(program = previewProgram, strings = strings)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FeatureLine(strings["onboarding.feature_logging"])
                FeatureLine(strings["onboarding.feature_calculators"])
                FeatureLine(strings["onboarding.feature_local"])
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(strings["onboarding.find_starting_weights"])
        }
        Text(
            text = strings["onboarding.start_meta"],
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        )
        TextButton(
            onClick = onSkip,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(strings["onboarding.skip_and_start"])
        }
        Spacer(Modifier.height(4.dp))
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
private fun WorkoutPreviewCard(program: WorkoutProgram?, strings: AppStrings) {
    val dayTitle = program?.dayTitle(0).orEmpty()
    val previewExercises = program?.exercisesFor(0).orEmpty()
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = strings.format("onboarding.preview_title", "day" to dayTitle),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            previewExercises.forEach { exercise ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = exercise.displayName(strings),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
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
            }
        }
    }
}

@Composable
private fun FeatureLine(text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "✓",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun QuestionTopBar(
    step: Int,
    strings: AppStrings,
    onBack: () -> Unit,
    onSkip: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) {
            Text(strings["onboarding.back"])
        }
        Text(
            text = if (step in STEP_EXPERIENCE..STEP_AGE) {
                strings.format(
                    "onboarding.step_progress",
                    "current" to step.toString(),
                    "total" to QUESTION_COUNT.toString(),
                )
            } else {
                ""
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        if (step in STEP_EXPERIENCE..STEP_AGE) {
            TextButton(onClick = onSkip) {
                Text(strings["onboarding.skip"])
            }
        } else {
            Spacer(Modifier.width(64.dp))
        }
    }
}

@Composable
private fun QuestionHeader(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PrimaryButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .height(56.dp),
    ) {
        Text(label)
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
                    text = exercise.displayName(strings),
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

@Composable
private fun OnboardingStageCard(
    settings: UserSettings,
    strings: AppStrings,
    onLearnMore: () -> Unit,
    onRoadmap: () -> Unit,
    onTermClick: (String) -> Unit,
) {
    val stageLabel = strings["roadmap.stage_beginner"]
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = strings.format("onboarding.stage_route", "stage" to stageLabel),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            GlossaryText(
                text = stageHowText(RoadmapStage.BEGINNER, strings, settings, settings.unit),
                strings = strings,
                onTermClick = onTermClick,
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onLearnMore,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    Text(strings.format("onboarding.stage_learn_more", "stage" to stageLabel))
                }
                TextButton(
                    onClick = onRoadmap,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    Text(strings["onboarding.stage_roadmap"])
                }
            }
        }
    }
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
