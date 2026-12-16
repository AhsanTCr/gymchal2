package com.example.features.profile

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.AppConfig
import com.example.database.AppConfigDoc
import com.example.database.AttendanceRecordDoc
import com.example.database.ClubStoryDoc
import com.example.database.DailyFoodLogDoc
import com.example.database.LeaderboardStatDoc
import com.example.database.MemberFirestoreRepository
import com.example.database.MemberSettingsDoc
import com.example.database.MembershipRecordDoc
import com.example.database.PaymentRecordDoc
import com.example.database.ReferralRecordDoc
import com.example.database.UnlockedBadgeDoc
import com.example.database.UserProfileDoc
import com.example.database.toFriendlyFirestoreMessage
import com.example.models.AchievementBadgeUi
import com.example.models.AppUpdateInfo
import com.example.models.AttendanceRecord
import com.example.models.BadgeEvaluationInput
import com.example.models.GamificationEngine
import com.example.models.LeaderboardCategory
import com.example.models.MemberProfile
import com.example.models.MembershipOverview
import com.example.models.PersonalStats
import com.example.models.UpdateAvailabilityState
import com.example.models.UserRole
import com.example.database.safeFirebaseAuth
import com.example.features.chat.ChatLocalPrefs
import com.example.remote.DeveloperControlStore
import com.example.services.DeleteAccountAuthResult
import com.example.services.GymAuthManager
import com.example.updater.AppUpdateManager
import com.example.updater.AppUpdateManagerState
import com.example.updater.AppUpdateStage
import com.example.utils.AvatarUtils
import com.example.utils.GitHubReleaseChecker
import com.example.utils.ImageCompressionUtils
import com.example.utils.MembershipCycleCalculator
import com.example.utils.StreakAndLeaderboardEngine
import com.example.utils.ValidationUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

sealed interface AccountDeleteUiState {
    data object Idle : AccountDeleteUiState
    data object Deleting : AccountDeleteUiState
    data object ReauthRequired : AccountDeleteUiState
    data class Error(val message: String) : AccountDeleteUiState
}

data class MemberProfileUiState(
    val isLoading: Boolean = true,
    val member: MemberProfile? = null,
    val referralCode: String = "",
    val membership: MembershipOverview? = null,
    val attendanceHistory: List<AttendanceRecord> = emptyList(),
    val updateInfo: AppUpdateInfo = AppUpdateInfo(
        installedVersion = AppConfig.INSTALLED_VERSION,
        latestVersion = AppConfig.INSTALLED_VERSION,
        releaseDate = "Current Release",
        availabilityState = UpdateAvailabilityState.UP_TO_DATE,
        releaseHighlights = listOf(
            "Live Google Sign-In & Firestore synchronization",
            "Common entrance QR scanner with rotating anti-fraud tokens",
            "Nutrition servings tracker with Missing Data analytics"
        ),
        githubRepo = AppConfig.DEFAULT_GITHUB_REPO
    ),
    val profileStatusMessage: String? = null,
    val updateActionMessage: String? = null,
    val habitsScore: Int = 0,
    val badges: List<AchievementBadgeUi> = emptyList(),
    val isSavingProfile: Boolean = false,
    val deleteState: AccountDeleteUiState = AccountDeleteUiState.Idle
)

private data class ProfileAccountStreams(
    val profile: UserProfileDoc?,
    val membership: MembershipRecordDoc?,
    val payments: List<PaymentRecordDoc>,
    val attendance: List<AttendanceRecordDoc>
)

class ProfileViewModel(
    private val repository: MemberFirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _remoteAppConfig = MutableStateFlow<AppConfigDoc?>(null)
    private val _updateActionMessage = MutableStateFlow<String?>(null)
    private val _profileStatusMessage = MutableStateFlow<String?>(null)
    private val _isSavingProfile = MutableStateFlow(false)
    private val _deleteState = MutableStateFlow<AccountDeleteUiState>(AccountDeleteUiState.Idle)

    init {
        observeRemoteAppConfig()
    }

    private fun observeRemoteAppConfig() {
        viewModelScope.launch {
            repository.observeAppConfig()
                .catch { /* Preserve default/last known config on transient offline state */ }
                .collect { config ->
                    _remoteAppConfig.value = config
                }
        }
    }

    private val accountStreams = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeMembership(currentUserId),
        repository.observePaymentHistory(currentUserId),
        repository.observeAttendanceRecords(currentUserId)
    ) { profile, membership, payments, attendance ->
        ProfileAccountStreams(profile, membership, payments, attendance)
    }

    private val clubStreams = combine(
        repository.observeLeaderboardStats().catch { emit(emptyList()) },
        repository.observeMyReferrals(currentUserId).catch { emit(emptyList()) },
        _remoteAppConfig,
        AppUpdateManager.state
    ) { lbStats, referrals, remoteConfig, updaterState ->
        ProfileClubStreamsExtended(lbStats, referrals, remoteConfig, updaterState)
    }

    private val gamificationStreams = combine(
        repository.observeFoodLogs(currentUserId).catch { emit(emptyList()) },
        repository.observeMemberSettings(currentUserId).catch { emit(null) },
        repository.observeUnlockedBadges(currentUserId).catch { emit(emptyList()) },
        repository.observeActiveClubStories().catch { emit(emptyList()) }
    ) { foodLogs, settings, unlockedBadges, stories ->
        ProfileGamificationStreams(foodLogs, settings, unlockedBadges, stories)
    }

    private val feedbackStreams = combine(
        _profileStatusMessage,
        _updateActionMessage,
        _isSavingProfile,
        _deleteState
    ) { profMsg, updMsg, saving, deleteState ->
        ProfileFeedbackStreams(profMsg, updMsg, saving, deleteState)
    }

    val uiState: StateFlow<MemberProfileUiState> = combine(
        accountStreams,
        clubStreams,
        gamificationStreams,
        feedbackStreams
    ) { acct, club, gamification, feedback ->
        val profileDoc = acct.profile
        val cal = Calendar.getInstance()
        val metrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(acct.attendance, cal)
        val ranked = StreakAndLeaderboardEngine.rankEntries(
            stats = club.leaderboardStats,
            category = LeaderboardCategory.ATTENDANCE_STREAK,
            currentUserId = currentUserId
        )
        val myRank = ranked.firstOrNull { it.memberId == currentUserId }?.rank ?: 0
        val lbEntry = club.leaderboardStats.firstOrNull { it.userId == currentUserId }
        val lbVerifiedRefs = lbEntry?.verifiedReferralsCount?.toInt() ?: 0
        val lbHabitsScore = lbEntry?.healthyHabitsScore?.toInt() ?: 0
        val verifiedReferrals = maxOf(lbVerifiedRefs, club.referrals.count { it.isVerified })

        val member = profileDoc?.let {
            MemberProfile(
                id = it.userId.ifBlank { currentUserId },
                memberCode = it.memberCode.ifBlank { "GP-MEMBER" },
                fullName = it.fullName.ifBlank { "Club Member" },
                phone = it.phone.orEmpty().ifBlank { "Not added" },
                email = it.email,
                avatarUri = it.avatarData,
                role = if (it.role.equals("ADMIN", ignoreCase = true)) UserRole.ADMIN else UserRole.MEMBER,
                joinedDate = it.joinedDate,
                fitnessGoal = it.fitnessGoal ?: "Strength & ${AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS}g Daily Protein",
                stats = PersonalStats(
                    currentStreakDays = metrics.currentStreakDays,
                    longestStreakDays = metrics.longestStreakDays,
                    totalWorkouts = metrics.totalWorkouts,
                    monthlyWorkouts = metrics.monthlyVisits,
                    weeklyTargetMetWeeks = metrics.weeklyTargetMetWeeks,
                    referralsCount = verifiedReferrals,
                    leaderboardRank = myRank,
                    totalGymMembers = club.leaderboardStats.size.coerceAtLeast(1)
                ),
                handle = it.handle.orEmpty(),
                bio = it.bio.orEmpty()
            )
        }

        val membershipOverview = MembershipCycleCalculator.toOverview(
            record = acct.membership,
            payments = acct.payments,
            nowMillis = cal.timeInMillis
        )

        val history = acct.attendance.map { rec ->
            AttendanceRecord(
                id = rec.id.ifBlank { rec.dateKey },
                dateLabel = rec.dateLabel.ifBlank { rec.dateKey },
                checkInTime = rec.checkInTime,
                zoneLabel = rec.zoneLabel.ifBlank { "Main Entrance Gate" },
                verifiedViaCommonQr = rec.verifiedViaCommonQr
            )
        }

        val remote = club.remoteConfig
        val updater = club.updaterState
        val gh = updater.release
        val installedVer = updater.installedVersion.ifBlank { AppConfig.INSTALLED_VERSION }
        val firestoreVer = remote?.latestVersion?.takeIf { it.isNotBlank() } ?: installedVer
        val ghVer = gh?.version?.takeIf { it.isNotBlank() }
        val useGhRelease = ghVer != null && !GitHubReleaseChecker.isNewerVersion(firestoreVer, ghVer)

        val latestVersion = if (useGhRelease) ghVer!! else firestoreVer
        val releaseDate = when {
            useGhRelease -> gh!!.releaseDate
            !remote?.releaseDate.isNullOrBlank() -> remote!!.releaseDate
            else -> "Current Release"
        }
        val highlights = when {
            useGhRelease && gh!!.highlights.isNotEmpty() -> gh.highlights
            !remote?.releaseHighlights.isNullOrEmpty() -> remote!!.releaseHighlights
            else -> listOf(
                "Real-time club sync & entrance check-ins",
                "Common entrance QR verification with anti-fraud checks",
                "Daily healthy food servings tracker & 7-day insights"
            )
        }
        val resolvedRepo = updater.githubRepo.ifBlank { AppConfig.DEFAULT_GITHUB_REPO }
        val resolvedDownloadUrl = remote?.downloadUrl?.takeIf { it.isNotBlank() }
            ?: AppConfig.PLAYSTORE_UPDATE_URL

        val updateState = when (updater.stage) {
            AppUpdateStage.CHECKING -> UpdateAvailabilityState.CHECKING
            AppUpdateStage.UPDATE_AVAILABLE,
            AppUpdateStage.UP_TO_DATE,
            AppUpdateStage.IDLE,
            AppUpdateStage.FAILED -> {
                if (GitHubReleaseChecker.isNewerVersion(latestVersion, installedVer)) {
                    UpdateAvailabilityState.UPDATE_AVAILABLE
                } else {
                    UpdateAvailabilityState.UP_TO_DATE
                }
            }
        }

        val mondayCal = (cal.clone() as Calendar).apply {
            while (get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
                add(Calendar.DAY_OF_YEAR, -1)
            }
        }
        val weekKeys = (0..6).map { offset ->
            val slot = (mondayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            repository.todayDateKey(slot)
        }.toSet()
        val todayKey = repository.todayDateKey(cal)
        val proteinGoal = (gamification.settings?.proteinGoalGrams?.toInt()
            ?: AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS).coerceIn(40, 400)
        val waterGoal = (gamification.settings?.waterGoalGlasses?.toInt()
            ?: AppConfig.DEFAULT_WATER_GOAL_GLASSES).coerceIn(4, 16)
        val todayLog = gamification.foodLogs.firstOrNull { it.dateKey == todayKey }
        val badgeInput = BadgeEvaluationInput(
            currentStreakDays = metrics.currentStreakDays,
            longestStreakDays = metrics.longestStreakDays,
            totalAttendanceCount = metrics.totalWorkouts,
            weeklyCheckIns = acct.attendance.count { it.dateKey in weekKeys },
            proteinGoalMetToday = (todayLog?.totalProteinGrams ?: 0L) >= proteinGoal,
            proteinHitDaysThisWeek = gamification.foodLogs.count { it.dateKey in weekKeys && it.totalProteinGrams >= proteinGoal },
            waterGoalMetToday = (todayLog?.waterGlasses ?: 0L) >= waterGoal,
            hydrationHitDaysThisWeek = gamification.foodLogs.count { it.dateKey in weekKeys && it.waterGlasses >= waterGoal },
            activeStoriesPostedCount = gamification.activeStories.count { it.authorUid == currentUserId }
        )
        val persistedMap = gamification.unlockedBadges.associate { it.badgeKey to it.unlockedDateLabel }
        val evaluatedBadges = GamificationEngine.evaluateBadges(badgeInput, persistedMap)
        if (evaluatedBadges.any { it.isUnlocked && it.definition.key !in persistedMap }) {
            viewModelScope.launch {
                repository.persistUnlockedBadges(evaluatedBadges, persistedMap.keys)
            }
        }

        MemberProfileUiState(
            isLoading = profileDoc == null,
            member = member,
            referralCode = profileDoc?.referralCode.orEmpty(),
            membership = membershipOverview,
            attendanceHistory = history,
            updateInfo = AppUpdateInfo(
                installedVersion = installedVer,
                latestVersion = latestVersion,
                releaseDate = releaseDate,
                availabilityState = updateState,
                releaseHighlights = highlights,
                downloadUrl = resolvedDownloadUrl,
                githubRepo = resolvedRepo
            ),
            profileStatusMessage = feedback.profileStatusMessage,
            updateActionMessage = when {
                updater.showManualFeedback -> updater.errorMessage ?: updater.statusMessage ?: feedback.updateActionMessage
                updater.stage == AppUpdateStage.UPDATE_AVAILABLE -> updater.statusMessage
                else -> feedback.updateActionMessage
            },
            habitsScore = lbHabitsScore,
            badges = evaluatedBadges,
            isSavingProfile = feedback.isSavingProfile,
            deleteState = feedback.deleteState
        )
    }.catch { error ->
        emit(
            MemberProfileUiState(
                isLoading = false,
                profileStatusMessage = error.toFriendlyFirestoreMessage("Unable to load profile.")
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MemberProfileUiState(isLoading = true)
    )

    fun updateProfilePhoto(context: Context, uri: String?) {
        val currentMember = uiState.value.member ?: return
        if (uri.isNullOrBlank()) return
        _isSavingProfile.value = true
        _profileStatusMessage.value = null

        viewModelScope.launch {
            try {
                val compressed = ImageCompressionUtils.compressUriToDataUri(context, uri)
                if (compressed == null) {
                    _isSavingProfile.value = false
                    _profileStatusMessage.value = "Could not process selected photo."
                    return@launch
                }
                repository.updateMemberProfile(
                    fullName = currentMember.fullName,
                    phone = currentMember.phone.takeIf { it != "Not added" } ?: "",
                    avatarData = compressed,
                    fitnessGoal = currentMember.fitnessGoal,
                    handle = currentMember.handle,
                    bio = currentMember.bio
                )
                _isSavingProfile.value = false
                _profileStatusMessage.value = "Profile picture updated."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isSavingProfile.value = false
                _profileStatusMessage.value = e.toFriendlyFirestoreMessage("Could not save profile picture.")
            }
        }
    }

    fun updateProfileCroppedBitmap(
        source: Bitmap,
        cropLeftNorm: Float,
        cropTopNorm: Float,
        cropWidthNorm: Float,
        cropHeightNorm: Float
    ) {
        val currentMember = uiState.value.member ?: return
        _isSavingProfile.value = true
        _profileStatusMessage.value = null

        viewModelScope.launch {
            try {
                val compressed = ImageCompressionUtils.cropAndCompressBitmapToDataUri(
                    source = source,
                    cropLeftNorm = cropLeftNorm,
                    cropTopNorm = cropTopNorm,
                    cropWidthNorm = cropWidthNorm,
                    cropHeightNorm = cropHeightNorm
                )
                if (compressed == null) {
                    _isSavingProfile.value = false
                    _profileStatusMessage.value = "Could not process cropped photo."
                    return@launch
                }
                repository.updateMemberProfile(
                    fullName = currentMember.fullName,
                    phone = currentMember.phone.takeIf { it != "Not added" } ?: "",
                    avatarData = compressed,
                    fitnessGoal = currentMember.fitnessGoal,
                    handle = currentMember.handle,
                    bio = currentMember.bio
                )
                _isSavingProfile.value = false
                _profileStatusMessage.value = "Profile picture updated."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isSavingProfile.value = false
                _profileStatusMessage.value = e.toFriendlyFirestoreMessage("Could not save cropped picture.")
            }
        }
    }

    fun updateProfileDetails(
        fullName: String,
        handle: String,
        bio: String,
        phone: String,
        fitnessGoal: String,
        onSuccess: () -> Unit = {},
        onValidationError: (String) -> Unit = { _profileStatusMessage.value = it }
    ) {
        val currentMember = uiState.value.member ?: return
        val trimmedName = fullName.trim()
        if (trimmedName.length < 2 || trimmedName.length > 80) {
            onValidationError("Name must be between 2 and 80 characters.")
            return
        }
        val normalizedHandle = ValidationUtils.normalizeAthleteHandle(handle)
        if (!ValidationUtils.isValidAthleteHandle(normalizedHandle)) {
            onValidationError("Handle must be 2–30 lowercase letters, numbers, or underscores.")
            return
        }
        val trimmedBio = bio.trim()
        if (!ValidationUtils.isValidAthleteBio(trimmedBio)) {
            onValidationError("Bio must be 90 characters or fewer.")
            return
        }
        val cleanPhone = phone.trim().let { if (it.equals("Not added", ignoreCase = true)) "" else it }
        if (cleanPhone.length > 32) {
            onValidationError("Phone number must be 32 characters or fewer.")
            return
        }

        _isSavingProfile.value = true
        _profileStatusMessage.value = null

        viewModelScope.launch {
            try {
                repository.updateMemberProfile(
                    fullName = trimmedName,
                    phone = cleanPhone,
                    avatarData = currentMember.avatarUri,
                    fitnessGoal = fitnessGoal.trim().takeIf { it.isNotBlank() },
                    handle = normalizedHandle,
                    bio = trimmedBio
                )
                _isSavingProfile.value = false
                _profileStatusMessage.value = "Profile updated."
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isSavingProfile.value = false
                onValidationError(e.toFriendlyFirestoreMessage("Failed to update profile."))
            }
        }
    }

    fun clearProfileMessage() {
        _profileStatusMessage.value = null
    }

    fun checkForAppUpdates(context: Context) {
        _updateActionMessage.value = null
        AppUpdateManager.checkForUpdates(context, force = true)
    }

    fun clearManualUpdateMessage() {
        _updateActionMessage.value = null
        AppUpdateManager.clearManualFeedback()
    }

    fun resetDeleteAccountState() {
        _deleteState.value = AccountDeleteUiState.Idle
    }

    fun deleteAccount(
        context: Context,
        withReauth: Boolean,
        onCompleted: () -> Unit
    ) {
        if (_deleteState.value is AccountDeleteUiState.Deleting) return
        _deleteState.value = AccountDeleteUiState.Deleting
        val appContext = context.applicationContext

        viewModelScope.launch {
            try {
                val auth = safeFirebaseAuth(appContext)
                val currentUser = auth?.currentUser
                if (currentUser != null) {
                    if (withReauth) {
                        when (val reauthRes = GymAuthManager.reauthenticateWithGoogle(context, auth)) {
                            DeleteAccountAuthResult.Success -> Unit
                            DeleteAccountAuthResult.ReauthRequired -> {
                                _deleteState.value = AccountDeleteUiState.ReauthRequired
                                return@launch
                            }
                            is DeleteAccountAuthResult.Error -> {
                                _deleteState.value = AccountDeleteUiState.Error(reauthRes.message)
                                return@launch
                            }
                        }
                    } else {
                        val lastSignInMs = currentUser.metadata?.lastSignInTimestamp ?: 0L
                        val signInAgeMs = System.currentTimeMillis() - lastSignInMs
                        if (lastSignInMs <= 0L || signInAgeMs > 4 * 60_000L) {
                            _deleteState.value = AccountDeleteUiState.ReauthRequired
                            return@launch
                        }
                    }
                }

                val dataDeleteRes = repository.deleteCurrentUserAccountData()
                if (dataDeleteRes.isFailure) {
                    val err = dataDeleteRes.exceptionOrNull()
                    _deleteState.value = AccountDeleteUiState.Error(
                        err?.toFriendlyFirestoreMessage("Could not delete cloud profile data.")
                            ?: "Could not delete cloud profile data."
                    )
                    return@launch
                }

                when (val authDeleteRes = GymAuthManager.deleteCurrentFirebaseUser(appContext, auth)) {
                    DeleteAccountAuthResult.Success -> {
                        ChatLocalPrefs(appContext, currentUserId).clearAll()
                        DeveloperControlStore.stopFirestoreListener()
                        _deleteState.value = AccountDeleteUiState.Idle
                        onCompleted()
                    }
                    DeleteAccountAuthResult.ReauthRequired -> {
                        _deleteState.value = AccountDeleteUiState.ReauthRequired
                    }
                    is DeleteAccountAuthResult.Error -> {
                        _deleteState.value = AccountDeleteUiState.Error(authDeleteRes.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _deleteState.value = AccountDeleteUiState.Error(
                    e.toFriendlyFirestoreMessage("Account deletion failed.")
                )
            }
        }
    }
}

private data class ProfileClubStreamsExtended(
    val leaderboardStats: List<LeaderboardStatDoc>,
    val referrals: List<ReferralRecordDoc>,
    val remoteConfig: AppConfigDoc?,
    val updaterState: AppUpdateManagerState
)

private data class ProfileGamificationStreams(
    val foodLogs: List<DailyFoodLogDoc>,
    val settings: MemberSettingsDoc?,
    val unlockedBadges: List<UnlockedBadgeDoc>,
    val activeStories: List<ClubStoryDoc>
)

private data class ProfileFeedbackStreams(
    val profileStatusMessage: String?,
    val updateActionMessage: String?,
    val isSavingProfile: Boolean,
    val deleteState: AccountDeleteUiState
)
