package com.example.features.chat

import com.example.database.MemberPresenceDoc
import com.example.utils.DateTimeUtils
import com.google.firebase.Timestamp

enum class ChatHubTab {
    LOUNGE,
    DIRECT
}

data class ChatMemberSummary(
    val userId: String,
    val memberName: String,
    val handle: String? = null,
    val bio: String? = null,
    val avatarData: String? = null,
    val streakDays: Int = 0,
    val isOnline: Boolean = false,
    val lastActiveMillis: Long = 0L
)

data class ChatReplyTarget(
    val messageId: String,
    val senderName: String,
    val snippet: String
)

data class WorkoutProgressCardData(
    val streakDays: Int,
    val checkedInToday: Boolean,
    val proteinPercent: Int,
    val proteinSummary: String
)

data class ChatMessageUi(
    val id: String,
    val senderId: String,
    val senderName: String,
    val avatarData: String?,
    val senderStreakDays: Int,
    val text: String,
    val imageData: String? = null,
    val workoutCardSummary: String? = null,
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToSnippet: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val myReaction: String? = null,
    val timestampMillis: Long = 0L,
    val timeLabel: String = "",
    val isMine: Boolean = false,
    val isEdited: Boolean = false,
    val isReadByPartner: Boolean = false,
    val canEdit: Boolean = false,
    val canPromptProEdit: Boolean = false
) {
    val previewSnippet: String
        get() = when {
            text.isNotBlank() -> text.take(120)
            !imageData.isNullOrBlank() -> "Photo"
            !workoutCardSummary.isNullOrBlank() -> "Today's Workout Progress"
            else -> "Message"
        }
}

sealed interface ChatTimelineRow {
    val rowKey: String

    data class DateHeader(
        override val rowKey: String,
        val label: String
    ) : ChatTimelineRow

    data class UnreadDivider(
        override val rowKey: String,
        val unreadCount: Int
    ) : ChatTimelineRow

    data class MessageBubble(
        override val rowKey: String,
        val message: ChatMessageUi,
        val showSenderHeader: Boolean,
        val showAvatar: Boolean,
        val compactTop: Boolean,
        val isSearchMatch: Boolean = false,
        val isActiveSearchMatch: Boolean = false
    ) : ChatTimelineRow
}

data class DirectThreadUi(
    val threadId: String,
    val partnerUid: String,
    val partnerName: String,
    val partnerHandle: String? = null,
    val partnerBio: String? = null,
    val partnerAvatarData: String? = null,
    val partnerStreakDays: Int = 0,
    val partnerIsOnline: Boolean = false,
    val partnerIsTyping: Boolean = false,
    val lastMessageText: String = "",
    val lastMessageIsPhoto: Boolean = false,
    val lastMessageFromMe: Boolean = false,
    val lastMessageReadByPartner: Boolean = false,
    val updatedAtMillis: Long = 0L,
    val updatedTimeLabel: String = "",
    val unreadCount: Int = 0,
    val isMuted: Boolean = false
)

data class InAppChatToast(
    val id: String,
    val roomId: String,
    val partner: ChatMemberSummary? = null,
    val senderName: String,
    val roomTitle: String,
    val previewText: String,
    val avatarData: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class MemberChatUiState(
    val isLoading: Boolean = true,
    val currentUserId: String = "",
    val currentUserName: String = "Club Member",
    val currentStreakDays: Int = 0,
    val todayCheckedIn: Boolean = false,
    val todayProteinGrams: Int = 0,
    val proteinGoalGrams: Int = 140,
    val todayProgressCardSummary: String = "",
    val hubSearchQuery: String = "",
    val activeRoomId: String? = null,
    val loungeOnlineCount: Int = 0,
    val totalActiveNowCount: Int = 0,
    val loungeUnreadCount: Int = 0,
    val totalUnreadCount: Int = 0,
    val loungeLatestSender: String = "",
    val loungeLatestPreview: String = "Drop a check-in or say hello to the club",
    val loungeLatestTimeLabel: String = "",
    val isLoungeMuted: Boolean = false,
    val loungePinnedMessageId: String? = null,
    val loungePinnedPreviewText: String? = null,
    val loungeMessages: List<ChatMessageUi> = emptyList(),
    val loungeTimeline: List<ChatTimelineRow> = emptyList(),
    val loungeSharedPhotos: List<ChatMessageUi> = emptyList(),
    val canLoadEarlierLounge: Boolean = false,
    val isLoadingEarlierLounge: Boolean = false,
    val directThreads: List<DirectThreadUi> = emptyList(),
    val filteredDirectThreads: List<DirectThreadUi> = emptyList(),
    val activeDmPartner: ChatMemberSummary? = null,
    val activeThreadId: String? = null,
    val activeDmOnline: Boolean = false,
    val activeDmTyping: Boolean = false,
    val activeDmMuted: Boolean = false,
    val activeDmPinnedMessageId: String? = null,
    val activeDmPinnedPreviewText: String? = null,
    val directMessages: List<ChatMessageUi> = emptyList(),
    val directTimeline: List<ChatTimelineRow> = emptyList(),
    val directSharedPhotos: List<ChatMessageUi> = emptyList(),
    val canLoadEarlierDirect: Boolean = false,
    val isLoadingEarlierDirect: Boolean = false,
    val draftsByRoom: Map<String, String> = emptyMap(),
    val activeReplyTarget: ChatReplyTarget? = null,
    val editingMessageId: String? = null,
    val pendingPhotoDataUri: String? = null,
    val isCompressingPhoto: Boolean = false,
    val pendingWorkoutCardSummary: String? = null,
    val inRoomSearchVisible: Boolean = false,
    val inRoomSearchQuery: String = "",
    val inRoomMatchMessageIds: List<String> = emptyList(),
    val inRoomMatchCursor: Int = 0,
    val availableMembers: List<ChatMemberSummary> = emptyList(),
    val blockedUserIds: Set<String> = emptySet(),
    val blockedMembers: List<ChatMemberSummary> = emptyList(),
    val isActiveDmPartnerBlocked: Boolean = false,
    val isGloballyChatBlocked: Boolean = false,
    val clubLoungeReadOnly: Boolean = false,
    val isDeveloperOwner: Boolean = false,
    val isProMember: Boolean = false,
    val canPromptChatReadOnlyPro: Boolean = false,
    val canPromptChatBlockedPro: Boolean = false,
    val proUpgradeCtaLabel: String = "Upgrade to Pro",
    val maxChatEditMinutes: Int = 10,
    val loungeNoticeText: String = "",
    val loungePinnedModeratorNotice: String = "",
    val inAppToast: InAppChatToast? = null,
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val rankedStories: List<RankedClubStoryUi> = emptyList(),
    val totalActiveStoriesCount: Int = 0,
    val storyFilterMode: StoryFilterMode = StoryFilterMode.ALL_CLUB,
    val subscribedAuthorIds: Set<String> = emptySet(),
    val isUploadingStory: Boolean = false,
    val storyStatusMessage: String? = null
)

object ChatDomainUtils {

    const val ROOM_CLUB_LOUNGE = "lounge"
    const val PRESENCE_FRESHNESS_MS = 180_000L
    const val TYPING_FRESHNESS_MS = 8_000L
    const val EDIT_WINDOW_MS = 10L * 60L * 1000L
    private const val GROUP_GAP_MS = 3L * 60L * 1000L

    val QuickReactions = listOf("👍", "🔥", "💪", "❤️", "😂")

    fun isPresenceFreshOnline(doc: MemberPresenceDoc?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (doc == null || !doc.isOnline) return false
        val lastActive = doc.lastActiveAt?.toDate()?.time ?: doc.updatedAt?.toDate()?.time ?: return false
        return lastActive >= nowMillis - PRESENCE_FRESHNESS_MS
    }

    fun isTypingFresh(typingTimestamp: Timestamp?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val millis = typingTimestamp?.toDate()?.time ?: return false
        return millis >= nowMillis - TYPING_FRESHNESS_MS
    }

    fun canEditMessage(
        isMine: Boolean,
        createdAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        maxEditMinutes: Int = 10
    ): Boolean {
        if (!isMine || createdAtMillis <= 0L) return false
        val windowMs = maxEditMinutes.coerceIn(1, 1440).toLong() * 60L * 1000L
        val elapsed = nowMillis - createdAtMillis
        return elapsed in 0L..windowMs
    }

    fun buildTodayProgressCardSummary(
        streakDays: Int,
        checkedInToday: Boolean,
        todayProteinGrams: Int,
        proteinGoalGrams: Int
    ): String {
        val safeGoal = proteinGoalGrams.coerceAtLeast(1)
        val pct = ((todayProteinGrams.toFloat() / safeGoal.toFloat()) * 100f).toInt().coerceIn(0, 999)
        val checkLabel = if (checkedInToday) "Checked in today" else "Not checked in yet"
        return "${streakDays}d streak • $checkLabel • $pct% protein (${todayProteinGrams}/${safeGoal}g)"
    }

    fun parseWorkoutCardSummary(raw: String?): WorkoutProgressCardData? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("•").map { it.trim() }
        val streak = parts.getOrNull(0)?.substringBefore("d")?.toIntOrNull() ?: 0
        val checkedIn = parts.getOrNull(1)?.contains("Checked in", ignoreCase = true) == true
        val proteinPart = parts.getOrNull(2).orEmpty()
        val pct = proteinPart.substringBefore("%").trim().toIntOrNull() ?: 0
        val grams = proteinPart.substringAfter("(", "").substringBefore(")").trim()
        return WorkoutProgressCardData(
            streakDays = streak,
            checkedInToday = checkedIn,
            proteinPercent = pct,
            proteinSummary = grams.ifBlank { "$pct% target" }
        )
    }

    fun buildTimelineRows(
        messages: List<ChatMessageUi>,
        isGroupChat: Boolean,
        firstUnreadMessageId: String? = null,
        unreadDividerCount: Int = 0,
        searchMatchIds: Set<String> = emptySet(),
        activeSearchMatchId: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ChatTimelineRow> {
        if (messages.isEmpty()) return emptyList()
        val rows = ArrayList<ChatTimelineRow>(messages.size + 6)
        var prevMsg: ChatMessageUi? = null
        var insertedUnreadDivider = false

        messages.forEachIndexed { index, msg ->
            val needDateHeader = prevMsg == null || !DateTimeUtils.isSameCalendarDay(prevMsg!!.timestampMillis, msg.timestampMillis)
            if (needDateHeader) {
                rows += ChatTimelineRow.DateHeader(
                    rowKey = "date_${msg.id}_${msg.timestampMillis}",
                    label = DateTimeUtils.formatChatDateHeader(msg.timestampMillis, nowMillis)
                )
            }

            if (!insertedUnreadDivider && firstUnreadMessageId != null && msg.id == firstUnreadMessageId && unreadDividerCount > 0) {
                rows += ChatTimelineRow.UnreadDivider(
                    rowKey = "unread_${msg.id}",
                    unreadCount = unreadDividerCount
                )
                insertedUnreadDivider = true
            }

            val groupedWithPrev = prevMsg != null &&
                !needDateHeader &&
                prevMsg!!.senderId == msg.senderId &&
                (msg.timestampMillis - prevMsg!!.timestampMillis) in 0L..GROUP_GAP_MS &&
                firstUnreadMessageId != msg.id

            val nextMsg = messages.getOrNull(index + 1)
            val groupedWithNext = nextMsg != null &&
                DateTimeUtils.isSameCalendarDay(msg.timestampMillis, nextMsg.timestampMillis) &&
                nextMsg.senderId == msg.senderId &&
                (nextMsg.timestampMillis - msg.timestampMillis) in 0L..GROUP_GAP_MS

            rows += ChatTimelineRow.MessageBubble(
                rowKey = msg.id,
                message = msg,
                showSenderHeader = isGroupChat && !msg.isMine && !groupedWithPrev,
                showAvatar = isGroupChat && !msg.isMine && !groupedWithNext,
                compactTop = groupedWithPrev,
                isSearchMatch = msg.id in searchMatchIds,
                isActiveSearchMatch = msg.id == activeSearchMatchId
            )
            prevMsg = msg
        }
        return rows
    }

    fun computeSearchMatchIds(messages: List<ChatMessageUi>, query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return messages.filter { msg ->
            msg.text.lowercase().contains(q) ||
                msg.senderName.lowercase().contains(q) ||
                (msg.workoutCardSummary?.lowercase()?.contains(q) == true)
        }.map { it.id }
    }
}
