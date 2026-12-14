package com.example.utils

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Real Android system notification engine for GymChal chat push alerts
 * (WhatsApp-style MessagingStyle conversation threading + deep-link extras),
 * training/protein reminders, club notices, and high-priority sound broadcasts.
 */
object NotificationHelper {

    const val CHANNEL_CHAT = "gymchal_chat"
    const val CHANNEL_REMINDERS = "gymchal_reminders"
    const val CHANNEL_CLUB = "gymchal_club"
    const val CHANNEL_BROADCAST_SOUND = "gymchal_broadcast_sound_v1"

    const val EXTRA_CHAT_ROOM_ID = "extra_chat_room_id"
    const val EXTRA_CHAT_PARTNER_UID = "extra_chat_partner_uid"
    const val EXTRA_CHAT_PARTNER_NAME = "extra_chat_partner_name"
    const val EXTRA_CHAT_IS_DIRECT = "extra_chat_is_direct"

    private const val CHAT_GROUP_KEY = "gymchal_chat_group"
    private const val MAX_MESSAGES_PER_ROOM = 6

    private val chatHistoryLock = Any()
    private val chatHistoryByRoom = HashMap<String, ArrayDeque<NotificationCompat.MessagingStyle.Message>>()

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

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val broadcastSoundChannel = NotificationChannel(
            CHANNEL_BROADCAST_SOUND,
            "Club Priority Broadcasts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled announcements and high-priority sound alerts"
            setSound(soundUri, audioAttributes)
            enableVibration(true)
        }

        manager.createNotificationChannels(
            listOf(chatChannel, remindersChannel, clubChannel, broadcastSoundChannel)
        )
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
        priority: Int = NotificationCompat.PRIORITY_DEFAULT,
        playSound: Boolean = false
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

        val resolvedChannel = if (playSound && channelId != CHANNEL_CHAT) CHANNEL_BROADCAST_SOUND else channelId
        val builder = NotificationCompat.Builder(appContext, resolvedChannel)
            .setSmallIcon(R.drawable.ic_dumbbell_pulse)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (playSound) NotificationCompat.PRIORITY_HIGH else priority)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        if (playSound) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun showChatNotification(
        context: Context,
        roomId: String,
        senderName: String,
        previewText: String,
        isDirect: Boolean,
        senderUid: String? = null
    ): Boolean {
        val appContext = context.applicationContext
        ensureChannels(appContext)
        if (!hasNotificationPermission(appContext)) return false

        val cleanSender = senderName.trim().ifBlank { "Club Member" }
        val cleanPreview = previewText.trim().ifBlank { "Sent a message" }
        val notifId = ("chat_$roomId").hashCode()

        val mePerson = Person.Builder()
            .setName("You")
            .build()
        val senderPerson = Person.Builder()
            .setKey(senderUid?.takeIf { it.isNotBlank() } ?: cleanSender)
            .setName(cleanSender)
            .build()

        val style = NotificationCompat.MessagingStyle(mePerson)
        style.isGroupConversation = !isDirect
        if (!isDirect) {
            style.conversationTitle = "Club Lounge"
        }

        val snapshotMessages = synchronized(chatHistoryLock) {
            val deque = chatHistoryByRoom.getOrPut(roomId) { ArrayDeque() }
            deque.addLast(
                NotificationCompat.MessagingStyle.Message(
                    cleanPreview,
                    System.currentTimeMillis(),
                    senderPerson
                )
            )
            while (deque.size > MAX_MESSAGES_PER_ROOM) {
                deque.removeFirst()
            }
            deque.toList()
        }
        snapshotMessages.forEach { style.addMessage(it) }

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CHAT_ROOM_ID, roomId)
            putExtra(EXTRA_CHAT_IS_DIRECT, isDirect)
            if (!senderUid.isNullOrBlank()) {
                putExtra(EXTRA_CHAT_PARTNER_UID, senderUid)
            }
            putExtra(EXTRA_CHAT_PARTNER_NAME, cleanSender)
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_CHAT)
            .setSmallIcon(R.drawable.ic_dumbbell_pulse)
            .setContentTitle(if (isDirect) cleanSender else "Club Lounge")
            .setContentText(if (isDirect) cleanPreview else "$cleanSender: $cleanPreview")
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setGroup(CHAT_GROUP_KEY)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(notifId, builder.build())
            true
        }.getOrDefault(false)
    }

    fun clearChatNotification(context: Context, roomId: String) {
        val appContext = context.applicationContext
        val notifId = ("chat_$roomId").hashCode()
        synchronized(chatHistoryLock) {
            chatHistoryByRoom.remove(roomId)
        }
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(notifId)
        }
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
