package com.example.remote

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.UUID

/**
 * Full-featured per-popup manager & editor supporting:
 * - Built-in Donate + Tell Us popups + unlimited dynamically added custom popups
 * - Independent enable/disable, schedule windows, timing sliders (0 keyboard fields)
 * - Picture popup mode (optional image, optional text/buttons, image-only framing)
 * - Per-popup payment slots & unlimited external link buttons
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioPopupsPane(
    context: Context,
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onDismissStudio: () -> Unit
) {
    val allPopups = draft.allPopups()
    var selectedPopupId by remember { mutableStateOf("donate") }
    val selectedPopup = draft.findPopupById(selectedPopupId) ?: draft.donatePopup
    val isCustomSelected = selectedPopup.id != "donate" && selectedPopup.id != "tell_us"

    val updateSelectedPopup: (SinglePopupConfig) -> Unit = { updated ->
        when (updated.id) {
            "donate" -> onUpdateDraft(draft.copy(donatePopup = updated))
            "tell_us" -> onUpdateDraft(draft.copy(tellUsPopup = updated))
            else -> onUpdateDraft(
                draft.copy(
                    customPopups = draft.customPopups.map {
                        if (it.id == updated.id) updated else it
                    }
                )
            )
        }
    }

    StudioSectionCard(
        title = "Popups Library & Master Switch",
        subtitle = "Each popup runs with its own schedule, timers, accent, image, and payment slots"
    ) {
        StudioSwitchRow("Enable Timed Popups Globally", draft.featurePopupsEnabled) {
            onUpdateDraft(draft.copy(featurePopupsEnabled = it))
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            allPopups.forEach { popup ->
                val chipTitle = when (popup.id) {
                    "donate" -> "Donate"
                    "tell_us" -> "Need an App?"
                    else -> popup.title.ifBlank { "Custom Popup" }.take(18)
                }
                FilterChip(
                    selected = selectedPopup.id == popup.id,
                    onClick = { selectedPopupId = popup.id },
                    label = {
                        Text(
                            text = if (popup.enabled) "$chipTitle • ON" else "$chipTitle • OFF",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
        }

        OutlinedButton(
            onClick = {
                val newId = "custom_${UUID.randomUUID().toString().take(6)}"
                val newPopup = SinglePopupConfig(
                    id = newId,
                    enabled = true,
                    title = "Special Club Offer",
                    message = "Tap below to explore the latest announcement or special pass.",
                    accentHex = "#8B5CF6",
                    delaySeconds = 8,
                    closeUnlockSeconds = 3,
                    cooldownHours = 12,
                    maxImpressions = 50,
                    showWhatsApp = true
                )
                onUpdateDraft(draft.copy(customPopups = draft.customPopups + newPopup))
                selectedPopupId = newId
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Add New Custom Popup")
        }
    }

    StudioSectionCard(
        title = when (selectedPopup.id) {
            "donate" -> "Donate Popup Settings"
            "tell_us" -> "App Inquiry Popup Settings"
            else -> "Custom Popup Settings"
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BoxModifierRow(modifier = Modifier.weight(1f)) {
                StudioSwitchRow("Popup Enabled", selectedPopup.enabled) {
                    updateSelectedPopup(selectedPopup.copy(enabled = it))
                }
            }
            if (isCustomSelected) {
                IconButton(
                    onClick = {
                        onUpdateDraft(
                            draft.copy(customPopups = draft.customPopups.filterNot { it.id == selectedPopup.id })
                        )
                        selectedPopupId = "donate"
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete custom popup",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        OutlinedTextField(
            value = selectedPopup.title,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(title = it)) },
            label = { Text("Popup Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.message,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(message = it)) },
            label = { Text("Popup Message") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        AccentSwatchSelector(
            label = "Popup Accent Color",
            selectedHex = selectedPopup.accentHex,
            onHexChange = { updateSelectedPopup(selectedPopup.copy(accentHex = it)) }
        )

        ScheduleWindowSliders(
            title = "Popup Schedule Window",
            startMs = selectedPopup.scheduleStartMs,
            endMs = selectedPopup.scheduleEndMs,
            onScheduleChange = { startMs, endMs ->
                updateSelectedPopup(
                    selectedPopup.copy(
                        scheduleStartMs = startMs,
                        scheduleEndMs = endMs
                    )
                )
            }
        )
    }

    StudioSectionCard(
        title = "Timing & Impression Controls",
        subtitle = "Adjust every timing value with sliders and +/- steppers"
    ) {
        SliderWithStepper(
            label = "Show Delay",
            value = selectedPopup.delaySeconds,
            valueRange = 0..120,
            step = 1,
            valueSuffix = "s",
            onValueChange = { updateSelectedPopup(selectedPopup.copy(delaySeconds = it)) }
        )
        SliderWithStepper(
            label = "Close (X) Lock",
            value = selectedPopup.closeUnlockSeconds,
            valueRange = 0..30,
            step = 1,
            valueSuffix = "s",
            onValueChange = { updateSelectedPopup(selectedPopup.copy(closeUnlockSeconds = it)) }
        )
        SliderWithStepper(
            label = "Cooldown Between Views",
            value = selectedPopup.cooldownHours,
            valueRange = 0..720,
            step = 1,
            valueSuffix = "h",
            onValueChange = { updateSelectedPopup(selectedPopup.copy(cooldownHours = it)) }
        )
        SliderWithStepper(
            label = "Max Views Per Device (0 = Unlimited)",
            value = selectedPopup.maxImpressions,
            valueRange = 0..500,
            step = 5,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(maxImpressions = it)) }
        )
    }

    StudioSectionCard(
        title = "Picture Popup Mode",
        subtitle = "Preloaded on launch before popup appears; height adapts safely to image dimensions"
    ) {
        OutlinedTextField(
            value = selectedPopup.imageUrl,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(imageUrl = it)) },
            label = { Text("Popup Image URL (Optional)") },
            placeholder = { Text("https://.../poster.jpg") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (selectedPopup.imageUrl.isNotBlank()) {
            StudioSwitchRow("Show Text With Picture", selectedPopup.showTextWithImage) {
                updateSelectedPopup(selectedPopup.copy(showTextWithImage = it))
            }
            StudioSwitchRow("Picture Only (Hide Buttons & Links)", selectedPopup.imageOnlyNoButtons) {
                updateSelectedPopup(selectedPopup.copy(imageOnlyNoButtons = it))
            }
        }
    }

    StudioSectionCard(
        title = "Payment Slots & Action Links",
        subtitle = "Choose which payment cards or custom link buttons appear on this popup"
    ) {
        StudioSwitchRow("Show JazzCash Slot", selectedPopup.showJazzCash) {
            updateSelectedPopup(selectedPopup.copy(showJazzCash = it))
        }
        StudioSwitchRow("Show EasyPaisa Slot", selectedPopup.showEasyPaisa) {
            updateSelectedPopup(selectedPopup.copy(showEasyPaisa = it))
        }
        StudioSwitchRow("Show UPI Slot", selectedPopup.showUpi) {
            updateSelectedPopup(selectedPopup.copy(showUpi = it))
        }
        StudioSwitchRow("Show WhatsApp Direct Slot", selectedPopup.showWhatsApp) {
            updateSelectedPopup(selectedPopup.copy(showWhatsApp = it))
        }
        StudioSwitchRow("Show Creator Support Link", selectedPopup.showSupportLink) {
            updateSelectedPopup(selectedPopup.copy(showSupportLink = it))
        }

        OutlinedTextField(
            value = selectedPopup.primaryButtonLabel,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(primaryButtonLabel = it)) },
            label = { Text("Primary Button Label (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.primaryButtonUrl,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(primaryButtonUrl = it)) },
            label = { Text("Primary Button URL (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.secondaryButtonLabel,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(secondaryButtonLabel = it)) },
            label = { Text("Secondary Button Label (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.secondaryButtonUrl,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(secondaryButtonUrl = it)) },
            label = { Text("Secondary Button URL (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        DynamicLinkButtonsEditor(
            title = "Additional Popup Links (GitHub, Instagram, WhatsApp, URL)",
            links = selectedPopup.extraLinks,
            onUpdateLinks = { updateSelectedPopup(selectedPopup.copy(extraLinks = it)) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    DeveloperControlStore.setLocalPreview(draft)
                    DeveloperControlStore.triggerTestPopup(selectedPopup.id)
                    onDismissStudio()
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Preview Now", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    DeveloperControlStore.resetPopupCooldowns(context, selectedPopup.id)
                    updateSelectedPopup(selectedPopup.copy(campaignVersion = selectedPopup.campaignVersion + 1))
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors()
            ) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Reset Views")
            }
        }
    }
}

@Composable
private fun BoxModifierRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.Box(modifier = modifier) {
        content()
    }
}
