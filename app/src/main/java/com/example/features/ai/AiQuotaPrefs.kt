package com.example.features.ai

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AiQuotaCheckResult {
    data object Allowed : AiQuotaCheckResult
    data class Blocked(
        val reason: String,
        val isDailyLimit: Boolean = false
    ) : AiQuotaCheckResult
}

/**
 * Per-member local daily AI quota, anti-spam cooldown tracker, and offline Creator/Club info cache.
 */
class AiQuotaPrefs(
    context: Context,
    private val uid: String
) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        "gymchal_ai_prefs_${uid.ifBlank { "guest" }}",
        Context.MODE_PRIVATE
    )

    fun currentDateKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    fun getUsageSnapshot(
        dailyLimit: Int,
        isUnlimitedDevMode: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): AiUsageSnapshot {
        val today = currentDateKey(nowMs)
        val storedDay = prefs.getString(KEY_DATE_KEY, "").orEmpty()
        val used = if (storedDay == today) prefs.getInt(KEY_USED_TODAY, 0).coerceAtLeast(0) else 0
        return AiUsageSnapshot(
            dateKey = today,
            usedToday = used,
            dailyLimit = dailyLimit.coerceAtLeast(1),
            isUnlimitedDevMode = isUnlimitedDevMode
        )
    }

    fun checkCanSend(
        dailyLimit: Int,
        cooldownSeconds: Int,
        isUnlimitedDevMode: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): AiQuotaCheckResult {
        if (isUnlimitedDevMode) return AiQuotaCheckResult.Allowed

        val lastSendMs = prefs.getLong(KEY_LAST_SEND_MS, 0L)
        val elapsedMs = nowMs - lastSendMs
        val cooldownMs = cooldownSeconds.coerceIn(1, 60) * 1000L
        if (lastSendMs > 0L && elapsedMs in 0 until cooldownMs) {
            val waitSec = ((cooldownMs - elapsedMs + 999L) / 1000L).coerceAtLeast(1L)
            return AiQuotaCheckResult.Blocked("Please wait ${waitSec}s before sending your next AI prompt.")
        }

        val snapshot = getUsageSnapshot(dailyLimit, isUnlimitedDevMode = false, nowMs = nowMs)
        if (snapshot.usedToday >= snapshot.dailyLimit) {
            return AiQuotaCheckResult.Blocked(
                reason = "Daily AI limit reached (${snapshot.dailyLimit}/day). Quota resets tomorrow.",
                isDailyLimit = true
            )
        }
        return AiQuotaCheckResult.Allowed
    }

    fun recordSend(
        isUnlimitedDevMode: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val today = currentDateKey(nowMs)
        val storedDay = prefs.getString(KEY_DATE_KEY, "").orEmpty()
        val prevCount = if (storedDay == today) prefs.getInt(KEY_USED_TODAY, 0).coerceAtLeast(0) else 0
        val nextCount = if (isUnlimitedDevMode) prevCount else prevCount + 1
        prefs.edit()
            .putString(KEY_DATE_KEY, today)
            .putInt(KEY_USED_TODAY, nextCount)
            .putLong(KEY_LAST_SEND_MS, nowMs)
            .apply()
    }

    fun saveQuickInfoCache(snapshot: CreatorQuickInfoSnapshot) {
        runCatching {
            val obj = JSONObject().apply {
                put("creatorName", snapshot.creatorName)
                put("creatorHandle", snapshot.creatorHandle)
                put("creatorTagline", snapshot.creatorTagline)
                put("clubName", snapshot.clubName)
                put("whatsAppNumber", snapshot.whatsAppNumber)
                put("jazzCashNumber", snapshot.jazzCashNumber)
                put("easyPaisaNumber", snapshot.easyPaisaNumber)
                put("upiId", snapshot.upiId)
                put("githubUrl", snapshot.githubUrl)
                put("instagramUrl", snapshot.instagramUrl)
                put("monthlyFeeAmount", snapshot.monthlyFeeAmount)
                put("membershipGraceDays", snapshot.membershipGraceDays)
                put("creatorKnowledge", snapshot.creatorKnowledge)
            }
            prefs.edit().putString(KEY_QUICK_INFO_JSON, obj.toString()).apply()
        }
    }

    fun loadQuickInfoCache(fallback: CreatorQuickInfoSnapshot): CreatorQuickInfoSnapshot {
        val raw = prefs.getString(KEY_QUICK_INFO_JSON, null) ?: return fallback
        return runCatching {
            val obj = JSONObject(raw)
            CreatorQuickInfoSnapshot(
                creatorName = obj.optString("creatorName").ifBlank { fallback.creatorName },
                creatorHandle = obj.optString("creatorHandle").ifBlank { fallback.creatorHandle },
                creatorTagline = obj.optString("creatorTagline").ifBlank { fallback.creatorTagline },
                clubName = obj.optString("clubName").ifBlank { fallback.clubName },
                whatsAppNumber = obj.optString("whatsAppNumber", fallback.whatsAppNumber),
                jazzCashNumber = obj.optString("jazzCashNumber", fallback.jazzCashNumber),
                easyPaisaNumber = obj.optString("easyPaisaNumber", fallback.easyPaisaNumber),
                upiId = obj.optString("upiId", fallback.upiId),
                githubUrl = obj.optString("githubUrl", fallback.githubUrl),
                instagramUrl = obj.optString("instagramUrl", fallback.instagramUrl),
                monthlyFeeAmount = obj.optInt("monthlyFeeAmount", fallback.monthlyFeeAmount),
                membershipGraceDays = obj.optInt("membershipGraceDays", fallback.membershipGraceDays),
                creatorKnowledge = obj.optString("creatorKnowledge", fallback.creatorKnowledge)
            )
        }.getOrDefault(fallback)
    }

    companion object {
        private const val KEY_DATE_KEY = "ai_quota_date"
        private const val KEY_USED_TODAY = "ai_quota_used"
        private const val KEY_LAST_SEND_MS = "ai_last_send_ms"
        private const val KEY_QUICK_INFO_JSON = "ai_quick_info_cache_v1"
    }
}
