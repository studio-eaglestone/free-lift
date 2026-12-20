package com.studioeaglestone.freelift.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.studioeaglestone.freelift.BuildConfig
import com.studioeaglestone.freelift.R
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.ScheduleMode
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.weightFor
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.i18n.AppStrings
import com.studioeaglestone.freelift.i18n.LanguageRepository
import com.studioeaglestone.freelift.i18n.buildLanguageOptions
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    languageRepository: LanguageRepository,
    strings: AppStrings,
    currentLocale: String,
    followSystem: Boolean,
    systemLocale: String,
    onSelectLocale: (String) -> Unit,
    onFollowSystem: () -> Unit,
    onPreferencesChanged: () -> Unit = {},
    viewModel: FreeLiftViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val languageState by languageRepository.state.collectAsState()
    val languageOptions = remember(languageState) { buildLanguageOptions(languageState) }
    val currentLanguageName = languageOptions.firstOrNull { it.locale == currentLocale }?.name ?: currentLocale
    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
    var showPeriodizationIntro by rememberSaveable { mutableStateOf(false) }
    var showCustomTrainingWeeks by rememberSaveable { mutableStateOf(false) }
    var showCustomDeloadWeeks by rememberSaveable { mutableStateOf(false) }
    val activeProgram = viewModel.program(viewModel.data.activeProgramId, strings.current.locale)
    val weightExercises = activeProgram?.allExercises().orEmpty()
        .filter { it.type == ExerciseType.WEIGHT_REPS }
        .ifEmpty { Exercises.all }
    var backupMessageKey by rememberSaveable { mutableStateOf<String?>(null) }
    var reminderPermissionDenied by rememberSaveable { mutableStateOf(false) }
    var resetStep by rememberSaveable { mutableIntStateOf(0) }
    var resetCountdown by remember { mutableIntStateOf(5) }

    LaunchedEffect(resetStep) {
        if (resetStep == 3) {
            resetCountdown = 5
            while (resetCountdown > 0) {
                delay(1_000L)
                resetCountdown -= 1
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(viewModel.exportJson().toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open output stream")
            }
            backupMessageKey = if (result.isSuccess) "settings.export_success" else "settings.export_failed"
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            reminderPermissionDenied = false
            viewModel.setReminderEnabled(true)
        } else {
            reminderPermissionDenied = true
            viewModel.setReminderEnabled(false)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            val imported = text != null && viewModel.importJson(text)
            backupMessageKey = if (imported) "settings.import_success" else "settings.import_failed"
            if (imported) onPreferencesChanged()
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(title = strings["settings.language"], description = strings["settings.language_description"])
        OutlinedButton(
            onClick = { showLanguagePicker = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = currentLanguageName,
                modifier = Modifier.weight(1f),
            )
            Text(strings["settings.language_change"])
        }

        HorizontalDivider()

        SectionHeader(title = strings["settings.units"], description = strings["settings.units_description"])
        WeightUnit.entries.forEach { unit ->
            SelectableRow(
                label = strings[if (unit == WeightUnit.KG) "settings.units_kg" else "settings.units_lb"],
                selected = viewModel.settings.unit == unit,
                onClick = { viewModel.setUnit(unit) },
            )
        }

        HorizontalDivider()

        SectionHeader(title = strings["settings.rest"], description = strings["settings.rest_description"])
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            UserSettings.REST_OPTIONS.forEach { seconds ->
                FilterChip(
                    selected = viewModel.settings.restSeconds == seconds,
                    onClick = { viewModel.setRestSeconds(seconds) },
                    label = {
                        Text(
                            strings.format("settings.rest_seconds", "seconds" to seconds.toString()),
                        )
                    },
                )
            }
        }

        HorizontalDivider()

        SectionHeader(title = strings["settings.feedback"], description = strings["settings.feedback_description"])
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings["settings.rest_timer_sound"],
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = strings["settings.rest_timer_sound_description"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = viewModel.settings.restTimerSoundEnabled,
                onCheckedChange = { enabled -> viewModel.setRestTimerSoundEnabled(enabled) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings["settings.celebration_animation"],
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = strings["settings.celebration_animation_description"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = viewModel.settings.celebrationAnimationEnabled,
                onCheckedChange = { enabled -> viewModel.setCelebrationAnimationEnabled(enabled) },
            )
        }

        HorizontalDivider()

        SectionHeader(
            title = strings["settings.program_wrapper"],
            description = strings.format(
                "settings.program_wrapper_description",
                "name" to (activeProgram?.name ?: ""),
            ),
        )
        Text(
            text = strings["settings.warmup"],
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = strings["settings.warmup_description"],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings["settings.warmup_enabled"],
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = viewModel.settings.warmupEnabled,
                onCheckedChange = { enabled -> viewModel.setWarmupEnabled(enabled) },
            )
        }
        Text(
            text = strings["settings.warmup_source"],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val schedule = viewModel.data.schedule
        Text(
            text = strings["settings.schedule"],
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = strings["settings.schedule_description"],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = schedule.mode == ScheduleMode.WEEKDAYS,
                onClick = { viewModel.setScheduleMode(ScheduleMode.WEEKDAYS) },
                label = { Text(strings["settings.schedule_weekdays"]) },
            )
            FilterChip(
                selected = schedule.mode == ScheduleMode.INTERVAL,
                onClick = { viewModel.setScheduleMode(ScheduleMode.INTERVAL) },
                label = { Text(strings["settings.schedule_interval"]) },
            )
        }
        if (schedule.mode == ScheduleMode.WEEKDAYS) {
            Text(
                text = strings["settings.schedule_weekdays_hint"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                (1..7).forEach { day ->
                    FilterChip(
                        selected = day in schedule.normalizedWeekdays,
                        onClick = { viewModel.toggleScheduleWeekday(day) },
                        label = { Text(weekdayLabel(day, strings)) },
                    )
                }
            }
        } else {
            Text(
                text = strings["settings.schedule_interval_hint"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                (1..7).forEach { days ->
                    FilterChip(
                        selected = schedule.normalizedIntervalDays == days,
                        onClick = { viewModel.setScheduleIntervalDays(days) },
                        label = { Text(intervalLabel(days, strings)) },
                    )
                }
            }
        }
        Text(
            text = strings.format(
                "settings.schedule_weekly_approx",
                "count" to schedule.weeklyTarget().toString(),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )

        HorizontalDivider()

        SectionHeader(
            title = strings["settings.periodization"],
            description = strings["settings.periodization_description"],
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings["settings.periodization_enabled"],
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = viewModel.settings.periodicDeloadEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setPeriodicDeloadEnabled(enabled)
                    if (enabled) showPeriodizationIntro = true
                },
            )
        }
        if (viewModel.settings.periodicDeloadEnabled) {
            val weekly = schedule.weeklyTarget()
            Text(
                text = strings["settings.periodization_training_weeks"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            val trainingWeeks = viewModel.settings.trainingWeeks
            val customTraining = trainingWeeks !in PeriodizationCalculator.PRESET_TRAINING_WEEKS
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PeriodizationCalculator.PRESET_TRAINING_WEEKS.forEach { weeks ->
                    FilterChip(
                        selected = trainingWeeks == weeks,
                        onClick = { viewModel.setTrainingWeeks(weeks) },
                        label = { Text(weeksCountLabel(weeks, strings)) },
                    )
                }
                FilterChip(
                    selected = customTraining,
                    onClick = { showCustomTrainingWeeks = true },
                    label = {
                        Text(
                            if (customTraining) {
                                weeksCountLabel(trainingWeeks, strings)
                            } else {
                                strings["settings.periodization_custom"]
                            },
                        )
                    },
                )
            }
            Text(
                text = strings["settings.periodization_deload_weeks"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            val deloadWeeks = viewModel.settings.deloadWeeks
            val customDeload = deloadWeeks !in PeriodizationCalculator.PRESET_DELOAD_WEEKS
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PeriodizationCalculator.PRESET_DELOAD_WEEKS.forEach { weeks ->
                    FilterChip(
                        selected = deloadWeeks == weeks,
                        onClick = { viewModel.setDeloadWeeks(weeks) },
                        label = { Text(weeksCountLabel(weeks, strings)) },
                    )
                }
                FilterChip(
                    selected = customDeload,
                    onClick = { showCustomDeloadWeeks = true },
                    label = {
                        Text(
                            if (customDeload) {
                                weeksCountLabel(deloadWeeks, strings)
                            } else {
                                strings["settings.periodization_custom"]
                            },
                        )
                    },
                )
            }
            Text(
                text = strings.format(
                    "settings.periodization_plan",
                    "training" to PeriodizationCalculator.trainingTarget(
                        viewModel.settings.trainingWeeks,
                        weekly,
                    ).toString(),
                    "deload" to PeriodizationCalculator.deloadTarget(
                        viewModel.settings.deloadWeeks,
                        weekly,
                    ).toString(),
                    "load" to PeriodizationCalculator.DELOAD_LOAD_PERCENT.toString(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = strings["settings.periodization_change_hint"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider()

        SectionHeader(
            title = strings["settings.failure_weight"],
            description = strings["settings.failure_weight_description"],
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings["settings.failure_increase"],
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = viewModel.settings.failureIncreaseEnabled,
                onCheckedChange = { enabled -> viewModel.setFailureIncreaseEnabled(enabled) },
            )
        }
        if (viewModel.settings.failureIncreaseEnabled) {
            val unit = viewModel.settings.unit
            val steps = viewModel.settings.failureIncreaseSteps
                .coerceIn(1, UserSettings.MAX_FAILURE_INCREASE_STEPS)
            val increaseKg = steps * WeightMath.incrementKg(unit)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = strings["settings.failure_increase_amount"],
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                WeightStepButton(
                    label = "−",
                    onClick = { viewModel.setFailureIncreaseSteps(steps - 1) },
                )
                Text(
                    text = WeightMath.format(increaseKg, unit),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.widthIn(min = 72.dp),
                )
                WeightStepButton(
                    label = "+",
                    onClick = { viewModel.setFailureIncreaseSteps(steps + 1) },
                )
            }
            Text(
                text = strings.format(
                    "settings.failure_increase_hint",
                    "weight" to WeightMath.format(increaseKg, unit),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider()

        SectionHeader(title = strings["settings.reminder"], description = strings["settings.reminder_description"])
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings["settings.reminder_enabled"],
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = viewModel.settings.reminderEnabled,
                onCheckedChange = { enabled ->
                    if (!enabled) {
                        reminderPermissionDenied = false
                        viewModel.setReminderEnabled(false)
                    } else {
                        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            reminderPermissionDenied = false
                            viewModel.setReminderEnabled(true)
                        }
                    }
                },
            )
        }
        if (reminderPermissionDenied) {
            Text(
                text = strings["settings.reminder_permission_denied"],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (viewModel.settings.reminderEnabled) {
            Text(
                text = strings["settings.reminder_time"],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                UserSettings.REMINDER_TIME_OPTIONS.forEach { minute ->
                    FilterChip(
                        selected = viewModel.settings.reminderMinuteOfDay == minute,
                        onClick = { viewModel.setReminderMinuteOfDay(minute) },
                        label = {
                            Text(
                                String.format(
                                    Locale.US,
                                    "%02d:%02d",
                                    minute / 60,
                                    minute % 60,
                                ),
                            )
                        },
                    )
                }
            }
        }

        HorizontalDivider()

        SectionHeader(title = strings["settings.weights"], description = strings["settings.weights_description"])
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                weightExercises.forEachIndexed { index, exercise ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                    }
                    WeightRow(
                        label = exercise.displayName(strings),
                        weightText = WeightMath.format(viewModel.data.weightFor(exercise), viewModel.settings.unit),
                        onDecrease = { viewModel.adjustWeight(exercise.id, -1) },
                        onIncrease = { viewModel.adjustWeight(exercise.id, 1) },
                    )
                }
            }
        }

        HorizontalDivider()

        SectionHeader(title = strings["settings.backup"], description = strings["settings.backup_description"])
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { exportLauncher.launch("freelift-backup.json") },
                modifier = Modifier.weight(1f),
            ) {
                Text(strings["history.export_json"])
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier.weight(1f),
            ) {
                Text(strings["settings.import_json"])
            }
        }
        backupMessageKey?.let { key ->
            Text(
                text = strings[key],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        HorizontalDivider()

        SectionHeader(title = strings["settings.reset"], description = strings["settings.reset_description"])
        OutlinedButton(
            onClick = { resetStep = 1 },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(strings["settings.reset"])
        }

        HorizontalDivider()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = strings["app_name"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = strings.format("settings.version", "version" to BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showCustomTrainingWeeks) {
        WeeksInputDialog(
            title = strings["settings.periodization_custom_training_title"],
            initialWeeks = viewModel.settings.trainingWeeks,
            min = PeriodizationCalculator.MIN_TRAINING_WEEKS,
            max = PeriodizationCalculator.MAX_TRAINING_WEEKS,
            strings = strings,
            onDismiss = { showCustomTrainingWeeks = false },
            onConfirm = { weeks ->
                viewModel.setTrainingWeeks(weeks)
                showCustomTrainingWeeks = false
            },
        )
    }

    if (showCustomDeloadWeeks) {
        WeeksInputDialog(
            title = strings["settings.periodization_custom_deload_title"],
            initialWeeks = viewModel.settings.deloadWeeks,
            min = PeriodizationCalculator.MIN_DELOAD_WEEKS,
            max = PeriodizationCalculator.MAX_DELOAD_WEEKS,
            strings = strings,
            onDismiss = { showCustomDeloadWeeks = false },
            onConfirm = { weeks ->
                viewModel.setDeloadWeeks(weeks)
                showCustomDeloadWeeks = false
            },
        )
    }

    if (showPeriodizationIntro) {
        val load = PeriodizationCalculator.DELOAD_LOAD_PERCENT
        AlertDialog(
            onDismissRequest = { showPeriodizationIntro = false },
            title = { Text(strings["settings.periodization_intro_title"]) },
            text = {
                Text(
                    strings.format(
                        "settings.periodization_intro_body",
                        "training" to PeriodizationCalculator.normalizedTrainingWeeks(viewModel.settings.trainingWeeks).toString(),
                        "deload" to PeriodizationCalculator.normalizedDeloadWeeks(viewModel.settings.deloadWeeks).toString(),
                        "load" to load.toString(),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { showPeriodizationIntro = false }) {
                    Text(strings["settings.periodization_ok"])
                }
            },
        )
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

    if (resetStep == 1) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text(strings["settings.reset_confirm_title"]) },
            text = { Text(strings["settings.reset_confirm_message"]) },
            confirmButton = {
                TextButton(onClick = { resetStep = 2 }) {
                    Text(strings["settings.reset_yes"])
                }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }

    if (resetStep == 2) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text(strings["settings.reset_warning_title"]) },
            text = { Text(strings["settings.reset_warning_message"]) },
            confirmButton = {
                TextButton(onClick = { resetStep = 3 }) {
                    Text(strings["settings.reset_continue"])
                }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }

    if (resetStep == 3) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text(strings["settings.reset_final_title"]) },
            text = { Text(strings["settings.reset_final_message"]) },
            confirmButton = {
                TextButton(
                    onClick = {
                        resetStep = 0
                        viewModel.resetAll()
                        onPreferencesChanged()
                    },
                    enabled = resetCountdown == 0,
                ) {
                    Text(
                        if (resetCountdown > 0) {
                            strings.format(
                                "settings.reset_final_button_countdown",
                                "seconds" to resetCountdown.toString(),
                            )
                        } else {
                            strings["settings.reset_final_button"]
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }
}

private fun weeksCountLabel(weeks: Int, strings: AppStrings): String =
    if (weeks == 1) {
        strings["settings.periodization_weeks_count_one"]
    } else {
        strings.format("settings.periodization_weeks_count", "weeks" to weeks.toString())
    }

@Composable
private fun WeeksInputDialog(
    title: String,
    initialWeeks: Int,
    min: Int,
    max: Int,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialWeeks.toString()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in min..max
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { input ->
                    if (input.length <= 2 && input.all { it.isDigit() }) text = input
                },
                singleLine = true,
                isError = text.isNotEmpty() && !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                suffix = { Text(strings["settings.periodization_weeks_unit"]) },
                supportingText = {
                    Text(
                        strings.format(
                            "settings.periodization_custom_range",
                            "min" to min.toString(),
                            "max" to max.toString(),
                        ),
                    )
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (value != null && valid) onConfirm(value) },
                enabled = valid,
            ) {
                Text(strings["settings.periodization_custom_save"])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.cancel"])
            }
        },
    )
}

@Composable
private fun WeightRow(
    label: String,
    weightText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        WeightStepButton(label = "−", onClick = onDecrease)
        Text(
            text = weightText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 72.dp),
        )
        WeightStepButton(label = "+", onClick = onIncrease)
    }
}

@Composable
private fun WeightStepButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(44.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SectionHeader(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SelectableRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}
