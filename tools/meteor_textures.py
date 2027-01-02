#!/usr/bin/env python3
"""Meteoriten (2.4.2): der Meteorit (Block), der Block aus Meteoreisen, der Brocken Meteoreisen, der Barren und das Bild der
Meteorklinge im Inventar (in der Hand ist sie ein 3D-Modell, siehe tools/toolset_models.py).

Aufruf: python3 tools/meteor_textures.py [--preview DATEI]
"""
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures")


def hexc(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# -----------------------------------------------------------------------------
# Der Meteorit: schwarzes, poröses Gestein mit glühenden Rissen und Eisenflittern
# -----------------------------------------------------------------------------

def meteorite():
    rnd = random.Random(2402)
    img = Image.new("RGBA", (16, 16))
    p = img.load()
    dark = [hexc("#1c1c22"), hexc("#26262e"), hexc("#30303a"), hexc("#3c3c48"), hexc("#4a4a58")]
    # Grund: grobe Flecken (Wert-Rauschen, kachelbar)
    grid = [[rnd.random() for _ in range(4)] for _ in range(4)]

    def noise(x, y):
        gx, gy = x / 4.0, y / 4.0
        x0, y0 = int(gx) % 4, int(gy) % 4
        x1, y1 = (x0 + 1) % 4, (y0 + 1) % 4
        fx, fy = gx - int(gx), gy - int(gy)
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        a = grid[y0][x0] + (grid[y0][x1] - grid[y0][x0]) * fx
        b = grid[y1][x0] + (grid[y1][x1] - grid[y1][x0]) * fx
        return a + (b - a) * fy

    for y in range(16):
        for x in range(16):
            v = noise(x, y) * 0.75 + rnd.random() * 0.25
            p[x, y] = dark[min(4, int(v * 5))] + (255,)
    # Poren: kleine dunkle Löcher mit hellem Rand oben links
    for _ in range(7):
        x, y = rnd.randrange(16), rnd.randrange(16)
        p[x, y] = hexc("#121216") + (255,)
        p[(x - 1) % 16, (y - 1) % 16] = hexc("#55556a") + (255,)
    # glühende Risse: zwei Wege quer durch den Stein (über den Rand hinweg, damit er kachelt)
    glow = [hexc("#7a1c06"), hexc("#c23e0a"), hexc("#ff6e14"), hexc("#ffb040")]
    for start, steps in (((1, 3), 15), ((9, 11), 12)):
        x, y = start
        heat = 0
        for i in range(steps):
            core = 3 if 3 < i < steps - 3 and i % 4 != 0 else 2
            p[x % 16, y % 16] = glow[core] + (255,)
            # der Rand des Risses glimmt dunkelrot
            for nx, ny in ((x + 1, y), (x, y + 1)):
                if rnd.random() < 0.45:
                    p[nx % 16, ny % 16] = glow[1] + (255,)
            x += 1
            y += rnd.choice((-1, 0, 1, 1))
            heat += 1
    # Eisenflitter
    for _ in range(6):
        x, y = rnd.randrange(16), rnd.randrange(16)
        if p[x, y][0] < 80:
            p[x, y] = hexc("#a4a8b4") + (255,)
    return img


# -----------------------------------------------------------------------------
# Meteoreisen: dunkler Stahl mit dem Kreuzmuster (Widmanstätten) – Block, Brocken, Barren
# -----------------------------------------------------------------------------

STEEL = [hexc("#24272f"), hexc("#323641"), hexc("#414654"), hexc("#525868"), hexc("#677083"), hexc("#8892a6"), hexc("#b4bccc")]


def widmanstaetten(x, y):
    """Helligkeit des Kreuzmusters an einer Stelle (0 dunkel, 1 hell): drei Scharen feiner Linien."""
    a = (x * 2 + y) % 7
    b = (x * 2 - y) % 7
    c = (y * 3 + x) % 9
    return 1 if a == 0 or b == 0 else (0.5 if c == 0 else 0)


def iron_block():
    img = Image.new("RGBA", (16, 16))
    p = img.load()
    for y in range(16):
        for x in range(16):
            w = widmanstaetten(x, y)
            level = 2 + (1 if w >= 1 else 0) + (1 if w == 0.5 else 0)
            if x == 0 or y == 0:
                level = 5
            elif x == 15 or y == 15:
                level = 0
            elif x == 1 or y == 1:
                level = max(level, 4)
            elif x == 14 or y == 14:
                level = min(level, 1)
            p[x, y] = STEEL[level] + (255,)
    # Nieten in den Ecken
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        p[x, y] = STEEL[6] + (255,)
        p[x + (1 if x < 8 else -1), y + (1 if y < 8 else -1)] = STEEL[1] + (255,)
    return img


def inside(px, py, poly):
    hit = False
    j = len(poly) - 1
    for i in range(len(poly)):
        xi, yi = poly[i]
        xj, yj = poly[j]
        if (yi > py) != (yj > py) and px < (xj - xi) * (py - yi) / (yj - yi) + xi:
            hit = not hit
        j = i
    return hit


def raw_iron():
    """Ein Brocken: klumpig mit zwei Buckeln, dunkel, oben links glänzend, mit glimmenden Ritzen."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = img.load()
    shape = [(2.5, 7.5), (3.5, 4.5), (6.0, 3.0), (8.0, 4.2), (10.0, 2.4), (12.8, 3.6), (13.6, 6.6), (14.2, 9.6), (12.2, 12.4), (9.6, 12.6),
             (7.2, 14.0), (4.4, 12.8), (2.2, 10.2)]
    mask = {(x, y) for y in range(16) for x in range(16) if inside(x + 0.5, y + 0.5, shape)}
    rnd = random.Random(7)
    bumps = ((5.5, 6.5, 4.2), (10.5, 6.0, 3.6), (8.5, 10.5, 3.6))
    for (x, y) in mask:
        edge = any((x + ex, y + ey) not in mask for ex, ey in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        # jeder Buckel ist oben links hell, unten rechts dunkel
        light = 0.0
        for bx, by, r in bumps:
            dx, dy = x + 0.5 - bx, y + 0.5 - by
            dist = (dx * dx + dy * dy) ** 0.5
            if dist < r:
                light = max(light, (1.0 - dist / r) * 0.6 + (-(dx + dy) / (2 * r)) * 0.5 + 0.25)
        level = 1 + int(max(0.0, min(1.0, light)) * 4.6) + (1 if rnd.random() < 0.12 else 0)
        if edge:
            level = 0 if (x > 7 or y > 9) else 2
        p[x, y] = STEEL[max(0, min(6, level))] + (255,)
    for (x, y), col in (((5, 5), STEEL[6]), ((10, 4), STEEL[6]), ((8, 9), STEEL[5]), ((9, 7), hexc("#ff7a1a")), ((10, 8), hexc("#c23e0a")),
                        ((6, 11), hexc("#ff9a2e")), ((12, 9), hexc("#c23e0a"))):
        if (x, y) in mask:
            p[x, y] = col + (255,)
    return img


def ingot():
    """Ein Barren wie die von Minecraft, schräg nach oben rechts: Oberseite hell, Vorderseite mit dem Kreuzmuster, links die
    Stirnseite im Schatten."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = img.load()
    top = [(1.5, 9.0), (11.5, 4.0), (14.5, 5.5), (4.5, 10.5)]
    front = [(4.5, 10.5), (14.5, 5.5), (14.5, 8.2), (4.5, 13.2)]
    end = [(1.5, 9.0), (4.5, 10.5), (4.5, 13.2), (1.5, 11.7)]
    for y in range(16):
        for x in range(16):
            cx, cy = x + 0.5, y + 0.5
            if inside(cx, cy, top):
                level = 6 if (x + 2 * y) % 9 == 0 else 5
                p[x, y] = STEEL[level] + (255,)
            elif inside(cx, cy, front):
                p[x, y] = STEEL[4 if widmanstaetten(x, y) >= 1 else 3] + (255,)
            elif inside(cx, cy, end):
                p[x, y] = STEEL[2] + (255,)
    # Umriss: unten und rechts dunkel, oben eine helle Kante
    filled = {(x, y) for y in range(16) for x in range(16) if p[x, y][3] > 0}
    for (x, y) in list(filled):
        below = (x, y + 1) not in filled
        right = (x + 1, y) not in filled
        above = (x, y - 1) not in filled
        if below or right:
            p[x, y] = STEEL[0] + (255,)
        elif above:
            p[x, y] = STEEL[6] + (255,)
    # ein Funke Glut an der Kante
    p[6, 10] = hexc("#ffb040") + (255,)
    return img


# -----------------------------------------------------------------------------
# Die Meteorklinge im Inventar: schräg wie die Schwerter von Minecraft
# -----------------------------------------------------------------------------

def blade_icon():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = img.load()
    outline = hexc("#16181e")
    edge_light = hexc("#b9c2d2")
    edge_dark = hexc("#5e6576")
    body = hexc("#3a3f4c")
    glow = [hexc("#c23e0a"), hexc("#ff6e14"), hexc("#ffa640"), hexc("#ffd890")]
    gold = [hexc("#7a4a12"), hexc("#b8781e"), hexc("#e0a83a"), hexc("#ffe08a")]
    leather = [hexc("#2a1c26"), hexc("#4a3442")]
    for y in range(16):
        for x in range(16):
            s, d = x + y, x - y        # s: quer zur Klinge, d: entlang (Spitze oben rechts bei d = 13)
            col = None
            if -3 <= d <= 13 and 14 <= s <= 16 and not (d >= 11 and s != 15):
                if s == 14:
                    col = edge_light
                elif s == 16:
                    col = edge_dark
                else:
                    if -1 <= d <= 9:
                        col = glow[1 + (1 if d % 4 == 1 else 0) + (1 if 3 <= d <= 5 else 0)]
                    else:
                        col = body if d < 11 else edge_light
            elif -3 <= d <= 11 and s in (13, 17):
                col = outline
            elif d in (-6, -5, -4) and 11 <= s <= 19:
                col = gold[2] if 12 <= s <= 18 else gold[0]
                if d == -4 and 12 <= s <= 18:
                    col = gold[3] if s < 15 else gold[2]
                if d == -6:
                    col = gold[1] if 12 <= s <= 18 else gold[0]
            elif -10 <= d <= -7 and s in (14, 15):
                col = leather[(d + s) % 2]
            elif -13 <= d <= -11 and 13 <= s <= 16:
                col = glow[2] if (d, s) in ((-12, 14), (-11, 15)) else glow[0] if s in (13, 16) or d == -13 else glow[1]
            if col is not None:
                p[x, y] = col + (255,)
    return img


def main():
    out = {
        "block/meteorite": meteorite(),
        "block/meteoric_iron_block": iron_block(),
        "item/raw_meteoric_iron": raw_iron(),
        "item/meteoric_iron_ingot": ingot(),
        "item/meteor_blade": blade_icon(),
    }
    for name, img in out.items():
        path = os.path.join(TEX, name + ".png")
        img.save(path)
        print("geschrieben:", os.path.relpath(path, ROOT))
    if "--preview" in sys.argv:
        dest = sys.argv[sys.argv.index("--preview") + 1]
        tiles = list(out.values())
        big = Image.new("RGBA", (len(tiles) * 272, 272 * 2), (139, 139, 139, 255))
        for i, img in enumerate(tiles):
            big.alpha_composite(img.resize((256, 256), Image.NEAREST), (i * 272, 0))
            dark = Image.new("RGBA", (256, 256), (24, 22, 34, 255))
            dark.alpha_composite(img.resize((256, 256), Image.NEAREST), (0, 0))
            big.alpha_composite(dark, (i * 272, 272))
        # der Block gekachelt
        tile = out["block/meteorite"]
        tiled = Image.new("RGBA", (48, 48))
        for ty in range(3):
            for tx in range(3):
                tiled.paste(tile, (tx * 16, ty * 16))
        big2 = Image.new("RGBA", (big.width, big.height + 272), (139, 139, 139, 255))
        big2.paste(big, (0, 0))
        big2.paste(tiled.resize((256, 256), Image.NEAREST), (0, 544))
        big2.save(dest)


if __name__ == "__main__":
    main()
