package com.example.features.nutrition

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalGymSemanticColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FuelArcHeroCard(
    loggedProteinGrams: Int,
    proteinGoalGrams: Int,
    loggedCalories: Int,
    takenCount: Int,
    dailyFoodTarget: Int,
    onAdjustTargetsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val proteinRatio = (loggedProteinGrams.toFloat() / proteinGoalGrams.coerceAtLeast(1)).coerceIn(0f, 1f)
    val mealsRatio = (takenCount.toFloat() / dailyFoodTarget.coerceAtLeast(1)).coerceIn(0f, 1f)
    val calorieGoalEstimate = (proteinGoalGrams * 14).coerceAtLeast(1200)
    val calorieRatio = (loggedCalories.toFloat() / calorieGoalEstimate).coerceIn(0f, 1f)
    val goalMet = loggedProteinGrams >= proteinGoalGrams

    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }

    val animatedProteinSweep by animateFloatAsState(
        targetValue = if (revealed) proteinRatio * 260f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "fuel_arc_protein_sweep"
    )
    val animatedMealsSweep by animateFloatAsState(
        targetValue = if (revealed) mealsRatio * 260f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "fuel_arc_meals_sweep"
    )
    val animatedProteinCount by animateIntAsState(
        targetValue = if (revealed) loggedProteinGrams else 0,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "fuel_arc_protein_count"
    )
    val animatedCaloriesCount by animateIntAsState(
        targetValue = if (revealed) loggedCalories else 0,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "fuel_arc_calories_count"
    )

    val outerColor by animateColorAsState(
        targetValue = if (goalMet) semantic.activeGreen else MaterialTheme.colorScheme.primary,
        animationSpec = tween(durationMillis = 450),
        label = "fuel_arc_outer_color"
    )
    val innerColor = semantic.infoCyan
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    val contourColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val tipDotCenterColor = MaterialTheme.colorScheme.surface

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("fuel_arc_hero_card"),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (goalMet) semantic.activeGreen.copy(alpha = 0.48f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            (if (goalMet) semantic.activeGreen else MaterialTheme.colorScheme.primary).copy(alpha = 0.11f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            val compactWidth = maxWidth < 330.dp
            val dialSize = (maxWidth * 0.56f).coerceIn(148.dp, 188.dp)

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.nutrition_daily_fuel_kicker),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            ),
                            color = if (goalMet) semantic.activeGreen else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (goalMet) "Daily protein target hit" else "${(proteinGoalGrams - loggedProteinGrams).coerceAtLeast(0)}g left to target",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (goalMet) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = onAdjustTargetsClick,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("nutrition_hero_adjust_targets_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.cd_nutrition_adjust_targets),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.nutrition_adjust_targets),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // 260° Dual Concentric Fuel Arc Canvas
                Box(
                    modifier = Modifier.size(dialSize),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val outerStroke = 13.dp.toPx()
                        val innerStroke = 7.5.dp.toPx()
                        val outerInset = outerStroke / 2f + 3.dp.toPx()
                        val innerInset = outerInset + outerStroke / 2f + 10.dp.toPx() + innerStroke / 2f
                        val outerRadius = (size.minDimension - outerInset * 2f) / 2f
                        val cx = size.width / 2f
                        val cy = size.height / 2f

                        // Restrained atmospheric concentric ring contour
                        drawCircle(
                            color = contourColor,
                            radius = size.minDimension * 0.49f,
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Subtle precision quarter ticks along outer 260° track
                        val tickBaseRadius = outerRadius + outerStroke / 2f + 2.5.dp.toPx()
                        for (step in 0..4) {
                            val angleRad = ((140f + step * 65f) * PI / 180.0).toFloat()
                            val p1 = Offset(
                                cx + (tickBaseRadius - 1.5.dp.toPx()) * cos(angleRad),
                                cy + (tickBaseRadius - 1.5.dp.toPx()) * sin(angleRad)
                            )
                            val p2 = Offset(
                                cx + (tickBaseRadius + 2.dp.toPx()) * cos(angleRad),
                                cy + (tickBaseRadius + 2.dp.toPx()) * sin(angleRad)
                            )
                            drawLine(
                                color = tickColor,
                                start = p1,
                                end = p2,
                                strokeWidth = 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Outer track + Protein arc (260°)
                        drawArc(
                            color = trackColor,
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            topLeft = Offset(outerInset, outerInset),
                            size = Size(size.width - outerInset * 2f, size.height - outerInset * 2f),
                            style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                        )
                        if (animatedProteinSweep > 0.5f) {
                            drawArc(
                                brush = Brush.linearGradient(
                                    colors = listOf(outerColor, semantic.activeGreen),
                                    start = Offset(0f, size.height),
                                    end = Offset(size.width, 0f)
                                ),
                                startAngle = 140f,
                                sweepAngle = animatedProteinSweep,
                                useCenter = false,
                                topLeft = Offset(outerInset, outerInset),
                                size = Size(size.width - outerInset * 2f, size.height - outerInset * 2f),
                                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                            )

                            // Crisp specular tip indicator on Protein arc
                            val tipAngleRad = ((140f + animatedProteinSweep) * PI / 180.0).toFloat()
                            val tipCenter = Offset(
                                cx + outerRadius * cos(tipAngleRad),
                                cy + outerRadius * sin(tipAngleRad)
                            )
                            drawCircle(
                                color = semantic.activeGreen.copy(alpha = 0.28f),
                                radius = 7.5.dp.toPx(),
                                center = tipCenter
                            )
                            drawCircle(
                                color = tipDotCenterColor,
                                radius = 3.2.dp.toPx(),
                                center = tipCenter
                            )
                        }

                        // Inner track + Meals arc (260°)
                        drawArc(
                            color = trackColor.copy(alpha = 0.65f),
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            topLeft = Offset(innerInset, innerInset),
                            size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                            style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                        )
                        if (animatedMealsSweep > 0.5f) {
                            drawArc(
                                color = innerColor,
                                startAngle = 140f,
                                sweepAngle = animatedMealsSweep,
                                useCenter = false,
                                topLeft = Offset(innerInset, innerInset),
                                size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                                style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = "${animatedProteinCount}g",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "/ ${proteinGoalGrams}g protein",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnimatedVisibility(
                            visible = goalMet,
                            enter = fadeIn() + scaleIn(initialScale = 0.85f),
                            exit = fadeOut() + scaleOut(targetScale = 0.85f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = semantic.activeGreenContainer,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = "GOAL MET",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.activeGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Compact Macro Breakdown Chips (FlowRow on ultra-narrow widths, 3-equal row otherwise)
                if (compactWidth) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FuelMetricChip(
                            label = "Protein",
                            value = "${animatedProteinCount}/${proteinGoalGrams}g",
                            progress = proteinRatio,
                            accent = outerColor,
                            icon = Icons.Rounded.Bolt
                        )
                        FuelMetricChip(
                            label = "Calories",
                            value = "$animatedCaloriesCount kcal",
                            progress = calorieRatio,
                            accent = semantic.warningAmber,
                            icon = Icons.Rounded.LocalFireDepartment
                        )
                        FuelMetricChip(
                            label = "Meals",
                            value = "$takenCount/$dailyFoodTarget",
                            progress = mealsRatio,
                            accent = innerColor,
                            icon = Icons.Rounded.Restaurant
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FuelMetricChip(
                            label = "Protein",
                            value = "${animatedProteinCount}/${proteinGoalGrams}g",
                            progress = proteinRatio,
                            accent = outerColor,
                            icon = Icons.Rounded.Bolt,
                            modifier = Modifier.weight(1f)
                        )
                        FuelMetricChip(
                            label = "Calories",
                            value = "$animatedCaloriesCount kcal",
                            progress = calorieRatio,
                            accent = semantic.warningAmber,
                            icon = Icons.Rounded.LocalFireDepartment,
                            modifier = Modifier.weight(1f)
                        )
                        FuelMetricChip(
                            label = "Meals",
                            value = "$takenCount/$dailyFoodTarget",
                            progress = mealsRatio,
                            accent = innerColor,
                            icon = Icons.Rounded.Restaurant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FuelMetricChip(
    label: String,
    value: String,
    progress: Float,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "fuel_chip_progress_$label"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (animatedProgress > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HydrationTrackerCard(
    waterGlasses: Int,
    waterGoalGlasses: Int,
    waterLitersFormatted: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val goalReached = waterGlasses >= waterGoalGlasses && waterGoalGlasses > 0
    val targetFill = (waterGlasses.toFloat() / waterGoalGlasses.coerceAtLeast(1)).coerceIn(0f, 1f)

    val animatedFill by animateFloatAsState(
        targetValue = targetFill,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "hydration_fill_ratio"
    )
    val animatedGlasses by animateIntAsState(
        targetValue = waterGlasses,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "hydration_glasses_count"
    )
    val accentColor by animateColorAsState(
        targetValue = if (goalReached) semantic.activeGreen else semantic.infoCyan,
        animationSpec = tween(durationMillis = 400),
        label = "hydration_accent"
    )

    // Subtle pop on tap
    var popTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(waterGlasses) {
        if (waterGlasses > 0) {
            popTrigger = true
            kotlinx.coroutines.delay(140L)
            popTrigger = false
        }
    }
    val badgeScale by animateFloatAsState(
        targetValue = if (popTrigger) 1.07f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "hydration_pop"
    )

    val waveTransition = rememberInfiniteTransition(label = "hydration_wave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hydration_wave_phase"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hydration_tracker_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (goalReached) semantic.activeGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
        ) {
            // Calm lower-edge Canvas liquid wave fill
            Canvas(modifier = Modifier.matchParentSize()) {
                if (animatedFill > 0.01f) {
                    val maxWaveHeight = size.height * 0.42f
                    val surfaceY = size.height - (maxWaveHeight * animatedFill)
                    val amp = 3.5.dp.toPx() * animatedFill
                    val path = Path().apply {
                        moveTo(0f, size.height)
                        lineTo(0f, surfaceY)
                        var x = 0f
                        while (x <= size.width + 12f) {
                            val angle = (x / size.width.coerceAtLeast(1f)) * (2f * PI.toFloat()) * 1.5f + wavePhase
                            val y = surfaceY + sin(angle) * amp
                            lineTo(x, y)
                            x += 12f
                        }
                        lineTo(size.width, size.height)
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.22f),
                                accentColor.copy(alpha = 0.08f)
                            ),
                            startY = surfaceY,
                            endY = size.height
                        )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .size(44.dp)
                        .scale(badgeScale)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (goalReached) Icons.Rounded.CheckCircle else Icons.Rounded.WaterDrop,
                            contentDescription = stringResource(R.string.cd_hydration_status),
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FlowRow(
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.nutrition_hydration_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnimatedVisibility(
                            visible = goalReached,
                            enter = fadeIn() + scaleIn(initialScale = 0.85f),
                            exit = fadeOut() + scaleOut(targetScale = 0.85f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = semantic.activeGreenContainer
                            ) {
                                Text(
                                    text = "Goal Met",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.activeGreen,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Text(
                        text = "$animatedGlasses / $waterGoalGlasses glasses • $waterLitersFormatted",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (goalReached) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Crisp hydration fill progress strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
                    ) {
                        if (animatedFill > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedFill)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDecrement()
                            },
                            enabled = waterGlasses > 0,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .testTag("hydration_decrement_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.cd_hydration_remove),
                                tint = if (waterGlasses > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onIncrement()
                            },
                            enabled = waterGlasses < 24,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .testTag("hydration_increment_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_hydration_add),
                                tint = accentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

