package com.example.features.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.AppConfig
import com.example.database.ChatThreadDoc
import com.example.database.ClubChatMessageDoc
import com.example.database.ClubRoomMetaDoc
import com.example.database.ClubStoryDoc
import com.example.database.DailyFoodLogDoc
import com.example.database.DirectChatMessageDoc
import com.example.database.LeaderboardStatDoc
import com.example.database.MemberFirestoreRepository
import com.example.database.MemberPresenceDoc
import com.example.database.MemberSettingsDoc
import com.example.database.UserProfileDoc
import com.example.database.safeFirebaseAuth
import com.example.database.toFriendlyFirestoreMessage
import com.example.remote.DeveloperControlStore
import com.example.remote.ProRestrictionTrigger
import com.example.remote.RemoteControlConfig
import com.example.utils.DateTimeUtils
import com.example.utils.ImageCompressionUtils
import com.example.utils.NotificationHelper
import com.example.utils.StreakAndLeaderboardEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ChatControlState(
    val activeRoomId: String? = null,
    val activePartner: ChatMemberSummary? = null,
    val hubSearchQuery: String = "",
    val draftsByRoom: Map<String, String> = emptyMap(),
    val activeReplyTarget: ChatReplyTarget? = null,
    val editingMessageId: String? = null,
    val pendingPhotoDataUri: String? = null,
    val isCompressingPhoto: Boolean = false,
    val pendingWorkoutCardSummary: String? = null,
    val inRoomSearchVisible: Boolean = false,
    val inRoomSearchQuery: String = "",
    val inRoomMatchCursor: Int = 0,
    val loungeLastReadMillis: Long = 0L,
    val loungeEntryFirstUnreadId: String? = null,
    val loungeEntryUnreadCount: Int = 0,
    val dmReadOverrides: Map<String, Long> = emptyMap(),
    val dmEntryFirstUnreadId: String? = null,
    val dmEntryUnreadCount: Int = 0,
    val earlierLoungeDocs: List<ClubChatMessageDoc> = emptyList(),
    val loungeExhausted: Boolean = false,
    val isLoadingEarlierLounge: Boolean = false,
    val earlierDirectByThread: Map<String, List<DirectChatMessageDoc>> = emptyMap(),
    val directExhaustedThreads: Set<String> = emptySet(),
    val isLoadingEarlierDirect: Boolean = false,
    val inAppToast: InAppChatToast? = null,
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val locallyBlockedIds: Set<String> = emptySet(),
    val locallyUnblockedIds: Set<String> = emptySet(),
    val storyFilterMode: StoryFilterMode = StoryFilterMode.ALL_CLUB,
    val isUploadingStory: Boolean = false,
    val storyStatusMessage: String? = null
)

private data class ChatSocialStreams(
    val profile: UserProfileDoc?,
    val leaderboard: List<LeaderboardStatDoc>,
    val loungeLive: List<ClubChatMessageDoc>,
    val loungeMeta: ClubRoomMetaDoc?,
    val threads: List<ChatThreadDoc>
)

private data class ChatContextStreams(
    val presenceList: List<MemberPresenceDoc>,
    val settings: MemberSettingsDoc?,
    val streakDays: Int,
    val todayCheckedIn: Boolean,
    val todayLog: DailyFoodLogDoc?,
    val remoteConfig: RemoteControlConfig,
    val isStudioUnlocked: Boolean,
    val activeStories: List<ClubStoryDoc> = emptyList(),
    val storyViewersByStoryId: Map<String, List<StoryViewerUi>> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
class MemberChatViewModel(
    private val repository: MemberFirestoreRepository,
    private val currentUserId: String,
    private val localPrefs: ChatLocalPrefs? = null,
    private val appContext: Context? = null
) : ViewModel() {

    private val sessionStartMillis = System.currentTimeMillis()
    private val seenToastMessageIds = mutableSetOf<String>()
    private val recordedViewedStoryIds = mutableSetOf<String>()
    private val seenThreadUpdateTimes = mutableMapOf<String, Long>()
    private var initialSnapshotsPrimed = false

    private var heartbeatJob: Job? = null
    private var typingIdleJob: Job? = null
    private var toastDismissJob: Job? = null
    private var lastTypingSentAtMs = 0L
    private var lastTypingThreadId: String? = null
    private var lastPresenceWriteMs = 0L
    private var isAppForeground = false

    private val uiControl = MutableStateFlow(
        ChatControlState(
            loungeLastReadMillis = localPrefs?.getLoungeLastReadMillis(0L) ?: 0L,
            draftsByRoom = localPrefs?.loadAllDrafts(listOf(ChatDomainUtils.ROOM_CLUB_LOUNGE)).orEmpty(),
            locallyBlockedIds = localPrefs?.getBlockedUserIds().orEmpty()
        )
    )

    private val freshTickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(15_000L)
        }
    }

    private val activeDirectMessagesFlow = uiControl
        .flatMapLatest { ctrl ->
            val partner = ctrl.activePartner
            if (partner == null) {
                flowOf(emptyList())
            } else {
                val threadId = repository.canonicalChatThreadId(currentUserId, partner.userId)
                repository.observeDirectMessages(threadId, WINDOW_LIMIT)
                    .catch { error ->
                        uiControl.update {
                            it.copy(
                                errorMessage = error.toFriendlyFirestoreMessage("Unable to load messages.")
                            )
                        }
                        emit(emptyList())
                    }
            }
        }

    private val socialStreams = combine(
        repository.observeUserProfile(currentUserId).catch { emit(null) },
        repository.observeLeaderboardStats().catch { emit(emptyList()) },
        repository.observeClubChatMessages(WINDOW_LIMIT).catch { error ->
            uiControl.update {
                it.copy(errorMessage = error.toFriendlyFirestoreMessage("Unable to sync Club Lounge."))
            }
            emit(emptyList())
        },
        repository.observeClubRoomMeta().catch { emit(null) },
        repository.observeMyDirectChatThreads(currentUserId).catch { error ->
            uiControl.update {
                it.copy(errorMessage = error.toFriendlyFirestoreMessage("Unable to load direct chats."))
            }
            emit(emptyList())
        }
    ) { profile, leaderboard, loungeLive, loungeMeta, threads ->
        ChatSocialStreams(profile, leaderboard, loungeLive, loungeMeta, threads)
    }

    private val attendanceAndTodayFlow = combine(
        repository.observeAttendanceRecords(currentUserId).catch { emit(emptyList()) },
        repository.observeLeaderboardStats().catch { emit(emptyList()) }
    ) { attendance, lb ->
        val todayKey = repository.todayDateKey()
        val checkedInToday = attendance.any { it.dateKey == todayKey }
        val computed = StreakAndLeaderboardEngine.computeAttendanceMetrics(attendance).currentStreakDays
        val synced = lb.firstOrNull { it.userId == currentUserId }?.currentStreakDays?.toInt() ?: 0
        maxOf(computed, synced) to checkedInToday
    }

    private val todayFoodFlow = repository.observeFoodLogs(currentUserId)
        .catch { emit(emptyList()) }
        .let { flow ->
            combine(flow, freshTickerFlow) { logs, _ ->
                val todayKey = repository.todayDateKey()
                logs.firstOrNull { it.dateKey == todayKey }
            }
        }

    private val myStoriesViewersFlow = repository.observeActiveClubStories()
        .catch { emit(emptyList()) }
        .flatMapLatest { stories ->
            val myStoryIds = stories
                .filter { it.authorUid == currentUserId && it.id.isNotBlank() }
                .map { it.id }
            if (myStoryIds.isEmpty()) {
                flowOf(emptyMap<String, List<StoryViewerUi>>())
            } else {
                val perStoryFlows = myStoryIds.map { sid ->
                    repository.observeStoryViewers(sid)
                        .map { viewerDocs ->
                            sid to viewerDocs.map { doc ->
                                StoryViewerUi(
                                    viewerUid = doc.viewerUid,
                                    viewerName = doc.viewerName.ifBlank { "Club Member" },
                                    viewerAvatarData = doc.viewerAvatarData,
                                    viewedAtMillis = doc.viewedAt?.toDate()?.time ?: 0L
                                )
                            }
                        }
                        .catch { emit(sid to emptyList()) }
                }
                combine(perStoryFlows) { pairs -> pairs.toMap() }
            }
        }

    private val studioAndStoriesFlow = combine(
        DeveloperControlStore.state,
        repository.observeActiveClubStories().catch { emit(emptyList()) },
        myStoriesViewersFlow
    ) { studioState, stories, storyViewers ->
        Triple(studioState, stories, storyViewers)
    }

    private val contextStreams = combine(
        repository.observePresenceList().catch { emit(emptyList()) },
        repository.observeMemberSettings(currentUserId).catch { emit(null) },
        attendanceAndTodayFlow,
        todayFoodFlow,
        studioAndStoriesFlow
    ) { presenceList, settings, (streak, checkedToday), todayLog, (studioState, stories, storyViewers) ->
        ChatContextStreams(
            presenceList = presenceList,
            settings = settings,
            streakDays = streak,
            todayCheckedIn = checkedToday,
            todayLog = todayLog,
            remoteConfig = studioState.effectiveConfig,
            isStudioUnlocked = studioState.isPinUnlockedSession,
            activeStories = stories,
            storyViewersByStoryId = storyViewers
        )
    }

    val uiState: StateFlow<MemberChatUiState> = combine(
        socialStreams,
        contextStreams,
        activeDirectMessagesFlow,
        uiControl,
        freshTickerFlow
    ) { social, ctx, dmLive, ctrl, nowMs ->
        val memberLookup = social.leaderboard.associateBy { it.userId }
        val presenceLookup = ctx.presenceList.associateBy { it.userId }
        val mutedRooms = ctx.settings?.mutedRoomIds.orEmpty().toSet()
        val effectiveBlockedIds = (
            ctx.settings?.blockedUserIds.orEmpty().toSet() - ctrl.locallyUnblockedIds
            ) + ctrl.locallyBlockedIds
        val profileName = social.profile?.fullName?.ifBlank { "Club Member" } ?: "Club Member"

        // Compute online members
        val onlineUids = ctx.presenceList
            .filter { ChatDomainUtils.isPresenceFreshOnline(it, nowMs) }
            .map { it.userId }
            .toSet()
        val loungeOnlineCount = maxOf(
            onlineUids.size,
            if (isAppForeground) 1 else 0
        )

        val remoteCfg = ctx.remoteConfig
        val maxEditMinutes = remoteCfg.maxChatEditMinutes.coerceIn(1, 120)
        val signedInEmail = social.profile?.email?.takeIf { it.isNotBlank() }
            ?: appContext?.let { safeFirebaseAuth(it)?.currentUser?.email }.orEmpty()
        val isDeveloperOwner = signedInEmail.equals(AppConfig.DEVELOPER_AUTHORIZED_EMAIL, ignoreCase = true)
        val isGloballyChatBlocked = remoteCfg.isUserGloballyChatBlocked(currentUserId)
        val isProMember = remoteCfg.isUserProMember(currentUserId, ctx.isStudioUnlocked)
        val editExpiredProTriggerEnabled = remoteCfg.proConfig.isTriggerEnabled(ProRestrictionTrigger.CHAT_EDIT_EXPIRED)

        // Merge & map Club Lounge messages (excluding blocked senders)
        val mergedLounge = (ctrl.earlierLoungeDocs + social.loungeLive)
            .distinctBy { it.id }
            .filter { it.senderId !in effectiveBlockedIds }
            .sortedWith(compareBy<ClubChatMessageDoc> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }.thenBy { it.id })
            .map { doc ->
                val lbEntry = memberLookup[doc.senderId]
                val millis = doc.createdAt?.toDate()?.time ?: nowMs
                val isMine = doc.senderId == currentUserId
                val canNormalEdit = !isGloballyChatBlocked && isMine &&
                    (isProMember || ChatDomainUtils.canEditMessage(isMine, millis, nowMs, maxEditMinutes))
                val canPromptProEdit = !isGloballyChatBlocked && isMine && !isProMember && !canNormalEdit &&
                    editExpiredProTriggerEnabled
                ChatMessageUi(
                    id = doc.id,
                    senderId = doc.senderId,
                    senderName = doc.senderName.ifBlank { lbEntry?.memberName ?: "Club Member" },
                    avatarData = lbEntry?.avatarData ?: if (isMine) social.profile?.avatarData else null,
                    senderStreakDays = maxOf(
                        doc.senderStreakDays.toInt(),
                        lbEntry?.currentStreakDays?.toInt() ?: 0
                    ),
                    text = doc.text,
                    imageData = doc.imageData,
                    workoutCardSummary = doc.workoutCardSummary,
                    replyToId = doc.replyToId,
                    replyToSender = doc.replyToSender,
                    replyToSnippet = doc.replyToSnippet,
                    reactions = doc.reactions,
                    myReaction = doc.reactions[currentUserId],
                    timestampMillis = millis,
                    timeLabel = DateTimeUtils.formatChatBubbleTime(millis),
                    isMine = isMine,
                    isEdited = doc.editedAt != null,
                    isReadByPartner = false,
                    canEdit = canNormalEdit,
                    canPromptProEdit = canPromptProEdit
                )
            }

        val loungeSearchMatches = if (ctrl.activeRoomId == ChatDomainUtils.ROOM_CLUB_LOUNGE && ctrl.inRoomSearchVisible) {
            ChatDomainUtils.computeSearchMatchIds(mergedLounge, ctrl.inRoomSearchQuery)
        } else {
            emptyList()
        }
        val activeLoungeSearchId = loungeSearchMatches.getOrNull(ctrl.inRoomMatchCursor)

        val loungeTimeline = ChatDomainUtils.buildTimelineRows(
            messages = mergedLounge,
            isGroupChat = true,
            firstUnreadMessageId = ctrl.loungeEntryFirstUnreadId,
            unreadDividerCount = ctrl.loungeEntryUnreadCount,
            searchMatchIds = loungeSearchMatches.toSet(),
            activeSearchMatchId = activeLoungeSearchId,
            nowMillis = nowMs
        )

        val loungeUnreadCount = if (ctrl.activeRoomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
            0
        } else {
            mergedLounge.count { !it.isMine && it.timestampMillis > ctrl.loungeLastReadMillis }
        }

        val latestLounge = mergedLounge.lastOrNull()
        val loungeLatestSender = latestLounge?.let { if (it.isMine) "You" else it.senderName.substringBefore(" ") }.orEmpty()
        val loungeLatestPreview = latestLounge?.previewSnippet ?: "Drop a check-in or say hello to the club"
        val loungeLatestTimeLabel = latestLounge?.let { DateTimeUtils.formatChatHubTime(it.timestampMillis, nowMs) }.orEmpty()

        // Map Direct Message threads (hide blocked partners from main list)
        val directThreadUis = social.threads.mapNotNull { thread ->
            val partnerUid = thread.participantUids.firstOrNull { it != currentUserId } ?: return@mapNotNull null
            if (partnerUid in effectiveBlockedIds) return@mapNotNull null
            val threadId = thread.id.ifBlank { repository.canonicalChatThreadId(currentUserId, partnerUid) }
            val lbPartner = memberLookup[partnerUid]
            val partnerName = thread.participantNames[partnerUid]
                ?.takeIf { it.isNotBlank() }
                ?: lbPartner?.memberName?.ifBlank { "Club Member" }
                ?: "Club Member"
            val updatedMillis = thread.updatedAt?.toDate()?.time ?: 0L
            val serverLastRead = thread.lastReadAtByUser[currentUserId]?.toDate()?.time ?: 0L
            val localLastRead = ctrl.dmReadOverrides[threadId] ?: 0L
            val effectiveMyLastRead = maxOf(serverLastRead, localLastRead)
            val partnerLastRead = thread.lastReadAtByUser[partnerUid]?.toDate()?.time ?: 0L
            val isUnread = ctrl.activeRoomId != threadId &&
                thread.lastSenderId.isNotBlank() &&
                thread.lastSenderId != currentUserId &&
                updatedMillis > effectiveMyLastRead

            val partnerTyping = ChatDomainUtils.isTypingFresh(thread.typingByUser[partnerUid], nowMs)
            val partnerOnline = partnerUid in onlineUids
            val isPhotoPreview = thread.lastMessageText.equals("Photo", ignoreCase = true)

            DirectThreadUi(
                threadId = threadId,
                partnerUid = partnerUid,
                partnerName = partnerName,
                partnerHandle = lbPartner?.handle,
                partnerBio = lbPartner?.bio,
                partnerAvatarData = lbPartner?.avatarData,
                partnerStreakDays = lbPartner?.currentStreakDays?.toInt() ?: 0,
                partnerIsOnline = partnerOnline,
                partnerIsTyping = partnerTyping,
                lastMessageText = thread.lastMessageText,
                lastMessageIsPhoto = isPhotoPreview,
                lastMessageFromMe = thread.lastSenderId == currentUserId,
                lastMessageReadByPartner = thread.lastSenderId == currentUserId &&
                    updatedMillis > 0L &&
                    partnerLastRead + 1500L >= updatedMillis,
                updatedAtMillis = updatedMillis,
                updatedTimeLabel = if (updatedMillis > 0L) DateTimeUtils.formatChatHubTime(updatedMillis, nowMs) else "",
                unreadCount = if (isUnread) 1 else 0,
                isMuted = threadId in mutedRooms
            )
        }

        val hubQuery = ctrl.hubSearchQuery.trim().lowercase()
        val filteredDirectThreads = if (hubQuery.isEmpty()) {
            directThreadUis
        } else {
            directThreadUis.filter {
                it.partnerName.lowercase().contains(hubQuery) ||
                    (it.partnerHandle?.lowercase()?.contains(hubQuery) == true) ||
                    it.lastMessageText.lowercase().contains(hubQuery)
            }
        }

        val activePartner = ctrl.activePartner
        val activeThreadId = activePartner?.let { repository.canonicalChatThreadId(currentUserId, it.userId) }
        val activeThreadDoc = activeThreadId?.let { tid -> social.threads.firstOrNull { it.id == tid } }
        val partnerLastReadMillis = activePartner?.userId?.let { pid ->
            activeThreadDoc?.lastReadAtByUser?.get(pid)?.toDate()?.time ?: 0L
        } ?: 0L

        val earlierDmDocs = activeThreadId?.let { ctrl.earlierDirectByThread[it].orEmpty() }.orEmpty()
        val mergedDmMessages = (earlierDmDocs + dmLive)
            .distinctBy { it.id }
            .sortedWith(compareBy<DirectChatMessageDoc> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }.thenBy { it.id })
            .map { doc ->
                val lbEntry = memberLookup[doc.senderId]
                val millis = doc.createdAt?.toDate()?.time ?: nowMs
                val isMine = doc.senderId == currentUserId
                val canNormalEdit = !isGloballyChatBlocked && isMine &&
                    (isProMember || ChatDomainUtils.canEditMessage(isMine, millis, nowMs, maxEditMinutes))
                val canPromptProEdit = !isGloballyChatBlocked && isMine && !isProMember && !canNormalEdit &&
                    editExpiredProTriggerEnabled
                ChatMessageUi(
                    id = doc.id,
                    senderId = doc.senderId,
                    senderName = doc.senderName.ifBlank { lbEntry?.memberName ?: "Club Member" },
                    avatarData = lbEntry?.avatarData ?: if (isMine) social.profile?.avatarData else activePartner?.avatarData,
                    senderStreakDays = lbEntry?.currentStreakDays?.toInt() ?: 0,
                    text = doc.text,
                    imageData = doc.imageData,
                    workoutCardSummary = doc.workoutCardSummary,
                    replyToId = doc.replyToId,
                    replyToSender = doc.replyToSender,
                    replyToSnippet = doc.replyToSnippet,
                    reactions = doc.reactions,
                    myReaction = doc.reactions[currentUserId],
                    timestampMillis = millis,
                    timeLabel = DateTimeUtils.formatChatBubbleTime(millis),
                    isMine = isMine,
                    isEdited = doc.editedAt != null,
                    isReadByPartner = isMine && partnerLastReadMillis + 1500L >= millis,
                    canEdit = canNormalEdit,
                    canPromptProEdit = canPromptProEdit
                )
            }

        val dmSearchMatches = if (activeThreadId != null && ctrl.activeRoomId == activeThreadId && ctrl.inRoomSearchVisible) {
            ChatDomainUtils.computeSearchMatchIds(mergedDmMessages, ctrl.inRoomSearchQuery)
        } else {
            emptyList()
        }
        val activeDmSearchId = dmSearchMatches.getOrNull(ctrl.inRoomMatchCursor)

        val directTimeline = ChatDomainUtils.buildTimelineRows(
            messages = mergedDmMessages,
            isGroupChat = false,
            firstUnreadMessageId = ctrl.dmEntryFirstUnreadId,
            unreadDividerCount = ctrl.dmEntryUnreadCount,
            searchMatchIds = dmSearchMatches.toSet(),
            activeSearchMatchId = activeDmSearchId,
            nowMillis = nowMs
        )

        val availableMembers = social.leaderboard
            .filter { it.userId.isNotBlank() && it.userId != currentUserId && it.userId !in effectiveBlockedIds }
            .distinctBy { it.userId }
            .map { stat ->
                val presence = presenceLookup[stat.userId]
                ChatMemberSummary(
                    userId = stat.userId,
                    memberName = stat.memberName.ifBlank { "Club Member" },
                    handle = stat.handle?.takeIf { it.isNotBlank() },
                    bio = stat.bio?.takeIf { it.isNotBlank() },
                    avatarData = stat.avatarData,
                    streakDays = stat.currentStreakDays.toInt(),
                    isOnline = ChatDomainUtils.isPresenceFreshOnline(presence, nowMs),
                    lastActiveMillis = presence?.lastActiveAt?.toDate()?.time ?: 0L
                )
            }
            .sortedWith(compareByDescending<ChatMemberSummary> { it.isOnline }.thenByDescending { it.streakDays })

        val blockedMembers = effectiveBlockedIds.map { blockedUid ->
            val stat = memberLookup[blockedUid]
            val threadName = social.threads
                .firstOrNull { blockedUid in it.participantUids }
                ?.participantNames?.get(blockedUid)
            ChatMemberSummary(
                userId = blockedUid,
                memberName = stat?.memberName?.ifBlank { threadName ?: "Blocked Member" }
                    ?: threadName?.ifBlank { "Blocked Member" }
                    ?: "Blocked Member",
                handle = stat?.handle?.takeIf { it.isNotBlank() },
                avatarData = stat?.avatarData,
                streakDays = stat?.currentStreakDays?.toInt() ?: 0
            )
        }.sortedBy { it.memberName.lowercase() }

        val resolvedActivePartner = activePartner?.let { partner ->
            availableMembers.firstOrNull { it.userId == partner.userId } ?: partner
        }
        val isActiveDmPartnerBlocked = activePartner?.userId?.let { it in effectiveBlockedIds } == true
        val activeDmOnline = resolvedActivePartner?.isOnline == true
        val activeDmTyping = activePartner?.userId?.let { pid ->
            ChatDomainUtils.isTypingFresh(activeThreadDoc?.typingByUser?.get(pid), nowMs)
        } == true

        val todayProtein = ctx.todayLog?.totalProteinGrams?.toInt() ?: 0
        val proteinGoal = ctx.settings?.proteinGoalGrams?.toInt()?.coerceIn(40, 400)
            ?: AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS
        val todayCard = ChatDomainUtils.buildTodayProgressCardSummary(
            streakDays = ctx.streakDays,
            checkedInToday = ctx.todayCheckedIn,
            todayProteinGrams = todayProtein,
            proteinGoalGrams = proteinGoal
        )

        val totalUnreadCount = loungeUnreadCount + directThreadUis.sumOf { it.unreadCount }

        // Evaluate incoming toast triggers cleanly without emitting historical bursts on first subscribe
        detectIncomingMessageToast(
            ctrl = ctrl,
            latestLounge = mergedLounge.lastOrNull(),
            directThreads = directThreadUis,
            memberLookup = memberLookup,
            mutedRooms = mutedRooms
        )

        val currentSearchMatches = if (ctrl.activeRoomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
            loungeSearchMatches
        } else {
            dmSearchMatches
        }

        MemberChatUiState(
            isLoading = false,
            currentUserId = currentUserId,
            currentUserName = profileName,
            currentUserAvatarData = social.profile?.avatarData,
            currentStreakDays = ctx.streakDays,
            todayCheckedIn = ctx.todayCheckedIn,
            todayProteinGrams = todayProtein,
            proteinGoalGrams = proteinGoal,
            todayProgressCardSummary = todayCard,
            hubSearchQuery = ctrl.hubSearchQuery,
            activeRoomId = ctrl.activeRoomId,
            loungeOnlineCount = loungeOnlineCount,
            totalActiveNowCount = loungeOnlineCount,
            loungeUnreadCount = loungeUnreadCount,
            totalUnreadCount = totalUnreadCount,
            loungeLatestSender = loungeLatestSender,
            loungeLatestPreview = loungeLatestPreview,
            loungeLatestTimeLabel = loungeLatestTimeLabel,
            isLoungeMuted = ChatDomainUtils.ROOM_CLUB_LOUNGE in mutedRooms,
            loungePinnedMessageId = social.loungeMeta?.pinnedMessageId,
            loungePinnedPreviewText = social.loungeMeta?.pinnedPreviewText,
            loungeMessages = mergedLounge,
            loungeTimeline = loungeTimeline,
            loungeSharedPhotos = mergedLounge.filter { !it.imageData.isNullOrBlank() }.asReversed(),
            canLoadEarlierLounge = !ctrl.loungeExhausted &&
                (social.loungeLive.size >= WINDOW_LIMIT.toInt() || ctrl.earlierLoungeDocs.isNotEmpty()),
            isLoadingEarlierLounge = ctrl.isLoadingEarlierLounge,
            directThreads = directThreadUis,
            filteredDirectThreads = filteredDirectThreads,
            activeDmPartner = resolvedActivePartner,
            activeThreadId = activeThreadId,
            activeDmOnline = activeDmOnline,
            activeDmTyping = activeDmTyping,
            activeDmMuted = activeThreadId != null && activeThreadId in mutedRooms,
            activeDmPinnedMessageId = activeThreadDoc?.pinnedMessageId,
            activeDmPinnedPreviewText = activeThreadDoc?.pinnedPreviewText,
            directMessages = mergedDmMessages,
            directTimeline = directTimeline,
            directSharedPhotos = mergedDmMessages.filter { !it.imageData.isNullOrBlank() }.asReversed(),
            canLoadEarlierDirect = activeThreadId != null &&
                activeThreadId !in ctrl.directExhaustedThreads &&
                (dmLive.size >= WINDOW_LIMIT.toInt() || earlierDmDocs.isNotEmpty()),
            isLoadingEarlierDirect = ctrl.isLoadingEarlierDirect,
            draftsByRoom = ctrl.draftsByRoom,
            activeReplyTarget = ctrl.activeReplyTarget,
            editingMessageId = ctrl.editingMessageId,
            pendingPhotoDataUri = ctrl.pendingPhotoDataUri,
            isCompressingPhoto = ctrl.isCompressingPhoto,
            pendingWorkoutCardSummary = ctrl.pendingWorkoutCardSummary,
            inRoomSearchVisible = ctrl.inRoomSearchVisible,
            inRoomSearchQuery = ctrl.inRoomSearchQuery,
            inRoomMatchMessageIds = currentSearchMatches,
            inRoomMatchCursor = if (currentSearchMatches.isEmpty()) 0 else ctrl.inRoomMatchCursor.coerceIn(0, currentSearchMatches.lastIndex),
            availableMembers = availableMembers,
            blockedUserIds = effectiveBlockedIds,
            blockedMembers = blockedMembers,
            isActiveDmPartnerBlocked = isActiveDmPartnerBlocked,
            isGloballyChatBlocked = isGloballyChatBlocked,
            clubLoungeReadOnly = remoteCfg.clubChatReadOnlyMode,
            isDeveloperOwner = isDeveloperOwner,
            isProMember = isProMember,
            canPromptChatReadOnlyPro = !isProMember && remoteCfg.proConfig.isTriggerEnabled(ProRestrictionTrigger.CHAT_READ_ONLY),
            canPromptChatBlockedPro = !isProMember && remoteCfg.proConfig.isTriggerEnabled(ProRestrictionTrigger.CHAT_BLOCKED),
            proUpgradeCtaLabel = remoteCfg.proConfig.ctaLabel.ifBlank { "Upgrade to Pro" },
            maxChatEditMinutes = maxEditMinutes,
            loungeNoticeText = remoteCfg.chatLoungeOverride.resolvedText(),
            loungePinnedModeratorNotice = remoteCfg.clubChatPinnedNotice.trim(),
            inAppToast = ctrl.inAppToast,
            isSending = ctrl.isSending,
            errorMessage = ctrl.errorMessage,
            rankedStories = run {
                val subscribedSet = ctx.settings?.subscribedAuthorIds.orEmpty().toSet()
                val mappedStories = ctx.activeStories
                    .filter { it.authorUid !in effectiveBlockedIds }
                    .map { doc ->
                        val lbAuthor = memberLookup[doc.authorUid]
                        RankedClubStoryUi(
                            storyId = doc.id,
                            authorUid = doc.authorUid,
                            authorName = doc.authorName.ifBlank { lbAuthor?.memberName ?: "Club Member" },
                            authorAvatarData = doc.authorAvatarData ?: lbAuthor?.avatarData,
                            authorStreakDays = maxOf(
                                doc.authorStreakDays.toInt(),
                                lbAuthor?.currentStreakDays?.toInt() ?: 0
                            ),
                            caption = doc.caption,
                            durationSeconds = doc.durationSeconds.toInt().coerceIn(1, 15),
                            chunkCount = doc.chunkCount.toInt().coerceAtLeast(1),
                            likeCount = doc.likeCount.toInt().coerceAtLeast(doc.likedByMap.size),
                            isLikedByMe = doc.likedByMap[currentUserId] == true,
                            isAuthorSubscribed = doc.authorUid in subscribedSet,
                            isMine = doc.authorUid == currentUserId,
                            createdAtMillis = doc.createdAt?.toDate()?.time ?: nowMs,
                            expiresAtMillis = doc.expiresAt?.toDate()?.time ?: (nowMs + StoryRankingEngine.STORY_TTL_MILLIS),
                            viewers = ctx.storyViewersByStoryId[doc.id].orEmpty()
                        )
                    }
                StoryRankingEngine.rankStories(
                    stories = mappedStories,
                    filterMode = ctrl.storyFilterMode,
                    nowMillis = nowMs
                )
            },
            totalActiveStoriesCount = ctx.activeStories.count { it.authorUid !in effectiveBlockedIds },
            storyFilterMode = ctrl.storyFilterMode,
            subscribedAuthorIds = ctx.settings?.subscribedAuthorIds.orEmpty().toSet(),
            isUploadingStory = ctrl.isUploadingStory,
            storyStatusMessage = ctrl.storyStatusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MemberChatUiState(isLoading = true, currentUserId = currentUserId)
    )

    private fun detectIncomingMessageToast(
        ctrl: ChatControlState,
        latestLounge: ChatMessageUi?,
        directThreads: List<DirectThreadUi>,
        memberLookup: Map<String, LeaderboardStatDoc>,
        mutedRooms: Set<String>
    ) {
        if (!initialSnapshotsPrimed) {
            latestLounge?.id?.let { seenToastMessageIds.add(it) }
            directThreads.forEach { seenThreadUpdateTimes[it.threadId] = it.updatedAtMillis }
            initialSnapshotsPrimed = true
            return
        }

        // Check incoming DM thread updates first
        directThreads.forEach { thread ->
            val prevUpdated = seenThreadUpdateTimes[thread.threadId] ?: 0L
            seenThreadUpdateTimes[thread.threadId] = thread.updatedAtMillis
            if (!thread.lastMessageFromMe &&
                thread.updatedAtMillis > prevUpdated &&
                thread.updatedAtMillis > sessionStartMillis - 5_000L &&
                (ctrl.activeRoomId != thread.threadId || !isAppForeground) &&
                !thread.isMuted
            ) {
                val lbPartner = memberLookup[thread.partnerUid]
                if (isAppForeground) {
                    showToast(
                        InAppChatToast(
                            id = "dm_${thread.threadId}_${thread.updatedAtMillis}",
                            roomId = thread.threadId,
                            partner = ChatMemberSummary(
                                userId = thread.partnerUid,
                                memberName = thread.partnerName,
                                handle = lbPartner?.handle,
                                bio = lbPartner?.bio,
                                avatarData = thread.partnerAvatarData,
                                streakDays = thread.partnerStreakDays,
                                isOnline = thread.partnerIsOnline
                            ),
                            senderName = thread.partnerName,
                            roomTitle = "Direct Message",
                            previewText = thread.lastMessageText,
                            avatarData = thread.partnerAvatarData
                        )
                    )
                }
                appContext?.let { ctx ->
                    NotificationHelper.showChatNotification(
                        context = ctx,
                        roomId = thread.threadId,
                        senderName = thread.partnerName,
                        previewText = thread.lastMessageText,
                        isDirect = true,
                        senderUid = thread.partnerUid
                    )
                }
                return
            }
        }

        // Check incoming Club Lounge message
        if (latestLounge != null &&
            latestLounge.id !in seenToastMessageIds &&
            !latestLounge.isMine &&
            latestLounge.timestampMillis > sessionStartMillis - 5_000L &&
            (ctrl.activeRoomId != ChatDomainUtils.ROOM_CLUB_LOUNGE || !isAppForeground) &&
            ChatDomainUtils.ROOM_CLUB_LOUNGE !in mutedRooms
        ) {
            seenToastMessageIds.add(latestLounge.id)
            if (isAppForeground) {
                showToast(
                    InAppChatToast(
                        id = "lounge_${latestLounge.id}",
                        roomId = ChatDomainUtils.ROOM_CLUB_LOUNGE,
                        partner = null,
                        senderName = latestLounge.senderName,
                        roomTitle = "Club Lounge",
                        previewText = latestLounge.previewSnippet,
                        avatarData = latestLounge.avatarData
                    )
                )
            }
            appContext?.let { ctx ->
                NotificationHelper.showChatNotification(
                    context = ctx,
                    roomId = ChatDomainUtils.ROOM_CLUB_LOUNGE,
                    senderName = latestLounge.senderName,
                    previewText = latestLounge.previewSnippet,
                    isDirect = false,
                    senderUid = latestLounge.senderId
                )
            }
        } else if (latestLounge != null) {
            seenToastMessageIds.add(latestLounge.id)
        }
    }

    private fun showToast(toast: InAppChatToast) {
        toastDismissJob?.cancel()
        uiControl.update { it.copy(inAppToast = toast) }
        toastDismissJob = viewModelScope.launch {
            delay(4500L)
            uiControl.update { current ->
                if (current.inAppToast?.id == toast.id) current.copy(inAppToast = null) else current
            }
        }
    }

    fun dismissToast() {
        toastDismissJob?.cancel()
        uiControl.update { it.copy(inAppToast = null) }
    }

    fun setForegroundActive(active: Boolean) {
        if (isAppForeground == active) return
        isAppForeground = active
        heartbeatJob?.cancel()
        if (active) {
            heartbeatJob = viewModelScope.launch {
                while (true) {
                    val roomId = uiControl.value.activeRoomId
                    runCatching { repository.updatePresenceHeartbeat(isOnline = true, activeRoomId = roomId) }
                    lastPresenceWriteMs = System.currentTimeMillis()
                    delay(55_000L)
                }
            }
        } else {
            val threadId = lastTypingThreadId
            lastTypingThreadId = null
            viewModelScope.launch(NonCancellable) {
                if (threadId != null) {
                    runCatching { repository.setDirectThreadTyping(threadId, false) }
                }
                runCatching { repository.updatePresenceHeartbeat(isOnline = false, activeRoomId = null) }
            }
        }
    }

    private fun pingPresenceRoomSwitch(roomId: String?) {
        if (!isAppForeground) return
        val now = System.currentTimeMillis()
        if (now - lastPresenceWriteMs < 8_000L) return
        lastPresenceWriteMs = now
        viewModelScope.launch {
            runCatching { repository.updatePresenceHeartbeat(isOnline = true, activeRoomId = roomId) }
        }
    }

    fun updateHubSearchQuery(query: String) {
        uiControl.update { it.copy(hubSearchQuery = query) }
    }

    fun openClubLoungeRoom() {
        clearPreviousTypingIfNeeded()
        val snapshot = uiState.value
        val unread = snapshot.loungeMessages.filter {
            !it.isMine && it.timestampMillis > uiControl.value.loungeLastReadMillis
        }
        val newestMillis = maxOf(
            System.currentTimeMillis(),
            snapshot.loungeMessages.lastOrNull()?.timestampMillis ?: 0L
        )
        localPrefs?.setLoungeLastReadMillis(newestMillis)
        val savedDraft = localPrefs?.getDraft(ChatDomainUtils.ROOM_CLUB_LOUNGE)
            ?: uiControl.value.draftsByRoom[ChatDomainUtils.ROOM_CLUB_LOUNGE].orEmpty()

        uiControl.update {
            it.copy(
                activeRoomId = ChatDomainUtils.ROOM_CLUB_LOUNGE,
                activePartner = null,
                loungeLastReadMillis = newestMillis,
                loungeEntryFirstUnreadId = unread.firstOrNull()?.id,
                loungeEntryUnreadCount = unread.size,
                activeReplyTarget = null,
                editingMessageId = null,
                pendingPhotoDataUri = null,
                pendingWorkoutCardSummary = null,
                inRoomSearchVisible = false,
                inRoomSearchQuery = "",
                inRoomMatchCursor = 0,
                inAppToast = if (it.inAppToast?.roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) null else it.inAppToast,
                draftsByRoom = it.draftsByRoom + (ChatDomainUtils.ROOM_CLUB_LOUNGE to savedDraft),
                errorMessage = null
            )
        }
        pingPresenceRoomSwitch(ChatDomainUtils.ROOM_CLUB_LOUNGE)
        appContext?.let { NotificationHelper.clearChatNotification(it, ChatDomainUtils.ROOM_CLUB_LOUNGE) }
    }

    fun openDirectThread(partner: ChatMemberSummary) {
        clearPreviousTypingIfNeeded()
        val threadId = repository.canonicalChatThreadId(currentUserId, partner.userId)
        val now = System.currentTimeMillis()
        val savedDraft = localPrefs?.getDraft(threadId)
            ?: uiControl.value.draftsByRoom[threadId].orEmpty()

        uiControl.update {
            it.copy(
                activeRoomId = threadId,
                activePartner = partner,
                dmReadOverrides = it.dmReadOverrides + (threadId to now),
                dmEntryFirstUnreadId = null,
                dmEntryUnreadCount = 0,
                activeReplyTarget = null,
                editingMessageId = null,
                pendingPhotoDataUri = null,
                pendingWorkoutCardSummary = null,
                inRoomSearchVisible = false,
                inRoomSearchQuery = "",
                inRoomMatchCursor = 0,
                inAppToast = if (it.inAppToast?.roomId == threadId) null else it.inAppToast,
                draftsByRoom = it.draftsByRoom + (threadId to savedDraft),
                errorMessage = null
            )
        }
        pingPresenceRoomSwitch(threadId)
        appContext?.let { NotificationHelper.clearChatNotification(it, threadId) }
        viewModelScope.launch {
            runCatching { repository.markDirectThreadRead(threadId) }
        }
    }

    fun openDirectThreadFromRow(thread: DirectThreadUi) {
        openDirectThread(
            ChatMemberSummary(
                userId = thread.partnerUid,
                memberName = thread.partnerName,
                handle = thread.partnerHandle,
                bio = thread.partnerBio,
                avatarData = thread.partnerAvatarData,
                streakDays = thread.partnerStreakDays,
                isOnline = thread.partnerIsOnline
            )
        )
    }

    fun markAllNotificationsRead() {
        val snapshot = uiState.value
        val now = System.currentTimeMillis()
        val newestLounge = maxOf(
            now,
            snapshot.loungeMessages.lastOrNull()?.timestampMillis ?: 0L
        )
        localPrefs?.setLoungeLastReadMillis(newestLounge)
        val unreadThreads = snapshot.directThreads.filter { it.unreadCount > 0 }
        val readUpdates = unreadThreads.associate { it.threadId to newestLounge }

        uiControl.update {
            it.copy(
                loungeLastReadMillis = newestLounge,
                dmReadOverrides = it.dmReadOverrides + readUpdates,
                inAppToast = null
            )
        }
        appContext?.let { ctx ->
            NotificationHelper.clearChatNotification(ctx, ChatDomainUtils.ROOM_CLUB_LOUNGE)
            unreadThreads.forEach { thread ->
                NotificationHelper.clearChatNotification(ctx, thread.threadId)
            }
        }
        if (unreadThreads.isNotEmpty()) {
            viewModelScope.launch {
                unreadThreads.forEach { thread ->
                    runCatching { repository.markDirectThreadRead(thread.threadId) }
                }
            }
        }
    }

    fun closeActiveRoom() {
        val leavingRoom = uiControl.value.activeRoomId
        clearPreviousTypingIfNeeded()
        if (leavingRoom == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
            val newest = maxOf(
                System.currentTimeMillis(),
                uiState.value.loungeMessages.lastOrNull()?.timestampMillis ?: 0L
            )
            localPrefs?.setLoungeLastReadMillis(newest)
            uiControl.update {
                it.copy(loungeLastReadMillis = newest)
            }
        } else if (leavingRoom != null) {
            val now = System.currentTimeMillis()
            uiControl.update {
                it.copy(dmReadOverrides = it.dmReadOverrides + (leavingRoom to now))
            }
            viewModelScope.launch {
                runCatching { repository.markDirectThreadRead(leavingRoom) }
            }
        }

        uiControl.update {
            it.copy(
                activeRoomId = null,
                activePartner = null,
                loungeEntryFirstUnreadId = null,
                loungeEntryUnreadCount = 0,
                dmEntryFirstUnreadId = null,
                dmEntryUnreadCount = 0,
                activeReplyTarget = null,
                editingMessageId = null,
                pendingPhotoDataUri = null,
                pendingWorkoutCardSummary = null,
                inRoomSearchVisible = false,
                inRoomSearchQuery = "",
                inRoomMatchCursor = 0,
                errorMessage = null
            )
        }
        pingPresenceRoomSwitch(null)
    }

    fun markActiveRoomReadNow() {
        val roomId = uiControl.value.activeRoomId ?: return
        val now = System.currentTimeMillis()
        if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
            val newest = maxOf(now, uiState.value.loungeMessages.lastOrNull()?.timestampMillis ?: 0L)
            localPrefs?.setLoungeLastReadMillis(newest)
            uiControl.update { it.copy(loungeLastReadMillis = newest) }
        } else {
            uiControl.update { it.copy(dmReadOverrides = it.dmReadOverrides + (roomId to now)) }
            viewModelScope.launch {
                runCatching { repository.markDirectThreadRead(roomId) }
            }
        }
        appContext?.let { NotificationHelper.clearChatNotification(it, roomId) }
    }

    fun onDraftChanged(text: String) {
        val roomId = uiControl.value.activeRoomId ?: return
        val clamped = text.take(500)
        localPrefs?.setDraft(roomId, clamped)
        uiControl.update {
            it.copy(draftsByRoom = it.draftsByRoom + (roomId to clamped))
        }

        if (roomId != ChatDomainUtils.ROOM_CLUB_LOUNGE && uiControl.value.editingMessageId == null) {
            if (clamped.isNotBlank()) {
                val now = System.currentTimeMillis()
                if (lastTypingThreadId != roomId || now - lastTypingSentAtMs >= 3000L) {
                    lastTypingSentAtMs = now
                    lastTypingThreadId = roomId
                    viewModelScope.launch {
                        runCatching { repository.setDirectThreadTyping(roomId, true) }
                    }
                }
                typingIdleJob?.cancel()
                typingIdleJob = viewModelScope.launch {
                    delay(4000L)
                    if (lastTypingThreadId == roomId) {
                        lastTypingThreadId = null
                        runCatching { repository.setDirectThreadTyping(roomId, false) }
                    }
                }
            } else {
                clearPreviousTypingIfNeeded()
            }
        }
    }

    private fun clearPreviousTypingIfNeeded() {
        typingIdleJob?.cancel()
        val prevThread = lastTypingThreadId
        if (prevThread != null) {
            lastTypingThreadId = null
            lastTypingSentAtMs = 0L
            viewModelScope.launch {
                runCatching { repository.setDirectThreadTyping(prevThread, false) }
            }
        }
    }

    fun startReply(message: ChatMessageUi) {
        uiControl.update {
            it.copy(
                activeReplyTarget = ChatReplyTarget(
                    messageId = message.id,
                    senderName = if (message.isMine) "You" else message.senderName,
                    snippet = message.previewSnippet
                ),
                editingMessageId = null
            )
        }
    }

    fun cancelReply() {
        uiControl.update { it.copy(activeReplyTarget = null) }
    }

    fun startEditMessage(message: ChatMessageUi) {
        val roomId = uiControl.value.activeRoomId ?: return
        val snapshot = uiState.value
        if (snapshot.isGloballyChatBlocked) {
            DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.CHAT_BLOCKED)
            uiControl.update { it.copy(errorMessage = "Chat access paused by club moderator.") }
            return
        }
        val maxEditMinutes = snapshot.maxChatEditMinutes
        val canEditNow = snapshot.isProMember ||
            ChatDomainUtils.canEditMessage(message.isMine, message.timestampMillis, maxEditMinutes = maxEditMinutes)
        if (!canEditNow) {
            DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.CHAT_EDIT_EXPIRED)
            uiControl.update {
                it.copy(errorMessage = "Messages can only be edited within $maxEditMinutes minutes of sending.")
            }
            return
        }
        val editableText = message.text
        localPrefs?.setDraft(roomId, editableText)
        uiControl.update {
            it.copy(
                editingMessageId = message.id,
                activeReplyTarget = null,
                pendingPhotoDataUri = null,
                pendingWorkoutCardSummary = null,
                draftsByRoom = it.draftsByRoom + (roomId to editableText)
            )
        }
    }

    fun cancelEdit() {
        val roomId = uiControl.value.activeRoomId
        if (roomId != null) {
            localPrefs?.setDraft(roomId, "")
        }
        uiControl.update { state ->
            state.copy(
                editingMessageId = null,
                draftsByRoom = if (roomId != null) state.draftsByRoom + (roomId to "") else state.draftsByRoom
            )
        }
    }

    fun attachGalleryPhoto(context: Context, uriString: String) {
        viewModelScope.launch {
            uiControl.update { it.copy(isCompressingPhoto = true, errorMessage = null) }
            try {
                val dataUri = ImageCompressionUtils.compressChatPhotoToDataUri(context, uriString)
                if (dataUri == null) {
                    uiControl.update {
                        it.copy(
                            isCompressingPhoto = false,
                            errorMessage = "Could not process that image. Please try another photo."
                        )
                    }
                } else {
                    uiControl.update {
                        it.copy(
                            isCompressingPhoto = false,
                            pendingPhotoDataUri = dataUri,
                            editingMessageId = null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                uiControl.update {
                    it.copy(
                        isCompressingPhoto = false,
                        errorMessage = "Failed to load selected photo."
                    )
                }
            }
        }
    }

    fun clearPendingPhoto() {
        uiControl.update { it.copy(pendingPhotoDataUri = null) }
    }

    fun toggleAttachTodayProgress() {
        val summary = uiState.value.todayProgressCardSummary
        uiControl.update { state ->
            val next = if (state.pendingWorkoutCardSummary == null) summary else null
            state.copy(pendingWorkoutCardSummary = next, editingMessageId = null)
        }
    }

    fun clearPendingWorkoutCard() {
        uiControl.update { it.copy(pendingWorkoutCardSummary = null) }
    }

    fun submitActiveMessage(onSuccess: () -> Unit = {}) {
        val ctrl = uiControl.value
        val roomId = ctrl.activeRoomId ?: return
        if (ctrl.isSending) return
        val draft = ctrl.draftsByRoom[roomId].orEmpty().trim()
        val editMsgId = ctrl.editingMessageId
        val snapshot = uiState.value
        if (snapshot.isGloballyChatBlocked) {
            DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.CHAT_BLOCKED)
            uiControl.update { it.copy(errorMessage = "Chat access paused by club moderator.") }
            return
        }
        if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE &&
            snapshot.clubLoungeReadOnly &&
            !snapshot.isDeveloperOwner &&
            !snapshot.isProMember
        ) {
            DeveloperControlStore.openProUpgradePopup(ProRestrictionTrigger.CHAT_READ_ONLY)
            uiControl.update { it.copy(errorMessage = "Club Lounge is currently in read-only mode (Admins & Pro only).") }
            return
        }

        if (editMsgId != null) {
            if (draft.isEmpty()) return
            viewModelScope.launch {
                uiControl.update { it.copy(isSending = true, errorMessage = null) }
                try {
                    val result = if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
                        repository.editClubChatMessage(editMsgId, draft)
                    } else {
                        repository.editDirectMessage(roomId, editMsgId, draft)
                    }
                    result.onSuccess {
                        localPrefs?.setDraft(roomId, "")
                        uiControl.update {
                            it.copy(
                                editingMessageId = null,
                                draftsByRoom = it.draftsByRoom + (roomId to "")
                            )
                        }
                        onSuccess()
                    }.onFailure { err ->
                        uiControl.update {
                            it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to edit message."))
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } finally {
                    uiControl.update { it.copy(isSending = false) }
                }
            }
            return
        }

        val photoData = ctrl.pendingPhotoDataUri
        val workoutCard = ctrl.pendingWorkoutCardSummary
        if (draft.isEmpty() && photoData.isNullOrBlank() && workoutCard.isNullOrBlank()) return

        val reply = ctrl.activeReplyTarget
        clearPreviousTypingIfNeeded()

        viewModelScope.launch {
            uiControl.update { it.copy(isSending = true, errorMessage = null) }
            try {
                val result = if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
                    repository.sendClubChatMessage(
                        senderName = snapshot.currentUserName,
                        senderStreakDays = snapshot.currentStreakDays,
                        text = draft,
                        replyToId = reply?.messageId,
                        replyToSender = reply?.senderName,
                        replyToSnippet = reply?.snippet,
                        imageData = photoData,
                        workoutCardSummary = workoutCard
                    )
                } else {
                    val partner = ctrl.activePartner ?: return@launch
                    repository.sendDirectMessage(
                        partnerUid = partner.userId,
                        partnerName = partner.memberName,
                        senderName = snapshot.currentUserName,
                        text = draft,
                        replyToId = reply?.messageId,
                        replyToSender = reply?.senderName,
                        replyToSnippet = reply?.snippet,
                        imageData = photoData,
                        workoutCardSummary = workoutCard
                    )
                }

                result.onSuccess {
                    localPrefs?.setDraft(roomId, "")
                    val now = System.currentTimeMillis()
                    if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
                        localPrefs?.setLoungeLastReadMillis(now)
                    }
                    uiControl.update {
                        it.copy(
                            draftsByRoom = it.draftsByRoom + (roomId to ""),
                            activeReplyTarget = null,
                            pendingPhotoDataUri = null,
                            pendingWorkoutCardSummary = null,
                            loungeLastReadMillis = if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) now else it.loungeLastReadMillis,
                            dmReadOverrides = if (roomId != ChatDomainUtils.ROOM_CLUB_LOUNGE) {
                                it.dmReadOverrides + (roomId to now)
                            } else it.dmReadOverrides
                        )
                    }
                    onSuccess()
                }.onFailure { err ->
                    uiControl.update {
                        it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to send message."))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                uiControl.update { it.copy(isSending = false) }
            }
        }
    }

    fun toggleReaction(message: ChatMessageUi, emoji: String) {
        val roomId = uiControl.value.activeRoomId ?: return
        val nextEmoji = if (message.myReaction == emoji) null else emoji
        viewModelScope.launch {
            val result = if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
                repository.toggleClubChatReaction(message.id, nextEmoji)
            } else {
                repository.toggleDirectMessageReaction(roomId, message.id, nextEmoji)
            }
            result.onFailure { err ->
                uiControl.update {
                    it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to update reaction."))
                }
            }
        }
    }

    fun pinMessage(message: ChatMessageUi) {
        val roomId = uiControl.value.activeRoomId ?: return
        val senderLabel = if (message.isMine) uiState.value.currentUserName else message.senderName
        val preview = "$senderLabel: ${message.previewSnippet}".take(180)
        viewModelScope.launch {
            val result = if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
                repository.pinClubChatMessage(message.id, preview, uiState.value.currentUserName)
            } else {
                repository.pinDirectMessage(roomId, message.id, preview)
            }
            result.onFailure { err ->
                uiControl.update {
                    it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to pin message."))
                }
            }
        }
    }

    fun unpinActiveRoomMessage() {
        val roomId = uiControl.value.activeRoomId ?: return
        viewModelScope.launch {
            val result = if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
                repository.pinClubChatMessage(null, null, null)
            } else {
                repository.pinDirectMessage(roomId, null, null)
            }
            result.onFailure { err ->
                uiControl.update {
                    it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to unpin message."))
                }
            }
        }
    }

    fun toggleActiveRoomMuted() {
        val roomId = uiControl.value.activeRoomId ?: return
        val currentlyMuted = if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
            uiState.value.isLoungeMuted
        } else {
            uiState.value.activeDmMuted
        }
        viewModelScope.launch {
            repository.setRoomMuted(roomId, !currentlyMuted).onFailure { err ->
                uiControl.update {
                    it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to update mute setting."))
                }
            }
        }
    }

    fun toggleInRoomSearch() {
        uiControl.update {
            val nextVisible = !it.inRoomSearchVisible
            it.copy(
                inRoomSearchVisible = nextVisible,
                inRoomSearchQuery = if (nextVisible) it.inRoomSearchQuery else "",
                inRoomMatchCursor = 0
            )
        }
    }

    fun updateInRoomSearchQuery(query: String) {
        uiControl.update { it.copy(inRoomSearchQuery = query, inRoomMatchCursor = 0) }
    }

    fun stepInRoomSearchMatch(delta: Int) {
        val matches = uiState.value.inRoomMatchMessageIds
        if (matches.isEmpty()) return
        uiControl.update { state ->
            val next = (state.inRoomMatchCursor + delta + matches.size) % matches.size
            state.copy(inRoomMatchCursor = next)
        }
    }

    fun deleteActiveRoomMessage(messageId: String) {
        val roomId = uiControl.value.activeRoomId ?: return
        if (roomId == ChatDomainUtils.ROOM_CLUB_LOUNGE) {
            deleteLoungeMessage(messageId)
        } else {
            deleteDirectMessage(messageId)
        }
    }

    fun deleteLoungeMessage(messageId: String) {
        viewModelScope.launch {
            try {
                val result = repository.deleteClubChatMessage(messageId)
                result.onFailure { err ->
                    uiControl.update {
                        it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to delete message."))
                    }
                }
                uiControl.update { state ->
                    state.copy(earlierLoungeDocs = state.earlierLoungeDocs.filterNot { it.id == messageId })
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun deleteDirectMessage(messageId: String) {
        val partner = uiControl.value.activePartner ?: return
        val threadId = repository.canonicalChatThreadId(currentUserId, partner.userId)
        viewModelScope.launch {
            try {
                val result = repository.deleteDirectMessage(threadId, messageId)
                result.onFailure { err ->
                    uiControl.update {
                        it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to delete message."))
                    }
                }
                uiControl.update { state ->
                    val current = state.earlierDirectByThread[threadId].orEmpty()
                    state.copy(
                        earlierDirectByThread = state.earlierDirectByThread +
                            (threadId to current.filterNot { it.id == messageId })
                    )
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun loadEarlierLoungeMessages() {
        val earliestMillis = uiState.value.loungeMessages.firstOrNull()?.timestampMillis ?: return
        if (uiControl.value.isLoadingEarlierLounge) return
        val cursor = com.google.firebase.Timestamp(java.util.Date(earliestMillis))
        viewModelScope.launch {
            uiControl.update { it.copy(isLoadingEarlierLounge = true, errorMessage = null) }
            try {
                repository.loadEarlierClubChatMessages(cursor, PAGE_BATCH_SIZE)
                    .onSuccess { older ->
                        uiControl.update { state ->
                            state.copy(
                                earlierLoungeDocs = (older + state.earlierLoungeDocs).distinctBy { it.id },
                                loungeExhausted = older.size < PAGE_BATCH_SIZE.toInt()
                            )
                        }
                    }
                    .onFailure { err ->
                        uiControl.update {
                            it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to load earlier messages."))
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } finally {
                uiControl.update { it.copy(isLoadingEarlierLounge = false) }
            }
        }
    }

    fun loadEarlierDirectMessages() {
        val partner = uiControl.value.activePartner ?: return
        val threadId = repository.canonicalChatThreadId(currentUserId, partner.userId)
        val earliestMillis = uiState.value.directMessages.firstOrNull()?.timestampMillis ?: return
        if (uiControl.value.isLoadingEarlierDirect) return
        val cursor = com.google.firebase.Timestamp(java.util.Date(earliestMillis))
        viewModelScope.launch {
            uiControl.update { it.copy(isLoadingEarlierDirect = true, errorMessage = null) }
            try {
                repository.loadEarlierDirectMessages(threadId, cursor, PAGE_BATCH_SIZE)
                    .onSuccess { older ->
                        uiControl.update { state ->
                            val merged = (older + state.earlierDirectByThread[threadId].orEmpty()).distinctBy { it.id }
                            state.copy(
                                earlierDirectByThread = state.earlierDirectByThread + (threadId to merged),
                                directExhaustedThreads = if (older.size < PAGE_BATCH_SIZE.toInt()) {
                                    state.directExhaustedThreads + threadId
                                } else {
                                    state.directExhaustedThreads
                                }
                            )
                        }
                    }
                    .onFailure { err ->
                        uiControl.update {
                            it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to load earlier messages."))
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } finally {
                uiControl.update { it.copy(isLoadingEarlierDirect = false) }
            }
        }
    }

    fun clearError() {
        uiControl.update { it.copy(errorMessage = null) }
    }

    fun blockUser(targetUid: String) {
        val clean = targetUid.trim()
        if (clean.isBlank() || clean == currentUserId) return
        localPrefs?.setUserBlocked(clean, true)
        uiControl.update {
            it.copy(
                locallyBlockedIds = it.locallyBlockedIds + clean,
                locallyUnblockedIds = it.locallyUnblockedIds - clean
            )
        }
        viewModelScope.launch {
            runCatching { repository.setUserBlocked(clean, true) }
        }
    }

    fun unblockUser(targetUid: String) {
        val clean = targetUid.trim()
        if (clean.isBlank()) return
        localPrefs?.setUserBlocked(clean, false)
        uiControl.update {
            it.copy(
                locallyBlockedIds = it.locallyBlockedIds - clean,
                locallyUnblockedIds = it.locallyUnblockedIds + clean
            )
        }
        viewModelScope.launch {
            runCatching { repository.setUserBlocked(clean, false) }
        }
    }

    fun setStoryFilterMode(mode: StoryFilterMode) {
        uiControl.update { it.copy(storyFilterMode = mode) }
    }

    fun clearStoryStatusMessage() {
        uiControl.update { it.copy(storyStatusMessage = null) }
    }

    fun toggleStoryLike(story: RankedClubStoryUi) {
        viewModelScope.launch {
            repository.toggleStoryLike(story.storyId, story.isLikedByMe)
                .onFailure { err ->
                    uiControl.update {
                        it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to like story."))
                    }
                }
        }
    }

    fun toggleSubscribeAuthor(authorUid: String) {
        if (authorUid.isBlank() || authorUid == currentUserId) return
        val currentlySubscribed = authorUid in uiState.value.subscribedAuthorIds
        viewModelScope.launch {
            repository.setAuthorSubscribed(authorUid, !currentlySubscribed)
                .onFailure { err ->
                    uiControl.update {
                        it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to update subscription."))
                    }
                }
        }
    }

    fun recordStoryView(story: RankedClubStoryUi) {
        if (story.isMine || story.storyId.isBlank() || story.authorUid == currentUserId) return
        if (!recordedViewedStoryIds.add(story.storyId)) return
        val snapshot = uiState.value
        viewModelScope.launch {
            repository.recordStoryView(
                storyId = story.storyId,
                storyAuthorUid = story.authorUid,
                viewerName = snapshot.currentUserName,
                viewerAvatarData = snapshot.currentUserAvatarData
            )
        }
    }

    fun uploadCameraStory(
        videoFile: java.io.File,
        durationSeconds: Int,
        caption: String,
        onSuccess: () -> Unit
    ) {
        if (uiControl.value.isUploadingStory) return
        val snapshot = uiState.value
        val profileAvatar = snapshot.currentUserAvatarData
            ?: snapshot.availableMembers.firstOrNull { it.userId == currentUserId }?.avatarData
        uiControl.update { it.copy(isUploadingStory = true, storyStatusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(kotlinx.coroutines.Dispatchers.IO) {
                repository.uploadCameraStory(
                    videoFile = videoFile,
                    durationSeconds = durationSeconds,
                    caption = caption,
                    authorName = snapshot.currentUserName,
                    authorAvatarData = profileAvatar,
                    authorStreakDays = snapshot.currentStreakDays
                )
            }
            uiControl.update { it.copy(isUploadingStory = false) }
            result.onSuccess {
                videoFile.delete()
                uiControl.update { it.copy(storyStatusMessage = "Story live for 24 hours!") }
                onSuccess()
            }.onFailure { err ->
                uiControl.update {
                    it.copy(storyStatusMessage = err.toFriendlyFirestoreMessage("Could not upload story."))
                }
            }
        }
    }

    fun deleteClubStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteClubStory(storyId)
                .onFailure { err ->
                    uiControl.update {
                        it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to delete story."))
                    }
                }
        }
    }

    suspend fun loadStoryVideoFile(context: Context, storyId: String): Result<java.io.File> {
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            repository.loadStoryVideoFile(context, storyId)
        }
    }

    override fun onCleared() {
        heartbeatJob?.cancel()
        typingIdleJob?.cancel()
        toastDismissJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val WINDOW_LIMIT = 60L
        const val PAGE_BATCH_SIZE = 40L
    }
}
