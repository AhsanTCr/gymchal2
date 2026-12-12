package com.example.updater

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.example.config.AppConfig
import com.example.utils.GitHubReleaseChecker
import com.example.utils.GitHubReleaseFetchResult
import com.example.utils.GitHubReleaseResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppUpdateStage {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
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
            val rel = release ?: return false
            return GitHubReleaseChecker.isNewerVersion(rel.version, installedVersion)
        }

    val releasePageUrl: String
        get() = storefrontUrl.takeIf { it.isNotBlank() }
            ?: release?.releasePageUrl?.takeIf { it.isNotBlank() }
            ?: AppConfig.PLAYSTORE_UPDATE_URL

    val shouldShowAutoUpdateDialog: Boolean
        get() {
            val key = releaseKey ?: return false
            if (!hasNewerRelease) return false
            if (dialogDismissedForTag == key) return false
            return stage == AppUpdateStage.UPDATE_AVAILABLE
        }
}

/**
 * Checks GitHub Releases for newer GymChal version metadata and directs users
 * to the GymChal storefront (https://playstore.bolt.host) either inside the app
 * or externally in the device browser. Never requests RESTRICTED install permissions
 * or executes downloaded binaries inside the app.
 */
object AppUpdateManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AppUpdateManagerState())
    val state: StateFlow<AppUpdateManagerState> = _state.asStateFlow()

    @Volatile
    private var checkJob: Job? = null

    fun checkForUpdatesOnLaunch(context: Context) {
        if (_state.value.hasCheckedLaunch) return
        checkForUpdates(context = context, force = false)
    }

    fun openUpdateDialog() {
        _state.update { it.copy(dialogDismissedForTag = null, errorMessage = null) }
    }

    fun openInAppStorefront() {
        _state.update { state ->
            state.copy(
                isInAppStorefrontOpen = true,
                dialogDismissedForTag = state.releaseKey ?: state.dialogDismissedForTag,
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

        val appContext = context.applicationContext
        val installedVer = readInstalledVersionName(appContext)
        val installedCode = readInstalledVersionCode(appContext)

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
                    _state.update {
                        it.copy(
                            stage = AppUpdateStage.FAILED,
                            statusMessage = null,
                            errorMessage = if (force) result.message else null,
                            showManualFeedback = force
                        )
                    }
                }

                is GitHubReleaseFetchResult.Success -> {
                    val release = result.release
                    val isNewer = GitHubReleaseChecker.isNewerVersion(release.version, installedVer)
                    if (!isNewer) {
                        _state.update {
                            it.copy(
                                stage = AppUpdateStage.UP_TO_DATE,
                                release = release,
                                statusMessage = if (force) "You are on the latest GymChal release (v$installedVer)." else null,
                                errorMessage = null,
                                showManualFeedback = force
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                stage = AppUpdateStage.UPDATE_AVAILABLE,
                                release = release,
                                bannerDismissed = false,
                                dialogDismissedForTag = if (force) null else it.dialogDismissedForTag,
                                statusMessage = "GymChal v${release.version} is available via playstore.bolt.host.",
                                errorMessage = null,
                                showManualFeedback = force
                            )
                        }
                    }
                }
            }
        }
    }

    fun clearManualFeedback() {
        _state.update { state ->
            state.copy(
                showManualFeedback = false,
                statusMessage = if (state.stage == AppUpdateStage.UPDATE_AVAILABLE) state.statusMessage else null,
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

    fun openReleaseInBrowser(context: Context): Boolean = openStorefrontInBrowser(context)

    fun dismissHomeBanner() {
        _state.update { it.copy(bannerDismissed = true) }
    }

    fun dismissAutoUpdateDialog() {
        _state.update { state ->
            state.copy(dialogDismissedForTag = state.releaseKey ?: state.dialogDismissedForTag)
        }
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
