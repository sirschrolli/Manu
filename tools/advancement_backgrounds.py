#!/usr/bin/env python3
"""
Hintergründe der eigenen Fortschritts-Reiter (2.0): je eine nahtlose Kachel 16×16, die das Spiel hinter dem Baum wiederholt.

  castle   – Königreiche: dunkle Burgmauer aus Quadern
  scales   – Drachen: dunkelrote Schuppen
  gold     – Heldenweg: nachtblauer Grund mit goldenem Rautenmuster
  stars    – Welten: tiefes Violett mit Sternen
  crimson  – Bezwinger: schwarzrote Steine mit Glutfugen
  moss     – Abenteuer: moosiger Waldboden

Seit 1.0 Beta 19 die acht großen Reiter:

  parchment – Bestiarium: gealtertes Pergament        iron   – Waffenkammer: genietete Eisenplatten
  hide      – Die Jagd: Leder mit einer Naht          tiles  – Küche: Kacheln, jede zweite mit einer Blüte
  map       – Entdecker: Seekarte mit Kurs und Insel  waves  – Angler: Wellenbögen
  planks    – Siedlung: Bretter mit Nägeln            marble – Meilensteine: dunkelgrüner Marmor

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


# ---------------------------------------------------------------------------------------------
# Die acht großen Reiter (1.0 Beta 19)
# ---------------------------------------------------------------------------------------------

def parchment() -> Image.Image:
    """Bestiarium: altes, dunkel gewordenes Pergament – Fasern, Stockflecken, eine blasse Schreiblinie."""
    rnd = random.Random(41)
    img = Image.new("RGB", (N, N))
    base = hexc("#6a5638")
    for y in range(N):
        for x in range(N):
            c = shade(base, 0.92 + rnd.random() * 0.1)
            # Fasern laufen waagrecht: benachbarte Pixel einer Zeile ähneln sich
            if (x * 3 + y * 7) % 11 < 3:
                c = shade(c, 1.07)
            if y % 8 == 6:
                c = mix(c, hexc("#4a3820"), 0.35)
            img.putpixel((x, y), c)
    for (x, y, t) in ((4, 2, 0.45), (5, 2, 0.3), (4, 3, 0.35), (12, 10, 0.45), (13, 10, 0.3), (12, 11, 0.25), (11, 10, 0.2), (8, 14, 0.3)):
        img.putpixel((x, y), mix(img.getpixel((x, y)), hexc("#3a2a16"), t))
    return img


def hide() -> Image.Image:
    """Die Jagd: genarbtes Leder, durch das eine helle Naht läuft."""
    rnd = random.Random(43)
    img = Image.new("RGB", (N, N))
    base = hexc("#4a2e1e")
    for y in range(N):
        for x in range(N):
            c = shade(base, 0.88 + rnd.random() * 0.16)
            if (x * 5 + y * 3) % 7 == 0:
                c = shade(c, 0.86)                   # Narben
            img.putpixel((x, y), c)
    for x in range(N):
        img.putpixel((x, 7), hexc("#28160e"))        # die Kante der beiden Häute
        img.putpixel((x, 8), shade(img.getpixel((x, 8)), 1.22))
    for x in (2, 6, 10, 14):                         # Stiche quer darüber
        for y in (5, 6, 7, 8, 9):
            img.putpixel((x, y), hexc("#a98a5c") if y != 7 else hexc("#c8aa78"))
    return img


def chart() -> Image.Image:
    """Entdecker: eine Seekarte – Gradnetz, eine Küstenlinie, ein gepunkteter Kurs."""
    rnd = random.Random(47)
    img = Image.new("RGB", (N, N))
    sea = hexc("#1e3f48")
    for y in range(N):
        for x in range(N):
            c = shade(sea, 0.94 + rnd.random() * 0.09)
            if x == 0 or y == 0:
                c = mix(c, hexc("#5a8a86"), 0.38)    # Gradnetz
            img.putpixel((x, y), c)
    for (x, y) in ((3, 12), (5, 10), (7, 9), (9, 7), (11, 6), (13, 4)):
        img.putpixel((x, y), hexc("#c9a35a"))        # der Kurs
    for (x, y) in ((11, 11), (12, 10), (13, 11), (12, 12), (11, 12), (13, 12), (12, 11), (14, 12)):
        img.putpixel((x, y), hexc("#4e6a3e"))        # eine Insel
    for (x, y) in ((10, 11), (11, 10), (12, 9), (13, 10), (14, 11), (15, 12), (14, 13), (13, 13), (12, 13), (11, 13), (10, 12)):
        img.putpixel((x, y), hexc("#6e8f80"))        # ihr Strand
    return img


def iron() -> Image.Image:
    """Waffenkammer: gebürstete Eisenplatten mit Nieten."""
    rnd = random.Random(53)
    img = Image.new("RGB", (N, N))
    base = hexc("#3e444c")
    rows = [0.94 + rnd.random() * 0.1 for _ in range(N)]
    for y in range(N):
        for x in range(N):
            c = shade(base, rows[y] * (0.98 + rnd.random() * 0.04))
            if x == 15 or y == 15:
                c = hexc("#1e2126")                  # Fuge zwischen den Platten
            elif x == 0 or y == 0:
                c = shade(c, 1.28)                   # Kante im Licht
            elif x == 14 or y == 14:
                c = shade(c, 0.8)
            img.putpixel((x, y), c)
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        img.putpixel((x, y), hexc("#98a2ae"))
        img.putpixel((x + 1, y), hexc("#6e7680"))
        img.putpixel((x, y + 1), hexc("#6e7680"))
        img.putpixel((x + 1, y + 1), hexc("#262a30"))
    return img


def tiles() -> Image.Image:
    """Küche: Kacheln in Graublau, jede zweite mit einer kleinen Blüte."""
    rnd = random.Random(59)
    img = Image.new("RGB", (N, N))
    for y in range(N):
        for x in range(N):
            tile = (x // 8 + y // 8) % 2
            c = shade(hexc("#56666e") if tile else hexc("#4c5a64"), 0.97 + rnd.random() * 0.06)
            in_x, in_y = x % 8, y % 8
            if in_x == 7 or in_y == 7:
                c = hexc("#2c343a")                  # Fuge
            elif in_x == 0 or in_y == 0:
                c = shade(c, 1.14)                   # Glasur
            elif in_x == 6 or in_y == 6:
                c = shade(c, 0.9)
            if not tile:
                d = abs(in_x - 3) + abs(in_y - 3)
                if d == 0:
                    c = hexc("#c9a35a")
                elif d == 1:
                    c = hexc("#8fa9b8")
                elif d == 2 and in_x != 3 and in_y != 3:
                    c = hexc("#3a5a74")
            img.putpixel((x, y), c)
    return img


def waves() -> Image.Image:
    """Angler: Wellenbögen in Reihen, jede Reihe um einen halben Bogen versetzt."""
    img = Image.new("RGB", (N, N), hexc("#122c46"))
    deep, mid, crest = hexc("#16344f"), hexc("#1f4a6a"), hexc("#4f8aa6")
    for row in range(-2, 6):
        cy = row * 4 + 4
        off = 4 if row % 2 else 0
        for cx in range(-8, N + 8, 8):
            for y in range(N):
                for x in range(N):
                    dx = ((x - cx - off + 8 + N) % N) - 8
                    dy = y - cy
                    if dy > 0 or dy < -4:
                        continue
                    d = (dx * dx + dy * dy) ** 0.5
                    if d > 4.4:
                        continue
                    c = crest if d > 3.4 else deep if d > 2.4 else mid if d > 1.3 else deep
                    img.putpixel((x, y), c)
    return img


def planks() -> Image.Image:
    """Siedlung: Bretter mit Maserung und Nägeln, die Stöße versetzt."""
    rnd = random.Random(67)
    img = Image.new("RGB", (N, N))
    base = hexc("#5c4326")
    tone = [1.0, 0.9, 1.06, 0.95]
    joint = [5, 13, 9, 1]
    for y in range(N):
        row = y // 4
        for x in range(N):
            c = shade(base, tone[row] * (0.95 + rnd.random() * 0.06))
            if (x + row * 5) % 9 < 5 and y % 4 == 1:
                c = shade(c, 0.88)                   # Maserung
            if y % 4 == 3:
                c = hexc("#2e2012")
            elif x == joint[row]:
                c = hexc("#36260f")
            elif x in ((joint[row] + 1) % N, (joint[row] - 1) % N) and y % 4 == 1:
                c = hexc("#8a8478")                  # Nägel am Stoß
            elif y % 4 == 0:
                c = shade(c, 1.12)
            img.putpixel((x, y), c)
    return img


def marble() -> Image.Image:
    """Meilensteine: dunkelgrüner Marmor mit hellen Adern (die Adern laufen über den Rand weiter)."""
    import math
    rnd = random.Random(71)
    img = Image.new("RGB", (N, N))
    base = hexc("#22382f")
    turn = 2 * math.pi / N
    for y in range(N):
        for x in range(N):
            cloud = math.sin(turn * (x + 2 * y)) * 0.5 + math.sin(turn * (2 * x - y) + 1.3) * 0.5
            c = shade(base, 1.0 + 0.12 * cloud + (rnd.random() - 0.5) * 0.05)
            vein = math.sin(turn * (x - y) + 1.1 * math.sin(turn * (x + y)) + 0.5 * math.sin(turn * 2 * y + 2.0))
            if abs(vein) < 0.12:
                c = mix(c, hexc("#a9c2b0"), 0.55)
            elif abs(vein) < 0.3:
                c = mix(c, hexc("#6c8a7a"), 0.3)
            img.putpixel((x, y), c)
    for (x, y) in ((3, 11), (12, 4)):
        img.putpixel((x, y), hexc("#b9943e"))        # Goldsprenkel
    return img


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    made = {"castle": castle(), "scales": scales(), "gold": gold(), "stars": stars(), "crimson": crimson(), "moss": moss(),
            "parchment": parchment(), "hide": hide(), "map": chart(), "iron": iron(), "tiles": tiles(), "waves": waves(),
            "planks": planks(), "marble": marble()}
    for name, img in made.items():
        img.save(OUT / f"{name}.png")
    if len(sys.argv) > 1:
        sheet = Image.new("RGB", (len(made) * (N * 3 * 6 + 8), N * 3 * 6), (30, 30, 30))
        for i, img in enumerate(made.values()):
            big = Image.new("RGB", (N * 3, N * 3))
            for ty in range(3):
                for tx in range(3):
                    big.paste(img, (tx * N, ty * N))
            sheet.paste(big.resize((N * 3 * 6, N * 3 * 6), Image.NEAREST), (i * (N * 3 * 6 + 8), 0))
        sheet.save(sys.argv[1])
    print(f"{len(made)} Hintergründe geschrieben")


if __name__ == "__main__":
    main()
