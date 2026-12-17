package com.example.features.announcements

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

data class ActivityHubSeenSnapshot(
    val seenStoryIdsByUid: Map<String, Set<String>> = emptyMap(),
    val seenAnnouncementIdsByUid: Map<String, Set<String>> = emptyMap(),
    val seenUpdateKeysByUid: Map<String, Set<String>> = emptyMap(),
    val seenIntroIdsByUid: Map<String, Set<String>> = emptyMap()
) {
    fun isStorySeen(uid: String, storyId: String): Boolean {
        if (storyId.isBlank()) return true
        return seenStoryIdsByUid[uid].orEmpty().contains(storyId)
    }

    fun isAnnouncementSeen(uid: String, announcementId: String): Boolean {
        if (announcementId.isBlank()) return true
        return seenAnnouncementIdsByUid[uid].orEmpty().contains(announcementId)
    }

    fun isUpdateSeen(uid: String, versionKey: String): Boolean {
        if (versionKey.isBlank()) return true
        return seenUpdateKeysByUid[uid].orEmpty().contains(versionKey)
    }

    fun isFeatureIntroSeen(uid: String, campaignId: String): Boolean {
        if (campaignId.isBlank()) return true
        return seenIntroIdsByUid[uid].orEmpty().contains(campaignId)
    }
}

object ActivityHubSeenStore {
    private const val PREFS_NAME = "gymchal_activity_hub_seen"
    private const val KEY_PAYLOAD = "seen_state_v1"

    private val lock = Any()
    @Volatile
    private var loaded = false

    private val _state = MutableStateFlow(ActivityHubSeenSnapshot())
    val state: StateFlow<ActivityHubSeenSnapshot> = _state.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_PAYLOAD, null)
            if (!raw.isNullOrBlank()) {
                runCatching { decodeSnapshot(raw) }.getOrNull()?.let { snapshot ->
                    _state.value = snapshot
                }
            }
            loaded = true
        }
    }

    fun markStorySeen(context: Context?, uid: String, storyId: String) {
        if (uid.isBlank() || storyId.isBlank()) return
        updateAndPersist(context) { current ->
            val updated = current.seenStoryIdsByUid[uid].orEmpty() + storyId
            current.copy(seenStoryIdsByUid = current.seenStoryIdsByUid + (uid to updated))
        }
    }

    fun markAnnouncementSeen(context: Context?, uid: String, announcementId: String) {
        if (uid.isBlank() || announcementId.isBlank()) return
        updateAndPersist(context) { current ->
            val updated = current.seenAnnouncementIdsByUid[uid].orEmpty() + announcementId
            current.copy(seenAnnouncementIdsByUid = current.seenAnnouncementIdsByUid + (uid to updated))
        }
    }

    fun markUpdateSeen(context: Context?, uid: String, versionKey: String) {
        if (uid.isBlank() || versionKey.isBlank()) return
        updateAndPersist(context) { current ->
            val updated = current.seenUpdateKeysByUid[uid].orEmpty() + versionKey
            current.copy(seenUpdateKeysByUid = current.seenUpdateKeysByUid + (uid to updated))
        }
    }

    fun markFeatureIntroSeen(context: Context?, uid: String, campaignId: String) {
        if (uid.isBlank() || campaignId.isBlank()) return
        updateAndPersist(context) { current ->
            val updated = current.seenIntroIdsByUid[uid].orEmpty() + campaignId
            current.copy(seenIntroIdsByUid = current.seenIntroIdsByUid + (uid to updated))
        }
    }

    fun markAllSeen(
        context: Context?,
        uid: String,
        storyIds: Collection<String>,
        announcementIds: Collection<String>,
        updateVersionKey: String?,
        featureIntroCampaignId: String?
    ) {
        if (uid.isBlank()) return
        updateAndPersist(context) { current ->
            val stories = current.seenStoryIdsByUid[uid].orEmpty() + storyIds.filter { it.isNotBlank() }
            val announcements = current.seenAnnouncementIdsByUid[uid].orEmpty() + announcementIds.filter { it.isNotBlank() }
            val updates = if (!updateVersionKey.isNullOrBlank()) {
                current.seenUpdateKeysByUid[uid].orEmpty() + updateVersionKey
            } else {
                current.seenUpdateKeysByUid[uid].orEmpty()
            }
            val intros = if (!featureIntroCampaignId.isNullOrBlank()) {
                current.seenIntroIdsByUid[uid].orEmpty() + featureIntroCampaignId
            } else {
                current.seenIntroIdsByUid[uid].orEmpty()
            }
            current.copy(
                seenStoryIdsByUid = current.seenStoryIdsByUid + (uid to stories),
                seenAnnouncementIdsByUid = current.seenAnnouncementIdsByUid + (uid to announcements),
                seenUpdateKeysByUid = current.seenUpdateKeysByUid + (uid to updates),
                seenIntroIdsByUid = current.seenIntroIdsByUid + (uid to intros)
            )
        }
    }

    @androidx.annotation.VisibleForTesting
    internal fun resetForTest() {
        synchronized(lock) {
            _state.value = ActivityHubSeenSnapshot()
            loaded = false
        }
    }

    private fun updateAndPersist(
        context: Context?,
        transform: (ActivityHubSeenSnapshot) -> ActivityHubSeenSnapshot
    ) {
        synchronized(lock) {
            if (context != null && !loaded) {
                ensureLoaded(context)
            }
            val next = transform(_state.value)
            _state.value = next
            if (context != null) {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_PAYLOAD, encodeSnapshot(next)).apply()
            }
        }
    }

    private fun encodeSnapshot(snapshot: ActivityHubSeenSnapshot): String {
        val root = JSONObject()
        root.put("stories", encodeUidMap(snapshot.seenStoryIdsByUid))
        root.put("announcements", encodeUidMap(snapshot.seenAnnouncementIdsByUid))
        root.put("updates", encodeUidMap(snapshot.seenUpdateKeysByUid))
        root.put("intros", encodeUidMap(snapshot.seenIntroIdsByUid))
        return root.toString()
    }

    private fun decodeSnapshot(raw: String): ActivityHubSeenSnapshot {
        val root = JSONObject(raw)
        return ActivityHubSeenSnapshot(
            seenStoryIdsByUid = decodeUidMap(root.optJSONObject("stories")),
            seenAnnouncementIdsByUid = decodeUidMap(root.optJSONObject("announcements")),
            seenUpdateKeysByUid = decodeUidMap(root.optJSONObject("updates")),
            seenIntroIdsByUid = decodeUidMap(root.optJSONObject("intros"))
        )
    }

    private fun encodeUidMap(map: Map<String, Set<String>>): JSONObject {
        val obj = JSONObject()
        map.forEach { (uid, ids) ->
            val arr = JSONArray()
            ids.take(250).forEach { arr.put(it) }
            obj.put(uid, arr)
        }
        return obj
    }

    private fun decodeUidMap(obj: JSONObject?): Map<String, Set<String>> {
        if (obj == null) return emptyMap()
        val result = linkedMapOf<String, Set<String>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val uid = keys.next()
            val arr = obj.optJSONArray(uid) ?: continue
            val set = linkedSetOf<String>()
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { set.add(it) }
            }
            if (set.isNotEmpty()) result[uid] = set
        }
        return result
    }
}
