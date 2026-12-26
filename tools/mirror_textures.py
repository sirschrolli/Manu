#!/usr/bin/env python3
"""
Texturen der Spiegelwelt (3.2.2), selbst gezeichnet:

- block/ancient_mirror_frame: vergoldetes Holz für den Rahmen des alten Spiegels (jedes Rahmenstück schneidet sich seinen
  Ausschnitt heraus, darum gleichmäßig: warmes Gold mit weichen Wellen, oben links heller, ein paar abgegriffene Stellen).
- block/ancient_mirror_glass_{top,bottom}: die Spiegelfläche, über beide Hälften gemalt (das Glas sitzt im Modell bei x 4–12;
  oben in den Zeilen 3–15, unten in 0–12): silbrig-lavendel, oben heller, zwei schräge Lichtstreifen – und tief im Glas
  ganz schwach eine Gestalt, die wartet.
- block/ancient_mirror_glass_{top,bottom}_cracked: dasselbe mit einem Sprung (Einschlag knapp unter der Mitte, Risse nach allen
  Seiten, ein herausgebrochenes Stück).
- block/return_mirror_glass_{top,bottom}: der Rückspiegel zeigt die Heimat – Himmel mit Sonne und Wolke, grüne Hügel, ein Baum –
  hinter einem leichten Glasschimmer.
- block/mirror_glass: eine Tafel Spiegelglas als voller Block (gefasste Kante, Verlauf, Lichtstreifen).
- item/mirror_shard, item/ancient_mirror, item/return_mirror, item/mirror_image_spawn_egg.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py mirror_textures
Vorschau:                        python3 tools/mirror_textures.py VORSCHAU.png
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

# die Farben des Spiegelschilds: Silber mit einem Hauch Lavendel (dunkel -> hell)
GLASS = st.fixed("#2a2440", "#4a4270", "#7a72a8", "#a8a2d0", "#cfcaf0", "#ebe8ff", "#ffffff")
GOLD = st.ramp("#d2a43a", dark=0.3, light=0.99, cool=30, warm=85, chroma_dark=1.2)
CRACK = st.hexc("#6a6296")
HOLE = st.hexc("#3a3456")

# die Heimat im Rückspiegel
SKY_TOP, SKY_LOW = st.hexc("#7fb6ee"), st.hexc("#d8ecff")
SUN, SUN_GLOW = st.hexc("#fff6c8"), st.hexc("#ffe9a0")
CLOUD = st.hexc("#f6faff")
GRASS_HI, GRASS_LO = st.hexc("#86c35e"), st.hexc("#3d7a2c")
HILL_FAR = st.hexc("#6fa6a0")
TREE, TREE_HI, TRUNK = st.hexc("#2f6a2a"), st.hexc("#4c8d3a"), st.hexc("#5a3c22")

# das Glas im Modell: 8 Pixel breit (x 4–12), oben die Zeilen 3–15 der oberen, unten die Zeilen 0–12 der unteren Textur
GLASS_X = 4
TOP_ROW = 3          # Zeile der oberen Textur, in der das Glas beginnt
HEIGHT = 26          # Zeilen Glas über beide Hälften


def mix(a, b, t: float):
    t = max(0.0, min(1.0, t))
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(4))


def mirror_row(y: int, half: str) -> int:
    """Zeile der Textur -> Zeile im ganzen Spiegel (0 = oben)."""
    return y - TOP_ROW if half == "top" else y + HEIGHT // 2


# =============================================================================
# Das Glas
# =============================================================================

def streak(xm: float, ym: float) -> float:
    """Wie stark das Licht an dieser Stelle über das Glas streift (0 … 1): zwei schräge Streifen, von unten links nach oben rechts."""
    d = xm + ym * 0.42
    if 6.2 <= d <= 7.8:
        return 0.8
    if 5.4 <= d < 6.2 or 7.8 < d <= 8.4:
        return 0.35
    if 10.0 <= d <= 10.7:
        return 0.55
    if 15.6 <= d <= 16.2:
        return 0.3
    return 0.0


def silver(xm: int, ym: int, rnd: random.Random, figure: bool = True):
    """Die Spiegelfläche an der Stelle (xm, ym) des ganzen Spiegels."""
    t = ym / (HEIGHT - 1)
    c = mix(GLASS[5], GLASS[3], 0.12 + 0.62 * t)
    # Tiefe: unter dem oberen Balken und neben dem linken Pfosten ein Hauch Schatten, rechts ein schmaler Glanz
    if ym == 0 or xm == 0:
        c = mix(c, GLASS[2], 0.35)
    elif xm == 7:
        c = mix(c, GLASS[4], 0.4)
    # tief im Glas die wartende Gestalt: Kopf, Schultern, Rumpf – nur ein Schatten
    if figure:
        fx, fy = xm + 0.5 - 4.0, ym + 0.5
        head = (fx / 1.45) ** 2 + ((fy - 9.6) / 1.75) ** 2 <= 1.0
        body = 11.6 <= fy <= 25.5 and abs(fx) <= min(2.6, 1.2 + (fy - 11.6) * 0.9)
        if head or body:
            c = mix(c, GLASS[2], 0.34 if head else 0.27)
    s = streak(xm, ym)
    if s:
        c = mix(c, GLASS[6], s)
    elif rnd.random() < 0.05:
        c = mix(c, GLASS[4], 0.5)
    return c


def crack(img: Image.Image, half: str, seed: int) -> None:
    """Ein Sprung: Einschlag bei (5, 14) im ganzen Spiegel, Risse nach allen Seiten, an ihnen ein heller Bruchrand."""
    rnd = random.Random(seed)
    cx, cy = 5, 14
    lines: set[tuple[int, int]] = set()
    for dx, dy, n in ((1, -1, 6), (-1, -1, 11), (0, -1, 13), (-1, 0, 5), (-1, 1, 9), (1, 1, 7), (0, 1, 10), (1, 0, 3)):
        x, y = cx, cy
        for _ in range(n):
            if rnd.random() < 0.8:
                x += dx
            if rnd.random() < 0.85:
                y += dy
            if dx == 0 and rnd.random() < 0.3:
                x += rnd.choice((-1, 1))
            if dy == 0 and rnd.random() < 0.3:
                y += rnd.choice((-1, 1))
            if 0 <= x < 8 and 0 <= y < HEIGHT:
                lines.add((x, y))
    hole = {(cx, cy), (cx - 1, cy), (cx, cy - 1), (cx - 1, cy + 1)}
    px = img.load()
    for (xm, ym) in lines | hole:
        y = ym + TOP_ROW if half == "top" else ym - HEIGHT // 2
        if 0 <= y < 16:
            px[GLASS_X + xm, y] = HOLE if (xm, ym) in hole else CRACK
    # der helle Bruchrand: rechts unterhalb jedes Risses, wo noch Glas ist
    for (xm, ym) in lines:
        for ex, ey in ((1, 0), (0, 1)):
            q = (xm + ex, ym + ey)
            if q in lines or q in hole or not (0 <= q[0] < 8 and 0 <= q[1] < HEIGHT):
                continue
            y = q[1] + TOP_ROW if half == "top" else q[1] - HEIGHT // 2
            if 0 <= y < 16 and rnd.random() < 0.55:
                px[GLASS_X + q[0], y] = mix(px[GLASS_X + q[0], y], GLASS[6], 0.6)


def mirror_glass(half: str, cracked: bool = False) -> Image.Image:
    rnd = random.Random(31)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        ym = mirror_row(y, half)
        for x in range(16):
            img.putpixel((x, y), silver(x - GLASS_X, ym, rnd))
    if cracked:
        crack(img, half, 9)
    return img


def home(xm: int, ym: int):
    """Die Heimat im Rückspiegel: Himmel, Sonne, eine Wolke, ferne Hügel, grüne Wiese, ein Baum."""
    horizon = 16 + round(1.2 * math.sin(xm * 0.9 + 0.6))
    far = 15 + round(0.8 * math.sin(xm * 1.4 + 2.0))
    if ym < far:
        c = mix(SKY_TOP, SKY_LOW, ym / far)
        d = math.hypot(xm + 0.5 - 5.5, ym + 0.5 - 4.5)
        if d <= 1.25:
            c = SUN
        elif d <= 2.2:
            c = mix(c, SUN_GLOW, 0.45)
        if (ym == 8 and 1 <= xm <= 4) or (ym == 7 and 2 <= xm <= 3):
            c = mix(c, CLOUD, 0.85)
    elif ym < horizon:
        c = HILL_FAR
    else:
        c = mix(GRASS_HI, GRASS_LO, (ym - horizon) / max(1, HEIGHT - 1 - horizon))
    # ein Baum links am Hang: runde Krone, kurzer Stamm
    if (ym == 11 and xm == 2) or (12 <= ym <= 14 and 1 <= xm <= 3) or (ym == 15 and xm == 2):
        c = TREE_HI if (xm + ym <= 14) else TREE
    if xm == 2 and 16 <= ym <= 17:
        c = TRUNK
    return c


def return_glass(half: str) -> Image.Image:
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        ym = mirror_row(y, half)
        for x in range(16):
            xm = x - GLASS_X
            c = home(max(0, min(7, xm)), max(0, min(HEIGHT - 1, ym)))
            s = streak(xm, ym)
            if s:
                c = mix(c, GLASS[6], s * 0.45)
            if xm == 0 or ym == 0:
                c = mix(c, GLASS[1], 0.2)
            img.putpixel((x, y), c)
    return img


# =============================================================================
# Rahmen und Spiegelglas
# =============================================================================

def frame() -> Image.Image:
    """
    Vergoldetes Holz, auf die Vorderseite des Modells abgestimmt: die Pfosten (Spalten 2–3 und 12–13) mit hellem linken und
    dunklerem rechten Rand, die Balken (unten Zeilen 13–14, oben 1–2) oben hell und unten dunkler – wo Pfosten und Balken sich
    kreuzen, sitzt ein Ring. Dazwischen (und auf den Seitenflächen) ruhiges Gold in weichen Wellen.
    """
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = st.smooth_noise(17, x, y, 4.0)
            lvl = 4 if n > 0.45 else 3
            if y in (1, 13):
                lvl = 5
            elif y in (2, 14):
                lvl = 3
            elif x in (2, 12):
                lvl = 5 if n > 0.3 else 4
            elif x in (3, 13):
                lvl = 3
            elif y in (0, 15):
                lvl = 4
            if lvl == 3 and st.noise(5, x, y) < 0.08:
                lvl = 2
            img.putpixel((x, y), GOLD[lvl])
    return img


def glass_block() -> Image.Image:
    """Eine Tafel Spiegelglas: gefasste Kante (oben/links hell, unten/rechts dunkel), innen der Verlauf und zwei Lichtstreifen."""
    rnd = random.Random(3)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = mix(GLASS[5], GLASS[3], 0.1 + 0.7 * y / 15)
            d = x + y * 0.62
            if 7.0 <= d <= 8.8:
                c = mix(c, GLASS[6], 0.75)
            elif 6.2 <= d < 7.0 or 8.8 < d <= 9.4:
                c = mix(c, GLASS[6], 0.3)
            elif 11.6 <= d <= 12.4:
                c = mix(c, GLASS[6], 0.5)
            elif rnd.random() < 0.05:
                c = mix(c, GLASS[4], 0.5)
            if x == 0 or y == 0:
                c = GLASS[4]
            if x == 15 or y == 15:
                c = GLASS[2]
            if (x, y) in ((0, 15), (15, 0)):
                c = GLASS[3]
            img.putpixel((x, y), c)
    return img


# =============================================================================
# Gegenstände
# =============================================================================

def shard() -> st.Spr:
    """Eine Spiegelscherbe: ein spitzes, schräges Dreieck mit gezackter Bruchkante unten, quer ein Lichtstreifen."""
    return st.Spr.art("""
................
................
...........5....
..........55....
.........545....
........5445....
.......54465....
......544663....
.....5446643....
....54466443....
...544664433....
..5446644332....
..446644332.....
...4433.32......
....33...2......
................
""")


def standing_mirror(homeward: bool) -> st.Spr:
    """Der Spiegel im Inventar: goldener Rahmen mit Aufsatz und Füßen, innen das Glas (silbern oder mit der Heimat)."""
    s = st.Spr.art("""
................
.......55.......
......5444......
....55444443....
....5......3....
....4......3....
....4......3....
....4......2....
....4......2....
....4......2....
....4......2....
....4......2....
....4......2....
....43333332....
...443....322...
................
""")
    rnd = random.Random(4)
    for y in range(4, 13):
        for x in range(5, 11):
            xm, ym = (x - 5) * 8 / 6, (y - 4) * 26 / 9
            if homeward:
                hx, hy = round((x - 5) * 7 / 5), round((y - 4) * 25 / 8)
                if hy < 13:
                    px = ("D", 5 if hy < 6 else 4)                                   # Himmel
                    if (x, y) == (8, 5):
                        px = ("E", 6)                                                # die Sonne
                else:
                    px = ("F", 4 if hy < 18 else 3)                                  # Wiese
                if x == 5 and 8 <= y <= 9:
                    px = ("F", 2)                                                    # der Baum
                if streak(xm, ym) >= 0.8:
                    px = (px[0], min(6, px[1] + 1))
            else:
                lvl = 5 if y < 8 else 4
                if x == 5 or y == 4:
                    lvl -= 1
                s_ = streak(xm, ym)
                if s_ >= 0.8:
                    lvl = 6
                elif s_ >= 0.5:
                    lvl = min(6, lvl + 1)
                px = ("B", lvl)
            s.set(x, y, px)
    return s


def build(put: Callable[[str, Image.Image], None]) -> None:
    for half in ("top", "bottom"):
        put(f"block/ancient_mirror_glass_{half}", mirror_glass(half))
        put(f"block/ancient_mirror_glass_{half}_cracked", mirror_glass(half, cracked=True))
        put(f"block/return_mirror_glass_{half}", return_glass(half))
    put("block/ancient_mirror_frame", frame())
    put("block/mirror_glass", glass_block())
    put("item/mirror_shard", shard().outline(light=1, dark=0).image({"A": GLASS}))
    ramps = {"A": GOLD, "B": GLASS, "D": [mix(SKY_TOP, SKY_LOW, i / 6) for i in range(7)],
             "E": [SUN] * 7, "F": st.ramp("#5e9e44", dark=0.3, light=0.85)}
    put("item/ancient_mirror", standing_mirror(False).outline(prefer=("A",)).image(ramps))
    put("item/return_mirror", standing_mirror(True).outline(prefer=("A",)).image(ramps))
    put("item/mirror_image_spawn_egg", mirror_image_egg())


def mirror_image_egg() -> Image.Image:
    """Das Spiegelbild: ein silbernes Ei mit dem Kopf eines Spielers in Spiegelfarben – dunkles Haar, helle Haut, weiße Augen mit
    dunklen Pupillen, darunter das Hemd –, quer darüber der Lichtstreifen eines Spiegels."""
    from items_eggs import Egg, R, REL
    e = Egg()
    e.paint("""
................
................
......hhhh......
....hhhhhhhh....
...hhhhhhhhhh...
...hzzzzzzzzh...
...zzzzzzzzzz...
...z@&zzzz&@z...
...zzzzZZzzzz...
...zzzzhhzzzz...
....zzzzzzzz....
...wwwwwwwwww...
...wwwwwwwwww...
....wwwwwwww....
.....wwwwww.....
""", {**REL, "@": ("G", 0), "&": ("B", -3), "h": ("B", -1)})

    def gleam(x: int, y: int, p):
        d = x + y * 0.8
        if p[0] != "G" and 12.4 <= d <= 13.6:
            return (p[0], st.clamp(p[1] + 2, 1, 6))
        return p
    e.spr.map(gleam)
    return e.image({"A": R("#b2acd8", dark=0.26, light=0.99, cool=285), "B": R("#55487c", dark=0.16, light=0.78, cool=285),
                    "C": R("#e0daf4", dark=0.36, light=0.99, cool=285), "D": R("#7e9ad4", dark=0.24, light=0.95, cool=285),
                    "G": st.fixed(*["#ffffff"] * 7)}, prefer=("A", "B", "C", "D"))


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "mirror_textures.png", zoom=12, cols=6)
