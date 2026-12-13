package com.example.remote

import android.content.Context
import android.content.SharedPreferences
import com.example.config.AppConfig
import com.example.database.ClubChatMessageDoc
import com.example.database.DatabaseConfig
import com.example.database.LeaderboardStatDoc
import com.example.database.safeFirebaseAuth
import com.example.database.safeFirebaseFirestore
import com.example.database.toFriendlyFirestoreMessage
import com.example.updater.AppUpdateManager
import com.example.utils.NetworkConnectivityHelper
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private const val KEY_NEXT_ALTERNATE_KIND = "next_alternate_popup"
    private const val KEY_DONATE_LAST_SHOWN = "donate_last_shown_ms"
    private const val KEY_DONATE_COUNT_PREFIX = "donate_count_v"
    private const val KEY_TELLUS_LAST_SHOWN = "tellus_last_shown_ms"
    private const val KEY_TELLUS_COUNT_PREFIX = "tellus_count_v"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
                activeTimedPopup = null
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

    fun lockStudioSession() {
        _state.update { it.copy(isPinUnlockedSession = false) }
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
            val msg = "No internet connection detected. Connect to Wi-Fi or mobile data before publishing live."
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
                val msg = e.toFriendlyFirestoreMessage("Failed to publish live configuration.")
                _state.update {
                    it.copy(isPublishing = false, publishFeedback = msg)
                }
                onComplete(false, msg)
            }
        }
    }

    /**
     * Live Club Lounge feed inside Developer Studio so the owner can inspect & delete messages.
     */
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

    /**
     * Club directory inside Developer Studio so the owner can search & globally block/unblock chatters.
     */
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

    fun deleteClubMessageAsDeveloper(
        context: Context,
        messageId: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!NetworkConnectivityHelper.isConnectedToInternet(appContext)) {
            onComplete(false, "Offline: Connect to the internet to delete Club Lounge messages.")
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
                onComplete(false, e.toFriendlyFirestoreMessage("Failed to delete Club Lounge message."))
            }
        }
    }

    fun clearAllClubLoungeAsDeveloper(
        context: Context,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val appContext = context.applicationContext
        if (!NetworkConnectivityHelper.isConnectedToInternet(appContext)) {
            onComplete(false, "Offline: Connect to the internet to clear Club Lounge.")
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
                // Clear pinned banner if present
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
                onComplete(false, e.toFriendlyFirestoreMessage("Failed to clear Club Lounge history."))
            }
        }
    }

    fun triggerTestPopup(kind: ActivePopupKind) {
        _state.update { it.copy(activeTimedPopup = kind) }
    }

    fun dismissActiveTimedPopup() {
        _state.update { it.copy(activeTimedPopup = null) }
    }

    fun evaluateAndSelectPopupKind(context: Context): ActivePopupKind? {
        val currentState = _state.value
        if (currentState.popupShownThisSession || currentState.activeTimedPopup != null) return null
        val cfg = currentState.effectiveConfig
        if (!cfg.featurePopupsEnabled || cfg.popupMode == PopupDisplayMode.OFF) return null
        if (cfg.isOverlayActiveNow()) return null

        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        val donateEligible = isSingleEligible(
            prefs = prefs,
            cfg = cfg.donatePopup,
            lastShownKey = KEY_DONATE_LAST_SHOWN,
            countPrefix = KEY_DONATE_COUNT_PREFIX,
            nowMs = now
        )
        val tellUsEligible = isSingleEligible(
            prefs = prefs,
            cfg = cfg.tellUsPopup,
            lastShownKey = KEY_TELLUS_LAST_SHOWN,
            countPrefix = KEY_TELLUS_COUNT_PREFIX,
            nowMs = now
        )

        return when (cfg.popupMode) {
            PopupDisplayMode.OFF -> null
            PopupDisplayMode.DONATE_ONLY -> if (donateEligible) ActivePopupKind.DONATE else null
            PopupDisplayMode.TELL_US_ONLY -> if (tellUsEligible) ActivePopupKind.TELL_US else null
            PopupDisplayMode.ALTERNATE -> {
                val lastWasDonate = prefs.getString(KEY_NEXT_ALTERNATE_KIND, ActivePopupKind.DONATE.name) ==
                    ActivePopupKind.TELL_US.name
                if (lastWasDonate) {
                    when {
                        tellUsEligible -> ActivePopupKind.TELL_US
                        donateEligible -> ActivePopupKind.DONATE
                        else -> null
                    }
                } else {
                    when {
                        donateEligible -> ActivePopupKind.DONATE
                        tellUsEligible -> ActivePopupKind.TELL_US
                        else -> null
                    }
                }
            }
        }
    }

    fun delaySecondsForKind(kind: ActivePopupKind): Int {
        val cfg = _state.value.effectiveConfig
        return when (kind) {
            ActivePopupKind.DONATE -> cfg.donatePopup.delaySeconds
            ActivePopupKind.TELL_US -> cfg.tellUsPopup.delaySeconds
        }
    }

    fun showTimedPopupAndRecord(context: Context, kind: ActivePopupKind) {
        val currentState = _state.value
        val cfg = currentState.effectiveConfig
        if (!cfg.featurePopupsEnabled || cfg.popupMode == PopupDisplayMode.OFF) return
        if (cfg.isOverlayActiveNow()) return

        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        when (kind) {
            ActivePopupKind.DONATE -> {
                val countKey = "$KEY_DONATE_COUNT_PREFIX${cfg.donatePopup.campaignVersion}"
                val prev = prefs.getInt(countKey, 0)
                prefs.edit()
                    .putLong(KEY_DONATE_LAST_SHOWN, now)
                    .putInt(countKey, prev + 1)
                    .putString(KEY_NEXT_ALTERNATE_KIND, ActivePopupKind.TELL_US.name)
                    .apply()
            }
            ActivePopupKind.TELL_US -> {
                val countKey = "$KEY_TELLUS_COUNT_PREFIX${cfg.tellUsPopup.campaignVersion}"
                val prev = prefs.getInt(countKey, 0)
                prefs.edit()
                    .putLong(KEY_TELLUS_LAST_SHOWN, now)
                    .putInt(countKey, prev + 1)
                    .putString(KEY_NEXT_ALTERNATE_KIND, ActivePopupKind.DONATE.name)
                    .apply()
            }
        }
        _state.update {
            it.copy(
                activeTimedPopup = kind,
                popupShownThisSession = true
            )
        }
    }

    fun resetPopupCooldowns(context: Context) {
        val prefs = prefs(context)
        val editor = prefs.edit()
            .remove(KEY_DONATE_LAST_SHOWN)
            .remove(KEY_TELLUS_LAST_SHOWN)
            .remove(KEY_NEXT_ALTERNATE_KIND)
        prefs.all.keys.forEach { key ->
            if (key.startsWith(KEY_DONATE_COUNT_PREFIX) || key.startsWith(KEY_TELLUS_COUNT_PREFIX)) {
                editor.remove(key)
            }
        }
        editor.apply()
        _state.update { it.copy(popupShownThisSession = false) }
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
        lastShownKey: String,
        countPrefix: String,
        nowMs: Long
    ): Boolean {
        if (!cfg.enabled) return false
        val count = prefs.getInt("$countPrefix${cfg.campaignVersion}", 0)
        if (cfg.maxImpressions in 1..count) return false
        val lastShown = prefs.getLong(lastShownKey, 0L)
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

    private fun toJsonObject(config: RemoteControlConfig): JSONObject = JSONObject().apply {
        put("forceUpdateEnabled", config.forceUpdateEnabled)
        put("minRequiredVersion", config.minRequiredVersion)
        put("updateForceMessage", config.updateForceMessage)
        put("overlayMode", config.overlayMode.name)
        put("overlayTitle", config.overlayTitle)
        put("overlayMessage", config.overlayMessage)
        put("overlayButtonLabel", config.overlayButtonLabel)
        put("overlayScheduleStartMs", config.overlayScheduleStartMs)
        put("overlayScheduleEndMs", config.overlayScheduleEndMs)
        put("showWhatsAppOnLock", config.showWhatsAppOnLock)
        put("tickerEnabled", config.tickerEnabled)
        put("tickerText", config.tickerText)
        put("promoBannerEnabled", config.promoBannerEnabled)
        put("promoBannerTitle", config.promoBannerTitle)
        put("promoBannerSubtitle", config.promoBannerSubtitle)
        put("promoBannerCtaLabel", config.promoBannerCtaLabel)
        put("promoBannerActionUrl", config.promoBannerActionUrl)
        put("promoBannerPlacement", config.promoBannerPlacement)
        put("promoBannerAccentHex", config.promoBannerAccentHex)
        put("homeHeroGreetingOverride", config.homeHeroGreetingOverride)
        put("homeHeroBadgeOverride", config.homeHeroBadgeOverride)
        put("homeHideWeeklyRhythm", config.homeHideWeeklyRhythm)
        put("homeHideClubSpotlight", config.homeHideClubSpotlight)
        put("qrScreenSubtitleOverride", config.qrScreenSubtitleOverride)
        put("membershipNoticeOverride", config.membershipNoticeOverride)
        put("leaderboardHeaderOverride", config.leaderboardHeaderOverride)
        put("nutritionTipOverride", config.nutritionTipOverride)
        put("chatLoungeNoticeOverride", config.chatLoungeNoticeOverride)
        put("profileNoticeOverride", config.profileNoticeOverride)
        put("themeAccentPreset", config.themeAccentPreset)
        put("customAccentHex", config.customAccentHex)
        put("popupMode", config.popupMode.name)
        put("showJazzCashInPopup", config.showJazzCashInPopup)
        put("showEasyPaisaInPopup", config.showEasyPaisaInPopup)
        put("showUpiInPopup", config.showUpiInPopup)
        put("showSupportLinkInPopup", config.showSupportLinkInPopup)
        put("showWhatsAppInPopup", config.showWhatsAppInPopup)
        put("donatePopup", JSONObject(config.donatePopup.toMap()))
        put("tellUsPopup", JSONObject(config.tellUsPopup.toMap()))
        put("featureChatEnabled", config.featureChatEnabled)
        put("featureQrCheckInEnabled", config.featureQrCheckInEnabled)
        put("featureLeaderboardEnabled", config.featureLeaderboardEnabled)
        put("featureNutritionEnabled", config.featureNutritionEnabled)
        put("featurePopupsEnabled", config.featurePopupsEnabled)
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
        put("allowOfflineGuestMode", config.allowOfflineGuestMode)
        put("aiAssistantEnabled", config.aiAssistantEnabled)
        put("defaultAiProvider", config.resolvedDefaultAiProvider())
        put("allowMemberAiSwitch", config.allowMemberAiSwitch)
        put("aiAssistantName", config.aiAssistantName)
        put("aiWelcomeMessage", config.aiWelcomeMessage)
        put("creatorAiKnowledge", config.creatorAiKnowledge)
        put("aiSystemPromptOverride", config.aiSystemPromptOverride)
        put("groqModel", config.groqModel)
        put("groqApiKeyOverride", config.groqApiKeyOverride)
        put("dailyAiMessageLimit", config.dailyAiMessageLimit)
        put("aiRateLimitSeconds", config.aiRateLimitSeconds)
        put("aiMaxReplyTokens", config.aiMaxReplyTokens)
        put("maxChatEditMinutes", config.maxChatEditMinutes)
        put("blockedChatUserIds", JSONArray(config.blockedChatUserIds))
        put("clubChatReadOnlyMode", config.clubChatReadOnlyMode)
        put("clubChatPinnedNotice", config.clubChatPinnedNotice)
        put("broadcastNotificationTitle", config.broadcastNotificationTitle)
        put("broadcastNotificationBody", config.broadcastNotificationBody)
        put("updatedByEmail", config.updatedByEmail)
        put("updatedAtMs", config.updatedAtMs)
    }

    private fun jsonToMap(obj: JSONObject): Map<String, Any?> = buildMap {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k)
            put(
                k,
                when (v) {
                    is JSONObject -> jsonToMap(v)
                    is JSONArray -> List(v.length()) { idx -> v.opt(idx) }
                    else -> v
                }
            )
        }
    }
}
