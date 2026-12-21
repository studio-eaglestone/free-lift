package com.studioeaglestone.freelift.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studioeaglestone.freelift.core.LevelRank
import com.studioeaglestone.freelift.core.RoadmapAdvisor
import com.studioeaglestone.freelift.core.RoadmapProgress
import com.studioeaglestone.freelift.core.RoadmapReason
import com.studioeaglestone.freelift.core.RoadmapRecommendation
import com.studioeaglestone.freelift.core.RoadmapStage
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutEngine
import com.studioeaglestone.freelift.core.isRoadmapProgram
import com.studioeaglestone.freelift.core.isStageAvailable
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.i18n.AppStrings

internal fun stageName(stage: RoadmapStage, strings: AppStrings): String = strings[
    when (stage) {
        RoadmapStage.BEGINNER -> "roadmap.stage_beginner"
        RoadmapStage.INTERMEDIATE -> "roadmap.stage_intermediate"
        RoadmapStage.ADVANCED -> "roadmap.stage_advanced"
    }
]

/** One-line rule for compact stage cards. */
private fun stageRuleText(
    stage: RoadmapStage,
    strings: AppStrings,
    settings: UserSettings,
    unit: WeightUnit,
): String = when (stage) {
    RoadmapStage.BEGINNER -> {
        val increase = WeightMath.format(
            settings.progressionSteps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS) *
                WeightMath.incrementKg(unit),
            unit,
        )
        strings.format("roadmap.rule_beginner", "increase" to increase)
    }
    RoadmapStage.INTERMEDIATE -> strings.format("roadmap.rule_intermediate", "percent" to "2.5")
    RoadmapStage.ADVANCED -> strings["roadmap.rule_advanced"]
}

private fun stagePrefix(stage: RoadmapStage): String = when (stage) {
    RoadmapStage.BEGINNER -> "beginner"
    RoadmapStage.INTERMEDIATE -> "intermediate"
    RoadmapStage.ADVANCED -> "advanced"
}

internal fun stageGoalText(stage: RoadmapStage, strings: AppStrings): String =
    strings["roadmap.${stagePrefix(stage)}_goal"]

/** Fills the stage "How it works" text with the user's current rule values. */
internal fun stageHowText(
    stage: RoadmapStage,
    strings: AppStrings,
    settings: UserSettings,
    unit: WeightUnit,
): String = when (stage) {
    RoadmapStage.BEGINNER -> {
        val increase = WeightMath.format(
            settings.progressionSteps.coerceIn(1, UserSettings.MAX_PROGRESSION_STEPS) *
                WeightMath.incrementKg(unit),
            unit,
        )
        strings.format(
            "roadmap.beginner_how",
            "increase" to increase,
            "count" to WorkoutEngine.MAX_CONSECUTIVE_FAILURES.toString(),
            "percent" to "10",
        )
    }
    RoadmapStage.INTERMEDIATE -> strings.format("roadmap.intermediate_how", "percent" to "2.5")
    RoadmapStage.ADVANCED -> strings["roadmap.advanced_how"]
}

/**
 * One-line roadmap row for the Workout and Programs tabs. The full goal and stage
 * details live in [RoadmapDialog], so nothing is repeated on the main screens.
 * Shown when the active program belongs to the 5×5 roadmap, including user copies.
 */
@Composable
fun RoadmapCard(
    programId: String,
    currentStage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    customProgramOrigins: Map<String, String> = emptyMap(),
    stallExerciseName: String? = null,
    progress: RoadmapProgress? = null,
    compact: Boolean = false,
    canUndoStageChange: Boolean = false,
    matchText: String? = null,
    onOpenRoadmap: (RoadmapStage?) -> Unit = {},
    onUndoStageChange: () -> Unit = {},
) {
    if (!isRoadmapProgram(programId, customProgramOrigins)) return
    val suggestedStage = RoadmapAdvisor.suggestedNextStage(currentStage)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings["roadmap.card_title"] + " · ",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stageName(currentStage, strings),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                TextButton(onClick = { onOpenRoadmap(null) }) {
                    Text(strings[if (compact) "roadmap.details" else "roadmap.open"])
                }
            }
            if (matchText != null && !compact) {
                Text(
                    text = matchText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 4.dp),
                )
            }
            if (compact) {
                progress?.let { RoadmapProgressBar(progress = it) }
            } else {
                progress?.let { RoadmapProgressBlock(progress = it, strings = strings, unit = settings.unit) }
                if (stallExerciseName != null && suggestedStage != null) {
                    TextButton(
                        onClick = { onOpenRoadmap(suggestedStage) },
                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                    ) {
                        Text(
                            text = strings.format("roadmap.stall_hint", "exercise" to stallExerciseName),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (canUndoStageChange) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.format("roadmap.stage_changed", "stage" to stageName(currentStage, strings)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onUndoStageChange) {
                            Text(strings["roadmap.undo"])
                        }
                    }
                }
            }
        }
    }

}

/**
 * Full-screen roadmap drawn inside the current window, with the stage-change
 * confirmation. Used at the app root so opening and closing it never creates a
 * second window or surface (which could stall on slow devices).
 */
@Composable
fun RoadmapOverlayHost(
    currentStage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    canMoveStage: Boolean,
    onDismiss: () -> Unit,
    onMoveStage: (RoadmapStage) -> Boolean,
    initialTarget: RoadmapStage? = null,
    progress: RoadmapProgress? = null,
    recommendation: RoadmapRecommendation? = null,
) {
    var pendingStageCode by rememberSaveable { mutableStateOf(initialTarget?.name) }
    val pendingStage = pendingStageCode?.let { code ->
        RoadmapStage.entries.firstOrNull { it.name == code }
    }
    RoadmapScreen(
        currentStage = currentStage,
        settings = settings,
        strings = strings,
        canMoveStage = canMoveStage,
        progress = progress,
        recommendation = recommendation,
        onDismiss = onDismiss,
        onStartStage = { stage -> pendingStageCode = stage.name },
    )
    if (pendingStage != null) {
        StageChangeDialog(
            target = pendingStage,
            strings = strings,
            onConfirm = {
                if (onMoveStage(pendingStage)) {
                    pendingStageCode = null
                    onDismiss()
                }
            },
            onDismiss = { pendingStageCode = null },
        )
    }
}

/** Full-screen, scrollable three-stage roadmap content without a separate window. */
@Composable
fun RoadmapScreen(
    currentStage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    onDismiss: () -> Unit,
    canMoveStage: Boolean = false,
    onStartStage: (RoadmapStage) -> Unit = {},
    progress: RoadmapProgress? = null,
    recommendation: RoadmapRecommendation? = null,
) {
    var termId by rememberSaveable { mutableStateOf<String?>(null) }
    var showReferences by rememberSaveable { mutableStateOf(false) }
    BackHandler {
        if (showReferences) showReferences = false else onDismiss()
    }
    if (showReferences) {
        RoadmapReferencesView(strings = strings, onBack = { showReferences = false })
        return
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(strings["common.close"])
                }
                Text(
                    text = strings["roadmap.title"],
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlossaryText(
                    text = strings["roadmap.intro_short"],
                    strings = strings,
                    onTermClick = { termId = it },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                recommendation?.let { suggestion ->
                    RecommendationCard(
                        recommendation = suggestion,
                        settings = settings,
                        strings = strings,
                        canMoveStage = canMoveStage,
                        onStartStage = onStartStage,
                    )
                }
                RoadmapStage.entries.forEach { stage ->
                    RoadmapStageCard(
                        stage = stage,
                        currentStage = currentStage,
                        settings = settings,
                        strings = strings,
                        canMoveStage = canMoveStage,
                        onStartStage = onStartStage,
                        progress = if (stage == currentStage) progress else null,
                        recommended = recommendation?.stage == stage,
                        onTermClick = { termId = it },
                    )
                }
                TextButton(onClick = { showReferences = true }) {
                    Text(strings["roadmap.references_open"])
                }
            }
        }
    }
    termId?.let { id ->
        GlossaryDialog(termId = id, strings = strings, onDismiss = { termId = null })
    }
}

/** Dialog wrapper kept for onboarding. */
@Composable
fun RoadmapDialog(
    currentStage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    onDismiss: () -> Unit,
    canMoveStage: Boolean = false,
    onStartStage: (RoadmapStage) -> Unit = {},
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        RoadmapScreen(
            currentStage = currentStage,
            settings = settings,
            strings = strings,
            onDismiss = onDismiss,
            canMoveStage = canMoveStage,
            onStartStage = onStartStage,
        )
    }
}

private fun recommendationReason(
    recommendation: RoadmapRecommendation,
    strings: AppStrings,
): String {
    val stage = stageName(recommendation.stage, strings)
    return when (recommendation.reason) {
        RoadmapReason.BLOCK_COMPLETE -> strings.format("roadmap.recommend_reason_complete", "stage" to stage)
        RoadmapReason.LEVEL_READY -> strings.format(
            "roadmap.recommend_reason_level",
            "rank" to levelRankName(recommendation.rank ?: LevelRank.BEGINNER, strings),
            "stage" to stage,
        )
        RoadmapReason.STALLED -> strings.format("roadmap.recommend_reason_stalled", "stage" to stage)
    }
}

/** Top suggestion card: what to do next, why, and which exercises the next program has. */
@Composable
private fun RecommendationCard(
    recommendation: RoadmapRecommendation,
    settings: UserSettings,
    strings: AppStrings,
    canMoveStage: Boolean,
    onStartStage: (RoadmapStage) -> Unit,
) {
    val prefix = stagePrefix(recommendation.stage)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = strings["roadmap.recommend_title"],
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stageName(recommendation.stage, strings),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = recommendationReason(recommendation, strings),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = strings["roadmap.preview_label"],
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                text = strings["roadmap.preview_$prefix"],
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = stageRuleText(recommendation.stage, strings, settings, settings.unit),
                style = MaterialTheme.typography.bodySmall,
            )
            if (!canMoveStage) {
                Text(
                    text = strings["roadmap.locked_active_workout"],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            OutlinedButton(
                onClick = { onStartStage(recommendation.stage) },
                enabled = canMoveStage,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(strings["roadmap.start_program"])
            }
        }
    }
}

@Composable
private fun RoadmapStageCard(
    stage: RoadmapStage,
    currentStage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    canMoveStage: Boolean,
    onStartStage: (RoadmapStage) -> Unit,
    progress: RoadmapProgress?,
    recommended: Boolean = false,
    onTermClick: (String) -> Unit,
) {
    val current = stage == currentStage
    val available = isStageAvailable(stage)
    val prefix = stagePrefix(stage)
    var expanded by rememberSaveable { mutableStateOf(recommended) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = if (current) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stageName(stage, strings),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                when {
                    current -> Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = strings["roadmap.you_are_here"],
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    recommended -> Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = strings["roadmap.recommend_badge"],
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    !available -> Text(
                        text = strings["roadmap.planned"],
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stageRuleText(stage, strings, settings, settings.unit),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp),
            )
            if (current) progress?.let { RoadmapProgressBlock(progress = it, strings = strings, unit = settings.unit) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(strings[if (expanded) "roadmap.collapse" else "roadmap.expand"])
                }
                if (!current && available && !canMoveStage) {
                    Text(
                        text = strings["roadmap.locked_active_workout"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                    )
                } else {
                    Text(modifier = Modifier.weight(1f), text = "")
                }
                if (!current && available && recommended) {
                    OutlinedButton(
                        onClick = { onStartStage(stage) },
                        enabled = canMoveStage,
                    ) {
                        Text(strings["roadmap.start_program"], maxLines = 1)
                    }
                }
            }
            if (expanded) {
                Column(
                    modifier = Modifier.padding(end = 6.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StageSection(
                        label = strings["roadmap.preview_label"],
                        text = strings["roadmap.preview_$prefix"],
                        strings = strings,
                        onTermClick = onTermClick,
                    )
                    StageSection(
                        label = strings["roadmap.section_who"],
                        text = strings["roadmap.${prefix}_who"],
                        strings = strings,
                        onTermClick = onTermClick,
                    )
                    StageSection(
                        label = strings["roadmap.section_how"],
                        text = stageHowText(stage, strings, settings, settings.unit),
                        strings = strings,
                        onTermClick = onTermClick,
                    )
                    StageSection(
                        label = strings["roadmap.section_goal"],
                        text = strings["roadmap.${prefix}_goal"],
                        strings = strings,
                        onTermClick = onTermClick,
                    )
                    StageSection(
                        label = strings["roadmap.section_next"],
                        text = strings["roadmap.${prefix}_next"],
                        strings = strings,
                        onTermClick = onTermClick,
                    )
                    if (!current && available && !recommended) {
                        OutlinedButton(
                            onClick = { onStartStage(stage) },
                            enabled = canMoveStage,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(strings["roadmap.start_stage"])
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoadmapProgressBar(
    progress: RoadmapProgress,
    modifier: Modifier = Modifier,
) {
    // Drawn from the left edge with a plain fill, without the Material stop dot.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.fraction)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun RoadmapProgressBlock(
    progress: RoadmapProgress,
    strings: AppStrings,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
) {
    val prefix = stagePrefix(progress.stage)
    val weights = progress.weights.joinToString(" · ") { (exercise, kg) ->
        "${exercise.displayName(strings)} ${WeightMath.format(kg, unit)}"
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = strings.format(
                "roadmap.progress_${prefix}_title",
                "done" to progress.done.toString(),
                "total" to progress.target.toString(),
            ),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        RoadmapProgressBar(progress = progress)
        if (weights.isNotEmpty()) {
            Text(
                text = strings.format("roadmap.progress_weights", "weights" to weights),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StageChangeDialog(
    target: RoadmapStage,
    strings: AppStrings,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val name = stageName(target, strings)
    val changesKey = "roadmap.move_${stagePrefix(target)}_changes"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.format("roadmap.move_title", "stage" to name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings[changesKey], style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = strings["roadmap.move_stays"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(strings.format("roadmap.move_confirm", "stage" to name))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["roadmap.keep_current"])
            }
        },
    )
}

@Composable
private fun StageSection(
    label: String,
    text: String,
    strings: AppStrings,
    onTermClick: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        GlossaryText(
            text = text,
            strings = strings,
            onTermClick = onTermClick,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
