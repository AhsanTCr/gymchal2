package com.example.services

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.R
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

internal fun installBuildTypeAppCheckProvider(
    context: Context,
    intent: Intent?,
    projectSuffix: String
): String {
    val directSiteKey = runCatching { context.getString(R.string.recaptcha_site_key) }
        .getOrNull()
        ?.trim()
        .orEmpty()
    val siteKey = directSiteKey.ifBlank {
        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        if (resId != 0) context.getString(resId).trim() else ""
    }

    return if (siteKey.isNotBlank()) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        )
        "recaptcha_provider_installed$projectSuffix"
    } else {
        Log.e(TAG, "recaptcha_site_key string resource not found or blank.")
        "missing_recaptcha_site_key$projectSuffix"
    }
}
