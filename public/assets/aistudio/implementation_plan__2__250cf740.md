# GymChal WhatsApp-Style Chat Overhaul

A complete architectural, visual, and interactive upgrade transforming GymChal's lightweight Chat tab into a flagship, WhatsApp-caliber messaging hub—with dedicated full-screen group and 1-on-1 rooms, live online counts, typing indicators, read receipts, unread notifications, swipe-to-reply, emoji reactions, gallery photo sharing, silky studio animations, and a rock-solid keyboard layout fix.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The following decisions were confirmed during clarification and drive every part of this overhaul:

- **Confirmed Decision 1 (Room Backdrop)**: **Clean Smooth Gradient Studio Backdrop** — adapts seamlessly across all five app themes (`System`, `Light`, `Dark`, `Emerald Carbon`, `Sunset Crimson`) with zero hardcoded colors.
- **Confirmed Decision 2 (Message Actions & Media)**: **Reply, Emoji Reactions, Copy, Delete, and Gallery Photo** — complete long-press / swipe interaction suite plus zero-permission gallery image picker and full-screen photo lightbox.
- **Confirmed Decision 3 (Live Status & Notifications)**: **Online Count, Typing Indicator, Read Ticks, and Unread Badges** — real-time Club Lounge active member counter, DM typing pulses, single/double read checkmarks, unread counters across hub & bottom navigation, and in-app new-message alerts.
- **Full-Screen Room Experience**: Tapping **Club Lounge** or any **Direct Message conversation** opens a **true full-screen chat room** (hiding the bottom navigation bar completely) with smooth edge slide transitions and back navigation returning to the Chats Hub.
- **Balanced Motion & Universal Responsiveness**: Smooth, tasteful animations (*"Not Lifeless, Not Overdone"*) paired with zero-overlap, container-driven layouts so every bubble, header, pill, and composer adapts cleanly across all phone sizes and font scales—fixing the bug where tapping the input pushed the composer bar too high above the keyboard.

---

## 1. Overview & Core Concept

- **What It Does**: Splits Chat cleanly into two layers like modern messaging apps:
  1. **Chats Hub** (when tapping the bottom Chat tab): Presents the **Club Lounge** room card (showing live online member count, unread badge, and latest club message) alongside the **Direct Messages** inbox list and a **`+` New Chat** trigger to message any member.
  2. **Full-Screen Chat Rooms** (when entering Club Lounge or any 1-on-1 conversation): Hides the bottom navigation bar to maximize reading and typing space, unlocking full WhatsApp-style messaging tools, animations, media viewing, and live presence.
- **Target Audience / Persona**: Gym members coordinating workouts, checking who is active in the club right now, sharing training/meal photos, and messaging training partners 1-on-1.
- **Key Value**: Solves the cramped tabbed layout and keyboard jump bug, elevates every message interaction from a single delete button to a complete messaging toolkit, and ensures full visual parity with the app's 5-theme studio system.

---

## 2. User Experience & Visual Design

### Key User Flows
1. **Chats Hub Inbox (Entry Screen)**:
   - Top bar displays *"Chats"*, subtle live active summary (e.g. `8 active now`), and quick search filter across conversations.
   - **Club Lounge Featured Card**: Prominent studio card featuring an animated green pulse dot with live **Online Count** (e.g., `12 online`), latest sender snippet, timestamp, and unread pill when new group messages arrive.
   - **Direct Messages List**: Clean 1-on-1 rows displaying partner avatar + online status dot, last message preview (or `"Photo"` indicator + sent/read ticks), relative timestamp, and unread count badge.
   - **Floating `+` New Chat Button**: Crisp bottom-right studio FAB (and quick action when list is empty) opens the themed Member Directory bottom sheet with live online dots and search.
2. **Full-Screen Group & 1-on-1 Rooms (Bottom Nav Hidden)**:
   - **Entry Transition**: Tapping Club Lounge or a DM row slides smoothly into full-screen (`BottomBar` hidden seamlessly; system Back / top-left Back arrow returns to Chats Hub).
   - **Club Lounge Header**: Shows back arrow, club emblem, *"Club Lounge"*, and live `"12 members online"` subtitle (or `"30D auto-clean"` note tucked cleanly into an info popover rather than cluttering the header).
   - **Direct Chat Header**: Shows back arrow, partner avatar with online dot, name, and dynamic status (`"Online"`, `"Typing..."` animated ellipsis, or `"Active today"`). Tapping the header opens a sleek **Member Quick Card** (showing streak, `@handle`, and bio).
3. **WhatsApp-Style Message Interactions & Gallery Photos**:
   - **Swipe-to-Reply, Edit & Long-Press Menu**: Swiping right on any bubble triggers a crisp haptic tick and springs cleanly to quote that message above the composer; long-pressing reveals a **Floating Quick-Reaction Bar** (`👍 🔥 💪 ❤️ 😂`) plus a compact themed menu (**Reply**, **Pin to Room**, **Copy Text**, **Edit** within 10 minutes on your own messages with an `"edited"` tag, and **Delete** with confirmation).
   - **Quoted Replies & Pinned Banner**: Replying attaches a sleek vertical-accent quote bar both above the composer (with `×` cancel) and inside the delivered bubble; pinning any important message (e.g., *"Leg session @ 7 PM"*) anchors a slim 1-line **Pinned Banner** beneath the room header—tap either quotes or the pinned banner to scroll & highlight the original message.
   - **Gallery Photo & Workout Card Sharing**: Tapping the attachment trigger (`+` / clip) offers **Gallery Photo** (zero-permission `PickVisualMedia` picker with thumbnail preview, caption, compressed upload, and full-screen pinch-zoom Lightbox) and **Share Today's Progress** (one-tap sleek rich card sharing your live streak, check-in status, and protein goal %).
   - **In-Chat Search & Jump Arrows**: Tapping the top-bar search icon reveals a compact in-room search bar highlighting matching messages live with `2 / 5` counter and up/down match jump arrows.
   - **Room Info, Shared Photos & Mute Controls**: Tapping any DM header or Club Lounge header opens a custom-themed **Room Info Sheet** featuring member/club bio, a **Shared Photos Grid** of images exchanged in that conversation, and a **Mute Notifications** toggle per room.
   - **Grouping, Unread Divider, Date Pills & Scroll Pill**: Sticky/grouped date pills (`Today`, `Yesterday`), `"X New Messages"` unread divider pill positioned where unread messages begin, compact spacing on consecutive messages from the same sender, and a floating **Scroll-to-Bottom** pill with an unread jump counter when scrolled up.
4. **Live Status, Receipts & Notifications**:
   - **Read Receipts**: Sent DMs display single checkmark when delivered to cloud and turn double mint/cyan checkmarks once the partner opens/reads the thread.
   - **Unread Badges & In-App Alerts**: Unread badge appears on the bottom Chat icon, Club Lounge hub card, and individual DM rows; unmuted new incoming messages while browsing other tabs trigger a sleek dismissible top **In-App Message Toast** (tap to jump straight into that conversation), respecting user notification preferences.
5. **Keyboard Alignment & Draft Auto-Save**:
   - Eliminates the bug where focusing the text input pushed the composer bar far above the keyboard!
   - Single-source inset management inside the full-screen chat scaffold ensures the bottom bar never reserves ghost space underneath, keeping the composer bar flush right above the soft keyboard with smooth list anchoring, while remembering unsent message drafts per room if the user briefly navigates back.

### Visual Identity & Theme Tokens
- **Aesthetic Direction**: Kinetic Messaging Studio — clean smooth gradient backdrops (`MaterialTheme.colorScheme` surfaces), crisp `1dp` message card outlines, asymmetric bubble corners, and subtle translucent floating reaction/scroll pills across all 5 app themes (*Light*, *Dark*, *Emerald Carbon*, *Sunset Crimson*, *System*).
- **Color Hierarchy**:
  - Outgoing bubbles: Soft `primaryContainer` / studio accent tint with high-legibility foreground ink and crisp read-tick accents.
  - Incoming bubbles: Elevated `surfaceContainer` / card tint with `outlineVariant` borders—no hardcoded dark-navy hex values.
- **Motion & Artwork Calibration ("Not Lifeless, Not Overdone")**:
  - **Bubble Motion**: Subtle `180ms–240ms` upward glide + fade when new messages land, zero jittery list jumps.
  - **Micro-Interactions & Haptics**: Crisp `Spring.DampingRatioNoBouncy` elasticity with subtle tactile haptic ticks on swipe-to-reply threshold, gentle pop on emoji reaction pills, subtle 3-dot wave on `"Typing..."`, highlight pulse when jumping to a pinned/searched message, and smooth `240ms` horizontal transition entering/exiting full-screen rooms.
- **Universal Mobile Responsiveness**:
  - Container-width cap (`widthIn(max = 720.dp)`) for tablets/foldables; message bubble width bounded dynamically to `<= 78%` of live viewport width (`BoxWithConstraints`) so bubbles never stretch awkwardly or clip timestamps on compact `320dp–360dp` phones.
  - All headers, reaction chips, quick prompts, and composer buttons enforce `48dp` minimum touch targets and single-line `TextOverflow.Ellipsis` protection against enlarged system font scales.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Full-Screen Chat Room Routing Outside the Bottom Navigation Bar**
  - *Chosen Approach*: Expose Club Lounge and Direct Chat threads as full-screen destinations where the app's bottom navigation bar hides cleanly, while keeping the Chats Hub anchored on the Chat bottom tab.
  - *Why*: Matches WhatsApp muscle memory, gives significantly more vertical breathing room for messages and photos, and prevents bottom-bar height + keyboard insets from fighting each other and pushing the composer too high.
  - *Alternatives Considered*: Keeping tabs + bottom bar visible inside active chats (cramped viewport and persistent IME jump overlap).

- **Decision 2: Throttled Presence Heartbeats & Compressed In-Message Photo Payloads (`30D`/`90D` Auto-Clean)**
  - *Chosen Approach*: Track active status via a lightweight per-user presence heartbeat (throttled every ~60s while foregrounded + cleared cleanly on background/sign-out) and throttled `typing` flags (`<= 1` write per 3s); compress shared gallery images (`<= 90 KB` JPEG) alongside existing 30-day Lounge / 90-day DM retention limits.
  - *Why*: Delivers real-time online counts, typing pulses, and photo sharing without requiring extra external storage billing or exploding database size over time.
  - *Alternatives Considered*: Per-keystroke Firestore writes or uncompressed image uploads (excessive read/write costs and document bloat).

- **Decision 3: Single-Owner Keyboard WindowInsets Handling**
  - *Chosen Approach*: Remove redundant stacked `imePadding()` / double Scaffold insets inside the full-screen chat container so the screen applies safe `statusBarsPadding()` at top and `navigationBarsPadding()` + `imePadding()` strictly once at the composer container boundary.
  - *Why*: Directly eliminates the composer over-elevation gap when the Android soft keyboard opens across different OEMs and gesture/3-button navigation modes.
  - *Alternatives Considered*: Relying solely on Activity `adjustResize` without explicit Compose inset consumption (inconsistent across Android 13–15 edge-to-edge devices).

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Component Diagram
```
┌────────────────────────────────────────────────────────────────────────┐
│                       Chats Hub (Bottom Nav Tab)                       │
│                                                                        │
│  • Header (Active Now Count + Search Filter)                           │
│  • Club Lounge Card (Online Count Pill + Unread Badge + Last Preview)  │
│  • Direct Messages Inbox (Avatar + Online Dot + Ticks + Unread Count)  │
│  • Floating "+" New Chat FAB ──► Member Picker Bottom Sheet            │
└───────────────────┬───────────────────────────────┬────────────────────┘
        Tap Lounge  │                               │ Tap User / New DM
                    ▼                               ▼
┌────────────────────────────────────────────────────────────────────────┐
│              Full-Screen Chat Room (Bottom Nav Bar Hidden)             │
├────────────────────────────────────────────────────────────────────────┤
│  • Room Top Bar (Back + Online/Typing + Search + Room Info Sheet)       │
│  • Pinned Message Strip (Tap to Jump / Unpin) & In-Chat Search Bar     │
│  • Smooth Theme-Synced Studio Gradient Backdrop                        │
│  • Message Timeline (Date Headers + Unread Divider + Grouped Bubbles)  │
│     ├─ Long-Press ──► Quick Reactions + Reply/Pin/Copy/Edit/Delete     │
│     ├─ Tap Photo ───► Full-Screen Zoomable Image Lightbox              │
│     ├─ Tap Header ──► Room Info Sheet (Shared Media Grid + Mute)       │
│     └─ Scrolled Up ─► Floating Scroll-to-Bottom + Unread Pill          │
│  • Single-Inset Composer (Drafts + Quote + Photo/Stats Card + Send)    │
└──────────────────────────────────┬─────────────────────────────────────┘
                                   │ StateFlow / Actions
                                   ▼
┌────────────────────────────────────────────────────────────────────────┐
│            Chat State, Presence, Media & Cloud Sync Layer              │
│                                                                        │
│  • Chat ViewModel ─────► Hub, Search, Drafts & Unread/Mute Coordinator │
│  • Presence Helper ────► Foreground Online Heartbeat & Throttled Typing│
│  • Media Compressor ───► Photo Picker URI -> Bounded <= 90 KB JPEG     │
│  • Cloud Repository ───► Messages, Replies, Pins, Edits, Reactions,    │
│                          Read Cursors & Validated Security Rules       │
└────────────────────────────────────────────────────────────────────────┘
```

### Data Model & State
- **Message Records (Lounge & Direct)**: Extend message payloads with optional `replyToId`, `replyToSender`, `replyToSnippet`, `imageData` (bounded compressed JPEG string), `workoutCardSummary` (optional compact snapshot metadata), `reactions` (map of userId to reaction emoji), and `editedAt` (server timestamp when edited), retaining `30D`/`90D` TTL `expiresAt`.
- **Thread & Room Metadata**: Extend thread summaries with `lastReadAtByUser`, `typingByUser`, `pinnedMessageId`, and `pinnedPreviewText` so unread badges, double read ticks, and pinned banners resolve accurately without extra queries; store per-room mute preferences alongside user settings.
- **Presence Collection**: Lightweight per-user presence documents (`isOnline`, `lastActiveAt`, `activeRoomId`) queried over recent active timestamps to compute Club Lounge online counts and DM online dots safely.
- **Cloud Schema & Security Rules**: Update schema blueprint, security rules allow-lists/validators (restricting `edit` to sender + text/editedAt only, reactions to map entries, and bounded image payloads), and emulator-backed rule tests (`node --test`) so every feature maintains strict 1:1 security parity.

### Interactive Component & State Mapping
- **Entering / Leaving Full-Screen Room**: Updates navigation route (hiding bottom bar), marks thread `lastReadAt` for current user, places initial unread divider, preserves any unsent composer draft, and clears typing indicator cleanly on dispose.
- **Swipe-to-Reply, Pin & Edit**: Swiping or selecting Reply populates `activeReplyTarget` above the composer; Pin updates the room's pinned banner; Edit preloads recent message text in composer mode (`<= 10m` old) and marks `"edited"` on save.
- **Gallery Photo & Workout Card Picker**: Picking a photo compresses it on background dispatcher and stages a preview above composer; tapping *Share Progress* attaches today's live attendance/protein summary card directly into the message.
- **In-Chat Search & Room Info Sheet**: Search filters in-memory loaded timeline with animated scroll-to-match; tapping the room header opens the Shared Media photo grid and per-room Mute toggle.
- **Composer Focus & Keyboard**: Single-owner `imePadding()` + `LaunchedEffect` smoothly keeps the latest message visible when the keyboard opens without launching the input bar into empty middle space.
