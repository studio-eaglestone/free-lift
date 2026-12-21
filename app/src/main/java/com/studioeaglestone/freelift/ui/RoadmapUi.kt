package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studioeaglestone.freelift.core.RoadmapStage
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutEngine
import com.studioeaglestone.freelift.core.isRoadmapProgram
import com.studioeaglestone.freelift.data.UserSettings
import com.studioeaglestone.freelift.i18n.AppStrings

internal fun stageName(stage: RoadmapStage, strings: AppStrings): String = strings[
    when (stage) {
        RoadmapStage.BEGINNER -> "roadmap.stage_beginner"
        RoadmapStage.INTERMEDIATE -> "roadmap.stage_intermediate"
        RoadmapStage.ADVANCED -> "roadmap.stage_advanced"
    }
]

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
 * Compact roadmap card for the Workout and Programs tabs.
 * Shown only when the active program belongs to the 5×5 roadmap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoadmapCard(
    programId: String,
    currentStage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
) {
    if (!isRoadmapProgram(programId)) return
    var showRoadmap by rememberSaveable { mutableStateOf(false) }
    var termId by rememberSaveable { mutableStateOf<String?>(null) }
    val unit = settings.unit

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = strings["roadmap.card_title"],
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stageName(currentStage, strings),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (wide) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    RoadmapStage.entries.forEach { stage ->
                        val current = stage == currentStage
                        Text(
                            text = stageName(stage, strings),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (current) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
            GlossaryText(
                text = stageGoalText(currentStage, strings),
                strings = strings,
                onTermClick = { termId = it },
                style = MaterialTheme.typography.bodyMedium,
            )
            currentStage.next()?.let { next ->
                Text(
                    text = strings.format(
                        "roadmap.card_next_step",
                        "stage" to stageName(next, strings),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = { showRoadmap = true },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            ) {
                Text(strings["roadmap.open"])
            }
        }
    }

    termId?.let { id ->
        GlossaryDialog(termId = id, strings = strings, onDismiss = { termId = null })
    }
    if (showRoadmap) {
        RoadmapDialog(
            currentStage = currentStage,
            settings = settings,
            strings = strings,
            onDismiss = { showRoadmap = false },
        )
    }
}

/** Full-screen, scrollable three-stage roadmap dialog. */
@Composable
fun RoadmapDialog(
    currentStage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    onDismiss: () -> Unit,
) {
    var termId by rememberSaveable { mutableStateOf<String?>(null) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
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
                        text = strings["roadmap.intro"],
                        strings = strings,
                        onTermClick = { termId = it },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = strings.format(
                            "roadmap.current_stage",
                            "stage" to stageName(currentStage, strings),
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    RoadmapStage.entries.forEach { stage ->
                        RoadmapStageCard(
                            stage = stage,
                            currentStage = currentStage,
                            settings = settings,
                            strings = strings,
                            onTermClick = { termId = it },
                        )
                    }
                    Text(
                        text = strings["roadmap.planned_note"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    termId?.let { id ->
        GlossaryDialog(termId = id, strings = strings, onDismiss = { termId = null })
    }
}

@Composable
private fun RoadmapStageCard(
    stage: RoadmapStage,
    currentStage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    onTermClick: (String) -> Unit,
) {
    val current = stage == currentStage
    val prefix = stagePrefix(stage)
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stageName(stage, strings),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = strings[if (current) "roadmap.you_are_here" else "roadmap.planned"],
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StageSection(text = strings["roadmap.${prefix}_who"], strings = strings, onTermClick = onTermClick)
            StageSection(
                text = stageHowText(stage, strings, settings, settings.unit),
                strings = strings,
                onTermClick = onTermClick,
            )
            StageSection(text = strings["roadmap.${prefix}_goal"], strings = strings, onTermClick = onTermClick)
            StageSection(text = strings["roadmap.${prefix}_next"], strings = strings, onTermClick = onTermClick)
        }
    }
}

@Composable
private fun StageSection(
    text: String,
    strings: AppStrings,
    onTermClick: (String) -> Unit,
) {
    GlossaryText(
        text = text,
        strings = strings,
        onTermClick = onTermClick,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Short explanation of the Beginner stage, opened from the onboarding result. */
@Composable
fun StageDetailDialog(
    stage: RoadmapStage,
    settings: UserSettings,
    strings: AppStrings,
    onDismiss: () -> Unit,
) {
    var termId by rememberSaveable { mutableStateOf<String?>(null) }
    val prefix = stagePrefix(stage)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stageName(stage, strings)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StageSection(text = strings["roadmap.${prefix}_who"], strings = strings, onTermClick = { termId = it })
                StageSection(
                    text = stageHowText(stage, strings, settings, settings.unit),
                    strings = strings,
                    onTermClick = { termId = it },
                )
                StageSection(text = strings["roadmap.${prefix}_goal"], strings = strings, onTermClick = { termId = it })
                StageSection(text = strings["roadmap.${prefix}_next"], strings = strings, onTermClick = { termId = it })
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings["glossary.close"])
            }
        },
    )
    termId?.let { id ->
        GlossaryDialog(termId = id, strings = strings, onDismiss = { termId = null })
    }
}
