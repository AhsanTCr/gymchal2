package com.example.features.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.example.models.AppUpdateInfo
import com.example.models.UpdateAvailabilityState
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalGymSemanticColors
import com.example.ui.theme.previewPalette
import com.example.updater.AppUpdateManagerState
import com.example.updater.AppUpdateStage
import kotlinx.coroutines.delay

@Composable
fun AppearanceStudioCard(
    currentThemeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val modes = remember { AppThemeMode.entries }
    val listState = rememberLazyListState()

    var previewedIndex by remember { mutableStateOf<Int?>(null) }
    var userInteracted by remember { mutableStateOf(false) }

    // Cancel spotlight immediately when user scrolls or touches the swatch carousel
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            previewedIndex = null
            userInteracted = true
        }
    }

    // Gentle single spotlight sweep on adjacent theme without fighting user scroll
    LaunchedEffect(currentThemeMode, userInteracted) {
        previewedIndex = null
        if (userInteracted) return@LaunchedEffect
        val activeIdx = modes.indexOf(currentThemeMode).coerceAtLeast(0)
        delay(2800L)
        if (!listState.isScrollInProgress && !userInteracted) {
            val candidateIdx = (activeIdx + 1) % modes.size
            previewedIndex = candidateIdx
            delay(2000L)
            previewedIndex = null
        }
    }

    val previewingMode = previewedIndex?.let { modes.getOrNull(it) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("appearance_studio_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.profile_theme_studio),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (previewingMode != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (previewingMode != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (previewingMode != null) {
                                "Previewing ${previewingMode.label}"
                            } else {
                                currentThemeMode.studioTitle
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (previewingMode != null) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(modes, key = { _, item -> item.name }) { idx, mode ->
                    val isSelected = currentThemeMode == mode
                    val isPreviewed = previewedIndex == idx && !isSelected
                    val palette = mode.previewPalette(systemDark)

                    val borderColor by animateColorAsState(
                        targetValue = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isPreviewed -> palette.primary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        },
                        animationSpec = tween(durationMillis = 350),
                        label = "swatch_border_${mode.name}"
                    )
                    val borderWidth by animateDpAsState(
                        targetValue = if (isSelected || isPreviewed) 2.dp else 1.dp,
                        animationSpec = tween(durationMillis = 350),
                        label = "swatch_width_${mode.name}"
                    )

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            userInteracted = true
                            previewedIndex = null
                            onChangeThemeMode(mode)
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = palette.surface,
                        border = BorderStroke(borderWidth, borderColor),
                        modifier = Modifier
                            .width(126.dp)
                            .testTag("theme_chip_${mode.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Live Mini-UI Mockup inside Theme Card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.canvas)
                                    .padding(7.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(42.dp)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(palette.ink.copy(alpha = 0.85f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(palette.primary)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(22.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(palette.surface)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(4.dp)
                                                    .width(18.dp)
                                                    .height(4.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.primary)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(22.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(palette.surface)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(4.dp)
                                                    .width(18.dp)
                                                    .height(4.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.secondary)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isPreviewed) "Preview" else mode.studioTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPreviewed) palette.primary else palette.ink.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected theme",
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileUtilityAndUpdateSection(
    attendanceCount: Int,
    updateInfo: AppUpdateInfo,
    updaterState: AppUpdateManagerState,
    updateActionMessage: String?,
    isAdminAuthorized: Boolean,
    onOpenAttendanceHistory: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAdminPreview: () -> Unit,
    onCheckUpdatesClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                StudioActionRow(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.profile_training_log),
                    subtitle = "$attendanceCount check-ins",
                    accentColor = MaterialTheme.colorScheme.primary,
                    testTag = "profile_attendance_history_row",
                    onClick = onOpenAttendanceHistory
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                StudioActionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.profile_in_app_alerts),
                    subtitle = "Reminders & club alerts",
                    accentColor = semantic.infoCyan,
                    testTag = "profile_notifications_row",
                    onClick = onOpenNotifications
                )
                if (isAdminAuthorized) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    StudioActionRow(
                        icon = Icons.Rounded.AdminPanelSettings,
                        title = "Admin Console",
                        subtitle = "Club operations",
                        accentColor = semantic.warningAmber,
                        testTag = "profile_admin_preview_row",
                        onClick = onOpenAdminPreview
                    )
                }
            }
        }

        // Check for Updates Control (Orbital pulse while checking, pulsing pill if update/install ready)
        val hasNewer = updaterState.hasNewerRelease ||
            updateInfo.availabilityState == UpdateAvailabilityState.UPDATE_AVAILABLE
        val isChecking = updaterState.stage == AppUpdateStage.CHECKING
        val isDownloading = updaterState.stage == AppUpdateStage.DOWNLOADING
        val isInstallReady = updaterState.stage == AppUpdateStage.READY_TO_INSTALL ||
            (hasNewer && updaterState.isApkCachedForCurrentRelease)

        val pulseTransition = rememberInfiniteTransition(label = "update_pulse")
        val pulseAlpha by pulseTransition.animateFloat(
            initialValue = 0.58f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "update_pulse_alpha"
        )
        val orbitRotation by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "update_orbit_angle"
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onCheckUpdatesClick,
                enabled = !isChecking,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("profile_inline_update_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (hasNewer || isInstallReady || isDownloading) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDownloading) 1f else pulseAlpha)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (hasNewer || isInstallReady || isDownloading) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                ),
                border = if (!hasNewer && !isInstallReady && !isDownloading) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                } else null
            ) {
                if (isChecking) {
                    val accent = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.size(18.dp)) {
                        rotate(degrees = orbitRotation) {
                            drawArc(
                                color = accent.copy(alpha = 0.25f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 2.4.dp.toPx())
                            )
                            drawArc(
                                color = accent,
                                startAngle = -90f,
                                sweepAngle = 140f,
                                useCenter = false,
                                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = "Checking for updates...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    val targetVer = updaterState.release?.version ?: updateInfo.latestVersion
                    val buttonText = when {
                        isDownloading -> {
                            val pct = (updaterState.downloadProgress * 100).toInt().coerceIn(0, 100)
                            "Downloading Update ($pct%)"
                        }
                        isInstallReady -> "Install Update (v$targetVer)"
                        hasNewer -> "Download Update (v$targetVer)"
                        else -> "Check for Updates (v${updateInfo.installedVersion})"
                    }
                    Text(
                        text = buttonText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Show transient manual result banner (auto-dismissed in 3.5s from MemberProfileScreen)
            val showTransientNotice = !isChecking && !hasNewer && updaterState.showManualFeedback &&
                !updateActionMessage.isNullOrBlank()
            AnimatedVisibility(
                visible = showTransientNotice,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val isFailed = updaterState.stage == AppUpdateStage.FAILED
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isFailed) semantic.alertCoralContainer else semantic.activeGreenContainer,
                    border = BorderStroke(
                        1.dp,
                        (if (isFailed) semantic.alertCoral else semantic.activeGreen).copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_update_feedback_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isFailed) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isFailed) semantic.alertCoral else semantic.activeGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = updateActionMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = if (isFailed) semantic.alertCoral else semantic.activeGreen,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        color = Color.Transparent,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SessionControlCard(
    email: String,
    onSignOutClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_session_control_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isUltraNarrow = maxWidth < 320.dp
            val accountText = email.ifBlank { "Google Account" }

            if (isUltraNarrow) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Text(
                            text = accountText,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SignOutPillButton(
                        alertCoral = semantic.alertCoral,
                        alertCoralContainer = semantic.alertCoralContainer,
                        onSignOutClick = onSignOutClick
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Text(
                            text = accountText,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SignOutPillButton(
                        alertCoral = semantic.alertCoral,
                        alertCoralContainer = semantic.alertCoralContainer,
                        onSignOutClick = onSignOutClick
                    )
                }
            }
        }
    }
}

@Composable
private fun SignOutPillButton(
    alertCoral: Color,
    alertCoralContainer: Color,
    onSignOutClick: () -> Unit
) {
    Surface(
        onClick = onSignOutClick,
        shape = CircleShape,
        color = alertCoralContainer,
        border = BorderStroke(1.dp, alertCoral.copy(alpha = 0.4f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("profile_logout_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Logout,
                contentDescription = stringResource(R.string.profile_sign_out),
                tint = alertCoral,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.profile_sign_out),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = alertCoral,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

