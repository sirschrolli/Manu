#!/usr/bin/env python3
"""
Bilder des Fallentempels (3.3.0), alles selbst gezeichnet:

  * feine Bilder über den Sandsteinflächen des Spiels (textures/block/temple/): der Rand der Fallenplatte (trap_plate), die Risse der
    Bröckelplatte (brittle_tile, beim Knirschen brittle_tile_cracking), die Löcher der Pfeilwand (dart_wall), die runde Klappe der
    Felsenfalle (boulder_trap, leer boulder_trap_empty);
  * Bronze für das Lager des Pendelbeils (bronze), die sechs Symbolsteine (symbol_<zeichen>: Gold in Lapis, ein Rahmen aus Sandstein),
    das Tempeltor (temple_door, 48 x 64: drei mal vier Blöcke, links und rechts gleich) und das goldene Idol (idol_gold, idol_face);
  * das Pendelbeil als Gegenstand (textures/item/pendulum.png);
  * für die Bilder im Spiel (textures/entity/temple/): Stange, Bänder und Sichel des Pendels (pendulum, 32 x 32) und der rollende
    Felsen (rolling_boulder, 64 x 64: Sandstein mit Rissen und zwei gemeißelten Ringen).

Aufruf (aus dem Projektordner):
    python3 tools/temple_textures.py              # schreibt alle Bilder
    python3 tools/temple_textures.py --preview D  # nur eine Vorschau nach D
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"

Color = tuple[int, int, int, int]

# Sandstein (eigene Töne), Lapis, Gold, Rubin, Bronze, Stahl, Eisen
SAND = [(110, 88, 52), (148, 124, 78), (184, 160, 106), (209, 190, 136), (224, 208, 158), (238, 226, 184)]
LAPIS = [(16, 34, 86), (26, 52, 122), (36, 70, 152), (58, 100, 188)]
GOLD = [(98, 62, 10), (160, 108, 22), (214, 160, 44), (240, 196, 72), (255, 228, 128), (255, 247, 200)]
RUBY = [(110, 12, 28), (176, 26, 46), (226, 64, 80), (255, 150, 150)]
BRONZE = [(84, 50, 20), (124, 80, 34), (168, 116, 54), (206, 152, 80), (236, 192, 122)]
STEEL = [(70, 74, 82), (104, 110, 120), (140, 146, 156), (176, 182, 192), (212, 218, 226), (244, 248, 252)]
IRON = [(34, 34, 38), (52, 52, 58), (74, 74, 82), (98, 98, 108)]
TURQUOISE = [(22, 98, 96), (40, 150, 142), (92, 200, 186)]


def rgba(c: tuple[int, int, int], a: int = 255) -> Color:
    return (c[0], c[1], c[2], a)


def mix(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    return (round(a[0] + (b[0] - a[0]) * t), round(a[1] + (b[1] - a[1]) * t), round(a[2] + (b[2] - a[2]) * t))


def hash_noise(seed: int, x: int, y: int) -> float:
    h = (x * 374761393 + y * 668265263 + seed * 982451653) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def smooth(seed: int, x: float, y: float, cell: float) -> float:
    gx, gy = x / cell, y / cell
    x0, y0 = math.floor(gx), math.floor(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = hash_noise(seed, x0, y0)
    b = hash_noise(seed, x0 + 1, y0)
    c = hash_noise(seed, x0, y0 + 1)
    d = hash_noise(seed, x0 + 1, y0 + 1)
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def sandstone(w: int, h: int, seed: int, wrap: bool = False) -> Image.Image:
    """Sandstein: waagrechte Schichten, darin feines Korn und ein paar dunklere Tupfen."""
    img = Image.new("RGBA", (w, h))
    for y in range(h):
        layer = smooth(seed, 0, y, 5.0) * 0.6 + smooth(seed + 7, 0, y, 2.0) * 0.4
        for x in range(w):
            grain = hash_noise(seed + 3, x, y)
            n = layer * 0.55 + smooth(seed + 11, x, y, 4.0) * 0.25 + grain * 0.2
            level = 2 + n * 2.6
            i = int(level)
            t = level - i
            c = mix(SAND[min(i, 5)], SAND[min(i + 1, 5)], t)
            if grain > 0.94:
                c = mix(c, SAND[1], 0.35)
            img.putpixel((x, y), rgba(c))
    return img


def save(img: Image.Image, rel: str) -> None:
    path = TEX / rel
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


# =============================================================================
# Feine Bilder über dem Sandstein
# =============================================================================

def trap_plate() -> Image.Image:
    """Ein feiner, leicht eingesunkener Rand einen Pixel innen – oben und links Schatten, unten und rechts ein heller Saum."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for i in range(1, 15):
        img.putpixel((i, 1), rgba(SAND[1], 120))
        img.putpixel((1, i), rgba(SAND[1], 120))
        img.putpixel((i, 14), rgba(SAND[5], 110))
        img.putpixel((14, i), rgba(SAND[5], 110))
    for x, y in [(1, 1), (14, 14)]:
        img.putpixel((x, y), rgba(SAND[1], 150))
    # in der Mitte ein kaum sichtbares Zeichen: vier Punkte im Quadrat
    for x, y in [(6, 6), (9, 6), (6, 9), (9, 9)]:
        img.putpixel((x, y), rgba(SAND[2], 90))
    return img


def cracks(seed: int, count: int, length: int, alpha: int, wide: bool) -> Image.Image:
    """Risse: von einem Punkt aus ein paar Linien, die sich verästeln (dunkel, an der Lichtkante ein heller Saum)."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    lines: set[tuple[int, int]] = set()
    cx, cy = rnd.randint(5, 10), rnd.randint(5, 10)
    for k in range(count):
        a = k * (2 * math.pi / count) + rnd.uniform(-0.5, 0.5)
        x, y = float(cx), float(cy)
        for _ in range(length + rnd.randint(-1, 2)):
            a += rnd.uniform(-0.55, 0.55)
            x += math.cos(a)
            y += math.sin(a)
            px, py = round(x), round(y)
            if 0 <= px < 16 and 0 <= py < 16:
                lines.add((px, py))
                if wide and rnd.random() < 0.35:
                    lines.add((min(15, px + 1), py))
            if rnd.random() < 0.18:
                b = a + rnd.choice([-1.1, 1.1])
                bx, by = x, y
                for _ in range(rnd.randint(2, 4)):
                    bx += math.cos(b)
                    by += math.sin(b)
                    if 0 <= round(bx) < 16 and 0 <= round(by) < 16:
                        lines.add((round(bx), round(by)))
    for (x, y) in lines:
        img.putpixel((x, y), rgba(SAND[0], alpha))
        if (x + 1, y + 1) not in lines and x + 1 < 16 and y + 1 < 16:
            img.putpixel((x + 1, y + 1), rgba(SAND[5], alpha // 2))
    if wide:
        # ein paar abgeplatzte Stellen
        for _ in range(4):
            x, y = rnd.randint(1, 14), rnd.randint(1, 14)
            img.putpixel((x, y), rgba(SAND[1], 160))
    return img


def dart_wall() -> Image.Image:
    """Zwei dunkle Löcher auf halber Höhe, jedes in einer kleinen eingemeißelten Nische, dazwischen eine feine Rille."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for hx in (4, 11):
        # die Nische: ein Rahmen, oben/links Schatten, unten/rechts Licht
        for x in range(hx - 2, hx + 3):
            img.putpixel((x, 5), rgba(SAND[1], 170))
            img.putpixel((x, 10), rgba(SAND[5], 150))
        for y in range(5, 11):
            img.putpixel((hx - 2, y), rgba(SAND[1], 170))
            img.putpixel((hx + 2, y), rgba(SAND[5], 150))
        for x in range(hx - 1, hx + 2):
            for y in range(6, 10):
                img.putpixel((x, y), rgba(SAND[2], 110))
        # das Loch
        for x, y in [(hx - 1, 7), (hx, 7), (hx - 1, 8), (hx, 8)]:
            img.putpixel((x, y), (30, 20, 10, 255))
        img.putpixel((hx + 1, 7), (58, 42, 22, 230))
        img.putpixel((hx - 1, 9), rgba(SAND[1], 200))
        img.putpixel((hx, 9), rgba(SAND[1], 200))
    for x in range(7, 9):
        img.putpixel((x, 8), rgba(SAND[1], 120))
    return img


def boulder_trap(empty: bool) -> Image.Image:
    """Unterseite der Felsenfalle: eine runde Klappe (eine feine Fuge im Kreis, vier Nieten) – leer ein dunkles rundes Loch."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if empty:
                if d < 6.2:
                    t = d / 6.2
                    img.putpixel((x, y), rgba(mix((16, 11, 6), (58, 40, 22), t * t)))
                elif d < 7.2:
                    img.putpixel((x, y), rgba(SAND[1], 220))
            else:
                if 6.1 <= d < 7.0:
                    img.putpixel((x, y), rgba(SAND[0], 170))
                elif 7.0 <= d < 7.6 and (x + y) % 2 == 0:
                    img.putpixel((x, y), rgba(SAND[5], 90))
    if not empty:
        for x, y in [(7, 3), (12, 7), (8, 12), (3, 8)]:
            img.putpixel((x, y), rgba(BRONZE[3]))
            img.putpixel((x + 1, y), rgba(BRONZE[1]))
        for x, y in [(6, 7), (7, 7), (8, 7), (7, 6), (7, 8)]:
            img.putpixel((x, y), rgba(SAND[1], 110))
    return img


def bronze() -> Image.Image:
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = smooth(5, x, y * 0.5, 3.0) * 0.6 + hash_noise(9, x, y) * 0.4
            level = 2.0 + n * 2.0 - (0.5 if y > 12 else 0) + (0.4 if y < 2 else 0)
            i = max(0, min(3, int(level)))
            img.putpixel((x, y), rgba(mix(BRONZE[i], BRONZE[i + 1], level - int(level))))
    return img


# =============================================================================
# Symbolsteine
# =============================================================================

def disc(cx: float, cy: float, r: float) -> set[tuple[int, int]]:
    return {(x, y) for y in range(16) for x in range(16) if (x - cx) ** 2 + (y - cy) ** 2 <= r * r}


def glyph_mask(name: str) -> set[tuple[int, int]]:
    cx, cy = 7.5, 7.5
    m: set[tuple[int, int]] = set()
    if name == "sun":
        m |= disc(cx, cy, 2.6)
        for k in range(8):
            a = k * math.pi / 4
            for r in (4.0, 4.9):
                m.add((round(cx + math.cos(a) * r), round(cy + math.sin(a) * r)))
    elif name == "moon":
        m |= disc(cx, cy, 4.6) - disc(cx + 2.0, cy - 1.1, 3.9)
    elif name == "star":
        # ein fünfzackiger Stern (die Sonne hat acht Strahlen), Pixel für Pixel
        rows = ["....##....",
                "....##....",
                "...####...",
                "##########",
                ".########.",
                "..######..",
                "..######..",
                ".###..###.",
                ".##....##.",
                "##......##"]
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch == "#":
                    m.add((3 + i, 3 + j))
    elif name == "eye":
        for y in range(16):
            for x in range(16):
                u, v = (x - cx) / 5.2, (y - cy) / 2.6
                if u * u + v * v * (1 + 0.6 * u * u) <= 1.0 and abs(x - cx) <= 5:
                    m.add((x, y))
        for x in range(3, 13):
            m.add((x, 3))
        m |= {(10, 10), (10, 11), (9, 12), (8, 12)}
    elif name == "serpent":
        # ein aufgerichteter Leib in S-Form (unten der Schwanz, oben der Kopf), zwei Pixel dick
        for i in range(0, 80):
            t = i / 79
            y = 12.2 - t * 7.4
            x = cx + math.sin(t * math.pi * 1.6) * 3.2
            thick = 0.9 if t < 0.15 else 1.25
            for (px_, py_) in disc(x, y, thick):
                m.add((px_, py_))
        m |= disc(cx + math.sin(math.pi * 1.6) * 3.2 + 0.6, 4.2, 1.7)
    elif name == "scarab":
        for y in range(16):
            for x in range(16):
                u, v = (x - cx) / 2.9, (y - 8.8) / 3.6
                if u * u + v * v <= 1.0:
                    m.add((x, y))
        m |= disc(cx, 4.4, 1.4)
        # je drei Beine schräg nach außen, vorn zwei Fühler
        for side in (-1, 1):
            for (y0, slope) in ((6, -1), (9, 0), (11, 1)):
                for i in (1, 2):
                    m.add((math.floor(cx + side * (2.6 + i) + 0.5), y0 + slope * (i - 1)))
            m.add((math.floor(cx + side * 1.5 + 0.5), 3))
            m.add((math.floor(cx + side * 2.5 + 0.5), 2))
    return {(x, y) for (x, y) in m if 3 <= x <= 12 and 3 <= y <= 12} if name != "eye" else {(x, y) for (x, y) in m if 2 <= x <= 13 and 2 <= y <= 13}


def polygon(points: list[tuple[float, float]]) -> set[tuple[int, int]]:
    out = set()
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - 0.5, y + 0.5 - 0.5
            inside = False
            j = len(points) - 1
            for i in range(len(points)):
                xi, yi = points[i]
                xj, yj = points[j]
                if (yi > py) != (yj > py) and px < (xj - xi) * (py - yi) / (yj - yi + 1e-9) + xi:
                    inside = not inside
                j = i
            if inside:
                out.add((x, y))
    return out


def symbol(name: str) -> Image.Image:
    img = sandstone(16, 16, 31)
    # der Rahmen: zwei Pixel Sandstein, gemeißelt (innen Schatten oben/links, Licht unten/rechts)
    for i in range(16):
        for j in (0, 15):
            img.putpixel((i, j), rgba(SAND[2] if j == 15 else SAND[4]))
            img.putpixel((j, i), rgba(SAND[2] if j == 15 else SAND[4]))
    for y in range(2, 14):
        for x in range(2, 14):
            n = smooth(17, x, y, 3.0) * 0.6 + hash_noise(23, x, y) * 0.4
            c = mix(LAPIS[1], LAPIS[2], n)
            if x == 2 or y == 2:
                c = mix(LAPIS[0], c, 0.4)
            img.putpixel((x, y), rgba(c))
    for i in range(1, 15):
        img.putpixel((i, 1), rgba(SAND[1]))
        img.putpixel((1, i), rgba(SAND[1]))
        img.putpixel((i, 14), rgba(SAND[5]))
        img.putpixel((14, i), rgba(SAND[5]))
    mask = glyph_mask(name)
    # Gold, oben links im Licht, unten rechts im Schatten, ringsum eine dunkle Kante im Lapis
    for (x, y) in mask:
        lit = ((x - 1, y) not in mask) + ((x, y - 1) not in mask)
        dark = ((x + 1, y) not in mask) + ((x, y + 1) not in mask)
        level = 3 + (1 if lit else 0) - (1 if dark and not lit else 0)
        if lit == 2:
            level = 4
        img.putpixel((x, y), rgba(GOLD[level]))
    for (x, y) in mask:
        for dx, dy in ((1, 0), (0, 1), (1, 1)):
            q = (x + dx, y + dy)
            if q not in mask and 2 <= q[0] <= 13 and 2 <= q[1] <= 13:
                img.putpixel(q, rgba(LAPIS[0]))
    if name == "eye":
        for (x, y) in disc(7.5, 7.5, 1.6):
            img.putpixel((x, y), rgba(LAPIS[0]))
        img.putpixel((7, 7), rgba(TURQUOISE[2]))
    if name == "serpent":
        hx = math.floor(7.5 + math.sin(math.pi * 1.6) * 3.2 + 0.6 + 0.5)
        img.putpixel((hx, 4), rgba(LAPIS[0]))
        img.putpixel((hx - 2, 3), rgba(RUBY[2]))
        img.putpixel((hx - 3, 3), rgba(RUBY[1]))
    if name == "scarab":
        for y in range(6, 13):
            img.putpixel((7, y), rgba(GOLD[1]))
    if name == "sun":
        img.putpixel((7, 7), rgba(RUBY[2]))
        img.putpixel((8, 8), rgba(RUBY[1]))
        img.putpixel((7, 8), rgba(RUBY[1]))
        img.putpixel((8, 7), rgba(RUBY[2]))
    return img


# =============================================================================
# Das Tempeltor (48 x 64, links und rechts gleich)
# =============================================================================

def temple_door() -> Image.Image:
    w, h = 48, 64
    img = sandstone(w, h, 41)
    px = img.load()
    # der Rahmen: zwei Pixel erhaben
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y)
            if edge == 0:
                px[x, y] = rgba(SAND[1])
            elif edge == 1:
                px[x, y] = rgba(SAND[4] if (x < w // 2 and y < h // 2) or y < 2 else SAND[3])
            elif edge == 2:
                px[x, y] = rgba(SAND[2])
    # oben und unten ein Fries aus Lapis und Orange
    for (y0, y1) in ((4, 8), (56, 60)):
        for y in range(y0, y1):
            for x in range(4, w - 4):
                k = (min(x, w - 1 - x) // 3) % 2
                c = LAPIS[2] if k == 0 else (214, 112, 40)
                if y == y0 or y == y1 - 1:
                    c = GOLD[2]
                px[x, y] = rgba(c)
    # die goldene Sonne mit Strahlen (oben in der Mitte)
    cx, cy = 23.5, 22.0
    for y in range(10, 36):
        for x in range(8, 40):
            d = math.hypot(x - cx, y - cy)
            a = math.atan2(y - cy, x - cx)
            ray = abs(math.sin(a * 6)) > 0.72 and 8.5 < d < 12.5
            if d <= 7.6:
                t = max(0.0, min(1.0, (d - 1) / 6.6))
                c = mix(GOLD[4], GOLD[2], t)
                if d > 6.6:
                    c = GOLD[1]
                if (x - cx) + (y - cy) < -5.5 and d > 5:
                    c = GOLD[5]
                px[x, y] = rgba(c)
            elif ray:
                px[x, y] = rgba(GOLD[3] if d < 11 else GOLD[2])
            elif 7.6 < d <= 8.5:
                px[x, y] = rgba(SAND[1])
    # in der Sonne ein Auge aus Lapis
    for x in range(20, 28):
        px[x, 22] = rgba(GOLD[1])
    for (x, y) in [(22, 21), (23, 21), (24, 21), (25, 21), (21, 22), (26, 22), (22, 23), (23, 23), (24, 23), (25, 23)]:
        px[x, y] = rgba(LAPIS[1])
    px[23, 22] = rgba(LAPIS[0])
    px[24, 22] = rgba(LAPIS[0])
    # darunter zwei Felder mit eingemeißelten Zeichen (gespiegelt)
    marks = [(0, 0), (2, 1), (1, 3), (3, 0), (0, 2), (2, 3)]
    for side in (0, 1):
        x0 = 6 if side == 0 else 27
        for y in range(38, 54):
            for x in range(x0, x0 + 15):
                if y in (38, 53) or x in (x0, x0 + 14):
                    px[x, y] = rgba(SAND[1])
        for row in range(3):
            for col in range(3):
                gx = x0 + 2 + col * 4
                gy = 40 + row * 5
                kind = marks[(row * 3 + col) % len(marks)]
                for dy in range(3):
                    for dx in range(3):
                        on = (dx, dy) in ((kind[0] % 3, 0), (1, 1), (kind[1] % 3, 2), (0, 1), (2, 1))
                        if on:
                            x = gx + dx if side == 0 else (w - 1) - (gx - 27 + 6 + dx)
                            if 0 <= x < w:
                                px[x, gy + dy] = rgba(SAND[1])
                                if gy + dy + 1 < h:
                                    px[x, gy + dy + 1] = rgba(SAND[5]) if px[x, gy + dy + 1][:3] != SAND[1] else px[x, gy + dy + 1]
    # Spiegeln: die rechte Hälfte ist die linke (das Tor sieht von beiden Seiten gleich aus)
    for y in range(h):
        for x in range(w // 2):
            px[w - 1 - x, y] = px[x, y]
    return img


# =============================================================================
# Das goldene Idol
# =============================================================================

def idol_gold() -> Image.Image:
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = smooth(61, x, y, 3.0) * 0.5 + hash_noise(67, x, y) * 0.3 + (1 - y / 15) * 0.2
            level = 2 + n * 2.4
            i = max(0, min(4, int(level)))
            img.putpixel((x, y), rgba(mix(GOLD[i], GOLD[i + 1], level - int(level))))
    return img


def idol_face() -> Image.Image:
    """Lage wie im Modell: das Gesicht bei u 5,5–10,5 und v 2,5–6, die Brust bei u 5–11 und v 6–10, der Rock bei v 10–14."""
    img = idol_gold()
    px = img.load()
    # Kopfputz-Rand und Gesicht
    for x in range(5, 11):
        px[x, 2] = rgba(GOLD[1])
    px[6, 4] = rgba(LAPIS[2])
    px[9, 4] = rgba(LAPIS[2])
    px[6, 3] = rgba(GOLD[1])
    px[9, 3] = rgba(GOLD[1])
    px[7, 4] = rgba(GOLD[3])
    px[8, 4] = rgba(GOLD[3])
    px[7, 5] = rgba(GOLD[1])
    px[8, 5] = rgba(GOLD[1])
    # der Kragen und der Rubin
    for x in range(5, 11):
        px[x, 6] = rgba(GOLD[1])
        px[x, 7] = rgba(LAPIS[1]) if x % 2 == 0 else rgba(GOLD[4])
    for (x, y), c in {(7, 8): RUBY[2], (8, 8): RUBY[1], (7, 9): RUBY[1], (8, 9): RUBY[0]}.items():
        px[x, y] = rgba(c)
    px[7, 8] = rgba(RUBY[3])
    # der Gürtel und die Falten des Rocks
    for x in range(5, 11):
        px[x, 10] = rgba(GOLD[1])
    for y in range(11, 14):
        px[7, y] = rgba(GOLD[2])
        px[9, y] = rgba(GOLD[2])
    return img


# =============================================================================
# Pendelbeil (Gegenstand) und die Bilder für das Spiel
# =============================================================================

def pendulum_item() -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    # das Lager oben
    for x in range(5, 11):
        px[x, 0] = rgba(BRONZE[3])
        px[x, 1] = rgba(BRONZE[1])
    # die Stange
    for y in range(2, 10):
        px[7, y] = rgba(IRON[3])
        px[8, y] = rgba(IRON[1])
    for y in (4, 7):
        px[7, y] = rgba(BRONZE[3])
        px[8, y] = rgba(BRONZE[2])
    # die Sichel: unten gewölbt, oben leicht hohl, an den Spitzen schmal
    for x in range(1, 15):
        u = (x - 7.5) / 6.5
        bottom = 14 - round(3.2 * u * u)
        top = bottom - max(1, round(3.4 * (1 - abs(u) ** 1.6)))
        for y in range(top, bottom + 1):
            if 0 <= y < 16:
                level = 2 + (y - top) / max(1, bottom - top) * 2
                px[x, y] = rgba(STEEL[min(4, int(level))])
        if 0 <= bottom < 16:
            px[x, bottom] = rgba(STEEL[5])
        if 0 <= top - 1 < 16 and top - 1 > 9:
            px[x, top - 1] = rgba(STEEL[0])
    for x in (7, 8):
        px[x, 10] = rgba(BRONZE[3])
    return img


def pendulum_entity() -> Image.Image:
    """32 x 32: Stange (0,0)–(4,16), Band (4,0)–(8,4), Lager und Kragen (4,4)–(8,8), Klinge (8,0)–(23,8), Schneide (8,8)–(23,10)."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(4):
            px[x, y] = rgba(IRON[[1, 3, 2, 0][x]])
    for y in range(4):
        for x in range(4, 8):
            px[x, y] = rgba(BRONZE[[3, 2, 2, 1][y]])
    for y in range(4, 8):
        for x in range(4, 8):
            px[x, y] = rgba(BRONZE[[4, 3, 2, 1][y - 4]])
    for x in range(8, 24):
        for y in range(8):
            t = y / 7
            c = mix(STEEL[1], STEEL[3], t)
            if hash_noise(71, x, y) > 0.82:
                c = mix(c, STEEL[0], 0.3)
            if y == 0:
                c = STEEL[0]
            px[x, y] = rgba(c)
        px[x, 8] = rgba(STEEL[4])
        px[x, 9] = rgba(STEEL[5])
    return img


def rolling_boulder() -> Image.Image:
    """64 x 64: Sandstein, grob gekörnt, ein paar lange Risse, Narben – und zwei gemeißelte Ringe, die sich kreuzen."""
    w = 64
    img = sandstone(w, w, 83)
    px = img.load()
    rnd = random.Random(87)
    for y in range(w):
        for x in range(w):
            n = smooth(89, x, y, 6.0)
            c = px[x, y][:3]
            if n < 0.3:
                c = mix(c, SAND[1], 0.35)
            elif n > 0.75:
                c = mix(c, SAND[5], 0.25)
            px[x, y] = rgba(c)
    # Narben: dunkle Mulden mit hellem Rand
    for _ in range(18):
        cx, cy, r = rnd.uniform(4, 60), rnd.uniform(4, 60), rnd.uniform(1.2, 2.6)
        for y in range(int(cy - r - 1), int(cy + r + 2)):
            for x in range(int(cx - r - 1), int(cx + r + 2)):
                if 0 <= x < w and 0 <= y < w:
                    d = math.hypot(x - cx, y - cy)
                    if d < r:
                        px[x, y] = rgba(mix(px[x, y][:3], SAND[1], 0.55))
                    elif d < r + 0.9 and y > cy:
                        px[x, y] = rgba(mix(px[x, y][:3], SAND[5], 0.5))
    # Risse
    for _ in range(7):
        x, y = rnd.uniform(0, w), rnd.uniform(0, w)
        a = rnd.uniform(0, 2 * math.pi)
        for _ in range(rnd.randint(10, 26)):
            a += rnd.uniform(-0.45, 0.45)
            x += math.cos(a)
            y += math.sin(a)
            if 0 <= x < w and 0 <= y < w:
                px[int(x), int(y)] = rgba(SAND[0])
    # zwei gemeißelte Ringe (über die Kugel projiziert: ein waagrechter und ein senkrechter Streifen)
    for k in range(w):
        for d in range(-2, 3):
            for (x, y) in ((k, 32 + d), (32 + d, k)):
                c = px[x, y][:3]
                if abs(d) == 2:
                    px[x, y] = rgba(mix(c, SAND[1] if d < 0 else SAND[5], 0.6))
                else:
                    px[x, y] = rgba(mix(c, SAND[2], 0.55))
    return img


def images() -> dict[str, Image.Image]:
    out = {
        "block/temple/trap_plate.png": trap_plate(),
        "block/temple/brittle_tile.png": cracks(101, 3, 5, 150, False),
        "block/temple/brittle_tile_cracking.png": cracks(101, 5, 7, 230, True),
        "block/temple/dart_wall.png": dart_wall(),
        "block/temple/boulder_trap.png": boulder_trap(False),
        "block/temple/boulder_trap_empty.png": boulder_trap(True),
        "block/temple/bronze.png": bronze(),
        "block/temple/temple_door.png": temple_door(),
        "block/temple/idol_gold.png": idol_gold(),
        "block/temple/idol_face.png": idol_face(),
        "item/pendulum.png": pendulum_item(),
        "entity/temple/pendulum.png": pendulum_entity(),
        "entity/temple/rolling_boulder.png": rolling_boulder(),
    }
    for name in ("sun", "moon", "star", "eye", "serpent", "scarab"):
        out[f"block/temple/symbol_{name}.png"] = symbol(name)
    return out


def preview(directory: Path) -> None:
    directory.mkdir(parents=True, exist_ok=True)
    imgs = images()
    tiles = []
    for name, img in imgs.items():
        zoom = 8 if img.width <= 16 else (4 if img.width <= 48 else 2)
        big = img.resize((img.width * zoom, img.height * zoom), Image.NEAREST)
        bg = Image.new("RGBA", big.size, (222, 205, 150, 255))
        bg.alpha_composite(big)
        tiles.append(bg)
    width = sum(t.width for t in tiles[:8]) + 8 * 4
    rows = [tiles[i:i + 6] for i in range(0, len(tiles), 6)]
    height = sum(max(t.height for t in r) + 4 for r in rows)
    width = max(sum(t.width + 4 for t in r) for r in rows)
    sheet = Image.new("RGBA", (width, height), (40, 40, 40, 255))
    y = 0
    for r in rows:
        x = 0
        for t in r:
            sheet.alpha_composite(t, (x, y))
            x += t.width + 4
        y += max(t.height for t in r) + 4
    sheet.save(directory / "temple_preview.png")
    print(directory / "temple_preview.png")


def main() -> None:
    if len(sys.argv) >= 3 and sys.argv[1] == "--preview":
        preview(Path(sys.argv[2]))
        return
    for rel, img in images().items():
        save(img, rel)
    print(f"{len(images())} Bilder geschrieben")


if __name__ == "__main__":
    main()
