"""Bilder für die beiden Landschaften, die es nur in Bedrock gibt: Blauregental (Holz, Laub, Blütenranken, Blütenteppich, Taliris) und Drachenfriedhof
(rote Erde, Knochensand, Rostfels, Drachenknochen, Horn, Reißzahn, Dorn, Blüte, dürres Holz).

Gemalt mit den Werkzeugen der Java-Mod (tools/*.py), damit alles aus einem Guss ist; Formen und Farben sind neu. `draw(put)` malt alles und ruft put(name, bild)."""
from __future__ import annotations

import math
import random

from PIL import Image

from .common import ROOT
from .dazu import tools

tools(ROOT)
import sea_wood_textures as sea  # noqa: E402
import vanilla_style as vs  # noqa: E402
from pixelart import hexc  # noqa: E402

N = 16
CLEAR = (0, 0, 0, 0)


def blank() -> Image.Image:
    return Image.new("RGBA", (N, N), CLEAR)


def dot(img: Image.Image, x: int, y: int, color) -> None:
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), color)


def drawn(art: str, colors: dict) -> Image.Image:
    """Ein Bild aus Buchstaben; „.“ ist leer."""
    img = blank()
    for y, row in enumerate(art.split()):
        for x, c in enumerate(row):
            if c != ".":
                img.putpixel((x, y), colors[c])
    return img


def shades(*codes: str) -> list:
    return [hexc(c) for c in codes]


# =================================================================================================================== Blauregen
#: Blüten je Farbe: dunkel -> hell
BLOSSOM = {
    "violet": shades("#4c3384", "#6a4aae", "#8a68d2", "#ab8cec", "#cdb6fb", "#ece0ff"),
    "white": shades("#8e9bb4", "#aebace", "#ccd6e4", "#e4ebf3", "#f6f9fc", "#ffffff"),
    "pink": shades("#8c3064", "#b94a86", "#dd6fa6", "#f295c1", "#fdbcd9", "#ffe4f0"),
}
GREEN = shades("#35602f", "#4c8239", "#6aa548", "#94c763")
WISTERIA = sea.Wood("wisteria", 93100, bark=vs.tones("#76656e", 6, spread=0.36, cool=285, warm=35, hue=14, sat=0.03), wood=vs.tones("#b79ab8", 6, spread=0.2, cool=275, warm=330, hue=8, sat=0.03),
                    stripped=vs.tones("#ab8dae", 5, spread=0.2, cool=275, warm=330, hue=8, sat=0.03), planks=vs.tones("#a387ab", 7, spread=0.27, cool=275, warm=330, hue=9, sat=0.04),
                    leaf=BLOSSOM["violet"][:5], accent=BLOSSOM["violet"][2:5], metal=shades("#3a3440", "#6d6478", "#b3aabf"), specks=BLOSSOM["violet"][2:4])


def wisteria_log() -> Image.Image:
    """Rinde aus zwei Strängen, die sich umeinanderwinden – so wächst Blauregen wirklich."""
    bark, img = WISTERIA.bark, blank()
    fibre = vs.quantize(vs.strokes(WISTERIA.seed + 1, (1,), (1, 2, 3, 2, 1)), (0.3, 0.45, 0.25))
    for y in range(N):
        bend = 1.6 * math.sin(math.tau * y / N)
        for x in range(N):
            v = (x - bend) % 8        # quer über einen Strang: Furche, Licht, Rundung, Schatten
            level = 0 if v < 0.9 else 5 if v < 2 else 4 if v < 4 else 3 if v < 5.6 else 2 if v < 7 else 1
            if 0 < level:
                level = max(1, min(5, level + fibre[y][x] - 1 if v > 2 else level))
            img.putpixel((x, y), bark[level])
    return img


def wisteria_planks() -> Image.Image:
    img = vs.paint(vs.planks(WISTERIA.seed + 41, joints=(None, 10, 4, 13)), WISTERIA.planks)
    for x, y in ((3, 1), (11, 6), (7, 9), (13, 13)):       # Astlöcher
        img.putpixel((x, y), WISTERIA.planks[1])
        img.putpixel((x + 1, y), WISTERIA.planks[2])
    return img


def blossoms(color: str, seed: int) -> Image.Image:
    """Laub: dicht an dicht hängende Trauben, dazwischen etwas Grün und ein paar Lücken."""
    rng, tone = random.Random(seed), BLOSSOM[color]
    g = vs.leaves(seed, holes=0.34)
    img = blank()
    for y in range(N):
        for x in range(N):
            if g[y][x] >= 0:
                img.putpixel((x, y), GREEN[1] if g[y][x] == 0 else GREEN[2] if g[y][x] == 1 and rng.random() < 0.45 else tone[0] if g[y][x] < 2 else tone[1])
    spots = [(x * 4 + (y % 2) * 2 + rng.randrange(2), y * 4 + rng.randrange(3)) for y in range(4) for x in range(4)]
    rng.shuffle(spots)
    for x0, y0 in spots[:13]:
        long = rng.randint(4, 6)
        for k in range(long):
            half = 1 if k < long - 2 else 0
            for dx in range(-half, half + 1):
                level = 4 - k * 2 // long - (dx > 0) + (dx < 0 and k == 0)
                if half and dx and k == 0 and rng.random() < 0.3:
                    continue
                img.putpixel(((x0 + dx) % N, (y0 + k) % N), tone[max(1, level)])
    return img


def raceme(img: Image.Image, center: int, tone: list, seed: int, end: int | None, start: int = 0) -> None:
    """Eine hängende Traube. `end`: letzte Zeile (dort spitz), None: läuft durch und passt oben und unten an sich selbst."""
    rng = random.Random(seed)
    for y in range(start, N if end is None else end + 1):
        left = 99 if end is None else end - y
        half = 0 if left <= 1 else 1 if left <= 4 else 2
        step = y % 4
        for dx in range(-half, half + 1):
            if half == 2 and abs(dx) == 2 and step == (1 if dx < 0 else 3):       # Lücken zwischen den Blüten am Rand
                continue
            level = {-2: 3, -1: 4, 0: 3, 1: 2, 2: 1}[dx]
            if step == (0 if dx <= 0 else 2):
                level += 1
            if step == 3 and dx == 0:
                level -= 2
            if rng.random() < 0.12:
                level -= 1
            dot(img, center + dx, y, tone[max(0, min(5, level))])
        if half == 2 and step == 1:
            dot(img, center, y, GREEN[1])


def vines(color: str, tip: bool) -> Image.Image:
    img, tone = blank(), BLOSSOM[color]
    for center, seed, end in ((4, 1, 12), (11, 2, 15)):
        raceme(img, center, tone, seed, end if tip else None)
    if not tip:
        dot(img, 8, 3, GREEN[2])
        dot(img, 7, 4, GREEN[1])
        dot(img, 8, 11, GREEN[2])
        dot(img, 7, 10, GREEN[1])
    return img


def petals(color: str, seed: int) -> Image.Image:
    """Abgefallene Blüten: lockere Gruppen aus zwei, drei Blütenblättern, am Rand dünner, auf jeder Seite passend."""
    rng, tone, img = random.Random(seed), BLOSSOM[color], blank()
    for _ in range(44):
        x, y = rng.randrange(N), rng.randrange(N)
        dx, dy = rng.choice(((1, 0), (0, 1), (1, 1), (-1, 1)))
        light = rng.choice((3, 4, 4, 5))
        for k, level in enumerate((light, light - 1) if rng.random() < 0.7 else (light, light - 1, light - 2)):
            img.putpixel(((x + dx * k) % N, (y + (dy if k < 2 else 0)) % N), tone[max(1, level)])
    return img


SAPLING = """
................
.....45544......
...345554443....
..34545443433...
..3g454344g32...
..2.3g43g3.2....
....2.3s.2.2....
..3.2.ss.1......
....1..sS.......
........sS......
.......sS.......
.......sS.......
......gsS.......
.......sSg......
.......sSG......
.......sS.......
"""
IRIS = """
................
.......55.......
......5445......
......4334......
...55.3223.55...
..54433yy33445..
..4332.yy.2334..
...32..22..23...
.......G........
.......G...g....
..g....G..Gg....
..gG...G..G.....
...G..gG.GG.....
...GG.gG.G......
....G.gGGG......
....GGgGG.......
"""


def wisteria_door() -> tuple:
    """Zwei Flügel mit Gitterfenster, vom Rahmen hängt eine Blütentraube herab."""
    w = WISTERIA
    pal, metal, tone = w.planks, w.metal, BLOSSOM["violet"]
    body = lambda seed: vs.paint(sea._door_body(w, seed), pal)  # noqa: E731, SLF001
    top, bottom = body(w.seed + 71), body(w.seed + 72)
    for x in range(N):
        for y in (0, 1):
            top.putpixel((x, y), pal[1 if (y == 0) != (x in (0, 15)) else 5 if y else 0])
            bottom.putpixel((x, 15 - y), pal[1 if (y == 0) != (x in (0, 15)) else 4 if y else 0])
    for y in range(3, 14):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (3, 13)
            top.putpixel((x, y), pal[0 if x == 3 or y == 3 else 6] if edge else pal[2] if y == 8 else CLEAR)
    for x, y, c in ((5, 4, 4), (5, 5, 3), (4, 4, 3), (6, 4, 2), (5, 6, 2), (10, 4, 5), (10, 5, 4), (9, 4, 4), (11, 4, 3), (9, 5, 3), (10, 6, 3), (10, 7, 2), (7, 4, 4), (8, 4, 3), (7, 5, 2)):
        top.putpixel((x, y), tone[c])
    for y in (3, 11):
        for x in range(1, 7):
            bottom.putpixel((x, y), metal[1])
            bottom.putpixel((x, y + 1), metal[0])
        bottom.putpixel((1, y), metal[2])
    for x, y, c in ((12, 6, 2), (12, 7, 1), (13, 7, 0)):
        bottom.putpixel((x, y), metal[c])
    item = blank()
    item.alpha_composite(top.resize((8, 8), Image.NEAREST), (4, 0))
    item.alpha_composite(bottom.resize((8, 8), Image.NEAREST), (4, 8))
    return top, bottom, item


def wisteria_trapdoor() -> Image.Image:
    w = WISTERIA
    img = vs.paint(vs.planks(w.seed + 81, joints=(None, None, None, None)), w.planks)
    for y in range(N):
        for x in range(N):
            ring = min(x, y, 15 - x, 15 - y)
            if ring < 2:
                img.putpixel((x, y), w.planks[1 if ring == 0 else 5])
            elif 3 <= x <= 12 and 3 <= y <= 12 and x not in (7, 8) and y not in (7, 8):
                img.putpixel((x, y), CLEAR if x not in (3,) and y not in (3,) else w.planks[1])
    return img


# =================================================================================================================== Drachenfriedhof
EARTH = shades("#6b3426", "#874733", "#97533c", "#a35e45", "#b26d52", "#c5856a")
RUSTY = shades("#44251f", "#583129", "#6d3e32", "#804b3c", "#94594a", "#a96d59")
BONES = shades("#5a4735", "#8a7050", "#b79a70", "#d3ba8d", "#e6d3aa", "#f4e8c9", "#fffaea")
HORN = shades("#1d1614", "#2f2420", "#46362d", "#5f4b3c", "#7d6650", "#a08868")
DRY = shades("#3c2f28", "#54433a", "#6e5a4c", "#8a7462", "#a8917c", "#c3ae98")
THORN = shades("#2c0f14", "#4a1820", "#6e2430", "#963540", "#c4525a")


def _between(a, b, t: float) -> tuple:
    return tuple(round(p + (q - p) * t) for p, q in zip(a, b))


def red_earth(cracked: bool) -> Image.Image:
    if not cracked:
        # ruhig wie Sand: drei nahe Töne in kurzen Strichen, dazu ein paar Krümel mit Schatten
        g = vs.quantize(vs.mix_fields((vs.strokes(94100), 0.6), (vs.layered(94101, ((8, 4, 0.6), (4, 4, 0.4))), 0.4)), (0.26, 0.46, 0.28))
        near = [_between(EARTH[1], EARTH[2], 0.7), EARTH[2], _between(EARTH[2], EARTH[3], 0.8)]
        img = vs.paint(vs.despeckle(g), near)
        for x, y in ((3, 2), (11, 5), (6, 10), (14, 13), (1, 8)):
            img.putpixel((x, y), EARTH[4])
            img.putpixel((x, y + 1), EARTH[1])
        return img
    # Trockenrisse: ein Netz aus Schollen, das an allen Kanten aufgeht; jede Scholle etwas anders hell, zum Licht hin mit heller Kante
    rng, img = random.Random(94110), blank()
    seeds = [(2.5, 2), (8.5, 0.5), (13.5, 4), (5.5, 7), (10.5, 8.5), (1, 11), (14.5, 12), (6.5, 13)]
    shade = [rng.choice((2, 3, 3)) for _ in seeds]
    dist = lambda x, y, p: math.hypot((x - p[0] + 8) % N - 8, (y - p[1] + 8) % N - 8)  # noqa: E731
    near = lambda x, y: sorted(range(len(seeds)), key=lambda i: dist(x, y, seeds[i]))[:2]  # noqa: E731
    owner = [[near(x, y)[0] for x in range(N)] for y in range(N)]
    crack = [[owner[y][x] != owner[y][(x + 1) % N] or owner[y][x] != owner[(y + 1) % N][x] for x in range(N)] for y in range(N)]
    for y in range(N):
        for x in range(N):
            level = 0 if crack[y][x] else shade[owner[y][x]]
            if level and (crack[y][x - 1] or crack[y - 1][x]):
                level += 1
            elif level and rng.random() < 0.16:
                level -= 1
            img.putpixel((x, y), EARTH[level])
    return img


def bone_sand() -> Image.Image:
    g = vs.sand(94200)
    top = max(max(r) for r in g)
    img = vs.paint([[round(v * 2 / max(1, top)) + 2 for v in row] for row in g], BONES)
    for x, y, dx, dy, n in ((2, 3, 1, 0, 3), (9, 1, 1, 1, 3), (12, 7, 1, 0, 2), (4, 9, 1, 1, 3), (10, 12, 1, 0, 3), (1, 13, 0, 1, 2)):      # Splitter mit Schatten
        for k in range(n):
            at = ((x + dx * k) % N, (y + dy * k) % N)
            img.putpixel(at, BONES[6])
            img.putpixel((at[0], (at[1] + 1) % N), BONES[1])
    return img


def rust_rock() -> Image.Image:
    return vs.paint(vs.layered_stone(94300), [RUSTY[1], RUSTY[2], RUSTY[3], RUSTY[4]])


def rust_bricks() -> Image.Image:
    return vs.paint(vs.bricks(94311, [(8, (7, 15)), (8, (3, 11))]), [RUSTY[0], RUSTY[0], RUSTY[1], RUSTY[2], RUSTY[3], RUSTY[4], RUSTY[5]])


def dragon_bone(end: bool) -> Image.Image:
    """Seite: lange Fasern, Poren und Risse. Stirn: harter Rand, darin das löchrige Mark."""
    rng, img = random.Random(94400), blank()
    if end:
        for y in range(N):
            for x in range(N):
                ring = min(x, y, 15 - x, 15 - y)
                corner = (x in (0, 15)) + (y in (0, 15)) == 2
                level = 2 if corner else 5 if ring == 0 and x + y < 15 else 4 if ring == 0 else 3 if ring == 1 else 4 if ring == 2 else 3
                img.putpixel((x, y), BONES[level])
        for x, y, r in ((5, 5, 1), (9, 4, 1), (11, 8, 1), (7, 8, 2), (4, 10, 1), (10, 11, 1), (7, 12, 0), (12, 5, 0), (3, 7, 0)):
            for dy in range(-r, r + 1):
                for dx in range(-r, r + 1):
                    if abs(dx) + abs(dy) <= r:
                        dot(img, x + dx, y + dy, BONES[0 if (dx, dy) == (0, 0) or dy < 0 else 1])
        return img
    level = [4, 5, 5, 4, 4, 5, 4, 3, 4, 4, 5, 5, 4, 4, 3, 3]
    for x in range(N):
        for y in range(N):
            img.putpixel((x, y), BONES[level[x]])
    soft = _between(BONES[3], BONES[4], 0.5)
    for _ in range(9):       # Fasern
        x, y, n, c = rng.randrange(N), rng.randrange(N), rng.randint(5, 10), rng.choice((soft, soft, BONES[3], BONES[5]))
        for k in range(n):
            img.putpixel((x, (y + k) % N), c)
    for x, y, n in ((3, 2, 6), (11, 9, 5)):       # zwei feine Risse, die einen Schritt zur Seite springen
        for k in range(n):
            img.putpixel(((x + (k > n // 2)) % N, (y + k) % N), BONES[2])
    for x, y in ((3, 4), (12, 11)):
        img.putpixel((x, y), BONES[1])
    for x, y in ((7, 13), (14, 5)):       # Poren
        img.putpixel((x, y), BONES[2])
    return img


def petrified_horn(end: bool) -> Image.Image:
    img = blank()
    for y in range(N):
        for x in range(N):
            if end:
                d = max(abs(x - 7.5), abs(y - 7.5)) + 0.35 * min(abs(x - 7.5), abs(y - 7.5))
                level = 1 if d > 8.8 else [5, 4, 3, 2, 4, 3, 2, 3, 2, 1][min(9, int(d))]
            else:       # Wachstumsringe: Wülste, die leicht schräg um das Horn laufen
                v = (y + (x // 5)) % 5
                level = [4, 3, 3, 2, 0][v] + (1 if 2 <= x <= 5 and v < 3 else 0) - (1 if x >= 12 and v else 0)
                if (x * 7 + y * 3) % 11 == 0 and v in (1, 2):
                    level -= 1
            img.putpixel((x, y), HORN[max(0, min(5, level))])
    return img


def fang() -> Image.Image:
    """Der Reißzahn von der Seite, für das eckige Modell: oben spitz und hell, zur Wurzel hin dunkler, mit Längsrissen."""
    img = blank()
    for y in range(N):
        for x in range(N):
            level = 6 if y < 4 else 5 if y < 8 else 4 if y < 12 else 3 if y < 14 else 2
            if x % 8 in (6, 7):
                level -= 1
            if (x * 5 + y) % 13 == 0 and y > 3:
                level -= 1
            img.putpixel((x, y), BONES[max(1, level)])
    return img


BONE_BLOOM = """
................
................
......6..6......
...6.655.56.6...
...6555oo5556...
....55oyyo55....
..6655oyyo5566..
.....5.oo.5.....
...6655.r5566...
....6..rR..6....
.......rR.......
....g..Rr.......
....gG.rR..g....
.....GgRr.Gg....
......GrRGG.....
......GRRG......
"""


def dragon_thorn() -> Image.Image:
    """Ein Busch aus gebogenen Ruten, an denen links und rechts Dornen stehen; hie und da eine Knospe wie Glut."""
    rng, img = random.Random(94614), blank()
    ends = []
    for x, lean, long in ((7, -0.62, 12), (8, 0.55, 13), (7, -0.18, 14), (8, 0.2, 11), (6, -0.95, 8), (9, 0.95, 9)):
        at, way = [float(x), 15.0], lean * 0.45
        for k in range(long):
            px, py = round(at[0]), round(at[1])
            dot(img, px, py, THORN[1 if k < 3 else 2 if k < long * 0.6 else 3])
            if k > 2 and k % 3 == (x % 2):
                side = 1 if rng.random() < 0.5 else -1
                dot(img, px + side, py - 1, THORN[4])
                if k % 2:
                    dot(img, px - side, py, THORN[1])
            way += lean * 0.12
            at[0] += max(-1.0, min(1.0, way))
            at[1] -= 1.0 if abs(way) < 0.9 else 0.8
        ends.append((px, py))
    for x, y in ends[::2] + ends[-1:]:
        dot(img, x, y - 1, hexc("#ffd58a"))
        dot(img, x, y, hexc("#e88a3c"))
    return img


def withered_log(end: bool) -> Image.Image:
    if end:
        return vs.paint(vs.log_top(94501), [DRY[0], DRY[1], DRY[2], DRY[3], DRY[4], DRY[3]])
    img = vs.paint(vs.bark(94500, grooves=6), DRY)
    for x, y, n in ((3, 1, 9), (10, 6, 8), (14, 12, 5)):       # tiefe Trockenrisse
        for k in range(n):
            img.putpixel((x, (y + k) % N), DRY[0])
            img.putpixel(((x + 1) % N, (y + k) % N), DRY[5])
    return img


def draw(put) -> None:
    for name, img in (("wisteria_log", wisteria_log()), ("wisteria_log_top", sea.log_top(WISTERIA)), ("stripped_wisteria_log", sea.stripped(WISTERIA)),
                      ("stripped_wisteria_log_top", sea.stripped_top(WISTERIA)), ("wisteria_planks", wisteria_planks()), ("wisteria_trapdoor", wisteria_trapdoor())):
        put("block/" + name, img)
    top, bottom, item = wisteria_door()
    put("block/wisteria_door_top", top)
    put("block/wisteria_door_bottom", bottom)
    put("item/wisteria_door", item)
    for n, color in enumerate(BLOSSOM):
        put(f"block/{color}_wisteria_leaves", blossoms(color, 93200 + n))
        put(f"block/{color}_wisteria_vines", vines(color, True))
        put(f"block/{color}_wisteria_vines_plant", vines(color, False))
        put(f"block/{color}_wisteria_petals", petals(color, 93300 + n))
    tone, bark = BLOSSOM["violet"], WISTERIA.bark
    put("block/wisteria_sapling", drawn(SAPLING, {**{str(k): tone[k] for k in range(6)}, "g": GREEN[1], "G": GREEN[2], "s": bark[1], "S": bark[4]}))
    iris = shades("#2c2f86", "#4548b4", "#6470dc", "#8fa0f6", "#c3d0ff", "#eef2ff")
    put("block/vale_iris", drawn(IRIS, {**{str(k): iris[k] for k in range(6)}, "y": hexc("#ffd24a"), "g": GREEN[1], "G": GREEN[2]}))

    put("block/red_earth", red_earth(False))
    put("block/cracked_red_earth", red_earth(True))
    put("block/bone_sand", bone_sand())
    put("block/rust_rock", rust_rock())
    put("block/rust_rock_bricks", rust_bricks())
    for name, paint in (("dragon_bone_block", dragon_bone), ("petrified_horn", petrified_horn)):
        put(f"block/{name}_side", paint(False))
        put(f"block/{name}_top", paint(True))
    put("block/dragon_bone_block", dragon_bone(False))       # für Treppe, Stufe und Mauer
    put("block/withered_log_side", withered_log(False))
    put("block/withered_log_top", withered_log(True))
    put("block/dragon_fang", fang())
    put("block/dragon_thorn", dragon_thorn())
    put("block/bone_bloom", drawn(BONE_BLOOM, {"5": BONES[5], "6": BONES[6], "o": hexc("#f28a2e"), "y": hexc("#ffe07a"), "r": THORN[2], "R": THORN[3], "g": hexc("#7a7a4a"), "G": hexc("#94945a")}))

