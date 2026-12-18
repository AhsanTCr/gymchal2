package com.example.remote

import android.content.Context
import com.example.database.DatabaseConfig
import com.example.database.LeaderboardStatDoc
import com.example.database.safeFirebaseAuth
import com.example.database.safeFirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tracks per-member popup impressions/taps and aggregates live + on-demand club-wide
 * analytics (gym check-ins, unique gym attendees, online presence, memberships, and
 * popup conversions) for the Hidden Developer Studio Analytics workspace.
 */
object DeveloperAnalyticsRepository {

    private const val COLLECTION_POPUP_TELEMETRY = "popup_telemetry"
    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    fun recordPopupEventAsync(
        context: Context,
        event: PopupTelemetryEvent,
        detailLabel: String = ""
    ) {
        val appContext = context.applicationContext
        val auth = safeFirebaseAuth(appContext) ?: return
        val currentUser = auth.currentUser ?: return
        val firestore = safeFirebaseFirestore(appContext) ?: return
        val uid = currentUser.uid
        val fallbackName = currentUser.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: currentUser.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Member"

        scope.launch {
            try {
                val memberName = runCatching {
                    val userDoc = firestore.collection("users").document(uid).get().await()
                    userDoc.getString("fullName")?.trim()?.takeIf { it.isNotBlank() } ?: fallbackName
                }.getOrDefault(fallbackName).take(80)

                val docRef = firestore.collection(COLLECTION_POPUP_TELEMETRY).document(uid)
                firestore.runTransaction { tx ->
                    val snap = tx.get(docRef)
                    val prevDonateImp = (snap.getLong("donateImpressions") ?: 0L).toInt().coerceAtLeast(0)
                    val prevTellUsImp = (snap.getLong("tellUsImpressions") ?: 0L).toInt().coerceAtLeast(0)
                    val prevTotalTaps = (snap.getLong("totalPopupTaps") ?: 0L).toInt().coerceAtLeast(0)
                    val prevDonateTaps = (snap.getLong("donateCtaTaps") ?: 0L).toInt().coerceAtLeast(0)
                    val prevWhatsAppTaps = (snap.getLong("whatsAppCtaTaps") ?: 0L).toInt().coerceAtLeast(0)
                    val prevSupportTaps = (snap.getLong("supportLinkTaps") ?: 0L).toInt().coerceAtLeast(0)
                    val prevDismiss = (snap.getLong("dismissTaps") ?: 0L).toInt().coerceAtLeast(0)

                    var nextDonateImp = prevDonateImp
                    var nextTellUsImp = prevTellUsImp
                    var nextTotalTaps = prevTotalTaps
                    var nextDonateTaps = prevDonateTaps
                    var nextWhatsAppTaps = prevWhatsAppTaps
                    var nextSupportTaps = prevSupportTaps
                    var nextDismiss = prevDismiss

                    val actionText = when (event) {
                        PopupTelemetryEvent.DONATE_IMPRESSION -> {
                            nextDonateImp += 1
                            detailLabel.ifBlank { "Viewed Donate Popup" }
                        }
                        PopupTelemetryEvent.TELL_US_IMPRESSION -> {
                            nextTellUsImp += 1
                            detailLabel.ifBlank { "Viewed App Inquiry Popup" }
                        }
                        PopupTelemetryEvent.DONATE_CTA_TAP -> {
                            nextTotalTaps += 1
                            nextDonateTaps += 1
                            detailLabel.ifBlank { "Tapped Donate / Copy" }
                        }
                        PopupTelemetryEvent.WHATSAPP_CTA_TAP -> {
                            nextTotalTaps += 1
                            nextWhatsAppTaps += 1
                            detailLabel.ifBlank { "Tapped WhatsApp CTA" }
                        }
                        PopupTelemetryEvent.SUPPORT_LINK_TAP -> {
                            nextTotalTaps += 1
                            nextSupportTaps += 1
                            detailLabel.ifBlank { "Tapped Creator Link" }
                        }
                        PopupTelemetryEvent.POPUP_DISMISS -> {
                            nextDismiss += 1
                            detailLabel.ifBlank { "Closed Popup" }
                        }
                    }.take(80)

                    val payload = mapOf(
                        "userId" to uid,
                        "memberName" to memberName,
                        "donateImpressions" to nextDonateImp.coerceIn(0, 100000),
                        "tellUsImpressions" to nextTellUsImp.coerceIn(0, 100000),
                        "totalPopupTaps" to nextTotalTaps.coerceIn(0, 100000),
                        "donateCtaTaps" to nextDonateTaps.coerceIn(0, 100000),
                        "whatsAppCtaTaps" to nextWhatsAppTaps.coerceIn(0, 100000),
                        "supportLinkTaps" to nextSupportTaps.coerceIn(0, 100000),
                        "dismissTaps" to nextDismiss.coerceIn(0, 100000),
                        "lastActionLabel" to actionText,
                        "lastInteractedAtMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(docRef, payload)
                    null
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Telemetry must never interrupt member UX
            }
        }
    }

    /**
     * Real-time Firestore multi-listener stream that updates Developer Studio analytics
     * whenever members check in, update presence, earn streaks, change memberships, or interact
     * with popups, and automatically cleans up all listeners on close.
     */
    fun observeDeepClubAnalytics(context: Context): Flow<DeveloperStudioAnalytics> {
        val appContext = context.applicationContext
        val firestore = safeFirebaseFirestore(appContext)
            ?: return flowOf(DeveloperStudioAnalytics(errorMessage = "Firestore is not initialized."))
        if (safeFirebaseAuth(appContext)?.currentUser == null) {
            return flowOf(DeveloperStudioAnalytics(errorMessage = "Sign in to load live club analytics."))
        }

        return callbackFlow {
            var leaderboardDocs = emptyList<LeaderboardStatDoc>()
            var userDocs = emptyList<DocumentSnapshot>()
            var presenceDocs = emptyList<DocumentSnapshot>()
            var telemetryDocs = emptyList<DocumentSnapshot>()
            var attendanceDocs = emptyList<DocumentSnapshot>()
            var membershipDocs = emptyList<DocumentSnapshot>()

            fun emitLatest(errorMsg: String? = null) {
                trySend(
                    buildAnalyticsSnapshot(
                        leaderboardDocs = leaderboardDocs,
                        userDocs = userDocs,
                        presenceDocs = presenceDocs,
                        telemetryDocs = telemetryDocs,
                        attendanceDocs = attendanceDocs,
                        membershipDocs = membershipDocs,
                        errorMessage = errorMsg
                    )
                )
            }

            val registrations = mutableListOf<ListenerRegistration>()

            registrations += firestore.collection("leaderboard_stats")
                .addSnapshotListener { snap, err ->
                    if (snap != null) {
                        leaderboardDocs = snap.toObjects(
                            LeaderboardStatDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        emitLatest()
                    } else if (err != null) {
                        emitLatest(err.localizedMessage)
                    }
                }

            registrations += firestore.collection("users")
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        userDocs = snap.documents
                        emitLatest()
                    }
                }

            registrations += firestore.collection(DatabaseConfig.Collections.PRESENCE)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        presenceDocs = snap.documents
                        emitLatest()
                    }
                }

            registrations += firestore.collection(COLLECTION_POPUP_TELEMETRY)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        telemetryDocs = snap.documents
                        emitLatest()
                    }
                }

            registrations += firestore.collectionGroup("attendance")
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        attendanceDocs = snap.documents
                        emitLatest()
                    }
                }

            registrations += firestore.collectionGroup("memberships")
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        membershipDocs = snap.documents
                        emitLatest()
                    }
                }

            awaitClose {
                registrations.forEach { reg -> runCatching { reg.remove() } }
            }
        }
    }

    suspend fun fetchDeepClubAnalytics(context: Context): DeveloperStudioAnalytics {
        val appContext = context.applicationContext
        val firestore = safeFirebaseFirestore(appContext)
            ?: return DeveloperStudioAnalytics(errorMessage = "Firestore is not initialized.")
        if (safeFirebaseAuth(appContext)?.currentUser == null) {
            return DeveloperStudioAnalytics(errorMessage = "Sign in to load live club analytics.")
        }

        return try {
            val leaderboardDocs = runCatching {
                firestore.collection("leaderboard_stats").get().await()
                    .toObjects(LeaderboardStatDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.getOrDefault(emptyList())

            val userDocs = runCatching {
                firestore.collection("users").get().await().documents
            }.getOrDefault(emptyList())

            val presenceDocs = runCatching {
                firestore.collection(DatabaseConfig.Collections.PRESENCE).get().await().documents
            }.getOrDefault(emptyList())

            val telemetryDocs = runCatching {
                firestore.collection(COLLECTION_POPUP_TELEMETRY).get().await().documents
            }.getOrDefault(emptyList())

            val attendanceDocs = runCatching {
                firestore.collectionGroup("attendance").get().await().documents
            }.getOrDefault(emptyList())

            val membershipDocs = runCatching {
                firestore.collectionGroup("memberships").get().await().documents
            }.getOrDefault(emptyList())

            buildAnalyticsSnapshot(
                leaderboardDocs = leaderboardDocs,
                userDocs = userDocs,
                presenceDocs = presenceDocs,
                telemetryDocs = telemetryDocs,
                attendanceDocs = attendanceDocs,
                membershipDocs = membershipDocs
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DeveloperStudioAnalytics(
                isLoading = false,
                errorMessage = e.localizedMessage ?: "Unable to fetch analytics."
            )
        }
    }

    private fun buildAnalyticsSnapshot(
        leaderboardDocs: List<LeaderboardStatDoc>,
        userDocs: List<DocumentSnapshot>,
        presenceDocs: List<DocumentSnapshot>,
        telemetryDocs: List<DocumentSnapshot>,
        attendanceDocs: List<DocumentSnapshot>,
        membershipDocs: List<DocumentSnapshot>,
        errorMessage: String? = null
    ): DeveloperStudioAnalytics {
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        val onlineSet = presenceDocs.mapNotNull { doc ->
            val isOnline = doc.getBoolean("isOnline") == true
            val uid = doc.getString("userId") ?: doc.id
            if (isOnline && uid.isNotBlank()) uid else null
        }.toSet()

        val telemetryByUid = telemetryDocs.mapNotNull { doc ->
            val uid = (doc.getString("userId") ?: doc.id).takeIf { it.isNotBlank() } ?: return@mapNotNull null
            PopupTelemetryRecord(
                userId = uid,
                memberName = doc.getString("memberName").orEmpty().ifBlank { "Member" },
                donateImpressions = (doc.getLong("donateImpressions") ?: 0L).toInt(),
                tellUsImpressions = (doc.getLong("tellUsImpressions") ?: 0L).toInt(),
                totalPopupTaps = (doc.getLong("totalPopupTaps") ?: 0L).toInt(),
                donateCtaTaps = (doc.getLong("donateCtaTaps") ?: 0L).toInt(),
                whatsAppCtaTaps = (doc.getLong("whatsAppCtaTaps") ?: 0L).toInt(),
                supportLinkTaps = (doc.getLong("supportLinkTaps") ?: 0L).toInt(),
                dismissTaps = (doc.getLong("dismissTaps") ?: 0L).toInt(),
                lastActionLabel = doc.getString("lastActionLabel").orEmpty(),
                lastInteractedAtMs = doc.getLong("lastInteractedAtMs") ?: 0L
            )
        }.associateBy { it.userId }

        val visitsByUid = mutableMapOf<String, Int>()
        val attendedTodayUids = mutableSetOf<String>()
        attendanceDocs.forEach { doc ->
            val uid = doc.getString("userId") ?: doc.reference.parent.parent?.id.orEmpty()
            if (uid.isNotBlank()) {
                visitsByUid[uid] = (visitsByUid[uid] ?: 0) + 1
                val dk = doc.getString("dateKey") ?: doc.id
                if (dk == todayKey) {
                    attendedTodayUids.add(uid)
                }
            }
        }

        var activeMemberships = 0
        var expiringOrOverdue = 0
        membershipDocs.forEach { doc ->
            when (doc.getString("status").orEmpty()) {
                "ACTIVE" -> activeMemberships += 1
                "EXPIRING_SOON", "PAYMENT_OVERDUE", "EXPIRED" -> expiringOrOverdue += 1
            }
        }

        val lbByUid = leaderboardDocs.associateBy { it.userId }
        val userNamesByUid = buildMap<String, Pair<String, String>> {
            userDocs.forEach { doc ->
                val uid = doc.getString("userId") ?: doc.id
                val name = doc.getString("fullName").orEmpty().ifBlank { "Member" }
                val handle = doc.getString("handle").orEmpty()
                put(uid, name to handle)
            }
            leaderboardDocs.forEach { lb ->
                if (!containsKey(lb.userId)) {
                    put(lb.userId, lb.memberName to lb.handle.orEmpty())
                }
            }
        }

        val allUids = (userNamesByUid.keys + visitsByUid.keys + telemetryByUid.keys + onlineSet).distinct()
        val memberRows = allUids.map { uid ->
            val lb = lbByUid[uid]
            val nameHandle = userNamesByUid[uid]
            val tele = telemetryByUid[uid]
            val recordedVisits = (visitsByUid[uid] ?: lb?.monthlyVisits?.toInt() ?: 0)
            MemberGymAnalyticsRow(
                userId = uid,
                memberName = lb?.memberName?.ifBlank { nameHandle?.first ?: tele?.memberName.orEmpty() }
                    ?: nameHandle?.first?.ifBlank { tele?.memberName.orEmpty() }
                    ?: tele?.memberName
                    ?: "Member",
                handle = lb?.handle?.takeIf { it.isNotBlank() } ?: nameHandle?.second.orEmpty(),
                totalVisits = recordedVisits,
                monthlyVisits = (lb?.monthlyVisits?.toInt() ?: recordedVisits),
                currentStreakDays = (lb?.currentStreakDays?.toInt() ?: 0),
                checkedInToday = uid in attendedTodayUids,
                isOnline = uid in onlineSet,
                popupImpressions = tele?.totalImpressions ?: 0,
                popupTaps = tele?.totalPopupTaps ?: 0,
                lastPopupAction = tele?.lastActionLabel.orEmpty()
            )
        }.sortedWith(
            compareByDescending<MemberGymAnalyticsRow> { it.checkedInToday }
                .thenByDescending { it.totalVisits }
                .thenByDescending { it.popupTaps }
                .thenBy { it.memberName.lowercase() }
        )

        val uniqueAttendedCount = memberRows.count { it.totalVisits > 0 || it.monthlyVisits > 0 }
        val totalCheckInsSum = if (attendanceDocs.isNotEmpty()) {
            attendanceDocs.size
        } else {
            leaderboardDocs.sumOf { it.monthlyVisits.toInt() }
        }

        val telemetryValues = telemetryByUid.values
        return DeveloperStudioAnalytics(
            isLoading = false,
            errorMessage = errorMessage,
            lastRefreshedMs = System.currentTimeMillis(),
            totalMembersCount = maxOf(userDocs.size, leaderboardDocs.size, memberRows.size),
            onlineNowCount = onlineSet.size,
            membersAttendedEverCount = maxOf(visitsByUid.size, uniqueAttendedCount),
            checkedInTodayCount = attendedTodayUids.size,
            totalGymCheckInsRecorded = totalCheckInsSum,
            activeMembershipsCount = activeMemberships,
            expiringOrOverdueCount = expiringOrOverdue,
            popupImpressionsCount = telemetryValues.sumOf { it.totalImpressions },
            popupUniqueUsersViewedCount = telemetryValues.count { it.totalImpressions > 0 },
            popupTotalTapsCount = telemetryValues.sumOf { it.totalPopupTaps },
            popupUniqueUsersTappedCount = telemetryValues.count { it.totalPopupTaps > 0 },
            donateCtaTapsCount = telemetryValues.sumOf { it.donateCtaTaps },
            whatsAppCtaTapsCount = telemetryValues.sumOf { it.whatsAppCtaTaps },
            supportLinkTapsCount = telemetryValues.sumOf { it.supportLinkTaps },
            popupDismissCount = telemetryValues.sumOf { it.dismissTaps },
            topStreakDays = (leaderboardDocs.maxOfOrNull { it.longestStreakDays } ?: 0L).toInt(),
            totalVerifiedReferrals = leaderboardDocs.sumOf { it.verifiedReferralsCount.toInt() },
            memberRows = memberRows,
            recentPopupActors = telemetryValues
                .filter { it.totalImpressions > 0 || it.totalPopupTaps > 0 }
                .sortedByDescending { it.lastInteractedAtMs }
                .take(20)
        )
    }
}
