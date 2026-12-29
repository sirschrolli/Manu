#!/usr/bin/env python3
"""
Bossleisten der vier großen Herrscher (seit 2.0). Aufbau der Textur wie in bossbar_textures.py, dazu:

  * unter der Leiste hängt der Wappenschild des Reichs; links und rechts davon zwei schmale Fenster (je 46 x 3) für die
    Standfestigkeit – sie laufen zum Schild hin leer, und sind sie leer, taumelt der Herrscher
  * auf dem Medaillon sitzt die Krone seines Rangs, hinter dem Medaillon kreuzen sich seine Waffen
  * (0, 192)   64 x 64  Bildnis der zweiten Phase (ohne die gebrochene Rüstung)
  * (64, 192)  92 x 3   Füllung der Standfestigkeit (46 links, 46 rechts, vom Schild nach außen)
  * (64, 196)  72 x 60  was hinter dem Medaillon hervorragt (Mitte auf Mitte): gekreuzte Hämmer, Rabenschwingen, Sonnenkranz, Klingen
  * (140, 196) 28 x 32  die Spitze rechts am Rahmen (ab x = 231, Mitte auf Höhe der Leiste)

Aufruf: python3 tools/ruler_bars.py            schreibt textures/gui/boss_bar/ruler_<name>.png
        python3 tools/ruler_bars.py bild.png   nur eine Vorschau
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

from PIL import Image, ImageEnhance

sys.path.insert(0, str(Path(__file__).resolve().parent))

import bossbar_textures as bb  # noqa: E402
from bossbar_textures import (BAR_H, BAR_W, BAR_X, BAR_Y, EMB_R, EMB_X, EMB_Y, FRAME_H, FRAME_W, OUTLINE, _outline, c, hash01,  # noqa: E402
                              put)
from pixelart import CLEAR, hexc, mix  # noqa: E402

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/kingdomsatwar/textures/gui/boss_bar"

#: die Fenster der Standfestigkeit (muss zu BossBarRenderer.java passen): Zeile, Breite je Seite, Abstand zur Mitte
POISE_Y, POISE_W, POISE_GAP, POISE_H = BAR_Y + BAR_H + 5, 46, 11, 3
MID = BAR_X + BAR_W // 2

PALETTES = {
    # König Harald: dunkles Eisen mit Silber, Purpur
    "harald": dict(m0="#14131a", m1="#45444f", m2="#a9aab6", acc="#a06ae0", glow="#f0e2ff", deep="#150a22",
                   f0="#1e0e34", f1="#4e2a80", f2="#9a62dc", f3="#efe0ff",
                   gold="#d9b45a", gold_dark="#7c5a20", gold_light="#fff0b4",
                   steel="#a4a9b4", steel_dark="#50545f", steel_light="#eef1f6",
                   wood="#5e4027", wood_dark="#33210f", wood_light="#8d6640",
                   stone="#7d7f8a", stone_light="#b6b9c4", stone_dark="#4a4b56",
                   field="#5b2f96", field_light="#7c4cc0", field_dark="#3a1b66", charge="#eef0f6", charge_dark="#a9adbb",
                   fur="#8e9098", fur_light="#c8cad2", fur_dark="#55565f"),
    # Herzogin Morwen: schwarzes Eisen, Blutrot, Federn
    "morwen": dict(m0="#0d0a0d", m1="#3a343c", m2="#8d8490", acc="#e0444a", glow="#ffe0dc", deep="#200608",
                   f0="#2a0608", f1="#7a1418", f2="#d43a3c", f3="#ffd8cc",
                   gold="#c9ccd6", gold_dark="#5b5c68", gold_light="#ffffff",
                   steel="#9aa0ac", steel_dark="#474a55", steel_light="#e9edf4",
                   wood="#2c2024", wood_dark="#140d10", wood_light="#4c3a40",
                   feather="#1c1a22", feather_light="#464454", feather_dark="#0a090d", sheen="#5a5a86",
                   field="#a11c22", field_light="#cc3a3a", field_dark="#640d12", charge="#16141a", charge_dark="#000000"),
    # Fürst Kasimir: Gold, Bernstein
    "kasimir": dict(m0="#2a1606", m1="#8a5a18", m2="#f0c660", acc="#ffb62e", glow="#fff6cc", deep="#241002",
                    f0="#4a2204", f1="#b0640c", f2="#ffb62e", f3="#fff8d0",
                    gold="#f0c040", gold_dark="#94620e", gold_light="#fff4b0",
                    steel="#c9cdd2", steel_dark="#6c7079", steel_light="#ffffff",
                    wood="#7a2e14", wood_dark="#45160a", wood_light="#a8502a",
                    ray="#ffd24a", ray_dark="#c07a12", ray_light="#fff6bc",
                    field="#c4661a", field_light="#e58a34", field_dark="#813c0a", charge="#ffd850", charge_dark="#c98a14"),
    # Graf Ansgar: Silber, Grün, Schwanenweiß
    "ansgar": dict(m0="#18211f", m1="#6d7f7c", m2="#e2eceb", acc="#5fd08a", glow="#eafff2", deep="#06180e",
                   f0="#07301c", f1="#1c7a48", f2="#5cd08c", f3="#eafff0",
                   gold="#dfe8ea", gold_dark="#6f8084", gold_light="#ffffff",
                   steel="#c3d0d4", steel_dark="#66767c", steel_light="#ffffff",
                   wood="#28503c", wood_dark="#143022", wood_light="#3f7a5a",
                   feather="#e9eef0", feather_light="#ffffff", feather_dark="#a3b1b8",
                   reed="#4a8a50", reed_dark="#20502c", reed_light="#86c878", water="#3a9a8c", water_light="#a4ece0",
                   field="#2c7a48", field_light="#47a066", field_dark="#174c2a", charge="#f6f9fb", charge_dark="#b4c2ca"),
}

CHARGES = {
    "harald": (".........",
               ".#.#.#.#.",
               ".#######.",
               "..#####..",
               "..##o##..",
               "..#####..",
               "..#####..",
               "..#ooo#..",
               ".##ooo##."),
    "morwen": ("...###....",
               ".BB#o##...",
               "BB.####...",
               "...#####..",
               "..###o###.",
               "..###oo##.",
               "...###oo##",
               "....######",
               ".....#.###",
               "....##.#.#"),
    "kasimir": ("....#....",
                ".#..#..#.",
                "...###...",
                "..#####..",
                "#########",
                "..#####..",
                "...###...",
                ".#..#..#.",
                "....#...."),
    "ansgar": ("..###.....",
               ".##o#.....",
               "BB.##.....",
               "...##..##.",
               "..##..####",
               "..#..#####",
               ".##.####o#",
               ".#####oo#.",
               "..#######.",
               "...#####.."),
}

SHIELD_W, SHIELD_H = 17, 15
#: was hinter dem Medaillon hervorragt, und die Spitze rechts (eigene Felder der Textur, größer als der Rahmen)
BACK_W, BACK_H, TIP_W, TIP_H = 72, 60, 28, 32
BCX, BCY = BACK_W // 2, BACK_H // 2


def shield(name: str) -> Image.Image:
    """Der Wappenschild (17 x 15): Rand aus dem Metall der Leiste, das Feld in den Farben des Reichs, das Wappentier plastisch."""
    pal = PALETTES[name]
    g = {k: hexc(v) for k, v in pal.items()}
    img = Image.new("RGBA", (SHIELD_W, SHIELD_H), CLEAR)
    px = img.load()
    halves = [8, 8, 8, 8, 8, 8, 8, 8, 7, 7, 6, 5, 4, 2, 0]
    for y in range(SHIELD_H):
        h = halves[y]
        for dx in range(-h, h + 1):
            x = 8 + dx
            nxt = halves[y + 1] if y + 1 < SHIELD_H else -1
            rim = y == 0 or abs(dx) == h or abs(dx) > nxt
            inner = not rim and (y == 1 or abs(dx) >= h - 1 or abs(dx) > (halves[y + 2] if y + 2 < SHIELD_H else -1))
            if rim:
                col = OUTLINE
            elif inner:
                col = g["m2"] if (y == 1 or dx < 0) else g["m1"]
            else:
                t = y / SHIELD_H
                col = mix(g["field_light"], g["field_dark"], 0.15 + 0.75 * t + (0.08 if dx > 0 else 0.0))
            px[x, y] = col
    art = CHARGES[name]
    w = len(art[0])
    ox, oy = 8 - w // 2, 2 + (10 - len(art)) // 2
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            if ch == ".":
                continue
            x, y = ox + dx, oy + dy
            if not (0 <= x < SHIELD_W and 0 <= y < SHIELD_H) or px[x, y][3] == 0:
                continue
            up = dy > 0 and art[dy - 1][dx] != "."
            if ch == "o":
                col = g["field_dark"] if name != "morwen" else g["field_light"]
            elif ch == "B":
                col = hexc("#f0b030") if name != "ansgar" else hexc("#f08a30")
            else:
                col = g["charge"] if not up or dx < w * 0.45 else g["charge_dark"]
                if name == "morwen":
                    col = g["feather_light"] if not up else g["charge"]
            px[x, y] = col
    return img


def crown(name: str) -> Image.Image:
    """Die Krone des Rangs über dem Medaillon: König (hohe Zacken mit Kugeln), Herzogin (Blätter), Fürst (Bügel), Graf (Perlen)."""
    g = {k: hexc(v) for k, v in PALETTES[name].items()}
    gold, light, dark = hexc("#e8bc4a"), hexc("#fff2b4"), hexc("#8a5a14")
    if name == "ansgar":
        gold, light, dark = hexc("#d4dfe2"), hexc("#ffffff"), hexc("#74868c")
    if name == "morwen":
        gold, light, dark = hexc("#a9adb9"), hexc("#f4f6fa"), hexc("#4c4e5a")
    art = {
        "harald": ("........o........",
                   "...o...###...o...",
                   "o..#...#g#...#..o",
                   "#.###.#####.###.#",
                   "##g#####g#####g##",
                   ".###############.",
                   ".=g==g==g==g==g=.",
                   "..=============.."),
        "morwen": (".................",
                   "#.......#.......#",
                   "##.....###.....##",
                   ".##.#.##g##.#.##.",
                   ".####.#####.####.",
                   "..#############..",
                   "..=g==g=g=g==g=..",
                   "...===========..."),
        "kasimir": ("........#........",
                    ".......###.......",
                    "..#..#.#g#.#..#..",
                    "..##.#######.##..",
                    "#.####.###.####.#",
                    ".###############.",
                    ".=g=g==g=g==g=g=.",
                    "..=============.."),
        "ansgar": (".................",
                   ".................",
                   "o...o...o...o...o",
                   "#..###.###.###..#",
                   "##.#g#.#g#.#g#.##",
                   ".###############.",
                   ".=o==o==o==o==o=.",
                   "..=============.."),
    }[name]
    img = Image.new("RGBA", (19, 10), CLEAR)
    px = img.load()
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "g":
                col = g["acc"]
            elif ch == "o":
                col = hexc("#ffffff") if name in ("ansgar", "harald") else light
            elif ch == "=":
                col = mix(gold, dark, 0.35) if x < 11 else dark
            else:
                above = y > 0 and art[y - 1][x] != "."
                col = light if not above else gold if x < 11 else mix(gold, dark, 0.45)
            px[x + 1, y + 1] = col
    _outline(img, OUTLINE)
    return img


# =============================================================================================
# Waffen und Zierat
# =============================================================================================

def _shaft(layer: Image.Image, g: dict, x0: float, y0: float, dx: float, dy: float, n: int, keys=("wood_light", "wood"), bands=()) -> None:
    lp = layer.load()
    for k in range(n):
        x, y = x0 + dx * k, y0 + dy * k
        a, b = ("gold_light", "gold_dark") if k in bands else keys
        put(lp, layer, round(x), round(y), g[a])
        put(lp, layer, round(x) + 1, round(y), g[b])


def _art(layer: Image.Image, rows, x: int, y: int, colors: dict, flip: bool = False) -> None:
    lp = layer.load()
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch in colors:
                put(lp, layer, x + (len(row) - 1 - dx if flip else dx), y + dy, colors[ch])


def _hammer(layer: Image.Image, g: dict, s: int) -> None:
    """Ein Kriegshammer, schräg hinter dem Medaillon: der Kopf quer zum Schaft, vorn die Schlagfläche, hinten der Dorn."""
    lp = layer.load()
    ux, uy = s * 0.62, -0.785                                  # den Schaft hinauf
    vx, vy = -uy, ux                                           # quer dazu
    for y in range(BACK_H):
        for x in range(BACK_W):
            dx, dy = x + 0.5 - BCX, y + 0.5 - BCY
            along, across = dx * ux + dy * uy, (dx * vx + dy * vy) * s
            col = None
            if -29 < along < 22 and abs(across) < 1.15:
                col = g["gold"] if (round(along) % 9) < 2 or along < -26.5 else g["wood_light"] if across * s < 0 else g["wood"]
            if 21 < along < 30.5:
                if -7.5 < across < 6.5:
                    face = across > 4.2
                    col = g["steel_light"] if across > 5.4 or along > 29 else g["steel"] if face or along > 24.5 else g["steel_dark"]
                    if 1.0 < across + 2.2 < 4.0:
                        col = g["gold_light"] if along > 27 else g["gold"] if along > 24 else g["gold_dark"]
                elif -12.5 < across <= -7.5 and abs(along - 25.7) < (across + 13.0) * 0.62:
                    col = g["steel_light"] if along > 25.7 else g["steel_dark"]
            if col:
                put(lp, layer, x, y, col)


def back_harald(g: dict) -> Image.Image:
    out = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
    for s in (-1, 1):
        layer = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
        _hammer(layer, g, s)
        _outline(layer, OUTLINE)
        out.alpha_composite(layer)
    return out


def tip_harald(g: dict) -> Image.Image:
    """Ein Hammerkopf, der nach vorn schlägt."""
    img = Image.new("RGBA", (TIP_W, TIP_H), CLEAR)
    art = ("......sss...",
           "..ggs.sSSs..",
           "..gGSSSSSSs.",
           "sSgGSSSSSSs.",
           "sSgGSSdSSSss",
           "SSgGSdDdSSSs",
           "SSgGSSdSSSSd",
           "dSgGSSSSSSSd",
           "dSgGSSSSSSd.",
           "..gGSSSSSSd.",
           "..GGd.dSSd..",
           "......ddd...")
    _art(img, art, 1, TIP_H // 2 - 6, {"s": g["steel_light"], "S": g["steel"], "d": g["steel_dark"], "D": g["acc"], "g": g["gold_light"], "G": g["gold_dark"]})
    _outline(img, OUTLINE)
    return img


def deco_harald(img: Image.Image, pal: dict) -> None:
    """Auf der Oberkante die Mauer von Eisenmark: Zinnen, zwei Türme, dazwischen Fugen."""
    g = {k: hexc(v) for k, v in pal.items()}
    top = BAR_Y - 3
    walls = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    wp = walls.load()
    for x in range(BAR_X - 1, BAR_X + BAR_W + 1):
        if abs(x - MID) < 8:
            continue
        for y in range(top - 5, top):
            merlon = (x - BAR_X) % 8 < 5
            if y < top - 3 and not merlon:
                continue
            joint = (y - top) % 3 == 0 or ((x + (2 if (y - top) % 6 < 3 else 5)) % 7 == 0)
            col = g["stone_dark"] if joint else g["stone_light"] if y == top - 5 or (merlon and (x - BAR_X) % 8 == 0) else g["stone"]
            put(wp, walls, x, y, col)
    for tx in (BAR_X + 36, BAR_X + 145):
        for y in range(top - 13, top):
            half = 5 if y < top - 8 else 4
            for dx in range(-half, half + 1):
                if y < top - 11 and dx % 4 in (2, 3):
                    continue
                window = dx == 0 and top - 6 <= y <= top - 4
                col = g["field_light"] if window else g["stone_light"] if dx == -half or y == top - 13 else g["stone_dark"] if dx >= half - 1 or y == top - 8 \
                    else g["stone"] if hash01(tx + dx, y, 31) > 0.2 else g["stone_dark"]
                put(wp, walls, tx + dx, y, col)
    _outline(walls, OUTLINE)
    img.alpha_composite(walls)


def _feather(layer: Image.Image, g: dict, x0: float, y0: float, ang: float, length: float, width: float, bend: float = 0.0) -> None:
    """Eine Schwungfeder: Kiel hell, eine Seite dunkler, spitz zulaufend, leicht gebogen."""
    lp = layer.load()
    x, y, a = x0, y0, ang
    n = int(length * 2)
    for k in range(n):
        t = k / (n - 1)
        w = width * min(1.0, 0.55 + t) * max(0.0, 1.0 - max(0.0, t - 0.55) / 0.45) ** 0.6
        for o in range(-8, 9):
            d = o * 0.5
            if abs(d) > w:
                continue
            col = g["feather_light"] if abs(d) < 0.5 else mix(g["feather"], g["feather_light"], 0.35) if d < 0 else g["feather"] if (k // 3) % 2 else g["feather_dark"]
            put(lp, layer, int(x - math.sin(a) * d), int(y + math.cos(a) * d), col)
        x += math.cos(a) * 0.5
        y += math.sin(a) * 0.5
        a += bend / n


def back_morwen(g: dict) -> Image.Image:
    """Zwei gespreizte Rabenschwingen."""
    out = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
    for s in (-1, 1):
        for k in range(7):
            layer = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
            a = math.radians(-90 + s * (24 + k * 17))
            _feather(layer, g, BCX + math.cos(a) * 11, BCY + math.sin(a) * 11, a, (19, 22, 23, 22, 20, 17, 13)[k], 2.7, s * -0.5)
            _outline(layer, OUTLINE)
            out.alpha_composite(layer)
    return out


def tip_morwen(g: dict) -> Image.Image:
    """Ein Rabenkopf mit starkem Schnabel."""
    img = Image.new("RGBA", (TIP_W, TIP_H), CLEAR)
    art = ("....LLL#........",
           "..LLL#####......",
           ".LL########.....",
           "LL#####ee##bbb..",
           "L######eE##bbbb.",
           "###########bbbbb",
           "##########BBBBBb",
           "L########BBBB..B",
           "#L######BB......",
           ".#L####.........",
           "..##L#..........")
    _art(img, art, 1, TIP_H // 2 - 6, {"#": g["feather"], "L": g["feather_light"], "e": g["glow"], "E": g["acc"], "b": g["steel_light"], "B": g["steel_dark"]})
    _outline(img, OUTLINE)
    return img


def deco_morwen(img: Image.Image, pal: dict) -> None:
    """Über der Leiste liegt ihre Sense, darauf sitzen zwei Raben."""
    g = {k: hexc(v) for k, v in pal.items()}
    top = BAR_Y - 3
    layer = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    lp = layer.load()
    y = top - 3
    for x in range(BAR_X + 14, BAR_X + 176):
        if abs(x - MID) < 8:
            continue
        band = (x - BAR_X) % 26 < 2
        put(lp, layer, x, y, g["steel_light"] if band else g["wood_light"])
        put(lp, layer, x, y + 1, g["steel_dark"] if band else g["wood"])
    for k in range(44):                                        # das Blatt: ein Bogen nach oben, zur Spitze hin schmal
        t = k / 43
        x = BAR_X + 18 + k
        yy = y - round(9.6 * math.sin(t * 1.9))
        thick = max(1, round(5.4 * (1 - t) ** 0.75))
        for o in range(thick):
            put(lp, layer, x, yy + o, g["steel_light"] if o == 0 else g["steel"] if o < thick - 1 else g["steel_dark"])
    _outline(layer, OUTLINE)
    img.alpha_composite(layer)
    bird = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    art = ("...###.....",
           "BB##e##....",
           ".B#####....",
           "...######..",
           "...###LL##.",
           "...####LL##",
           "....###L###",
           ".....##..##",
           ".....f.f...")
    for x0, flip in ((BAR_X + 122, False), (BAR_X + 148, True)):
        _art(bird, art, x0, top - 11, {"#": g["feather"], "L": g["feather_light"], "e": g["acc"], "B": g["steel"], "f": g["steel_dark"]}, flip)
    _outline(bird, OUTLINE)
    img.alpha_composite(bird)


def _sunburst(img: Image.Image, g: dict, cx: float, cy: float, r0: float, straight: float, wavy: float, n: int, upper: bool = False) -> None:
    """Ein Kranz aus abwechselnd geraden und geflammten Strahlen."""
    layer = Image.new("RGBA", img.size, CLEAR)
    lp = layer.load()
    for y in range(img.height):
        for x in range(img.width):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = math.hypot(dx, dy)
            if r < r0 - 1.5 or r > max(straight, wavy) or (upper and dy > 0.6):
                continue
            a = (math.atan2(dy, dx) + math.pi / 2) / math.tau * n
            k = round(a)
            flame = k % 2 != 0
            reach = wavy if flame else straight
            f = (r - r0) / (reach - r0)
            if f > 1.0:
                continue
            bend = 0.17 * math.sin(r * 0.95) if flame else 0.0
            off = a - k - bend
            if abs(off) < 0.47 * max(0.0, 1.0 - f) ** 0.75:
                put(lp, layer, x, y, g["ray_light"] if off < 0 and not flame else g["ray"] if off < 0 or not flame else g["ray_dark"])
    _outline(layer, OUTLINE)
    img.alpha_composite(layer)


def back_kasimir(g: dict) -> Image.Image:
    out = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
    _sunburst(out, g, BCX, BCY, 19.0, 29.8, 27.0, 24)
    return out


def tip_kasimir(g: dict) -> Image.Image:
    """Eine Klinge seiner Doppelklinge."""
    img = Image.new("RGBA", (TIP_W, TIP_H), CLEAR)
    art = ("..GG................",
           ".gGG................",
           "..gGs...............",
           ".rgGSsss............",
           "..gGSSSSssss........",
           "ggGGSSSSSSSSssss....",
           "GrrGSLLLLLLLLLLLsss.",
           "ggGGSdddddddSSSSSSSs",
           "..gGSSSSSSSSSdddd...",
           ".rgGSSSddddd........",
           "..gGddd.............",
           ".gGG................",
           "..GG................")
    _art(img, art, 0, TIP_H // 2 - 7, {"G": g["gold"], "g": g["gold_light"], "r": g["acc"], "s": g["steel_light"], "S": g["steel"], "d": g["steel_dark"], "L": g["steel_light"]})
    _outline(img, OUTLINE)
    return img


def deco_kasimir(img: Image.Image, pal: dict) -> None:
    """Auf der Oberkante gehen zwei goldene Sonnen auf, dazwischen kleine Strahlen."""
    g = {k: hexc(v) for k, v in pal.items()}
    top = BAR_Y - 3
    rays = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    rp = rays.load()
    suns = (BAR_X + 36, BAR_X + 145)
    for i, cx in enumerate(range(BAR_X + 3, BAR_X + BAR_W - 1, 8)):
        if abs(cx - MID) < 10 or any(abs(cx - s) < 16 for s in suns):
            continue
        h = 5 if i % 2 else 3
        for k in range(h):
            half = 1.9 * (1 - k / h)
            for dx in range(-2, 3):
                if abs(dx) <= half:
                    put(rp, rays, cx + dx, top - 1 - k, g["ray_light"] if dx < 0 else g["ray"] if dx == 0 else g["ray_dark"])
    _outline(rays, OUTLINE)
    img.alpha_composite(rays)
    for cx in suns:
        upper = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
        _sunburst(upper, g, cx + 0.5, top, 7.2, 14.6, 12.4, 20, True)
        up = upper.load()
        for dy in range(-7, 1):
            for dx in range(-7, 8):
                r = math.hypot(dx, dy)
                if r <= 7.2:
                    col = g["ray_light"] if dx + dy < -6 else g["ray"] if r < 5.4 else g["ray_dark"]
                    if r > 6.3:
                        col = OUTLINE
                    put(up, upper, cx + dx, top + dy - 1, col)
        for ex in (-2, 2):                                      # das Gesicht der Sonne (Augen, darunter schon der Rahmen)
            put(up, upper, cx + ex, top - 4, g["m0"])
            put(up, upper, cx + ex, top - 3, g["m0"])
        put(up, upper, cx, top - 2, g["ray_dark"])
        img.alpha_composite(upper)


def back_ansgar(g: dict) -> Image.Image:
    """Zwei gekreuzte Silberklingen, Griffe unten."""
    out = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
    for s in (-1, 1):
        layer = Image.new("RGBA", (BACK_W, BACK_H), CLEAR)
        lp = layer.load()
        ux, uy = s * 0.70, -0.714
        vx, vy = -uy, ux
        for y in range(BACK_H):
            for x in range(BACK_W):
                dx, dy = x + 0.5 - BCX, y + 0.5 - BCY
                along, across = dx * ux + dy * uy, dx * vx + dy * vy
                col = None
                if -21 < along < 38:
                    w = 1.9 if along < 31 else 1.9 * (38 - along) / 7
                    if abs(across) < w:
                        col = g["steel_light"] if across * s < -0.3 else g["steel"] if abs(across) <= 0.5 else g["steel_dark"]
                if -23.5 < along <= -21 and abs(across) < 6.5:
                    col = g["gold_light"] if across * s < 0 else g["gold_dark"]
                if -31 < along <= -23.5 and abs(across) < 1.2:
                    col = g["wood_light"] if round(along) % 2 else g["wood"]
                if -34.5 < along <= -31 and abs(across) < 2.2:
                    col = g["acc"] if abs(across) < 1 and abs(along + 32.7) < 1 else g["gold"]
                if col:
                    put(lp, layer, x, y, col)
        _outline(layer, OUTLINE)
        out.alpha_composite(layer)
    return out


def tip_ansgar(g: dict) -> Image.Image:
    """Ein Schwanenflügel, der nach hinten ausschwingt."""
    img = Image.new("RGBA", (TIP_W, TIP_H), CLEAR)
    cy = TIP_H / 2
    for k, (deg, ln) in enumerate(((58, 11), (36, 15), (16, 18), (-2, 20), (-20, 21), (-38, 20))):
        layer = Image.new("RGBA", (TIP_W, TIP_H), CLEAR)
        a = math.radians(deg)
        _feather(layer, g, 1.5, cy + 0.5 - k * 0.5, a, ln, 2.3, -0.45)
        _outline(layer, OUTLINE)
        img.alpha_composite(layer)
    joint = Image.new("RGBA", (TIP_W, TIP_H), CLEAR)
    _art(joint, (".gGg.", "gGaGg", "Gaaag", "gGaGg", ".gGg."), 0, int(cy) - 3, {"g": g["gold_dark"], "G": g["gold_light"], "a": g["acc"]})
    _outline(joint, OUTLINE)
    img.alpha_composite(joint)
    return img


def deco_ansgar(img: Image.Image, pal: dict) -> None:
    """Auf der Oberkante Wasser und Schilf, darauf zwei Schwäne."""
    g = {k: hexc(v) for k, v in pal.items()}
    top = BAR_Y - 3
    deco = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    dp = deco.load()
    for i, x in enumerate(range(BAR_X + 3, BAR_X + BAR_W - 2, 5)):
        if abs(x - MID) < 9:
            continue
        h = 3 + round(5 * hash01(i, 5, 9))
        for k in range(h):
            lean = round(k * k * 0.03 * (1 if i % 2 else -1))
            put(dp, deco, x + lean, top - 1 - k, g["reed_light"] if k > h - 2 else g["reed"] if i % 3 else g["reed_dark"])
        if i % 3 == 0 and h > 5:
            for k in range(3):                                  # Rohrkolben
                put(dp, deco, x + round(h * h * 0.03 * (1 if i % 2 else -1)), top - 1 - h - k, hexc("#7a5230") if k < 2 else hexc("#a87a4a"))
    for x in range(BAR_X - 1, BAR_X + BAR_W + 1):               # kleine Wellen
        if abs(x - MID) >= 8:
            y = top - 1 - (1 if math.sin(x * 0.55) > 0.2 else 0)
            put(dp, deco, x, y, g["water_light"] if y < top - 1 else g["water"])
            if y < top - 1:
                put(dp, deco, x, top - 1, g["water"])
    _outline(deco, OUTLINE)
    img.alpha_composite(deco)
    swans = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    art = (".###.......",
           "B#e##......",
           "o..##...#..",
           "...##..###.",
           "..##..#####",
           "..##.####s#",
           ".###.###ss.",
           ".########s.",
           "..#######..")
    for x0, flip in ((BAR_X + 28, True), (BAR_X + 142, False)):
        _art(swans, art, x0, top - 10, {"#": g["feather_light"], "s": g["feather_dark"], "e": OUTLINE, "B": hexc("#f08a30"), "o": hexc("#c0621a")}, flip)
    _outline(swans, OUTLINE)
    img.alpha_composite(swans)


BACKS = {"harald": back_harald, "morwen": back_morwen, "kasimir": back_kasimir, "ansgar": back_ansgar}
TIPS = {"harald": tip_harald, "morwen": tip_morwen, "kasimir": tip_kasimir, "ansgar": tip_ansgar}


DECOS = {"harald": deco_harald, "morwen": deco_morwen, "kasimir": deco_kasimir, "ansgar": deco_ansgar}


def _poise_frame(img: Image.Image, g: dict) -> None:
    """Die beiden Fenster der Standfestigkeit: feiner Metallrahmen, außen läuft er in eine Spitze aus."""
    px = img.load()
    for side in (-1, 1):
        for y in range(POISE_Y - 2, POISE_Y + POISE_H + 2):
            for k in range(-1, POISE_W + 7):
                x = MID + side * (POISE_GAP + k) - (1 if side < 0 else 0)
                in_y = POISE_Y <= y < POISE_Y + POISE_H
                if k < POISE_W and in_y and k >= 0:
                    continue                                                        # das Fenster
                mid = POISE_Y + POISE_H // 2
                if k >= POISE_W + 1 and abs(y - mid) > (POISE_W + 6 - k) * 0.5:
                    continue
                rim = y in (POISE_Y - 2, POISE_Y + POISE_H + 1) or k >= POISE_W + 5 or (k >= POISE_W + 1 and abs(y - mid) > (POISE_W + 5 - k) * 0.5)
                put(px, img, x, y, OUTLINE if rim else g["m2"] if y < POISE_Y else g["m1"])


def post(name: str, img: Image.Image) -> None:
    pal = PALETTES[name]
    g = {k: hexc(v) for k, v in pal.items()}
    px = img.load()
    # Schmucknägel statt der Nieten
    x0, x1, y0, y1 = BAR_X - 3, BAR_X + BAR_W + 2, BAR_Y - 3, BAR_Y + BAR_H + 2
    for x in range(x0 + 9, x1 - 4, 22):
        if abs(x - MID) < 9:
            continue
        for y in (y0 + 1, y1 - 1):
            put(px, img, x - 1, y, g["gold_dark"])
            put(px, img, x, y, g["gold_light"])
            put(px, img, x + 1, y, g["gold"])
    sh = shield(name)
    img.alpha_composite(sh, (MID - SHIELD_W // 2, FRAME_H - SHIELD_H))
    img.alpha_composite(crown(name), (EMB_X - 10, 0))


def frame(name: str) -> Image.Image:
    bb.GEMS = (0.5,)
    pal = PALETTES[name]
    img = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    DECOS[name](img, pal)
    bb.frame_border(img, pal)
    _poise_frame(img, {k: hexc(v) for k, v in pal.items()})
    bb.emblem(img, pal)
    post(name, img)
    return img


# =============================================================================================
# Füllung
# =============================================================================================

def fill_value(name: str, x: int, y: int) -> float:
    tau = math.tau
    if name == "harald":                                   # behauene Quader mit hellen Fugenkanten
        row = y // 3
        u = (x + (row % 2) * 8) % 16
        if u == 0 or y % 3 == 2:
            return 0.22
        return 0.9 if u == 1 and y % 3 == 0 else 0.5 + 0.18 * hash01((x + (row % 2) * 8) // 16, row, 3) + 0.1 * math.sin(tau * x / 64)
    if name == "morwen":                                   # Gefieder: schräge Federn mit Kiel
        u = (x + y * 2) % 16
        v = (x - y * 2) % 16
        if u == 0:
            return 0.95
        return 0.35 + 0.3 * (1 - u / 16) + (0.16 if v < 3 else 0.0)
    if name == "kasimir":                                  # Sonnenstrahlen: abwechselnd gerade und geflammt
        k = (x // 16) % 2
        cx = (x % 16) - 8
        if k == 0:
            d = abs(cx) - (8 - y) * 0.55
        else:
            d = abs(cx + 1.6 * math.sin(y * 1.1)) - (8 - y) * 0.42
        if hash01(x, y, 77) > 0.982:
            return 1.0
        return 0.92 if d < 0 else 0.62 if d < 1.2 else 0.36
    # Wasser mit weißen Schaumkronen
    w = math.sin(tau * (x / 32 + 0.18 * math.sin(tau * x / 64))) * 1.7 + 4.0
    d = y - w
    if abs(d) < 0.7:
        return 0.98
    return 0.62 - 0.05 * d + 0.07 * math.sin(tau * (x / 16 + y / 5)) if d > 0 else 0.34


def fill_strip(name: str) -> Image.Image:
    pal = PALETTES[name]
    f0, f1, f2, f3 = (hexc(pal[k]) for k in ("f0", "f1", "f2", "f3"))
    img = Image.new("RGBA", (256, BAR_H), CLEAR)
    px = img.load()
    for y in range(BAR_H):
        top = 1.0 - y / (BAR_H - 1)
        for x in range(256):
            v = fill_value(name, x, y)
            col = mix(mix(f0, f1, 0.35 + 0.65 * top), f2, max(0.0, v - 0.3) * 1.25)
            if v > 0.85:
                col = mix(col, f3, (v - 0.85) / 0.15 * 0.8)
            if y == 1:
                col = mix(col, f3, 0.38)
            if y == BAR_H - 1:
                col = mix(col, f0, 0.55)
            px[x, y] = col
    return img


def empty_strip(name: str) -> Image.Image:
    deep = hexc(PALETTES[name]["deep"])
    img = Image.new("RGBA", (BAR_W, BAR_H), CLEAR)
    px = img.load()
    for y in range(BAR_H):
        for x in range(BAR_W):
            col = mix(OUTLINE, deep, (0.3 + 0.12 * fill_value(name, x, y)) * 1.7)
            px[x, y] = mix(col, OUTLINE, 0.6) if y == 0 else mix(col, deep, 0.5) if y == BAR_H - 1 else col
    return img


def poise_strip(name: str) -> Image.Image:
    """Zwei mal 46 x 3: links und rechts vom Schild (Stahl mit hellem Lauf, damit man sie nicht mit dem Leben verwechselt)."""
    g = {k: hexc(v) for k, v in PALETTES[name].items()}
    img = Image.new("RGBA", (POISE_W * 2, POISE_H), CLEAR)
    px = img.load()
    a, b = hexc("#f4f6fa"), hexc("#9aa4b4")
    for y in range(POISE_H):
        for x in range(POISE_W * 2):
            k = POISE_W - 1 - x if x < POISE_W else x - POISE_W
            col = mix(a, b, y / 2)
            if (k + y) % 6 == 0:
                col = mix(col, g["acc"], 0.55)
            px[x, y] = col
    return img


# =============================================================================================
# Bildnis
# =============================================================================================

FACE = {
    #        Drehung, Neigung, Abstand, Ziel (Modelleinheiten), Helligkeit
    "harald": (-26, 3, 2.35, (0.4, -5.2, 0), 1.12),
    "morwen": (-26, 3, 2.25, (0.3, -5.6, 0), 1.18),
    "kasimir": (-24, 3, 2.35, (0.2, -5.8, 0), 1.08),
    "ansgar": (-26, 3, 2.2, (0.2, -5.4, 0), 1.05),
}


def portrait(name: str, broken: bool = False) -> Image.Image:
    """Kopf und Schultern schräg von vorn, mit Tiefenpuffer gerendert (64 x 64, kreisrund, dunkle Kontur)."""
    import numpy as np

    from entitygen.paint import paint_model
    from entitygen.rulers import export
    from entitygen.stage import Mesh, Stage
    mod = export.module(name)
    m = export.model(name)
    variant = [v for v in mod.PALETTES if v.endswith("broken") == broken]
    variant = variant[0] if variant else next(iter(mod.PALETTES))
    tex, glow = paint_model(m, mod.materials(variant), mod.PALETTES[variant], seed=100, params={"variant": variant})
    yaw, pitch, dist, target, light = FACE[name]
    hidden = list(mod.WHOLE if broken else mod.BROKEN) + ["weapon_r", "weapon_l", "arm_r", "arm_l"]
    st = Stage(256, 256, 2)
    st.camera(yaw, pitch, dist, target, 30.0)
    st.draw(Mesh(m), tex, glow, hidden=hidden, light=light)
    a = np.clip(st.rgb, 0, 255).reshape(256, 2, 256, 2, 3).mean(axis=(1, 3)).astype(np.uint8)
    alpha = ((st.z > 0).reshape(256, 2, 256, 2).mean(axis=(1, 3)) * 255).astype(np.uint8)
    # Farbe am Rand nur aus der Figur (nicht vom Himmel)
    img = Image.fromarray(np.dstack([a, alpha]), "RGBA").resize((64, 64), Image.LANCZOS)
    img = ImageEnhance.Contrast(ImageEnhance.Color(img).enhance(1.12)).enhance(1.08)
    px = img.load()
    solid = [[px[x, y][3] > 140 and math.hypot(x - 31.5, y - 31.5) <= 29.5 for y in range(64)] for x in range(64)]
    out = Image.new("RGBA", (64, 64), CLEAR)
    op = out.load()
    for y in range(64):
        for x in range(64):
            if solid[x][y]:
                op[x, y] = px[x, y][:3] + (255,)
            elif math.hypot(x - 31.5, y - 31.5) <= 31.5 and any(0 <= x + dx < 64 and 0 <= y + dy < 64 and solid[x + dx][y + dy]
                                                                for dx in (-2, -1, 0, 1, 2) for dy in (-2, -1, 0, 1, 2) if abs(dx) + abs(dy) <= 3):
                op[x, y] = (10, 8, 12, 255)
    return out


BANNERS = {
    "harald": dict(trim="#d9b45a", trim_dark="#7c5a20", fabric="#2a1548"),
    "morwen": dict(trim="#a9adb9", trim_dark="#4c4e5a", fabric="#3a0a0e"),
    "kasimir": dict(trim="#f0c040", trim_dark="#94620e", fabric="#4a1e06"),
    "ansgar": dict(trim="#dfe8ea", trim_dark="#6f8084", fabric="#0e3420"),
}


def bossbar(name: str) -> Image.Image:
    key = "ruler_" + name
    bb.ELEMENTS[key] = PALETTES[name]
    bb.BANNER_COLORS[key] = BANNERS[name]
    img = Image.new("RGBA", (256, 256), CLEAR)
    fr = frame(name)
    img.alpha_composite(fr, (0, 0))
    img.alpha_composite(fill_strip(name), (0, 48))
    img.alpha_composite(empty_strip(name), (0, 58))
    img.alpha_composite(bb.trail_strip(key), (0, 68))
    img.alpha_composite(bb.shine_strip(), (184, 58))
    img.alpha_composite(bb.gem(PALETTES[name], False), (204, 58))
    img.alpha_composite(bb.gem(PALETTES[name], True), (214, 58))
    glow = bb.aura(key, fr)
    gp = glow.load()
    for side in (0, 1):                                    # nicht über den Fenstern der Standfestigkeit
        for y in range(POISE_H):
            for x in range(POISE_W):
                gp[(MID - POISE_GAP - POISE_W + x) if side == 0 else (MID + POISE_GAP + x), POISE_Y + y] = CLEAR
    img.alpha_composite(glow, (0, 80))
    img.alpha_composite(portrait(name), (0, 128))
    img.alpha_composite(bb.banner_tile(key), (64, 128))
    cap = bb.banner_cap(key)
    img.alpha_composite(cap, (80, 128))
    img.alpha_composite(cap.transpose(Image.FLIP_LEFT_RIGHT), (96, 128))
    img.alpha_composite(portrait(name, True), (0, 192))
    img.alpha_composite(poise_strip(name), (64, 192))
    g = {k: hexc(v) for k, v in PALETTES[name].items()}
    img.alpha_composite(BACKS[name](g), (64, 196))
    img.alpha_composite(TIPS[name](g), (140, 196))
    return img


def scene(tex: Image.Image, hp: float, poise: float) -> Image.Image:
    """Wie im Spiel zusammengesetzt (ohne den Namen)."""
    pad = 16                                                                       # links ragt die Verzierung über den Rahmen hinaus
    out = Image.new("RGBA", (FRAME_W + 2 * pad, 6 + 13 + FRAME_H + 10), (0, 0, 0, 0))
    whole, out = out, Image.new("RGBA", (FRAME_W, 6 + 13 + FRAME_H + 10), (0, 0, 0, 0))
    top = 6
    x0, x1 = MID - 56, MID + 56
    out.alpha_composite(tex.crop((80, 128, 96, 146)), (x0 - 16, top - 4))
    for x in range(x0, x1, 16):
        w = min(16, x1 - x)
        out.alpha_composite(tex.crop((64, 128, 64 + w, 143)), (x, top - 4))
    out.alpha_composite(tex.crop((96, 128, 112, 146)), (x1, top - 4))
    fy = top + 13
    out.alpha_composite(tex.crop((0, 58, BAR_W, 67)), (BAR_X, fy + BAR_Y))
    fill = round(BAR_W * hp)
    out.alpha_composite(tex.crop((0, 68, min(BAR_W, fill + 14), 77)), (BAR_X, fy + BAR_Y))
    out.alpha_composite(tex.crop((20, 48, 20 + fill, 57)), (BAR_X, fy + BAR_Y))
    px = out.load()
    for side in (0, 1):
        for y in range(POISE_H):
            for x in range(POISE_W):
                px[(MID - POISE_GAP - POISE_W + x) if side == 0 else (MID + POISE_GAP + x), fy + POISE_Y + y] = (16, 14, 18, 255)
    w = round(POISE_W * poise)
    if w:
        out.alpha_composite(tex.crop((64 + POISE_W - w, 192, 64 + POISE_W, 195)), (MID - POISE_GAP - w, fy + POISE_Y))
        out.alpha_composite(tex.crop((64 + POISE_W, 192, 64 + POISE_W + w, 195)), (MID + POISE_GAP, fy + POISE_Y))
    if hp < 0.5:
        out.alpha_composite(tex.crop((0, 80, FRAME_W, 80 + FRAME_H)), (0, fy))
    out.alpha_composite(tex.crop((0, 0, FRAME_W, FRAME_H)), (0, fy))
    p = tex.crop((0, 192 if hp < 0.5 else 128, 64, 256 if hp < 0.5 else 192)).resize((32, 32), Image.BILINEAR)
    out.alpha_composite(p, (EMB_X - 16, fy + EMB_Y - 16))
    out.alpha_composite(tex.crop((0, 0, 42, 10)), (0, fy))                          # die Krone sitzt vor dem Bildnis
    out.alpha_composite(tex.crop((214, 58, 223, 67) if hp < 0.5 else (204, 58, 213, 67)), (BAR_X + round(BAR_W * 0.5) - 4, fy + BAR_Y - 10))
    whole.alpha_composite(tex.crop((140, 196, 140 + TIP_W, 196 + TIP_H)), (pad + BAR_X + BAR_W + 1, fy + EMB_Y - TIP_H // 2))
    whole.alpha_composite(tex.crop((64, 196, 64 + BACK_W, 196 + BACK_H)), (pad + EMB_X - BCX, fy + EMB_Y - BCY))
    whole.alpha_composite(out, (pad, 0))
    return whole


def main() -> None:
    names = list(PALETTES)
    if len(sys.argv) > 1:
        only = sys.argv[2].split(",") if len(sys.argv) > 2 else names
        z = 3
        rows = []
        for n in only:
            tex = bossbar(n)
            rows.append([scene(tex, 0.78, 0.8), scene(tex, 0.36, 0.3)])
        w, h = rows[0][0].size
        out = Image.new("RGBA", (2 * (w * z + 16) + 16, len(rows) * (h * z + 16) + 16), (70, 92, 76, 255))
        for j, row in enumerate(rows):
            for i, s in enumerate(row):
                out.alpha_composite(s.resize((w * z, h * z), Image.NEAREST), (16 + i * (w * z + 16), 16 + j * (h * z + 16)))
        out.convert("RGB").save(sys.argv[1])
        return
    OUT.mkdir(parents=True, exist_ok=True)
    for n in names:
        bossbar(n).save(OUT / f"ruler_{n}.png")
        print("ruler_" + n)


if __name__ == "__main__":
    main()
