package com.studioeaglestone.freelift.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studioeaglestone.freelift.core.Achievement
import com.studioeaglestone.freelift.core.BIG3_EXERCISE_ID
import com.studioeaglestone.freelift.core.ChartMetric
import com.studioeaglestone.freelift.core.ChartRange
import com.studioeaglestone.freelift.core.ExercisePoint
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.HistoryEditRules
import com.studioeaglestone.freelift.core.HistoryStats
import com.studioeaglestone.freelift.core.SessionEntry
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutProgram
import com.studioeaglestone.freelift.core.WorkoutSession
import com.studioeaglestone.freelift.i18n.AppStrings
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val HISTORY_PAGE_SIZE = 20

@Composable
fun HistoryScreen(
    viewModel: FreeLiftViewModel,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
) {
    val data = viewModel.data
    val history = data.history
    val unit = viewModel.settings.unit
    val localeCode = strings.current.locale
    val now = remember(data) { System.currentTimeMillis() }
    val program = remember(data.activeProgramId, localeCode, data.customPrograms) {
        viewModel.activeProgram(localeCode)
    }

    if (history.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = strings["history.empty"],
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = strings["history.empty_hint"],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        return
    }

    var goalsDialog by rememberSaveable { mutableStateOf(false) }
    var showLevelDetail by rememberSaveable { mutableStateOf(false) }
    var showGraph by rememberSaveable { mutableStateOf(false) }
    var visibleSessionCount by rememberSaveable { mutableIntStateOf(HISTORY_PAGE_SIZE) }
    var selectedSession by remember { mutableStateOf<WorkoutSession?>(null) }
    var editingSession by remember { mutableStateOf<WorkoutSession?>(null) }
    var sessionToDelete by remember { mutableStateOf<WorkoutSession?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var exerciseHistoryId by remember { mutableStateOf<String?>(null) }
    val todayCal = remember { Calendar.getInstance().apply { timeInMillis = now } }
    var year by rememberSaveable { mutableStateOf(todayCal.get(Calendar.YEAR)) }
    var month by rememberSaveable { mutableStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var chartExerciseId by rememberSaveable { mutableStateOf("") }
    var chartMetricCode by rememberSaveable { mutableStateOf(ChartMetric.WEIGHT.code) }
    var chartRangeCode by rememberSaveable { mutableStateOf(ChartRange.SIX_MONTHS.code) }
    var selectedPointIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    val summary = remember(data, now) { HistoryStats.summary(data, now) }
    val report = remember(data, now) { HistoryStats.weeklyReport(data, now) }
    val monthDays = remember(data, year, month, now) { HistoryStats.monthDays(data, year, month, now) }
    val monthCount = remember(monthDays) { monthDays.filter { it.inMonth }.sumOf { it.sessionCount } }
    val exerciseIds = remember(data, program) { HistoryStats.exerciseIds(data, program) }
    val selectedExerciseId = chartExerciseId.takeIf { it in exerciseIds } ?: exerciseIds.firstOrNull().orEmpty()
    val chartExerciseType = remember(data, selectedExerciseId, program) {
        HistoryStats.exerciseType(data, selectedExerciseId, program)
    }
    val chartMetric = when {
        chartExerciseType == ExerciseType.REPS -> ChartMetric.REPS
        chartExerciseType == ExerciseType.TIME -> ChartMetric.TIME
        selectedExerciseId == BIG3_EXERCISE_ID -> if (chartMetricCode == ChartMetric.E1RM.code) ChartMetric.E1RM else ChartMetric.WEIGHT
        else -> ChartMetric.fromCode(chartMetricCode)
    }
    val chartRange = ChartRange.fromCode(chartRangeCode)
    val chartPoints = remember(data, selectedExerciseId, chartRange, now) {
        HistoryStats.points(data, selectedExerciseId, chartRange, now)
    }
    val chartAggregated = remember(data, selectedExerciseId, chartRange, now) {
        HistoryStats.isAggregated(data, selectedExerciseId, chartRange, now)
    }
    val chartValues = remember(chartPoints, chartMetric) {
        chartPoints.mapNotNull { point ->
            point.valueFor(chartMetric)?.let { value -> point to value }
        }
    }
    val achievements = remember(data, now) { HistoryStats.achievements(data, now) }
    val goalIds = remember(data, program) {
        orderedGoalIds(data.goalWeightsKg.keys, program, data.history)
            .filter { id -> HistoryStats.exerciseType(data, id, program) == ExerciseType.WEIGHT_REPS }
    }
    val big3TotalKg = remember(data) { HistoryStats.big3TotalKg(data) }
    val big3Best = remember(data) { HistoryStats.big3Best(data) }
    val sessionsOnSelected = remember(data, selectedDate) {
        selectedDate?.let { HistoryStats.sessionsOnDay(data, it) }.orEmpty()
    }
    val query = searchQuery.trim()
    val filteredSessions = remember(history, query, localeCode) {
        val matches = if (query.isEmpty()) {
            history
        } else {
            history.filter { session ->
                session.dayTitle.contains(query, ignoreCase = true) ||
                    formatDateWithWeekday(session.finishedAt, localeCode).contains(query, ignoreCase = true) ||
                    session.entries.any { entry ->
                        entry.displayName(strings).contains(query, ignoreCase = true) ||
                            entry.exerciseId.contains(query, ignoreCase = true)
                    }
            }
        }
        matches.sortedByDescending { it.finishedAt }
    }

    LaunchedEffect(selectedExerciseId, chartMetric, chartRange) {
        selectedPointIndex = null
    }

    LaunchedEffect(query) {
        visibleSessionCount = HISTORY_PAGE_SIZE
    }

    BackHandler(enabled = showGraph) { showGraph = false }
    if (showGraph) {
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = { showGraph = false }) {
                Text("← ${strings["common.back"]}")
            }
            Text(
                text = strings["history.graph_title"],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = strings["history.graph_preview_description"],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChartCard(
                exerciseIds = exerciseIds,
                selectedExercise = selectedExerciseId,
                exerciseType = chartExerciseType,
                program = program,
                history = history,
                metric = chartMetric,
                range = chartRange,
                aggregated = chartAggregated,
                values = chartValues,
                selectedPointIndex = selectedPointIndex,
                strings = strings,
                unit = unit,
                onSelectExercise = { chartExerciseId = it },
                onSelectMetric = { chartMetricCode = it.code },
                onSelectRange = { chartRangeCode = it.code },
                onSelectPoint = { selectedPointIndex = it },
                onOpenExerciseHistory = { exerciseHistoryId = selectedExerciseId },
            )
        }
        exerciseHistoryId?.let { exerciseId ->
            ExerciseHistoryDialog(
                exerciseId = exerciseId,
                data = data,
                program = program,
                history = history,
                strings = strings,
                unit = unit,
                localeCode = localeCode,
                onDismiss = { exerciseHistoryId = null },
            )
        }
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "level") {
            LevelCard(
                level = viewModel.strengthLevel(),
                summary = summary,
                achievements = achievements,
                unit = unit,
                strings = strings,
                onOpenDetail = {
                    if (data.profile == null) onOpenSettings() else showLevelDetail = true
                },
            )
        }

        item(key = "weekly") {
            WeeklyReportCard(report = report, strings = strings, unit = unit)
        }

        item(key = "graph") {
            GraphPreviewCard(strings = strings, onClick = { showGraph = true })
        }

        item(key = "goals") {
            GoalsCard(
                goalIds = goalIds,
                goalWeightsKg = data.goalWeightsKg,
                data = data,
                program = program,
                strings = strings,
                unit = unit,
                onManage = { goalsDialog = true },
            )
        }

        item(key = "calendar") {
            CalendarCard(
                year = year,
                month = month,
                monthDays = monthDays,
                monthCount = monthCount,
                selectedDate = selectedDate,
                sessionsOnSelected = sessionsOnSelected,
                strings = strings,
                unit = unit,
                localeCode = localeCode,
                onPrevMonth = {
                    val cal = Calendar.getInstance().apply {
                        set(year, month, 1)
                        add(Calendar.MONTH, -1)
                    }
                    year = cal.get(Calendar.YEAR)
                    month = cal.get(Calendar.MONTH)
                    selectedDate = null
                },
                onNextMonth = {
                    val cal = Calendar.getInstance().apply {
                        set(year, month, 1)
                        add(Calendar.MONTH, 1)
                    }
                    year = cal.get(Calendar.YEAR)
                    month = cal.get(Calendar.MONTH)
                    selectedDate = null
                },
                onToday = {
                    val cal = Calendar.getInstance().apply { timeInMillis = now }
                    year = cal.get(Calendar.YEAR)
                    month = cal.get(Calendar.MONTH)
                    selectedDate = com.studioeaglestone.freelift.core.CycleMath.startOfDayMillis(now)
                },
                onSelectDate = { date -> selectedDate = date },
                onOpenSession = { session -> selectedSession = session },
            )
        }

        item(key = "recent_header") {
            Text(
                text = strings["history.section_recent"],
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        item(key = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings["history.search_hint"]) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (filteredSessions.isEmpty()) {
            item(key = "search_empty") {
                Text(
                    text = strings["history.search_no_results"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val visibleSessions = filteredSessions.take(visibleSessionCount)
            items(items = visibleSessions, key = { "session_${it.id}" }) { session ->
                HistorySessionCard(
                    session = session,
                    strings = strings,
                    unit = unit,
                    localeCode = localeCode,
                    onClick = { selectedSession = session },
                )
            }
            if (visibleSessions.size < filteredSessions.size) {
                item(key = "load_more") {
                    LaunchedEffect(filteredSessions.size, visibleSessionCount) {
                        visibleSessionCount = minOf(
                            visibleSessionCount + HISTORY_PAGE_SIZE,
                            filteredSessions.size,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                        )
                    }
                }
            }
        }
    }
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter),
    )
    }

    if (showLevelDetail) {
        LevelDetailDialog(
            level = viewModel.strengthLevel(),
            profile = data.profile,
            achievements = achievements,
            unit = unit,
            strings = strings,
            onDismiss = { showLevelDetail = false },
            onEditProfile = {
                showLevelDetail = false
                onOpenSettings()
            },
        )
    }

    if (goalsDialog) {
        GoalsDialog(
            viewModel = viewModel,
            program = program,
            strings = strings,
            unit = unit,
            onDismiss = { goalsDialog = false },
        )
    }

    selectedSession?.let { session ->
        val liveSession = history.firstOrNull { it.id == session.id } ?: session
        SessionDetailDialog(
            session = liveSession,
            strings = strings,
            unit = unit,
            localeCode = localeCode,
            onEdit = { editingSession = liveSession },
            onDelete = { sessionToDelete = liveSession },
            onDismiss = { selectedSession = null },
        )
    }

    sessionToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            title = { Text(strings["history.delete_confirm_title"]) },
            text = { Text(strings["history.delete_confirm_body"]) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val removed = viewModel.deleteHistorySession(target.id)
                        sessionToDelete = null
                        if (selectedSession?.id == target.id) selectedSession = null
                        if (editingSession?.id == target.id) editingSession = null
                        if (removed != null) {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = snackbarHostState.showSnackbar(
                                    message = strings["history.deleted"],
                                    actionLabel = strings["history.undo"],
                                    duration = SnackbarDuration.Short,
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreHistorySession(removed)
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(strings["history.delete"])
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToDelete = null }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }

    editingSession?.let { session ->
        EditSessionDialog(
            session = session,
            strings = strings,
            unit = unit,
            localeCode = localeCode,
            incrementKgFor = { id -> viewModel.incrementKgFor(id) },
            onDismiss = { editingSession = null },
            onSave = { updated ->
                viewModel.updateHistorySession(updated)
                editingSession = null
                selectedSession = updated
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = strings["history.updated"],
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }
}

@Composable
private fun Big3Card(
    totalKg: Double,
    best: com.studioeaglestone.freelift.core.Big3Best?,
    data: com.studioeaglestone.freelift.core.AppData,
    program: WorkoutProgram?,
    strings: AppStrings,
    unit: WeightUnit,
    onOpenGraph: () -> Unit,
) {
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
                    text = strings["history.big3_title"],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenGraph) {
                    Text("${strings["history.graph_open"]} ›")
                }
            }
            Text(
                text = WeightMath.format(totalKg, unit),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("squat", "bench", "deadlift").forEach { id ->
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = exerciseDisplayName(id, program, strings, data.history),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = WeightMath.format(HistoryStats.currentWeightKg(data, id), unit),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (best != null) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = strings["history.big3_best_label"],
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = WeightMath.format(best.totalKg, unit),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = formatDateWithYear(best.time, strings.current.locale, true),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCard(
    summary: com.studioeaglestone.freelift.core.WorkoutSummaryStats,
    strings: AppStrings,
    unit: WeightUnit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = strings["history.hero_title"],
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (summary.weeklyStreak > 0) {
                Text(
                    text = strings.format(
                        "history.hero_streak_format",
                        "count" to summary.weeklyStreak.toString(),
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(
                    text = strings["history.hero_streak_none"],
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox(
                    label = strings["history.hero_this_week_label"],
                    value = strings.format(
                        "history.hero_this_week",
                        "done" to summary.thisWeekSessions.toString(),
                        "target" to summary.thisWeekTarget.toString(),
                    ),
                    modifier = Modifier.weight(1f),
                )
                StatBox(
                    label = strings["history.hero_days_label"],
                    value = strings.format("history.hero_days", "days" to summary.daysSinceStart.toString()),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox(
                    label = strings["history.hero_total_sessions_label"],
                    value = strings.format(
                        "history.hero_total_sessions",
                        "count" to summary.totalSessions.toString(),
                    ),
                    modifier = Modifier.weight(1f),
                )
                StatBox(
                    label = strings["history.hero_total_volume_label"],
                    value = strings.format(
                        "history.hero_total_volume",
                        "volume" to formatVolume(summary.totalVolumeKg, unit),
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
            StatBox(
                label = strings["history.hero_four_weeks_label"],
                value = strings.format(
                    "history.hero_four_weeks",
                    "count" to summary.recentFourWeekGoals.toString(),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        ),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun WeeklyReportCard(
    report: com.studioeaglestone.freelift.core.WeeklyReport,
    strings: AppStrings,
    unit: WeightUnit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = strings["history.weekly_title"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = strings.format(
                    "history.weekly_this_week",
                    "sessions" to report.thisWeekSessions.toString(),
                    "volume" to formatVolume(report.thisWeekVolumeKg, unit),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (report.hasLastWeek) {
                Text(
                    text = strings.format(
                        "history.weekly_last_week",
                        "sessions" to report.lastWeekSessions.toString(),
                        "volume" to formatVolume(report.lastWeekVolumeKg, unit),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = strings.format(
                        "history.weekly_vs_last",
                        "sessions" to signedInt(report.thisWeekSessions - report.lastWeekSessions),
                        "volume" to signedVolume(report.thisWeekVolumeKg - report.lastWeekVolumeKg, unit),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            } else {
                Text(
                    text = strings["history.weekly_no_last"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GoalsCard(
    goalIds: List<String>,
    goalWeightsKg: Map<String, Double>,
    data: com.studioeaglestone.freelift.core.AppData,
    program: WorkoutProgram?,
    strings: AppStrings,
    unit: WeightUnit,
    onManage: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = strings["history.goals_title"],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onManage) {
                    Text(strings["history.goals_manage"])
                }
            }
            if (goalIds.isEmpty()) {
                Text(
                    text = strings["history.goals_empty"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                goalIds.forEach { exerciseId ->
                    val targetKg = goalWeightsKg[exerciseId] ?: return@forEach
                    val currentKg = HistoryStats.currentWeightKg(data, exerciseId)
                    val fraction = (currentKg / targetKg).coerceIn(0.0, 1.0).toFloat()
                    val reached = currentKg >= targetKg
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = exerciseDisplayName(exerciseId, program, strings, data.history),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            if (reached) {
                                Text(
                                    text = strings["history.goals_reached"],
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            drawStopIndicator = {},
                        )
                        Row {
                            Text(
                                text = strings.format(
                                    "history.goals_format",
                                    "current" to WeightMath.format(currentKg, unit),
                                    "target" to WeightMath.format(targetKg, unit),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = strings.format(
                                    "history.goals_percent",
                                    "percent" to (fraction * 100).roundToInt().toString(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalsDialog(
    viewModel: FreeLiftViewModel,
    program: WorkoutProgram?,
    strings: AppStrings,
    unit: WeightUnit,
    onDismiss: () -> Unit,
) {
    val data = viewModel.data
    val exercises = program?.allExercises().orEmpty().filter { it.type == ExerciseType.WEIGHT_REPS }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings["history.goals_set_title"]) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                exercises.forEach { exercise ->
                    val goalKg = data.goalWeightsKg[exercise.id]
                    var input by rememberSaveable(exercise.id, goalKg) {
                        mutableStateOf(goalKg?.let { WeightMath.formatExactValue(it, unit) }.orEmpty())
                    }
                    val currentKg = HistoryStats.currentWeightKg(data, exercise.id)
                    val parsed = input.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = exercise.displayName(strings),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = strings.format(
                                "history.goals_current",
                                "weight" to WeightMath.format(currentKg, unit),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = input,
                                onValueChange = { input = it },
                                label = { Text("${strings["history.goals_input_hint"]} (${unit.code})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (parsed != null) {
                                        viewModel.setGoalWeightKg(exercise.id, WeightMath.toKg(parsed, unit))
                                    }
                                },
                                enabled = parsed != null,
                            ) {
                                Text(strings["history.goals_save"])
                            }
                        }
                        if (goalKg != null) {
                            TextButton(onClick = { viewModel.clearGoal(exercise.id) }) {
                                Text(strings["history.goals_remove"])
                            }
                        }
                    }
                    HorizontalDivider()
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarCard(
    year: Int,
    month: Int,
    monthDays: List<com.studioeaglestone.freelift.core.MonthDayInfo>,
    monthCount: Int,
    selectedDate: Long?,
    sessionsOnSelected: List<WorkoutSession>,
    strings: AppStrings,
    unit: WeightUnit,
    localeCode: String,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onSelectDate: (Long) -> Unit,
    onOpenSession: (WorkoutSession) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings["history.calendar_title"],
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val recoveryCount = monthDays.count { it.inMonth && it.recovery }
                    Text(
                        text = if (recoveryCount > 0) {
                            strings.format(
                                "history.calendar_summary_recovery",
                                "count" to monthCount.toString(),
                                "recovery" to recoveryCount.toString(),
                            )
                        } else {
                            strings.format("history.calendar_summary", "count" to monthCount.toString())
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onToday) {
                    Text(strings["history.calendar_today"])
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onPrevMonth) {
                    Text("‹ ${strings["history.calendar_prev"]}")
                }
                Text(
                    text = formatMonth(year, month, localeCode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onNextMonth) {
                    Text("${strings["history.calendar_next"]} ›")
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                (1..7).forEach { isoDay ->
                    Text(
                        text = weekdayLabel(isoDay, strings),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            monthDays.chunked(7).forEach { week ->
                val recoveryIndices = week.mapIndexedNotNull { index, day ->
                    if (day.recovery) index else null
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEachIndexed { index, day ->
                        val description = when {
                            !day.inMonth -> strings.format(
                                "history.calendar_a11y_empty",
                                "day" to day.dayOfMonth.toString(),
                            )
                            day.inProgress -> strings.format(
                                "history.calendar_a11y_active",
                                "day" to day.dayOfMonth.toString(),
                            )
                            day.sessionCount > 0 && day.recovery -> strings.format(
                                "history.calendar_a11y_recovery",
                                "day" to day.dayOfMonth.toString(),
                                "count" to day.sessionCount.toString(),
                            )
                            day.sessionCount > 0 -> strings.format(
                                "history.calendar_a11y_done",
                                "day" to day.dayOfMonth.toString(),
                                "count" to day.sessionCount.toString(),
                            )
                            day.isToday -> strings.format(
                                "history.calendar_a11y_today",
                                "day" to day.dayOfMonth.toString(),
                            )
                            day.rest -> strings.format(
                                "history.calendar_a11y_rest",
                                "day" to day.dayOfMonth.toString(),
                            )
                            day.scheduled -> strings.format(
                                "history.calendar_a11y_scheduled",
                                "day" to day.dayOfMonth.toString(),
                            )
                            else -> strings.format(
                                "history.calendar_a11y_empty",
                                "day" to day.dayOfMonth.toString(),
                            )
                        }
                        val groupModifier = if (day.recovery) {
                            val shape = when {
                                index == recoveryIndices.first() && index == recoveryIndices.last() ->
                                    RoundedCornerShape(12.dp)
                                index == recoveryIndices.first() ->
                                    RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
                                index == recoveryIndices.last() ->
                                    RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)
                                else -> RectangleShape
                            }
                            Modifier.background(MaterialTheme.colorScheme.secondaryContainer, shape)
                        } else {
                            Modifier
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .then(groupModifier)
                                .clickable(enabled = day.inMonth) { onSelectDate(day.dateMillis) }
                                .clearAndSetSemantics { contentDescription = description },
                            contentAlignment = Alignment.Center,
                        ) {
                            val done = day.sessionCount > 0
                            val selected = selectedDate != null && sameDay(selectedDate, day.dateMillis)
                            val baseModifier = Modifier
                                .size(36.dp)
                                .then(
                                    when {
                                        done -> Modifier.background(
                                            if (day.recovery) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            CircleShape,
                                        )
                                        day.inProgress -> Modifier.background(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            CircleShape,
                                        )
                                        else -> Modifier
                                    },
                                )
                                .then(
                                    if (day.isToday) {
                                        Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    } else if (selected) {
                                        Modifier.border(1.5.dp, MaterialTheme.colorScheme.secondary, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                            Box(
                                modifier = baseModifier,
                                contentAlignment = Alignment.Center,
                            ) {
                                if (day.inMonth) {
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (day.isToday || selected) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            done -> MaterialTheme.colorScheme.onPrimary
                                            day.inProgress -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                            if (day.inMonth && !done) {
                                val dotColor = when {
                                    day.rest -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
                                    day.scheduled -> MaterialTheme.colorScheme.primary
                                    else -> null
                                }
                                if (dotColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 3.dp)
                                            .size(4.dp)
                                            .background(dotColor, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LegendItem(color = MaterialTheme.colorScheme.primary, label = strings["history.calendar_legend_done"])
                LegendItem(color = MaterialTheme.colorScheme.onSecondaryContainer, label = strings["history.calendar_legend_recovery"])
                LegendItem(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f), label = strings["history.calendar_legend_rest"])
                LegendItem(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), label = strings["history.calendar_legend_scheduled"])
                LegendItem(color = MaterialTheme.colorScheme.secondary, label = strings["history.calendar_legend_today"])
                LegendItem(color = MaterialTheme.colorScheme.primaryContainer, label = strings["history.calendar_legend_active"])
            }
            if (selectedDate != null) {
                HorizontalDivider()
                Text(
                    text = strings.format(
                        "history.calendar_day_sessions",
                        "date" to formatDateWithWeekday(selectedDate, localeCode),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (sessionsOnSelected.isEmpty()) {
                    Text(
                        text = strings["history.calendar_no_sessions"],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    sessionsOnSelected.forEach { session ->
                        CompactDaySessionRow(
                            session = session,
                            strings = strings,
                            unit = unit,
                            onClick = { onOpenSession(session) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompactDaySessionRow(
    session: WorkoutSession,
    strings: AppStrings,
    unit: WeightUnit,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.dayTitle.ifBlank {
                        strings.format(
                            "history.day_format",
                            "day" to if (session.dayIndex % 2 == 0) "A" else "B",
                        )
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings.format(
                        "history.session_volume",
                        "volume" to formatVolume(HistoryStats.sessionVolumeKg(session), unit),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "›",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GraphPreviewCard(
    strings: AppStrings,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = strings["history.graph_title"],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings["history.graph_preview_description"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${strings["history.graph_open"]} ›",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ChartCard(
    exerciseIds: List<String>,
    selectedExercise: String,
    exerciseType: ExerciseType,
    program: WorkoutProgram?,
    history: List<WorkoutSession>,
    metric: ChartMetric,
    range: ChartRange,
    aggregated: Boolean,
    values: List<Pair<ExercisePoint, Double>>,
    selectedPointIndex: Int?,
    strings: AppStrings,
    unit: WeightUnit,
    onSelectExercise: (String) -> Unit,
    onSelectMetric: (ChartMetric) -> Unit,
    onSelectRange: (ChartRange) -> Unit,
    onSelectPoint: (Int?) -> Unit,
    onOpenExerciseHistory: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (exerciseIds.isEmpty()) {
                Text(
                    text = strings["history.chart_no_exercise"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            Text(
                text = strings["history.graph_exercise"],
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                exerciseIds.forEach { id ->
                    FilterChip(
                        selected = id == selectedExercise,
                        onClick = { onSelectExercise(id) },
                        label = { Text(exerciseDisplayName(id, program, strings, history)) },
                    )
                }
            }
            if (exerciseType == ExerciseType.WEIGHT_REPS) {
                Text(
                    text = strings["history.graph_metric"],
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val metrics = if (selectedExercise == BIG3_EXERCISE_ID) {
                        listOf(ChartMetric.WEIGHT, ChartMetric.E1RM)
                    } else {
                        listOf(ChartMetric.WEIGHT, ChartMetric.E1RM, ChartMetric.VOLUME)
                    }
                    metrics.forEach { item ->
                        FilterChip(
                            selected = item == metric,
                            onClick = { onSelectMetric(item) },
                            label = { Text(strings[metricLabelKey(item)]) },
                        )
                    }
                }
            }
            Text(
                text = strings["history.graph_range"],
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChartRange.entries.forEach { item ->
                    FilterChip(
                        selected = item == range,
                        onClick = { onSelectRange(item) },
                        label = { Text(strings[rangeLabelKey(item)]) },
                    )
                }
            }
            if (aggregated && values.isNotEmpty()) {
                Text(
                    text = strings.format("history.chart_grouped", "count" to values.size.toString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (values.isEmpty()) {
                Text(
                    text = strings["history.chart_no_data"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val single = values.size == 1
                val minValue = values.minOf { it.second }
                val maxValue = values.maxOf { it.second }
                val selected = selectedPointIndex?.takeIf { it in values.indices }
                val showYear = !single &&
                    yearOf(values.first().first.time) != yearOf(values.last().first.time)
                if (single) {
                    val pair = values.first()
                    Text(
                        text = formatChartValue(metric, pair.second, unit, strings),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = strings["history.chart_single_hint"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    ChartSummaryLine(
                        metric = metric,
                        values = values,
                        strings = strings,
                        unit = unit,
                        onOpenExerciseHistory = onOpenExerciseHistory,
                    )
                }
                val primary = MaterialTheme.colorScheme.primary
                val onSurface = MaterialTheme.colorScheme.onSurface
                val surface = MaterialTheme.colorScheme.surface
                val gridColor = MaterialTheme.colorScheme.outlineVariant
                val selectedColor = MaterialTheme.colorScheme.secondary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (single) 200.dp else 300.dp),
                ) {
                    if (!single) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(end = 6.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatChartValue(metric, maxValue, unit, strings),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatChartValue(metric, minValue, unit, strings),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(values, metric) {
                                detectTapGestures { offset ->
                                    val count = values.size
                                    if (count == 0) return@detectTapGestures
                                    val left = 12.dp.toPx()
                                    val right = size.width - 12.dp.toPx()
                                    var bestIndex = 0
                                    var bestDistance = Float.MAX_VALUE
                                    for (index in 0 until count) {
                                        val x = if (count == 1) {
                                            (left + right) / 2f
                                        } else {
                                            left + (right - left) * index / (count - 1)
                                        }
                                        val distance = kotlin.math.abs(x - offset.x)
                                        if (distance < bestDistance) {
                                            bestDistance = distance
                                            bestIndex = index
                                        }
                                    }
                                    if (bestDistance <= 36.dp.toPx()) {
                                        onSelectPoint(bestIndex)
                                    } else {
                                        onSelectPoint(null)
                                    }
                                }
                            },
                    ) {
                        val count = values.size
                        val left = 12.dp.toPx()
                        val right = size.width - 12.dp.toPx()
                        val top = 10.dp.toPx()
                        val bottom = size.height - 10.dp.toPx()
                        val usableHeight = (bottom - top).coerceAtLeast(1f)
                        val span = (maxValue - minValue).takeIf { it > 1e-9 } ?: maxOf(1.0, maxValue * 0.1)
                        val padding = span * 0.12
                        val low = minValue - padding
                        val high = maxValue + padding
                        val highSpan = (high - low).coerceAtLeast(1e-9)

                        fun xFor(index: Int): Float =
                            if (count == 1) (left + right) / 2f else left + (right - left) * index / (count - 1)

                        fun yFor(value: Double): Float =
                            bottom - ((value - low) / highSpan * usableHeight).toFloat()

                        for (line in 0..2) {
                            val y = top + usableHeight * line / 2f
                            drawLine(
                                color = gridColor.copy(alpha = 0.5f),
                                start = Offset(left, y),
                                end = Offset(right, y),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                        if (count > 1) {
                            val path = Path()
                            values.forEachIndexed { index, pair ->
                                val x = xFor(index)
                                val y = yFor(pair.second)
                                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(
                                path = path,
                                color = primary,
                                style = Stroke(
                                    width = if (count > 18) 2.dp.toPx() else 2.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                        values.forEachIndexed { index, pair ->
                            val x = xFor(index)
                            val y = yFor(pair.second)
                            val isSelected = selected == index || single
                            if (isSelected) {
                                drawCircle(
                                    color = selectedColor.copy(alpha = 0.25f),
                                    radius = if (single) 14.dp.toPx() else 10.dp.toPx(),
                                    center = Offset(x, y),
                                )
                            }
                            val dense = count > 18
                            val radius = when {
                                single -> 7.dp.toPx()
                                isSelected -> if (dense) 5.dp.toPx() else 6.dp.toPx()
                                dense -> 3.dp.toPx()
                                else -> 5.dp.toPx()
                            }
                            val success = pair.first.success && pair.first.valueFor(metric) != null
                            if (success) {
                                drawCircle(
                                    color = primary,
                                    radius = radius,
                                    center = Offset(x, y),
                                )
                            } else {
                                drawCircle(
                                    color = surface,
                                    radius = radius,
                                    center = Offset(x, y),
                                )
                                drawCircle(
                                    color = primary,
                                    radius = radius,
                                    center = Offset(x, y),
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                        }
                    }
                }
                if (single) {
                    Text(
                        text = formatShortDate(values.first().first.time, strings.current.locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatDateWithYear(values.first().first.time, strings.current.locale, showYear),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (values.size >= 12) {
                            Text(
                                text = formatDateWithYear(values[values.size / 2].first.time, strings.current.locale, showYear),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = formatDateWithYear(values.last().first.time, strings.current.locale, showYear),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (selected != null) {
                    val pair = values[selected]
                    Text(
                        text = strings.format(
                            "history.chart_selected",
                            "date" to formatDateWithYear(pair.first.time, strings.current.locale, showYear),
                            "value" to formatChartValue(metric, pair.second, unit, strings),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (selectedExercise != BIG3_EXERCISE_ID) {
                Button(
                    onClick = onOpenExerciseHistory,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings["history.chart_exercise_history"])
                }
            }
        }
    }
}

@Composable
private fun ChartSummaryLine(
    metric: ChartMetric,
    values: List<Pair<ExercisePoint, Double>>,
    strings: AppStrings,
    unit: WeightUnit,
    onOpenExerciseHistory: () -> Unit,
) {
    val start = values.first().second
    val end = values.last().second
    val delta = end - start
    val best = values.maxOf { it.second }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = strings.format(
                "history.chart_summary",
                "start" to formatChartValue(metric, start, unit, strings),
                "now" to formatChartValue(metric, end, unit, strings),
                "delta" to signedChartValue(metric, delta, unit, strings),
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = strings.format(
                "history.chart_best",
                "value" to formatChartValue(metric, best, unit, strings),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BadgesCard(
    achievements: List<Achievement>,
    strings: AppStrings,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = strings["history.badges_title"],
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            achievements.forEach { achievement ->
                Card(
                    modifier = Modifier.width(150.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (achievement.unlocked) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = strings[achievement.titleKey],
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = strings[achievement.descriptionKey],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (achievement.unlocked) {
                            Text(
                                text = strings["history.badge_unlocked"],
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            val progressText = if (achievement.target > 1) {
                                strings.format(
                                    "history.badge_progress",
                                    "progress" to achievement.progress.toString(),
                                    "target" to achievement.target.toString(),
                                )
                            } else {
                                strings["history.badge_locked"]
                            }
                            Text(
                                text = progressText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySessionCard(
    session: WorkoutSession,
    strings: AppStrings,
    unit: WeightUnit,
    localeCode: String,
    onClick: () -> Unit,
) {
    val durationMinutes = ((session.finishedAt - session.startedAt) / 60_000.0).roundToInt().coerceAtLeast(1)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                Text(
                    text = session.dayTitle.ifBlank {
                        strings.format(
                            "history.day_format",
                            "day" to if (session.dayIndex % 2 == 0) "A" else "B",
                        )
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = formatDateWithWeekday(session.finishedAt, localeCode),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.format(
                        "history.session_duration",
                        "minutes" to durationMinutes.toString(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = strings.format(
                        "history.session_volume",
                        "volume" to formatVolume(HistoryStats.sessionVolumeKg(session), unit),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            session.entries.forEach { entry ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.displayName(strings),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.format(
                                    "history.session_sets",
                                    "done" to entry.completedSets.toString(),
                                    "total" to entry.targetSets.toString(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (entry.failed) {
                                Text(
                                    text = strings["history.record_failed"],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else if (entry.deloaded) {
                                Text(
                                    text = strings["history.record_deload"],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    Text(
                        text = if (entry.exerciseType == ExerciseType.WEIGHT_REPS) {
                            WeightMath.format(entry.weightKg, unit)
                        } else {
                            targetValueLabel(entry.exerciseType, entry.targetReps, strings)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionDetailDialog(
    session: WorkoutSession,
    strings: AppStrings,
    unit: WeightUnit,
    localeCode: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dayTitle = session.dayTitle.ifBlank {
        strings.format(
            "history.day_format",
            "day" to if (session.dayIndex % 2 == 0) "A" else "B",
        )
    }
    val durationMinutes = ((session.finishedAt - session.startedAt) / 60_000.0).roundToInt().coerceAtLeast(1)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.format("history.session_title", "day" to dayTitle))
                Text(
                    text = formatDateWithWeekday(session.finishedAt, localeCode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = strings.format(
                        "history.session_volume",
                        "volume" to formatVolume(HistoryStats.sessionVolumeKg(session), unit),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = strings.format("history.session_duration", "minutes" to durationMinutes.toString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                session.entries.forEach { entry ->
                    SessionDetailEntryRow(
                        entry = entry,
                        strings = strings,
                        unit = unit,
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(strings["history.delete"])
                }
                TextButton(onClick = onEdit) {
                    Text(strings["history.edit"])
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["common.close"])
            }
        },
    )
}

private data class EntryDraft(
    val entry: SessionEntry,
    val weightKg: Double = entry.weightKg,
    val targetReps: Int = entry.targetReps,
    val completedSets: Int = entry.completedSets,
    val failed: Boolean = entry.failed,
) {
    fun toEntry(): SessionEntry = HistoryEditRules.editEntry(
        entry = entry,
        weightKg = weightKg,
        targetReps = targetReps,
        completedSets = completedSets,
        failed = failed,
    )
}

@Composable
private fun EditSessionDialog(
    session: WorkoutSession,
    strings: AppStrings,
    unit: WeightUnit,
    localeCode: String,
    incrementKgFor: (String) -> Double,
    onDismiss: () -> Unit,
    onSave: (WorkoutSession) -> Unit,
) {
    val initialDrafts = remember(session.id, session) { session.entries.map { EntryDraft(it) } }
    var drafts by remember(session.id, session) { mutableStateOf(initialDrafts) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }
    val changed = drafts != initialDrafts
    val dayTitle = session.dayTitle.ifBlank {
        strings.format(
            "history.day_format",
            "day" to if (session.dayIndex % 2 == 0) "A" else "B",
        )
    }
    val requestDismiss = {
        if (changed) showDiscardConfirm = true else onDismiss()
    }

    Dialog(
        onDismissRequest = requestDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = strings["history.edit_title"],
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "$dayTitle · ${formatDateWithWeekday(session.finishedAt, localeCode)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    drafts.forEachIndexed { index, draft ->
                        val entry = draft.entry
                        val update: (EntryDraft) -> Unit = { next ->
                            drafts = drafts.toMutableList().also { it[index] = next }
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = entry.displayName(strings),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (entry.exerciseType == ExerciseType.WEIGHT_REPS) {
                                    val increment = incrementKgFor(entry.exerciseId)
                                    EditStepperRow(
                                        label = strings["history.edit_weight"],
                                        value = WeightMath.format(draft.weightKg, unit),
                                        minusEnabled = draft.weightKg > 0.0,
                                        plusEnabled = true,
                                        onMinus = {
                                            update(
                                                draft.copy(
                                                    weightKg = HistoryEditRules.clampWeightKg(
                                                        draft.weightKg - increment,
                                                    ),
                                                ),
                                            )
                                        },
                                        onPlus = {
                                            update(
                                                draft.copy(
                                                    weightKg = HistoryEditRules.clampWeightKg(
                                                        draft.weightKg + increment,
                                                    ),
                                                ),
                                            )
                                        },
                                    )
                                }
                                val targetLabel = if (entry.exerciseType == ExerciseType.TIME) {
                                    strings["history.edit_target_seconds"]
                                } else {
                                    strings["history.edit_target_reps"]
                                }
                                EditStepperRow(
                                    label = targetLabel,
                                    value = draft.targetReps.toString(),
                                    minusEnabled = draft.targetReps > 1,
                                    plusEnabled = true,
                                    onMinus = {
                                        update(
                                            draft.copy(
                                                targetReps = HistoryEditRules.clampTargetValue(draft.targetReps - 1),
                                            ),
                                        )
                                    },
                                    onPlus = {
                                        update(draft.copy(targetReps = draft.targetReps + 1))
                                    },
                                )
                                val allowedSets = entry.targetSets + entry.extraSets.coerceAtLeast(0)
                                EditStepperRow(
                                    label = strings["history.edit_completed_sets"],
                                    value = "${draft.completedSets}/$allowedSets",
                                    minusEnabled = draft.completedSets > 0,
                                    plusEnabled = draft.completedSets < allowedSets,
                                    onMinus = {
                                        update(
                                            draft.copy(
                                                completedSets = HistoryEditRules.clampCompletedSets(
                                                    draft.completedSets - 1,
                                                    entry.targetSets,
                                                    entry.extraSets,
                                                ),
                                            ),
                                        )
                                    },
                                    onPlus = {
                                        update(
                                            draft.copy(
                                                completedSets = HistoryEditRules.clampCompletedSets(
                                                    draft.completedSets + 1,
                                                    entry.targetSets,
                                                    entry.extraSets,
                                                ),
                                            ),
                                        )
                                    },
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = strings["history.edit_failed"],
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = draft.failed,
                                        onCheckedChange = { failed -> update(draft.copy(failed = failed)) },
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = requestDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(strings["common.cancel"])
                    }
                    Button(
                        onClick = {
                            onSave(session.copy(entries = drafts.map { it.toEntry() }))
                        },
                        enabled = changed,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(strings["history.edit_save"])
                    }
                }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(strings["history.discard_title"]) },
            text = { Text(strings["history.discard_body"]) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(strings["history.discard_confirm"])
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(strings["common.cancel"])
                }
            },
        )
    }
}

@Composable
private fun EditStepperRow(
    label: String,
    value: String,
    minusEnabled: Boolean,
    plusEnabled: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = onMinus,
            enabled = minusEnabled,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(44.dp),
        ) {
            Text("−", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 64.dp, max = 96.dp),
        )
        OutlinedButton(
            onClick = onPlus,
            enabled = plusEnabled,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(44.dp),
        ) {
            Text("+", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SessionDetailEntryRow(
    entry: SessionEntry,
    strings: AppStrings,
    unit: WeightUnit,
) {
    val statusLabel = when {
        entry.deloaded -> strings["history.record_deload"]
        entry.failed -> strings["history.record_failed"]
        else -> strings["history.record_success"]
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = entry.displayName(strings),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (entry.exerciseType == ExerciseType.WEIGHT_REPS) {
                    WeightMath.format(entry.weightKg, unit)
                } else {
                    targetValueLabel(entry.exerciseType, entry.targetReps, strings)
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = strings.format(
                    "history.session_sets",
                    "done" to entry.completedSets.toString(),
                    "total" to entry.targetSets.toString(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (entry.failed || entry.deloaded) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
        if (HistoryStats.hasCustomReps(entry)) {
            val perSet = HistoryStats.repsPerSet(entry).joinToString(" · ")
            Text(
                text = if (entry.exerciseType == ExerciseType.TIME) {
                    strings.format("history.seconds_per_set", "values" to perSet)
                } else {
                    strings.format("history.reps_per_set", "values" to perSet)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (entry.exerciseType == ExerciseType.WEIGHT_REPS) {
            Text(
                text = strings.format(
                    "history.session_volume",
                    "volume" to formatVolume(HistoryStats.entryVolumeKg(entry), unit),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExerciseHistoryDialog(
    exerciseId: String,
    data: com.studioeaglestone.freelift.core.AppData,
    program: WorkoutProgram?,
    history: List<WorkoutSession>,
    strings: AppStrings,
    unit: WeightUnit,
    localeCode: String,
    onDismiss: () -> Unit,
) {
    val items = remember(data.history, exerciseId) {
        HistoryStats.exerciseHistory(data, exerciseId)
    }
    val name = exerciseDisplayName(exerciseId, program, strings, history)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.format("history.exercise_history_title", "name" to name)) },
        text = {
            if (items.isEmpty()) {
                Text(strings["history.exercise_history_empty"])
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = formatDateWithWeekday(item.finishedAt, localeCode),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val mainValue = if (item.entry.exerciseType == ExerciseType.WEIGHT_REPS) {
                                WeightMath.format(item.entry.weightKg, unit)
                            } else {
                                targetValueLabel(item.entry.exerciseType, item.entry.targetReps, strings)
                            }
                            Text(
                                text = mainValue + " · " +
                                    strings.format(
                                        "history.session_sets",
                                        "done" to item.entry.completedSets.toString(),
                                        "total" to item.entry.targetSets.toString(),
                                    ) + if (item.entry.failed) {
                                    " · ${strings["history.record_failed"]}"
                                } else if (item.entry.deloaded) {
                                    " · ${strings["history.record_deload"]}"
                                } else {
                                    ""
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        HorizontalDivider()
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

private fun orderedGoalIds(
    goalIds: Set<String>,
    program: WorkoutProgram?,
    history: List<WorkoutSession>,
): List<String> {
    val ordered = LinkedHashSet<String>()
    program?.allExercises()?.forEach { exercise ->
        if (exercise.id in goalIds) ordered += exercise.id
    }
    goalIds.forEach { id -> if (id !in ordered) ordered += id }
    return ordered.toList()
}

private fun exerciseDisplayName(
    exerciseId: String,
    program: WorkoutProgram?,
    strings: AppStrings,
    history: List<WorkoutSession>,
): String {
    if (exerciseId == BIG3_EXERCISE_ID) return strings["history.big3_title"]
    program?.allExercises()?.firstOrNull { it.id == exerciseId }?.let { return it.displayName(strings) }
    Exercises.byId(exerciseId)?.let { return it.displayName(strings) }
    history.forEach { session ->
        session.entries.firstOrNull { it.exerciseId == exerciseId }?.let { entry ->
            return entry.displayName(strings)
        }
    }
    return exerciseId
}

private fun metricLabelKey(metric: ChartMetric): String = when (metric) {
    ChartMetric.WEIGHT -> "history.metric_weight"
    ChartMetric.E1RM -> "history.metric_e1rm"
    ChartMetric.VOLUME -> "history.metric_volume"
    ChartMetric.REPS -> "history.metric_reps"
    ChartMetric.TIME -> "history.metric_time"
}

private fun rangeLabelKey(range: ChartRange): String = when (range) {
    ChartRange.FOUR_WEEKS -> "history.range_4w"
    ChartRange.SIX_MONTHS -> "history.range_6m"
    ChartRange.ONE_YEAR -> "history.range_1y"
    ChartRange.ALL -> "history.range_all"
}

private fun yearOf(millis: Long): Int = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.YEAR)

private fun sameDay(a: Long, b: Long): Boolean {
    val calA = Calendar.getInstance().apply { timeInMillis = a }
    val calB = Calendar.getInstance().apply { timeInMillis = b }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

private fun formatVolume(kg: Double, unit: WeightUnit): String =
    "${String.format(Locale.US, "%.0f", WeightMath.toDisplay(kg, unit))} ${unit.code}"

private fun formatChartValue(metric: ChartMetric, kg: Double, unit: WeightUnit, strings: AppStrings): String = when (metric) {
    ChartMetric.WEIGHT -> WeightMath.format(kg, unit)
    ChartMetric.E1RM -> WeightMath.formatExact(kg, unit)
    ChartMetric.VOLUME -> formatVolume(kg, unit)
    ChartMetric.REPS -> strings.format("history.unit_reps", "value" to kg.roundToInt().toString())
    ChartMetric.TIME -> strings.format("history.unit_seconds", "value" to kg.roundToInt().toString())
}

private fun signedChartValue(metric: ChartMetric, deltaKg: Double, unit: WeightUnit, strings: AppStrings): String {
    val absolute = kotlin.math.abs(deltaKg)
    val text = when (metric) {
        ChartMetric.WEIGHT, ChartMetric.E1RM -> "${WeightMath.formatExactValue(absolute, unit)} ${unit.code}"
        ChartMetric.VOLUME -> formatVolume(absolute, unit)
        ChartMetric.REPS -> strings.format("history.unit_reps", "value" to absolute.roundToInt().toString())
        ChartMetric.TIME -> strings.format("history.unit_seconds", "value" to absolute.roundToInt().toString())
    }
    return (if (deltaKg < 0) "−" else "+") + text
}

private fun signedVolume(deltaKg: Double, unit: WeightUnit): String {
    val absolute = formatVolume(kotlin.math.abs(deltaKg), unit)
    return (if (deltaKg < 0) "−" else "+") + absolute
}

private fun signedInt(delta: Int): String = if (delta < 0) "−${-delta}" else "+$delta"
