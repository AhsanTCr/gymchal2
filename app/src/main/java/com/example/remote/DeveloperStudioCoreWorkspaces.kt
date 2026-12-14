package com.example.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioOverlaysPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    val fullLock = draft.fullLockConfig
    val blurred = draft.blurredConstructionConfig

    StudioSectionCard(
        title = "Full-Screen Lock Overlay",
        subtitle = "Independent ON/OFF switch, schedule, theme color, WhatsApp CTA, and custom links"
    ) {
        StudioSwitchRow("Enable Full-Screen Lock", fullLock.enabled) {
            onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(enabled = it)))
        }
        OutlinedTextField(
            value = fullLock.title,
            onValueChange = { onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(title = it))) },
            label = { Text("Lock Screen Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = fullLock.message,
            onValueChange = { onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(message = it))) },
            label = { Text("Lock Screen Message") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        AccentSwatchSelector(
            label = "Full-Lock Accent Color",
            selectedHex = fullLock.accentHex,
            onHexChange = { onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(accentHex = it))) }
        )
        ScheduleWindowSliders(
            title = "Full-Lock Schedule",
            startMs = fullLock.scheduleStartMs,
            endMs = fullLock.scheduleEndMs,
            onScheduleChange = { s, e ->
                onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(scheduleStartMs = s, scheduleEndMs = e)))
            }
        )
        StudioSwitchRow("Show WhatsApp Button", fullLock.showWhatsAppButton) {
            onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(showWhatsAppButton = it)))
        }
        if (fullLock.showWhatsAppButton) {
            OutlinedTextField(
                value = fullLock.whatsAppLabel,
                onValueChange = { onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(whatsAppLabel = it))) },
                label = { Text("WhatsApp Button Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        DynamicLinkButtonsEditor(
            title = "Full-Lock Link Buttons",
            links = fullLock.links,
            onUpdateLinks = { next ->
                onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(links = next)))
            }
        )
    }

    StudioSectionCard(
        title = "Blurred Construction (Selected Screens)",
        subtitle = "Covers ONLY selected screens below while unselected screens remain usable"
    ) {
        StudioSwitchRow("Enable Blurred Construction", blurred.enabled) {
            onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(enabled = it)))
        }
        Text(
            text = "Target Screens (${draft.blurredConstructionScreens.size} selected)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OverlayTargetScreen.entries.forEach { screen ->
                val isSelected = draft.blurredConstructionScreens.any { it.equals(screen.id, ignoreCase = true) }
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        val next = if (isSelected) {
                            draft.blurredConstructionScreens.filterNot { it.equals(screen.id, ignoreCase = true) }
                        } else {
                            (draft.blurredConstructionScreens + screen.id).distinct()
                        }
                        onUpdateDraft(draft.copy(blurredConstructionScreens = next))
                    },
                    label = { Text(screen.label) }
                )
            }
        }
        OutlinedTextField(
            value = blurred.title,
            onValueChange = { onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(title = it))) },
            label = { Text("Construction Overlay Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = blurred.message,
            onValueChange = { onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(message = it))) },
            label = { Text("Construction Overlay Message") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        AccentSwatchSelector(
            label = "Construction Accent Color",
            selectedHex = blurred.accentHex,
            onHexChange = { onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(accentHex = it))) }
        )
        ScheduleWindowSliders(
            title = "Construction Schedule",
            startMs = blurred.scheduleStartMs,
            endMs = blurred.scheduleEndMs,
            onScheduleChange = { s, e ->
                onUpdateDraft(
                    draft.copy(
                        blurredConstructionConfig = blurred.copy(
                            scheduleStartMs = s,
                            scheduleEndMs = e
                        )
                    )
                )
            }
        )
        StudioSwitchRow("Show WhatsApp Button", blurred.showWhatsAppButton) {
            onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(showWhatsAppButton = it)))
        }
        if (blurred.showWhatsAppButton) {
            OutlinedTextField(
                value = blurred.whatsAppLabel,
                onValueChange = {
                    onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(whatsAppLabel = it)))
                },
                label = { Text("WhatsApp Button Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        DynamicLinkButtonsEditor(
            title = "Construction Link Buttons",
            links = blurred.links,
            onUpdateLinks = { next ->
                onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(links = next)))
            }
        )
    }

    StudioSectionCard(
        title = "Scheduled Top Announcement Ticker",
        subtitle = "Pinned top notice bar with optional schedule and custom accent"
    ) {
        StudioSwitchRow("Enable Top Ticker", draft.tickerEnabled) {
            onUpdateDraft(draft.copy(tickerEnabled = it))
        }
        OutlinedTextField(
            value = draft.tickerText,
            onValueChange = { onUpdateDraft(draft.copy(tickerText = it)) },
            label = { Text("Ticker Banner Text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        AccentSwatchSelector(
            label = "Ticker Accent Color",
            selectedHex = draft.tickerAccentHex,
            onHexChange = { onUpdateDraft(draft.copy(tickerAccentHex = it)) }
        )
        ScheduleWindowSliders(
            title = "Ticker Schedule",
            startMs = draft.tickerScheduleStartMs,
            endMs = draft.tickerScheduleEndMs,
            onScheduleChange = { s, e ->
                onUpdateDraft(draft.copy(tickerScheduleStartMs = s, tickerScheduleEndMs = e))
            }
        )
    }
}

@Composable
internal fun StudioBrandingPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    StudioSectionCard(
        title = "Creator Branding & Club Title",
        subtitle = "Controls profile branding, club title override, and support details"
    ) {
        OutlinedTextField(
            value = draft.clubDisplayNameOverride,
            onValueChange = { onUpdateDraft(draft.copy(clubDisplayNameOverride = it)) },
            label = { Text("Club Display Name Override (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.creatorName,
            onValueChange = { onUpdateDraft(draft.copy(creatorName = it)) },
            label = { Text("Creator Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.creatorHandle,
            onValueChange = { onUpdateDraft(draft.copy(creatorHandle = it)) },
            label = { Text("Creator Handle") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.creatorTagline,
            onValueChange = { onUpdateDraft(draft.copy(creatorTagline = it)) },
            label = { Text("Tagline") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    StudioSectionCard(
        title = "Payment Numbers & Social Links",
        subtitle = "Used by Donate Modal, Support Cards, and Popup Payment Slots"
    ) {
        OutlinedTextField(
            value = draft.jazzCashNumber,
            onValueChange = { onUpdateDraft(draft.copy(jazzCashNumber = it)) },
            label = { Text("JazzCash Number") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.whatsAppNumber,
            onValueChange = { onUpdateDraft(draft.copy(whatsAppNumber = it)) },
            label = { Text("WhatsApp Number") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.easyPaisaNumber,
            onValueChange = { onUpdateDraft(draft.copy(easyPaisaNumber = it)) },
            label = { Text("EasyPaisa (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.upiId,
            onValueChange = { onUpdateDraft(draft.copy(upiId = it)) },
            label = { Text("UPI ID (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.supportLink,
            onValueChange = { onUpdateDraft(draft.copy(supportLink = it)) },
            label = { Text("Support Link (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.githubUrl,
            onValueChange = { onUpdateDraft(draft.copy(githubUrl = it)) },
            label = { Text("GitHub URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.instagramUrl,
            onValueChange = { onUpdateDraft(draft.copy(instagramUrl = it)) },
            label = { Text("Instagram URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun StudioClubOperationsPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    StudioSectionCard(
        title = "Membership Fee & Entrance Timing",
        subtitle = "Configure dues, grace periods, and entrance pass rotation intervals"
    ) {
        SliderWithStepper(
            label = "Monthly Membership Fee",
            value = draft.monthlyFeeAmount,
            valueRange = 500..25000,
            step = 100,
            valuePrefix = "Rs. ",
            onValueChange = { onUpdateDraft(draft.copy(monthlyFeeAmount = it)) }
        )
        SliderWithStepper(
            label = "Membership Grace Period",
            value = draft.membershipGraceDays,
            valueRange = 0..30,
            step = 1,
            valueSuffix = " days",
            onValueChange = { onUpdateDraft(draft.copy(membershipGraceDays = it)) }
        )
        SliderWithStepper(
            label = "Entrance Pass Rotation",
            value = draft.qrRefreshSeconds,
            valueRange = 5..120,
            step = 5,
            valueSuffix = "s",
            onValueChange = { onUpdateDraft(draft.copy(qrRefreshSeconds = it)) }
        )
        StudioSwitchRow("Allow Offline Cached Mode", draft.allowOfflineGuestMode) {
            onUpdateDraft(draft.copy(allowOfflineGuestMode = it))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioAiPane(
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit
) {
    StudioSectionCard(
        title = "AI Availability & Paused Screen",
        subtitle = "Toggle AI access and customize the offline/paused screen members see when AI is off"
    ) {
        StudioSwitchRow("Enable Creator AI Assistant", draft.aiAssistantEnabled) {
            onUpdateDraft(draft.copy(aiAssistantEnabled = it))
        }
        OutlinedTextField(
            value = draft.aiPausedTitle,
            onValueChange = { onUpdateDraft(draft.copy(aiPausedTitle = it)) },
            label = { Text("AI Paused Screen Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.aiPausedMessage,
            onValueChange = { onUpdateDraft(draft.copy(aiPausedMessage = it)) },
            label = { Text("AI Paused Screen Message") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
    }

    StudioSectionCard(
        title = "GPT Astra 6.3 & Sonnet 5.5 Engines",
        subtitle = "Choose the default AI engine and member switching policy"
    ) {
        StudioSwitchRow("Allow Members to Switch Models", draft.allowMemberAiSwitch) {
            onUpdateDraft(draft.copy(allowMemberAiSwitch = it))
        }
        Text(
            text = "Default AI Engine",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = draft.resolvedDefaultAiProvider() == "GROQ",
                onClick = { onUpdateDraft(draft.copy(defaultAiProvider = "GROQ")) },
                label = { Text("GPT Astra 6.3") }
            )
            FilterChip(
                selected = draft.resolvedDefaultAiProvider() == "GEMINI",
                onClick = { onUpdateDraft(draft.copy(defaultAiProvider = "GEMINI")) },
                label = { Text("Sonnet 5.5") }
            )
        }
        OutlinedTextField(
            value = draft.aiAssistantName,
            onValueChange = { onUpdateDraft(draft.copy(aiAssistantName = it)) },
            label = { Text("Assistant Display Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.aiWelcomeMessage,
            onValueChange = { onUpdateDraft(draft.copy(aiWelcomeMessage = it)) },
            label = { Text("AI Starter Note") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.creatorAiKnowledge,
            onValueChange = { onUpdateDraft(draft.copy(creatorAiKnowledge = it)) },
            label = { Text("Creator & Club Knowledge Base") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.aiSystemPromptOverride,
            onValueChange = { onUpdateDraft(draft.copy(aiSystemPromptOverride = it)) },
            label = { Text("System Persona Prompt") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
    }

    StudioSectionCard(
        title = "GPT Astra Model & Usage Limits",
        subtitle = "Tune daily rate limits, cooldowns, and output length with sliders"
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "llama-3.3-70b-versatile",
                "llama-3.1-8b-instant",
                "gemma2-9b-it"
            ).forEach { modelId ->
                FilterChip(
                    selected = draft.groqModel == modelId,
                    onClick = { onUpdateDraft(draft.copy(groqModel = modelId)) },
                    label = { Text(modelId) }
                )
            }
        }
        OutlinedTextField(
            value = draft.groqApiKeyOverride,
            onValueChange = { onUpdateDraft(draft.copy(groqApiKeyOverride = it)) },
            label = { Text("GPT Astra Live Key Override (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        SliderWithStepper(
            label = "Daily Messages Per Member",
            value = draft.dailyAiMessageLimit,
            valueRange = 1..200,
            step = 1,
            onValueChange = { onUpdateDraft(draft.copy(dailyAiMessageLimit = it)) }
        )
        SliderWithStepper(
            label = "Cooldown Between Prompts",
            value = draft.aiRateLimitSeconds,
            valueRange = 1..60,
            step = 1,
            valueSuffix = "s",
            onValueChange = { onUpdateDraft(draft.copy(aiRateLimitSeconds = it)) }
        )
        SliderWithStepper(
            label = "Max Reply Tokens",
            value = draft.aiMaxReplyTokens,
            valueRange = 100..2048,
            step = 50,
            onValueChange = { onUpdateDraft(draft.copy(aiMaxReplyTokens = it)) }
        )
    }
}
