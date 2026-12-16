package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.features.ai.AiQuotaCheckResult
import com.example.features.ai.AiQuotaPrefs
import com.example.features.ai.CreatorQuickInfoSnapshot
import com.example.remote.PaymentFollowUpSource
import com.example.remote.PaymentProofFollowUpPrefs
import com.example.remote.ProRestrictionTrigger
import com.example.remote.ProUpgradeConfig
import com.example.remote.ProUpgradePopupDialog
import com.example.remote.ProUpgradeRequest
import com.example.remote.RemoteControlConfig
import com.example.ui.theme.ApexPulseTheme
import com.example.ui.theme.AppThemeMode
import com.example.updater.AppUpdateManagerState
import com.example.updater.AppUpdateStage
import com.example.updater.AutoUpdateDialog
import com.example.utils.GitHubReleaseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("GymChal", appName)
    }

    @Test
    fun `main activity cold launch completes without exception`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        controller.pause().stop().destroy()
    }

    @Test
    fun `work manager initializer and WorkDatabase_Impl reflective constructor work on startup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbImplClass = Class.forName("androidx.work.impl.WorkDatabase_Impl")
        val ctor = dbImplClass.getDeclaredConstructor()
        assertNotNull(ctor)
        assertNotNull(ctor.newInstance())

        val workManager = androidx.startup.AppInitializer.getInstance(context)
            .initializeComponent(androidx.work.WorkManagerInitializer::class.java)
        assertNotNull(workManager)
        assertNotNull(androidx.work.WorkManager.getInstance(context))
    }

    @Test
    fun `auto update dialog renders single Download Update button and no Later button`() {
        val state = AppUpdateManagerState(
            stage = AppUpdateStage.UPDATE_AVAILABLE,
            installedVersion = "1.0.10",
            forceUpdateEnabled = false,
            updatesFeatureEnabled = true,
            release = GitHubReleaseResult(
                tagName = "v1.0.11",
                version = "1.0.11",
                releaseName = "GymChal v1.0.11",
                releaseDate = "2026-12-16",
                downloadUrl = "https://playstore.bolt.host",
                releasePageUrl = "https://playstore.bolt.host",
                highlights = listOf("Startup stability improvements")
            )
        )

        composeRule.setContent {
            ApexPulseTheme(themeMode = AppThemeMode.DARK) {
                AutoUpdateDialog(state = state, onDismiss = {})
            }
        }

        composeRule.onNodeWithTag("auto_update_launch_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_update_open_browser_button").assertIsDisplayed()
        composeRule.onNodeWithText("Download Update").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_update_later_button").assertDoesNotExist()
        composeRule.onNodeWithText("Later").assertDoesNotExist()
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

    @Test
    fun `pro upgrade popup starts on cause stage and opens plans on button tap`() {
        val cfg = RemoteControlConfig(
            proConfig = ProUpgradeConfig(
                enabled = true,
                twoPartModeEnabled = true,
                stageOneAutoAdvanceSeconds = 5,
                stageOneButtonLabel = "See Pro Plans",
                title = "GymChal Pro Plans",
                triggerCustomTitles = mapOf(
                    ProRestrictionTrigger.AI_DAILY_LIMIT.key to "Custom AI Limit Hit"
                )
            )
        )

        composeRule.setContent {
            ApexPulseTheme(themeMode = AppThemeMode.DARK) {
                ProUpgradePopupDialog(
                    request = ProUpgradeRequest(
                        trigger = ProRestrictionTrigger.AI_DAILY_LIMIT,
                        isPreviewFromStudio = true
                    ),
                    remoteConfig = cfg,
                    currentUid = "u1",
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("pro_upgrade_stage_one").assertIsDisplayed()
        composeRule.onNodeWithText("Custom AI Limit Hit").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_upgrade_stage_two").assertDoesNotExist()

        composeRule.onNodeWithTag("pro_upgrade_stage_one_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pro_upgrade_stage_two").assertIsDisplayed()
        composeRule.onNodeWithText("GymChal Pro Plans").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_upgrade_cta_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `pro upgrade popup automatically opens plans after waiting more than 3 seconds`() {
        val cfg = RemoteControlConfig(
            proConfig = ProUpgradeConfig(
                enabled = true,
                twoPartModeEnabled = true,
                stageOneAutoAdvanceSeconds = 3
            )
        )

        composeRule.setContent {
            ApexPulseTheme(themeMode = AppThemeMode.DARK) {
                ProUpgradePopupDialog(
                    request = ProUpgradeRequest(
                        trigger = ProRestrictionTrigger.CHAT_EDIT_EXPIRED,
                        isPreviewFromStudio = true
                    ),
                    remoteConfig = cfg,
                    currentUid = "u1",
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("pro_upgrade_stage_one").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_upgrade_stage_two").assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(3500L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pro_upgrade_stage_two").assertIsDisplayed()
    }
}


