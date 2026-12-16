package com.example.features.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.features.gamification.BadgeDetailDialog
import com.example.features.gamification.ProfileBadgesShowcaseCard
import com.example.features.notifications.NotificationPreferencesDialog
import com.example.features.notifications.NotificationsViewModel
import com.example.models.AchievementBadgeUi
import com.example.remote.BannerPlacement
import com.example.remote.RemoteControlConfig
import com.example.remote.RemoteCustomPromoBannerCard
import com.example.remote.ScreenOverrideBanner
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManager
import com.example.updater.AppUpdateStage
import kotlinx.coroutines.delay

@Composable
fun MemberProfileScreen(
    profileViewModel: ProfileViewModel,
    notificationsViewModel: NotificationsViewModel,
    currentThemeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    onNavigateToMembership: () -> Unit,
    onNavigateToAppUpdates: () -> Unit,
    remoteConfig: RemoteControlConfig = RemoteControlConfig(),
    onOpenDeveloperPinGate: () -> Unit = {},
    isAdminAuthorized: Boolean = false,
    onNavigateToAdminPreview: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by profileViewModel.uiState.collectAsStateWithLifecycle()
    val notifPrefs by notificationsViewModel.preferences.collectAsStateWithLifecycle()
    val notifStatus by notificationsViewModel.statusMessage.collectAsStateWithLifecycle()
    val updaterState by AppUpdateManager.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showNotificationDialog by remember { mutableStateOf(false) }
    var showAttendanceHistoryDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showAvatarLightbox by remember { mutableStateOf(false) }
    var pendingCropImageUri by remember { mutableStateOf<String?>(null) }
    var cropSavePending by remember { mutableStateOf(false) }
    var inspectedBadge by remember { mutableStateOf<AchievementBadgeUi?>(null) }

    var sectionsRevealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { sectionsRevealed = true }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            uri?.let { pendingCropImageUri = it.toString() }
        }
    )

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(state.isSavingProfile, cropSavePending) {
        if (cropSavePending && !state.isSavingProfile) {
            cropSavePending = false
            pendingCropImageUri = null
        }
    }

    LaunchedEffect(state.profileStatusMessage) {
        if (!state.profileStatusMessage.isNullOrBlank()) {
            delay(3000L)
            profileViewModel.clearProfileMessage()
        }
    }

    LaunchedEffect(updaterState.stage, updaterState.showManualFeedback) {
        if (updaterState.showManualFeedback &&
            (updaterState.stage == AppUpdateStage.UP_TO_DATE || updaterState.stage == AppUpdateStage.FAILED)
        ) {
            delay(3500L)
            profileViewModel.clearManualUpdateMessage()
        }
    }

    val member = state.member
    val membership = state.membership

    if (state.isLoading && member == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    if (member == null || membership == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateView(
                icon = Icons.Rounded.FitnessCenter,
                title = "Profile Unavailable",
                subtitle = state.profileStatusMessage ?: "Try again."
            )
        }
        return
    }

    val copyReferralToClipboard = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(
            ClipData.newPlainText("GymChal Referral", state.referralCode)
        )
        Toast.makeText(context, "Referral code copied", Toast.LENGTH_SHORT).show()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPad = if (maxWidth < 360.dp) 14.dp else 18.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = 14.dp,
                bottom = 18.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Gradient Cover Banner + Centered Overlapping Avatar Ring Hero
            item {
                StaggeredProfileSection(visible = sectionsRevealed, delayMillis = 0) {
                    ProfileHeroBannerCard(
                        member = member,
                        referralCode = state.referralCode,
                        isSavingProfile = state.isSavingProfile,
                        statusMessage = state.profileStatusMessage,
                        onAvatarTap = { showAvatarLightbox = true },
                        onChangePhotoTap = launchPhotoPicker,
                        onEditProfileTap = { showEditProfileDialog = true },
                        onCopyReferral = copyReferralToClipboard,
                        onDeleteAccountTap = {
                            profileViewModel.resetDeleteAccountState()
                            showDeleteAccountDialog = true
                        },
                        onDismissStatus = { profileViewModel.clearProfileMessage() }
                    )
                }
            }

            if (remoteConfig.profileOverride.resolvedText().isNotBlank() ||
                remoteConfig.profileOverride.resolvedImageUrl().isNotBlank()
            ) {
                item {
                    val semantic = LocalGymSemanticColors.current
                    ScreenOverrideBanner(
                        override = remoteConfig.profileOverride,
                        title = "Profile Notice",
                        icon = Icons.Rounded.Campaign,
                        accentColor = semantic.infoCyan,
                        containerColor = semantic.infoCyanContainer
                    )
                }
            }

            if (remoteConfig.shouldShowPromoBannerFor(BannerPlacement.PROFILE)) {
                item {
                    RemoteCustomPromoBannerCard(config = remoteConfig)
                }
            }

            // 2. Visual Membership Pass Strip (Days-Left Ring)
            item {
                StaggeredProfileSection(visible = sectionsRevealed, delayMillis = 55) {
                    MembershipPassStripCard(
                        membership = membership,
                        onClick = onNavigateToMembership
                    )
                }
            }

            // 3. Minimal-Word 2x2 Animated Personal Stats Grid
            item {
                StaggeredProfileSection(visible = sectionsRevealed, delayMillis = 110) {
                    MinimalAnimatedStatsGrid(
                        visits = member.stats.totalWorkouts,
                        streakDays = member.stats.currentStreakDays,
                        habitsScore = state.habitsScore,
                        bestStreakDays = member.stats.longestStreakDays
                    )
                }
            }

            // 3b. Achievement Badges Trophy Case
            if (state.badges.isNotEmpty()) {
                item {
                    StaggeredProfileSection(visible = sectionsRevealed, delayMillis = 135) {
                        ProfileBadgesShowcaseCard(
                            badges = state.badges,
                            onBadgeClick = { inspectedBadge = it }
                        )
                    }
                }
            }

            // 4. 5-Theme Appearance Studio Card + Live Auto-Preview Spotlight
            item {
                StaggeredProfileSection(visible = sectionsRevealed, delayMillis = 165) {
                    AppearanceStudioCard(
                        currentThemeMode = currentThemeMode,
                        onChangeThemeMode = onChangeThemeMode
                    )
                }
            }

            // 5. Training Log, In-App Alerts, and Animated Update Checker
            item {
                StaggeredProfileSection(visible = sectionsRevealed, delayMillis = 220) {
                    ProfileUtilityAndUpdateSection(
                        attendanceCount = state.attendanceHistory.size,
                        updateInfo = state.updateInfo,
                        updaterState = updaterState,
                        updateActionMessage = state.updateActionMessage,
                        isAdminAuthorized = isAdminAuthorized,
                        onOpenAttendanceHistory = { showAttendanceHistoryDialog = true },
                        onOpenNotifications = {
                            notificationsViewModel.clearStatusMessage()
                            showNotificationDialog = true
                        },
                        onOpenAdminPreview = onNavigateToAdminPreview,
                        onCheckUpdatesClick = onNavigateToAppUpdates
                    )
                }
            }

            // 6. Refined Account Session Control Card
            item {
                StaggeredProfileSection(visible = sectionsRevealed, delayMillis = 275) {
                    SessionControlCard(
                        email = member.email,
                        onSignOutClick = { showSignOutConfirmDialog = true }
                    )
                }
            }

            // 7. Personal Creator Branding, Donate Support Sheet & Silent Version Badge
            item {
                StaggeredProfileSection(visible = sectionsRevealed, delayMillis = 320) {
                    CreatorBrandingSection(
                        remoteConfig = remoteConfig,
                        installedVersion = updaterState.installedVersion,
                        onSilentSevenTap = onOpenDeveloperPinGate
                    )
                }
            }
        }
    }

    if (showAvatarLightbox) {
        AvatarLightboxDialog(
            fullName = member.fullName,
            handle = member.handle,
            avatarUri = member.avatarUri,
            onChangePhoto = {
                showAvatarLightbox = false
                launchPhotoPicker()
            },
            onDismiss = { showAvatarLightbox = false }
        )
    }

    val cropUri = pendingCropImageUri
    if (cropUri != null) {
        AvatarCropperDialog(
            imageUri = cropUri,
            isSaving = state.isSavingProfile,
            onDismiss = {
                if (!state.isSavingProfile) {
                    cropSavePending = false
                    pendingCropImageUri = null
                }
            },
            onCropConfirmed = { source, leftNorm, topNorm, widthNorm, heightNorm ->
                cropSavePending = true
                profileViewModel.updateProfileCroppedBitmap(
                    source = source,
                    cropLeftNorm = leftNorm,
                    cropTopNorm = topNorm,
                    cropWidthNorm = widthNorm,
                    cropHeightNorm = heightNorm
                )
            }
        )
    }

    if (showEditProfileDialog) {
        StyledEditProfileDialog(
            member = member,
            isSaving = state.isSavingProfile,
            onSave = { fullName, handle, bio, phone, goal, onValidationError ->
                profileViewModel.updateProfileDetails(
                    fullName = fullName,
                    handle = handle,
                    bio = bio,
                    phone = phone,
                    fitnessGoal = goal,
                    onSuccess = { showEditProfileDialog = false },
                    onValidationError = onValidationError
                )
            },
            onDismiss = { showEditProfileDialog = false }
        )
    }

    if (showAttendanceHistoryDialog) {
        StyledAttendanceHistoryDialog(
            records = state.attendanceHistory,
            onDismiss = { showAttendanceHistoryDialog = false }
        )
    }

    if (showNotificationDialog) {
        NotificationPreferencesDialog(
            preferences = notifPrefs,
            statusMessage = notifStatus,
            onUpdate = notificationsViewModel::updatePreferences,
            onSendTestReminder = { notificationsViewModel.sendTestReminder(context) },
            onDismiss = { showNotificationDialog = false }
        )
    }

    if (showSignOutConfirmDialog) {
        StyledSignOutConfirmDialog(
            email = member.email,
            onConfirmSignOut = {
                showSignOutConfirmDialog = false
                onLogout()
            },
            onDismiss = { showSignOutConfirmDialog = false }
        )
    }

    if (showDeleteAccountDialog) {
        StyledDeleteAccountConfirmDialog(
            email = member.email,
            deleteState = state.deleteState,
            onConfirmDelete = {
                profileViewModel.deleteAccount(
                    context = context,
                    withReauth = false,
                    onCompleted = {
                        showDeleteAccountDialog = false
                        Toast.makeText(context, "Account deleted.", Toast.LENGTH_SHORT).show()
                        onLogout()
                    }
                )
            },
            onReauthAndDelete = {
                profileViewModel.deleteAccount(
                    context = context,
                    withReauth = true,
                    onCompleted = {
                        showDeleteAccountDialog = false
                        Toast.makeText(context, "Account deleted.", Toast.LENGTH_SHORT).show()
                        onLogout()
                    }
                )
            },
            onDismiss = {
                profileViewModel.resetDeleteAccountState()
                showDeleteAccountDialog = false
            }
        )
    }

    inspectedBadge?.let { selectedBadge ->
        BadgeDetailDialog(
            badge = selectedBadge,
            onDismiss = { inspectedBadge = null }
        )
    }
}

@Composable
private fun StaggeredProfileSection(
    visible: Boolean,
    delayMillis: Int,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = tween(
                durationMillis = 260,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing
            )
        ) + slideInVertically(
            animationSpec = tween(
                durationMillis = 280,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing
            ),
            initialOffsetY = { it / 8 }
        )
    ) {
        content()
    }
}
