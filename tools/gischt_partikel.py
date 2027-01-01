#!/usr/bin/env python3
"""Die Partikel des Meeres (2.0): Gischt, Tropfen, Nebel (der Blas der Wale) und Schaum, der auf den Wellen liegt.

Gischt ist Wasser, das auseinanderfliegt: erst ein Klumpen mit Fingern, dann Fäden, dann einzelne Tropfen. Schaum ist ein Spitzendeckchen, dessen Löcher wachsen.
Je Art mehrere Fassungen mit je acht Bildern: 'NAME_{Fassung*Bilder+Bild}.png'. Aufruf: python3 tools/gischt_partikel.py [--bild AUS.png]
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from explosion_partikel import ballen, rauschen

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'src/main/resources/assets/kingdomsatwar'
N = 32
#: von tief im Schatten bis zur glitzernden Kante
GISCHT = [(128, 164, 186), (160, 190, 206), (188, 211, 222), (211, 227, 234), (230, 240, 244), (244, 249, 251), (255, 255, 255)]
#: Zauber- und Bosswasser: dieselbe Gischt, nur blauer
WASSER = [(44, 104, 156), (70, 140, 188), (104, 174, 212), (146, 204, 230), (190, 227, 242), (226, 244, 250), (255, 255, 255)]
NEBEL = [(178, 194, 204), (196, 209, 217), (212, 222, 228), (225, 233, 237), (236, 242, 244), (246, 249, 250)]
SCHAUM = [(176, 205, 216), (206, 225, 232), (230, 241, 244), (250, 253, 253)]


def _aus(rgb, maske):
    aus = np.zeros((*maske.shape, 4), np.uint8)
    aus[..., :3] = rgb
    aus[..., 3] = np.where(maske, 255, 0)
    aus[~maske] = 0
    return Image.fromarray(aus, 'RGBA')


def gischt(seed, f, bilder=8, farben=GISCHT):
    """Ein Klumpen Wasser, der zerreißt: Tropfen fliegen vom Kern weg, dicht beieinander verschmelzen sie (Metabälle)."""
    rng = np.random.default_rng(seed)
    t = f / (bilder - 1)
    m = N * 3
    y, x = np.mgrid[0:m, 0:m]
    x = (x + .5) / m * 2 - 1
    y = (y + .5) / m * 2 - 1
    feld = np.zeros((m, m))
    finger = rng.random(7) * 2 * np.pi
    anzahl = 74
    for i in range(anzahl):
        a = finger[rng.integers(7)] + rng.normal(0, 0.16) if i % 3 else rng.random() * 2 * np.pi
        weit = rng.random() ** 0.62
        r0 = 0.050 + 0.075 * rng.random() * (1.15 - weit)
        d = weit * (0.34 + 0.60 * t ** 0.62)
        r = r0 * (1.25 - 0.62 * t) * (1.0 if i % 5 or t < .5 else 1.25)
        if rng.random() < max(0.0, t - .30) * 1.05:
            continue
        cx, cy = np.cos(a) * d, np.sin(a) * d + 0.10 * t * weit
        # in Flugrichtung gezogen: Fäden
        lang = 1.0 + (1.3 * (1 - t) + 0.25) * weit
        u = (x - cx) * np.cos(a) + (y - cy) * np.sin(a)
        v = -(x - cx) * np.sin(a) + (y - cy) * np.cos(a)
        feld += np.exp(-((u / (r * lang)) ** 2 + (v / r) ** 2) * 1.1)
    k = feld.reshape(N, 3, N, 3).mean(axis=(1, 3))
    maske = k > 0.40
    gy, gx = np.gradient(k)
    hell = 0.50 + np.clip(-(gx * -0.55 + gy * -0.75) * 1.5, -0.45, 0.45) + 0.10 * np.clip(k, 0, 2.4) + 0.08 * (rng.random((N, N)) - .5)
    farben = np.array(farben, float)
    i = np.clip(np.round(hell * (len(farben) - 1)), 0, len(farben) - 1).astype(int)
    maske[0, :] = maske[-1, :] = maske[:, 0] = maske[:, -1] = False
    return _aus(farben[i], maske)


def schaum(seed, f, bilder=8):
    """Schaum auf dem Wasser, von oben: ein zerfranster Fleck voller Blasen; die Löcher wachsen, bis nur noch Fäden übrig sind."""
    rng = np.random.default_rng(seed)
    t = f / (bilder - 1)
    y, x = np.mgrid[0:N, 0:N]
    x = (x + .5) / N * 2 - 1
    y = (y + .5) / N * 2 - 1
    p = rng.random((46, 2)) * 2.3 - 1.15
    d = np.sqrt((x[..., None] - p[:, 0]) ** 2 + (y[..., None] - p[:, 1]) ** 2)
    d.sort(axis=-1)
    wand = d[..., 1] - d[..., 0]                                                     # Abstand zur Wand zwischen zwei Blasen
    rand = np.sqrt(x * x + y * y) + (rauschen(rng, N, (4, 8, 16)) - .5) * 0.72
    dick = 0.30 - 0.235 * t ** 0.7
    netz = wand < dick
    maske = netz & (rand < 0.86 - 0.10 * t)
    licht = np.clip(1.0 - wand / dick * 0.8 - 0.25 * np.clip(rand, 0, 1), 0, 1)
    farben = np.array(SCHAUM, float)
    i = np.clip(np.round(licht * (len(farben) - 1)), 0, len(farben) - 1).astype(int)
    weg = rauschen(np.random.default_rng(seed + 77), N, (5, 10))
    maske &= weg > max(0.0, t - .45) * 1.25
    maske[0, :] = maske[-1, :] = maske[:, 0] = maske[:, -1] = False
    return _aus(farben[i], maske)


def tropfen(seed, f):
    """Ein einzelner Tropfen, 8 Pixel: rund, im Flug ein wenig gezogen."""
    rng = np.random.default_rng(seed)
    aus = np.zeros((8, 8, 4), np.uint8)
    r = [1.9, 1.75, 1.5, 1.15][f] * (0.85 + 0.3 * rng.random())
    lang = 1.0 + 0.35 * rng.random()
    for py in range(8):
        for px in range(8):
            dx, dy = px - 3.5, (py - 3.5) / lang
            q = (dx * dx + dy * dy) ** .5
            if q <= r:
                s = 0.62 - 0.20 * (dx + dy) / max(r, .1) - 0.15 * q / r
                aus[py, px] = (*GISCHT[int(np.clip(round(s * 6), 0, 6))], 255)
    return Image.fromarray(aus, 'RGBA')


ARTEN = {
    'boss_water': (3, 8, lambda v, f: gischt(640 + v, f, farben=WASSER)),                # client/particle/BossParticle
    'sea_spray': (5, 8, lambda v, f: gischt(810 + v, f)),
    'sea_mist': (5, 8, lambda v, f: ballen(830 + v, f / 7, NEBEL, [.24, .36, .45, .52, .59, .67, .76, .84][f], licht=[1.16, 1.14, 1.12, 1.10, 1.08, 1.06, 1.05, 1.04][f])),
    'sea_foam': (5, 8, lambda v, f: schaum(850 + v, f)),
    'sea_drop': (3, 4, lambda v, f: tropfen(870 + v, f)),
}


def main():
    bild = sys.argv[sys.argv.index('--bild') + 1] if '--bild' in sys.argv else None
    zeilen = []
    for name, (fassungen, bilder, malen) in ARTEN.items():
        namen = []
        for v in range(fassungen):
            reihe = []
            for f in range(bilder):
                im = malen(v, f)
                nr = v * bilder + f
                if not bild:
                    im.save(ASSETS / f'textures/particle/{name}_{nr}.png', optimize=True)
                namen.append(f'kingdomsatwar:{name}_{nr}')
                reihe.append(im)
            zeilen.append(reihe)
        if not bild:
            (ASSETS / f'particles/{name}.json').write_text(json.dumps({'textures': namen}, indent=2) + '\n', encoding='utf-8')
            print(name, len(namen))
    if bild:
        w = Image.new('RGBA', (8 * 100, len(zeilen) * 100), (46, 92, 128, 255))
        for r, reihe in enumerate(zeilen):
            for c, im in enumerate(reihe):
                gross = im.resize((96, 96), Image.NEAREST)
                w.alpha_composite(gross, (c * 100 + 2, r * 100 + 2))
        w.convert('RGB').save(bild)


if __name__ == '__main__':
    main()
