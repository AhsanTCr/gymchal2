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
        StudioSwitchRow("Enable Full Lock", fullLock.enabled) {
            onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(enabled = it)))
        }
        OutlinedTextField(
            value = fullLock.title,
            onValueChange = { onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(title = it))) },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = fullLock.message,
            onValueChange = { onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(message = it))) },
            label = { Text("Message") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        AccentSwatchSelector(
            label = "Accent",
            selectedHex = fullLock.accentHex,
            onHexChange = { onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(accentHex = it))) }
        )
        ScheduleWindowSliders(
            title = "Schedule",
            startMs = fullLock.scheduleStartMs,
            endMs = fullLock.scheduleEndMs,
            onScheduleChange = { s, e ->
                onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(scheduleStartMs = s, scheduleEndMs = e)))
            }
        )
        StudioSwitchRow("WhatsApp Button", fullLock.showWhatsAppButton) {
            onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(showWhatsAppButton = it)))
        }
        if (fullLock.showWhatsAppButton) {
            OutlinedTextField(
                value = fullLock.whatsAppLabel,
                onValueChange = { onUpdateDraft(draft.copy(fullLockConfig = fullLock.copy(whatsAppLabel = it))) },
                label = { Text("WhatsApp Label") },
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
            text = "Screens (${draft.blurredConstructionScreens.size} selected)",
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
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = blurred.message,
            onValueChange = { onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(message = it))) },
            label = { Text("Message") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        AccentSwatchSelector(
            label = "Accent",
            selectedHex = blurred.accentHex,
            onHexChange = { onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(accentHex = it))) }
        )
        ScheduleWindowSliders(
            title = "Schedule",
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
        StudioSwitchRow("WhatsApp Button", blurred.showWhatsAppButton) {
            onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(showWhatsAppButton = it)))
        }
        if (blurred.showWhatsAppButton) {
            OutlinedTextField(
                value = blurred.whatsAppLabel,
                onValueChange = {
                    onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(whatsAppLabel = it)))
                },
                label = { Text("WhatsApp Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        DynamicLinkButtonsEditor(
            title = "Link Buttons",
            links = blurred.links,
            onUpdateLinks = { next ->
                onUpdateDraft(draft.copy(blurredConstructionConfig = blurred.copy(links = next)))
            }
        )
    }

    StudioSectionCard(
        title = "Top Ticker",
        subtitle = "Pinned top notice bar with optional schedule and custom accent"
    ) {
        StudioSwitchRow("Enable Ticker", draft.tickerEnabled) {
            onUpdateDraft(draft.copy(tickerEnabled = it))
        }
        OutlinedTextField(
            value = draft.tickerText,
            onValueChange = { onUpdateDraft(draft.copy(tickerText = it)) },
            label = { Text("Ticker Text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        AccentSwatchSelector(
            label = "Accent",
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
            label = { Text("Club Name Override") },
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
            label = { Text("Handle") },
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
        title = "Payments & Social Links",
        subtitle = "Used by Donate Modal, Support Cards, and Popup Payment Slots"
    ) {
        OutlinedTextField(
            value = draft.jazzCashNumber,
            onValueChange = { onUpdateDraft(draft.copy(jazzCashNumber = it)) },
            label = { Text("JazzCash") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.whatsAppNumber,
            onValueChange = { onUpdateDraft(draft.copy(whatsAppNumber = it)) },
            label = { Text("WhatsApp") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.easyPaisaNumber,
            onValueChange = { onUpdateDraft(draft.copy(easyPaisaNumber = it)) },
            label = { Text("EasyPaisa") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.upiId,
            onValueChange = { onUpdateDraft(draft.copy(upiId = it)) },
            label = { Text("UPI ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.supportLink,
            onValueChange = { onUpdateDraft(draft.copy(supportLink = it)) },
            label = { Text("Support Link") },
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
        StudioSwitchRow("Enable AI Assistant", draft.aiAssistantEnabled) {
            onUpdateDraft(draft.copy(aiAssistantEnabled = it))
        }
        OutlinedTextField(
            value = draft.aiPausedTitle,
            onValueChange = { onUpdateDraft(draft.copy(aiPausedTitle = it)) },
            label = { Text("Paused Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.aiPausedMessage,
            onValueChange = { onUpdateDraft(draft.copy(aiPausedMessage = it)) },
            label = { Text("Paused Message") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
    }

    StudioSectionCard(
        title = "AI Engines",
        subtitle = "Choose the default AI engine and member switching policy"
    ) {
        StudioSwitchRow("Allow Model Switch", draft.allowMemberAiSwitch) {
            onUpdateDraft(draft.copy(allowMemberAiSwitch = it))
        }
        Text(
            text = "Default Engine",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = draft.resolvedDefaultAiProvider() == "GPT_6_3",
                onClick = { onUpdateDraft(draft.copy(defaultAiProvider = "GPT_6_3")) },
                label = { Text("GPT 6.3") }
            )
            FilterChip(
                selected = draft.resolvedDefaultAiProvider() == "SONNET_5_5",
                onClick = { onUpdateDraft(draft.copy(defaultAiProvider = "SONNET_5_5")) },
                label = { Text("Sonnet 5.5") }
            )
            FilterChip(
                selected = draft.resolvedDefaultAiProvider() == "GEMINI_4",
                onClick = { onUpdateDraft(draft.copy(defaultAiProvider = "GEMINI_4")) },
                label = { Text("Gemini 4") }
            )
        }
        OutlinedTextField(
            value = draft.aiAssistantName,
            onValueChange = { onUpdateDraft(draft.copy(aiAssistantName = it)) },
            label = { Text("Assistant Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.aiWelcomeMessage,
            onValueChange = { onUpdateDraft(draft.copy(aiWelcomeMessage = it)) },
            label = { Text("Welcome Note") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.creatorAiKnowledge,
            onValueChange = { onUpdateDraft(draft.copy(creatorAiKnowledge = it)) },
            label = { Text("Knowledge Base") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.aiSystemPromptOverride,
            onValueChange = { onUpdateDraft(draft.copy(aiSystemPromptOverride = it)) },
            label = { Text("System Prompt") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
    }

    StudioSectionCard(
        title = "Providers, Keys & Token Limits",
        subtitle = "7-step fallback keys (Groq, Google AI Studio Gemini, OpenRouter) plus rate & token controls"
    ) {
        Text(
            text = "Groq Model (GPT 6.3 Primary)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "openai/gpt-oss-20b",
                "openai/gpt-oss-120b",
                "qwen/qwen3.8-27b",
                "llama-3.3-70b-versatile",
                "qwen/qwen3-32b"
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
            label = { Text("Groq API Key Override") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Google AI Studio Model (Gemini 4 • Direct API)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "gemini-2.5-flash",
                "gemini-2.5-flash-lite"
            ).forEach { modelId ->
                FilterChip(
                    selected = draft.geminiModel == modelId,
                    onClick = { onUpdateDraft(draft.copy(geminiModel = modelId)) },
                    label = { Text(modelId) }
                )
            }
        }
        OutlinedTextField(
            value = draft.geminiApiKeyOverride,
            onValueChange = { onUpdateDraft(draft.copy(geminiApiKeyOverride = it)) },
            label = { Text("Google Gemini API Key Override (No Firebase)") },
            placeholder = { Text("AIza...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "OpenRouter Model (Sonnet 5.5 Fallback)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "meta-llama/llama-3.3-70b-instruct:free",
                "openrouter/free",
                "deepseek/deepseek-chat",
                "anthropic/claude-3.5-sonnet"
            ).forEach { modelId ->
                FilterChip(
                    selected = draft.openRouterModel == modelId,
                    onClick = { onUpdateDraft(draft.copy(openRouterModel = modelId)) },
                    label = { Text(modelId) }
                )
            }
        }
        OutlinedTextField(
            value = draft.openRouterApiKeyOverride,
            onValueChange = { onUpdateDraft(draft.copy(openRouterApiKeyOverride = it)) },
            label = { Text("OpenRouter API Key Override") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        SliderWithStepper(
            label = "Daily Free Limit",
            value = draft.dailyAiMessageLimit,
            valueRange = 1..200,
            step = 1,
            onValueChange = { onUpdateDraft(draft.copy(dailyAiMessageLimit = it)) }
        )
        SliderWithStepper(
            label = "Cooldown",
            value = draft.aiRateLimitSeconds,
            valueRange = 1..60,
            step = 1,
            valueSuffix = "s",
            onValueChange = { onUpdateDraft(draft.copy(aiRateLimitSeconds = it)) }
        )
        SliderWithStepper(
            label = "Max Tokens",
            value = draft.aiMaxReplyTokens,
            valueRange = 100..2048,
            step = 50,
            onValueChange = { onUpdateDraft(draft.copy(aiMaxReplyTokens = it)) }
        )
        SliderWithStepper(
            label = "Max Prompt Chars",
            value = draft.aiMaxPromptChars,
            valueRange = 250..4000,
            step = 250,
            onValueChange = { onUpdateDraft(draft.copy(aiMaxPromptChars = it)) }
        )
        SliderWithStepper(
            label = "History Turns Sent",
            value = draft.aiHistoryMessagesLimit,
            valueRange = 0..10,
            step = 1,
            onValueChange = { onUpdateDraft(draft.copy(aiHistoryMessagesLimit = it)) }
        )
    }
}
