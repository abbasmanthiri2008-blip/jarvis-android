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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.JarvisFaceState
import com.abbas.jarvis.ui.theme.JarvisColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Stylized holographic speaking avatar bust for Jarvis.
 * Supports smooth breathing, natural blinking, eye gaze shifts, expressive eyebrows,
 * glowing neural chest core, audio-reactive HUD rings, and real-time parametric lip-sync
 * driven by either Gemini Live PCM audio or offline TTS speech energy.
 */
@Composable
fun JarvisAvatar(
    state: JarvisFaceState,
    audioLevel: Float = 0f,
    size: Dp = 260.dp,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null
) {
    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 70, easing = FastOutSlowInEasing),
        label = "avatarAudio"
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
        animationSpec = tween(durationMillis = 320),
        label = "avatarAccent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "jarvisAvatar")

    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatarBreath"
    )

    val orbit by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatarOrbit"
    )

    val talkPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 780, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "talkPhase"
    )

    val targetHeadTilt by animateFloatAsState(
        targetValue = when (state) {
            JarvisFaceState.LISTENING -> -3.2f
            JarvisFaceState.AWAITING_CONFIRM -> 2.8f
            JarvisFaceState.THINKING -> 2.0f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "headTilt"
    )

    var blink by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3300)
            blink = 0.08f
            delay(115)
            blink = 1f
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
        val cx = w / 2f
        val cy = h * 0.44f
        val headW = w * 0.34f
        val headH = h * 0.40f
        val breathShiftY = (breath - 0.5f) * h * 0.014f

        // Background holographic halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (state == JarvisFaceState.SPEAKING || state == JarvisFaceState.LISTENING) 0.30f else 0.16f),
                    accentColor.copy(alpha = 0.04f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = w * (0.48f + smoothLevel * 0.06f)
            ),
            radius = w * (0.48f + smoothLevel * 0.06f),
            center = Offset(cx, cy)
        )

        // Concentric HUD dashed ring
        val hudRadius = w * (0.40f + smoothLevel * 0.025f)
        rotate(degrees = orbit, pivot = Offset(cx, cy)) {
            drawCircle(
                color = accentColor.copy(alpha = 0.25f),
                radius = hudRadius,
                center = Offset(cx, cy),
                style = Stroke(
                    width = w * 0.008f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.06f, w * 0.04f), 0f)
                )
            )
        }

        // Audio-reactive radial equalizer ticks when listening or speaking
        if (state == JarvisFaceState.SPEAKING || state == JarvisFaceState.LISTENING) {
            val tickCount = 24
            val innerR = w * 0.42f
            for (i in 0 until tickCount) {
                val angle = (i * (360f / tickCount)) * (PI / 180.0)
                val wave = ((sin(talkPhase + i * 0.65) + 1.0) / 2.0).toFloat()
                val tickLen = w * (0.015f + (smoothLevel * 0.045f + 0.01f) * wave)
                val x1 = cx + cos(angle).toFloat() * innerR
                val y1 = cy + sin(angle).toFloat() * innerR
                val x2 = cx + cos(angle).toFloat() * (innerR + tickLen)
                val y2 = cy + sin(angle).toFloat() * (innerR + tickLen)
                drawLine(
                    color = accentColor.copy(alpha = 0.35f + 0.55f * wave * smoothLevel),
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = w * 0.009f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Shoulders & futuristic suit bust
        val neckTopY = cy + headH * 0.40f + breathShiftY
        val shoulderPath = Path().apply {
            moveTo(cx - w * 0.31f, h * 0.96f)
            quadraticTo(cx - w * 0.29f, h * 0.72f + breathShiftY, cx - w * 0.11f, neckTopY + h * 0.06f)
            lineTo(cx + w * 0.11f, neckTopY + h * 0.06f)
            quadraticTo(cx + w * 0.29f, h * 0.72f + breathShiftY, cx + w * 0.31f, h * 0.96f)
            close()
        }
        drawPath(
            path = shoulderPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF1D2C3F), Color(0xFF0E1622)),
                startY = neckTopY,
                endY = h
            )
        )
        drawPath(
            path = shoulderPath,
            color = accentColor.copy(alpha = 0.5f),
            style = Stroke(width = w * 0.01f, join = StrokeJoin.Round)
        )

        // Suit lapel V-lines
        drawLine(
            color = accentColor.copy(alpha = 0.45f),
            start = Offset(cx - w * 0.10f, neckTopY + h * 0.06f),
            end = Offset(cx, h * 0.85f + breathShiftY),
            strokeWidth = w * 0.009f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = accentColor.copy(alpha = 0.45f),
            start = Offset(cx + w * 0.10f, neckTopY + h * 0.06f),
            end = Offset(cx, h * 0.85f + breathShiftY),
            strokeWidth = w * 0.009f,
            cap = StrokeCap.Round
        )

        // Glowing Arc Core on chest
        val coreCenter = Offset(cx, h * 0.83f + breathShiftY)
        val coreRadius = w * (0.044f + smoothLevel * 0.012f + breath * 0.004f)
        drawCircle(
            color = accentColor.copy(alpha = 0.25f + smoothLevel * 0.35f),
            radius = coreRadius * 1.55f,
            center = coreCenter
        )
        drawCircle(
            color = Color(0xFFE0F2FE),
            radius = coreRadius * 0.62f,
            center = coreCenter
        )
        drawCircle(
            color = accentColor,
            radius = coreRadius,
            center = coreCenter,
            style = Stroke(width = w * 0.01f)
        )

        // Neck column
        val neckW = w * 0.115f
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF152232), Color(0xFF213247)),
                startY = cy + headH * 0.28f + breathShiftY,
                endY = neckTopY + h * 0.09f
            ),
            topLeft = Offset(cx - neckW / 2f, cy + headH * 0.26f + breathShiftY),
            size = Size(neckW, h * 0.14f),
            cornerRadius = CornerRadius(neckW * 0.3f, neckW * 0.3f)
        )

        // Head group with subtle tilt
        val headCenter = Offset(cx, cy + breathShiftY * 0.7f)
        val swayDeg = targetHeadTilt + sin(talkPhase * 0.5f) * (if (state == JarvisFaceState.SPEAKING) 1.3f else 0.4f)
        rotate(degrees = swayDeg, pivot = headCenter) {
            // Subtle side ear-piece nodes
            listOf(-1f, 1f).forEach { side ->
                val earX = headCenter.x + side * (headW * 0.53f)
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.7f),
                    topLeft = Offset(earX - w * 0.016f, headCenter.y - headH * 0.10f),
                    size = Size(w * 0.032f, headH * 0.20f),
                    cornerRadius = CornerRadius(w * 0.016f, w * 0.016f)
                )
            }

            // Head silhouette (calm stylized sculpted jaw)
            val headPath = Path().apply {
                moveTo(headCenter.x, headCenter.y - headH * 0.52f)
                cubicTo(
                    headCenter.x + headW * 0.56f, headCenter.y - headH * 0.52f,
                    headCenter.x + headW * 0.54f, headCenter.y + headH * 0.12f,
                    headCenter.x + headW * 0.28f, headCenter.y + headH * 0.38f
                )
                quadraticTo(
                    headCenter.x, headCenter.y + headH * 0.54f,
                    headCenter.x - headW * 0.28f, headCenter.y + headH * 0.38f
                )
                cubicTo(
                    headCenter.x - headW * 0.54f, headCenter.y + headH * 0.12f,
                    headCenter.x - headW * 0.56f, headCenter.y - headH * 0.52f,
                    headCenter.x, headCenter.y - headH * 0.52f
                )
                close()
            }
            drawPath(
                path = headPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF223348), Color(0xFF101926)),
                    start = Offset(headCenter.x - headW * 0.4f, headCenter.y - headH * 0.5f),
                    end = Offset(headCenter.x + headW * 0.4f, headCenter.y + headH * 0.5f)
                )
            )
            drawPath(
                path = headPath,
                color = accentColor.copy(alpha = 0.78f),
                style = Stroke(width = w * 0.011f)
            )

            // Stylized swept digital hair / crown crest
            val hairPath = Path().apply {
                moveTo(headCenter.x - headW * 0.49f, headCenter.y - headH * 0.16f)
                cubicTo(
                    headCenter.x - headW * 0.56f, headCenter.y - headH * 0.58f,
                    headCenter.x - headW * 0.12f, headCenter.y - headH * 0.68f,
                    headCenter.x + headW * 0.34f, headCenter.y - headH * 0.56f
                )
                quadraticTo(
                    headCenter.x + headW * 0.55f, headCenter.y - headH * 0.44f,
                    headCenter.x + headW * 0.49f, headCenter.y - headH * 0.16f
                )
                quadraticTo(
                    headCenter.x + headW * 0.32f, headCenter.y - headH * 0.36f,
                    headCenter.x - headW * 0.04f, headCenter.y - headH * 0.35f
                )
                quadraticTo(
                    headCenter.x - headW * 0.32f, headCenter.y - headH * 0.34f,
                    headCenter.x - headW * 0.49f, headCenter.y - headH * 0.16f
                )
                close()
            }
            drawPath(
                path = hairPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF0A111A), Color(0xFF1A293C))
                )
            )
            drawPath(
                path = hairPath,
                color = accentColor.copy(alpha = 0.42f),
                style = Stroke(width = w * 0.007f)
            )

            // Eyebrows
            val browY = headCenter.y - headH * 0.17f
            val eyeSpacingX = headW * 0.22f
            val browWidth = headW * 0.16f
            val browLift = when (state) {
                JarvisFaceState.LISTENING -> -headH * 0.03f
                JarvisFaceState.SPEAKING -> -smoothLevel * headH * 0.025f
                else -> 0f
            }
            val innerTilt = when (state) {
                JarvisFaceState.AWAITING_CONFIRM -> -headH * 0.025f
                JarvisFaceState.THINKING -> headH * 0.015f
                JarvisFaceState.ERROR -> -headH * 0.02f
                else -> 0f
            }
            drawLine(
                color = accentColor.copy(alpha = 0.9f),
                start = Offset(headCenter.x - eyeSpacingX - browWidth * 0.55f, browY + browLift),
                end = Offset(headCenter.x - eyeSpacingX + browWidth * 0.55f, browY + browLift + innerTilt),
                strokeWidth = w * 0.013f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = accentColor.copy(alpha = 0.9f),
                start = Offset(headCenter.x + eyeSpacingX - browWidth * 0.55f, browY + browLift + innerTilt),
                end = Offset(headCenter.x + eyeSpacingX + browWidth * 0.55f, browY + browLift),
                strokeWidth = w * 0.013f,
                cap = StrokeCap.Round
            )

            // Expressive eyes with micro-gaze tracking & natural blink
            val eyeY = headCenter.y - headH * 0.06f
            val eyeW = headW * 0.18f
            val eyeMaxH = if (state == JarvisFaceState.LISTENING) headH * 0.115f else headH * 0.095f
            val eyeH = (eyeMaxH * blink).coerceAtLeast(headH * 0.012f)
            val gazeX = when (state) {
                JarvisFaceState.THINKING -> sin(talkPhase) * eyeW * 0.22f
                JarvisFaceState.SPEAKING -> sin(talkPhase * 0.5f) * eyeW * 0.08f
                else -> 0f
            }

            listOf(-eyeSpacingX, eyeSpacingX).forEach { dx ->
                val ex = headCenter.x + dx
                drawOval(
                    color = Color(0xFF0C1520),
                    topLeft = Offset(ex - eyeW / 2f, eyeY - eyeH / 2f),
                    size = Size(eyeW, eyeH)
                )
                drawOval(
                    color = Color(0xFFE0F2FE),
                    topLeft = Offset(ex - eyeW * 0.44f, eyeY - eyeH * 0.42f),
                    size = Size(eyeW * 0.88f, eyeH * 0.84f)
                )
                if (blink > 0.45f) {
                    val irisR = minOf(eyeW, eyeH) * 0.34f
                    drawCircle(
                        color = accentColor,
                        radius = irisR,
                        center = Offset(ex + gazeX, eyeY)
                    )
                    drawCircle(
                        color = Color(0xFF07131F),
                        radius = irisR * 0.52f,
                        center = Offset(ex + gazeX, eyeY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = irisR * 0.26f,
                        center = Offset(ex + gazeX - irisR * 0.28f, eyeY - irisR * 0.28f)
                    )
                }
            }

            // Subtle holographic nose bridge cue
            drawLine(
                color = accentColor.copy(alpha = 0.28f),
                start = Offset(headCenter.x, headCenter.y + headH * 0.01f),
                end = Offset(headCenter.x, headCenter.y + headH * 0.14f),
                strokeWidth = w * 0.008f,
                cap = StrokeCap.Round
            )

            // Real-time parametric lip-sync mouth
            val mouthY = headCenter.y + headH * 0.255f
            val mouthW = headW * when (state) {
                JarvisFaceState.SPEAKING -> 0.24f + smoothLevel * 0.07f
                JarvisFaceState.LISTENING -> 0.18f
                else -> 0.24f
            }

            when (state) {
                JarvisFaceState.SPEAKING -> {
                    val syllableMod = 0.38f + 0.62f * ((sin(talkPhase * 2.2f) + 1f) / 2f)
                    val openH = (headH * (0.03f + smoothLevel * 0.125f * syllableMod))
                        .coerceIn(headH * 0.025f, headH * 0.14f)
                    // Inner dark mouth cavity
                    drawOval(
                        color = Color(0xFF09121C),
                        topLeft = Offset(headCenter.x - mouthW / 2f, mouthY - openH / 2f),
                        size = Size(mouthW, openH)
                    )
                    // Glowing lower voice resonance shimmer
                    drawOval(
                        color = accentColor.copy(alpha = 0.35f + smoothLevel * 0.4f),
                        topLeft = Offset(headCenter.x - mouthW * 0.32f, mouthY + openH * 0.06f),
                        size = Size(mouthW * 0.64f, openH * 0.32f)
                    )
                    // Crisp luminous lip outline
                    drawOval(
                        color = accentColor,
                        topLeft = Offset(headCenter.x - mouthW / 2f, mouthY - openH / 2f),
                        size = Size(mouthW, openH),
                        style = Stroke(width = w * 0.012f)
                    )
                }

                JarvisFaceState.LISTENING -> {
                    val partH = headH * (0.028f + smoothLevel * 0.03f)
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.85f),
                        topLeft = Offset(headCenter.x - mouthW / 2f, mouthY - partH / 2f),
                        size = Size(mouthW, partH),
                        cornerRadius = CornerRadius(partH / 2f, partH / 2f)
                    )
                }

                JarvisFaceState.AWAITING_CONFIRM -> {
                    drawLine(
                        color = JarvisColors.Amber,
                        start = Offset(headCenter.x - mouthW * 0.42f, mouthY),
                        end = Offset(headCenter.x + mouthW * 0.42f, mouthY),
                        strokeWidth = w * 0.014f,
                        cap = StrokeCap.Round
                    )
                }

                JarvisFaceState.ERROR -> {
                    val path = Path().apply {
                        moveTo(headCenter.x - mouthW * 0.42f, mouthY + headH * 0.03f)
                        quadraticTo(headCenter.x, mouthY - headH * 0.045f, headCenter.x + mouthW * 0.42f, mouthY + headH * 0.03f)
                    }
                    drawPath(path, color = accentColor, style = Stroke(width = w * 0.014f, cap = StrokeCap.Round))
                }

                else -> {
                    val smile = headH * (0.055f + breath * 0.01f)
                    val path = Path().apply {
                        moveTo(headCenter.x - mouthW * 0.46f, mouthY - headH * 0.01f)
                        quadraticTo(headCenter.x, mouthY + smile, headCenter.x + mouthW * 0.46f, mouthY - headH * 0.01f)
                    }
                    drawPath(path, color = accentColor, style = Stroke(width = w * 0.014f, cap = StrokeCap.Round))
                }
            }
        }
    }
}
