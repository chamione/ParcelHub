"""Generate ParcelHub bitmap assets (launcher icons + the six query-entry app icons).

All artwork comes from PNG files in tools/icon_sources/:
  - app_icon_source.png : the user-supplied app artwork (rounded plate with a parcel box on a
                          baked checkerboard background).  The plate is cropped out (768x768 at
                          source scale), the baked-in checkerboard / drop shadow around it is
                          masked away and the plate is re-used as
                             * adaptive-icon foreground (full-bleed 108dp canvas), and
                             * legacy launcher bitmap (48dp rounded tile).
  - taobao/pinduoduo/jd/douyin/kuaishou/dewu.png : official app icons (256/512px) used for the
                          six "查询快递" entries.  Full-bleed squares get the standard 22.5%
                          rounded corners; dark tiles get a hairline outline so they stay visible
                          on dark cards.

Usage:  python tools/generate_assets.py       (needs Pillow; no system fonts required)
"""
from __future__ import annotations

import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
SRC = os.path.join(ROOT, "tools", "icon_sources")

DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
SS = 4  # supersampling factor for anti-aliased masks

# Launcher plate in app_icon_source.png (measured on the 1024px artwork)
PLATE_BOX = (128, 128, 896, 896)   # 768x768
PLATE_RADIUS = 174                 # px at source scale (~22.7% of the side)
PLATE_FILL = (208, 98, 61)         # orange sampled from the plate, used under the anti-aliased rim

# key -> (source file, mode)
#   "tile"  : full-bleed square artwork, gets rounded corners
#   "plain" : artwork already carries its own rounded corners / transparency
APP_ICONS = [
    ("taobao", "taobao.png", "tile", False),
    ("pinduoduo", "pinduoduo.png", "tile", False),
    ("jd", "jd.png", "plain", False),
    ("douyin", "douyin.png", "tile", True),
    ("kuaishou", "kuaishou.png", "tile", False),
    ("dewu", "dewu.png", "tile", True),
]


def load_rgba(path: str, size: int | None = None) -> Image.Image:
    im = Image.open(path).convert("RGBA")
    if size is not None and im.size != (size, size):
        im = im.resize((size, size), Image.LANCZOS)
    return im


def rounded_mask(size: int, radius: float, inset: float = 0.0) -> Image.Image:
    """Anti-aliased rounded-square alpha mask (L) of the given pixel size."""
    big = size * SS
    mask = Image.new("L", (big, big), 0)
    d = ImageDraw.Draw(mask)
    i = inset * SS
    d.rounded_rectangle([i, i, big - 1 - i, big - 1 - i], radius=max(0.0, radius * SS - inset * SS), fill=255)
    return mask.resize((size, size), Image.LANCZOS)


def ring_layer(size: int, radius: float, width: float, alpha: int) -> Image.Image:
    """Hairline outline drawn on the edge of a rounded square (RGBA)."""
    big = size * SS
    layer = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    w = max(SS, int(round(width * SS)))
    d.rounded_rectangle([w // 2, w // 2, big - 1 - w // 2, big - 1 - w // 2], radius=radius * SS, outline=(255, 255, 255, alpha), width=w)
    return layer.resize((size, size), Image.LANCZOS)


def extract_plate(size: int) -> Image.Image:
    """Crop the orange plate out of the user's artwork and mask away the checkerboard + shadow."""
    src = load_rgba(os.path.join(SRC, "app_icon_source.png"))
    if src.size != (1024, 1024):
        src = src.resize((1024, 1024), Image.LANCZOS)
    crop = src.crop(PLATE_BOX)                      # 768x768
    r = PLATE_RADIUS
    scale = size / 768.0
    # Behind the mask put the plate's own orange so anti-aliased rim pixels never pick up the checkerboard.
    canvas = Image.new("RGBA", (768, 768), PLATE_FILL + (255,))
    mask = rounded_mask(768, r, inset=2.0)           # inset trims the blended rim of the original render
    plate = Image.composite(crop, canvas, mask)
    alpha = rounded_mask(768, r)
    plate.putalpha(alpha)
    return plate.resize((size, size), Image.LANCZOS)


def make_app_icon(file: str, mode: str, outline: bool, size: int) -> Image.Image:
    im = load_rgba(os.path.join(SRC, file), 512)
    if mode == "plain":
        return im.resize((size, size), Image.LANCZOS)
    r = 512 * 0.225
    im.putalpha(rounded_mask(512, r))
    if outline:
        im = Image.alpha_composite(im, ring_layer(512, r, 1.2 * 512 / 52.0 * 0.5, 66))
    return im.resize((size, size), Image.LANCZOS)


def save(img: Image.Image, rel_path: str) -> None:
    path = os.path.join(RES, rel_path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path, "PNG", optimize=True)


def main() -> None:
    made = 0
    for dens, factor in DENSITIES.items():
        # 1) official app icons for the six query entries (52dp tiles)
        icon_px = int(round(52 * factor))
        for key, file, mode, outline in APP_ICONS:
            save(make_app_icon(file, mode, outline, icon_px), f"drawable-{dens}/ic_app_{key}.png")
            made += 1
        # 2) legacy launcher + widget preview icon (48dp rounded tile from the user's plate)
        legacy_px = int(round(48 * factor))
        legacy = extract_plate(legacy_px)
        save(legacy, f"mipmap-{dens}/ic_launcher.png")
        save(legacy, f"drawable-{dens}/ic_icon_default.png")
        made += 2
        # 3) adaptive foreground: 108dp canvas, plate fills the whole canvas (visible 72-84dp after the launcher mask)
        fg_px = int(round(108 * factor))
        save(extract_plate(fg_px), f"drawable-{dens}/ic_launcher_foreground.png")
        made += 1
    print(f"generated {made} png files under {RES}")


if __name__ == "__main__":
    main()
