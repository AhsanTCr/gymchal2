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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.UUID

/**
 * Full-featured per-popup manager & editor supporting:
 * - Built-in Donate + Tell Us popups + unlimited dynamically added custom popups
 * - Quick navigation to Upgrade to Pro (2-part), Receipt Follow-Up, and What's New Spotlight popups
 * - Header/eyebrow, buttons, WhatsApp prefill, outside-tap dismiss, picture popup, timers & schedule
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioPopupsPane(
    context: Context,
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onOpenProStudio: () -> Unit = {},
    onOpenWhatsNewStudio: () -> Unit = {}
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
        title = "Special App Popups & Flows",
        subtitle = "Edit and live-preview the 2-part Upgrade popup, Receipt follow-up, and What's New sheet"
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onOpenProStudio,
                modifier = Modifier.testTag("dev_studio_jump_pro_popups")
            ) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Edit Upgrade Popup (2-Part)")
            }
            OutlinedButton(
                onClick = {
                    DeveloperControlStore.setLocalPreview(draft)
                    DeveloperControlStore.openPaymentProofPreview()
                },
                modifier = Modifier.testTag("dev_studio_preview_receipt_from_popups")
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Preview Receipt Popup")
            }
            OutlinedButton(
                onClick = onOpenWhatsNewStudio,
                modifier = Modifier.testTag("dev_studio_jump_whats_new")
            ) {
                Icon(Icons.Rounded.NewReleases, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("What's New Sheet")
            }
        }
    }

    StudioSectionCard(
        title = "Timed & Donate Popups Library",
        subtitle = "Donate also syncs with Profile's Donate modal; each popup has independent timers, images & buttons"
    ) {
        StudioSwitchRow("Timed Popups", draft.featurePopupsEnabled) {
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                modifier = Modifier
                    .weight(1f)
                    .testTag("dev_studio_add_popup_button")
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Add Popup")
            }
            OutlinedButton(
                onClick = {
                    val copyId = "custom_${UUID.randomUUID().toString().take(6)}"
                    val cloned = selectedPopup.copy(
                        id = copyId,
                        title = "${selectedPopup.title.ifBlank { "Popup" }} (Copy)",
                        campaignVersion = 1
                    )
                    onUpdateDraft(draft.copy(customPopups = draft.customPopups + cloned))
                    selectedPopupId = copyId
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dev_studio_duplicate_popup_button")
            ) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Duplicate")
            }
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

        StudioSwitchRow("Show Header Icon & Eyebrow", selectedPopup.showHeaderRow) {
            updateSelectedPopup(selectedPopup.copy(showHeaderRow = it))
        }
        if (selectedPopup.showHeaderRow) {
            OutlinedTextField(
                value = selectedPopup.eyebrowLabel,
                onValueChange = { updateSelectedPopup(selectedPopup.copy(eyebrowLabel = it)) },
                label = { Text("Header Eyebrow (blank = Creator • Handle, NONE = hide)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = selectedPopup.title,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(title = it)) },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.message,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(message = it)) },
            label = { Text("Message") },
            minLines = 2,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )

        AccentSwatchSelector(
            label = "Accent",
            selectedHex = selectedPopup.accentHex,
            onHexChange = { updateSelectedPopup(selectedPopup.copy(accentHex = it)) }
        )

        ScheduleWindowSliders(
            title = "Schedule",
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
        title = "Timing & Dismiss Behavior",
        subtitle = "Adjust show delay, close countdown, cooldown, and outside tap closing"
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
            label = "Cooldown",
            value = selectedPopup.cooldownHours,
            valueRange = 0..720,
            step = 1,
            valueSuffix = "h",
            onValueChange = { updateSelectedPopup(selectedPopup.copy(cooldownHours = it)) }
        )
        SliderWithStepper(
            label = "Max Views (0 = ∞)",
            value = selectedPopup.maxImpressions,
            valueRange = 0..500,
            step = 5,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(maxImpressions = it)) }
        )
        StudioSwitchRow("Allow Tap Outside to Close (after X unlocks)", selectedPopup.dismissOnOutsideTap) {
            updateSelectedPopup(selectedPopup.copy(dismissOnOutsideTap = it))
        }
    }

    StudioSectionCard(
        title = "Picture Popup",
        subtitle = "Preloaded on launch before popup appears; height adapts safely to image dimensions"
    ) {
        OutlinedTextField(
            value = selectedPopup.imageUrl,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(imageUrl = it)) },
            label = { Text("Image URL") },
            placeholder = { Text("https://.../poster.jpg") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (selectedPopup.imageUrl.isNotBlank()) {
            StudioSwitchRow("Show Text With Picture", selectedPopup.showTextWithImage) {
                updateSelectedPopup(selectedPopup.copy(showTextWithImage = it))
            }
            StudioSwitchRow("Picture Only", selectedPopup.imageOnlyNoButtons) {
                updateSelectedPopup(selectedPopup.copy(imageOnlyNoButtons = it))
            }
        }
    }

    StudioSectionCard(
        title = "Payment Slots, Buttons & Links",
        subtitle = "Full control over payment rows, action buttons, WhatsApp prefill, and dismiss text"
    ) {
        StudioSwitchRow("JazzCash", selectedPopup.showJazzCash) {
            updateSelectedPopup(selectedPopup.copy(showJazzCash = it))
        }
        StudioSwitchRow("EasyPaisa", selectedPopup.showEasyPaisa) {
            updateSelectedPopup(selectedPopup.copy(showEasyPaisa = it))
        }
        StudioSwitchRow("UPI", selectedPopup.showUpi) {
            updateSelectedPopup(selectedPopup.copy(showUpi = it))
        }
        StudioSwitchRow("WhatsApp", selectedPopup.showWhatsApp) {
            updateSelectedPopup(selectedPopup.copy(showWhatsApp = it))
        }
        StudioSwitchRow("Support Link", selectedPopup.showSupportLink) {
            updateSelectedPopup(selectedPopup.copy(showSupportLink = it))
        }

        OutlinedTextField(
            value = selectedPopup.whatsAppPrefillMessage,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(whatsAppPrefillMessage = it)) },
            label = { Text("WhatsApp Prefill Message (Optional)") },
            minLines = 1,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.primaryButtonLabel,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(primaryButtonLabel = it)) },
            label = { Text("Primary Button") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.primaryButtonUrl,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(primaryButtonUrl = it)) },
            label = { Text("Primary URL (blank = Support Link / WhatsApp)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.secondaryButtonLabel,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(secondaryButtonLabel = it)) },
            label = { Text("Secondary Button") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.secondaryButtonUrl,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(secondaryButtonUrl = it)) },
            label = { Text("Secondary URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = selectedPopup.dismissButtonLabel,
            onValueChange = { updateSelectedPopup(selectedPopup.copy(dismissButtonLabel = it)) },
            label = { Text("Bottom Dismiss Text Button (Optional, e.g. Not Now)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        DynamicLinkButtonsEditor(
            title = "Extra Links",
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
                    DeveloperControlStore.triggerTestPopup(selectedPopup.id, fromStudio = true)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dev_studio_preview_popup_button")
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
