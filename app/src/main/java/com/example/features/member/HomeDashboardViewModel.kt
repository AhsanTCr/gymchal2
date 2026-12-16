package com.example.features.member

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.AppConfig
import com.example.database.AnnouncementDoc
import com.example.database.AttendanceRecordDoc
import com.example.database.BroadcastNotificationDoc
import com.example.database.DailyFoodLogDoc
import com.example.database.LeaderboardStatDoc
import com.example.database.MemberFirestoreRepository
import com.example.database.MembershipRecordDoc
import com.example.database.PaymentRecordDoc
import com.example.database.PromotionalOfferDoc
import com.example.database.ReferralRecordDoc
import com.example.database.UnlockedBadgeDoc
import com.example.database.ClubStoryDoc
import com.example.database.CompetitionConfigDoc
import com.example.database.UserProfileDoc
import com.example.database.toFriendlyFirestoreMessage
import com.example.models.AchievementBadgeUi
import com.example.models.AnnouncementCategory
import com.example.models.BadgeEvaluationInput
import com.example.models.GamificationEngine
import com.example.models.GymAnnouncement
import com.example.models.LeaderboardCategory
import com.example.models.MemberProfile
import com.example.models.MembershipOverview
import com.example.models.MembershipStatus
import com.example.models.PersonalStats
import com.example.models.TodayAttendanceState
import com.example.models.UserRole
import com.example.models.WeeklyChallengeUi
import com.example.utils.DateTimeUtils
import com.example.utils.MembershipCycleCalculator
import com.example.utils.NutritionAnalyticsEngine
import com.example.utils.StreakAndLeaderboardEngine
import android.content.Context
import com.example.remote.DeveloperControlStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class RhythmDayState {
    COMPLETED_WORKOUT,
    REST_BRIDGE,
    TODAY_PENDING,
    MISSED,
    UPCOMING
}

data class RhythmDaySlot(
    val dateKey: String,
    val dayInitial: String,
    val dayNumber: String,
    val fullDayLabel: String,
    val state: RhythmDayState,
    val checkInTime: String? = null,
    val zoneLabel: String? = null
)

data class HomeDashboardUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val greeting: String = DateTimeUtils.greetingForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)),
    val member: MemberProfile? = null,
    val membership: MembershipOverview? = null,
    val todayAttendance: TodayAttendanceState = TodayAttendanceState.NOT_CHECKED_IN,
    val todayAttendanceRecord: AttendanceRecordDoc? = null,
    val weeklyRhythmDays: List<RhythmDaySlot> = emptyList(),
    val weeklyCompletedCount: Int = 0,
    val weeklyTargetCount: Int = AppConfig.DEFAULT_WEEKLY_ATTENDANCE_TARGET,
    val clubRank: Int = 0,
    val totalClubMembers: Int = 1,
    val leaderName: String = "",
    val leaderStreakDays: Int = 0,
    val streakDeltaToLeader: Int = 0,
    val proteinLoggedGrams: Int = 0,
    val proteinGoalGrams: Int = AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS,
    val foodsLoggedCount: Int = 0,
    val totalFoodsCount: Int = NutritionAnalyticsEngine.catalogFoods.size,
    val latestAnnouncement: GymAnnouncement? = null,
    val latestBroadcast: BroadcastNotificationDoc? = null,
    val activeOffer: PromotionalOfferDoc? = null,
    val weeklyChallenge: WeeklyChallengeUi? = null,
    val badges: List<AchievementBadgeUi> = emptyList(),
    val unlockedBadgesCount: Int = 0
)

private data class PrivateUserStreams(
    val profile: UserProfileDoc?,
    val membership: MembershipRecordDoc?,
    val payments: List<PaymentRecordDoc>,
    val attendance: List<AttendanceRecordDoc>
)

private data class ClubAndActivityStreams(
    val foodLogs: List<DailyFoodLogDoc>,
    val leaderboardStats: List<LeaderboardStatDoc>,
    val announcements: List<AnnouncementDoc>,
    val referrals: List<ReferralRecordDoc>
)

private data class GamificationStreams(
    val unlockedBadges: List<UnlockedBadgeDoc>,
    val activeStories: List<ClubStoryDoc>,
    val competitionConfigs: List<CompetitionConfigDoc>
)

private data class HomeEngagementBundle(
    val offers: List<PromotionalOfferDoc>,
    val broadcasts: List<BroadcastNotificationDoc>,
    val settings: com.example.database.MemberSettingsDoc?,
    val gamification: GamificationStreams
)

class HomeDashboardViewModel(
    private val repository: MemberFirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun refresh(context: Context) {
        if (_isRefreshing.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                DeveloperControlStore.startFirestoreListener(appContext)
                withTimeoutOrNull(3_500L) {
                    repository.syncFreshHomeData(currentUserId)
                }
                delay(750L)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private val privateStreams = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeMembership(currentUserId),
        repository.observePaymentHistory(currentUserId),
        repository.observeAttendanceRecords(currentUserId)
    ) { profile, membership, payments, attendance ->
        PrivateUserStreams(profile, membership, payments, attendance)
    }

    private val clubStreams = combine(
        repository.observeFoodLogs(currentUserId),
        repository.observeLeaderboardStats().catch { emit(emptyList()) },
        repository.observeAnnouncements().catch { emit(emptyList()) },
        repository.observeMyReferrals(currentUserId).catch { emit(emptyList()) }
    ) { foodLogs, leaderboardStats, announcements, referrals ->
        ClubAndActivityStreams(foodLogs, leaderboardStats, announcements, referrals)
    }

    private val gamificationStreams = combine(
        repository.observeUnlockedBadges(currentUserId).catch { emit(emptyList()) },
        repository.observeActiveClubStories().catch { emit(emptyList()) },
        repository.observeCompetitionConfigs().catch { emit(emptyList()) }
    ) { badges, stories, configs ->
        GamificationStreams(badges, stories, configs)
    }

    private val engagementStreams = combine(
        repository.observePromotionalOffers().catch { emit(emptyList()) },
        repository.observeBroadcastNotifications().catch { emit(emptyList()) },
        repository.observeMemberSettings(currentUserId).catch { emit(null) },
        gamificationStreams
    ) { offers, broadcasts, settings, gamification ->
        HomeEngagementBundle(offers, broadcasts, settings, gamification)
    }

    val uiState: StateFlow<HomeDashboardUiState> = combine(
        privateStreams,
        clubStreams,
        engagementStreams
    ) { priv, club, engagement ->
        val profileDoc = priv.profile
        if (profileDoc == null) {
            return@combine HomeDashboardUiState(isLoading = true)
        }

        val customProteinGoal = (engagement.settings?.proteinGoalGrams?.toInt()
            ?: AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS).coerceIn(40, 400)
        val customWaterGoal = (engagement.settings?.waterGoalGlasses?.toInt()
            ?: AppConfig.DEFAULT_WATER_GOAL_GLASSES).coerceIn(4, 16)

        val cal = Calendar.getInstance()
        val todayKey = repository.todayDateKey(cal)
        val attendanceMetrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(priv.attendance, cal)

        val ranked = StreakAndLeaderboardEngine.rankEntries(
            stats = club.leaderboardStats,
            category = LeaderboardCategory.ATTENDANCE_STREAK,
            currentUserId = currentUserId
        )
        val myRank = ranked.firstOrNull { it.memberId == currentUserId }?.rank ?: 0
        val leader = ranked.firstOrNull()
        val leaderName = leader?.memberName.orEmpty()
        val leaderStreak = leader?.primaryScore ?: 0
        val deltaToLeader = (leaderStreak - attendanceMetrics.currentStreakDays).coerceAtLeast(0)

        val lbVerifiedRefs = club.leaderboardStats
            .firstOrNull { it.userId == currentUserId }
            ?.verifiedReferralsCount?.toInt() ?: 0
        val verifiedReferrals = maxOf(lbVerifiedRefs, club.referrals.count { it.isVerified })

        val member = MemberProfile(
            id = profileDoc.userId.ifBlank { currentUserId },
            memberCode = profileDoc.memberCode.ifBlank { "GP-MEMBER" },
            fullName = profileDoc.fullName.ifBlank { "Club Member" },
            phone = profileDoc.phone.orEmpty().ifBlank { "Not added" },
            email = profileDoc.email,
            avatarUri = profileDoc.avatarData,
            role = if (profileDoc.role.equals("ADMIN", ignoreCase = true)) UserRole.ADMIN else UserRole.MEMBER,
            joinedDate = profileDoc.joinedDate,
            fitnessGoal = profileDoc.fitnessGoal ?: "Strength & ${customProteinGoal}g Daily Protein",
            stats = PersonalStats(
                currentStreakDays = attendanceMetrics.currentStreakDays,
                longestStreakDays = attendanceMetrics.longestStreakDays,
                totalWorkouts = attendanceMetrics.totalWorkouts,
                monthlyWorkouts = attendanceMetrics.monthlyVisits,
                weeklyTargetMetWeeks = attendanceMetrics.weeklyTargetMetWeeks,
                referralsCount = verifiedReferrals,
                leaderboardRank = myRank,
                totalGymMembers = club.leaderboardStats.size.coerceAtLeast(1)
            ),
            handle = profileDoc.handle.orEmpty(),
            bio = profileDoc.bio.orEmpty()
        )

        val membershipOverview = MembershipCycleCalculator.toOverview(
            record = priv.membership,
            payments = priv.payments,
            nowMillis = cal.timeInMillis
        )

        val attendanceByKey = priv.attendance.associateBy { it.dateKey }
        val todayRecord = attendanceByKey[todayKey]
        val todayStatus = if (todayRecord != null) {
            TodayAttendanceState.CHECKED_IN
        } else {
            TodayAttendanceState.NOT_CHECKED_IN
        }

        val weeklyRhythm = buildWeeklyRhythm(cal, todayKey, attendanceByKey)
        val weeklyCompleted = weeklyRhythm.count { it.state == RhythmDayState.COMPLETED_WORKOUT }
        val weekDateKeys = weeklyRhythm.map { it.dateKey }.toSet()

        val todayLog = club.foodLogs.firstOrNull { it.dateKey == todayKey }
        val proteinLogged = todayLog?.totalProteinGrams?.toInt() ?: 0
        val foodsLoggedCount = todayLog?.foodsCount?.toInt() ?: 0
        val waterLogged = todayLog?.waterGlasses?.toInt() ?: 0

        val proteinHitDaysThisWeek = club.foodLogs.count { log ->
            log.dateKey in weekDateKeys && log.totalProteinGrams >= customProteinGoal
        }
        val hydrationHitDaysThisWeek = club.foodLogs.count { log ->
            log.dateKey in weekDateKeys && log.waterGlasses >= customWaterGoal
        }
        val myStoriesCount = engagement.gamification.activeStories.count {
            it.authorUid == currentUserId
        }
        val badgeInput = BadgeEvaluationInput(
            currentStreakDays = attendanceMetrics.currentStreakDays,
            longestStreakDays = attendanceMetrics.longestStreakDays,
            totalAttendanceCount = attendanceMetrics.totalWorkouts,
            weeklyCheckIns = weeklyCompleted,
            proteinGoalMetToday = proteinLogged >= customProteinGoal,
            proteinHitDaysThisWeek = proteinHitDaysThisWeek,
            waterGoalMetToday = waterLogged >= customWaterGoal,
            hydrationHitDaysThisWeek = hydrationHitDaysThisWeek,
            activeStoriesPostedCount = myStoriesCount
        )
        val persistedMap = engagement.gamification.unlockedBadges.associate {
            it.badgeKey to it.unlockedDateLabel
        }
        val badges = GamificationEngine.evaluateBadges(badgeInput, persistedMap)
        if (badges.any { it.isUnlocked && it.definition.key !in persistedMap }) {
            viewModelScope.launch {
                repository.persistUnlockedBadges(badges, persistedMap.keys)
            }
        }
        val weeklyChallenge = GamificationEngine.buildCurrentWeeklyChallenge(
            input = badgeInput,
            nowMillis = cal.timeInMillis
        )

        val latestAnn = club.announcements.firstOrNull()?.toDomainModel()
        val matchingOffer = engagement.offers.firstOrNull {
            matchesMemberAudience(it.targetAudience, membershipOverview.status)
        }
        val matchingBroadcast = engagement.broadcasts.firstOrNull {
            matchesMemberAudience(it.audience, membershipOverview.status)
        }

        HomeDashboardUiState(
            isLoading = false,
            errorMessage = null,
            greeting = DateTimeUtils.greetingForHour(cal.get(Calendar.HOUR_OF_DAY)),
            member = member,
            membership = membershipOverview,
            todayAttendance = todayStatus,
            todayAttendanceRecord = todayRecord,
            weeklyRhythmDays = weeklyRhythm,
            weeklyCompletedCount = weeklyCompleted,
            weeklyTargetCount = AppConfig.DEFAULT_WEEKLY_ATTENDANCE_TARGET,
            clubRank = myRank,
            totalClubMembers = ranked.size.coerceAtLeast(1),
            leaderName = leaderName,
            leaderStreakDays = leaderStreak,
            streakDeltaToLeader = deltaToLeader,
            proteinLoggedGrams = proteinLogged,
            proteinGoalGrams = customProteinGoal,
            foodsLoggedCount = foodsLoggedCount,
            totalFoodsCount = NutritionAnalyticsEngine.catalogFoods.size,
            latestAnnouncement = latestAnn,
            latestBroadcast = matchingBroadcast,
            activeOffer = matchingOffer,
            weeklyChallenge = weeklyChallenge,
            badges = badges,
            unlockedBadgesCount = badges.count { it.isUnlocked }
        )
    }.catch { error ->
        emit(
            HomeDashboardUiState(
                isLoading = false,
                errorMessage = error.toFriendlyFirestoreMessage("Unable to load dashboard data.")
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeDashboardUiState(isLoading = true)
    )

    private fun buildWeeklyRhythm(
        nowCal: Calendar,
        todayKey: String,
        attendanceByKey: Map<String, AttendanceRecordDoc>
    ): List<RhythmDaySlot> {
        val mondayCal = (nowCal.clone() as Calendar).apply {
            while (get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
                add(Calendar.DAY_OF_YEAR, -1)
            }
        }
        val dayInitials = listOf("M", "T", "W", "T", "F", "S", "S")
        val labelFormatter = SimpleDateFormat("EEE, MMM d", Locale.US)

        // Pre-compute keys for Mon..Sun to detect Saturday -> Sunday rest bridge cleanly
        val slotCalendars = (0..6).map { offset ->
            (mondayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
        }
        val saturdayKey = repository.todayDateKey(slotCalendars[5])
        val saturdayAttended = attendanceByKey.containsKey(saturdayKey)

        return slotCalendars.mapIndexed { idx, slotCal ->
            val key = repository.todayDateKey(slotCal)
            val record = attendanceByKey[key]
            val slotState = when {
                record != null -> RhythmDayState.COMPLETED_WORKOUT
                idx == 6 && saturdayAttended && key <= todayKey -> RhythmDayState.REST_BRIDGE
                key == todayKey -> RhythmDayState.TODAY_PENDING
                key < todayKey -> RhythmDayState.MISSED
                else -> RhythmDayState.UPCOMING
            }
            val checkInTime = when (slotState) {
                RhythmDayState.COMPLETED_WORKOUT -> record?.checkInTime?.ifBlank { "Checked in" }
                RhythmDayState.REST_BRIDGE -> "Rest Protected"
                else -> null
            }
            val zone = when (slotState) {
                RhythmDayState.COMPLETED_WORKOUT -> record?.zoneLabel?.ifBlank { AppConfig.GYM_NAME }
                RhythmDayState.REST_BRIDGE -> "Sunday Rest Bridge (+1 streak protected)"
                else -> null
            }
            RhythmDaySlot(
                dateKey = key,
                dayInitial = dayInitials[idx],
                dayNumber = slotCal.get(Calendar.DAY_OF_MONTH).toString(),
                fullDayLabel = labelFormatter.format(slotCal.time),
                state = slotState,
                checkInTime = checkInTime,
                zoneLabel = zone
            )
        }
    }
}

internal fun AnnouncementDoc.toDomainModel(): GymAnnouncement {
    val parsedCategory = when (category.uppercase()) {
        "IMPORTANT" -> AnnouncementCategory.IMPORTANT
        "COMPETITION" -> AnnouncementCategory.COMPETITION
        else -> AnnouncementCategory.EVENT
    }
    val bannerRes = when (imageKey?.lowercase()) {
        "competition" -> com.example.R.drawable.img_gym_event_competition
        "hero" -> com.example.R.drawable.img_gym_hero_banner
        else -> null
    }
    return GymAnnouncement(
        id = id.ifBlank { title.hashCode().toString() },
        title = title,
        description = description,
        dateLabel = dateLabel,
        category = parsedCategory,
        isImportant = isImportant,
        isPublished = isPublished,
        scheduledAtLabel = scheduledAtLabel,
        bannerDrawableRes = bannerRes,
        bannerImageData = imageData,
        ctaLabel = ctaLabel
    )
}

private fun matchesMemberAudience(audience: String, status: MembershipStatus): Boolean {
    return when (audience.uppercase()) {
        "ACTIVE_MEMBERS" -> status == MembershipStatus.ACTIVE || status == MembershipStatus.EXPIRING_SOON
        "EXPIRING_SOON" -> status == MembershipStatus.EXPIRING_SOON
        "OVERDUE" -> status == MembershipStatus.PAYMENT_OVERDUE || status == MembershipStatus.EXPIRED
        else -> true
    }
}
