package com.example.remote

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    POPUPS("Popups", "Popups & Timers", Icons.Rounded.Campaign),
    CHAT_MOD("Chat Mod", "Chat Moderation", Icons.Rounded.Forum),
    BRANDING("Branding", "Branding & Club", Icons.Rounded.Palette),
    BUSINESS("Business", "Business & QR Rules", Icons.Rounded.BusinessCenter),
    FEATURES("AI & App", "Feature Toggles & AI", Icons.Rounded.Tune),
    BROADCAST("Broadcast", "Broadcast Push", Icons.Rounded.NotificationsActive),
    UPDATES_JSON("Updates", "Updates & JSON Sync", Icons.Rounded.SystemUpdate)
}

@Composable
fun HiddenDeveloperStudioModal(
    studioState: DeveloperStudioState,
    updaterState: AppUpdateManagerState,
    isCloudPublishAuthorized: Boolean,
    signedInEmail: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current
    val scope = rememberCoroutineScope()

    var draft by remember(studioState.effectiveConfig) { mutableStateOf(studioState.effectiveConfig) }
    var activeTab by remember { mutableStateOf(StudioSectionTab.ANALYTICS) }
    var isInternetOnline by remember { mutableStateOf(NetworkConnectivityHelper.isConnectedToInternet(context)) }
    var localActionFeedback by remember { mutableStateOf<String?>(null) }
    var isSidebarExpanded by remember { mutableStateOf(true) }
    var showQuickRailOnCompact by remember { mutableStateOf(false) }
    var analyticsState by remember { mutableStateOf(DeveloperStudioAnalytics(isLoading = true)) }

    val refreshAnalytics: () -> Unit = {
        scope.launch {
            analyticsState = analyticsState.copy(isLoading = true, errorMessage = null)
            analyticsState = DeveloperAnalyticsRepository.fetchDeepClubAnalytics(context)
        }
    }

    LaunchedEffect(context) {
        analyticsState = DeveloperAnalyticsRepository.fetchDeepClubAnalytics(context)
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val clubMessages by remember(context) {
        DeveloperControlStore.observeClubLoungeForStudio(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val clubMembers by remember(context) {
        DeveloperControlStore.observeClubMembersForStudio(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            if (drawerState.isOpen) {
                scope.launch { drawerState.close() }
            } else {
                onDismiss()
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("hidden_developer_studio_modal"),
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
                        // Studio Header Bar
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
                            onRefreshStatus = {
                                isInternetOnline = NetworkConnectivityHelper.isConnectedToInternet(context)
                                DeveloperControlStore.startFirestoreListener(context)
                                refreshAnalytics()
                                localActionFeedback = if (isInternetOnline) {
                                    "Online connection & analytics refreshed."
                                } else {
                                    "Offline mode: connect to internet before publishing live."
                                }
                            },
                            onDismiss = onDismiss
                        )

                        AnimatedVisibility(visible = !isInternetOnline) {
                            Surface(
                                color = semantic.warningAmberContainer,
                                border = BorderStroke(1.dp, semantic.warningAmber.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                                    .testTag("dev_studio_offline_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiOff,
                                        contentDescription = null,
                                        tint = semantic.warningAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "No internet detected. You can preview edits locally, or reconnect to Publish Live.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Workspace Body + Optional Compact Rail
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            if (!isWideViewport && showQuickRailOnCompact) {
                                StudioIconRail(
                                    activeTab = activeTab,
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
                                StudioSummaryAndPresetsCard(
                                    draft = draft,
                                    studioState = studioState,
                                    onApplyDraft = { draft = it }
                                )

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
                                    StudioSectionTab.POPUPS -> StudioPopupsPane(
                                        context = context,
                                        draft = draft,
                                        onUpdateDraft = { draft = it },
                                        onDismissStudio = onDismiss
                                    )
                                    StudioSectionTab.CHAT_MOD -> StudioChatModerationPane(
                                        context = context,
                                        draft = draft,
                                        clubMessages = clubMessages,
                                        clubMembers = clubMembers,
                                        isCloudPublishAuthorized = isCloudPublishAuthorized,
                                        onUpdateDraft = { draft = it },
                                        onPublishImmediate = { updated ->
                                            isInternetOnline = NetworkConnectivityHelper.isConnectedToInternet(context)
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
                                    StudioSectionTab.BUSINESS -> StudioBusinessPane(
                                        draft = draft,
                                        onUpdateDraft = { draft = it }
                                    )
                                    StudioSectionTab.FEATURES -> StudioFeaturesAndAiPane(
                                        draft = draft,
                                        onUpdateDraft = { draft = it }
                                    )
                                    StudioSectionTab.BROADCAST -> StudioBroadcastPane(
                                        context = context,
                                        draft = draft,
                                        onUpdateDraft = { draft = it }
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

                        // Sticky Bottom Action Bar
                        StudioBottomPublishBar(
                            studioState = studioState,
                            isCloudPublishAuthorized = isCloudPublishAuthorized,
                            onClearPreview = {
                                DeveloperControlStore.setLocalPreview(null)
                                draft = studioState.liveConfig
                                localActionFeedback = "Cleared local preview."
                            },
                            onPreviewLocal = {
                                DeveloperControlStore.setLocalPreview(draft)
                                localActionFeedback = "Applied preview on this device."
                            },
                            onPublishLive = {
                                isInternetOnline = NetworkConnectivityHelper.isConnectedToInternet(context)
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
                                    .width(232.dp)
                                    .fillMaxHeight()
                                    .testTag("dev_studio_expanded_sidebar"),
                                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                StudioDrawerMenuContent(
                                    activeTab = activeTab,
                                    onSelectTab = { activeTab = it }
                                )
                            }
                        } else {
                            StudioIconRail(
                                activeTab = activeTab,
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
                                    .width(264.dp)
                                    .testTag("dev_studio_drawer_sheet"),
                                drawerContainerColor = semantic.modalSurface
                            ) {
                                StudioDrawerMenuContent(
                                    activeTab = activeTab,
                                    onSelectTab = { tab ->
                                        activeTab = tab
                                        scope.launch { drawerState.close() }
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
    }
}

@Composable
private fun StudioDrawerMenuContent(
    activeTab: StudioSectionTab,
    onSelectTab: (StudioSectionTab) -> Unit
) {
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
                modifier = Modifier.testTag("dev_studio_nav_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun StudioIconRail(
    activeTab: StudioSectionTab,
    onSelectTab: (StudioSectionTab) -> Unit
) {
    NavigationRail(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .testTag("dev_studio_icon_rail"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        StudioSectionTab.entries.forEach { tab ->
            NavigationRailItem(
                selected = activeTab == tab,
                onClick = { onSelectTab(tab) },
                icon = { Icon(tab.icon, contentDescription = tab.fullTitle) },
                label = {
                    Text(
                        text = tab.shortLabel,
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
    onRefreshStatus: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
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

        IconButton(
            onClick = onRefreshStatus,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("dev_studio_refresh_button")
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh sync status")
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("dev_studio_close_button")
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close studio")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioSummaryAndPresetsCard(
    draft: RemoteControlConfig,
    studioState: DeveloperStudioState,
    onApplyDraft: (RemoteControlConfig) -> Unit
) {
    val semantic = LocalGymSemanticColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Overlay: ${draft.overlayMode.name}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Popups: ${draft.popupMode.name} • Blocked: ${draft.blockedChatUserIds.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (studioState.isPreviewingLocally) "Local Preview" else "Cloud Synced",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (studioState.isPreviewingLocally) semantic.warningAmber else semantic.activeGreen
                    )
                    Text(
                        text = if (draft.clubChatReadOnlyMode) "Lounge: Read-Only" else "Lounge: Open",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedButton(
                onClick = {
                    onApplyDraft(
                        draft.copy(
                            overlayMode = RemoteOverlayMode.NONE,
                            popupMode = PopupDisplayMode.ALTERNATE,
                            tickerEnabled = false
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text("Preset: Normal", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = {
                    onApplyDraft(
                        draft.copy(
                            overlayMode = RemoteOverlayMode.CONSTRUCTION_BLUR,
                            overlayTitle = "Scheduled Maintenance",
                            overlayMessage = "Upgrading servers and database. Back shortly!",
                            showWhatsAppOnLock = true
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text("Preset: Maintenance", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = {
                    onApplyDraft(
                        draft.copy(
                            popupMode = PopupDisplayMode.ALTERNATE,
                            tickerEnabled = true,
                            tickerText = "GymChal Championship & Monthly Perks Are Live!",
                            promoBannerEnabled = true,
                            promoBannerTitle = "Championship Challenge Live",
                            promoBannerSubtitle = "Check in daily to climb the Streak Leaderboard.",
                            promoBannerCtaLabel = "Contact Support"
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text("Preset: Promo Event", style = MaterialTheme.typography.labelSmall)
            }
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
