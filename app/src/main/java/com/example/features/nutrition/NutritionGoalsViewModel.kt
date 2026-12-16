package com.example.features.nutrition

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.AppConfig
import com.example.database.DailyFoodLogDoc
import com.example.database.MemberFirestoreRepository
import com.example.database.MemberSettingsDoc
import com.example.database.toFriendlyFirestoreMessage
import com.example.models.DataSourceType
import com.example.models.HealthyFoodItem
import com.example.models.NutritionChartPeriod
import com.example.models.NutritionChartPoint
import com.example.models.NutritionReminderSettings
import com.example.services.SmartReminderScheduler
import com.example.utils.NutritionAnalyticsEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class NutritionGoalsUiState(
    val isLoading: Boolean = true,
    val foods: List<HealthyFoodItem> = NutritionAnalyticsEngine.catalogFoods,
    val servingsByFood: Map<String, Int> = emptyMap(),
    val selectedPeriod: NutritionChartPeriod = NutritionChartPeriod.WEEKLY,
    val chartPoints: List<NutritionChartPoint> = emptyList(),
    val selectedChartIndex: Int? = null,
    val reminderSettings: NutritionReminderSettings = NutritionReminderSettings(),
    val proteinGoalGrams: Int = AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS,
    val dailyFoodTarget: Int = AppConfig.DEFAULT_FOOD_TARGET_COUNT,
    val waterGlasses: Int = 0,
    val waterGoalGlasses: Int = AppConfig.DEFAULT_WATER_GOAL_GLASSES,
    val loggedFoodDaysCount: Int = 0,
    val logsByDateKey: Map<String, DailyFoodLogDoc> = emptyMap(),
    val memberName: String = "Club Member",
    val isSavingTargets: Boolean = false,
    val errorMessage: String? = null
) {
    val loggedProteinGrams: Int
        get() = foods.sumOf { it.proteinGrams * it.servingsCount }

    val loggedCalories: Int
        get() = foods.sumOf { it.calories * it.servingsCount }

    val takenCount: Int
        get() = foods.count { it.servingsCount > 0 }

    val showGraphAboveFoods: Boolean
        get() = loggedFoodDaysCount >= 3

    val waterLitersFormatted: String
        get() {
            val liters = waterGlasses * 0.25
            return if (liters % 1.0 == 0.0) "${liters.toInt()}.0 L" else String.format(java.util.Locale.US, "%.2f L", liters).replace("0 L", " L").replace(". L", ".0 L")
        }
}

private data class NutritionLocalOverrides(
    val period: NutritionChartPeriod = NutritionChartPeriod.WEEKLY,
    val selectedChartIndex: Int? = null,
    val optimisticServings: Pair<String, Map<String, Int>>? = null,
    val optimisticWater: Pair<String, Int>? = null,
    val isSavingTargets: Boolean = false,
    val errorMessage: String? = null
)

class NutritionGoalsViewModel(
    private val repository: MemberFirestoreRepository,
    private val currentUserId: String,
    private val appContext: Context? = null
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(NutritionChartPeriod.WEEKLY)
    private val _selectedChartIndex = MutableStateFlow<Int?>(null)
    private val _optimisticServings = MutableStateFlow<Pair<String, Map<String, Int>>?>(null)
    private val _optimisticWater = MutableStateFlow<Pair<String, Int>?>(null)
    private val _isSavingTargets = MutableStateFlow(false)
    private val _actionError = MutableStateFlow<String?>(null)
    private val _latestSettingsDoc = MutableStateFlow<MemberSettingsDoc?>(null)

    private val localOverrides = combine(
        _selectedPeriod,
        _selectedChartIndex,
        _optimisticServings,
        _optimisticWater,
        _isSavingTargets,
        _actionError
    ) { values ->
        NutritionLocalOverrides(
            period = values[0] as NutritionChartPeriod,
            selectedChartIndex = values[1] as Int?,
            optimisticServings = @Suppress("UNCHECKED_CAST") (values[2] as Pair<String, Map<String, Int>>?),
            optimisticWater = @Suppress("UNCHECKED_CAST") (values[3] as Pair<String, Int>?),
            isSavingTargets = values[4] as Boolean,
            errorMessage = values[5] as String?
        )
    }

    val uiState: StateFlow<NutritionGoalsUiState> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeFoodLogs(currentUserId),
        repository.observeMemberSettings(currentUserId).catch { emit(null) },
        localOverrides
    ) { profileDoc, logDocs, settingsDoc, local ->
        _latestSettingsDoc.value = settingsDoc
        val cal = Calendar.getInstance()
        val todayKey = repository.todayDateKey(cal)
        val todayLabel = repository.todayDateLabel(cal)

        val rawLogsMap = logDocs.associateBy { it.dateKey }
        val todayDoc = rawLogsMap[todayKey]

        val baseServingsMap: Map<String, Int> = buildMap {
            if (todayDoc != null) {
                todayDoc.servingsByFood.forEach { (foodId, count) ->
                    if (count > 0L) put(foodId, count.toInt())
                }
                todayDoc.takenFoodIds.forEach { foodId ->
                    if (!containsKey(foodId)) put(foodId, 1)
                }
            }
        }
        val activeServingsMap = local.optimisticServings
            ?.takeIf { it.first == todayKey }
            ?.second
            ?: baseServingsMap

        val baseWater = (todayDoc?.waterGlasses ?: 0L).toInt().coerceIn(0, 24)
        val activeWater = (local.optimisticWater
            ?.takeIf { it.first == todayKey }
            ?.second
            ?: baseWater).coerceIn(0, 24)

        // Reflect optimistic food/water changes in today's log snapshot so Hero & Curve respond instantaneously
        val effectiveLogsMap = rawLogsMap.toMutableMap()
        if (local.optimisticServings?.first == todayKey || local.optimisticWater?.first == todayKey) {
            val (protein, calories, foodsCount) = NutritionAnalyticsEngine.calculateTotals(activeServingsMap)
            effectiveLogsMap[todayKey] = (todayDoc ?: DailyFoodLogDoc(
                id = todayKey,
                userId = currentUserId,
                dateKey = todayKey,
                dateLabel = todayLabel
            )).copy(
                takenFoodIds = activeServingsMap.filterValues { it > 0 }.keys.sorted(),
                servingsByFood = activeServingsMap.filterValues { it > 0 }.mapValues { it.value.toLong() },
                totalProteinGrams = protein.toLong(),
                totalCalories = calories.toLong(),
                foodsCount = foodsCount.toLong(),
                waterGlasses = activeWater.toLong()
            )
        }

        val proteinGoal = (settingsDoc?.proteinGoalGrams?.toInt()
            ?: AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS).coerceIn(40, 400)
        val foodTarget = (settingsDoc?.dailyFoodTarget?.toInt()
            ?: AppConfig.DEFAULT_FOOD_TARGET_COUNT).coerceIn(1, 12)
        val waterGoal = (settingsDoc?.waterGoalGlasses?.toInt()
            ?: AppConfig.DEFAULT_WATER_GOAL_GLASSES).coerceIn(4, 16)

        val foods = NutritionAnalyticsEngine.catalogFoods.map { item ->
            val servings = activeServingsMap[item.id] ?: 0
            val isTaken = servings > 0
            item.copy(
                isTakenToday = isTaken,
                servingsCount = servings,
                loggedTime = if (isTaken) "Logged today" else null,
                dataSource = if (isTaken) DataSourceType.LOGGED else DataSourceType.MISSING
            )
        }

        val chartPoints = NutritionAnalyticsEngine.buildChartPoints(
            period = local.period,
            logsByDateKey = effectiveLogsMap,
            todayCalendar = cal,
            goalGrams = proteinGoal
        )

        val validSelectedIndex = local.selectedChartIndex?.takeIf { it in chartPoints.indices }

        val reminderSettings = NutritionReminderSettings(
            morningFuelEnabled = settingsDoc?.morningFuelEnabled ?: true,
            postWorkoutProteinEnabled = settingsDoc?.postWorkoutProteinEnabled ?: true,
            eveningCheckInEnabled = settingsDoc?.eveningCheckInEnabled ?: false,
            workoutReminderHour = (settingsDoc?.workoutReminderHour?.toInt() ?: 18).coerceIn(5, 22),
            hydrationNudgeEnabled = settingsDoc?.hydrationNudgeEnabled ?: true,
            streakAtRiskAlertEnabled = settingsDoc?.streakAtRiskAlertEnabled ?: true
        )

        val currentProtein = foods.sumOf { it.proteinGrams * it.servingsCount }
        appContext?.let { ctx ->
            SmartReminderScheduler.syncTelemetry(
                context = ctx,
                uid = currentUserId,
                todayWaterGlasses = activeWater,
                waterGoalGlasses = waterGoal,
                todayProteinGrams = currentProtein,
                proteinGoalGrams = proteinGoal,
                waterDateKey = todayKey
            )
        }

        NutritionGoalsUiState(
            isLoading = false,
            foods = foods,
            servingsByFood = activeServingsMap,
            selectedPeriod = local.period,
            chartPoints = chartPoints,
            selectedChartIndex = validSelectedIndex,
            reminderSettings = reminderSettings,
            proteinGoalGrams = proteinGoal,
            dailyFoodTarget = foodTarget,
            waterGlasses = activeWater,
            waterGoalGlasses = waterGoal,
            loggedFoodDaysCount = NutritionAnalyticsEngine.countLoggedFoodDays(effectiveLogsMap),
            logsByDateKey = effectiveLogsMap,
            memberName = profileDoc?.fullName ?: "Club Member",
            isSavingTargets = local.isSavingTargets,
            errorMessage = local.errorMessage
        )
    }.catch { error ->
        emit(
            NutritionGoalsUiState(
                isLoading = false,
                selectedPeriod = _selectedPeriod.value,
                errorMessage = error.toFriendlyFirestoreMessage("Unable to sync food logs.")
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = NutritionGoalsUiState(isLoading = true)
    )

    fun toggleFoodTaken(foodId: String) {
        val currentCount = uiState.value.servingsByFood[foodId] ?: 0
        val nextCount = if (currentCount > 0) 0 else 1
        updateFoodServings(foodId, nextCount)
    }

    fun incrementServing(foodId: String) {
        val currentCount = uiState.value.servingsByFood[foodId] ?: 0
        updateFoodServings(foodId, (currentCount + 1).coerceAtMost(8))
    }

    fun decrementServing(foodId: String) {
        val currentCount = uiState.value.servingsByFood[foodId] ?: 0
        updateFoodServings(foodId, (currentCount - 1).coerceAtLeast(0))
    }

    private fun updateFoodServings(foodId: String, newCount: Int) {
        val snapshot = uiState.value
        val cal = Calendar.getInstance()
        val todayKey = repository.todayDateKey(cal)
        val todayLabel = repository.todayDateLabel(cal)

        val updatedServings = snapshot.servingsByFood.toMutableMap()
        if (newCount <= 0) {
            updatedServings.remove(foodId)
        } else {
            updatedServings[foodId] = newCount
        }
        _optimisticServings.value = todayKey to updatedServings
        _actionError.value = null

        viewModelScope.launch {
            try {
                repository.saveDailyFoodLog(
                    dateKey = todayKey,
                    dateLabel = todayLabel,
                    servingsByFood = updatedServings,
                    allLogsMapForScore = snapshot.logsByDateKey,
                    memberNameForLeaderboard = snapshot.memberName,
                    waterGlasses = snapshot.waterGlasses,
                    proteinGoalGrams = snapshot.proteinGoalGrams
                )
            } catch (e: Exception) {
                _optimisticServings.value = null
                _actionError.value = e.toFriendlyFirestoreMessage("Failed to save food log.")
            }
        }
    }

    fun incrementWater() {
        val next = (uiState.value.waterGlasses + 1).coerceAtMost(24)
        updateWaterGlasses(next)
    }

    fun decrementWater() {
        val next = (uiState.value.waterGlasses - 1).coerceAtLeast(0)
        updateWaterGlasses(next)
    }

    private fun updateWaterGlasses(newWaterCount: Int) {
        val snapshot = uiState.value
        val cal = Calendar.getInstance()
        val todayKey = repository.todayDateKey(cal)
        val todayLabel = repository.todayDateLabel(cal)

        val clamped = newWaterCount.coerceIn(0, 24)
        _optimisticWater.value = todayKey to clamped
        _actionError.value = null

        viewModelScope.launch {
            try {
                repository.saveDailyWaterGlasses(
                    dateKey = todayKey,
                    dateLabel = todayLabel,
                    waterGlasses = clamped,
                    currentTodayLog = snapshot.logsByDateKey[todayKey]
                )
            } catch (e: Exception) {
                _optimisticWater.value = null
                _actionError.value = e.toFriendlyFirestoreMessage("Failed to save hydration log.")
            }
        }
    }

    fun updateNutritionTargets(
        proteinGoalGrams: Int,
        dailyFoodTarget: Int,
        waterGoalGlasses: Int,
        onComplete: () -> Unit = {}
    ) {
        val cleanProtein = proteinGoalGrams.coerceIn(40, 400)
        val cleanMeals = dailyFoodTarget.coerceIn(1, 12)
        val cleanWater = waterGoalGlasses.coerceIn(4, 16)
        val base = _latestSettingsDoc.value ?: MemberSettingsDoc(userId = currentUserId)
        val merged = base.copy(
            userId = currentUserId,
            proteinGoalGrams = cleanProtein.toLong(),
            dailyFoodTarget = cleanMeals.toLong(),
            waterGoalGlasses = cleanWater.toLong()
        )
        _isSavingTargets.value = true
        _actionError.value = null
        viewModelScope.launch {
            try {
                repository.saveMemberSettings(merged)
                _isSavingTargets.value = false
                onComplete()
            } catch (e: Exception) {
                _isSavingTargets.value = false
                _actionError.value = e.toFriendlyFirestoreMessage("Could not save nutrition targets.")
            }
        }
    }

    fun selectChartPeriod(period: NutritionChartPeriod) {
        _selectedPeriod.value = period
        _selectedChartIndex.value = null
    }

    fun selectChartPoint(index: Int?) {
        _selectedChartIndex.value = index
    }

    fun dismissError() {
        _actionError.value = null
    }

    fun updateReminderSettings(updated: NutritionReminderSettings) {
        val base = _latestSettingsDoc.value ?: MemberSettingsDoc(userId = currentUserId)
        val merged = base.copy(
            userId = currentUserId,
            morningFuelEnabled = updated.morningFuelEnabled,
            postWorkoutProteinEnabled = updated.postWorkoutProteinEnabled,
            eveningCheckInEnabled = updated.eveningCheckInEnabled,
            workoutReminderHour = updated.workoutReminderHour.coerceIn(5, 22).toLong(),
            hydrationNudgeEnabled = updated.hydrationNudgeEnabled,
            streakAtRiskAlertEnabled = updated.streakAtRiskAlertEnabled
        )
        _latestSettingsDoc.value = merged
        appContext?.let { ctx ->
            SmartReminderScheduler.syncPrefs(
                context = ctx,
                uid = currentUserId,
                attendanceReminders = merged.attendanceReminders,
                nutritionGoalReminders = merged.nutritionGoalReminders,
                hydrationNudgeEnabled = merged.hydrationNudgeEnabled,
                streakAtRiskAlertEnabled = merged.streakAtRiskAlertEnabled,
                workoutReminderHour = merged.workoutReminderHour.toInt()
            )
        }
        _actionError.value = null
        viewModelScope.launch {
            try {
                repository.saveMemberSettings(merged)
            } catch (e: Exception) {
                _actionError.value = e.toFriendlyFirestoreMessage("Could not save reminder settings.")
            }
        }
    }
}
