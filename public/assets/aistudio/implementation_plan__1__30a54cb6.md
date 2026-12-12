# GymChal Food & Daily Goals Screen Overhaul

A complete visual, motion, and UX redesign of the Daily Nutrition screen—replacing static dual rings and a hard-to-read bar chart with an animated Unified Fuel Arc hero, an interactive Daily Hydration tracker, customizable Protein/Meal/Water targets, lively Today's Foods animations, and an eye-friendly Smooth Area Curve trend graph that adapts its screen position as the member logs consistently.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The following product and design choices were confirmed during clarification and drive every part of this overhaul:

- **Confirmed Decision 1 (Top Centerpiece Hero)**: **Unified Fuel Arc with Protein and Calories breakdown** — replaces the plain dual-ring card with an atmospheric studio Canvas hero displaying concentric sweeping arcs (Protein + Meals progress) and crisp live breakdown pills for Protein, Calories, and Meals.
- **Confirmed Decision 2 (Pro Nutrition Additions)**:
  - **Daily Water & Hydration Tap Tracker** — quick one-tap glass counter (`+` / `-`) with a smooth liquid fill wave and milestone highlight.
  - **Editable Daily Protein & Meal Targets** — in-screen goal customization sheet (with quick goal presets plus fine sliders/steppers for Protein, Meals, and Water targets synced to the user's cloud settings).
- **Confirmed Decision 3 (Eye-Friendly Trend Graph)**: **Smooth Gradient Area Curve with Tap-to-Inspect Tooltip** — replaces the current dashed bar chart and removes the redundant *"Last 7 Days"* text list at the bottom.
- **Adaptive Chart Placement**: The redesigned trend graph sits cleanly **at the bottom** until a member has logged at least **3 days** of food, then automatically **moves above Today's Foods** once multi-day momentum builds.
- **Motion & Artwork Calibration ("Not Lifeless, Not Overdone")**: Every animation and Canvas illustration hits a disciplined studio balance—smoothly responsive and tactile on every tap, without flashy particle noise, toy-like bouncing, or clutter that compromises professional polish.
- **Universal Mobile Responsiveness (Food & Profile Screens)**: All cards, rings, rows, headers, and dialogs adapt fluidly across compact phones (`<=360dp`), standard phones, foldables, tablets, and enlarged system font scales—ensuring no widget ever clips, overlaps, wraps awkwardly, or collides.

---

## 1. Overview & Core Concept

- **What It Does**: Transforms the Food tab from a minimal tracker with confusing chart bars into an intuitive, animated daily fueling cockpit. At a glance, members see their unified daily fuel completion, log water glasses with a single tap, check off or adjust servings in Today's Foods with crisp feedback, customize their daily nutrition targets, and explore multi-day protein consistency via a soft gradient area curve.
- **Target Audience / Persona**: Gym members tracking daily protein intake, meal consistency, calories, and hydration before and after training.
- **Key Value**: Removes visual noise (deleting the duplicate 7-day text list and confusing chart jargon), prioritizes actionable daily controls for newer users via adaptive chart placement, and delivers flagship studio polish.

---

## 2. User Experience & Visual Design

### Key User Flows
1. **Unified Fuel Arc Hero & Goal Customization**:
   - At the top of the screen, a layered studio card renders a **260° sweeping Fuel Arc**: an outer primary arc tracking **Protein (g vs target)** and a crisp inner accent arc tracking **Meals (completed vs target)**, accompanied by animated tabular numerals in the center.
   - Directly beneath the arc sit three compact, scannable stat chips (**Protein**, **Calories**, **Meals**) plus a subtle **Adjust Targets** trigger (and top-bar **Reminders** button).
   - **Tap Adjust Targets** → opens a custom-themed studio modal featuring quick preset chips (*Lean Cut*, *Balanced*, *Muscle Gain*) alongside tactile steppers/sliders for Daily Protein Goal (`60g–260g`), Daily Meals Target (`2–8`), and Hydration Goal (`4–14 glasses`).
2. **Daily Hydration Tap Tracker**:
   - A streamlined horizontal tracker card displays today's water progress (e.g., `5 / 8 glasses • 1.25 L`) with a subtle, gentle Canvas wave fill gliding softly across the lower edge as glasses increase.
   - One-tap **Minus (`-`)** and **Plus (`+`)** circular controls (48dp touch targets) update hydration immediately with optimistic UI animation and cloud persistence. Reaching the daily goal shifts the wave and ring gently into completion green.
3. **Today's Foods (Animated Checklist)**:
   - Preserves the clean, familiar **Today's Foods** cards while infusing subtle, satisfying motion:
     - Tapping `+` / `-` animates the serving pill count (`scale pop` + smooth color transition) and updates total protein/calories live in the top Fuel Arc.
     - Active food rows gain a soft luminous border tint and subtle accent pill showing exact logged protein for that item (e.g., `2 srv • 36g`).
     - Cards reveal smoothly with staggered timing on first load (no bouncing/jarring jumps).
4. **Eye-Friendly Smooth Area Curve & Adaptive Placement**:
   - **Completely removes** the bottom *"Last 7 Days"* text list—no duplicate data clutter.
   - Replaces the previous bar chart with a **Smooth Bezier Area Curve** on Canvas:
     - Soft vertical gradient glow beneath the curve, subtle dashed goal line, and crisp data nodes.
     - **Tap-to-Inspect Tooltip**: Tapping any point (or scrubbing horizontally) smoothly moves an active indicator ring onto that point and displays a compact floating capsule showing the exact day, protein grams (`134g`), and goal percentage (`96%`).
     - **Plain-Language Labels**: Eliminates confusing `"Estimated"` / `"Not tracked"` technical labels; missing days appear cleanly as subtle baseline dots while tracked days shine clearly along the curve.
   - **Smart Position Switching**:
     - *0–2 logged food days*: Trend Graph renders at the **end (bottom)** of the scroll view with a calm invitation to keep logging so the screen stays focused on Today's Foods and Hydration.
     - *3+ logged food days*: Trend Graph automatically **promotes above Today's Foods** (right below Hydration) so consistent members immediately see their curve on open.
5. **Custom-Themed Reminders Popup**:
   - Replaces the bare system dialog for Morning / Post-Workout / Evening reminders with a studio-themed modal matching the app's active color scheme (`surfaceContainerHigh`, rounded header pill, crisp switches).

### Visual Identity & Theme Tokens
- **Aesthetic Direction**: Kinetic Fuel Studio — architectural cards, soft Canvas contour curves, luminous arc strokes, and high-legibility numeric counters harmonizing seamlessly across all app themes.
- **Color & Surface Tokens**: Powered entirely by `MaterialTheme.colorScheme` and `LocalGymSemanticColors` (`activeGreen` for goal completion & protein progress, `infoCyan` for hydration wave & secondary metrics, subtle translucent `surfaceVariant` fills, and `1dp` `outlineVariant` borders).
- **Typography & Hierarchy**: Large tabular numerals for protein grams, calories, and glass counts; concise uppercase micro-labels; zero verbose explanatory paragraphs.
- **Motion & Artwork Calibration ("Not Lifeless, Not Overdone")**:
  - **Purposeful Entry & Tap Feedback**: `650ms–750ms` Ease-Out cubic arc sweeps and Bezier curve reveals, paired with crisp `Spring.DampingRatioNoBouncy` scale pops (`1.0f -> 1.04f`) on food serving steppers and hydration taps so the UI feels unmistakably alive yet composed.
  - **Restrained Canvas Artwork**: Soft concentric contour accents inside the Fuel Arc hero and a single calm liquid-surface wave inside the Hydration bar—zero noisy floating confetti, flashing badges, or distracting loops.
  - **Interactive Inspection**: Smooth crossfades (`350ms`) when switching chart periods and gliding node selection rings when scrubbing across trend points.
- **Cross-Device Responsive & Zero-Overlap Layout Rules (Food & Profile)**:
  - **Container-Driven Layout**: Use `BoxWithConstraints` and `widthIn(max = 680.dp)` instead of hardcoded screen widths/heights so layouts scale cleanly from narrow `320dp–360dp` Android phones to wide foldables and tablets.
  - **Flow & Overflow Protection**: Top bars, macro breakdown pills, target preset chips, and theme cards use graceful `FlowRow` wrapping or responsive weight allocation with `maxLines` + `TextOverflow.Ellipsis` so enlarged system font sizes never break rows or squash icons.
  - **Safe Canvas & Offset Boundaries**: Arcs, charts, hero avatar overlaps, and floating chart tooltips measure strictly from live `DrawScope.size` / container bounds and safe `WindowInsets`, guaranteeing tooltips never clip off-screen and cards never bleed into neighboring blocks.
  - **Accessible Touch Targets**: Every stepper, chip, and action control preserves at least `48dp` interactive bounds with clean spacing so fingers never misfire.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Adaptive Graph Threshold Based Strictly on Food-Logged Days (`>= 3 days`)**
  - *Chosen Approach*: Count distinct days containing actual logged foods/protein (`foodsCount > 0`), ignoring days that only contain water taps when deciding whether to place the graph above or below Today's Foods.
  - *Why*: Ensures a brand-new user who only taps a glass of water doesn't immediately see a mostly flat protein curve pushed to the top; once 3 food days exist, the curve looks rich and rewarding above Today's Foods.
  - *Alternatives Considered*: Always keeping the graph at the top (clutters early experience) or always at the bottom (hides progress once built).

- **Decision 2: Cloud-Synced Nutrition Targets & Daily Hydration**
  - *Chosen Approach*: Persist `proteinGoalGrams`, `dailyFoodTarget`, and `waterGoalGlasses` inside the user's cloud settings record, and `waterGlasses` inside each daily food log entry, with full backend security rule validation and parity tests.
  - *Why*: Custom goals and daily hydration survive app restarts and device switches without introducing a separate database table or schema mismatch.
  - *Alternatives Considered*: Keeping targets/water in device-only local preferences (would reset on reinstall or multi-device login).

- **Decision 3: Smooth Bezier Curve with Interactive Point Selection vs. Multi-Category Bar Chart**
  - *Chosen Approach*: Replace the stacked/dashed 3-legend bar chart with a single clear Bezier curve + vertical area gradient and tap-to-inspect tooltip, plus remove the 7-day list.
  - *Why*: Directly answers the eye-strain and readability complaint—users immediately grasp upward/downward protein trends in one glance and inspect individual days only when tapped.
  - *Alternatives Considered*: Keeping both bars and the 7-day summary list (redundant and visually crowded).

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Component Diagram
```
┌────────────────────────────────────────────────────────────────────────┐
│                       Food & Daily Goals Screen                        │
├────────────────────────────────────────────────────────────────────────┤
│                                                                        │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │ Studio Top Bar (Title + Adjust Targets Pill + Reminders Button)  │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                  │                                     │
│  ┌───────────────────────────────┴──────────────────────────────────┐  │
│  │ Unified Fuel Arc Hero (260° Dual Arc + Protein/Cal/Meals Strip)  │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                  │                                     │
│  ┌───────────────────────────────┴──────────────────────────────────┐  │
│  │ Daily Hydration Tracker (Animated Liquid Wave + - / + Controls)  │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                  │                                     │
│         ┌───[ >= 3 Logged Days ]─┴─[ < 3 Logged Days ]───┐             │
│         ▼                                                ▼             │
│  ┌──────────────────────────┐             ┌──────────────────────────┐ │
│  │ Smooth Area Curve Graph  │             │ Animated Today's Foods   │ │
│  │ (Tap-to-Inspect Tooltip) │             │ (Scale Pop + Glow Rows)  │ │
│  └──────────────────────────┘             └──────────────────────────┘ │
│         │                                                │             │
│         ▼                                                ▼             │
│  ┌──────────────────────────┐             ┌──────────────────────────┐ │
│  │ Animated Today's Foods   │             │ Smooth Area Curve Graph  │ │
│  │ (Scale Pop + Glow Rows)  │             │ (Compact End Placement)  │ │
│  └──────────────────────────┘             └──────────────────────────┘ │
│                                                                        │
│  (No bottom "Last 7 Days" text list — Modals: Targets & Reminders)     │
└──────────────────────────────────┬─────────────────────────────────────┘
                                   │ StateFlow / Actions
                                   ▼
┌────────────────────────────────────────────────────────────────────────┐
│            Nutrition State Holder, Analytics & Cloud Layer             │
│                                                                        │
│  • Nutrition ViewModel ──► Optimistic Hydration & Servings + Targets   │
│  • Analytics Engine ─────► Uses Custom User Targets + Curve Points     │
│  • Member Repository ────► Daily Food/Water Log & Settings Docs        │
│  • Cloud Rules & Tests ──► Validated Fields for Water & Custom Goals   │
└────────────────────────────────────────────────────────────────────────┘
```

### Data Model & State
- **Daily Log Record**: Extends daily nutrition records with optional `waterGlasses` (validated `0..24`), saved alongside or independently of food servings so water-only days do not inflate food meal counts.
- **Member Settings Record**: Extends user preferences with optional `proteinGoalGrams` (`40..400`), `dailyFoodTarget` (`1..12`), and `waterGoalGlasses` (`4..16`), defaulting cleanly for existing accounts.
- **Cloud Schema & Security Rules**: Updates schema blueprint, security rules validation predicates, and emulator-backed rule tests to preserve strict 1:1 parity across reads, creates, and partial updates.
- **UI State**: Computes `loggedFoodDaysCount` (used for adaptive placement: `showGraphAboveFoods = loggedFoodDaysCount >= 3`), dynamic `proteinGoalGrams` / `dailyFoodTarget` / `waterGoalGlasses`, today's water count, animated curve series for `Today` / `Week` / `Month`, and selected tooltip point index.

### Interactive Component & State Mapping
- **Hydration `-` / `+` Controls**: Calls optimistic state update and writes `waterGlasses` to today's log document, animating the liquid wave fill and droplet count smoothly.
- **Today's Foods `+` / `-` Stepper**: Updates serving counts, recalculates total protein/calories immediately for the Fuel Arc, and triggers subtle card glow + numeric spring animation.
- **Targets Editor Sheet**: Allows choosing a quick preset or fine-tuning Protein, Meals, and Water targets; tapping Save persists custom targets to member settings and recalculates the Fuel Arc and Trend Graph goal line live.
- **Trend Graph Period & Point Tap**: Switching between periods (`Today`, `Week`, `Month`) crossfades the Bezier curve points; tapping or dragging along points updates `selectedChartIndex` and positions the inspection tooltip capsule.
- **Reminders Modal**: Toggles Morning, Post-Workout, and Evening flags inside a custom-styled modal and persists to member settings.
