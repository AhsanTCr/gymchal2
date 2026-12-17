package com.example.features.ai

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.Keep
import com.example.BuildConfig
import com.example.database.DatabaseConfig
import com.example.database.OperationType
import com.example.database.handleFirestoreError
import com.example.database.safeFirebaseAuth
import com.example.database.safeFirebaseFirestore
import com.example.remote.RemoteControlConfig
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

enum class ApiSecurityAlertType(val label: String) {
    TAMPER_SIGNATURE_MISMATCH("Tampered / Re-signed APK"),
    KEY_REVOKED_OR_INVALID("API Key Rejected (401/403)"),
    ABUSE_RATE_SPIKE("Rate-Limit Exhaustion Spike")
}

@Keep
@IgnoreExtraProperties
data class ApiSecurityAlertDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val alertType: String = ApiSecurityAlertType.KEY_REVOKED_OR_INVALID.name,
    val providerId: String = "GROQ",
    val keyHint: String = "none",
    val reason: String = "",
    val packageName: String = "",
    val certSha256Prefix: String = "",
    val appVersion: String = "",
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ApkIntegrityReport(
    val isTrusted: Boolean,
    val packageName: String,
    val certSha256: String,
    val reason: String? = null
)

/**
 * Runtime APK integrity & API-key misuse monitor.
 * - Verifies package name, debuggable tampering in release, and optional signing certificate SHA-256 lock.
 * - Never writes raw API keys into logs or Firestore (only last-4 masked hints).
 * - Reports verified anomaly alerts to `/api_security_alerts` so Developer Studio can kill-switch leaked keys.
 */
object ApiSecurityGuard {

    private const val PREFS_NAME = "gymchal_api_sec_guard_v1"
    private const val ALERT_THROTTLE_MS = 6 * 60 * 60 * 1000L // 6 hours per alertType+provider per device
    private const val EXPECTED_PACKAGE = "com.gymchal.ahsantcr"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> })

    fun obfuscateKeyHint(rawKey: String?): String {
        val clean = rawKey?.trim().orEmpty()
        if (clean.isBlank()) return "none"
        return if (clean.length <= 4) "••••" else "••••${clean.takeLast(4)}"
    }

    fun normalizeSha256(raw: String): String =
        raw.trim().lowercase().replace(":", "").replace(" ", "")

    fun formatSha256ForDisplay(rawHex: String): String {
        val clean = normalizeSha256(rawHex).uppercase()
        if (clean.isBlank()) return "Unavailable"
        return clean.chunked(2).joinToString(":")
    }

    @Suppress("DEPRECATION")
    fun getCurrentAppSigningSha256(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val rawBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (rawBytes == null) return ""
            val digest = MessageDigest.getInstance("SHA-256").digest(rawBytes)
            digest.joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }

    fun evaluateIntegrity(
        context: Context?,
        remoteConfig: RemoteControlConfig
    ): ApkIntegrityReport {
        if (context == null) {
            return ApkIntegrityReport(isTrusted = true, packageName = EXPECTED_PACKAGE, certSha256 = "")
        }
        val pkg = context.packageName
        val isRobolectric = Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
        val certSha = getCurrentAppSigningSha256(context)

        if (!isRobolectric && pkg != EXPECTED_PACKAGE) {
            return ApkIntegrityReport(
                isTrusted = false,
                packageName = pkg,
                certSha256 = certSha,
                reason = "Unexpected application package '$pkg' detected."
            )
        }

        val isAppDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!BuildConfig.DEBUG && isAppDebuggable) {
            return ApkIntegrityReport(
                isTrusted = false,
                packageName = pkg,
                certSha256 = certSha,
                reason = "Release build was repacked with debuggable flag enabled."
            )
        }

        val expectedCert = normalizeSha256(remoteConfig.trustedAppCertSha256)
        if (!isRobolectric && expectedCert.length == 64 && certSha.isNotBlank() && certSha != expectedCert) {
            return ApkIntegrityReport(
                isTrusted = false,
                packageName = pkg,
                certSha256 = certSha,
                reason = "APK signing certificate does not match trusted build SHA-256."
            )
        }

        return ApkIntegrityReport(
            isTrusted = true,
            packageName = pkg,
            certSha256 = certSha
        )
    }

    fun mapStepIdToProviderId(stepId: String): String = when {
        stepId.startsWith("groq", ignoreCase = true) -> "GROQ"
        stepId.startsWith("gemini", ignoreCase = true) -> "GEMINI"
        stepId.startsWith("openrouter", ignoreCase = true) -> "OPENROUTER"
        else -> "APP_BINARY"
    }

    fun reportSecurityAlertAsync(
        context: Context?,
        alertType: ApiSecurityAlertType,
        providerId: String,
        rawKey: String?,
        reason: String,
        certSha256: String? = null,
        bypassThrottle: Boolean = false
    ) {
        val appContext = context?.applicationContext ?: return
        val auth = safeFirebaseAuth(appContext)
        val uid = auth?.currentUser?.uid ?: return
        val firestore = safeFirebaseFirestore(appContext) ?: return

        val normalizedProvider = providerId.trim().uppercase().ifBlank { "APP_BINARY" }
        val throttleKey = "alert_${alertType.name}_$normalizedProvider"
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!bypassThrottle) {
            val lastSent = prefs.getLong(throttleKey, 0L)
            if (now - lastSent < ALERT_THROTTLE_MS) return
        }
        prefs.edit().putLong(throttleKey, now).apply()

        val resolvedSha = certSha256 ?: getCurrentAppSigningSha256(appContext)
        val payload = mapOf(
            "userId" to uid,
            "alertType" to alertType.name,
            "providerId" to normalizedProvider,
            "keyHint" to obfuscateKeyHint(rawKey).take(24),
            "reason" to reason.trim().ifBlank { alertType.label }.take(240),
            "packageName" to appContext.packageName.take(120),
            "certSha256Prefix" to resolvedSha.take(16),
            "appVersion" to BuildConfig.VERSION_NAME.take(32),
            "resolved" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )

        scope.launch {
            try {
                firestore.collection(DatabaseConfig.Collections.API_SECURITY_ALERTS)
                    .add(payload)
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, DatabaseConfig.Collections.API_SECURITY_ALERTS)
            }
        }
    }
}
