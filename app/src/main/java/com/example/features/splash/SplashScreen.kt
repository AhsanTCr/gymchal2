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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.config.AppConfig
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay

private data class SplashRipple(
    val center: Offset,
    val startTimeMs: Long
)

/**
 * Flagship studio launch screen that hydrates backend dashboard & session state
 * concurrently while playing a refined entrance animation, so entering Home is immediate
 * with zero secondary loading spinner.
 */
@Composable
fun SplashScreen(
    isReadyToAdvance: Boolean = true,
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var progress by remember { mutableFloatStateOf(0f) }
    var stageLabel by remember { mutableStateOf("Preparing your studio") }
    val readyState by rememberUpdatedState(isReadyToAdvance)

    LaunchedEffect(Unit) {
        val minDurationMs = 1950L
        val maxWaitMs = 5600L
        val stepDelayMs = 28L
        val start = System.currentTimeMillis()
        while (true) {
            val elapsed = System.currentTimeMillis() - start
            val baseFraction = (elapsed.toFloat() / minDurationMs.toFloat()).coerceIn(0f, 1f)
            if (elapsed < minDurationMs) {
                progress = (baseFraction * 0.88f).coerceIn(0.06f, 0.88f)
                stageLabel = when {
                    baseFraction < 0.42f -> "Preparing your studio"
                    else -> "Syncing club telemetry"
                }
            } else if (readyState || elapsed >= maxWaitMs) {
                progress = 1f
                stageLabel = "Welcome back"
                delay(150L)
                break
            } else {
                val extraFraction = ((elapsed - minDurationMs).toFloat() / (maxWaitMs - minDurationMs).toFloat())
                    .coerceIn(0f, 1f)
                progress = 0.88f + (extraFraction * 0.09f)
                stageLabel = "Loading live dashboard"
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
    val bgTop = if (useStudioDarkBackdrop) Color(0xFF040814) else MaterialTheme.colorScheme.background
    val bgMid = if (useStudioDarkBackdrop) Color(0xFF0B1429) else MaterialTheme.colorScheme.surface
    val bgBottom = if (useStudioDarkBackdrop) Color(0xFF050812) else MaterialTheme.colorScheme.background
    val textColor = if (useStudioDarkBackdrop) Color(0xFFF8FAFC) else MaterialTheme.colorScheme.onBackground
    val mutedInk = if (useStudioDarkBackdrop) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val ripples = remember { mutableStateListOf<SplashRipple>() }
    var rippleFrameTimeMs by remember { mutableLongStateOf(0L) }
    var emblemTapBoost by remember { mutableStateOf(false) }

    LaunchedEffect(interactiveSplashMode, ripples.size) {
        if (!interactiveSplashMode || ripples.isEmpty()) return@LaunchedEffect
        while (ripples.isNotEmpty()) {
            withFrameMillis { frameMs ->
                rippleFrameTimeMs = frameMs
                ripples.removeAll { frameMs - it.startTimeMs > 820L }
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
            !visible -> 0.88f
            emblemTapBoost -> 1.04f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f),
        label = "clear_loading_scale"
    )
    val entryAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "clear_loading_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "clear_loading_orbit")
    val outerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit_angle"
    )
    val haloBreath by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_breath"
    )

    val interactivePointerModifier = if (interactiveSplashMode) {
        Modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                val now = android.os.SystemClock.uptimeMillis()
                rippleFrameTimeMs = now
                ripples.add(SplashRipple(center = offset, startTimeMs = now))
                if (ripples.size > 10) ripples.removeAt(0)
                emblemTapBoost = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(bgTop, bgMid, bgBottom)))
            .then(interactivePointerModifier)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        // Architectural ambient radial aura + crisp geometric rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.47f)
            val glowRadius = (size.minDimension * 0.48f * haloBreath).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (useStudioDarkBackdrop || semantic.isDark) 0.22f else 0.12f),
                        cyan.copy(alpha = if (useStudioDarkBackdrop || semantic.isDark) 0.08f else 0.04f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = glowRadius
                ),
                center = center,
                radius = glowRadius
            )

            // Fine subtle architectural rings framing the brand lockup
            val baseRing = size.minDimension * 0.29f
            drawCircle(
                color = cyan.copy(alpha = 0.06f),
                radius = baseRing,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = primary.copy(alpha = 0.05f),
                radius = baseRing * 1.45f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            if (interactiveSplashMode) {
                val frameNow = rippleFrameTimeMs
                ripples.forEach { ripple ->
                    val age = (frameNow - ripple.startTimeMs).coerceAtLeast(0L)
                    val t = (age / 820f).coerceIn(0f, 1f)
                    val alpha = (1f - t) * 0.45f
                    val radius = (16.dp.toPx()) + (t * 116.dp.toPx())
                    drawCircle(
                        color = cyan.copy(alpha = alpha),
                        radius = radius,
                        center = ripple.center,
                        style = Stroke(width = (2.dp.toPx() * (1f - t * 0.5f)).coerceAtLeast(1.dp.toPx()))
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
            // Precision Brand Emblem with Refined Single Luminous Sweep Ring
            Box(
                modifier = Modifier.size(120.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = primary.copy(alpha = 0.14f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    rotate(degrees = outerOrbitAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.60f to Color.Transparent,
                                0.86f to primary.copy(alpha = 0.65f),
                                1.0f to cyan
                            ),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(88.dp)
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    cyan.copy(alpha = 0.55f),
                                    primary.copy(alpha = 0.25f)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        ),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 14.dp,
                    color = Color(0xFF0B1325)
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

            Spacer(modifier = Modifier.height(22.dp))

            // Bold Luxury Wordmark + Performance Club Kicker
            Text(
                text = stringResource(R.string.app_name).uppercase(),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 4.sp
                ),
                color = textColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp
                ),
                color = cyan.copy(alpha = 0.88f)
            )

            if (splashProgress != null) {
                Spacer(modifier = Modifier.height(26.dp))
                val animatedProgress by animateFloatAsState(
                    targetValue = splashProgress.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 120, easing = LinearEasing),
                    label = "splash_progress_fill"
                )
                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedProgress)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(primary, cyan)))
                    )
                }
            }

            if (!statusLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                AnimatedContent(
                    targetState = statusLabel,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    label = "splash_stage_label"
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.4.sp
                        ),
                        color = mutedInk
                    )
                }
            }
        }

        if (showCreatorBranding) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .alpha(entryAlpha)
                    .testTag("splash_creator_branding"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(cyan.copy(alpha = 0.85f))
                    )
                    Text(
                        text = "${AppConfig.CREATOR_NAME} • ${AppConfig.CREATOR_HANDLE}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = textColor.copy(alpha = 0.86f)
                    )
                }
                Text(
                    text = AppConfig.CREATOR_TAGLINE,
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedInk.copy(alpha = 0.78f)
                )
            }
        }
    }
}
