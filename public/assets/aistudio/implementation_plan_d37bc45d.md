# Implementation Plan - Fullscreen Deep Developer Studio & Offline Awareness

## Overview
Transform the Hidden Developer Studio into a **Fullscreen Scrollable Deep Control Studio** with comprehensive tabs for every remote setting, custom popup builder, notification dispatching, custom banner generator, and robust offline connectivity guards.

## Planned Changes
1. **Offline Connectivity Sniffer (`NetworkConnectivityHelper.kt` & UI)**:
   - Real-time network check before every Firestore publish or sync action, instantly showing a clear warning banner if offline.
2. **Deep Developer Studio Fullscreen UI (`HiddenDeveloperStudioDialog.kt`)**:
   - Convert to a fullscreen dialog/screen (`usePlatformDefaultWidth = false`, fill max size).
   - Add deep control tabs:
     - **Overlays & Ticker** (Lock, Construction, Schedule window, Ticker text).
     - **Popups & Campaigns** (Custom title, message, mode, delay seconds, close unlock timer, cooldown hours, campaign version bump, live preview).
     - **Notifications & Broadcasts** (Push broadcast title/message, target UID/email, urgent styling).
     - **Custom Banners** (Visual banner generator with badges and action buttons).
     - **Feature Toggles** (Chat, QR Check-In, Leaderboard, Nutrition, Popups, Updates).
     - **Creator & Payments** (AhsanTCr branding, JazzCash, WhatsApp, EasyPaisa, UPI, Support links).
     - **Updates & Diagnostics** (Min version, forced update message, cached APK size, clear cache, sim update).
3. **AppNavHost Integration (`AppNavHost.kt`)**:
   - Wire fullscreen deep developer studio dialog cleanly.
