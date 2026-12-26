#!/usr/bin/env python3
"""
Das grüne Totenfeuer (3.5.0, der Nekromant): acht Bilder einer kleinen, flackernden Flamme – erst voll mit fast weißem Kern, dann
schmaler, blasser und zerfasert, zuletzt nur noch ein Wölkchen. Schreibt textures/particle/necro_flame_0..7.png (16 × 16).
"""
from __future__ import annotations

import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/kingdomsatwar/textures/particle"

# vom Rand zum Kern
RAMP = [(10, 58, 24), (22, 110, 44), (52, 170, 74), (112, 226, 120), (196, 255, 196), (240, 255, 240)]


def _hash(*a) -> float:
    h = 2166136261
    for v in a:
        h = (h ^ (int(v) & 0xFFFFFFFF)) * 16777619 & 0xFFFFFFFF
    return (h & 0xFFFF) / 65535.0


def frame(i: int) -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    t = i / 7.0
    height = 12.5 - t * 5.5                      # die Flamme wird kürzer
    width = 4.2 - t * 1.6                        # und schmaler
    base = 14.5 - t * 3.0                        # sie steigt
    sway = math.sin(i * 1.7) * 0.9 * t
    heat = 1.0 - t * 0.85                        # der Kern verblasst
    for y in range(16):
        for x in range(16):
            # Abstand von der Mitte der Flamme (eine Träne: unten rund, oben spitz)
            up = (base - (y + 0.5)) / height        # 0 unten, 1 an der Spitze
            if up < -0.25 or up > 1.0:
                continue
            cx = 7.5 + sway * up
            half = width * (math.sqrt(max(0.0, 1.0 - up)) if up > 0 else math.sqrt(max(0.0, 1.0 - (up / 0.25) ** 2)))
            d = abs(x + 0.5 - 8.0 - (cx - 7.5)) / max(0.3, half)
            if d > 1.0:
                continue
            ragged = _hash(x, y, i) * 0.35 * t
            k = (1.0 - d) * (1.0 - max(0.0, up) * 0.55) * heat + 0.15 - ragged
            if k <= 0.05:
                continue
            idx = min(len(RAMP) - 1, int(k * len(RAMP)))
            r, g, b = RAMP[idx]
            alpha = int(255 * min(1.0, 0.35 + k) * (1.0 - t * 0.45))
            px[x, y] = (r, g, b, max(0, min(255, alpha)))
    return img


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for i in range(8):
        frame(i).save(OUT / f"necro_flame_{i}.png")
    print("necro_flame: 8 Bilder")


if __name__ == "__main__":
    main()
