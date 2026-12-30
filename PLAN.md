# Couple App — Project Plan & Architecture

## 1. Core Product Decisions
- **Target Audience:** Private 2-user Android app (sideloaded / internal testing for two partners; avoids Play Store multi-tenant complexity and `ACCESS_BACKGROUND_LOCATION` review hurdles).
- **Platform:** Strictly Android-only (both devices on Android).
- **Current State:** Native Android app is **live in production** (`v2.3.0`, `versionCode 9`), including Couple Quiz (400 non-repeating prompts), Wooden Game Box hub, Pastel Sage Mini-Fridge, self-healing Private E2EE Messaging, Google Drive uncompressed photo relay, Pic Drop pinning & manual refresh, custom widget previews, notification spam fixes, 4-widget lineup, Albums Collections, Draw & Guess, and battery optimizations.
- **Budget:** $0/month free tier (Firebase Spark Base64 media, GitHub Releases APKs, Firebase Hosting `version.json`, OpenFreeMap/OSM maps).
- **Cut Features:**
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
  - **Vintage Sage Mini-Fridge** (far left) -> Close-up synced pastel note (compactly pinned inside lower door).
  - **Wooden Game Box** (foreground floor between sage rug & café chair) -> **Play & Games Hub** (`Draw & Guess` + `Couple Quiz`, conditional coral turn-indicator dot).
  - **Tactile Wall Calendar** -> Monthly grid + Mood & Reason journal.
  - **Polaroids / Shelf Frame** -> Replaceable couple photos.
  - **Retro Camera (top-left shelf)** -> **Pic Drop** (Photo / Sketch / Note + 20-drop history; coral unread dot).
  - **Ceramic Latte Mug & Yellow Clip Card (café table)** -> Today's Pour photo post + café note rendered directly on the clip card.
  - **Couple Characters** -> Busy/Free status + poke/heart reactions.
  - **Plush Pet** -> Idle/wander/tap-reaction states.

## 5. Home Screen Widgets (Clay/Felt Styled, All Synced to Day/Night Mode)
- **4×2 Distance, Status & Battery Widget (`DistanceBatteryWidget`, resizable):** Framed **OpenFreeMap Liberty** snapshot (OSM fallback) under a soft Day/Night clay scrim, both avatars connected by a dotted coral line, live distance, partner **Free/Busy status badge**, partner battery % + charging status, last updated timestamp, and tap-to-refresh icon (`updatePeriodMillis="0"`, pushed by `SyncWorker`/app). Opens `Location` tab.
- **1×1 Pic Drop Widget (`PicDropWidget`, resizable to 2×2+):** Clay-framed polaroid/sketch board showing the newest drop. **Sketches** use `ContentScale.Fit` on warm cream so drawings resize with zero clipping; **Photos** use `Crop`; **Notes** use sticky card color (`updatePeriodMillis="0"`, live-updated when app is open). Opens `Room` + `pic_drop` modal.
- **1×1 Anniversary Countdown Widget (`AnniversaryWidget`, resizable):** Compact milestone icon, bold coral days-left count (`"ago"` for past dates), and 1-line title (`updatePeriodMillis="21600000"`). Opens `Us` tab.
- **1×1 Days Together Widget (`DaysTogetherWidget`, resizable):** Compact coral heart + bold live days-together count (`updatePeriodMillis="21600000"`). Opens `Us` tab.

## 6. Build Status & Roadmap
> **Note for agents:** Everything under **Completed** is already built in the codebase. Do **not** rebuild or duplicate these items. Check [AGENTS.md](AGENTS.md) for the exact package/file map.

### Completed
- **Phase 1 (Core Room + Live Presence):**
  - Horizontally scrollable living room + `Location` / `Room` / `Us` navigation.
  - Globe -> Couple Map screen (MapLibre + OpenFreeMap Liberty).
  - Top Days-Together Pill -> Milestones & `Us` screen.
  - Fridge -> Close-up synced pastel note.
  - Couple Busy/Free status + Poke/Heart reactions + synced Day/Night lighting.
  - Google Sign-In (Credential Manager) + 6-digit pairing gate + Firestore Security Rules.
- **Phase 2 (Memories & Life):**
  - Tactile Mood Calendar + multi-photo journal (up to 4 cropped photos/day + lightbox).
  - Replaceable Polaroids (3) + Shelf Picture Frame (reusable pan/zoom/rotate cropper).
  - Unified Barista Café Wing (`Today's Pour` latte art photo + café note rendered on clip card).
  - Interactive orange clay pet cat states & reactions.
- **Phase 3 (OTA Self-Updating):**
  - Live in-app updater via Firebase Hosting `version.json` + GitHub Releases APK + `FileProvider` (`AppUpdater.kt` + `android/tools/publish_update.ps1`).
- **Pic Drop (Completed — live in `v2.1.0`):**
  - Retro Camera hotspot with unread coral dot + `PicDropDialog` (Photo 1:1 crop, Sketch 1:1 canvas using shared multi-color `ClaySketchStudio` with 12 presets, eraser, custom HSV color picker & eyedropper, Undo/Clear, Note ≤140 chars w/ 4 clay colors).
  - Rolling 20-drop history in `couples/{coupleId}/picDrops/{dropId}` (owner-only delete) + dedicated `alerts_pic_drop` notification (`1013`).
- **4-Widget Lineup (Completed — live in `v2.1.0`):**
  - Updated `4×2` Distance/Status/Battery w/ OpenFreeMap snapshot & clay border, `1×1` resizable clay-framed Pic Drop (`Fit` for sketches), compact `1×1` Anniversary Countdown, and `1×1` Days Together — all Day/Night synced.
- **Developer Tools & Battery Optimization Pass (Completed — live in `v2.1.0`):**
  - Demo-only **POV Switcher** (`Boy ⇄ Girl`) gated by `BuildConfig.ENABLE_DEMO_MODE`.
  - Constrained `SyncWorker` (`NetworkType.CONNECTED`), lightweight `fetchBackgroundSyncSnapshot()`, throttled telemetry writes, lifecycle-aware `MainViewModel`/`MainScreen`, lazy MapLibre init, async LRU `BitmapCache` + `LazyRow` thumbnails, `RGB_565` widget bitmaps & `GlanceAppWidgetManager` guards, startup notification spam fix.
  - Repository guidelines & mandatory UI/UX review gate codified in [AGENTS.md](AGENTS.md).

- **UI/UX Design System & Polish Pass (Completed — live in `v2.1.0`):**
  - Codified permanent rules in [UI_UX_DESIGN_SYSTEM.md](UI_UX_DESIGN_SYSTEM.md) (4-tier tabular `CloseByType`, matte `chrome`/`lip` floating-control parity, `44–48dp` ergonomics, crowd-proofed rows, scroll-safe canvas drags, Night Lamp contrast, and pre-merge review gate).

- **Albums (Completed — live in `v2.1.0`):**
  - Accessible from the **Albums** card on `Us` (`AlbumsDialog.kt`) as a symmetrical 2×3 Google Photos `Collections`-style folder overview (`All Memories`, `Polaroids`, `Shelf Frame`, `Today's Pour`, `Moods`, `Pic Drop`, `Draw & Guess`), 3-column async downsampled detail grid with reaction badges, pagination for older moods, full-screen clay lightbox with compact Slack-style bottom-right ❤️/😂 reaction chips (`albumReactions` subcollection), owner-only delete for `Moods`/`Pic Drop`, finished-round delete for `Draw & Guess`, and clear-photo confirm for shared slots.
- **Draw & Guess (Completed — live in `v2.1.0`):**
  - Accessible from the **Play & Games** card on `Us` (`DrawGuessDialog.kt`). One active round at a time, 1:1 shared multi-color `ClaySketchStudio` canvas (12 presets, eraser, custom HSV color picker, eyedropper, Undo/Clear), categories, up to 2 collapsible optional hints, 3 guesses (case-insensitive exact match), last-10 rounds history with delete confirm, `drawGuess` subcollection, and `alerts_games` (`1014`) notifications.

- **Private End-to-End Encrypted Messaging (Completed — live in `v2.2.0`):**
  - Tap-only right-edge matte clay pull-tab (vertically centered, unread count badge) visible across all 3 tabs (`Location`, `Room`, `Us`); opens a full-width slide-in matte clay chat drawer (zero interference with Android's system Back gesture).
  - E2EE: Automatic per-device ECDH (`secp256r1`) keypair wrapped by Android Keystore AES-256-GCM master key; public keys synced in `members/{uid}` to derive a shared AES-256-GCM key + optional 24-digit safety-code verification modal and seamless auto-rekeying (`"Security key updated"` inline notice).
  - Uncompressed Device-Only Photos: Google Drive `drive.file` ephemeral encrypted relay (up to 25 MB original quality) with live in-bubble progress (`Encrypting...` / `Uploading XX%`), 1-tap `Upload failed • Retry`, and 1-tap **Save to Gallery** in lightbox; `.enc` blobs permanently deleted from Drive on delivery ACK (7-day orphan cleanup).
  - Local Storage & Privacy: Full chat history in local SQLite (`closeby_chat.db`) + `filesDir/chat_media/` excluded from Android Cloud Backup & device transfer. Delivered encrypted docs auto-purged from Firestore (`chatRelay` / `chatSignals`). **Delete for me** only (no Unsend).
  - v1 Features: Text, reply-to-message (quoted bubble), send uncompressed photo (camera/gallery + lightbox), inline `Sending...`/`Sent`/`Delivered`/`Seen` (w/ partner avatar)/`Not sent • Retry` on the timestamp line, tight `4dp` emoji reactions (`❤️ 😂 👍 😢`), copy, unread badge, and preview-free `alerts_chat` (`1015`) notifications.
- **Notifications & Widget Polish (Completed — live in `v2.2.0`):**
  - Mutex-serialized `PartnerActionNotifier` gated on `coupleLoaded && membersLoaded` (eliminates startup/status spam and foreground status/lighting banners).
  - Instant `syncPicDropWidgetImmediately()` on local uploads/deletes/pins, GPS-free top-end Refresh button on `PicDropWidget`, **"Set as current widget"** (`currentPicDropId`) for past drops, and custom matte clay `previewLayout` + vector `previewImage` previews with shortened descriptions for all 4 widgets.

- **Couple Quiz & Play & Games Hub (Completed — live in `v2.3.0`):**
  - Shared **Wooden Game Box** room prop (`prop_game_box_day/night.webp`) with conditional coral turn-indicator dot opening `PlayGamesHubDialog` for both `Draw & Guess` and `Couple Quiz` (also reachable from the `Play & Games` card on `Us`).
  - 1-question **"Answer & Reveal"** rounds using a curated 400-prompt built-in deck (`CoupleQuizDeck.kt`, 100 unique prompts per category, no custom questions). Single-row horizontal `LazyRow` genre rail (`Mix`, `This or That`, `More Likely`, `Daily & Fun`, `Deep & Sweet`) w/ live remaining counts, Shuffle, permanent non-repeating `answeredQuizIds` tracking + completion reset card, hidden partner lock until both submit, side-by-side avatar reveal with `✨ Match!` butter badge, rolling 20-round history with tap-to-delete confirm, `coupleQuiz` Firestore rules, and `alerts_games` (`1016`) notifications.
- **Vintage Pastel Sage Mini-Fridge Redesign (Completed — live in `v2.3.0`):**
  - Seamless Day/Night pastel sage SMEG-style mini-fridge overlay (`prop_mini_fridge_day/night.webp`) across all 9 diorama scenes (floor laptop edge patched), with a readable `86–98dp` live synced `ClayFloatingNote` pinned directly to its orange magnet.
- **Self-Healing E2EE Chat Reliability (Completed — live in `v2.3.0`):**
  - Keystore non-overwrite on transient errors, atomic `.tmp` key writes, per-device `chatDeviceId`, key-ID verification with a 4-key partner rotation ring, zero ACK on failed decrypt/photo download, automatic `RESEND_REQUEST` re-encryption for text & cached photo envelopes, and `BuildConfig.ENABLE_DEMO_MODE` dev-phone key-takeover guard banner (`Use here`).

### Remaining Backlog (Subject to `/grill-me` Before Building)
- None currently scheduled — next ideas TBD.
- **Completed Diorama Assets:**
  - Cozy living room **with a window** (Day sky + starry twilight Night sky).
  - Default **rug-bonding** scene (boy sitting on rug leaning against couch holding a mug; girl lying on her stomach on rug with pillow & laptop).
  - Working-at-desk 3D clay dioramas (`scene_*_laptop_day/night.webp`).
  - Real physical-contact Poke 3D clay dioramas (`scene_poke_*_day/night.webp`).
  - Outside Front Door 3D clay login diorama (`login_front_door.webp`).
