package com.example.features.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.database.ChatThreadDoc
import com.example.database.ClubChatMessageDoc
import com.example.database.DirectChatMessageDoc
import com.example.database.LeaderboardStatDoc
import com.example.database.MemberFirestoreRepository
import com.example.database.UserProfileDoc
import com.example.database.toFriendlyFirestoreMessage
import com.example.utils.DateTimeUtils
import com.example.utils.StreakAndLeaderboardEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ChatHubTab {
    LOUNGE,
    DIRECT
}

data class ChatMemberSummary(
    val userId: String,
    val memberName: String,
    val avatarData: String?,
    val streakDays: Int
)

data class ChatMessageUi(
    val id: String,
    val senderId: String,
    val senderName: String,
    val avatarData: String?,
    val senderStreakDays: Int,
    val text: String,
    val timestampMillis: Long,
    val timeLabel: String,
    val isMine: Boolean
)

data class DirectThreadUi(
    val threadId: String,
    val partnerUid: String,
    val partnerName: String,
    val partnerAvatarData: String?,
    val partnerStreakDays: Int,
    val lastMessageText: String,
    val lastMessageFromMe: Boolean,
    val updatedAtMillis: Long,
    val updatedTimeLabel: String
)

data class MemberChatUiState(
    val isLoading: Boolean = true,
    val selectedTab: ChatHubTab = ChatHubTab.LOUNGE,
    val currentUserName: String = "Club Member",
    val currentStreakDays: Int = 0,
    val loungeMessages: List<ChatMessageUi> = emptyList(),
    val canLoadEarlierLounge: Boolean = false,
    val isLoadingEarlierLounge: Boolean = false,
    val directThreads: List<DirectThreadUi> = emptyList(),
    val activeDmPartner: ChatMemberSummary? = null,
    val activeThreadId: String? = null,
    val directMessages: List<ChatMessageUi> = emptyList(),
    val canLoadEarlierDirect: Boolean = false,
    val isLoadingEarlierDirect: Boolean = false,
    val availableMembers: List<ChatMemberSummary> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null
)

private data class ChatPaginationState(
    val selectedTab: ChatHubTab = ChatHubTab.LOUNGE,
    val activePartner: ChatMemberSummary? = null,
    val earlierLoungeDocs: List<ClubChatMessageDoc> = emptyList(),
    val loungeExhausted: Boolean = false,
    val isLoadingEarlierLounge: Boolean = false,
    val earlierDirectByThread: Map<String, List<DirectChatMessageDoc>> = emptyMap(),
    val directExhaustedThreads: Set<String> = emptySet(),
    val isLoadingEarlierDirect: Boolean = false,
    val isSending: Boolean = false,
    val errorMessage: String? = null
)

private data class ChatCoreStreams(
    val profile: UserProfileDoc?,
    val leaderboard: List<LeaderboardStatDoc>,
    val loungeLive: List<ClubChatMessageDoc>,
    val threads: List<ChatThreadDoc>,
    val myAttendanceStreak: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class MemberChatViewModel(
    private val repository: MemberFirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val uiControl = MutableStateFlow(ChatPaginationState())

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

    private val myStreakFlow = repository.observeAttendanceRecords(currentUserId)
        .catch { emit(emptyList()) }
        .let { flow ->
            combine(flow, repository.observeLeaderboardStats().catch { emit(emptyList()) }) { attendance, lb ->
                val computed = StreakAndLeaderboardEngine.computeAttendanceMetrics(attendance).currentStreakDays
                val synced = lb.firstOrNull { it.userId == currentUserId }?.currentStreakDays?.toInt() ?: 0
                maxOf(computed, synced)
            }
        }

    private val coreStreams = combine(
        repository.observeUserProfile(currentUserId).catch { emit(null) },
        repository.observeLeaderboardStats().catch { emit(emptyList()) },
        repository.observeClubChatMessages(WINDOW_LIMIT).catch { error ->
            uiControl.update {
                it.copy(errorMessage = error.toFriendlyFirestoreMessage("Unable to sync Club Lounge."))
            }
            emit(emptyList())
        },
        repository.observeMyDirectChatThreads(currentUserId).catch { error ->
            uiControl.update {
                it.copy(errorMessage = error.toFriendlyFirestoreMessage("Unable to load direct chats."))
            }
            emit(emptyList())
        },
        myStreakFlow
    ) { profile, leaderboard, loungeLive, threads, myStreak ->
        ChatCoreStreams(profile, leaderboard, loungeLive, threads, myStreak)
    }

    val uiState: StateFlow<MemberChatUiState> = combine(
        coreStreams,
        activeDirectMessagesFlow,
        uiControl
    ) { core, dmLive, ctrl ->
        val memberLookup = core.leaderboard.associateBy { it.userId }
        val profileName = core.profile?.fullName?.ifBlank { "Club Member" } ?: "Club Member"

        // Merge paginated earlier docs + live window (60 max) deduped by document ID
        val mergedLounge = (ctrl.earlierLoungeDocs + core.loungeLive)
            .distinctBy { it.id }
            .sortedWith(compareBy<ClubChatMessageDoc> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }.thenBy { it.id })
            .map { doc ->
                val lbEntry = memberLookup[doc.senderId]
                val millis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                ChatMessageUi(
                    id = doc.id,
                    senderId = doc.senderId,
                    senderName = doc.senderName.ifBlank { lbEntry?.memberName ?: "Club Member" },
                    avatarData = lbEntry?.avatarData ?: if (doc.senderId == currentUserId) core.profile?.avatarData else null,
                    senderStreakDays = maxOf(
                        doc.senderStreakDays.toInt(),
                        lbEntry?.currentStreakDays?.toInt() ?: 0
                    ),
                    text = doc.text,
                    timestampMillis = millis,
                    timeLabel = DateTimeUtils.formatChatTime(millis),
                    isMine = doc.senderId == currentUserId
                )
            }

        val canLoadEarlierLounge = !ctrl.loungeExhausted &&
            (core.loungeLive.size >= WINDOW_LIMIT.toInt() || ctrl.earlierLoungeDocs.isNotEmpty())

        val directThreadUis = core.threads.mapNotNull { thread ->
            val partnerUid = thread.participantUids.firstOrNull { it != currentUserId } ?: return@mapNotNull null
            val lbPartner = memberLookup[partnerUid]
            val partnerName = thread.participantNames[partnerUid]
                ?.takeIf { it.isNotBlank() }
                ?: lbPartner?.memberName?.ifBlank { "Club Member" }
                ?: "Club Member"
            val updatedMillis = thread.updatedAt?.toDate()?.time ?: 0L
            DirectThreadUi(
                threadId = thread.id.ifBlank { repository.canonicalChatThreadId(currentUserId, partnerUid) },
                partnerUid = partnerUid,
                partnerName = partnerName,
                partnerAvatarData = lbPartner?.avatarData,
                partnerStreakDays = lbPartner?.currentStreakDays?.toInt() ?: 0,
                lastMessageText = thread.lastMessageText,
                lastMessageFromMe = thread.lastSenderId == currentUserId,
                updatedAtMillis = updatedMillis,
                updatedTimeLabel = if (updatedMillis > 0L) DateTimeUtils.formatChatTime(updatedMillis) else ""
            )
        }

        val activePartner = ctrl.activePartner
        val activeThreadId = activePartner?.let { repository.canonicalChatThreadId(currentUserId, it.userId) }
        val earlierDmDocs = activeThreadId?.let { ctrl.earlierDirectByThread[it].orEmpty() }.orEmpty()

        val mergedDmMessages = (earlierDmDocs + dmLive)
            .distinctBy { it.id }
            .sortedWith(compareBy<DirectChatMessageDoc> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }.thenBy { it.id })
            .map { doc ->
                val lbEntry = memberLookup[doc.senderId]
                val millis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                ChatMessageUi(
                    id = doc.id,
                    senderId = doc.senderId,
                    senderName = doc.senderName.ifBlank { lbEntry?.memberName ?: "Club Member" },
                    avatarData = lbEntry?.avatarData ?: if (doc.senderId == currentUserId) core.profile?.avatarData else activePartner?.avatarData,
                    senderStreakDays = lbEntry?.currentStreakDays?.toInt() ?: 0,
                    text = doc.text,
                    timestampMillis = millis,
                    timeLabel = DateTimeUtils.formatChatTime(millis),
                    isMine = doc.senderId == currentUserId
                )
            }

        val canLoadEarlierDirect = activeThreadId != null &&
            activeThreadId !in ctrl.directExhaustedThreads &&
            (dmLive.size >= WINDOW_LIMIT.toInt() || earlierDmDocs.isNotEmpty())

        val availableMembers = core.leaderboard
            .filter { it.userId.isNotBlank() && it.userId != currentUserId }
            .distinctBy { it.userId }
            .map { stat ->
                ChatMemberSummary(
                    userId = stat.userId,
                    memberName = stat.memberName.ifBlank { "Club Member" },
                    avatarData = stat.avatarData,
                    streakDays = stat.currentStreakDays.toInt()
                )
            }
            .sortedByDescending { it.streakDays }

        MemberChatUiState(
            isLoading = false,
            selectedTab = ctrl.selectedTab,
            currentUserName = profileName,
            currentStreakDays = core.myAttendanceStreak,
            loungeMessages = mergedLounge,
            canLoadEarlierLounge = canLoadEarlierLounge,
            isLoadingEarlierLounge = ctrl.isLoadingEarlierLounge,
            directThreads = directThreadUis,
            activeDmPartner = activePartner,
            activeThreadId = activeThreadId,
            directMessages = mergedDmMessages,
            canLoadEarlierDirect = canLoadEarlierDirect,
            isLoadingEarlierDirect = ctrl.isLoadingEarlierDirect,
            availableMembers = availableMembers,
            isSending = ctrl.isSending,
            errorMessage = ctrl.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MemberChatUiState(isLoading = true)
    )

    fun selectTab(tab: ChatHubTab) {
        uiControl.update { it.copy(selectedTab = tab, errorMessage = null) }
    }

    fun openDirectThread(partner: ChatMemberSummary) {
        uiControl.update {
            it.copy(
                selectedTab = ChatHubTab.DIRECT,
                activePartner = partner,
                errorMessage = null
            )
        }
    }

    fun openDirectThreadFromRow(thread: DirectThreadUi) {
        openDirectThread(
            ChatMemberSummary(
                userId = thread.partnerUid,
                memberName = thread.partnerName,
                avatarData = thread.partnerAvatarData,
                streakDays = thread.partnerStreakDays
            )
        )
    }

    fun closeDirectThread() {
        uiControl.update { it.copy(activePartner = null, errorMessage = null) }
    }

    fun clearError() {
        uiControl.update { it.copy(errorMessage = null) }
    }

    fun sendLoungeMessage(rawText: String, onSuccess: () -> Unit = {}) {
        val text = rawText.trim()
        if (text.isEmpty() || uiControl.value.isSending) return
        val snapshot = uiState.value
        viewModelScope.launch {
            uiControl.update { it.copy(isSending = true, errorMessage = null) }
            try {
                val result = repository.sendClubChatMessage(
                    senderName = snapshot.currentUserName,
                    senderStreakDays = snapshot.currentStreakDays,
                    text = text
                )
                result.onSuccess {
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

    fun sendDirectMessage(rawText: String, onSuccess: () -> Unit = {}) {
        val partner = uiControl.value.activePartner ?: return
        val text = rawText.trim()
        if (text.isEmpty() || uiControl.value.isSending) return
        val snapshot = uiState.value
        viewModelScope.launch {
            uiControl.update { it.copy(isSending = true, errorMessage = null) }
            try {
                val result = repository.sendDirectMessage(
                    partnerUid = partner.userId,
                    partnerName = partner.memberName,
                    senderName = snapshot.currentUserName,
                    text = text
                )
                result.onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    uiControl.update {
                        it.copy(errorMessage = err.toFriendlyFirestoreMessage("Unable to send direct message."))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                uiControl.update { it.copy(isSending = false) }
            }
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

    companion object {
        const val WINDOW_LIMIT = 60L
        const val PAGE_BATCH_SIZE = 40L
    }
}
