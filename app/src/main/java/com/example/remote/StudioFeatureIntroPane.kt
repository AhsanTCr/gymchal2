package com.example.remote

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioFeatureIntroPane(
    context: Context,
    draft: RemoteControlConfig,
    isCloudPublishAuthorized: Boolean,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onPublishImmediate: (RemoteControlConfig) -> Unit,
    onFeedback: (String) -> Unit
) {
    val intro = draft.featureIntro
    val updateIntro: (FeatureIntroConfig) -> Unit = { updated ->
        onUpdateDraft(draft.copy(featureIntro = updated))
    }

    StudioSectionCard(
        title = "What's New Spotlight (One-Time Per User)",
        subtitle = "Introduce new features cleanly once to every existing and new user when enabled"
    ) {
        StudioSwitchRow("Enable Feature Intro Sheet", intro.enabled) {
            updateIntro(intro.copy(enabled = it))
        }
        StudioSwitchRow("Show \"NEW\" Badge on Target Tab", intro.showNavBadge) {
            updateIntro(intro.copy(showNavBadge = it))
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Active Campaign ID: ${intro.campaignId} • Every user sees each Campaign ID once.",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    DeveloperControlStore.setLocalPreview(draft)
                    DeveloperControlStore.triggerFeatureIntroPreview()
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dev_studio_preview_intro_button")
            ) {
                Icon(Icons.Rounded.Visibility, null, Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Preview Sheet")
            }

            Button(
                onClick = {
                    val freshCampaignId = "intro_${System.currentTimeMillis().toString().takeLast(6)}"
                    val nextConfig = draft.copy(
                        featureIntro = intro.copy(
                            enabled = true,
                            campaignId = freshCampaignId
                        )
                    )
                    onUpdateDraft(nextConfig)
                    DeveloperControlStore.clearSeenFeatureIntros(context)
                    if (isCloudPublishAuthorized) {
                        onPublishImmediate(nextConfig)
                    } else {
                        DeveloperControlStore.setLocalPreview(nextConfig)
                        onFeedback("Started new intro campaign ($freshCampaignId) locally.")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dev_studio_push_new_intro_button")
            ) {
                Icon(Icons.Rounded.NewReleases, null, Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Push New Intro")
            }
        }
    }

    StudioSectionCard(
        title = "Quick Release Templates",
        subtitle = "Prefill crisp Google-style highlights in one tap"
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = false,
                onClick = {
                    updateIntro(
                        intro.copy(
                            badgeLabel = "NEW",
                            title = "Redesigned Chats & GPT 6.3",
                            subtitle = "Cleaner Stories, streamlined messages, and instant model switching.",
                            highlights = listOf(
                                "Top Stories bar with ranked 15s club clips",
                                "GPT 6.3 & OpenRouter toggle right inside the AI bar",
                                "Smoother screen transitions across every tab"
                            ),
                            ctaLabel = "Try GPT 6.3",
                            targetScreen = FeatureIntroTarget.AI.id
                        )
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(15.dp)) },
                label = { Text("AI & Chats Drop") }
            )

            FilterChip(
                selected = false,
                onClick = {
                    updateIntro(
                        intro.copy(
                            badgeLabel = "UPDATED",
                            title = "New Club Stories & Lounge",
                            subtitle = "See live 15-second workout clips and jump into Club Lounge faster.",
                            highlights = listOf(
                                "Tap any story ring at the top of Chats to watch",
                                "Clean Lounge & Direct Messages layout",
                                "Instant camera clips with 24h spotlight ranking"
                            ),
                            ctaLabel = "Open Chats",
                            targetScreen = FeatureIntroTarget.CHAT.id
                        )
                    )
                },
                label = { Text("Stories & Chats") }
            )
        }
    }

    StudioSectionCard(
        title = "Spotlight Content & Target",
        subtitle = "Customize the headline, up to 3 highlights, and where \"Try It Now\" opens"
    ) {
        OutlinedTextField(
            value = intro.badgeLabel,
            onValueChange = { updateIntro(intro.copy(badgeLabel = it.take(16))) },
            label = { Text("Badge Label (e.g. NEW)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = intro.title,
            onValueChange = { updateIntro(intro.copy(title = it)) },
            label = { Text("Headline Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = intro.subtitle,
            onValueChange = { updateIntro(intro.copy(subtitle = it)) },
            label = { Text("Short Subtitle") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        val paddedHighlights = List(3) { idx -> intro.highlights.getOrElse(idx) { "" } }
        paddedHighlights.forEachIndexed { index, value ->
            OutlinedTextField(
                value = value,
                onValueChange = { nextLine ->
                    val nextList = paddedHighlights.toMutableList().apply {
                        this[index] = nextLine
                    }
                    updateIntro(intro.copy(highlights = nextList))
                },
                label = { Text("Highlight ${index + 1}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text(
            text = "Open Screen on \"${intro.ctaLabel.ifBlank { "Try It Now" }}\"",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FeatureIntroTarget.entries.forEach { target ->
                FilterChip(
                    selected = intro.targetScreen.equals(target.id, ignoreCase = true),
                    onClick = { updateIntro(intro.copy(targetScreen = target.id)) },
                    label = { Text(target.label) }
                )
            }
        }

        OutlinedTextField(
            value = intro.ctaLabel,
            onValueChange = { updateIntro(intro.copy(ctaLabel = it)) },
            label = { Text("Primary Button Label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        AccentSwatchSelector(
            label = "Spotlight Accent",
            selectedHex = intro.accentHex,
            onHexChange = { updateIntro(intro.copy(accentHex = it)) }
        )
    }
}
