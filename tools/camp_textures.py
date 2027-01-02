#!/usr/bin/env python3
"""
Texturen des Heerlagers (3.0.6), selbst gezeichnet:

- tent_canvas / tent_canvas_inner: die Leinwand der Zeltbahnen außen (cremefarbenes Leinen mit Nähten alle 8 Pixel – sie
  laufen über die Blockgrenze weiter –, unten ein roter Saum) und innen (wärmer und dunkler, vom Licht durchschienen);
- tent_end / tent_end_inner: die dreieckige Rückwand mit der Schnürung in der Mitte (außen/innen), um das Dreieck herum
  durchsichtig;
- tent_door / tent_door_inner: die Eingangswand, in der Mitte offen; die zurückgebundenen Bahnen liegen in Falten, die zur
  Bindestelle laufen, an der Öffnung zeigt sich das Futter;
- tent_trim (roter Stoff für First, Kanten und Bänder), tent_bedroll (Wolldecke mit zwei roten Längsstreifen),
  tent_blanket (die blaue Decke über einem Schläfer, zwei helle Streifen), tent_pennant (der Wimpel, links am Pfosten, rechts
  ein Schwalbenschwanz);
- field_kitchen_pot / field_kitchen_pot_inner: der eiserne Kessel (Rand, genietetes Band, Ruß nach unten) und innen;
- field_kitchen_stew: der Eintopf, belebt (vier Bilder: Blasen steigen auf und platzen);
- item/bandage (eine Rolle Verband, das lose Ende hängt herab) und item/field_stew (Holzschüssel mit Eintopf).

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py camp_textures
Vorschau:                        python3 tools/camp_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402
import items_cuisine as cu  # noqa: E402

RGB = tuple[int, int, int]

CANVAS = (0xE6, 0xDC, 0xC2)
CANVAS_IN = (0xC9, 0xB2, 0x88)
HEM = (0xA8, 0x33, 0x2B)
HEM_DARK = (0x7C, 0x24, 0x1E)
HEM_IN = (0x8E, 0x4E, 0x3C)
CORD = (0x8A, 0x5A, 0x30)
CORD_LIGHT = (0xB0, 0x80, 0x4C)
GOLD = (0xD6, 0xAA, 0x3C)
GOLD_DARK = (0x9C, 0x72, 0x22)

# Maße wie in datagen/CampModels.java: First (innen) und halbe Breite am Boden
RIDGE = 15.5
BASE = 7.1


def px(color: RGB, factor: float = 1.0, jitter: int = 0) -> tuple[int, int, int, int]:
    return tuple(max(0, min(255, round(c * factor) + jitter)) for c in color) + (255,)


def weave(rnd: random.Random, x: int, y: int) -> int:
    """Leinwandbindung: ein feines Schachmuster und etwas Zufall."""
    return (2 if (x + y) % 2 == 0 else -2) + rnd.randint(-3, 3)


# =====================================================================================
# Zeltbahnen
# =====================================================================================

def seam(x: int) -> float:
    """Die Nähte alle 8 Pixel (Spalte 3 und 11): die Naht dunkler, daneben die Stichreihe."""
    if x % 8 == 3:
        return 0.84
    if x % 8 == 4:
        return 0.95
    return 1.0


def canvas(inner: bool) -> Image.Image:
    rnd = random.Random(306 if not inner else 3061)
    base = CANVAS_IN if inner else CANVAS
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if y >= 14:   # der Saum unten (die unterste Reihe steckt im Boden)
                color = (HEM_IN if inner else HEM) if y == 14 else (HEM_IN if inner else HEM_DARK)
                img.putpixel((x, y), px(color, 0.92 if x % 8 == 3 else 1.0, rnd.randint(-4, 4)))
                continue
            f = seam(x)
            if y == 0:
                f *= 0.86   # im Schatten des Firststreifens
            elif y == 13:
                f *= 0.93   # Staub über dem Saum
            if inner:
                f *= 1.0 - 0.012 * abs(y - 7)   # die Mitte der Bahn scheint am hellsten durch
            if not inner and x % 8 == 4 and y % 2 == 1:
                f *= 0.94   # Stiche
            img.putpixel((x, y), px(base, f, weave(rnd, x, y)))
    return img


def triangle(x: int, y: int) -> bool:
    """Liegt das Pixel (Spalte x, Zeile y der Textur, Zeile 0 oben = 16 Pixel hoch) im Giebeldreieck?"""
    yc = 15.5 - y
    if yc > RIDGE + 0.3:
        return False
    half = BASE * (RIDGE - yc) / RIDGE
    return abs(x + 0.5 - 8.0) <= half + 0.6


def end_wall(inner: bool) -> Image.Image:
    """Die Rückwand: das Giebeldreieck, in der Mitte geschnürt (zwei Bahnen, über Kreuz gebunden), unten der Saum."""
    rnd = random.Random(3062 if not inner else 3063)
    base = CANVAS_IN if inner else CANVAS
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            if not triangle(x, y):
                continue
            f = 1.0
            if y >= 14:
                color = HEM_IN if inner else (HEM if y == 14 else HEM_DARK)
                img.putpixel((x, y), px(color, 1.0, rnd.randint(-4, 4)))
                continue
            # zur Spitze hin im Schatten, an den Rändern unter der Bahn
            f *= 0.88 + 0.12 * min(1.0, y / 6.0)
            if not triangle(x - 1, y) or not triangle(x + 1, y):
                f *= 0.86
            if x == 8:
                f *= 0.84   # die Naht in der Mitte (die rechte Bahn liegt über der linken)
            img.putpixel((x, y), px(base, f, weave(rnd, x, y)))
    # die Schnürung: an der Naht in der Mitte alle drei Reihen ein Band aus Kordel
    for y in (4, 7, 10, 13):
        img.putpixel((7, y), px(CORD_LIGHT, 0.85 if inner else 1.0))
        img.putpixel((8, y), px(CORD, 0.85 if inner else 1.0))
    return img


def door_open(x: int, y: int) -> bool:
    """
    Die Öffnung des Eingangs: unten gut sieben Pixel breit, nach oben spitz bis über die halbe Höhe – weit genug, dass man sieht,
    ob drinnen jemand unter der Decke liegt. Die zurückgebundenen Bahnen (im Modell) sitzen an ihren Rändern.
    """
    yc = 15.5 - y
    half = 3.8 * (11.5 - yc) / 11.5
    return abs(x + 0.5 - 8.0) < half


def door_wall(inner: bool) -> Image.Image:
    """
    Die Eingangswand: das Giebeldreieck ohne die Öffnung. Außen liegen die zurückgebundenen Bahnen in Falten, die zur
    Bindestelle (links und rechts auf halber Höhe der Öffnung) laufen; an der Öffnung zeigt sich das dunklere Futter.
    """
    rnd = random.Random(3064 if not inner else 3065)
    base = CANVAS_IN if inner else CANVAS
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    ties = ((4.75, 10.5), (11.25, 10.5))   # (Spalte, Zeile) der Bindestellen – dort sitzen im Modell die Wülste
    for y in range(16):
        for x in range(16):
            if not triangle(x, y) or door_open(x, y):
                continue
            if y >= 14:
                color = HEM_IN if inner else (HEM if y == 14 else HEM_DARK)
                img.putpixel((x, y), px(color, 1.0, rnd.randint(-4, 4)))
                continue
            f = 0.88 + 0.12 * min(1.0, y / 6.0)
            if not triangle(x - 1, y) or not triangle(x + 1, y):
                f *= 0.86
            if not inner:
                # Falten: Streifen, die strahlenförmig von der nächsten Bindestelle ausgehen
                tx, ty = min(ties, key=lambda t: abs(t[0] - x - 0.5))
                dx, dy = x + 0.5 - tx, y + 0.5 - ty
                dist = math.hypot(dx, dy)
                if dist < 7.0:
                    angle = math.atan2(dy, dx)
                    band = math.cos(angle * 5.0)
                    f *= 1.0 + 0.07 * band * (1.0 - dist / 7.0) * 1.6
                # an der Öffnung das Futter (die Bahn ist zurückgeschlagen)
                if door_open(x - 1, y) or door_open(x + 1, y) or (y < 15 and door_open(x, y + 1)):
                    img.putpixel((x, y), px(CANVAS_IN, 0.9, rnd.randint(-3, 3)))
                    continue
            img.putpixel((x, y), px(base, f, weave(rnd, x, y)))
    return img


def trim() -> Image.Image:
    rnd = random.Random(3066)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), px(HEM, 1.0, weave(rnd, x, y)))
    return img


def bedroll() -> Image.Image:
    """Wolldecke: graubraun, zwei rote Streifen der Länge nach (Spalte 5 und 10), die Ränder (3 und 12) eingerollt und dunkler."""
    rnd = random.Random(3067)
    wool = (0x6E, 0x5C, 0x4A)
    stripe = (0x8A, 0x2E, 0x28)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            color = stripe if x in (5, 10) else wool
            f = 1.0
            if x in (3, 12):
                f = 0.8
            elif x in (4, 11):
                f = 0.92
            if y >= 13:
                f *= 0.85   # die Seiten der Rolle
            img.putpixel((x, y), px(color, f, rnd.randint(-6, 6) + (2 if y % 3 == 0 else 0)))
    return img


def blanket() -> Image.Image:
    """
    Die Decke über einem Schläfer (das Zelt ist belegt): blaue Wolle wie die Wämser, zwei helle Streifen der Länge nach (Spalte 5
    und 10 – über den Streifen der Bettrolle), unten an den Seiten dunkler. Hebt sich von Bettrolle und Leinwand ab, auch im
    Laternenlicht durch den Eingang.
    """
    rnd = random.Random(3068)
    wool = (0x52, 0x66, 0x8E)
    stripe = (0xD8, 0xC9, 0xA0)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            color = stripe if x in (5, 10) else wool
            f = 1.0
            if x in (4, 11):
                f = 0.93
            if y >= 12:
                f *= 0.86   # die Seiten der Decke (das Modell nimmt dort die unteren Reihen)
            img.putpixel((x, y), px(color, f, rnd.randint(-6, 6) + (3 if (x + y) % 4 == 0 else 0)))
    return img


def pennant() -> Image.Image:
    """Der Wimpel (7x4 Pixel oben links): links die goldene Kante am Pfosten, rechts ein Schwalbenschwanz."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    red = (0xC0, 0x2E, 0x26)
    rows = ["GRRRRRR", "GRRYRR.", "GRRYRR.", "GRRRRRR"]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "G":
                c = px(GOLD if y < 2 else GOLD_DARK)
            elif ch == "Y":
                c = px(GOLD, 1.05)
            else:
                c = px(red, 1.12 if y == 0 else 0.78 if y == 3 else 1.0)
            img.putpixel((x, y), c)
    return img


# =====================================================================================
# Feldküche
# =====================================================================================

IRON = (0x3C, 0x3D, 0x42)
IRON_IN = (0x2A, 0x2A, 0x2E)


def pot() -> Image.Image:
    """Eiserner Kessel: Zeilen 3–4 der Rand (blank gescheuert), 5–6 ein genietetes Band, darunter nach unten mehr Ruß."""
    rnd = random.Random(3068)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            f = 1.0
            if y in (3, 4):
                f = 1.42 if y == 3 else 1.25
            elif y == 5:
                f = 0.85
            elif y == 6:
                f = 1.12
                if x % 4 == 1:
                    f = 1.6   # Niete
            elif y >= 9:
                f = 1.0 - 0.06 * (y - 8)   # Ruß
            if x % 5 == 2 and 7 <= y <= 12:
                f *= 0.92   # Schmiedespuren
            img.putpixel((x, y), px(IRON, f, rnd.randint(-3, 3)))
    return img


def pot_inner() -> Image.Image:
    """Innen: dunkles Eisen, auf dem Boden (Mitte) angebrannte Kruste."""
    rnd = random.Random(3069)
    crust = (0x3E, 0x30, 0x26)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            inside = 5 <= x <= 10 and 5 <= y <= 10
            if inside and rnd.random() < 0.35:
                img.putpixel((x, y), px(crust, 1.0, rnd.randint(-4, 4)))
            else:
                img.putpixel((x, y), px(IRON_IN, 1.0, rnd.randint(-3, 3)))
    return img


STEW = (0x7A, 0x48, 0x22)
BROTH = (0x96, 0x60, 0x2E)
CARROT = (0xE0, 0x7E, 0x26)
POTATO = (0xD8, 0xC2, 0x88)
MEAT = (0x66, 0x2A, 0x1C)
LEEK = (0x5E, 0x8C, 0x36)
BUBBLE = (0xB8, 0x86, 0x4E)


def stew_frames() -> Image.Image:
    """
    Der Eintopf (sichtbar ist die Mitte, Spalten und Zeilen 4–11), vier Bilder untereinander: Stücke liegen still, zwei Blasen
    steigen versetzt auf, wachsen und platzen.
    """
    rnd = random.Random(3070)
    chunks = {(5, 5): CARROT, (9, 6): POTATO, (6, 9): MEAT, (10, 10): CARROT, (7, 7): LEEK, (5, 10): POTATO, (10, 4): LEEK,
              (8, 11): CARROT, (11, 8): MEAT, (4, 7): CARROT}
    base: list[list[tuple[int, int, int, int]]] = []
    for y in range(16):
        row = []
        for x in range(16):
            n = st.smooth_noise(3071, x, y, 2.5)
            color = BROTH if n > 0.62 else STEW
            row.append(px(color, 1.0, rnd.randint(-4, 4)))
        base.append(row)
    for (x, y), c in chunks.items():
        base[y][x] = px(c)
        if c in (CARROT, POTATO) and x + 1 < 16:
            base[y][x + 1] = px(c, 0.82)
    # Blasen: (Spalte, Zeile, Bild, in dem sie aufsteigt)
    bubbles = [(7, 5, 0), (9, 9, 2)]
    sheet = Image.new("RGBA", (16, 64))
    for frame in range(4):
        for y in range(16):
            for x in range(16):
                sheet.putpixel((x, frame * 16 + y), base[y][x])
        for bx, by, start in bubbles:
            age = (frame - start) % 4
            if age == 0:
                sheet.putpixel((bx, frame * 16 + by), px(BUBBLE))
            elif age == 1:
                for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
                    sheet.putpixel((bx + dx, frame * 16 + by + dy), px(BUBBLE, 1.08))
                sheet.putpixel((bx, frame * 16 + by), px(BROTH, 0.9))
            elif age == 2:
                for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
                    sheet.putpixel((bx + dx, frame * 16 + by + dy), px(BUBBLE, 1.15))
    return sheet


# =====================================================================================
# Gegenstände
# =====================================================================================

BANDAGE_LINEN = st.ramp("#ebe6d8", dark=0.42, light=1.0, cool=250, warm=90, chroma_light=0.3)
TWINE = st.ramp("#9c7444", dark=0.24, light=0.86, cool=30, warm=80)


def bandage() -> st.Spr:
    """Eine Rolle Verband, schräg von vorn: links die Stirnseite mit den Lagen, ein Bindfaden darum, das lose Ende hängt herab."""
    s = st.Spr.art("""
................
................
................
....456666666...
...45566666665..
..4553555555554.
..4532334444443.
..4532234444443.
..4532334444443.
..4553444444433.
...45433333332..
....443222222...
..........3554..
...........3554.
............344.
..............3.
""")
    # der Bindfaden um die Rolle (Slot B)
    for y, l in ((3, 4), (4, 5), (5, 4), (6, 4), (7, 3), (8, 3), (9, 3), (10, 2), (11, 2)):
        s.set(9, y, ("B", l))
    return s


def field_stew() -> st.Spr:
    def fill(s: st.Spr) -> None:
        s.draw("""
................
................
................
................
................
................
................
.....5565565....
..455565556554..
.45565556555654.
""")
        # Möhre, Kartoffel, Fleisch, Lauch; der Stiel eines Holzlöffels ragt heraus
        for x, y in ((5, 8), (10, 9)):
            s.set(x, y, ("B", 5))
        for x, y in ((8, 8), (3, 9)):
            s.set(x, y, ("C", 5))
        for x, y in ((7, 9), (12, 8)):
            s.set(x, y, ("F", 3))
        for x, y in ((6, 7), (11, 9)):
            s.set(x, y, ("E", 4))
        for x, y, l in ((11, 6, 4), (12, 5, 5), (13, 4, 5), (14, 3, 6), (12, 6, 3), (13, 5, 3)):
            s.set(x, y, ("G", l))
    return cu.bowl(fill)


STEW_RAMP = st.ramp("#8a5228", dark=0.2, light=0.86, cool=30, warm=70)
CARROT_RAMP = st.ramp("#e07e26", dark=0.3, light=0.95, cool=40, warm=80)
POTATO_RAMP = st.ramp("#d8c288", dark=0.36, light=0.97, cool=50, warm=90)
MEAT_RAMP = st.ramp("#7a3020", dark=0.2, light=0.8, cool=10, warm=40)
SPOON = st.ramp("#b08a58", dark=0.26, light=0.9)


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/tent_canvas", canvas(False))
    put("block/tent_canvas_inner", canvas(True))
    put("block/tent_end", end_wall(False))
    put("block/tent_end_inner", end_wall(True))
    put("block/tent_door", door_wall(False))
    put("block/tent_door_inner", door_wall(True))
    put("block/tent_trim", trim())
    put("block/tent_bedroll", bedroll())
    put("block/tent_blanket", blanket())
    put("block/tent_pennant", pennant())
    put("block/field_kitchen_pot", pot())
    put("block/field_kitchen_pot_inner", pot_inner())
    put("block/field_kitchen_stew", stew_frames())
    put("item/bandage", bandage().outline(prefer=("A", "B")).image({"A": BANDAGE_LINEN, "B": TWINE}))
    put("item/field_stew", field_stew().outline(prefer=("D", "A")).image(
        {"A": STEW_RAMP, "B": CARROT_RAMP, "C": POTATO_RAMP, "D": cu.BOWL, "E": cu.HERB, "F": MEAT_RAMP, "G": SPOON}))


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img.crop((0, 0, 16, 16))))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "camp_textures.png", zoom=12, cols=7)
