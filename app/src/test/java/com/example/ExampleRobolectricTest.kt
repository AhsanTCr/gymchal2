package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.features.ai.AiChatMessage
import com.example.features.ai.AiProvider
import com.example.features.ai.AiQuotaCheckResult
import com.example.features.ai.AiRepository
import com.example.features.ai.AiRepositoryResult
import com.example.features.ai.ByokKeyConfig
import com.example.features.ai.ByokProvider
import com.example.features.ai.SecureKeyManager
import com.example.features.announcements.ActivityHubSeenStore
import com.example.features.gamification.AchievementsScreen
import com.example.features.gamification.ProfileAchievementsBarCard
import com.example.models.BadgeEvaluationInput
import com.example.models.GamificationEngine
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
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
import com.example.features.qr.QrScannerViewfinder
import com.example.config.AppConfig
import com.example.utils.GitHubReleaseResult
import com.example.utils.QrMatrixGenerator
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.decoder.Decoder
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
        assertEquals("GymSlot", appName)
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
                releaseName = "GymSlot v1.0.11",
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
                title = "GymSlot Pro Plans",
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
        composeRule.onNodeWithText("GymSlot Pro Plans").assertIsDisplayed()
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

    @Test
    fun `secure key manager enforces 5s cooldown 12 daily limit and byok bypass`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = SecureKeyManager(context, "byok_test_user")
        manager.clearByokKey()
        val t0 = 1_765_500_000_000L

        assertFalse(manager.hasByokKey())
        assertTrue(manager.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0) is AiQuotaCheckResult.Allowed)
        manager.recordSend(countTowardDailyFreeQuota = true, nowMs = t0)

        // 5-second cooldown active at t0 + 2s
        assertEquals(3, manager.getCooldownRemainingSeconds(cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0 + 2000L))
        assertTrue(manager.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0 + 2000L) is AiQuotaCheckResult.Blocked)

        // After 5s cooldown -> 2nd free request succeeds
        assertTrue(manager.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0 + 5500L) is AiQuotaCheckResult.Allowed)
        manager.recordSend(countTowardDailyFreeQuota = true, nowMs = t0 + 5500L)

        // 2/2 daily limit reached after cooldown
        val limitBlocked = manager.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0 + 12_000L)
        assertTrue(limitBlocked is AiQuotaCheckResult.Blocked && limitBlocked.isDailyLimit)

        // Saving BYOK key bypasses daily free limit without losing saved count
        assertTrue(manager.saveByokKey(ByokProvider.GROQ, "gsk_my_personal_key"))
        assertTrue(manager.hasByokKey())
        assertEquals(ByokProvider.GROQ, manager.getByokConfig()?.provider)
        assertTrue(manager.checkCanSend(dailyLimit = 2, cooldownSeconds = 5, isUnlimitedDevMode = false, nowMs = t0 + 12_000L) is AiQuotaCheckResult.Allowed)

        manager.clearByokKey()
        assertFalse(manager.hasByokKey())
    }

    @Test
    fun `ai repository executes 7 step fallback on 429 and 5xx and routes byok directly`() = runBlocking {
        val cfg = RemoteControlConfig(
            groqApiKeyOverride = "gsk_test_default",
            geminiApiKeyOverride = "AIza_test_default",
            openRouterApiKeyOverride = "sk_or_test_default",
            dailyAiMessageLimit = 12,
            aiRateLimitSeconds = 5,
            aiMaxReplyTokens = 400,
            aiMaxPromptChars = 2000,
            aiHistoryMessagesLimit = 2
        )
        val longPrompt = "x".repeat(2500)
        val history = (1..6).map { AiChatMessage(isUser = it % 2 == 1, text = "msg $it") }

        val attemptedModels = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val reqJson = JSONObject(req.body.let { body ->
                    val buffer = okio.Buffer()
                    body?.writeTo(buffer)
                    buffer.readUtf8()
                })
                val model = reqJson.getString("model")
                attemptedModels.add(model)
                assertEquals(400, reqJson.getInt("max_tokens"))
                // System + 2 history + 1 user = 4 messages max
                assertEquals(4, reqJson.getJSONArray("messages").length())

                when (attemptedModels.size) {
                    1 -> Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(429).message("Too Many Requests")
                        .body("""{"error":"rate limit"}""".toResponseBody("application/json".toMediaType()))
                        .build()
                    2 -> Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(500).message("Server Error")
                        .body("""{"error":"internal"}""".toResponseBody("application/json".toMediaType()))
                        .build()
                    3 -> Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(503).message("Unavailable")
                        .body("""{"error":"busy"}""".toResponseBody("application/json".toMediaType()))
                        .build()
                    else -> Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                        .body(
                            """{"model":"$model","choices":[{"message":{"content":"Hydrate well today!"}}]}"""
                                .toResponseBody("application/json".toMediaType())
                        )
                        .build()
                }
            }
            .build()

        val repo = AiRepository(client)
        val result = repo.generateReply(
            rawPrompt = longPrompt,
            priorTurns = history,
            systemPrompt = "You are a club helper.",
            remoteConfig = cfg,
            selectedProvider = AiProvider.GPT_6_3,
            byokConfig = null
        )
        assertTrue(result is AiRepositoryResult.Success)
        val success = result as AiRepositoryResult.Success
        assertEquals("Hydrate well today!", success.fullText)
        assertEquals("gemini-2.5-flash", success.modelUsed)
        assertFalse(success.usedByok)
        assertEquals(
            listOf("openai/gpt-oss-20b", "openai/gpt-oss-120b", "qwen/qwen3.8-27b", "gemini-2.5-flash"),
            attemptedModels
        )

        var capturedAuth = ""
        var capturedModel = ""
        val byokClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedAuth = req.header("Authorization").orEmpty()
                val buffer = okio.Buffer()
                req.body?.writeTo(buffer)
                val reqJson = JSONObject(buffer.readUtf8())
                capturedModel = reqJson.getString("model")
                Response.Builder()
                    .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body(
                        """{"model":"$capturedModel","choices":[{"message":{"content":"BYOK ok"}}]}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                    .build()
            }
            .build()

        val byokRes = AiRepository(byokClient).generateReply(
            rawPrompt = "Check macros",
            priorTurns = emptyList(),
            systemPrompt = "Helper",
            remoteConfig = cfg,
            selectedProvider = AiProvider.GPT_6_3,
            byokConfig = ByokKeyConfig(ByokProvider.GEMINI, "AIza_personal_123")
        )
        assertTrue(byokRes is AiRepositoryResult.Success)
        assertTrue((byokRes as AiRepositoryResult.Success).usedByok)
        assertEquals("Bearer AIza_personal_123", capturedAuth)
        assertEquals("gemini-2.5-flash", capturedModel)
    }

    @Test
    fun `activity hub seen store persists tap dismissals and clear all per uid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ActivityHubSeenStore.resetForTest()
        val uid = "member_seen_1"

        ActivityHubSeenStore.markStorySeen(context, uid, "story_peer_1")
        ActivityHubSeenStore.markAnnouncementSeen(context, uid, "ann_1")
        ActivityHubSeenStore.markUpdateSeen(context, uid, "v1.0.12")
        ActivityHubSeenStore.markFeatureIntroSeen(context, uid, "camp_ai_v2")

        val snap = ActivityHubSeenStore.state.value
        assertTrue(snap.isStorySeen(uid, "story_peer_1"))
        assertTrue(snap.isAnnouncementSeen(uid, "ann_1"))
        assertTrue(snap.isUpdateSeen(uid, "v1.0.12"))
        assertTrue(snap.isFeatureIntroSeen(uid, "camp_ai_v2"))

        ActivityHubSeenStore.markAllSeen(
            context = context,
            uid = uid,
            storyIds = listOf("story_peer_2"),
            announcementIds = listOf("ann_2"),
            updateVersionKey = "v1.0.13",
            featureIntroCampaignId = "camp_chat_v3"
        )
        val afterClearAll = ActivityHubSeenStore.state.value
        assertTrue(afterClearAll.isStorySeen(uid, "story_peer_2"))
        assertTrue(afterClearAll.isAnnouncementSeen(uid, "ann_2"))
        assertTrue(afterClearAll.isUpdateSeen(uid, "v1.0.13"))
        assertTrue(afterClearAll.isFeatureIntroSeen(uid, "camp_chat_v3"))
    }

    @Test
    fun `profile achievements bar and dedicated achievements screen filter milestones`() {
        val badges = GamificationEngine.evaluateBadges(
            input = BadgeEvaluationInput(
                currentStreakDays = 3,
                longestStreakDays = 3,
                totalAttendanceCount = 2
            ),
            persistedUnlockedDates = emptyMap()
        )
        composeRule.setContent {
            var openedScreen by remember { mutableStateOf(false) }
            ApexPulseTheme(themeMode = AppThemeMode.DARK) {
                if (!openedScreen) {
                    ProfileAchievementsBarCard(
                        badges = badges,
                        onClick = { openedScreen = true }
                    )
                } else {
                    AchievementsScreen(
                        badges = badges,
                        onNavigateBack = { openedScreen = false }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("profile_achievements_bar").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("achievements_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("achievements_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("achievements_filter_unlocked").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("badge_tile_first_checkin").assertIsDisplayed()
        composeRule.onNodeWithTag("badge_tile_iron_veteran_30").assertDoesNotExist()
    }

    @Test
    fun `official entrance qr poster encodes and decodes cleanly to exact common code`() {
        val matrix = QrMatrixGenerator.encode(AppConfig.COMMON_ENTRANCE_QR_CODE)
        val bitMatrix = BitMatrix(matrix.size, matrix.size).apply {
            for (r in matrix.indices) {
                for (c in matrix[r].indices) {
                    if (matrix[r][c]) set(c, r)
                }
            }
        }
        val matrixResult = Decoder().decode(bitMatrix)
        assertEquals(AppConfig.COMMON_ENTRANCE_QR_CODE, matrixResult.text)

        val qrBitmap = QrMatrixGenerator.renderQrBitmap(matrix)
        val pixels = IntArray(qrBitmap.width * qrBitmap.height)
        qrBitmap.getPixels(pixels, 0, qrBitmap.width, 0, 0, qrBitmap.width, qrBitmap.height)
        val source = RGBLuminanceSource(qrBitmap.width, qrBitmap.height, pixels)
        val decoded = QRCodeReader().decode(
            BinaryBitmap(HybridBinarizer(source)),
            mapOf(DecodeHintType.TRY_HARDER to true)
        )
        qrBitmap.recycle()

        assertEquals(AppConfig.COMMON_ENTRANCE_QR_CODE, decoded.text)
    }

    @Test
    fun `qr scanner viewfinder hides desk code hints and simulated verify button`() {
        composeRule.setContent {
            ApexPulseTheme(themeMode = AppThemeMode.DARK) {
                QrScannerViewfinder(
                    hasCameraPermission = true,
                    isConfirmed = false,
                    isProcessingScan = false,
                    isPausedForError = false,
                    isQrEnabled = true,
                    onRequestCameraPermission = {},
                    onQrCodeDetected = {}
                )
            }
        }

        composeRule.onNodeWithTag("qr_scanner_viewfinder").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_torch_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_simulate_scan_button").assertDoesNotExist()
        composeRule.onNodeWithText("Verify Entrance QR").assertDoesNotExist()
        composeRule.onNodeWithText("Enter Desk Code").assertDoesNotExist()
    }
}


