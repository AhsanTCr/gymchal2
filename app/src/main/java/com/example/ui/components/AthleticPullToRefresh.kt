package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGymSemanticColors
import com.example.ui.theme.PodiumGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class AthleticRefreshMode(val label: String) {
    BARBELL_LIFT("Lifting Gains"),
    STOPWATCH_SWEEP("Clocking Form"),
    ECG_PULSE("Syncing Pulse"),
    TROPHY_ORBIT("Updating Ranks")
}

/**
 * Material 3 pull-to-refresh wrapper that rotates through 4 distinct, custom-drawn
 * athletic Canvas animations on every pull gesture.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AthleticPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    initialModeOffset: Int = 0,
    content: @Composable BoxScope.() -> Unit
) {
    val refreshState = rememberPullToRefreshState()
    val haptic = LocalHapticFeedback.current

    var cycleCounter by remember(initialModeOffset) { mutableIntStateOf(initialModeOffset) }
    var wasRefreshing by remember { mutableStateOf(false) }
    var armedForNextPull by remember { mutableStateOf(false) }
    var thresholdHapticPlayed by remember { mutableStateOf(false) }

    // Rotate animation mode whenever a new pull starts or refresh completes
    LaunchedEffect(refreshState.distanceFraction, isRefreshing) {
        val frac = refreshState.distanceFraction
        if (!isRefreshing && frac <= 0.02f) {
            armedForNextPull = true
            thresholdHapticPlayed = false
        } else if (!isRefreshing && armedForNextPull && frac > 0.08f) {
            armedForNextPull = false
            cycleCounter += 1
        }
        if (!isRefreshing && frac >= 1.0f && !thresholdHapticPlayed) {
            thresholdHapticPlayed = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        if (isRefreshing && !wasRefreshing) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasRefreshing = isRefreshing
    }

    val activeMode = AthleticRefreshMode.entries[
        ((cycleCounter % AthleticRefreshMode.entries.size) + AthleticRefreshMode.entries.size) %
            AthleticRefreshMode.entries.size
    ]

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = refreshState,
        modifier = modifier.fillMaxSize(),
        indicator = {
            val fraction = refreshState.distanceFraction.coerceIn(0f, 1.35f)
            if (isRefreshing || fraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    AthleticRefreshPill(
                        mode = activeMode,
                        pullFraction = fraction,
                        isRefreshing = isRefreshing
                    )
                }
            }
        },
        content = content
    )
}

@Composable
private fun AthleticRefreshPill(
    mode: AthleticRefreshMode,
    pullFraction: Float,
    isRefreshing: Boolean
) {
    val semantic = LocalGymSemanticColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "athletic_pull_refresh")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    AthleticRefreshMode.BARBELL_LIFT -> 950
                    AthleticRefreshMode.STOPWATCH_SWEEP -> 1150
                    AthleticRefreshMode.ECG_PULSE -> 1050
                    AthleticRefreshMode.TROPHY_ORBIT -> 1400
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "refresh_phase"
    )

    val effectiveAlpha = if (isRefreshing) 1f else (pullFraction * 1.4f).coerceIn(0f, 1f)
    val effectiveScale = if (isRefreshing) 1f else (0.78f + 0.24f * pullFraction.coerceIn(0f, 1f))
    val offsetY = if (isRefreshing) 10f else (-18f + 34f * pullFraction.coerceIn(0f, 1.2f))

    val accentColor = when (mode) {
        AthleticRefreshMode.BARBELL_LIFT -> semantic.infoCyan
        AthleticRefreshMode.STOPWATCH_SWEEP -> semantic.accentVolt
        AthleticRefreshMode.ECG_PULSE -> semantic.activeGreen
        AthleticRefreshMode.TROPHY_ORBIT -> PodiumGold
    }

    Surface(
        modifier = Modifier
            .graphicsLayer {
                alpha = effectiveAlpha
                scaleX = effectiveScale
                scaleY = effectiveScale
                translationY = offsetY
            }
            .testTag("athletic_pull_to_refresh_pill"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.25.dp, accentColor.copy(alpha = 0.65f)),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(30.dp),
                contentAlignment = Alignment.Center
            ) {
                when (mode) {
                    AthleticRefreshMode.BARBELL_LIFT -> BarbellLiftCanvas(
                        phase = if (isRefreshing) animPhase else pullFraction.coerceIn(0f, 1f),
                        isRefreshing = isRefreshing,
                        primaryColor = accentColor,
                        secondaryColor = semantic.activeGreen
                    )
                    AthleticRefreshMode.STOPWATCH_SWEEP -> StopwatchSweepCanvas(
                        phase = if (isRefreshing) animPhase else pullFraction.coerceIn(0f, 1f),
                        isRefreshing = isRefreshing,
                        accentColor = accentColor,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    AthleticRefreshMode.ECG_PULSE -> EcgPulseCanvas(
                        phase = if (isRefreshing) animPhase else pullFraction.coerceIn(0f, 1f),
                        isRefreshing = isRefreshing,
                        pulseColor = accentColor,
                        glowColor = semantic.infoCyan
                    )
                    AthleticRefreshMode.TROPHY_ORBIT -> TrophyOrbitCanvas(
                        phase = if (isRefreshing) animPhase else pullFraction.coerceIn(0f, 1f),
                        goldColor = accentColor,
                        orbitColor = semantic.infoCyan,
                        sparkColor = semantic.accentVolt
                    )
                }
            }

            AnimatedContent(
                targetState = mode.label,
                transitionSpec = {
                    fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(120))
                },
                label = "refresh_mode_label"
            ) { label ->
                Text(
                    text = if (isRefreshing) label else if (pullFraction >= 1f) "Release to refresh" else label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BarbellLiftCanvas(
    phase: Float,
    isRefreshing: Boolean,
    primaryColor: Color,
    secondaryColor: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lift = if (isRefreshing) {
            sin(phase * 2f * PI).toFloat() * (h * 0.16f)
        } else {
            (0.5f - phase) * (h * 0.22f)
        }
        val cy = h * 0.54f + lift
        val barStroke = w * 0.10f

        // Halo beneath barbell
        drawArc(
            brush = Brush.sweepGradient(listOf(primaryColor.copy(alpha = 0.35f), secondaryColor.copy(alpha = 0.1f), primaryColor.copy(alpha = 0.35f))),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            topLeft = Offset(w * 0.12f, h * 0.14f),
            size = Size(w * 0.76f, h * 0.76f)
        )

        // Bar shaft
        drawLine(
            color = primaryColor,
            start = Offset(w * 0.14f, cy),
            end = Offset(w * 0.86f, cy),
            strokeWidth = barStroke,
            cap = StrokeCap.Round
        )

        // Inner & outer plates
        val innerPlateH = h * 0.38f
        val outerPlateH = h * 0.50f
        drawRoundRect(
            color = secondaryColor,
            topLeft = Offset(w * 0.18f, cy - outerPlateH / 2f),
            size = Size(w * 0.11f, outerPlateH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = primaryColor,
            topLeft = Offset(w * 0.30f, cy - innerPlateH / 2f),
            size = Size(w * 0.08f, innerPlateH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = primaryColor,
            topLeft = Offset(w * 0.62f, cy - innerPlateH / 2f),
            size = Size(w * 0.08f, innerPlateH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = secondaryColor,
            topLeft = Offset(w * 0.71f, cy - outerPlateH / 2f),
            size = Size(w * 0.11f, outerPlateH),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}

@Composable
private fun StopwatchSweepCanvas(
    phase: Float,
    isRefreshing: Boolean,
    accentColor: Color,
    trackColor: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = w * 0.14f
        val diameter = w - pad * 2f

        // Top stopwatch crown
        drawLine(
            color = accentColor,
            start = Offset(w * 0.42f, h * 0.06f),
            end = Offset(w * 0.58f, h * 0.06f),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Dial ring
        drawCircle(
            color = trackColor.copy(alpha = 0.5f),
            radius = diameter / 2f,
            center = Offset(w / 2f, h * 0.54f),
            style = Stroke(width = 2.dp.toPx())
        )

        val sweep = if (isRefreshing) 220f else (phase * 300f).coerceIn(30f, 320f)
        val startAngle = if (isRefreshing) phase * 360f - 90f else -90f
        drawArc(
            color = accentColor,
            startAngle = startAngle,
            sweepAngle = sweep,
            useCenter = false,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
            topLeft = Offset(pad, h * 0.54f - diameter / 2f),
            size = Size(diameter, diameter)
        )

        // Stopwatch hand
        val angleRad = ((phase * 360f) - 90f) * (PI / 180.0)
        val handLen = diameter * 0.34f
        val cx = w / 2f
        val cy = h * 0.54f
        drawLine(
            color = accentColor,
            start = Offset(cx, cy),
            end = Offset(
                cx + (cos(angleRad) * handLen).toFloat(),
                cy + (sin(angleRad) * handLen).toFloat()
            ),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(color = accentColor, radius = 2.2.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
private fun EcgPulseCanvas(
    phase: Float,
    isRefreshing: Boolean,
    pulseColor: Color,
    glowColor: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cy = h * 0.54f
        val beatScale = if (isRefreshing) {
            0.75f + 0.35f * sin(phase * 2f * PI).toFloat()
        } else {
            0.4f + 0.6f * phase
        }

        val path = Path().apply {
            moveTo(w * 0.06f, cy)
            lineTo(w * 0.25f, cy)
            lineTo(w * 0.36f, cy - h * 0.18f * beatScale)
            lineTo(w * 0.46f, cy + h * 0.24f * beatScale)
            lineTo(w * 0.58f, cy - h * 0.32f * beatScale)
            lineTo(w * 0.68f, cy + h * 0.14f * beatScale)
            lineTo(w * 0.78f, cy)
            lineTo(w * 0.94f, cy)
        }

        drawPath(
            path = path,
            brush = Brush.horizontalGradient(listOf(glowColor, pulseColor)),
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val scanX = w * (0.12f + 0.76f * phase)
        drawCircle(
            color = pulseColor,
            radius = 2.6.dp.toPx(),
            center = Offset(scanX, cy)
        )
    }
}

@Composable
private fun TrophyOrbitCanvas(
    phase: Float,
    goldColor: Color,
    orbitColor: Color,
    sparkColor: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val orbitR = w * 0.38f

        // Center championship crest core
        drawCircle(
            color = goldColor.copy(alpha = 0.24f),
            radius = w * 0.24f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = goldColor,
            radius = w * 0.14f,
            center = Offset(cx, cy)
        )

        // Faint track ring
        drawCircle(
            color = orbitColor.copy(alpha = 0.28f),
            radius = orbitR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.4.dp.toPx())
        )

        // 3 orbiting athletic sparks
        val dotColors = listOf(goldColor, orbitColor, sparkColor)
        dotColors.forEachIndexed { idx, color ->
            val theta = (phase * 2.0 * PI) + (idx * (2.0 * PI / 3.0))
            val dx = cx + (cos(theta) * orbitR).toFloat()
            val dy = cy + (sin(theta) * orbitR).toFloat()
            drawCircle(
                color = color,
                radius = 2.6.dp.toPx(),
                center = Offset(dx, dy)
            )
        }
    }
}
