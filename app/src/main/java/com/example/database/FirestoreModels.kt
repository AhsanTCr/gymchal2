package com.example.database

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberCode: String = "",
    val fullName: String = "",
    val handle: String? = null,
    val bio: String? = null,
    val phone: String? = null,
    val email: String = "",
    val avatarData: String? = null,
    val role: String = "MEMBER",
    val joinedDate: String = "",
    val fitnessGoal: String? = null,
    val referralCode: String = "",
    val referredByCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("memberCode", memberCode)
        put("fullName", fullName)
        if (!handle.isNullOrBlank()) put("handle", handle)
        if (!bio.isNullOrBlank()) put("bio", bio)
        if (!phone.isNullOrBlank()) put("phone", phone)
        put("email", email)
        if (!avatarData.isNullOrBlank()) put("avatarData", avatarData)
        put("role", "MEMBER")
        put("joinedDate", joinedDate)
        if (!fitnessGoal.isNullOrBlank()) put("fitnessGoal", fitnessGoal)
        put("referralCode", referralCode)
        if (!referredByCode.isNullOrBlank()) put("referredByCode", referredByCode)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toOwnerUpdateMap(
        newFullName: String,
        newHandle: String? = null,
        newBio: String? = null,
        newPhone: String?,
        newAvatarData: String?,
        newFitnessGoal: String?
    ): Map<String, Any> = buildMap {
        put("fullName", newFullName)
        if (newHandle != null) put("handle", newHandle)
        if (newBio != null) put("bio", newBio)
        if (newPhone != null) put("phone", newPhone)
        if (newAvatarData != null) put("avatarData", newAvatarData)
        if (newFitnessGoal != null) put("fitnessGoal", newFitnessGoal)
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class MembershipRecordDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planName: String = "",
    val monthlyFeeUsd: Double = 69.0,
    val membershipStartDate: String = "",
    val cycleStartDate: String = "",
    val cycleEndDate: String = "",
    val nextRenewalDate: String = "",
    val status: String = "EXPIRED",
    val autoRenewEnabled: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "planName" to planName,
        "monthlyFeeUsd" to monthlyFeeUsd,
        "membershipStartDate" to membershipStartDate,
        "cycleStartDate" to cycleStartDate,
        "cycleEndDate" to cycleEndDate,
        "nextRenewalDate" to nextRenewalDate,
        "status" to status,
        "autoRenewEnabled" to autoRenewEnabled,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PaymentRequestDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val memberCode: String = "",
    val amountFormatted: String = "",
    val paymentMethod: String = "",
    val referenceNote: String? = null,
    val paymentDateLabel: String = "",
    val status: String = "PENDING_VERIFICATION",
    val isVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("memberName", memberName)
        put("memberCode", memberCode)
        put("amountFormatted", amountFormatted)
        put("paymentMethod", paymentMethod)
        if (!referenceNote.isNullOrBlank()) put("referenceNote", referenceNote)
        put("paymentDateLabel", paymentDateLabel)
        put("status", "PENDING_VERIFICATION")
        put("isVerified", false)
        put("createdAt", FieldValue.serverTimestamp())
    }

    fun toAdminResolutionMap(approved: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("memberName", memberName)
        put("memberCode", memberCode)
        put("amountFormatted", amountFormatted)
        put("paymentMethod", paymentMethod)
        if (!referenceNote.isNullOrBlank()) put("referenceNote", referenceNote)
        put("paymentDateLabel", paymentDateLabel)
        put("status", if (approved) "VERIFIED" else "REJECTED")
        put("isVerified", approved)
        put("createdAt", createdAt ?: FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentRecordDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val paymentDate: String = "",
    val cycleCovered: String = "",
    val amountFormatted: String = "",
    val method: String = "",
    val referenceNumber: String = "",
    val isVerified: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "paymentDate" to paymentDate,
        "cycleCovered" to cycleCovered,
        "amountFormatted" to amountFormatted,
        "method" to method,
        "referenceNumber" to referenceNumber,
        "isVerified" to isVerified,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecordDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val dateLabel: String = "",
    val checkInTime: String = "",
    val zoneLabel: String = "",
    val gymCode: String = "",
    val verificationToken: String = "",
    val verifiedViaCommonQr: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "dateKey" to dateKey,
        "dateLabel" to dateLabel,
        "checkInTime" to checkInTime,
        "zoneLabel" to zoneLabel,
        "gymCode" to gymCode,
        "verificationToken" to verificationToken,
        "verifiedViaCommonQr" to true,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class DailyFoodLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val dateLabel: String = "",
    val takenFoodIds: List<String> = emptyList(),
    val servingsByFood: Map<String, Long> = emptyMap(),
    val totalProteinGrams: Long = 0L,
    val totalCalories: Long = 0L,
    val foodsCount: Long = 0L,
    val waterGlasses: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "dateKey" to dateKey,
        "dateLabel" to dateLabel,
        "takenFoodIds" to takenFoodIds,
        "servingsByFood" to servingsByFood,
        "totalProteinGrams" to totalProteinGrams,
        "totalCalories" to totalCalories,
        "foodsCount" to foodsCount,
        "waterGlasses" to waterGlasses.coerceIn(0L, 24L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MemberSettingsDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val attendanceReminders: Boolean = true,
    val nutritionGoalReminders: Boolean = true,
    val membershipExpiryAlerts: Boolean = true,
    val gymAnnouncements: Boolean = true,
    val leaderboardUpdates: Boolean = false,
    val morningFuelEnabled: Boolean = true,
    val postWorkoutProteinEnabled: Boolean = true,
    val eveningCheckInEnabled: Boolean = false,
    val proteinGoalGrams: Long = com.example.config.AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS.toLong(),
    val dailyFoodTarget: Long = com.example.config.AppConfig.DEFAULT_FOOD_TARGET_COUNT.toLong(),
    val waterGoalGlasses: Long = com.example.config.AppConfig.DEFAULT_WATER_GOAL_GLASSES.toLong(),
    val workoutReminderHour: Long = 18L,
    val hydrationNudgeEnabled: Boolean = true,
    val streakAtRiskAlertEnabled: Boolean = true,
    val mutedRoomIds: List<String> = emptyList(),
    val blockedUserIds: List<String> = emptyList(),
    val subscribedAuthorIds: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("attendanceReminders", attendanceReminders)
        put("nutritionGoalReminders", nutritionGoalReminders)
        put("membershipExpiryAlerts", membershipExpiryAlerts)
        put("gymAnnouncements", gymAnnouncements)
        put("leaderboardUpdates", leaderboardUpdates)
        put("morningFuelEnabled", morningFuelEnabled)
        put("postWorkoutProteinEnabled", postWorkoutProteinEnabled)
        put("eveningCheckInEnabled", eveningCheckInEnabled)
        put("proteinGoalGrams", proteinGoalGrams.coerceIn(40L, 400L))
        put("dailyFoodTarget", dailyFoodTarget.coerceIn(1L, 12L))
        put("waterGoalGlasses", waterGoalGlasses.coerceIn(4L, 16L))
        put("workoutReminderHour", workoutReminderHour.coerceIn(0L, 23L))
        put("hydrationNudgeEnabled", hydrationNudgeEnabled)
        put("streakAtRiskAlertEnabled", streakAtRiskAlertEnabled)
        put("mutedRoomIds", mutedRoomIds.distinct().take(100))
        if (blockedUserIds.isNotEmpty()) {
            put("blockedUserIds", blockedUserIds.distinct().take(100))
        }
        put("subscribedAuthorIds", subscribedAuthorIds.distinct().take(200))
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class LeaderboardStatDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val handle: String? = null,
    val bio: String? = null,
    val avatarData: String? = null,
    val currentStreakDays: Long = 0L,
    val longestStreakDays: Long = 0L,
    val monthlyVisits: Long = 0L,
    val weeklyTargetMetWeeks: Long = 0L,
    val healthyHabitsScore: Long = 0L,
    val verifiedReferralsCount: Long = 0L,
    val isMonthlyWinner: Boolean = false,
    val monthKey: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("memberName", memberName)
        if (!handle.isNullOrBlank()) put("handle", handle)
        if (!bio.isNullOrBlank()) put("bio", bio)
        if (!avatarData.isNullOrBlank()) put("avatarData", avatarData)
        put("currentStreakDays", currentStreakDays)
        put("longestStreakDays", longestStreakDays)
        put("monthlyVisits", monthlyVisits)
        put("weeklyTargetMetWeeks", weeklyTargetMetWeeks)
        put("healthyHabitsScore", healthyHabitsScore)
        put("verifiedReferralsCount", 0L)
        put("isMonthlyWinner", false)
        put("monthKey", monthKey)
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toAdminWriteMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("memberName", memberName)
        if (!handle.isNullOrBlank()) put("handle", handle)
        if (!bio.isNullOrBlank()) put("bio", bio)
        if (!avatarData.isNullOrBlank()) put("avatarData", avatarData)
        put("currentStreakDays", currentStreakDays)
        put("longestStreakDays", longestStreakDays)
        put("monthlyVisits", monthlyVisits)
        put("weeklyTargetMetWeeks", weeklyTargetMetWeeks)
        put("healthyHabitsScore", healthyHabitsScore)
        put("verifiedReferralsCount", verifiedReferralsCount)
        put("isMonthlyWinner", isMonthlyWinner)
        put("monthKey", monthKey)
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class LeaderboardHistoryDoc(
    @DocumentId val id: String = "",
    val monthKey: String = "",
    val category: String = "",
    val winnerName: String = "",
    val scoreLabel: String = ""
) {
    fun toWriteMap(): Map<String, Any> = mapOf(
        "monthKey" to monthKey,
        "category" to category,
        "winnerName" to winnerName,
        "scoreLabel" to scoreLabel
    )
}

@Keep
@IgnoreExtraProperties
data class AnnouncementDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val dateLabel: String = "",
    val category: String = "EVENT",
    val isImportant: Boolean = false,
    val isPublished: Boolean = true,
    val scheduledAtLabel: String? = null,
    val imageKey: String? = null,
    val imageData: String? = null,
    val ctaLabel: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = buildMap {
        put("title", title)
        put("description", description)
        put("dateLabel", dateLabel)
        put("category", category)
        put("isImportant", isImportant)
        put("isPublished", isPublished)
        if (!scheduledAtLabel.isNullOrBlank()) put("scheduledAtLabel", scheduledAtLabel)
        if (!imageKey.isNullOrBlank()) put("imageKey", imageKey)
        if (!imageData.isNullOrBlank()) put("imageData", imageData)
        if (!ctaLabel.isNullOrBlank()) put("ctaLabel", ctaLabel)
        put("createdAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class GymConfigDoc(
    @DocumentId val id: String = "",
    val gymId: String = "",
    val gymName: String = "",
    val staticEntranceCode: String = "",
    val rotationWindowSeconds: Long = 120L,
    val gymLatitude: Double? = null,
    val gymLongitude: Double? = null,
    val allowedRadiusMeters: Double? = null,
    val isQrEnabled: Boolean = true,
    val allowStaticFallback: Boolean = true,
    val qrVersion: Long = 1L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = buildMap {
        put("gymId", gymId)
        put("gymName", gymName)
        put("staticEntranceCode", staticEntranceCode)
        put("rotationWindowSeconds", rotationWindowSeconds)
        if (gymLatitude != null) put("gymLatitude", gymLatitude)
        if (gymLongitude != null) put("gymLongitude", gymLongitude)
        if (allowedRadiusMeters != null) put("allowedRadiusMeters", allowedRadiusMeters)
        put("isQrEnabled", isQrEnabled)
        put("allowStaticFallback", allowStaticFallback)
        put("qrVersion", qrVersion)
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ReferralRecordDoc(
    @DocumentId val id: String = "",
    val referrerUserId: String? = null,
    val referrerCode: String = "",
    val referredUserId: String = "",
    val referredName: String = "",
    val status: String = "PENDING_VERIFICATION",
    val isVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        if (!referrerUserId.isNullOrBlank()) put("referrerUserId", referrerUserId)
        put("referrerCode", referrerCode)
        put("referredUserId", referredUserId)
        put("referredName", referredName)
        put("status", "PENDING_VERIFICATION")
        put("isVerified", false)
        put("createdAt", FieldValue.serverTimestamp())
    }

    fun toAdminUpdateMap(approved: Boolean, resolvedReferrerUid: String?): Map<String, Any> = buildMap {
        val refUid = resolvedReferrerUid ?: referrerUserId
        if (!refUid.isNullOrBlank()) put("referrerUserId", refUid)
        put("referrerCode", referrerCode)
        put("referredUserId", referredUserId)
        put("referredName", referredName)
        put("status", if (approved) "VERIFIED" else "REJECTED")
        put("isVerified", approved)
        put("createdAt", createdAt ?: FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class AppConfigDoc(
    @DocumentId val id: String = "",
    val latestVersion: String = "1.0.0",
    val releaseDate: String = "",
    val releaseHighlights: List<String> = emptyList(),
    val githubRepo: String? = null,
    val downloadUrl: String? = null
) {
    fun toWriteMap(): Map<String, Any> = buildMap {
        put("latestVersion", latestVersion)
        put("releaseDate", releaseDate)
        put("releaseHighlights", releaseHighlights)
        if (!githubRepo.isNullOrBlank()) put("githubRepo", githubRepo)
        if (!downloadUrl.isNullOrBlank()) put("downloadUrl", downloadUrl)
    }
}

@Keep
@IgnoreExtraProperties
data class CompetitionConfigDoc(
    @DocumentId val id: String = "",
    val categoryId: String = "",
    val title: String = "",
    val periodLabel: String = "",
    val targetDescription: String = "",
    val targetValue: Long = 0L,
    val rewardTitle: String = "",
    val rewardDescription: String? = null,
    val isActive: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = buildMap {
        put("categoryId", categoryId)
        put("title", title)
        put("periodLabel", periodLabel)
        put("targetDescription", targetDescription)
        put("targetValue", targetValue)
        put("rewardTitle", rewardTitle)
        if (!rewardDescription.isNullOrBlank()) put("rewardDescription", rewardDescription)
        put("isActive", isActive)
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class PromotionalOfferDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val badgeText: String = "SPECIAL OFFER",
    val discountCode: String? = null,
    val validUntilLabel: String = "",
    val targetAudience: String = "ALL_MEMBERS",
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = buildMap {
        put("title", title)
        put("subtitle", subtitle)
        put("badgeText", badgeText)
        if (!discountCode.isNullOrBlank()) put("discountCode", discountCode)
        put("validUntilLabel", validUntilLabel)
        put("targetAudience", targetAudience)
        put("isActive", isActive)
        put("createdAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class BroadcastNotificationDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "GENERAL",
    val audience: String = "ALL_MEMBERS",
    val isUrgent: Boolean = false,
    val createdByAdminUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = mapOf(
        "title" to title,
        "message" to message,
        "type" to type,
        "audience" to audience,
        "isUrgent" to isUrgent,
        "createdByAdminUid" to createdByAdminUid,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class QrSecurityEventDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val memberCode: String? = null,
    val eventType: String = "INVALID_CODE",
    val reason: String = "",
    val rawCodePrefix: String? = null,
    val distanceMeters: Double? = null,
    val reviewed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("memberName", memberName)
        if (!memberCode.isNullOrBlank()) put("memberCode", memberCode)
        put("eventType", eventType)
        put("reason", reason)
        if (!rawCodePrefix.isNullOrBlank()) put("rawCodePrefix", rawCodePrefix)
        if (distanceMeters != null) put("distanceMeters", distanceMeters)
        put("reviewed", false)
        put("createdAt", FieldValue.serverTimestamp())
    }

    fun toMarkReviewedMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("memberName", memberName)
        if (!memberCode.isNullOrBlank()) put("memberCode", memberCode)
        put("eventType", eventType)
        put("reason", reason)
        if (!rawCodePrefix.isNullOrBlank()) put("rawCodePrefix", rawCodePrefix)
        if (distanceMeters != null) put("distanceMeters", distanceMeters)
        put("reviewed", true)
        put("createdAt", createdAt ?: FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class AdminAuditLogDoc(
    @DocumentId val id: String = "",
    val adminUserId: String = "",
    val adminEmail: String = "",
    val actionType: String = "",
    val targetId: String = "",
    val summary: String = "",
    val details: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("adminUserId", adminUserId)
        put("adminEmail", adminEmail)
        put("actionType", actionType)
        put("targetId", targetId)
        put("summary", summary)
        if (!details.isNullOrBlank()) put("details", details)
        put("createdAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ClubChatMessageDoc(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderStreakDays: Long = 0L,
    val text: String = "",
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToSnippet: String? = null,
    val imageData: String? = null,
    val workoutCardSummary: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val editedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
) {
    fun toCreateMap(expiresAtDate: Date): Map<String, Any> = buildMap {
        put("senderId", senderId)
        put("senderName", senderName)
        put("senderStreakDays", senderStreakDays)
        put("text", text)
        if (!replyToId.isNullOrBlank()) put("replyToId", replyToId.take(128))
        if (!replyToSender.isNullOrBlank()) put("replyToSender", replyToSender.take(80))
        if (!replyToSnippet.isNullOrBlank()) put("replyToSnippet", replyToSnippet.take(160))
        if (!imageData.isNullOrBlank()) put("imageData", imageData)
        if (!workoutCardSummary.isNullOrBlank()) put("workoutCardSummary", workoutCardSummary.take(220))
        if (reactions.isNotEmpty()) put("reactions", reactions)
        put("createdAt", FieldValue.serverTimestamp())
        put("expiresAt", Timestamp(expiresAtDate))
    }
}

@Keep
@IgnoreExtraProperties
data class ClubRoomMetaDoc(
    @DocumentId val id: String = "",
    val roomId: String = "lounge",
    val pinnedMessageId: String? = null,
    val pinnedPreviewText: String? = null,
    val pinnedByUid: String? = null,
    val pinnedByName: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThreadDoc(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    val lastReadAtByUser: Map<String, Timestamp> = emptyMap(),
    val typingByUser: Map<String, Timestamp> = emptyMap(),
    val pinnedMessageId: String? = null,
    val pinnedPreviewText: String? = null,
    val pinnedByUid: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(senderUid: String): Map<String, Any> = mapOf(
        "participantUids" to participantUids,
        "participantNames" to participantNames,
        "lastMessageText" to lastMessageText,
        "lastSenderId" to lastSenderId,
        "lastReadAtByUser" to mapOf(senderUid to FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class DirectChatMessageDoc(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToSnippet: String? = null,
    val imageData: String? = null,
    val workoutCardSummary: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val editedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
) {
    fun toCreateMap(expiresAtDate: Date): Map<String, Any> = buildMap {
        put("participantUids", participantUids)
        put("senderId", senderId)
        put("senderName", senderName)
        put("text", text)
        if (!replyToId.isNullOrBlank()) put("replyToId", replyToId.take(128))
        if (!replyToSender.isNullOrBlank()) put("replyToSender", replyToSender.take(80))
        if (!replyToSnippet.isNullOrBlank()) put("replyToSnippet", replyToSnippet.take(160))
        if (!imageData.isNullOrBlank()) put("imageData", imageData)
        if (!workoutCardSummary.isNullOrBlank()) put("workoutCardSummary", workoutCardSummary.take(220))
        if (reactions.isNotEmpty()) put("reactions", reactions)
        put("createdAt", FieldValue.serverTimestamp())
        put("expiresAt", Timestamp(expiresAtDate))
    }
}

@Keep
@IgnoreExtraProperties
data class MemberPresenceDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    @get:PropertyName("isOnline")
    @PropertyName("isOnline")
    val isOnline: Boolean = false,
    val activeRoomId: String? = null,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("isOnline", isOnline)
        if (!activeRoomId.isNullOrBlank()) put("activeRoomId", activeRoomId.take(256))
        put("lastActiveAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class UnlockedBadgeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val badgeKey: String = "",
    val tier: String = "BRONZE",
    val unlockedDateLabel: String = "",
    @ServerTimestamp val unlockedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "badgeKey" to badgeKey,
        "tier" to tier,
        "unlockedDateLabel" to unlockedDateLabel,
        "unlockedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ClubStoryDoc(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorAvatarData: String? = null,
    val authorStreakDays: Long = 0L,
    val caption: String = "",
    val durationSeconds: Long = 15L,
    val chunkCount: Long = 1L,
    val likeCount: Long = 0L,
    val likedByMap: Map<String, Boolean> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
) {
    fun toCreateMap(expiresAtDate: Date): Map<String, Any> = buildMap {
        put("authorUid", authorUid)
        put("authorName", authorName)
        if (!authorAvatarData.isNullOrBlank()) put("authorAvatarData", authorAvatarData)
        put("authorStreakDays", authorStreakDays.coerceIn(0L, 3660L))
        put("caption", caption.take(140))
        put("durationSeconds", durationSeconds.coerceIn(1L, 15L))
        put("chunkCount", chunkCount.coerceIn(1L, 12L))
        put("likeCount", 0L)
        put("likedByMap", emptyMap<String, Boolean>())
        put("createdAt", FieldValue.serverTimestamp())
        put("expiresAt", Timestamp(expiresAtDate))
    }
}

@Keep
@IgnoreExtraProperties
data class ClubStoryChunkDoc(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val authorUid: String = "",
    val chunkIndex: Long = 0L,
    val data: String = ""
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "storyId" to storyId,
        "authorUid" to authorUid,
        "chunkIndex" to chunkIndex,
        "data" to data
    )
}

