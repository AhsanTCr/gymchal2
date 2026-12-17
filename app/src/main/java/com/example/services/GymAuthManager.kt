package com.example.services

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.config.AppConfig
import com.example.database.safeFirebaseAuth
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Manages Firebase Authentication via Google Sign-In + Jetpack Credential Manager,
 * plus an owner-gated direct email + Developer Studio passcode sign-in flow.
 */
object GymAuthManager {

    private const val TAG = "GymAuthManager"

    private tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun resolveDefaultWebClientId(context: Context): String? {
        val ctxResId = runCatching {
            context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        }.getOrDefault(0)
        if (ctxResId != 0) {
            val value = runCatching { context.getString(ctxResId).trim() }.getOrNull()
            if (!value.isNullOrBlank()) return value
        }

        val appCtx = context.applicationContext
        val appResId = runCatching {
            appCtx.resources.getIdentifier("default_web_client_id", "string", appCtx.packageName)
        }.getOrDefault(0)
        if (appResId != 0) {
            val value = runCatching { appCtx.getString(appResId).trim() }.getOrNull()
            if (!value.isNullOrBlank()) return value
        }

        return null
    }

    @Suppress("DEPRECATION")
    fun readAppSigningSha1(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
                else signingInfo.signingCertificateHistory
            } else {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
            }
            val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrNull()
    }

    private fun isDeveloperOrConfigError(rawMessage: String?): Boolean {
        val msg = rawMessage.orEmpty().lowercase()
        return msg.contains("10:") ||
            msg.contains("developer") ||
            msg.contains("whitelist") ||
            msg.contains("28444") ||
            msg.contains("12500") ||
            msg.contains("sha") ||
            msg.contains("configuration") ||
            msg.contains("client id") ||
            msg.contains("audience") ||
            msg.contains("16:")
    }

    private fun buildSha1ConfigError(context: Context): String {
        val sha1 = readAppSigningSha1(context)
        return if (sha1 != null) {
            "Google Sign-In blocked by OAuth/SHA-1 configuration. Add this APK's SHA-1 ($sha1) to Firebase Console and rebuild with updated google-services.json."
        } else {
            "Google Sign-In blocked (SHA-1/OAuth config). Add this APK's SHA-1 in Firebase Console."
        }
    }

    fun authStateFlow(
        context: Context? = null,
        auth: FirebaseAuth? = null
    ): Flow<FirebaseUser?> = callbackFlow {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
        if (resolvedAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        trySend(resolvedAuth.currentUser)
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        resolvedAuth.addAuthStateListener(listener)
        awaitClose { resolvedAuth.removeAuthStateListener(listener) }
    }

    /**
     * Silent auto sign-in using GetGoogleIdOption in its own single-option GetCredentialRequest.
     */
    suspend fun attemptSilentSignIn(
        context: Context,
        auth: FirebaseAuth? = null
    ): Boolean {
        return try {
            val resolvedAuth = auth ?: safeFirebaseAuth(context) ?: return false
            if (resolvedAuth.currentUser != null) return true
            val clientId = resolveDefaultWebClientId(context) ?: return false
            val activityOrContext = context.findActivity() ?: context

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activityOrContext)
            val result = credentialManager.getCredential(activityOrContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                resolvedAuth.signInWithCredential(authCredential).await()
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.d(TAG, "Silent Google Sign-In unavailable: ${t.message}")
            false
        }
    }

    /**
     * Interactive Google Sign-In using GetSignInWithGoogleOption in its own single-option GetCredentialRequest.
     */
    suspend fun signInWithGoogleInteractive(
        context: Context,
        auth: FirebaseAuth? = null
    ): GoogleSignInOutcome {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
            ?: return GoogleSignInOutcome.Error(
                com.example.database.diagnoseMissingFirebaseConfig(context)
            )

        val clientId = resolveDefaultWebClientId(context)
            ?: run {
                val sha1 = readAppSigningSha1(context)
                val shaHint = if (sha1 != null) " APK SHA-1: $sha1." else ""
                return GoogleSignInOutcome.Error(
                    "Google Sign-In OAuth client is missing in this APK build (${context.packageName}).$shaHint Enable Google Sign-In & add SHA-1 in Firebase Console, then update GOOGLE_SERVICES_JSON."
                )
            }

        val activityContext = context.findActivity()
            ?: return GoogleSignInOutcome.Error(
                "Unable to launch Google Sign-In from this screen."
            )

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = resolvedAuth.signInWithCredential(authCredential).await()
                val user = authResult.user
                    ?: return GoogleSignInOutcome.Error("Sign-in did not return a user.")
                GoogleSignInOutcome.Success(user)
            } else {
                GoogleSignInOutcome.Error("Unexpected credential type returned.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val raw = e.errorMessage?.toString() ?: e.message
            val sha1 = readAppSigningSha1(context)
            Log.w(TAG, "Credential cancellation exception (APK SHA-1=$sha1): $raw", e)
            if (isDeveloperOrConfigError(raw)) {
                GoogleSignInOutcome.Error(buildSha1ConfigError(context))
            } else {
                GoogleSignInOutcome.Cancelled
            }
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials found on device: ${e.message}", e)
            GoogleSignInOutcome.Error(
                "No Google account available for Sign-In. Add a Google account in device Settings and ensure Google Play Services is updated."
            )
        } catch (e: GetCredentialException) {
            val raw = e.errorMessage?.toString() ?: e.message
            Log.e(TAG, "GetCredentialException (${e.type}): $raw", e)
            if (isDeveloperOrConfigError(raw)) {
                GoogleSignInOutcome.Error(buildSha1ConfigError(context))
            } else {
                GoogleSignInOutcome.Error(raw ?: "Google Sign-In failed.")
            }
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "FirebaseAuthException (${e.errorCode}): ${e.message}", e)
            when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" -> GoogleSignInOutcome.Error(
                    "Google Sign-In provider is disabled in Firebase Console Authentication settings."
                )
                "ERROR_INVALID_CREDENTIAL", "ERROR_USER_DISABLED" -> GoogleSignInOutcome.Error(
                    e.localizedMessage ?: "Google account credential could not be verified."
                )
                else -> GoogleSignInOutcome.Error(
                    e.localizedMessage ?: "Firebase Authentication failed (${e.errorCode})."
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            val raw = e.localizedMessage
            if (isDeveloperOrConfigError(raw)) {
                GoogleSignInOutcome.Error(buildSha1ConfigError(context))
            } else {
                GoogleSignInOutcome.Error(raw ?: "Google Sign-In failed.")
            }
        }
    }

    /**
     * Strictly verifies that the entered email matches the authorized developer email
     * and the password matches the Developer Studio passcode before any Firebase call.
     */
    fun verifyDeveloperLoginCredentials(email: String, studioPassword: String): Boolean {
        return email.trim().equals(AppConfig.DEVELOPER_AUTHORIZED_EMAIL, ignoreCase = true) &&
            studioPassword.trim() == AppConfig.DEVELOPER_STUDIO_PIN
    }

    /**
     * Signs into the owner's registered Firebase account when the exact authorized email
     * and Developer Studio passcode are provided.
     */
    suspend fun signInDeveloperAccount(
        context: Context,
        email: String,
        studioPassword: String,
        auth: FirebaseAuth? = null
    ): GoogleSignInOutcome {
        val cleanEmail = email.trim()
        val cleanPassword = studioPassword.trim()
        if (!verifyDeveloperLoginCredentials(cleanEmail, cleanPassword)) {
            return GoogleSignInOutcome.Error("Invalid email or Developer Studio password.")
        }

        val resolvedAuth = auth ?: safeFirebaseAuth(context)
            ?: return GoogleSignInOutcome.Error(
                com.example.database.diagnoseMissingFirebaseConfig(context)
            )

        return try {
            val authResult = resolvedAuth
                .signInWithEmailAndPassword(AppConfig.DEVELOPER_AUTHORIZED_EMAIL, cleanPassword)
                .await()
            val user = authResult.user
                ?: return GoogleSignInOutcome.Error("Sign-in did not return a Firebase account.")
            if (!user.email.equals(AppConfig.DEVELOPER_AUTHORIZED_EMAIL, ignoreCase = true)) {
                resolvedAuth.signOut()
                return GoogleSignInOutcome.Error("Signed-in account does not match authorized owner email.")
            }
            // Ensure latest email_verified claim is reflected immediately in the ID token
            runCatching {
                user.reload().await()
                user.getIdToken(true).await()
            }
            GoogleSignInOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "Developer Email/Password sign-in failed (${e.errorCode}): ${e.message}", e)
            when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" -> GoogleSignInOutcome.Error(
                    "Email/Password sign-in is disabled in Firebase Console. Enable Email/Password provider in Authentication -> Sign-in method."
                )
                "ERROR_INVALID_LOGIN_CREDENTIALS",
                "ERROR_WRONG_PASSWORD",
                "ERROR_USER_NOT_FOUND" -> GoogleSignInOutcome.Error(
                    "Firebase account login failed. Enable Email/Password in Firebase Console and ensure the Developer Studio password is set on this account."
                )
                "ERROR_TOO_MANY_REQUESTS" -> GoogleSignInOutcome.Error(
                    "Too many attempts. Please wait a moment and try again."
                )
                else -> GoogleSignInOutcome.Error(
                    e.localizedMessage ?: "Firebase Authentication failed (${e.errorCode})."
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Developer account sign-in failed", e)
            GoogleSignInOutcome.Error(e.localizedMessage ?: "Direct sign-in failed.")
        }
    }

    fun isCurrentUserEmailVerified(
        context: Context,
        auth: FirebaseAuth? = null
    ): Boolean {
        val resolvedAuth = auth ?: safeFirebaseAuth(context) ?: return false
        return resolvedAuth.currentUser?.isEmailVerified == true
    }

    suspend fun refreshCurrentUserToken(
        context: Context,
        auth: FirebaseAuth? = null
    ): Boolean {
        val resolvedAuth = auth ?: safeFirebaseAuth(context) ?: return false
        val user = resolvedAuth.currentUser ?: return false
        return try {
            user.reload().await()
            user.getIdToken(true).await()
            user.isEmailVerified
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to refresh Firebase user session: ${t.message}")
            user.isEmailVerified
        }
    }

    suspend fun sendVerificationEmailToCurrentUser(
        context: Context,
        auth: FirebaseAuth? = null
    ): Result<String> {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
            ?: return Result.failure(IllegalStateException("Firebase Auth is not initialized."))
        val user = resolvedAuth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in Firebase account."))
        return try {
            user.reload().await()
            if (user.isEmailVerified) {
                user.getIdToken(true).await()
                return Result.success("Your email (${user.email}) is already verified! Session refreshed — try Publish Live now.")
            }
            user.sendEmailVerification().await()
            val targetEmail = user.email ?: AppConfig.DEVELOPER_AUTHORIZED_EMAIL
            Result.success("Verification email sent to $targetEmail. Open the link in your inbox, then tap Refresh Session.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to send verification email: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun reauthenticateWithGoogle(
        context: Context,
        auth: FirebaseAuth? = null
    ): DeleteAccountAuthResult {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
            ?: return DeleteAccountAuthResult.Error(
                com.example.database.diagnoseMissingFirebaseConfig(context)
            )
        val user = resolvedAuth.currentUser
            ?: return DeleteAccountAuthResult.Error("No signed-in Google user found.")

        val clientId = resolveDefaultWebClientId(context)
            ?: return DeleteAccountAuthResult.Error("Google Sign-In configuration is unavailable.")
        val activityContext = context.findActivity()
            ?: return DeleteAccountAuthResult.Error("Unable to open Google verification from this screen.")

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                user.reauthenticate(authCredential).await()
                DeleteAccountAuthResult.Success
            } else {
                DeleteAccountAuthResult.Error("Unexpected Google credential returned.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            DeleteAccountAuthResult.Error("Google verification cancelled.")
        } catch (e: Exception) {
            Log.e(TAG, "Google reauthentication failed", e)
            DeleteAccountAuthResult.Error(e.localizedMessage ?: "Google verification failed.")
        }
    }

    suspend fun deleteCurrentFirebaseUser(
        context: Context,
        auth: FirebaseAuth? = null
    ): DeleteAccountAuthResult {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
            ?: return DeleteAccountAuthResult.Success
        val user = resolvedAuth.currentUser ?: return DeleteAccountAuthResult.Success
        return try {
            user.delete().await()
            withContext(NonCancellable) {
                try {
                    CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state after delete: ${e.message}")
                } finally {
                    resolvedAuth.signOut()
                }
            }
            DeleteAccountAuthResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            DeleteAccountAuthResult.ReauthRequired
        } catch (e: FirebaseAuthException) {
            if (e.errorCode == "ERROR_REQUIRES_RECENT_LOGIN") {
                DeleteAccountAuthResult.ReauthRequired
            } else {
                DeleteAccountAuthResult.Error(e.localizedMessage ?: "Could not delete Google session.")
            }
        } catch (e: Exception) {
            DeleteAccountAuthResult.Error(e.localizedMessage ?: "Could not delete account.")
        }
    }

    suspend fun signOut(
        context: Context,
        auth: FirebaseAuth? = null
    ) {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                resolvedAuth?.signOut()
            }
        }
    }
}

sealed interface GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}

sealed interface DeleteAccountAuthResult {
    data object Success : DeleteAccountAuthResult
    data object ReauthRequired : DeleteAccountAuthResult
    data class Error(val message: String) : DeleteAccountAuthResult
}