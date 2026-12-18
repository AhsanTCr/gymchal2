package com.example.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import com.example.ChatDeepLink
import com.example.config.AppConfig
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.utils.AppMediaConfig
import coil.request.ImageRequest
import coil.request.SuccessResult
// [ARCHIVED: Admin Portal] Moved to archived/admin_portal/
// import com.example.database.AdminFirestoreRepository
import com.example.database.MemberFirestoreRepository
import com.example.database.UserProfileDoc
import com.example.database.safeFirebaseAuth
import com.example.database.toFriendlyFirestoreMessage
// import com.example.features.admin.AdminPasscodeGate
// import com.example.features.admin.AdminPortalRootScreen
// import com.example.features.admin.AdminViewModel
import com.example.features.announcements.AnnouncementsScreen
import com.example.features.announcements.AnnouncementsViewModel
import com.example.features.ai.AiPausedScreen
import com.example.features.ai.CreatorAiAssistantScreen
import com.example.features.ai.CreatorAiViewModel
import com.example.features.attendance.QrAttendanceScreen
import com.example.features.attendance.QrAttendanceViewModel
import com.example.features.auth.AuthViewModel
import com.example.features.auth.LoginScreen
import com.example.features.auth.RegisterScreen
import com.example.features.chat.ChatDomainUtils
import com.example.features.chat.ChatInAppNotificationToast
import com.example.features.chat.ChatLocalPrefs
import com.example.features.chat.ChatMemberSummary
import com.example.features.chat.ChatRoomScreen
import com.example.features.chat.ChatsHubScreen
import com.example.features.chat.MemberChatViewModel
import com.example.features.gamification.AchievementsScreen
import com.example.features.leaderboard.LeaderboardScreen
import com.example.features.leaderboard.LeaderboardViewModel
import com.example.features.member.HomeDashboardViewModel
import com.example.features.member.MemberHomeScreen
import com.example.features.membership.MembershipViewModel
import com.example.features.membership.MyMembershipScreen
import com.example.features.notifications.NotificationsViewModel
import com.example.features.nutrition.DailyGoalsScreen
import com.example.features.nutrition.NutritionGoalsViewModel
import com.example.features.profile.MemberProfileScreen
import com.example.features.profile.ProfileViewModel
import com.example.features.splash.ClearLoadingScreen
import com.example.features.splash.SplashScreen
import com.example.models.MembershipStatus
import com.example.models.TodayAttendanceState
import com.example.remote.ConstructionBlurOverlay
import com.example.remote.DeveloperControlStore
import com.example.remote.DeveloperStudioScreen
import com.example.remote.FeatureIntroBottomSheet
import com.example.remote.FeatureIntroConfig
import com.example.remote.FullScreenLockOverlay
import com.example.remote.HiddenPinGateDialog
import com.example.remote.PaymentFollowUpSource
import com.example.remote.PaymentProofFollowUpDialog
import com.example.remote.PaymentProofFollowUpPrefs
import com.example.remote.ProRestrictionTrigger
import com.example.remote.ProUpgradePopupDialog
import com.example.remote.RemoteTopAnnouncementTicker
import com.example.remote.TimedPromotionalPopupDialog
import com.example.services.GymAuthManager
import com.example.services.SmartReminderScheduler
import com.example.ui.components.EmptyStateView
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalGymSemanticColors
import com.example.updater.AppUpdateManager
import com.example.updater.AutoUpdateDialog
import com.example.utils.NetworkConnectivityHelper
import com.example.utils.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private sealed class ProfileGateState {
    data object Loading : ProfileGateState()
    data class Resolved(val profile: UserProfileDoc?) : ProfileGateState()
    data class Error(val message: String) : ProfileGateState()
}

@Composable
fun ApexPulseAppNavHost(
    currentThemeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    pendingChatDeepLink: ChatDeepLink? = null,
    onConsumeChatDeepLink: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val repository = remember(appContext) { MemberFirestoreRepository(appContext) }
    // [ARCHIVED: Admin Portal] val adminRepository = remember(appContext) { AdminFirestoreRepository(appContext) }

    var splashFinished by remember { mutableStateOf(false) }
    val initialUser = remember(appContext) { safeFirebaseAuth(appContext)?.currentUser }
    val firebaseUser by remember(appContext) {
        GymAuthManager.authStateFlow(context = appContext)
    }.collectAsStateWithLifecycle(initialValue = initialUser)
    var silentAuthSettled by remember { mutableStateOf(initialUser != null) }

    // Attempt Credential Manager silent auto-sign-in and check GitHub Releases metadata on launch
    LaunchedEffect(appContext) {
        try {
            AppUpdateManager.checkForUpdatesOnLaunch(appContext)
            if (safeFirebaseAuth(appContext)?.currentUser == null) {
                GymAuthManager.attemptSilentSignIn(context)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Startup silent tasks must never crash cold launch
        } finally {
            silentAuthSettled = true
        }
    }

    val currentUid = firebaseUser?.uid
    var retryNonce by remember(currentUid) { mutableStateOf(0) }
    val gateState by remember(currentUid, retryNonce) {
        if (currentUid == null) {
            flowOf(ProfileGateState.Loading)
        } else {
            repository.observeUserProfile(currentUid)
                .map<UserProfileDoc?, ProfileGateState> { ProfileGateState.Resolved(it) }
                .catch { error ->
                    emit(
                        ProfileGateState.Error(
                            error.toFriendlyFirestoreMessage("Unable to verify your member profile.")
                        )
                    )
                }
        }
    }.collectAsStateWithLifecycle(initialValue = ProfileGateState.Loading)

    // Pre-warm HomeDashboardViewModel concurrently while SplashScreen animates so Home enters populated
    val prewarmedHomeViewModel: HomeDashboardViewModel? = if (currentUid != null) {
        viewModel(
            key = "home_$currentUid",
            factory = viewModelFactory { initializer { HomeDashboardViewModel(repository, currentUid) } }
        )
    } else {
        null
    }
    val prewarmedHomeState = prewarmedHomeViewModel?.uiState?.collectAsStateWithLifecycle()?.value

    AnimatedContent(
        targetState = splashFinished,
        transitionSpec = { AppMotionSpecs.rootStageTransform(forward = targetState) },
        label = "splash_root_stage",
        modifier = modifier.fillMaxSize()
    ) { isSplashDone ->
        if (!isSplashDone) {
            val readyToAdvance = if (currentUid == null) {
                silentAuthSettled
            } else {
                val gateResolved = gateState !is ProfileGateState.Loading
                val needsDashboard = (gateState as? ProfileGateState.Resolved)?.profile != null
                val dashboardWarmed = !needsDashboard ||
                    (prewarmedHomeState != null && (!prewarmedHomeState.isLoading || prewarmedHomeState.member != null))
                gateResolved && dashboardWarmed
            }
            SplashScreen(
                isReadyToAdvance = readyToAdvance,
                onSplashFinished = { splashFinished = true },
                modifier = Modifier.fillMaxSize()
            )
            return@AnimatedContent
        }

        val authViewModel: AuthViewModel = viewModel(
            factory = viewModelFactory {
                initializer { AuthViewModel(repository) }
            }
        )

        AnimatedContent(
            targetState = firebaseUser?.uid,
            transitionSpec = { AppMotionSpecs.rootStageTransform(forward = targetState != null) },
            label = "auth_root_stage",
            modifier = Modifier.fillMaxSize()
        ) { activeUid ->
            if (activeUid == null) {
                // Keep remote overlays/tickers/popups isolated during unauthenticated / onboarding flows
                LaunchedEffect(Unit) {
                    DeveloperControlStore.stopFirestoreListener()
                    SmartReminderScheduler.cancelAll(appContext)
                }
                // Unauthenticated Root: strictly no authenticated ViewModels or Firestore listeners exist here
                val authNavController = rememberNavController()
                NavHost(
                    navController = authNavController,
                    startDestination = AppRoutes.ROUTE_LOGIN,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = { AppMotionSpecs.pushEnter() },
                    exitTransition = { AppMotionSpecs.pushExit() },
                    popEnterTransition = { AppMotionSpecs.popEnter() },
                    popExitTransition = { AppMotionSpecs.popExit() }
                ) {
                    composable(AppRoutes.ROUTE_LOGIN) {
                        LoginScreen(
                            viewModel = authViewModel,
                            onNavigateToRegister = {
                                authNavController.navigate(AppRoutes.ROUTE_REGISTER)
                            }
                        )
                    }
                    composable(AppRoutes.ROUTE_REGISTER) {
                        RegisterScreen(
                            viewModel = authViewModel,
                            isAuthenticatedOnboarding = false,
                            onRegistrationSuccess = { /* Root auth state + profile gate handle transition */ },
                            onNavigateBack = { authNavController.popBackStack() }
                        )
                    }
                }
                val unauthenticatedUpdateState by AppUpdateManager.state.collectAsStateWithLifecycle()
                if (unauthenticatedUpdateState.shouldShowAutoUpdateDialog) {
                    AutoUpdateDialog(
                        state = unauthenticatedUpdateState,
                        onDismiss = { AppUpdateManager.dismissAutoUpdateDialog() }
                    )
                }
            } else {
                val activeUser = firebaseUser ?: safeFirebaseAuth(appContext)?.currentUser
                val userEmail = activeUser?.email.orEmpty()
                val userDisplayName = activeUser?.displayName.orEmpty()

                // Key the entire authenticated tree by uid so switching Google accounts resets all scoped ViewModels
                key(activeUid) {
                    val stageKey = when (val currentGate = gateState) {
                        ProfileGateState.Loading -> "loading"
                        is ProfileGateState.Error -> "error"
                        is ProfileGateState.Resolved -> if (currentGate.profile == null) "register" else "home"
                    }
                    AnimatedContent(
                        targetState = stageKey,
                        transitionSpec = { AppMotionSpecs.rootStageTransform(forward = true) },
                        label = "profile_gate_stage",
                        modifier = Modifier.fillMaxSize()
                    ) { stage ->
                        when (stage) {
                            "loading" -> {
                                ClearLoadingScreen(
                                    statusLabel = "Loading account...",
                                    useStudioDarkBackdrop = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            "error" -> {
                                val errMsg = (gateState as? ProfileGateState.Error)?.message
                                    ?: "Unable to verify your member profile."
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "Account Sync Issue",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = errMsg,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(onClick = { retryNonce++ }) {
                                            Text("Retry Connection")
                                        }
                                        OutlinedButton(onClick = { authViewModel.signOut(context) }) {
                                            Text("Sign Out")
                                        }
                                    }
                                }
                            }

                            "register" -> {
                                LaunchedEffect(activeUid) {
                                    authViewModel.prefillRegistrationFromUser(
                                        displayName = userDisplayName,
                                        email = userEmail
                                    )
                                }
                                RegisterScreen(
                                    viewModel = authViewModel,
                                    isAuthenticatedOnboarding = true,
                                    onRegistrationSuccess = { /* Snapshot listener advances automatically */ },
                                    onNavigateBack = { authViewModel.signOut(context) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            else -> {
                                AuthenticatedMemberNavShell(
                                    uid = activeUid,
                                    userEmail = userEmail,
                                    // [ARCHIVED: Admin Portal] isBackendAdminAuthorized = resolvedAdmin
                                    repository = repository,
                                    authViewModel = authViewModel,
                                    prewarmedHomeViewModel = prewarmedHomeViewModel.takeIf { currentUid == activeUid },
                                    currentThemeMode = currentThemeMode,
                                    onChangeThemeMode = onChangeThemeMode,
                                    pendingChatDeepLink = pendingChatDeepLink,
                                    onConsumeChatDeepLink = onConsumeChatDeepLink,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedMemberNavShell(
    uid: String,
    userEmail: String,
    repository: MemberFirestoreRepository,
    // [ARCHIVED: Admin Portal] adminRepository: AdminFirestoreRepository,
    authViewModel: AuthViewModel,
    prewarmedHomeViewModel: HomeDashboardViewModel? = null,
    currentThemeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    pendingChatDeepLink: ChatDeepLink? = null,
    onConsumeChatDeepLink: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in AppRoutes.bottomBarRoutes
    val appUpdateState by AppUpdateManager.state.collectAsStateWithLifecycle()
    val studioState by DeveloperControlStore.state.collectAsStateWithLifecycle()
    val effectiveConfig = studioState.effectiveConfig
    val isFullLockActive = effectiveConfig.isFullLockActiveNow()
    val isProMember = studioState.isProActiveForUser(uid)
    val chatPrefs = remember(appContext, uid) { ChatLocalPrefs(appContext, uid) }
    val isInternetOnline by remember(appContext) {
        NetworkConnectivityHelper.observeIsOnline(appContext)
    }.collectAsStateWithLifecycle(
        initialValue = NetworkConnectivityHelper.isConnectedToInternet(appContext)
    )

    val navScope = rememberCoroutineScope()
    var showPinGate by remember { mutableStateOf(false) }
    val isInDeveloperStudio = currentRoute == AppRoutes.ROUTE_DEVELOPER_STUDIO
    var pendingPaymentProofSource by remember(uid) { mutableStateOf<PaymentFollowUpSource?>(null) }
    var activeLiveFeatureIntro by remember(uid) { mutableStateOf<FeatureIntroConfig?>(null) }
    var introBadgeVersion by remember(uid) { mutableIntStateOf(0) }
    var hasAutoPeekedRankThisLaunch by rememberSaveable { mutableStateOf(false) }
    var hasPromptedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val isBlurredOnCurrentScreen = !isFullLockActive &&
        !isInDeveloperStudio &&
        !isProMember &&
        effectiveConfig.isBlurredConstructionActiveForRoute(currentRoute)

    val canShowPaymentProofNow = effectiveConfig.proConfig.paymentProofFollowUpEnabled &&
        !isFullLockActive &&
        !appUpdateState.shouldShowAutoUpdateDialog &&
        !isInDeveloperStudio &&
        !showPinGate
    val latestCanShowPaymentProof by rememberUpdatedState(canShowPaymentProofNow)
    val tryConsumePaymentProof: () -> Unit = {
        if (latestCanShowPaymentProof && pendingPaymentProofSource == null) {
            val ready = PaymentProofFollowUpPrefs.consumeIfReadyOnAppOpen(appContext, uid)
            if (ready != null) {
                pendingPaymentProofSource = ready
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* System notification alerts automatically enable once granted */ }
    )

    val openHiddenDeveloperGate: () -> Unit = {
        if (DeveloperControlStore.state.value.isPinUnlockedSession ||
            DeveloperControlStore.unlockVerifiedOwnerSession(appContext)
        ) {
            navController.navigate(AppRoutes.ROUTE_DEVELOPER_STUDIO) {
                launchSingleTop = true
            }
        } else {
            showPinGate = true
        }
    }

    LaunchedEffect(uid) {
        DeveloperControlStore.initializeAndSubscribe(appContext)
        if (DeveloperControlStore.canPublishToGlobalCloud(appContext) &&
            !GymAuthManager.isCurrentUserEmailVerified(appContext)
        ) {
            GymAuthManager.refreshCurrentUserToken(appContext)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPromptedNotificationPermission &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            hasPromptedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Authenticated ViewModels strictly scoped to the verified Google user UID
    val homeViewModel: HomeDashboardViewModel = prewarmedHomeViewModel ?: viewModel(
        key = "home_$uid",
        factory = viewModelFactory { initializer { HomeDashboardViewModel(repository, uid) } }
    )
    val leaderboardViewModel: LeaderboardViewModel = viewModel(
        key = "lb_$uid",
        factory = viewModelFactory { initializer { LeaderboardViewModel(repository, uid) } }
    )
    val chatViewModel: MemberChatViewModel = viewModel(
        key = "chat_$uid",
        factory = viewModelFactory { initializer { MemberChatViewModel(repository, uid, chatPrefs, appContext) } }
    )
    val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uid, canShowPaymentProofNow) {
        if (canShowPaymentProofNow && pendingPaymentProofSource == null) {
            val ready = PaymentProofFollowUpPrefs.consumeIfReadyOnAppOpen(appContext, uid)
            if (ready != null) {
                pendingPaymentProofSource = ready
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, chatViewModel, uid) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    chatViewModel.setForegroundActive(true)
                    NetworkConnectivityHelper.requestRecheck()
                    tryConsumePaymentProof()
                }
                Lifecycle.Event.ON_RESUME -> {
                    chatViewModel.setForegroundActive(true)
                    NetworkConnectivityHelper.requestRecheck()
                    if (DeveloperControlStore.canPublishToGlobalCloud(appContext) &&
                        !GymAuthManager.isCurrentUserEmailVerified(appContext)
                    ) {
                        navScope.launch {
                            GymAuthManager.refreshCurrentUserToken(appContext)
                        }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    chatViewModel.setForegroundActive(false)
                    PaymentProofFollowUpPrefs.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            chatViewModel.setForegroundActive(true)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            chatViewModel.setForegroundActive(false)
        }
    }

    val qrAttendanceViewModel: QrAttendanceViewModel = viewModel(
        key = "qr_$uid",
        factory = viewModelFactory { initializer { QrAttendanceViewModel(repository, uid) } }
    )
    val membershipViewModel: MembershipViewModel = viewModel(
        key = "mem_$uid",
        factory = viewModelFactory { initializer { MembershipViewModel(repository, uid) } }
    )
    val nutritionViewModel: NutritionGoalsViewModel = viewModel(
        key = "nut_$uid",
        factory = viewModelFactory { initializer { NutritionGoalsViewModel(repository, uid, appContext) } }
    )
    val announcementsViewModel: AnnouncementsViewModel = viewModel(
        key = "ann_$uid",
        factory = viewModelFactory { initializer { AnnouncementsViewModel(repository) } }
    )
    val notificationsViewModel: NotificationsViewModel = viewModel(
        key = "notif_$uid",
        factory = viewModelFactory { initializer { NotificationsViewModel(repository, uid, appContext) } }
    )
    val profileViewModel: ProfileViewModel = viewModel(
        key = "prof_$uid",
        factory = viewModelFactory { initializer { ProfileViewModel(repository, uid) } }
    )
    val creatorAiViewModel: CreatorAiViewModel = viewModel(
        key = "ai_$uid",
        factory = viewModelFactory { initializer { CreatorAiViewModel(appContext, uid) } }
    )

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val announcementsState by announcementsViewModel.uiState.collectAsStateWithLifecycle()
    val seenHubState by com.example.features.announcements.ActivityHubSeenStore.state.collectAsStateWithLifecycle()
    val notifPrefs by notificationsViewModel.preferences.collectAsStateWithLifecycle()
    LaunchedEffect(uid) {
        NotificationHelper.ensureChannels(appContext)
        com.example.features.announcements.ActivityHubSeenStore.ensureLoaded(appContext)
    }
    LaunchedEffect(
        uid,
        homeState.member?.stats?.currentStreakDays,
        homeState.todayAttendance,
        notifPrefs
    ) {
        val currentMember = homeState.member
        if (currentMember != null) {
            val todayKey = if (homeState.todayAttendance == TodayAttendanceState.CHECKED_IN) {
                repository.todayDateKey()
            } else {
                ""
            }
            SmartReminderScheduler.syncTelemetry(
                context = appContext,
                uid = uid,
                lastCheckInDateKey = todayKey,
                currentStreakDays = currentMember.stats.currentStreakDays
            )
            SmartReminderScheduler.syncPrefs(
                context = appContext,
                uid = uid,
                attendanceReminders = notifPrefs.attendanceReminders,
                nutritionGoalReminders = notifPrefs.nutritionGoalReminders,
                hydrationNudgeEnabled = notifPrefs.hydrationNudgeEnabled,
                streakAtRiskAlertEnabled = notifPrefs.streakAtRiskAlertEnabled,
                workoutReminderHour = notifPrefs.workoutReminderHour
            )
        }
    }
    LaunchedEffect(pendingChatDeepLink, effectiveConfig.featureChatEnabled, isFullLockActive) {
        val deepLink = pendingChatDeepLink ?: return@LaunchedEffect
        if (isFullLockActive) return@LaunchedEffect
        if (!effectiveConfig.featureChatEnabled) {
            onConsumeChatDeepLink()
            return@LaunchedEffect
        }
        val wasInRoom = currentRoute == AppRoutes.ROUTE_CLUB_LOUNGE_ROOM ||
            currentRoute == AppRoutes.ROUTE_DIRECT_CHAT_ROOM
        val targetRoute = when {
            deepLink.roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE || !deepLink.isDirect -> {
                chatViewModel.openClubLoungeRoom()
                AppRoutes.ROUTE_CLUB_LOUNGE_ROOM
            }
            !deepLink.partnerUid.isNullOrBlank() -> {
                chatViewModel.openDirectThread(
                    ChatMemberSummary(
                        userId = deepLink.partnerUid,
                        memberName = deepLink.partnerName?.ifBlank { "Club Member" } ?: "Club Member"
                    )
                )
                AppRoutes.ROUTE_DIRECT_CHAT_ROOM
            }
            else -> AppRoutes.ROUTE_MEMBER_CHAT
        }
        navController.navigate(targetRoute) {
            if (wasInRoom && currentRoute != null) {
                popUpTo(currentRoute) { inclusive = true }
            }
            launchSingleTop = true
        }
        onConsumeChatDeepLink()
    }
    LaunchedEffect(uid, homeState.member != null, homeState.membership != null) {
        val currentMembership = homeState.membership
        if (homeState.member != null && currentMembership != null) {
            notificationsViewModel.evaluateSessionNudges(
                context = appContext,
                checkedInToday = homeState.todayAttendance == TodayAttendanceState.CHECKED_IN,
                daysRemaining = currentMembership.currentCycle.daysRemaining,
                isExpiringOrOverdue = currentMembership.status != MembershipStatus.ACTIVE
            )
        }
    }

    // Scheduled Sound Broadcast Delivery
    LaunchedEffect(
        uid,
        effectiveConfig.broadcastId,
        effectiveConfig.broadcastScheduleMs,
        effectiveConfig.broadcastNotificationTitle,
        effectiveConfig.broadcastNotificationBody,
        effectiveConfig.broadcastChannelType,
        effectiveConfig.broadcastSoundEnabled
    ) {
        val bcId = effectiveConfig.broadcastId.trim()
        if (bcId.isBlank() || DeveloperControlStore.hasDeliveredBroadcast(appContext, bcId)) {
            return@LaunchedEffect
        }
        val title = effectiveConfig.broadcastNotificationTitle.trim()
        val body = effectiveConfig.broadcastNotificationBody.trim()
        if (title.isBlank() && body.isBlank()) return@LaunchedEffect

        val waitMs = (effectiveConfig.broadcastScheduleMs - System.currentTimeMillis()).coerceAtLeast(0L)
        if (waitMs > 0L) {
            delay(waitMs)
        }
        if (!DeveloperControlStore.hasDeliveredBroadcast(appContext, bcId)) {
            DeveloperControlStore.markBroadcastDelivered(appContext, bcId)
            val resolvedChannel = when {
                effectiveConfig.broadcastSoundEnabled -> NotificationHelper.CHANNEL_BROADCAST_SOUND
                effectiveConfig.broadcastChannelType == "REMINDERS" -> NotificationHelper.CHANNEL_REMINDERS
                else -> NotificationHelper.CHANNEL_CLUB
            }
            NotificationHelper.showSystemNotification(
                context = appContext,
                channelId = resolvedChannel,
                notificationId = bcId.hashCode(),
                title = title.ifBlank { "GymSlot Announcement" },
                body = body,
                priority = if (effectiveConfig.broadcastSoundEnabled) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                },
                playSound = effectiveConfig.broadcastSoundEnabled
            )
        }
    }

    // Independent timed promotional popup scheduler with picture preloading before display
    LaunchedEffect(
        uid,
        effectiveConfig.featurePopupsEnabled,
        effectiveConfig.donatePopup,
        effectiveConfig.tellUsPopup,
        effectiveConfig.customPopups,
        isFullLockActive,
        appUpdateState.shouldShowAutoUpdateDialog,
        showPinGate,
        isInDeveloperStudio
    ) {
        if (isFullLockActive || appUpdateState.shouldShowAutoUpdateDialog || showPinGate || isInDeveloperStudio) {
            return@LaunchedEffect
        }
        val candidate = DeveloperControlStore.evaluateAndSelectPopup(appContext) ?: return@LaunchedEffect
        val preloadDeferred = if (candidate.imageUrl.isNotBlank()) {
            async(Dispatchers.IO) {
                withTimeoutOrNull(20_000L) {
                    runCatching {
                        val loader = AppMediaConfig.getImageLoader(appContext)
                        val request = ImageRequest.Builder(appContext)
                            .data(candidate.imageUrl.trim())
                            .allowHardware(false)
                            .build()
                        loader.execute(request) is SuccessResult
                    }.getOrDefault(false)
                } ?: false
            }
        } else {
            null
        }
        val waitSec = candidate.delaySeconds.coerceAtLeast(0)
        delay(waitSec * 1000L)
        preloadDeferred?.await()
        val latestCfg = DeveloperControlStore.state.value.effectiveConfig
        if (!latestCfg.isFullLockActiveNow() &&
            !AppUpdateManager.state.value.shouldShowAutoUpdateDialog &&
            DeveloperControlStore.state.value.activeTimedPopupId == null
        ) {
            DeveloperControlStore.showTimedPopupAndRecord(appContext, candidate.id)
        }
    }

    fun navigateToMemberTab(route: String) {
        navController.navigate(route) {
            popUpTo(AppRoutes.ROUTE_MEMBER_HOME) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun tabIndex(route: String?): Int =
        memberBottomTabs.indexOfFirst { it.route == route }

    // Evaluate one-time Google-style What's New Spotlight and NEW tab badge
    val featureIntro = effectiveConfig.featureIntro
    val introTarget = featureIntro.resolvedTarget()
    LaunchedEffect(
        uid,
        featureIntro,
        currentRoute,
        isFullLockActive,
        isBlurredOnCurrentScreen,
        appUpdateState.shouldShowAutoUpdateDialog,
        showPinGate,
        isInDeveloperStudio,
        studioState.activeTimedPopupId,
        studioState.activeProUpgradeRequest,
        pendingPaymentProofSource
    ) {
        if (featureIntro.enabled && featureIntro.showNavBadge && currentRoute != null) {
            val visitedTarget = currentRoute == introTarget.route ||
                (introTarget.bottomTabRoute != null && currentRoute == introTarget.bottomTabRoute && introTarget.route == introTarget.bottomTabRoute)
            if (visitedTarget && !DeveloperControlStore.hasSeenFeatureIntroBadge(appContext, uid, featureIntro.campaignId)) {
                DeveloperControlStore.markFeatureIntroBadgeSeen(appContext, uid, featureIntro.campaignId)
                introBadgeVersion += 1
            }
        }
        if (featureIntro.isReadyToShow() &&
            !isFullLockActive &&
            !isBlurredOnCurrentScreen &&
            !appUpdateState.shouldShowAutoUpdateDialog &&
            !showPinGate &&
            !isInDeveloperStudio &&
            studioState.activeTimedPopupId == null &&
            studioState.activeProUpgradeRequest == null &&
            pendingPaymentProofSource == null &&
            activeLiveFeatureIntro == null &&
            !DeveloperControlStore.hasSeenFeatureIntro(appContext, uid, featureIntro.campaignId)
        ) {
            delay(550L)
            val latest = DeveloperControlStore.state.value
            val latestIntro = latest.effectiveConfig.featureIntro
            if (latestIntro.isReadyToShow() &&
                !latest.effectiveConfig.isFullLockActiveNow() &&
                latest.activeTimedPopupId == null &&
                latest.activeProUpgradeRequest == null &&
                !DeveloperControlStore.hasSeenFeatureIntro(appContext, uid, latestIntro.campaignId)
            ) {
                activeLiveFeatureIntro = latestIntro
            }
        }
    }

    val activeNewTabRoute = remember(
        uid,
        featureIntro,
        introBadgeVersion
    ) {
        if (featureIntro.enabled &&
            featureIntro.showNavBadge &&
            !DeveloperControlStore.hasSeenFeatureIntroBadge(appContext, uid, featureIntro.campaignId)
        ) {
            featureIntro.resolvedTarget().bottomTabRoute
        } else {
            null
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = showBottomBar && useNavigationRail,
                enter = slideInHorizontally(tween(200)) { -it } + fadeIn(tween(180)),
                exit = slideOutHorizontally(tween(160)) { -it } + fadeOut(tween(150))
            ) {
                MemberNavigationRail(
                    currentRoute = currentRoute,
                    onNavigate = ::navigateToMemberTab,
                    chatUnreadCount = if (effectiveConfig.featureChatEnabled) chatUiState.totalUnreadCount else 0,
                    newBadgeRoute = activeNewTabRoute,
                    newBadgeLabel = featureIntro.badgeLabel
                )
            }

            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                contentWindowInsets = if (showBottomBar) WindowInsets.statusBars else WindowInsets(0, 0, 0, 0),
                floatingActionButton = {
                    val showAskAiFab = effectiveConfig.aiAssistantEnabled &&
                        !isFullLockActive &&
                        !isBlurredOnCurrentScreen &&
                        !isInDeveloperStudio &&
                        !showPinGate &&
                        currentRoute in setOf(
                            AppRoutes.ROUTE_LEADERBOARD,
                            AppRoutes.ROUTE_DAILY_GOALS
                        )
                    AnimatedVisibility(
                        visible = showAskAiFab,
                        enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                        exit = scaleOut(tween(150)) + fadeOut(tween(150))
                    ) {
                        val semantic = LocalGymSemanticColors.current
                        ExtendedFloatingActionButton(
                            onClick = {
                                navController.navigate(AppRoutes.ROUTE_CREATOR_AI) {
                                    launchSingleTop = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Ask AI"
                                )
                            },
                            text = {
                                Text(
                                    text = "Ask AI",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            shape = CircleShape,
                            containerColor = semantic.infoCyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                            modifier = Modifier.testTag("global_ask_ai_fab")
                        )
                    }
                },
                bottomBar = {
                    AnimatedVisibility(
                        visible = showBottomBar && !useNavigationRail,
                        enter = slideInVertically(tween(200)) { it } + fadeIn(tween(180)),
                        exit = slideOutVertically(tween(160)) { it } + fadeOut(tween(150))
                    ) {
                        MemberBottomBar(
                            currentRoute = currentRoute,
                            onNavigate = ::navigateToMemberTab,
                            chatUnreadCount = if (effectiveConfig.featureChatEnabled) chatUiState.totalUnreadCount else 0,
                            newBadgeRoute = activeNewTabRoute,
                            newBadgeLabel = featureIntro.badgeLabel
                        )
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (effectiveConfig.isTickerActiveNow() && !isFullLockActive && !isInDeveloperStudio) {
                        RemoteTopAnnouncementTicker(
                            text = effectiveConfig.tickerText,
                            accentHex = effectiveConfig.tickerAccentHex
                        )
                    }

                    AnimatedVisibility(
                        visible = !isInternetOnline &&
                            !isFullLockActive &&
                            !isInDeveloperStudio &&
                            currentRoute != AppRoutes.ROUTE_CREATOR_AI
                    ) {
                        OfflineStatusBanner(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            onRetryCheck = { NetworkConnectivityHelper.requestRecheck() },
                            testTag = "global_offline_status_banner"
                        )
                    }

                    val screenBlurModifier = if (
                        isBlurredOnCurrentScreen &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    ) {
                        Modifier.blur(18.dp)
                    } else {
                        Modifier
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        NavHost(
                            navController = navController,
                            // [ARCHIVED: Admin Portal] startDestination = if (isBackendAdminAuthorized) AppRoutes.ROUTE_ADMIN_PORTAL else AppRoutes.ROUTE_MEMBER_HOME,
                            startDestination = AppRoutes.ROUTE_MEMBER_HOME,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(screenBlurModifier),
                        enterTransition = {
                            val fromIdx = tabIndex(initialState.destination.route)
                            val toIdx = tabIndex(targetState.destination.route)
                            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                val dir = if (toIdx > fromIdx) 1 else -1
                                AppMotionSpecs.tabEnter(dir)
                            } else {
                                AppMotionSpecs.pushEnter()
                            }
                        },
                        exitTransition = {
                            val fromIdx = tabIndex(initialState.destination.route)
                            val toIdx = tabIndex(targetState.destination.route)
                            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                val dir = if (toIdx > fromIdx) 1 else -1
                                AppMotionSpecs.tabExit(dir)
                            } else {
                                AppMotionSpecs.pushExit()
                            }
                        },
                        popEnterTransition = {
                            val fromIdx = tabIndex(initialState.destination.route)
                            val toIdx = tabIndex(targetState.destination.route)
                            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                val dir = if (toIdx > fromIdx) 1 else -1
                                AppMotionSpecs.tabEnter(dir)
                            } else {
                                AppMotionSpecs.popEnter()
                            }
                        },
                        popExitTransition = {
                            val fromIdx = tabIndex(initialState.destination.route)
                            val toIdx = tabIndex(targetState.destination.route)
                            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                val dir = if (toIdx > fromIdx) 1 else -1
                                AppMotionSpecs.tabExit(dir)
                            } else {
                                AppMotionSpecs.popExit()
                            }
                        }
                    ) {
                composable(AppRoutes.ROUTE_MEMBER_HOME) {
                    val unseenStoriesCount = chatUiState.rankedStories.count {
                        !it.isMine && !seenHubState.isStorySeen(uid, it.storyId)
                    }
                    val releaseKey = appUpdateState.release?.version?.ifBlank { appUpdateState.minRequiredVersion }.orEmpty()
                    val unseenUpdateCount = if (
                        appUpdateState.hasNewerRelease && !seenHubState.isUpdateSeen(uid, releaseKey)
                    ) 1 else 0
                    val introCampaignId = effectiveConfig.featureIntro.campaignId.ifBlank { "default_intro" }
                    val unseenIntroCount = if (
                        effectiveConfig.featureIntro.isReadyToShow() &&
                        !seenHubState.isFeatureIntroSeen(uid, introCampaignId)
                    ) 1 else 0
                    val unseenAnnouncementsCount = announcementsState.allAnnouncements.count {
                        !seenHubState.isAnnouncementSeen(uid, it.id)
                    }
                    val ringBadge = chatUiState.totalUnreadCount +
                        unseenStoriesCount +
                        unseenUpdateCount +
                        unseenIntroCount +
                        unseenAnnouncementsCount
                    MemberHomeScreen(
                        viewModel = homeViewModel,
                        onNavigateToQrAttendance = { navController.navigate(AppRoutes.ROUTE_QR_ATTENDANCE) },
                        onNavigateToMembership = { navController.navigate(AppRoutes.ROUTE_MY_MEMBERSHIP) },
                        onNavigateToGoals = { navigateToMemberTab(AppRoutes.ROUTE_DAILY_GOALS) },
                        onNavigateToLeaderboard = { navigateToMemberTab(AppRoutes.ROUTE_LEADERBOARD) },
                        onNavigateToAnnouncements = { navController.navigate(AppRoutes.ROUTE_ANNOUNCEMENTS) },
                        onNavigateToProfile = { navigateToMemberTab(AppRoutes.ROUTE_MEMBER_PROFILE) },
                        updateState = appUpdateState,
                        onNavigateToAppUpdates = { AppUpdateManager.openUpdateDialog() },
                        onDismissUpdateBanner = { AppUpdateManager.dismissHomeBanner() },
                        remoteConfig = effectiveConfig,
                        shouldAutoPeekRank = !hasAutoPeekedRankThisLaunch,
                        onAutoPeekRankCompleted = { hasAutoPeekedRankThisLaunch = true },
                        ringBadgeCount = ringBadge
                    )
                }

                composable(AppRoutes.ROUTE_LEADERBOARD) {
                    if (effectiveConfig.featureLeaderboardEnabled) {
                        LeaderboardScreen(
                            viewModel = leaderboardViewModel,
                            remoteConfig = effectiveConfig
                        )
                    } else {
                        FeaturePausedPlaceholder(
                            title = "Leaderboard Paused",
                            subtitle = "Club rankings are temporarily paused by club management.",
                            onAction = { navigateToMemberTab(AppRoutes.ROUTE_MEMBER_HOME) }
                        )
                    }
                }

                composable(route = AppRoutes.ROUTE_MEMBER_CHAT) {
                        ChatsHubScreen(
                            viewModel = chatViewModel,
                            onOpenClubLounge = {
                                chatViewModel.openClubLoungeRoom()
                                navController.navigate(AppRoutes.ROUTE_CLUB_LOUNGE_ROOM) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenDirectThread = { thread ->
                                chatViewModel.openDirectThreadFromRow(thread)
                                navController.navigate(AppRoutes.ROUTE_DIRECT_CHAT_ROOM) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenNewDirectPartner = { member ->
                                chatViewModel.openDirectThread(member)
                                navController.navigate(AppRoutes.ROUTE_DIRECT_CHAT_ROOM) {
                                    launchSingleTop = true
                                }
                            },
                            remoteConfig = effectiveConfig,
                            onOpenCreatorAi = {
                                navController.navigate(AppRoutes.ROUTE_CREATOR_AI) {
                                    launchSingleTop = true
                                }
                            }
                        )
                }

                composable(route = AppRoutes.ROUTE_CLUB_LOUNGE_ROOM) {
                        ChatRoomScreen(
                            viewModel = chatViewModel,
                            isClubLounge = true,
                            onNavigateBack = {
                                chatViewModel.closeActiveRoom()
                                navController.popBackStack()
                            }
                        )
                }

                composable(route = AppRoutes.ROUTE_DIRECT_CHAT_ROOM) {
                        ChatRoomScreen(
                            viewModel = chatViewModel,
                            isClubLounge = false,
                            onNavigateBack = {
                                chatViewModel.closeActiveRoom()
                                navController.popBackStack()
                            }
                        )
                }

                composable(route = AppRoutes.ROUTE_QR_ATTENDANCE) {
                    if (effectiveConfig.featureQrCheckInEnabled) {
                        QrAttendanceScreen(
                            viewModel = qrAttendanceViewModel,
                            onNavigateBack = { navController.popBackStack() },
                            remoteConfig = effectiveConfig
                        )
                    } else {
                        FeaturePausedPlaceholder(
                            title = "QR Check-In Paused",
                            subtitle = "Entrance QR check-in is temporarily paused.",
                            onAction = { navController.popBackStack() }
                        )
                    }
                }

            composable(AppRoutes.ROUTE_DAILY_GOALS) {
                if (effectiveConfig.featureNutritionEnabled) {
                    DailyGoalsScreen(
                        viewModel = nutritionViewModel,
                        remoteConfig = effectiveConfig
                    )
                } else {
                    FeaturePausedPlaceholder(
                        title = "Nutrition Paused",
                        subtitle = "Daily Nutrition & Hydration goals are temporarily paused.",
                        onAction = { navigateToMemberTab(AppRoutes.ROUTE_MEMBER_HOME) }
                    )
                }
            }

            composable(AppRoutes.ROUTE_MEMBER_PROFILE) {
                MemberProfileScreen(
                    profileViewModel = profileViewModel,
                    notificationsViewModel = notificationsViewModel,
                    currentThemeMode = currentThemeMode,
                    onChangeThemeMode = onChangeThemeMode,
                    onNavigateToMembership = { navController.navigate(AppRoutes.ROUTE_MY_MEMBERSHIP) },
                    onNavigateToAchievements = {
                        navController.navigate(AppRoutes.ROUTE_ACHIEVEMENTS) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToAppUpdates = {
                        AppUpdateManager.openUpdateDialog()
                        if (!appUpdateState.hasNewerRelease) {
                            profileViewModel.checkForAppUpdates(context)
                        }
                    },
                    remoteConfig = effectiveConfig,
                    onOpenDeveloperPinGate = openHiddenDeveloperGate,
                    onLogout = {
                        authViewModel.signOut(context)
                    }
                )
            }

            composable(route = AppRoutes.ROUTE_ACHIEVEMENTS) {
                val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
                AchievementsScreen(
                    badges = profileState.badges.ifEmpty { homeState.badges },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(route = AppRoutes.ROUTE_MY_MEMBERSHIP) {
                MyMembershipScreen(
                    viewModel = membershipViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    remoteConfig = effectiveConfig
                )
            }

            composable(
                route = AppRoutes.ROUTE_ANNOUNCEMENTS,
                enterTransition = { AppMotionSpecs.ringHubEnter() },
                exitTransition = { AppMotionSpecs.pushExit() },
                popEnterTransition = { AppMotionSpecs.popEnter() },
                popExitTransition = { AppMotionSpecs.ringHubExit() }
            ) {
                AnnouncementsScreen(
                    viewModel = announcementsViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    chatState = chatUiState,
                    currentUserId = uid,
                    featureIntro = effectiveConfig.featureIntro,
                    appUpdateState = appUpdateState,
                    onMarkAllChatsRead = { chatViewModel.markAllNotificationsRead() },
                    onLoadStoryVideo = { storyId -> chatViewModel.loadStoryVideoFile(appContext, storyId) },
                    onToggleStoryLike = { story -> chatViewModel.toggleStoryLike(story) },
                    onToggleStorySubscribe = { authorUid -> chatViewModel.toggleSubscribeAuthor(authorUid) },
                    onDeleteStory = { storyId -> chatViewModel.deleteClubStory(storyId) },
                    onRecordStoryView = { story -> chatViewModel.recordStoryView(story) },
                    onOpenClubLounge = {
                        chatViewModel.openClubLoungeRoom()
                        navController.navigate(AppRoutes.ROUTE_CLUB_LOUNGE_ROOM) {
                            launchSingleTop = true
                        }
                    },
                    onOpenDirectThread = { thread ->
                        chatViewModel.openDirectThreadFromRow(thread)
                        navController.navigate(AppRoutes.ROUTE_DIRECT_CHAT_ROOM) {
                            launchSingleTop = true
                        }
                    },
                    onOpenUpdatesDialog = { AppUpdateManager.openUpdateDialog() },
                    onOpenFeatureIntroTarget = { target ->
                        when {
                            target == com.example.remote.FeatureIntroTarget.AI ->
                                navController.navigate(AppRoutes.ROUTE_CREATOR_AI) { launchSingleTop = true }
                            target.bottomTabRoute != null -> navigateToMemberTab(target.bottomTabRoute)
                            target.route != null -> navController.navigate(target.route) { launchSingleTop = true }
                            else -> navController.popBackStack()
                        }
                    }
                )
            }

            composable(
                route = AppRoutes.ROUTE_CREATOR_AI,
                enterTransition = { AppMotionSpecs.aiOrbEnter() },
                exitTransition = { AppMotionSpecs.pushExit() },
                popEnterTransition = { AppMotionSpecs.popEnter() },
                popExitTransition = { AppMotionSpecs.aiOrbExit() }
            ) {
                if (effectiveConfig.aiAssistantEnabled || isProMember) {
                    CreatorAiAssistantScreen(
                        viewModel = creatorAiViewModel,
                        remoteConfig = effectiveConfig,
                        onNavigateBack = { navController.popBackStack() }
                    )
                } else {
                    AiPausedScreen(
                        title = effectiveConfig.aiPausedTitle,
                        message = effectiveConfig.aiPausedMessage,
                        onNavigateBack = { navController.popBackStack() },
                        showUpgradeToPro = effectiveConfig.proConfig.isTriggerEnabled(
                            ProRestrictionTrigger.AI_PAUSED
                        ),
                        upgradeCtaLabel = effectiveConfig.proConfig.ctaLabel.ifBlank { "Upgrade to Pro" },
                        onUpgradeToPro = {
                            DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.AI_PAUSED)
                        }
                    )
                }
            }

            composable(
                route = AppRoutes.ROUTE_DEVELOPER_STUDIO,
                enterTransition = { AppMotionSpecs.modalSheetEnter() },
                popExitTransition = { AppMotionSpecs.modalSheetExit() }
            ) {
                DisposableEffect(Unit) {
                    onDispose {
                        DeveloperControlStore.lockStudioSession()
                    }
                }
                DeveloperStudioScreen(
                    studioState = studioState,
                    updaterState = appUpdateState,
                    isCloudPublishAuthorized = DeveloperControlStore.canPublishToGlobalCloud(context),
                    signedInEmail = userEmail,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            /* [ARCHIVED: Admin Portal] Moved to archived/admin_portal/
            composable(AppRoutes.ROUTE_ADMIN_PORTAL) { ... }
            */
            }

                        if (isBlurredOnCurrentScreen) {
                            ConstructionBlurOverlay(
                                layer = effectiveConfig.blurredConstructionConfig,
                                config = effectiveConfig,
                                onSilentSevenTap = openHiddenDeveloperGate,
                                showUpgradeToPro = effectiveConfig.proConfig.isTriggerEnabled(
                                    ProRestrictionTrigger.CONSTRUCTION_BLUR
                                ),
                                upgradeCtaLabel = effectiveConfig.proConfig.ctaLabel.ifBlank { "Upgrade to Pro" },
                                onUpgradeToPro = {
                                    DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.CONSTRUCTION_BLUR)
                                }
                            )
                        }
                    }
                }
            }
        }

        val activeToast = chatUiState.inAppToast
        AnimatedVisibility(
            visible = activeToast != null && effectiveConfig.featureChatEnabled && !isFullLockActive,
            enter = slideInVertically(tween(220)) { -it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(200)) { -it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            if (activeToast != null) {
                ChatInAppNotificationToast(
                    toast = activeToast,
                    onTap = {
                        chatViewModel.dismissToast()
                        val wasInRoom = currentRoute == AppRoutes.ROUTE_CLUB_LOUNGE_ROOM ||
                            currentRoute == AppRoutes.ROUTE_DIRECT_CHAT_ROOM
                        val targetRoute = if (activeToast.roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
                            chatViewModel.openClubLoungeRoom()
                            AppRoutes.ROUTE_CLUB_LOUNGE_ROOM
                        } else if (activeToast.partner != null) {
                            chatViewModel.openDirectThread(activeToast.partner)
                            AppRoutes.ROUTE_DIRECT_CHAT_ROOM
                        } else {
                            AppRoutes.ROUTE_MEMBER_CHAT
                        }
                        navController.navigate(targetRoute) {
                            if (wasInRoom && currentRoute != null) {
                                popUpTo(currentRoute) { inclusive = true }
                            }
                            launchSingleTop = true
                        }
                    },
                    onDismiss = { chatViewModel.dismissToast() }
                )
            }
        }

        // Priority Full-Screen Lock Overlay
        if (isFullLockActive && !isInDeveloperStudio) {
            FullScreenLockOverlay(
                layer = effectiveConfig.fullLockConfig,
                config = effectiveConfig,
                onSilentSevenTap = openHiddenDeveloperGate
            )
        }
    }

    val activeTimedPopup = studioState.activeTimedPopup
    val isTimedPreview = studioState.isTimedPopupPreviewFromStudio
    if (activeTimedPopup != null &&
        (isTimedPreview || (
            !isFullLockActive &&
                !appUpdateState.shouldShowAutoUpdateDialog &&
                !isInDeveloperStudio &&
                !showPinGate &&
                pendingPaymentProofSource == null
            )) &&
        studioState.activeProUpgradeRequest == null
    ) {
        TimedPromotionalPopupDialog(
            popup = activeTimedPopup,
            remoteConfig = effectiveConfig,
            isPreviewFromStudio = isTimedPreview,
            onDismiss = { DeveloperControlStore.dismissActiveTimedPopup() }
        )
    }

    if (appUpdateState.shouldShowAutoUpdateDialog) {
        AutoUpdateDialog(
            state = appUpdateState,
            onDismiss = { AppUpdateManager.dismissAutoUpdateDialog() }
        )
    }

    if (showPinGate) {
        HiddenPinGateDialog(
            onUnlocked = {
                showPinGate = false
                navController.navigate(AppRoutes.ROUTE_DEVELOPER_STUDIO) {
                    launchSingleTop = true
                }
            },
            onDismiss = { showPinGate = false }
        )
    }

    val activeProRequest = studioState.activeProUpgradeRequest
    if (activeProRequest != null && (!isFullLockActive || activeProRequest.isPreviewFromStudio || isInDeveloperStudio)) {
        ProUpgradePopupDialog(
            request = activeProRequest,
            remoteConfig = effectiveConfig,
            currentUid = uid,
            onDismiss = { DeveloperControlStore.dismissProUpgradePopup() }
        )
    }

    val isPaymentProofPreview = studioState.isPaymentProofPreviewActive
    val proofSource = when {
        isPaymentProofPreview -> com.example.remote.PaymentFollowUpSource.PRO
        pendingPaymentProofSource != null && canShowPaymentProofNow -> pendingPaymentProofSource
        else -> null
    }
    if (proofSource != null && activeProRequest == null && (!isTimedPreview && activeTimedPopup == null)) {
        PaymentProofFollowUpDialog(
            source = proofSource,
            remoteConfig = effectiveConfig,
            isPreviewFromStudio = isPaymentProofPreview,
            onDismiss = {
                if (isPaymentProofPreview) {
                    DeveloperControlStore.dismissPaymentProofPreview()
                } else {
                    pendingPaymentProofSource = null
                }
            }
        )
    }

    val isPreviewIntro = studioState.isFeatureIntroPreviewActive
    val introToShow = when {
        isPreviewIntro -> effectiveConfig.featureIntro
        activeLiveFeatureIntro != null &&
            !isFullLockActive &&
            !isBlurredOnCurrentScreen &&
            !appUpdateState.shouldShowAutoUpdateDialog &&
            !isInDeveloperStudio &&
            !showPinGate &&
            activeTimedPopup == null &&
            activeProRequest == null &&
            proofSource == null -> activeLiveFeatureIntro
        else -> null
    }
    if (introToShow != null) {
        FeatureIntroBottomSheet(
            config = introToShow,
            isPreview = isPreviewIntro,
            onPrimaryAction = { target ->
                if (isPreviewIntro) {
                    DeveloperControlStore.dismissFeatureIntroPreview()
                } else {
                    DeveloperControlStore.markFeatureIntroSeen(appContext, uid, introToShow.campaignId)
                    DeveloperControlStore.markFeatureIntroBadgeSeen(appContext, uid, introToShow.campaignId)
                    introBadgeVersion += 1
                    activeLiveFeatureIntro = null
                    target.route?.let { destination ->
                        if (destination in AppRoutes.bottomBarRoutes) {
                            navigateToMemberTab(destination)
                        } else {
                            navController.navigate(destination) {
                                launchSingleTop = true
                            }
                        }
                    }
                }
            },
            onDismiss = {
                if (isPreviewIntro) {
                    DeveloperControlStore.dismissFeatureIntroPreview()
                } else {
                    DeveloperControlStore.markFeatureIntroSeen(appContext, uid, introToShow.campaignId)
                    activeLiveFeatureIntro = null
                }
            }
        )
    }
}

@Composable
private fun FeaturePausedPlaceholder(
    title: String,
    subtitle: String,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmptyStateView(
                icon = Icons.Rounded.PauseCircleOutline,
                title = title,
                subtitle = subtitle
            )
            OutlinedButton(onClick = onAction) {
                Text("Back to Home")
            }
        }
    }
}