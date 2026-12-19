#!/usr/bin/env python3
"""
Texturen der Runenschmiede (seit 3.6.0): die acht Runensteine und der Runenrohling (Gegenstände), die Runenschmiede (Block:
Platte, Seiten mit Bändern für Platte, Hals und Sockel, dazu zwei Leuchtbilder für den Runenkreis und die Rauten am Hals) und
das Fenster (176 x 166 mit dem leuchtenden Pfeil, dem roten Kreuz, einem Schein, den großen Runen und den kleinen Marken für
die Ecke der Fächer).

Runenstein: ein flacher, polierter Kiesel aus Tiefenschiefer, darin die Rune eingeritzt und glimmend in ihrer Farbe; der Schein
färbt den Stein ringsum. Rohling: derselbe Kiesel mit einem eingelegten Amethyst.

Aufruf:  python3 tools/rune_textures.py [vorschau.png]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, str(Path(__file__).resolve().parent))

import item_style as st  # noqa: E402
from pixelart import hexc, mix  # noqa: E402

# Reihenfolge wie in Rune.java (die Lage der großen Runen und Marken im Fensterbild hängt daran)
RUNES = ("thurisaz", "kenaz", "isa", "ansuz", "berkano", "uruz", "ehwaz", "laguz")
COLORS = {
    "thurisaz": "#dce4f0",
    "kenaz": "#ffa23c",
    "isa": "#93e4ff",
    "ansuz": "#be96ff",
    "berkano": "#86e07a",
    "uruz": "#ff6a6a",
    "ehwaz": "#f2d25a",
    "laguz": "#5c9bff",
}

# =============================================================================================
# Die Runen als Pixel: groß (für den Stein, 9 hoch) und klein (für die Marke im Fach, 7 hoch)
# =============================================================================================

GLYPHS = {
    "thurisaz": ["#...", "#...", "##..", "#.#.", "#..#", "#.#.", "##..", "#...", "#..."],
    "kenaz": ["....", "...#", "..#.", ".#..", "#...", ".#..", "..#.", "...#", "...."],
    "isa": ["#", "#", "#", "#", "#", "#", "#", "#", "#"],
    "ansuz": ["#...", "##..", "#.#.", "##.#", "#.#.", "#..#", "#...", "#...", "#..."],
    "berkano": ["#..", "##.", "#.#", "##.", "#..", "##.", "#.#", "##.", "#.."],
    "uruz": ["#...", "##..", "#.#.", "#..#", "#..#", "#..#", "#..#", "#..#", "#..#"],
    "ehwaz": ["#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#", "#...#", "#...#"],
    "laguz": ["#...", "##..", "#.#.", "#..#", "#...", "#...", "#...", "#...", "#..."],
}

MARKS = {
    "thurisaz": ["#..", "#..", "##.", "#.#", "##.", "#..", "#.."],
    "kenaz": ["...", "..#", ".#.", "#..", ".#.", "..#", "..."],
    "isa": ["#", "#", "#", "#", "#", "#", "#"],
    "ansuz": ["#..", "##.", "#.#", "##.", "#.#", "#..", "#.."],
    "berkano": ["#..", "##.", "#.#", "##.", "#.#", "##.", "#.."],
    "uruz": ["#..", "##.", "#.#", "#.#", "#.#", "#.#", "#.#"],
    "ehwaz": ["#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#"],
    "laguz": ["#...", "##..", "#.#.", "#..#", "#...", "#...", "#..."],
}

# Die großen Runen für das Fenster als Linienzüge (Anteile der Breite 16 und Höhe 20)
STROKES = {
    "thurisaz": [[(0.32, 0.06), (0.32, 0.94)], [(0.32, 0.28), (0.72, 0.5), (0.32, 0.72)]],
    "kenaz": [[(0.7, 0.18), (0.3, 0.5), (0.7, 0.82)]],
    "isa": [[(0.5, 0.06), (0.5, 0.94)]],
    "ansuz": [[(0.32, 0.06), (0.32, 0.94)], [(0.32, 0.08), (0.74, 0.32)], [(0.32, 0.34), (0.74, 0.58)]],
    "berkano": [[(0.3, 0.06), (0.3, 0.94)], [(0.3, 0.06), (0.72, 0.28), (0.3, 0.5), (0.72, 0.72), (0.3, 0.94)]],
    "uruz": [[(0.28, 0.94), (0.28, 0.06), (0.72, 0.38), (0.72, 0.94)]],
    "ehwaz": [[(0.2, 0.94), (0.2, 0.06), (0.5, 0.36), (0.8, 0.06), (0.8, 0.94)]],
    "laguz": [[(0.36, 0.06), (0.36, 0.94)], [(0.36, 0.06), (0.74, 0.38)]],
}

# =============================================================================================
# Runensteine (16 x 16)
# =============================================================================================

STONE = st.ramp("#3f4454", dark=0.15, light=0.6, chroma_dark=1.4, cool=265)
AMETHYST = st.ramp("#9a5cc6", dark=0.3, light=0.93, chroma_light=0.7)


def pebble() -> st.Spr:
    """Ein flacher, polierter Kiesel, von links oben beleuchtet, mit leiser Maserung."""
    mask = st.ellipse(8.0, 8.5, 6.9, 6.1)
    s = st.shaded(mask, "A", cuts=(0.1, 0.42, 0.7, 0.9), low=2, radius=3.4, grain=0.12, seed=4, cell=2.0)
    return st.despeckle(s, ("A",))


def glyph_cells(rows: list[str], cx: float = 8.0, cy: float = 8.4) -> set[tuple[int, int]]:
    w, h = len(rows[0]), len(rows)
    x0 = round(cx - w / 2)
    y0 = round(cy - h / 2)
    return {(x0 + x, y0 + y) for y, row in enumerate(rows) for x, ch in enumerate(row) if ch == "#"}


def stone_image(spr: st.Spr, glow_cells: set[tuple[int, int]], color: str | None, glow_ramp: st.Ramp | None) -> Image.Image:
    ramps = {"A": STONE, "B": AMETHYST}
    if glow_ramp is not None:
        ramps["D"] = glow_ramp
    img = spr.outline(prefer=("A",), override={"D": "A", "B": "A"}).image(ramps)
    if color is None:
        return img
    # der Schein der Rune färbt den Stein ringsum
    px = img.load()
    tint = hexc(color)
    for y in range(16):
        for x in range(16):
            if (x, y) in glow_cells:
                continue
            cell = spr.get(x, y)
            if cell is None or cell[0] != "A":
                continue
            near = sum(1 for dx in (-1, 0, 1) for dy in (-1, 0, 1) if (x + dx, y + dy) in glow_cells)
            far = sum(1 for dx in (-2, -1, 0, 1, 2) for dy in (-2, -1, 0, 1, 2) if (x + dx, y + dy) in glow_cells)
            if near:
                px[x, y] = mix(px[x, y], tint, min(0.5, 0.2 + 0.08 * near))
            elif far:
                px[x, y] = mix(px[x, y], tint, min(0.18, 0.05 + 0.02 * far))
    return img


def rune_stone(name: str) -> Image.Image:
    s = pebble()
    cells = glyph_cells(GLYPHS[name], cy=8.5)
    top = min(cy for _, cy in cells)
    for (x, y) in cells:
        # hell glühend, oben und an Knoten fast weiß, unten etwas satter
        joints = sum(1 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (1, -1), (-1, -1)) if (x + dx, y + dy) in cells)
        s.set(x, y, ("D", 6 if y <= top + 1 or joints >= 3 else 5 if y < top + 6 else 4))
    glow = st.ramp(COLORS[name], dark=0.32, light=0.99, chroma_light=0.55)
    return stone_image(s, cells, COLORS[name], glow)


def blank_stone() -> Image.Image:
    s = pebble()
    # in der Mitte ein eingelegter Amethyst, ringsum eine feine Ritzung
    for (x, y), lvl in {(7, 7): 6, (8, 7): 5, (7, 8): 5, (8, 8): 3}.items():
        s.set(x, y, ("B", lvl))
    for (x, y) in ((6, 6), (9, 6), (6, 9), (9, 9)):
        p = s.get(x, y)
        if p is not None:
            s.set(x, y, ("A", max(2, p[1] - 1)))
    return stone_image(s, set(), None, None)


# =============================================================================================
# Die Runenschmiede (Block, 16 x 16)
# =============================================================================================

SLATE = [hexc(c) for c in ("#17171c", "#23242b", "#2d2e36", "#383944", "#454654", "#525463", "#62647a")]
GOLD = [hexc(c) for c in ("#3c2a0e", "#5e4318", "#8a6526", "#b8892f", "#ddb04a", "#f2d27a", "#fff0b8")]
EMBER = (255, 184, 82)


def _noise(seed: int, x: int, y: int) -> float:
    return st.smooth_noise(seed, x, y, 2.5) * 0.7 + st.noise(seed + 7, x, y) * 0.3


def forge_top() -> Image.Image:
    """Die Platte von oben: polierter Tiefenschiefer im Goldrahmen, in der Mitte die Rille des Runenkreises."""
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            v = 3 + round(_noise(11, x, y) * 0.9)
            px[x, y] = SLATE[max(2, min(4, v))]
    # Goldrahmen um die Platte (Zeilen 2–13 sind die Platte)
    for x in range(16):
        px[x, 2] = GOLD[5] if x < 15 else GOLD[3]
        px[x, 13] = GOLD[2]
    for y in range(2, 14):
        px[0, y] = GOLD[4] if y < 13 else GOLD[2]
        px[15, y] = GOLD[2]
    # die Rille des Kreises (das Leuchten liegt als eigenes Bild darüber)
    for (x, y) in ring_cells():
        px[x, y] = SLATE[1]
    for (x, y) in ring_marks():
        px[x, y] = SLATE[1]
    # die Mitte: eine glatte, etwas hellere Fläche (hier wird gearbeitet)
    for (x, y) in ((7, 7), (8, 7), (7, 8), (8, 8)):
        px[x, y] = SLATE[5]
    return img


RING = [
    "..###..",
    ".#...#.",
    "#.....#",
    "#.....#",
    "#.....#",
    ".#...#.",
    "..###..",
]


def ring_cells() -> set[tuple[int, int]]:
    """Ein feiner Kreis, 7 x 7, in der Mitte der Platte (Zeilen 5–11)."""
    return {(5 + x, 5 + y) for y, row in enumerate(RING) for x, ch in enumerate(row) if ch == "#"}


def ring_marks() -> set[tuple[int, int]]:
    """Vier helle Kerben auf dem Kreis (oben, unten, links, rechts)."""
    return {(8, 5), (8, 11), (5, 8), (11, 8)}


def forge_top_glow() -> Image.Image:
    """Der Runenkreis glimmt warm wie Glut, die vier Kerben heller."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for (x, y) in ring_cells():
        # oben links etwas heller, unten rechts tiefer glimmend
        k = 0.5 + 0.5 * max(0.0, min(1.0, 0.5 - ((x - 8) + (y - 8)) / 8.0))
        px[x, y] = (round(196 + 40 * k), round(92 + 50 * k), round(34 + 20 * k), 255)
    for (x, y) in ring_marks():
        px[x, y] = (255, 204, 120, 255)
    return img


def forge_side() -> Image.Image:
    """Die Seiten in Bändern: Zeilen 2–6 die Platte (Goldkante oben, Nieten), 7–12 der Hals aus Fliesen, 13–15 der Sockel."""
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            v = 3 + round(_noise(23, x, y) * 0.9)
            px[x, y] = SLATE[max(2, min(4, v))]
    # die Platte
    for x in range(16):
        px[x, 0] = SLATE[3]
        px[x, 1] = SLATE[3]
        px[x, 2] = GOLD[5] if x % 5 else GOLD[6]
        px[x, 3] = SLATE[5]
        px[x, 6] = SLATE[1]
    for x in (1, 14):
        px[x, 4] = GOLD[4]
        px[x + 1, 5] = GOLD[1] if x + 1 < 16 else px[x + 1, 5]
    # der Hals: Fliesen (Fugen dunkel), oben im Schatten der Platte
    for y in range(7, 13):
        for x in range(16):
            v = 3 + round(_noise(37, x, y) * 0.8)
            px[x, y] = SLATE[max(2, min(4, v))]
        if y == 7:
            for x in range(16):
                px[x, y] = SLATE[1]
    for x in range(16):
        px[x, 10] = SLATE[1] if x % 4 != 2 else SLATE[2]
    for y in (8, 9):
        px[3, y] = SLATE[1]
        px[11, y] = SLATE[1]
    for y in (11, 12):
        px[7, y] = SLATE[1]
        px[15, y] = SLATE[1]
    # der Sockel: Goldkante oben, darunter polierter Stein
    for x in range(16):
        px[x, 13] = GOLD[4] if x % 6 else GOLD[5]
        px[x, 14] = SLATE[4]
        px[x, 15] = SLATE[2]
    return img


def forge_side_glow() -> Image.Image:
    """Am Hals je Seite eine leuchtende Raute (Ingwaz) mit einem Punkt in der Mitte."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    diamond = {(8, 8), (7, 9), (9, 9), (6, 10), (10, 10), (7, 11), (9, 11), (8, 12)}
    for (x, y) in diamond:
        px[x, y] = (255, 196, 110, 255)
    px[8, 10] = (255, 238, 196, 255)
    return img


# =============================================================================================
# Das Fenster (256 x 256: links oben 176 x 166, rechts und darunter die Teile)
# =============================================================================================

PANEL = hexc("#25262d")
PANEL_DARK = hexc("#1b1c22")
PANEL_LIGHT = hexc("#30313a")
SLOT_IN = hexc("#121217")
SLOT_DARK = hexc("#09090c")
SLOT_LIGHT = hexc("#3c3d48")
TEXT_GOLD = hexc("#e9c878")


def _rect(px, x0: int, y0: int, x1: int, y1: int, color) -> None:
    for y in range(y0, y1):
        for x in range(x0, x1):
            px[x, y] = color


def _slot(px, x: int, y: int, size: int = 18, gold: bool = False) -> None:
    """Ein Fach (x, y: die linke obere Ecke des Rahmens): dunkel eingelassen, oben links Schatten, unten rechts Licht."""
    _rect(px, x, y, x + size, y + size, SLOT_IN)
    for i in range(size):
        px[x + i, y] = SLOT_DARK
        px[x, y + i] = SLOT_DARK
        px[x + i, y + size - 1] = SLOT_LIGHT
        px[x + size - 1, y + i] = SLOT_LIGHT
    px[x + size - 1, y] = PANEL_LIGHT
    px[x, y + size - 1] = PANEL_LIGHT
    if gold:
        for i in range(-1, size + 1):
            for (gx, gy) in ((x + i, y - 1), (x + i, y + size), (x - 1, y + i), (x + size, y + i)):
                top_left = gy == y - 1 or gx == x - 1
                px[gx, gy] = GOLD[4] if top_left else GOLD[2]


def _bevel(px, x0: int, y0: int, x1: int, y1: int, inset: bool) -> None:
    """Ein Kasten mit Kante (eingelassen: oben links dunkel, unten rechts hell)."""
    hi, lo = (SLOT_LIGHT, SLOT_DARK) if not inset else (SLOT_DARK, SLOT_LIGHT)
    for x in range(x0, x1):
        px[x, y0] = hi
        px[x, y1 - 1] = lo
    for y in range(y0, y1):
        px[x0, y] = hi
        px[x1 - 1, y] = lo


def gui() -> Image.Image:
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()
    W, H = 176, 166
    # der Grund: Tiefenschiefer mit leiser Maserung
    for y in range(H):
        for x in range(W):
            n = _noise(5, x // 2, y // 2) * 0.55 + st.noise(9, x, y) * 0.15
            px[x, y] = mix(PANEL, PANEL_LIGHT if n > 0 else PANEL_DARK, min(1.0, abs(n) * 0.9))
    # Rand: außen fast schwarz, dann Gold (oben links hell, unten rechts dunkel), innen ein dunkler Strich
    for x in range(W):
        px[x, 0] = SLOT_DARK
        px[x, H - 1] = SLOT_DARK
    for y in range(H):
        px[0, y] = SLOT_DARK
        px[W - 1, y] = SLOT_DARK
    for x in range(1, W - 1):
        px[x, 1] = GOLD[5]
        px[x, 2] = GOLD[3]
        px[x, H - 3] = GOLD[2]
        px[x, H - 2] = GOLD[1]
    for y in range(1, H - 1):
        px[1, y] = GOLD[5] if y < H - 2 else GOLD[1]
        px[2, y] = GOLD[3] if 1 < y < H - 2 else px[2, y]
        px[W - 3, y] = GOLD[2] if y > 1 else px[W - 3, y]
        px[W - 2, y] = GOLD[1] if y > 1 else GOLD[3]
    for x in range(3, W - 3):
        px[x, 3] = PANEL_DARK
    for y in range(3, H - 3):
        px[3, y] = PANEL_DARK
    # Nieten in den Ecken
    for (cx, cy) in ((5, 5), (W - 6, 5), (5, H - 6), (W - 6, H - 6)):
        px[cx, cy] = GOLD[5]
        px[cx + 1, cy] = GOLD[3]
        px[cx, cy + 1] = GOLD[3]
        px[cx + 1, cy + 1] = GOLD[1]
    # die Tafel oben (8,15)–(168,42): eingelassen, mit feinem Goldstrich, links die Fassung für die große Rune
    _rect(px, 8, 15, 168, 42, hexc("#16161b"))
    _bevel(px, 8, 15, 168, 42, inset=True)
    for x in range(10, 166):
        px[x, 17] = mix(GOLD[2], hexc("#16161b"), 0.35)
        px[x, 40] = mix(GOLD[1], hexc("#16161b"), 0.35)
    for y in range(17, 41):
        px[10, y] = mix(GOLD[2], hexc("#16161b"), 0.35)
        px[165, y] = mix(GOLD[1], hexc("#16161b"), 0.35)
    for y in range(15, 42):
        for x in range(9, 34):
            d = math.hypot(x + 0.5 - 21.0, y + 0.5 - 28.5)
            if d <= 10.5:
                px[x, y] = mix(hexc("#0d0d11"), hexc("#16161b"), max(0.0, (d - 6.0) / 4.5))
            if 10.5 < d <= 11.5:
                px[x, y] = GOLD[3] if (x - 21) + (y - 28.5) < 0 else GOLD[1]
    # die Fächer: Stück, Runenstein, Ergebnis (Zeile 44, Rahmen eins darüber)
    _slot(px, 26, 43)
    _slot(px, 75, 43, gold=True)
    _slot(px, 133, 43, gold=True)
    # das Plus zwischen Stück und Stein
    for i in range(-3, 4):
        px[58 + i, 52] = GOLD[2]
        px[58, 52 + i] = GOLD[2]
    px[58, 52] = GOLD[4]
    # der Pfeil (eingraviert, dunkel) – leuchtend liegt er rechts im Bild
    for (x, y) in arrow_cells():
        px[101 + x, 44 + y] = hexc("#101014")
    for (x, y) in arrow_cells():
        if (x + 1, y + 1) not in arrow_cells() and 101 + x + 1 < W:
            px[101 + x + 1, 44 + y + 1] = PANEL_LIGHT
    # die Fächer des Inventars
    for r in range(3):
        for c in range(9):
            _slot(px, 7 + c * 18, 83 + r * 18)
    for c in range(9):
        _slot(px, 7 + c * 18, 141)

    # ---- die Teile rechts: leuchtender Pfeil (176,0), rotes Kreuz (176,17), Schein (200,0)
    for (x, y) in arrow_cells():
        edge = any((x + dx, y + dy) not in arrow_cells() for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        px[176 + x, y] = (255, 255, 255, 255) if not edge else (225, 225, 225, 255)
    cross = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(cross)
    d.line([(10, 10), (54, 54)], fill=(40, 6, 6, 255), width=16)
    d.line([(54, 10), (10, 54)], fill=(40, 6, 6, 255), width=16)
    d.line([(12, 12), (52, 52)], fill=(230, 64, 52, 255), width=9)
    d.line([(52, 12), (12, 52)], fill=(230, 64, 52, 255), width=9)
    img.alpha_composite(cross.resize((16, 16), Image.LANCZOS), (176, 17))
    halo = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    hp = halo.load()
    for y in range(32):
        for x in range(32):
            dd = math.hypot(x + 0.5 - 16, y + 0.5 - 16) / 16.0
            a = max(0.0, 1.0 - dd) ** 2
            hp[x, y] = (255, 255, 255, round(255 * a))
    img.alpha_composite(halo, (200, 0))

    # ---- darunter: die großen Runen (weiß, je 16 x 20) und die kleinen Marken (gefärbt, je 7 x 9)
    for i, name in enumerate(RUNES):
        img.alpha_composite(big_glyph(name), (i * 16, 166))
        img.alpha_composite(mark(name), (128 + i * 8, 166))
    return img


def arrow_cells() -> set[tuple[int, int]]:
    """Ein breiter Pfeil nach rechts, 24 x 17."""
    out = set()
    for y in range(17):
        for x in range(24):
            if 5 <= y <= 11 and x <= 13:
                out.add((x, y))
            elif x >= 13 and abs(y - 8) <= (23 - x) * 0.8:
                out.add((x, y))
    return out


def big_glyph(name: str) -> Image.Image:
    k = 8
    w, h = 16, 20
    big = Image.new("L", (w * k, h * k), 0)
    d = ImageDraw.Draw(big)
    for stroke in STROKES[name]:
        pts = [(x * w * k, y * h * k) for x, y in stroke]
        d.line(pts, fill=255, width=int(2.3 * k), joint="curve")
        for p in pts:
            r = 1.15 * k
            d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=255)
    small = big.resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (w, h), (255, 255, 255, 0))
    out.putalpha(small)
    return out


def mark(name: str) -> Image.Image:
    """Die kleine Rune für die Ecke eines Fachs: gefärbt, mit dunklem Rand rundum (7 x 9)."""
    rows = MARKS[name]
    w, h = len(rows[0]), len(rows)
    ox = (5 - w) // 2 + 1
    cells = {(ox + x, 1 + y) for y, row in enumerate(rows) for x, ch in enumerate(row) if ch == "#"}
    img = Image.new("RGBA", (7, 9), (0, 0, 0, 0))
    px = img.load()
    color = hexc(COLORS[name])
    bright = mix(color, (255, 255, 255, 255), 0.35)
    for (x, y) in cells:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                nx, ny = x + dx, y + dy
                if 0 <= nx < 7 and 0 <= ny < 9 and (nx, ny) not in cells:
                    px[nx, ny] = (16, 14, 20, 230)
    for (x, y) in cells:
        px[x, y] = bright if y <= 2 else color
    return img


# =============================================================================================

def build(put: Callable[[str, Image.Image], None]) -> None:
    for name in RUNES:
        put(f"item/{name}_rune_stone", rune_stone(name))
    put("item/blank_rune_stone", blank_stone())
    put("block/rune_forge_top", forge_top())
    put("block/rune_forge_top_glow", forge_top_glow())
    put("block/rune_forge_side", forge_side())
    put("block/rune_forge_side_glow", forge_side_glow())
    put("gui/rune_forge", gui())


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    target = sys.argv[1] if len(sys.argv) > 1 else "rune_preview.png"
    st.preview({k: v for k, v in images.items() if v.size == (16, 16)}, target, zoom=10, cols=7)
    gui_path = Path(target).with_name(Path(target).stem + "_gui.png")
    images["gui/rune_forge"].resize((512, 512), Image.NEAREST).save(gui_path)
    print(target, gui_path)
