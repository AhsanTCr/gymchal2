# GymChal Studio Upgrade, Interactive Launch, WhatsApp Chat Alerts & Account Controls

A cohesive architectural upgrade transforming the hidden developer controls into a full-screen collapsible-sidebar studio, adding a discreet member account deletion flow, extending the launch experience to a 3.5-second interactive pulse splash with a 2-second Home Live Rank auto-peek, and delivering WhatsApp-style push notifications with direct room deep-linking while maintaining strict Google Play policy compliance.

### User Review & Critical Decisions

> [!IMPORTANT]
> **Play Protect & Security Policy Boundary**: Bypassing, cloaking, or evading Google Play Protect cannot be implemented, as deceptive anti-detection violates platform security and Google Play policy. Instead, this plan enforces legitimate **Play-Policy compliant hardening**: stripping unused transitive permissions, avoiding dynamic code execution, configuring clean release R8 optimization & keep rules, using standard system `FileProvider` + `PackageInstaller` for authorized updates, and maintaining consistent release keystore signing so builds remain trustworthy to Android's package verifier.

- **Confirmed Decision 1 — Discreet Delete Account Placement**: Placed as a subtle icon action inside the Profile Hero overflow/action area, gated behind a two-step confirmation dialog (with Google re-authentication recovery if Firebase requires a fresh sign-in) before purging Firestore records and the Auth account.
- **Confirmed Decision 2 — Full-Screen Developer Studio Navigation**: Replaced the constrained popup modal with a full-screen studio layout featuring a collapsible slide-out sidebar drawer with rail icons across phones and tablets, complete with an offline connectivity pre-check before global cloud publishing.
- **Confirmed Decision 3 — WhatsApp-Style Chat Notifications**: Adopted `MessagingStyle` grouped notifications with a runtime `POST_NOTIFICATIONS` permission prompt on Android 13+ and intent deep-linking that opens the exact Club Lounge or Direct Message room on tap.
- **Confirmed Decision 4 — Launch & Home Auto-Peek Timing**: Extended the interactive pulse splash to **3.5 seconds** with touch shockwaves, paired with a **once-per-launch 2-second Live Rank auto-peek** on the Home Hero dial that immediately yields if the user taps manually.

---

### 1. Overview & Core Concept

- **What It Does**:
  - **Full-Screen Developer Studio**: Gives the authorized creator a complete, distraction-free command workspace to customize remote overlays, live tickers, timed popups, custom branding banners, business/membership parameters, AI/chat governance, instant broadcasts, and update controls, synced live to every client with upfront internet checks.
  - **Discreet Member Account Deletion**: Gives members full self-service control over their data privacy from a subtle Profile Hero action without cluttering primary gym workflows.
  - **Interactive 3.5s Pulse Launch & 2s Live Rank Peek**: Makes cold app startup feel responsive and alive via tap-reactive shockwave ripples and orbital progress stages, then highlights competitive club standing on Home arrival before settling back to daily metrics.
  - **WhatsApp-Grade Chat Alerts**: Delivers rich grouped conversation alerts that jump straight into the active message thread when tapped.
- **Target Audience / Persona**:
  - **Gym Members** checking in daily, tracking streaks/rank, and chatting in Club Lounge or Direct Messages.
  - **App Owner / Studio Operator** managing live app configuration, broadcasts, branding, and releases directly on-device.
- **Key Value**: Combines production-grade user privacy, high-craft kinetic UI feedback, real-time messaging responsiveness, and deep operator control in one unified release.

---

### 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Interactive 3.5s Pulse Launch**:
     - App opens into a dark studio canvas displaying the floating GymChal emblem inside an animated orbital ring, live readiness milestones (*Initializing GymCore → Syncing Telemetry → Club Ready*), ambient particle glow, and creator signature at the bottom.
     - Tapping anywhere on the splash emits expanding cyan/blue ripple shockwaves with crisp haptic feedback while the 3.5s timer completes smoothly into the Auth or Home shell.
  2. **Home Entrance 2-Second Live Rank Auto-Peek**:
     - On first Home appearance per app launch, the Hero Streak & Rank card reveals in `Daily Pulse` mode, smoothly flips to `Live Rank` after a brief settle (~450ms) to showcase club rank and arc sweep for **2 seconds**, then smoothly animates back to `Daily Pulse`.
     - If the user taps either pill during the showcase, the auto-return timer cancels immediately so manual control always takes priority.
  3. **WhatsApp-Style Messaging Notifications & Deep-Link**:
     - On entering the authenticated member shell (Android 13+), a clean Compose prompt asks for notification permission if not yet granted.
     - When an incoming Direct Message or Club Lounge message arrives while the user is outside that room (or backgrounded), a high-priority `MessagingStyle` notification displays the sender `Person`, stacked unread lines, and room context.
     - Tapping the notification launches or resumes the main activity and navigates directly into that exact DM thread or Club Lounge room.
  4. **Full-Screen Developer Studio with Collapsible Sidebar**:
     - Entering the hidden access passcode opens a full-screen edge-to-edge workspace.
     - On compact phones, a top app bar menu button toggles a `ModalNavigationDrawer` slide-out sidebar alongside a compact quick-rail header; on medium/expanded screens, a collapsible icon rail expands smoothly into full labeled sidebar navigation (`Overlays`, `Popups`, `Toggles`, `Branding`, `Business`, `AI & Chat`, `Broadcast`, `Updates`).
     - An upfront connectivity banner warns immediately when offline and blocks cloud publishing gracefully until connectivity returns, while keeping local preview testing instant.
  5. **Discreet Delete Account Flow**:
     - Inside the Profile Hero top action menu sits a subtle, clearly labeled destructive option (`Delete Account`) accompanied by a small delete icon in the overflow menu / subtle action slot.
     - Selecting it opens a two-stage confirmation modal explaining permanent removal of attendance, nutrition, membership, chat presence, leaderboard rank, and account sign-in, requiring explicit confirmation (and seamlessly prompting Google re-authentication if Firebase Auth requires a recent session token).

- **Visual Identity & Theme**:
  - *Aesthetic Direction*: High-contrast Athletic Telemetry Studio — crisp dark-slate atmospheric splash and studio workspace paired with Material 3 semantic surfaces across the member experience.
  - *Color Palette & Mood*: Deep obsidian navy (`#070C18`–`#0D1730`) for splash & full-screen studio chrome, electric studio blue (`primary`) and cyan telemetry accents (`infoCyan`) for active dials, emerald (`activeGreen`) for live cloud sync, amber (`warningAmber`) for Live Rank highlights & offline notices, and semantic crimson (`error`) strictly scoped to destructive account deletion confirmations.
  - *Typography & Hierarchy*: Clean Material 3 typographic scale using tabular numeric figures (`tnum`) on live counters, rank badges, and studio metric cards, with clear display headlines and compact pill labels.
  - *Component Styling & Layout*: Edge-to-edge safe drawing insets (`WindowInsets.safeDrawing`), 48dp minimum touch targets on every rail item, overflow trigger, and dial pill, plus responsive `ModalNavigationDrawer` / expandable rail geometry for phones, foldables, and tablets.
- **Interactive Feedback & Motion**:
  - Spring-driven arc transitions (`Spring.DampingRatioNoBouncy`) on the Home Hero dial during the 2s Live Rank peek.
  - Gesture-driven radial shockwave canvas animations and subtle haptics on the 3.5s splash screen.
  - Animated preset badges, live connectivity pulse indicator, and instant status banners inside the Full-Screen Developer Studio.

---

### 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Full-Screen Studio with Collapsible Sidebar vs. Tabbed Popup Dialog**:
  - *Chosen Approach*: Full-screen studio overlay/modal (`usePlatformDefaultWidth = false`, edge-to-edge) with a collapsible slide-out drawer & rail icons covering all 8 deep configuration domains.
  - *Why*: Eliminates cramped chip-wrapping and nested scroll friction when editing multi-field popups, custom branding banners, business rules, and JSON presets on mobile and tablet viewports.
  - *Alternatives Considered*: Keeping a multi-row `FlowRow` inside a centered dialog (crowded on small screens and hard to scale with deep per-screen toggles).
- **Decision 2 — Discreet Profile Hero Menu Trigger + Multi-Step Auth/Data Purge**:
  - *Chosen Approach*: Place the small Delete Account trigger cleanly inside the Profile Hero top menu, backed by owner-scoped Firestore delete rules for user profile/subcollections/stats and Firebase Auth deletion with Credential Manager re-auth fallback.
  - *Why*: Satisfies user privacy expectations and Play account-deletion requirements while keeping accidental taps near zero.
  - *Alternatives Considered*: Prominent red card at the bottom of Profile (too visually loud for daily gym use) or Auth-only deletion (would leave orphaned member records in Firestore).
- **Decision 3 — Launch-Scoped Rank Auto-Peek vs. Every-Visit Auto-Toggle**:
  - *Chosen Approach*: Hold a launch/session-scoped flag so the 2-second `Live Rank` auto-peek runs once per launch upon first Home entry and aborts immediately on manual tap.
  - *Why*: Showcases live competitive standing effortlessly on arrival without annoying repeat users every time they switch back from Attendance or Chat tabs.
  - *Alternatives Considered*: Triggering on every tab switch (distracting and fights user intent).
- **Decision 4 — Play-Policy Compliant Build Hardening vs. Play Protect Evasion**:
  - *Chosen Approach*: Strictly keep standard Android APIs, minimal manifest permissions, zero dynamic code loading, R8 shrinking (`isMinifyEnabled = true`), and consistent keystore signing.
  - *Why*: Protects device integrity, guarantees compliance with Google Play policies, and prevents false heuristic flags caused by suspicious obfuscation or permission bloat.
  - *Alternatives Considered*: Custom runtime loaders or anti-analysis tricks (rejected as unsafe and policy-violating).

---

### 4. Technical Architecture & Data Strategy

- **Architecture & Component Diagram**:

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    MAIN ACTIVITY & INTENT ROUTING                       │
│  SingleTop Launch ─► Capture Deep-Link Extras (roomId, partnerUid)      │
│  Notification Tap ─► Forward Target Chat Room into Navigation Shell     │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                     ROOT NAVIGATION & LAUNCH SHELL                      │
│  ┌──────────────────────────┐    ┌──────────────────────────────────┐   │
│  │  3.5s Interactive Splash │───►│   Auth Gate / Member Shell       │   │
│  │  • Touch Ripple Canvas   │    │   • Runtime POST_NOTIFICATIONS   │   │
│  │  • Orbital Milestones    │    │   • Launch Flag: 2s Rank Peek    │   │
│  └──────────────────────────┘    └───────────────┬──────────────────┘   │
└──────────────────────────────────────────────────┼──────────────────────┘
                                                   │
          ┌────────────────────────────────────────┼───────────────────────────────────────┐
          ▼                                        ▼                                       ▼
┌──────────────────────┐              ┌───────────────────────────┐           ┌───────────────────────────┐
│  HOME DASHBOARD      │              │  WHATSAPP-STYLE CHAT      │           │  PROFILE HERO & PRIVACY   │
│  • Dial Mode State   │              │  • MessagingStyle Stack   │           │  • Discreet Menu Action   │
│    (Daily <-> Rank)  │              │  • Person & Room Grouping │           │  • 2-Step Confirm Dialog  │
│  • 2s Launch Peek    │              │  • Deep-Link Dispatch     │           │  • Firestore Batch Purge  │
│  • Cancel on Tap     │              │  • Lounge & DM Listeners  │           │  • Auth Delete + Re-Auth  │
└──────────────────────┘              └───────────────────────────┘           └─────────────┬─────────────┘
                                                                                            │
                                      ┌─────────────────────────────────────────────────────┘
                                      ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                 FULL-SCREEN DEVELOPER STUDIO (PIN 621238241)            │
│  ┌───────────────────────────────┐    ┌──────────────────────────────┐  │
│  │ Collapsible Sidebar / Rail    │───►│ Deep Control Panes           │  │
│  │ • Drawer (Phone) / Rail (Tab) │    │ • Overlays & Custom Banners  │  │
│  │ • Offline Connectivity Guard  │    │ • Popups, Business, AI/Chat  │  │
│  │ • Owner Email Verification    │    │ • Broadcasts & App Updates   │  │
│  └───────────────────────────────┘    └──────────────┬───────────────┘  │
└──────────────────────────────────────────────────────┼──────────────────┘
                                                       ▼
                                      ┌────────────────────────────────┐
                                      │ FIRESTORE + SECURITY RULES     │
                                      │ • /app_config/remote_control   │
                                      │ • Owner-scoped delete rules    │
                                      └────────────────────────────────┘
```

- **Data Model & State**:
  - **Studio Remote Config State**: Extends real-time studio controls to also drive custom in-app branding banner text/CTA visibility, per-screen layout/feature overrides, business parameters (monthly fee, grace days, QR refresh interval, offline guest allowance), AI/chat controls (system prompt override, edit time window), and one-tap broadcast alerts—synced via Firestore with local SharedPreferences fallback.
  - **Launch & Notification Session State**:
    - Session-scoped `hasAutoPeekedRankThisLaunch` flag coordinating the 2s Home Hero dial transition without repeating on subsequent tab switches.
    - Pending chat navigation state holding `roomId`, `partnerUid`, `partnerName`, and `isDirect` extracted from `MainActivity` `onCreate` and `onNewIntent`.
    - In-memory recent message buffer per `roomId` inside the notification engine so `NotificationCompat.MessagingStyle` stacks consecutive unread messages cleanly like WhatsApp until the room is opened or notification is cleared.
  - **Account Deletion State**: Tracks deletion progress (`Idle`, `DeletingData`, `ReauthRequired`, `Error`) so UI feedback and rollback/retry stay deterministic.

- **Interactive Component & State Mapping**:
  - **Interactive Splash Canvas**: `pointerInput` tap/drag detection captures touch coordinates, spawns timestamped expanding ripple waves inside the `Canvas` draw pass, advances milestone labels across the 3.5-second window, and fires `onSplashFinished` cleanly on completion.
  - **Home Hero Dial Switcher**: `LaunchedEffect` keyed on launch flag schedules `450ms -> LIVE_RANK -> 2000ms -> DAILY_PULSE`; tapping either `HeroModePill` sets `userInteracted = true`, immediately cancelling the revert coroutine and locking the user's choice.
  - **Notification Permission & MessagingStyle Delivery**: Entering the member shell triggers a one-time Android 13+ permission check via `rememberLauncherForActivityResult(RequestPermission())`; incoming DM/Club messages append to the room's `MessagingStyle` history and emit a `PendingIntent` carrying room extras into `MainActivity` (`singleTop`), which updates a `StateFlow`/callback observed by the NavHost to open the room and clear its stacked notification buffer.
  - **Full-Screen Developer Studio Sidebar & Live Publish**: `ModalNavigationDrawer` (plus collapsible rail toggle on wider viewports) switches active workspace sections without losing unsaved `draft` edits; clicking **Publish Live** checks `NetworkConnectivityHelper` first—failing fast with an actionable offline alert if disconnected—before writing to Firestore and syncing across active clients.
  - **Discreet Account Deletion & Firestore Rules**: Confirming deletion in the Profile Hero dialog runs a repository purge deleting member-owned subcollections (`memberships`, `payment_requests`, `payments`, `attendance`, `food_logs`, `settings`), `/leaderboard_stats/{uid}`, `/presence/{uid}`, and `/users/{uid}`, followed by `FirebaseUser.delete()`. Updated Firestore security rules permit `isOwner(userId)` deletion on those exact owner-scoped paths (deployed cleanly alongside the build) and trigger a Credential Manager re-authentication flow if Firebase throws `FirebaseAuthRecentLoginRequiredException`.
