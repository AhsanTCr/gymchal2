package com.example.remote

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.database.safeFirebaseAuth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.services.GymAuthManager
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManagerState
import com.example.utils.NetworkConnectivityHelper
import kotlinx.coroutines.launch

/**
 * Completely plain, unbranded numeric passcode prompt so casual users see zero Developer clues.
 */
@Composable
fun HiddenPinGateDialog(
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var invalidPin by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .testTag("hidden_pin_gate_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Enter Access Code",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = it.filter { ch -> ch.isDigit() }.take(12)
                        invalidPin = false
                    },
                    label = { Text("Passcode") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = invalidPin,
                    supportingText = if (invalidPin) {
                        { Text("Incorrect code") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hidden_pin_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Button(
                        onClick = {
                            if (DeveloperControlStore.verifyPinAndUnlock(pinInput)) {
                                onUnlocked()
                            } else {
                                invalidPin = true
                            }
                        },
                        modifier = Modifier.testTag("hidden_pin_verify_button")
                    ) {
                        Text("Continue")
                    }
                }
            }
        }
    }
}

private enum class StudioSectionTab(
    val shortLabel: String,
    val fullTitle: String,
    val icon: ImageVector
) {
    ANALYTICS("Stats", "Live Analytics", Icons.Rounded.Analytics),
    OVERLAYS("Overlays", "Overlays & Ticker", Icons.Rounded.Layers),
    SCREEN_STUDIO("Screens", "Screen & Banner Studio", Icons.Rounded.AutoAwesome),
    WHATS_NEW("What's New", "What's New Spotlight", Icons.Rounded.NewReleases),
    POPUPS("Popups", "Popups & Timers", Icons.Rounded.Campaign),
    PRO("Pro", "Pro & Perks", Icons.Rounded.WorkspacePremium),
    CHAT_MOD("Chat Mod", "Chat Moderation", Icons.Rounded.Forum),
    BRANDING("Branding", "Branding & Club", Icons.Rounded.Palette),
    CLUB_OPS("Club Ops", "Club & Operations", Icons.Rounded.BusinessCenter),
    AI_STUDIO("AI Studio", "AI Studio", Icons.Rounded.SmartToy),
    BROADCAST("Broadcast", "Broadcast Push", Icons.Rounded.NotificationsActive),
    UPDATES_JSON("Updates", "Updates & JSON Sync", Icons.Rounded.SystemUpdate)
}

/**
 * Full-screen separate Developer Studio route with adaptive drawer/rail, unified offline status,
 * and one-tap Factory Reset to Normal (clearing locks, blurs, pauses, popups, and overrides).
 */
@Composable
fun DeveloperStudioScreen(
    studioState: DeveloperStudioState,
    updaterState: AppUpdateManagerState,
    isCloudPublishAuthorized: Boolean,
    signedInEmail: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val semantic = LocalGymSemanticColors.current
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf(studioState.effectiveConfig) }
    var activeTab by remember { mutableStateOf(StudioSectionTab.ANALYTICS) }
    val isInternetOnline by remember(context) {
        NetworkConnectivityHelper.observeIsOnline(context)
    }.collectAsStateWithLifecycle(
        initialValue = NetworkConnectivityHelper.isConnectedToInternet(context)
    )
    var localActionFeedback by remember { mutableStateOf<String?>(null) }
    var isSidebarExpanded by remember { mutableStateOf(true) }
    var showQuickRailOnCompact by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var analyticsStreamKey by remember { mutableIntStateOf(0) }
    var analyticsOverride by remember { mutableStateOf<DeveloperStudioAnalytics?>(null) }
    val liveAnalyticsState by remember(context, signedInEmail, analyticsStreamKey) {
        DeveloperAnalyticsRepository.observeDeepClubAnalytics(context)
    }.collectAsStateWithLifecycle(initialValue = DeveloperStudioAnalytics(isLoading = true))
    val analyticsState = analyticsOverride?.takeIf {
        it.lastRefreshedMs > liveAnalyticsState.lastRefreshedMs || it.isLoading
    } ?: liveAnalyticsState

    var isOwnerEmailVerified by remember(signedInEmail) {
        mutableStateOf(GymAuthManager.isCurrentUserEmailVerified(context))
    }
    var isVerificationActionBusy by remember { mutableStateOf(false) }

    val refreshAnalytics: () -> Unit = {
        analyticsStreamKey += 1
        scope.launch {
            analyticsOverride = analyticsState.copy(isLoading = true, errorMessage = null)
            analyticsOverride = DeveloperAnalyticsRepository.fetchDeepClubAnalytics(context)
        }
    }

    LaunchedEffect(context, signedInEmail) {
        if (isCloudPublishAuthorized) {
            isOwnerEmailVerified = GymAuthManager.refreshCurrentUserToken(context)
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val clubMessages by remember(context) {
        DeveloperControlStore.observeClubLoungeForStudio(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val clubMembers by remember(context) {
        DeveloperControlStore.observeClubMembersForStudio(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val studioMembers by remember(context, signedInEmail) {
        DeveloperControlStore.observeAllMembersForStudio(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val currentSignedInUid = safeFirebaseAuth(context)?.currentUser?.uid.orEmpty()

    val apiSecurityAlerts by remember(context, isCloudPublishAuthorized) {
        DeveloperControlStore.observeApiSecurityAlertsForStudio(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val unresolvedSecurityAlertCount = apiSecurityAlerts.count { !it.resolved }

    BackHandler {
        when {
            showResetConfirmDialog -> showResetConfirmDialog = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            else -> onNavigateBack()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hidden_developer_studio_screen"),
        color = semantic.modalSurface
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isWideViewport = maxWidth >= 680.dp

            val workspaceScaffold: @Composable (onToggleSidebar: () -> Unit) -> Unit = { onToggleSidebar ->
                Column(modifier = Modifier.fillMaxSize()) {
                    StudioTopHeaderBar(
                        activeTitle = activeTab.fullTitle,
                        studioState = studioState,
                        isCloudPublishAuthorized = isCloudPublishAuthorized,
                        signedInEmail = signedInEmail,
                        isInternetOnline = isInternetOnline,
                        isSidebarExpanded = if (isWideViewport) isSidebarExpanded else drawerState.isOpen,
                        onToggleSidebar = onToggleSidebar,
                        onToggleCompactRail = if (!isWideViewport) {
                            { showQuickRailOnCompact = !showQuickRailOnCompact }
                        } else null,
                        showCompactRail = showQuickRailOnCompact,
                        onRequestResetAll = { showResetConfirmDialog = true },
                        onRefreshStatus = {
                            NetworkConnectivityHelper.requestRecheck()
                            DeveloperControlStore.startFirestoreListener(context)
                            refreshAnalytics()
                            scope.launch {
                                val verifiedNow = if (isCloudPublishAuthorized) {
                                    GymAuthManager.refreshCurrentUserToken(context).also {
                                        isOwnerEmailVerified = it
                                    }
                                } else {
                                    true
                                }
                                localActionFeedback = when {
                                    !NetworkConnectivityHelper.isConnectedToInternet(context) ->
                                        "Offline — Connect to the internet to publish live."
                                    isCloudPublishAuthorized && !verifiedNow ->
                                        "Connected, but $signedInEmail is still unverified in Firebase Auth. Open the verification email link or verify in Console, then tap Refresh."
                                    else -> "Connection, session & analytics refreshed."
                                }
                            }
                        },
                        onNavigateBack = onNavigateBack
                    )

                    AnimatedVisibility(visible = !isInternetOnline) {
                        OfflineStatusBanner(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            onRetryCheck = { NetworkConnectivityHelper.requestRecheck() },
                            testTag = "dev_studio_offline_banner"
                        )
                    }

                    AnimatedVisibility(visible = isCloudPublishAuthorized && !isOwnerEmailVerified) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("dev_studio_email_verification_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = semantic.warningAmberContainer,
                            border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MarkEmailUnread,
                                        contentDescription = null,
                                        tint = semantic.warningAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Email verification required for Publish Live",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "$signedInEmail signed in via Email/Password with email_verified = false. Firestore rules require a verified owner email to publish globally.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (isVerificationActionBusy) return@Button
                                            isVerificationActionBusy = true
                                            scope.launch {
                                                val result = GymAuthManager.sendVerificationEmailToCurrentUser(context)
                                                isOwnerEmailVerified = GymAuthManager.isCurrentUserEmailVerified(context)
                                                localActionFeedback = result.fold(
                                                    onSuccess = { it },
                                                    onFailure = { it.localizedMessage ?: "Failed to send verification email." }
                                                )
                                                isVerificationActionBusy = false
                                            }
                                        },
                                        enabled = !isVerificationActionBusy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("dev_studio_send_verification_button")
                                    ) {
                                        Text(
                                            text = if (isVerificationActionBusy) "Sending..." else "Send Verification Email",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (isVerificationActionBusy) return@OutlinedButton
                                            isVerificationActionBusy = true
                                            scope.launch {
                                                val verifiedNow = GymAuthManager.refreshCurrentUserToken(context)
                                                isOwnerEmailVerified = verifiedNow
                                                if (verifiedNow) {
                                                    DeveloperControlStore.startFirestoreListener(context)
                                                    localActionFeedback = "Email verified! Session refreshed — you can Publish Live now."
                                                } else {
                                                    localActionFeedback = "Still unverified. Open the link in your inbox first, then tap Refresh Session."
                                                }
                                                isVerificationActionBusy = false
                                            }
                                        },
                                        enabled = !isVerificationActionBusy,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("dev_studio_refresh_session_button")
                                    ) {
                                        Text("Refresh Session", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (!isWideViewport && showQuickRailOnCompact) {
                            StudioIconRail(
                                activeTab = activeTab,
                                unresolvedSecurityAlertCount = unresolvedSecurityAlertCount,
                                onSelectTab = { activeTab = it }
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 8.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (activeTab) {
                                StudioSectionTab.ANALYTICS -> StudioAnalyticsPane(
                                    context = context,
                                    analytics = analyticsState,
                                    onRefresh = refreshAnalytics
                                )
                                StudioSectionTab.OVERLAYS -> StudioOverlaysPane(
                                    draft = draft,
                                    onUpdateDraft = { draft = it }
                                )
                                StudioSectionTab.SCREEN_STUDIO -> StudioScreenAndBannerPane(
                                    draft = draft,
                                    onUpdateDraft = { draft = it }
                                )
                                StudioSectionTab.WHATS_NEW -> StudioFeatureIntroPane(
                                    context = context,
                                    draft = draft,
                                    isCloudPublishAuthorized = isCloudPublishAuthorized,
                                    onUpdateDraft = { draft = it },
                                    onPublishImmediate = { updated ->
                                        DeveloperControlStore.publishRemoteConfig(context, updated) { _, msg ->
                                            localActionFeedback = msg
                                        }
                                    },
                                    onFeedback = { localActionFeedback = it }
                                )
                                StudioSectionTab.POPUPS -> StudioPopupsPane(
                                    context = context,
                                    draft = draft,
                                    onUpdateDraft = { draft = it },
                                    onOpenProStudio = { activeTab = StudioSectionTab.PRO },
                                    onOpenWhatsNewStudio = { activeTab = StudioSectionTab.WHATS_NEW }
                                )
                                StudioSectionTab.PRO -> StudioProWorkspacePane(
                                    draft = draft,
                                    clubMembers = clubMembers,
                                    isCloudPublishAuthorized = isCloudPublishAuthorized,
                                    onUpdateDraft = { draft = it },
                                    onPublishImmediate = { updated ->
                                        DeveloperControlStore.publishRemoteConfig(context, updated) { _, msg ->
                                            localActionFeedback = msg
                                        }
                                    }
                                )
                                StudioSectionTab.CHAT_MOD -> StudioChatModerationPane(
                                    context = context,
                                    draft = draft,
                                    clubMessages = clubMessages,
                                    studioMembers = studioMembers,
                                    currentOwnerUid = currentSignedInUid,
                                    isCloudPublishAuthorized = isCloudPublishAuthorized,
                                    onUpdateDraft = { draft = it },
                                    onPublishImmediate = { updated ->
                                        DeveloperControlStore.publishRemoteConfig(context, updated) { _, msg ->
                                            localActionFeedback = msg
                                        }
                                    },
                                    onFeedback = { localActionFeedback = it }
                                )
                                StudioSectionTab.BRANDING -> StudioBrandingPane(
                                    draft = draft,
                                    onUpdateDraft = { draft = it }
                                )
                                StudioSectionTab.CLUB_OPS -> StudioClubOperationsPane(
                                    context = context,
                                    draft = draft,
                                    onUpdateDraft = { draft = it },
                                    onFeedback = { localActionFeedback = it }
                                )
                                StudioSectionTab.AI_STUDIO -> StudioAiPane(
                                    context = context,
                                    draft = draft,
                                    securityAlerts = apiSecurityAlerts,
                                    isCloudPublishAuthorized = isCloudPublishAuthorized,
                                    onUpdateDraft = { draft = it },
                                    onPublishImmediate = { updated ->
                                        DeveloperControlStore.publishRemoteConfig(context, updated) { _, msg ->
                                            localActionFeedback = msg
                                        }
                                    },
                                    onFeedback = { localActionFeedback = it }
                                )
                                StudioSectionTab.BROADCAST -> StudioBroadcastPane(
                                    context = context,
                                    draft = draft,
                                    onUpdateDraft = { draft = it },
                                    onPublishImmediate = { updated ->
                                        DeveloperControlStore.publishRemoteConfig(context, updated) { _, msg ->
                                            localActionFeedback = msg
                                        }
                                    },
                                    onFeedback = { localActionFeedback = it }
                                )
                                StudioSectionTab.UPDATES_JSON -> StudioUpdatesAndJsonPane(
                                    context = context,
                                    draft = draft,
                                    updaterState = updaterState,
                                    onUpdateDraft = { draft = it },
                                    onFeedback = { localActionFeedback = it }
                                )
                            }

                            val displayFeedback = localActionFeedback ?: studioState.publishFeedback
                            if (!displayFeedback.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = displayFeedback,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    StudioBottomPublishBar(
                        studioState = studioState,
                        isCloudPublishAuthorized = isCloudPublishAuthorized,
                        onClearPreview = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            DeveloperControlStore.setLocalPreview(null)
                            draft = studioState.liveConfig
                            localActionFeedback = "Cleared local preview."
                        },
                        onPreviewLocal = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            DeveloperControlStore.setLocalPreview(draft)
                            localActionFeedback = "Applied preview on this device."
                        },
                        onPublishLive = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            DeveloperControlStore.publishRemoteConfig(context, draft) { _, msg ->
                                localActionFeedback = msg
                            }
                        }
                    )
                }
            }

            if (isWideViewport) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isSidebarExpanded) {
                        PermanentDrawerSheet(
                            modifier = Modifier
                                .width(236.dp)
                                .fillMaxHeight()
                                .testTag("dev_studio_expanded_sidebar"),
                            drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            StudioDrawerMenuContent(
                                activeTab = activeTab,
                                unresolvedSecurityAlertCount = unresolvedSecurityAlertCount,
                                onSelectTab = { activeTab = it },
                                onRequestResetAll = { showResetConfirmDialog = true }
                            )
                        }
                    } else {
                        StudioIconRail(
                            activeTab = activeTab,
                            unresolvedSecurityAlertCount = unresolvedSecurityAlertCount,
                            onSelectTab = { activeTab = it }
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        workspaceScaffold { isSidebarExpanded = !isSidebarExpanded }
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier
                                .width(268.dp)
                                .testTag("dev_studio_drawer_sheet"),
                            drawerContainerColor = semantic.modalSurface
                        ) {
                            StudioDrawerMenuContent(
                                activeTab = activeTab,
                                unresolvedSecurityAlertCount = unresolvedSecurityAlertCount,
                                onSelectTab = { tab ->
                                    activeTab = tab
                                    scope.launch { drawerState.close() }
                                },
                                onRequestResetAll = {
                                    scope.launch { drawerState.close() }
                                    showResetConfirmDialog = true
                                }
                            )
                        }
                    }
                ) {
                    workspaceScaffold {
                        scope.launch {
                            if (drawerState.isOpen) drawerState.close() else drawerState.open()
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            modifier = Modifier.testTag("dev_studio_reset_confirm_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = semantic.alertCoral
                )
            },
            title = {
                Text(
                    text = "Reset All to Normal?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This zeroes and restores every Developer Studio setting back to clean defaults locally and in live cloud sync: removes full-screen locks, blurred overlays, paused tabs, promotional popups, tickers, banners, and Pro gates."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        DeveloperControlStore.resetAllToNormal(context) { _, msg, cleanCfg ->
                            draft = cleanCfg
                            localActionFeedback = msg
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.alertCoral,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("dev_studio_reset_confirm_button")
                ) {
                    Text("Reset to Normal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StudioDrawerMenuContent(
    activeTab: StudioSectionTab,
    unresolvedSecurityAlertCount: Int,
    onSelectTab: (StudioSectionTab) -> Unit,
    onRequestResetAll: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "STUDIO WORKSPACES",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        StudioSectionTab.entries.forEach { tab ->
            NavigationDrawerItem(
                selected = activeTab == tab,
                onClick = { onSelectTab(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = {
                    Text(
                        text = tab.fullTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                badge = if (tab == StudioSectionTab.AI_STUDIO && unresolvedSecurityAlertCount > 0) {
                    {
                        Surface(
                            shape = CircleShape,
                            color = semantic.alertCoralContainer
                        ) {
                            Text(
                                text = unresolvedSecurityAlertCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.alertCoral,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                } else null,
                modifier = Modifier.testTag("dev_studio_nav_${tab.name.lowercase()}")
            )
        }
        Spacer(modifier = Modifier.size(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.size(8.dp))
        OutlinedButton(
            onClick = onRequestResetAll,
            border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.alertCoral),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text("Reset All to Normal", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StudioIconRail(
    activeTab: StudioSectionTab,
    unresolvedSecurityAlertCount: Int,
    onSelectTab: (StudioSectionTab) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    NavigationRail(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .testTag("dev_studio_icon_rail"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        StudioSectionTab.entries.forEach { tab ->
            val labelText = if (tab == StudioSectionTab.AI_STUDIO && unresolvedSecurityAlertCount > 0) {
                "${tab.shortLabel} ($unresolvedSecurityAlertCount)"
            } else {
                tab.shortLabel
            }
            NavigationRailItem(
                selected = activeTab == tab,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.fullTitle,
                        tint = if (tab == StudioSectionTab.AI_STUDIO && unresolvedSecurityAlertCount > 0) {
                            semantic.alertCoral
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                },
                label = {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                modifier = Modifier.testTag("dev_studio_rail_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun StudioTopHeaderBar(
    activeTitle: String,
    studioState: DeveloperStudioState,
    isCloudPublishAuthorized: Boolean,
    signedInEmail: String,
    isInternetOnline: Boolean,
    isSidebarExpanded: Boolean,
    onToggleSidebar: () -> Unit,
    onToggleCompactRail: (() -> Unit)?,
    showCompactRail: Boolean,
    onRequestResetAll: () -> Unit,
    onRefreshStatus: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("dev_studio_close_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Exit Developer Studio")
        }

        IconButton(
            onClick = onToggleSidebar,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("dev_studio_sidebar_toggle")
        ) {
            Icon(
                imageVector = if (isSidebarExpanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                contentDescription = "Toggle studio sidebar"
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = activeTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (studioState.isSyncConnected && isInternetOnline) {
                        Icons.Rounded.CloudDone
                    } else {
                        Icons.Rounded.CloudOff
                    },
                    contentDescription = null,
                    tint = if (studioState.isSyncConnected && isInternetOnline) {
                        semantic.activeGreen
                    } else {
                        semantic.warningAmber
                    },
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isCloudPublishAuthorized) {
                        signedInEmail.substringBefore('@').ifBlank { "Owner" }
                    } else {
                        "Preview Only"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = CircleShape,
                    color = if (studioState.isPreviewingLocally) {
                        semantic.warningAmberContainer
                    } else {
                        semantic.activeGreenContainer
                    }
                ) {
                    Text(
                        text = if (studioState.isPreviewingLocally) "DRAFT" else "LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (studioState.isPreviewingLocally) {
                            semantic.warningAmber
                        } else {
                            semantic.activeGreen
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }

        if (onToggleCompactRail != null) {
            Surface(
                onClick = onToggleCompactRail,
                shape = CircleShape,
                color = if (showCompactRail) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dev_studio_compact_rail_toggle")
            ) {
                Text(
                    text = if (showCompactRail) "Rail On" else "Rail",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (showCompactRail) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Surface(
            onClick = onRequestResetAll,
            shape = CircleShape,
            color = semantic.alertCoralContainer,
            border = BorderStroke(1.dp, semantic.alertCoral.copy(alpha = 0.45f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("dev_studio_reset_all_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset all settings to normal",
                    tint = semantic.alertCoral,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = semantic.alertCoral,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        IconButton(
            onClick = onRefreshStatus,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("dev_studio_refresh_button")
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh sync status")
        }
    }
}

@Composable
private fun StudioBottomPublishBar(
    studioState: DeveloperStudioState,
    isCloudPublishAuthorized: Boolean,
    onClearPreview: () -> Unit,
    onPreviewLocal: () -> Unit,
    onPublishLive: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (studioState.isPreviewingLocally) {
            TextButton(onClick = onClearPreview) {
                Text("Clear")
            }
        }

        OutlinedButton(
            onClick = onPreviewLocal,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("dev_studio_preview_button")
        ) {
            Text("Preview Local")
        }

        Button(
            onClick = onPublishLive,
            enabled = !studioState.isPublishing && isCloudPublishAuthorized,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("dev_studio_publish_button")
        ) {
            if (studioState.isPublishing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(if (isCloudPublishAuthorized) "Publish Live" else "Owner Only")
            }
        }
    }
}
