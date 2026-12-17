package com.example.features.nutrition

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.models.HealthyFoodItem
import com.example.remote.RemoteControlConfig
import com.example.remote.ScreenOverrideBanner
import com.example.ui.components.InfoCalloutBanner
import com.example.ui.components.InfoHintButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DailyGoalsScreen(
    viewModel: NutritionGoalsViewModel,
    remoteConfig: RemoteControlConfig = RemoteControlConfig(),
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    var showReminderDialog by remember { mutableStateOf(false) }
    var showTargetsDialog by remember { mutableStateOf(false) }
    var sectionsRevealed by remember { mutableStateOf(false) }
    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            sectionsRevealed = true
        }
    }

    val todayFormatted = remember {
        SimpleDateFormat("EEE, MMM d", Locale.US).format(Date())
    }

    if (state.isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPad = if (maxWidth < 360.dp) 14.dp else 18.dp
        val isCompactHeader = maxWidth < 340.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = horizontalPad, end = horizontalPad, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minimal Studio Top Header (clean title + live date subtitle + Reminders button)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.nutrition_daily_goals_title),
                            style = (if (isCompactHeader) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge)
                                .copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = todayFormatted,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InfoHintButton(
                            title = "Daily Goals",
                            details = "Tap any food or +/- to log servings. Your protein curve pins above foods once you log 3+ days. Tap Targets to adjust goals.",
                            testTag = "nutrition_info_button"
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            IconButton(
                                onClick = { showReminderDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("nutrition_reminders_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = stringResource(R.string.cd_nutrition_reminders),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = semantic.alertCoralContainer,
                        border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.alertCoral,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = viewModel::dismissError,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = semantic.alertCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (remoteConfig.nutritionOverride.resolvedText().isNotBlank() ||
                remoteConfig.nutritionOverride.resolvedImageUrl().isNotBlank()
            ) {
                item {
                    ScreenOverrideBanner(
                        override = remoteConfig.nutritionOverride,
                        title = "Coach Tip",
                        icon = Icons.Rounded.Restaurant,
                        accentColor = semantic.infoCyan,
                        containerColor = semantic.infoCyanContainer
                    )
                }
            }

            // 1. Unified 260° Dual Fuel Arc Hero
            item {
                StaggeredNutritionSection(visible = sectionsRevealed, delayMillis = 0) {
                    FuelArcHeroCard(
                        loggedProteinGrams = state.loggedProteinGrams,
                        proteinGoalGrams = state.proteinGoalGrams,
                        loggedCalories = state.loggedCalories,
                        takenCount = state.takenCount,
                        dailyFoodTarget = state.dailyFoodTarget,
                        onAdjustTargetsClick = { showTargetsDialog = true }
                    )
                }
            }

            // 2. Daily Hydration Liquid-Surface Tap Tracker
            item {
                StaggeredNutritionSection(visible = sectionsRevealed, delayMillis = 55) {
                    HydrationTrackerCard(
                        waterGlasses = state.waterGlasses,
                        waterGoalGlasses = state.waterGoalGlasses,
                        waterLitersFormatted = state.waterLitersFormatted,
                        onIncrement = viewModel::incrementWater,
                        onDecrement = viewModel::decrementWater
                    )
                }
            }

            // 3. Adaptive Trend Placement: Top if >= 3 food-logged days
            if (state.showGraphAboveFoods) {
                item(key = "trend_card_top") {
                    StaggeredNutritionSection(visible = sectionsRevealed, delayMillis = 110) {
                        SmoothProteinTrendCard(
                            selectedPeriod = state.selectedPeriod,
                            chartPoints = state.chartPoints,
                            selectedPointIndex = state.selectedChartIndex,
                            loggedProteinGrams = state.loggedProteinGrams,
                            proteinGoalGrams = state.proteinGoalGrams,
                            loggedFoodDaysCount = state.loggedFoodDaysCount,
                            isPromotedTopPosition = true,
                            onSelectPeriod = viewModel::selectChartPeriod,
                            onSelectPoint = viewModel::selectChartPoint
                        )
                    }
                }
            }

            // 4. Today's Foods Checklist
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = stringResource(R.string.nutrition_todays_foods),
                        modifier = Modifier.weight(1f)
                    )
                    if (state.takenCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = semantic.activeGreenContainer
                        ) {
                            Text(
                                text = "${state.takenCount} active",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = semantic.activeGreen,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            itemsIndexed(state.foods, key = { _, food -> food.id }) { index, food ->
                StaggeredNutritionSection(
                    visible = sectionsRevealed,
                    delayMillis = 120 + (index.coerceAtMost(6) * 28)
                ) {
                    HealthyFoodRowCard(
                        food = food,
                        onIncrementServing = { viewModel.incrementServing(food.id) },
                        onDecrementServing = { viewModel.decrementServing(food.id) }
                    )
                }
            }

            // 5. Adaptive Trend Placement: Bottom if < 3 food-logged days
            if (!state.showGraphAboveFoods) {
                item(key = "trend_card_bottom") {
                    StaggeredNutritionSection(visible = sectionsRevealed, delayMillis = 220) {
                        SmoothProteinTrendCard(
                            selectedPeriod = state.selectedPeriod,
                            chartPoints = state.chartPoints,
                            selectedPointIndex = state.selectedChartIndex,
                            loggedProteinGrams = state.loggedProteinGrams,
                            proteinGoalGrams = state.proteinGoalGrams,
                            loggedFoodDaysCount = state.loggedFoodDaysCount,
                            isPromotedTopPosition = false,
                            onSelectPeriod = viewModel::selectChartPeriod,
                            onSelectPoint = viewModel::selectChartPoint
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showTargetsDialog) {
        AdjustNutritionTargetsDialog(
            proteinGoalGrams = state.proteinGoalGrams,
            dailyFoodTarget = state.dailyFoodTarget,
            waterGoalGlasses = state.waterGoalGlasses,
            isSaving = state.isSavingTargets,
            onSave = { protein, meals, water ->
                viewModel.updateNutritionTargets(protein, meals, water) {
                    showTargetsDialog = false
                }
            },
            onDismiss = { showTargetsDialog = false }
        )
    }

    if (showReminderDialog) {
        StyledNutritionRemindersDialog(
            settings = state.reminderSettings,
            onDismiss = { showReminderDialog = false },
            onSave = { updated ->
                viewModel.updateReminderSettings(updated)
                showReminderDialog = false
            }
        )
    }
}

@Composable
private fun HealthyFoodRowCard(
    food: HealthyFoodItem,
    onIncrementServing: () -> Unit,
    onDecrementServing: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val active = food.servingsCount > 0

    var popTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(food.servingsCount) {
        if (food.servingsCount > 0) {
            popTrigger = true
            delay(130L)
            popTrigger = false
        }
    }
    val pillScale by animateFloatAsState(
        targetValue = if (popTrigger) 1.05f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "food_pill_pop_${food.id}"
    )

    val borderColor by animateColorAsState(
        targetValue = if (active) semantic.activeGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(durationMillis = 260),
        label = "food_border_${food.id}"
    )
    val cardColor by animateColorAsState(
        targetValue = if (active) {
            semantic.activeGreenContainer.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(durationMillis = 260),
        label = "food_bg_${food.id}"
    )

    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(
                enabled = !active,
                role = Role.Button,
                onClickLabel = "Log 1 serving of ${food.name}",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onIncrementServing()
                }
            )
            .testTag("food_card_${food.id}"),
        shape = shape,
        color = cardColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (active) semantic.activeGreenContainer else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconForFood(food.iconKey),
                        contentDescription = food.name,
                        tint = if (active) semantic.activeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = food.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (active) {
                    Surface(
                        shape = CircleShape,
                        color = semantic.activeGreenContainer,
                        modifier = Modifier.scale(pillScale)
                    ) {
                        Text(
                            text = "${food.servingsCount} srv • ${food.servingsCount * food.proteinGrams}g • ${food.servingsCount * food.calories} kcal",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = semantic.activeGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = "${food.servingDescription} • ${food.proteinGrams}g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Crisp Single Servings Stepper with full 48dp accessible touch bounds
            Surface(
                shape = CircleShape,
                color = if (active) semantic.activeGreenContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(
                    1.dp,
                    if (active) semantic.activeGreen.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.scale(pillScale)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDecrementServing()
                        },
                        enabled = food.servingsCount > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("food_dec_${food.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease ${food.name}",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "${food.servingsCount}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (active) semantic.activeGreen else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 2.dp),
                        maxLines = 1,
                        softWrap = false
                    )
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrementServing()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("food_inc_${food.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add ${food.name}",
                            tint = if (active) semantic.activeGreen else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StaggeredNutritionSection(
    visible: Boolean,
    delayMillis: Int,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = tween(
                durationMillis = 250,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing
            )
        ) + slideInVertically(
            animationSpec = tween(
                durationMillis = 270,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing
            ),
            initialOffsetY = { it / 10 }
        )
    ) {
        content()
    }
}

private fun iconForFood(key: String): ImageVector = when (key) {
    "eggs" -> Icons.Rounded.Egg
    "chicken", "fish" -> Icons.Rounded.SetMeal
    "milk", "yogurt", "shake" -> Icons.Rounded.LocalDrink
    "almonds", "oats" -> Icons.Rounded.Grain
    "fruits" -> Icons.Rounded.Spa
    "vegetables" -> Icons.Rounded.Eco
    else -> Icons.Rounded.Restaurant
}
