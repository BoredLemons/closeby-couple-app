"""
CloseBy Unified Barista Café Wing Diorama Processor & Warm Lamp Night Generator.

Usage:
    python android/tools/process_scenes.py
    python android/tools/process_scenes.py <custom_input_dir>

Converts all 8 unified Living Room + Coffee Shop Wing scenes plus `room_bg`
to 1920x1080 WebP in `android/app/src/main/res/drawable-nodpi/`, and generates
pixel-aligned Warm Lamp Night variants featuring:
  - Soft readable evening ambient floor (cozy, never muddy)
  - Subtle wall-wash fill over the calendar & Polaroids
  - Left shelf candle glow, floor lamp glow, & Coffee Shop pendant lamp glow
  - Warm #FFF8E7 laptop screen glow ONLY where a laptop actually exists
    (NOT on the girl's espresso barista counter!)
  - Smooth twilight indigo window sky with tiny twinkling stars
"""

from __future__ import annotations

import math
import sys
from pathlib import Path
from PIL import Image, ImageDraw

REPO_ROOT = Path(__file__).resolve().parents[2]
DROPIN_DIR = REPO_ROOT / "android" / "assets_dropin"
OUT_DIR = REPO_ROOT / "android" / "app" / "src" / "main" / "res" / "drawable-nodpi"

# Unified normalized light & window coordinates for the Coffee Shop Wing master base (16:9)
CAFE_LAYOUT = {
    "window_box": (0.476, 0.559, 0.175, 0.378),
    "stars": [
        (0.493, 0.214, 2), (0.506, 0.203, 1), (0.498, 0.236, 1),
        (0.534, 0.218, 2), (0.544, 0.206, 1), (0.529, 0.240, 1),
    ],
    "floor_lamp": (0.630, 0.472),
    "candle": (0.088, 0.365),
    "pendant_lamp": (0.896, 0.258),
    "wall_wash": (0.310, 0.250),
}

# Measured laptop glow zones: (cx, cy, rx, ry, bounce_rx, bounce_ry)
# Strictly ONLY where an open laptop actually appears in each unified scene!
CAFE_LAPTOP_ZONES: dict[str, list[tuple[float, float, float, float, float, float]]] = {
    "room_bg": [(0.197, 0.780, 0.052, 0.048, 0.11, 0.11)],
    "scene_bonding_couch": [(0.340, 0.805, 0.046, 0.042, 0.12, 0.11)],
    "scene_boy_working": [(0.352, 0.665, 0.048, 0.044, 0.13, 0.13)],
    "scene_girl_barista": [],  # No laptop! Girl is working as a barista at the counter.
    "scene_both_working": [(0.275, 0.680, 0.048, 0.044, 0.13, 0.13)],  # Boy's laptop only!
    "scene_poke_boy_to_girl_couch": [(0.197, 0.780, 0.052, 0.048, 0.11, 0.11)],
    "scene_poke_girl_to_boy_couch": [(0.197, 0.780, 0.052, 0.048, 0.11, 0.11)],
    "scene_poke_girl_to_boy_desk": [(0.270, 0.675, 0.048, 0.044, 0.13, 0.13)],
    "scene_poke_boy_to_girl_barista": [(0.197, 0.780, 0.052, 0.048, 0.11, 0.11)],
}

# Mapping from output drawable base name -> exact source filename prefixes
UNIFIED_SCENES: list[tuple[str, list[str]]] = [
    ("room_bg", ["room_cafe_base_day"]),
    ("scene_bonding_couch", ["scene_bonding_couch_cafe_day"]),
    ("scene_boy_working", ["scene_boy_working_cafe_day"]),
    ("scene_girl_barista", ["scene_girl_barista_cafe_day"]),
    ("scene_both_working", ["scene_both_working_cafe_day"]),
    ("scene_poke_boy_to_girl_couch", ["scene_poke_boy_to_girl_couch_cafe_day"]),
    ("scene_poke_girl_to_boy_couch", ["scene_poke_girl_to_boy_couch_cafe_day"]),
    ("scene_poke_girl_to_boy_desk", ["scene_poke_girl_to_boy_desk_cafe_day"]),
    ("scene_poke_boy_to_girl_barista", ["scene_poke_boy_to_girl_barista_cafe_day"]),
]


def _radial(x: float, y: float, cx: float, cy: float, rx: float, ry: float, power: float = 1.6) -> float:
    dx = (x - cx) / max(1e-5, rx)
    dy = (y - cy) / max(1e-5, ry)
    d = math.sqrt(dx * dx + dy * dy)
    if d >= 1.0:
        return 0.0
    return (1.0 - d) ** power


def make_night_scene(
    day_img: Image.Image,
    layout: dict,
    laptop_zones: list[tuple[float, float, float, float, float, float]],
) -> Image.Image:
    w, h = day_img.size
    px = day_img.load()
    night = Image.new("RGB", (w, h))
    npx = night.load()

    wx0_n, wx1_n, wy0_n, wy1_n = layout["window_box"]
    wx0, wx1 = int(w * wx0_n), int(w * wx1_n)
    wy0, wy1 = int(h * wy0_n), int(h * wy1_n)

    lamp_x, lamp_y = w * layout["floor_lamp"][0], h * layout["floor_lamp"][1]
    candle_x, candle_y = w * layout["candle"][0], h * layout["candle"][1]
    wash_x, wash_y = w * layout["wall_wash"][0], h * layout["wall_wash"][1]
    pend_x, pend_y = w * layout["pendant_lamp"][0], h * layout["pendant_lamp"][1]

    lp_px = [
        (w * cx, h * cy, w * rx, h * ry, w * brx, h * bry)
        for cx, cy, rx, ry, brx, bry in laptop_zones
    ]

    for y in range(h):
        ny = y / h
        for x in range(w):
            r, g, b = px[x, y]

            lamp_glow = _radial(x, y, lamp_x, lamp_y + h * 0.10, w * 0.36, h * 0.62, 1.55)
            shade_hot = _radial(x, y, lamp_x, lamp_y, w * 0.068, h * 0.115, 2.0)
            candle_glow = _radial(x, y, candle_x, candle_y, w * 0.17, h * 0.25, 1.7)
            wall_wash = _radial(x, y, wash_x, wash_y, w * 0.26, h * 0.34, 1.45)
            pend_glow = _radial(x, y, pend_x, pend_y + h * 0.24, w * 0.21, h * 0.56, 1.45)
            pend_hot = _radial(x, y, pend_x, pend_y, w * 0.048, h * 0.085, 2.0)

            mul_r = 0.50 + lamp_glow * 0.56 + candle_glow * 0.42 + wall_wash * 0.24 + pend_glow * 0.58 + shade_hot * 0.38 + pend_hot * 0.42
            mul_g = 0.43 + lamp_glow * 0.44 + candle_glow * 0.30 + wall_wash * 0.20 + pend_glow * 0.45 + shade_hot * 0.30 + pend_hot * 0.34
            mul_b = 0.37 + lamp_glow * 0.24 + candle_glow * 0.12 + wall_wash * 0.14 + pend_glow * 0.26 + shade_hot * 0.12 + pend_hot * 0.14

            add_r = shade_hot * 48 + pend_hot * 58 + candle_glow * 20 + wall_wash * 10 + lamp_glow * 8 + pend_glow * 12
            add_g = shade_hot * 34 + pend_hot * 42 + candle_glow * 12 + wall_wash * 8 + lamp_glow * 5 + pend_glow * 8
            add_b = shade_hot * 11 + pend_hot * 16 + candle_glow * 3 + wall_wash * 5 + pend_glow * 3

            if lp_px:
                lum = 0.299 * r + 0.587 * g + 0.114 * b
                sat = max(r, g, b) - min(r, g, b)
                for lcx, lcy, lrx, lry, lbrx, lbry in lp_px:
                    bounce = _radial(x, y, lcx, lcy - h * 0.020, lbrx, lbry, 1.65)
                    if bounce > 0.0:
                        mul_r += bounce * 0.30
                        mul_g += bounce * 0.27
                        mul_b += bounce * 0.22
                        add_r += bounce * 22
                        add_g += bounce * 19
                        add_b += bounce * 14

                    core = _radial(x, y, lcx, lcy, lrx, lry, 1.35)
                    if core > 0.0 and lum > 165 and sat < 38:
                        screen_mix = min(1.0, core * 0.95 * ((lum - 160.0) / 70.0))
                        add_r += screen_mix * 52
                        add_g += screen_mix * 48
                        add_b += screen_mix * 38
                        mul_r += screen_mix * 0.22
                        mul_g += screen_mix * 0.20
                        mul_b += screen_mix * 0.16

            vx = (x / w - 0.5) * 2.0
            vy = (ny - 0.54) * 2.0
            vig = 1.0 - 0.13 * min(1.0, (vx * vx * 0.55 + vy * vy * 0.45))

            int_r = (r * mul_r + add_r) * vig
            int_g = (g * mul_g + add_g) * vig
            int_b = (b * mul_b + add_b) * vig

            if wx0 <= x <= wx1 and wy0 <= y <= wy1:
                warmth = r - b
                sky_mask = max(0.0, min(1.0, (24.0 - warmth) / 26.0))
                if sky_mask > 0.0:
                    t = (y - wy0) / max(1, (wy1 - wy0))
                    sky_r = r * (0.15 + 0.05 * t) + 7
                    sky_g = g * (0.20 + 0.06 * t) + 13
                    sky_b = b * (0.37 + 0.06 * t) + 27
                    int_r = int_r * (1.0 - sky_mask) + sky_r * sky_mask
                    int_g = int_g * (1.0 - sky_mask) + sky_g * sky_mask
                    int_b = int_b * (1.0 - sky_mask) + sky_b * sky_mask

            npx[x, y] = (
                int(max(0, min(255, int_r))),
                int(max(0, min(255, int_g))),
                int(max(0, min(255, int_b))),
            )

    draw = ImageDraw.Draw(night)
    for sx, sy, sr in layout["stars"]:
        cx, cy = int(w * sx), int(h * sy)
        draw.ellipse((cx - sr, cy - sr, cx + sr, cy + sr), fill=(255, 246, 214))

    return night


def find_latest(search_dirs: list[Path], prefixes: list[str]) -> Path | None:
    candidates: list[Path] = []
    for d in search_dirs:
        if not d.exists():
            continue
        for prefix in prefixes:
            for ext in ("jpg", "jpeg", "png", "webp"):
                candidates.extend(d.glob(f"{prefix}*.{ext}"))
    if not candidates:
        return None
    candidates.sort(key=lambda p: p.stat().st_mtime)
    return candidates[-1]


def process_pair(src_path: Path, out_base_name: str, laptop_zones: list[tuple[float, float, float, float, float, float]]) -> None:
    img = Image.open(src_path).convert("RGB")
    target_w = 1920
    target_h = round(img.height * (target_w / img.width))
    day = img.resize((target_w, target_h), Image.Resampling.LANCZOS)
    day_out = OUT_DIR / f"{out_base_name}_day.webp"
    day.save(day_out, "WEBP", quality=86, method=6)

    night = make_night_scene(day, CAFE_LAYOUT, laptop_zones)
    night_out = OUT_DIR / f"{out_base_name}_night.webp"
    night.save(night_out, "WEBP", quality=86, method=6)
    print(f"Processed {out_base_name} ({src_path.name}) -> day & night {day.size}")


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    DROPIN_DIR.mkdir(parents=True, exist_ok=True)

    artifact_dir = Path(r"C:\Users\Serenio\.gemini\antigravity\brain\814b5ce2-edbd-4da1-a41d-5afe4393920f")
    search_dirs = [DROPIN_DIR, artifact_dir]
    if len(sys.argv) > 1:
        search_dirs.insert(0, Path(sys.argv[1]))

    for out_name, prefixes in UNIFIED_SCENES:
        src = find_latest(search_dirs, prefixes)
        if src:
            process_pair(src, out_name, CAFE_LAPTOP_ZONES.get(out_name, []))
        else:
            print(f"SKIPPED (not found): {out_name}")


if __name__ == "__main__":
    main()
