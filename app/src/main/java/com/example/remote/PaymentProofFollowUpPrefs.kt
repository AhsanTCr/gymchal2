package com.example.remote

import android.content.Context
import android.content.SharedPreferences

enum class PaymentFollowUpSource {
    PRO,
    DONATE
}

/**
 * Tracks a one-time next-app-open payment proof follow-up per signed-in member.
 *
 * When a user taps Upgrade to Pro or Donate payment/WhatsApp actions, a pending flag is written
 * with the current app launch marker. On the *next* app open (either cold launch or returning to
 * foreground after leaving the app to pay), it is consumed exactly once so the prompt never
 * repeats unless they tap Upgrade to Pro or Donate again.
 */
object PaymentProofFollowUpPrefs {

    private const val PREFS_PREFIX = "gymchal_pay_followup_"
    private const val KEY_PENDING = "pending_prompt"
    private const val KEY_SOURCE = "pending_source"
    private const val KEY_RECORDED_AT_MS = "recorded_at_ms"
    private const val KEY_RECORDED_PROCESS_TOKEN = "recorded_process_token"

    @Volatile
    private var processToken: String = "proc_${System.currentTimeMillis()}"

    @Volatile
    private var backgroundedSinceMark: Boolean = false

    fun recordPaymentIntent(
        context: Context,
        uid: String,
        source: PaymentFollowUpSource,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (uid.isBlank()) return
        backgroundedSinceMark = false
        prefs(context, uid).edit()
            .putBoolean(KEY_PENDING, true)
            .putString(KEY_SOURCE, source.name)
            .putLong(KEY_RECORDED_AT_MS, nowMs)
            .putString(KEY_RECORDED_PROCESS_TOKEN, processToken)
            .apply()
    }

    fun onAppBackgrounded() {
        backgroundedSinceMark = true
    }

    /**
     * Returns the pending [PaymentFollowUpSource] ONLY if eligible on this app open, and clears it
     * immediately so the dialog can show at most once per Upgrade/Donate tap.
     */
    fun consumeIfReadyOnAppOpen(
        context: Context,
        uid: String,
        requireBackgroundOrNewLaunch: Boolean = true
    ): PaymentFollowUpSource? {
        if (uid.isBlank()) return null
        val p = prefs(context, uid)
        if (!p.getBoolean(KEY_PENDING, false)) return null

        val recordedToken = p.getString(KEY_RECORDED_PROCESS_TOKEN, "").orEmpty()
        val isNewProcessLaunch = recordedToken != processToken
        val ready = !requireBackgroundOrNewLaunch || isNewProcessLaunch || backgroundedSinceMark
        if (!ready) return null

        val source = p.getString(KEY_SOURCE, null)
            ?.let { raw -> runCatching { PaymentFollowUpSource.valueOf(raw) }.getOrNull() }
            ?: PaymentFollowUpSource.PRO

        clearPending(context, uid)
        return source
    }

    fun hasPendingIntent(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return false
        return prefs(context, uid).getBoolean(KEY_PENDING, false)
    }

    fun clearPending(context: Context, uid: String) {
        if (uid.isBlank()) return
        backgroundedSinceMark = false
        prefs(context, uid).edit()
            .putBoolean(KEY_PENDING, false)
            .remove(KEY_SOURCE)
            .remove(KEY_RECORDED_AT_MS)
            .remove(KEY_RECORDED_PROCESS_TOKEN)
            .apply()
    }

    internal fun resetForTesting(newProcessToken: String) {
        processToken = newProcessToken
        backgroundedSinceMark = false
    }

    private fun prefs(context: Context, uid: String): SharedPreferences =
        context.applicationContext.getSharedPreferences(
            "$PREFS_PREFIX${uid.trim().ifBlank { "guest" }}",
            Context.MODE_PRIVATE
        )
}
