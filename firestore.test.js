const path = require("node:path");
const fs = require("node:fs");
const rulesTestingEntry = require.resolve("@firebase/rules-unit-testing");
const nestedModules = path.resolve(path.dirname(rulesTestingEntry), "..", "node_modules");
if (fs.existsSync(nestedModules) && !module.paths.includes(nestedModules)) {
  module.paths.push(nestedModules);
}
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");

function serverTimestamp() {
  return new Date(Date.now() - 1000);
}

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-gymchal-45ec2db0-1c74-45d0-9a34-8c778bea4801";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function getDb(context) {
  return context.firestore({ databaseId: DATABASE_ID });
}

test("Unauthenticated user: cannot read private profile, attendance, or leaderboard", async () => {
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("leaderboard_stats").get());
  await assertFails(unauthDb.collection("announcements").get());
});

test("User PII isolation: Bob cannot read or write Alice's private user profile", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      memberCode: "APX-1001",
      fullName: "Alice Vance",
      email: "alice@test.com",
      phone: "+1 555 0100",
      role: "MEMBER",
      joinedDate: "Nov 16, 2026",
      referralCode: "APX-REF-1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID, { email: "bob@test.com", email_verified: true }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ fullName: "Hacked" }));

  // Owner can update optional handle and bio within bounds, and clear them to empty string
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      handle: "alice_lifts",
      bio: "5am compound lifts & 140g protein daily.",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      handle: "",
      bio: "",
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid handle format (uppercase/spaces/symbols) or oversized bio (>90) must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      handle: "Alice Space!",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "x".repeat(91),
      updatedAt: serverTimestamp(),
    })
  );
});

test("Privilege escalation guard: Member cannot self-assign ADMIN role on registration", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      memberCode: "APX-1001",
      fullName: "Alice Vance",
      email: "alice@test.com",
      role: "ADMIN",
      joinedDate: "Nov 16, 2026",
      referralCode: "APX-REF-1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test("Attendance anti-duplication & common entrance QR validation", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const attRef = aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("2026-11-16");

  // Invalid gym code must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("2026-11-15").set({
      userId: ALICE_UID,
      dateKey: "2026-11-15",
      dateLabel: "Nov 15, 2026",
      checkInTime: "07:00 AM",
      zoneLabel: "Fake Gym",
      gymCode: "FAKE-QR-CODE",
      verificationToken: "tok_123456",
      verifiedViaCommonQr: true,
      createdAt: serverTimestamp(),
    })
  );

  // Valid attendance succeeds once
  await assertSucceeds(
    attRef.set({
      userId: ALICE_UID,
      dateKey: "2026-11-16",
      dateLabel: "Nov 16, 2026",
      checkInTime: "07:00 AM",
      zoneLabel: "Main Entrance QR",
      gymCode: "APEXPULSE-MAIN-ENTRANCE-QR-001",
      verificationToken: "tok_valid_123",
      verifiedViaCommonQr: true,
      createdAt: serverTimestamp(),
    })
  );

  // Duplicate / update on same day fails
  await assertFails(attRef.update({ checkInTime: "08:00 AM" }));
});

test("Membership & payment integrity: Member can update own dates/Paid status, others blocked, payments remain admin-verified", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));

  // Unverified payment request succeeds ONLY as PENDING_VERIFICATION & isVerified=false
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payment_requests").doc("req_1").set({
      userId: ALICE_UID,
      memberName: "Alice Vance",
      memberCode: "APX-1001",
      amountFormatted: "$69.00",
      paymentMethod: "Instant Bank / UPI",
      paymentDateLabel: "Nov 16, 2026",
      status: "PENDING_VERIFICATION",
      isVerified: false,
      createdAt: serverTimestamp(),
    })
  );

  // Self-verifying payment request MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payment_requests").doc("req_2").set({
      userId: ALICE_UID,
      memberName: "Alice Vance",
      memberCode: "APX-1001",
      amountFormatted: "$69.00",
      paymentMethod: "Card",
      paymentDateLabel: "Nov 16, 2026",
      status: "VERIFIED",
      isVerified: true,
      createdAt: serverTimestamp(),
    })
  );

  // Owner CAN directly create/update membership dates & ACTIVE/Paid status
  const aliceMemRef = aliceDb.collection("users").doc(ALICE_UID).collection("memberships").doc("current");
  await assertSucceeds(
    aliceMemRef.set({
      userId: ALICE_UID,
      planName: "GymChal All-Access Pro",
      monthlyFeeUsd: 69,
      membershipStartDate: "Nov 16, 2026",
      cycleStartDate: "Nov 16, 2026",
      cycleEndDate: "Dec 16, 2026",
      nextRenewalDate: "Dec 16, 2026",
      status: "ACTIVE",
      autoRenewEnabled: true,
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    aliceMemRef.update({
      userId: ALICE_UID,
      planName: "GymChal All-Access Pro",
      monthlyFeeUsd: 69,
      membershipStartDate: "Nov 20, 2026",
      cycleStartDate: "Nov 20, 2026",
      cycleEndDate: "Dec 20, 2026",
      nextRenewalDate: "Dec 20, 2026",
      status: "ACTIVE",
      autoRenewEnabled: false,
      updatedAt: serverTimestamp(),
    })
  );

  // Cross-user isolation: Bob CANNOT read or update Alice's membership
  const bobMemRef = bobDb.collection("users").doc(ALICE_UID).collection("memberships").doc("current");
  await assertFails(bobMemRef.get());
  await assertFails(bobMemRef.update({ status: "EXPIRED", updatedAt: serverTimestamp() }));
});

test("Leaderboard integrity: Weekend +2 Sunday-holiday sync allowed, arbitrary inflation blocked", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const statRef = aliceDb.collection("leaderboard_stats").doc(ALICE_UID);

  // Cannot create with referrals > 0 or monthlyWinner == true
  await assertFails(
    statRef.set({
      userId: ALICE_UID,
      memberName: "Alice Vance",
      currentStreakDays: 1,
      longestStreakDays: 1,
      monthlyVisits: 1,
      weeklyTargetMetWeeks: 0,
      healthyHabitsScore: 80,
      verifiedReferralsCount: 5,
      isMonthlyWinner: true,
      monthKey: "2026-11",
      updatedAt: serverTimestamp(),
    })
  );

  // Valid create
  await assertSucceeds(
    statRef.set({
      userId: ALICE_UID,
      memberName: "Alice Vance",
      currentStreakDays: 1,
      longestStreakDays: 1,
      monthlyVisits: 1,
      weeklyTargetMetWeeks: 0,
      healthyHabitsScore: 80,
      verifiedReferralsCount: 0,
      isMonthlyWinner: false,
      monthKey: "2026-11",
      updatedAt: serverTimestamp(),
    })
  );

  // Weekend Sunday holiday +2 sync (Sat 1 -> Sun holiday + Mon = 3) succeeds
  await assertSucceeds(
    statRef.update({
      currentStreakDays: 3,
      longestStreakDays: 3,
      monthlyVisits: 2,
      updatedAt: serverTimestamp(),
    })
  );

  // Cannot jump streak by +50 in one update
  await assertFails(
    statRef.update({
      currentStreakDays: 50,
      updatedAt: serverTimestamp(),
    })
  );
});

test("Email spoofing test: Unverified admin email cannot write announcements", async () => {
  const spoofDb = getDb(
    testEnv.authenticatedContext("spoof_uid", {
      email: "hereyourmax@gmail.com",
      email_verified: false,
    })
  );
  await assertFails(
    spoofDb.collection("announcements").doc("ann_spoof").set({
      title: "Fake",
      description: "Fake",
      dateLabel: "Nov 16",
      category: "IMPORTANT",
      isImportant: true,
      createdAt: serverTimestamp(),
    })
  );
});

test("Phase 3 Admin boundaries: Normal member cannot read audit logs, QR events, or collectionGroup data", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));

  await assertFails(aliceDb.collection("admin_audit_logs").get());
  await assertFails(aliceDb.collection("qr_security_events").get());
  await assertFails(aliceDb.collectionGroup("attendance").get());
  await assertFails(aliceDb.collectionGroup("payment_requests").get());

  await assertFails(
    aliceDb.collection("competition_configs").doc("attendance_streak").set({
      categoryId: "ATTENDANCE_STREAK",
      title: "Attendance Streak",
      periodLabel: "Nov 2026",
      targetDescription: "5 days",
      targetValue: 5,
      rewardTitle: "Free Month",
      isActive: true,
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    aliceDb.collection("promotional_offers").doc("offer_hack").set({
      title: "Free Year",
      subtitle: "Hack",
      badgeText: "HACK",
      validUntilLabel: "Forever",
      targetAudience: "ALL_MEMBERS",
      isActive: true,
      createdAt: serverTimestamp(),
    })
  );

  await assertFails(
    aliceDb.collection("notifications_broadcast").doc("notif_hack").set({
      title: "Hacked",
      message: "Bad",
      type: "GENERAL",
      audience: "ALL_MEMBERS",
      isUrgent: true,
      createdByAdminUid: ALICE_UID,
      createdAt: serverTimestamp(),
    })
  );

  // Member CAN log their own blocked QR scan event for admin security review
  await assertSucceeds(
    aliceDb.collection("qr_security_events").doc("evt_alice_1").set({
      userId: ALICE_UID,
      memberName: "Alice Vance",
      memberCode: "GP-1001",
      eventType: "EXPIRED_TOKEN",
      reason: "Expired QR screenshot",
      reviewed: false,
      createdAt: serverTimestamp(),
    })
  );
});

test("Phase 3 Admin permissions: Verified admin can verify payments, query collectionGroups, configure competitions, publish engagement & audit logs", async () => {
  const adminUid = "admin_max_001";
  const adminDb = getDb(
    testEnv.authenticatedContext(adminUid, {
      email: "hereyourmax@gmail.com",
      email_verified: true,
    })
  );
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      memberCode: "GP-1001",
      fullName: "Alice Vance",
      email: "alice@test.com",
      role: "MEMBER",
      joinedDate: "Nov 16, 2026",
      referralCode: "GP-REF-1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Admin reads collectionGroups and user list
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collectionGroup("attendance").get());
  await assertSucceeds(adminDb.collectionGroup("payment_requests").get());

  // Admin writes competition config, promotional offer, announcement, broadcast, and immutable audit log
  await assertSucceeds(
    adminDb.collection("competition_configs").doc("attendance_streak").set({
      categoryId: "ATTENDANCE_STREAK",
      title: "Attendance Streak",
      periodLabel: "November 2026",
      targetDescription: "Longest consecutive gym check-in streak",
      targetValue: 20,
      rewardTitle: "1 Month Pro + Hoodie",
      isActive: true,
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    adminDb.collection("promotional_offers").doc("offer_winter").set({
      title: "Winter Renewal Bonus",
      subtitle: "Renew 3 days early and get a recovery session.",
      badgeText: "20% OFF PT",
      discountCode: "WINTER20",
      validUntilLabel: "Nov 30, 2026",
      targetAudience: "ALL_MEMBERS",
      isActive: true,
      createdAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    adminDb.collection("notifications_broadcast").doc("notif_1").set({
      title: "Holiday Hours",
      message: "Club closes at 4 PM on Nov 26.",
      type: "IMPORTANT_UPDATE",
      audience: "ALL_MEMBERS",
      isUrgent: true,
      createdByAdminUid: adminUid,
      createdAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    adminDb.collection("admin_audit_logs").doc("log_1").set({
      adminUserId: adminUid,
      adminEmail: "hereyourmax@gmail.com",
      actionType: "PUBLISH_OFFER",
      targetId: "offer_winter",
      summary: "Published Winter Renewal Bonus offer",
      createdAt: serverTimestamp(),
    })
  );

  // Audit logs are immutable even to admin
  await assertFails(adminDb.collection("admin_audit_logs").doc("log_1").update({ summary: "Altered" }));
  await assertFails(adminDb.collection("admin_audit_logs").doc("log_1").delete());

  // Signed-in member can read published configs, offers & broadcasts
  await assertSucceeds(aliceDb.collection("competition_configs").get());
  await assertSucceeds(aliceDb.collection("promotional_offers").get());
  await assertSucceeds(aliceDb.collection("notifications_broadcast").get());
});

test("Member Chat: Club Lounge enforces schema, media bounds, reactions, 10-min edit window, and owner-only delete", async () => {
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));
  const futureExpiry = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);

  await assertFails(unauthDb.collection("club_chat_messages").get());

  // Avatar duplication, oversized imageData, or past expiresAt must be rejected
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_bad_avatar").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 4,
      avatarData: "data:image/jpeg;base64,abc",
      text: "Hello!",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_bad_image").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 4,
      text: "",
      imageData: "data:image/jpeg;base64," + "x".repeat(126000),
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_bad_expiry").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 4,
      text: "Hello!",
      createdAt: serverTimestamp(),
      expiresAt: new Date(Date.now() - 60000),
    })
  );

  // Valid rich Club Lounge message with quote & workout summary succeeds
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 4,
      text: "Just checked in!",
      replyToId: "msg_prev",
      replyToSender: "Bob Stone",
      replyToSnippet: "See you at 7!",
      workoutCardSummary: "4d streak • Checked in today • 90% protein",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );

  // Photo-only message (empty text allowed only when imageData present) succeeds
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_photo").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 4,
      text: "",
      imageData: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );

  // Windowed query matches Kotlin repository
  await assertSucceeds(
    bobDb.collection("club_chat_messages").orderBy("createdAt", "asc").limitToLast(60).get()
  );

  // Reactions: Alice & Bob can each set only their own reaction UID key
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_1").update({
      [`reactions.${ALICE_UID}`]: "🔥",
    })
  );
  await assertSucceeds(
    bobDb.collection("club_chat_messages").doc("msg_1").update({
      [`reactions.${BOB_UID}`]: "💪",
    })
  );
  // Bob cannot overwrite Alice's reaction
  await assertFails(
    bobDb.collection("club_chat_messages").doc("msg_1").update({
      [`reactions.${ALICE_UID}`]: "😂",
    })
  );

  // Edit: missing editedAt fails; Bob cannot edit Alice's message; Alice can edit within 10 minutes
  await assertFails(aliceDb.collection("club_chat_messages").doc("msg_1").update({ text: "Edited without ts" }));
  await assertFails(
    bobDb.collection("club_chat_messages").doc("msg_1").update({
      text: "Hijacked",
      editedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_1").update({
      text: "Just checked in at Main Floor!",
      editedAt: serverTimestamp(),
    })
  );

  // Old message (> 10 minutes ago) cannot be edited by sender
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const oldTime = new Date(Date.now() - 12 * 60 * 1000);
    await getDb(context).collection("club_chat_messages").doc("msg_old").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 4,
      text: "Old message",
      createdAt: oldTime,
      expiresAt: futureExpiry,
    });
  });
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_old").update({
      text: "Too late edit",
      editedAt: serverTimestamp(),
    })
  );

  // Shared Club Lounge pin metadata succeeds for members
  await assertSucceeds(
    bobDb.collection("club_room_meta").doc("lounge").set({
      roomId: "lounge",
      pinnedMessageId: "msg_1",
      pinnedPreviewText: "Just checked in at Main Floor!",
      pinnedByUid: BOB_UID,
      pinnedByName: "Bob Stone",
      updatedAt: serverTimestamp(),
    })
  );

  // Bob cannot delete Alice's message; Alice can delete her own
  await assertFails(bobDb.collection("club_chat_messages").doc("msg_1").delete());
  await assertSucceeds(aliceDb.collection("club_chat_messages").doc("msg_1").delete());
});

test("Member Chat: 1-on-1 Direct Messages enforce participant isolation, read ticks, typing, pins, reactions & edits", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));
  const charlieDb = getDb(testEnv.authenticatedContext("charlie_789"));
  const threadId = `${ALICE_UID}_${BOB_UID}`;
  const futureExpiry = new Date(Date.now() + 90 * 24 * 60 * 60 * 1000);

  await assertSucceeds(
    aliceDb.collection("chat_threads").doc(threadId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice Vance", [BOB_UID]: "Bob Stone" },
      lastMessageText: "Leg day at 6pm?",
      lastSenderId: ALICE_UID,
      lastReadAtByUser: { [ALICE_UID]: serverTimestamp() },
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("chat_threads").doc(threadId).collection("messages").doc("dm_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      text: "Leg day at 6pm?",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );

  // Participants can query threads & windowed DM messages
  await assertSucceeds(bobDb.collection("chat_threads").where("participantUids", "array-contains", BOB_UID).get());
  await assertSucceeds(
    bobDb.collection("chat_threads").doc(threadId).collection("messages").orderBy("createdAt", "asc").limitToLast(60).get()
  );

  // Bob can update ONLY his own read cursor and typing flag
  await assertSucceeds(
    bobDb.collection("chat_threads").doc(threadId).update({
      [`lastReadAtByUser.${BOB_UID}`]: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("chat_threads").doc(threadId).update({
      [`lastReadAtByUser.${ALICE_UID}`]: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("chat_threads").doc(threadId).update({
      [`typingByUser.${BOB_UID}`]: serverTimestamp(),
    })
  );
  // Pin & reaction & 10-min edit
  await assertSucceeds(
    bobDb.collection("chat_threads").doc(threadId).update({
      pinnedMessageId: "dm_1",
      pinnedPreviewText: "Leg day at 6pm?",
      pinnedByUid: BOB_UID,
    })
  );
  await assertSucceeds(
    bobDb.collection("chat_threads").doc(threadId).collection("messages").doc("dm_1").update({
      [`reactions.${BOB_UID}`]: "👍",
    })
  );
  await assertSucceeds(
    aliceDb.collection("chat_threads").doc(threadId).collection("messages").doc("dm_1").update({
      text: "Leg day at 6:30pm?",
      editedAt: serverTimestamp(),
    })
  );

  // Non-participant Charlie cannot read, list, or write to Alice-Bob thread
  await assertFails(charlieDb.collection("chat_threads").doc(threadId).get());
  await assertFails(charlieDb.collection("chat_threads").doc(threadId).collection("messages").get());
  await assertFails(
    charlieDb.collection("chat_threads").doc(threadId).collection("messages").doc("dm_2").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: "charlie_789",
      senderName: "Charlie",
      text: "Intruder",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );
});

test("Member Presence & Muted Chat Rooms: owner-only writes, signed-in presence reads, and bounded lists", async () => {
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));

  await assertFails(unauthDb.collection("presence").get());

  await assertSucceeds(
    aliceDb.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      isOnline: true,
      activeRoomId: "lounge",
      lastActiveAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(bobDb.collection("presence").get());
  await assertFails(
    bobDb.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      isOnline: false,
      lastActiveAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // MemberSettings supports mutedRoomIds list within bounds
  const settingsDoc = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("notifications");
  await assertSucceeds(
    settingsDoc.set({
      userId: ALICE_UID,
      attendanceReminders: true,
      nutritionGoalReminders: true,
      membershipExpiryAlerts: true,
      gymAnnouncements: true,
      leaderboardUpdates: false,
      mutedRoomIds: ["lounge"],
      updatedAt: serverTimestamp(),
    })
  );
});

test("Nutrition overhaul: food_logs waterGlasses and custom member nutrition targets validate bounds", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));
  const foodDoc = aliceDb.collection("users").doc(ALICE_UID).collection("food_logs").doc("2026-12-12");

  // Water-only day create succeeds with foodsCount=0 and valid waterGlasses
  await assertSucceeds(
    foodDoc.set({
      userId: ALICE_UID,
      dateKey: "2026-12-12",
      dateLabel: "Dec 12, 2026",
      takenFoodIds: [],
      servingsByFood: {},
      totalProteinGrams: 0,
      totalCalories: 0,
      foodsCount: 0,
      waterGlasses: 5,
      updatedAt: serverTimestamp(),
    })
  );

  // Partial update of waterGlasses + foods succeeds
  await assertSucceeds(
    foodDoc.update({
      takenFoodIds: ["f_eggs"],
      servingsByFood: { f_eggs: 2 },
      totalProteinGrams: 36,
      totalCalories: 420,
      foodsCount: 1,
      waterGlasses: 8,
      updatedAt: serverTimestamp(),
    })
  );

  // Out-of-bounds waterGlasses (<0 or >24) must fail
  await assertFails(foodDoc.update({ waterGlasses: 25, updatedAt: serverTimestamp() }));
  await assertFails(foodDoc.update({ waterGlasses: -1, updatedAt: serverTimestamp() }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("food_logs").doc("2026-12-12").get());

  // Custom nutrition targets inside MemberSettings
  const settingsDoc = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("notifications");
  await assertSucceeds(
    settingsDoc.set({
      userId: ALICE_UID,
      attendanceReminders: true,
      nutritionGoalReminders: true,
      membershipExpiryAlerts: true,
      gymAnnouncements: true,
      leaderboardUpdates: false,
      morningFuelEnabled: true,
      postWorkoutProteinEnabled: true,
      eveningCheckInEnabled: false,
      proteinGoalGrams: 180,
      dailyFoodTarget: 6,
      waterGoalGlasses: 10,
      updatedAt: serverTimestamp(),
    })
  );

  // Out-of-bounds nutrition targets must be rejected
  await assertFails(
    settingsDoc.update({
      proteinGoalGrams: 450,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    settingsDoc.update({
      dailyFoodTarget: 15,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    settingsDoc.update({
      waterGoalGlasses: 2,
      updatedAt: serverTimestamp(),
    })
  );
});

test("Developer Studio moderation & self-service account deletion rules enforce owner/moderator boundaries", async () => {
  const devOwnerDb = getDb(
    testEnv.authenticatedContext("dev_owner_1", {
      email: "ahaan.pc.in@gmail.com",
      email_verified: true,
    })
  );
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID, { email: "bob@test.com", email_verified: true }));
  const futureExpiry = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);

  // Regular member cannot write app_config/remote_control
  await assertFails(
    aliceDb.collection("app_config").doc("remote_control").set({
      clubChatReadOnlyMode: true,
      blockedChatUserIds: [],
    })
  );

  // Verified developer studio owner CAN publish remote_control blocking Bob and enabling read-only mode
  await assertSucceeds(
    devOwnerDb.collection("app_config").doc("remote_control").set({
      clubChatReadOnlyMode: true,
      blockedChatUserIds: [BOB_UID],
    })
  );

  // Regular member Alice is blocked from posting in Club Lounge while read-only mode is active
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_ro_1").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 2,
      text: "Should be blocked in read-only",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );

  // Developer owner CAN post in Club Lounge during read-only mode, and disable read-only mode afterwards
  await assertSucceeds(
    devOwnerDb.collection("club_chat_messages").doc("msg_dev_1").set({
      senderId: "dev_owner_1",
      senderName: "AhsanTCr",
      senderStreakDays: 0,
      text: "Club notice from studio owner",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );
  await assertSucceeds(
    devOwnerDb.collection("app_config").doc("remote_control").update({
      clubChatReadOnlyMode: false,
    })
  );

  // Globally blocked Bob still cannot post in Club Lounge
  await assertFails(
    bobDb.collection("club_chat_messages").doc("msg_bob_blocked").set({
      senderId: BOB_UID,
      senderName: "Bob Stone",
      senderStreakDays: 1,
      text: "Blocked user message",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );

  // Unblocked Alice CAN post and Developer Studio owner CAN delete any Club Lounge message
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_alice_ok").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 2,
      text: "Hello club",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );
  await assertSucceeds(devOwnerDb.collection("club_chat_messages").doc("msg_alice_ok").delete());

  // Alice can delete her own account documents (profile, leaderboard_stats, presence, subcollections)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      memberCode: "GP-1001",
      fullName: "Alice Vance",
      email: "alice@test.com",
      role: "MEMBER",
      joinedDate: "Nov 16, 2026",
      referralCode: "GP-REF-1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());
});

test("Popup telemetry & Developer Studio deep analytics access boundaries", async () => {
  const devOwnerDb = getDb(
    testEnv.authenticatedContext("dev_owner_1", {
      email: "ahaan.pc.in@gmail.com",
      email_verified: true,
    })
  );
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID, { email: "bob@test.com", email_verified: true }));

  // Alice can record her own popup telemetry
  await assertSucceeds(
    aliceDb.collection("popup_telemetry").doc(ALICE_UID).set({
      userId: ALICE_UID,
      memberName: "Alice Vance",
      donateImpressions: 1,
      tellUsImpressions: 0,
      totalPopupTaps: 2,
      donateCtaTaps: 1,
      whatsAppCtaTaps: 1,
      supportLinkTaps: 0,
      dismissTaps: 1,
      lastActionLabel: "Copied JazzCash",
      lastInteractedAtMs: Date.now(),
      updatedAt: serverTimestamp(),
    })
  );

  // Bob cannot list telemetry or read Alice's telemetry
  await assertFails(bobDb.collection("popup_telemetry").get());
  await assertFails(bobDb.collection("popup_telemetry").doc(ALICE_UID).get());

  // Developer Studio owner CAN read telemetry, users, and collectionGroup attendance/memberships
  await assertSucceeds(devOwnerDb.collection("popup_telemetry").get());
  await assertSucceeds(devOwnerDb.collection("users").get());
  await assertSucceeds(devOwnerDb.collectionGroup("attendance").get());
  await assertSucceeds(devOwnerDb.collectionGroup("memberships").get());
});

test("Dynamic maxChatEditMinutes Live Sync enforces Studio edit limits in Club Lounge and DM threads", async () => {
  const devOwnerDb = getDb(
    testEnv.authenticatedContext("dev_owner_1", {
      email: "ahaan.pc.in@gmail.com",
      email_verified: true,
    })
  );
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  const threadId = `${ALICE_UID}_${BOB_UID}`;
  const futureExpiry = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);
  const minsAgo15 = new Date(Date.now() - 15 * 60 * 1000);
  const minsAgo35 = new Date(Date.now() - 35 * 60 * 1000);
  const minsAgo7 = new Date(Date.now() - 7 * 60 * 1000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = getDb(ctx);
    await db.collection("club_chat_messages").doc("msg_15m").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 1,
      text: "15m old club msg",
      createdAt: minsAgo15,
      expiresAt: futureExpiry,
    });
    await db.collection("club_chat_messages").doc("msg_35m").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 1,
      text: "35m old club msg",
      createdAt: minsAgo35,
      expiresAt: futureExpiry,
    });
    await db.collection("club_chat_messages").doc("msg_7m").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 1,
      text: "7m old club msg",
      createdAt: minsAgo7,
      expiresAt: futureExpiry,
    });
    await db.collection("chat_threads").doc(threadId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "Hi",
      lastSenderId: ALICE_UID,
      updatedAt: minsAgo15,
    });
    await db.collection("chat_threads").doc(threadId).collection("messages").doc("dm_15m").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      text: "15m old DM",
      createdAt: minsAgo15,
      expiresAt: futureExpiry,
    });
  });

  // Without remote_control doc, default 10-minute window rejects 15m edits but allows 7m edits
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_15m").update({
      text: "Too late default",
      editedAt: serverTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("chat_threads").doc(threadId).collection("messages").doc("dm_15m").update({
      text: "Too late DM default",
      editedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_7m").update({
      text: "Within default 10m",
      editedAt: serverTimestamp(),
    })
  );

  // Publishing maxChatEditMinutes = 30 unlocks 15m edits in both Club Lounge and DM, while blocking 35m
  await assertSucceeds(
    devOwnerDb.collection("app_config").doc("remote_control").set({
      maxChatEditMinutes: 30,
    })
  );
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_15m").update({
      text: "Allowed within 30m",
      editedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chat_threads").doc(threadId).collection("messages").doc("dm_15m").update({
      text: "Allowed DM within 30m",
      editedAt: serverTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_35m").update({
      text: "Blocked past 30m",
      editedAt: serverTimestamp(),
    })
  );

  // Lowering maxChatEditMinutes = 5 blocks 7m edits immediately
  await assertSucceeds(
    devOwnerDb.collection("app_config").doc("remote_control").set({
      maxChatEditMinutes: 5,
    })
  );
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_7m").update({
      text: "Blocked past 5m",
      editedAt: serverTimestamp(),
    })
  );
});

test("Pro member allowlist bypasses Club Lounge read-only mode and edit windows while honoring moderator blocks", async () => {
  const devOwnerDb = getDb(
    testEnv.authenticatedContext("dev_owner_1", {
      email: "ahaan.pc.in@gmail.com",
      email_verified: true,
    })
  );
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID, { email: "bob@test.com", email_verified: true }));
  const threadId = `${ALICE_UID}_${BOB_UID}`;
  const futureExpiry = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);
  const minsAgo45 = new Date(Date.now() - 45 * 60 * 1000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = getDb(ctx);
    await db.collection("club_chat_messages").doc("msg_pro_old").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 3,
      text: "Old club msg",
      createdAt: minsAgo45,
      expiresAt: futureExpiry,
    });
    await db.collection("chat_threads").doc(threadId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "Hi",
      lastSenderId: ALICE_UID,
      updatedAt: minsAgo45,
    });
    await db.collection("chat_threads").doc(threadId).collection("messages").doc("dm_pro_old").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      text: "Old DM msg",
      createdAt: minsAgo45,
      expiresAt: futureExpiry,
    });
  });

  // Grant Pro to Alice while Club Lounge is read-only and Bob is standard member
  await assertSucceeds(
    devOwnerDb.collection("app_config").doc("remote_control").set({
      clubChatReadOnlyMode: true,
      maxChatEditMinutes: 10,
      proMemberUserIds: [ALICE_UID],
      blockedChatUserIds: [],
    })
  );

  // Standard Bob cannot post in read-only Club Lounge, whereas Pro Alice CAN
  await assertFails(
    bobDb.collection("club_chat_messages").doc("msg_bob_ro").set({
      senderId: BOB_UID,
      senderName: "Bob Stone",
      senderStreakDays: 1,
      text: "Blocked for non-Pro",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_alice_ro").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 3,
      text: "Pro post in read-only!",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );

  // Pro Alice can also edit 45-minute-old Club Lounge and DM messages past 10-min limit
  await assertSucceeds(
    aliceDb.collection("club_chat_messages").doc("msg_pro_old").update({
      text: "Edited as Pro past window",
      editedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chat_threads").doc(threadId).collection("messages").doc("dm_pro_old").update({
      text: "DM edited as Pro past window",
      editedAt: serverTimestamp(),
    })
  );

  // Even Pro Alice is blocked if a moderator puts her in blockedChatUserIds
  await assertSucceeds(
    devOwnerDb.collection("app_config").doc("remote_control").update({
      blockedChatUserIds: [ALICE_UID],
    })
  );
  await assertFails(
    aliceDb.collection("club_chat_messages").doc("msg_alice_blocked").set({
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      senderStreakDays: 3,
      text: "Should stay blocked",
      createdAt: serverTimestamp(),
      expiresAt: futureExpiry,
    })
  );
});

test("Camera-only 15s Club Stories, likes, chunks, badges, and smart reminder settings security rules", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID, { email: "bob@test.com", email_verified: true }));
  const validExpiry = new Date(Date.now() + 24 * 60 * 60 * 1000);
  const invalidOver15Expiry = new Date(Date.now() + 30 * 60 * 60 * 1000);

  // Story exceeding 15 seconds MUST FAIL
  await assertFails(
    aliceDb.collection("club_stories").doc("story_too_long").set({
      authorUid: ALICE_UID,
      authorName: "Alice Vance",
      authorStreakDays: 7,
      caption: "Too long clip",
      durationSeconds: 18,
      chunkCount: 1,
      likeCount: 0,
      likedByMap: {},
      createdAt: serverTimestamp(),
      expiresAt: validExpiry,
    })
  );

  // Story exceeding 25h TTL MUST FAIL
  await assertFails(
    aliceDb.collection("club_stories").doc("story_bad_ttl").set({
      authorUid: ALICE_UID,
      authorName: "Alice Vance",
      authorStreakDays: 7,
      caption: "Bad expiry",
      durationSeconds: 12,
      chunkCount: 1,
      likeCount: 0,
      likedByMap: {},
      createdAt: serverTimestamp(),
      expiresAt: invalidOver15Expiry,
    })
  );

  // Valid 15s story + chunk succeeds for Alice
  const storyRef = aliceDb.collection("club_stories").doc("story_ok_1");
  await assertSucceeds(
    storyRef.set({
      authorUid: ALICE_UID,
      authorName: "Alice Vance",
      authorStreakDays: 7,
      caption: "Morning squat session!",
      durationSeconds: 15,
      chunkCount: 1,
      likeCount: 0,
      likedByMap: {},
      createdAt: serverTimestamp(),
      expiresAt: validExpiry,
    })
  );
  await assertSucceeds(
    storyRef.collection("chunks").doc("chunk_0").set({
      storyId: "story_ok_1",
      authorUid: ALICE_UID,
      chunkIndex: 0,
      data: "AAAA",
    })
  );

  // Bob can read story + chunk, and toggle ONLY his own like
  const bobStoryRef = bobDb.collection("club_stories").doc("story_ok_1");
  await assertSucceeds(bobStoryRef.get());
  await assertSucceeds(bobStoryRef.collection("chunks").get());
  await assertSucceeds(
    bobStoryRef.update({
      likedByMap: { [BOB_UID]: true },
      likeCount: 1,
    })
  );

  // Bob CANNOT spoof Alice's like or inflate likeCount
  await assertFails(
    bobStoryRef.update({
      likedByMap: { [BOB_UID]: true, [ALICE_UID]: true },
      likeCount: 2,
    })
  );
  await assertFails(bobStoryRef.delete());

  // Bob can record his own view on Alice's story; Alice (author) can list viewers; Bob cannot list viewers or spoof Alice's viewer doc
  await assertSucceeds(
    bobStoryRef.collection("viewers").doc(BOB_UID).set({
      viewerUid: BOB_UID,
      storyId: "story_ok_1",
      storyAuthorUid: ALICE_UID,
      viewerName: "Bob Builder",
      viewedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobStoryRef.collection("viewers").doc("carol_1").set({
      viewerUid: "carol_1",
      storyId: "story_ok_1",
      storyAuthorUid: ALICE_UID,
      viewerName: "Spoof",
      viewedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobStoryRef.collection("viewers").doc(BOB_UID).set({
      viewerUid: BOB_UID,
      storyId: "story_ok_1",
      storyAuthorUid: BOB_UID,
      viewerName: "Wrong Author",
      viewedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(storyRef.collection("viewers").orderBy("viewedAt", "desc").get());
  await assertFails(bobStoryRef.collection("viewers").orderBy("viewedAt", "desc").get());

  // Alice can record her own badge and smart settings with subscribedAuthorIds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("badges").doc("streak_7").set({
      userId: ALICE_UID,
      badgeKey: "streak_7",
      tier: "BRONZE",
      unlockedDateLabel: "Dec 15, 2026",
      unlockedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("badges").doc("streak_14").set({
      userId: ALICE_UID,
      badgeKey: "streak_14",
      tier: "SILVER",
      unlockedDateLabel: "Dec 15, 2026",
      unlockedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("notifications").set({
      userId: ALICE_UID,
      attendanceReminders: true,
      nutritionGoalReminders: true,
      membershipExpiryAlerts: true,
      gymAnnouncements: true,
      leaderboardUpdates: false,
      workoutReminderHour: 18,
      hydrationNudgeEnabled: true,
      streakAtRiskAlertEnabled: true,
      subscribedAuthorIds: [BOB_UID],
      updatedAt: serverTimestamp(),
    })
  );
});

test("API Security Alerts: signed-in caller creates validated alert; only Developer Studio owner/admin reads, resolves, or deletes", async () => {
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  const devOwnerDb = getDb(
    testEnv.authenticatedContext("dev_owner_1", {
      email: "ahaan.pc.in@gmail.com",
      email_verified: true,
    })
  );

  await assertFails(unauthDb.collection("api_security_alerts").get());

  // Cannot pre-resolve or spoof another UID
  await assertFails(
    aliceDb.collection("api_security_alerts").doc("alert_spoof").set({
      userId: BOB_UID,
      alertType: "TAMPER_SIGNATURE_MISMATCH",
      providerId: "APP_BINARY",
      keyHint: "none",
      reason: "Spoofed",
      packageName: "com.gymchal.ahsantcr",
      certSha256Prefix: "abcd1234",
      appVersion: "1.0.0",
      resolved: false,
      createdAt: serverTimestamp(),
    })
  );

  // Valid alert creation succeeds
  await assertSucceeds(
    aliceDb.collection("api_security_alerts").doc("alert_1").set({
      userId: ALICE_UID,
      alertType: "KEY_REVOKED_OR_INVALID",
      providerId: "GROQ",
      keyHint: "••••9f2a",
      reason: "Groq returned HTTP 401 on default key.",
      packageName: "com.gymchal.ahsantcr",
      certSha256Prefix: "1234567890abcdef",
      appVersion: "1.0.15",
      resolved: false,
      createdAt: serverTimestamp(),
    })
  );

  // Regular member cannot list, read, resolve, or delete alerts
  await assertFails(aliceDb.collection("api_security_alerts").get());
  await assertFails(aliceDb.collection("api_security_alerts").doc("alert_1").get());
  await assertFails(aliceDb.collection("api_security_alerts").doc("alert_1").update({ resolved: true }));
  await assertFails(aliceDb.collection("api_security_alerts").doc("alert_1").delete());

  // Verified Developer Studio owner can list, resolve, and delete alerts
  await assertSucceeds(devOwnerDb.collection("api_security_alerts").orderBy("createdAt", "desc").get());
  await assertSucceeds(devOwnerDb.collection("api_security_alerts").doc("alert_1").update({ resolved: true }));
  await assertSucceeds(devOwnerDb.collection("api_security_alerts").doc("alert_1").delete());
});

test("Developer Studio owner can remove member from ranks and permanently delete member Firestore account", async () => {
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID, { email: "bob@test.com", email_verified: true }));
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }));
  const unverifiedOwnerDb = getDb(
    testEnv.authenticatedContext("dev_unverified", {
      email: "ahaan.pc.in@gmail.com",
      email_verified: false,
    })
  );
  const devOwnerDb = getDb(
    testEnv.authenticatedContext("dev_owner_1", {
      email: "ahaan.pc.in@gmail.com",
      email_verified: true,
    })
  );

  // Seed Bob profile, subcollections, leaderboard stats, presence, popup_telemetry, and referral
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      memberCode: "GS-7711",
      fullName: "Bob Builder",
      email: "bob@test.com",
      role: "MEMBER",
      joinedDate: "Dec 1, 2026",
      referralCode: "GSBOB1",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("memberships").doc("current").set({
      userId: BOB_UID,
      planName: "GymSlot All-Access Pro",
      monthlyFeeUsd: 49,
      membershipStartDate: "Dec 1, 2026",
      cycleStartDate: "Dec 1, 2026",
      cycleEndDate: "Dec 31, 2026",
      nextRenewalDate: "Jan 1, 2027",
      status: "ACTIVE",
      autoRenewEnabled: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("badges").doc("streak_3").set({
      userId: BOB_UID,
      badgeKey: "streak_3",
      tier: "BRONZE",
      unlockedDateLabel: "Dec 15, 2026",
      unlockedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("leaderboard_stats").doc(BOB_UID).set({
      userId: BOB_UID,
      memberName: "Bob Builder",
      currentStreakDays: 4,
      longestStreakDays: 6,
      monthlyVisits: 8,
      weeklyTargetMetWeeks: 2,
      healthyHabitsScore: 78,
      verifiedReferralsCount: 0,
      isMonthlyWinner: false,
      monthKey: "2026-12",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("presence").doc(BOB_UID).set({
      userId: BOB_UID,
      isOnline: true,
      lastActiveAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("popup_telemetry").doc(BOB_UID).set({
      userId: BOB_UID,
      memberName: "Bob Builder",
      donateImpressions: 1,
      tellUsImpressions: 0,
      totalPopupTaps: 1,
      donateCtaTaps: 0,
      whatsAppCtaTaps: 0,
      supportLinkTaps: 0,
      dismissTaps: 1,
      lastActionLabel: "Dismiss",
      lastInteractedAtMs: Date.now(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("referrals").doc(`ref_${BOB_UID}`).set({
      referrerCode: "GSALICE1",
      referredUserId: BOB_UID,
      referredName: "Bob Builder",
      status: "PENDING_VERIFICATION",
      isVerified: false,
      createdAt: serverTimestamp(),
    })
  );

  // Regular member and unverified owner CANNOT remove Bob's rank or delete Bob's account
  await assertFails(aliceDb.collection("leaderboard_stats").doc(BOB_UID).delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
  await assertFails(unverifiedOwnerDb.collection("leaderboard_stats").doc(BOB_UID).delete());
  await assertFails(unverifiedOwnerDb.collection("users").doc(BOB_UID).delete());

  // Verified Developer Studio owner can remove Bob from ranks and wipe Bob's account + subcollections
  await assertSucceeds(devOwnerDb.collection("leaderboard_stats").doc(BOB_UID).delete());
  await assertSucceeds(devOwnerDb.collection("users").doc(BOB_UID).collection("memberships").doc("current").delete());
  await assertSucceeds(devOwnerDb.collection("users").doc(BOB_UID).collection("badges").doc("streak_3").delete());
  await assertSucceeds(devOwnerDb.collection("presence").doc(BOB_UID).delete());
  await assertSucceeds(devOwnerDb.collection("popup_telemetry").doc(BOB_UID).delete());
  await assertSucceeds(devOwnerDb.collection("referrals").doc(`ref_${BOB_UID}`).delete());
  await assertSucceeds(devOwnerDb.collection("users").doc(BOB_UID).delete());
});

