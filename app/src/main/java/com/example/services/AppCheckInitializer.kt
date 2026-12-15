package com.example.services

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp

private const val TAG = "AppCheckInit"

@Volatile
var lastAppCheckInitDiagnostic: String = "pending"
    private set

/**
 * Configures Firebase App Check before any Compose UI, ViewModel, or Firebase AI Logic call.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appProjectId = runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull().orEmpty()
        val projectSuffix = if (appProjectId.isNotBlank()) " • $appProjectId" else ""

        lastAppCheckInitDiagnostic = installBuildTypeAppCheckProvider(
            context = context,
            intent = intent,
            projectSuffix = projectSuffix
        )
    } catch (e: Exception) {
        lastAppCheckInitDiagnostic = "init_error:${e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
