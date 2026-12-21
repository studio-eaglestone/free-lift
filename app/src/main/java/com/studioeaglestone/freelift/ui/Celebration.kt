package com.studioeaglestone.freelift.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.PI
import kotlin.random.Random

enum class CelebrationTier {
    STANDARD,
    ABOVE_PLAN,
}

private const val STANDARD_DURATION_MS = 1600
private const val ABOVE_PLAN_DURATION_MS = 2400
private const val STANDARD_PAPER_COUNT = 90
private const val ABOVE_PLAN_PAPER_COUNT = 180
private const val ABOVE_PLAN_SPARKLE_COUNT = 48

private data class ConfettiParticle(
    val startX: Float,
    val startY: Float,
    val driftX: Float,
    val liftY: Float,
    val fall: Float,
    val sway: Float,
    val swayPhase: Float,
    val rotationTurns: Float,
    val widthDp: Float,
    val heightDp: Float,
    val colorIndex: Int,
    val delay: Float,
)

private data class SparkleParticle(
    val x: Float,
    val y: Float,
    val sizeDp: Float,
    val phase: Float,
    val twinkleCycles: Float,
    val delay: Float,
    val colorIndex: Int,
)

private fun createParticles(count: Int, sideBursts: Boolean): List<ConfettiParticle> {
    val random = Random(20261220)
    val sideStart = if (sideBursts) count * 2 / 3 else count
    return List(count) { index ->
        if (index >= sideStart) {
            val fromLeft = index % 2 == 0
            ConfettiParticle(
                startX = if (fromLeft) -0.04f else 1.04f,
                startY = 0.55f + random.nextFloat() * 0.2f,
                driftX = (if (fromLeft) 1f else -1f) * (0.12f + random.nextFloat() * 0.36f),
                liftY = -(0.08f + random.nextFloat() * 0.22f),
                fall = 0.55f + random.nextFloat() * 0.65f,
                sway = 0.01f + random.nextFloat() * 0.025f,
                swayPhase = random.nextFloat() * 6.28f,
                rotationTurns = (random.nextFloat() - 0.5f) * 5f,
                widthDp = 4f + random.nextFloat() * 6f,
                heightDp = 2.5f + random.nextFloat() * 3f,
                colorIndex = random.nextInt(8),
                delay = random.nextFloat() * 0.25f,
            )
        } else {
            ConfettiParticle(
                startX = random.nextFloat(),
                startY = -0.08f + random.nextFloat() * 0.18f,
                driftX = (random.nextFloat() - 0.5f) * 0.35f,
                liftY = 0f,
                fall = 0.85f + random.nextFloat() * 0.65f,
                sway = 0.01f + random.nextFloat() * 0.035f,
                swayPhase = random.nextFloat() * 6.28f,
                rotationTurns = (random.nextFloat() - 0.5f) * 5f,
                widthDp = 5f + random.nextFloat() * 7f,
                heightDp = 2.5f + random.nextFloat() * 3.5f,
                colorIndex = random.nextInt(if (sideBursts) 8 else 6),
                delay = random.nextFloat() * 0.18f,
            )
        }
    }
}

private fun createSparkles(): List<SparkleParticle> {
    val random = Random(20261221)
    return List(ABOVE_PLAN_SPARKLE_COUNT) {
        SparkleParticle(
            x = 0.04f + random.nextFloat() * 0.92f,
            y = 0.05f + random.nextFloat() * 0.9f,
            sizeDp = 3f + random.nextFloat() * 4f,
            phase = random.nextFloat() * 6.28f,
            twinkleCycles = 2f + random.nextFloat() * 2f,
            delay = random.nextFloat() * 0.4f,
            colorIndex = random.nextInt(3),
        )
    }
}

private fun DrawScope.drawSparkle(cx: Float, cy: Float, outer: Float, color: Color, alpha: Float) {
    val inner = outer * 0.3f
    val path = Path().apply {
        moveTo(cx, cy - outer)
        lineTo(cx + inner, cy - inner)
        lineTo(cx + outer, cy)
        lineTo(cx + inner, cy + inner)
        lineTo(cx, cy + outer)
        lineTo(cx - inner, cy + inner)
        lineTo(cx - outer, cy)
        lineTo(cx - inner, cy - inner)
        close()
    }
    drawCircle(
        color = color.copy(alpha = alpha * 0.22f),
        radius = outer * 1.6f,
        center = Offset(cx, cy),
    )
    drawPath(path = path, color = color.copy(alpha = alpha))
}

/** Short paper-confetti burst drawn in the canvas draw phase; decorative and non-interactive. */
@Composable
fun CelebrationOverlay(
    visible: Boolean,
    enabled: Boolean,
    tier: CelebrationTier = CelebrationTier.STANDARD,
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!visible || !enabled) return
    if (!ValueAnimator.areAnimatorsEnabled()) return

    val abovePlan = tier == CelebrationTier.ABOVE_PLAN
    val basePalette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        Color.White,
        Color(0xFFFFC857),
        MaterialTheme.colorScheme.error,
    )
    val palette = if (abovePlan) {
        basePalette + listOf(Color(0xFFFFD666), Color(0xFFFFE9A8))
    } else {
        basePalette
    }
    val sparklePalette = listOf(Color(0xFFFFD666), Color.White, Color(0xFFFFF3C4))
    val particles = remember(tier) {
        createParticles(
            count = if (abovePlan) ABOVE_PLAN_PAPER_COUNT else STANDARD_PAPER_COUNT,
            sideBursts = abovePlan,
        )
    }
    val sparkles = remember(tier) {
        if (abovePlan) createSparkles() else emptyList()
    }
    val durationMs = if (abovePlan) ABOVE_PLAN_DURATION_MS else STANDARD_DURATION_MS
    val progress = remember(tier) { Animatable(0f) }

    LaunchedEffect(tier) {
        progress.animateTo(1f, tween(durationMillis = durationMs, easing = LinearEasing))
        onFinished()
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val rawProgress = progress.value
        val width = size.width
        val height = size.height
        particles.forEach { particle ->
            val local = ((rawProgress - particle.delay) / (1f - particle.delay)).coerceIn(0f, 1f)
            if (local <= 0f) return@forEach
            val easedFall = local * local * 0.35f + local * 0.65f
            val x = (particle.startX + particle.driftX * local + sin(local * 9f + particle.swayPhase) * particle.sway) * width
            val y = (particle.startY + particle.liftY * local + particle.fall * easedFall) * height
            val alpha = if (local > 0.72f) ((1f - local) / 0.28f).coerceIn(0f, 1f) else 1f
            val color = palette[particle.colorIndex].copy(alpha = alpha)
            val w = particle.widthDp.dp.toPx()
            val h = particle.heightDp.dp.toPx()
            val angle = particle.rotationTurns * 360f * local
            rotate(degrees = angle, pivot = Offset(x, y)) {
                drawRect(
                    color = color,
                    topLeft = Offset(x - w / 2f, y - h / 2f),
                    size = Size(w, h),
                )
            }
        }
        sparkles.forEach { sparkle ->
            val local = ((rawProgress - sparkle.delay) / (1f - sparkle.delay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEach
            val envelope = min(1f, local / 0.15f) * min(1f, (1f - local) / 0.25f)
            val twinkle = 0.55f + 0.45f * sin(local * sparkle.twinkleCycles * 2f * PI.toFloat() + sparkle.phase)
            val alpha = (envelope * twinkle).coerceIn(0f, 1f)
            val cx = (sparkle.x + sin(local * 4f + sparkle.phase) * 0.008f) * width
            val cy = (sparkle.y - local * 0.025f) * height
            drawSparkle(
                cx = cx,
                cy = cy,
                outer = sparkle.sizeDp.dp.toPx() * (0.7f + 0.3f * envelope),
                color = sparklePalette[sparkle.colorIndex],
                alpha = alpha,
            )
        }
    }
}

private val Float.dp: androidx.compose.ui.unit.Dp
    get() = androidx.compose.ui.unit.Dp(this)
