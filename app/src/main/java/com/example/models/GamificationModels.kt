package com.example.models

import java.util.Calendar
import java.util.Locale

enum class BadgeTier(val label: String) {
    BRONZE("Bronze"),
    SILVER("Silver"),
    GOLD("Gold"),
    APEX("Apex")
}

enum class BadgeIconKey {
    FIRST_CHECK_IN,
    STREAK_7,
    STREAK_14,
    STREAK_30,
    PROTEIN_HIT,
    HYDRATION_CHAMP,
    STORY_CREATOR,
    MONTHLY_CENTURION
}

data class AchievementBadgeDefinition(
    val key: String,
    val title: String,
    val description: String,
    val criteriaLabel: String,
    val tier: BadgeTier,
    val iconKey: BadgeIconKey,
    val targetValue: Int
)

data class AchievementBadgeUi(
    val definition: AchievementBadgeDefinition,
    val isUnlocked: Boolean,
    val unlockedDateLabel: String? = null,
    val currentProgress: Int = 0
) {
    val progressFraction: Float
        get() = if (definition.targetValue <= 0) {
            if (isUnlocked) 1f else 0f
        } else {
            (currentProgress.toFloat() / definition.targetValue.toFloat()).coerceIn(0f, 1f)
        }
}

enum class WeeklyChallengeCategory(val label: String) {
    ATTENDANCE("Club Check-Ins"),
    PROTEIN("Protein Consistency"),
    HYDRATION("Hydration Goal"),
    STORIES("Club Stories")
}

data class WeeklyChallengeUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val weekLabel: String,
    val category: WeeklyChallengeCategory,
    val currentValue: Int,
    val targetValue: Int,
    val daysRemaining: Int,
    val rewardBadgeTitle: String
) {
    val progressFraction: Float
        get() = (currentValue.toFloat() / targetValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    val isCompleted: Boolean
        get() = currentValue >= targetValue
}

data class BadgeEvaluationInput(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalAttendanceCount: Int = 0,
    val weeklyCheckIns: Int = 0,
    val proteinGoalMetToday: Boolean = false,
    val proteinHitDaysThisWeek: Int = 0,
    val waterGoalMetToday: Boolean = false,
    val hydrationHitDaysThisWeek: Int = 0,
    val activeStoriesPostedCount: Int = 0
)

object GamificationEngine {

    val BadgeCatalog: List<AchievementBadgeDefinition> = listOf(
        AchievementBadgeDefinition(
            key = "first_checkin",
            title = "Day One Spark",
            description = "Completed your very first verified club entrance scan.",
            criteriaLabel = "1 QR check-in",
            tier = BadgeTier.BRONZE,
            iconKey = BadgeIconKey.FIRST_CHECK_IN,
            targetValue = 1
        ),
        AchievementBadgeDefinition(
            key = "streak_3",
            title = "3-Day Momentum",
            description = "Showed up 3 consecutive days to lock in your training habit.",
            criteriaLabel = "3-day streak",
            tier = BadgeTier.BRONZE,
            iconKey = BadgeIconKey.STREAK_7,
            targetValue = 3
        ),
        AchievementBadgeDefinition(
            key = "streak_7",
            title = "7-Day Rhythm",
            description = "Built an unbroken 7-day gym consistency streak.",
            criteriaLabel = "7-day streak",
            tier = BadgeTier.BRONZE,
            iconKey = BadgeIconKey.STREAK_7,
            targetValue = 7
        ),
        AchievementBadgeDefinition(
            key = "streak_14",
            title = "Iron Fortnight",
            description = "Maintained training momentum for 14 straight days.",
            criteriaLabel = "14-day streak",
            tier = BadgeTier.SILVER,
            iconKey = BadgeIconKey.STREAK_14,
            targetValue = 14
        ),
        AchievementBadgeDefinition(
            key = "streak_30",
            title = "Apex Titan",
            description = "Crushed a full 30-day streak on the club leaderboard.",
            criteriaLabel = "30-day streak",
            tier = BadgeTier.APEX,
            iconKey = BadgeIconKey.STREAK_30,
            targetValue = 30
        ),
        AchievementBadgeDefinition(
            key = "weekly_hustle",
            title = "Weekly Hustler",
            description = "Completed 4 verified club sessions in a single training week.",
            criteriaLabel = "4 check-ins/wk",
            tier = BadgeTier.SILVER,
            iconKey = BadgeIconKey.FIRST_CHECK_IN,
            targetValue = 4
        ),
        AchievementBadgeDefinition(
            key = "protein_pro",
            title = "Fuel Precision",
            description = "Hit your daily protein target across 3 or more days this week.",
            criteriaLabel = "3+ protein days/wk",
            tier = BadgeTier.SILVER,
            iconKey = BadgeIconKey.PROTEIN_HIT,
            targetValue = 3
        ),
        AchievementBadgeDefinition(
            key = "protein_master",
            title = "Macro Master",
            description = "Nailed your daily protein goal across 5 training days this week.",
            criteriaLabel = "5+ protein days/wk",
            tier = BadgeTier.GOLD,
            iconKey = BadgeIconKey.PROTEIN_HIT,
            targetValue = 5
        ),
        AchievementBadgeDefinition(
            key = "hydration_champ",
            title = "Hydration Pro",
            description = "Completed your daily water target on multiple training days.",
            criteriaLabel = "3+ water days/wk",
            tier = BadgeTier.BRONZE,
            iconKey = BadgeIconKey.HYDRATION_CHAMP,
            targetValue = 3
        ),
        AchievementBadgeDefinition(
            key = "story_creator",
            title = "Club Spotlight",
            description = "Shared a 15-second camera training clip with the club.",
            criteriaLabel = "Post 1 camera story",
            tier = BadgeTier.GOLD,
            iconKey = BadgeIconKey.STORY_CREATOR,
            targetValue = 1
        ),
        AchievementBadgeDefinition(
            key = "club_regular",
            title = "Club Regular",
            description = "Logged 12 or more verified gym sessions.",
            criteriaLabel = "12 total check-ins",
            tier = BadgeTier.GOLD,
            iconKey = BadgeIconKey.MONTHLY_CENTURION,
            targetValue = 12
        ),
        AchievementBadgeDefinition(
            key = "iron_veteran_30",
            title = "Iron Veteran",
            description = "Completed 30 total verified club check-ins across your membership.",
            criteriaLabel = "30 total check-ins",
            tier = BadgeTier.APEX,
            iconKey = BadgeIconKey.MONTHLY_CENTURION,
            targetValue = 30
        )
    )

    fun evaluateBadges(
        input: BadgeEvaluationInput,
        persistedUnlockedDates: Map<String, String>
    ): List<AchievementBadgeUi> {
        val bestStreak = maxOf(input.currentStreakDays, input.longestStreakDays)
        val proteinDays = maxOf(input.proteinHitDaysThisWeek, if (input.proteinGoalMetToday) 1 else 0)
        val waterDays = maxOf(input.hydrationHitDaysThisWeek, if (input.waterGoalMetToday) 1 else 0)

        return BadgeCatalog.map { def ->
            val progress = when (def.key) {
                "first_checkin" -> input.totalAttendanceCount.coerceAtLeast(if (bestStreak > 0) 1 else 0)
                "streak_3" -> bestStreak
                "streak_7" -> bestStreak
                "streak_14" -> bestStreak
                "streak_30" -> bestStreak
                "weekly_hustle" -> input.weeklyCheckIns
                "protein_pro" -> proteinDays
                "protein_master" -> proteinDays
                "hydration_champ" -> waterDays
                "story_creator" -> input.activeStoriesPostedCount
                "club_regular" -> input.totalAttendanceCount
                "iron_veteran_30" -> input.totalAttendanceCount
                else -> 0
            }
            val savedDate = persistedUnlockedDates[def.key]
            val unlocked = savedDate != null || progress >= def.targetValue
            AchievementBadgeUi(
                definition = def,
                isUnlocked = unlocked,
                unlockedDateLabel = savedDate ?: if (unlocked) "Unlocked" else null,
                currentProgress = progress.coerceAtMost(def.targetValue)
            )
        }
    }

    fun buildCurrentWeeklyChallenge(
        input: BadgeEvaluationInput,
        customTitle: String? = null,
        customTarget: Int? = null,
        customRewardTitle: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): WeeklyChallengeUi {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val weekOfYear = cal.get(Calendar.WEEK_OF_YEAR)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
        val daysElapsedInWeek = if (dayOfWeek == Calendar.SUNDAY) 7 else dayOfWeek - 1
        val daysRemaining = (7 - daysElapsedInWeek).coerceIn(0, 6)
        val weekLabel = String.format(Locale.US, "Week %02d", weekOfYear)

        // Rotate weekly focus deterministically by ISO week unless studio configured an active challenge
        val category = when (weekOfYear % 3) {
            0 -> WeeklyChallengeCategory.PROTEIN
            1 -> WeeklyChallengeCategory.ATTENDANCE
            else -> WeeklyChallengeCategory.HYDRATION
        }

        val defaultTitle: String
        val defaultSubtitle: String
        val defaultTarget: Int
        val currentValue: Int
        val defaultReward: String

        when (category) {
            WeeklyChallengeCategory.ATTENDANCE -> {
                defaultTitle = "4-Session Club Push"
                defaultSubtitle = "Scan in at the gym entrance 4 times before Sunday night."
                defaultTarget = 4
                currentValue = input.weeklyCheckIns
                defaultReward = "Rhythm Momentum + Club Regular Progress"
            }
            WeeklyChallengeCategory.PROTEIN -> {
                defaultTitle = "4-Day Protein Lock"
                defaultSubtitle = "Hit your daily protein target on 4 days this week."
                defaultTarget = 4
                currentValue = maxOf(input.proteinHitDaysThisWeek, if (input.proteinGoalMetToday) 1 else 0)
                defaultReward = "Fuel Precision Badge Boost"
            }
            WeeklyChallengeCategory.HYDRATION -> {
                defaultTitle = "5-Day Hydration Wave"
                defaultSubtitle = "Complete your daily glass target on 5 days this week."
                defaultTarget = 5
                currentValue = maxOf(input.hydrationHitDaysThisWeek, if (input.waterGoalMetToday) 1 else 0)
                defaultReward = "Hydration Pro Badge Boost"
            }
            WeeklyChallengeCategory.STORIES -> {
                defaultTitle = "Club Spotlight Clip"
                defaultSubtitle = "Record a 15s camera clip to inspire the club."
                defaultTarget = 1
                currentValue = input.activeStoriesPostedCount
                defaultReward = "Club Spotlight Badge"
            }
        }

        return WeeklyChallengeUi(
            id = "weekly_${weekOfYear}_${category.name.lowercase()}",
            title = customTitle?.takeIf { it.isNotBlank() } ?: defaultTitle,
            subtitle = defaultSubtitle,
            weekLabel = weekLabel,
            category = category,
            currentValue = if (customTitle != null && customTarget != null && customTarget > 0) {
                input.weeklyCheckIns
            } else {
                currentValue
            },
            targetValue = customTarget?.takeIf { it > 0 } ?: defaultTarget,
            daysRemaining = daysRemaining,
            rewardBadgeTitle = customRewardTitle?.takeIf { it.isNotBlank() } ?: defaultReward
        )
    }
}
