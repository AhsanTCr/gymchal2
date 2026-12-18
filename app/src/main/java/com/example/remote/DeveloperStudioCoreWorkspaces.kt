package com.example.remote

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.features.ai.ApiSecurityAlertDoc
import com.example.features.ai.ApiSecurityAlertType
import com.example.features.ai.ApiSecurityGuard
import com.example.ui.theme.LocalGymSemanticColors
import com.example.utils.QrMatrixGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    context: Context,
    draft: RemoteControlConfig,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onFeedback: (String) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val scope = rememberCoroutineScope()
    var isExportingQr by remember { mutableStateOf(false) }
    val clubTitle = draft.clubDisplayNameOverride.ifBlank { AppConfig.APP_NAME }
    val officialCode = AppConfig.COMMON_ENTRANCE_QR_CODE
    val qrMatrix = remember(officialCode) { QrMatrixGenerator.encode(officialCode) }

    StudioSectionCard(
        title = "Official Entrance QR",
        subtitle = "One exact QR code for member camera check-ins. Download or share this poster to print for your gym entrance."
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = semantic.activeGreenContainer
            ) {
                Text(
                    text = "ONE EXACT ENTRANCE QR",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = semantic.activeGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .size(216.dp)
                    .testTag("dev_studio_official_qr_preview")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .aspectRatio(1f)
                        .padding(16.dp)
                ) {
                    val count = qrMatrix.size.coerceAtLeast(1)
                    val cellSize = minOf(size.width, size.height) / count.toFloat()
                    for (r in 0 until count) {
                        for (c in 0 until count) {
                            if (qrMatrix[r][c]) {
                                drawRect(
                                    color = Color(0xFF0B0E14),
                                    topLeft = Offset(c * cellSize, r * cellSize),
                                    size = Size(cellSize + 0.4f, cellSize + 0.4f)
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = officialCode,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (isExportingQr) return@Button
                        isExportingQr = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                QrMatrixGenerator.saveOfficialEntranceQrToDevice(
                                    context = context,
                                    entrancePayload = officialCode,
                                    clubTitle = clubTitle
                                )
                            }
                            onFeedback(
                                result.fold(
                                    onSuccess = { it },
                                    onFailure = { "QR save failed: ${it.localizedMessage ?: "Unknown error"}" }
                                )
                            )
                            isExportingQr = false
                        }
                    },
                    enabled = !isExportingQr,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("dev_studio_download_qr_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (isExportingQr) "Saving..." else "Download PNG")
                }

                OutlinedButton(
                    onClick = {
                        if (isExportingQr) return@OutlinedButton
                        isExportingQr = true
                        scope.launch {
                            val uriRes = withContext(Dispatchers.IO) {
                                QrMatrixGenerator.createShareableQrUri(
                                    context = context,
                                    entrancePayload = officialCode,
                                    clubTitle = clubTitle
                                )
                            }
                            uriRes.fold(
                                onSuccess = { uri ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "$clubTitle Entrance QR")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Entrance QR"))
                                    }.onFailure { err ->
                                        onFeedback("Unable to open share sheet: ${err.localizedMessage}")
                                    }
                                },
                                onFailure = { err ->
                                    onFeedback("Unable to prepare QR share: ${err.localizedMessage}")
                                }
                            )
                            isExportingQr = false
                        }
                    },
                    enabled = !isExportingQr,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("dev_studio_share_qr_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Share / Print")
                }
            }
        }
    }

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
    context: Context,
    draft: RemoteControlConfig,
    securityAlerts: List<ApiSecurityAlertDoc>,
    isCloudPublishAuthorized: Boolean,
    onUpdateDraft: (RemoteControlConfig) -> Unit,
    onPublishImmediate: (RemoteControlConfig) -> Unit,
    onFeedback: (String) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val currentSigningSha = remember(context) {
        ApiSecurityGuard.getCurrentAppSigningSha256(context)
    }
    val unresolvedCount = securityAlerts.count { !it.resolved }

    StudioSectionCard(
        title = "API Security Alerts & Kill-Switch",
        subtitle = "Instant notifications if an APK is repacked/tampered or a default API key is rejected or exhausted. Disable compromised keys globally in one tap so you can delete them in your provider dashboard."
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (unresolvedCount > 0) {
                semantic.alertCoralContainer.copy(alpha = 0.72f)
            } else {
                semantic.activeGreenContainer.copy(alpha = 0.55f)
            },
            border = BorderStroke(
                1.dp,
                if (unresolvedCount > 0) semantic.alertCoral.copy(alpha = 0.45f)
                else semantic.activeGreen.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_api_security_summary")
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (unresolvedCount > 0) Icons.Rounded.GppMaybe else Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (unresolvedCount > 0) semantic.alertCoral else semantic.activeGreen,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (unresolvedCount > 0) {
                            "$unresolvedCount Active API Security Alert${if (unresolvedCount == 1) "" else "s"}"
                        } else {
                            "API Shield Healthy • No Active Alerts"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (unresolvedCount > 0) {
                            "Review suspicious APK builds or rejected keys below and disable affected keys immediately."
                        } else {
                            "Runtime signature checks and provider key revocation monitors are active."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (securityAlerts.isNotEmpty()) {
            val timeFormat = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
            securityAlerts.take(10).forEach { alert ->
                val alertEnum = ApiSecurityAlertType.entries.firstOrNull { it.name == alert.alertType }
                val isProviderRevocable = alert.providerId in setOf("GROQ", "GEMINI", "OPENROUTER")
                val alreadyDisabled = isProviderRevocable && draft.isProviderKeyDisabled(alert.providerId)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (alert.resolved) {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
                    } else {
                        semantic.warningAmberContainer.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (alert.resolved) {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        } else {
                            semantic.alertCoral.copy(alpha = 0.4f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_security_alert_${alert.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = alertEnum?.label ?: alert.alertType,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (alert.resolved) MaterialTheme.colorScheme.onSurfaceVariant else semantic.alertCoral,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (alert.resolved) semantic.activeGreenContainer else semantic.alertCoralContainer
                            ) {
                                Text(
                                    text = if (alert.resolved) "RESOLVED" else "ALERT",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (alert.resolved) semantic.activeGreen else semantic.alertCoral,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        val timestampLabel = alert.createdAt?.toDate()?.let { timeFormat.format(it) } ?: "Just now"
                        Text(
                            text = "${alert.providerId} (${alert.keyHint}) • ${alert.appVersion.ifBlank { "APK" }} • $timestampLabel",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (alert.reason.isNotBlank()) {
                            Text(
                                text = alert.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (alert.packageName.isNotBlank() || alert.certSha256Prefix.isNotBlank()) {
                            Text(
                                text = "Pkg: ${alert.packageName.ifBlank { "n/a" }} • Cert: ${alert.certSha256Prefix.ifBlank { "n/a" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isProviderRevocable) {
                                Button(
                                    onClick = {
                                        val updated = draft.withProviderKeyRevoked(
                                            providerId = alert.providerId,
                                            disabled = true
                                        )
                                        onUpdateDraft(updated)
                                        if (isCloudPublishAuthorized) {
                                            onPublishImmediate(updated)
                                            DeveloperControlStore.markSecurityAlertResolved(context, alert.id, true)
                                        } else {
                                            onFeedback("Preview updated locally. Publish Live as Owner to disable globally.")
                                        }
                                    },
                                    enabled = !alreadyDisabled,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semantic.alertCoral,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("studio_kill_key_${alert.providerId.lowercase()}")
                                ) {
                                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (alreadyDisabled) "${alert.providerId} Key Disabled" else "Disable ${alert.providerId} Key")
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    DeveloperControlStore.markSecurityAlertResolved(
                                        context = context,
                                        alertId = alert.id,
                                        resolved = !alert.resolved
                                    ) { _, msg -> onFeedback(msg) }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(if (alert.resolved) "Reopen" else "Mark Resolved")
                            }

                            TextButton(
                                onClick = {
                                    DeveloperControlStore.deleteSecurityAlert(context, alert.id) { _, msg ->
                                        onFeedback(msg)
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete security alert",
                                    tint = semantic.alertCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(4.dp))
                                Text("Delete", color = semantic.alertCoral)
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Remote Key Kill-Switches (Global)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Flip a kill-switch + Publish Live to block built-in or override keys immediately across all installed APKs while you revoke the key in console.groq.com, aistudio.google.com, or openrouter.ai.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StudioSwitchRow("Disable Groq Default Key", draft.groqKeyDisabled) {
            onUpdateDraft(draft.copy(groqKeyDisabled = it))
        }
        StudioSwitchRow("Disable Gemini Default Key", draft.geminiKeyDisabled) {
            onUpdateDraft(draft.copy(geminiKeyDisabled = it))
        }
        StudioSwitchRow("Disable OpenRouter Default Key", draft.openRouterKeyDisabled) {
            onUpdateDraft(draft.copy(openRouterKeyDisabled = it))
        }

        Text(
            text = "APK Signature Integrity Lock",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        StudioSwitchRow("Block Built-in AI Keys on Tampered APK", draft.blockAiOnTamperedSignature) {
            onUpdateDraft(draft.copy(blockAiOnTamperedSignature = it))
        }
        OutlinedTextField(
            value = draft.trustedAppCertSha256,
            onValueChange = { onUpdateDraft(draft.copy(trustedAppCertSha256 = ApiSecurityGuard.normalizeSha256(it))) },
            label = { Text("Trusted APK Cert SHA-256 (Optional 64-hex)") },
            placeholder = { Text("Tap button below on your release APK") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_trusted_cert_input")
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (currentSigningSha.isNotBlank()) {
                        onUpdateDraft(draft.copy(trustedAppCertSha256 = currentSigningSha))
                        onFeedback("Loaded current APK SHA-256 signature lock.")
                    } else {
                        onFeedback("Could not read signing certificate on this device.")
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("studio_use_current_sha_button")
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Use Current Build SHA-256")
            }
            if (draft.trustedAppCertSha256.isNotBlank()) {
                TextButton(
                    onClick = { onUpdateDraft(draft.copy(trustedAppCertSha256 = "")) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Clear Lock")
                }
            }
        }
        if (currentSigningSha.isNotBlank()) {
            Text(
                text = "Current APK SHA-256: ${ApiSecurityGuard.formatSha256ForDisplay(currentSigningSha).take(41)}...",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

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
