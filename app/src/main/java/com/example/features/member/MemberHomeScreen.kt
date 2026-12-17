package com.example.features.member

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.features.gamification.WeeklyChallengeCard
import com.example.models.WeeklyChallengeCategory
import com.example.remote.BannerPlacement
import com.example.remote.RemoteControlConfig
import com.example.remote.RemoteCustomPromoBannerCard
import com.example.remote.ScreenOverrideBanner
import com.example.ui.components.ApexPulseLogo
import com.example.ui.components.AthleticPullToRefreshBox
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
    ringBadgeCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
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
        HomeSkeletonPlaceholder(
            canvasBrush = canvasBrush,
            modifier = modifier
        )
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
        // Floating Studio Capsule Top Bar matching MemberBottomBar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .testTag("home_floating_top_bar"),
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            semantic.infoCyan.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            semantic.infoCyan.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    )
                ),
                tonalElevation = 4.dp,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ApexPulseLogo(
                            size = 38.dp,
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
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onNavigateToAnnouncements,
                            modifier = Modifier.testTag("home_announcements_bell")
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Surface(
                                    modifier = Modifier.size(38.dp),
                                    shape = CircleShape,
                                    color = if (isDark) Color(0xFF142038) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDark) Color(0xFF253759) else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Notifications,
                                            contentDescription = stringResource(R.string.cd_notifications),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                if (ringBadgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(semantic.infoCyan, CircleShape)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onNavigateToProfile,
                            modifier = Modifier.testTag("home_avatar_button")
                        ) {
                            MemberAvatar(
                                fullName = member.fullName,
                                avatarUri = member.avatarUri,
                                size = 38.dp,
                                borderColor = semantic.infoCyan
                            )
                        }
                    }
                }
            }
        }

        // Studio Dashboard Body with Rotating Athletic Pull-to-Refresh
        AthleticPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refresh(context) },
            initialModeOffset = 0,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val bannerState = updateState?.takeIf { u ->
                    !u.bannerDismissed &&
                        u.updatesFeatureEnabled &&
                        u.hasNewerRelease &&
                        u.stage == AppUpdateStage.UPDATE_AVAILABLE
                }
                if (bannerState != null) {
                    item {
                        val relVersion = bannerState.release?.version ?: bannerState.minRequiredVersion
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
                                        text = "UPDATE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.infoCyan
                                    )
                                    Text(
                                        text = "v$relVersion • Tap to update",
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

                if (remoteConfig.homeBannerOverride.resolvedText().isNotBlank() ||
                    remoteConfig.homeBannerOverride.resolvedImageUrl().isNotBlank()
                ) {
                    item {
                        ScreenOverrideBanner(
                            override = remoteConfig.homeBannerOverride,
                            title = "Club Highlight",
                            accentColor = semantic.infoCyan,
                            containerColor = semantic.infoCyanContainer
                        )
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

                // 2. 7-Day Rhythm Strip Card
                if (state.weeklyRhythmDays.isNotEmpty()) {
                    item {
                        WeeklyRhythmStripCard(
                            days = state.weeklyRhythmDays,
                            completedCount = state.weeklyCompletedCount,
                            targetCount = state.weeklyTargetCount
                        )
                    }
                }

                // 3. Active Weekly Challenge Card
                state.weeklyChallenge?.let { challenge ->
                    item {
                        WeeklyChallengeCard(
                            challenge = challenge,
                            onClick = {
                                when (challenge.category) {
                                    WeeklyChallengeCategory.PROTEIN,
                                    WeeklyChallengeCategory.HYDRATION -> onNavigateToGoals()
                                    WeeklyChallengeCategory.ATTENDANCE,
                                    WeeklyChallengeCategory.STORIES -> onNavigateToLeaderboard()
                                }
                            }
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun HomeSkeletonPlaceholder(
    canvasBrush: Brush,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBrush)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .width(88.dp)
                                .height(10.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .width(132.dp)
                                .height(20.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
        ) {}
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {}
        Spacer(modifier = Modifier.weight(1f))
    }
}
