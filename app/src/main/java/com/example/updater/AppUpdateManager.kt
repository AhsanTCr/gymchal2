package com.example.updater

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.config.AppConfig
import com.example.utils.GitHubReleaseChecker
import com.example.utils.GitHubReleaseFetchResult
import com.example.utils.GitHubReleaseResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

enum class AppUpdateStage {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    FAILED
}

data class AppUpdateManagerState(
    val stage: AppUpdateStage = AppUpdateStage.IDLE,
    val installedVersion: String = AppConfig.INSTALLED_VERSION,
    val installedVersionCode: Long = AppConfig.INSTALLED_BUILD_NUMBER.toLong(),
    val githubRepo: String = AppConfig.DEFAULT_GITHUB_REPO,
    val release: GitHubReleaseResult? = null,
    val storefrontUrl: String = AppConfig.PLAYSTORE_UPDATE_URL,
    val isInAppStorefrontOpen: Boolean = false,
    val forceUpdateEnabled: Boolean = true,
    val minRequiredVersion: String = "",
    val forceUpdateMessage: String = "A newer GymChal build is required to continue.",
    val updatesFeatureEnabled: Boolean = true,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val cachedApkPath: String? = null,
    val cachedApkVersion: String? = null,
    val cachedApkSizeBytes: Long = 0L,
    val awaitingUnknownSourcesPermission: Boolean = false,
    val isSimulatedUpdate: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val bannerDismissed: Boolean = false,
    val dialogDismissedForTag: String? = null,
    val hasCheckedLaunch: Boolean = false,
    val lastCheckWasManual: Boolean = false,
    val showManualFeedback: Boolean = false
) {
    val releaseKey: String?
        get() = release?.let { it.tagName.ifBlank { it.version } }

    val hasNewerRelease: Boolean
        get() {
            val rel = release
            val newerThanRelease = rel != null &&
                GitHubReleaseChecker.isNewerVersion(rel.version, installedVersion)
            val belowRemoteMinimum = minRequiredVersion.isNotBlank() &&
                GitHubReleaseChecker.isNewerVersion(minRequiredVersion, installedVersion)
            return newerThanRelease || belowRemoteMinimum
        }

    val isApkCachedForCurrentRelease: Boolean
        get() {
            val path = cachedApkPath ?: return false
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return false
            val relVersion = release?.version
            if (relVersion.isNullOrBlank()) return true
            return cachedApkVersion == relVersion
        }

    val isBlockingForceUpdate: Boolean
        get() = updatesFeatureEnabled &&
            forceUpdateEnabled &&
            hasNewerRelease

    val canDownloadApkDirectly: Boolean
        get() {
            val url = release?.downloadUrl.orEmpty()
            return url.substringBefore('?').endsWith(".apk", ignoreCase = true)
        }

    val releasePageUrl: String
        get() = release?.releasePageUrl?.takeIf { it.isNotBlank() }
            ?: storefrontUrl.takeIf { it.isNotBlank() }
            ?: AppConfig.PLAYSTORE_UPDATE_URL

    val shouldShowAutoUpdateDialog: Boolean
        get() {
            if (!updatesFeatureEnabled) return false
            if (!hasNewerRelease) return false
            if (isBlockingForceUpdate) return true
            val key = releaseKey ?: minRequiredVersion.ifBlank { return false }
            if (dialogDismissedForTag == key) return false
            return stage == AppUpdateStage.UPDATE_AVAILABLE ||
                stage == AppUpdateStage.DOWNLOADING ||
                stage == AppUpdateStage.READY_TO_INSTALL ||
                stage == AppUpdateStage.FAILED
        }
}

/**
 * Checks GitHub Releases for newer GymChal APKs, downloads them directly inside the app
 * with progress + SHA-256 verification into persistent app storage (`filesDir/updates/`),
 * caches downloaded APKs so subsequent launches immediately display "Install", and launches
 * Android's standard PackageInstaller UI via FileProvider.
 */
object AppUpdateManager {

    private const val PREFS_NAME = "gymchal_apk_updater_cache_v1"
    private const val KEY_CACHED_PATH = "cached_apk_path"
    private const val KEY_CACHED_VERSION = "cached_apk_version"
    private const val KEY_CACHED_TAG = "cached_apk_tag"
    private const val KEY_CACHED_SIZE = "cached_apk_size"
    private const val UPDATES_SUBDIR = "updates"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AppUpdateManagerState())
    val state: StateFlow<AppUpdateManagerState> = _state.asStateFlow()

    @Volatile
    private var checkJob: Job? = null

    @Volatile
    private var downloadJob: Job? = null

    fun checkForUpdatesOnLaunch(context: Context) {
        val appContext = context.applicationContext
        reconcileCachedApkOnDisk(appContext)
        if (_state.value.hasCheckedLaunch) return
        checkForUpdates(context = appContext, force = false)
    }

    fun syncRemoteSettings(
        forceUpdateEnabled: Boolean,
        minRequiredVersion: String,
        forceMessage: String,
        updatesFeatureEnabled: Boolean
    ) {
        _state.update { current ->
            val cleanMin = minRequiredVersion.trim()
            val syntheticRelease = if (current.release == null &&
                cleanMin.isNotBlank() &&
                GitHubReleaseChecker.isNewerVersion(cleanMin, current.installedVersion)
            ) {
                GitHubReleaseResult(
                    tagName = "v$cleanMin",
                    version = cleanMin,
                    releaseName = "GymChal v$cleanMin",
                    releaseDate = "Required Update",
                    downloadUrl = "https://github.com/${current.githubRepo}/releases/latest",
                    releasePageUrl = "https://github.com/${current.githubRepo}/releases/latest",
                    highlights = listOf(forceMessage.ifBlank { "Mandatory update required." })
                )
            } else {
                current.release
            }

            val nextStage = if (current.stage == AppUpdateStage.UP_TO_DATE &&
                cleanMin.isNotBlank() &&
                GitHubReleaseChecker.isNewerVersion(cleanMin, current.installedVersion)
            ) {
                if (current.isApkCachedForCurrentRelease) AppUpdateStage.READY_TO_INSTALL
                else AppUpdateStage.UPDATE_AVAILABLE
            } else {
                current.stage
            }

            current.copy(
                forceUpdateEnabled = forceUpdateEnabled,
                minRequiredVersion = cleanMin,
                forceUpdateMessage = forceMessage.ifBlank { current.forceUpdateMessage },
                updatesFeatureEnabled = updatesFeatureEnabled,
                release = syntheticRelease,
                stage = nextStage,
                dialogDismissedForTag = if (forceUpdateEnabled) null else current.dialogDismissedForTag
            )
        }
    }

    fun onAppResumed(context: Context) {
        val appContext = context.applicationContext
        val current = _state.value
        if (current.awaitingUnknownSourcesPermission &&
            current.isApkCachedForCurrentRelease &&
            canInstallPackages(appContext)
        ) {
            _state.update { it.copy(awaitingUnknownSourcesPermission = false, errorMessage = null) }
            launchExternalApkInstaller(appContext)
        }
    }

    fun openUpdateDialog() {
        _state.update { it.copy(dialogDismissedForTag = null, errorMessage = null) }
    }

    fun openInAppStorefront() {
        _state.update { state ->
            state.copy(
                isInAppStorefrontOpen = true,
                dialogDismissedForTag = if (state.isBlockingForceUpdate) state.dialogDismissedForTag
                else state.releaseKey ?: state.dialogDismissedForTag,
                errorMessage = null
            )
        }
    }

    fun closeInAppStorefront() {
        _state.update { it.copy(isInAppStorefrontOpen = false) }
    }

    fun checkForUpdates(context: Context, force: Boolean = true) {
        if (!force && _state.value.hasCheckedLaunch) return
        if (checkJob?.isActive == true) return
        if (_state.value.stage == AppUpdateStage.DOWNLOADING) return

        val appContext = context.applicationContext
        val installedVer = readInstalledVersionName(appContext)
        val installedCode = readInstalledVersionCode(appContext)
        reconcileCachedApkOnDisk(appContext, installedVer)

        checkJob = scope.launch {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.CHECKING,
                    installedVersion = installedVer,
                    installedVersionCode = installedCode,
                    githubRepo = AppConfig.DEFAULT_GITHUB_REPO,
                    storefrontUrl = AppConfig.PLAYSTORE_UPDATE_URL,
                    errorMessage = null,
                    statusMessage = if (force) "Checking ${AppConfig.DEFAULT_GITHUB_REPO} releases..." else null,
                    hasCheckedLaunch = true,
                    lastCheckWasManual = force,
                    showManualFeedback = force
                )
            }

            when (val result = GitHubReleaseChecker.fetchLatestReleaseDetailed(AppConfig.DEFAULT_GITHUB_REPO)) {
                is GitHubReleaseFetchResult.Failure -> {
                    val cachedFile = findValidCachedApkForVersion(
                        context = appContext,
                        targetVersion = _state.value.minRequiredVersion.takeIf { it.isNotBlank() }
                    )
                    _state.update {
                        val fallbackStage = if (it.hasNewerRelease && cachedFile != null) {
                            AppUpdateStage.READY_TO_INSTALL
                        } else if (it.hasNewerRelease) {
                            AppUpdateStage.UPDATE_AVAILABLE
                        } else {
                            AppUpdateStage.FAILED
                        }
                        it.copy(
                            stage = fallbackStage,
                            statusMessage = null,
                            errorMessage = if (force) result.message else null,
                            showManualFeedback = force
                        )
                    }
                }

                is GitHubReleaseFetchResult.Success -> {
                    val release = result.release
                    val isNewerRelease = GitHubReleaseChecker.isNewerVersion(release.version, installedVer)
                    val belowMin = _state.value.minRequiredVersion.isNotBlank() &&
                        GitHubReleaseChecker.isNewerVersion(_state.value.minRequiredVersion, installedVer)

                    if (!isNewerRelease && !belowMin) {
                        // Clean up obsolete cached APKs that are <= installed version
                        cleanStaleCachedApks(appContext, installedVer)
                        _state.update {
                            it.copy(
                                stage = AppUpdateStage.UP_TO_DATE,
                                release = release,
                                isSimulatedUpdate = false,
                                statusMessage = if (force) "You are on the latest GymChal release (v$installedVer)." else null,
                                errorMessage = null,
                                showManualFeedback = force
                            )
                        }
                    } else {
                        val cachedFile = findValidCachedApkForVersion(
                            context = appContext,
                            targetVersion = release.version,
                            expectedTag = release.tagName,
                            expectedSize = release.apkSizeBytes
                        )
                        val stage = if (cachedFile != null) {
                            AppUpdateStage.READY_TO_INSTALL
                        } else {
                            AppUpdateStage.UPDATE_AVAILABLE
                        }
                        _state.update {
                            it.copy(
                                stage = stage,
                                release = release,
                                isSimulatedUpdate = false,
                                cachedApkPath = cachedFile?.absolutePath ?: it.cachedApkPath,
                                cachedApkVersion = if (cachedFile != null) release.version else it.cachedApkVersion,
                                cachedApkSizeBytes = cachedFile?.length() ?: it.cachedApkSizeBytes,
                                bannerDismissed = false,
                                dialogDismissedForTag = if (force || it.forceUpdateEnabled) null else it.dialogDismissedForTag,
                                statusMessage = if (cachedFile != null) {
                                    "GymChal v${release.version} is downloaded and ready to install."
                                } else {
                                    "GymChal v${release.version} is available."
                                },
                                errorMessage = null,
                                showManualFeedback = force
                            )
                        }
                    }
                }
            }
        }
    }

    fun startInAppApkDownload(context: Context) {
        if (downloadJob?.isActive == true) return
        val appContext = context.applicationContext
        val current = _state.value
        val release = current.release

        // If already cached on disk, skip download and install right away
        if (current.isApkCachedForCurrentRelease) {
            _state.update { it.copy(stage = AppUpdateStage.READY_TO_INSTALL, errorMessage = null) }
            launchExternalApkInstaller(appContext)
            return
        }

        if (current.isSimulatedUpdate) {
            _state.update {
                it.copy(
                    errorMessage = "Simulated update preview mode is active. Use GitHub release or clear simulation in Developer Studio."
                )
            }
            return
        }

        val apkUrl = release?.downloadUrl?.takeIf {
            it.substringBefore('?').endsWith(".apk", ignoreCase = true)
        }
        if (apkUrl.isNullOrBlank()) {
            _state.update {
                it.copy(
                    errorMessage = "Direct APK asset not attached to v${release?.version ?: "latest"}. Opening release page instead."
                )
            }
            openReleaseInBrowser(appContext)
            return
        }

        downloadJob = scope.launch {
            val updatesDir = File(appContext.filesDir, UPDATES_SUBDIR).apply { mkdirs() }
            val safeVer = release.version.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val finalFile = File(updatesDir, "gymchal-v$safeVer.apk")
            val tempFile = File(updatesDir, "gymchal-v$safeVer.apk.part")

            _state.update {
                it.copy(
                    stage = AppUpdateStage.DOWNLOADING,
                    downloadProgress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                    errorMessage = null,
                    statusMessage = "Downloading GymChal v${release.version}..."
                )
            }

            try {
                downloadFileWithProgress(
                    endpoint = apkUrl,
                    destination = tempFile,
                    fallbackTotalBytes = release.apkSizeBytes
                ) { downloaded, total ->
                    val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    _state.update { state ->
                        state.copy(
                            downloadProgress = frac,
                            downloadedBytes = downloaded,
                            totalBytes = total
                        )
                    }
                }

                // Verify SHA-256 checksum if the release metadata provided one
                val expectedSha = release.sha256Digest?.lowercase()?.takeIf { it.length == 64 }
                if (expectedSha != null) {
                    val actualSha = computeSha256(tempFile)
                    if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                        tempFile.delete()
                        _state.update {
                            it.copy(
                                stage = AppUpdateStage.FAILED,
                                errorMessage = "Downloaded APK failed SHA-256 verification. Tap Retry to download cleanly."
                            )
                        }
                        return@launch
                    }
                }

                // Verify APK archive parses cleanly
                if (!isApkArchiveValid(appContext, tempFile)) {
                    tempFile.delete()
                    _state.update {
                        it.copy(
                            stage = AppUpdateStage.FAILED,
                            errorMessage = "Downloaded package appears incomplete. Please tap Retry."
                        )
                    }
                    return@launch
                }

                // Replace older cached APKs cleanly
                updatesDir.listFiles()?.forEach { existing ->
                    if (existing.absolutePath != tempFile.absolutePath && existing.absolutePath != finalFile.absolutePath) {
                        existing.delete()
                    }
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }

                saveCachedApkMetadata(
                    context = appContext,
                    path = finalFile.absolutePath,
                    version = release.version,
                    tag = release.tagName,
                    sizeBytes = finalFile.length()
                )

                _state.update {
                    it.copy(
                        stage = AppUpdateStage.READY_TO_INSTALL,
                        downloadProgress = 1f,
                        downloadedBytes = finalFile.length(),
                        totalBytes = finalFile.length(),
                        cachedApkPath = finalFile.absolutePath,
                        cachedApkVersion = release.version,
                        cachedApkSizeBytes = finalFile.length(),
                        statusMessage = "GymChal v${release.version} downloaded. Ready to install!",
                        errorMessage = null
                    )
                }

                // Launch external system package installer immediately after download completes
                launchExternalApkInstaller(appContext)
            } catch (e: CancellationException) {
                tempFile.delete()
                throw e
            } catch (e: Exception) {
                tempFile.delete()
                _state.update {
                    it.copy(
                        stage = AppUpdateStage.FAILED,
                        errorMessage = e.localizedMessage?.takeIf { m -> m.isNotBlank() }
                            ?: "Download interrupted. Check your connection and retry."
                    )
                }
            }
        }
    }

    fun launchExternalApkInstaller(context: Context): Boolean {
        val appContext = context.applicationContext
        val path = _state.value.cachedApkPath
        val apkFile = path?.let(::File)
        if (apkFile == null || !apkFile.exists() || apkFile.length() <= 0L) {
            _state.update {
                it.copy(
                    stage = AppUpdateStage.UPDATE_AVAILABLE,
                    cachedApkPath = null,
                    cachedApkVersion = null,
                    errorMessage = "Cached APK is missing. Tap Download Update to fetch it again."
                )
            }
            return false
        }

        if (!canInstallPackages(appContext)) {
            _state.update {
                it.copy(
                    awaitingUnknownSourcesPermission = true,
                    errorMessage = "Allow \"Install unknown apps\" for GymChal in Settings, then return to complete installation."
                )
            }
            return openUnknownSourcesSettings(context)
        }

        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            _state.update { it.copy(awaitingUnknownSourcesPermission = false, errorMessage = null) }
            true
        }.getOrElse { err ->
            _state.update {
                it.copy(
                    errorMessage = "Could not open Android installer: ${err.localizedMessage ?: "Unknown error"}"
                )
            }
            false
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(true)
        } else {
            true
        }
    }

    private fun openUnknownSourcesSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun clearCachedApks(context: Context) {
        val appContext = context.applicationContext
        val updatesDir = File(appContext.filesDir, UPDATES_SUBDIR)
        updatesDir.listFiles()?.forEach { it.delete() }
        prefs(appContext).edit().clear().apply()
        _state.update { current ->
            val nextStage = if (current.hasNewerRelease) AppUpdateStage.UPDATE_AVAILABLE else current.stage
            current.copy(
                stage = nextStage,
                cachedApkPath = null,
                cachedApkVersion = null,
                cachedApkSizeBytes = 0L,
                downloadProgress = 0f,
                downloadedBytes = 0L,
                statusMessage = "Cleared cached update APKs.",
                errorMessage = null
            )
        }
    }

    fun setSimulatedUpdate(enabled: Boolean, simulatedVersion: String = "9.9.9") {
        if (!enabled) {
            _state.update { current ->
                current.copy(
                    isSimulatedUpdate = false,
                    release = if (current.isSimulatedUpdate) null else current.release,
                    stage = AppUpdateStage.UP_TO_DATE,
                    errorMessage = null,
                    statusMessage = "Simulated update cleared."
                )
            }
            return
        }
        val cleanVer = simulatedVersion.trim().ifBlank { "9.9.9" }
        _state.update { current ->
            current.copy(
                isSimulatedUpdate = true,
                stage = AppUpdateStage.UPDATE_AVAILABLE,
                dialogDismissedForTag = null,
                bannerDismissed = false,
                errorMessage = null,
                release = GitHubReleaseResult(
                    tagName = "v$cleanVer",
                    version = cleanVer,
                    releaseName = "GymChal v$cleanVer (Preview)",
                    releaseDate = "Simulated",
                    downloadUrl = "https://github.com/${current.githubRepo}/releases/latest",
                    apkAssetName = "gymchal-v$cleanVer-release.apk",
                    apkSizeBytes = 24_500_000L,
                    releasePageUrl = "https://github.com/${current.githubRepo}/releases/latest",
                    highlights = listOf(
                        "Blocking forced update preview",
                        "In-app APK downloader + persistent cache",
                        "Verified PackageInstaller handoff"
                    )
                )
            )
        }
    }

    fun clearManualFeedback() {
        _state.update { state ->
            state.copy(
                showManualFeedback = false,
                statusMessage = if (state.hasNewerRelease) state.statusMessage else null,
                errorMessage = null
            )
        }
    }

    fun openStorefrontInBrowser(
        context: Context,
        targetUrl: String = _state.value.storefrontUrl
    ): Boolean {
        val safeUrl = targetUrl.trim().takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        } ?: AppConfig.PLAYSTORE_UPDATE_URL
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            _state.update { state ->
                state.copy(errorMessage = "No browser app found to open $safeUrl.")
            }
            false
        }
    }

    fun openReleaseInBrowser(context: Context): Boolean =
        openStorefrontInBrowser(context, _state.value.releasePageUrl)

    fun dismissHomeBanner() {
        _state.update { it.copy(bannerDismissed = true) }
    }

    fun dismissAutoUpdateDialog() {
        _state.update { state ->
            if (state.isBlockingForceUpdate) state
            else state.copy(dialogDismissedForTag = state.releaseKey ?: state.dialogDismissedForTag)
        }
    }

    private fun reconcileCachedApkOnDisk(
        context: Context,
        installedVer: String = readInstalledVersionName(context)
    ) {
        val p = prefs(context)
        val path = p.getString(KEY_CACHED_PATH, null) ?: return
        val version = p.getString(KEY_CACHED_VERSION, null) ?: return
        val size = p.getLong(KEY_CACHED_SIZE, 0L)
        val file = File(path)
        if (!file.exists() || file.length() <= 0L || (size > 0L && file.length() != size)) {
            p.edit().clear().apply()
            return
        }
        if (!GitHubReleaseChecker.isNewerVersion(version, installedVer)) {
            file.delete()
            p.edit().clear().apply()
            return
        }
        _state.update {
            it.copy(
                cachedApkPath = file.absolutePath,
                cachedApkVersion = version,
                cachedApkSizeBytes = file.length()
            )
        }
    }

    private fun findValidCachedApkForVersion(
        context: Context,
        targetVersion: String?,
        expectedTag: String? = null,
        expectedSize: Long = 0L
    ): File? {
        val p = prefs(context)
        val path = p.getString(KEY_CACHED_PATH, null) ?: return null
        val savedVer = p.getString(KEY_CACHED_VERSION, null) ?: return null
        val savedTag = p.getString(KEY_CACHED_TAG, null)
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return null
        if (!targetVersion.isNullOrBlank() && savedVer != targetVersion) return null
        if (!expectedTag.isNullOrBlank() && !savedTag.isNullOrBlank() && savedTag != expectedTag) return null
        if (expectedSize > 0L && file.length() != expectedSize) return null
        if (!isApkArchiveValid(context, file)) {
            file.delete()
            p.edit().clear().apply()
            return null
        }
        return file
    }

    private fun cleanStaleCachedApks(context: Context, installedVer: String) {
        val p = prefs(context)
        val savedVer = p.getString(KEY_CACHED_VERSION, null)
        if (!savedVer.isNullOrBlank() && !GitHubReleaseChecker.isNewerVersion(savedVer, installedVer)) {
            File(context.filesDir, UPDATES_SUBDIR).listFiles()?.forEach { it.delete() }
            p.edit().clear().apply()
            _state.update {
                it.copy(
                    cachedApkPath = null,
                    cachedApkVersion = null,
                    cachedApkSizeBytes = 0L
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun isApkArchiveValid(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() < 10_000L) return false
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
            info != null && info.packageName == context.packageName
        }.getOrDefault(false)
    }

    private fun saveCachedApkMetadata(
        context: Context,
        path: String,
        version: String,
        tag: String,
        sizeBytes: Long
    ) {
        prefs(context).edit()
            .putString(KEY_CACHED_PATH, path)
            .putString(KEY_CACHED_VERSION, version)
            .putString(KEY_CACHED_TAG, tag)
            .putLong(KEY_CACHED_SIZE, sizeBytes)
            .apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun downloadFileWithProgress(
        endpoint: String,
        destination: File,
        fallbackTotalBytes: Long,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) {
        var currentUrl = endpoint
        for (hop in 0..8) {
            val conn = (URL(currentUrl).openConnection() as? HttpURLConnection)
                ?: throw IllegalStateException("Could not open HTTP connection.")
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", "GymChal-Android-Updater")
            conn.setRequestProperty("Accept", "application/octet-stream,*/*")

            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect failed with empty Location.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                continue
            }

            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Server returned HTTP $code while downloading update.")
            }

            val total = conn.contentLengthLong.takeIf { it > 0L } ?: fallbackTotalBytes
            val buffer = ByteArray(16 * 1024)
            var downloaded = 0L
            var lastEmit = 0L

            conn.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L || (total > 0L && downloaded >= total)) {
                            lastEmit = now
                            onProgress(downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            conn.disconnect()
            onProgress(downloaded, if (total > 0L) total else downloaded)
            return
        }
        throw IllegalStateException("Too many redirects while downloading APK.")
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun readInstalledVersionName(context: Context): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: AppConfig.INSTALLED_VERSION
    }

    @Suppress("DEPRECATION")
    private fun readInstalledVersionCode(context: Context): Long {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            PackageInfoCompat.getLongVersionCode(info)
        }.getOrDefault(AppConfig.INSTALLED_BUILD_NUMBER.toLong())
    }
}
