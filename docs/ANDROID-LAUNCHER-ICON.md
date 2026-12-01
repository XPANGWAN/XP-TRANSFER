# Android launcher icon generation

The Android CI workflow generates the XP-TRANSFER launcher icon before Gradle runs.

- Source design: `scripts/generate_android_icons.py`
- Palette: near-black titanium, silver, and crimson red
- Outputs: legacy launcher PNGs for mdpi, hdpi, xhdpi, xxhdpi, and xxxhdpi
- Adaptive launcher resources: `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`
- Preview artifact: `xp-transfer-launcher-icon` (1024 × 1024 PNG)

The icon is generated from vector-like geometric drawing at high resolution, then downscaled with Lanczos filtering. No external brand logos are used. To change the icon, edit the drawing and palette in the generator script; every subsequent CI build regenerates all launcher assets.
