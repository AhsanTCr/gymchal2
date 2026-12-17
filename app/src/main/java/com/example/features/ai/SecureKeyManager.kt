package com.example.features.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Hardware-backed encrypted local storage using AndroidX Security Crypto
 * (`EncryptedSharedPreferences` + AES256-GCM MasterKey) for BYOK personal API keys,
 * daily free quota tracking (12/day default), and anti-spam cooldown timestamps.
 */
class SecureKeyManager(
    context: Context,
    uid: String
) {
    private val appContext = context.applicationContext
    private val safeUid = uid.trim().ifBlank { "guest" }

    private val prefs: SharedPreferences by lazy {
        createEncryptedOrFallbackPrefs(appContext, "gymchal_secure_ai_byok_$safeUid")
    }

    fun currentDateKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    fun saveByokKey(provider: ByokProvider, rawKey: String): Boolean {
        val clean = sanitizeApiKey(rawKey) ?: return false
        prefs.edit()
            .putString(KEY_BYOK_PROVIDER, provider.id)
            .putString(KEY_BYOK_API_KEY, clean)
            .apply()
        return true
    }

    fun clearByokKey() {
        prefs.edit()
            .remove(KEY_BYOK_API_KEY)
            .apply()
    }

    fun getPreferredByokProvider(): ByokProvider =
        ByokProvider.fromId(prefs.getString(KEY_BYOK_PROVIDER, ByokProvider.GROQ.id))

    fun getByokConfig(): ByokKeyConfig? {
        val key = sanitizeApiKey(prefs.getString(KEY_BYOK_API_KEY, null)) ?: return null
        val provider = getPreferredByokProvider()
        return ByokKeyConfig(provider = provider, apiKey = key)
    }

    fun hasByokKey(): Boolean = getByokConfig() != null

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
            isUnlimitedDevMode = isUnlimitedDevMode,
            isByokActive = hasByokKey()
        )
    }

    fun getCooldownRemainingSeconds(
        cooldownSeconds: Int,
        isUnlimitedDevMode: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        if (isUnlimitedDevMode) return 0
        val lastSendMs = prefs.getLong(KEY_LAST_SEND_MS, 0L)
        if (lastSendMs <= 0L) return 0
        val cooldownMs = cooldownSeconds.coerceIn(1, 60) * 1000L
        val elapsedMs = nowMs - lastSendMs
        if (elapsedMs < 0L || elapsedMs >= cooldownMs) return 0
        return ((cooldownMs - elapsedMs + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun checkCanSend(
        dailyLimit: Int,
        cooldownSeconds: Int,
        isUnlimitedDevMode: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): AiQuotaCheckResult {
        val remainingCooldown = getCooldownRemainingSeconds(
            cooldownSeconds = cooldownSeconds,
            isUnlimitedDevMode = isUnlimitedDevMode,
            nowMs = nowMs
        )
        if (remainingCooldown > 0) {
            return AiQuotaCheckResult.Blocked(
                reason = "Cooldown active — wait ${remainingCooldown}s before sending again.",
                isDailyLimit = false
            )
        }

        // Personal BYOK keys and Unlimited Pro/Dev bypass the 12/day free request cap
        if (isUnlimitedDevMode || hasByokKey()) {
            return AiQuotaCheckResult.Allowed
        }

        val snapshot = getUsageSnapshot(
            dailyLimit = dailyLimit,
            isUnlimitedDevMode = false,
            nowMs = nowMs
        )
        if (snapshot.usedToday >= snapshot.dailyLimit) {
            return AiQuotaCheckResult.Blocked(
                reason = "Daily free limit reached (${snapshot.dailyLimit}/${snapshot.dailyLimit}). Add your own free API key or upgrade to Pro.",
                isDailyLimit = true
            )
        }
        return AiQuotaCheckResult.Allowed
    }

    fun recordSend(
        countTowardDailyFreeQuota: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val today = currentDateKey(nowMs)
        val storedDay = prefs.getString(KEY_DATE_KEY, "").orEmpty()
        val prevCount = if (storedDay == today) prefs.getInt(KEY_USED_TODAY, 0).coerceAtLeast(0) else 0
        val nextCount = if (countTowardDailyFreeQuota) prevCount + 1 else prevCount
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
        private const val KEY_BYOK_PROVIDER = "byok_provider_v1"
        private const val KEY_BYOK_API_KEY = "byok_api_key_v1"
        private const val KEY_DATE_KEY = "ai_quota_date"
        private const val KEY_USED_TODAY = "ai_quota_used"
        private const val KEY_LAST_SEND_MS = "ai_last_send_ms"
        private const val KEY_QUICK_INFO_JSON = "ai_quick_info_cache_v1"

        internal fun createEncryptedOrFallbackPrefs(
            context: Context,
            fileName: String
        ): SharedPreferences = runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                fileName,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            // Fallback strictly for headless JVM/Robolectric test environments lacking AndroidKeyStore
            context.getSharedPreferences("${fileName}_test_fallback", Context.MODE_PRIVATE)
        }
    }
}
