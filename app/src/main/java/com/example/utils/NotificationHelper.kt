package com.example.utils

import android.content.Context

/**
 * Formats in-app GymChal reminder alerts without requiring system notification permissions.
 */
object NotificationHelper {

    fun formatInAppReminder(
        title: String,
        body: String
    ): String = "$title: $body"

    @Suppress("UNUSED_PARAMETER")
    fun hasNotificationPermission(context: Context): Boolean = true
}
