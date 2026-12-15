package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.features.ai.AiQuotaCheckResult
import com.example.features.ai.AiQuotaPrefs
import com.example.features.ai.CreatorQuickInfoSnapshot
import com.example.remote.PaymentFollowUpSource
import com.example.remote.PaymentProofFollowUpPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("GymChal", appName)
    }

    @Test
    fun `ai quota prefs enforces cooldown daily limit dev bypass and offline quick info cache`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AiQuotaPrefs(context, "test_member_uid")
        val t0 = 1_765_000_000_000L

        assertTrue(prefs.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0) is AiQuotaCheckResult.Allowed)
        prefs.recordSend(isUnlimitedDevMode = false, nowMs = t0)

        // Cooldown blocks immediate second prompt
        val cooldownBlocked = prefs.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0 + 1000L)
        assertTrue(cooldownBlocked is AiQuotaCheckResult.Blocked)

        // Allowed after cooldown
        assertTrue(prefs.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0 + 6000L) is AiQuotaCheckResult.Allowed)
        prefs.recordSend(isUnlimitedDevMode = false, nowMs = t0 + 6000L)

        // Daily limit reached at 2/2
        val quotaBlocked = prefs.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0 + 15_000L)
        assertTrue(quotaBlocked is AiQuotaCheckResult.Blocked)

        // Developer Studio session bypasses quota & cooldown
        assertTrue(prefs.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = true, nowMs = t0 + 15_000L) is AiQuotaCheckResult.Allowed)

        // Quick info cache roundtrip
        val info = CreatorQuickInfoSnapshot(creatorName = "AhsanTCr", monthlyFeeAmount = 3200, creatorKnowledge = "GymChal Dev")
        prefs.saveQuickInfoCache(info)
        val loaded = prefs.loadQuickInfoCache(CreatorQuickInfoSnapshot())
        assertEquals(3200, loaded.monthlyFeeAmount)
        assertEquals("GymChal Dev", loaded.creatorKnowledge)
    }

    @Test
    fun `payment proof followup triggers strictly once on next open for pro and donate`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uid = "member_pro_test"
        PaymentProofFollowUpPrefs.clearPending(context, uid)
        PaymentProofFollowUpPrefs.resetForTesting("proc_1")

        // Initially nothing pending
        assertFalse(PaymentProofFollowUpPrefs.hasPendingIntent(context, uid))
        assertNull(PaymentProofFollowUpPrefs.consumeIfReadyOnAppOpen(context, uid))

        // Record PRO tap inside current process; same-session open without leaving should wait
        PaymentProofFollowUpPrefs.recordPaymentIntent(context, uid, PaymentFollowUpSource.PRO)
        assertTrue(PaymentProofFollowUpPrefs.hasPendingIntent(context, uid))
        assertNull(PaymentProofFollowUpPrefs.consumeIfReadyOnAppOpen(context, uid))

        // Leaving app (e.g. to JazzCash/WhatsApp) and returning makes it ready once
        PaymentProofFollowUpPrefs.onAppBackgrounded()
        assertEquals(
            PaymentFollowUpSource.PRO,
            PaymentProofFollowUpPrefs.consumeIfReadyOnAppOpen(context, uid)
        )
        // Consumed immediately — never shows a second time unless tapped again
        assertFalse(PaymentProofFollowUpPrefs.hasPendingIntent(context, uid))
        assertNull(PaymentProofFollowUpPrefs.consumeIfReadyOnAppOpen(context, uid))

        // Record DONATE tap and simulate full app restart (new process token)
        PaymentProofFollowUpPrefs.recordPaymentIntent(context, uid, PaymentFollowUpSource.DONATE)
        PaymentProofFollowUpPrefs.resetForTesting("proc_2")
        assertEquals(
            PaymentFollowUpSource.DONATE,
            PaymentProofFollowUpPrefs.consumeIfReadyOnAppOpen(context, uid)
        )
        assertNull(PaymentProofFollowUpPrefs.consumeIfReadyOnAppOpen(context, uid))
    }
}

