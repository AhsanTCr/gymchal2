package com.example.features.splash

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.config.AppConfig
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay

private data class SplashRipple(
    val center: Offset,
    val startTimeMs: Long
)

/**
 * Unified launch screen synchronizing orbital entrance animations with concurrent session/profile
 * hydration so the app enters Home/Login seamlessly with zero post-splash loading spinner.
 */
@Composable
fun SplashScreen(
    isReadyToAdvance: Boolean = true,
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var progress by remember { mutableFloatStateOf(0f) }
    var stageLabel by remember { mutableStateOf("Initializing GymCore") }
    val readyState by rememberUpdatedState(isReadyToAdvance)

    LaunchedEffect(Unit) {
        val minDurationMs = 3300L
        val maxWaitMs = 7800L
        val stepDelayMs = 32L
        val start = System.currentTimeMillis()
        while (true) {
            val elapsed = System.currentTimeMillis() - start
            val baseFraction = (elapsed.toFloat() / minDurationMs.toFloat()).coerceIn(0f, 1f)
            if (elapsed < minDurationMs) {
                progress = baseFraction * 0.94f
                stageLabel = when {
                    baseFraction < 0.34f -> "Initializing GymCore"
                    baseFraction < 0.72f -> "Syncing Club Telemetry"
                    else -> "Preparing Workspace"
                }
            } else if (readyState || elapsed >= maxWaitMs) {
                progress = 1f
                stageLabel = "Launching Studio"
                delay(140L)
                break
            } else {
                progress = 0.96f
                stageLabel = "Syncing Member Session"
            }
            delay(stepDelayMs)
        }
        onSplashFinished()
    }

    ClearLoadingScreen(
        statusLabel = stageLabel,
        useStudioDarkBackdrop = true,
        showCreatorBranding = true,
        interactiveSplashMode = true,
        splashProgress = progress,
        modifier = modifier.testTag("splash_loading_root")
    )
}

@Composable
fun ClearLoadingScreen(
    statusLabel: String? = null,
    useStudioDarkBackdrop: Boolean = false,
    showCreatorBranding: Boolean = false,
    interactiveSplashMode: Boolean = false,
    splashProgress: Float? = null,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val primary = if (useStudioDarkBackdrop) Color(0xFF3B82F6) else MaterialTheme.colorScheme.primary
    val cyan = if (useStudioDarkBackdrop) Color(0xFF38BDF8) else semantic.infoCyan
    val bgTop = if (useStudioDarkBackdrop) Color(0xFF070C18) else MaterialTheme.colorScheme.background
    val bgMid = if (useStudioDarkBackdrop) Color(0xFF0D1730) else MaterialTheme.colorScheme.surface
    val bgBottom = if (useStudioDarkBackdrop) Color(0xFF060A14) else MaterialTheme.colorScheme.background
    val textColor = if (useStudioDarkBackdrop) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onBackground

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
    }

    val ripples = remember { mutableStateListOf<SplashRipple>() }
    var rippleFrameTimeMs by remember { mutableLongStateOf(0L) }
    var emblemTapBoost by remember { mutableStateOf(false) }
    var lastDragEmitMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(interactiveSplashMode, ripples.size) {
        if (!interactiveSplashMode || ripples.isEmpty()) return@LaunchedEffect
        while (ripples.isNotEmpty()) {
            withFrameMillis { frameMs ->
                rippleFrameTimeMs = frameMs
                ripples.removeAll { frameMs - it.startTimeMs > 880L }
            }
        }
    }

    LaunchedEffect(emblemTapBoost) {
        if (emblemTapBoost) {
            delay(180L)
            emblemTapBoost = false
        }
    }

    val entryScale by animateFloatAsState(
        targetValue = when {
            !visible -> 0.78f
            emblemTapBoost -> 1.07f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 320f),
        label = "clear_loading_scale"
    )
    val entryAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "clear_loading_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "clear_loading_orbit")
    val outerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit_angle"
    )
    val innerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_orbit_angle"
    )
    val haloBreath by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_breath"
    )
    val dotPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dot_phase"
    )

    val interactivePointerModifier = if (interactiveSplashMode) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val now = android.os.SystemClock.uptimeMillis()
                    rippleFrameTimeMs = now
                    ripples.add(SplashRipple(center = offset, startTimeMs = now))
                    if (ripples.size > 12) ripples.removeAt(0)
                    emblemTapBoost = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastDragEmitMs >= 90L) {
                        lastDragEmitMs = now
                        rippleFrameTimeMs = now
                        ripples.add(SplashRipple(center = change.position, startTimeMs = now))
                        if (ripples.size > 14) ripples.removeAt(0)
                    }
                }
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(bgTop, bgMid, bgBottom))
            )
            .then(interactivePointerModifier)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val splashRadius = (size.minDimension * 0.46f * haloBreath).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (useStudioDarkBackdrop || semantic.isDark) 0.24f else 0.14f),
                        cyan.copy(alpha = if (useStudioDarkBackdrop || semantic.isDark) 0.11f else 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = splashRadius
                ),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = splashRadius
            )

            if (interactiveSplashMode) {
                val frameNow = rippleFrameTimeMs
                ripples.forEach { ripple ->
                    val age = (frameNow - ripple.startTimeMs).coerceAtLeast(0L)
                    val t = (age / 880f).coerceIn(0f, 1f)
                    val alpha = (1f - t) * 0.65f
                    val radius = (18.dp.toPx()) + (t * 140.dp.toPx())
                    drawCircle(
                        color = cyan.copy(alpha = alpha),
                        radius = radius,
                        center = ripple.center,
                        style = Stroke(width = (3.dp.toPx() * (1f - t * 0.6f)).coerceAtLeast(1.dp.toPx()))
                    )
                    drawCircle(
                        color = primary.copy(alpha = alpha * 0.55f),
                        radius = radius * 0.62f,
                        center = ripple.center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .scale(entryScale)
                .alpha(entryAlpha)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(128.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = primary.copy(alpha = 0.16f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    rotate(degrees = outerOrbitAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.55f to primary.copy(alpha = 0.30f),
                                0.85f to cyan,
                                1.0f to primary
                            ),
                            startAngle = 0f,
                            sweepAngle = 215f,
                            useCenter = false,
                            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    rotate(degrees = innerOrbitAngle) {
                        val inset = 9.dp.toPx()
                        drawArc(
                            color = cyan.copy(alpha = 0.55f),
                            startAngle = 30f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(
                                (size.width - inset * 2f).coerceAtLeast(1f),
                                (size.height - inset * 2f).coerceAtLeast(1f)
                            ),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(86.dp)
                        .border(
                            1.5.dp,
                            cyan.copy(alpha = 0.48f),
                            RoundedCornerShape(24.dp)
                        ),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 10.dp,
                    color = Color(0xFF0B1222)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_app_icon),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp))
                    )
                }
            }

            if (!statusLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = statusLabel,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "splash_stage_label"
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = textColor.copy(alpha = 0.90f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (idx in 0 until 3) {
                            val dist = kotlin.math.abs(dotPhase - idx)
                            val dotAlpha = (1f - dist.coerceAtMost(1f)).coerceIn(0.28f, 1f)
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(cyan.copy(alpha = dotAlpha))
                            )
                        }
                    }
                }
            }

            if (splashProgress != null) {
                Spacer(modifier = Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { splashProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .width(204.dp)
                        .height(4.dp)
                        .clip(CircleShape),
                    color = cyan,
                    trackColor = primary.copy(alpha = 0.20f)
                )
                if (interactiveSplashMode) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Tap anywhere to pulse",
                        style = MaterialTheme.typography.labelSmall,
                        color = cyan.copy(alpha = 0.72f)
                    )
                }
            }
        }

        if (showCreatorBranding) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0C152B).copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
                    .alpha(entryAlpha)
                    .border(
                        width = 1.dp,
                        color = cyan.copy(alpha = 0.28f),
                        shape = CircleShape
                    )
                    .testTag("splash_creator_branding")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${AppConfig.CREATOR_NAME} • ${AppConfig.CREATOR_HANDLE}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFE2E8F0)
                    )
                    Text(
                        text = AppConfig.CREATOR_TAGLINE,
                        style = MaterialTheme.typography.labelSmall,
                        color = cyan.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}
