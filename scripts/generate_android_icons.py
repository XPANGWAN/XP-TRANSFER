#!/usr/bin/env python3
"""Generate XP-TRANSFER Android launcher icons from one Titanium Red design."""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"
S = 1024
BG = (14, 15, 18, 255)
SILVER = (218, 222, 228, 255)
RED = (220, 35, 54, 255)

def draw_mark(canvas):
    d = ImageDraw.Draw(canvas)
    # A clean, bold X mark; no console/vendor branding or text.
    d.line((330, 330, 694, 694), fill=SILVER, width=116)
    d.line((694, 330, 330, 694), fill=RED, width=116)
    # Subtle silver cut at the center keeps the two strokes crisp.
    d.ellipse((468, 468, 556, 556), fill=BG)
    d.ellipse((493, 493, 531, 531), fill=SILVER)

def save_scaled(image, path, size):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.resize((size, size), Image.Resampling.LANCZOS).save(path, format="PNG", optimize=True)

# Adaptive foreground: transparent canvas, with the mark kept inside Android's safe zone.
foreground = Image.new("RGBA", (S, S), (0, 0, 0, 0))
draw_mark(foreground)
save_scaled(foreground, RES / "drawable-nodpi" / "ic_launcher_foreground.png", S)

# Legacy launcher images, generated at the official density sizes.
legacy = Image.new("RGBA", (S, S), BG)
draw_mark(legacy)
density_sizes = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}
for folder, size in density_sizes.items():
    save_scaled(legacy, RES / folder / "ic_launcher.png", size)
    save_scaled(legacy, RES / folder / "ic_launcher_round.png", size)

# A large source preview is useful for review and reuse.
save_scaled(legacy, ROOT / "app" / "build" / "generated" / "launcher-icon" / "XP-TRANSFER-icon-1024.png", 1024)
print("Generated XP-TRANSFER launcher icons (mdpi through xxxhdpi) and adaptive foreground.")
