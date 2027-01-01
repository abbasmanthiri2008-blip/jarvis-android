package com.abbas.jarvis.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.JarvisFaceState
import com.abbas.jarvis.ui.theme.JarvisColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Simple, calm, expressive animated face for Jarvis.
 * Reacts in real time to conversation state and mic/voice PCM amplitude.
 */
@Composable
fun JarvisFace(
    state: JarvisFaceState,
    audioLevel: Float = 0f,
    size: Dp = 200.dp,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null
) {
    val clampedLevel = audioLevel.coerceIn(0f, 1f)
    val smoothLevel by animateFloatAsState(
        targetValue = clampedLevel,
        animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing),
        label = "audioLevel"
    )

    val accentColor by animateColorAsState(
        targetValue = when (state) {
            JarvisFaceState.IDLE -> JarvisColors.Cyan
            JarvisFaceState.LISTENING -> JarvisColors.Teal
            JarvisFaceState.THINKING -> Color(0xFF60A5FA)
            JarvisFaceState.SPEAKING -> JarvisColors.Cyan
            JarvisFaceState.AWAITING_CONFIRM -> JarvisColors.Amber
            JarvisFaceState.RECONNECTING -> JarvisColors.Amber
            JarvisFaceState.ERROR -> JarvisColors.Rose
        },
        animationSpec = tween(durationMillis = 350),
        label = "faceAccent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "jarvisFace")

    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )

    val speakWave by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "speakWave"
    )

    var blinkOpenness by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3600)
            blinkOpenness = 0.08f
            delay(130)
            blinkOpenness = 1f
        }
    }

    val clickableModifier = if (onTap != null) {
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onTap
        )
    } else {
        modifier
    }

    Canvas(modifier = clickableModifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)
        val baseRadius = minOf(w, h) * 0.36f
        val pulseExpand = when (state) {
            JarvisFaceState.LISTENING -> smoothLevel * baseRadius * 0.24f + breath * baseRadius * 0.05f
            JarvisFaceState.SPEAKING -> smoothLevel * baseRadius * 0.18f
            JarvisFaceState.AWAITING_CONFIRM -> breath * baseRadius * 0.12f
            else -> breath * baseRadius * 0.04f
        }

        // Ambient halo glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (state == JarvisFaceState.LISTENING || state == JarvisFaceState.SPEAKING) 0.28f else 0.16f),
                    accentColor.copy(alpha = 0.03f),
                    Color.Transparent
                ),
                center = center,
                radius = baseRadius * 1.48f + pulseExpand
            ),
            radius = baseRadius * 1.48f + pulseExpand,
            center = center
        )

        // Outer reactive ring
        drawCircle(
            color = accentColor.copy(alpha = 0.45f),
            radius = baseRadius * 1.12f + pulseExpand * 0.65f,
            center = center,
            style = Stroke(width = w * 0.012f)
        )

        // Orbital arc while thinking / reconnecting / listening
        if (state == JarvisFaceState.THINKING || state == JarvisFaceState.RECONNECTING || state == JarvisFaceState.LISTENING) {
            val arcDiameter = (baseRadius * 1.24f) * 2f
            drawArc(
                color = accentColor.copy(alpha = 0.9f),
                startAngle = orbitAngle,
                sweepAngle = if (state == JarvisFaceState.RECONNECTING) 65f else 95f,
                useCenter = false,
                topLeft = Offset(center.x - arcDiameter / 2f, center.y - arcDiameter / 2f),
                size = Size(arcDiameter, arcDiameter),
                style = Stroke(width = w * 0.018f, cap = StrokeCap.Round)
            )
        }

        // Head disc
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1A2535), Color(0xFF0D141F)),
                start = Offset(center.x - baseRadius, center.y - baseRadius),
                end = Offset(center.x + baseRadius, center.y + baseRadius)
            ),
            radius = baseRadius,
            center = center
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.7f),
            radius = baseRadius,
            center = center,
            style = Stroke(width = w * 0.014f)
        )

        // Eyes
        val gazeShiftX = if (state == JarvisFaceState.THINKING) {
            sin(speakWave) * baseRadius * 0.09f
        } else {
            0f
        }
        val eyeY = center.y - baseRadius * 0.14f
        val eyeOffsetX = baseRadius * 0.36f
        val eyeWidth = baseRadius * 0.22f
        val maxEyeHeight = when (state) {
            JarvisFaceState.LISTENING -> baseRadius * 0.27f
            JarvisFaceState.AWAITING_CONFIRM -> baseRadius * 0.21f
            else -> baseRadius * 0.23f
        }
        val eyeHeight = (maxEyeHeight * blinkOpenness).coerceAtLeast(baseRadius * 0.04f)

        listOf(-eyeOffsetX, eyeOffsetX).forEach { dx ->
            val left = center.x + dx + gazeShiftX - eyeWidth / 2f
            val top = eyeY - eyeHeight / 2f
            drawRoundRect(
                color = Color(0xFFE0F2FE),
                topLeft = Offset(left, top),
                size = Size(eyeWidth, eyeHeight),
                cornerRadius = CornerRadius(eyeWidth / 2f, eyeWidth / 2f)
            )
            // Tiny luminous inner glint
            if (blinkOpenness > 0.5f) {
                drawCircle(
                    color = accentColor,
                    radius = eyeWidth * 0.22f,
                    center = Offset(left + eyeWidth * 0.5f, top + eyeHeight * 0.42f)
                )
            }
        }

        // Subtle attentive brow cue when awaiting confirmation
        if (state == JarvisFaceState.AWAITING_CONFIRM) {
            val browY = eyeY - maxEyeHeight * 0.85f
            drawLine(
                color = JarvisColors.Amber,
                start = Offset(center.x - eyeOffsetX - eyeWidth * 0.6f, browY + baseRadius * 0.05f),
                end = Offset(center.x - eyeOffsetX + eyeWidth * 0.6f, browY - baseRadius * 0.03f),
                strokeWidth = w * 0.016f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = JarvisColors.Amber,
                start = Offset(center.x + eyeOffsetX - eyeWidth * 0.6f, browY - baseRadius * 0.03f),
                end = Offset(center.x + eyeOffsetX + eyeWidth * 0.6f, browY + baseRadius * 0.05f),
                strokeWidth = w * 0.016f,
                cap = StrokeCap.Round
            )
        }

        // Mouth: animated equalizer bars when speaking/listening, calm curve when idle
        val mouthY = center.y + baseRadius * 0.34f
        when (state) {
            JarvisFaceState.SPEAKING -> {
                val barCount = 5
                val barSpacing = baseRadius * 0.14f
                val barWidth = baseRadius * 0.07f
                val startX = center.x - ((barCount - 1) * barSpacing) / 2f
                val activeEnergy = (0.28f + smoothLevel * 0.72f).coerceIn(0.25f, 1f)
                for (i in 0 until barCount) {
                    val phase = speakWave + i * 0.85f
                    val barFactor = 0.35f + 0.65f * ((sin(phase) + 1f) / 2f)
                    val centerWeight = 1f - (kotlin.math.abs(i - 2) * 0.18f)
                    val barHeight = (baseRadius * 0.34f * activeEnergy * barFactor * centerWeight)
                        .coerceAtLeast(baseRadius * 0.06f)
                    val x = startX + i * barSpacing - barWidth / 2f
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(x, mouthY - barHeight / 2f),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            JarvisFaceState.LISTENING -> {
                val barCount = 3
                val barSpacing = baseRadius * 0.16f
                val barWidth = baseRadius * 0.08f
                val startX = center.x - ((barCount - 1) * barSpacing) / 2f
                val energy = (0.22f + smoothLevel * 0.9f).coerceIn(0.2f, 1f)
                for (i in 0 until barCount) {
                    val phase = speakWave * 0.7f + i * 1.1f
                    val hBar = (baseRadius * 0.22f * energy * (0.5f + 0.5f * ((sin(phase) + 1f) / 2f)))
                        .coerceAtLeast(baseRadius * 0.055f)
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(startX + i * barSpacing - barWidth / 2f, mouthY - hBar / 2f),
                        size = Size(barWidth, hBar),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            JarvisFaceState.AWAITING_CONFIRM -> {
                drawLine(
                    color = accentColor,
                    start = Offset(center.x - baseRadius * 0.2f, mouthY),
                    end = Offset(center.x + baseRadius * 0.2f, mouthY),
                    strokeWidth = w * 0.02f,
                    cap = StrokeCap.Round
                )
            }

            JarvisFaceState.ERROR -> {
                val path = Path().apply {
                    moveTo(center.x - baseRadius * 0.22f, mouthY + baseRadius * 0.06f)
                    quadraticTo(center.x, mouthY - baseRadius * 0.10f, center.x + baseRadius * 0.22f, mouthY + baseRadius * 0.06f)
                }
                drawPath(path, color = accentColor, style = Stroke(width = w * 0.02f, cap = StrokeCap.Round))
            }

            else -> {
                val smileCurve = baseRadius * (0.14f + breath * 0.03f)
                val path = Path().apply {
                    moveTo(center.x - baseRadius * 0.24f, mouthY - baseRadius * 0.03f)
                    quadraticTo(center.x, mouthY + smileCurve, center.x + baseRadius * 0.24f, mouthY - baseRadius * 0.03f)
                }
                drawPath(path, color = accentColor, style = Stroke(width = w * 0.02f, cap = StrokeCap.Round))
            }
        }
    }
}
