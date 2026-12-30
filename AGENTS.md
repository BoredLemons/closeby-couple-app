# CloseBy — Agent Guidelines & Architecture Reference

> **Private 2-user Android couple app** (`boredlemon.couple_app`) styled in a Warm & Cozy matte felt-and-clay 3D diorama aesthetic with `$0/month` Firebase Spark free-tier infrastructure.

---

## Mandatory Agent Rules (Always Follow)

1. **Keep `AGENTS.md` Up To Date:** Whenever you add or change modules, Firestore collections, DataStore keys, widgets, notification channels, build flags, or release conventions, update this file in the same turn/PR.
2. **Independent UI/UX Review Gate:** For **every** UI/UX change (screens, dialogs, widgets, animations, layout tweaks), follow [UI_UX_DESIGN_SYSTEM.md](UI_UX_DESIGN_SYSTEM.md) (present visual samples before major redesigns) and ALWAYS dispatch an independent review subagent (`research`) to audit against its checklist **before** presenting the finished result to the user.
3. **Firestore Rules Delegation:** **NEVER** edit `android/firestore.rules` directly. Always delegate rules authoring/changes to the `firestore-rules-author` subagent.
4. **Battery-First Engineering:**
   - Keep `WorkManager` periodic sync constrained (`NetworkType.CONNECTED`) and skip work early when unpaired/offline.
   - Never defeat `SharingStarted.WhileSubscribed(5_000)` in `MainViewModel` with an always-on `viewModelScope.launch { roomState.collect {} }`. Use `collectAsStateWithLifecycle()` and foreground-scoped side effects.
   - Never eagerly initialize MapLibre in `CloseByApp.onCreate()`. Call `MapLibre.getInstance(...)` lazily only when rendering a map/snapshot.
   - Always bound `FusedLocationProviderClient.getCurrentLocation` with a `CancellationTokenSource` + timeout, and skip redundant Firestore telemetry writes when location/battery haven't meaningfully changed.
   - Decode and downsample Base64 bitmaps off the Main thread (`Dispatchers.Default`) with an `LruCache`, and use `LazyRow` for thumbnail strips.
   - Guard widget bitmap writes and map tile fetches with `GlanceAppWidgetManager` placement checks; pass compact `RGB_565` bitmaps over `RemoteViews` Binder IPC.
5. **Design & Budget Guardrails:**
   - **Aesthetic:** Warm & Cozy matte felt-and-clay 3D miniature style + Warm Lamp Night Mode. Zero gloss, no Catppuccin, no neon/cyberpunk accents.
   - **Scope:** Private E2E encrypted messaging is live in `v2.2.0` (tap-only side drawer); still no store/virtual currency/task clutter. Keep the Room top bar strictly to `Lighting | Days | Settings`.
   - **Budget:** `$0/month` free tier (Firebase Spark Base64 images under 1 MiB doc limit, GitHub Releases for APKs, Firebase Hosting for `version.json`, OpenFreeMap/OSM for maps). No Cloud Storage or paid APIs (do NOT use CartoDB basemaps that require an API key).
   - **Communication:** Keep user replies short and concise unless asked for detail.
6. **Production & Deployment Safety:**
   - `main` = Production only; `develop` = active integration branch (merge feature/UI worktrees into `develop`). Do **NOT** push directly to `main` or run `publish_update.ps1` until the user explicitly asks to publish.
   - Always install debug builds onto the connected Android device via `adb install -r` after `assembleDebug`, and report clearly if install fails or device is missing.

---

## Repository Layout

- `android/` — Native Android app + Firebase config (`firebase.json`, `.firebaserc`, `firestore.rules`, `firestore.indexes.json`, `FIREBASE_SETUP.md`, `hosting_public/`, `assets_dropin/`, `tools/`).
- `PLAN.md` — Product decisions, phased roadmap, and future backlog.
- [UI_UX_DESIGN_SYSTEM.md](UI_UX_DESIGN_SYSTEM.md) — Mobile UI/UX design system, matte-clay component standards, `chrome` parity, crowd-proofing rules, ergonomics checklist, and approval/review workflow (aligned with `mobile-app-ui-design`).
- `ART_STYLE_HANDOFF.md` — 3D felt-and-clay art direction, palette, and prop specs.
- `SCENE_GENERATION_HANDOFF.md` — Inventory of the 9 unified Barista Café Wing Day/Night WebP diorama pairs (`drawable-nodpi/`).
- `android/tools/publish_update.ps1` — OTA release script (builds `-PenableDemoMode=false`, uploads APK to GitHub Release `v<versionName>`, writes UTF-8 no-BOM `version.json`, deploys Firebase Hosting).
- `android/tools/process_scenes.py` — Converts raw 16:9 JPG/PNGs from `android/assets_dropin/` into `drawable-nodpi/` WebPs.

---

## Tech Stack & Build Configuration

- **Tooling:** AGP `8.7.3`, Kotlin `2.0.21` (Compose plugin), Google Services `4.4.2`, JDK 17 (`E:\Dev\tools\jdks\corretto-17.0.4.1`).
- **App ID / SDK:** `boredlemon.couple_app`, `namespace = "com.closeby.app"`, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, ABIs `arm64-v8a`, `armeabi-v7a`.
- **Current Version:** `versionCode = 9`, `versionName = "2.3.0"`.
- **BuildConfig Flags (`android/app/build.gradle.kts`):**
  - `HAS_FIREBASE_CONFIG`: `true` iff `android/app/google-services.json` exists.
  - `ENABLE_DEMO_MODE`: defaults `true` in debug, forced `false` in `release` and OTA builds (`-PenableDemoMode=false`). Gates Demo Mode toggle and the **Demo POV switcher** (`Boy ⇄ Girl`).
  - `UPDATE_MANIFEST_URL`: `https://boredlemon-couple-app.web.app/updates/version.json`.
- **Dependencies:** Compose BOM `2024.12.01`, Glance `1.1.1`, MapLibre Android SDK `11.6.1` (OpenFreeMap Liberty style, zero API key), Play Services Location `21.3.0`, Play Services Auth `21.3.0` (Drive `drive.file` `AuthorizationClient`), Firebase BOM `33.7.0` (`firestore`, `auth`, `messaging`), Credentials `1.3.0` + `googleid:1.1.1`, WorkManager `2.10.0`, DataStore Preferences `1.1.1`, Coroutines `1.9.0`, JUnit `4.13.2`.

---

## Android Package Map (`android/app/src/main/java/com/closeby/app/`)

| Package / File | Responsibility |
| --- | --- |
| `CloseByApp.kt` | `Application` bootstrap: FirebaseApp init (if configured), notification channels, periodic `SyncWorker` scheduling (NO eager MapLibre init). |
| `MainActivity.kt` | Single-activity (`singleTop`) Compose host routing `EXTRA_START_TAB` (`location`/`room`/`us`) and `EXTRA_OPEN_MODAL` (`pic_drop`/`draw_guess`/`couple_quiz`/`chat`). |
| `data/auth/GoogleAuthHelper.kt` | Credential Manager Google Sign-In + FirebaseAuth credential exchange & sign-out. |
| `data/chat/` | `ChatModels.kt`, `ChatCryptoManager.kt` (API 26+ Keystore-wrapped ECDH P-256 + HKDF-SHA256 + AES-256-GCM + 24-digit safety code, never overwrites existing keys on transient Keystore errors, atomic `.tmp` writes, per-device `device_id.txt`), `ChatDatabaseHelper.kt` (local SQLite `closeby_chat.db` excluded from Cloud Backup), `DrivePhotoRelay.kt` (ephemeral Google Drive `drive.file` uncompressed `.enc` relay up to 25 MB, permanent delete on ACK, Save to Gallery), `ChatRepository.kt` (key-ID matching, 4-key partner rotation ring, no ACK on failed decrypt/download, `RESEND_REQUEST` auto-re-encrypt for text & photos, `BuildConfig.ENABLE_DEMO_MODE` dev-phone key-takeover guard, lifecycle-scoped listeners, background sync hook, Demo POV offline chat, Delete for me only). |
| `data/local/CloseByPreferences.kt` | Preferences DataStore (`closeby_preferences`): settings, notification watermarks, Demo Mode state + `switchDemoPov()`, telemetry upload cache, `WidgetSnapshot`. |
| `data/location/TelemetryCollector.kt` | Battery state (`ACTION_BATTERY_CHANGED`) + bounded `FusedLocationProviderClient` GPS lookup (`CancellationTokenSource` + 8s timeout). |
| `data/model/Models.kt` | Shared enums (`LightingMode`, `PartnerRole`, `BusyActivity`, `ReactionType`, `MoodType`, `PhotoSlot`, `PicDropType`, `PicDropCardColor`, `DrawGuessCategory`, `DrawGuessStatus`, `AlbumReactionType`, `AppTab`) & state models (`CoupleRoomState` with `isLoaded`, `PicDrop`, `DrawGuessRound`, `AlbumReaction`, etc.). |
| `data/quiz/CoupleQuizDeck.kt` | Built-in curated 400-prompt Couple Quiz deck (100 unique prompts per category, no custom questions); `WHOS_MORE_LIKELY` uses `BOY`/`GIRL` tokens; non-repeating shuffle returns `null` when a category is exhausted. |
| `data/repo/CoupleRepository.kt` | `CloseByRepository`: switches between Firestore real-time listeners and Demo DataStore; pairing, telemetry throttling, CRUD for all subcollections (including `coupleQuiz`), Base64 compression, lightweight `fetchBackgroundSyncSnapshot()`, and guarded `syncWidgetSnapshot()`. |
| `data/update/AppUpdater.kt` | Zero-cost OTA updater reading `version.json` and installing APK via `FileProvider`. |
| `notifications/CloseByNotifications.kt` | 7 channels, 16 unique notification IDs (`1001..1016`). |
| `notifications/PartnerActionNotifier.kt` | Mutex-serialized state-diff notifier for foreground (`MainViewModel.onForegroundRoomState`) & background (`SyncWorker`); seeds baseline silently on first loaded state, requires loaded `members` and suppresses foreground status/lighting spam. |
| `notifications/CloseByMessagingService.kt` | FCM handler for `low_battery`, `milestone`, and reaction pushes; triggers immediate `SyncWorker`. |
| `ui/MainScreen.kt` | Lifecycle-aware root scaffold (`collectAsStateWithLifecycle`), auth gate, tab bar, modals, OTA update dialog. |
| `ui/MainViewModel.kt` | Exposes `roomState` (`WhileSubscribed(5_000)`), foreground diff/live-widget handler `onForegroundRoomState()`, `switchDemoPov()`, modal & reaction actions. |
| `ui/auth/FrontDoorLoginScreen.kt` | Front-door diorama login + 6-digit pairing gate. |
| `ui/chat/ChatDrawerOverlay.kt` | Tap-only right-edge `ChatPullTab` across all 3 tabs + full-width slide-in matte clay chat drawer (E2EE safety code modal, replies, uncompressed HD photo send/lightbox + Save to Gallery, Slack-style reaction chips, Delete for me only). |
| `ui/location/LocationScreen.kt` | Lazy MapLibre initialization + live OpenFreeMap Liberty map, teardrop pins, distance, battery, refresh. |
| `ui/permissions/PermissionsSetupDialog.kt` | Guided location, background location, notifications, and battery optimization prompt. |
| `ui/room/` | `RoomScreen.kt` (scrollable diorama, seamless `prop_mini_fridge_*` w/ bottom-right laptop patched & readable `86–98dp` `ClayFloatingNote` pinned directly to its orange magnet, seamless `prop_game_box_*` opening Games Hub w/ conditional coral turn dot, hotspots, Retro Camera Pic Drop w/ breathing unread halo, Demo POV pill, `11sp` status pills & `44dp` popover chips), `RoomSceneEngine.kt`, `BitmapCache.kt` (async downsampled LRU cache), `ClaySketchStudio.kt` (shared 1:1 canvas, 12 preset colors + eraser + custom HSV color picker + pixel eyedropper), `ClayImageCropDialog.kt` (`chrome` tool chips), `LatteArtDialog.kt` (async cached decode, concise non-truncating buttons, clear photo confirm), `MoodCalendarDialog.kt` (`44dp` nav/close, coral photo pip, async cached thumbnails), `PicDropDialog.kt` (Photo/Sketch w/ `ClaySketchStudio`/Note, pinned bottom CTA, `FlowRow` empty state, `weight(1f)` swatches, `LazyRow` history), `RoomPhotosDialog.kt` (3-slot Polaroid thumbnail flipper, async cached decode, clear photo confirm). |
| `ui/theme/` | `Theme.kt` (`CloseByColors` w/ `lip`, `chrome`, `chromeBorder` tokens + 4-tier tabular `CloseByType` scale), `ClayComponents.kt` (solid matte `ClayCard` w/ optional lip, `ClayPill` using `chrome` + optional `lipColor`, sculpted press-lip `ClayPrimaryButton`, `44dp` `ClayIconButton`), `ClayNavBar.kt` (`292dp` capsule using `chrome`, `11sp` labels). |
| `ui/us/` | `UsScreen.kt` (tabular days together, Albums preview card, Play & Games card w/ Draw & Guess + Couple Quiz chips, milestones w/ `NEXT` badge & overflow delete dialog, guided empty state, collapsible Demo Lab accordion + POV switcher), `PlayGamesHubDialog.kt` (shared hub chooser w/ live turn badges), `CoupleQuizDialog.kt` (1-question Answer & Reveal rounds, built-in 400-prompt deck only, single-row horizontal `LazyRow` genre rail w/ remaining counts, completion card w/ Reset Deck, hidden partner lock, side-by-side reveal w/ `✨ Match!` badge, last-20 history w/ delete confirm), `AlbumsDialog.kt` (Collections overview w/ featured `All Memories` banner, 2×3 category folders including `Draw & Guess`, 2×2 mini-collage folder covers, filterable 3-col grid w/ reaction badges + lightbox w/ ❤️/😂 reactions & owner/clear/round delete), `DrawGuessDialog.kt` (shared `ClaySketchStudio`, collapsible optional hints, categories, 3-guess rounds, recent history w/ tap-to-delete confirm). |
| `util/` | `DateUtils.kt`, `GeoUtils.kt`, `PairingCodeUtils.kt`. |
| `widget/` | `DistanceBatteryWidget.kt` (4×2), `AnniversaryWidget.kt` (1×1), `PicDropWidget.kt` (1×1 resizable, clay frame, `Fit` for sketches), `DaysTogetherWidget.kt` (1×1), `WidgetMapTileRenderer.kt` (OpenFreeMap `MapSnapshotter` + OSM fallback), `WidgetUpdater.kt`. |
| `worker/SyncWorker.kt` | Network-constrained periodic `CoroutineWorker` + on-demand immediate sync. |

---

## Firestore Data Model (`android/firestore.rules`, Spark Free Tier)

Default deny catch-all. Private couple data requires `request.auth.uid in couples/{coupleId}.memberUids` (1–2 distinct UIDs):
- `users/{uid}` — Owner read/write: `coupleId`, `activePairingCode`, `role`, `updatedAtMillis`.
- `pairings/{code}` — 6-digit code (`get` only, `list: false`): `coupleId`, `hostUid`, `createdAtMillis`.
- `couples/{coupleId}` — Shared room (`memberUids`, `relationshipStartEpochDay`, `createdAtMillis`, `fridgeNote`, optional `lightingMode`, optional `currentPicDropId`, optional `answeredQuizIds <= 500`).
  - `members/{uid}` — Owner merge-write telemetry, status & optional E2EE public key (`role`, `name`, `isFree`, `busyActivity`, `statusText`, `latitude`, `longitude`, `batteryLevel`, `isCharging`, `lastUpdatedMillis`, optional `chatPublicKey`, `chatKeyId`, `chatDeviceId`, `chatKeyUpdatedAtMillis`).
  - `milestones/{milestoneId}` — Member CRUD (`title`, `targetEpochDay`, `icon`).
  - `events/{eventId}` — Append-only (`type`, `fromUid`, `fromName`, `fromRole`, `toRole`, `message`, `createdAtMillis`).
  - `latteArt/latest` — Single overwriteable doc (no delete; `imageBase64 <= 400k`).
  - `moods/{entryId}` — Author-only create/update/delete (`dateKey`, `uid`, `mood`, `reason`, up to 4 Base64 photos `<= 220k` each). Listener limited to recent 90 entries.
  - `photos/{slotId}` — Fixed IDs `polaroid_1|polaroid_2|polaroid_3|shelf_frame` (no delete; `imageBase64 <= 400k`).
  - `picDrops/{dropId}` — Append-only create (`authorUid == auth.uid`), no update, **owner-only delete** (`type`: `PHOTO|SKETCH|NOTE`, `imageBase64 <= 260k`, `text <= 140`, `cardColor`: `BUTTER_CREAM|BLUSH_CORAL|SAGE_MIST|WARM_COCOA`, `authorUid`, `authorName`, `authorRole`, `createdAtMillis`).
  - `drawGuess/{roundId}` — Drawer create (`ACTIVE`, 0 guesses), **guesser-only update** while `ACTIVE` (`guesses`, `status`, `updatedAtMillis` only; max 3 guesses), drawer delete when `ACTIVE` or **either member delete when finished** (`category`, `answer <= 60`, `hints <= 2`, `imageBase64 <= 260k`, `status`: `ACTIVE|WON|LOST`).
  - `coupleQuiz/{roundId}` — Starter create (`WAITING_FOR_PARTNER`, only own role uid/answer populated, `options` 2–4 strings `<= 60`, `category`: `THIS_OR_THAT|WHOS_MORE_LIKELY|DAILY_FUN|DEEP_SWEET`), **partner-only update** to `REVEALED` (metadata & starter answer immutable), starter delete when waiting or **either member delete when revealed**. Listener limited to recent 20.
  - `albumReactions/{reactionId}` — Member read; owner create/update/delete (`uid == auth.uid`, immutable `itemId <= 120`, `authorName <= 60`, `authorRole`, `heart: bool`, `laugh: bool`, `updatedAtMillis`). Listener limited to recent 200.
  - `chatRelay/{msgId}` — Ephemeral E2EE message relay (`senderUid == auth.uid`, `type`: `TEXT|PHOTO`, `ciphertextB64 <= 32k`, `ivB64 <= 64`, `senderKeyId`/`recipientKeyId <= 32`, `status`: `SENT|DELIVERED|READ` recipient-only monotonic update OR sender-only re-encrypt update while `SENT` for `RESEND_REQUEST`, member delete after ACK).
  - `chatSignals/{signalId}` — Ephemeral `READ`/`REACTION`/`RESEND_REQUEST` signals (no update, member delete after processing).

---

## Home Screen Widgets (All Synced to Day/Night `lightingMode`)

| Widget | Default Size | `updatePeriodMillis` | Tap Target & Behavior |
| --- | --- | --- | --- |
| `DistanceBatteryWidget` | 4×2 (resizable) | `0` (pushed via `SyncWorker`/app) | Opens `Location` tab; refresh icon (`44dp`) triggers `SyncWorker.enqueueImmediateSync()`. Background uses OpenFreeMap Liberty snapshot (`MapSnapshotter` with OSM fallback) under soft Day/Night clay scrim. Clean header (partner Free/Busy badge left, time + refresh right), cream-ringed avatars, `13sp` distance pill & battery bar (Night Lamp parity). |
| `PicDropWidget` | 1×1 (resizable to 2×2+) | `0` (pushed via `SyncWorker`/live app/manual refresh) | Framed inside a matte clay-lip card border (`6dp`/`8dp` bottom lip padding) with a top-end GPS-free `RefreshPicDropAction` button. Shows pinned `currentPicDrop` (latest by default). **Sketches** use `ContentScale.Fit` on warm cream so they resize without clipping; **Photos** use `Crop`; **Notes** use sticky card color. Opens `Room` + `pic_drop` modal. |
| `AnniversaryWidget` | 1×1 (resizable) | `21600000` (6h) | Compact icon + coral days-left count + 1-line `10sp` title on unified clay-lip card (Night Lamp parity). Opens `Us` tab. |
| `DaysTogetherWidget` | 1×1 (resizable) | `21600000` (6h) | Compact coral heart + bold days-together count + `10sp` `DAYS` label on unified clay-lip card (Night Lamp parity). Opens `Us` tab. |

---

## Notification Channels & IDs (`CloseByNotifications.kt`)

- `alerts_low_battery` (HIGH): `1001` Low Battery -> `LOCATION`
- `alerts_reactions` (HIGH): `1002` Poke -> `ROOM`, `1004` Heart -> `ROOM`
- `alerts_milestones` (DEFAULT): `1003` Reminder -> `US`, `1010` Added -> `US`
- `alerts_room_updates` (DEFAULT): `1005` Fridge Note, `1006` Latte Photo, `1007` Café Comment, `1008` Partner Status, `1009` Lighting (5s local suppress), `1011` Mood, `1012` Room Photo -> `ROOM`
- `alerts_pic_drop` (DEFAULT): `1013` Pic Drop -> `ROOM` + `MODAL_PIC_DROP`
- `alerts_games` (DEFAULT): `1014` Draw & Guess -> `US` + `MODAL_DRAW_GUESS`, `1016` Couple Quiz -> `US` + `MODAL_COUPLE_QUIZ`
- `alerts_chat` (HIGH, `VISIBILITY_PRIVATE`, **no previews**): `1015` Private Chat (`"New message from <partner>"`) -> `ROOM` + `MODAL_CHAT`

---

## Build, Deploy & Release Commands (Windows PowerShell 5.1)

Do **not** use `&&` / `||` in PowerShell 5.1 — use `;` and check `$LASTEXITCODE`. Run Gradle, `adb`, `gh`, and Firebase CLI outside the sandbox (`BypassSandbox: true`).

```powershell
# Build & unit tests (Demo Mode enabled by default)
$env:JAVA_HOME = "E:\Dev\tools\jdks\corretto-17.0.4.1"
Set-Location "e:\~MyFiles\~vibe-coded-apps\couple-app\android"
.\gradlew.bat testDebugUnitTest assembleDebug

# Install onto connected phone
C:\Users\Serenio\AppData\Local\Android\Sdk\platform-tools\adb.exe install -r "e:\~MyFiles\~vibe-coded-apps\couple-app\android\app\build\outputs\apk\debug\app-debug.apk"

# Deploy Firestore rules only
npx -y firebase-tools@latest deploy --only firestore:rules --project boredlemon-couple-app --non-interactive

# Publish OTA release to production (ONLY when user explicitly asks!)
# 1. Bump versionCode & versionName in android/app/build.gradle.kts
# 2. Keep -Notes ASCII-only (prevents PowerShell 5.1 mojibake in version.json)
powershell -ExecutionPolicy Bypass -File android\tools\publish_update.ps1 -Notes "ASCII release notes"
```
