#!/usr/bin/env python3
"""
Hintergründe der eigenen Fortschritts-Reiter (2.0): je eine nahtlose Kachel 16×16, die das Spiel hinter dem Baum wiederholt.

  castle   – Königreiche: dunkle Burgmauer aus Quadern
  scales   – Drachen: dunkelrote Schuppen
  gold     – Heldenweg: nachtblauer Grund mit goldenem Rautenmuster
  stars    – Welten: tiefes Violett mit Sternen
  crimson  – Bezwinger: schwarzrote Steine mit Glutfugen
  moss     – Abenteuer: moosiger Waldboden

Aufruf (aus dem Projektordner):  python3 tools/advancement_backgrounds.py [vorschau.png]
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/kingdomsatwar/textures/gui/advancements/backgrounds"
N = 16


def hexc(s: str) -> tuple[int, int, int]:
    s = s.lstrip("#")
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16)


def shade(c, k: float):
    return tuple(max(0, min(255, round(v * k))) for v in c)


def mix(a, b, t: float):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def castle() -> Image.Image:
    """Quader im Läuferverband: 8 breit, 4 hoch, jede zweite Reihe um einen halben Stein versetzt; Fugen dunkel."""
    rnd = random.Random(11)
    img = Image.new("RGB", (N, N))
    base = hexc("#4a4a52")
    for y in range(N):
        row = y // 4
        off = (row % 2) * 4
        for x in range(N):
            lx = (x + off) % N
            stone = lx // 8 + row * 2
            in_y = y % 4
            in_x = lx % 8
            c = shade(base, 0.86 + 0.16 * ((stone * 37 + row * 11) % 5) / 4)
            if in_y == 3 or in_x == 7:
                c = hexc("#25252b")                  # Fuge
            elif in_y == 0:
                c = shade(c, 1.12)                   # Licht von oben
            else:
                c = shade(c, 0.95 + rnd.random() * 0.08)
            img.putpixel((x, y), c)
    return img


def scales() -> Image.Image:
    """Schuppen wie Dachschindeln: Reihen alle 4 Pixel (versetzt), jede höhere Reihe überdeckt die obere Hälfte der tieferen –
    zu sehen bleibt von jeder Schuppe der runde untere Rand."""
    img = Image.new("RGB", (N, N), hexc("#1c0809"))
    rim = hexc("#22090b")
    body = hexc("#5c1519")
    light = hexc("#8c2c22")
    rows = list(range(-8, N + 8, 4))
    for cy in reversed(rows):                        # von unten nach oben: höhere Reihen liegen obenauf
        off = 4 if (cy // 4) % 2 else 0
        for cx in range(-8, N + 8, 8):
            sx = cx + off
            for y in range(N):
                for x in range(N):
                    dx = ((x - sx + 8) % N) - 8
                    dy = y - cy
                    d = (dx * dx + dy * dy) ** 0.5
                    if d > 4.6:
                        continue
                    if d > 3.7 and dy > -1:
                        c = rim
                    else:
                        t = max(0.0, min(1.0, (dy + 4) / 8.0))
                        c = mix(light, body, t)
                        if dx < 0 and dy < 1:
                            c = shade(c, 1.08)
                    img.putpixel((x, y), c)
    return img


def gold() -> Image.Image:
    """Nachtblauer Grund, ein Gitter goldener Rauten (Linien 1 Pixel), in den Rauten ein Punkt."""
    img = Image.new("RGB", (N, N))
    base = hexc("#15112a")
    for y in range(N):
        for x in range(N):
            c = shade(base, 1.0 + 0.05 * ((x * 7 + y * 3) % 4) / 3)
            dx = abs(((x + 8) % N) - 8)
            dy = abs(((y + 8) % N) - 8)
            if dx + dy == 8:
                c = hexc("#8a6a28")
            elif dx + dy == 7:
                c = mix(c, hexc("#4a3a1c"), 0.5)
            if (x, y) in ((8, 8), (0, 0)):
                c = hexc("#e2b84e")
            elif (dx, dy) in ((0, 1), (1, 0)) and (x, y) != (8, 8):
                c = mix(c, hexc("#6a5226"), 0.6)
            img.putpixel((x, y), c)
    return img


def stars() -> Image.Image:
    rnd = random.Random(5)
    img = Image.new("RGB", (N, N))
    top = hexc("#1a1030")
    for y in range(N):
        for x in range(N):
            n = rnd.random()
            c = shade(top, 0.9 + n * 0.18)
            img.putpixel((x, y), c)
    for (x, y, b) in ((3, 4, 1.0), (11, 2, 0.7), (7, 10, 0.85), (14, 12, 0.6), (1, 13, 0.5), (12, 7, 0.45)):
        img.putpixel((x, y), mix(hexc("#2a1f48"), hexc("#f2e8ff"), b))
    # ein Stern mit Strahlen
    for (dx, dy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        img.putpixel(((3 + dx) % N, (4 + dy) % N), hexc("#6a5a9a"))
    return img


def crimson() -> Image.Image:
    """Schwarzrote, unregelmäßige Steine; die Fugen glimmen."""
    rnd = random.Random(23)
    img = Image.new("RGB", (N, N))
    stone = hexc("#2e1416")
    for y in range(N):
        for x in range(N):
            row = y // 4
            off = (row % 2) * 4 + (row // 2) * 2
            in_x = (x + off) % 8
            in_y = y % 4
            c = shade(stone, 0.88 + rnd.random() * 0.2)
            if in_y == 3 or in_x == 7:
                c = hexc("#5a1a12") if (x + y) % 3 else hexc("#8a2e16")
            elif in_y == 0:
                c = shade(c, 1.18)
            img.putpixel((x, y), c)
    return img


def moss() -> Image.Image:
    rnd = random.Random(31)
    img = Image.new("RGB", (N, N))
    earth = hexc("#3a2c1e")
    green = hexc("#3e5a26")
    for y in range(N):
        for x in range(N):
            n = rnd.random()
            c = mix(earth, green, 0.55 + 0.45 * n) if (x * 5 + y * 3 + int(n * 3)) % 4 else shade(earth, 0.85 + n * 0.2)
            if n > 0.93:
                c = hexc("#6e8a3a")
            img.putpixel((x, y), c)
    return img


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    tiles = {"castle": castle(), "scales": scales(), "gold": gold(), "stars": stars(), "crimson": crimson(), "moss": moss()}
    for name, img in tiles.items():
        img.save(OUT / f"{name}.png")
    if len(sys.argv) > 1:
        sheet = Image.new("RGB", (len(tiles) * (N * 3 * 6 + 8), N * 3 * 6), (30, 30, 30))
        for i, img in enumerate(tiles.values()):
            big = Image.new("RGB", (N * 3, N * 3))
            for ty in range(3):
                for tx in range(3):
                    big.paste(img, (tx * N, ty * N))
            sheet.paste(big.resize((N * 3 * 6, N * 3 * 6), Image.NEAREST), (i * (N * 3 * 6 + 8), 0))
        sheet.save(sys.argv[1])
    print(f"{len(tiles)} Hintergründe geschrieben")


if __name__ == "__main__":
    main()
