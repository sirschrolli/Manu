#!/usr/bin/env python3
"""
Grafiken des Talentbaums (seit 3.6.2), im dunkelgoldenen Stil des Charakterfensters:

  gui/sprites/hero/tree/node_round_<zustand>   runde Fassung eines Knotens (28 x 28): locked (dunkles Eisen), open (Silber),
                                               full (Gold mit Glanz) – innen ein dunkles Feld für das Bild
  gui/sprites/hero/tree/node_crest_<zustand>   dieselben als achteckiges Wappen für die Meisterschaften (und seit 3.9.0 die Kronen)
  gui/sprites/hero/tree/node_diamond_<zustand> dieselben als Raute für die Knoten der Lage (seit 3.9.0)
  gui/sprites/hero/tree/node_gem_<zustand>     dieselben als Sechseck mit Facetten für die Kleinode (seit 1.0 Beta 4)
  gui/sprites/hero/tree/ring_round|ring_crest|ring_diamond|ring_gem  nur der Ring in Grau (wird in der Farbe des Asts getönt)
  gui/sprites/hero/tree/crown                  die kleine Krone über den Kronen des Baums (15 x 9, seit 3.9.0)
  gui/sprites/hero/tree/jewel                  der kleine Edelstein über den Kleinoden (11 x 9, grau – getönt in der Farbe des Asts)
  gui/sprites/hero/tree/lock                   ein kleines Vorhängeschloss (7 x 9) für verschlossene Knoten
  gui/sprites/hero/tree/rose                   die Windrose in der Mitte (96 x 96): Goldring mit Kerben, vier lange, vier kurze Spitzen
  gui/sprites/hero/tree/hub                    eine Gabelung (34 x 34): Medaillon mit doppeltem Goldring und Nieten

Aufruf:  python3 tools/talent_textures.py [vorschau.png]      Vorschau aller Bilder (achtfach)
         python3 tools/talent_textures.py --install          schreibt die Grafiken in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

Color = tuple[int, int, int, int]
CLEAR: Color = (0, 0, 0, 0)
SIZE = 28


def hexc(value: str, alpha: int = 255) -> Color:
    value = value.lstrip("#")
    return int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16), alpha


def mix(a: Color, b: Color, t: float) -> Color:
    t = max(0.0, min(1.0, t))
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(4))  # type: ignore[return-value]


def ramp3(colors: tuple[Color, Color, Color], t: float) -> Color:
    """Dunkel – Mitte – Hell; t von 0 (Schatten) bis 1 (Licht)."""
    dk, mid, hi = colors
    return mix(dk, mid, t * 2.0) if t < 0.5 else mix(mid, hi, (t - 0.5) * 2.0)


INK = hexc("0B0910")

# Ringe: (Schatten, Mitte, Licht)
IRON = (hexc("1E1A28"), hexc("3E3850"), hexc("6A6380"))
SILVER = (hexc("4A4560"), hexc("A7A2BC"), hexc("F2F0FA"))
GOLD = (hexc("7A5216"), hexc("E2B24A"), hexc("FFF0B0"))
GREY = (hexc("6A6A6A"), hexc("BDBDBD"), hexc("FFFFFF"))

# das Feld innen: oben etwas heller
FIELD_LOCKED = (hexc("0D0B13"), hexc("15121F"))
FIELD_OPEN = (hexc("2A2340"), hexc("15121F"))
FIELD_FULL = (hexc("3A2A1C"), hexc("1A1320"))


# =============================================================================================
# Formen
# =============================================================================================

def round_dist(x: float, y: float) -> float:
    """Abstand von der Mitte (Kreis)."""
    c = (SIZE - 1) / 2
    return math.hypot(x - c, y - c)


def crest_dist(x: float, y: float) -> float:
    """Abstand von der Mitte für ein Achteck (flache Seiten oben, unten, links, rechts)."""
    c = (SIZE - 1) / 2
    dx, dy = abs(x - c), abs(y - c)
    # Achteck: max aus Quadrat und um 45° gedrehtem Quadrat
    return max(dx, dy, (dx + dy) / math.sqrt(2) * 1.0824)


def diamond_dist(x: float, y: float) -> float:
    """Abstand von der Mitte für eine Raute (Spitzen oben, unten, links, rechts) – die Knoten der Lage (seit 3.9.0)."""
    c = (SIZE - 1) / 2
    return abs(x - c) + abs(y - c)


def gem_dist(x: float, y: float) -> float:
    """Abstand von der Mitte für ein Sechseck (Spitzen oben und unten, gerade Seiten links und rechts) – die Kleinode (seit 1.0 Beta 4)."""
    c = (SIZE - 1) / 2
    dx, dy = abs(x - c), abs(y - c)
    return max(dx, dx * 0.5 + dy * 0.8660254) * 1.03


SHAPES = {"round": round_dist, "crest": crest_dist, "diamond": diamond_dist, "gem": gem_dist}


def node(shape: str, state: str, ring_only: bool = False) -> Image.Image:
    """
    Eine Fassung: ganz außen eine dunkle Kante, dann der Ring (von oben links beleuchtet, mit einer Fase), innen das dunkle Feld.
    {@code ring_only}: nur der Ring, grau (zum Tönen). Die Raute bekommt einen breiteren Ring (ihre Seiten liegen schräg).
    """
    img = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    px = img.load()
    dist = SHAPES[shape]
    r_out = SIZE / 2 - 0.5
    r_ink = r_out - (1.2 if shape == "diamond" else 0.9)
    r_in = r_ink - (4.4 if shape == "diamond" else 3.2)
    if ring_only:
        ring, field = GREY, None
    elif state == "locked":
        ring, field = IRON, FIELD_LOCKED
    elif state == "full":
        ring, field = GOLD, FIELD_FULL
    else:
        ring, field = SILVER, FIELD_OPEN
    c = (SIZE - 1) / 2
    for y in range(SIZE):
        for x in range(SIZE):
            d = dist(x, y)
            dx, dy = x - c, y - c
            if d > r_out:
                continue
            if d > r_ink:
                if not ring_only:
                    px[x, y] = INK
                continue
            if d > r_in:
                # der Ring: Licht von oben links, die äußere Hälfte heller als die innere (Fase)
                lit = 0.5 + 0.5 * (-dx - dy) / max(0.5, math.hypot(dx, dy)) * 0.8
                bevel = (d - r_in) / (r_ink - r_in)
                t = lit * 0.75 + bevel * 0.25
                if bevel < 0.3:
                    t = 1.0 - t  # die innere Kante liegt im Gegenlicht
                    t *= 0.7
                px[x, y] = ramp3(ring, t)
                continue
            if ring_only:
                continue
            # die dunkle Rinne zwischen Ring und Feld
            if d > r_in - 1.0:
                px[x, y] = INK
                continue
            top, bottom = field
            px[x, y] = mix(top, bottom, (y - (c - r_in)) / (2 * r_in))
    if not ring_only:
        # Glanzpunkte auf dem Ring
        hx, hy = round(c - (r_in + 1.6) * 0.62), round(c - (r_in + 1.6) * 0.62)
        glint = (255, 255, 255, 255) if state != "locked" else hexc("8A8299")
        px[hx, hy] = glint
        if state == "full":
            px[hx + 1, hy] = mix(glint, GOLD[2], 0.5)
            px[hx, hy + 1] = mix(glint, GOLD[2], 0.5)
            # vier kleine Nieten auf dem goldenen Ring (oben, unten, links, rechts)
            for (nx, ny) in ((c, c - r_in - 1.6), (c, c + r_in + 1.6), (c - r_in - 1.6, c), (c + r_in + 1.6, c)):
                ix, iy = round(nx), round(ny)
                if 0 <= ix < SIZE and 0 <= iy < SIZE:
                    px[ix, iy] = hexc("FFFBE6")
        elif state == "open" and shape == "crest":
            # das Wappen der Meisterschaft: ein Hauch Gold an den Ecken
            for (nx, ny) in ((c - r_in - 1.2, c - r_in - 1.2), (c + r_in + 1.2, c - r_in - 1.2)):
                ix, iy = round(nx + (1 if nx < c else -1)), round(ny + 1)
                if 0 <= ix < SIZE and 0 <= iy < SIZE and px[ix, iy][3] > 0:
                    px[ix, iy] = GOLD[1]
        if shape == "gem" and state != "locked":
            # das Kleinod: an den sechs Ecken des Rings ein heller Facettenschliff
            for k in range(6):
                a = math.pi / 2 + k * math.pi / 3
                ix, iy = round(c + math.cos(a) * (r_in + 1.6)), round(c - math.sin(a) * (r_in + 1.6))
                if 0 <= ix < SIZE and 0 <= iy < SIZE and px[ix, iy][3] > 0:
                    px[ix, iy] = hexc("FFFBE6") if state == "full" else hexc("FFFFFF")
    return img


def rose() -> Image.Image:
    """
    Die Windrose in der Mitte des Baums (96 x 96): ein goldener Ring mit Kerben, vier lange Spitzen nach oben, rechts, unten und links
    (je eine Hälfte im Licht, eine im Schatten – wie auf alten Karten), vier kurze dazwischen; innen frei für das Abzeichen.
    """
    size = 96
    img = Image.new("RGBA", (size, size), CLEAR)
    px = img.load()
    c = (size - 1) / 2

    def spike(phi: float, base: float, length: float, half: float, light: Color, dark: Color, rim: Color) -> None:
        for y in range(size):
            for x in range(size):
                dx, dy = x - c, y - c
                u = dx * math.cos(phi) + dy * math.sin(phi)
                v = -dx * math.sin(phi) + dy * math.cos(phi)
                if u < base or u > length:
                    continue
                w = half * (length - u) / (length - base)
                if abs(v) <= w + 0.6:
                    if abs(v) > w - 0.4:
                        px[x, y] = rim
                    else:
                        px[x, y] = light if v < 0 else dark

    gold_light, gold_dark = hexc("FFE7A0"), hexc("B5832C")
    for k in range(4):
        phi = math.radians(45 + 90 * k)
        spike(phi, 30.0, 41.0, 3.4, mix(gold_light, gold_dark, 0.25), mix(gold_dark, INK, 0.35), INK)
    # der Ring mit Kerben
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - c, y - c)
            a = math.atan2(y - c, x - c)
            if 29.2 <= d <= 33.6:
                lit = 0.5 + 0.5 * math.cos(a + math.radians(135))
                t = (d - 29.2) / 4.4
                band = ramp3(GOLD, 0.35 + 0.45 * lit - 0.15 * abs(t - 0.5))
                px[x, y] = INK if d < 30.0 or d > 32.9 else band
            elif 34.6 <= d <= 36.4 and px[x, y][3] == 0:
                tick = (math.degrees(a) + 7.5) % 15.0
                if 6.6 <= tick <= 8.4:
                    px[x, y] = hexc("C89A3C")
    for k in range(4):
        phi = math.radians(-90 + 90 * k)
        spike(phi, 27.0, 47.0, 5.6, gold_light, gold_dark, INK)
    # ein heller Punkt an jeder langen Spitze
    for k in range(4):
        phi = math.radians(-90 + 90 * k)
        hx, hy = round(c + math.cos(phi) * 42), round(c + math.sin(phi) * 42)
        px[hx, hy] = (255, 255, 255, 255)
    return img


def hub() -> Image.Image:
    """Eine Gabelung (34 x 34): ein Medaillon mit doppeltem Goldring und acht Nieten, innen dunkel für das Bild des Wegs."""
    size = 34
    img = Image.new("RGBA", (size, size), CLEAR)
    px = img.load()
    c = (size - 1) / 2
    for y in range(size):
        for x in range(size):
            dx, dy = x - c, y - c
            d = math.hypot(dx, dy)
            lit = 0.5 + 0.5 * (-dx - dy) / max(0.5, d) * 0.8
            if d > 16.6:
                continue
            if d > 15.8:
                px[x, y] = INK
            elif d > 12.6:
                px[x, y] = ramp3(GOLD, lit * 0.8 + 0.1)
            elif d > 11.8:
                px[x, y] = INK
            elif d > 10.6:
                px[x, y] = ramp3(GOLD, 0.9 - lit * 0.6)
            elif d > 9.8:
                px[x, y] = INK
            else:
                px[x, y] = mix(hexc("2E2448"), hexc("140F1E"), (y - (c - 10)) / 20)
    for k in range(8):
        a = math.radians(22.5 + 45 * k)
        rx, ry = round(c + math.cos(a) * 14.2), round(c + math.sin(a) * 14.2)
        px[rx, ry] = hexc("FFF6D8")
    return img


def crown() -> Image.Image:
    """
    Die kleine Krone über den Kronen des Baums (15 x 10, seit 3.9.0): drei Zacken mit Perlen – die mittlere höher – auf einem Reif mit
    einem Rubin in der Mitte und zwei Saphiren, Gold von oben links beleuchtet, rundum eine dunkle Kante (vor jedem Grund zu lesen).
    """
    w, h = 15, 10
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    mask = [[False] * w for _ in range(h)]
    for y in range(6, 9):
        for x in range(1, 14):
            mask[y][x] = True
    # die Zacken: (Spitze x, Zeile der Spitze) – sie werden nach unten breiter, bis sie im Reif aufgehen
    tips = ((7, 1), (2, 2), (12, 2))
    for tip, top in tips:
        for y in range(top, 6):
            half = (y - top) * 0.8
            for x in range(1, 14):
                if abs(x - tip) <= half:
                    mask[y][x] = True
        mask[top - 1][tip] = True
    for y in range(h):
        for x in range(w):
            if mask[y][x]:
                t = 0.95 - 0.045 * y - 0.32 * x / (w - 1)
                if y == 8:
                    t -= 0.2
                px[x, y] = ramp3(GOLD, t)
            elif any(0 <= x + dx < w and 0 <= y + dy < h and mask[y + dy][x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = INK
    # die Perlen auf den Spitzen, die Steine im Reif, ein Glanz oben links
    for tip, top in tips:
        px[tip, top - 1] = hexc("FFFBE6")
    px[7, 7] = hexc("E0303A")
    px[6, 7] = hexc("8A1520")
    px[8, 7] = hexc("8A1520")
    px[7, 6] = hexc("FF9AA0")
    px[3, 7] = hexc("4A7CE8")
    px[11, 7] = hexc("4A7CE8")
    px[1, 6] = GOLD[2]
    return img


def jewel() -> Image.Image:
    """
    Der kleine Edelstein über den Kleinoden des Baums (11 x 9, seit 1.0 Beta 4): ein Brillant von der Seite – oben die Krone mit der
    Tafel, darunter der Rumpf bis zur Spitze –, in Weiß und Grau geschliffen (das Spiel tönt ihn in der Farbe des Asts), rundum eine
    dunkle Kante.
    """
    w, h = 11, 9
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()

    def inside(x: int, y: int) -> bool:
        cx = 5.0
        if y < 0 or y > 7:
            return False
        if y == 0:
            return 3 <= x <= 7
        if y == 1:
            return 2 <= x <= 8
        if y == 2:
            return 1 <= x <= 9
        # der Rumpf läuft zur Spitze zusammen
        half = 4.0 * (7 - y) / 5.0 + 0.4
        return abs(x - cx) <= half

    for y in range(h):
        for x in range(w):
            if inside(x, y):
                if y <= 1:
                    # die Krone: links das Licht, rechts der Schatten, oben die Tafel
                    t = 1.0 if x <= 4 else 0.82 if x <= 6 else 0.62
                elif y == 2:
                    t = 0.9 if x <= 3 else 0.72 if x <= 7 else 0.5
                else:
                    # der Rumpf: drei Facetten
                    t = 0.78 if x < 4 else 0.6 if x <= 6 else 0.42
                v = round(110 + 145 * t)
                px[x, y] = (v, v, v, 255)
            elif any(0 <= x + dx < w and 0 <= y + dy < h and inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = INK
    # ein Funkeln auf der Tafel
    px[4, 1] = (255, 255, 255, 255)
    px[3, 1] = (240, 240, 240, 255)
    return img


def lock() -> Image.Image:
    """Ein kleines Vorhängeschloss: Bügel aus Eisen, Körper aus dunklem Gold mit Schlüsselloch."""
    img = Image.new("RGBA", (7, 9), CLEAR)
    px = img.load()
    shackle = [".ooo.", "o...o", "o...o"]
    for y, row in enumerate(shackle):
        for x, ch in enumerate(row):
            if ch == "o":
                px[x + 1, y] = hexc("B8B2C8") if y == 0 or x == 0 else hexc("6E6880")
    for y in range(3, 9):
        for x in range(7):
            edge = x in (0, 6) or y in (3, 8)
            if edge:
                px[x, y] = INK
            else:
                t = (x + (y - 3)) / 9
                px[x, y] = mix(hexc("F2C65A"), hexc("8A5E1C"), t)
    px[3, 5] = INK
    px[3, 6] = INK
    return img


# =============================================================================================

def build(put: Callable[[str, Image.Image], None]) -> None:
    for shape in ("round", "crest", "diamond", "gem"):
        for state in ("locked", "open", "full"):
            put(f"gui/sprites/hero/tree/node_{shape}_{state}", node(shape, state))
        put(f"gui/sprites/hero/tree/ring_{shape}", node(shape, "lit", ring_only=True))
    put("gui/sprites/hero/tree/crown", crown())
    put("gui/sprites/hero/tree/jewel", jewel())
    put("gui/sprites/hero/tree/lock", lock())
    put("gui/sprites/hero/tree/rose", rose())
    put("gui/sprites/hero/tree/hub", hub())


def preview(images: dict[str, Image.Image], target: Path) -> None:
    z = 8
    keys = sorted(images)
    sheet = Image.new("RGBA", (len(keys) * (SIZE * z + 12) + 12, SIZE * z + 24), (40, 36, 52, 255))
    for i, key in enumerate(keys):
        img = images[key]
        big = img.resize((img.width * z, img.height * z), Image.NEAREST)
        sheet.alpha_composite(big, (12 + i * (SIZE * z + 12), 12))
    sheet.save(target)


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafiken des Talentbaums geschrieben")
    else:
        out = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("talent_preview.png")
        preview(images, out)
        print("Vorschau:", out)
