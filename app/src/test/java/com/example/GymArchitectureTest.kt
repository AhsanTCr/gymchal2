package com.example

import com.example.config.AppConfig
import com.example.database.AttendanceRecordDoc
import com.example.database.ClubStoryViewerDoc
import com.example.database.DailyFoodLogDoc
import com.example.database.LeaderboardStatDoc
import com.example.database.MemberPresenceDoc
import com.example.database.MemberSettingsDoc
import com.example.database.MembershipRecordDoc
import androidx.compose.ui.graphics.Color
import com.example.features.ai.AiChatMessage
import com.example.features.ai.AiMarkdownParser
import com.example.features.ai.AiProvider
import com.example.features.ai.AiProviderConfig
import com.example.features.ai.AiRepository
import com.example.features.ai.ApiSecurityGuard
import com.example.features.ai.MarkdownBlock
import com.example.features.ai.buildCreatorSystemPrompt
import com.example.features.ai.sanitizeApiKey
import com.example.features.ai.sanitizeGroqKey
import com.example.features.ai.sanitizeMarkdownForSpeech
import com.example.features.ai.splitIntoSpeechChunks
import com.example.features.chat.ChatDomainUtils
import com.example.features.chat.ChatMessageUi
import com.example.features.chat.ChatTimelineRow
import com.example.features.chat.RankedClubStoryUi
import com.example.features.chat.StoryFilterMode
import com.example.features.chat.StoryRankingEngine
import com.example.features.chat.StoryViewerUi
import com.example.models.BadgeEvaluationInput
import com.example.models.GamificationEngine
import com.example.navigation.AppRoutes
import com.example.remote.BannerPlacement
import com.example.remote.DeveloperControlStore
import com.example.remote.DeveloperStudioState
import com.example.remote.FeatureIntroConfig
import com.example.remote.FeatureIntroTarget
import com.example.remote.OverlayLayerConfig
import com.example.remote.OverlayLinkButton
import com.example.remote.OverlayLinkType
import com.example.remote.OverlayTargetScreen
import com.example.remote.PopupTelemetryRecord
import com.example.remote.ProRestrictionTrigger
import com.example.remote.ProUpgradeConfig
import com.example.remote.RemoteControlConfig
import com.example.remote.ScreenOverrideConfig
import com.example.remote.SinglePopupConfig
import com.google.firebase.Timestamp
// [ARCHIVED: Admin Portal]
// import com.example.integration.StandardGymSyncBridge
// import com.example.models.AdminOverviewPeriod
import com.example.models.DataSourceType
import com.example.models.LeaderboardCategory
// import com.example.models.MemberActivitySegment
import com.example.models.MembershipStatus
import com.example.models.NutritionChartPeriod
import com.example.models.NutritionGoalPreset
// import com.example.services.SampleGymData
// import com.example.utils.AdminAnalyticsEngine
import com.example.services.SmartReminderEvaluator
import com.example.services.SmartReminderSnapshot
import com.example.utils.AvatarUtils
import com.example.utils.DateTimeUtils
import com.example.updater.AppUpdateManager
import com.example.updater.AppUpdateManagerState
import com.example.updater.AppUpdateStage
import com.example.utils.GitHubReleaseChecker
import com.example.utils.GitHubReleaseResult
import com.example.utils.MembershipCycleCalculator
import com.example.utils.NutritionAnalyticsEngine
import com.example.utils.QrAntiFraudVerifier
// import com.example.utils.QrMatrixGenerator
import com.example.utils.QrVerificationResult
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.previewPalette
import com.example.utils.StreakAndLeaderboardEngine
import com.example.utils.ValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class GymArchitectureTest {

    @Test
    fun `membership cycle anchors directly to payment date`() {
        val (start, end) = DateTimeUtils.calculateCycleFromPaymentDate(2026, 12, 4)
        assertEquals("Dec 4, 2026", start)
        assertEquals("Jan 4, 2027", end)
    }

    @Test
    fun `membership cycle calculator derives active expiring and overdue states`() {
        val fmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val now = Calendar.getInstance()
        val futureEnd = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 15) }
        val soonEnd = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 2) }
        val oldEnd = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }

        assertEquals(
            MembershipStatus.ACTIVE,
            MembershipCycleCalculator.parseStatus("ACTIVE", fmt.format(futureEnd.time), now.timeInMillis)
        )
        assertEquals(
            MembershipStatus.EXPIRING_SOON,
            MembershipCycleCalculator.parseStatus("ACTIVE", fmt.format(soonEnd.time), now.timeInMillis)
        )
        assertEquals(
            MembershipStatus.PAYMENT_OVERDUE,
            MembershipCycleCalculator.parseStatus("ACTIVE", fmt.format(oldEnd.time), now.timeInMillis)
        )
        val overview = MembershipCycleCalculator.toOverview(
            MembershipRecordDoc(status = "ACTIVE", cycleStartDate = fmt.format(now.time), cycleEndDate = fmt.format(futureEnd.time)),
            emptyList(),
            now.timeInMillis
        )
        assertEquals(MembershipStatus.ACTIVE, overview.status)
    }

    @Test
    fun `nutrition missing data rules estimate 1 and 2 missing days and mark 3 plus as not tracked`() {
        val keys = listOf(
            "2026-11-01", // logged 120g
            "2026-11-02", // 1 missing day -> ESTIMATED (140g avg of 120 & 160)
            "2026-11-03", // logged 160g
            "2026-11-04", // 2 consecutive missing -> ESTIMATED
            "2026-11-05", // 2 consecutive missing -> ESTIMATED
            "2026-11-06", // logged 140g
            "2026-11-07", // 3 consecutive missing -> MISSING (Not tracked)
            "2026-11-08", // 3 consecutive missing -> MISSING (Not tracked)
            "2026-11-09"  // 3 consecutive missing -> MISSING (Not tracked)
        )
        val logs = mapOf(
            "2026-11-01" to DailyFoodLogDoc(dateKey = "2026-11-01", totalProteinGrams = 120, foodsCount = 5),
            "2026-11-03" to DailyFoodLogDoc(dateKey = "2026-11-03", totalProteinGrams = 160, foodsCount = 7),
            "2026-11-06" to DailyFoodLogDoc(dateKey = "2026-11-06", totalProteinGrams = 140, foodsCount = 6)
        )

        val resolved = NutritionAnalyticsEngine.resolveDailySeriesWithMissingRules(keys, logs)
        assertEquals(DataSourceType.LOGGED, resolved[0].third)
        assertEquals(120, resolved[0].second)

        // Single missing day estimated using suitable average (140g)
        assertEquals(DataSourceType.ESTIMATED, resolved[1].third)
        assertEquals(140, resolved[1].second)

        // Two consecutive missing days estimated using suitable average
        assertEquals(DataSourceType.ESTIMATED, resolved[3].third)
        assertEquals(DataSourceType.ESTIMATED, resolved[4].third)

        // Three consecutive missing days NEVER estimated -> MISSING
        assertEquals(DataSourceType.MISSING, resolved[6].third)
        assertEquals(0, resolved[6].second)
        assertEquals(DataSourceType.MISSING, resolved[7].third)
        assertEquals(DataSourceType.MISSING, resolved[8].third)
    }

    @Test
    fun `nutrition totals support multiple servings per food`() {
        val (protein, calories, foodsCount) = NutritionAnalyticsEngine.calculateTotals(
            mapOf("f_eggs" to 2, "f_chicken" to 1)
        )
        assertEquals(2, foodsCount)
        assertEquals(18 * 2 + 42, protein)
        assertEquals(210 * 2 + 265, calories)
    }

    @Test
    fun `qr anti fraud verifier validates live rotating code and blocks stale screenshots and duplicates`() {
        val now = 1_763_320_000_000L
        val validPayload = QrAntiFraudVerifier.generateRotatingEntrancePayload(nowMillis = now)
        val ok = QrAntiFraudVerifier.verifyCheckIn(
            rawPayload = validPayload,
            alreadyCheckedInToday = false,
            nowMillis = now
        )
        assertTrue(ok is QrVerificationResult.Valid)

        // Duplicate same-day scan fails
        val dup = QrAntiFraudVerifier.verifyCheckIn(
            rawPayload = validPayload,
            alreadyCheckedInToday = true,
            nowMillis = now
        )
        assertTrue(dup is QrVerificationResult.Invalid)

        // Expired screenshot (10 minutes old) fails
        val stalePayload = QrAntiFraudVerifier.generateRotatingEntrancePayload(nowMillis = now - 600_000L)
        val stale = QrAntiFraudVerifier.verifyCheckIn(
            rawPayload = stalePayload,
            alreadyCheckedInToday = false,
            nowMillis = now
        )
        assertTrue(stale is QrVerificationResult.Invalid)

        // Out of range location fails
        val outOfRange = QrAntiFraudVerifier.verifyCheckIn(
            rawPayload = validPayload,
            alreadyCheckedInToday = false,
            nowMillis = now,
            memberLat = 37.85,
            memberLng = -122.42,
            gymLat = AppConfig.DEFAULT_GYM_LATITUDE,
            gymLng = AppConfig.DEFAULT_GYM_LONGITUDE,
            allowedRadiusMeters = 500.0
        )
        assertTrue(outOfRange is QrVerificationResult.Invalid)
    }

    @Test
    fun `streak engine computes consecutive streak longest streak and weekly consistency`() {
        val today = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 16, 10, 0, 0)
        }
        val records = listOf(
            AttendanceRecordDoc(dateKey = "2026-11-16"),
            AttendanceRecordDoc(dateKey = "2026-11-15"),
            AttendanceRecordDoc(dateKey = "2026-11-14"),
            AttendanceRecordDoc(dateKey = "2026-11-12"),
            AttendanceRecordDoc(dateKey = "2026-11-11"),
            AttendanceRecordDoc(dateKey = "2026-11-10")
        )
        val metrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(records, today)
        assertEquals(3, metrics.currentStreakDays)
        assertEquals(3, metrics.longestStreakDays)
        assertEquals(6, metrics.monthlyVisits)
        assertEquals(1, metrics.weeklyTargetMetWeeks)
    }

    @Test
    fun `sunday holiday adds automatic plus 1 streak day after saturday scan and bridges to monday`() {
        // 2026-11-14 is Saturday, 2026-11-15 is Sunday, 2026-11-16 is Monday
        val sunday = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 15, 11, 0, 0) }
        val satOnly = listOf(AttendanceRecordDoc(dateKey = "2026-11-14"))
        val sundayMetrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(satOnly, sunday)
        assertEquals(2, sundayMetrics.currentStreakDays)
        assertEquals(1, sundayMetrics.totalWorkouts)

        val monday = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 16, 11, 0, 0) }
        val satAndMon = listOf(
            AttendanceRecordDoc(dateKey = "2026-11-14"),
            AttendanceRecordDoc(dateKey = "2026-11-16")
        )
        val mondayMetrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(satAndMon, monday)
        assertEquals(3, mondayMetrics.currentStreakDays)
        assertEquals(3, mondayMetrics.longestStreakDays)
        assertEquals(2, mondayMetrics.totalWorkouts)

        // Missing Monday breaks the streak by Tuesday
        val tuesday = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 17, 11, 0, 0) }
        val tuesdayMetrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(satOnly, tuesday)
        assertEquals(0, tuesdayMetrics.currentStreakDays)
    }

    @Test
    fun `leaderboard engine ranks members accurately across all four categories`() {
        val stats = listOf(
            LeaderboardStatDoc(userId = "u1", memberName = "Jordan", currentStreakDays = 10, healthyHabitsScore = 75, weeklyTargetMetWeeks = 4, verifiedReferralsCount = 1),
            LeaderboardStatDoc(userId = "u2", memberName = "Elena", currentStreakDays = 6, healthyHabitsScore = 96, weeklyTargetMetWeeks = 7, verifiedReferralsCount = 5)
        )
        val streakRank = StreakAndLeaderboardEngine.rankEntries(stats, LeaderboardCategory.ATTENDANCE_STREAK, "u1")
        assertEquals("u1", streakRank.first().memberId)
        assertTrue(streakRank.first().isCurrentUser)

        val referralRank = StreakAndLeaderboardEngine.rankEntries(stats, LeaderboardCategory.REFERRAL_CHAMPION, "u1")
        assertEquals("u2", referralRank.first().memberId)
    }

    /* [ARCHIVED: Admin Portal & SampleGymData] Moved to archived/
    @Test
    fun `all four leaderboard categories return ranked entries`() {
        LeaderboardCategory.entries.forEach { category ->
            val entries = SampleGymData.getLeaderboardEntries(category)
            assertTrue("Category $category should have podium + list", entries.size >= 6)
            assertEquals(1, entries.first().rank)
        }
    }
    */

    @Test
    fun `avatar initials extraction handles full and single names`() {
        assertEquals("JV", AvatarUtils.extractInitials("Jordan Vance"))
        assertEquals("AP", AvatarUtils.extractInitials(""))
    }

    /* [ARCHIVED: Admin Portal] Moved to archived/admin_portal/
    @Test
    fun `admin passcode SHA-256 verification accepts exact passcode and rejects wrong input`() {
        assertTrue(AdminAnalyticsEngine.verifyAdminPasscode("waliandsons326842"))
        assertFalse(AdminAnalyticsEngine.verifyAdminPasscode("wrongpasscode"))
        assertFalse(AdminAnalyticsEngine.verifyAdminPasscode(""))
    }

    @Test
    fun `qr matrix generator builds square ISO module grid for entrance code`() {
        val payload = QrAntiFraudVerifier.generateRotatingEntrancePayload()
        val matrix = QrMatrixGenerator.encode(payload)
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix.first().size)
    }

    @Test
    fun `external gym sync bridge exports and deduplicates CSV and JSON bundles`() {
        val bridge = StandardGymSyncBridge()
        val csv = """
            memberCode,fullName
            GP-101,Jordan
            GP-101,Jordan
            GP-102,Elena
        """.trimIndent()
        val preview = bridge.previewInboundPayload(csv)
        assertEquals("CSV Roster", preview.formatDetected)
        assertEquals(3, preview.recordCount)
        assertEquals(2, preview.deduplicatedIdsCount)
    }
    */

    @Test
    fun `github release checker parses latest GymChal APK asset digest and compares actual versions`() {
        val sampleDigest = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0"
        val sampleJson = """
            {
              "tag_name": "+v1.2.0+0.67",
              "name": "GymChal v1.2.0",
              "published_at": "2026-11-16T10:30:00Z",
              "html_url": "https://github.com/AhsanTCr/GymChal/releases/tag/%2Bv1.2.0%2B0.67",
              "body": "- Added Admin Portal\n- Improved QR Speed",
              "assets": [
                {
                  "name": "app-debug.apk",
                  "size": 12000000,
                  "browser_download_url": "https://github.com/AhsanTCr/GymChal/releases/download/tag/app-debug.apk"
                },
                {
                  "name": "GymChal-v1.2.0-release.apk",
                  "size": 18500000,
                  "digest": "sha256:$sampleDigest",
                  "browser_download_url": "https://github.com/AhsanTCr/GymChal/releases/download/tag/GymChal-v1.2.0-release.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = GitHubReleaseChecker.parseReleaseJson(sampleJson)!!
        assertEquals("1.2.0", parsed.version)
        assertEquals("2026-11-16", parsed.releaseDate)
        assertEquals("GymChal-v1.2.0-release.apk", parsed.apkAssetName)
        assertEquals(18500000L, parsed.apkSizeBytes)
        assertEquals(sampleDigest, parsed.sha256Digest)
        assertTrue(parsed.downloadUrl!!.endsWith("GymChal-v1.2.0-release.apk"))
        assertEquals(2, parsed.highlights.size)
        assertTrue(GitHubReleaseChecker.isNewerVersion(parsed.version, "1.0.0"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("1.0.0", parsed.version))
    }

    @Test
    fun `github release checker extracts actual versions when tags contain random plus 0_55 to 0_85 push noise`() {
        assertEquals("1.0.12", GitHubReleaseChecker.extractActualVersion("+v1.0.12+0.67"))
        assertEquals("1.0.11", GitHubReleaseChecker.extractActualVersion("p+1.0.11+.74"))
        assertEquals("1.0.12", GitHubReleaseChecker.extractActualVersion("a+0.68+1.0.12"))
        assertEquals("1.0.12", GitHubReleaseChecker.extractActualVersion("+0.68-1.0.12"))
        assertEquals("2.1", GitHubReleaseChecker.extractActualVersion("+v2.1+0.81"))

        assertTrue(GitHubReleaseChecker.isNewerVersion("+v1.0.12+0.67", "1.0.11"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("+v1.0.11+0.85", "1.0.11"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("+v1.0.10+0.79", "1.0.11"))
    }

    @Test
    fun `auto update dialog state shows for newer APK release and respects tag dismissal`() {
        val sampleDigest = "b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef011"
        val ciReleaseJson = """
            {
              "tag_name": "+v1.0.12+0.73",
              "name": "GymChal v1.0.12",
              "published_at": "2026-12-11T04:00:00Z",
              "body": "## GymChal v1.0.12\n- SHA-256: `$sampleDigest`",
              "assets": [
                {
                  "name": "GymChal-v1.0.12-release.apk",
                  "size": 19200000,
                  "browser_download_url": "https://github.com/AhsanTCr/GymChal/releases/download/%2Bv1.0.12%2B0.73/GymChal-v1.0.12-release.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = GitHubReleaseChecker.parseReleaseJson(ciReleaseJson)!!
        assertEquals(sampleDigest, parsed.sha256Digest)

        val stateAvailable = AppUpdateManagerState(
            stage = AppUpdateStage.UPDATE_AVAILABLE,
            installedVersion = "1.0.11",
            release = parsed
        )
        assertTrue(stateAvailable.shouldShowAutoUpdateDialog)

        val stateDismissed = stateAvailable.copy(
            forceUpdateEnabled = false,
            dialogDismissedForTag = parsed.tagName
        )
        assertFalse(stateDismissed.shouldShowAutoUpdateDialog)

        val stateUpToDate = AppUpdateManagerState(
            stage = AppUpdateStage.UP_TO_DATE,
            installedVersion = "1.0.12",
            release = parsed
        )
        assertFalse(stateUpToDate.shouldShowAutoUpdateDialog)
    }

    @Test
    fun `github web html and expanded assets fallback parses release without REST API`() {
        val sampleDigest = "c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef01234"
        val releaseHtml = """
            <html>
              <head><title>Release GymChal v1.0.12+0.73 · AhsanTCr/GymChal</title></head>
              <body>
                <h1 class="d-inline mr-3">GymChal v1.0.12+0.73</h1>
                <relative-time datetime="2026-12-11T05:20:00Z">now</relative-time>
                <div class="markdown-body my-3">
                  <div class="markdown-heading"><h2>GymChal v1.0.12+0.73 (Build #13)</h2></div>
                  <ul>
                    <li>Asset: <code>GymChal-v1.0.12+0.73-release.apk</code></li>
                    <li>SHA-256: <code>$sampleDigest</code></li>
                  </ul>
                </div>
                <include-fragment src="https://github.com/AhsanTCr/GymChal/releases/expanded_assets/v1.0.12%2B0.73"></include-fragment>
              </body>
            </html>
        """.trimIndent()
        val expandedAssetsHtml = """
            <ul>
              <li>
                <a href="/AhsanTCr/GymChal/releases/download/v1.0.12%2B0.73/GymChal-v1.0.12%2B0.73-release.apk">
                  <span>GymChal-v1.0.12+0.73-release.apk</span>
                </a>
                <span>19.5 MB</span>
              </li>
              <li>
                <a href="/AhsanTCr/GymChal/releases/download/v1.0.12%2B0.73/GymChal-v1.0.12%2B0.73-release.apk.sha256">
                  <span>GymChal-v1.0.12+0.73-release.apk.sha256</span>
                </a>
                <span>96 Bytes</span>
              </li>
            </ul>
        """.trimIndent()

        val parsed = GitHubReleaseChecker.parseGitHubReleaseWebHtml(
            repoSlug = "AhsanTCr/GymChal",
            releaseUrl = "https://github.com/AhsanTCr/GymChal/releases/tag/v1.0.12%2B0.73",
            releaseHtml = releaseHtml,
            expandedAssetsHtml = expandedAssetsHtml,
            encodedTagHint = "v1.0.12%2B0.73"
        )!!

        assertEquals("v1.0.12+0.73", parsed.tagName)
        assertEquals("1.0.12", parsed.version)
        assertEquals("GymChal v1.0.12+0.73", parsed.releaseName)
        assertEquals("2026-12-11", parsed.releaseDate)
        assertEquals("GymChal-v1.0.12+0.73-release.apk", parsed.apkAssetName)
        assertEquals(sampleDigest, parsed.sha256Digest)
        assertTrue(parsed.downloadUrl!!.endsWith(".apk"))
        assertTrue(parsed.apkSizeBytes > 19_000_000L)
        assertTrue(GitHubReleaseChecker.isNewerVersion(parsed.version, "1.0.11"))
    }

    @Test
    fun `github atom feed fallback extracts tag and notes without REST API`() {
        val atomXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>tag:github.com,2008:Repository/12345/v1.0.13%2B0.61</id>
                <updated>2026-12-11T05:30:00Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/AhsanTCr/GymChal/releases/tag/v1.0.13%2B0.61"/>
                <title>GymChal v1.0.13+0.61</title>
                <content type="html">&lt;p&gt;Build #14&lt;/p&gt;</content>
              </entry>
            </feed>
        """.trimIndent()

        val meta = GitHubReleaseChecker.parseFirstAtomEntryMeta(atomXml)!!
        assertEquals("v1.0.13+0.61", meta.tagName)
        assertEquals("GymChal v1.0.13+0.61", meta.title)
        assertEquals("2026-12-11", meta.updatedDate)
        assertEquals("1.0.13", GitHubReleaseChecker.extractActualVersion(meta.tagName))
    }

    @Test
    fun `updater routes available updates to playstore bolt host and enforces https urls`() {
        assertEquals("https://playstore.bolt.host", AppConfig.PLAYSTORE_UPDATE_URL)

        val defaultState = AppUpdateManagerState()
        assertEquals("https://playstore.bolt.host", defaultState.storefrontUrl)
        assertEquals("https://playstore.bolt.host", defaultState.releasePageUrl)

        val stateWithGithubRelease = defaultState.copy(
            release = GitHubReleaseResult(
                tagName = "v9.9.9",
                version = "9.9.9",
                releaseDate = "Today",
                downloadUrl = "https://github.com/AhsanTCr/GymChal/releases/download/v9.9.9/app.apk",
                releasePageUrl = "https://github.com/AhsanTCr/GymChal/releases/tag/v9.9.9",
                highlights = emptyList()
            )
        )
        assertEquals("https://playstore.bolt.host", stateWithGithubRelease.releasePageUrl)

        assertEquals(
            "https://github.com/AhsanTCr/GymChal/releases/latest",
            AppUpdateManager.normalizeHttpsUrl("http://github.com/AhsanTCr/GymChal/releases/latest")
        )
        assertNull(AppUpdateManager.normalizeHttpsUrl("javascript:alert(1)"))
    }

    @Test
    fun `athlete handle and bio validation enforce firestore rule bounds`() {
        assertEquals("iron_wolf99", ValidationUtils.normalizeAthleteHandle("  @Iron_Wolf99 "))
        assertTrue(ValidationUtils.isValidAthleteHandle(""))
        assertTrue(ValidationUtils.isValidAthleteHandle("@gym_24"))
        assertFalse(ValidationUtils.isValidAthleteHandle("a"))
        assertFalse(ValidationUtils.isValidAthleteHandle("bad-handle!"))
        assertFalse(ValidationUtils.isValidAthleteHandle("a".repeat(31)))

        assertTrue(ValidationUtils.isValidAthleteBio(""))
        assertTrue(ValidationUtils.isValidAthleteBio("x".repeat(90)))
        assertFalse(ValidationUtils.isValidAthleteBio("x".repeat(91)))
    }

    @Test
    fun `expanded theme modes include emerald and sunset studio palettes`() {
        assertEquals(5, AppThemeMode.entries.size)
        val emeraldPalette = AppThemeMode.EMERALD.previewPalette(isSystemDark = false)
        val sunsetPalette = AppThemeMode.SUNSET.previewPalette(isSystemDark = false)
        assertTrue(emeraldPalette.primary != sunsetPalette.primary)
        assertTrue(
            AppThemeMode.SYSTEM.previewPalette(isSystemDark = true) ==
                AppThemeMode.DARK.previewPalette(isSystemDark = true)
        )
        assertTrue(
            AppThemeMode.SYSTEM.previewPalette(isSystemDark = false) ==
                AppThemeMode.LIGHT.previewPalette(isSystemDark = false)
        )
    }

    @Test
    fun `update manager keeps launch feedback hidden unless manually triggered and clears manual banner`() {
        val silentState = AppUpdateManagerState(
            stage = AppUpdateStage.UP_TO_DATE,
            lastCheckWasManual = false,
            showManualFeedback = false,
            statusMessage = null
        )
        assertFalse(silentState.showManualFeedback)
        assertNull(silentState.statusMessage)

        AppUpdateManager.clearManualFeedback()
        assertFalse(AppUpdateManager.state.value.showManualFeedback)
    }

    @Test
    fun `water-only logs do not count toward 3-day food trend threshold and write maps clamp rule bounds`() {
        val logsWithWaterOnly = mapOf(
            "2026-12-10" to DailyFoodLogDoc(dateKey = "2026-12-10", foodsCount = 0L, totalProteinGrams = 0L, waterGlasses = 8L),
            "2026-12-11" to DailyFoodLogDoc(dateKey = "2026-12-11", foodsCount = 3L, totalProteinGrams = 92L, waterGlasses = 6L),
            "2026-12-12" to DailyFoodLogDoc(dateKey = "2026-12-12", foodsCount = 2L, totalProteinGrams = 60L, waterGlasses = 4L)
        )
        assertEquals(2, NutritionAnalyticsEngine.countLoggedFoodDays(logsWithWaterOnly))

        val threeFoodDays = logsWithWaterOnly + (
            "2026-12-09" to DailyFoodLogDoc(dateKey = "2026-12-09", foodsCount = 4L, totalProteinGrams = 110L, waterGlasses = 7L)
        )
        assertEquals(3, NutritionAnalyticsEngine.countLoggedFoodDays(threeFoodDays))

        val customGoal = NutritionGoalPreset.MUSCLE_GAIN.proteinGoalGrams
        NutritionChartPeriod.entries.forEach { period ->
            val pts = NutritionAnalyticsEngine.buildChartPoints(
                period = period,
                logsByDateKey = threeFoodDays,
                goalGrams = customGoal
            )
            assertTrue(pts.isNotEmpty())
            assertTrue(pts.all { it.goalGrams == customGoal && it.detailLabel.isNotBlank() })
        }

        val clampedFoodMap = DailyFoodLogDoc(waterGlasses = 99L).toWriteMap()
        assertEquals(24L, clampedFoodMap["waterGlasses"])

        val clampedSettingsMap = MemberSettingsDoc(
            proteinGoalGrams = 500L,
            dailyFoodTarget = 20L,
            waterGoalGlasses = 1L
        ).toWriteMap()
        assertEquals(400L, clampedSettingsMap["proteinGoalGrams"])
        assertEquals(12L, clampedSettingsMap["dailyFoodTarget"])
        assertEquals(4L, clampedSettingsMap["waterGoalGlasses"])
    }

    @Test
    fun `chat domain helpers validate presence freshness typing window and 10 minute edit limit`() {
        val now = 1_765_000_000_000L
        val freshPresence = MemberPresenceDoc(
            userId = "u1",
            isOnline = true,
            lastActiveAt = Timestamp(java.util.Date(now - 60_000L))
        )
        val stalePresence = MemberPresenceDoc(
            userId = "u2",
            isOnline = true,
            lastActiveAt = Timestamp(java.util.Date(now - 240_000L))
        )
        val offlinePresence = MemberPresenceDoc(
            userId = "u3",
            isOnline = false,
            lastActiveAt = Timestamp(java.util.Date(now - 5_000L))
        )

        assertTrue(ChatDomainUtils.isPresenceFreshOnline(freshPresence, now))
        assertFalse(ChatDomainUtils.isPresenceFreshOnline(stalePresence, now))
        assertFalse(ChatDomainUtils.isPresenceFreshOnline(offlinePresence, now))

        assertTrue(ChatDomainUtils.isTypingFresh(Timestamp(java.util.Date(now - 4_000L)), now))
        assertFalse(ChatDomainUtils.isTypingFresh(Timestamp(java.util.Date(now - 12_000L)), now))

        assertTrue(ChatDomainUtils.canEditMessage(isMine = true, createdAtMillis = now - 5 * 60_000L, nowMillis = now))
        assertFalse(ChatDomainUtils.canEditMessage(isMine = true, createdAtMillis = now - 11 * 60_000L, nowMillis = now))
        assertFalse(ChatDomainUtils.canEditMessage(isMine = false, createdAtMillis = now - 1_000L, nowMillis = now))
    }

    @Test
    fun `chat timeline groups consecutive messages inserts unread divider and supports workout cards and search`() {
        val base = 1_765_000_000_000L
        val messages = listOf(
            ChatMessageUi(id = "m1", senderId = "u2", senderName = "Elena", avatarData = null, senderStreakDays = 7, text = "Morning leg day!", timestampMillis = base),
            ChatMessageUi(id = "m2", senderId = "u2", senderName = "Elena", avatarData = null, senderStreakDays = 7, text = "Starting squats now", timestampMillis = base + 60_000L),
            ChatMessageUi(id = "m3", senderId = "u1", senderName = "Jordan", avatarData = null, senderStreakDays = 10, text = "On my way!", timestampMillis = base + 120_000L, isMine = true)
        )

        val rows = ChatDomainUtils.buildTimelineRows(
            messages = messages,
            isGroupChat = true,
            firstUnreadMessageId = "m2",
            unreadDividerCount = 1,
            nowMillis = base + 180_000L
        )
        assertTrue(rows[0] is ChatTimelineRow.DateHeader)
        assertTrue(rows[1] is ChatTimelineRow.MessageBubble)
        assertTrue(rows[2] is ChatTimelineRow.UnreadDivider)
        assertEquals(1, (rows[2] as ChatTimelineRow.UnreadDivider).unreadCount)
        assertTrue(rows[3] is ChatTimelineRow.MessageBubble)
        assertTrue((rows[3] as ChatTimelineRow.MessageBubble).showSenderHeader)

        val cardRaw = ChatDomainUtils.buildTodayProgressCardSummary(
            streakDays = 14,
            checkedInToday = true,
            todayProteinGrams = 105,
            proteinGoalGrams = 140
        )
        val parsed = ChatDomainUtils.parseWorkoutCardSummary(cardRaw)!!
        assertEquals(14, parsed.streakDays)
        assertTrue(parsed.checkedInToday)
        assertEquals(75, parsed.proteinPercent)
        assertEquals("105/140g", parsed.proteinSummary)

        val matches = ChatDomainUtils.computeSearchMatchIds(messages, "squats")
        assertEquals(listOf("m2"), matches)
    }

    @Test
    fun `remote control config roundtrips moderation blocked ids banners and custom edit window`() {
        val cfg = RemoteControlConfig(
            blockedChatUserIds = listOf("u_bad_1", "u_bad_2"),
            clubChatReadOnlyMode = true,
            clubChatPinnedNotice = "Keep chat respectful.",
            maxChatEditMinutes = 25,
            promoBannerEnabled = true,
            promoBannerTitle = "Summer Challenge",
            promoBannerSubtitle = "Check in 20 days",
            promoBannerPlacement = BannerPlacement.CHAT.name,
            donatePopup = SinglePopupConfig(
                enabled = true,
                title = "Support Club",
                primaryButtonLabel = "Copy Info",
                secondaryButtonLabel = "Dismiss",
                accentHex = "#10B981"
            )
        )

        assertTrue(cfg.isUserGloballyChatBlocked("u_bad_1"))
        assertFalse(cfg.isUserGloballyChatBlocked("u_good"))
        assertTrue(cfg.shouldShowPromoBannerFor(BannerPlacement.CHAT))
        assertFalse(cfg.shouldShowPromoBannerFor(BannerPlacement.HOME))

        val allPlacement = cfg.copy(promoBannerPlacement = BannerPlacement.ALL.name)
        assertTrue(allPlacement.shouldShowPromoBannerFor(BannerPlacement.HOME))
        assertTrue(allPlacement.shouldShowPromoBannerFor(BannerPlacement.PROFILE))

        val parsed = RemoteControlConfig.fromMap(cfg.toFirestoreMap("ahaan.pc.in@gmail.com"))
        assertEquals(listOf("u_bad_1", "u_bad_2"), parsed.blockedChatUserIds)
        assertTrue(parsed.clubChatReadOnlyMode)
        assertEquals("Keep chat respectful.", parsed.clubChatPinnedNotice)
        assertEquals(25, parsed.maxChatEditMinutes)
        assertEquals("Copy Info", parsed.donatePopup.primaryButtonLabel)
        assertEquals("#10B981", parsed.donatePopup.accentHex)

        val now = 1_765_000_000_000L
        assertTrue(
            ChatDomainUtils.canEditMessage(
                isMine = true,
                createdAtMillis = now - 20 * 60_000L,
                nowMillis = now,
                maxEditMinutes = parsed.maxChatEditMinutes
            )
        )
        assertFalse(
            ChatDomainUtils.canEditMessage(
                isMine = true,
                createdAtMillis = now - 26 * 60_000L,
                nowMillis = now,
                maxEditMinutes = parsed.maxChatEditMinutes
            )
        )
    }

    @Test
    fun `remote control config roundtrips dual provider ai settings and builds live grounded system prompt`() {
        val cfg = RemoteControlConfig(
            aiAssistantEnabled = true,
            defaultAiProvider = "GROQ",
            allowMemberAiSwitch = false,
            aiAssistantName = "AhsanTCr Pro Coach",
            aiWelcomeMessage = "Welcome to Wali & Sons!",
            creatorAiKnowledge = "Built GymChal & custom coaching trackers.",
            groqModel = "llama-3.1-8b-instant",
            groqApiKeyOverride = "gsk_live_test_override",
            dailyAiMessageLimit = 25,
            aiRateLimitSeconds = 6,
            aiMaxReplyTokens = 900,
            monthlyFeeAmount = 3500,
            membershipGraceDays = 4,
            qrRefreshSeconds = 120
        )

        val parsed = RemoteControlConfig.fromMap(cfg.toFirestoreMap("ahaan.pc.in@gmail.com"))
        assertTrue(parsed.aiAssistantEnabled)
        assertEquals("GPT_6_3", parsed.resolvedDefaultAiProvider())
        assertFalse(parsed.allowMemberAiSwitch)
        assertEquals("AhsanTCr Pro Coach", parsed.aiAssistantName)
        assertEquals("Welcome to Wali & Sons!", parsed.aiWelcomeMessage)
        assertEquals("Built GymChal & custom coaching trackers.", parsed.creatorAiKnowledge)
        assertEquals("llama-3.1-8b-instant", parsed.groqModel)
        assertEquals("gsk_live_test_override", parsed.groqApiKeyOverride)
        assertEquals(25, parsed.dailyAiMessageLimit)
        assertEquals(6, parsed.aiRateLimitSeconds)
        assertEquals(900, parsed.aiMaxReplyTokens)

        val prompt = buildCreatorSystemPrompt(parsed)
        assertTrue(prompt.contains(AppConfig.CREATOR_NAME))
        assertTrue(prompt.contains(AppConfig.CREATOR_HANDLE))
        assertTrue(prompt.contains("Rs. 3500"))
        assertTrue(prompt.contains("4 days"))
        assertTrue(prompt.contains("Built GymChal & custom coaching trackers."))

        assertEquals(AiProvider.SONNET_5_5, AiProvider.GPT_6_3.next())
        assertEquals(AiProvider.GEMINI_4, AiProvider.SONNET_5_5.next())
        assertEquals(AiProvider.GPT_6_3, AiProvider.GEMINI_4.next())
        assertEquals(AiProvider.GPT_6_3, AiProvider.fromConfigKey("groq"))
        assertEquals(AiProvider.GEMINI_4, AiProvider.fromConfigKey("gemini"))
        assertEquals(AiProvider.SONNET_5_5, AiProvider.fromConfigKey("openrouter"))
        assertEquals(AiProvider.GPT_6_3, AiProvider.fromConfigKey("unknown"))

        assertNull(sanitizeGroqKey(""))
        assertNull(sanitizeGroqKey("GROQ_API_KEY_PLACEHOLDER"))
        assertNull(sanitizeGroqKey("null"))
        assertEquals("gsk_12345", sanitizeGroqKey("  gsk_12345  "))
        assertNull(sanitizeApiKey("OPENROUTER_API_KEY_PLACEHOLDER"))
        assertEquals("sk-or-v1-abc", sanitizeApiKey(" sk-or-v1-abc "))

        val record = PopupTelemetryRecord(
            userId = "u1",
            memberName = "Ali",
            donateImpressions = 3,
            tellUsImpressions = 2,
            totalPopupTaps = 4
        )
        assertEquals(5, record.totalImpressions)
        assertEquals("Sonnet 5.5", AiProvider.SONNET_5_5.displayName)
        assertEquals("GPT 6.3", AiProvider.GPT_6_3.displayName)
        assertEquals("Gemini 4", AiProvider.GEMINI_4.displayName)
        assertEquals("Creator Assistant", cfg.copy(aiAssistantName = "GymChal AI").sanitizedAiName())
    }

    @Test
    fun `overlays isolate full lock from per screen blurred construction and support dynamic links and popups`() {
        val now = 1_765_000_000_000L
        val cfg = RemoteControlConfig(
            fullLockConfig = OverlayLayerConfig(
                enabled = true,
                title = "Server Upgrade",
                message = "Locked briefly",
                scheduleStartMs = now - 60_000L,
                scheduleEndMs = now + 60_000L,
                links = listOf(
                    OverlayLinkButton(
                        id = "gh1",
                        type = OverlayLinkType.GITHUB,
                        label = "Source",
                        url = "https://github.com/AhsanTCr"
                    )
                )
            ),
            blurredConstructionConfig = OverlayLayerConfig(
                enabled = true,
                title = "Leaderboard Upgrading",
                message = "Rebuilding rankings"
            ),
            blurredConstructionScreens = listOf(
                OverlayTargetScreen.LEADERBOARD.id,
                OverlayTargetScreen.CHAT.id
            ),
            tickerEnabled = true,
            tickerText = "Scheduled Notice",
            tickerScheduleStartMs = now - 10_000L,
            tickerScheduleEndMs = now + 10_000L,
            tickerAccentHex = "#10B981",
            promoBannerImageUrl = "https://example.com/banner.png",
            qrOverride = ScreenOverrideConfig(
                text = "Show pass at desk",
                imageUrl = "https://example.com/qr_banner.png",
                scheduleStartMs = now - 5_000L,
                scheduleEndMs = now + 5_000L
            ),
            customPopups = listOf(
                SinglePopupConfig(
                    id = "custom_eid",
                    enabled = true,
                    title = "Eid Offer",
                    imageUrl = "https://example.com/eid.jpg",
                    showTextWithImage = false,
                    imageOnlyNoButtons = true,
                    showJazzCash = true,
                    showWhatsApp = false
                )
            ),
            aiPausedTitle = "Model Offline",
            aiPausedMessage = "AI paused for maintenance.",
            broadcastId = "bc_1",
            broadcastScheduleMs = now + 30_000L,
            broadcastSoundEnabled = true
        )

        assertTrue(cfg.isFullLockActiveNow(now))
        assertFalse(cfg.isFullLockActiveNow(now + 120_000L))
        assertTrue(cfg.isBlurredConstructionActiveForRoute(AppRoutes.ROUTE_LEADERBOARD, now))
        assertTrue(cfg.isBlurredConstructionActiveForRoute(AppRoutes.ROUTE_CLUB_LOUNGE_ROOM, now))
        assertFalse(cfg.isBlurredConstructionActiveForRoute(AppRoutes.ROUTE_MEMBER_HOME, now))
        assertTrue(cfg.isTickerActiveNow(now))
        assertFalse(cfg.isTickerActiveNow(now + 30_000L))
        assertEquals("Show pass at desk", cfg.qrOverride.resolvedText(now))
        assertEquals("", cfg.qrOverride.resolvedImageUrl(now + 30_000L))
        assertEquals(3, cfg.allPopups().size)
        assertEquals("Eid Offer", cfg.findPopupById("custom_eid")?.title)

        val roundTripped = RemoteControlConfig.fromMap(cfg.toFirestoreMap("ahaan.pc.in@gmail.com"))
        assertEquals(listOf("LEADERBOARD", "CHAT"), roundTripped.blurredConstructionScreens)
        assertEquals("https://github.com/AhsanTCr", roundTripped.fullLockConfig.links.first().url)
        assertEquals("#10B981", roundTripped.tickerAccentHex)
        assertEquals("https://example.com/banner.png", roundTripped.promoBannerImageUrl)
        assertEquals("Model Offline", roundTripped.aiPausedTitle)
        assertTrue(roundTripped.broadcastSoundEnabled)
        assertEquals(1, roundTripped.customPopups.size)
        assertTrue(roundTripped.customPopups.first().imageOnlyNoButtons)

        // Legacy map compatibility: old CONSTRUCTION_BLUR & TELL_US_ONLY migrate cleanly
        val legacyParsed = RemoteControlConfig.fromMap(
            mapOf(
                "overlayMode" to "CONSTRUCTION_BLUR",
                "overlayTitle" to "Legacy Upgrade",
                "popupMode" to "TELL_US_ONLY",
                "aiAssistantName" to "GymChal AI"
            )
        )
        assertFalse(legacyParsed.fullLockConfig.enabled)
        assertTrue(legacyParsed.blurredConstructionConfig.enabled)
        assertEquals("Legacy Upgrade", legacyParsed.blurredConstructionConfig.title)
        assertFalse(legacyParsed.donatePopup.enabled)
        assertTrue(legacyParsed.tellUsPopup.enabled)
        assertEquals("Creator Assistant", legacyParsed.sanitizedAiName())
    }

    @Test
    fun `live sync preserves cleared popup overlay text and studio session relocks cleanly`() {
        val clearedConfig = RemoteControlConfig(
            fullLockConfig = OverlayLayerConfig(
                enabled = true,
                title = "",
                message = ""
            ),
            donatePopup = SinglePopupConfig(
                id = "donate",
                enabled = true,
                title = "",
                message = "",
                imageUrl = "https://example.com/poster.png"
            ),
            qrRefreshSeconds = 45,
            maxChatEditMinutes = 60
        )

        val reparsed = RemoteControlConfig.fromMap(clearedConfig.toFirestoreMap("ahaan.pc.in@gmail.com"))
        assertEquals("", reparsed.fullLockConfig.title)
        assertEquals("", reparsed.fullLockConfig.message)
        assertEquals("", reparsed.donatePopup.title)
        assertEquals("", reparsed.donatePopup.message)
        assertEquals(45, reparsed.qrRefreshSeconds)
        assertEquals(60, reparsed.maxChatEditMinutes)

        val clamped = RemoteControlConfig.fromMap(
            mapOf(
                "qrRefreshSeconds" to 999,
                "maxChatEditMinutes" to 500
            )
        )
        assertEquals(120, clamped.qrRefreshSeconds)
        assertEquals(120, clamped.maxChatEditMinutes)

        assertFalse(DeveloperControlStore.state.value.isPinUnlockedSession)
        assertTrue(DeveloperControlStore.verifyPinAndUnlock(AppConfig.DEVELOPER_STUDIO_PIN))
        assertTrue(DeveloperControlStore.state.value.isPinUnlockedSession)
        DeveloperControlStore.lockStudioSession()
        assertFalse(DeveloperControlStore.state.value.isPinUnlockedSession)
    }

    @Test
    fun `pro upgrade config live sync perks trigger filtering and allowlist resolve accurately`() {
        val customPro = ProUpgradeConfig(
            enabled = true,
            badgeLabel = "ELITE",
            title = "Unlock GymChal Pro",
            subtitle = "Everything unlocked",
            perksHeader = "Included in Pro",
            perks = listOf("Unlimited AI", "  ", "Edit anytime", "Read-only chat access"),
            priceTag = "PKR 999/mo",
            ctaLabel = "Go Pro Now",
            whatsAppPrefillMessage = "Hi, upgrade me to Pro!",
            accentHex = "#22C55E",
            showJazzCash = true,
            showEasyPaisa = false,
            showUpi = true,
            showWhatsApp = true,
            showSupportLink = true,
            enabledTriggerKeys = listOf(
                ProRestrictionTrigger.AI_DAILY_LIMIT.key,
                ProRestrictionTrigger.CHAT_READ_ONLY.key
            ),
            paymentProofFollowUpEnabled = true,
            paymentProofPromptTitle = "Paid already?",
            paymentProofPromptMessage = "Send receipt on WhatsApp",
            paymentProofButtonLabel = "Attach Receipt"
        )
        val cfg = RemoteControlConfig(
            proConfig = customPro,
            proMemberUserIds = listOf("uid_pro_1", "uid_pro_2")
        )

        val reparsed = RemoteControlConfig.fromMap(cfg.toFirestoreMap("ahaan.pc.in@gmail.com"))
        assertEquals("ELITE", reparsed.proConfig.badgeLabel)
        assertEquals("Unlock GymChal Pro", reparsed.proConfig.title)
        assertEquals("PKR 999/mo", reparsed.proConfig.priceTag)
        assertEquals(
            listOf("Unlimited AI", "Edit anytime", "Read-only chat access"),
            reparsed.proConfig.resolvedPerks()
        )
        assertFalse(reparsed.proConfig.showEasyPaisa)
        assertTrue(reparsed.proConfig.showSupportLink)
        assertTrue(reparsed.proConfig.isTriggerEnabled(ProRestrictionTrigger.AI_DAILY_LIMIT))
        assertTrue(reparsed.proConfig.isTriggerEnabled(ProRestrictionTrigger.CHAT_READ_ONLY))
        assertFalse(reparsed.proConfig.isTriggerEnabled(ProRestrictionTrigger.AI_PAUSED))
        assertEquals("Paid already?", reparsed.proConfig.paymentProofPromptTitle)
        assertEquals(listOf("uid_pro_1", "uid_pro_2"), reparsed.proMemberUserIds)

        assertTrue(reparsed.isUserProMember("uid_pro_1"))
        assertFalse(reparsed.isUserProMember("uid_free_member"))
        assertFalse(reparsed.isUserProMember(""))

        val studioUnlockedState = DeveloperStudioState(
            liveConfig = reparsed,
            isPinUnlockedSession = true
        )
        assertTrue(studioUnlockedState.isProActiveForUser("uid_free_member"))

        val lockedMemberState = DeveloperStudioState(
            liveConfig = reparsed,
            isPinUnlockedSession = false
        )
        assertFalse(lockedMemberState.isProActiveForUser("uid_free_member"))
        assertTrue(lockedMemberState.isProActiveForUser("uid_pro_2"))
    }

    @Test
    fun `developer control store gates pro popup by enabled triggers and allows studio preview`() {
        DeveloperControlStore.dismissProUpgradePopup()
        DeveloperControlStore.setLocalPreview(
            RemoteControlConfig(
                proConfig = ProUpgradeConfig(
                    enabled = true,
                    enabledTriggerKeys = listOf(ProRestrictionTrigger.CHAT_EDIT_EXPIRED.key)
                )
            )
        )

        // Disabled trigger does not open for members
        DeveloperControlStore.openProUpgradePopup(trigger = ProRestrictionTrigger.AI_DAILY_LIMIT)
        assertNull(DeveloperControlStore.state.value.activeProUpgradeRequest)

        // Enabled trigger opens with matching trigger
        DeveloperControlStore.openProUpgradePopup(trigger = ProRestrictionTrigger.CHAT_EDIT_EXPIRED)
        assertEquals(
            ProRestrictionTrigger.CHAT_EDIT_EXPIRED,
            DeveloperControlStore.state.value.activeProUpgradeRequest?.trigger
        )
        DeveloperControlStore.dismissProUpgradePopup()
        assertNull(DeveloperControlStore.state.value.activeProUpgradeRequest)

        // Studio preview opens even when proConfig.enabled is false
        DeveloperControlStore.setLocalPreview(
            RemoteControlConfig(proConfig = ProUpgradeConfig(enabled = false))
        )
        DeveloperControlStore.openProUpgradePopup(trigger = ProRestrictionTrigger.AI_PAUSED)
        assertNull(DeveloperControlStore.state.value.activeProUpgradeRequest)

        DeveloperControlStore.openProUpgradePopup(
            trigger = ProRestrictionTrigger.AI_PAUSED,
            isPreviewFromStudio = true
        )
        assertTrue(DeveloperControlStore.state.value.activeProUpgradeRequest?.isPreviewFromStudio == true)

        DeveloperControlStore.dismissProUpgradePopup()
        DeveloperControlStore.setLocalPreview(null)
    }

    @Test
    fun `gamification engine evaluates unlocked badges and iso weekly challenge progress`() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 14, 18, 0, 0) }
        val input = BadgeEvaluationInput(
            currentStreakDays = 7,
            longestStreakDays = 10,
            totalAttendanceCount = 25,
            weeklyCheckIns = 3,
            proteinGoalMetToday = true,
            proteinHitDaysThisWeek = 3,
            waterGoalMetToday = true,
            hydrationHitDaysThisWeek = 2,
            activeStoriesPostedCount = 1
        )

        val badges = GamificationEngine.evaluateBadges(
            input = input,
            persistedUnlockedDates = mapOf("first_checkin" to "Dec 1, 2026")
        )
        assertTrue(badges.isNotEmpty())
        assertTrue(badges.first { it.definition.key == "first_checkin" }.isUnlocked)
        assertTrue(badges.first { it.definition.key == "streak_7" }.isUnlocked)
        assertTrue(badges.first { it.definition.key == "protein_pro" }.isUnlocked)
        assertTrue(badges.first { it.definition.key == "story_creator" }.isUnlocked)
        assertFalse(badges.first { it.definition.key == "streak_30" }.isUnlocked)

        val challenge = GamificationEngine.buildCurrentWeeklyChallenge(
            input = input,
            nowMillis = cal.timeInMillis
        )
        assertTrue(challenge.targetValue > 0)
        assertTrue(challenge.currentValue >= 0)
        assertTrue(challenge.weekLabel.startsWith("Week "))
    }

    @Test
    fun `story ranking engine filters expired 24h clips ranks by engagement and filters subscribed`() {
        val now = 1_765_000_000_000L
        val raw = listOf(
            RankedClubStoryUi(
                storyId = "s_old",
                authorUid = "u1",
                authorName = "Ali",
                createdAtMillis = now - 25 * 3_600_000L,
                expiresAtMillis = now - 1_000L,
                durationSeconds = 12,
                likeCount = 99
            ),
            RankedClubStoryUi(
                storyId = "s_second",
                authorUid = "u2",
                authorName = "Sara",
                createdAtMillis = now - 20_000L,
                expiresAtMillis = now + 20 * 3_600_000L,
                durationSeconds = 15,
                likeCount = 5,
                isAuthorSubscribed = true
            ),
            RankedClubStoryUi(
                storyId = "s_top",
                authorUid = "u3",
                authorName = "Zain",
                createdAtMillis = now - 60_000L,
                expiresAtMillis = now + 22 * 3_600_000L,
                durationSeconds = 10,
                likeCount = 12
            )
        )

        val allRanked = StoryRankingEngine.rankStories(
            stories = raw,
            filterMode = StoryFilterMode.ALL_CLUB,
            nowMillis = now
        )
        assertEquals(2, allRanked.size)
        assertEquals("s_top", allRanked[0].storyId)
        assertEquals(1, allRanked[0].rankPosition)
        assertEquals("s_second", allRanked[1].storyId)
        assertEquals(2, allRanked[1].rankPosition)
        assertTrue(allRanked[1].isAuthorSubscribed)

        val subscribedOnly = StoryRankingEngine.rankStories(
            stories = raw,
            filterMode = StoryFilterMode.SUBSCRIBED,
            nowMillis = now
        )
        assertEquals(listOf("s_second"), subscribedOnly.map { it.storyId })
        assertEquals(1, subscribedOnly.first().rankPosition)
    }

    @Test
    fun `smart reminder evaluator enforces workout window hydration interval and streak at risk guards`() {
        val today = "2026-12-15"

        // Streak at risk triggers in evening (20..22) when streak >= 2 and not checked in today
        val streakDue = SmartReminderEvaluator.evaluateDueNotification(
            snapshot = SmartReminderSnapshot(
                uid = "u1",
                attendanceReminders = true,
                streakAtRiskAlertEnabled = true,
                workoutReminderHour = 18,
                currentStreakDays = 4,
                lastCheckInDateKey = "2026-12-14"
            ),
            currentHour = 21,
            todayDateKey = today
        )!!
        assertEquals(SmartReminderEvaluator.NOTIF_ID_STREAK_AT_RISK, streakDue.notificationId)

        // Already checked in today suppresses workout & streak-at-risk alerts
        val suppressedWhenCheckedIn = SmartReminderEvaluator.evaluateDueNotification(
            snapshot = SmartReminderSnapshot(
                uid = "u1",
                attendanceReminders = true,
                streakAtRiskAlertEnabled = true,
                nutritionGoalReminders = false,
                workoutReminderHour = 18,
                currentStreakDays = 5,
                lastCheckInDateKey = today
            ),
            currentHour = 21,
            todayDateKey = today
        )
        assertNull(suppressedWhenCheckedIn)

        // Workout window fires during preferred hour window
        val workoutDue = SmartReminderEvaluator.evaluateDueNotification(
            snapshot = SmartReminderSnapshot(
                uid = "u1",
                attendanceReminders = true,
                workoutReminderHour = 18,
                currentStreakDays = 1,
                lastCheckInDateKey = "2026-12-14"
            ),
            currentHour = 18,
            todayDateKey = today
        )!!
        assertEquals(SmartReminderEvaluator.NOTIF_ID_WORKOUT_WINDOW, workoutDue.notificationId)

        // Hydration nudge fires midday when behind goal and throttles per 3-hour slot
        val hydrationDue = SmartReminderEvaluator.evaluateDueNotification(
            snapshot = SmartReminderSnapshot(
                uid = "u1",
                attendanceReminders = false,
                nutritionGoalReminders = true,
                hydrationNudgeEnabled = true,
                todayWaterGlasses = 3,
                waterGoalGlasses = 8,
                waterDateKey = today
            ),
            currentHour = 14,
            todayDateKey = today
        )!!
        assertEquals(SmartReminderEvaluator.NOTIF_ID_HYDRATION, hydrationDue.notificationId)

        val throttledSameSlot = SmartReminderEvaluator.evaluateDueNotification(
            snapshot = SmartReminderSnapshot(
                uid = "u1",
                attendanceReminders = false,
                nutritionGoalReminders = true,
                hydrationNudgeEnabled = true,
                todayWaterGlasses = 3,
                waterGoalGlasses = 8,
                waterDateKey = today,
                lastHydrationAlertSlot = hydrationDue.throttleValue
            ),
            currentHour = 14,
            todayDateKey = today
        )
        assertNull(throttledSameSlot)
    }

    @Test
    fun `factory normal defaults clear locks blurs paused tabs popups tickers and migrate legacy gemini key`() {
        val clean = RemoteControlConfig.factoryNormalDefaults()
        assertFalse(clean.fullLockConfig.enabled)
        assertFalse(clean.blurredConstructionConfig.enabled)
        assertTrue(clean.blurredConstructionScreens.isEmpty())
        assertFalse(clean.tickerEnabled)
        assertFalse(clean.donatePopup.enabled)
        assertFalse(clean.tellUsPopup.enabled)
        assertTrue(clean.customPopups.isEmpty())
        assertFalse(clean.proConfig.enabled)
        assertFalse(clean.proConfig.paymentProofFollowUpEnabled)
        assertTrue(clean.featureChatEnabled)
        assertTrue(clean.featureLeaderboardEnabled)
        assertTrue(clean.featureQrCheckInEnabled)
        assertTrue(clean.featureNutritionEnabled)
        assertTrue(clean.aiAssistantEnabled)
        assertEquals("GPT_6_3", clean.resolvedDefaultAiProvider())

        val legacyGeminiMap = RemoteControlConfig.fromMap(mapOf("defaultAiProvider" to "GEMINI"))
        assertEquals("GEMINI_4", legacyGeminiMap.resolvedDefaultAiProvider())
    }

    @Test
    fun `ai markdown parser structures headings numbered lists bullets code blocks and strips raw emphasis`() {
        val sample = """
            ## Upper Body Plan
            1. **Bench Press** — 4 sets of *8 reps*
            - Keep `core braced` at all times
            > Focus on controlled eccentric tempo.
            ```kotlin
            val sets = 4
            ```
        """.trimIndent()

        val blocks = AiMarkdownParser.parseBlocks(sample)
        assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 2 && it.text == "Upper Body Plan" })
        assertTrue(blocks.any { it is MarkdownBlock.NumberedItem && it.number == "1" })
        assertTrue(blocks.any { it is MarkdownBlock.BulletItem })
        assertTrue(blocks.any { it is MarkdownBlock.Quote })
        assertTrue(blocks.any { it is MarkdownBlock.CodeBlock && it.language == "kotlin" && it.code == "val sets = 4" })

        val formatted = AiMarkdownParser.formatInlineAnnotated(
            raw = "**Bench Press** — *8 reps* with `core braced`",
            codeColor = Color.Cyan,
            codeBg = Color.DarkGray
        )
        assertEquals("Bench Press — 8 reps with core braced", formatted.text)
        assertFalse(formatted.text.contains("*"))
        assertFalse(formatted.text.contains("`"))
    }

    @Test
    fun `secret developer login validation accepts exact owner email and studio password only`() {
        assertTrue(
            com.example.services.GymAuthManager.verifyDeveloperLoginCredentials(
                email = "ahaan.pc.in@gmail.com",
                studioPassword = AppConfig.DEVELOPER_STUDIO_PIN
            )
        )
        assertTrue(
            com.example.services.GymAuthManager.verifyDeveloperLoginCredentials(
                email = " Ahaan.PC.In@Gmail.com ",
                studioPassword = " ${AppConfig.DEVELOPER_STUDIO_PIN} "
            )
        )
        assertFalse(
            com.example.services.GymAuthManager.verifyDeveloperLoginCredentials(
                email = "other.member@gmail.com",
                studioPassword = AppConfig.DEVELOPER_STUDIO_PIN
            )
        )
        assertFalse(
            com.example.services.GymAuthManager.verifyDeveloperLoginCredentials(
                email = "ahaan.pc.in@gmail.com",
                studioPassword = "wrong_password"
            )
        )
        assertFalse(
            com.example.services.GymAuthManager.verifyDeveloperLoginCredentials(
                email = "",
                studioPassword = ""
            )
        )
    }

    @Test
    fun `network capability evaluator distinguishes validated unvalidated usable captive portal and disconnected`() {
        assertEquals(
            com.example.utils.NetworkAssessment.VALIDATED_ONLINE,
            com.example.utils.NetworkConnectivityHelper.evaluateCapabilities(
                com.example.utils.CapabilitySnapshot(
                    hasInternet = true,
                    isValidated = true,
                    isNotSuspended = true,
                    isCaptivePortal = false,
                    hasUsableTransport = true
                )
            )
        )
        assertEquals(
            com.example.utils.NetworkAssessment.UNVALIDATED_USABLE,
            com.example.utils.NetworkConnectivityHelper.evaluateCapabilities(
                com.example.utils.CapabilitySnapshot(
                    hasInternet = true,
                    isValidated = false,
                    isNotSuspended = true,
                    isCaptivePortal = false,
                    hasUsableTransport = true
                )
            )
        )
        assertEquals(
            com.example.utils.NetworkAssessment.DISCONNECTED,
            com.example.utils.NetworkConnectivityHelper.evaluateCapabilities(
                com.example.utils.CapabilitySnapshot(
                    hasInternet = true,
                    isValidated = false,
                    isNotSuspended = true,
                    isCaptivePortal = true,
                    hasUsableTransport = true
                )
            )
        )
        assertEquals(
            com.example.utils.NetworkAssessment.DISCONNECTED,
            com.example.utils.NetworkConnectivityHelper.evaluateCapabilities(
                com.example.utils.CapabilitySnapshot(
                    hasInternet = true,
                    isValidated = true,
                    isNotSuspended = false,
                    isCaptivePortal = false,
                    hasUsableTransport = true
                )
            )
        )
        assertEquals(
            com.example.utils.NetworkAssessment.DISCONNECTED,
            com.example.utils.NetworkConnectivityHelper.evaluateCapabilities(null)
        )
    }

    @Test
    fun `feature intro config roundtrips highlights target screen and clears on factory normal reset`() {
        val intro = FeatureIntroConfig(
            enabled = true,
            campaignId = "intro_ai_v2",
            badgeLabel = "NEW",
            title = "Meet Redesigned Ask AI & Chats",
            subtitle = "Faster coaching and top member story rings.",
            highlights = listOf(
                "GPT 6.3 toggle right inside composer",
                "Top story rings & Club Lounge bar",
                "Cleaner direct chats",
                "Extra 4th highlight trimmed"
            ),
            ctaLabel = "Explore Now",
            targetScreen = FeatureIntroTarget.AI.id,
            accentHex = "#10B981",
            showNavBadge = true
        )

        assertTrue(intro.isReadyToShow())
        assertEquals(3, intro.resolvedHighlights().size)
        assertEquals(FeatureIntroTarget.AI, intro.resolvedTarget())
        assertEquals(AppRoutes.ROUTE_CREATOR_AI, intro.resolvedTarget().route)
        assertEquals(AppRoutes.ROUTE_MEMBER_CHAT, intro.resolvedTarget().bottomTabRoute)

        val remote = RemoteControlConfig(
            featureIntro = intro,
            developerPasswordlessWhenVerified = false
        )
        val parsed = RemoteControlConfig.fromMap(remote.toFirestoreMap("ahaan.pc.in@gmail.com"))
        assertTrue(parsed.featureIntro.enabled)
        assertEquals("intro_ai_v2", parsed.featureIntro.campaignId)
        assertEquals("NEW", parsed.featureIntro.badgeLabel)
        assertEquals("Meet Redesigned Ask AI & Chats", parsed.featureIntro.title)
        assertEquals(3, parsed.featureIntro.resolvedHighlights().size)
        assertEquals(FeatureIntroTarget.AI, parsed.featureIntro.resolvedTarget())
        assertEquals("#10B981", parsed.featureIntro.accentHex)
        assertTrue(parsed.featureIntro.showNavBadge)
        assertFalse(parsed.developerPasswordlessWhenVerified)

        val clean = RemoteControlConfig.factoryNormalDefaults()
        assertFalse(clean.featureIntro.enabled)
        assertFalse(clean.featureIntro.isReadyToShow())
        assertTrue(clean.developerPasswordlessWhenVerified)
    }

    @Test
    fun `verified owner gmail bypasses studio pin only when verified and enabled`() {
        assertTrue(
            DeveloperControlStore.canOpenStudioWithoutPin(
                email = "ahaan.pc.in@gmail.com",
                isEmailVerified = true,
                passwordlessEnabled = true
            )
        )
        assertTrue(
            DeveloperControlStore.canOpenStudioWithoutPin(
                email = " Ahaan.PC.In@Gmail.com ",
                isEmailVerified = true,
                passwordlessEnabled = true
            )
        )
        assertFalse(
            DeveloperControlStore.canOpenStudioWithoutPin(
                email = "ahaan.pc.in@gmail.com",
                isEmailVerified = false,
                passwordlessEnabled = true
            )
        )
        assertFalse(
            DeveloperControlStore.canOpenStudioWithoutPin(
                email = "ahaan.pc.in@gmail.com",
                isEmailVerified = true,
                passwordlessEnabled = false
            )
        )
        assertFalse(
            DeveloperControlStore.canOpenStudioWithoutPin(
                email = "member@gmail.com",
                isEmailVerified = true,
                passwordlessEnabled = true
            )
        )
        assertFalse(
            DeveloperControlStore.canOpenStudioWithoutPin(
                email = null,
                isEmailVerified = true,
                passwordlessEnabled = true
            )
        )
    }

    @Test
    fun `popup and two part upgrade configs roundtrip full studio controls and trigger cause copy`() {
        val customPopup = SinglePopupConfig(
            id = "promo_spring",
            enabled = true,
            showHeaderRow = false,
            eyebrowLabel = "LIMITED PASS",
            title = "Spring Pass",
            message = "Save 20% this week.",
            primaryButtonLabel = "Claim Offer",
            primaryButtonUrl = "https://example.com/offer",
            dismissButtonLabel = "Not Now",
            whatsAppPrefillMessage = "Hi, I want the Spring Pass!",
            dismissOnOutsideTap = true,
            delaySeconds = 4,
            closeUnlockSeconds = 2,
            cooldownHours = 12,
            maxImpressions = 25
        )
        val pro = ProUpgradeConfig(
            enabled = true,
            twoPartModeEnabled = true,
            stageOneAutoAdvanceSeconds = 3,
            stageOneBadgeLabel = "LIMIT REACHED",
            stageOneButtonLabel = "Continue to Pro",
            stageOneDismissLabel = "Later",
            stageOneFallbackTitle = "Pro Needed",
            stageOneFallbackMessage = "Opening plans shortly.",
            paymentSectionTitle = "Pay Instantly",
            maybeLaterLabel = "Close",
            dismissOnOutsideTap = false,
            triggerCustomTitles = mapOf(
                ProRestrictionTrigger.AI_DAILY_LIMIT.key to "Daily AI Messages Used Up"
            ),
            triggerCustomMessages = mapOf(
                ProRestrictionTrigger.AI_DAILY_LIMIT.key to "You reached 15/15 prompts today. Pro unlocks unlimited AI."
            ),
            paymentProofAccentHex = "#3B82F6",
            paymentProofSecondaryLabel = "Chat Admin",
            paymentProofDismissLabel = "Skip",
            paymentProofProPrefill = "Here is my Pro receipt.",
            paymentProofDonatePrefill = "Here is my Donate receipt."
        )

        val cfg = RemoteControlConfig(
            customPopups = listOf(customPopup),
            proConfig = pro
        )
        val reparsed = RemoteControlConfig.fromMap(cfg.toFirestoreMap("ahaan.pc.in@gmail.com"))

        val reparsedPopup = reparsed.findPopupById("promo_spring")!!
        assertFalse(reparsedPopup.showHeaderRow)
        assertEquals("LIMITED PASS", reparsedPopup.eyebrowLabel)
        assertEquals("Not Now", reparsedPopup.dismissButtonLabel)
        assertEquals("Hi, I want the Spring Pass!", reparsedPopup.whatsAppPrefillMessage)
        assertTrue(reparsedPopup.dismissOnOutsideTap)

        val reparsedPro = reparsed.proConfig
        assertTrue(reparsedPro.twoPartModeEnabled)
        assertEquals(3, reparsedPro.stageOneAutoAdvanceSeconds)
        assertEquals("LIMIT REACHED", reparsedPro.stageOneBadgeLabel)
        assertEquals("Continue to Pro", reparsedPro.stageOneButtonLabel)
        assertEquals("Pay Instantly", reparsedPro.paymentSectionTitle)
        assertFalse(reparsedPro.dismissOnOutsideTap)
        assertEquals(
            "Daily AI Messages Used Up",
            reparsedPro.resolvedTriggerTitle(ProRestrictionTrigger.AI_DAILY_LIMIT)
        )
        assertEquals(
            "You reached 15/15 prompts today. Pro unlocks unlimited AI.",
            reparsedPro.resolvedTriggerMessage(ProRestrictionTrigger.AI_DAILY_LIMIT)
        )
        assertEquals(
            ProRestrictionTrigger.CHAT_READ_ONLY.defaultReasonTitle,
            reparsedPro.resolvedTriggerTitle(ProRestrictionTrigger.CHAT_READ_ONLY)
        )
        assertEquals("#3B82F6", reparsedPro.paymentProofAccentHex)
        assertEquals("Chat Admin", reparsedPro.paymentProofSecondaryLabel)
        assertEquals("Skip", reparsedPro.paymentProofDismissLabel)
    }

    @Test
    fun `ai 7 step fallback chain prioritizes active switcher and optimizes prompt tokens`() {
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

        // Verify roundtrip of new Gemini & Token Optimization Dev Studio fields
        val roundTripped = RemoteControlConfig.fromMap(cfg.toFirestoreMap("ahaan.pc.in@gmail.com"))
        assertEquals("AIza_test_default", roundTripped.geminiApiKeyOverride)
        assertEquals("gemini-2.5-flash", roundTripped.geminiModel)
        assertEquals(12, roundTripped.dailyAiMessageLimit)
        assertEquals(5, roundTripped.aiRateLimitSeconds)
        assertEquals(400, roundTripped.aiMaxReplyTokens)
        assertEquals(2000, roundTripped.aiMaxPromptChars)
        assertEquals(2, roundTripped.aiHistoryMessagesLimit)

        // Verify exact 7-step fallback chain
        val defaultChain = AiProviderConfig.buildSevenStepFallbackChain(cfg, AiProvider.GPT_6_3)
        assertEquals(7, defaultChain.size)
        assertEquals(
            listOf(
                "openai/gpt-oss-20b",
                "openai/gpt-oss-120b",
                "qwen/qwen3.8-27b",
                "gemini-2.5-flash",
                "gemini-2.5-flash-lite",
                "meta-llama/llama-3.3-70b-instruct:free",
                "openrouter/free"
            ),
            defaultChain.map { it.model }
        )

        val geminiChain = AiProviderConfig.buildSevenStepFallbackChain(cfg, AiProvider.GEMINI_4)
        assertEquals("gemini-2.5-flash", geminiChain.first().model)
        assertEquals(7, geminiChain.size)

        // Verify token optimization helpers
        val longPrompt = "x".repeat(2500)
        assertEquals(2000, AiRepository.truncatePrompt(longPrompt, 2000).length)
        val history = (1..6).map { AiChatMessage(isUser = it % 2 == 1, text = "msg $it") }
        val sliced = AiRepository.selectRecentHistory(history, 2)
        assertEquals(listOf("msg 5", "msg 6"), sliced.map { it.text })
    }

    @Test
    fun `api security kill switches mask hints strip disabled keys and round trip cert lock`() {
        val cfg = RemoteControlConfig(
            groqApiKeyOverride = "gsk_secret_12345678",
            geminiApiKeyOverride = "AIzaSecretKey9876",
            openRouterApiKeyOverride = "sk_or_secret_abcd",
            groqKeyDisabled = true,
            geminiKeyDisabled = false,
            openRouterKeyDisabled = true,
            trustedAppCertSha256 = "AB:CD:EF:01",
            blockAiOnTamperedSignature = true
        )
        val roundTripped = RemoteControlConfig.fromMap(cfg.toFirestoreMap("ahaan.pc.in@gmail.com"))
        assertTrue(roundTripped.groqKeyDisabled)
        assertFalse(roundTripped.geminiKeyDisabled)
        assertTrue(roundTripped.openRouterKeyDisabled)
        assertEquals("abcdef01", ApiSecurityGuard.normalizeSha256(roundTripped.trustedAppCertSha256))
        assertTrue(roundTripped.blockAiOnTamperedSignature)

        val chain = AiProviderConfig.buildSevenStepFallbackChain(cfg, AiProvider.GPT_6_3)
        // Groq steps (0..2) and OpenRouter steps (5..6) are revoked/nulled; Gemini steps (3..4) retain override key
        val groqSteps = chain.filter { it.id.startsWith("groq") }
        val geminiSteps = chain.filter { it.id.startsWith("gemini") }
        val openRouterSteps = chain.filter { it.id.startsWith("openrouter") }
        assertTrue(groqSteps.all { it.apiKey == null })
        assertTrue(geminiSteps.all { it.apiKey == "AIzaSecretKey9876" })
        assertTrue(openRouterSteps.all { it.apiKey == null })

        // Verify withProviderKeyRevoked clears compromised override & marks provider disabled
        val revokedGemini = cfg.withProviderKeyRevoked("GEMINI", disabled = true)
        assertTrue(revokedGemini.isProviderKeyDisabled("GEMINI"))
        assertEquals("", revokedGemini.geminiApiKeyOverride)

        // Verify raw keys never leak through obfuscateKeyHint
        assertEquals("••••5678", ApiSecurityGuard.obfuscateKeyHint("gsk_secret_12345678"))
        assertEquals("none", ApiSecurityGuard.obfuscateKeyHint("   "))
        assertEquals("GROQ", ApiSecurityGuard.mapStepIdToProviderId("groq_primary_oss20b"))
        assertEquals("GEMINI", ApiSecurityGuard.mapStepIdToProviderId("gemini_flash_lite"))
        assertEquals("OPENROUTER", ApiSecurityGuard.mapStepIdToProviderId("openrouter_auto_free"))
    }

    @Test
    fun `on-device speech sanitizer strips markdown and chunks long replies cleanly`() {
        val raw = """
            ### Today's Plan
            - Do **3 sets** of *bench press* (`8-10` reps).
            Check [Form Guide](https://example.com/guide) for posture!
            ```kotlin
            println("skip")
            ```
        """.trimIndent()
        val sanitized = sanitizeMarkdownForSpeech(raw)
        assertFalse(sanitized.contains("**"))
        assertFalse(sanitized.contains("###"))
        assertFalse(sanitized.contains("https://"))
        assertTrue(sanitized.contains("3 sets"))
        assertTrue(sanitized.contains("Form Guide"))
        assertTrue(sanitized.contains("Code snippet."))

        val longSpeech = "First warm up your shoulders cleanly. " +
            "Then perform controlled incline presses with steady breathing. ".repeat(6)
        val chunks = splitIntoSpeechChunks(longSpeech, maxChunkChars = 140)
        assertTrue(chunks.size >= 2)
        assertTrue(chunks.all { it.length <= 140 })
    }

    @Test
    fun `expanded badge catalog evaluates 12 milestones and story viewer write map preserves schema`() {
        assertEquals(12, GamificationEngine.BadgeCatalog.size)
        val badges = GamificationEngine.evaluateBadges(
            input = BadgeEvaluationInput(
                currentStreakDays = 4,
                longestStreakDays = 7,
                totalAttendanceCount = 12,
                weeklyCheckIns = 4,
                proteinGoalMetToday = true,
                proteinHitDaysThisWeek = 5,
                waterGoalMetToday = true,
                hydrationHitDaysThisWeek = 3,
                activeStoriesPostedCount = 1
            ),
            persistedUnlockedDates = emptyMap()
        )
        assertEquals(12, badges.size)
        val unlockedKeys = badges.filter { it.isUnlocked }.map { it.definition.key }.toSet()
        assertTrue("streak_3" in unlockedKeys)
        assertTrue("weekly_hustle" in unlockedKeys)
        assertTrue("protein_master" in unlockedKeys)
        assertTrue("club_regular" in unlockedKeys)
        assertFalse("iron_veteran_30" in unlockedKeys)

        val viewerDoc = ClubStoryViewerDoc(
            viewerUid = "viewer_99",
            storyId = "story_1",
            storyAuthorUid = "author_1",
            viewerName = "Jordan Vance",
            viewerAvatarData = "https://example.com/a.jpg"
        )
        val map = viewerDoc.toWriteMap()
        assertEquals("viewer_99", map["viewerUid"])
        assertEquals("story_1", map["storyId"])
        assertEquals("author_1", map["storyAuthorUid"])
        assertEquals("Jordan Vance", map["viewerName"])
        assertEquals("https://example.com/a.jpg", map["viewerAvatarData"])
        assertTrue(map.containsKey("viewedAt"))
        assertFalse(map.containsKey("id"))

        val storyUi = RankedClubStoryUi(
            storyId = "story_1",
            authorUid = "author_1",
            authorName = "Author",
            authorAvatarData = null,
            authorStreakDays = 5,
            caption = "Leg day",
            isMine = true,
            createdAtMillis = 1000L,
            expiresAtMillis = 9000L,
            likeCount = 1,
            isLikedByMe = false,
            isAuthorSubscribed = false,
            engagementScore = 10.0,
            viewers = listOf(StoryViewerUi(viewerUid = "viewer_99", viewerName = "Jordan Vance", viewerAvatarData = null, viewedAtMillis = 2000L))
        )
        assertEquals(1, storyUi.viewers.size)
        assertEquals("Jordan Vance", storyUi.viewers.first().viewerName)
    }
}


