package com.example.features.nutrition

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.models.DataSourceType
import com.example.models.NutritionChartPeriod
import com.example.models.NutritionChartPoint
import com.example.ui.components.InfoHintButton
import com.example.ui.theme.LocalGymSemanticColors
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmoothProteinTrendCard(
    selectedPeriod: NutritionChartPeriod,
    chartPoints: List<NutritionChartPoint>,
    selectedPointIndex: Int?,
    loggedProteinGrams: Int,
    proteinGoalGrams: Int,
    loggedFoodDaysCount: Int,
    isPromotedTopPosition: Boolean,
    onSelectPeriod: (NutritionChartPeriod) -> Unit,
    onSelectPoint: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current

    val trackedPoints = chartPoints.filter { it.source != DataSourceType.MISSING && it.proteinGrams > 0 }
    val avgGrams = if (trackedPoints.isNotEmpty()) {
        trackedPoints.sumOf { it.proteinGrams } / trackedPoints.size
    } else 0

    val summaryPillText = when (selectedPeriod) {
        NutritionChartPeriod.DAILY -> "${loggedProteinGrams}g today"
        NutritionChartPeriod.WEEKLY -> if (avgGrams > 0) "${avgGrams}g avg" else "Goal ${proteinGoalGrams}g"
        NutritionChartPeriod.MONTHLY -> if (avgGrams > 0) "${avgGrams}g avg" else "Goal ${proteinGoalGrams}g"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nutrition_trend_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Protein Trend",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    InfoHintButton(
                        title = "Protein Trend",
                        details = "$loggedFoodDaysCount of 3 food days logged. Promotes above foods automatically after 3 logged days. Tap or drag any point to inspect.",
                        testTag = "nutrition_trend_info_button"
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = summaryPillText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NutritionChartPeriod.entries.forEach { period ->
                    val selected = selectedPeriod == period
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPeriod(period)
                        },
                        modifier = Modifier.testTag("chart_period_${period.name.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        label = {
                            Text(
                                text = period.label,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }

            Crossfade(
                targetState = selectedPeriod to chartPoints,
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
                label = "trend_period_crossfade"
            ) { (periodKey, points) ->
                SmoothBezierAreaChart(
                    periodKey = periodKey,
                    points = points,
                    proteinGoalGrams = proteinGoalGrams,
                    selectedPointIndex = selectedPointIndex,
                    curveColor = semantic.activeGreen,
                    goalColor = semantic.warningAmber,
                    onSelectPoint = onSelectPoint
                )
            }
        }
    }
}

@Composable
private fun SmoothBezierAreaChart(
    periodKey: NutritionChartPeriod,
    points: List<NutritionChartPoint>,
    proteinGoalGrams: Int,
    selectedPointIndex: Int?,
    curveColor: Color,
    goalColor: Color,
    onSelectPoint: (Int?) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val allMissing = points.isEmpty() || points.all { it.source == DataSourceType.MISSING || it.proteinGrams <= 0 }
    val activeIdx = selectedPointIndex?.takeIf { it in points.indices }
    val latestLoggedIdx = remember(points) {
        points.indexOfLast { it.source != DataSourceType.MISSING && it.proteinGrams > 0 }
            .takeIf { it >= 0 }
    }

    var revealTrigger by remember(periodKey, points) { mutableStateOf(false) }
    LaunchedEffect(periodKey, points) { revealTrigger = true }

    val revealProgress by animateFloatAsState(
        targetValue = if (revealTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "bezier_curve_reveal"
    )

    val maxVal = (points.maxOfOrNull { maxOf(it.proteinGrams, it.goalGrams, proteinGoalGrams) } ?: proteinGoalGrams)
        .coerceAtLeast(40)

    val surfaceColor = MaterialTheme.colorScheme.surface
    val mutedDotColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val baselineColor = MaterialTheme.colorScheme.outlineVariant
    val density = LocalDensity.current
    val sidePadDp = 18.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        if (allMissing) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Text(
                    text = "Log a food below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val containerWidthPx = with(density) { maxWidth.toPx() }
            var tooltipWidthPx by remember { mutableIntStateOf(0) }
            val chartHeightDp = if (allMissing) 102.dp else 158.dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeightDp)
            ) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .pointerInput(points, selectedPointIndex) {
                            if (points.isEmpty()) return@pointerInput
                            val sidePad = sidePadDp.toPx()
                            val usableW = (size.width - sidePad * 2f).coerceAtLeast(1f)
                            fun nearestIndexForX(x: Float): Int {
                                if (points.size == 1) return 0
                                var bestIdx = 0
                                var bestDist = Float.MAX_VALUE
                                for (idx in points.indices) {
                                    val px = sidePad + usableW * (idx.toFloat() / (points.size - 1))
                                    val dist = abs(x - px)
                                    if (dist < bestDist) {
                                        bestDist = dist
                                        bestIdx = idx
                                    }
                                }
                                return bestIdx
                            }
                            detectTapGestures { offset ->
                                val tapped = nearestIndexForX(offset.x)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectPoint(if (selectedPointIndex == tapped) null else tapped)
                            }
                        }
                        .pointerInput(points) {
                            if (points.isEmpty()) return@pointerInput
                            val sidePad = sidePadDp.toPx()
                            val usableW = (size.width - sidePad * 2f).coerceAtLeast(1f)
                            fun nearestIndexForX(x: Float): Int {
                                if (points.size == 1) return 0
                                var bestIdx = 0
                                var bestDist = Float.MAX_VALUE
                                for (idx in points.indices) {
                                    val px = sidePad + usableW * (idx.toFloat() / (points.size - 1))
                                    val dist = abs(x - px)
                                    if (dist < bestDist) {
                                        bestDist = dist
                                        bestIdx = idx
                                    }
                                }
                                return bestIdx
                            }
                            var lastEmittedIdx = -1
                            detectHorizontalDragGestures(
                                onDragEnd = { lastEmittedIdx = -1 },
                                onDragCancel = { lastEmittedIdx = -1 }
                            ) { change, _ ->
                                change.consume()
                                val idx = nearestIndexForX(change.position.x)
                                if (idx != lastEmittedIdx) {
                                    lastEmittedIdx = idx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectPoint(idx)
                                }
                            }
                        }
                        .testTag("nutrition_curve_canvas")
                ) {
                    val sidePad = sidePadDp.toPx()
                    val topPad = 38.dp.toPx()
                    val bottomPad = 12.dp.toPx()
                    val usableW = (size.width - sidePad * 2f).coerceAtLeast(1f)
                    val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val baselineY = topPad + usableH

                    // Dashed target goal line
                    val goalRatio = (proteinGoalGrams.toFloat() / maxVal).coerceIn(0.08f, 0.96f)
                    val goalY = baselineY - usableH * goalRatio
                    drawLine(
                        color = goalColor.copy(alpha = 0.65f),
                        start = Offset(sidePad, goalY),
                        end = Offset(size.width - sidePad, goalY),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    // Calm baseline rail
                    drawLine(
                        color = baselineColor.copy(alpha = 0.7f),
                        start = Offset(sidePad, baselineY),
                        end = Offset(size.width - sidePad, baselineY),
                        strokeWidth = 1.dp.toPx()
                    )

                    if (points.isEmpty()) return@Canvas

                    val coords = points.mapIndexed { idx, pt ->
                        val x = if (points.size == 1) sidePad + usableW / 2f
                        else sidePad + usableW * (idx.toFloat() / (points.size - 1))
                        val ratio = if (pt.source == DataSourceType.MISSING || pt.proteinGrams <= 0) 0f
                        else (pt.proteinGrams.toFloat() / maxVal).coerceIn(0.04f, 1f)
                        Offset(x, baselineY - usableH * ratio)
                    }

                    // Build smooth cubic Bezier curve & fill area
                    val curvePath = Path()
                    val areaPath = Path()
                    if (coords.size == 1) {
                        val pt = coords.first()
                        curvePath.moveTo(pt.x, pt.y)
                        areaPath.moveTo(pt.x, baselineY)
                        areaPath.lineTo(pt.x, pt.y)
                        areaPath.lineTo(pt.x, baselineY)
                        areaPath.close()
                    } else {
                        curvePath.moveTo(coords.first().x, coords.first().y)
                        areaPath.moveTo(coords.first().x, baselineY)
                        areaPath.lineTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val midX = (p0.x + p1.x) / 2f
                            curvePath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            areaPath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                        areaPath.lineTo(coords.last().x, baselineY)
                        areaPath.close()
                    }

                    if (!allMissing) {
                        clipRect(right = size.width * revealProgress) {
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        curveColor.copy(alpha = 0.28f),
                                        curveColor.copy(alpha = 0.02f)
                                    ),
                                    startY = topPad,
                                    endY = baselineY
                                )
                            )
                            drawPath(
                                path = curvePath,
                                color = curveColor,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Vertical crosshair for selected point
                    activeIdx?.let { idx ->
                        val selectedCoord = coords[idx]
                        drawLine(
                            color = curveColor.copy(alpha = 0.45f),
                            start = Offset(selectedCoord.x, topPad - 4.dp.toPx()),
                            end = Offset(selectedCoord.x, baselineY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }

                    // Nodes (active dots along curve, subtle baseline dots for unlogged days)
                    points.forEachIndexed { idx, pt ->
                        val pos = coords[idx]
                        val isMissing = pt.source == DataSourceType.MISSING || pt.proteinGrams <= 0
                        val isSelected = activeIdx == idx
                        val isLatestAnchor = activeIdx == null && latestLoggedIdx == idx
                        if (isMissing) {
                            drawCircle(
                                color = surfaceColor,
                                radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                                center = Offset(pos.x, baselineY)
                            )
                            drawCircle(
                                color = if (isSelected) curveColor else mutedDotColor,
                                radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                                center = Offset(pos.x, baselineY),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        } else {
                            if (isSelected || isLatestAnchor) {
                                drawCircle(
                                    color = curveColor.copy(alpha = if (isSelected) 0.26f else 0.16f),
                                    radius = if (isSelected) 10.5.dp.toPx() else 8.dp.toPx(),
                                    center = pos
                                )
                            }
                            drawCircle(
                                color = curveColor,
                                radius = if (isSelected) 5.5.dp.toPx() else 4.dp.toPx(),
                                center = pos
                            )
                            drawCircle(
                                color = surfaceColor,
                                radius = if (isSelected) 2.5.dp.toPx() else 1.8.dp.toPx(),
                                center = pos
                            )
                        }
                    }
                }

                // Goal pill fades cleanly out while inspecting so it never collides with tooltip
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeIdx == null,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(140)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 6.dp, top = 2.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = goalColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, goalColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${proteinGoalGrams}g goal",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = goalColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                // Floating Tap-to-Inspect Tooltip strictly clamped inside container bounds
                if (activeIdx != null && points.isNotEmpty()) {
                    val point = points[activeIdx]
                    val pct = ((point.proteinGrams.toFloat() / proteinGoalGrams.coerceAtLeast(1)) * 100f)
                        .roundToInt()
                    val tooltipText = if (point.proteinGrams <= 0 || point.source == DataSourceType.MISSING) {
                        "${point.detailLabel} • No food logged"
                    } else {
                        "${point.detailLabel} • ${point.proteinGrams}g ($pct%)"
                    }

                    val sidePadPx = with(density) { sidePadDp.toPx() }
                    val edgeMarginPx = with(density) { 4.dp.toPx() }
                    val usableWPx = (containerWidthPx - sidePadPx * 2f).coerceAtLeast(1f)
                    val nodeX = if (points.size == 1) sidePadPx + usableWPx / 2f
                    else sidePadPx + usableWPx * (activeIdx.toFloat() / (points.size - 1))

                    val desiredX = nodeX - (tooltipWidthPx / 2f)
                    val maxOffsetX = (containerWidthPx - tooltipWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                    val clampedX = desiredX.coerceIn(edgeMarginPx, maxOffsetX).roundToInt()

                    Surface(
                        modifier = Modifier
                            .offset { IntOffset(x = clampedX, y = 0) }
                            .widthIn(max = 250.dp)
                            .onSizeChanged { tooltipWidthPx = it.width }
                            .testTag("chart_inspect_tooltip"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.inverseSurface,
                        shadowElevation = 3.dp
                    ) {
                        Text(
                            text = tooltipText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Node-aligned X-axis labels positioned directly beneath each Canvas node
        if (points.isNotEmpty()) {
            val sidePadPx = with(density) { sidePadDp.roundToPx() }
            Layout(
                modifier = Modifier.fillMaxWidth(),
                content = {
                    points.forEachIndexed { idx, point ->
                        val isSelected = activeIdx == idx
                        Text(
                            text = point.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) curveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            ) { measurables, constraints ->
                val placeables = measurables.map {
                    it.measure(constraints.copy(minWidth = 0, minHeight = 0))
                }
                val width = constraints.maxWidth
                val height = placeables.maxOfOrNull { it.height } ?: 0
                val usableW = (width - sidePadPx * 2).coerceAtLeast(1)
                layout(width, height) {
                    placeables.forEachIndexed { idx, placeable ->
                        val nodeX = if (placeables.size == 1) {
                            sidePadPx + usableW / 2
                        } else {
                            sidePadPx + (usableW * (idx.toFloat() / (placeables.size - 1))).roundToInt()
                        }
                        val x = (nodeX - placeable.width / 2)
                            .coerceIn(0, (width - placeable.width).coerceAtLeast(0))
                        placeable.placeRelative(x = x, y = 0)
                    }
                }
            }
        }
    }
}

