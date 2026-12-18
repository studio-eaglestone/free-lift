package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.studioeaglestone.freelift.core.Achievement
import com.studioeaglestone.freelift.core.ChartMetric
import com.studioeaglestone.freelift.core.ChartRange
import com.studioeaglestone.freelift.core.ExercisePoint
import com.studioeaglestone.freelift.core.Exercises
import com.studioeaglestone.freelift.core.HistoryStats
import com.studioeaglestone.freelift.core.RecordStatus
import com.studioeaglestone.freelift.core.SessionEntry
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutProgram
import com.studioeaglestone.freelift.core.WorkoutSession
import com.studioeaglestone.freelift.i18n.AppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    viewModel: FreeLiftViewModel,
    strings: AppStrings,
    modifier: Modifier = Modifier,
) {
    val data = viewModel.data
    val history = data.history
    val unit = viewModel.settings.unit
    val localeCode = strings.current.locale
    val now = System.currentTimeMillis()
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
    var selectedSession by remember { mutableStateOf<WorkoutSession?>(null) }
    var exerciseHistoryId by remember { mutableStateOf<String?>(null) }
    val todayCal = remember { Calendar.getInstance().apply { timeInMillis = now } }
    var year by rememberSaveable { mutableStateOf(todayCal.get(Calendar.YEAR)) }
    var month by rememberSaveable { mutableStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var chartExerciseId by rememberSaveable { mutableStateOf("") }
    var chartMetricCode by rememberSaveable { mutableStateOf(ChartMetric.WEIGHT.code) }
    var chartRangeCode by rememberSaveable { mutableStateOf(ChartRange.TWELVE_WEEKS.code) }
    var selectedPointIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    val summary = HistoryStats.summary(data, now)
    val report = HistoryStats.weeklyReport(data, now)
    val monthDays = HistoryStats.monthDays(data, year, month, now)
    val monthCount = monthDays.filter { it.inMonth }.sumOf { it.sessionCount }
    val exerciseIds = HistoryStats.exerciseIds(data, program)
    val selectedExerciseId = chartExerciseId.takeIf { it in exerciseIds } ?: exerciseIds.firstOrNull().orEmpty()
    val chartMetric = ChartMetric.fromCode(chartMetricCode)
    val chartRange = ChartRange.fromCode(chartRangeCode)
    val chartPoints = HistoryStats.points(data, selectedExerciseId, chartRange, now)
    val chartValues = chartPoints.mapNotNull { point ->
        point.valueFor(chartMetric)?.let { value -> point to value }
    }
    val achievements = HistoryStats.achievements(data, now)
    val goalIds = orderedGoalIds(data.goalWeightsKg.keys, program, history)

    LaunchedEffect(selectedExerciseId, chartMetric, chartRange) {
        selectedPointIndex = null
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HeroCard(summary = summary, strings = strings, unit = unit)

        WeeklyReportCard(report = report, strings = strings, unit = unit)

        GoalsCard(
            goalIds = goalIds,
            goalWeightsKg = data.goalWeightsKg,
            data = data,
            program = program,
            strings = strings,
            unit = unit,
            onManage = { goalsDialog = true },
        )

        CalendarCard(
            year = year,
            month = month,
            monthDays = monthDays,
            monthCount = monthCount,
            selectedDate = selectedDate,
            sessionsOnSelected = selectedDate?.let { HistoryStats.sessionsOnDay(data, it) }.orEmpty(),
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

        ChartCard(
            exerciseIds = exerciseIds,
            selectedExercise = selectedExerciseId,
            program = program,
            history = history,
            metric = chartMetric,
            range = chartRange,
            points = chartPoints,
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

        BadgesCard(achievements = achievements, strings = strings)

        Text(
            text = strings["history.section_recent"],
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(strings["history.search_hint"]) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val query = searchQuery.trim()
        val filteredSessions = history
            .filter { session ->
                query.isEmpty() ||
                    session.dayTitle.contains(query, ignoreCase = true) ||
                    formatDateWithWeekday(session.finishedAt, localeCode).contains(query, ignoreCase = true) ||
                    session.entries.any { entry ->
                        entry.displayName(strings).contains(query, ignoreCase = true) ||
                            entry.exerciseId.contains(query, ignoreCase = true)
                    }
            }
            .sortedByDescending { it.finishedAt }
        if (filteredSessions.isEmpty()) {
            Text(
                text = strings["history.search_no_results"],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            filteredSessions.forEach { session ->
                HistorySessionCard(
                    session = session,
                    history = history,
                    strings = strings,
                    unit = unit,
                    localeCode = localeCode,
                    onClick = { selectedSession = session },
                )
            }
        }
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
        SessionDetailDialog(
            session = session,
            history = history,
            strings = strings,
            unit = unit,
            localeCode = localeCode,
            onDismiss = { selectedSession = null },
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
                    "prs" to report.thisWeekPrCount.toString(),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (report.hasLastWeek) {
                Text(
                    text = strings.format(
                        "history.weekly_last_week",
                        "sessions" to report.lastWeekSessions.toString(),
                        "volume" to formatVolume(report.lastWeekVolumeKg, unit),
                        "prs" to report.lastWeekPrCount.toString(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = strings.format(
                        "history.weekly_vs_last",
                        "sessions" to signedInt(report.thisWeekSessions - report.lastWeekSessions),
                        "volume" to signedVolume(report.thisWeekVolumeKg - report.lastWeekVolumeKg, unit),
                        "prs" to signedInt(report.thisWeekPrCount - report.lastWeekPrCount),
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
    val exercises = program?.allExercises().orEmpty()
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
                    Text(
                        text = strings.format("history.calendar_summary", "count" to monthCount.toString()),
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
                    text = monthLabel(year, month, localeCode),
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
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        val description = when {
                            !day.inMonth -> strings.format(
                                "history.calendar_a11y_empty",
                                "day" to day.dayOfMonth.toString(),
                            )
                            day.inProgress -> strings.format(
                                "history.calendar_a11y_active",
                                "day" to day.dayOfMonth.toString(),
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
                            day.scheduled -> strings.format(
                                "history.calendar_a11y_scheduled",
                                "day" to day.dayOfMonth.toString(),
                            )
                            else -> strings.format(
                                "history.calendar_a11y_empty",
                                "day" to day.dayOfMonth.toString(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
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
                                            MaterialTheme.colorScheme.primary,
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
                            if (day.inMonth && day.scheduled && !done) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 3.dp)
                                        .size(4.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendItem(color = MaterialTheme.colorScheme.primary, label = strings["history.calendar_legend_done"])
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
private fun ChartCard(
    exerciseIds: List<String>,
    selectedExercise: String,
    program: WorkoutProgram?,
    history: List<WorkoutSession>,
    metric: ChartMetric,
    range: ChartRange,
    points: List<ExercisePoint>,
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = strings["history.graph_title"],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (exerciseIds.isEmpty()) {
                Text(
                    text = strings["history.chart_no_exercise"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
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
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChartMetric.entries.forEach { item ->
                    FilterChip(
                        selected = item == metric,
                        onClick = { onSelectMetric(item) },
                        label = { Text(strings[metricLabelKey(item)]) },
                    )
                }
            }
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

            if (points.size < 2 || values.size < 2) {
                Text(
                    text = strings["history.chart_not_enough"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val minValue = values.minOf { it.second }
                val maxValue = values.maxOf { it.second }
                val selected = selectedPointIndex?.takeIf { it in values.indices }
                ChartSummaryLine(
                    metric = metric,
                    values = values,
                    strings = strings,
                    unit = unit,
                    onOpenExerciseHistory = onOpenExerciseHistory,
                )
                val primary = MaterialTheme.colorScheme.primary
                val onSurface = MaterialTheme.colorScheme.onSurface
                val surface = MaterialTheme.colorScheme.surface
                val gridColor = MaterialTheme.colorScheme.outlineVariant
                val selectedColor = MaterialTheme.colorScheme.secondary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(end = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatChartValue(metric, maxValue, unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatChartValue(metric, minValue, unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                        values.forEachIndexed { index, pair ->
                            val x = xFor(index)
                            val y = yFor(pair.second)
                            val isSelected = selected == index
                            if (isSelected) {
                                drawCircle(
                                    color = selectedColor.copy(alpha = 0.25f),
                                    radius = 10.dp.toPx(),
                                    center = Offset(x, y),
                                )
                            }
                            val radius = if (isSelected) 6.dp.toPx() else 5.dp.toPx()
                            val success = pair.first.success && pair.first.valueFor(metric) != null
                            if (success) {
                                drawCircle(
                                    color = if (pair.first.isPr) selectedColor else primary,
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
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = formatShortDate(values.first().first.time, strings.current.locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatShortDate(values.last().first.time, strings.current.locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selected != null) {
                    val pair = values[selected]
                    val selectedText = strings.format(
                        "history.chart_selected",
                        "date" to formatShortDate(pair.first.time, strings.current.locale),
                        "value" to formatChartValue(metric, pair.second, unit),
                    )
                    Text(
                        text = if (pair.first.isPr) "$selectedText · ${strings["history.pr_badge"]}" else selectedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            TextButton(onClick = onOpenExerciseHistory) {
                Text(strings["history.chart_exercise_history"])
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
                "start" to formatChartValue(metric, start, unit),
                "now" to formatChartValue(metric, end, unit),
                "delta" to signedChartValue(metric, delta, unit),
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = strings.format(
                "history.chart_best",
                "value" to formatChartValue(metric, best, unit),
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
    history: List<WorkoutSession>,
    strings: AppStrings,
    unit: WeightUnit,
    localeCode: String,
    onClick: () -> Unit,
) {
    val prCount = session.entries.count { entry ->
        HistoryStats.entryRecordStatus(entry, session, history) == RecordStatus.NEW_PR
    }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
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
                if (prCount > 0) {
                    Text(
                        text = strings["history.pr_badge"],
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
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
                if (prCount > 0) {
                    Text(
                        text = strings.format(
                            "history.session_pr_count",
                            "count" to prCount.toString(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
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
                val status = HistoryStats.entryRecordStatus(entry, session, history)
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
                            if (status == RecordStatus.NEW_PR) {
                                Text(
                                    text = strings["history.pr_badge"],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            } else if (status == RecordStatus.FIRST_RECORD) {
                                Text(
                                    text = strings["history.first_badge"],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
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
                        text = WeightMath.format(entry.weightKg, unit),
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
    history: List<WorkoutSession>,
    strings: AppStrings,
    unit: WeightUnit,
    localeCode: String,
    onDismiss: () -> Unit,
) {
    val dayTitle = session.dayTitle.ifBlank {
        strings.format(
            "history.day_format",
            "day" to if (session.dayIndex % 2 == 0) "A" else "B",
        )
    }
    val prCount = session.entries.count { entry ->
        HistoryStats.entryRecordStatus(entry, session, history) == RecordStatus.NEW_PR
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
                    text = strings.format("history.session_duration", "minutes" to durationMinutes.toString()) +
                        if (prCount > 0) {
                            " · " + strings.format("history.session_pr_count", "count" to prCount.toString())
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                session.entries.forEach { entry ->
                    SessionDetailEntryRow(
                        entry = entry,
                        status = HistoryStats.entryRecordStatus(entry, session, history),
                        strings = strings,
                        unit = unit,
                    )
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
private fun SessionDetailEntryRow(
    entry: SessionEntry,
    status: RecordStatus,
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
                text = WeightMath.format(entry.weightKg, unit),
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
            if (status == RecordStatus.NEW_PR) {
                Text(
                    text = strings["history.record_pr"],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            } else if (status == RecordStatus.FIRST_RECORD) {
                Text(
                    text = strings["history.record_first"],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatDateWithWeekday(item.finishedAt, localeCode),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                when (item.status) {
                                    RecordStatus.NEW_PR -> Text(
                                        text = strings["history.pr_badge"],
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    RecordStatus.FIRST_RECORD -> Text(
                                        text = strings["history.first_badge"],
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    RecordStatus.NONE -> Unit
                                }
                            }
                            Text(
                                text = WeightMath.format(item.entry.weightKg, unit) + " · " +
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
}

private fun rangeLabelKey(range: ChartRange): String = when (range) {
    ChartRange.FOUR_WEEKS -> "history.range_4w"
    ChartRange.TWELVE_WEEKS -> "history.range_12w"
    ChartRange.ALL -> "history.range_all"
}

private fun monthLabel(year: Int, month: Int, localeCode: String): String {
    val korean = localeCode == "kr"
    val locale = if (korean) Locale.KOREAN else Locale.ENGLISH
    val pattern = if (korean) "yyyy년 M월" else "MMMM yyyy"
    val calendar = Calendar.getInstance().apply {
        set(year, month, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return SimpleDateFormat(pattern, locale).format(Date(calendar.timeInMillis))
}

private fun sameDay(a: Long, b: Long): Boolean {
    val calA = Calendar.getInstance().apply { timeInMillis = a }
    val calB = Calendar.getInstance().apply { timeInMillis = b }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

private fun formatVolume(kg: Double, unit: WeightUnit): String =
    "${String.format(Locale.US, "%.0f", WeightMath.toDisplay(kg, unit))} ${unit.code}"

private fun formatChartValue(metric: ChartMetric, kg: Double, unit: WeightUnit): String = when (metric) {
    ChartMetric.WEIGHT -> WeightMath.format(kg, unit)
    ChartMetric.E1RM -> WeightMath.formatExact(kg, unit)
    ChartMetric.VOLUME -> formatVolume(kg, unit)
}

private fun signedChartValue(metric: ChartMetric, deltaKg: Double, unit: WeightUnit): String {
    val absolute = kotlin.math.abs(deltaKg)
    val text = when (metric) {
        ChartMetric.WEIGHT, ChartMetric.E1RM -> "${WeightMath.formatExactValue(absolute, unit)} ${unit.code}"
        ChartMetric.VOLUME -> formatVolume(absolute, unit)
    }
    return (if (deltaKg < 0) "−" else "+") + text
}

private fun signedVolume(deltaKg: Double, unit: WeightUnit): String {
    val absolute = formatVolume(kotlin.math.abs(deltaKg), unit)
    return (if (deltaKg < 0) "−" else "+") + absolute
}

private fun signedInt(delta: Int): String = if (delta < 0) "−${-delta}" else "+$delta"
