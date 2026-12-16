# GymChal Home Redesign, Home-Launched Check-In & Member Chat

A ground-up overhaul of the member Home cockpit in a **Kinetic Glass & Carbon Dark Studio** aesthetic, coupled with moving **QR Check-In** to launch directly from Home and transforming the middle bottom navigation tab into a storage-efficient, real-time **Member Chat** hub (Club Lounge + 1-on-1 Direct Messages).

### User Review & Critical Decisions

> [!IMPORTANT]
> This update adds a dedicated **Chat Storage & Scalability Solution** so growing chat history will not bloat Firestore storage, bandwidth, or device cache. Please review and approve to begin building.

- **Confirmed Home Visual Aesthetic**: Kinetic Glass & Carbon Dark Studio (deep obsidian-carbon studio canvas, translucent smoked-glass surfaces with subtle specular edge rims, ambient cyan/emerald glow, and crisp monospace telemetry).
- **Confirmed Home Hero**: Interactive Weekly Streak Ring & Live Rank Card with dual-mode toggle (`Weekly Ring` <-> `Live Rank`) and an embedded **`CHECK IN`** dock that opens the dedicated QR Check-In screen.
- **Confirmed Home Widget Suite**:
  - *7-Day Rhythm Strip with Tap-to-Check-In*: Interactive Monday–Sunday momentum strip backed by real attendance logs + Sunday rest-bridge logic; tapping today's pending capsule also opens QR Check-In.
  - *Membership Pass Strip & Days-Left Ring*: Horizontal digital gym pass card with radial days-remaining ring and expandable pass details.
- **Confirmed Navigation & Chat Scope**:
  - Bottom navigation becomes **Home | Ranks | Chat | Goals | Profile**.
  - **QR Check-In** launches directly from Home (with a clear back button returning to Home).
  - **Member Chat** supports **Club Lounge** + **1-on-1 Direct Messages**, engineered with zero avatar duplication, windowed `limitToLast(60)` queries, and `expiresAt` retention support.

---

### 1. Overview & Core Concept

- **What It Does**:
  1. **Home Performance Cockpit**: Greets members with a carbon dark glass header, an interactive Weekly Streak & Live Rank ring hero, an inspectable 7-day attendance strip, a metallic digital membership pass strip, and a Club Pulse spotlight card.
  2. **Home-Driven QR Check-In**: Members tap **CHECK IN** on the Home hero (or today's capsule on the 7-Day Rhythm Strip) to launch the entrance QR scanner and return straight back to Home once checked in.
  3. **Storage-Safe Member Chat Hub**: Replaces the middle tab with a live community & DM hub where verified members switch between **Club Lounge** and **Direct Messages** without ever downloading or storing bloated message histories.
- **Target Audience / Persona**: Gym members tracking daily workouts and consistency who want effortless partner messaging inside their club app.
- **Key Value**: Combines high-craft visual design with lean, predictable cloud storage and fast message loading even as club conversations grow over months.

---

### 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Home Screen & Check-In Launch**:
     - Opens onto the Carbon Dark Studio Home screen (`Studio Header` -> `Weekly Streak & Rank Hero` -> `7-Day Rhythm Strip` -> `Membership Pass Strip` -> `Club Pulse`).
     - Tapping the hero `CHECK IN` dock or Today's pending day pill opens the **QR Check-In** screen cleanly with a top-bar back button back to Home.
     - Tapping any completed day in the 7-Day Rhythm Strip opens an inline frosted drawer showing that day's check-in timestamp and zone.
     - Tapping the `Weekly Ring | Live Rank` hero toggle smoothly flips the dial between weekly attendance goal (`X / 3`) and club rank (`#Rank` vs `#1` leader).
  2. **Member Chat Tab (Bottom Bar Center)**:
     - Top segmented studio switcher toggles **`Club Lounge`** and **`Direct Messages`** (plus a **"New Chat"** member picker sheet listing club members from non-PII `leaderboard_stats`).
     - **Club Lounge**: Real-time stream of the newest 60 messages (with an optional `"Load earlier messages"` button when scrolling to the top), quick workout prompt chips (`"Just checked in!"`, `"Who's training today?"`, `"Nice streak!"`), and self-message delete support.
     - **Direct Messages**: Conversation list showing partner avatar, latest message preview, and relative timestamp; tapping a partner or thread opens a focused 1-on-1 chat conversation view with top-bar back navigation and `"Load earlier messages"` pagination.

- **Visual Identity & Theme**:
  - *Aesthetic Direction*: **Kinetic Glass & Carbon Dark Studio** on Home and Chat (deep obsidian canvas `#070B14`, translucent carbon glass `#121C33`, luminous specular rims, electric cyan `#38BDF8` & emerald `#34D399` studio highlights).
  - *Typography & Hierarchy*: `Space Grotesk` for athletic display numbers, ring readouts, and section titles; `Plus Jakarta Sans` for clean body & chat messages; `JetBrains Mono` for day pills, streak tags, timestamps, and member codes.
  - *Component Styling & Layout*: Consistent `20.dp`–`28.dp` rounded glass cards, `48.dp` minimum touch targets, safe keyboard/IME insets (`imePadding`) in the Chat composer, and adaptive max-width centering (`680.dp`) on wide screens.

- **Interactive Feedback & Motion**:
  - Spring-driven sweep animations on the Weekly Streak Ring and Membership Days-Left Ring.
  - Smooth `AnimatedContent` transitions for hero mode switching, rhythm day inspection, pass detail expansion, and Lounge <-> DM view switching.
  - Auto-scroll to newest messages with inline send feedback and friendly Firestore error recovery banners.

---

### 3. Key Product Decisions & Trade-Offs (Including Storage Solution)

- **Decision 1: Chat Storage & Read Scalability Architecture (Solved)**
  - *Why Unbounded Chat Would Have a Problem*: Copying Base64 profile photos (up to ~120 KB each) into every message doc and listening to full unpaginated chat collections would rapidly inflate Firestore storage, data transfer, and on-device offline cache.
  - *Chosen Solution (3-Layer Prevention)*:
    1. **Zero Avatar Duplication in Messages**: Chat message docs store **no** image/avatar data—only `senderId`, `senderName`, `senderStreakDays`, `text` (max 500 chars), `createdAt`, and `expiresAt` (~250 bytes per message, ~98% smaller; 1,000,000 messages ≈ ~250 MB). Avatars are joined in memory from the deduplicated `leaderboard_stats` stream.
    2. **Windowed Snapshot Listeners + Cursor Pagination**: Real-time listeners only attach to the latest **60 messages** (`limitToLast(60)`). Older history is fetched on demand in small 40-message pages only if a member taps `"Load earlier messages"`, keeping Firestore reads and device cache flat forever.
    3. **Built-In Retention (`expiresAt` TTL Support)**: Every message writes an `expiresAt` timestamp (`+30 days` for Club Lounge, `+90 days` for DMs), allowing Firebase Console's zero-code native **Firestore TTL Policy** on `expiresAt` to automatically purge expired chat history in the background—plus members can delete their own messages anytime.

- **Decision 2: Both Club Lounge & 1-on-1 Direct Messages in Chat**
  - *Chosen Approach*: Include a shared **Club Lounge** room alongside **1-on-1 Direct Messages** between any two signed-in club members.
  - *Why*: Gives new members an active gym community feed right away while also enabling private training-partner chats.

- **Decision 3: Non-PII Member Discovery & Home-Only Check-In Route**
  - *Chosen Approach*: Discover chat partners from non-PII `leaderboard_stats`, use deterministic `<minUid>_<maxUid>` thread IDs with denormalized `participantUids`, and move QR Check-In out of `bottomBarRoutes` into a Home-launched route with top-bar back navigation.
  - *Why*: Protects private `/users/{uid}` PII, keeps Firestore rules fast without nested `get()` calls, and puts Check-In front-and-center on Home.

---

### 4. Technical Architecture & Data Strategy *(Technical Reference)*

```
┌────────────────────────────────────────────────────────────────────────────┐
│                     MemberFirestoreRepository (Live Streams)                │
│  • users/{uid} • attendance • memberships/current • leaderboard_stats      │
│  • announcements • promotional_offers • notifications_broadcast            │
│  • club_chat_messages (limitToLast 60 + cursor paging + expiresAt TTL)     │
│  • chat_threads (scoped to participantUids) + messages (limitToLast 60)    │
└──────────────────────────┬───────────────────────────┬─────────────────────┘
                           │                           │
                           ▼                           ▼
┌──────────────────────────────────┐   ┌─────────────────────────────────────┐
│      HomeDashboardViewModel      │   │          MemberChatViewModel        │
│  • Weekly Ring & Streak metrics  │   │  • Windowed Lounge stream + paging  │
│  • Live Rank & Leader delta      │   │  • User-scoped DM threads stream    │
│  • Mon–Sun 7-Day Rhythm slots    │   │  • Windowed DM stream + paging      │
│  • Membership Pass cycle ratios  │   │  • Non-PII avatar join from stats   │
└──────────────────┬───────────────┘   └──────────────────┬──────────────────┘
                   │                                      │
                   ▼                                      ▼
┌──────────────────────────────────┐   ┌─────────────────────────────────────┐
│   MemberHomeScreen (Tab 1)       │   │     MemberChatScreen (Tab 3)        │
│  • Studio Header                 │   │  • Lounge | DMs Segmented Studio    │
│  • Streak Ring & Rank Hero       │   │  • Member Picker Bottom Sheet       │
│  • 7-Day Rhythm Strip            │   │  • Windowed Chat + Load Earlier     │
│  • Membership Pass Strip         │   └─────────────────────────────────────┘
│  • Club Pulse Spotlight          │
│         │ (Check-In CTA / Today) │
│         ▼                        │
│  QrAttendanceScreen (Sub-Screen) │
│  (Top-bar Back -> Home)          │
└──────────────────────────────────┘
```

- **Firestore Schema & Zero-Trust Rules Parity**:
  - **`club_chat_messages/{messageId}`**:
    - Fields: `senderId` (`== request.auth.uid`), `senderName` (2–80 chars), `senderStreakDays`, `text` (1–500 chars), `createdAt` (`FieldValue.serverTimestamp()`, `<= request.time`), `expiresAt` (`Timestamp` >= `request.time`). *(No Base64 avatar stored on messages.)*
    - Rules: Signed-in members can `get`/`list`/`create` with strict field/size validation; owner (`senderId == request.auth.uid`) or admin can `delete`; `update` disabled.
  - **`chat_threads/{threadId}`**:
    - Deterministic ID: sorted `<uid1>_<uid2>`; Fields: `participantUids` (2 distinct UIDs containing `request.auth.uid`), `participantNames` (map), `lastMessageText` (<= 200 chars preview), `lastSenderId`, `updatedAt` (`FieldValue.serverTimestamp()`).
    - Rules: `get`/`list` strictly scoped to `request.auth.uid in resource.data.participantUids` (or `isAdmin()`); `create`/`update` enforces participant membership and immutable `participantUids`.
  - **`chat_threads/{threadId}/messages/{messageId}`**:
    - Denormalizes `participantUids` alongside `senderId`, `senderName`, `text` (1–500 chars), `createdAt`, `expiresAt`.
    - Rules: `get`/`list`/`create` enforce `request.auth.uid in participantUids` and `senderId == request.auth.uid`; sender or admin can `delete`; `update` disabled.
  - All new collections and security rules will be documented in the blueprint, verified locally against the Firestore emulator test suite (`firestore.test.js`), and deployed cleanly.

- **Interactive Component & State Mapping**:
  - **Bottom Bar**: `Home | Ranks | Chat | Goals | Profile` — selecting `Chat` opens `MemberChatScreen` scoped cleanly inside `key(uid)`.
  - **Home Screen**: Hero `CHECK IN` dock and Today pending pill invoke `onNavigateToQrAttendance` -> opens `QrAttendanceScreen` with an explicit top-bar back button returning to Home.
  - **Chat Screen**:
    - Segmented toggle switches between `Lounge` and `Direct` views; message composer enforces 500-char limit, validates non-blank trimmed text, writes via `MemberFirestoreRepository` returning `Result<Unit>`, and resolves sender avatars in memory from `leaderboard_stats`.
    - `"Load earlier messages"` fetches older 40-message batches via `endBefore(...)` cursor queries only on explicit user demand.
