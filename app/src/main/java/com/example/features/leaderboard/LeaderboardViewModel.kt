package com.example.features.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.AppConfig
import com.example.database.AttendanceRecordDoc
import com.example.database.ClubStoryDoc
import com.example.database.CompetitionConfigDoc
import com.example.database.DailyFoodLogDoc
import com.example.database.LeaderboardHistoryDoc
import com.example.database.MemberFirestoreRepository
import com.example.database.MemberSettingsDoc
import com.example.database.UnlockedBadgeDoc
import com.example.database.toFriendlyFirestoreMessage
import com.example.models.BadgeEvaluationInput
import com.example.models.GamificationEngine
import com.example.models.LeaderboardCategory
import com.example.models.LeaderboardEntry
import com.example.models.WeeklyChallengeUi
import com.example.utils.StreakAndLeaderboardEngine
import android.content.Context
import com.example.remote.DeveloperControlStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar

data class LeaderboardUiState(
    val selectedCategory: LeaderboardCategory = LeaderboardCategory.ATTENDANCE_STREAK,
    val activeConfig: CompetitionConfigDoc? = null,
    val entries: List<LeaderboardEntry> = emptyList(),
    val historyItems: List<LeaderboardHistoryDoc> = emptyList(),
    val weeklyChallenge: WeeklyChallengeUi? = null,
    val unlockedBadgesCount: Int = 0,
    val totalBadgesCount: Int = GamificationEngine.BadgeCatalog.size,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

private data class LeaderboardGamificationBundle(
    val attendance: List<AttendanceRecordDoc>,
    val foodLogs: List<DailyFoodLogDoc>,
    val settings: MemberSettingsDoc?,
    val unlockedBadges: List<UnlockedBadgeDoc>,
    val activeStories: List<ClubStoryDoc>
)

class LeaderboardViewModel(
    private val repository: MemberFirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow(LeaderboardCategory.ATTENDANCE_STREAK)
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
                    repository.syncFreshLeaderboardData()
                }
                delay(750L)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private val gamificationBundle = combine(
        repository.observeAttendanceRecords(currentUserId).catch { emit(emptyList()) },
        repository.observeFoodLogs(currentUserId).catch { emit(emptyList()) },
        repository.observeMemberSettings(currentUserId).catch { emit(null) },
        repository.observeUnlockedBadges(currentUserId).catch { emit(emptyList()) },
        repository.observeActiveClubStories().catch { emit(emptyList()) }
    ) { attendance, foodLogs, settings, unlockedBadges, activeStories ->
        LeaderboardGamificationBundle(attendance, foodLogs, settings, unlockedBadges, activeStories)
    }

    val uiState: StateFlow<LeaderboardUiState> = combine(
        _selectedCategory,
        repository.observeLeaderboardStats(),
        repository.observeLeaderboardHistory().catch { emit(emptyList()) },
        repository.observeCompetitionConfigs().catch { emit(emptyList()) },
        gamificationBundle
    ) { category, stats, history, configs, bundle ->
        val ranked = StreakAndLeaderboardEngine.rankEntries(
            stats = stats,
            category = category,
            currentUserId = currentUserId
        )
        val matchingConfig = configs.firstOrNull {
            it.categoryId.equals(category.name, ignoreCase = true)
        }

        val cal = Calendar.getInstance()
        val todayKey = repository.todayDateKey(cal)
        val mondayCal = (cal.clone() as Calendar).apply {
            while (get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
                add(Calendar.DAY_OF_YEAR, -1)
            }
        }
        val weekKeys = (0..6).map { offset ->
            val slot = (mondayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            repository.todayDateKey(slot)
        }.toSet()
        val metrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(bundle.attendance, cal)
        val weeklyCheckIns = bundle.attendance.count { it.dateKey in weekKeys }
        val proteinGoal = (bundle.settings?.proteinGoalGrams?.toInt()
            ?: AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS).coerceIn(40, 400)
        val waterGoal = (bundle.settings?.waterGoalGlasses?.toInt()
            ?: AppConfig.DEFAULT_WATER_GOAL_GLASSES).coerceIn(4, 16)
        val todayLog = bundle.foodLogs.firstOrNull { it.dateKey == todayKey }
        val badgeInput = BadgeEvaluationInput(
            currentStreakDays = metrics.currentStreakDays,
            longestStreakDays = metrics.longestStreakDays,
            totalAttendanceCount = metrics.totalWorkouts,
            weeklyCheckIns = weeklyCheckIns,
            proteinGoalMetToday = (todayLog?.totalProteinGrams ?: 0L) >= proteinGoal,
            proteinHitDaysThisWeek = bundle.foodLogs.count { it.dateKey in weekKeys && it.totalProteinGrams >= proteinGoal },
            waterGoalMetToday = (todayLog?.waterGlasses ?: 0L) >= waterGoal,
            hydrationHitDaysThisWeek = bundle.foodLogs.count { it.dateKey in weekKeys && it.waterGlasses >= waterGoal },
            activeStoriesPostedCount = bundle.activeStories.count { it.authorUid == currentUserId }
        )
        val persistedMap = bundle.unlockedBadges.associate { it.badgeKey to it.unlockedDateLabel }
        val badges = GamificationEngine.evaluateBadges(badgeInput, persistedMap)
        val weeklyChallenge = GamificationEngine.buildCurrentWeeklyChallenge(
            input = badgeInput,
            nowMillis = cal.timeInMillis
        )

        LeaderboardUiState(
            selectedCategory = category,
            activeConfig = matchingConfig,
            entries = ranked,
            historyItems = history,
            weeklyChallenge = weeklyChallenge,
            unlockedBadgesCount = badges.count { it.isUnlocked },
            totalBadgesCount = badges.size,
            isLoading = false,
            errorMessage = null
        )
    }.catch { error ->
        emit(
            LeaderboardUiState(
                selectedCategory = _selectedCategory.value,
                isLoading = false,
                errorMessage = error.toFriendlyFirestoreMessage("Unable to load leaderboards.")
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LeaderboardUiState(isLoading = true)
    )

    fun selectCategory(category: LeaderboardCategory) {
        _selectedCategory.value = category
    }
}
