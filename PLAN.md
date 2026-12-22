# Couple App — Project Plan & Architecture

## 1. Core Product Decisions
- **Target Audience:** Private 2-user Android app (sideloaded / internal testing for two partners; avoids Play Store multi-tenant complexity and `ACCESS_BACKGROUND_LOCATION` review hurdles).
- **Platform:** Strictly Android-only (both devices on Android).
- **Prototype Goal:** Finalize visual design & UX in HTML first, then build a functional 2-phone native Android prototype with real-time sync and working home-screen widgets.
- **Budget:** $0/month free tier (Firebase Spark).
- **Cut Features:**
  - **No Private Chat / Messaging** (handled by WhatsApp).
  - **No Store, Virtual Currency, or Task/Bonus Buttons** (keep the room uncluttered and intimate).
  - **No Catppuccin Theme** (committed to the Warm & Cozy felt-and-clay palette + Warm Lamp Night Mode).

## 2. Tech Stack & Backend
- **Android Stack:** Native Kotlin + Jetpack Compose + Jetpack Glance (for Home Screen Widgets).
- **Backend (Firebase Spark Free Tier):**
  - **Cloud Firestore:** Real-time sync for partner location, battery level, charging state, fridge note, milestones, mood entries, and poke/busy status.
  - **Firebase Cloud Messaging (FCM):** Push alerts for low battery (<=20%), anniversary reminders, and poke/heart reactions.
  - **Pairing:** Simple 6-digit pairing code (no heavy onboarding flow).
- **Background Sync & Battery Strategy:**
  - Periodic background updates every **15 minutes** via `WorkManager` (avoids heavy GPS battery drain and permanent foreground notifications).
  - Manual **"Refresh" tap** on the widget for on-demand updates.
  - Automatic **low-battery alert** triggered when either device drops to `<= 20%`.
  - Requires `ACCESS_FINE_LOCATION` / `ACCESS_BACKGROUND_LOCATION` and Battery Optimization exclusion for reliable alerts.

## 3. Rendering & 3D-Look Strategy
- **Approach:** Pre-rendered **2.5D / 3D-look layered PNG/WebP sprites** (NOT a real-time 3D engine).
- **How It Works in Compose:**
  - Horizontally scrollable wide room canvas with layered background, midground, and foreground sprites for subtle parallax.
  - Interactive objects placed at fixed `(x, y)` coordinates with generous invisible tap hitboxes.
  - On tap: swap sprite asset/position (e.g., sitting -> waving, pet idle -> happy) with bouncy spring animations, or open a modal/screen.
  - Result: Handcrafted 3D clay/felt miniature look with 60fps scrolling and minimal battery impact.

## 4. Navigation & Screen Architecture
- **Bottom Nav Bar (3-button tactile clay/felt pill bar):** `Location` | `Room` (center) | `Us`
- **Diegetic Room Interactions:**
  - **Top "X days together" Heartbeat Pill** -> Milestones & Anniversaries screen.
  - **Globe / Map Object** -> Couple Map screen (live pins, distance, partner battery, refresh).
  - **Fridge / Cabinet** -> Close-up pinned pastel note (synced via Firestore).
  - **Tactile Wall Calendar** -> Monthly grid + Mood & Reason journal.
  - **Polaroids / Shelf Frame** -> Replaceable couple photos.
  - **Couple Characters** -> Busy/Free status + poke/heart reactions.
  - **Plush Pet** -> Idle/wander/tap-reaction states.

## 5. Home Screen Widgets (Clay/Felt Styled)
- **4x2 Distance & Battery Widget:** Both avatars connected by a dotted line, live distance (e.g., `4.2 km`), partner battery % + charging status, last updated timestamp, and tap-to-refresh icon. Tapping opens the Map screen.
- **2x2 Anniversary Countdown Widget:** Next upcoming milestone title, bold day counter, and target date. Tapping opens the Milestones screen.

## 6. Phased Build Order
- **Phase 1 (Core Room + Live Presence):**
  - Horizontally scrollable living room + `Location` / `Room` / `Us` navigation.
  - Globe -> Map screen.
  - Top Days-Together Pill -> Milestones screen.
  - Fridge -> Close-up synced pastel note.
  - Couple Busy/Free status + Poke/Heart reactions.
  - 4x2 Distance/Battery Widget + 2x2 Anniversary Widget + WorkManager/FCM sync.
- **Phase 2 (Memories & Life):**
  - Tactile Calendar + Mood/Reason Journal.
  - Replaceable Polaroid & frame photo uploads.
  - Wandering Plush Pet states and animations.
- **Phase 3 (Do Later — Quality of Life / OTA Updates):**
  - **Live In-App Self-Updating (No Reinstall Hassle):** Host a tiny `version.json` + signed APK on GitHub Releases or Firebase Hosting (Spark $0/month). On app launch, compare `BuildConfig.VERSION_CODE` against `version.json`; when a newer build is available, show a cozy clay "Update Available" banner that downloads the APK via `DownloadManager` and launches Android's package installer via `FileProvider` + `REQUEST_INSTALL_PACKAGES` so updates install in-place without manual file transfer.
- **Future Backlog (Subject to `/grill-me` Before Building):**
  - **Albums:** Browse all previously uploaded photos grouped by area (`Polaroids`, `Picture Frame`, `Today's Pour`, `Mood Calendar`) with delete support.
  - **Pic Drop:** Quick-drop shared space for pictures, hand-drawn sketches, or short text notes.
  - **Widgets (1×1 & 1×2):** Compact home screen widgets for Pic Drop, Days Together, Location, and Status.
  - **Draw & Guess:** Pick a theme + hints, post a drawing, and partner gets up to 3 guesses (pass/fail).
  - **Couple Quiz:** Answer and compare playful couple questions together.
  - **Vintage Mini-Fridge Redesign:** Replace the current plain left cabinet/fridge with an actual chunky pastel vintage rounded mini-fridge matching the 3D felt-and-clay miniature style.
  - *(Completed from earlier backlog: Photo-uploadable Shelf Picture Frame beside camera, Mood Calendar + multi-photo journal, Replaceable Polaroids.)*
- **Completed Diorama Assets:**
  - Cozy living room **with a window** (Day sky + starry twilight Night sky).
  - Default **rug-bonding** scene (boy sitting on rug leaning against couch holding a mug; girl lying on her stomach on rug with pillow & laptop).
  - Working-at-desk 3D clay dioramas (`scene_*_laptop_day/night.webp`).
  - Real physical-contact Poke 3D clay dioramas (`scene_poke_*_day/night.webp`).
  - Outside Front Door 3D clay login diorama (`login_front_door.webp`).
