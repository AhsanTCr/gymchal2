package com.example.features.chat

enum class StoryFilterMode {
    ALL_CLUB,
    SUBSCRIBED
}

data class StoryViewerUi(
    val viewerUid: String,
    val viewerName: String,
    val viewerAvatarData: String? = null,
    val viewedAtMillis: Long = 0L
)

data class RankedClubStoryUi(
    val storyId: String,
    val authorUid: String,
    val authorName: String,
    val authorAvatarData: String? = null,
    val authorStreakDays: Int = 0,
    val caption: String = "",
    val durationSeconds: Int = 15,
    val chunkCount: Int = 1,
    val likeCount: Int = 0,
    val isLikedByMe: Boolean = false,
    val isAuthorSubscribed: Boolean = false,
    val isMine: Boolean = false,
    val createdAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val rankPosition: Int = 1,
    val engagementScore: Double = 0.0,
    val viewers: List<StoryViewerUi> = emptyList()
) {
    val timeRemainingLabel: String
        get() {
            val remainingMs = (expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            val totalMinutes = remainingMs / 60_000L
            val hours = totalMinutes / 60L
            return when {
                hours >= 1L -> "${hours}h left"
                totalMinutes >= 1L -> "${totalMinutes}m left"
                else -> "Expiring"
            }
        }
}

object StoryRankingEngine {
    const val MAX_STORY_DURATION_SECONDS = 15
    const val MAX_CHUNK_BASE64_CHARS = 220_000
    const val MAX_CHUNKS_PER_STORY = 12
    const val STORY_TTL_MILLIS = 24L * 60L * 60L * 1000L

    fun computeEngagementScore(
        likeCount: Int,
        isAuthorSubscribed: Boolean,
        createdAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Double {
        val ageHours = ((nowMillis - createdAtMillis).coerceAtLeast(0L)).toDouble() / 3_600_000.0
        val recencyBoost = (24.0 - ageHours).coerceAtLeast(0.0) * 0.35
        val subBoost = if (isAuthorSubscribed) 4.0 else 0.0
        return (likeCount * 3.0) + subBoost + recencyBoost
    }

    fun rankStories(
        stories: List<RankedClubStoryUi>,
        filterMode: StoryFilterMode,
        nowMillis: Long = System.currentTimeMillis()
    ): List<RankedClubStoryUi> {
        val active = stories.filter { it.expiresAtMillis > nowMillis || it.expiresAtMillis == 0L }
        val filtered = when (filterMode) {
            StoryFilterMode.ALL_CLUB -> active
            StoryFilterMode.SUBSCRIBED -> active.filter { it.isAuthorSubscribed || it.isMine }
        }
        return filtered
            .map { story ->
                story.copy(
                    engagementScore = computeEngagementScore(
                        likeCount = story.likeCount,
                        isAuthorSubscribed = story.isAuthorSubscribed,
                        createdAtMillis = story.createdAtMillis,
                        nowMillis = nowMillis
                    )
                )
            }
            .sortedWith(
                compareByDescending<RankedClubStoryUi> { it.engagementScore }
                    .thenByDescending { it.likeCount }
                    .thenByDescending { it.createdAtMillis }
            )
            .mapIndexed { index, story ->
                story.copy(rankPosition = index + 1)
            }
    }
}
