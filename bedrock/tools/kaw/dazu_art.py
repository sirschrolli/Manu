"""Bilder für das, was es nur in Bedrock gibt: Erze, Barren, Edelsteine, Metallblöcke, Laternen, Ziegel, Fossilien.

Gemalt mit den Werkzeugen der Java-Mod (tools/*.py: item_style, ores_art, vanilla_style …), damit alles aus einem Guss ist; Formen und Farben sind neu.
`draw(put)` malt alles und ruft put(name, bild)."""
from __future__ import annotations

import random

from PIL import Image

from .common import ROOT
from .dazu import tools

tools(ROOT)
import block_textures as bt  # noqa: E402
import building_textures as build  # noqa: E402
import item_style as st  # noqa: E402
import items_materials as im  # noqa: E402
import minerals_textures as mt  # noqa: E402
import ores_art as ores  # noqa: E402
import vanilla_style as vs  # noqa: E402
from pixelart import hexc  # noqa: E402

N = 16
CLEAR = (0, 0, 0, 0)

# =================================================================================================================== Tonleitern
TIN = st.ramp("#c4c0ab", dark=0.3, light=0.98, cool=110, warm=95, hue_dark=10, chroma_dark=1.6)
TITANIUM = st.ramp("#8a93ad", dark=0.2, light=0.97, cool=285, warm=250, hue_dark=14, chroma_dark=1.5)
ANODE = st.fixed("#33215c", "#4c3596", "#6d54cc", "#8f7bea", "#c08ef0", "#f0a6dc", "#ffd6ea")          # die Anlauffarben von Titan
BRONZE = st.ramp("#b9793a", dark=0.2, light=0.94, cool=25, warm=85, hue_dark=16, hue_light=10, chroma_light=0.6)
RUBY = st.ramp("#d11f3c", dark=0.17, light=0.96, cool=345, warm=25, hue_dark=10, hue_light=12, chroma_light=0.42)
SAPPHIRE = st.ramp("#2a5ae0", dark=0.15, light=0.97, cool=275, warm=235, hue_dark=10, hue_light=22, chroma_light=0.4)
SLATE = st.ramp("#5b6280", dark=0.14, light=0.86, cool=285, chroma_dark=1.2)
RUNE = st.fixed("#123a5e", "#1f6a92", "#2fa4bf", "#58d8dc", "#9af2e6", "#d2fff4", "#ffffff")
BONE = st.fixed("#3d2c20", "#66492f", "#957149", "#bd9a6b", "#d9bf92", "#efdfbd", "#fdf6e2")
ROOT_BROWN = st.fixed("#2b1d16", "#46301f", "#64462c", "#83603e", "#a37d55", "#c19c74", "#dcbd97")
PRINT = [hexc(c) for c in ("#5c4632", "#80664a", "#a78a66", "#c2a67e", "#cdb38b", "#d9c19b", "#ecdab8")]          # Fossilziegel
RUST = st.fixed("#3a120c", "#5a2014", "#7d331d", "#9d4a2b", "#b9643f", "#d08660", "#e6ab88")

# =================================================================================================================== Erze (liegen über dem Gestein)
RUBY_ART = [
    "................",
    "...44...........",
    "..4332....4.....",
    ".433221..432....",
    "..3221...321....",
    "...21.....1.....",
    "................",
    "......44........",
    ".....43321...4..",
    "....4332211.432.",
    ".....322111.321.",
    "......2111...1..",
    "..4....11.......",
    ".4321......43...",
    "..321.....4321..",
    "...1.......21...",
]
SAPPHIRE_ART = [
    "................",
    ".........4......",
    "...4....443.....",
    "..433...4332....",
    "..4322..3322....",
    "..3322..3221....",
    "...221...21.....",
    "................",
    "............4...",
    ".....44....433..",
    "....4433...3322.",
    "....43322..3221.",
    ".4..33221...21..",
    "432..3211.......",
    "321...21........",
    ".1..............",
]
TITANIUM_ART = [
    "................",
    "....344.........",
    "..3344322.......",
    ".334783221...34.",
    "..22872211..3432",
    "....2211....2821",
    ".............21.",
    "..34............",
    ".3432....344....",
    ".2821..3443322..",
    "..21..334788322.",
    ".......2287221..",
    "...3.....2211...",
    "..3432..........",
    "...221......34..",
    "............21..",
]
#: Zeichen im Runenerz: Raute mit Punkt, Wellen, Tropfen, Ring – eigene Zeichen, keine Schrift
RUNE_ART = [
    "................",
    "...3............",
    "..3.3.....33....",
    ".3.4.3...3..3..3",
    "..3.3........33.",
    "...3......33....",
    ".........3..3..3",
    ".............33.",
    "......3.........",
    "......33........",
    ".....3..3....33.",
    "....3....3..3..3",
    "....3.4..3..3.43",
    ".....3..3....33.",
    "......33........",
    "................",
]
FOSSIL_SIDE = [       # Wirbel und Rippen, die sich durch den Stein ziehen
    "................",
    ".44.............",
    "4553.44.........",
    "35524553.44.....",
    ".222355245534...",
    "...4.2223552453.",
    "..45....22235532",
    "..453.4...4.222.",
    "..352.453.453...",
    "...45.352.3452..",
    "...352.453.352..",
    "....45.352.345..",
    "....35..45..352.",
    ".....34.352..45.",
    "......3..34...3.",
    "................",
]
FOSSIL_TOP = [       # ein Gelenkkopf und zwei gebrochene Knochen
    "................",
    "...4444.........",
    "..455553....44..",
    ".45533553..4553.",
    ".45322353.45532.",
    ".45322353.3552..",
    ".35533552..452..",
    "..355552...352..",
    "...2222....45...",
    "..........4553..",
    ".44.......3532..",
    "45534......22...",
    "355554434.......",
    ".22355555534....",
    "...222335552....",
    "........222.....",
]
FOSSIL_JAW = [       # ein Kiefer mit Zähnen
    "................",
    "..........444...",
    "......444455534.",
    "...44455555533..",
    "..455555533322..",
    ".45553332226....",
    ".35322.6...62...",
    ".3532..62..6....",
    ".3552..6........",
    "..3552....62....",
    "...3553.6.6.....",
    "....35553362....",
    ".....2355554....",
    ".......223553...",
    "..........222...",
    "................",
]


def overlay(art: list, ramp: list, second: list | None = None) -> Image.Image:
    return ores.overlay(art, ramp, second)


def fossil(art: list) -> Image.Image:
    img = Image.new("RGBA", (N, N), CLEAR)
    px = img.load()
    for y, row in enumerate(art):
        for x, c in enumerate(row):
            if c != ".":
                px[x, y] = BONE[int(c)]
                if y + 1 < N and art[y + 1][x] == ".":       # der Schatten, den der Knochen wirft (deckend: halb durchsichtig müsste das Gerät den ganzen Block mischen)
                    px[x, y + 1] = (64, 54, 48, 255)
    return img


# =================================================================================================================== Gegenstände
TITANIUM_INGOT = """
................
................
................
................
........66u5....
......66utr554..
....66uts55544..
..6655r55555443.
.5665555555433..
.44466555543332.
.444446654333...
..3444433332....
...33333222.....
................
................
................
"""
RUBY_GEM = """
................
................
.....666655.....
....66665554....
...6655554443...
..665544443333..
..655443332233..
..554433322223..
..554433322222..
...4433322222...
....43332212....
.....332221.....
......3221......
.......21.......
................
................
"""
SAPPHIRE_GEM = """
................
.......66.......
......6655......
.....665554.....
....66555444....
...6665544443...
...6655444433...
...6554444333...
...5544433332...
...5443333322...
...4443333222...
....43332222....
.....332222.....
......3222......
.......21.......
................
"""
RUNE_SHARD = """
................
................
.......555......
......55544.....
.....555s444....
.....55s4s43....
....55s4u4s33...
....555s4s4333..
....5444s44333..
...54444443332..
...5444444332...
...444443332....
....44333322....
.....33322......
......32........
................
"""
FOSSIL_BONE = """
................
..........55....
.........5665...
......55.5654...
.....56555543...
.....5555433....
......455432....
.....555443.....
....55543.......
...565443.......
..56544332d.....
..554433.dcd....
..45543.dcc.....
...443..cb......
................
................
"""
FOSSIL_TOOTH = """
................
................
...dcc..........
..deddcb........
..dedcc55.......
...cc56654......
....5666544.....
.....5666443....
......5665443...
.......566443...
........55443...
.........5443...
.........5432...
..........43....
..........3.....
................
"""


def render(art, ramps, **more):
    return im.render(art, ramps, **more)


# =================================================================================================================== Blöcke
def metal(ramp: list, seed: int) -> Image.Image:
    """Zwei gewalzte Platten übereinander, mit Fase und matten Schlieren (Zinn)."""
    rng = random.Random(seed)
    img = Image.new("RGBA", (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            v = y % 8
            level = 4
            if v == 0 or x == 0:
                level = 5
            if v == 7 or x == 15:
                level = 2
            px[x, y] = ramp[level]
    for _ in range(13):       # Schlieren
        x, y, n, up = rng.randrange(2, 11), rng.choice([2, 3, 4, 5, 10, 11, 12, 13]), rng.randrange(2, 5), rng.random() < 0.6
        for k in range(n):
            px[min(13, x + k), y] = ramp[5 if up else 3]
    for x, y in ((2, 2), (13, 2), (2, 5), (13, 5), (2, 10), (13, 10), (2, 13), (13, 13)):
        px[x, y] = ramp[6]
        px[x, y + 1 if y % 8 < 6 else y] = ramp[2] if y % 8 < 6 else ramp[6]
    return img


def titanium_block() -> Image.Image:
    """Eine glatte Platte mit eingelassenem Rahmen; die Kanten sind blau und violett angelaufen."""
    img = Image.new("RGBA", (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            ring = min(x, y, 15 - x, 15 - y)
            light = x + y < 15
            if ring == 0:
                c = TITANIUM[5 if light else 2]
            elif ring == 1:
                c = TITANIUM[4]
            elif ring == 2:
                c = ANODE[(4 + (x + y) // 7 % 2) if light else 1 + (x - y) // 8 % 2]
            elif ring == 3:
                c = TITANIUM[2 if light else 5]
            else:
                c = TITANIUM[5 if (x - y) % 11 in (0, 1) and light else 4 if (x + 2 * y) % 9 else 3]
            px[x, y] = c
    return img


def gem_block(ramp: list) -> Image.Image:
    """Ein großer geschliffener Stein: Tafel in der Mitte, acht Facetten ringsum, Licht von oben links."""
    img = Image.new("RGBA", (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            cx, cy = x - 7.5, y - 7.5
            a, b = abs(cx), abs(cy)
            far, near = max(a, b), min(a, b)
            if far > 7:
                level = 2 if cx + cy < 0 else 0
            elif a + b > 11.5:       # die abgeschnittenen Ecken
                level = {(True, True): 6, (False, True): 4, (True, False): 3, (False, False): 1}[cx < 0, cy < 0]
            elif far <= 3.5:
                level = 6 if cx + cy < -3.5 else 5 if cx + cy < 1 else 4
            elif far - near < 1:
                level = 5 if cx + cy < 0 else 2
            elif b > a:
                level = 5 if cy < 0 else 2
            else:
                level = 4 if cx < 0 else 3
            px[x, y] = ramp[level]
    return img


BRICKS = [(4, (7, 15)), (4, (3, 11)), (4, (7, 15)), (4, (3, 11))]
#: Zeichen auf den vier Runenziegeln (x, y, Stufe): Raute, Welle, Tropfen, Ring – eigene Zeichen, keine Schrift
RUNE_MARKS = [(3, 1, 3), (2, 2, 3), (4, 2, 3), (1, 3, 2), (5, 3, 2), (3, 3, 5), (2, 4, 3), (4, 4, 3), (3, 5, 2),
              (9, 3, 2), (10, 2, 3), (11, 3, 4), (12, 4, 3), (13, 3, 2), (9, 5, 3), (13, 1, 3),
              (7, 9, 3), (7, 10, 4), (6, 11, 3), (8, 11, 3), (5, 12, 3), (9, 12, 3), (7, 12, 5), (6, 13, 3), (7, 13, 4), (8, 13, 3),
              (15, 9, 3), (0, 9, 3), (14, 10, 3), (1, 10, 3), (14, 11, 2), (1, 11, 2), (15, 12, 2), (0, 12, 2), (13, 13, 2)]


def rune_bricks() -> tuple:
    """Schieferziegel mit eingelassenen Zeichen; das zweite Bild ist das Leuchten."""
    g = vs.bricks(41207, [(8, (7, 15)), (8, (3, 11))])
    pal = [SLATE[0], SLATE[1], SLATE[2], SLATE[2], SLATE[3], SLATE[4], SLATE[5]]
    img = vs.paint(g, pal)
    glow = Image.new("RGBA", (N, N), CLEAR)
    a, b = img.load(), glow.load()
    for x, y, level in RUNE_MARKS:
        a[x, y] = b[x, y] = RUNE[level]
    return img, glow


#: Abdrücke in den Fossilziegeln: oben ein Rückgrat mit Rippen, unten ein Schneckenhaus und ein Zahn (d Vertiefung, h Kante im Licht)
FOSSIL_PRINT = [
    "................",
    "....d...d...d...",
    "...dh..dh..dh...",
    "..ddddddddddddd.",
    "...dhhhdhhhdhhh.",
    "....d...d...d...",
    "................",
    "................",
    "................",
    "...ddd.....dd...",
    "..d.hhd....ddh..",
    "..dhd.dh...ddh..",
    "..d.ddh.....dh..",
    "...dhh......h...",
    "................",
    "................",
]


def fossil_bricks() -> Image.Image:
    """Zwei Lagen heller Quader aus versteinertem Sand, in denen Abdrücke stecken."""
    img = vs.paint(vs.bricks(51311, [(8, (15,)), (8, (8, 15))]), PRINT)
    px = img.load()
    for y, row in enumerate(FOSSIL_PRINT):
        for x, c in enumerate(row):
            if c != ".":
                px[x, y] = PRINT[1 if c == "d" else 6]
    return img


def draw(put) -> None:
    tones = lambda ramp: [ramp[1], ramp[3], ramp[5], ramp[6]]  # noqa: E731
    put("block/tin_ore_overlay", overlay(ores.flip(ores.METAL_A), tones(TIN)))
    put("block/titanium_ore_overlay", overlay([r.replace("7", "6").replace("8", "7") for r in TITANIUM_ART], [TITANIUM[1], TITANIUM[2], TITANIUM[4], TITANIUM[6]],
                                              [ANODE[1], ANODE[2], ANODE[4], ANODE[6]]))
    put("block/ruby_ore_overlay", overlay(RUBY_ART, tones(RUBY)))
    put("block/sapphire_ore_overlay", overlay(SAPPHIRE_ART, tones(SAPPHIRE)))
    runes = overlay(RUNE_ART, [RUNE[1], RUNE[2], RUNE[3], RUNE[5]])
    put("block/rune_ore_overlay", runes)
    put("block/rune_ore_glow", runes)
    for name, art in (("side", FOSSIL_SIDE), ("top", FOSSIL_TOP), ("jaw", FOSSIL_JAW)):
        put(f"block/dragon_fossil_{name}", fossil(art))

    put("item/raw_tin", render(im.raw_chunk(), {"A": st.ramp("#7d7768", dark=0.22, light=0.84), "B": TIN}, prefer=("A",)))
    put("item/raw_titanium", render(im.raw_chunk(), {"A": st.ramp("#4b4a5a", dark=0.16, light=0.74, cool=290), "B": TITANIUM}, prefer=("A",)))
    put("item/tin_ingot", render(im.INGOT, {"A": TIN}))
    put("item/bronze_ingot", render(im.INGOT, {"A": BRONZE}))
    put("item/titanium_ingot", render(TITANIUM_INGOT, {"A": TITANIUM, "D": ANODE}, override={"D": "A"}))
    put("item/ruby", render(RUBY_GEM, {"A": RUBY}))
    put("item/sapphire", render(SAPPHIRE_GEM, {"A": SAPPHIRE}))
    put("item/rune_shard", render(RUNE_SHARD, {"A": SLATE, "D": RUNE}, override={"D": "A"}))
    put("item/fossil_bone", render(FOSSIL_BONE, {"A": BONE, "B": RUST}))
    put("item/fossil_tooth", render(FOSSIL_TOOTH, {"A": BONE, "B": ROOT_BROWN}))

    put("block/tin_block", metal(TIN, 7))
    put("block/bronze_block", mt.plates([BRONZE[0], BRONZE[1], BRONZE[2], BRONZE[3], BRONZE[4], BRONZE[5], BRONZE[6]]))
    put("block/titanium_block", titanium_block())
    put("block/ruby_block", gem_block(RUBY))
    put("block/sapphire_block", gem_block(SAPPHIRE))
    warm = [hexc(c) for c in ("#9a3c0c", "#e8861a", "#ffc452", "#fff0bc")]
    bronze = [BRONZE[0], BRONZE[2], BRONZE[4], BRONZE[6]]
    put("block/bronze_lantern", build.lantern(bronze, warm))
    put("item/bronze_lantern", build.lantern_item(bronze, warm))
    slate, light = [SLATE[0], SLATE[2], SLATE[3], SLATE[5]], [RUNE[1], RUNE[2], RUNE[4], RUNE[6]]
    put("block/rune_lantern", build.lantern(slate, light))
    put("item/rune_lantern", build.lantern_item(slate, light))
    bricks, glow = rune_bricks()
    put("block/rune_bricks", bricks)
    put("block/rune_bricks_glow", glow)
    put("block/fossil_bricks", fossil_bricks())


assert bt and random
