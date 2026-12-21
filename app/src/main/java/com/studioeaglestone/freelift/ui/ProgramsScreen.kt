package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studioeaglestone.freelift.core.ADVANCED_PROGRAM_ID
import com.studioeaglestone.freelift.core.CycleWeightMode
import com.studioeaglestone.freelift.core.DEFAULT_PROGRAM_ID
import com.studioeaglestone.freelift.core.MADCOW_PROGRAM_ID
import com.studioeaglestone.freelift.core.Exercise
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.PeriodizationCalculator
import com.studioeaglestone.freelift.core.ProgramCycleDefaults
import com.studioeaglestone.freelift.core.ProgramSummary
import com.studioeaglestone.freelift.core.RoadmapStage
import com.studioeaglestone.freelift.core.TemplateClipboard
import com.studioeaglestone.freelift.core.TemplateError
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutProgram
import com.studioeaglestone.freelift.core.dayWeightFor
import com.studioeaglestone.freelift.core.isRoadmapProgram
import com.studioeaglestone.freelift.core.incrementFor
import com.studioeaglestone.freelift.core.targetFor
import com.studioeaglestone.freelift.core.weightFor
import com.studioeaglestone.freelift.data.FailureMode
import com.studioeaglestone.freelift.data.TrainingPreset
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.data.cycleWeeksFor
import com.studioeaglestone.freelift.i18n.AppStrings

/** One-line fit note for the three built-in programs. Null for user programs. */
internal fun programFitLine(programId: String, strings: AppStrings): String? = when (programId) {
    DEFAULT_PROGRAM_ID -> strings["programs.fit_base"]
    MADCOW_PROGRAM_ID -> strings["programs.fit_madcow"]
    ADVANCED_PROGRAM_ID -> strings["programs.fit_advanced"]
    else -> null
}

/** Recommended cycle length line for built-in programs. */
internal fun programCycleLine(programId: String, strings: AppStrings): String? =
    ProgramCycleDefaults.recommendedWeeks(programId)?.let { weeks ->
        strings.format("programs.cycle_line", "weeks" to weeks.toString())
    }

/** Fit line for built-in and extra content programs. */
private fun summaryFitLine(summary: ProgramSummary, strings: AppStrings): String? =
    summary.fit ?: programFitLine(summary.id, strings)

/** Recommended cycle line for built-in and extra content programs. */
private fun summaryCycleLine(summary: ProgramSummary, strings: AppStrings): String? =
    (summary.recommendedWeeks ?: ProgramCycleDefaults.recommendedWeeks(summary.id))?.let { weeks ->
        strings.format("programs.cycle_line", "weeks" to weeks.toString())
    }

private const val MODE_ACTIVE = "active"
private const val MODE_BROWSE = "browse"
private const val MODE_DETAIL = "detail"
private const val MODE_EDITOR = "editor"

@Composable
fun ProgramsScreen(
    viewModel: FreeLiftViewModel,
    strings: AppStrings,
    modifier: Modifier = Modifier,
) {
    val locale = strings.current.locale
    val data = viewModel.data
    val unit = viewModel.settings.unit
    val summaries = viewModel.availablePrograms(locale).filter { it.program != null }

    var mode by rememberSaveable { mutableStateOf(MODE_ACTIVE) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var editorExistingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorOriginId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorReturnMode by rememberSaveable { mutableStateOf(MODE_ACTIVE) }
    var editorText by rememberSaveable { mutableStateOf("") }
    var editorName by rememberSaveable { mutableStateOf("") }
    var editorErrors by remember { mutableStateOf<List<TemplateError>>(emptyList()) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var incrementExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var showPeriodizationIntro by rememberSaveable { mutableStateOf(false) }
    var showCustomTrainingWeeks by rememberSaveable { mutableStateOf(false) }
    var showCustomDeloadWeeks by rememberSaveable { mutableStateOf(false) }
    var showStartDateDialog by rememberSaveable { mutableStateOf(false) }
    var swapDayIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var swapExerciseIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var swapCustomName by rememberSaveable { mutableStateOf("") }
    var swapErrors by remember { mutableStateOf<List<TemplateError>>(emptyList()) }
    var pendingPaste by rememberSaveable { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    fun toast(key: String) {
        Toast.makeText(context, strings[key], Toast.LENGTH_SHORT).show()
    }
    fun normalizeClipboard(): String? {
        val raw = clipboard.getText()?.text
        if (raw.isNullOrBlank()) {
            toast("editor.clipboard_empty")
            return null
        }
        val normalized = TemplateClipboard.normalize(raw)
        if (!TemplateClipboard.fitsLimits(normalized)) {
            toast("editor.too_large")
            return null
        }
        return normalized
    }
    fun pasteName(text: String): String = text.lineSequence()
        .map { it.trim() }
        .firstOrNull { it.startsWith("name:", ignoreCase = true) }
        ?.substringAfter(':')?.trim().orEmpty()
    val incrementExercise = incrementExerciseId?.let { id ->
        viewModel.baseProgram(data.activeProgramId, locale).allExercises().firstOrNull { it.id == id }
    }

    val openEditor: (String?, String, String?) -> Unit = { existingId, text, originId ->
        editorExistingId = existingId
        editorOriginId = originId
        editorReturnMode = if (mode == MODE_ACTIVE) MODE_ACTIVE else MODE_DETAIL
        editorText = text
        editorName = existingId?.let { viewModel.program(it, locale)?.name }.orEmpty()
        editorErrors = emptyList()
        mode = MODE_EDITOR
    }

    when (mode) {
        MODE_BROWSE -> ProgramBrowse(
            summaries = summaries,
            query = query,
            onQueryChange = { query = it },
            activeProgramId = data.activeProgramId,
            strings = strings,
            modifier = modifier,
            onBack = { mode = MODE_ACTIVE; selectedId = null },
            onSelect = { id -> selectedId = id; mode = MODE_DETAIL },
            onPasteNew = {
                normalizeClipboard()?.let { pasted ->
                    openEditor(null, pasted, null)
                    editorName = pasteName(pasted)
                }
            },
        )

        MODE_DETAIL -> {
            val summary = summaries.firstOrNull { it.id == selectedId }
            if (summary == null || summary.program == null) {
                ProgramBrowse(
                    summaries = summaries,
                    query = query,
                    onQueryChange = { query = it },
                    activeProgramId = data.activeProgramId,
                    strings = strings,
                    modifier = modifier,
                    onBack = { mode = MODE_ACTIVE; selectedId = null },
                    onSelect = { id -> selectedId = id },
                    onPasteNew = {},
                )
                return
            }
            ProgramDetail(
                summary = summary,
                program = summary.program,
                isActive = data.activeProgramId == summary.id,
                workoutInProgress = data.activeWorkout?.let {
                    it.completedSets.isNotEmpty() || it.failedExercises.isNotEmpty()
                } == true,
                unit = unit,
                strings = strings,
                modifier = modifier,
                onBack = { mode = MODE_BROWSE },
                onStart = {
                    if (viewModel.activateProgram(summary.id, locale)) {
                        mode = MODE_ACTIVE
                        selectedId = null
                    }
                },
                onEdit = {
                    val custom = summary.id in data.customPrograms
                    openEditor(
                        if (custom) summary.id else null,
                        viewModel.templateText(summary.id, locale).orEmpty(),
                        if (custom) null else summary.id,
                    )
                },
                onDelete = { pendingDeleteId = summary.id },
                onCopyText = {
                    clipboard.setText(AnnotatedString(viewModel.templateText(summary.id, locale).orEmpty()))
                    Toast.makeText(context, strings["programs.copy_done"], Toast.LENGTH_SHORT).show()
                },
                onCopyPortable = {
                    clipboard.setText(AnnotatedString(viewModel.portableTemplateText(summary.id, locale).orEmpty()))
                    Toast.makeText(context, strings["programs.copy_done"], Toast.LENGTH_SHORT).show()
                },
            )
        }

        MODE_EDITOR -> ProgramEditor(
            name = editorName,
            text = editorText,
            errors = editorErrors,
            strings = strings,
            modifier = modifier,
            onNameChange = {
                editorName = it
                if (editorErrors.isNotEmpty()) editorErrors = emptyList()
            },
            onTextChange = {
                editorText = it
                if (editorErrors.isNotEmpty()) editorErrors = emptyList()
            },
            onBack = { mode = editorReturnMode },
            onShowHelp = { showHelp = true },
            onCopy = {
                clipboard.setText(AnnotatedString(editorText))
                toast("editor.copied")
            },
            onPaste = {
                normalizeClipboard()?.let { pasted ->
                    if (editorText.isNotBlank()) {
                        pendingPaste = pasted
                    } else {
                        editorText = pasted
                        editorErrors = emptyList()
                        toast("editor.pasted")
                    }
                }
            },
            onSave = {
                val result = viewModel.saveCustomProgram(
                    existingId = editorExistingId,
                    text = editorText,
                    locale = locale,
                    programName = editorName,
                    originProgramId = editorOriginId,
                )
                if (result.id != null) {
                    editorErrors = emptyList()
                    selectedId = result.id
                    mode = MODE_DETAIL
                } else {
                    editorErrors = result.errors
                }
            },
            onSaveAndStart = {
                val result = viewModel.saveCustomProgram(
                    existingId = editorExistingId,
                    text = editorText,
                    locale = locale,
                    programName = editorName,
                    originProgramId = editorOriginId,
                )
                if (result.id != null) {
                    editorErrors = emptyList()
                    viewModel.activateProgram(result.id, locale)
                    selectedId = result.id
                    mode = MODE_DETAIL
                } else {
                    editorErrors = result.errors
                }
            },
        )

        else -> ProgramActive(
            data = data,
            summaries = summaries,
            program = viewModel.baseProgram(data.activeProgramId, locale),
            unit = unit,
            strings = strings,
            modifier = modifier,
            onBrowse = { query = ""; mode = MODE_BROWSE },
            onCreate = { openEditor(null, strings["editor.sample"], null) },
            onEdit = { summary ->
                val custom = summary.id in data.customPrograms
                openEditor(
                    if (custom) summary.id else null,
                    viewModel.templateText(summary.id, locale).orEmpty(),
                    if (custom) null else summary.id,
                )
            },
            onDelete = { pendingDeleteId = it },
            onEditIncrement = { incrementExerciseId = it.id },
            onSwapExercise = { dayIndex, exerciseIndex ->
                swapDayIndex = dayIndex
                swapExerciseIndex = exerciseIndex
                swapCustomName = ""
                swapErrors = emptyList()
            },
            settings = viewModel.settings,
            now = System.currentTimeMillis(),
            onSetPeriodicDeloadEnabled = { enabled ->
                viewModel.setPeriodicDeloadEnabled(enabled)
                if (enabled) showPeriodizationIntro = true
            },
            onSetTrainingWeeks = viewModel::setTrainingWeeks,
            onSetDeloadWeeks = viewModel::setDeloadWeeks,
            onCustomTraining = { showCustomTrainingWeeks = true },
            onCustomDeload = { showCustomDeloadWeeks = true },
            onSetProgressionSteps = viewModel::setProgressionSteps,
            onStartDate = { showStartDateDialog = true },
            onNextCycleIncrease = viewModel::setNextCycleIncreaseEnabled,
            onCycleIncreaseSteps = viewModel::setCycleIncreaseSteps,
            onFailureMode = viewModel::setFailureMode,
            onCycleWeightMode = viewModel::setCycleWeightMode,
            onCycleIncreaseKg = viewModel::setCycleIncreaseKg,
            onOneRepMaxAuto = viewModel::setOneRepMaxAutoEstimate,
            onSaveOneRepMaxes = viewModel::saveOneRepMaxes,
            onPreset = viewModel::applyTrainingPreset,
        )
    }

    pendingPaste?.let { pasted ->
        AlertDialog(
            onDismissRequest = { pendingPaste = null },
            title = { Text(strings["editor.paste_confirm_title"]) },
            text = { Text(strings["editor.paste_confirm_body"]) },
            confirmButton = {
                TextButton(onClick = {
                    editorText = pasted
                    editorErrors = emptyList()
                    pendingPaste = null
                    toast("editor.pasted")
                }) {
                    Text(strings["editor.paste_replace"])
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPaste = null }) {
                    Text(strings["editor.paste_cancel"])
                }
            },
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(strings["editor.help_title"]) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = strings["editor.help"],
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text(strings["common.close"])
                }
            },
        )
    }

    if (incrementExerciseId != null && incrementExercise != null) {
        val currentKg = data.incrementFor(incrementExercise, unit)
        val options = incrementOptionsKg(unit, currentKg)
        AlertDialog(
            onDismissRequest = { incrementExerciseId = null },
            title = {
                Text(
                    strings.format(
                        "programs.increment_title",
                        "name" to incrementExercise.displayName(strings),
                    ),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings["programs.increment_description"],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        options.forEach { option ->
                            FilterChip(
                                selected = WeightMath.format(option, unit) ==
                                    WeightMath.format(currentKg, unit),
                                onClick = {
                                    viewModel.setExerciseIncrement(incrementExercise.id, option)
                                    incrementExerciseId = null
                                },
                                label = { Text(formatIncrement(option, unit)) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { incrementExerciseId = null }) {
                    Text(strings["common.close"])
                }
            },
        )
    }

    pendingDeleteId?.let { id ->
        val name = summaries.firstOrNull { it.id == id }?.name ?: id
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(strings["programs.delete_confirm_title"]) },
            text = { Text(strings.format("programs.delete_confirm_text", "name" to name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomProgram(id)
                        pendingDeleteId = null
                        if (selectedId == id) {
                            selectedId = null
                            mode = MODE_ACTIVE
                        }
                    },
                ) {
                    Text(strings["programs.delete"])
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }

    if (showCustomTrainingWeeks) {
        WeeksInputDialog(
            title = strings["settings.periodization_custom_training_title"],
            initialWeeks = viewModel.settings.cycleWeeksFor(viewModel.data.activeProgramId),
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

    if (showStartDateDialog) {
        val now = System.currentTimeMillis()
        PeriodizationStartDateDialog(
            initialDayMillis = viewModel.data.deloadBlock?.startedAt ?: now,
            now = now,
            strings = strings,
            onDismiss = { showStartDateDialog = false },
            onConfirm = { dayMillis ->
                viewModel.setDeloadStartDate(dayMillis)
                showStartDateDialog = false
            },
        )
    }

    val swapProgram = viewModel.baseProgram(data.activeProgramId, locale)
    val swapDay = swapDayIndex?.let { swapProgram.days.getOrNull(it) }
    val swapExercise = swapDay?.let { day ->
        swapExerciseIndex?.let { day.exercises.getOrNull(it) }
    }
    if (swapDay != null && swapExercise != null) {
        SwapExerciseDialog(
            exercise = swapExercise,
            dayExercises = swapDay.exercises,
            showCopyNote = data.activeProgramId !in data.customPrograms,
            customName = swapCustomName,
            onCustomNameChange = {
                swapCustomName = it
                if (swapErrors.isNotEmpty()) swapErrors = emptyList()
            },
            errors = swapErrors,
            strings = strings,
            onSwap = { newName ->
                val dayIndex = swapDayIndex
                val exerciseIndex = swapExerciseIndex
                if (dayIndex != null && exerciseIndex != null) {
                    val result = viewModel.swapActiveExercise(dayIndex, exerciseIndex, newName, locale)
                    if (result.success) {
                        swapDayIndex = null
                        swapExerciseIndex = null
                        swapCustomName = ""
                        swapErrors = emptyList()
                    } else {
                        swapErrors = result.errors
                    }
                }
            },
            onDismiss = {
                swapDayIndex = null
                swapExerciseIndex = null
                swapCustomName = ""
                swapErrors = emptyList()
            },
        )
    }

    if (showPeriodizationIntro) {
        AlertDialog(
            onDismissRequest = { showPeriodizationIntro = false },
            title = { Text(strings["settings.periodization_intro_title"]) },
            text = {
                Text(
                    strings.format(
                        "settings.periodization_intro_body",
                        "training" to PeriodizationCalculator.normalizedTrainingWeeks(
                            viewModel.settings.cycleWeeksFor(viewModel.data.activeProgramId),
                        ).toString(),
                        "deload" to PeriodizationCalculator.normalizedDeloadWeeks(
                            viewModel.settings.deloadWeeks,
                        ).toString(),
                        "load" to PeriodizationCalculator.DELOAD_LOAD_PERCENT.toString(),
                        "sets" to maxDeloadSetsFor(
                            viewModel.baseProgram(viewModel.data.activeProgramId, locale)
                                .days.flatMap { it.exercises }
                                .maxOfOrNull { it.sets } ?: 5,
                        ).toString(),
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
}

@Composable
private fun ProgramActive(
    data: com.studioeaglestone.freelift.core.AppData,
    summaries: List<ProgramSummary>,
    program: WorkoutProgram,
    unit: WeightUnit,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    onBrowse: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (ProgramSummary) -> Unit,
    onDelete: (String) -> Unit,
    onEditIncrement: (Exercise) -> Unit,
    onSwapExercise: (Int, Int) -> Unit,
    settings: UserSettings,
    now: Long,
    onSetPeriodicDeloadEnabled: (Boolean) -> Unit,
    onSetTrainingWeeks: (Int) -> Unit,
    onSetDeloadWeeks: (Int) -> Unit,
    onCustomTraining: () -> Unit,
    onCustomDeload: () -> Unit,
    onSetProgressionSteps: (Int) -> Unit,
    onStartDate: () -> Unit,
    onNextCycleIncrease: (Boolean) -> Unit,
    onCycleIncreaseSteps: (Int) -> Unit,
    onFailureMode: (FailureMode) -> Unit,
    onCycleWeightMode: (CycleWeightMode) -> Unit,
    onCycleIncreaseKg: (Double) -> Unit,
    onOneRepMaxAuto: (Boolean) -> Unit,
    onSaveOneRepMaxes: (Map<String, Double>) -> Unit,
    onPreset: (TrainingPreset) -> Unit,
) {
    val activeSummary = summaries.firstOrNull { it.id == data.activeProgramId }
    val isBuiltIn = data.activeProgramId !in data.customPrograms
    val swapLocked = data.activeWorkout != null
    val nextDayTitle = program.days
        .getOrNull(program.normalizedDayIndex(data.nextDayIndex))
        ?.title
        .orEmpty()
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = program.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = strings["programs.current_badge"],
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (program.description.isNotBlank()) {
                    Text(
                        text = program.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                (activeSummary?.let { summaryFitLine(it, strings) } ?: programFitLine(data.activeProgramId, strings))?.let { fit ->
                    Text(
                        text = fit,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                (activeSummary?.let { summaryCycleLine(it, strings) } ?: programCycleLine(data.activeProgramId, strings))?.let { cycle ->
                    Text(
                        text = cycle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = strings.format(
                        "programs.overview_meta",
                        "count" to program.days.size.toString(),
                        "next" to nextDayTitle,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (swapLocked) {
                    Text(
                        text = strings["programs.locked_active_workout"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            activeSummary?.let(onEdit) ?: onCreate()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(strings[if (isBuiltIn) "programs.copy_edit" else "programs.edit"])
                    }
                    if (!isBuiltIn) {
                        OutlinedButton(
                            onClick = { onDelete(data.activeProgramId) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(strings["programs.delete"])
                        }
                    }
                }
            }
        }

        PeriodizationProgramSection(
            data = data,
            program = program,
            settings = settings,
            strings = strings,
            now = now,
            onToggle = onSetPeriodicDeloadEnabled,
            onTrainingWeeks = onSetTrainingWeeks,
            onDeloadWeeks = onSetDeloadWeeks,
            onCustomTraining = onCustomTraining,
            onCustomDeload = onCustomDeload,
            onProgressionSteps = onSetProgressionSteps,
            onStartDate = onStartDate,
            onNextCycleIncrease = onNextCycleIncrease,
            onCycleIncreaseSteps = onCycleIncreaseSteps,
            onFailureMode = onFailureMode,
            onCycleWeightMode = onCycleWeightMode,
            onCycleIncreaseKg = onCycleIncreaseKg,
            onPreset = onPreset,
            recommendedWeeksOverride = activeSummary?.recommendedWeeks,
        )

        OneRepMaxSection(
            data = data,
            settings = settings,
            strings = strings,
            onAutoEstimate = onOneRepMaxAuto,
            onSaveManual = onSaveOneRepMaxes,
        )

        program.days.forEachIndexed { index, day ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = day.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (index == data.nextDayIndex) {
                            Text(
                                text = strings["programs.next_badge"],
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    day.exercises.forEachIndexed { exerciseIndex, exercise ->
                        ProgramExerciseRow(
                            exercise = exercise,
                            weightKg = data.dayWeightFor(exercise, unit),
                            targetValue = data.targetFor(exercise),
                            unit = unit,
                            strings = strings,
                            incrementKg = if (exercise.type == ExerciseType.WEIGHT_REPS) {
                                data.incrementFor(exercise, unit)
                            } else {
                                null
                            },
                            onEditIncrement = if (exercise.type == ExerciseType.WEIGHT_REPS) {
                                { onEditIncrement(exercise) }
                            } else {
                                null
                            },
                            onSwap = if (swapLocked) {
                                null
                            } else {
                                { onSwapExercise(index, exerciseIndex) }
                            },
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onBrowse,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) {
                Text(strings["programs.browse"], maxLines = 1)
            }
            OutlinedButton(
                onClick = onCreate,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) {
                Text(strings["programs.create"], maxLines = 1)
            }
        }

    }
}

@Composable
private fun SwapExerciseDialog(
    exercise: Exercise,
    dayExercises: List<Exercise>,
    showCopyNote: Boolean,
    customName: String,
    onCustomNameChange: (String) -> Unit,
    errors: List<TemplateError>,
    strings: AppStrings,
    onSwap: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val occupied = dayExercises.filter { it.id != exercise.id }.map { it.id }.toSet()
    val options = Exercises.library.filter { it.id != exercise.id && it.id !in occupied }
    var query by rememberSaveable { mutableStateOf("") }
    val needle = query.trim()
    val filtered = if (needle.isEmpty()) {
        options
    } else {
        options.filter { option ->
            option.displayName(strings).contains(needle, ignoreCase = true) ||
                option.id.contains(needle, ignoreCase = true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(strings.format("programs.swap_title", "name" to exercise.displayName(strings)))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = strings["programs.swap_description"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (showCopyNote) {
                    Text(
                        text = strings["programs.swap_copy_note"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (options.isNotEmpty()) {
                    Text(
                        text = strings["programs.swap_builtin_section"],
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings["programs.swap_search"]) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (filtered.isEmpty()) {
                        Text(
                            text = strings["programs.swap_no_results"],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    filtered.forEach { option ->
                        OutlinedButton(
                            onClick = { onSwap(option.id) },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(option.displayName(strings))
                                option.summaryLine(strings)?.let { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = strings["programs.swap_custom_section"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = customName,
                    onValueChange = onCustomNameChange,
                    label = { Text(strings["programs.swap_custom_label"]) },
                    placeholder = { Text(strings["programs.swap_custom_hint"]) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { onSwap(customName.trim()) },
                    enabled = customName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings["programs.swap_confirm"])
                }
                if (errors.isNotEmpty()) {
                    errors.forEach { error ->
                        Text(
                            text = templateErrorText(error, strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.close"])
            }
        },
    )
}

@Composable
private fun ProgramBrowse(
    summaries: List<ProgramSummary>,
    query: String,
    onQueryChange: (String) -> Unit,
    activeProgramId: String,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onPasteNew: () -> Unit,
) {
    val needle = query.trim()
    val filtered = summaries.filter { summary ->
        if (needle.isEmpty()) return@filter true
        val program = summary.program ?: return@filter false
        summary.name.contains(needle, ignoreCase = true) ||
            summary.description.contains(needle, ignoreCase = true) ||
            program.days.any { day ->
                day.title.contains(needle, ignoreCase = true) ||
                    day.exercises.any { it.name.contains(needle, ignoreCase = true) || it.nameKey?.let { strings[it] }?.contains(needle, ignoreCase = true) == true }
            }
    }
    val builtIn = filtered.filter { it.builtIn && !it.content }
    val extra = filtered.filter { it.builtIn && it.content }
    val custom = filtered.filter { !it.builtIn }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) {
            Text("← ${strings["common.back"]}")
        }
        Text(
            text = strings["programs.browse"],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(strings["programs.search_hint"]) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = onPasteNew,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(strings["programs.paste_new"])
        }

        if (filtered.isEmpty()) {
            Text(
                text = strings["programs.no_results"],
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (builtIn.isNotEmpty()) {
            Text(
                text = strings["programs.builtin"],
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            builtIn.forEach { summary ->
                ProgramSummaryCard(summary, activeProgramId == summary.id, strings, onSelect)
            }
        }
        if (extra.isNotEmpty()) {
            Text(
                text = strings["programs.extra_programs"],
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            extra.forEach { summary ->
                ProgramSummaryCard(summary, activeProgramId == summary.id, strings, onSelect)
            }
        }
        if (custom.isNotEmpty()) {
            Text(
                text = strings["programs.my_programs"],
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            custom.forEach { summary ->
                ProgramSummaryCard(summary, activeProgramId == summary.id, strings, onSelect)
            }
        }
    }
}

@Composable
private fun ProgramSummaryCard(
    summary: ProgramSummary,
    isActive: Boolean,
    strings: AppStrings,
    onSelect: (String) -> Unit,
) {
    Card(
        onClick = { onSelect(summary.id) },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (isActive) {
                    Text(
                        text = strings["programs.current_badge"],
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            summaryFitLine(summary, strings)?.let { fit ->
                Text(
                    text = fit,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            summaryCycleLine(summary, strings)?.let { cycle ->
                Text(
                    text = cycle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (summary.description.isNotBlank()) {
                Text(
                    text = summary.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = strings.format(
                    "programs.day_count",
                    "count" to summary.program?.days?.size.toString(),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProgramDetail(
    summary: ProgramSummary,
    program: WorkoutProgram,
    isActive: Boolean,
    workoutInProgress: Boolean,
    unit: WeightUnit,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopyText: () -> Unit,
    onCopyPortable: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) {
            Text("← ${strings["common.back"]}")
        }
        Text(
            text = program.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        summaryFitLine(summary, strings)?.let { fit ->
            Text(
                text = fit,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        summaryCycleLine(summary, strings)?.let { cycle ->
            Text(
                text = cycle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (program.description.isNotBlank()) {
            Text(
                text = program.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (summary.content) {
            Text(
                text = strings["programs.extra_programs"],
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else if (!summary.builtIn) {
            Text(
                text = strings["programs.my_programs"],
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCopyText,
                modifier = Modifier.weight(1f),
            ) {
                Text(strings["programs.copy_text"])
            }
            OutlinedButton(
                onClick = onCopyPortable,
                modifier = Modifier.weight(1f),
            ) {
                Text(strings["programs.copy_portable"])
            }
        }

        program.days.forEach { day ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = day.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    day.exercises.forEach { exercise ->
                        ProgramExerciseRow(
                            exercise = exercise,
                            weightKg = exercise.defaultWeightKg,
                            targetValue = exercise.reps,
                            unit = unit,
                            strings = strings,
                            incrementKg = if (exercise.type == ExerciseType.WEIGHT_REPS) {
                                exercise.incrementKg
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }

        if (workoutInProgress) {
            Text(
                text = strings["programs.locked_active_workout"],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (isActive) {
            Text(
                text = strings["programs.already_active"],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
        } else {
            Button(
                onClick = onStart,
                enabled = !workoutInProgress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text(strings["programs.start"])
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier.weight(1f),
            ) {
                Text(strings[if (summary.builtIn) "programs.copy_edit" else "programs.edit"])
            }
            if (!summary.builtIn) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(strings["programs.delete"])
                }
            }
        }
    }
}

@Composable
private fun ProgramEditor(
    name: String,
    text: String,
    errors: List<TemplateError>,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    onNameChange: (String) -> Unit,
    onTextChange: (String) -> Unit,
    onBack: () -> Unit,
    onShowHelp: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onSave: () -> Unit,
    onSaveAndStart: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) {
                Text("← ${strings["common.back"]}")
            }
            Text(
                text = strings["programs.editor_title"],
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onShowHelp) {
                Text(strings["editor.help_button"])
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(strings["editor.name_label"]) },
            placeholder = { Text(strings["editor.name_hint"]) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCopy,
                modifier = Modifier.weight(1f),
            ) {
                Text(strings["editor.copy"])
            }
            OutlinedButton(
                onClick = onPaste,
                modifier = Modifier.weight(1f),
            ) {
                Text(strings["editor.paste"])
            }
        }

        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp),
        )

        if (errors.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = strings["programs.errors_title"],
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    errors.forEach { error ->
                        Text(
                            text = templateErrorText(error, strings),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onSave,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) {
                Text(strings["programs.save"])
            }
            Button(
                onClick = onSaveAndStart,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) {
                Text(strings["programs.save_and_start"])
            }
        }
    }
}

private fun templateErrorText(error: TemplateError, strings: AppStrings): String {
    val message = strings.format(
        error.messageKey,
        *error.args.map { it.key to it.value }.toTypedArray(),
    )
    return strings.format(
        "template.error_line",
        "line" to error.line.toString(),
        "message" to message,
    )
}

@Composable
private fun ProgramExerciseRow(
    exercise: Exercise,
    weightKg: Double,
    targetValue: Int,
    unit: WeightUnit,
    strings: AppStrings,
    incrementKg: Double? = null,
    onEditIncrement: (() -> Unit)? = null,
    onSwap: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = exercise.displayName(strings),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = exerciseSetsLabel(exercise, targetValue, strings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (incrementKg != null) {
                val incrementText = strings.format(
                    "programs.increment_label",
                    "weight" to formatIncrement(incrementKg, unit),
                )
                if (onEditIncrement != null) {
                    TextButton(
                        onClick = onEditIncrement,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text(
                            text = incrementText + " · " + strings["programs.increment_change"] + " ›",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                } else {
                    Text(
                        text = incrementText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (exercise.type == ExerciseType.WEIGHT_REPS) {
                    WeightMath.format(weightKg, unit)
                } else {
                    exerciseTypeLabel(exercise.type, strings).orEmpty()
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (onSwap != null) {
                TextButton(onClick = onSwap) {
                    Text(strings["programs.swap_action"])
                }
            }
        }
    }
}

private fun formatIncrement(kg: Double, unit: WeightUnit): String {
    val formatted = WeightMath.format(kg, unit)
    return if (WeightMath.displayWeight(kg, unit) > 0.0) "+$formatted" else formatted
}

private fun incrementOptionsKg(unit: WeightUnit, currentKg: Double): List<Double> {
    val presets = when (unit) {
        WeightUnit.KG -> listOf(0.0, 2.5, 5.0, 10.0)
        WeightUnit.LB -> listOf(0.0, 5.0, 10.0, 20.0).map { WeightMath.toKg(it, WeightUnit.LB) }
    }
    return (presets + currentKg)
        .distinctBy { WeightMath.format(it, unit) }
        .sortedBy { it }
}
