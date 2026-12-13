package com.example.features.member

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.remote.BannerPlacement
import com.example.remote.RemoteControlConfig
import com.example.remote.RemoteCustomPromoBannerCard
import com.example.ui.components.ApexPulseLogo
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManagerState
import com.example.updater.AppUpdateStage

@Composable
fun MemberHomeScreen(
    viewModel: HomeDashboardViewModel,
    onNavigateToQrAttendance: () -> Unit,
    onNavigateToMembership: () -> Unit = {},
    onNavigateToGoals: () -> Unit = {},
    onNavigateToLeaderboard: () -> Unit = {},
    onNavigateToAnnouncements: () -> Unit,
    onNavigateToProfile: () -> Unit,
    updateState: AppUpdateManagerState? = null,
    onNavigateToAppUpdates: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    remoteConfig: RemoteControlConfig = RemoteControlConfig(),
    shouldAutoPeekRank: Boolean = false,
    onAutoPeekRankCompleted: () -> Unit = {},
    onNavigateToCreatorAi: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current

    val member = state.member
    val membership = state.membership
    val isDark = semantic.isDark
    val canvasBrush = Brush.verticalGradient(
        listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.background
        )
    )

    if (state.isLoading && member == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(canvasBrush),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = semantic.infoCyan)
        }
        return
    }

    if (member == null || membership == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(canvasBrush)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateView(
                icon = Icons.Rounded.ErrorOutline,
                title = "Dashboard Unavailable",
                subtitle = state.errorMessage ?: "Try again."
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBrush)
    ) {
        // Studio Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ApexPulseLogo(
                            size = 40.dp,
                            showText = false
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = remoteConfig.homeHeroGreetingOverride.ifBlank { state.greeting }.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.infoCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = member.fullName.substringBefore(" ").ifBlank { "Studio" },
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .testTag("home_announcements_bell"),
                            shape = CircleShape,
                            color = if (isDark) Color(0xFF142038) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(
                                1.dp,
                                if (isDark) Color(0xFF253759) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            onClick = onNavigateToAnnouncements
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = stringResource(R.string.cd_notifications),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            onClick = onNavigateToProfile,
                            modifier = Modifier.testTag("home_avatar_button")
                        ) {
                            MemberAvatar(
                                fullName = member.fullName,
                                avatarUri = member.avatarUri,
                                size = 40.dp,
                                borderColor = semantic.infoCyan
                            )
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = if (isDark) Color(0xFF1B2844) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )
            }
        }

        // Studio Dashboard Body
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = if (remoteConfig.aiAssistantEnabled) 88.dp else 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val bannerState = updateState?.takeIf { u ->
                    !u.bannerDismissed &&
                        u.updatesFeatureEnabled &&
                        u.hasNewerRelease &&
                        (u.stage == AppUpdateStage.UPDATE_AVAILABLE ||
                            u.stage == AppUpdateStage.READY_TO_INSTALL ||
                            u.stage == AppUpdateStage.DOWNLOADING)
                }
                if (bannerState != null) {
                    item {
                        val relVersion = bannerState.release?.version ?: bannerState.minRequiredVersion
                        val isCachedReady = bannerState.stage == AppUpdateStage.READY_TO_INSTALL ||
                            bannerState.isApkCachedForCurrentRelease
                        val isDownloading = bannerState.stage == AppUpdateStage.DOWNLOADING
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_app_update_banner"),
                            shape = RoundedCornerShape(18.dp),
                            color = semantic.infoCyanContainer,
                            border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.55f)),
                            onClick = onNavigateToAppUpdates
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = "GymChal Update",
                                    tint = semantic.infoCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isDownloading -> "DOWNLOADING UPDATE"
                                            isCachedReady -> "INSTALL READY"
                                            else -> "UPDATE AVAILABLE"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.infoCyan
                                    )
                                    Text(
                                        text = when {
                                            isDownloading -> "GymChal v$relVersion • ${(bannerState.downloadProgress * 100).toInt()}%"
                                            isCachedReady -> "GymChal v$relVersion downloaded • Tap to Install"
                                            else -> "GymChal v$relVersion ready • Tap to download in-app"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = onDismissUpdateBanner,
                                    modifier = Modifier.testTag("home_dismiss_update_banner")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                state.latestBroadcast?.let { broadcast ->
                    item {
                        val accent = if (broadcast.isUrgent) semantic.alertCoral else semantic.infoCyan
                        val container = if (broadcast.isUrgent) semantic.alertCoralContainer else semantic.infoCyanContainer
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_club_broadcast_card"),
                            shape = RoundedCornerShape(18.dp),
                            color = container,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = "Club Broadcast",
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = broadcast.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = broadcast.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (remoteConfig.shouldShowPromoBannerFor(BannerPlacement.HOME)) {
                    item {
                        RemoteCustomPromoBannerCard(config = remoteConfig)
                    }
                }

                // 1. Flagship Animated Motive Hero Showcase + Embedded Check-In Dock
                item {
                    StudioHeroStreakAndRankCard(
                        state = state,
                        member = member,
                        membership = membership,
                        heroBadgeOverride = remoteConfig.homeHeroBadgeOverride,
                        shouldAutoPeekRank = shouldAutoPeekRank,
                        onAutoPeekRankCompleted = onAutoPeekRankCompleted,
                        onCheckInClick = onNavigateToQrAttendance,
                        onRankDetailsClick = onNavigateToLeaderboard,
                        onGoalsClick = onNavigateToGoals
                    )
                }

                // 2. 7-Day Rhythm Strip with Tap-to-Check-In & Inline History Inspection
                if (!remoteConfig.homeHideWeeklyRhythm && state.weeklyRhythmDays.isNotEmpty()) {
                    item {
                        WeeklyRhythmStripCard(
                            days = state.weeklyRhythmDays,
                            completedCount = state.weeklyCompletedCount,
                            targetCount = state.weeklyTargetCount,
                            onCheckInClick = onNavigateToQrAttendance
                        )
                    }
                }

                // 3. Membership Pass Strip & Days-Left Ring
                item {
                    MembershipPassStripCard(
                        memberCode = member.memberCode,
                        membership = membership,
                        onManageMembership = onNavigateToMembership
                    )
                }

                // 4. Creator & Club AI Assistant Highlight Card
                if (remoteConfig.aiAssistantEnabled) {
                    item {
                        CreatorAiHighlightCard(
                            remoteConfig = remoteConfig,
                            onClick = onNavigateToCreatorAi
                        )
                    }
                }

                // 5. Club Pulse Spotlight
                if (!remoteConfig.homeHideClubSpotlight) {
                    item {
                        ClubPulseSpotlightCard(
                            announcement = state.latestAnnouncement,
                            activeOffer = state.activeOffer,
                            onOpenAnnouncements = onNavigateToAnnouncements
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorAiHighlightCard(
    remoteConfig: RemoteControlConfig,
    onClick: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    val engineBadge = if (remoteConfig.resolvedDefaultAiProvider() == "GROQ") {
        "Groq • Gemini"
    } else {
        "Gemini • Groq"
    }
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_ask_ai_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            semantic.infoCyanContainer.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = semantic.infoCyan.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, semantic.infoCyan.copy(alpha = 0.4f)),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Ask Creator AI",
                        tint = semantic.infoCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = remoteConfig.aiAssistantName.ifBlank { "AhsanTCr & Club AI" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Ask about ${remoteConfig.creatorName.ifBlank { com.example.config.AppConfig.CREATOR_NAME }}, fees, workouts & club rules",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = CircleShape,
                color = semantic.infoCyan.copy(alpha = 0.16f)
            ) {
                Text(
                    text = engineBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = semantic.infoCyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
