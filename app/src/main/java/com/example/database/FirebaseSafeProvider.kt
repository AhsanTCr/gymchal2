package com.example.database

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val FIREBASE_SAFE_TAG = "FirebaseSafeProvider"

/**
 * Checks whether a default [FirebaseApp] has been initialized (for example when
 * `google-services.json` was absent at build time and `FirebaseInitProvider` did not run).
 */
fun isFirebaseInitialized(context: Context? = null): Boolean {
    if (context != null) {
        val appContext = context.applicationContext
        val hasExistingApp = runCatching {
            FirebaseApp.getApps(appContext).isNotEmpty()
        }.getOrDefault(false)
        if (hasExistingApp) return true
        return runCatching { FirebaseApp.initializeApp(appContext) != null }
            .getOrDefault(false)
    }
    return runCatching { FirebaseApp.getInstance() }.isSuccess
}

/**
 * Safely resolves [FirebaseAuth] or returns `null` when Firebase is not initialized.
 */
fun safeFirebaseAuth(context: Context? = null): FirebaseAuth? {
    if (!isFirebaseInitialized(context)) return null
    return runCatching { Firebase.auth }
        .onFailure { Log.w(FIREBASE_SAFE_TAG, "FirebaseAuth unavailable: ${it.message}") }
        .getOrNull()
}

/**
 * Safely resolves the configured named [FirebaseFirestore] instance (`R.string.firestore_database_id`)
 * or returns `null` when Firebase is not initialized.
 */
fun safeFirebaseFirestore(context: Context): FirebaseFirestore? {
    val appContext = context.applicationContext
    if (!isFirebaseInitialized(appContext)) return null
    val databaseId = runCatching { appContext.getString(R.string.firestore_database_id) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: return null

    return runCatching { FirebaseFirestore.getInstance(databaseId) }
        .onFailure { Log.w(FIREBASE_SAFE_TAG, "FirebaseFirestore unavailable: ${it.message}") }
        .getOrNull()
}

/**
 * Summarizes which Firebase string resources are missing from the current APK build.
 */
fun diagnoseMissingFirebaseConfig(context: Context): String {
    val appContext = context.applicationContext
    val pkg = appContext.packageName
    fun hasRes(name: String): Boolean {
        val id = runCatching { appContext.resources.getIdentifier(name, "string", pkg) }.getOrDefault(0)
        if (id == 0) return false
        return runCatching { appContext.getString(id).isNotBlank() }.getOrDefault(false)
    }

    val hasAppId = hasRes("google_app_id")
    val hasProjectId = hasRes("project_id")
    val hasWebClient = hasRes("default_web_client_id")
    return if (!hasAppId || !hasProjectId) {
        "Firebase is not configured in this build ($pkg: google_app_id missing). " +
            "AI Studio preview has no google-services.json; for GitHub APKs, ensure Repository Secret GOOGLE_SERVICES_JSON is set and rebuilt."
    } else if (!hasWebClient) {
        "Firebase initialized ($pkg), but Google Sign-In OAuth client (default_web_client_id) is missing. " +
            "Enable Google Sign-In & add SHA-1 in Firebase Console, then update GOOGLE_SERVICES_JSON."
    } else {
        "Firebase failed to initialize ($pkg) even though config strings are present."
    }
}

