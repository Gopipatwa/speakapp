package com.speakpractice.core.design.orb

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

/** Whose turn it is; each state has its own motion so no reading is needed. */
enum class OrbState { IDLE, LISTENING, THINKING, SPEAKING }

/**
 * The practice-screen centrepiece. Breathes when idle, swells with the user's voice level
 * while listening, morphs into a flowing shape while thinking, and pulses while speaking.
 *
 * @param level 0..1 audio level (user's mic while listening, playback while speaking).
 * @param reducedMotion calms the motion down without removing it.
 */
@Composable
fun VoiceOrb(
    state: OrbState,
    level: Float,
    modifier: Modifier = Modifier,
    size: Dp = 240.dp,
    reducedMotion: Boolean = false,
    description: String = state.name,
) {
    val calm = if (reducedMotion) 0.35f else 1f
    val shapes = remember {
        val circle = RoundedPolygon.circle(numVertices = 12)
        val cookie = RoundedPolygon.star(
            numVerticesPerRadius = 9,
            innerRadius = 0.82f,
            rounding = CornerRounding(radius = 0.35f),
        )
        val flower = RoundedPolygon.star(
            numVerticesPerRadius = 6,
            innerRadius = 0.6f,
            rounding = CornerRounding(radius = 0.5f),
        )
        Triple(Morph(circle, cookie), Morph(circle, flower), circle)
    }
    val (toCookie, toFlower) = shapes

    val transition = rememberInfiniteTransition(label = "orb")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        // A calm breath: about 4 seconds in, 4 seconds out, eased like real breathing.
        animationSpec = infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (reducedMotion) 9000 else 4500, easing = LinearEasing)),
        label = "spin",
    )
    val wobble by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "wobble",
    )

    val springy = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    val smoothLevel by animateFloatAsState(level.coerceIn(0f, 1f), springy, label = "level")
    val thinkMorph by animateFloatAsState(if (state == OrbState.THINKING) 1f else 0f, springy, label = "think")

    val scheme = MaterialTheme.colorScheme
    val color by animateColorAsState(
        when (state) {
            OrbState.IDLE -> scheme.primary
            OrbState.LISTENING -> scheme.tertiary
            OrbState.THINKING -> scheme.secondary
            OrbState.SPEAKING -> scheme.primary
        },
        label = "color",
    )

    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (reducedMotion) 8000 else 3600, easing = LinearEasing)),
        label = "pulse",
    )
    val accent = scheme.tertiary

    val scale = when (state) {
        OrbState.IDLE -> 0.84f + 0.14f * breath * calm
        OrbState.LISTENING -> 0.92f + 0.3f * smoothLevel * calm
        OrbState.THINKING -> 0.9f + 0.03f * breath * calm
        OrbState.SPEAKING -> 0.94f + (0.08f * wobble + 0.18f * smoothLevel) * calm
    }

    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = description },
    ) {
        val radius = this.size.minDimension / 2f * 0.72f
        when (state) {
            OrbState.LISTENING -> drawRipples(color, radius, smoothLevel, pulse, calm)

            // Idle and speaking still send out soft rings, so the orb always feels alive.
            OrbState.IDLE -> drawRipples(color, radius * (0.9f + 0.1f * breath), 0.12f, pulse, calm)

            OrbState.SPEAKING -> drawRipples(color, radius, 0.2f + smoothLevel * 0.5f, pulse, calm)

            OrbState.THINKING -> Unit
        }
        val morph = if (state == OrbState.THINKING || thinkMorph > 0.01f) toFlower else toCookie
        val progress = if (morph === toFlower) thinkMorph else 0.25f * breath * calm
        val path = morph.toPath(progress).asComposePath()
        translate(center.x, center.y) {
            rotate(if (state == OrbState.THINKING) spin else spin * 0.1f * calm, pivot = Offset.Zero) {
                scale(radius * scale, radius * scale, pivot = Offset.Zero) {
                    drawPath(path, color.copy(alpha = 0.22f))
                }
                scale(radius * scale * 0.86f, radius * scale * 0.86f, pivot = Offset.Zero) {
                    // Path units are about -1..1 here, so the gradient is set in those units.
                    drawPath(
                        path,
                        Brush.radialGradient(
                            0f to lerp(color, Color.White, 0.18f),
                            0.6f to color,
                            1f to lerp(color, accent, 0.45f),
                            center = Offset(-0.35f, -0.4f),
                            radius = 1.6f,
                        ),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawRipples(color: Color, radius: Float, level: Float, phase: Float, calm: Float) {
    for (i in 0 until 3) {
        val t = ((phase + i / 3f) % 1f)
        val r = radius * (1f + (0.25f + level * 0.6f) * t * calm)
        drawCircle(
            color = color.copy(alpha = (1f - t) * 0.35f * (0.4f + level)),
            radius = r,
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}
