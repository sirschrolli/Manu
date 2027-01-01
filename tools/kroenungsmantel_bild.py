#!/usr/bin/env python3
"""Der Krönungsmantel (seit 2.0): außen roter Samt mit goldenen Ranken, ein breiter Rand aus Hermelin, innen Hermelin; dazu das Bild in der Tasche.

    python3 tools/kroenungsmantel_bild.py [--ziel ORDNER]
"""
import math, random, sys
from pathlib import Path
import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/kingdomsatwar/textures'
B, H = 48, 84


def rausch(h, b, zelle, saat):
    r = np.random.default_rng(saat)
    g = r.random((h // zelle + 3, b // zelle + 3))
    y, x = np.mgrid[0:h, 0:b] / zelle
    iy, ix = y.astype(int), x.astype(int)
    fy, fx = y - iy, x - ix
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    return (g[iy, ix] * (1 - fx) + g[iy, ix + 1] * fx) * (1 - fy) + (g[iy + 1, ix] * (1 - fx) + g[iy + 1, ix + 1] * fx) * fy


def mischen(stufen, w):
    """Farbe aus einer Leiter, in festen Stufen wie gemalt."""
    k = np.clip((w * len(stufen)).astype(int), 0, len(stufen) - 1)
    return np.array(stufen, np.float64)[k]


SAMT = [(74, 8, 22), (98, 12, 28), (124, 17, 34), (150, 24, 42), (174, 36, 52), (196, 56, 66)]
GOLD = [(132, 78, 20), (176, 116, 34), (214, 156, 52), (240, 196, 92), (255, 228, 150)]
PELZ = [(188, 182, 172), (206, 201, 191), (222, 218, 209), (236, 233, 226), (248, 246, 241)]
DUNKEL = [(34, 28, 27), (52, 44, 42)]


def hermelin(h, b, saat, dichte=7):
    w = 0.45 + 0.35 * rausch(h, b, 3, saat) + 0.30 * np.random.default_rng(saat + 1).random((h, b))
    bild = mischen(PELZ, np.clip(w, 0, 0.999))
    r = random.Random(saat)
    for z, y in enumerate(range(2, h, dichte)):
        for x in range(2 + (z % 2) * (dichte // 2), b, dichte):
            xx, yy = x + r.randint(0, 1), y + r.randint(0, 1)
            for dy in range(4):
                for dx in range(2 if dy < 3 else 1):
                    if yy + dy < h and xx + dx < b:
                        bild[yy + dy, xx + dx] = DUNKEL[1 if dy == 0 else 0]
    return bild


def aussen():
    y, x = np.mgrid[0:H, 0:B]
    u = x / (B - 1)
    falten = 0.5 + 0.5 * np.cos(u * math.pi * 9 + 0.5 * np.sin(y * 0.11))
    tief = (y / H) ** 0.8
    w = 0.34 + 0.34 * falten * (0.45 + 0.55 * tief) + 0.20 * rausch(H, B, 4, 5) + 0.10 * np.random.default_rng(6).random((H, B)) - 0.10 * (1 - tief)
    bild = mischen(SAMT, np.clip(w, 0, 0.999))
    # goldene Lilien, versetzt
    lilie = ["..#..", ".###.", ".###.", "#.#.#", "##.##", ".###.", "..#..", ".#.#."]
    for z, yy in enumerate(range(8, H - 16, 14)):
        for xx in ((11, 32) if z % 2 == 0 else (21,)):
            for dy, zeile in enumerate(lilie):
                for dx, c in enumerate(zeile):
                    if c == '#':
                        bild[yy + dy, xx + dx] = GOLD[3 if dy < 3 else 2 if dy < 6 else 1]
    rand = np.minimum(np.minimum(x, B - 1 - x), H - 1 - y)
    fell = hermelin(H, B, 11)
    breit = np.where(H - 1 - y < np.minimum(x, B - 1 - x), 8, 5)
    bild[rand < breit] = fell[rand < breit]
    naht = (rand == breit) | (rand == breit + 1)
    g = mischen(GOLD, np.clip(0.25 + 0.6 * ((x + y) % 4) / 4 + 0.15 * (rand == breit), 0, 0.999))
    bild[naht] = g[naht]
    return bild


def innen():
    return hermelin(H, B, 29, 8)


def symbol():
    """Das Bild in der Tasche: der Mantel von hinten, oben der Kragen, unten der breite Saum."""
    b = np.zeros((16, 16, 4), np.uint8)
    plan = [".....kkkkkk.....", "...kkwwbwwwkk...", "..kwbwwwwwbwwk..", "..kwwwwbwwwwwk..", ".kgggwwwwwwgggk.", ".ksrggggggggrsk.", ".ksrrsrrrrsrrsk.", ".ksrrsgrrgsrrsk.",
            "kwsrrsggggsrrswk", "kwsrrsrrrrsrrswk", "kwssrsrrsrsrsswk", "kwssrssrsrssrswk", "kwgssrssrssrsgwk", "kwwggggggggggwwk", "kwbwwwbwwwbwwbwk", ".kkkkkkkkkkkkkk."]
    farbe = {'k': (48, 12, 20), 'w': (238, 234, 226), 'b': (52, 42, 40), 'g': (240, 196, 92), 'r': (178, 38, 54), 's': (126, 18, 36)}
    for y, z in enumerate(plan):
        assert len(z) == 16, z
        for x, c in enumerate(z):
            if c != '.':
                b[y, x] = (*farbe[c], 255)
    return Image.fromarray(b, 'RGBA')


if __name__ == '__main__':
    ziel = Path(sys.argv[sys.argv.index('--ziel') + 1]) if '--ziel' in sys.argv else ASSETS
    for name, f in (('entity/crown/mantle', aussen), ('entity/crown/mantle_lining', innen)):
        p = ziel / f'{name}.png'
        p.parent.mkdir(parents=True, exist_ok=True)
        a = np.dstack([np.clip(f(), 0, 255).astype(np.uint8), np.full((H, B), 255, np.uint8)])
        Image.fromarray(a, 'RGBA').save(p, optimize=True)
    p = ziel / 'item/royal_mantle.png'
    p.parent.mkdir(parents=True, exist_ok=True)
    symbol().save(p, optimize=True)
