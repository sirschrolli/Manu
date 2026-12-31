#!/usr/bin/env python3
"""Die Partikel der Explosionen (2.0, Teil 10): Feuerball, Pulverrauch, Steinstaub, Blitz und Glut.

Jeder Ballen ist ein Haufen gerechneter Kugeln, von links oben beleuchtet und dann auf wenige Farben gebracht – so wirkt er rund und passt trotzdem zu den Pixeln des Spiels.
Je Art mehrere Fassungen mit je mehreren Bildern: 'NAME_{Fassung*Bilder+Bild}.png'. Aufruf: python3 tools/explosion_partikel.py [--bild AUS.png]
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'src/main/resources/assets/kingdomsatwar'
N = 32


def rauschen(rng, n, stufen=(3, 6, 12)):
    """Weiches Rauschen aus mehreren Stufen, 0..1."""
    from scipy.ndimage import zoom
    aus = np.zeros((n, n))
    gewicht = 0.0
    for i, s in enumerate(stufen):
        g = rng.random((s + 3, s + 3))
        z = zoom(g, n / s, order=3)[: n, : n]
        w = 0.55 ** i
        aus += z * w
        gewicht += w
    aus /= gewicht
    return (aus - aus.min()) / (aus.max() - aus.min() + 1e-9)


def haufen(rng, t, dicht=17, r0=0.30, streu=0.52, wachsen=0.35):
    """Ein Ballen aus Kugeln beim Alter t (0..1): Höhe, Tiefe der Ritzen und Umriss, vierfach überabgetastet."""
    m = N * 4
    y, x = np.mgrid[0:m, 0:m]
    x = (x + .5) / m * 2 - 1
    y = (y + .5) / m * 2 - 1
    hoch = np.full((m, m), -9.0)
    w = rng.random((dicht, 5))
    for i in range(dicht):
        a = w[i, 0] * 2 * np.pi
        d = np.sqrt(w[i, 1]) * streu * (0.72 + wachsen * t)
        cx, cy = np.cos(a) * d, np.sin(a) * d
        r = r0 * (0.62 + 0.72 * w[i, 2]) * (0.86 + 0.30 * t) * (1.18 - 0.55 * d)
        q = r * r - (x - cx) ** 2 - (y - cy) ** 2
        z = np.where(q > 0, np.sqrt(np.maximum(q, 0)) + 0.34 * (1 - (d / 0.9) ** 2) * (0.6 + 0.6 * w[i, 3]), -9.0)
        hoch = np.maximum(hoch, z)
    return x, y, hoch


def klein(a):
    m = a.reshape(N, 4, N, 4)
    return m.mean(axis=(1, 3))


def ballen(seed, t, palette, zerfall, licht=1.0, hitze=None, glut_farben=None):
    rng = np.random.default_rng(seed)
    x, y, hoch = haufen(rng, t)
    from scipy.ndimage import gaussian_filter
    da = hoch > -5
    voll = np.where(da, hoch, 0.0)
    rau = rauschen(rng, N * 4, (5, 11, 22))
    voll = voll + np.where(da, (rau - .5) * 0.07, 0)
    gy, gx = np.gradient(voll, 2 / (N * 4))
    laenge = np.sqrt(gx * gx + gy * gy + 1)
    lx, ly, lz = -0.52, -0.66, 0.54
    hell = (-gx * lx - gy * ly + lz) / laenge
    ritze = np.clip((gaussian_filter(voll, 7) - voll) * 5.5, -0.35, 1.0)
    s = 0.50 + 0.44 * hell - 0.42 * np.maximum(ritze, 0) + 0.10 * (-y)
    s = klein(np.where(da, s, 0)) / np.maximum(klein(da.astype(float)), 1e-6)
    deck = klein(da.astype(float))
    k = klein(rauschen(np.random.default_rng(seed + 991), N * 4, (4, 8, 16)))
    # er zerfällt von den Rändern her in Fetzen
    rand = np.sqrt(klein(x) ** 2 + klein(y) ** 2)
    maske = (deck > 0.5) & (k + 0.42 * (1 - rand) > zerfall)
    farben = np.array(palette, float)
    if hitze is None:
        i = np.clip(np.round(np.clip(s * licht, 0, 1) * (len(farben) - 1)), 0, len(farben) - 1).astype(int)
        rgb = farben[i]
    else:
        # Glut in den Ritzen, Ruß auf den Buckeln: 'hitze' ist die mittlere Wärme dieses Alters
        ri = klein(np.where(da, ritze, 0))
        w = hitze + 0.55 * ri + 0.30 * (k - .5) - 0.20 * (s - .5) - 0.22 * rand
        heiss = np.array(FEUER if glut_farben is None else glut_farben, float)
        i = np.clip(np.round(np.clip(w, 0, 1) * (len(heiss) - 1)), 0, len(heiss) - 1).astype(int)
        rgb = heiss[i]
        russ = np.clip(np.round(np.clip(s, 0, 1) * (len(farben) - 1)), 0, len(farben) - 1).astype(int)
        kalt = w < 0.10
        rgb[kalt] = farben[russ][kalt]
    aus = np.zeros((N, N, 4), np.uint8)
    aus[..., :3] = np.clip(rgb, 0, 255)
    aus[..., 3] = np.where(maske, 255, 0)
    # einzelne Pünktchen stören das Bild
    a = aus[..., 3] > 0
    nachbarn = sum(np.roll(np.roll(a, dy, 0), dx, 1) for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)))
    aus[a & (nachbarn == 0)] = 0
    aus[..., 3][0, :] = aus[..., 3][-1, :] = aus[..., 3][:, 0] = aus[..., 3][:, -1] = 0
    return Image.fromarray(aus, 'RGBA')


FEUER = [(46, 30, 28), (92, 34, 22), (150, 46, 20), (204, 74, 20), (238, 118, 26), (252, 168, 48), (255, 212, 96), (255, 240, 170), (255, 252, 232)]
RUSS = [(24, 21, 22), (36, 32, 33), (50, 45, 45), (66, 60, 59), (84, 77, 75), (104, 97, 94)]
PULVER = [(112, 107, 106), (138, 132, 129), (164, 158, 153), (188, 182, 175), (209, 204, 196), (226, 222, 214), (240, 237, 230)]
STAUB = [(94, 86, 74), (116, 107, 92), (138, 128, 111), (159, 149, 131), (179, 169, 150), (197, 188, 169), (212, 204, 187)]


# die großen Teilchen der Bosse, Drachen und Magier
EIS = [(86, 134, 176), (112, 164, 202), (142, 194, 224), (174, 218, 240), (204, 236, 250), (232, 248, 255), (250, 254, 255)]
WASSER = [(22, 74, 132), (30, 100, 166), (44, 132, 198), (72, 164, 222), (116, 196, 240), (170, 224, 250), (228, 247, 255)]
SPORE_HUELLE = [(52, 36, 66), (70, 50, 88), (90, 66, 110), (112, 84, 132), (134, 104, 152), (158, 128, 172)]
SPORE_KERN = [(44, 58, 30), (66, 92, 32), (92, 128, 38), (122, 164, 46), (156, 196, 62), (192, 222, 92), (222, 240, 140), (242, 250, 196)]
ERDSTAUB = [(74, 58, 42), (94, 75, 54), (115, 93, 68), (137, 112, 83), (159, 132, 99), (180, 153, 118), (200, 175, 140)]
SCHATTEN_HUELLE = [(18, 12, 30), (28, 18, 46), (40, 27, 64), (54, 37, 84), (70, 50, 106), (88, 66, 128)]
SCHATTEN_KERN = [(44, 22, 84), (66, 32, 122), (94, 48, 164), (126, 72, 204), (160, 104, 232), (196, 150, 248), (228, 200, 255), (246, 236, 255)]


def blitz(seed, f):
    """Der grelle Stern im Augenblick des Schusses."""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[0:N, 0:N]
    x = (x + .5) / N * 2 - 1
    y = (y + .5) / N * 2 - 1
    w = np.arctan2(y, x)
    r = np.sqrt(x * x + y * y)
    zacken = 0.0
    for _ in range(9):
        a = rng.random() * 2 * np.pi
        d = np.abs((w - a + np.pi) % (2 * np.pi) - np.pi)
        zacken = np.maximum(zacken, (0.55 + 0.45 * rng.random()) * np.exp(-(d / (0.10 + 0.07 * rng.random())) ** 2))
    kern = [0.62, 0.80, 0.70, 0.46][f]
    aussen = [0.62, 0.98, 1.0, 0.86][f]
    wert = np.maximum(1 - r / (kern * 0.62), (zacken * aussen - r) * 1.7)
    if f >= 2:
        wert = np.minimum(wert, (r - [0, 0, 0.14, 0.34][f]) * 6)
    farben = np.array([(255, 150, 40), (255, 196, 80), (255, 232, 150), (255, 253, 236)], float)
    i = np.clip((wert * 5).astype(int), 0, 3)
    aus = np.zeros((N, N, 4), np.uint8)
    aus[..., :3] = farben[i]
    aus[..., 3] = np.where(wert > 0, 255, 0)
    return Image.fromarray(aus, 'RGBA')


def glut(seed, f):
    """Ein glühender Funke, 8 Pixel."""
    rng = np.random.default_rng(seed)
    aus = np.zeros((8, 8, 4), np.uint8)
    farbe = [(255, 250, 214), (255, 206, 92), (246, 132, 34), (176, 56, 22)][f]
    rand = [(255, 206, 92), (246, 132, 34), (176, 56, 22), (92, 34, 24)][f]
    kern = [(3, 3), (4, 3), (3, 4), (4, 4)]
    for px, py in kern[: 4 - (f == 3)]:
        aus[py, px] = (*farbe, 255)
    for px, py in [(2, 3), (5, 4), (3, 2), (4, 5), (5, 3), (2, 4)][: 5 - f]:
        if rng.random() < .75:
            aus[py, px] = (*rand, 255)
    return Image.fromarray(aus, 'RGBA')


ARTEN = {
    # Name: Fassungen, Bilder je Fassung, Bild(Fassung, Bildnummer)
    'blast_fire': (4, 10, lambda v, f: ballen(100 + v, f / 9, RUSS, [-.5, -.5, -.4, -.2, .02, .14, .26, .38, .52, .68][f], hitze=[1.12, 1.00, .86, .72, .58, .44, .30, .17, .06, -.05][f])),
    'powder_smoke': (5, 8, lambda v, f: ballen(200 + v, f / 7, PULVER, [-.2, -.1, .02, .12, .24, .38, .54, .72][f], licht=[1.12, 1.08, 1.04, 1.0, .97, .94, .92, .90][f])),
    'soot_smoke': (4, 8, lambda v, f: ballen(300 + v, f / 7, RUSS, [-.2, -.1, .02, .12, .24, .38, .54, .72][f], licht=[1.0, 1.03, 1.06, 1.1, 1.14, 1.18, 1.22, 1.25][f])),
    'stone_dust': (5, 8, lambda v, f: ballen(400 + v, f / 7, STAUB, [-.2, -.06, .06, .18, .30, .44, .58, .74][f], licht=[1.0, 1.02, 1.04, 1.06, 1.08, 1.1, 1.1, 1.1][f])),
    # acht Bilder je Fassung, drei Fassungen (client/particle/BossParticle)
    'boss_flame': (3, 8, lambda v, f: ballen(600 + v, f / 7, RUSS, [-.5, -.4, -.2, .02, .18, .34, .52, .72][f], hitze=[1.16, 1.06, .94, .82, .68, .54, .40, .28][f])),
    'boss_frost': (3, 8, lambda v, f: ballen(620 + v, f / 7, EIS, [-.4, -.2, -.02, .12, .26, .42, .58, .74][f], licht=[1.22, 1.18, 1.14, 1.1, 1.06, 1.02, 1.0, .98][f])),
    'boss_water': (3, 8, lambda v, f: ballen(640 + v, f / 7, WASSER, [-.4, -.2, .0, .16, .32, .48, .62, .76][f], licht=[1.24, 1.18, 1.12, 1.06, 1.0, .96, .92, .90][f])),
    'boss_spore': (3, 8, lambda v, f: ballen(660 + v, f / 7, SPORE_HUELLE, [-.4, -.2, -.02, .12, .26, .42, .58, .74][f], hitze=[1.10, .96, .80, .64, .50, .38, .28, .18][f], glut_farben=SPORE_KERN)),
    'boss_dust': (3, 8, lambda v, f: ballen(680 + v, f / 7, ERDSTAUB, [-.4, -.2, .0, .14, .28, .44, .60, .75][f], licht=[1.02, 1.04, 1.06, 1.08, 1.1, 1.12, 1.12, 1.12][f])),
    'boss_shadow': (3, 8, lambda v, f: ballen(700 + v, f / 7, SCHATTEN_HUELLE, [-.4, -.2, -.02, .12, .28, .44, .60, .75][f], hitze=[1.08, .92, .76, .60, .46, .34, .24, .15][f], glut_farben=SCHATTEN_KERN)),
    'blast_flash': (3, 4, blitz),
    'blast_ember': (3, 4, glut),
}


def main():
    bild = sys.argv[sys.argv.index('--bild') + 1] if '--bild' in sys.argv else None
    zeilen = []
    for name, (fassungen, bilder, malen) in ARTEN.items():
        namen = []
        for v in range(fassungen):
            reihe = []
            for f in range(bilder):
                im = malen(v if name not in ('blast_flash', 'blast_ember') else 500 + v, f)
                nr = v * bilder + f
                if not bild:
                    im.save(ASSETS / f'textures/particle/{name}_{nr}.png', optimize=True)
                namen.append(f'kingdomsatwar:{name}_{nr}')
                reihe.append(im)
            zeilen.append(reihe)
        if not bild:
            (ASSETS / f'particles/{name}.json').write_text(json.dumps({'textures': namen}, indent=2) + '\n', encoding='utf-8')
            print(name, len(namen))
            if name == 'boss_flame':                                       # dieselben Bilder, klein: hinter einem Feuerbolzen
                (ASSETS / 'particles/bolt_flame.json').write_text(json.dumps({'textures': namen}, indent=2) + '\n', encoding='utf-8')
    if bild:
        w = Image.new('RGBA', (10 * 100, len(zeilen) * 100), (120, 160, 210, 255))
        for r, reihe in enumerate(zeilen):
            for c, im in enumerate(reihe):
                w.alpha_composite(im.resize((96, 96), Image.NEAREST), (c * 100 + 2, r * 100 + 2))
        w.convert('RGB').save(bild, quality=92)
        print(bild, w.size)


if __name__ == '__main__':
    main()
