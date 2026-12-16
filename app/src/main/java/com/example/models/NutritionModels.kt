package com.example.models

enum class DataSourceType(val label: String) {
    LOGGED("Actual Logged"),
    ESTIMATED("Estimated"),
    MISSING("No Data")
}

enum class NutritionChartPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

enum class FoodCategory(val label: String) {
    PROTEIN("High Protein"),
    DAIRY("Dairy"),
    WHOLE_GRAIN("Whole Grain & Nuts"),
    PRODUCE("Produce")
}

data class HealthyFoodItem(
    val id: String,
    val name: String,
    val servingDescription: String,
    val proteinGrams: Int,
    val calories: Int,
    val category: FoodCategory,
    val iconKey: String,
    val isTakenToday: Boolean,
    val loggedTime: String? = null,
    val dataSource: DataSourceType = DataSourceType.MISSING,
    val servingsCount: Int = if (isTakenToday) 1 else 0
)

enum class NutritionGoalPreset(
    val label: String,
    val subtitle: String,
    val proteinGoalGrams: Int,
    val dailyFoodTarget: Int,
    val waterGoalGlasses: Int
) {
    LEAN_CUT("Lean Cut", "160g • 5 meals • 10 cups", 160, 5, 10),
    BALANCED("Balanced", "140g • 6 meals • 8 cups", 140, 6, 8),
    MUSCLE_GAIN("Muscle Gain", "190g • 7 meals • 10 cups", 190, 7, 10)
}

data class NutritionTargets(
    val proteinGoalGrams: Int,
    val dailyFoodTarget: Int,
    val waterGoalGlasses: Int
)

data class NutritionChartPoint(
    val label: String,
    val proteinGrams: Int,
    val goalGrams: Int,
    val source: DataSourceType,
    val detailLabel: String = label
)

data class FoodLogHistoryItem(
    val id: String,
    val dateLabel: String,
    val foodsTakenCount: Int,
    val totalFoodsCount: Int,
    val proteinLoggedGrams: Int,
    val proteinGoalGrams: Int,
    val dataSource: DataSourceType
)

data class NutritionReminderSettings(
    val morningFuelEnabled: Boolean = true,
    val morningTime: String = "08:30 AM",
    val postWorkoutProteinEnabled: Boolean = true,
    val postWorkoutTime: String = "06:30 PM",
    val eveningCheckInEnabled: Boolean = false,
    val eveningTime: String = "09:00 PM",
    val workoutReminderHour: Int = 18,
    val hydrationNudgeEnabled: Boolean = true,
    val streakAtRiskAlertEnabled: Boolean = true
)
