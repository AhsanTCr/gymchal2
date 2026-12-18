package com.example.database

import android.content.Context
import com.example.config.AppConfig
import com.example.utils.NutritionAnalyticsEngine
import com.example.utils.StreakAndLeaderboardEngine
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Cloud Firestore repository for Gymimpulse member features.
 * Always receives a FirebaseFirestore instance configured with R.string.firestore_database_id,
 * or null when FirebaseApp is not initialized (e.g., missing google-services.json).
 */
class MemberFirestoreRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth? = safeFirebaseAuth()
) {
    constructor(context: Context) : this(
        db = safeFirebaseFirestore(context),
        auth = safeFirebaseAuth(context)
    )

    val isFirebaseConfigured: Boolean
        get() = db != null

    private val dateKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val shortDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
    private val monthKeyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.US)

    private val isPausedGuestSession: Boolean
        get() = AppConfig.PAUSE_ACCOUNT_GATE && auth?.currentUser == null

    private fun isPreviewGuestUser(userId: String): Boolean =
        isPausedGuestSession && userId == AppConfig.PREVIEW_GUEST_UID

    private val guestProfileFlow by lazy {
        val joined = shortDateFormat.format(Calendar.getInstance().time)
        MutableStateFlow(
            UserProfileDoc(
                id = AppConfig.PREVIEW_GUEST_UID,
                userId = AppConfig.PREVIEW_GUEST_UID,
                memberCode = "GS-PREVIEW",
                fullName = "GymSlot Member",
                phone = null,
                email = "member@gymslot.fit",
                avatarData = null,
                role = "MEMBER",
                joinedDate = joined,
                fitnessGoal = "Strength & ${AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS}g Daily Protein",
                referralCode = "GP-REF-PREVIEW"
            )
        )
    }

    private val guestMembershipFlow by lazy {
        val startCal = Calendar.getInstance()
        val endCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 30) }
        val startLabel = shortDateFormat.format(startCal.time)
        val endLabel = shortDateFormat.format(endCal.time)
        MutableStateFlow(
            MembershipRecordDoc(
                id = "current",
                userId = AppConfig.PREVIEW_GUEST_UID,
                planName = AppConfig.DEFAULT_PLAN_NAME,
                monthlyFeeUsd = AppConfig.DEFAULT_MONTHLY_FEE_USD,
                membershipStartDate = startLabel,
                cycleStartDate = startLabel,
                cycleEndDate = endLabel,
                nextRenewalDate = endLabel,
                status = "ACTIVE",
                autoRenewEnabled = false
            )
        )
    }

    private val guestPaymentRequestsFlow = MutableStateFlow<List<PaymentRequestDoc>>(emptyList())
    private val guestAttendanceFlow = MutableStateFlow<List<AttendanceRecordDoc>>(emptyList())
    private val guestFoodLogsFlow = MutableStateFlow<List<DailyFoodLogDoc>>(emptyList())
    private val guestSettingsFlow = MutableStateFlow<MemberSettingsDoc?>(
        MemberSettingsDoc(userId = AppConfig.PREVIEW_GUEST_UID)
    )
    private val guestUnlockedBadgesFlow = MutableStateFlow<List<UnlockedBadgeDoc>>(emptyList())
    private val guestClubStoriesFlow = MutableStateFlow<List<ClubStoryDoc>>(emptyList())
    private val guestStoryViewersFlow = MutableStateFlow<Map<String, List<ClubStoryViewerDoc>>>(emptyMap())
    private val guestStoryFiles = mutableMapOf<String, ByteArray>()

    private fun requireDb(): FirebaseFirestore {
        return db ?: throw IllegalStateException(
            "Firebase is not configured for this build. Please add google-services.json."
        )
    }

    private fun requireUserId(): String {
        val currentAuth = auth ?: throw IllegalStateException(
            "Firebase Authentication is not configured for this build."
        )
        return currentAuth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.handleSnapshotErrors(
        operationType: OperationType,
        path: String,
        scopedUid: String?
    ): Flow<T> = catch { error ->
        val fsError = error.findFirestoreException()
        if (fsError == null && error is CancellationException) throw error
        val exceptionToLog = fsError ?: (error as? Exception)
        if (exceptionToLog != null && (scopedUid == null || auth?.currentUser?.uid == scopedUid)) {
            handleFirestoreError(exceptionToLog, operationType, path) { auth }
        }
        throw error
    }

    // --- 1. Member Profile ---

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> {
        if (isPreviewGuestUser(userId)) return guestProfileFlow
        val firestore = db ?: return flowOf(null)
        val path = "users/$userId"
        return firestore.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .handleSnapshotErrors(OperationType.GET, path, userId)
    }

    suspend fun getUserProfile(userId: String): UserProfileDoc? {
        if (isPreviewGuestUser(userId)) return guestProfileFlow.value
        val firestore = db ?: return null
        val docRef = firestore.collection("users").document(userId)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                snap.toObject(UserProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path) { auth }
            throw e
        }
    }

    suspend fun registerMemberProfile(
        fullName: String,
        phone: String?,
        email: String,
        avatarData: String?,
        fitnessGoal: String?,
        referredByCode: String?,
        selectedGymName: String = AppConfig.DEFAULT_CLUB_BRAND_NAME,
        joiningDateMillis: Long? = null
    ): UserProfileDoc {
        val uid = requireUserId()
        val now = Calendar.getInstance()
        val joinCal = Calendar.getInstance().apply {
            if (joiningDateMillis != null && joiningDateMillis > 0L) {
                timeInMillis = joiningDateMillis
            }
        }
        val joinedDate = shortDateFormat.format(joinCal.time)
        val endCal = (joinCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 30) }
        val cycleEndDate = shortDateFormat.format(endCal.time)
        val cleanGymName = selectedGymName.trim().ifBlank { AppConfig.DEFAULT_CLUB_BRAND_NAME }
        val numericSuffix = (1000 + kotlin.math.abs(uid.hashCode()) % 9000)
        val memberCode = "GP-$numericSuffix"
        val referralCode = "GP-REF-$numericSuffix"
        val cleanGoal = fitnessGoal?.trim()?.takeIf { it.isNotBlank() }
            ?: "Strength & ${AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS}g Daily Protein"

        val profile = UserProfileDoc(
            id = uid,
            userId = uid,
            memberCode = memberCode,
            fullName = fullName.trim().ifBlank { "Club Member" },
            phone = phone?.trim()?.takeIf { it.isNotBlank() },
            email = email.trim(),
            avatarData = avatarData,
            role = "MEMBER",
            joinedDate = joinedDate,
            fitnessGoal = cleanGoal,
            referralCode = referralCode,
            referredByCode = referredByCode?.trim()?.takeIf { it.isNotBlank() }
        )

        val firestore = requireDb()
        val userRef = firestore.collection("users").document(uid)
        try {
            userRef.set(profile.toCreateMap()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, userRef.path) { auth }
            throw e
        }

        // Initialize starter EXPIRED membership record (only admin activates paid cycles)
        val membershipRef = userRef.collection("memberships").document("current")
        val existingMembership = runCatching { membershipRef.get().await() }.getOrNull()
        if (existingMembership == null || !existingMembership.exists()) {
            val starterMembership = MembershipRecordDoc(
                userId = uid,
                planName = "$cleanGymName • All-Access".take(80),
                monthlyFeeUsd = AppConfig.DEFAULT_MONTHLY_FEE_USD,
                membershipStartDate = joinedDate,
                cycleStartDate = joinedDate,
                cycleEndDate = cycleEndDate,
                nextRenewalDate = cycleEndDate,
                status = "EXPIRED",
                autoRenewEnabled = false
            )
            try {
                membershipRef.set(starterMembership.toCreateMap()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, membershipRef.path) { auth }
            }
        }

        // Initialize default notification preferences
        val settingsRef = userRef.collection("settings").document("notifications")
        val existingSettings = runCatching { settingsRef.get().await() }.getOrNull()
        if (existingSettings == null || !existingSettings.exists()) {
            val defaultSettings = MemberSettingsDoc(userId = uid)
            try {
                settingsRef.set(defaultSettings.toWriteMap()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, settingsRef.path) { auth }
            }
        }

        // Initialize non-PII public leaderboard record
        val lbRef = firestore.collection("leaderboard_stats").document(uid)
        val existingLb = runCatching { lbRef.get().await() }.getOrNull()
        if (existingLb == null || !existingLb.exists()) {
            val starterLb = LeaderboardStatDoc(
                userId = uid,
                memberName = profile.fullName,
                avatarData = profile.avatarData,
                monthKey = monthKeyFormat.format(now.time)
            )
            try {
                lbRef.set(starterLb.toCreateMap()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, lbRef.path) { auth }
            }
        }

        // Record pending referral if user entered a friend's referral code
        if (!profile.referredByCode.isNullOrBlank()) {
            val referralRef = firestore.collection("referrals").document("ref_$uid")
            val existingRef = runCatching { referralRef.get().await() }.getOrNull()
            if (existingRef == null || !existingRef.exists()) {
                val referralDoc = ReferralRecordDoc(
                    referrerCode = profile.referredByCode,
                    referredUserId = uid,
                    referredName = profile.fullName
                )
                try {
                    referralRef.set(referralDoc.toCreateMap()).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.CREATE, referralRef.path) { auth }
                }
            }
        }

        return profile
    }

    suspend fun updateMemberProfile(
        fullName: String,
        phone: String?,
        avatarData: String?,
        fitnessGoal: String?,
        handle: String? = null,
        bio: String? = null
    ) {
        val normalizedName = fullName.trim().ifBlank { "Club Member" }.take(80)
        val normalizedHandle = handle?.trim()?.removePrefix("@")?.lowercase()
        val normalizedBio = bio?.trim()?.take(90)
        val normalizedPhone = phone?.trim()?.take(32)
        val normalizedGoal = fitnessGoal?.trim()?.takeIf { it.isNotBlank() }?.take(140)

        if (isPausedGuestSession) {
            guestProfileFlow.update { current ->
                current.copy(
                    fullName = normalizedName,
                    handle = normalizedHandle ?: current.handle,
                    bio = normalizedBio ?: current.bio,
                    phone = normalizedPhone ?: current.phone,
                    avatarData = avatarData,
                    fitnessGoal = normalizedGoal ?: current.fitnessGoal
                )
            }
            return
        }
        val firestore = requireDb()
        val uid = requireUserId()
        val docRef = firestore.collection("users").document(uid)
        val updateMap = UserProfileDoc(
            userId = uid,
            fullName = normalizedName,
            handle = normalizedHandle,
            bio = normalizedBio,
            phone = normalizedPhone,
            avatarData = avatarData,
            fitnessGoal = normalizedGoal
        ).toOwnerUpdateMap(
            newFullName = normalizedName,
            newHandle = normalizedHandle,
            newBio = normalizedBio,
            newPhone = normalizedPhone,
            newAvatarData = avatarData,
            newFitnessGoal = normalizedGoal
        )
        try {
            docRef.update(updateMap).await()
            // Sync non-PII display name / avatar to leaderboard_stats if it exists
            val lbRef = firestore.collection("leaderboard_stats").document(uid)
            val lbSnap = runCatching { lbRef.get().await() }.getOrNull()
            if (lbSnap != null && lbSnap.exists()) {
                val lbUpdates = buildMap<String, Any> {
                    put("memberName", normalizedName)
                    if (normalizedHandle != null) put("handle", normalizedHandle)
                    if (normalizedBio != null) put("bio", normalizedBio)
                    if (!avatarData.isNullOrBlank()) put("avatarData", avatarData)
                    put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp())
                }
                lbRef.update(lbUpdates).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path) { auth }
            throw e
        }
    }

    // --- 2. Membership, Payment Requests & Verified Payments ---

    fun observeMembership(userId: String): Flow<MembershipRecordDoc?> {
        if (isPreviewGuestUser(userId)) return guestMembershipFlow
        val firestore = db ?: return flowOf(null)
        val path = "users/$userId/memberships/current"
        return firestore.collection("users").document(userId)
            .collection("memberships").document("current")
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(MembershipRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .handleSnapshotErrors(OperationType.GET, path, userId)
    }

    fun observePaymentHistory(userId: String): Flow<List<PaymentRecordDoc>> {
        if (isPreviewGuestUser(userId)) return flowOf(emptyList())
        val firestore = db ?: return flowOf(emptyList())
        val path = "users/$userId/payments"
        return firestore.collection("users").document(userId)
            .collection("payments")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PaymentRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .handleSnapshotErrors(OperationType.LIST, path, userId)
    }

    fun observePaymentRequests(userId: String): Flow<List<PaymentRequestDoc>> {
        if (isPreviewGuestUser(userId)) return guestPaymentRequestsFlow
        val firestore = db ?: return flowOf(emptyList())
        val path = "users/$userId/payment_requests"
        return firestore.collection("users").document(userId)
            .collection("payment_requests")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PaymentRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .handleSnapshotErrors(OperationType.LIST, path, userId)
    }

    suspend fun submitPaymentRequest(
        memberName: String,
        memberCode: String,
        amountFormatted: String,
        paymentMethod: String,
        referenceNote: String?
    ): String {
        if (isPausedGuestSession) {
            val requestId = "req_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val request = PaymentRequestDoc(
                id = requestId,
                userId = AppConfig.PREVIEW_GUEST_UID,
                memberName = memberName,
                memberCode = memberCode,
                amountFormatted = amountFormatted,
                paymentMethod = paymentMethod,
                referenceNote = referenceNote?.trim()?.takeIf { it.isNotBlank() },
                paymentDateLabel = shortDateFormat.format(Calendar.getInstance().time),
                status = "PENDING_VERIFICATION",
                isVerified = false
            )
            guestPaymentRequestsFlow.update { listOf(request) + it }
            return requestId
        }
        val firestore = requireDb()
        val uid = requireUserId()
        val requestId = "req_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val docRef = firestore.collection("users").document(uid)
            .collection("payment_requests").document(requestId)
        val payload = PaymentRequestDoc(
            userId = uid,
            memberName = memberName,
            memberCode = memberCode,
            amountFormatted = amountFormatted,
            paymentMethod = paymentMethod,
            referenceNote = referenceNote?.trim()?.takeIf { it.isNotBlank() },
            paymentDateLabel = shortDateFormat.format(Calendar.getInstance().time),
            status = "PENDING_VERIFICATION",
            isVerified = false
        ).toCreateMap()

        try {
            docRef.set(payload).await()
            return requestId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path) { auth }
            throw e
        }
    }

    suspend fun updateMembershipDates(
        startDateLabel: String,
        renewalDateLabel: String
    ) {
        if (isPausedGuestSession) {
            guestMembershipFlow.update { current ->
                current.copy(
                    membershipStartDate = startDateLabel,
                    cycleStartDate = startDateLabel,
                    cycleEndDate = renewalDateLabel,
                    nextRenewalDate = renewalDateLabel,
                    status = "ACTIVE"
                )
            }
            return
        }
        val firestore = requireDb()
        val uid = requireUserId()
        val docRef = firestore.collection("users").document(uid)
            .collection("memberships").document("current")
        val existingSnap = runCatching { docRef.get().await() }.getOrNull()
        val existing = if (existingSnap != null && existingSnap.exists()) {
            existingSnap.toObject(MembershipRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
        } else null

        val record = MembershipRecordDoc(
            userId = uid,
            planName = existing?.planName?.ifBlank { AppConfig.DEFAULT_PLAN_NAME } ?: AppConfig.DEFAULT_PLAN_NAME,
            monthlyFeeUsd = existing?.monthlyFeeUsd ?: AppConfig.DEFAULT_MONTHLY_FEE_USD,
            membershipStartDate = startDateLabel,
            cycleStartDate = startDateLabel,
            cycleEndDate = renewalDateLabel,
            nextRenewalDate = renewalDateLabel,
            status = existing?.status?.takeIf { it == "ACTIVE" || it == "EXPIRING_SOON" } ?: "ACTIVE",
            autoRenewEnabled = existing?.autoRenewEnabled ?: false
        )
        try {
            docRef.set(record.toCreateMap()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path) { auth }
            throw e
        }
    }

    suspend fun markMembershipPaid() {
        val now = Calendar.getInstance()
        val todayLabel = shortDateFormat.format(now.time)
        val oneMonthLaterLabel = shortDateFormat.format(
            (now.clone() as Calendar).apply { add(Calendar.MONTH, 1) }.time
        )

        if (isPausedGuestSession) {
            guestMembershipFlow.update { current ->
                val endParsed = runCatching { shortDateFormat.parse(current.cycleEndDate) }.getOrNull()
                val hasFutureEnd = endParsed != null && endParsed.time > now.timeInMillis
                current.copy(
                    membershipStartDate = current.membershipStartDate.ifBlank { todayLabel },
                    cycleStartDate = if (hasFutureEnd) current.cycleStartDate else todayLabel,
                    cycleEndDate = if (hasFutureEnd) current.cycleEndDate else oneMonthLaterLabel,
                    nextRenewalDate = if (hasFutureEnd) current.nextRenewalDate else oneMonthLaterLabel,
                    status = "ACTIVE"
                )
            }
            return
        }

        val firestore = requireDb()
        val uid = requireUserId()
        val docRef = firestore.collection("users").document(uid)
            .collection("memberships").document("current")
        val existingSnap = runCatching { docRef.get().await() }.getOrNull()
        val existing = if (existingSnap != null && existingSnap.exists()) {
            existingSnap.toObject(MembershipRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
        } else null

        val existingEnd = existing?.cycleEndDate?.let { runCatching { shortDateFormat.parse(it) }.getOrNull() }
        val hasFutureEnd = existingEnd != null && existingEnd.time > now.timeInMillis

        val record = MembershipRecordDoc(
            userId = uid,
            planName = existing?.planName?.ifBlank { AppConfig.DEFAULT_PLAN_NAME } ?: AppConfig.DEFAULT_PLAN_NAME,
            monthlyFeeUsd = existing?.monthlyFeeUsd ?: AppConfig.DEFAULT_MONTHLY_FEE_USD,
            membershipStartDate = existing?.membershipStartDate?.ifBlank { todayLabel } ?: todayLabel,
            cycleStartDate = if (hasFutureEnd) existing!!.cycleStartDate else todayLabel,
            cycleEndDate = if (hasFutureEnd) existing!!.cycleEndDate else oneMonthLaterLabel,
            nextRenewalDate = if (hasFutureEnd) existing!!.nextRenewalDate else oneMonthLaterLabel,
            status = "ACTIVE",
            autoRenewEnabled = existing?.autoRenewEnabled ?: false
        )
        try {
            docRef.set(record.toCreateMap()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path) { auth }
            throw e
        }
    }

    // --- 3. Common Entrance QR Attendance ---

    fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecordDoc>> {
        if (isPreviewGuestUser(userId)) return guestAttendanceFlow
        val firestore = db ?: return flowOf(emptyList())
        val path = "users/$userId/attendance"
        return firestore.collection("users").document(userId)
            .collection("attendance")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AttendanceRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.dateKey }
            }
            .handleSnapshotErrors(OperationType.LIST, path, userId)
    }

    suspend fun recordDailyEntranceAttendance(
        dateKey: String,
        gymCode: String,
        verificationToken: String,
        zoneLabel: String,
        memberNameForLeaderboard: String,
        avatarDataForLeaderboard: String?
    ): AttendanceRecordDoc {
        if (isPausedGuestSession) {
            if (guestAttendanceFlow.value.any { it.dateKey == dateKey }) {
                throw IllegalStateException("You have already checked in today ($dateKey).")
            }
            val now = Calendar.getInstance()
            val record = AttendanceRecordDoc(
                id = dateKey,
                userId = AppConfig.PREVIEW_GUEST_UID,
                dateKey = dateKey,
                dateLabel = shortDateFormat.format(now.time),
                checkInTime = timeFormat.format(now.time),
                zoneLabel = zoneLabel,
                gymCode = gymCode,
                verificationToken = verificationToken,
                verifiedViaCommonQr = true
            )
            guestAttendanceFlow.update { (listOf(record) + it).sortedByDescending { rec -> rec.dateKey } }
            return record
        }
        val firestore = requireDb()
        val uid = requireUserId()
        val now = Calendar.getInstance()
        val dateLabel = shortDateFormat.format(now.time)
        val checkInTime = timeFormat.format(now.time)

        val attCollection = firestore.collection("users").document(uid).collection("attendance")
        val docRef = attCollection.document(dateKey)

        // Pre-check to fail cleanly before write if doc already exists for today
        val existingSnap = try {
            docRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path) { auth }
            throw e
        }

        if (existingSnap.exists()) {
            throw IllegalStateException("You have already checked in today ($dateKey).")
        }

        val record = AttendanceRecordDoc(
            id = dateKey,
            userId = uid,
            dateKey = dateKey,
            dateLabel = dateLabel,
            checkInTime = checkInTime,
            zoneLabel = zoneLabel,
            gymCode = gymCode,
            verificationToken = verificationToken,
            verifiedViaCommonQr = true
        )

        try {
            docRef.set(record.toCreateMap()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path) { auth }
            throw e
        }

        // Recompute metrics from real attendance docs and sync non-PII leaderboard_stats/{uid}
        val allRecords = runCatching {
            attCollection.get().await().toObjects(AttendanceRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
        }.getOrElse { listOf(record) }

        val metrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(allRecords, now)
        syncAttendanceToLeaderboard(
            uid = uid,
            memberName = memberNameForLeaderboard,
            avatarData = avatarDataForLeaderboard,
            currentStreakDays = metrics.currentStreakDays,
            longestStreakDays = metrics.longestStreakDays,
            monthlyVisits = metrics.monthlyVisits,
            weeklyTargetMetWeeks = metrics.weeklyTargetMetWeeks,
            monthKey = monthKeyFormat.format(now.time)
        )

        return record
    }

    private suspend fun syncAttendanceToLeaderboard(
        uid: String,
        memberName: String,
        avatarData: String?,
        currentStreakDays: Int,
        longestStreakDays: Int,
        monthlyVisits: Int,
        weeklyTargetMetWeeks: Int,
        monthKey: String
    ) {
        val firestore = db ?: return
        val lbRef = firestore.collection("leaderboard_stats").document(uid)
        val snap = runCatching { lbRef.get().await() }.getOrNull()
        if (snap != null && snap.exists()) {
            val existing = snap.toObject(LeaderboardStatDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            // Respect rule cap: at most +3 step per update (allows weekend Sunday holiday +1 bridge)
            val safeStreak = if (existing != null) {
                currentStreakDays.coerceAtMost(existing.currentStreakDays.toInt() + 3)
            } else currentStreakDays
            val safeMonthly = if (existing != null) {
                monthlyVisits.coerceAtMost(existing.monthlyVisits.toInt() + 1)
            } else monthlyVisits
            val safeLongest = maxOf(longestStreakDays, existing?.longestStreakDays?.toInt() ?: 0)
            val updates = buildMap<String, Any> {
                put("memberName", memberName.ifBlank { existing?.memberName ?: "Club Member" })
                if (!avatarData.isNullOrBlank()) put("avatarData", avatarData)
                put("currentStreakDays", safeStreak.toLong())
                put("longestStreakDays", safeLongest.toLong())
                put("monthlyVisits", safeMonthly.toLong())
                put("weeklyTargetMetWeeks", weeklyTargetMetWeeks.toLong())
                put("healthyHabitsScore", existing?.healthyHabitsScore ?: 0L)
                put("monthKey", monthKey)
                put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp())
            }
            try {
                lbRef.update(updates).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, lbRef.path) { auth }
            }
        } else {
            val doc = LeaderboardStatDoc(
                userId = uid,
                memberName = memberName.ifBlank { "Club Member" },
                avatarData = avatarData,
                currentStreakDays = currentStreakDays.toLong(),
                longestStreakDays = longestStreakDays.toLong(),
                monthlyVisits = monthlyVisits.toLong(),
                weeklyTargetMetWeeks = weeklyTargetMetWeeks.toLong(),
                healthyHabitsScore = 0L,
                verifiedReferralsCount = 0L,
                isMonthlyWinner = false,
                monthKey = monthKey
            )
            try {
                lbRef.set(doc.toCreateMap()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, lbRef.path) { auth }
            }
        }
    }

    // --- 4. Daily Food & Nutrition Logs ---

    fun observeFoodLogs(userId: String): Flow<List<DailyFoodLogDoc>> {
        if (isPreviewGuestUser(userId)) return guestFoodLogsFlow
        val firestore = db ?: return flowOf(emptyList())
        val path = "users/$userId/food_logs"
        return firestore.collection("users").document(userId)
            .collection("food_logs")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(DailyFoodLogDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.dateKey }
            }
            .handleSnapshotErrors(OperationType.LIST, path, userId)
    }

    suspend fun saveDailyFoodLog(
        dateKey: String,
        dateLabel: String,
        servingsByFood: Map<String, Int>,
        allLogsMapForScore: Map<String, DailyFoodLogDoc>,
        memberNameForLeaderboard: String,
        waterGlasses: Int? = null,
        proteinGoalGrams: Int = AppConfig.DEFAULT_PROTEIN_GOAL_GRAMS
    ) {
        val preservedWater = (waterGlasses?.toLong()
            ?: allLogsMapForScore[dateKey]?.waterGlasses
            ?: 0L).coerceIn(0L, 24L)
        if (isPausedGuestSession) {
            val (protein, calories, foodsCount) = NutritionAnalyticsEngine.calculateTotals(servingsByFood)
            val takenIds = servingsByFood.filterValues { it > 0 }.keys.sorted()
            val servingsLongMap = servingsByFood.filterValues { it > 0 }.mapValues { it.value.toLong() }
            val doc = DailyFoodLogDoc(
                id = dateKey,
                userId = AppConfig.PREVIEW_GUEST_UID,
                dateKey = dateKey,
                dateLabel = dateLabel,
                takenFoodIds = takenIds,
                servingsByFood = servingsLongMap,
                totalProteinGrams = protein.toLong(),
                totalCalories = calories.toLong(),
                foodsCount = foodsCount.toLong(),
                waterGlasses = preservedWater
            )
            guestFoodLogsFlow.update { current ->
                (current.filterNot { it.dateKey == dateKey } + doc).sortedByDescending { it.dateKey }
            }
            return
        }
        val firestore = requireDb()
        val uid = requireUserId()
        val (protein, calories, foodsCount) = NutritionAnalyticsEngine.calculateTotals(servingsByFood)
        val takenIds = servingsByFood.filterValues { it > 0 }.keys.sorted()
        val servingsLongMap = servingsByFood.filterValues { it > 0 }.mapValues { it.value.toLong() }

        val doc = DailyFoodLogDoc(
            id = dateKey,
            userId = uid,
            dateKey = dateKey,
            dateLabel = dateLabel,
            takenFoodIds = takenIds,
            servingsByFood = servingsLongMap,
            totalProteinGrams = protein.toLong(),
            totalCalories = calories.toLong(),
            foodsCount = foodsCount.toLong(),
            waterGlasses = preservedWater
        )

        val docRef = firestore.collection("users").document(uid)
            .collection("food_logs").document(dateKey)

        try {
            docRef.set(doc.toWriteMap()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path) { auth }
            throw e
        }

        // Sync updated healthy habits score to public leaderboard
        val updatedMap = allLogsMapForScore.toMutableMap().apply { put(dateKey, doc) }
        val newHabitsScore = NutritionAnalyticsEngine.calculateHealthyHabitsScore(
            logsByDateKey = updatedMap,
            goalGrams = proteinGoalGrams.coerceIn(40, 400)
        )
        val lbRef = firestore.collection("leaderboard_stats").document(uid)
        val lbSnap = runCatching { lbRef.get().await() }.getOrNull()
        if (lbSnap != null && lbSnap.exists()) {
            try {
                lbRef.update(
                    mapOf(
                        "healthyHabitsScore" to newHabitsScore.toLong(),
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, lbRef.path) { auth }
            }
        } else {
            val newLb = LeaderboardStatDoc(
                userId = uid,
                memberName = memberNameForLeaderboard.ifBlank { "Club Member" },
                healthyHabitsScore = newHabitsScore.toLong(),
                monthKey = monthKeyFormat.format(Calendar.getInstance().time)
            )
            try {
                lbRef.set(newLb.toCreateMap()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, lbRef.path) { auth }
            }
        }
    }

    suspend fun saveDailyWaterGlasses(
        dateKey: String,
        dateLabel: String,
        waterGlasses: Int,
        currentTodayLog: DailyFoodLogDoc?
    ) {
        val clampedWater = waterGlasses.coerceIn(0, 24).toLong()
        if (isPausedGuestSession) {
            val base = currentTodayLog ?: DailyFoodLogDoc(
                id = dateKey,
                userId = AppConfig.PREVIEW_GUEST_UID,
                dateKey = dateKey,
                dateLabel = dateLabel
            )
            val updated = base.copy(waterGlasses = clampedWater)
            guestFoodLogsFlow.update { current ->
                (current.filterNot { it.dateKey == dateKey } + updated).sortedByDescending { it.dateKey }
            }
            return
        }
        val firestore = requireDb()
        val uid = requireUserId()
        val docRef = firestore.collection("users").document(uid)
            .collection("food_logs").document(dateKey)

        try {
            val existsOnServer = currentTodayLog != null ||
                (runCatching { docRef.get().await().exists() }.getOrDefault(false))
            if (existsOnServer) {
                docRef.update(
                    mapOf(
                        "waterGlasses" to clampedWater,
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val initialDoc = DailyFoodLogDoc(
                    id = dateKey,
                    userId = uid,
                    dateKey = dateKey,
                    dateLabel = dateLabel,
                    waterGlasses = clampedWater
                )
                docRef.set(initialDoc.toWriteMap()).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path) { auth }
            throw e
        }
    }

    // --- 5. Member Notification & Reminder Settings ---

    fun observeMemberSettings(userId: String): Flow<MemberSettingsDoc?> {
        if (isPreviewGuestUser(userId)) return guestSettingsFlow
        val firestore = db ?: return flowOf(null)
        val path = "users/$userId/settings/notifications"
        return firestore.collection("users").document(userId)
            .collection("settings").document("notifications")
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(MemberSettingsDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .handleSnapshotErrors(OperationType.GET, path, userId)
    }

    suspend fun saveMemberSettings(settings: MemberSettingsDoc) {
        if (isPausedGuestSession) {
            guestSettingsFlow.value = settings.copy(userId = AppConfig.PREVIEW_GUEST_UID)
            return
        }
        val firestore = requireDb()
        val uid = requireUserId()
        val docRef = firestore.collection("users").document(uid)
            .collection("settings").document("notifications")
        val normalized = settings.copy(userId = uid)
        try {
            docRef.set(normalized.toWriteMap()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path) { auth }
            throw e
        }
    }

    // --- 6. Public Club Leaderboards, Announcements, Gym Config & App Config ---

    fun observeLeaderboardStats(): Flow<List<LeaderboardStatDoc>> {
        val path = "leaderboard_stats"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(LeaderboardStatDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    suspend fun syncFreshLeaderboardData() {
        val firestore = (if (isPausedGuestSession) null else db) ?: return
        val source = com.google.firebase.firestore.Source.SERVER
        runCatching {
            firestore.collection("leaderboard_stats").get(source).await()
        }
        runCatching {
            firestore.collection("competition_configs").get(source).await()
        }
        runCatching {
            firestore.collection("leaderboard_history").get(source).await()
        }
    }

    suspend fun syncFreshHomeData(userId: String) {
        val firestore = (if (isPausedGuestSession) null else db) ?: return
        val source = com.google.firebase.firestore.Source.SERVER
        runCatching {
            firestore.collection("users").document(userId).get(source).await()
        }
        runCatching {
            firestore.collection("users").document(userId).collection("attendance").get(source).await()
        }
        runCatching {
            firestore.collection("leaderboard_stats").get(source).await()
        }
        runCatching {
            firestore.collection("announcements").get(source).await()
        }
    }

    fun observeLeaderboardHistory(): Flow<List<LeaderboardHistoryDoc>> {
        val path = "leaderboard_history"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(LeaderboardHistoryDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.monthKey }
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    fun observeAnnouncements(): Flow<List<AnnouncementDoc>> {
        val path = "announcements"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(AnnouncementDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                            .filter { it.isPublished }
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    fun observeCompetitionConfigs(): Flow<List<CompetitionConfigDoc>> {
        val path = "competition_configs"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(CompetitionConfigDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    fun observePromotionalOffers(): Flow<List<PromotionalOfferDoc>> {
        val path = "promotional_offers"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(PromotionalOfferDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                            .filter { it.isActive }
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    fun observeBroadcastNotifications(): Flow<List<BroadcastNotificationDoc>> {
        val path = "notifications_broadcast"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(BroadcastNotificationDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    fun observeGymConfig(): Flow<GymConfigDoc?> {
        val path = "gym_config/main_entrance"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(null)
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection("gym_config").document("main_entrance")
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) snap.toObject(GymConfigDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                        else null
                    }
                    .handleSnapshotErrors(OperationType.GET, path, null)
            )
        }
    }

    fun observeAppConfig(): Flow<AppConfigDoc?> {
        val path = "app_config/current"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(null)
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection("app_config").document("current")
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) snap.toObject(AppConfigDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                        else null
                    }
                    .handleSnapshotErrors(OperationType.GET, path, null)
            )
        }
    }

    suspend fun logQrSecurityEvent(
        memberName: String,
        memberCode: String?,
        eventType: String,
        reason: String,
        rawCodePrefix: String?,
        distanceMeters: Double?
    ) {
        val firestore = db ?: return
        val uid = auth?.currentUser?.uid ?: return
        val eventId = "qre_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val docRef = firestore.collection("qr_security_events").document(eventId)
        val payload = QrSecurityEventDoc(
            id = eventId,
            userId = uid,
            memberName = memberName.ifBlank { "Member" }.take(80),
            memberCode = memberCode?.take(32),
            eventType = eventType,
            reason = reason.take(260),
            rawCodePrefix = rawCodePrefix?.take(64),
            distanceMeters = distanceMeters,
            reviewed = false
        ).toCreateMap()
        runCatching { docRef.set(payload).await() }
    }

    fun observeMyReferrals(userId: String): Flow<List<ReferralRecordDoc>> {
        if (isPreviewGuestUser(userId)) return flowOf(emptyList())
        val firestore = db ?: return flowOf(emptyList())
        val path = "referrals"
        return firestore.collection(path)
            .whereEqualTo("referrerUserId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ReferralRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .handleSnapshotErrors(OperationType.LIST, path, userId)
    }

    suspend fun getGymConfig(): GymConfigDoc? {
        if (isPausedGuestSession) return null
        val firestore = db ?: return null
        requireUserId()
        val docRef = firestore.collection("gym_config").document("main_entrance")
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) snap.toObject(GymConfigDoc::class.java) else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Non-fatal fallback to AppConfig defaults when admin hasn't provisioned gym_config doc yet
            if ((e as? FirebaseFirestoreException)?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                handleFirestoreError(e, OperationType.GET, docRef.path) { auth }
            }
            null
        }
    }

    suspend fun getAppConfig(): AppConfigDoc? {
        if (isPausedGuestSession) return null
        val firestore = db ?: return null
        requireUserId()
        val docRef = firestore.collection("app_config").document("current")
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) snap.toObject(AppConfigDoc::class.java) else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if ((e as? FirebaseFirestoreException)?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                handleFirestoreError(e, OperationType.GET, docRef.path) { auth }
            }
            null
        }
    }

    // ============================================================================================
    // Member Chat Hub (Storage-Safe Club Lounge + 1-on-1 Direct Messages)
    // ============================================================================================

    fun canonicalChatThreadId(uidA: String, uidB: String): String {
        val sorted = sortedParticipantUids(uidA, uidB)
        return "${sorted[0]}_${sorted[1]}"
    }

    private fun sortedParticipantUids(uidA: String, uidB: String): List<String> {
        return if (uidA <= uidB) listOf(uidA, uidB) else listOf(uidB, uidA)
    }

    private fun sanitizeChatDisplayName(raw: String, fallback: String = "Club Member"): String {
        val clean = raw.trim().replace(Regex("\\s+"), " ").ifBlank { fallback }
        val sized = if (clean.length < 2) "$clean Member" else clean
        return sized.take(80)
    }

    fun observeClubChatMessages(limit: Long = 60L): Flow<List<ClubChatMessageDoc>> {
        val path = DatabaseConfig.Collections.CLUB_CHAT_MESSAGES
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .orderBy("createdAt", Query.Direction.ASCENDING)
                    .limitToLast(limit)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(ClubChatMessageDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    suspend fun loadEarlierClubChatMessages(
        oldestCreatedAt: Timestamp,
        limit: Long = 40L
    ): Result<List<ClubChatMessageDoc>> {
        if (isPausedGuestSession) return Result.success(emptyList())
        val path = DatabaseConfig.Collections.CLUB_CHAT_MESSAGES
        return try {
            val firestore = requireDb()
            requireUserId()
            val snapshot = firestore.collection(path)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .endBefore(oldestCreatedAt)
                .limitToLast(limit)
                .get()
                .await()
            val docs = snapshot.toObjects(ClubChatMessageDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            Result.success(docs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun sendClubChatMessage(
        senderName: String,
        senderStreakDays: Int,
        text: String,
        replyToId: String? = null,
        replyToSender: String? = null,
        replyToSnippet: String? = null,
        imageData: String? = null,
        workoutCardSummary: String? = null
    ): Result<Unit> {
        val trimmed = text.trim()
        val hasAttachment = !imageData.isNullOrBlank() || !workoutCardSummary.isNullOrBlank()
        if ((trimmed.isEmpty() && !hasAttachment) || trimmed.length > 500) {
            return Result.failure(IllegalArgumentException("Message must be 1 to 500 characters or attach media."))
        }
        val path = DatabaseConfig.Collections.CLUB_CHAT_MESSAGES
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val docId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = firestore.collection(path).document(docId)
            val expiresAtDate = Date(System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000)
            val payload = ClubChatMessageDoc(
                senderId = uid,
                senderName = sanitizeChatDisplayName(senderName),
                senderStreakDays = senderStreakDays.coerceIn(0, 3660).toLong(),
                text = trimmed,
                replyToId = replyToId?.takeIf { it.isNotBlank() }?.take(128),
                replyToSender = replyToSender?.takeIf { it.isNotBlank() }?.take(80),
                replyToSnippet = replyToSnippet?.takeIf { it.isNotBlank() }?.take(160),
                imageData = imageData?.takeIf { it.isNotBlank() },
                workoutCardSummary = workoutCardSummary?.takeIf { it.isNotBlank() }?.take(220)
            ).toCreateMap(expiresAtDate)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun editClubChatMessage(messageId: String, newText: String): Result<Unit> {
        val trimmed = newText.trim()
        if (trimmed.isEmpty() || trimmed.length > 500) {
            return Result.failure(IllegalArgumentException("Edited text must be 1 to 500 characters."))
        }
        val path = "${DatabaseConfig.Collections.CLUB_CHAT_MESSAGES}/$messageId"
        return try {
            val firestore = requireDb()
            requireUserId()
            firestore.collection(DatabaseConfig.Collections.CLUB_CHAT_MESSAGES)
                .document(messageId)
                .update(
                    mapOf(
                        "text" to trimmed,
                        "editedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun toggleClubChatReaction(messageId: String, emoji: String?): Result<Unit> {
        val path = "${DatabaseConfig.Collections.CLUB_CHAT_MESSAGES}/$messageId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val docRef = firestore.collection(DatabaseConfig.Collections.CLUB_CHAT_MESSAGES).document(messageId)
            val updateValue: Any = if (emoji.isNullOrBlank()) {
                com.google.firebase.firestore.FieldValue.delete()
            } else {
                emoji.take(16)
            }
            docRef.update("reactions.$uid", updateValue).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path) { auth }
            Result.failure(e)
        }
    }

    fun observeClubRoomMeta(): Flow<ClubRoomMetaDoc?> {
        val path = "${DatabaseConfig.Collections.CLUB_ROOM_META}/lounge"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(null)
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(DatabaseConfig.Collections.CLUB_ROOM_META)
                    .document("lounge")
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(ClubRoomMetaDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                        } else {
                            null
                        }
                    }
                    .handleSnapshotErrors(OperationType.GET, path, null)
            )
        }
    }

    suspend fun pinClubChatMessage(
        messageId: String?,
        previewText: String?,
        pinnedByName: String?
    ): Result<Unit> {
        val path = "${DatabaseConfig.Collections.CLUB_ROOM_META}/lounge"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val docRef = firestore.collection(DatabaseConfig.Collections.CLUB_ROOM_META).document("lounge")
            val payload = buildMap<String, Any> {
                put("roomId", "lounge")
                if (!messageId.isNullOrBlank()) {
                    put("pinnedMessageId", messageId.take(128))
                    put("pinnedPreviewText", (previewText ?: "Pinned message").take(200))
                    put("pinnedByUid", uid)
                    if (!pinnedByName.isNullOrBlank()) put("pinnedByName", sanitizeChatDisplayName(pinnedByName))
                }
                put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun deleteClubChatMessage(messageId: String): Result<Unit> {
        val path = "${DatabaseConfig.Collections.CLUB_CHAT_MESSAGES}/$messageId"
        return try {
            val firestore = requireDb()
            requireUserId()
            firestore.collection(DatabaseConfig.Collections.CLUB_CHAT_MESSAGES)
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path) { auth }
            Result.failure(e)
        }
    }

    fun observeMyDirectChatThreads(userId: String): Flow<List<ChatThreadDoc>> {
        if (isPreviewGuestUser(userId)) return flowOf(emptyList())
        val path = DatabaseConfig.Collections.CHAT_THREADS
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .whereArrayContains("participantUids", userId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(ChatThreadDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, userId)
            )
        }
    }

    fun observeDirectMessages(threadId: String, limit: Long = 60L): Flow<List<DirectChatMessageDoc>> {
        val path = "${DatabaseConfig.Collections.CHAT_THREADS}/$threadId/${DatabaseConfig.Collections.CHAT_MESSAGES}"
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(DatabaseConfig.Collections.CHAT_THREADS)
                    .document(threadId)
                    .collection(DatabaseConfig.Collections.CHAT_MESSAGES)
                    .orderBy("createdAt", Query.Direction.ASCENDING)
                    .limitToLast(limit)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(DirectChatMessageDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    suspend fun loadEarlierDirectMessages(
        threadId: String,
        oldestCreatedAt: Timestamp,
        limit: Long = 40L
    ): Result<List<DirectChatMessageDoc>> {
        if (isPausedGuestSession) return Result.success(emptyList())
        val path = "${DatabaseConfig.Collections.CHAT_THREADS}/$threadId/${DatabaseConfig.Collections.CHAT_MESSAGES}"
        return try {
            val firestore = requireDb()
            requireUserId()
            val snapshot = firestore.collection(DatabaseConfig.Collections.CHAT_THREADS)
                .document(threadId)
                .collection(DatabaseConfig.Collections.CHAT_MESSAGES)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .endBefore(oldestCreatedAt)
                .limitToLast(limit)
                .get()
                .await()
            val docs = snapshot.toObjects(DirectChatMessageDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            Result.success(docs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun sendDirectMessage(
        partnerUid: String,
        partnerName: String,
        senderName: String,
        text: String,
        replyToId: String? = null,
        replyToSender: String? = null,
        replyToSnippet: String? = null,
        imageData: String? = null,
        workoutCardSummary: String? = null
    ): Result<Unit> {
        val trimmed = text.trim()
        val hasAttachment = !imageData.isNullOrBlank() || !workoutCardSummary.isNullOrBlank()
        if ((trimmed.isEmpty() && !hasAttachment) || trimmed.length > 500) {
            return Result.failure(IllegalArgumentException("Message must be 1 to 500 characters or attach media."))
        }
        if (partnerUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid recipient."))
        }
        val basePath = DatabaseConfig.Collections.CHAT_THREADS
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            if (partnerUid == uid) {
                return Result.failure(IllegalArgumentException("Choose another club member to message."))
            }
            val participants = sortedParticipantUids(uid, partnerUid)
            val threadId = "${participants[0]}_${participants[1]}"
            val safeSenderName = sanitizeChatDisplayName(senderName)
            val safePartnerName = sanitizeChatDisplayName(partnerName)
            val threadRef = firestore.collection(basePath).document(threadId)
            val msgId = "dm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val msgRef = threadRef.collection(DatabaseConfig.Collections.CHAT_MESSAGES).document(msgId)
            val expiresAtDate = Date(System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000)

            val threadPreview = when {
                trimmed.isNotEmpty() -> trimmed
                !imageData.isNullOrBlank() -> "Photo"
                else -> "Workout Progress"
            }.take(200)

            val msgPayload = DirectChatMessageDoc(
                participantUids = participants,
                senderId = uid,
                senderName = safeSenderName,
                text = trimmed,
                replyToId = replyToId?.takeIf { it.isNotBlank() }?.take(128),
                replyToSender = replyToSender?.takeIf { it.isNotBlank() }?.take(80),
                replyToSnippet = replyToSnippet?.takeIf { it.isNotBlank() }?.take(160),
                imageData = imageData?.takeIf { it.isNotBlank() },
                workoutCardSummary = workoutCardSummary?.takeIf { it.isNotBlank() }?.take(220)
            ).toCreateMap(expiresAtDate)

            val existingThread = runCatching { threadRef.get().await() }.getOrNull()
            firestore.batch().apply {
                if (existingThread != null && existingThread.exists()) {
                    update(
                        threadRef,
                        mapOf(
                            "participantNames" to mapOf(
                                uid to safeSenderName,
                                partnerUid to safePartnerName
                            ),
                            "lastMessageText" to threadPreview,
                            "lastSenderId" to uid,
                            "lastReadAtByUser.$uid" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                            "typingByUser.$uid" to com.google.firebase.firestore.FieldValue.delete(),
                            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val threadPayload = ChatThreadDoc(
                        participantUids = participants,
                        participantNames = mapOf(
                            uid to safeSenderName,
                            partnerUid to safePartnerName
                        ),
                        lastMessageText = threadPreview,
                        lastSenderId = uid
                    ).toCreateMap(uid)
                    set(threadRef, threadPayload)
                }
                set(msgRef, msgPayload)
            }.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath) { auth }
            Result.failure(e)
        }
    }

    suspend fun editDirectMessage(
        threadId: String,
        messageId: String,
        newText: String
    ): Result<Unit> {
        val trimmed = newText.trim()
        if (trimmed.isEmpty() || trimmed.length > 500) {
            return Result.failure(IllegalArgumentException("Edited text must be 1 to 500 characters."))
        }
        val path = "${DatabaseConfig.Collections.CHAT_THREADS}/$threadId/${DatabaseConfig.Collections.CHAT_MESSAGES}/$messageId"
        return try {
            val firestore = requireDb()
            requireUserId()
            firestore.collection(DatabaseConfig.Collections.CHAT_THREADS)
                .document(threadId)
                .collection(DatabaseConfig.Collections.CHAT_MESSAGES)
                .document(messageId)
                .update(
                    mapOf(
                        "text" to trimmed,
                        "editedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun toggleDirectMessageReaction(
        threadId: String,
        messageId: String,
        emoji: String?
    ): Result<Unit> {
        val path = "${DatabaseConfig.Collections.CHAT_THREADS}/$threadId/${DatabaseConfig.Collections.CHAT_MESSAGES}/$messageId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val docRef = firestore.collection(DatabaseConfig.Collections.CHAT_THREADS)
                .document(threadId)
                .collection(DatabaseConfig.Collections.CHAT_MESSAGES)
                .document(messageId)
            val updateValue: Any = if (emoji.isNullOrBlank()) {
                com.google.firebase.firestore.FieldValue.delete()
            } else {
                emoji.take(16)
            }
            docRef.update("reactions.$uid", updateValue).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun markDirectThreadRead(threadId: String): Result<Unit> {
        if (isPausedGuestSession) return Result.success(Unit)
        val path = "${DatabaseConfig.Collections.CHAT_THREADS}/$threadId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            firestore.collection(DatabaseConfig.Collections.CHAT_THREADS)
                .document(threadId)
                .update("lastReadAtByUser.$uid", com.google.firebase.firestore.FieldValue.serverTimestamp())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if ((e as? FirebaseFirestoreException)?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                handleFirestoreError(e, OperationType.UPDATE, path) { auth }
            }
            Result.failure(e)
        }
    }

    suspend fun setDirectThreadTyping(threadId: String, isTyping: Boolean): Result<Unit> {
        if (isPausedGuestSession) return Result.success(Unit)
        val path = "${DatabaseConfig.Collections.CHAT_THREADS}/$threadId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val value: Any = if (isTyping) {
                com.google.firebase.firestore.FieldValue.serverTimestamp()
            } else {
                com.google.firebase.firestore.FieldValue.delete()
            }
            firestore.collection(DatabaseConfig.Collections.CHAT_THREADS)
                .document(threadId)
                .update("typingByUser.$uid", value)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silently ignore NOT_FOUND before first message is sent in a new DM
            if ((e as? FirebaseFirestoreException)?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                handleFirestoreError(e, OperationType.UPDATE, path) { auth }
            }
            Result.failure(e)
        }
    }

    suspend fun pinDirectMessage(
        threadId: String,
        messageId: String?,
        previewText: String?
    ): Result<Unit> {
        val path = "${DatabaseConfig.Collections.CHAT_THREADS}/$threadId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val updates: Map<String, Any?> = if (!messageId.isNullOrBlank()) {
                mapOf(
                    "pinnedMessageId" to messageId.take(128),
                    "pinnedPreviewText" to (previewText ?: "Pinned message").take(200),
                    "pinnedByUid" to uid
                )
            } else {
                mapOf(
                    "pinnedMessageId" to null,
                    "pinnedPreviewText" to null,
                    "pinnedByUid" to null
                )
            }
            firestore.collection(DatabaseConfig.Collections.CHAT_THREADS)
                .document(threadId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun deleteDirectMessage(threadId: String, messageId: String): Result<Unit> {
        val path = "${DatabaseConfig.Collections.CHAT_THREADS}/$threadId/${DatabaseConfig.Collections.CHAT_MESSAGES}/$messageId"
        return try {
            val firestore = requireDb()
            requireUserId()
            firestore.collection(DatabaseConfig.Collections.CHAT_THREADS)
                .document(threadId)
                .collection(DatabaseConfig.Collections.CHAT_MESSAGES)
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path) { auth }
            Result.failure(e)
        }
    }

    // --- Presence & Muted Chat Rooms ---

    fun observePresenceList(): Flow<List<MemberPresenceDoc>> {
        val path = DatabaseConfig.Collections.PRESENCE
        return flow {
            val firestore = if (isPausedGuestSession) null else db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(MemberPresenceDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    suspend fun updatePresenceHeartbeat(isOnline: Boolean, activeRoomId: String? = null): Result<Unit> {
        if (isPausedGuestSession) return Result.success(Unit)
        val firestore = db ?: return Result.success(Unit)
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val path = "${DatabaseConfig.Collections.PRESENCE}/$uid"
        return try {
            val docRef = firestore.collection(DatabaseConfig.Collections.PRESENCE).document(uid)
            val payload = MemberPresenceDoc(
                userId = uid,
                isOnline = isOnline,
                activeRoomId = activeRoomId
            ).toWriteMap()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun setRoomMuted(roomId: String, muted: Boolean): Result<Unit> {
        val cleanRoomId = roomId.trim().take(128)
        if (cleanRoomId.isBlank()) return Result.success(Unit)
        if (isPausedGuestSession) {
            val current = guestSettingsFlow.value ?: MemberSettingsDoc(userId = AppConfig.PREVIEW_GUEST_UID)
            val next = if (muted) {
                (current.mutedRoomIds + cleanRoomId).distinct().take(100)
            } else {
                current.mutedRoomIds.filterNot { it == cleanRoomId }
            }
            guestSettingsFlow.value = current.copy(mutedRoomIds = next)
            return Result.success(Unit)
        }
        val uid = requireUserId()
        val path = "users/$uid/settings/notifications"
        return try {
            val firestore = requireDb()
            val settingsRef = firestore.collection("users").document(uid)
                .collection("settings").document("notifications")
            val snap = runCatching { settingsRef.get().await() }.getOrNull()
            val current = if (snap != null && snap.exists()) {
                snap.toObject(MemberSettingsDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: MemberSettingsDoc(userId = uid)
            } else {
                MemberSettingsDoc(userId = uid)
            }
            val nextMuted = if (muted) {
                (current.mutedRoomIds + cleanRoomId).distinct().take(100)
            } else {
                current.mutedRoomIds.filterNot { it == cleanRoomId }
            }
            settingsRef.set(current.copy(userId = uid, mutedRoomIds = nextMuted).toWriteMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun setUserBlocked(targetUserId: String, blocked: Boolean): Result<Unit> {
        val cleanTarget = targetUserId.trim().take(128)
        if (cleanTarget.isBlank()) return Result.success(Unit)
        if (isPausedGuestSession) {
            val current = guestSettingsFlow.value ?: MemberSettingsDoc(userId = AppConfig.PREVIEW_GUEST_UID)
            val next = if (blocked) {
                (current.blockedUserIds + cleanTarget).distinct().take(100)
            } else {
                current.blockedUserIds.filterNot { it == cleanTarget }
            }
            guestSettingsFlow.value = current.copy(blockedUserIds = next)
            return Result.success(Unit)
        }
        val uid = requireUserId()
        if (cleanTarget == uid) return Result.success(Unit)
        val path = "users/$uid/settings/notifications"
        return try {
            val firestore = requireDb()
            val settingsRef = firestore.collection("users").document(uid)
                .collection("settings").document("notifications")
            val snap = runCatching { settingsRef.get().await() }.getOrNull()
            val current = if (snap != null && snap.exists()) {
                snap.toObject(MemberSettingsDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: MemberSettingsDoc(userId = uid)
            } else {
                MemberSettingsDoc(userId = uid)
            }
            val nextBlocked = if (blocked) {
                (current.blockedUserIds + cleanTarget).distinct().take(100)
            } else {
                current.blockedUserIds.filterNot { it == cleanTarget }
            }
            val writeMap = current.copy(userId = uid, blockedUserIds = nextBlocked)
                .toWriteMap()
                .toMutableMap()
                .apply { put("blockedUserIds", nextBlocked) }
            settingsRef.set(writeMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path) { auth }
            Result.failure(e)
        }
    }

    // --- 10. Achievement Badges, Camera-Only 15s Stories & Creator Subscriptions ---

    fun observeUnlockedBadges(userId: String): Flow<List<UnlockedBadgeDoc>> {
        if (isPreviewGuestUser(userId)) return guestUnlockedBadgesFlow
        val firestore = db ?: return flowOf(emptyList())
        val path = "users/$userId/${DatabaseConfig.Collections.BADGES}"
        return firestore.collection("users").document(userId)
            .collection(DatabaseConfig.Collections.BADGES)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UnlockedBadgeDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .handleSnapshotErrors(OperationType.LIST, path, userId)
    }

    suspend fun persistUnlockedBadges(
        badges: List<com.example.models.AchievementBadgeUi>,
        existingKeys: Set<String>
    ) {
        val newlyUnlocked = badges.filter { it.isUnlocked && it.definition.key !in existingKeys }
        if (newlyUnlocked.isEmpty()) return
        val todayLabel = todayDateLabel()
        if (isPausedGuestSession) {
            val added = newlyUnlocked.map {
                UnlockedBadgeDoc(
                    id = it.definition.key,
                    userId = AppConfig.PREVIEW_GUEST_UID,
                    badgeKey = it.definition.key,
                    tier = it.definition.tier.name,
                    unlockedDateLabel = todayLabel
                )
            }
            guestUnlockedBadgesFlow.update { current ->
                (current + added).distinctBy { it.badgeKey }
            }
            return
        }
        val firestore = db ?: return
        val uid = auth?.currentUser?.uid ?: return
        for (badge in newlyUnlocked) {
            val key = badge.definition.key
            val docRef = firestore.collection("users").document(uid)
                .collection(DatabaseConfig.Collections.BADGES)
                .document(key)
            val doc = UnlockedBadgeDoc(
                id = key,
                userId = uid,
                badgeKey = key,
                tier = badge.definition.tier.name,
                unlockedDateLabel = todayLabel
            )
            runCatching {
                docRef.set(doc.toCreateMap()).await()
            }
        }
    }

    fun observeActiveClubStories(): Flow<List<ClubStoryDoc>> {
        val path = DatabaseConfig.Collections.CLUB_STORIES
        return flow {
            if (isPausedGuestSession) {
                emitAll(guestClubStoriesFlow)
                return@flow
            }
            val firestore = db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(path)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(40)
                    .snapshots()
                    .map { snapshot ->
                        val now = System.currentTimeMillis()
                        snapshot.toObjects(ClubStoryDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                            .filter { story ->
                                val exp = story.expiresAt?.toDate()?.time ?: Long.MAX_VALUE
                                exp > now
                            }
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    suspend fun uploadCameraStory(
        videoFile: java.io.File,
        durationSeconds: Int,
        caption: String,
        authorName: String,
        authorAvatarData: String?,
        authorStreakDays: Int
    ): Result<String> {
        if (!videoFile.exists() || videoFile.length() <= 0L) {
            return Result.failure(IllegalArgumentException("Recorded clip is empty. Please retake."))
        }
        val safeDuration = durationSeconds.coerceIn(1, 15)
        val rawBytes = videoFile.readBytes()
        val encoded = android.util.Base64.encodeToString(rawBytes, android.util.Base64.NO_WRAP)
        val chunkSize = com.example.features.chat.StoryRankingEngine.MAX_CHUNK_BASE64_CHARS
        val chunks = encoded.chunked(chunkSize)
        if (chunks.isEmpty() || chunks.size > com.example.features.chat.StoryRankingEngine.MAX_CHUNKS_PER_STORY) {
            return Result.failure(
                IllegalArgumentException(
                    "Video clip is too large (${rawBytes.size / 1024} KB). Keep it brief under 15 seconds."
                )
            )
        }
        val cleanCaption = caption.trim().take(140)
        val safeName = authorName.trim().ifBlank { "Club Member" }.take(80)
        val expiresAtDate = Date(
            System.currentTimeMillis() + com.example.features.chat.StoryRankingEngine.STORY_TTL_MILLIS
        )
        val storyId = "story_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"

        if (isPausedGuestSession) {
            guestStoryFiles[storyId] = rawBytes
            val guestDoc = ClubStoryDoc(
                id = storyId,
                authorUid = AppConfig.PREVIEW_GUEST_UID,
                authorName = safeName,
                authorAvatarData = authorAvatarData,
                authorStreakDays = authorStreakDays.toLong(),
                caption = cleanCaption,
                durationSeconds = safeDuration.toLong(),
                chunkCount = chunks.size.toLong(),
                likeCount = 0L,
                likedByMap = emptyMap(),
                createdAt = Timestamp.now(),
                expiresAt = Timestamp(expiresAtDate)
            )
            guestClubStoriesFlow.update { listOf(guestDoc) + it }
            return Result.success(storyId)
        }

        val path = "${DatabaseConfig.Collections.CLUB_STORIES}/$storyId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val storyRef = firestore.collection(DatabaseConfig.Collections.CLUB_STORIES).document(storyId)
            val storyDoc = ClubStoryDoc(
                id = storyId,
                authorUid = uid,
                authorName = safeName,
                authorAvatarData = authorAvatarData?.take(120_000),
                authorStreakDays = authorStreakDays.toLong(),
                caption = cleanCaption,
                durationSeconds = safeDuration.toLong(),
                chunkCount = chunks.size.toLong()
            )
            val batch = firestore.batch()
            batch.set(storyRef, storyDoc.toCreateMap(expiresAtDate))
            chunks.forEachIndexed { idx, chunkData ->
                val chunkRef = storyRef.collection(DatabaseConfig.Collections.STORY_CHUNKS)
                    .document("chunk_$idx")
                val chunkDoc = ClubStoryChunkDoc(
                    id = "chunk_$idx",
                    storyId = storyId,
                    authorUid = uid,
                    chunkIndex = idx.toLong(),
                    data = chunkData
                )
                batch.set(chunkRef, chunkDoc.toCreateMap())
            }
            batch.commit().await()
            Result.success(storyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun loadStoryVideoFile(context: Context, storyId: String): Result<java.io.File> {
        val cacheDir = java.io.File(context.cacheDir, "club_stories_cache").apply {
            if (!exists()) mkdirs()
        }
        // Evict stale story cache files older than 24h
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        cacheDir.listFiles()?.forEach { stale ->
            if (stale.lastModified() < cutoff) stale.delete()
        }
        val targetFile = java.io.File(cacheDir, "${storyId.take(64)}.mp4")
        if (targetFile.exists() && targetFile.length() > 0L) {
            runCatching { targetFile.setLastModified(System.currentTimeMillis()) }
            return Result.success(targetFile)
        }

        if (isPausedGuestSession) {
            val bytes = guestStoryFiles[storyId]
                ?: return Result.failure(IllegalStateException("Story video not cached."))
            targetFile.writeBytes(bytes)
            com.example.utils.AppMediaConfig.enforceDirectoryMaxBytes(cacheDir)
            return Result.success(targetFile)
        }

        val path = "${DatabaseConfig.Collections.CLUB_STORIES}/$storyId/${DatabaseConfig.Collections.STORY_CHUNKS}"
        return try {
            val firestore = requireDb()
            requireUserId()
            val snap = firestore.collection(DatabaseConfig.Collections.CLUB_STORIES)
                .document(storyId)
                .collection(DatabaseConfig.Collections.STORY_CHUNKS)
                .orderBy("chunkIndex", Query.Direction.ASCENDING)
                .get()
                .await()
            val chunks = snap.toObjects(ClubStoryChunkDoc::class.java)
                .sortedBy { it.chunkIndex }
            if (chunks.isEmpty()) {
                return Result.failure(IllegalStateException("Story media is unavailable."))
            }
            val joined = chunks.joinToString(separator = "") { it.data }
            val bytes = android.util.Base64.decode(joined, android.util.Base64.DEFAULT)
            targetFile.writeBytes(bytes)
            com.example.utils.AppMediaConfig.enforceDirectoryMaxBytes(cacheDir)
            Result.success(targetFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun toggleStoryLike(storyId: String, currentlyLiked: Boolean): Result<Unit> {
        if (isPausedGuestSession) {
            guestClubStoriesFlow.update { stories ->
                stories.map { story ->
                    if (story.id != storyId) story else {
                        val nextMap = story.likedByMap.toMutableMap()
                        if (currentlyLiked) nextMap.remove(AppConfig.PREVIEW_GUEST_UID)
                        else nextMap[AppConfig.PREVIEW_GUEST_UID] = true
                        story.copy(likedByMap = nextMap, likeCount = nextMap.size.toLong())
                    }
                }
            }
            return Result.success(Unit)
        }
        val path = "${DatabaseConfig.Collections.CLUB_STORIES}/$storyId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val storyRef = firestore.collection(DatabaseConfig.Collections.CLUB_STORIES).document(storyId)
            firestore.runTransaction { tx ->
                val snap = tx.get(storyRef)
                if (!snap.exists()) return@runTransaction null
                val existingDoc = snap.toObject(ClubStoryDoc::class.java) ?: return@runTransaction null
                val nextMap = existingDoc.likedByMap.toMutableMap()
                if (uid in nextMap) {
                    nextMap.remove(uid)
                } else {
                    nextMap[uid] = true
                }
                tx.update(
                    storyRef,
                    mapOf(
                        "likedByMap" to nextMap,
                        "likeCount" to nextMap.size.toLong()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun setAuthorSubscribed(authorUid: String, subscribed: Boolean): Result<Unit> {
        val cleanAuthor = authorUid.trim().take(128)
        if (cleanAuthor.isBlank()) return Result.success(Unit)
        if (isPausedGuestSession) {
            val current = guestSettingsFlow.value ?: MemberSettingsDoc(userId = AppConfig.PREVIEW_GUEST_UID)
            val next = if (subscribed) {
                (current.subscribedAuthorIds + cleanAuthor).distinct().take(200)
            } else {
                current.subscribedAuthorIds.filterNot { it == cleanAuthor }
            }
            guestSettingsFlow.value = current.copy(subscribedAuthorIds = next)
            return Result.success(Unit)
        }
        val uid = requireUserId()
        if (cleanAuthor == uid) return Result.success(Unit)
        val path = "users/$uid/settings/notifications"
        return try {
            val firestore = requireDb()
            val settingsRef = firestore.collection("users").document(uid)
                .collection("settings").document("notifications")
            val snap = runCatching { settingsRef.get().await() }.getOrNull()
            val current = if (snap != null && snap.exists()) {
                snap.toObject(MemberSettingsDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: MemberSettingsDoc(userId = uid)
            } else {
                MemberSettingsDoc(userId = uid)
            }
            val nextSubs = if (subscribed) {
                (current.subscribedAuthorIds + cleanAuthor).distinct().take(200)
            } else {
                current.subscribedAuthorIds.filterNot { it == cleanAuthor }
            }
            settingsRef.set(current.copy(userId = uid, subscribedAuthorIds = nextSubs).toWriteMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path) { auth }
            Result.failure(e)
        }
    }

    fun observeStoryViewers(storyId: String): Flow<List<ClubStoryViewerDoc>> {
        val cleanStoryId = storyId.trim()
        if (cleanStoryId.isBlank()) return flowOf(emptyList())
        val path = "${DatabaseConfig.Collections.CLUB_STORIES}/$cleanStoryId/${DatabaseConfig.Collections.STORY_VIEWERS}"
        return flow {
            if (isPausedGuestSession) {
                emitAll(
                    guestStoryViewersFlow.map { all ->
                        all[cleanStoryId].orEmpty().sortedByDescending { it.viewedAt?.toDate()?.time ?: 0L }
                    }
                )
                return@flow
            }
            val firestore = db
            if (firestore == null) {
                emit(emptyList())
                return@flow
            }
            requireUserId()
            emitAll(
                firestore.collection(DatabaseConfig.Collections.CLUB_STORIES)
                    .document(cleanStoryId)
                    .collection(DatabaseConfig.Collections.STORY_VIEWERS)
                    .orderBy("viewedAt", Query.Direction.DESCENDING)
                    .limit(100)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(ClubStoryViewerDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    }
                    .handleSnapshotErrors(OperationType.LIST, path, null)
            )
        }
    }

    suspend fun recordStoryView(
        storyId: String,
        storyAuthorUid: String,
        viewerName: String,
        viewerAvatarData: String?
    ): Result<Unit> {
        val cleanStoryId = storyId.trim()
        val cleanAuthorUid = storyAuthorUid.trim()
        if (cleanStoryId.isBlank() || cleanAuthorUid.isBlank()) return Result.success(Unit)
        val safeViewerName = viewerName.trim().ifBlank { "Club Member" }.take(80)
        val safeAvatar = viewerAvatarData?.takeIf { it.isNotBlank() }?.take(120_000)

        if (isPausedGuestSession) {
            if (cleanAuthorUid == AppConfig.PREVIEW_GUEST_UID) return Result.success(Unit)
            val viewerDoc = ClubStoryViewerDoc(
                id = AppConfig.PREVIEW_GUEST_UID,
                viewerUid = AppConfig.PREVIEW_GUEST_UID,
                storyId = cleanStoryId,
                storyAuthorUid = cleanAuthorUid,
                viewerName = safeViewerName,
                viewerAvatarData = safeAvatar,
                viewedAt = Timestamp.now()
            )
            guestStoryViewersFlow.update { current ->
                val list = current[cleanStoryId].orEmpty()
                    .filterNot { it.viewerUid == AppConfig.PREVIEW_GUEST_UID }
                current + (cleanStoryId to (listOf(viewerDoc) + list))
            }
            return Result.success(Unit)
        }

        val uid = requireUserId()
        if (uid == cleanAuthorUid) return Result.success(Unit)
        val path = "${DatabaseConfig.Collections.CLUB_STORIES}/$cleanStoryId/${DatabaseConfig.Collections.STORY_VIEWERS}/$uid"
        return try {
            val firestore = requireDb()
            val viewerDoc = ClubStoryViewerDoc(
                id = uid,
                viewerUid = uid,
                storyId = cleanStoryId,
                storyAuthorUid = cleanAuthorUid,
                viewerName = safeViewerName,
                viewerAvatarData = safeAvatar
            )
            firestore.collection(DatabaseConfig.Collections.CLUB_STORIES)
                .document(cleanStoryId)
                .collection(DatabaseConfig.Collections.STORY_VIEWERS)
                .document(uid)
                .set(viewerDoc.toWriteMap())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun deleteClubStory(storyId: String): Result<Unit> {
        if (isPausedGuestSession) {
            guestStoryFiles.remove(storyId)
            guestClubStoriesFlow.update { list -> list.filterNot { it.id == storyId } }
            guestStoryViewersFlow.update { it - storyId }
            return Result.success(Unit)
        }
        val path = "${DatabaseConfig.Collections.CLUB_STORIES}/$storyId"
        return try {
            val firestore = requireDb()
            requireUserId()
            val storyRef = firestore.collection(DatabaseConfig.Collections.CLUB_STORIES).document(storyId)
            val chunkSnap = runCatching {
                storyRef.collection(DatabaseConfig.Collections.STORY_CHUNKS).get().await()
            }.getOrNull()
            val viewerSnap = runCatching {
                storyRef.collection(DatabaseConfig.Collections.STORY_VIEWERS).get().await()
            }.getOrNull()
            val batch = firestore.batch()
            chunkSnap?.documents?.forEach { batch.delete(it.reference) }
            viewerSnap?.documents?.forEach { batch.delete(it.reference) }
            batch.delete(storyRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path) { auth }
            Result.failure(e)
        }
    }

    suspend fun deleteCurrentUserAccountData(): Result<Unit> {
        if (isPausedGuestSession) {
            guestPaymentRequestsFlow.value = emptyList()
            guestAttendanceFlow.value = emptyList()
            guestFoodLogsFlow.value = emptyList()
            guestSettingsFlow.value = null
            guestUnlockedBadgesFlow.value = emptyList()
            guestClubStoriesFlow.value = emptyList()
            guestStoryViewersFlow.value = emptyMap()
            return Result.success(Unit)
        }
        val firestore = db ?: return Result.success(Unit)
        val uid = auth?.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in again to delete your account."))

        return try {
            val userRef = firestore.collection("users").document(uid)
            val subcollections = listOf(
                "memberships",
                "payment_requests",
                "payments",
                "attendance",
                "food_logs",
                "settings",
                DatabaseConfig.Collections.BADGES
            )
            for (sub in subcollections) {
                val snap = runCatching { userRef.collection(sub).get().await() }.getOrNull() ?: continue
                for (chunk in snap.documents.chunked(400)) {
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
            }

            // Delete any club stories authored by this user along with their chunk docs
            val storySnap = runCatching {
                firestore.collection(DatabaseConfig.Collections.CLUB_STORIES)
                    .whereEqualTo("authorUid", uid)
                    .get()
                    .await()
            }.getOrNull()
            storySnap?.documents?.forEach { storyDoc ->
                runCatching { deleteClubStory(storyDoc.id) }
            }

            runCatching {
                firestore.collection("leaderboard_stats").document(uid).delete().await()
            }
            runCatching {
                firestore.collection(DatabaseConfig.Collections.PRESENCE).document(uid).delete().await()
            }
            runCatching {
                firestore.collection("popup_telemetry").document(uid).delete().await()
            }
            val referralSnap = runCatching {
                firestore.collection("referrals")
                    .whereEqualTo("referredUserId", uid)
                    .get()
                    .await()
            }.getOrNull()
            referralSnap?.documents?.forEach { doc ->
                runCatching { doc.reference.delete().await() }
            }
            runCatching {
                firestore.collection("referrals").document("ref_$uid").delete().await()
            }

            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid") { auth }
            Result.failure(e)
        }
    }

    /**
     * Convenience date key helper for YYYY-MM-DD formatting.
     */
    fun todayDateKey(calendar: Calendar = Calendar.getInstance()): String =
        dateKeyFormat.format(calendar.time)

    fun todayDateLabel(calendar: Calendar = Calendar.getInstance()): String =
        shortDateFormat.format(calendar.time)
}
