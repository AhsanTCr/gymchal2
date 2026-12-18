package com.example.remote

import android.content.Context
import android.content.SharedPreferences
import com.example.config.AppConfig
import com.example.database.ClubChatMessageDoc
import com.example.database.DatabaseConfig
import com.example.database.LeaderboardStatDoc
import com.example.database.OperationType
import com.example.database.findFirestoreException
import com.example.database.handleFirestoreError
import com.example.database.safeFirebaseAuth
import com.example.database.safeFirebaseFirestore
import com.example.database.toFriendlyFirestoreMessage
import com.example.features.ai.ApiSecurityAlertDoc
import com.example.updater.AppUpdateManager
import com.example.utils.NetworkConnectivityHelper
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Central real-time store for Hidden Developer Studio controls synced across every
 * signed-in device via Firestore `/app_config/remote_control` + local offline cache.
 */
object DeveloperControlStore {

    private const val PREFS_NAME = "gymchal_remote_ctrl_v1"
    private const val KEY_CACHED_JSON = "cached_config_json"
    private const val KEY_LAST_POPUP_ID = "last_popup_id"
    private const val KEY_POPUP_LAST_SHOWN_PREFIX = "popup_last_shown_"
    private const val KEY_POPUP_COUNT_PREFIX = "popup_count_"
    private const val KEY_LAST_BROADCAST_ID = "last_delivered_broadcast_id"
    private const val KEY_SEEN_INTRO_CAMPAIGN_PREFIX = "seen_feature_intro_"
    private const val KEY_SEEN_INTRO_BADGE_PREFIX = "seen_feature_badge_"

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    private val _state = MutableStateFlow(DeveloperStudioState())
    val state: StateFlow<DeveloperStudioState> = _state.asStateFlow()

    @Volatile
    private var listener: ListenerRegistration? = null

    @Volatile
    private var initialized = false

    fun initializeAndSubscribe(context: Context) {
        val appContext = context.applicationContext
        if (!initialized) {
            initialized = true
            val cached = loadCachedConfig(appContext)
            if (cached != null) {
                _state.update { it.copy(liveConfig = cached) }
                applyRemoteFlagsToUpdater(cached)
            }
        }
        startFirestoreListener(appContext)
    }

    fun startFirestoreListener(context: Context) {
        val appContext = context.applicationContext
        val firestore = safeFirebaseFirestore(appContext) ?: return
        val auth = safeFirebaseAuth(appContext)
        if (auth?.currentUser == null) return
        if (listener != null) return

        listener = firestore.document(AppConfig.REMOTE_CONTROL_DOC_PATH)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _state.update {
                        it.copy(
                            isSyncConnected = false,
                            lastSyncError = error.localizedMessage
                        )
                    }
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val parsed = RemoteControlConfig.fromMap(snapshot.data)
                    saveCachedConfig(appContext, parsed)
                    _state.update {
                        it.copy(
                            liveConfig = parsed,
                            isSyncConnected = true,
                            lastSyncError = null
                        )
                    }
                    applyRemoteFlagsToUpdater(parsed)
                } else {
                    _state.update {
                        it.copy(isSyncConnected = true, lastSyncError = null)
                    }
                }
            }
    }

    fun stopFirestoreListener() {
        listener?.remove()
        listener = null
        _state.update {
            it.copy(
                isSyncConnected = false,
                popupShownThisSession = false,
                activeTimedPopupId = null,
                activeProUpgradeRequest = null
            )
        }
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val ok = pin.trim() == AppConfig.DEVELOPER_STUDIO_PIN
        if (ok) {
            _state.update { it.copy(isPinUnlockedSession = true) }
        }
        return ok
    }

    fun canOpenStudioWithoutPin(
        email: String?,
        isEmailVerified: Boolean,
        passwordlessEnabled: Boolean = _state.value.effectiveConfig.developerPasswordlessWhenVerified
    ): Boolean {
        if (!passwordlessEnabled || !isEmailVerified) return false
        return email?.trim()?.equals(AppConfig.DEVELOPER_AUTHORIZED_EMAIL, ignoreCase = true) == true
    }

    fun canOpenStudioWithoutPin(context: Context): Boolean {
        val user = safeFirebaseAuth(context)?.currentUser ?: return false
        return canOpenStudioWithoutPin(
            email = user.email,
            isEmailVerified = user.isEmailVerified,
            passwordlessEnabled = _state.value.effectiveConfig.developerPasswordlessWhenVerified
        )
    }

    fun unlockVerifiedOwnerSession(context: Context): Boolean {
        val allowed = canOpenStudioWithoutPin(context)
        if (allowed) {
            _state.update { it.copy(isPinUnlockedSession = true) }
        }
        return allowed
    }

    fun lockStudioSession() {
        _state.update {
            it.copy(
                isPinUnlockedSession = false,
                isFeatureIntroPreviewActive = false,
                isTimedPopupPreviewFromStudio = false,
                isPaymentProofPreviewActive = false
            )
        }
    }

    fun canPublishToGlobalCloud(context: Context): Boolean {
        val email = safeFirebaseAuth(context)?.currentUser?.email?.trim()?.lowercase().orEmpty()
        return email == AppConfig.DEVELOPER_AUTHORIZED_EMAIL.lowercase()
    }

    fun setLocalPreview(config: RemoteControlConfig?) {
        _state.update { it.copy(localPreviewConfig = config) }
        applyRemoteFlagsToUpdater(config ?: _state.value.liveConfig)
    }

    fun clearPublishFeedback() {
        _state.update { it.copy(publishFeedback = null) }
    }

    fun publishRemoteConfig(
        context: Context,
        draft: RemoteControlConfig,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!NetworkConnectivityHelper.isConnectedToInternet(appContext)) {
            val msg = "Offline — Connect to the internet to publish live."
            _state.update { it.copy(publishFeedback = msg) }
            onComplete(false, msg)
            return
        }
        val auth = safeFirebaseAuth(appContext)
        val user = auth?.currentUser
        val email = user?.email?.trim().orEmpty()
        if (!email.equals(AppConfig.DEVELOPER_AUTHORIZED_EMAIL, ignoreCase = true)) {
            val msg = "Live global sync restricted to ${AppConfig.DEVELOPER_AUTHORIZED_EMAIL}. Use Local Preview on this device."
            _state.update { it.copy(publishFeedback = msg) }
            onComplete(false, msg)
            return
        }
        val firestore = safeFirebaseFirestore(appContext)
        if (firestore == null) {
            val msg = "Firestore is not initialized."
            _state.update { it.copy(publishFeedback = msg) }
            onComplete(false, msg)
            return
        }

        scope.launch {
            _state.update { it.copy(isPublishing = true, publishFeedback = null) }
            try {
                if (user != null && !user.isEmailVerified) {
                    runCatching {
                        user.reload().await()
                        user.getIdToken(true).await()
                    }
                }
                firestore.document(AppConfig.REMOTE_CONTROL_DOC_PATH)
                    .set(draft.toFirestoreMap(email))
                    .await()
                val committed = draft.copy(
                    updatedByEmail = email,
                    updatedAtMs = System.currentTimeMillis()
                )
                saveCachedConfig(appContext, committed)
                applyRemoteFlagsToUpdater(committed)
                val msg = "Published live to all devices!"
                _state.update {
                    it.copy(
                        isPublishing = false,
                        liveConfig = committed,
                        localPreviewConfig = null,
                        publishFeedback = msg
                    )
                }
                onComplete(true, msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = toStudioWriteErrorMessage(
                    appContext,
                    e,
                    "Failed to publish live configuration."
                )
                _state.update {
                    it.copy(isPublishing = false, publishFeedback = msg)
                }
                onComplete(false, msg)
            }
        }
    }

    /**
     * Resets all Developer Studio locks, screen blurs, feature pauses, popups, tickers,
     * banners, overrides, and cooldown caches back to clean zeroed factory defaults locally
     * and publishes them to Firestore when online and owner-authorized.
     */
    fun resetAllToNormal(
        context: Context,
        onComplete: (Boolean, String, RemoteControlConfig) -> Unit = { _, _, _ -> }
    ) {
        val appContext = context.applicationContext
        val cleanDefaults = RemoteControlConfig.factoryNormalDefaults()

        resetPopupCooldowns(appContext, popupId = null)
        clearSeenFeatureIntros(appContext)
        prefs(appContext).edit()
            .remove(KEY_CACHED_JSON)
            .remove(KEY_LAST_BROADCAST_ID)
            .apply()
        saveCachedConfig(appContext, cleanDefaults)
        applyRemoteFlagsToUpdater(cleanDefaults)

        _state.update {
            it.copy(
                liveConfig = cleanDefaults,
                localPreviewConfig = null,
                activeTimedPopupId = null,
                isTimedPopupPreviewFromStudio = false,
                popupShownThisSession = false,
                activeProUpgradeRequest = null,
                isFeatureIntroPreviewActive = false,
                isPaymentProofPreviewActive = false
            )
        }

        if (!NetworkConnectivityHelper.isConnectedToInternet(appContext)) {
            val msg = "Offline — Connect to the internet to sync factory reset to cloud. Local device settings were reset."
            _state.update { it.copy(publishFeedback = msg) }
            onComplete(false, msg, cleanDefaults)
            return
        }

        val auth = safeFirebaseAuth(appContext)
        val email = auth?.currentUser?.email?.trim().orEmpty()
        if (!email.equals(AppConfig.DEVELOPER_AUTHORIZED_EMAIL, ignoreCase = true)) {
            val msg = "Local device reset to normal (cloud publish restricted to ${AppConfig.DEVELOPER_AUTHORIZED_EMAIL})."
            _state.update { it.copy(publishFeedback = msg) }
            onComplete(false, msg, cleanDefaults)
            return
        }

        val firestore = safeFirebaseFirestore(appContext)
        if (firestore == null) {
            val msg = "Local device reset to normal (Firestore unavailable)."
            _state.update { it.copy(publishFeedback = msg) }
            onComplete(false, msg, cleanDefaults)
            return
        }

        val user = auth?.currentUser
        scope.launch {
            _state.update { it.copy(isPublishing = true, publishFeedback = null) }
            try {
                if (user != null && !user.isEmailVerified) {
                    runCatching {
                        user.reload().await()
                        user.getIdToken(true).await()
                    }
                }
                firestore.document(AppConfig.REMOTE_CONTROL_DOC_PATH)
                    .set(cleanDefaults.toFirestoreMap(email))
                    .await()
                val committed = cleanDefaults.copy(
                    updatedByEmail = email,
                    updatedAtMs = System.currentTimeMillis()
                )
                saveCachedConfig(appContext, committed)
                applyRemoteFlagsToUpdater(committed)
                val msg = "All Developer Studio settings reset to normal locally and synced to cloud!"
                _state.update {
                    it.copy(
                        isPublishing = false,
                        liveConfig = committed,
                        localPreviewConfig = null,
                        publishFeedback = msg
                    )
                }
                onComplete(true, msg, committed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = toStudioWriteErrorMessage(
                    appContext,
                    e,
                    "Local settings reset, but failed to sync cloud reset."
                )
                _state.update { it.copy(isPublishing = false, publishFeedback = msg) }
                onComplete(false, msg, cleanDefaults)
            }
        }
    }

    fun observeClubLoungeForStudio(context: Context, limit: Long = 50L): Flow<List<ClubChatMessageDoc>> {
        val appContext = context.applicationContext
        val firestore = safeFirebaseFirestore(appContext) ?: return flowOf(emptyList())
        if (safeFirebaseAuth(appContext)?.currentUser == null) return flowOf(emptyList())
        return firestore.collection(DatabaseConfig.Collections.CLUB_CHAT_MESSAGES)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ClubChatMessageDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { emit(emptyList()) }
    }

    fun observeClubMembersForStudio(context: Context): Flow<List<LeaderboardStatDoc>> {
        val appContext = context.applicationContext
        val firestore = safeFirebaseFirestore(appContext) ?: return flowOf(emptyList())
        if (safeFirebaseAuth(appContext)?.currentUser == null) return flowOf(emptyList())
        return firestore.collection("leaderboard_stats")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(LeaderboardStatDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.memberName.lowercase() }
            }
            .catch { emit(emptyList()) }
    }

    /**
     * Live member directory merging `users`, `leaderboard_stats`, and `presence`
     * so members remain visible in Developer Studio even after removal from Ranks.
     */
    fun observeAllMembersForStudio(context: Context): Flow<List<StudioMemberSummary>> {
        val appContext = context.applicationContext
        val firestore = safeFirebaseFirestore(appContext) ?: return flowOf(emptyList())
        if (safeFirebaseAuth(appContext)?.currentUser == null) return flowOf(emptyList())

        return callbackFlow {
            var userDocs = emptyList<DocumentSnapshot>()
            var leaderboardDocs = emptyList<LeaderboardStatDoc>()
            var onlineUids = emptySet<String>()

            fun emitMerged() {
                val usersByUid = userDocs.associateBy { doc ->
                    doc.getString("userId")?.takeIf { it.isNotBlank() } ?: doc.id
                }
                val lbByUid = leaderboardDocs.associateBy { it.userId }
                val allUids = (usersByUid.keys + lbByUid.keys).distinct()
                val merged = allUids.map { uid ->
                    val userDoc = usersByUid[uid]
                    val lb = lbByUid[uid]
                    val resolvedName = userDoc?.getString("fullName")?.trim()?.takeIf { it.isNotBlank() }
                        ?: lb?.memberName?.trim()?.takeIf { it.isNotBlank() }
                        ?: "Member"
                    val resolvedHandle = userDoc?.getString("handle")?.trim()?.takeIf { it.isNotBlank() }
                        ?: lb?.handle?.trim().orEmpty()
                    StudioMemberSummary(
                        userId = uid,
                        memberName = resolvedName,
                        handle = resolvedHandle,
                        email = userDoc?.getString("email").orEmpty(),
                        memberCode = userDoc?.getString("memberCode").orEmpty(),
                        isInRanks = lb != null,
                        currentStreakDays = (lb?.currentStreakDays ?: 0L).toInt(),
                        monthlyVisits = (lb?.monthlyVisits ?: 0L).toInt(),
                        isOnline = uid in onlineUids
                    )
                }.sortedWith(
                    compareByDescending<StudioMemberSummary> { it.isOnline }
                        .thenByDescending { it.isInRanks }
                        .thenBy { it.memberName.lowercase() }
                )
                trySend(merged)
            }

            val regs = mutableListOf<ListenerRegistration>()
            regs += firestore.collection("users")
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        userDocs = snap.documents
                        emitMerged()
                    }
                }
            regs += firestore.collection("leaderboard_stats")
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        leaderboardDocs = snap.toObjects(LeaderboardStatDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                        emitMerged()
                    }
                }
            regs += firestore.collection(DatabaseConfig.Collections.PRESENCE)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        onlineUids = snap.documents.mapNotNull { doc ->
                            val uid = doc.getString("userId")?.takeIf { it.isNotBlank() } ?: doc.id
                            if (doc.getBoolean("isOnline") == true) uid else null
                        }.toSet()
                        emitMerged()
                    }
                }

            awaitClose {
                regs.forEach { runCatching { it.remove() } }
            }
        }
    }

    fun removeMemberFromRanksAsDeveloper(
        context: Context,
        targetUserId: String,
        targetName: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!NetworkConnectivityHelper.isConnectedToInternet(appContext)) {
            onComplete(false, "Offline — Connect to the internet to remove a member from ranks.")
            return
        }
        if (!canPublishToGlobalCloud(appContext)) {
            onComplete(false, "Only ${AppConfig.DEVELOPER_AUTHORIZED_EMAIL} can remove members from ranks.")
            return
        }
        val cleanUid = targetUserId.trim()
        if (cleanUid.isBlank()) {
            onComplete(false, "Invalid member ID.")
            return
        }
        val firestore = safeFirebaseFirestore(appContext) ?: run {
            onComplete(false, "Firestore is not initialized.")
            return
        }
        scope.launch {
            try {
                firestore.collection("leaderboard_stats")
                    .document(cleanUid)
                    .delete()
                    .await()
                val label = targetName.trim().ifBlank { cleanUid.take(10) }
                onComplete(true, "Removed $label from Ranks & Leaderboard.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onComplete(false, toStudioWriteErrorMessage(appContext, e, "Failed to remove member from ranks."))
            }
        }
    }

    fun deleteMemberAccountAsDeveloper(
        context: Context,
        targetUserId: String,
        targetName: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!NetworkConnectivityHelper.isConnectedToInternet(appContext)) {
            onComplete(false, "Offline — Connect to the internet to delete an account.")
            return
        }
        if (!canPublishToGlobalCloud(appContext)) {
            onComplete(false, "Only ${AppConfig.DEVELOPER_AUTHORIZED_EMAIL} can delete member accounts.")
            return
        }
        val auth = safeFirebaseAuth(appContext)
        val cleanUid = targetUserId.trim()
        if (cleanUid.isBlank()) {
            onComplete(false, "Invalid member ID.")
            return
        }
        if (auth?.currentUser?.uid == cleanUid) {
            onComplete(false, "Cannot delete your own active Developer account from here.")
            return
        }
        val firestore = safeFirebaseFirestore(appContext) ?: run {
            onComplete(false, "Firestore is not initialized.")
            return
        }
        scope.launch {
            try {
                val userRef = firestore.collection("users").document(cleanUid)
                val subcollections = listOf(
                    "memberships",
                    "payment_requests",
                    "payments",
                    "attendance",
                    "food_logs",
                    "settings",
                    "badges"
                )
                for (sub in subcollections) {
                    val docs = runCatching { userRef.collection(sub).get().await().documents }.getOrDefault(emptyList())
                    docs.chunked(300).forEach { chunk ->
                        val batch = firestore.batch()
                        chunk.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }

                // Clean up user's 24h stories and nested chunk/viewer subcollections
                val stories = runCatching {
                    firestore.collection(DatabaseConfig.Collections.CLUB_STORIES)
                        .whereEqualTo("authorUid", cleanUid)
                        .get()
                        .await()
                        .documents
                }.getOrDefault(emptyList())
                for (storyDoc in stories) {
                    val chunks = runCatching {
                        storyDoc.reference.collection("chunks").get().await().documents
                    }.getOrDefault(emptyList())
                    chunks.chunked(300).forEach { chunkList ->
                        val batch = firestore.batch()
                        chunkList.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                    val viewers = runCatching {
                        storyDoc.reference.collection("viewers").get().await().documents
                    }.getOrDefault(emptyList())
                    viewers.chunked(300).forEach { viewerList ->
                        val batch = firestore.batch()
                        viewerList.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                    runCatching { storyDoc.reference.delete().await() }
                }

                // Clean up leaderboard rank, live presence, popup telemetry, and referral docs
                runCatching {
                    firestore.collection("leaderboard_stats").document(cleanUid).delete().await()
                }
                runCatching {
                    firestore.collection(DatabaseConfig.Collections.PRESENCE).document(cleanUid).delete().await()
                }
                runCatching {
                    firestore.collection("popup_telemetry").document(cleanUid).delete().await()
                }
                val referralDocs = runCatching {
                    firestore.collection("referrals")
                        .whereEqualTo("referredUserId", cleanUid)
                        .get()
                        .await()
                        .documents
                }.getOrDefault(emptyList())
                referralDocs.forEach { refDoc -> runCatching { refDoc.reference.delete().await() } }
                runCatching {
                    firestore.collection("referrals").document("ref_$cleanUid").delete().await()
                }

                // Finally remove the root user profile document
                userRef.delete().await()

                // Strip removed userId from remote blocklist / Pro lists if present
                val currentCfg = _state.value.liveConfig
                if (cleanUid in currentCfg.blockedChatUserIds || cleanUid in currentCfg.proMemberUserIds) {
                    val cleanedConfig = currentCfg.copy(
                        blockedChatUserIds = currentCfg.blockedChatUserIds - cleanUid,
                        proMemberUserIds = currentCfg.proMemberUserIds - cleanUid
                    )
                    val email = auth?.currentUser?.email.orEmpty()
                    runCatching {
                        firestore.document(AppConfig.REMOTE_CONTROL_DOC_PATH)
                            .set(cleanedConfig.toFirestoreMap(email))
                            .await()
                    }
                }

                val label = targetName.trim().ifBlank { cleanUid.take(10) }
                onComplete(true, "Deleted $label's Firestore account, ranks, attendance, and logs.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onComplete(false, toStudioWriteErrorMessage(appContext, e, "Failed to delete member account."))
            }
        }
    }

    fun deleteClubMessageAsDeveloper(
        context: Context,
        messageId: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!NetworkConnectivityHelper.isConnectedToInternet(appContext)) {
            onComplete(false, "Offline — Connect to the internet to delete messages.")
            return
        }
        if (!canPublishToGlobalCloud(appContext)) {
            onComplete(false, "Only ${AppConfig.DEVELOPER_AUTHORIZED_EMAIL} can moderate Club Lounge.")
            return
        }
        val firestore = safeFirebaseFirestore(appContext)
        if (firestore == null) {
            onComplete(false, "Firestore is not initialized.")
            return
        }
        scope.launch {
            try {
                firestore.collection(DatabaseConfig.Collections.CLUB_CHAT_MESSAGES)
                    .document(messageId)
                    .delete()
                    .await()
                onComplete(true, "Message deleted from Club Lounge.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onComplete(false, toStudioWriteErrorMessage(appContext, e, "Failed to delete Club Lounge message."))
            }
        }
    }

    fun clearAllClubLoungeAsDeveloper(
        context: Context,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!NetworkConnectivityHelper.isConnectedToInternet(appContext)) {
            onComplete(false, "Offline — Connect to the internet to clear Club Lounge.")
            return
        }
        if (!canPublishToGlobalCloud(appContext)) {
            onComplete(false, "Only ${AppConfig.DEVELOPER_AUTHORIZED_EMAIL} can clear Club Lounge.")
            return
        }
        val firestore = safeFirebaseFirestore(appContext)
        if (firestore == null) {
            onComplete(false, "Firestore is not initialized.")
            return
        }
        scope.launch {
            try {
                val docs = firestore.collection(DatabaseConfig.Collections.CLUB_CHAT_MESSAGES)
                    .get()
                    .await()
                    .documents
                var deletedCount = 0
                docs.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc ->
                        batch.delete(doc.reference)
                        deletedCount += 1
                    }
                    batch.commit().await()
                }
                runCatching {
                    firestore.collection(DatabaseConfig.Collections.CLUB_ROOM_META)
                        .document("lounge")
                        .delete()
                        .await()
                }
                onComplete(true, "Cleared $deletedCount Club Lounge messages.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onComplete(false, toStudioWriteErrorMessage(appContext, e, "Failed to clear Club Lounge history."))
            }
        }
    }

    fun observeApiSecurityAlertsForStudio(
        context: Context,
        limit: Long = 40L
    ): Flow<List<ApiSecurityAlertDoc>> {
        val appContext = context.applicationContext
        val firestore = safeFirebaseFirestore(appContext) ?: return flowOf(emptyList())
        if (!canPublishToGlobalCloud(appContext)) return flowOf(emptyList())
        return firestore.collection(DatabaseConfig.Collections.API_SECURITY_ALERTS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ApiSecurityAlertDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                if (error is CancellationException && error.findFirestoreException() == null) throw error
                handleFirestoreError(error, OperationType.LIST, DatabaseConfig.Collections.API_SECURITY_ALERTS)
                emit(emptyList())
            }
    }

    fun markSecurityAlertResolved(
        context: Context,
        alertId: String,
        resolved: Boolean,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!canPublishToGlobalCloud(appContext)) {
            onComplete(false, "Only ${AppConfig.DEVELOPER_AUTHORIZED_EMAIL} can update security alerts.")
            return
        }
        val firestore = safeFirebaseFirestore(appContext) ?: run {
            onComplete(false, "Firestore is not initialized.")
            return
        }
        scope.launch {
            try {
                firestore.collection(DatabaseConfig.Collections.API_SECURITY_ALERTS)
                    .document(alertId)
                    .update("resolved", resolved)
                    .await()
                onComplete(true, if (resolved) "Alert marked resolved." else "Alert reopened.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "${DatabaseConfig.Collections.API_SECURITY_ALERTS}/$alertId")
                onComplete(false, toStudioWriteErrorMessage(appContext, e, "Failed to update security alert."))
            }
        }
    }

    fun deleteSecurityAlert(
        context: Context,
        alertId: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!canPublishToGlobalCloud(appContext)) {
            onComplete(false, "Only ${AppConfig.DEVELOPER_AUTHORIZED_EMAIL} can delete security alerts.")
            return
        }
        val firestore = safeFirebaseFirestore(appContext) ?: run {
            onComplete(false, "Firestore is not initialized.")
            return
        }
        scope.launch {
            try {
                firestore.collection(DatabaseConfig.Collections.API_SECURITY_ALERTS)
                    .document(alertId)
                    .delete()
                    .await()
                onComplete(true, "Security alert deleted.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, "${DatabaseConfig.Collections.API_SECURITY_ALERTS}/$alertId")
                onComplete(false, toStudioWriteErrorMessage(appContext, e, "Failed to delete security alert."))
            }
        }
    }

    private fun toStudioWriteErrorMessage(
        context: Context,
        e: Throwable,
        fallback: String
    ): String {
        val fs = e.findFirestoreException()
        if (fs?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            val user = safeFirebaseAuth(context)?.currentUser
            val email = user?.email.orEmpty()
            val verified = user?.isEmailVerified == true
            return if (email.equals(AppConfig.DEVELOPER_AUTHORIZED_EMAIL, ignoreCase = true) && !verified) {
                "Publish blocked: $email is not email-verified in Firebase Auth (email_verified=false). Tap 'Send Verification Email' in Developer Studio, open the link, then tap 'Refresh Session'."
            } else {
                "Firestore denied write on ${AppConfig.REMOTE_CONTROL_DOC_PATH}. Verify your Firebase Console Firestore Rules allow isDeveloperStudioOwner() ($email, email_verified=$verified)."
            }
        }
        return e.toFriendlyFirestoreMessage(fallback)
    }

    fun triggerTestPopup(popupId: String, fromStudio: Boolean = true) {
        _state.update {
            it.copy(
                activeTimedPopupId = popupId,
                isTimedPopupPreviewFromStudio = fromStudio
            )
        }
    }

    fun dismissActiveTimedPopup() {
        _state.update {
            it.copy(
                activeTimedPopupId = null,
                isTimedPopupPreviewFromStudio = false
            )
        }
    }

    fun openPaymentProofPreview() {
        _state.update { it.copy(isPaymentProofPreviewActive = true) }
    }

    fun dismissPaymentProofPreview() {
        _state.update { it.copy(isPaymentProofPreviewActive = false) }
    }

    fun openProUpgradePopup(
        trigger: ProRestrictionTrigger? = null,
        customReasonTitle: String? = null,
        customReasonMessage: String? = null,
        isPreviewFromStudio: Boolean = false
    ) {
        val current = _state.value
        val proConfig = current.effectiveConfig.proConfig
        if (!isPreviewFromStudio) {
            if (!proConfig.enabled) return
            if (trigger != null && !proConfig.isTriggerEnabled(trigger)) return
        }
        _state.update {
            it.copy(
                activeProUpgradeRequest = ProUpgradeRequest(
                    trigger = trigger,
                    customReasonTitle = customReasonTitle,
                    customReasonMessage = customReasonMessage,
                    isPreviewFromStudio = isPreviewFromStudio
                )
            )
        }
    }

    fun dismissProUpgradePopup() {
        _state.update { it.copy(activeProUpgradeRequest = null) }
    }

    fun evaluateAndSelectPopup(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): SinglePopupConfig? {
        val currentState = _state.value
        if (currentState.popupShownThisSession || currentState.activeTimedPopupId != null) return null
        val cfg = currentState.effectiveConfig
        if (!cfg.featurePopupsEnabled || cfg.isFullLockActiveNow(nowMs)) return null

        val prefs = prefs(context)
        val eligible = cfg.allPopups().filter { isSingleEligible(prefs, it, nowMs) }
        if (eligible.isEmpty()) return null

        val lastId = prefs.getString(KEY_LAST_POPUP_ID, null)
        if (lastId == null || eligible.size == 1) return eligible.first()
        val lastIdx = eligible.indexOfFirst { it.id == lastId }
        return if (lastIdx >= 0) {
            eligible[(lastIdx + 1) % eligible.size]
        } else {
            eligible.first()
        }
    }

    fun showTimedPopupAndRecord(
        context: Context,
        popupId: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val currentState = _state.value
        val cfg = currentState.effectiveConfig
        val popup = cfg.findPopupById(popupId) ?: return
        if (!cfg.featurePopupsEnabled || cfg.isFullLockActiveNow(nowMs)) return

        val prefs = prefs(context)
        val countKey = "$KEY_POPUP_COUNT_PREFIX${popup.id}_v${popup.campaignVersion}"
        val prev = prefs.getInt(countKey, 0)
        prefs.edit()
            .putLong("$KEY_POPUP_LAST_SHOWN_PREFIX${popup.id}", nowMs)
            .putInt(countKey, prev + 1)
            .putString(KEY_LAST_POPUP_ID, popup.id)
            .apply()

        _state.update {
            it.copy(
                activeTimedPopupId = popup.id,
                isTimedPopupPreviewFromStudio = false,
                popupShownThisSession = true
            )
        }
    }

    fun resetPopupCooldowns(context: Context, popupId: String? = null) {
        val prefs = prefs(context)
        val editor = prefs.edit()
        if (popupId == null) {
            editor.remove(KEY_LAST_POPUP_ID)
            prefs.all.keys.forEach { key ->
                if (key.startsWith(KEY_POPUP_LAST_SHOWN_PREFIX) || key.startsWith(KEY_POPUP_COUNT_PREFIX)) {
                    editor.remove(key)
                }
            }
        } else {
            editor.remove("$KEY_POPUP_LAST_SHOWN_PREFIX$popupId")
            prefs.all.keys.forEach { key ->
                if (key.startsWith("$KEY_POPUP_COUNT_PREFIX${popupId}_")) {
                    editor.remove(key)
                }
            }
        }
        editor.apply()
        _state.update { it.copy(popupShownThisSession = false) }
    }

    fun hasDeliveredBroadcast(context: Context, broadcastId: String): Boolean {
        if (broadcastId.isBlank()) return true
        return prefs(context).getString(KEY_LAST_BROADCAST_ID, null) == broadcastId
    }

    fun markBroadcastDelivered(context: Context, broadcastId: String) {
        if (broadcastId.isBlank()) return
        prefs(context).edit().putString(KEY_LAST_BROADCAST_ID, broadcastId).apply()
    }

    fun triggerFeatureIntroPreview() {
        _state.update { it.copy(isFeatureIntroPreviewActive = true) }
    }

    fun dismissFeatureIntroPreview() {
        _state.update { it.copy(isFeatureIntroPreviewActive = false) }
    }

    fun hasSeenFeatureIntro(context: Context, uid: String, campaignId: String): Boolean {
        val cleanCampaign = campaignId.trim()
        if (cleanCampaign.isBlank()) return true
        val userKey = uid.trim().ifBlank { "default" }
        return prefs(context).getString("$KEY_SEEN_INTRO_CAMPAIGN_PREFIX$userKey", null) == cleanCampaign
    }

    fun markFeatureIntroSeen(context: Context, uid: String, campaignId: String) {
        val cleanCampaign = campaignId.trim()
        if (cleanCampaign.isBlank()) return
        val userKey = uid.trim().ifBlank { "default" }
        prefs(context).edit()
            .putString("$KEY_SEEN_INTRO_CAMPAIGN_PREFIX$userKey", cleanCampaign)
            .apply()
    }

    fun hasSeenFeatureIntroBadge(context: Context, uid: String, campaignId: String): Boolean {
        val cleanCampaign = campaignId.trim()
        if (cleanCampaign.isBlank()) return true
        val userKey = uid.trim().ifBlank { "default" }
        return prefs(context).getString("$KEY_SEEN_INTRO_BADGE_PREFIX$userKey", null) == cleanCampaign
    }

    fun markFeatureIntroBadgeSeen(context: Context, uid: String, campaignId: String) {
        val cleanCampaign = campaignId.trim()
        if (cleanCampaign.isBlank()) return
        val userKey = uid.trim().ifBlank { "default" }
        prefs(context).edit()
            .putString("$KEY_SEEN_INTRO_BADGE_PREFIX$userKey", cleanCampaign)
            .apply()
    }

    fun clearSeenFeatureIntros(context: Context) {
        val prefs = prefs(context)
        val editor = prefs.edit()
        prefs.all.keys.forEach { key ->
            if (key.startsWith(KEY_SEEN_INTRO_CAMPAIGN_PREFIX) || key.startsWith(KEY_SEEN_INTRO_BADGE_PREFIX)) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    fun exportConfigToJson(config: RemoteControlConfig): String =
        toJsonObject(config).toString(2)

    fun importConfigFromJson(rawJson: String): Result<RemoteControlConfig> = runCatching {
        val obj = JSONObject(rawJson)
        RemoteControlConfig.fromMap(jsonToMap(obj))
    }

    private fun isSingleEligible(
        prefs: SharedPreferences,
        cfg: SinglePopupConfig,
        nowMs: Long
    ): Boolean {
        if (!cfg.isScheduleActive(nowMs)) return false
        val count = prefs.getInt("$KEY_POPUP_COUNT_PREFIX${cfg.id}_v${cfg.campaignVersion}", 0)
        if (cfg.maxImpressions in 1..count) return false
        val lastShown = prefs.getLong("$KEY_POPUP_LAST_SHOWN_PREFIX${cfg.id}", 0L)
        if (lastShown > 0L && cfg.cooldownHours > 0) {
            val cooldownMs = cfg.cooldownHours.toLong() * 3_600_000L
            if (nowMs - lastShown < cooldownMs) return false
        }
        return true
    }

    private fun applyRemoteFlagsToUpdater(config: RemoteControlConfig) {
        AppUpdateManager.syncRemoteSettings(
            forceUpdateEnabled = config.forceUpdateEnabled,
            minRequiredVersion = config.minRequiredVersion,
            forceMessage = config.updateForceMessage,
            updatesFeatureEnabled = config.featureUpdatesEnabled
        )
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun saveCachedConfig(context: Context, config: RemoteControlConfig) {
        runCatching {
            val json = toJsonObject(config).toString()
            prefs(context).edit().putString(KEY_CACHED_JSON, json).apply()
        }
    }

    private fun loadCachedConfig(context: Context): RemoteControlConfig? {
        val raw = prefs(context).getString(KEY_CACHED_JSON, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            RemoteControlConfig.fromMap(jsonToMap(obj))
        }.getOrNull()
    }

    private fun mapToJsonValue(value: Any?): Any? = when (value) {
        is Map<*, *> -> JSONObject().apply {
            value.forEach { (k, v) -> if (k != null) put(k.toString(), mapToJsonValue(v) ?: JSONObject.NULL) }
        }
        is Iterable<*> -> JSONArray().apply {
            value.forEach { put(mapToJsonValue(it) ?: JSONObject.NULL) }
        }
        else -> value
    }

    private fun toJsonObject(config: RemoteControlConfig): JSONObject = JSONObject().apply {
        put("forceUpdateEnabled", config.forceUpdateEnabled)
        put("minRequiredVersion", config.minRequiredVersion)
        put("updateForceMessage", config.updateForceMessage)
        put("fullLockConfig", mapToJsonValue(config.fullLockConfig.toMap()))
        put("blurredConstructionConfig", mapToJsonValue(config.blurredConstructionConfig.toMap()))
        put("blurredConstructionScreens", JSONArray(config.blurredConstructionScreens))
        put("tickerEnabled", config.tickerEnabled)
        put("tickerText", config.tickerText)
        put("tickerScheduleStartMs", config.tickerScheduleStartMs)
        put("tickerScheduleEndMs", config.tickerScheduleEndMs)
        put("tickerAccentHex", config.tickerAccentHex)
        put("promoBannerEnabled", config.promoBannerEnabled)
        put("promoBannerTitle", config.promoBannerTitle)
        put("promoBannerSubtitle", config.promoBannerSubtitle)
        put("promoBannerCtaLabel", config.promoBannerCtaLabel)
        put("promoBannerActionUrl", config.promoBannerActionUrl)
        put("promoBannerPlacement", config.promoBannerPlacement)
        put("promoBannerAccentHex", config.promoBannerAccentHex)
        put("promoBannerImageUrl", config.promoBannerImageUrl)
        put("promoBannerScheduleStartMs", config.promoBannerScheduleStartMs)
        put("promoBannerScheduleEndMs", config.promoBannerScheduleEndMs)
        put("homeHeroGreetingOverride", config.homeHeroGreetingOverride)
        put("homeHeroBadgeOverride", config.homeHeroBadgeOverride)
        put("homeHideWeeklyRhythm", config.homeHideWeeklyRhythm)
        put("homeHideClubSpotlight", config.homeHideClubSpotlight)
        put("homeBannerOverride", mapToJsonValue(config.homeBannerOverride.toMap()))
        put("leaderboardOverride", mapToJsonValue(config.leaderboardOverride.toMap()))
        put("chatLoungeOverride", mapToJsonValue(config.chatLoungeOverride.toMap()))
        put("nutritionOverride", mapToJsonValue(config.nutritionOverride.toMap()))
        put("qrOverride", mapToJsonValue(config.qrOverride.toMap()))
        put("membershipOverride", mapToJsonValue(config.membershipOverride.toMap()))
        put("profileOverride", mapToJsonValue(config.profileOverride.toMap()))
        put("themeAccentPreset", config.themeAccentPreset)
        put("customAccentHex", config.customAccentHex)
        put("featurePopupsEnabled", config.featurePopupsEnabled)
        put("donatePopup", mapToJsonValue(config.donatePopup.toMap()))
        put("tellUsPopup", mapToJsonValue(config.tellUsPopup.toMap()))
        put("customPopups", mapToJsonValue(config.customPopups.map { it.toMap() }))
        put("featureChatEnabled", config.featureChatEnabled)
        put("featureQrCheckInEnabled", config.featureQrCheckInEnabled)
        put("featureLeaderboardEnabled", config.featureLeaderboardEnabled)
        put("featureNutritionEnabled", config.featureNutritionEnabled)
        put("featureUpdatesEnabled", config.featureUpdatesEnabled)
        put("creatorName", config.creatorName)
        put("creatorHandle", config.creatorHandle)
        put("creatorTagline", config.creatorTagline)
        put("clubDisplayNameOverride", config.clubDisplayNameOverride)
        put("jazzCashNumber", config.jazzCashNumber)
        put("whatsAppNumber", config.whatsAppNumber)
        put("githubUrl", config.githubUrl)
        put("instagramUrl", config.instagramUrl)
        put("easyPaisaNumber", config.easyPaisaNumber)
        put("upiId", config.upiId)
        put("supportLink", config.supportLink)
        put("monthlyFeeAmount", config.monthlyFeeAmount)
        put("membershipGraceDays", config.membershipGraceDays)
        put("qrRefreshSeconds", config.qrRefreshSeconds)
        put("aiAssistantEnabled", config.aiAssistantEnabled)
        put("aiPausedTitle", config.aiPausedTitle)
        put("aiPausedMessage", config.aiPausedMessage)
        put("defaultAiProvider", config.resolvedDefaultAiProvider())
        put("allowMemberAiSwitch", config.allowMemberAiSwitch)
        put("aiAssistantName", config.sanitizedAiName())
        put("aiWelcomeMessage", config.aiWelcomeMessage)
        put("creatorAiKnowledge", config.creatorAiKnowledge)
        put("aiSystemPromptOverride", config.aiSystemPromptOverride)
        put("groqModel", config.groqModel)
        put("groqApiKeyOverride", config.groqApiKeyOverride)
        put("openRouterModel", config.openRouterModel)
        put("openRouterApiKeyOverride", config.openRouterApiKeyOverride)
        put("geminiModel", config.geminiModel)
        put("geminiApiKeyOverride", config.geminiApiKeyOverride)
        put("dailyAiMessageLimit", config.dailyAiMessageLimit)
        put("aiRateLimitSeconds", config.aiRateLimitSeconds)
        put("aiMaxReplyTokens", config.aiMaxReplyTokens)
        put("aiMaxPromptChars", config.aiMaxPromptChars)
        put("aiHistoryMessagesLimit", config.aiHistoryMessagesLimit)
        put("groqKeyDisabled", config.groqKeyDisabled)
        put("geminiKeyDisabled", config.geminiKeyDisabled)
        put("openRouterKeyDisabled", config.openRouterKeyDisabled)
        put("trustedAppCertSha256", config.trustedAppCertSha256)
        put("blockAiOnTamperedSignature", config.blockAiOnTamperedSignature)
        put("maxChatEditMinutes", config.maxChatEditMinutes)
        put("blockedChatUserIds", JSONArray(config.blockedChatUserIds))
        put("clubChatReadOnlyMode", config.clubChatReadOnlyMode)
        put("clubChatPinnedNotice", config.clubChatPinnedNotice)
        put("broadcastId", config.broadcastId)
        put("broadcastNotificationTitle", config.broadcastNotificationTitle)
        put("broadcastNotificationBody", config.broadcastNotificationBody)
        put("broadcastScheduleMs", config.broadcastScheduleMs)
        put("broadcastChannelType", config.broadcastChannelType)
        put("broadcastSoundEnabled", config.broadcastSoundEnabled)
        put("proConfig", mapToJsonValue(config.proConfig.toMap()))
        put("proMemberUserIds", JSONArray(config.proMemberUserIds))
        put("featureIntro", mapToJsonValue(config.featureIntro.toMap()))
        put("developerPasswordlessWhenVerified", config.developerPasswordlessWhenVerified)
        put("updatedByEmail", config.updatedByEmail)
        put("updatedAtMs", config.updatedAtMs)
    }

    private fun jsonToValue(v: Any?): Any? = when (v) {
        is JSONObject -> jsonToMap(v)
        is JSONArray -> List(v.length()) { idx -> jsonToValue(v.opt(idx)) }
        JSONObject.NULL -> null
        else -> v
    }

    private fun jsonToMap(obj: JSONObject): Map<String, Any?> = buildMap {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            put(k, jsonToValue(obj.opt(k)))
        }
    }
}
