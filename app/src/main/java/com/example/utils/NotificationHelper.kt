package com.example.utils

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Real Android system notification engine for GymChal chat push alerts,
 * training/protein reminders, and membership notices.
 */
object NotificationHelper {

    const val CHANNEL_CHAT = "gymchal_chat"
    const val CHANNEL_REMINDERS = "gymchal_reminders"
    const val CHANNEL_CLUB = "gymchal_club"

    fun formatInAppReminder(
        title: String,
        body: String
    ): String = "$title: $body"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val chatChannel = NotificationChannel(
            CHANNEL_CHAT,
            "Chat Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Club Lounge and Direct Message alerts"
            enableVibration(true)
        }

        val remindersChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Training & Nutrition Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Daily check-in, streak, and protein reminders"
        }

        val clubChannel = NotificationChannel(
            CHANNEL_CLUB,
            "Membership & Club Notices",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Membership renewal alerts and gym announcements"
        }

        manager.createNotificationChannels(listOf(chatChannel, remindersChannel, clubChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!runtimeGranted) return false
        return runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
            .getOrDefault(true)
    }

    @SuppressLint("MissingPermission")
    fun showSystemNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        priority: Int = NotificationCompat.PRIORITY_DEFAULT
    ): Boolean {
        val appContext = context.applicationContext
        ensureChannels(appContext)
        if (!hasNotificationPermission(appContext)) return false

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_dumbbell_pulse)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    fun showChatNotification(
        context: Context,
        roomId: String,
        senderName: String,
        previewText: String,
        isDirect: Boolean
    ): Boolean {
        val title = if (isDirect) senderName else "$senderName • Club Lounge"
        val body = previewText.ifBlank { "Sent a message" }
        val notifId = ("chat_$roomId").hashCode()
        return showSystemNotification(
            context = context,
            channelId = CHANNEL_CHAT,
            notificationId = notifId,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_HIGH
        )
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int = 2001,
        title: String,
        body: String
    ): Boolean {
        return showSystemNotification(
            context = context,
            channelId = CHANNEL_REMINDERS,
            notificationId = notificationId,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showClubNoticeNotification(
        context: Context,
        notificationId: Int = 3001,
        title: String,
        body: String
    ): Boolean {
        return showSystemNotification(
            context = context,
            channelId = CHANNEL_CLUB,
            notificationId = notificationId,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }
}
