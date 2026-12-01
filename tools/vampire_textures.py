#!/usr/bin/env python3
"""
Texturen des Vampir-Modus (2.0): der Sarg (schwarzes Holz, Goldkante, roter Samt, Seidenkissen, Silbergriffe, Rubin),
die Blutphiole und das Spawn-Ei des Vampirs (aus tools/items_eggs.py). Das Modell des Vampirs selbst entsteht in
tools/entitygen/models/vampire.py.

Aufruf (aus dem Projektordner):  python3 tools/vampire_textures.py [vorschau.png]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import items_eggs  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures"


def hexc(s: str, a: int = 255) -> tuple[int, int, int, int]:
    s = s.lstrip("#")
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a


def lerp(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(4))


def ramp(colors: list[str], v: float):
    """Farbe aus einer Reihe (v 0..1, weich dazwischen)."""
    cs = [hexc(c) for c in colors]
    v = min(1.0, max(0.0, v)) * (len(cs) - 1)
    i = min(int(v), len(cs) - 2)
    return lerp(cs[i], cs[i + 1], v - i)


def noise(seed: int):
    rnd = random.Random(seed)
    grid = [[rnd.random() for _ in range(17)] for _ in range(17)]

    def f(x: float, y: float) -> float:
        x %= 16
        y %= 16
        x0, y0 = int(x), int(y)
        fx, fy = x - x0, y - y0
        a = grid[y0][x0] * (1 - fx) + grid[y0][(x0 + 1) % 16] * fx
        b = grid[(y0 + 1) % 16][x0] * (1 - fx) + grid[(y0 + 1) % 16][(x0 + 1) % 16] * fx
        return a * (1 - fy) + b * fy
    return f


# ----------------------------------------------------------------------------------------------- Sarg

WOOD = ["#0d0709", "#1a0f12", "#28171b", "#372025", "#4a2b30", "#5e3a3c"]
GOLD = ["#3a2408", "#6a4814", "#a07a2a", "#d4ae52", "#f4dc8a", "#fff4c8"]


def coffin_wood() -> Image.Image:
    """Seitenwände: schwarz lackiertes Holz, waagrechte Maserung; oben unter der Kante ein Schatten, unten der Sockel."""
    img = Image.new("RGBA", (16, 16))
    n = noise(3)
    rnd = random.Random(5)
    streaks = {y: rnd.random() for y in range(16)}
    for y in range(16):
        for x in range(16):
            grain = (n(x * 0.35, y * 2.2) - 0.5) * 0.35 + (streaks[y] - 0.5) * 0.18
            v = 0.42 + grain
            if (x * 7 + y * 13) % 29 == 0:
                v += 0.18                                   # Glanzpunkte des Lacks
            if y == 5:
                v = 0.68 + grain * 0.4                      # Lichtkante direkt unter dem Rand
            elif y == 6:
                v = 0.18 + grain * 0.3                      # Schattenfuge
            elif y == 12:
                v += 0.12                                   # Zierleiste über dem Sockel
            elif y == 13:
                v = 0.2
            elif y >= 14:
                v = 0.3 + grain * 0.5                       # Sockel
            img.putpixel((x, y), ramp(WOOD, v))
    return img


def coffin_lid() -> Image.Image:
    """Deckel: dieselbe Lackierung, die Maserung läuft der Länge nach (in der Textur senkrecht)."""
    img = Image.new("RGBA", (16, 16))
    n = noise(7)
    rnd = random.Random(9)
    streaks = {x: rnd.random() for x in range(16)}
    for y in range(16):
        for x in range(16):
            grain = (n(x * 2.2, y * 0.35) - 0.5) * 0.35 + (streaks[x] - 0.5) * 0.16
            v = 0.46 + grain
            if (x * 11 + y * 5) % 31 == 0:
                v += 0.2
            img.putpixel((x, y), ramp(WOOD, v))
    return img


def coffin_rim() -> Image.Image:
    """Die Goldkante obenauf (und an den Seiten des erhabenen Deckelfelds)."""
    img = Image.new("RGBA", (16, 16))
    n = noise(11)
    for y in range(16):
        for x in range(16):
            v = 0.55 + (n(x * 0.8, y * 0.8) - 0.5) * 0.35 + (0.2 if (x + y) % 9 == 0 else 0.0)
            img.putpixel((x, y), ramp(GOLD, v))
    return img


def coffin_velvet() -> Image.Image:
    """Roter Samt, in Rauten gesteppt: dunkle Nähte, Knöpfe an den Kreuzungen, die Polster dazwischen gewölbt."""
    img = Image.new("RGBA", (16, 16))
    col = ["#2a0308", "#4a0610", "#6a0c18", "#8a1422", "#a8222e", "#c83a44"]
    n = noise(13)
    for y in range(16):
        for x in range(16):
            a = (x + y) % 8
            b = (x - y) % 8
            da = min(a, 8 - a)
            db = min(b, 8 - b)
            d = min(da, db)                                  # Abstand zur nächsten Naht
            v = 0.32 + d * 0.14 + (n(x, y) - 0.5) * 0.1
            if d == 0:
                v = 0.18
            if da == 0 and db == 0:
                v = 0.05                                     # Knopf
            if (da, db) in ((1, 1),) and (x + y) % 2 == 0:
                v += 0.04
            img.putpixel((x, y), ramp(col, v))
    return img


def coffin_silk() -> Image.Image:
    """Das Kissen: cremefarbene Seide mit weichen Falten."""
    img = Image.new("RGBA", (16, 16))
    col = ["#8a7c6a", "#bcae96", "#dccfb8", "#efe5d2", "#fbf5e8", "#ffffff"]
    for y in range(16):
        for x in range(16):
            v = 0.62 + math.sin(x * 0.9 + y * 0.35) * 0.12 + math.sin(y * 1.3) * 0.05
            if y in (0, 15) or x in (0, 15):
                v -= 0.15
            img.putpixel((x, y), ramp(col, v))
    return img


def coffin_silver() -> Image.Image:
    img = Image.new("RGBA", (16, 16))
    col = ["#2e3038", "#5a5c66", "#8e909c", "#c0c2cc", "#e8eaf2", "#ffffff"]
    for y in range(16):
        for x in range(16):
            v = 0.55 + math.sin((x + y) * 0.7) * 0.2 + (0.25 if (x * 3 + y) % 11 == 0 else 0.0)
            img.putpixel((x, y), ramp(col, v))
    return img


def coffin_ruby() -> Image.Image:
    """Geschliffener Rubin: Facetten, ein heller Lichtpunkt."""
    img = Image.new("RGBA", (16, 16))
    col = ["#30000a", "#600014", "#9a0c24", "#d0283c", "#ff6070", "#ffd8d8"]
    for y in range(16):
        for x in range(16):
            fx, fy = (x % 8) - 3.5, (y % 8) - 3.5
            facet = 0.5 + (0.18 if fx < 0 else -0.08) + (0.12 if fy < 0 else -0.12)
            if abs(fx) + abs(fy) < 2.5:
                facet += 0.12
            if (x % 8, y % 8) in ((2, 2), (2, 3), (3, 2)):
                facet = 1.0
            img.putpixel((x, y), ramp(col, facet))
    return img


# ----------------------------------------------------------------------------------------------- Blutphiole

VIAL = [
    "................",
    ".......kk.......",
    "......kKKk......",
    "......kkkk......",
    ".....oGGGGo.....",
    "......oNNo......",
    "......oNwo......",
    ".....oNllNo.....",
    "....oNlLLLNo....",
    "...oNwLLLLDNo...",
    "...owLLLLLDDo...",
    "...owLLLLLDDo...",
    "...oNLLLLDDNo...",
    "....oNDDDDNo....",
    ".....oooooo.....",
    "................",
]
VIAL_COLORS = {
    "o": hexc("#2c2230"), "N": hexc("#b8c4d4", 200), "G": hexc("#dfe6f0"), "w": hexc("#ffffff"),
    "l": hexc("#c8303f"), "L": hexc("#940c1e"), "D": hexc("#560612"), "k": hexc("#6a4624"), "K": hexc("#a8804c"),
}


def blood_vial() -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(VIAL):
        for x, ch in enumerate(row):
            if ch in VIAL_COLORS:
                img.putpixel((x, y), VIAL_COLORS[ch])
    return img


# ----------------------------------------------------------------------------------------------- Anzeige des Vampirs

def _art(rows: list[str], colors: dict) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in colors:
                img.putpixel((x, y), colors[ch])
    return img


HUD_COLORS = {
    "o": hexc("#1e0206"), "R": hexc("#c0182a"), "D": hexc("#7c0a16"), "L": hexc("#e8404e"), "w": hexc("#ffb0b0"),
    "e": hexc("#3a1a1e", 170), "E": hexc("#5a2a30", 200),
    "y": hexc("#ffd24a"), "Y": hexc("#fff4b0"), "O": hexc("#ff9a1a"), "q": hexc("#8a4a08"),
    "m": hexc("#dfe6f4"), "M": hexc("#ffffff"), "n": hexc("#8a96b4"), "s": hexc("#4a5470"),
    "b": hexc("#140206"), "B": hexc("#3a0610"), "r": hexc("#8a0e1e"), "f": hexc("#f4ece0"),
}

DROP_FULL = [
    "...o...",
    "..oLo..",
    "..oRo..",
    ".oLRRo.",
    ".owRRo.",
    "oLwRRDo",
    "oRRRRDo",
    "oDRRDDo",
    ".oDDDo.",
    "..ooo..",
]
DROP_EMPTY = [
    "...o...",
    "..oEo..",
    "..oeo..",
    ".oEeeo.",
    ".oeeeo.",
    "oEeeeeo",
    "oeeeeeo",
    "oeeeeeo",
    ".oeeeo.",
    "..ooo..",
]
SUN = [
    "....y....",
    ".y..y..y.",
    "..yOOOy..",
    "..OYYYO..",
    "yyOYYYOyy",
    "..OYYYO..",
    "..yOOOy..",
    ".y..y..y.",
    "....y....",
]
MOON = [
    "...sss...",
    "..smmms..",
    ".smMms...",
    ".smMs..n.",
    ".smMs....",
    ".smMms...",
    "..smmmms.",
    "...ssss..",
    ".........",
]
BAT = [
    "................",
    "................",
    "..b..........b..",
    ".bBb..b..b..bBb.",
    ".bBBb.bbbb.bBBb.",
    ".bBrBbbBBbbBrBb.",
    ".bBrrBBrrBBrrBb.",
    "..bBrrrrrrrrBb..",
    "..bBrBrrrrBrBb..",
    "...bb.bRRb.bb...",
    "......bffb......",
    ".......bb.......",
    "................",
]


def hud_sprites() -> dict[str, Image.Image]:
    return {"drop_full": _art(DROP_FULL, HUD_COLORS), "drop_empty": _art(DROP_EMPTY, HUD_COLORS), "sun": _art(SUN, HUD_COLORS),
            "moon": _art(MOON, HUD_COLORS), "emblem": _art(BAT, HUD_COLORS)}


OUTPUTS = {
    "block/coffin_wood": coffin_wood, "block/coffin_lid": coffin_lid, "block/coffin_rim": coffin_rim,
    "block/coffin_velvet": coffin_velvet, "block/coffin_silk": coffin_silk, "block/coffin_silver": coffin_silver,
    "block/coffin_ruby": coffin_ruby, "item/blood_vial": blood_vial, "item/vampire_spawn_egg": items_eggs.vampire,
}


def main() -> None:
    images = {}
    for key, fn in OUTPUTS.items():
        img = fn()
        out = TEX / f"{key}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        img.save(out)
        images[key] = img
    for name, img in hud_sprites().items():
        out = TEX / "gui/sprites/vampire" / f"{name}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        img.save(out)
        images["gui/" + name] = img.resize((16, 16), Image.NEAREST) if img.size != (16, 16) else img
    if len(sys.argv) > 1:
        zoom = 10
        sheet = Image.new("RGBA", (len(images) * (16 * zoom + 8), 16 * zoom), (40, 40, 48, 255))
        for i, img in enumerate(images.values()):
            sheet.paste(img.resize((16 * zoom, 16 * zoom), Image.NEAREST), (i * (16 * zoom + 8), 0), img.resize((16 * zoom, 16 * zoom), Image.NEAREST))
        sheet.save(sys.argv[1])
    print(f"{len(images)} Texturen geschrieben")


if __name__ == "__main__":
    main()
