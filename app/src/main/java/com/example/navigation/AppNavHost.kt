package com.example.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import com.example.config.AppConfig
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
import com.example.features.attendance.QrAttendanceScreen
import com.example.features.attendance.QrAttendanceViewModel
import com.example.features.auth.AuthViewModel
import com.example.features.auth.LoginScreen
import com.example.features.auth.RegisterScreen
import com.example.features.chat.ChatDomainUtils
import com.example.features.chat.ChatInAppNotificationToast
import com.example.features.chat.ChatLocalPrefs
import com.example.features.chat.ChatRoomScreen
import com.example.features.chat.ChatsHubScreen
import com.example.features.chat.MemberChatViewModel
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
import com.example.services.GymAuthManager
import com.example.ui.theme.AppThemeMode
import com.example.updater.AppUpdateManager
import com.example.updater.AutoUpdateDialog
import com.example.updater.InAppStorefrontDialog
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private sealed class ProfileGateState {
    data object Loading : ProfileGateState()
    data class Resolved(val profile: UserProfileDoc?) : ProfileGateState()
    data class Error(val message: String) : ProfileGateState()
}

@Composable
fun ApexPulseAppNavHost(
    currentThemeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit,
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

    // Attempt Credential Manager silent auto-sign-in and check GitHub Releases metadata on launch
    LaunchedEffect(appContext) {
        AppUpdateManager.checkForUpdatesOnLaunch(appContext)
        if (safeFirebaseAuth(appContext)?.currentUser == null) {
            GymAuthManager.attemptSilentSignIn(context)
        }
    }

    if (!splashFinished) {
        SplashScreen(
            onSplashFinished = { splashFinished = true },
            modifier = modifier
        )
        return
    }

    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AuthViewModel(repository) }
        }
    )

    if (firebaseUser == null) {
        // Unauthenticated Root: strictly no authenticated ViewModels or Firestore listeners exist here
        val authNavController = rememberNavController()
        NavHost(
            navController = authNavController,
            startDestination = AppRoutes.ROUTE_LOGIN,
            modifier = modifier.fillMaxSize(),
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) }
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
        if (unauthenticatedUpdateState.isInAppStorefrontOpen) {
            InAppStorefrontDialog(
                initialUrl = unauthenticatedUpdateState.storefrontUrl,
                latestVersion = unauthenticatedUpdateState.release?.version,
                onOpenOutside = { url -> AppUpdateManager.openStorefrontInBrowser(context, url) },
                onDismiss = { AppUpdateManager.closeInAppStorefront() }
            )
        }
        return
    }

    val activeUser = firebaseUser!!
    val uid = activeUser.uid

    // Key the entire authenticated tree by uid so switching Google accounts resets all scoped ViewModels
    key(uid) {
        var retryNonce by remember { mutableStateOf(0) }
        val gateState by remember(uid, retryNonce) {
            repository.observeUserProfile(uid)
                .map<UserProfileDoc?, ProfileGateState> { ProfileGateState.Resolved(it) }
                .catch { error ->
                    emit(
                        ProfileGateState.Error(
                            error.toFriendlyFirestoreMessage("Unable to verify your member profile.")
                        )
                    )
                }
        }.collectAsStateWithLifecycle(initialValue = ProfileGateState.Loading)

        // [ARCHIVED: Admin Portal]
        // val isBackendAdminState by remember(uid) {
        //     adminRepository.observeIsAdminAuthorized(uid)
        //         .map<Boolean, Boolean?> { it }
        //         .catch { emit(false) }
        // }.collectAsStateWithLifecycle(initialValue = null)

        when (val currentGate = gateState) {
            ProfileGateState.Loading -> {
                ClearLoadingScreen(
                    statusLabel = "Signing in",
                    modifier = modifier
                )
            }

            is ProfileGateState.Error -> {
                Box(
                    modifier = modifier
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
                            text = currentGate.message,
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

            is ProfileGateState.Resolved -> {
                val profileDoc = currentGate.profile
                if (profileDoc == null) {
                    LaunchedEffect(uid) {
                        authViewModel.prefillRegistrationFromUser(
                            displayName = activeUser.displayName.orEmpty(),
                            email = activeUser.email.orEmpty()
                        )
                    }
                    RegisterScreen(
                        viewModel = authViewModel,
                        isAuthenticatedOnboarding = true,
                        onRegistrationSuccess = { /* Snapshot listener advances automatically */ },
                        onNavigateBack = { authViewModel.signOut(context) },
                        modifier = modifier
                    )
                } else {
                    AuthenticatedMemberNavShell(
                        uid = uid,
                        userEmail = activeUser.email.orEmpty(),
                        // [ARCHIVED: Admin Portal] isBackendAdminAuthorized = resolvedAdmin
                        repository = repository,
                        authViewModel = authViewModel,
                        currentThemeMode = currentThemeMode,
                        onChangeThemeMode = onChangeThemeMode,
                        modifier = modifier
                    )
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
    onPreviewSignOut: (() -> Unit)? = null,
    currentThemeMode: AppThemeMode,
    onChangeThemeMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in AppRoutes.bottomBarRoutes
    val appUpdateState by AppUpdateManager.state.collectAsStateWithLifecycle()
    val chatPrefs = remember(appContext, uid) { ChatLocalPrefs(appContext, uid) }

    // Authenticated ViewModels strictly scoped to the verified Google user UID
    val homeViewModel: HomeDashboardViewModel = viewModel(
        key = "home_$uid",
        factory = viewModelFactory { initializer { HomeDashboardViewModel(repository, uid) } }
    )
    val leaderboardViewModel: LeaderboardViewModel = viewModel(
        key = "lb_$uid",
        factory = viewModelFactory { initializer { LeaderboardViewModel(repository, uid) } }
    )
    val chatViewModel: MemberChatViewModel = viewModel(
        key = "chat_$uid",
        factory = viewModelFactory { initializer { MemberChatViewModel(repository, uid, chatPrefs) } }
    )
    val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, chatViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> chatViewModel.setForegroundActive(true)
                Lifecycle.Event.ON_STOP -> chatViewModel.setForegroundActive(false)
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
        factory = viewModelFactory { initializer { NutritionGoalsViewModel(repository, uid) } }
    )
    val announcementsViewModel: AnnouncementsViewModel = viewModel(
        key = "ann_$uid",
        factory = viewModelFactory { initializer { AnnouncementsViewModel(repository) } }
    )
    val notificationsViewModel: NotificationsViewModel = viewModel(
        key = "notif_$uid",
        factory = viewModelFactory { initializer { NotificationsViewModel(repository, uid) } }
    )
    val profileViewModel: ProfileViewModel = viewModel(
        key = "prof_$uid",
        factory = viewModelFactory { initializer { ProfileViewModel(repository, uid) } }
    )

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
                    chatUnreadCount = chatUiState.totalUnreadCount
                )
            }

            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                contentWindowInsets = if (showBottomBar) WindowInsets.statusBars else WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    AnimatedVisibility(
                        visible = showBottomBar && !useNavigationRail,
                        enter = slideInVertically(tween(200)) { it } + fadeIn(tween(180)),
                        exit = slideOutVertically(tween(160)) { it } + fadeOut(tween(150))
                    ) {
                        MemberBottomBar(
                            currentRoute = currentRoute,
                            onNavigate = ::navigateToMemberTab,
                            chatUnreadCount = chatUiState.totalUnreadCount
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    // [ARCHIVED: Admin Portal] startDestination = if (isBackendAdminAuthorized) AppRoutes.ROUTE_ADMIN_PORTAL else AppRoutes.ROUTE_MEMBER_HOME,
                    startDestination = AppRoutes.ROUTE_MEMBER_HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    enterTransition = {
                        val fromIdx = tabIndex(initialState.destination.route)
                        val toIdx = tabIndex(targetState.destination.route)
                        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                            val dir = if (toIdx > fromIdx) 1 else -1
                            slideInHorizontally(tween(220)) { (it / 6) * dir } + fadeIn(tween(200))
                        } else {
                            fadeIn(animationSpec = tween(210))
                        }
                    },
                    exitTransition = {
                        val fromIdx = tabIndex(initialState.destination.route)
                        val toIdx = tabIndex(targetState.destination.route)
                        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                            val dir = if (toIdx > fromIdx) -1 else 1
                            slideOutHorizontally(tween(190)) { (it / 6) * dir } + fadeOut(tween(160))
                        } else {
                            fadeOut(animationSpec = tween(170))
                        }
                    },
                    popEnterTransition = {
                        fadeIn(animationSpec = tween(200))
                    },
                    popExitTransition = {
                        fadeOut(animationSpec = tween(170))
                    }
                ) {
                composable(AppRoutes.ROUTE_MEMBER_HOME) {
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
                        onDismissUpdateBanner = { AppUpdateManager.dismissHomeBanner() }
                    )
                }

                composable(AppRoutes.ROUTE_LEADERBOARD) {
                    LeaderboardScreen(viewModel = leaderboardViewModel)
                }

                composable(AppRoutes.ROUTE_MEMBER_CHAT) {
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
                        }
                    )
                }

                composable(
                    route = AppRoutes.ROUTE_CLUB_LOUNGE_ROOM,
                    enterTransition = { slideInHorizontally(tween(240)) { it } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(240)) { it } + fadeOut(tween(180)) }
                ) {
                    ChatRoomScreen(
                        viewModel = chatViewModel,
                        isClubLounge = true,
                        onNavigateBack = {
                            chatViewModel.closeActiveRoom()
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = AppRoutes.ROUTE_DIRECT_CHAT_ROOM,
                    enterTransition = { slideInHorizontally(tween(240)) { it } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(240)) { it } + fadeOut(tween(180)) }
                ) {
                    ChatRoomScreen(
                        viewModel = chatViewModel,
                        isClubLounge = false,
                        onNavigateBack = {
                            chatViewModel.closeActiveRoom()
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = AppRoutes.ROUTE_QR_ATTENDANCE,
                    enterTransition = { slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(200)) },
                    popExitTransition = { slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(170)) }
                ) {
                    QrAttendanceScreen(
                        viewModel = qrAttendanceViewModel,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

            composable(AppRoutes.ROUTE_DAILY_GOALS) {
                DailyGoalsScreen(viewModel = nutritionViewModel)
            }

            composable(AppRoutes.ROUTE_MEMBER_PROFILE) {
                MemberProfileScreen(
                    profileViewModel = profileViewModel,
                    notificationsViewModel = notificationsViewModel,
                    currentThemeMode = currentThemeMode,
                    onChangeThemeMode = onChangeThemeMode,
                    onNavigateToMembership = { navController.navigate(AppRoutes.ROUTE_MY_MEMBERSHIP) },
                    onNavigateToAppUpdates = {
                        AppUpdateManager.openUpdateDialog()
                        if (!appUpdateState.hasNewerRelease) {
                            profileViewModel.checkForAppUpdates(context)
                        }
                    },
                    isAdminAuthorized = false,
                    onNavigateToAdminPreview = {},
                    onLogout = {
                        if (onPreviewSignOut != null) {
                            onPreviewSignOut()
                        } else {
                            authViewModel.signOut(context)
                        }
                    }
                )
            }

            composable(
                route = AppRoutes.ROUTE_MY_MEMBERSHIP,
                enterTransition = { slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(200)) },
                popExitTransition = { slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(170)) }
            ) {
                MyMembershipScreen(
                    viewModel = membershipViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(
                route = AppRoutes.ROUTE_ANNOUNCEMENTS,
                enterTransition = { slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(200)) },
                popExitTransition = { slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(170)) }
            ) {
                AnnouncementsScreen(
                    viewModel = announcementsViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            /* [ARCHIVED: Admin Portal] Moved to archived/admin_portal/
            composable(AppRoutes.ROUTE_ADMIN_PORTAL) { ... }
            */
            }
        }
        }

        val activeToast = chatUiState.inAppToast
        AnimatedVisibility(
            visible = activeToast != null,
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
    }

    if (appUpdateState.shouldShowAutoUpdateDialog) {
        AutoUpdateDialog(
            state = appUpdateState,
            onDismiss = { AppUpdateManager.dismissAutoUpdateDialog() }
        )
    }

    if (appUpdateState.isInAppStorefrontOpen) {
        InAppStorefrontDialog(
            initialUrl = appUpdateState.storefrontUrl,
            latestVersion = appUpdateState.release?.version,
            onOpenOutside = { url -> AppUpdateManager.openStorefrontInBrowser(context, url) },
            onDismiss = { AppUpdateManager.closeInAppStorefront() }
        )
    }
}
