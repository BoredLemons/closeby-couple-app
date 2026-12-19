# CloseBy — Unified Barista Café Wing Diorama Set

All **9/9 unified scenes** (base room + 2×2 status grid + 4 contextual finger-to-cheek pokes) are generated and bundled inside `android/app/src/main/res/drawable-nodpi/` in both **Day** and **Warm Lamp Night** variants!

## Scene Inventory

| # | Drawable Base | Status | Description |
|---|---|---|---|
| Base | `room_bg` | **DONE** | Empty Living Room + Coffee Shop Wing (`latte art mug` + `yellow note` intact) |
| 1 | `scene_bonding_couch` | **DONE** | Boy Free + Girl Free — rug bonding with mug, pillow & laptop |
| 2 | `scene_boy_working` | **DONE** | Boy Working at laptop desk + Girl relaxing on couch |
| 3 | `scene_girl_barista` | **DONE** | Boy relaxing on couch + Girl **Barista** in sage apron pouring latte art |
| 4 | `scene_both_working` | **DONE** | Boy Working at laptop desk + Girl **Barista** steaming milk at espresso counter |
| 5 | `scene_poke_boy_to_girl_couch` | **DONE** | Boy poking Girl's cheek on couch (real finger contact) |
| 6 | `scene_poke_girl_to_boy_couch` | **DONE** | Girl poking Boy's cheek on couch (real finger contact) |
| 7 | `scene_poke_girl_to_boy_desk` | **DONE** | Girl poking Boy's cheek while he works at desk |
| 8 | `scene_poke_boy_to_girl_barista` | **DONE** | Boy poking Girl's cheek while she works as Barista |

## Regenerating / Updating Any Scene
Drop any replacement 16:9 JPG/PNG into `android/assets_dropin/` using the `*_cafe_day.jpg` prefix listed in `android/tools/process_scenes.py`, then run:

```powershell
python android/tools/process_scenes.py
```

And to build & publish an OTA update straight to both phones:

```powershell
powershell -ExecutionPolicy Bypass -File android/tools/publish_update.ps1 -Notes "What changed"
```
