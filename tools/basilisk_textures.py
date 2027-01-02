#!/usr/bin/env python3
"""
Texturen des Basilisken (3.4.0), selbst gezeichnet:

- misc/stone_gaze: die Steinschicht am Rand des Bildschirms, wenn der Blick des Basilisken jemanden versteinert – grauer Stein mit
  Korn, Fugen und Flechten, zur Mitte hin in einer zackigen Kante auslaufend (innen durchsichtig). Das Spiel zeichnet sie umso näher
  zur Mitte, je weiter der Stein vorgedrungen ist (client/basilisk/StoneGazeClient.java).
- mob_effect/petrifying: „Versteinerung“ – das gelbgrüne Schlangenauge mit der Schlitzpupille, am Rand schon grauer Stein.
- mob_effect/petrified: „Versteinert“ – ein grauer, gesprungener Stein.
- item/basilisk_eye: das Basiliskenauge – rund, gelbgrün glühend mit schmaler Schlitzpupille, in einem Lid aus dunklen Schuppen.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py basilisk_textures
Vorschau:                        python3 tools/basilisk_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402
from relic_textures import icon  # noqa: E402

W, H = 512, 288


def _lerp(a: tuple, b: tuple, t: float) -> tuple:
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def _cells(x: float, y: float, cell: float, seed: int) -> float:
    """Abstand zur nächsten Fuge eines groben Zellmusters (0 = auf der Fuge)."""
    cx, cy = math.floor(x / cell), math.floor(y / cell)
    best, second = 1e9, 1e9
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            px = (cx + dx + st.noise(seed, cx + dx, cy + dy)) * cell
            py = (cy + dy + st.noise(seed + 1, cx + dx, cy + dy)) * cell
            d = math.hypot(px - x, py - y)
            if d < best:
                best, second = d, best
            elif d < second:
                second = d
    return second - best


def stone_gaze() -> Image.Image:
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    dark, light = (58, 58, 54), (176, 174, 164)
    lichen = (128, 136, 74)
    for y in range(H):
        for x in range(W):
            u = (x + 0.5) / W * 2.0 - 1.0
            v = (y + 0.5) / H * 2.0 - 1.0
            edge = (abs(u) ** 2.6 + abs(v) ** 2.6) ** (1.0 / 2.6)
            jag = (st.smooth_noise(301, x, y, 48.0) - 0.5) * 0.3 + (st.smooth_noise(302, x, y, 14.0) - 0.5) * 0.07
            f = edge + jag * max(0.15, 1.25 - edge)       # ganz außen schließt sich der Stein
            if f < 0.66:
                continue
            a = min(1.0, (f - 0.66) / 0.025)
            grain = st.smooth_noise(303, x, y, 18.0) * 0.45 + st.smooth_noise(305, x, y, 6.0) * 0.35 + st.noise(304, x, y) * 0.2
            t = 0.5 + (grain - 0.5) * 0.55
            seam = _cells(x, y, 46.0, 307)
            if seam < 1.6:
                t *= 0.5 + seam / 1.6 * 0.35
            col = _lerp(dark, light, max(0.0, min(1.0, t)))
            if st.smooth_noise(308, x, y, 11.0) > 0.82 and seam > 5.0:
                col = _lerp(col, lichen, 0.45)
            if f < 0.74:                                  # die innere Kante dunkler (sie wirft einen Schatten)
                col = _lerp(col, dark, (0.74 - f) / 0.08 * 0.7)
            px[x, y] = (*col, round(255 * a))
    return img


PETRIFYING = """
..................
..................
..................
......oooooo......
....oo.yyyy.oo....
..oo.yyyykyyy.oo..
.o.ggyyyykkyyygg.o
o.sgggyykkkyyggg.o
o.ssggyykkkyygggso
o.ssggyykkkyyggsso
.o.ssgyykkkyygss.o
..oo.ssyykkyyss.o.
....oo.sssksss.o..
......oooooo......
..................
..................
..................
..................
"""

PETRIFIED = """
..................
......oooooo......
....oohhhhhhoo....
...ohhhccchhhho...
..ohhcccbcccchho..
..ohccccbccccccho.
.ohcccccbbcccccco.
.ohccccccbccccbco.
.occcccccbbcccbbo.
.occcbccccbcccbbo.
.occcbbccccbccbao.
..ocacbbcccbcabo..
..oaaaabbccbaaao..
...oaaaaabbaaao...
....oaaaaaaaao....
.....oooooooo.....
..................
..................
"""


def eye_item() -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    lid = [st.hexc(c) for c in ("#141a10", "#24301c", "#384a26", "#4c6232")]
    iris = [st.hexc(c) for c in ("#3c5200", "#6c8a10", "#a6c428", "#d8ee5a", "#f6ff9a")]
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r > 7.4:
                continue
            if r > 5.6:
                k = 3 if (x + y) % 3 == 0 and y < 8 else 2 if y < 9 else 1
                img.putpixel((x, y), lid[k if r < 6.6 else 0])
                continue
            # die Iris: innen hell, außen dunkler, oben links ein Glanz; die Schlitzpupille senkrecht
            lvl = 4 - int(r / 1.5)
            lvl = max(0, min(4, lvl - (1 if y > 9 else 0)))
            c = iris[lvl]
            if abs(x - 7.5) < 0.6 + max(0.0, 1.0 - abs(y - 7.5) / 5.0) * 0.6 and abs(y - 7.5) < 5.2:
                c = st.hexc("#0c0a06")
            if (x, y) in ((5, 4), (4, 5), (5, 5)):
                c = st.hexc("#fffff0")
            img.putpixel((x, y), c)
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("misc/stone_gaze", stone_gaze())
    put("mob_effect/petrifying", icon(PETRIFYING, {"o": "#2e3424", "y": "#d8ee5a", "g": "#86a42a", "k": "#141008", "s": "#8e8e84"}))
    put("mob_effect/petrified", icon(PETRIFIED, {"o": "#2c2c2a", "h": "#c4c2b8", "c": "#9a988e", "b": "#3e3e3a", "a": "#727068"}))
    put("item/basilisk_eye", eye_item())


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    gaze = sheet.pop("stone_gaze")
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "basilisk_textures.png", zoom=12, cols=3)
    back = Image.new("RGBA", gaze.size, (90, 120, 160, 255))
    back.alpha_composite(gaze)
    back.save(str(sys.argv[1] if len(sys.argv) > 1 else "basilisk_textures.png").replace(".png", "_gaze.png"))
