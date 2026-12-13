package com.example.features.chat

import android.content.Context
import android.content.SharedPreferences

/**
 * Lightweight local storage for per-room unsent message drafts, the Club Lounge
 * last-read watermark, and locally persisted blocked member UIDs.
 */
class ChatLocalPrefs(context: Context, userId: String) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        "gymchal_chat_state_${userId.ifBlank { "guest" }}",
        Context.MODE_PRIVATE
    )

    fun getLoungeLastReadMillis(defaultFallback: Long = 0L): Long =
        prefs.getLong(KEY_LOUNGE_LAST_READ, defaultFallback)

    fun setLoungeLastReadMillis(millis: Long) {
        prefs.edit().putLong(KEY_LOUNGE_LAST_READ, millis).apply()
    }

    fun getDraft(roomId: String): String =
        prefs.getString("$KEY_DRAFT_PREFIX$roomId", "").orEmpty()

    fun setDraft(roomId: String, text: String) {
        if (text.isEmpty()) {
            prefs.edit().remove("$KEY_DRAFT_PREFIX$roomId").apply()
        } else {
            prefs.edit().putString("$KEY_DRAFT_PREFIX$roomId", text.take(500)).apply()
        }
    }

    fun loadAllDrafts(roomIds: Collection<String>): Map<String, String> = buildMap {
        roomIds.forEach { roomId ->
            val draft = getDraft(roomId)
            if (draft.isNotEmpty()) put(roomId, draft)
        }
    }

    fun getBlockedUserIds(): Set<String> =
        prefs.getStringSet(KEY_BLOCKED_USER_IDS, emptySet())?.toSet().orEmpty()

    fun setUserBlocked(targetUid: String, blocked: Boolean): Set<String> {
        val current = getBlockedUserIds().toMutableSet()
        if (blocked) current.add(targetUid) else current.remove(targetUid)
        prefs.edit().putStringSet(KEY_BLOCKED_USER_IDS, current.toSet()).apply()
        return current
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_LOUNGE_LAST_READ = "lounge_last_read_ms"
        const val KEY_DRAFT_PREFIX = "draft_"
        const val KEY_BLOCKED_USER_IDS = "blocked_user_ids"
    }
}
