package com.studioeaglestone.freelift.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.studioeaglestone.freelift.core.Achievement
import com.studioeaglestone.freelift.core.LevelRank
import com.studioeaglestone.freelift.core.StrengthLevel
import com.studioeaglestone.freelift.core.UserProfile
import com.studioeaglestone.freelift.core.WeightMath
import com.studioeaglestone.freelift.core.WeightUnit
import com.studioeaglestone.freelift.core.WorkoutSummaryStats
import com.studioeaglestone.freelift.i18n.AppStrings
import kotlin.math.roundToInt

/** Public reference document for the level calculation, thresholds and limits. */
private const val LEVEL_REFERENCE_URL =
    "https://github.com/studio-eaglestone/free-lift/blob/main/docs/level-calculation.md"

internal fun levelRankName(rank: LevelRank, strings: AppStrings): String =
    strings["level.rank_${rank.name.lowercase()}"]

private fun percent(progress: Float): Int = (progress.coerceIn(0f, 1f) * 100f).roundToInt()

@Composable
private fun LevelProgressBar(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun levelNextLine(level: StrengthLevel, strings: AppStrings): String {
    val next = level.nextRank
    return if (next == null) {
        strings["level.top_rank"]
    } else {
        strings.format(
            "level.next_progress",
            "rank" to levelRankName(next, strings),
            "percent" to percent(level.progress).toString(),
        )
    }
}

/**
 * One compact direction card for the Workout tab: current strength level and progress to
 * the next level. The full breakdown lives in [LevelDetailDialog].
 */
@Composable
fun GuideCard(
    level: StrengthLevel?,
    strings: AppStrings,
    onOpenLevel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (level == null || level.insufficient) {
                Text(
                    text = strings["level.title"],
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = strings["level.need_info"],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onOpenLevel, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp)) {
                    Text(strings["level.open"])
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings["level.title"],
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = levelRankName(level.rank, strings),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(onClick = onOpenLevel) {
                        Text(strings["level.open"])
                    }
                }
                Text(
                    text = levelNextLine(level, strings),
                    style = MaterialTheme.typography.bodyMedium,
                )
                LevelProgressBar(level.progress)
            }
        }
    }
}

/** History tab card: level, per-lift rows, and the old hero/badge stats in one place. */
@Composable
fun LevelCard(
    level: StrengthLevel?,
    summary: WorkoutSummaryStats,
    achievements: List<Achievement>,
    unit: WeightUnit,
    strings: AppStrings,
    onOpenDetail: () -> Unit,
    onOpenBadges: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlockedBadges = achievements.count { it.unlocked }
    Card(
        onClick = onOpenDetail,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (level == null || level.insufficient) {
                Text(
                    text = strings["level.title"],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = strings["level.need_info"],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings["level.title"],
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = levelRankName(level.rank, strings),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = levelNextLine(level, strings),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LevelProgressBar(level.progress)
                level.lifts.forEach { lift ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings["exercise.${lift.exerciseId}"],
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = WeightMath.format(lift.e1rmKg, unit),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val next = level.nextRank
                            if (next != null && lift.kgToNext != null) {
                                Text(
                                    text = strings.format(
                                        "level.next_kg",
                                        "next" to levelRankName(next, strings),
                                        "weight" to WeightMath.format(lift.kgToNext, unit),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryChip(strings["history.hero_total_sessions_label"], summary.totalSessions.toString(), Modifier.weight(1f))
                SummaryChip(
                    strings["history.hero_this_week_label"],
                    "${summary.thisWeekSessions}/${summary.thisWeekTarget}",
                    Modifier.weight(1f),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenBadges),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = strings["level.badges_label"],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "$unlockedBadges/${achievements.size} ›",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun LevelDetailDialog(
    level: StrengthLevel?,
    profile: UserProfile?,
    unit: WeightUnit,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onEditProfile: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = strings["level.title"],
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (level == null || level.insufficient) {
                    Text(
                        text = strings["level.need_info"],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = levelRankName(level.rank, strings),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = levelNextLine(level, strings),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    LevelProgressBar(level.progress)
                    Text(
                        text = strings[if (level.provisional) "level.based_on_start" else "level.based_on_records"],
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (level.highestRank != level.rank) {
                        Text(
                            text = strings.format(
                                "level.highest",
                                "rank" to levelRankName(level.highestRank, strings),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    HorizontalDivider()
                    level.lifts.forEach { lift ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = strings["exercise.${lift.exerciseId}"],
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = WeightMath.format(lift.e1rmKg, unit),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            val parts = mutableListOf<String>()
                            if (lift.recorded && lift.bestReps > 0) {
                                parts += strings.format(
                                    "level.best_set",
                                    "weight" to WeightMath.format(lift.bestWeightKg, unit),
                                    "reps" to lift.bestReps.toString(),
                                )
                            }
                            lift.intensityPercent?.let { intensity ->
                                parts += strings.format("level.intensity", "percent" to intensity.toString())
                            }
                            val next = level.nextRank
                            if (next != null && lift.kgToNext != null) {
                                parts += strings.format(
                                    "level.next_kg",
                                    "next" to levelRankName(next, strings),
                                    "weight" to WeightMath.format(lift.kgToNext, unit),
                                )
                            }
                            if (parts.isNotEmpty()) {
                                Text(
                                    text = parts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (level.minor) {
                        Text(
                            text = strings["level.age_minor_note"],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider()
                    val uriHandler = LocalUriHandler.current
                    TextButton(
                        onClick = { uriHandler.openUri(LEVEL_REFERENCE_URL) },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                    ) {
                        Text(strings["level.reference_link"] + " ↗")
                    }
                    Text(
                        text = strings["level.safety_note"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onEditProfile,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(strings["level.edit_profile"])
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(strings["level.close"])
                    }
                }
            }
        }
    }
}

/** Vertical badge list opened from the History tab. */
@Composable
fun BadgesDialog(
    achievements: List<Achievement>,
    strings: AppStrings,
    onDismiss: () -> Unit,
) {
    val unlocked = achievements.count { it.unlocked }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings["history.badges_title"],
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$unlocked/${achievements.size}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    achievements.forEach { achievement ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (achievement.unlocked) "✓" else "·",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (achievement.unlocked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = strings[achievement.titleKey],
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (achievement.unlocked) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = strings[achievement.descriptionKey],
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val status = when {
                                    achievement.unlocked -> strings["history.badge_unlocked"]
                                    achievement.target > 1 -> strings.format(
                                        "history.badge_progress",
                                        "progress" to achievement.progress.toString(),
                                        "target" to achievement.target.toString(),
                                    )
                                    else -> strings["history.badge_locked"]
                                }
                                Text(
                                    text = status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (achievement.unlocked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(strings["level.close"])
                }
            }
        }
    }
}
