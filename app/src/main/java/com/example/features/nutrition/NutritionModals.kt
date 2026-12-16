package com.example.features.nutrition

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.models.NutritionGoalPreset
import com.example.models.NutritionReminderSettings
import com.example.services.SmartReminderEvaluator
import com.example.ui.components.StudioModalSurface
import com.example.ui.theme.LocalGymSemanticColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdjustNutritionTargetsDialog(
    proteinGoalGrams: Int,
    dailyFoodTarget: Int,
    waterGoalGlasses: Int,
    isSaving: Boolean,
    onSave: (proteinGoalGrams: Int, dailyFoodTarget: Int, waterGoalGlasses: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var draftProtein by remember(proteinGoalGrams) { mutableIntStateOf(proteinGoalGrams.coerceIn(60, 260)) }
    var draftMeals by remember(dailyFoodTarget) { mutableIntStateOf(dailyFoodTarget.coerceIn(2, 8)) }
    var draftWater by remember(waterGoalGlasses) { mutableIntStateOf(waterGoalGlasses.coerceIn(4, 14)) }

    val waterLiters = draftWater * 0.25
    val waterLitersLabel = if (waterLiters % 1.0 == 0.0) "${waterLiters.toInt()}.0 L"
    else String.format(java.util.Locale.US, "%.2f L", waterLiters).replace("0 L", " L")

    StudioModalSurface(
        title = stringResource(R.string.nutrition_targets_modal_title),
        subtitle = stringResource(R.string.nutrition_targets_modal_subtitle),
        icon = Icons.Rounded.Tune,
        accentColor = MaterialTheme.colorScheme.primary,
        onDismiss = { if (!isSaving) onDismiss() },
        testTag = "nutrition_targets_dialog"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 430.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${draftProtein}g protein • $draftMeals meals • $draftWater cups ($waterLitersLabel)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }

            Text(
                text = "Quick Presets",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NutritionGoalPreset.entries.forEach { preset ->
                    val isMatched = draftProtein == preset.proteinGoalGrams &&
                        draftMeals == preset.dailyFoodTarget &&
                        draftWater == preset.waterGoalGlasses
                    FilterChip(
                        selected = isMatched,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            draftProtein = preset.proteinGoalGrams
                            draftMeals = preset.dailyFoodTarget
                            draftWater = preset.waterGoalGlasses
                        },
                        modifier = Modifier.testTag("target_preset_${preset.name.lowercase()}"),
                        label = { Text(preset.label, maxLines = 1, softWrap = false) }
                    )
                }
            }

            TargetSliderStepperCard(
                title = "Daily Protein Goal",
                valueLabel = "${draftProtein}g",
                value = draftProtein,
                range = 60..260,
                step = 5,
                testTagPrefix = "target_protein",
                onValueChange = { draftProtein = it }
            )

            TargetSliderStepperCard(
                title = "Daily Meals Target",
                valueLabel = "$draftMeals meals",
                value = draftMeals,
                range = 2..8,
                step = 1,
                testTagPrefix = "target_meals",
                onValueChange = { draftMeals = it }
            )

            TargetSliderStepperCard(
                title = "Hydration Goal",
                valueLabel = "$draftWater cups • $waterLitersLabel",
                value = draftWater,
                range = 4..14,
                step = 1,
                testTagPrefix = "target_water",
                onValueChange = { draftWater = it }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("targets_cancel_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text("Cancel")
            }

            Button(
                onClick = { onSave(draftProtein, draftMeals, draftWater) },
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 48.dp)
                    .testTag("targets_save_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Save Targets", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TargetSliderStepperCard(
    title: String,
    valueLabel: String,
    value: Int,
    range: IntRange,
    step: Int,
    testTagPrefix: String,
    onValueChange: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange((value - step).coerceIn(range))
                        },
                        enabled = value > range.first,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("${testTagPrefix}_dec")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease $title",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Slider(
                    value = value.toFloat(),
                    onValueChange = { raw ->
                        val snapped = (((raw - range.first) / step).roundToInt() * step + range.first)
                            .coerceIn(range)
                        if (snapped != value) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange(snapped)
                        }
                    },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${testTagPrefix}_slider")
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onValueChange((value + step).coerceIn(range))
                        },
                        enabled = value < range.last,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("${testTagPrefix}_inc")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increase $title",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyledNutritionRemindersDialog(
    settings: NutritionReminderSettings,
    onDismiss: () -> Unit,
    onSave: (NutritionReminderSettings) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current
    var draft by remember(settings) { mutableStateOf(settings) }

    StudioModalSurface(
        title = stringResource(R.string.nutrition_reminders_modal_title),
        subtitle = stringResource(R.string.nutrition_reminders_modal_subtitle),
        icon = Icons.Rounded.Alarm,
        accentColor = semantic.infoCyan,
        onDismiss = onDismiss,
        testTag = "nutrition_reminders_dialog"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 390.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NutritionReminderRow(
                title = "Morning Fuel",
                timeLabel = draft.morningTime,
                checked = draft.morningFuelEnabled,
                testTag = "reminder_morning_switch",
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    draft = draft.copy(morningFuelEnabled = it)
                }
            )
            NutritionReminderRow(
                title = "Post-Workout Protein",
                timeLabel = draft.postWorkoutTime,
                checked = draft.postWorkoutProteinEnabled,
                testTag = "reminder_post_workout_switch",
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    draft = draft.copy(postWorkoutProteinEnabled = it)
                }
            )
            NutritionReminderRow(
                title = "Evening Check-In",
                timeLabel = draft.eveningTime,
                checked = draft.eveningCheckInEnabled,
                testTag = "reminder_evening_switch",
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    draft = draft.copy(eveningCheckInEnabled = it)
                }
            )
            NutritionReminderRow(
                title = stringResource(R.string.reminders_hydration_nudges),
                timeLabel = "Every 3h (11 AM - 7 PM) if behind goal",
                checked = draft.hydrationNudgeEnabled,
                testTag = "reminder_hydration_nudge_switch",
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    draft = draft.copy(hydrationNudgeEnabled = it)
                }
            )
            NutritionReminderRow(
                title = stringResource(R.string.reminders_streak_at_risk),
                timeLabel = "8 PM - 10 PM when 2+ day streak is unlogged",
                checked = draft.streakAtRiskAlertEnabled,
                testTag = "reminder_streak_at_risk_switch",
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    draft = draft.copy(streakAtRiskAlertEnabled = it)
                }
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_workout_window),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = SmartReminderEvaluator.formatHourLabel(draft.workoutReminderHour),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SmartReminderEvaluator.presetWorkoutHours.forEach { hour ->
                            FilterChip(
                                selected = draft.workoutReminderHour == hour,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    draft = draft.copy(workoutReminderHour = hour)
                                },
                                modifier = Modifier.testTag("reminder_workout_hour_$hour"),
                                label = {
                                    Text(
                                        text = SmartReminderEvaluator.formatHourLabel(hour),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("reminders_cancel_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSave(draft)
                },
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 48.dp)
                    .testTag("reminders_save_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun NutritionReminderRow(
    title: String,
    timeLabel: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
