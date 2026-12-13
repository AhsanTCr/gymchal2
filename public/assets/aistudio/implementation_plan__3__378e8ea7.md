# Dual-Provider Creator & Club AI Assistant (Revised Complete Plan)

An integrated, native Material 3 AI Assistant powered by both **Firebase AI Logic (Gemini)** and **Groq**, dynamically grounded in your live Developer Studio settings and personal creator profile, hardened for ~200 active gym members with configurable fair-usage limits and instant one-tap provider failover when an AI fails to respond.

## User Review & Critical Decisions

> [!IMPORTANT]
> - **Provider Switching (Studio + User)**: Owner sets the global default provider in Developer Studio, and members can switch between **Gemini** and **Groq** anytime via the header switcher pill inside the AI screen (can also be locked by the owner via toggle).
> - **No-Response / Error Recovery UX**: If the active AI returns an empty response, times out, hits rate limits, or fails, the screen explicitly prompts the member to switch providers with a one-tap **"Switch to [Other AI] & Retry"** button.
> - **200-Member Fair-Usage Protection**: Remote-configurable daily message limit per member (default `15/day`), anti-spam send cooldown (`4s`), conversation history window cap (last 8 turns), and reply token cap (`600` tokens) editable from Developer Studio.
> - **Entry Points**: Accessible from a **Floating AI Button** (positioned cleanly above navigation chrome without overlapping existing screen FABs), **Creator AI Cards** on Home and Profile, and a quick-launch **Ask AI** button in the **Chat Hub** header.
> - **Native UI Only & Key Management**: Purely native Material 3 chat UI (no external WebView). Groq uses `.env.example` (`GROQ_API_KEY=`) / AI Studio Secrets (`BuildConfig`) as default plus an optional live override field in Developer Studio.

> [!NOTE]
> Adding **Firebase AI Logic** (`ai_logic`) alongside Firestore requires executing the Firebase setup consent and provisioning workflow (`requested_products: ["firestore", "ai_logic"]`) so App Check attestation works on Android without needing a client-side Gemini API key.

## 1. Overview & Core Concept

- **What It Does**: Gives every signed-in GymChal member a conversational AI Assistant that knows everything about you (your bio, projects, services, WhatsApp/payment handles) and every live rule set in Developer Studio (monthly fee, grace days, QR rules, club schedules, and custom system prompts).
- **Target Audience**: ~200 active gym members asking about the creator, memberships, or workouts, and the Developer Studio owner managing live AI behavior and quota protection across all mobile devices without pushing app updates.
- **Key Value**: Eliminates single-provider downtime and free-tier exhaustion. If one engine is busy or hits free limits, members smoothly switch to the other engine in one tap while all responses remain anchored to your live Firestore configuration.

## 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Launch**: Members tap the floating **Ask AI** pill/button, the **Creator AI Card** on Home or Profile, or the sparkle **Ask AI** button in the Chat Hub header (avoiding overlap with the Chat Hub's new-message FAB).
  2. **Header & Provider Switcher**: Shows the customizable AI Assistant name, a live **Gemini | Groq** toggle pill, remaining daily message counter (e.g., `14 left today`), and a clear/reset conversation icon.
  3. **Starter Chips & Multi-Turn Streaming Chat**: One-tap starter chips (*"Who built GymChal?"*, *"Monthly fee & grace days?"*, *"Contact creator on WhatsApp"*, *"Daily protein & workout tips"*) send instant queries. Replies stream word-by-word while keeping the last 8 messages as context so follow-ups feel natural without wasting tokens.
  4. **Empty / Failure -> "Change AI" Recovery Banner**:
     - Whenever the selected provider returns an empty string, hits HTTP 401/403/429 (quota/key issue), times out, or encounters an API error, the assistant bubble displays a friendly recovery card: *"No response received from [Gemini/Groq]. Please switch AI or try again."*
     - Includes two instant action buttons: **"Switch to [Groq/Gemini] & Retry"** (automatically swaps provider and re-sends the prompt) and **"Retry Same AI"**.
     - If the device is completely offline, displays an offline notice alongside a cached **Creator & Club Quick Info** card so members can still read your bio, fees, and WhatsApp contact.
  5. **200-Member Daily Limit State**: When a member hits their daily cap (e.g., `15/15`), the input bar shows a friendly reset notice with a direct WhatsApp/Contact Creator CTA instead of failing silently. (Owner studio test sessions bypass the cap automatically.)
  6. **Developer Studio Deep Controls (`AI & Chat` Tab)**:
     - Master toggle: Enable/Disable AI Assistant + Allow/Lock Member Provider Switch
     - Default Provider selector (`Firebase Gemini` vs `Groq`)
     - Assistant Display Name & Custom Welcome Message
     - **About Me & Creator Knowledge Base** (multi-line text box for personal bio, portfolio, pricing, and custom facts)
     - System Prompt Override
     - Groq Model picker (`llama-3.3-70b-versatile`, `llama-3.1-8b-instant`, `gemma2-9b-it`) + optional live Groq API Key override field
     - **Quota & Anti-Spam Controls**: Daily Message Limit per Member (`0` = unlimited, default `15`), Send Cooldown (`0–30s`, default `4s`), Max Reply Length (`200–1200` tokens, default `600`)

- **Visual Identity & Theme**:
  - *Aesthetic Direction*: High-contrast studio command & athletic clarity synced dynamically to `ApexPulseTheme` (Light, Dark, Emerald, Sunset via `MaterialTheme.colorScheme` and `LocalGymSemanticColors`).
  - *Component Styling*: Elevated assistant bubbles (`surfaceContainerHigh`) tagged with active engine badge (**Gemini** or **Groq**), user bubbles (`primaryContainer`), 48dp+ touch targets, `imePadding()`, and `WindowInsets.navigationBars` safe-area spacing.
  - *Interactive Feedback*: Streaming cursor animation, spring-animated message reveals, cooldown countdown indicator on the send button when rate-limited, and clear state banners.

## 3. Key Product Decisions & Trade-Offs

- **Decision 1**: Dual Engine (Firebase AI Logic + Groq REST) with User-Initiated Failover Card
  - *Chosen Approach*: Keyless `Firebase.ai` (`gemini-4-hydrogen` with `ThinkingLevel.LOW` and automatic internal failover to `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL` via `generateContentStream`) paired with Groq's OpenAI-compatible Chat Completions endpoint (`https://api.groq.com/openai/v1/chat/completions`) using OkHttp streaming/completion. When an active engine still fails or returns blank, present a clear UI button to switch to the other AI and resend.
  - *Why*: Ensures maximum uptime for 200 members on free tiers and gives users transparent control when one service is congested.
  - *Security Note*: Keep the default `GROQ_API_KEY=` in `.env.example` / AI Studio Secrets (`BuildConfig`). Because client-side third-party keys (or remote key overrides) inside an Android APK can theoretically be extracted via decompilation, warn against sharing public APK binaries broadly if embedding production keys, and prefer a backend proxy for production-scale apps.
- **Decision 2**: Fair-Usage Quotas & Token Capping for ~200 Gym Members
  - *Chosen Approach*: Enforce configurable per-member daily message limits, short send cooldowns, 8-turn history trimming, and `maxOutputTokens` / `max_tokens` limits (`600` default) controlled live from Developer Studio, tracked per user UID locally (with instant reset on new calendar day).
  - *Why*: Free tiers enforce strict requests-per-minute and tokens-per-day caps. Without limits, just a handful of users sending long prompts could exhaust the daily free quota for all 200 members.
- **Decision 3**: Live Grounded System Instruction
  - *Chosen Approach*: Assemble the system prompt dynamically before each request using the latest `DeveloperControlStore` state (`creatorName`, `creatorHandle`, `creatorTagline`, `whatsAppNumber`, `jazzCashNumber`, `easyPaisaNumber`, `githubUrl`, `instagramUrl`, `monthlyFeeAmount`, `membershipGraceDays`, `creatorAiKnowledge`, and `aiSystemPromptOverride`), appending strict instructions to stay concise and never invent facts outside provided info.
  - *Why*: Every edit made and published in Developer Studio immediately updates AI answers on every member's phone.

## 4. Technical Architecture & Data Strategy

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         Entry Points (UI)                               │
│  [Floating AI Button*]  [Home/Profile Creator Card]  [Chat Hub Header]  │
│  (*respects nav bar insets & hides on screens with own FAB/chat room)  │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ Opens AI Screen / Sheet
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                    CreatorAiAssistantScreen (M3)                        │
│  [Gemini | Groq Pill] [Quota Pill: 14/15] [Starter Chips] [Chat Feed]   │
│  Error / Empty Reply -> [Switch to Other AI & Retry] [Retry Same AI]    │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                      CreatorAiViewModel (MVVM)                          │
│  - Checks quota & cooldown (bypassed when Developer Studio unlocked)    │
│  - Builds live System Prompt from DeveloperControlStore.effectiveConfig │
│  - Trims history to last 8 turns & enforces coroutine timeouts (25s/35s)│
│  - Preserves CancellationException & emits typed UiState errors         │
└───────────────────┬─────────────────────────────────┬───────────────────┘
                    │                                 │
        Provider == GEMINI                Provider == GROQ
                    │                                 │
                    ▼                                 ▼
┌─────────────────────────────────┐ ┌─────────────────────────────────────┐
│   FirebaseAiEngine              │ │   GroqAiEngine (OkHttp)             │
│ - App Check wired in            │ │ - Key: groqApiKeyOverride.ifBlank   │
│   MainActivity.onCreate(intent) │ │        { BuildConfig.GROQ_API_KEY } │
│ - Lazy generativeModel()        │ │ - POST /openai/v1/chat/completions  │
│ - Primary: gemini-4-hydrogen    │ │ - Handles 401/429/empty cleanly     │
│ - Auto-failover: 3.5-flash-lite │ │ - Respects max_tokens cap           │
└─────────────────────────────────┘ └─────────────────────────────────────┘
                    ▲                                 ▲
                    └────────────────┬────────────────┘
                                     │ Live Settings & Prompts
                                     ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                DeveloperControlStore (Firestore Real-Time Sync)         │
│  /app_config/remote_control + Offline SharedPreferences JSON Cache      │
│  defaultAiProvider, allowMemberAiSwitch, creatorAiKnowledge, groqModel, │
│  groqApiKeyOverride, dailyAiMessageLimit, aiRateLimitSeconds, maxTokens │
└─────────────────────────────────────────────────────────────────────────┘
```

- **Pre-Build Requirements Checklist**:
  1. **Firebase Provisioning & App Check**: Provision `["firestore", "ai_logic"]` via Firebase RPC tools after consent, configure `configureAppCheck(this, intent)` in `MainActivity.onCreate()` before `setContent` (using synchronous `.commit()` for debug tokens and safe `recaptcha_site_key` lookup in release), and enable `firebase-ai`, `firebase-appcheck-debug`, `firebase-appcheck-recaptcha`, and `okhttp` dependencies.
  2. **Secrets Configuration**: Add uncommented `GROQ_API_KEY=` placeholder in `.env.example` (never adding `GEMINI_API_KEY=`), exposing `BuildConfig.GROQ_API_KEY` cleanly.
  3. **Quota & Persistence**: Persist all new AI fields inside `RemoteControlConfig`, `toFirestoreMap()`, `fromMap()`, and `DeveloperControlStore`'s local JSON cache (preserving backward compatibility with `firestore.rules` without requiring rule changes). Track per-UID daily message usage cleanly per local calendar date (`YYYY-MM-DD`).
  4. **Security & Testing**: Assign unique `Modifier.testTag(...)` on provider switch pills, send button, starter chips, and "Switch AI & Retry" buttons; verify context prompt assembly, quota enforcement, and failover logic with JVM unit tests.
