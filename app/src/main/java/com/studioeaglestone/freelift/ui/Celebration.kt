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
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin
import kotlin.random.Random

private const val CONFETTI_DURATION_MS = 1600
private const val PARTICLE_COUNT = 90

private data class ConfettiParticle(
    val startX: Float,
    val startY: Float,
    val driftX: Float,
    val fall: Float,
    val sway: Float,
    val swayPhase: Float,
    val rotationTurns: Float,
    val widthDp: Float,
    val heightDp: Float,
    val colorIndex: Int,
    val delay: Float,
)

private fun createParticles(): List<ConfettiParticle> {
    val random = Random(20261220)
    return List(PARTICLE_COUNT) {
        ConfettiParticle(
            startX = random.nextFloat(),
            startY = -0.08f + random.nextFloat() * 0.18f,
            driftX = (random.nextFloat() - 0.5f) * 0.35f,
            fall = 0.85f + random.nextFloat() * 0.65f,
            sway = 0.01f + random.nextFloat() * 0.035f,
            swayPhase = random.nextFloat() * 6.28f,
            rotationTurns = (random.nextFloat() - 0.5f) * 5f,
            widthDp = 5f + random.nextFloat() * 7f,
            heightDp = 2.5f + random.nextFloat() * 3.5f,
            colorIndex = random.nextInt(6),
            delay = random.nextFloat() * 0.18f,
        )
    }
}

/** Short paper-confetti burst drawn in the canvas draw phase; decorative and non-interactive. */
@Composable
fun CelebrationOverlay(
    visible: Boolean,
    enabled: Boolean,
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!visible || !enabled) return
    if (!ValueAnimator.areAnimatorsEnabled()) return

    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        Color.White,
        Color(0xFFFFC857),
        MaterialTheme.colorScheme.error,
    )
    val particles = remember { createParticles() }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = CONFETTI_DURATION_MS, easing = LinearEasing))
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
            val y = (particle.startY + particle.fall * easedFall) * height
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
    }
}

private val Float.dp: androidx.compose.ui.unit.Dp
    get() = androidx.compose.ui.unit.Dp(this)
