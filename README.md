# CloseBy

> A private, cozy 2-user Android couple app styled as a **Warm & Cozy matte felt-and-clay 3D miniature diorama**, built on a **`$0/month` Firebase Spark** free-tier backend.

- **Platform:** Android only (`boredlemon.couple_app`, `minSdk 26`, `targetSdk 35`)
- **Latest Prod Release:** `v2.2.0` (`versionCode 8`) — includes Private E2EE Chat with Drive uncompressed photo relay, notification spam fixes, instant Pic Drop widget with Refresh & Set as Current, and custom matte clay widget previews.
- **Budget:** `$0/month` (Firebase Spark Base64 media under 1 MiB/doc, GitHub Releases for APKs, Firebase Hosting for `version.json`, OpenFreeMap/OSM for maps)

---

## Design Philosophy

- **Warm & Cozy Felt-and-Clay Aesthetic:** Tactile matte 3D diorama rooms with synced **Day / Warm Lamp Night Mode**. Zero gloss, no Catppuccin, no neon accents.
- **Intimate & Uncluttered:** No store, no virtual currency, no task clutter. Top Room bar is strictly `Lighting | Days | Settings` (private E2EE chat lives in an unobtrusive tap-only right-edge side drawer).
- **Battery-First:** Network-constrained `WorkManager` sync, lifecycle-aware Firestore listeners, lazy MapLibre initialization, throttled telemetry writes, and off-Main-thread downsampled bitmap caching.

---

## What's Included (Built)

### Shared Room & Café Diorama (`Room` tab)
- Horizontally scrollable **Unified Living Room + Barista Café Wing** (9 pre-rendered Day/Night WebP scene pairs for 2×2 Free/Busy matrix + contextual finger-to-cheek pokes).
- **Synced Day/Night Window:** Toggle lighting across both devices and all home screen widgets.
- **Fridge Note:** Close-up pastel sticky note synced via Firestore.
- **Mood Calendar:** Color-coded monthly grid with per-partner mood cards, notes, up to 4 cropped photos/day, and tap-to-enlarge lightbox.
- **Polaroids & Shelf Frame:** 3 wall polaroids + shelf picture frame with reusable pan/zoom/rotate image cropper.
- **Today's Pour & Café Note:** Ceramic latte art mug photo post + yellow clip-holder note rendered directly on the café table.
- **Pic Drop (Retro Camera hotspot):** Quick-drop **Photo** (1:1 crop), **Sketch** (1:1 warm-cream canvas with shared multi-color `ClaySketchStudio`, 12 presets, eraser, custom HSV color picker & eyedropper, Undo/Clear), or **Note** (≤140 chars, 4 clay colors) with a rolling **20-drop history** and owner-only delete.
- **Characters & Plush Pet:** Free/Busy status toggle, Poke & Heart reactions with bouncy spring bubbles, and an interactive orange clay cat.

### Couple Map (`Location` tab)
- Free **MapLibre Native + OpenFreeMap Liberty** vector map (zero API key).
- Teardrop avatar pins, live distance pill, partner battery % + charging status, and manual Refresh.

### Milestones & Settings (`Us` tab)
- Live **Days Together** counter + editable relationship start date.
- Shared **Milestones** CRUD synced to the Anniversary widget.
- **Albums (Collections):** Google Photos `Collections`-style 2×3 folder overview (`All Memories`, `Polaroids`, `Shelf Frame`, `Today's Pour`, `Moods`, `Pic Drop`, `Draw & Guess`), 3-column detail grid with reaction badges, older-moods pagination, full-screen clay lightbox with compact Slack-style bottom-right ❤️/😂 reaction chips, and owner-only / finished-round / shared-clear delete.
- **Draw & Guess (`Play & Games`):** 1:1 shared multi-color `ClaySketchStudio` canvas (12 presets, eraser, custom HSV color picker, eyedropper), categories, up to 2 collapsible optional hints, 3 guesses per round, last-10 history with delete confirm, and dedicated `alerts_games` notifications.
- **Account & Pairing:** Google Sign-In (Credential Manager) + 6-digit pairing gate with owner-locked Firestore rules.
- **In-App OTA Updater:** Reads `version.json` on Firebase Hosting and installs APKs from GitHub Releases via `FileProvider`.
- **Demo Mode & POV Switcher (`ENABLE_DEMO_MODE` debug builds only):** Test notifications, widgets, and swap live between `Boy ⇄ Girl` perspectives locally without syncing.

### Private E2EE Chat (Tap-Only Side Drawer across all 3 tabs)
- **End-to-End Encrypted:** Per-device Keystore-wrapped ECDH (`secp256r1`) + HKDF-SHA256 + AES-256-GCM with optional 24-digit safety-code verification.
- **Uncompressed Device-Only Photos:** Ephemeral Google Drive `drive.file` encrypted relay (up to 25 MB original quality) with live in-bubble progress (`Encrypting...` / `Uploading XX%`), 1-tap retry on failure, and **Save to Gallery** in lightbox; `.enc` blobs are permanently deleted from Drive on delivery ACK.
- **Core Features:** Replies, tight `4dp` emoji reactions (`❤️ 😂 👍 😢`), inline `Sending...`/`Sent`/`Delivered`/`Seen` (w/ partner avatar)/`Not sent • Retry` on the timestamp line, copy, **Delete for me** only, and local SQLite history excluded from Cloud Backup.

### Home Screen Widgets (4 Jetpack Glance Widgets — All Day/Night Synced & Custom Previews)
| Widget | Default Size | Behavior |
| --- | --- | --- |
| **Distance & Battery** | `4×2` (resizable) | Framed **OpenFreeMap Liberty** snapshot (OSM fallback) under a soft Day/Night clay scrim, avatars, distance pill, partner Free/Busy badge, battery bar, and tap-to-refresh. Opens `Location`. |
| **Pic Drop** | `1×1` (resizable to `2×2+`) | Clay-framed polaroid/sketch board with GPS-free **Refresh** button and **Set as Current Widget** pinning (`currentPicDropId`). **Sketches** use `ContentScale.Fit`; **Photos** use `Crop`; **Notes** use sticky card color. Updates instantly on upload. Opens `Room` → Pic Drop modal. |
| **Anniversary** | `1×1` (resizable) | Compact milestone icon, coral days-left count (`"ago"` for past dates), and 1-line title. Opens `Us`. |
| **Days Together** | `1×1` (resizable) | Compact coral heart and bold live days-together count. Opens `Us`. |

### Notifications
- 7 channels, 15 unique IDs (`1001..1015`): Low Battery, Poke, Heart, Milestone Reminder, Milestone Added, Fridge Note, Latte Photo, Café Comment, Partner Status, Lighting Change, Mood Log, Room Photo, Pic Drop, Draw & Guess, and preview-free **Private Chat** (`"New message from <partner>"`) — mutex-deduplicated across foreground & background via `PartnerActionNotifier`.

---

## Plan & Remaining Backlog

All core phases (`Phase 1`, `Phase 2`, `Phase 3 OTA`, `Pic Drop`, `4-Widget Lineup`, `Albums`, `Draw & Guess`, `Private E2EE Chat v1`, `Demo POV Switcher`, `UI/UX Design System`, and `Battery Optimization Pass`) are **live in `v2.2.0`**. See [PLAN.md](PLAN.md) for the full breakdown.

**Remaining Backlog** (each goes through `/grill-me` before building):
1. **Couple Quiz** — Answer and compare playful couple questions together.
2. **Vintage Mini-Fridge Redesign** — Replace the current left cabinet with a chunky pastel vintage rounded mini-fridge in the 3D felt-and-clay miniature style.

---

## Tech Stack

- **Android:** Kotlin `2.0.21`, Jetpack Compose (BOM `2024.12.01`), Jetpack Glance `1.1.1`, Material 3, Coroutines `1.9.0`
- **Maps & Location:** MapLibre Android SDK `11.6.1` (OpenFreeMap Liberty), Play Services Location `21.3.0`
- **Backend (`$0/mo`):** Firebase Spark (`firestore`, `auth`, `messaging`, BOM `33.7.0`), Credential Manager Google Sign-In
- **Background & Local:** WorkManager `2.10.0`, DataStore Preferences `1.1.1`

---

## Local Build & Sideload (Windows PowerShell 5.1)

```powershell
# Run unit tests & build debug APK (Demo Mode enabled by default)
$env:JAVA_HOME = "C:\Users\Serenio\.jdks\corretto-17.0.4.1"
Set-Location "android"
.\gradlew.bat testDebugUnitTest assembleDebug

# Install onto connected Android phone
C:\Users\Serenio\AppData\Local\Android\Sdk\platform-tools\adb.exe install -r "app\build\outputs\apk\debug\app-debug.apk"
```

> Do not push to `main` or run `android\tools\publish_update.ps1` unless explicitly publishing a production OTA release.

---

## Documentation

- [PLAN.md](PLAN.md) — Product decisions, completed phases, widget specs, and remaining backlog.
- [AGENTS.md](AGENTS.md) — Architecture map, Firestore schema, mandatory agent rules (UI/UX review gate, battery-first, `firestore-rules-author`), and release commands.
- [ART_STYLE_HANDOFF.md](ART_STYLE_HANDOFF.md) — 3D felt-and-clay diorama style guide & palette.
- [SCENE_GENERATION_HANDOFF.md](SCENE_GENERATION_HANDOFF.md) — Inventory of the 9 Day/Night Barista Café Wing WebP scene pairs.
- [android/FIREBASE_SETUP.md](android/FIREBASE_SETUP.md) — Firebase Spark & Google Sign-In setup notes.
