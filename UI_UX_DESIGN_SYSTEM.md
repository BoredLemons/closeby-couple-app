# CloseBy — UI/UX Design System & Review Standards

> Living reference for every new screen, dialog, widget, and layout tweak in **CloseBy** (`boredlemon.couple_app`).
> Aligned with the [`mobile-app-ui-design`](https://github.com/ceorkm/mobile-app-ui-design) skill and CloseBy's Warm & Cozy matte felt-and-clay 3D diorama aesthetic.

---

## 1. Design Process & Branching (Follow for Every UI Change)

> **Branching:** Always do feature/UI work on `develop` (or an isolated worktree merged back into `develop`). Keep `main` production-only — never commit or push directly to `main` or run `publish_update.ps1` without explicit user instruction.

1. **Understand Context:** Identify the user's goal, the feeling to evoke (calm, warm, tactile, intimate), and the **one** element they should notice first.
2. **Structure First (UX Lens):**
   - Place primary CTAs in the **thumb zone** (bottom third / pinned dialog footer).
   - Follow **F-pattern** scanning and expose high-value info directly (avoid hiding core actions behind extra taps).
   - Prefer **tappable selections** (avatars, chips, segmented toggles, thumbnail flippers) over manual text entry or long vertical stacks.
   - Turn **empty states** into guided opportunities with an icon/emoji, short helper copy, and quick-action CTAs.
3. **Visual Design (UI Lens):** Apply the type scale, 60/30/10 matte color system, 4/8pt spacing grid, and warm-tinted shadows below.
4. **Emotion & Polish (Peak-End Rule):** Celebrate meaningful states gently (breathing unread halo on Pic Drop camera, `NEXT` milestone badge, `"X of 4 ready"` setup pill, press-lip compression on buttons) without visual noise.
5. **Approval & Review Gate:**
   - For **new screens or major redesigns**, show visual Before/After samples (e.g., interactive HTML mockup via `generative_ui`) and get user approval **before** editing Kotlin/Compose code.
   - For **every UI/UX change**, run the independent `research` review subagent against the checklist in Section 6 before presenting the result.

---

## 2. Typography Scale (`CloseByType` in `ui/theme/Theme.kt`)

Strict **4 semantic tiers**, **2 weights** (`SemiBold`, `ExtraBold`), single system sans-serif family. Always emphasize **values over labels** (e.g., `28sp` `"4.2 km"` above `11sp` `"LIVE DISTANCE"`).

| Token | Size / Line Height | Weight | Numerals | Typical Use |
| --- | --- | --- | --- | --- |
| `CloseByType.display` | `30–34sp / 34–36sp` | `ExtraBold` | `tnum` (tabular) | Hero days-together count, live distance hero (`28sp` override) |
| `CloseByType.metric` | `18sp / 20sp` | `ExtraBold` | `tnum` (tabular) | Top bar days pill, compact countdown counters |
| `CloseByType.title` | `18sp / 22sp` | `ExtraBold` | default | Screen/dialog headers, card section titles |
| `CloseByType.body` / `bodyBold` | `14sp / 20sp` | `SemiBold` / `ExtraBold` | default | Descriptions, primary button labels, list row titles |
| `CloseByType.caption` / `captionBold` | `12sp / 16sp` | `SemiBold` / `ExtraBold` | optional `tnum` | Subtitles, metadata, chip labels, helper text (UI floor) |

**Rules:**
- Do **not** introduce ad-hoc `7–9sp` UI labels. Exceptions are limited to:
  - Diegetic in-world room props (e.g., the miniature café note text drawn on the diorama table).
  - Compact `1×1` home widgets (`10sp` minimum sub-labels) and `11sp` nav bar labels.
- Always apply `fontFeatureSettings = "tnum"` on days together, distances, battery %, counts, and calendar day numbers.

---

## 3. Color System (60 / 30 / 10 & Daylight / Warm Lamp Night)

Pure **solid matte fills** only — **zero gloss**, no specular highlights, no vertical sheen gradients on cards, no Catppuccin, no neon/cyberpunk accents.

| Role | Token | Daylight | Warm Lamp Night |
| --- | --- | --- | --- |
| **60% Neutral Base** | `bg` | `#F6EFE6` | `#261F1B` |
| Raised Surface | `surface` | `#FFFBF5` | `#352B25` |
| Recessed Surface | `surfaceAlt` | `#EFE5D8` | `#443830` |
| Floating Chrome | `chrome` / `chromeBorder` | `#F3E9DE` / `#D5C1AB` | `#42362E` / `#5A4A3F` |
| Hairline Border | `border` | `#DFD0BE` | `#5A493E` |
| Physical Clay Lip | `lip` | `#CDB9A3` | `#28201A` |
| **30% Content Ink** | `text` / `subtext` | `#46372E` / `#857266` | `#F7EDE2` / `#C5B1A3` |
| **10% Brand Accent** | `coral` / `coralDeep` | `#D97A64` / `#BE624D` | `#E0856F` / `#C46B55` |
| Supporting Pastels | `butter` / `butterDeep` | `#F2D28B` / `#D4B26A` | `#E8C57B` / `#BA9652` |
| | `sage` / `sageDeep` | `#9CB3A6` / `#728C7E` | `#6B8578` / `#526A5E` |
| | `denim` / `blush` | `#7E9BB2` / `#EAB5B5` | `#6C869C` / `#D49C9C` |
| | `wood` / `woodDeep` | `#B5865E` / `#966B47` | `#7D593D` / `#5E412B` |

**Contrast & Shadow Rules:**
- **Shadows:** Always use warm-tinted soft shadows (`Color(0x283A291D)`) — never pure gray/black shadows on warm surfaces.
- **Night Mode Sage Contrast:**
  - Status dots on dark `surface`/`surfaceAlt` use `colors.sage` (not `colors.sageDeep`) in Night Mode.
  - Text on Night `colors.sage` buttons uses `#FFFBF5` (use `#23362C` only in Daylight).
- **Color Hierarchy:** Reserve `coral` for primary CTAs, active nav/tabs, unread indicators, and countdowns.
- **Floating Chrome Parity:** ALL floating overlay controls (`FloatingClayNavBar`, `ClayPill`, `ClayCrosshairButton`, `MatteToolChip`) must use `colors.chrome` + `colors.chromeBorder` + `colors.lip` so top bar, map pills, tool chips, and bottom nav always match in both Daylight and Night Mode.

---

## 4. Spacing, Radii & Tactile Clay Components

### Spacing (4 / 8pt Grid)
- Stick to `4, 8, 12, 16, 20, 24, 32dp`.
- Use **relationship-based spacing**: if related elements inside a group are `8dp` apart, separate unrelated groups by `16dp` (2×).
- Standard card internal padding: `16–20dp` (`20–22dp` on hero cards). Screen horizontal margin: `16dp`.

### Corner Radii
- `24dp` — `ClayCard` & dialog frames (`22dp` compact list cards)
- `16dp` — `ClayPrimaryButton`, inputs, inner panels (`surfaceAlt`)
- `12–14dp` — chips, thumbnails, swatch frames
- `999dp` — `ClayPill`, status badges, `FloatingClayNavBar`

### Shared Components (`ui/theme/ClayComponents.kt`, `ClayNavBar.kt`)
- **`ClayCard`:** Solid matte fill + `1.5–2dp` border + optional `stitched = true` dashed seam + optional `showLip = true` (`3.5dp` physical underside clay rim using `colors.lip`).
- **`ClayPill`:** Capsule `ClayCard` with subtle bottom lip (`showLip = true`).
- **`ClayPrimaryButton`:** Tactile matte slab (`minHeight = 48dp`, `3.5dp` underside lip compressing to `1dp` on press, optional `leadingIcon`).
- **`ClayIconButton`:** `44dp` circular matte touch target (`surfaceAlt`, `1.2dp` border, press scale `0.92f`) for close, back, undo, clear, and header actions.
- **`FloatingClayNavBar`:** `292dp × 70dp` stitched matte capsule, 3 slots (`Location | Room | Us`), `11sp` labels. No Talk/Store clutter.

> **Compose Layout Guardrail (Avoid Regressions):**
> On any lipped wrapper (`ClayCard(showLip = true)`, `ClayPrimaryButton`), **always** place `propagateMinConstraints = true` on the **outer** `Box`, and **never** hardcode `.fillMaxWidth()` on the inner `Row`/`Box` inside `ClayPrimaryButton`. Otherwise fixed-size `ClayPill` buttons shrink-wrap their face, and unweighted buttons inside `Row(..., Modifier.weight(1f))` collapse their weighted siblings to `0dp`.

---

## 5. Screen, Dialog & Widget Standards

### Ergonomics & Interaction
- **Touch targets:** Every interactive control must be at least **`44×44dp`** (primary buttons `48dp`). Do not leave `28–36dp` close icons, emoji pickers, color swatches, or pill actions.
- **Room top bar:** Strictly `Lighting | Days | Settings` (keep Demo POV pill debug-only behind `BuildConfig.ENABLE_DEMO_MODE && state.isDemoMode`).
- **Destructive actions:** Hide delete behind an overflow menu (`MoreVert`) or lightbox + explicit confirmation dialog — never place exposed trash icons next to primary rows.
- **Row Crowd-Proofing:** Never pack 5+ fixed `44dp` items into a single unweighted `Row` inside a dialog (overflows on `320–360dp` screens). Use a `chunked(4)` grid with `Modifier.weight(1f)`, `FlowRow`, or `weight(1f)` touch cells around `34dp` visual swatches.
- **Dialogs:**
  - Use a 3-zone layout when tall: **pinned header** → **scrollable middle (`Modifier.weight(1f)`)** → **pinned thumb-zone bottom CTA**.
  - Prefer compact selectors (e.g., 3-slot Polaroid thumbnail flipper, `Start a Room | Join with Code` toggle, collapsible `Demo Lab` accordion) over long vertical stacks.
- **Drawing canvases inside `verticalScroll`:** Consume the initial pointer down via `awaitEachGesture { val down = awaitFirstDown(requireUnconsumed = false); down.consume(); drag(down.id) { ... } }` so vertical strokes are never stolen by scrolling.
- **Media & Battery:**
  - Always decode Base64 images off the Main thread using `rememberDecodedBase64Bitmap(...)` (`BitmapCache.kt`), never synchronous `BitmapFactory.decodeByteArray`.
  - Null-check `BitmapFactory.decodeResource(...)` before drawing to a `Canvas`, and recycle temporary bitmaps.
  - Scope `rememberInfiniteTransition` strictly inside active conditional branches (e.g., only while `hasUnreadPicDrop == true`).

### Home Screen Widgets (Glance / RemoteViews)
- Use layered matte clay-lip backgrounds: `widget_clay_card_bg.xml` (Day) and `widget_clay_card_bg_night.xml` (`#352B25` face / `#28201A` lip / `#5A493E` stroke).
- Match Night Lamp coral (`#E0856F` night / `#D97A64` day) across all widgets.
- Keep `4×2` header clean (partner status pill left; relative time + `44dp` refresh button right; no redundant brand label).
- Unify `1×1` widgets with `6dp` side/top & `8dp` bottom padding (clearing the clay lip), tabular counts, and `10sp` minimum sub-labels.

---

## 6. Pre-Merge UI/UX Review Checklist

Before reporting any UI/UX change complete, verify every item (via independent `research` subagent):

- [ ] Follows 4-tier `CloseByType` scale, 2 weights, tabular numerals on metrics, values larger than labels.
- [ ] Pure solid matte fills, warm-tinted shadows, zero glossy gradients, no Catppuccin/neon accents.
- [ ] Daylight **and** Warm Lamp Night Mode legibility checked (especially `sage` dots/buttons and coral parity).
- [ ] All interactive controls `>= 44×44dp` (`48dp` primary CTAs); no exposed accidental-delete buttons.
- [ ] Primary CTAs live in the thumb zone; empty states include guidance and quick actions.
- [ ] Room top bar remains strictly `Lighting | Days | Settings`.
- [ ] No `propagateMinConstraints` / `.fillMaxWidth()` regressions in `ClayCard` or `ClayPrimaryButton`.
- [ ] No synchronous Main-thread Base64 decoding; animations strictly scoped; sketch drags scroll-safe.
- [ ] `gradlew.bat testDebugUnitTest assembleDebug` passes and debug APK installed via `adb install -r`.
