#!/usr/bin/env python3
"""
Bilder der Glasbläserei (3.2.14), alles selbst gezeichnet:

  * die Buntglasfenster: zwölf Muster, je drei Schichten zu 16 x 16 (textures/block/window/<muster>_{ground,figure,lead}.png)
    und die Bleikante der Scheibe (window/edge.png);
  * der Glasbläsertisch: die Glut im Ofen, das fertige Fensterchen auf dem Gestell samt zwei Glastafeln, der verrußte Schornstein
    (textures/block/glass_bench_{glow,panel,soot}.png);
  * die Glasmacherpfeife (textures/item/glass_pipe.png): ein Eisenrohr mit hölzernem Mundstück, vorn glüht der Glasposten;
  * das Fenster des Tischs (textures/gui/glass_bench.png, 256 x 256): die Tafel 176 x 166, die Knöpfe der Muster und die
    Schattenbilder der leeren Plätze.

Ein Muster ist eine Zeichenkarte (16 Zeilen zu 16 Zeichen, außen immer Blei):
  #  Blei (oben und links im Licht, unten und rechts im Schatten – wie beim Bleiglas der Siedlung)
  .  Grundglas – im Spiel in der Grundfarbe getönt (Schicht „ground“)
  o  Motivglas – im Spiel in der Motivfarbe getönt (Schicht „figure“)
  y  Goldglas (fest, nicht getönt; liegt mit dem Blei in der Schicht „lead“)
  w  Klarglas, fast weiß (fest)
Die Formen wurden als Umrisse gezeichnet; das Blei um jedes Stück ergab sich daraus (jedes Glas, das an Grundglas stößt, bekam eine
Bleirute). Die getönten Schichten sind grau – das Spiel färbt sie mit der Farbe des Farbstoffs. Das Glas ist halb durchsichtig und
leicht ungleichmäßig wie mundgeblasenes Glas: am Blei etwas dunkler, an der Licht-Kante etwas heller, hier und da ein Bläschen.

Lage im Fensterbild (muss zu GlassBenchScreen.java passen):
    Tafel (0, 0) 176 x 166 · Schattenbilder (176, 0) Scheibe, (192, 0) Grundfarbe, (208, 0) Motivfarbe, je 16 x 16 ·
    Knöpfe (0, 166) frei, (18, 166) unter der Maus, (36, 166) gewählt, je 18 x 18

Aufruf (aus dem Projektordner):
    python3 tools/glass_textures.py              # schreibt alle Bilder
    python3 tools/glass_textures.py --preview D  # nur eine Vorschau nach D (Muster in sechs Farbpaaren, Tisch, Pfeife, Fenster)
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"

# =============================================================================
# Die Muster (Reihenfolge wie WindowPattern.java)
# =============================================================================

PATTERNS: dict[str, list[str]] = {
    # Rosette: eine Blüte aus zwei Kränzen, goldene Nabe, hier und da ein weißes Blatt
    "rose": [
        "################",
        "#..............#",
        "#.....####.....#",
        "#...##oooo##...#",
        "#..#oo#ww#oo#..#",
        "#..#o#oooo#o#..#",
        "#.#o#oo##oo#o#.#",
        "#.#owo#yy#owo#.#",
        "#.#owo#yy#owo#.#",
        "#.#o#oo##oo#o#.#",
        "#..#o#oooo#o#..#",
        "#..#oo#ww#oo#..#",
        "#...##oooo##...#",
        "#.....####.....#",
        "#..............#",
        "################",
    ],
    # Lilie: die Wappenlilie – Mittelblatt, zwei eingerollte Seitenblätter, goldenes Band, kleiner Fuß
    "lily": [
        "################",
        "#......##......#",
        "#.....#oo#.....#",
        "#....#oooo#....#",
        "#....#oooo#....#",
        "#.##.#oooo#.##.#",
        "##oo#.#oo#.#oo##",
        "#oooo##oo##oooo#",
        "#o##oo#oo#oo##o#",
        "#o#.#o#oo#o#.#o#",
        "##.#yyyyyyyy#.##",
        "#...#o#oo#o#...#",
        "#..#oo#oo#oo#..#",
        "#...###oo###...#",
        "#......##......#",
        "################",
    ],
    # Baum: runde Krone, goldener Stamm (seit 1.1; die Kennung heißt noch „cross“, denn sie steht in alten Welten)
    "cross": [
        "################",
        "#.....####.....#",
        "#...##oooo##...#",
        "#..#oooooooo#..#",
        "#.#oooo#ooooo#.#",
        "#.#ooooooo#oo#.#",
        "#.#o#oooooooo#.#",
        "#.#ooooo#oooo#.#",
        "#..#oooooooo#..#",
        "#...########...#",
        "#.....#yy#.....#",
        "#.....#yy#.....#",
        "#.....#yy#.....#",
        "#....#yyyy#....#",
        "#....######....#",
        "################",
    ],
    # Wappen: ein Schild in zwei Farben, darüber ein goldener Schrägbalken
    "shield": [
        "################",
        "#..............#",
        "#..##########..#",
        "#.#yy#ooooooo#.#",
        "#.#yyy#oooooo#.#",
        "#.##yyy#ooooo#.#",
        "#.#w#yyy#oooo#.#",
        "#.#ww#yyy#ooo#.#",
        "#.#www#yyy#oo#.#",
        "#.#wwww#yyy#o#.#",
        "#.#wwwww#yyy##.#",
        "#..#wwwww#yy#..#",
        "#...#wwwww##...#",
        "#....##ww##....#",
        "#......##......#",
        "################",
    ],
    # Stern: acht Strahlen, goldene Mitte
    "star": [
        "################",
        "#......##......#",
        "#..#..#oo#..#..#",
        "#.#o#.#oo#.#o#.#",
        "#..#o##oo##o#..#",
        "#...#o#oo#o#...#",
        "#.####oooo####.#",
        "##oooooyyooooo##",
        "##oooooyyooooo##",
        "#.####oooo####.#",
        "#...#o#oo#o#...#",
        "#..#o##oo##o#..#",
        "#.#o#.#oo#.#o#.#",
        "#..#..#oo#..#..#",
        "#......##......#",
        "################",
    ],
    # Sonne: goldene Scheibe, ringsum kurze Strahlen
    "sun": [
        "################",
        "#......##......#",
        "#..#..#oo#..#..#",
        "#.#o#.#oo#.#o#.#",
        "#..#o#.##.#o#..#",
        "#...#.#yy#.#...#",
        "#.##.#yyyy#.##.#",
        "##oo#yyyyyy#oo##",
        "##oo#yyyyyy#oo##",
        "#.##.#yyyy#.##.#",
        "#...#.#yy#.#...#",
        "#..#o#.##.#o#..#",
        "#.#o#.#oo#.#o#.#",
        "#..#..#oo#..#..#",
        "#......##......#",
        "################",
    ],
    # Mond: eine Sichel, davor eine weiße Wolke (kein Stern im Bogen: Halbmond mit Stern ist ein religiöses Zeichen)
    "moon": [
        "################",
        "#.....####.....#",
        "#...##oooo#....#",
        "#..#oooooo#....#",
        "#.#ooooo##.....#",
        "#.#oooo#.......#",
        "##oooo#........#",
        "##oooo#...##...#",
        "##oooo#..#ww#..#",
        "##oooo###wwww#.#",
        "#.#ooo#wwwwwww##",
        "#.#ooo#wwwwwwww#",
        "#..#oo#wwwwwww##",
        "#...##########.#",
        "#......##......#",
        "################",
    ],
    # Krone: golden, mit Perlen und Edelsteinen in der Motivfarbe, darunter das Kissen
    "crown": [
        "################",
        "#..............#",
        "#......##......#",
        "#..#..#ww#..#..#",
        "#.#w#.#yy#.#w#.#",
        "#.#y##yyyy##y#.#",
        "#.#yy#yyyy#yy#.#",
        "#.#yyyyyyyyyy#.#",
        "#.#yoyyooyyoy#.#",
        "#.#yyyyyyyyyy#.#",
        "#.#yyyyyyyyyy#.#",
        "#..##########..#",
        "#.#oooooooooo#.#",
        "#.#oooooooooo#.#",
        "#..##########..#",
        "################",
    ],
    # Drache: ein Drachenkopf im Profil – Horn, goldenes Auge, offener Rachen mit weißen Zähnen
    "dragon": [
        "################",
        "#..........##..#",
        "#........##oo#.#",
        "#.....###ooo#..#",
        "#...##ooooo#...#",
        "#.##oooooooo#..#",
        "##ooooowoooo#..#",
        "#oooooooooooo#.#",
        "#w#w#w##ooooo#.#",
        "########oooooo##",
        "##w#w#ooooooooo#",
        "#ooooooooooooo##",
        "#######ooooooo##",
        "#......##ooooo##",
        "#........#oooo##",
        "################",
    ],
    # Schwert: weiße Klinge, goldene Parierstange und Knauf, der Griff in der Motivfarbe; es liegt schräg wie auf dem Banner
    # (aufrecht wirkt es wie ein umgedrehtes Kreuz)
    "sword": [
        "################",
        "#...........##.#",
        "#..........#ww##",
        "#.........#www##",
        "#...##...#www#.#",
        "#..#yy#.#www#..#",
        "#..#yyy#www#...#",
        "#...#yyyww#....#",
        "#....#yyy#.....#",
        "#...#ooyyy#....#",
        "#..#ooo#yyy#...#",
        "#.#ooo#.#yy#...#",
        "##yyo#...##....#",
        "##yy#..........#",
        "#.##...........#",
        "################",
    ],
    # Rauten: ein Rautengitter, die Rauten im Wechsel in Grund- und Motivfarbe
    "lozenge": [
        "################",
        "#o#..#oooo#..#o#",
        "##....#oo#....##",
        "#......##......#",
        "#......##......#",
        "##....#oo#....##",
        "#o#..#oooo#..#o#",
        "#oo##oooooo##oo#",
        "#oo##oooooo##oo#",
        "#o#..#oooo#..#o#",
        "##....#oo#....##",
        "#......##......#",
        "#......##......#",
        "##....#oo#....##",
        "#o#..#oooo#..#o#",
        "################",
    ],
    # Rahmen: schlichtes Grundglas mit einer Borte in der Motivfarbe – zum Füllen großer Fenster rings um die Bilder
    "frame": [
        "################",
        "#oooooooooooooo#",
        "#o############o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o#..........#o#",
        "#o############o#",
        "#oooooooooooooo#",
        "################",
    ],
}

ORDER = ["rose", "lily", "cross", "shield", "star", "sun", "moon", "crown", "dragon", "sword", "lozenge", "frame"]

# =============================================================================
# Farben
# =============================================================================

#: Blei wie beim Bleiglas der Siedlung: hell im Licht, dunkel im Schatten
LEAD_LIGHT = (0x66, 0x6B, 0x74, 255)
LEAD = (0x47, 0x4C, 0x55, 255)
LEAD_DARK = (0x33, 0x37, 0x3E, 255)
GOLD = [(0xC8, 0x8E, 0x2C), (0xDE, 0xAE, 0x44), (0xF0, 0xCC, 0x68), (0xFA, 0xE4, 0x9A)]
WHITE = [(0xD4, 0xDE, 0xE0), (0xE4, 0xEC, 0xEC), (0xF2, 0xF6, 0xF4), (0xFC, 0xFE, 0xFA)]
ALPHA = 172          # getöntes Glas
ALPHA_GOLD = 200
ALPHA_WHITE = 150

DYES = {
    "white": (0xF9, 0xFF, 0xFE), "orange": (0xF9, 0x80, 0x1D), "magenta": (0xC7, 0x4E, 0xBD), "light_blue": (0x3A, 0xB3, 0xDA),
    "yellow": (0xFE, 0xD8, 0x3D), "lime": (0x80, 0xC7, 0x1F), "pink": (0xF3, 0x8B, 0xAA), "gray": (0x47, 0x4F, 0x52),
    "light_gray": (0x9D, 0x9D, 0x97), "cyan": (0x16, 0x9C, 0x9C), "purple": (0x89, 0x32, 0xB8), "blue": (0x3C, 0x44, 0xAA),
    "brown": (0x83, 0x54, 0x32), "green": (0x5E, 0x7C, 0x16), "red": (0xB0, 0x2E, 0x26), "black": (0x1D, 0x1D, 0x21),
}


def check(name: str, grid: list[str]) -> None:
    assert len(grid) == 16, f"{name}: {len(grid)} Zeilen"
    for y, row in enumerate(grid):
        assert len(row) == 16, f"{name}: Zeile {y} hat {len(row)} Zeichen"
        assert set(row) <= set("#.oyw"), f"{name}: unbekanntes Zeichen in Zeile {y}: {row}"
        if y in (0, 15):
            assert row == "#" * 16, f"{name}: Rand in Zeile {y}"
        else:
            assert row[0] == "#" and row[15] == "#", f"{name}: Rand in Zeile {y}"


def lead_color(grid: list[str], x: int, y: int):
    """Die Bleirute: der Rahmen oben und links hell, unten und rechts dunkel; innen hell, wo Glas darüber oder links davon liegt."""
    if y == 0 or x == 0:
        return LEAD_LIGHT
    if y == 15 or x == 15:
        return LEAD_DARK
    if grid[y - 1][x] != "#" or grid[y][x - 1] != "#":
        return LEAD_LIGHT
    if grid[y + 1][x] != "#" or grid[y][x + 1] != "#":
        return LEAD_DARK
    return LEAD


def light(grid: list[str], x: int, y: int) -> float:
    """Wie hell das Glas hier ist: am Blei etwas dunkler, an der Lichtkante (Blei unten/rechts davon) etwas heller."""
    c = grid[y][x]
    near = sum(1 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if grid[y + dy][x + dx] != c)
    value = 1.0 - 0.06 * near
    if grid[y - 1][x] == "#" and grid[y][x - 1] == "#":
        value += 0.06
    return value


def layers(name: str, grid: list[str]) -> dict[str, Image.Image]:
    rnd = random.Random("glass:" + name)
    out = {k: Image.new("RGBA", (16, 16), (0, 0, 0, 0)) for k in ("ground", "figure", "lead")}
    for y in range(16):
        for x in range(16):
            c = grid[y][x]
            if c == "#":
                out["lead"].putpixel((x, y), lead_color(grid, x, y))
                continue
            value = light(grid, x, y) + rnd.uniform(-0.035, 0.035)
            bubble = rnd.random() < 0.05
            if c in ".o":
                v = round(max(0, min(255, 226 * value + (22 if bubble else 0))))
                out["ground" if c == "." else "figure"].putpixel((x, y), (v, v, v, ALPHA))
            else:
                ramp = GOLD if c == "y" else WHITE
                i = 3 if bubble else 2 if value > 1.0 else 1 if value > 0.9 else 0
                r, g, b = ramp[i]
                out["lead"].putpixel((x, y), (r, g, b, ALPHA_GOLD if c == "y" else ALPHA_WHITE))
    return out


def edge() -> Image.Image:
    """Die Kante der Scheibe (oben, unten, an den Seiten; je einen Pixel breit): blankes Blei, leicht fleckig."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = hash01(x, y, 13)
            img.putpixel((x, y), (0x58, 0x5D, 0x66, 255) if v > 0.7 else (0x4E, 0x53, 0x5C, 255) if v > 0.25 else LEAD)
    return img


def tint(img: Image.Image, rgb) -> Image.Image:
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = img.getpixel((x, y))
            if a:
                out.putpixel((x, y), (r * rgb[0] // 255, g * rgb[1] // 255, b * rgb[2] // 255, a))
    return out


def window(parts: dict[str, Image.Image], ground: str, figure: str) -> Image.Image:
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    out.alpha_composite(tint(parts["ground"], DYES[ground]))
    out.alpha_composite(tint(parts["figure"], DYES[figure]))
    out.alpha_composite(parts["lead"])
    return out


# =============================================================================
# Der Glasbläsertisch
# =============================================================================

def hash01(*a) -> float:
    h = 2166136261
    for v in a:
        h = ((h ^ (int(v) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 13
    h = (h * 1274126177) & 0xFFFFFFFF
    return (h & 0xFFFF) / 0xFFFF


GLOW = [(0x5A, 0x12, 0x06), (0x92, 0x26, 0x0A), (0xC8, 0x44, 0x12), (0xEC, 0x76, 0x1E), (0xFF, 0xA8, 0x34), (0xFF, 0xD2, 0x60),
        (0xFF, 0xF0, 0xB4)]


def bench_glow() -> Image.Image:
    """Die Glut im Ofen: hinten weißgelb, zu den Rändern rot; unten liegt die Glut in Klumpen."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            dx, dy = (x - 7.5) / 8.0, (y - 9.0) / 8.0
            heat = 1.0 - (dx * dx + dy * dy) ** 0.5 * 0.8
            heat += (hash01(x // 2, y // 2, 7) - 0.5) * 0.35 + (hash01(x, y, 11) - 0.5) * 0.12
            if y >= 12:   # Glutbett
                heat = 0.35 + 0.5 * hash01(x // 2, y, 3)
            i = max(0, min(6, round(heat * 6.4)))
            img.putpixel((x, y), GLOW[i] + (255,))
    return img


def bench_panel() -> Image.Image:
    """
    Oben links (8 x 8) das fertige Fensterchen auf dem Gestell: eine kleine Rosette in Rot auf Blau, golden in der Mitte.
    Daneben zwei Glastafeln (je 4 x 4, blau und rot) und Gold (4 x 4) für die Tafeln auf dem Tisch.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    art = [
        "########",
        "#..oo..#",
        "#..oo..#",
        "#ooyyoo#",
        "#ooyyoo#",
        "#..oo..#",
        "#..oo..#",
        "########",
    ]
    blue, red = DYES["blue"], DYES["red"]
    for y, row in enumerate(art):
        for x, c in enumerate(row):
            n = hash01(x, y, 5) * 0.12
            if c == "#":
                col = LEAD_LIGHT[:3] if (x == 0 or y == 0) else LEAD_DARK[:3] if (x == 7 or y == 7) else LEAD[:3]
            elif c == "y":
                col = GOLD[2]
            else:
                base = blue if c == "." else red
                f = 0.78 + n + (0.12 if (x + y) % 5 == 0 else 0)
                col = tuple(min(255, round(base[i] * f + 18)) for i in range(3))
            img.putpixel((x, y), col + (255,))
    for (ox, base) in ((8, blue), (12, red)):
        for y in range(4):
            for x in range(4):
                f = 0.85 + hash01(ox + x, y, 9) * 0.15 + (0.15 if x + y == 1 else 0)
                img.putpixel((ox + x, y), tuple(min(255, round(base[i] * f + 24)) for i in range(3)) + (255,))
    for y in range(4):
        for x in range(4):
            img.putpixel((8 + x, 4 + y), GOLD[1 + (x + y) % 3] + (255,))
    return img


def bench_soot() -> Image.Image:
    """Oben auf dem Schornstein: ein Rand aus Ziegeln, innen Ruß mit ein paar Glutfunken."""
    img = Image.new("RGBA", (16, 16))
    brick = [(0x6E, 0x34, 0x26), (0x8E, 0x48, 0x34), (0xA8, 0x5C, 0x44)]
    for y in range(16):
        for x in range(16):
            rim = x < 3 or y < 3 or x > 12 or y > 12
            if rim:
                mortar = (y % 4 == 3) or ((x + (4 if (y // 4) % 2 else 0)) % 8 == 7)
                col = (0x7A, 0x70, 0x66) if mortar else brick[int(hash01(x // 4, y // 4, 2) * 2.99)]
            else:
                v = 0.6 + hash01(x, y, 4) * 0.4
                col = (round(0x1C * v), round(0x18 * v), round(0x16 * v))
                if hash01(x, y, 8) > 0.93:
                    col = GLOW[3]
            img.putpixel((x, y), col + (255,))
    return img


# =============================================================================
# Die Glasmacherpfeife
# =============================================================================

def glass_pipe() -> Image.Image:
    """Diagonal wie ein Werkzeug: unten links das Mundstück aus Holz, ein langes Eisenrohr, oben rechts der glühende Glasposten."""
    s = st.Spr()
    # Rohr: zwei Pixel breit, oben hell, unten dunkel
    for i in range(8):
        x, y = 3 + i, 12 - i
        s.set(x, y, ("A", 5))
        s.set(x + 1, y, ("A", 3))
    # Mundstück (Holz) am unteren Ende, etwas dicker
    for (x, y, lvl) in ((1, 14, 4), (2, 14, 3), (1, 13, 5), (2, 13, 4), (3, 13, 3), (2, 12, 5), (3, 12, 4)):
        s.set(x, y, ("B", lvl))
    s.set(4, 12, ("B", 3))
    # Glasposten: eine glühende Kugel
    for (x, y) in st.ellipse(12.2, 3.6, 2.7, 2.6):
        d = ((x + 0.5 - 11.6) ** 2 + (y + 0.5 - 3.0) ** 2) ** 0.5
        lvl = 6 if d < 1.0 else 5 if d < 1.9 else 4 if d < 2.6 else 3
        s.set(x, y, ("C", lvl))
    s = s.outline(light=1, dark=0, prefer=("C", "A", "B"))
    ramps = {
        "A": st.ramp("#8c929c", dark=0.2, light=0.9),
        "B": st.ramp("#8a5a32", dark=0.2, light=0.82),
        "C": st.fixed("#5a1206", "#92260a", "#c84412", "#ec761e", "#ffa834", "#ffd260", "#fff0b4"),
    }
    return s.image(ramps)


# =============================================================================
# Das Fenster des Tischs
# =============================================================================

PANEL = (0xC6, 0xC6, 0xC6, 255)
HIGHLIGHT = (0xFF, 0xFF, 0xFF, 255)
SHADOW = (0x55, 0x55, 0x55, 255)
SLOT = (0x8B, 0x8B, 0x8B, 255)
SLOT_DARK = (0x37, 0x37, 0x37, 255)
BLACK = (0, 0, 0, 255)


def rect(img, x0, y0, w, h, col):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            img.putpixel((x, y), col)


def sunken(img, x, y, w, h, fill=SLOT):
    """Ein eingelassenes Feld (wie ein Platz für Gegenstände): oben/links dunkel, unten/rechts hell."""
    rect(img, x, y, w, h, fill)
    rect(img, x, y, w - 1, 1, SLOT_DARK)
    rect(img, x, y, 1, h - 1, SLOT_DARK)
    rect(img, x + 1, y + h - 1, w - 1, 1, HIGHLIGHT)
    rect(img, x + w - 1, y + 1, 1, h - 1, HIGHLIGHT)


def raised(img, x, y, w, h, fill, light=HIGHLIGHT, dark=SHADOW, border=BLACK):
    rect(img, x, y, w, h, border)
    rect(img, x + 1, y + 1, w - 2, h - 2, fill)
    rect(img, x + 1, y + 1, w - 3, 1, light)
    rect(img, x + 1, y + 1, 1, h - 3, light)
    rect(img, x + 2, y + h - 2, w - 3, 1, dark)
    rect(img, x + w - 2, y + 2, 1, h - 3, dark)


def panel(w: int, h: int) -> Image.Image:
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    rect(img, 1, 1, w - 2, h - 2, PANEL)
    rect(img, 2, 0, w - 4, 1, BLACK)
    rect(img, 2, h - 1, w - 4, 1, BLACK)
    rect(img, 0, 2, 1, h - 4, BLACK)
    rect(img, w - 1, 2, 1, h - 4, BLACK)
    for (cx, cy) in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        img.putpixel((cx, cy), BLACK)
    rect(img, 2, 1, w - 5, 2, HIGHLIGHT)
    rect(img, 1, 2, 2, h - 5, HIGHLIGHT)
    rect(img, 3, h - 3, w - 5, 2, SHADOW)
    rect(img, w - 3, 3, 2, h - 5, SHADOW)
    img.putpixel((3, 3), HIGHLIGHT)
    img.putpixel((w - 4, h - 4), SHADOW)
    return img


def arrow(img, x0, y0):
    """Ein Pfeil nach rechts (14 x 11), hell mit dunklem Rand."""
    shape = [
        "........#.....",
        "........##....",
        "........#w#...",
        "#########ww#..",
        "#wwwwwwwwwww#.",
        "#wwwwwwwwwwww#",
        "#wwwwwwwwwww#.",
        "#########ww#..",
        "........#w#...",
        "........##....",
        "........#.....",
    ]
    for y, row in enumerate(shape):
        for x, c in enumerate(row):
            if c == "#":
                img.putpixel((x0 + x, y0 + y), SHADOW)
            elif c == "w":
                img.putpixel((x0 + x, y0 + y), (0xE8, 0xE8, 0xE8, 255))


def ghost(kind: str) -> Image.Image:
    """Schattenbilder der leeren Plätze: eine Scheibe, die Grundfarbe (volles Feld), die Motivfarbe (ein Stern im Rahmen)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    c = (0x37, 0x37, 0x37, 110)
    if kind == "pane":
        for y in range(1, 15):
            for x in range(3, 13):
                rim = x in (3, 12) or y in (1, 14)
                bar = x in (7, 8) or y == 7
                if rim or bar:
                    img.putpixel((x, y), c)
        return img
    star = {(7, 4), (8, 4), (6, 6), (7, 5), (8, 5), (9, 6), (5, 7), (6, 7), (7, 6), (8, 6), (9, 7), (10, 7), (4, 7), (11, 7),
            (5, 8), (6, 8), (7, 7), (8, 7), (9, 8), (10, 8), (4, 8), (11, 8), (7, 8), (8, 8), (6, 9), (7, 9), (8, 9), (9, 9),
            (6, 10), (9, 10), (5, 11), (10, 11), (7, 10), (8, 10)}
    for y in range(2, 14):
        for x in range(2, 14):
            rim = x in (2, 13) or y in (2, 13)
            inside = (x, y) in star
            if kind == "ground" and (rim or not inside):
                img.putpixel((x, y), c)
            elif kind == "figure" and (rim or inside):
                img.putpixel((x, y), c)
    return img


def gui() -> Image.Image:
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    img.alpha_composite(panel(176, 166), (0, 0))
    base = img.crop((0, 0, 176, 166))
    # Plätze: Scheiben, Grund- und Motivfarbe
    sunken(base, 16, 18, 18, 18)
    sunken(base, 7, 44, 18, 18)
    sunken(base, 25, 44, 18, 18)
    # die Musterwahl: 4 x 3 Knöpfe in einem eingelassenen Feld
    sunken(base, 48, 14, 74, 56, (0x6E, 0x6E, 0x6E, 255))
    arrow(base, 126, 37)
    # das große Ergebnisfeld
    sunken(base, 139, 30, 26, 26)
    # Inventar
    for row in range(3):
        for col in range(9):
            sunken(base, 7 + col * 18, 83 + row * 18, 18, 18)
    for col in range(9):
        sunken(base, 7 + col * 18, 141, 18, 18)
    img.paste(base, (0, 0))
    img.alpha_composite(ghost("pane"), (176, 0))
    img.alpha_composite(ghost("ground"), (192, 0))
    img.alpha_composite(ghost("figure"), (208, 0))
    # Knöpfe der Muster: frei, unter der Maus, gewählt
    raised(img, 0, 166, 18, 18, PANEL)
    raised(img, 18, 166, 18, 18, (0xDE, 0xDE, 0xDE, 255))
    raised(img, 36, 166, 18, 18, (0x8C, 0xA8, 0xD2, 255), light=(0xC8, 0xDA, 0xF4, 255), dark=(0x4A, 0x62, 0x8E, 255),
           border=(0x1C, 0x2A, 0x48, 255))
    return img


# =============================================================================
# Ausgabe
# =============================================================================

PAIRS = [("blue", "red"), ("red", "yellow"), ("light_blue", "white"), ("green", "orange"), ("purple", "yellow"), ("cyan", "magenta")]


def images() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    for name in ORDER:
        grid = PATTERNS[name]
        check(name, grid)
        for layer, img in layers(name, grid).items():
            out[f"block/window/{name}_{layer}"] = img
    out["block/window/edge"] = edge()
    out["block/glass_bench_glow"] = bench_glow()
    out["block/glass_bench_panel"] = bench_panel()
    out["block/glass_bench_soot"] = bench_soot()
    out["item/glass_pipe"] = glass_pipe()
    out["gui/glass_bench"] = gui()
    return out


def preview(all_images: dict[str, Image.Image], target: str) -> None:
    scale = 6
    cell = 16 * scale + 6
    sheet = Image.new("RGBA", (len(PAIRS) * cell + 6 + 3 * 16 * 3 + 12, len(ORDER) * cell + 6 + 400), (236, 228, 208, 255))
    for row, name in enumerate(ORDER):
        parts = {k: all_images[f"block/window/{name}_{k}"] for k in ("ground", "figure", "lead")}
        for col, (g, f) in enumerate(PAIRS):
            sheet.alpha_composite(window(parts, g, f).resize((16 * scale, 16 * scale), Image.NEAREST), (6 + col * cell, 6 + row * cell))
        tile = window(parts, *PAIRS[row % len(PAIRS)])
        wall = Image.new("RGBA", (48, 48), (150, 196, 240, 255))
        for by in range(3):
            for bx in range(3):
                wall.alpha_composite(tile, (bx * 16, by * 16))
        sheet.alpha_composite(wall.resize((144, 144), Image.NEAREST), (6 + len(PAIRS) * cell + 6, 6 + row * cell - 20 if row else 6))
    y = 6 + len(ORDER) * cell
    x = 6
    for key in ("block/glass_bench_glow", "block/glass_bench_panel", "block/glass_bench_soot", "item/glass_pipe", "block/window/edge"):
        sheet.alpha_composite(all_images[key].resize((128, 128), Image.NEAREST), (x, y))
        x += 134
    sheet.alpha_composite(all_images["gui/glass_bench"].crop((0, 0, 256, 190)).resize((512, 380), Image.NEAREST), (x, y))
    sheet.save(target)
    print("Vorschau:", target)


def main() -> None:
    all_images = images()
    if "--preview" in sys.argv:
        preview(all_images, sys.argv[sys.argv.index("--preview") + 1])
        return
    for key, img in all_images.items():
        path = TEX / f"{key}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
    print(f"{len(all_images)} Bilder geschrieben")


if __name__ == "__main__":
    main()
