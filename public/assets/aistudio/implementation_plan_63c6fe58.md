# GymChal Profile Screen Overhaul & Studio Theme System

A full visual, motion, and usability overhaul of the Member Profile screen—transforming it into an animated, social-media-caliber athlete hub with interactive avatar cropping and full-screen viewing, minimal-word animated statistics, a live multi-theme preview studio, custom-styled modals, clean update-check feedback, and a refined sign-out control.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The following choices were confirmed during clarification and shape every layer of this redesign:

- **Confirmed Decision 1 (Profile Hero Layout)**: **Gradient Cover Banner with Centered Avatar Ring** — an atmospheric animated Canvas wave banner behind an overlapping centered avatar framed by a subtly rotating studio halo ring, quick camera badge, `@handle`, and athlete bio/motto.
- **Confirmed Decision 2 (Optional Social Fields)**: **Short Athlete Bio / Motto** and **Public `@Handle` / Username** — both optional, stored safely in the user's cloud profile and displayed cleanly beneath their name when set.
- **Confirmed Decision 3 (Expanded App Themes)**: Add **Emerald Carbon Studio** (Deep Charcoal + Mint) and **Sunset Crimson Arena** (Obsidian + Coral Gold) alongside Light, Dark, and System (5 themes total).
- **Motion & Artwork Calibration ("Restrained Vitality")**: Every animation and Canvas illustration is tuned to feel genuinely alive and tactile without flashy clutter, heavy bounce, or gimmicky particle noise—preserving a calm, flagship athletic-club aesthetic.

---

## 1. Overview & Core Concept

- **What It Does**: Replaces the current static, text-heavy profile page with a cohesive, animated athlete profile and customization studio. Members can inspect and crop their profile photo, open their portrait full-screen, curate an optional `@handle` and short motto, scan clean visual fitness stats without clutter, preview and apply five distinct studio color themes, configure notifications/history inside custom-themed modals, check app updates with clear transient animations, and sign out gracefully.
- **Target Audience / Persona**: GymChal members managing their identity, personal appearance, and account settings on mobile and tablet screens.
- **Key Value**: Brings modern social-app polish, purposeful motion, and crystal-clear visual hierarchy to every single card and dialog on the Profile tab—establishing the design bar for subsequent screen-by-screen upgrades.

---

## 2. User Experience & Visual Design

### Key User Flows
1. **Social Athlete Hero & Portrait Flow**:
   - Member lands on Profile to see a layered cover banner with subtle architectural Canvas contour lines and gentle gradient drift (no noisy floating confetti or harsh flashing), an overlapping circular avatar with a slow, whisper-smooth gradient halo ring (`12s` full turn), their display name, optional `@handle`, and optional short motto.
   - **Tap Avatar** → opens a **Full-Screen Avatar Lightbox** with smooth scale-in backdrop, pinch-to-zoom / double-tap zoom inspection, and quick "Change Photo" / "Close" actions.
   - **Tap Camera Badge (or Change Photo)** → launches the system Photo Picker, then opens an interactive **Pan & Zoom Circular Cropper Dialog** where the user drags and zooms to frame their headshot cleanly before saving.
2. **Edit Profile & Optional Social Fields**:
   - Tapping **Edit** opens a custom-themed studio modal (matching the active theme's elevated dark/light container tokens instead of generic default dialog tints) containing: Full Name, optional `@Handle` (auto-formatted, lowercase alphanumeric/underscore validation), optional Athlete Bio / Motto (compact character counter, max 90 chars), Phone, and Primary Fitness Goal chips.
3. **Visual Membership Pass Card**:
   - Replaces the confusing `"GymChal All-Access Pro • Renews ..."` text row with a crisp pass strip featuring a **Days-Left Circular Progress Ring**, active/expiring/expired status pill, concise plan label (e.g., `"Active Pass"` + exact days remaining or renewal date), and tap-to-view **Training Log** (styled modal).
4. **Minimal-Word Animated Personal Statistics**:
   - Four compact 2×2 kinetic stat tiles with **no wordy sentences or redundant labels**—each tile pairs an animated icon, a spring-animated count-up metric, and a single crisp label:
     - **Visits** (total check-ins + mini bar pulse)
     - **Streak** (current days + flame arc)
     - **Score** (loyalty points + radial gauge)
     - **Best** (longest streak + crown accent)
5. **Appearance Studio & In-Widget Auto-Preview Loop**:
   - Horizontal showcase of **5 selectable theme cards**: *System*, *Light*, *Dark*, *Emerald Carbon*, and *Sunset Crimson*.
   - **Live In-Widget Preview Animation**: Even without changing the user's real app theme, the Appearance card automatically runs a gentle demo spotlight cycle:
     - Holds on the user's currently active theme for **5 seconds**,
     - Smoothly animates a *"Previewing"* mini-card / accent glow onto the next theme card (showing a live mini-UI mockup of how that theme looks inside the widget),
     - Returns smoothly back to the active theme after previewing, waits **2 seconds** (or steps on a 5s → 2s rhythm), then previews the next theme card in sequence.
     - Automatically pauses the cycle while the user touches/scrolls or taps any theme card to actually apply it.
6. **Check for Updates (Fixed & Animated)**:
   - Resolves the bug where `"You are on the latest release"` stayed permanently visible from app launch.
   - Startup silent checks no longer leave stale status text stuck below the button.
   - Tapping **Check for Updates** plays an animated orbital pulse while checking; if up-to-date, a sleek green confirmation banner fades in smoothly and **auto-dismisses after 3.5 seconds**; if a newer release is found, a bold pulsing **Update Available (vX.Y)** pill stays highlighted and opens the release storefront on tap.
7. **Notifications, History & Refined Sign-Out**:
   - **Notifications** & **Training History** popups adopt the unified studio dialog surface (`surfaceContainerHigh`, accent header banner, crisp pill toggles, and proper button contrast).
   - **Log Out** transforms from a bare outlined button at the bottom into an understated, tactile **Session Control Card** displaying the signed-in email and a crisp tinted **Sign Out** pill trigger that opens a matching custom confirmation dialog before signing out.

### Visual Identity & Theme Tokens
- **Aesthetic Direction**: Kinetic Studio & Social Athlete Profile — layered Canvas surfaces, fine 1dp borders, circular progress arcs, and tactile spring physics.
- **Expanded 5-Theme System**:
  - **Light Studio**: Crisp alabaster canvas, slate ink, electric indigo & mint accents.
  - **Carbon Dark**: Deep obsidian canvas, crisp ice text, electric violet-indigo & emerald accents.
  - **Emerald Carbon Studio**: Deep charcoal-forest (`#091310` canvas / `#11211B` surface), vibrant mint-emerald primary (`#2EE59D`), cool teal secondary (`#5CE1E6`).
  - **Sunset Crimson Arena**: Deep warm obsidian (`#120B0E` canvas / `#1E1318` surface), coral-crimson primary (`#FF5A5F`), amber-gold secondary (`#FFB74D`).
  - **System**: Dynamically tracks OS dark/light state.
- **Typography & Hierarchy**: Bold geometric display numerals for stat counters and pass countdowns (`tabular-nums`), crisp uppercase micro-labels for section headers (`11sp`–`12sp`), and clean single-line status pills.
- **Interactive Feedback & Motion ("Not Lifeless, Not Overdone")**:
  - **Entry Choreography**: Short staggered fade-and-slide reveals (`220ms`–`320ms`) and crisp `Spring.DampingRatioNoBouncy` spring sweeps so sections glide into place cleanly rather than wobbling like a toy.
  - **Micro-Stat Precision**: Smooth `650ms` Ease-Out cubic numeric count-ups and single-sweep progress arcs for Membership Pass & Stat tiles—subtle geometric Canvas accents behind each stat card instead of loud animations.
  - **Measured Ambient Motion**: Only two continuous background accents on screen at once (slow `12s` avatar halo gradient rotation + gentle cover contour drift), leaving static readability undisturbed.
  - **Animated Theme Previews**: Smooth `400ms` crossfades on the 5 theme swatch preview cards with calm spotlight borders.
  - Minimum `48dp` interactive targets, Material ripples, and full accessibility descriptions across every new button, card, and modal.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Interactive Pan/Zoom Avatar Cropper vs. Saving Raw Gallery Selection**
  - *Chosen Approach*: Dedicated in-app circular cropper dialog with drag & pinch-zoom controls rendered via Compose gestures, cropping into a crisp square compressed JPEG data URI (`<= 110 KB`) before uploading.
  - *Why*: Eliminates external UCrop library bloat/compatibility friction while matching social apps' circular framing experience and staying safely within cloud document size limits.
  - *Alternatives Considered*: Direct uncropped downscaling (causes off-center heads in circles) or external Android Activity cropper intents (inconsistent across OEMs).

- **Decision 2: Cloud Persistence Parity for Optional `@Handle` & `Bio`**
  - *Chosen Approach*: Extend the user profile document model, blueprint, and cloud security rules so optional `handle` (0–30 chars) and `bio` (0–90 chars) validate cleanly and sync across devices, plus validate in local security rule tests.
  - *Why*: Strict schema allow-lists require 1:1 parity across client models and backend security rules so saving optional social fields never triggers permission-denied errors.
  - *Alternatives Considered*: Storing `@handle` or `bio` only locally in preferences (would disappear across devices or reinstalls).

- **Decision 3: Separating Background Launch Update State from Manual Profile Check State**
  - *Chosen Approach*: Keep background launch checks silent unless an actual update (`UPDATE_AVAILABLE`) exists, and track manual "Check for Updates" clicks with an auto-expiring status banner (`3.5s`) for up-to-date results.
  - *Why*: Fixes the permanent `"You are on the latest..."` clutter while giving unmistakable animated confirmation whenever the user manually taps Check for Updates or when a real update awaits.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Component Diagram
```
┌────────────────────────────────────────────────────────────────────────┐
│                        Profile Screen View                             │
├────────────────────────────────────────────────────────────────────────┤
│                                                                        │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │ Profile Hero Banner (Canvas Waves + Rotating Avatar Ring)        │  │
│  │  ├─ Tap Avatar ──────► Full-Screen Lightbox Dialog (Zoom/Pan)    │  │
│  │  ├─ Tap Camera ──────► Photo Picker ─► Circular Cropper Dialog   │  │
│  │  └─ Tap Edit ────────► Styled Edit Profile Modal (@handle, bio)  │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                  │                                     │
│  ┌───────────────────────────────┴──────────────────────────────────┐  │
│  │ Membership Pass Strip (Days-Left Ring + History Trigger)         │  │
│  │  └─ Tap History ─────► Styled Attendance Timeline Modal          │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                  │                                     │
│  ┌───────────────────────────────┴──────────────────────────────────┐  │
│  │ 2×2 Minimal-Word Animated Stats (Visits · Streak · Score · Best) │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                  │                                     │
│  ┌───────────────────────────────┴──────────────────────────────────┐  │
│  │ Appearance Studio Widget (5 Themes + 5s/2s Auto-Preview Loop)    │  │
│  │  └─ Live Mini-Card Preview Spotlight (pauses on user touch)      │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                  │                                     │
│  ┌───────────────────────────────┴──────────────────────────────────┐  │
│  │ Utility & Session Controls                                       │  │
│  │  ├─ Notifications ───► Styled Notification Preferences Modal     │  │
│  │  ├─ Update Checker ──► Animated Pulse + 3.5s Auto-Clear Feedback │  │
│  │  └─ Account Session ─► Refined Sign-Out Row + Confirm Modal      │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                                                        │
└───────────────────────────────┬────────────────────────────────────────┘
                                │ StateFlow / Actions
                                ▼
┌────────────────────────────────────────────────────────────────────────┐
│           Profile State & Media / Theme / Cloud Coordinators           │
│                                                                        │
│  • Profile State Holder ──► Repository ──► Cloud Profile & Rules       │
│  • Image Cropper Helper ──► Region Crop & Compression (<= 110 KB)      │
│  • Theme Preference Store ► Persistent 5-Mode ColorScheme Provider     │
│  • App Update Manager ────► Silent Launch Check vs Manual Check State  │
└────────────────────────────────────────────────────────────────────────┘
```

### Data Model & State
- **User Profile Entity**: Adds optional `handle: String` (default `""`) and `bio: String` (default `""`) alongside existing `fullName`, `phone`, `avatarData`, and `fitnessGoal`.
- **Cloud Security Rules & Blueprint**: Adds validation constraints for `handle` (`<= 30` chars) and `bio` (`<= 90` chars) to allowed create/update field sets, tested via local emulator rule tests and deployed alongside code changes.
- **Theme Mode Enum**: Expands from 3 modes to 5 modes (`SYSTEM`, `LIGHT`, `DARK`, `EMERALD`, `SUNSET`), persisted in user preferences and resolved dynamically inside the root theme provider.
- **Studio Modal Tokens**: Centralizes dialog/sheet container colors, hairline borders, and accent gradients inside the app theme so every popup (Edit Profile, Notifications, Attendance History, Avatar Cropper, Sign-Out Confirmation) harmonizes across all 5 themes.

### Interactive Component & State Mapping
- **Photo Picker → Cropper → Upload**: Selecting an image opens the cropper modal holding temporary URI, pan offset, and zoom scale; confirming passes the crop viewport rect to the compression helper, encodes the cropped JPEG data URI, and saves it via the profile state holder while showing upload progress.
- **Avatar Lightbox**: Tapping the hero avatar opens a full-screen overlay supporting pinch-zoom and double-tap reset without altering profile data.
- **Edit Profile Modal**: Validates non-empty name, optional `@handle` format (strips leading `@`, enforces lowercase/digits/underscores), and `<= 90` char bio; disables Save with inline spinner during cloud write and shows error banner if rejected.
- **Theme Preview Cycle**: A lifecycle-aware coroutine (`LaunchedEffect`) cycles an internal `previewedThemeIndex` every 5s hold → 2s preview transition when not interacting; tapping any swatch immediately persists the selected `AppThemeMode` and cancels the preview spotlight for that card.
- **Update Checker**: Manual check clears previous transient notice, triggers network release check with animated spinner/wave, sets an auto-clearing 3.5s toast/banner on `"Up to date"` or `"Check failed"`, and keeps a persistent badge + tap-to-open storefront dialog when `UPDATE_AVAILABLE`.
