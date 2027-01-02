#!/usr/bin/env python3
"""
Risse und Lücken der Rüstung (Version 2.0, „Rüstung bricht sichtbar“): gezeichnet auf die Flächen einer Rüstung von Minecraft (64×32 Einheiten), viermal so fein wie
ihr Bild, drei Stufen untereinander.

Im Spiel legt client/arms/CrackedArmor sie auf jedes Rüstungsbild, auch auf die anderer Mods: rot voll = Riss, rot halb = der dunkle Rand einer Lücke, blau = die
helle Kante daneben, grün = hier ist ein Stück herausgebrochen (durchsichtig).

    python3 tools/ruestung_risse.py                               schreibt textures/misc/armor_damage.png
    python3 tools/ruestung_risse.py --vorschau AUS.png NAME,…     die eigenen Rüstungen heil und in den drei Stufen
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures"
W, H = 64, 32
#: so viele Bildpunkte je Einheit
FEIN = 4

#: feine Risse (Wegpunkte in Einheiten des Rüstungsbildes)
EINS = [[(10, 8), (11, 9), (11, 10), (12, 11)], [(26, 20), (25, 21), (25, 22), (24, 23), (24, 24)], [(42, 21), (41, 22), (42, 23), (42, 24)], [(6, 27), (5, 28), (6, 29)],
        [(35, 21), (36, 22), (36, 23), (35, 24)]]
#: sie verzweigen sich, neue kommen dazu
ZWEI = [[(12, 11), (13, 12), (13, 13)], [(11, 10), (10, 11), (9, 11)], [(3, 9), (4, 10), (5, 10), (5, 11), (6, 12)], [(18, 8), (18, 9), (19, 10), (20, 10), (20, 11)],
        [(27, 8), (27, 9), (28, 10), (29, 11), (28, 12)], [(11, 3), (12, 4), (12, 5), (13, 6)], [(24, 24), (23, 25), (22, 25), (21, 26)],
        [(24, 24), (25, 25), (25, 26), (26, 27), (25, 28)], [(35, 24), (34, 25), (34, 26), (33, 27)], [(35, 24), (37, 25), (38, 26), (38, 27)],
        [(17, 22), (18, 23), (18, 24), (17, 25)], [(30, 24), (29, 25), (30, 26)], [(45, 22), (46, 23), (46, 24), (45, 25)], [(53, 21), (54, 22), (53, 23), (53, 24), (54, 25)],
        [(42, 24), (41, 25), (41, 26)], [(49, 23), (50, 24)], [(1, 21), (2, 22), (2, 23), (1, 24)], [(5, 21), (6, 22), (6, 23), (5, 24)], [(6, 29), (7, 30)],
        [(13, 22), (14, 23), (13, 24)], [(2, 28), (1, 29)], [(13, 28), (14, 29), (14, 30)]]
DREI = [[(13, 13), (14, 14)], [(20, 11), (21, 12), (21, 13)], [(22, 20), (22, 21), (21, 22), (20, 23)], [(21, 26), (21, 27), (22, 28), (22, 29)], [(33, 27), (33, 28), (34, 29)],
        [(38, 27), (37, 28), (37, 29)], [(46, 16), (45, 17), (45, 18)], [(5, 24), (5, 25)], [(9, 22), (10, 23)], [(24, 4), (25, 4)], [(1, 10), (0, 11)], [(25, 10), (25, 11), (26, 12)]]
#: herausgebrochene Stücke
LUECKEN = [(8, 8), (9, 8), (8, 9), (7, 8), (7, 9), (6, 8), (8, 7), (9, 7), (8, 6),       # die Ecke des Helms über dem rechten Auge
           (23, 8), (22, 8), (23, 9), (24, 8), (24, 9),                                  # hinten links
           (27, 31), (27, 30), (26, 31), (28, 31), (28, 30), (29, 31), (27, 29),         # der Brustpanzer unten links
           (21, 24), (22, 24), (22, 23),                                                 # ein Loch in der Brust
           (32, 31), (33, 31), (32, 30), (31, 31), (36, 26), (36, 27), (35, 26),         # der Rücken
           (41, 20), (42, 20), (42, 19), (45, 16), (44, 16), (44, 17), (47, 28), (48, 28), (47, 27),    # Schulter und Ärmel
           (6, 25), (6, 26), (5, 26), (7, 26), (0, 31), (1, 31), (0, 30), (15, 31), (4, 31), (5, 31)]   # Knie und Stiefel


def linie(wege: list[tuple[int, int]], r: random.Random, breit: bool) -> set[tuple[int, int]]:
    """Ein gezackter Riss durch die Wegpunkte, am Anfang doppelt so breit; hin und wieder zweigt ein Haarriss ab."""
    pts = [((x + 0.5) * FEIN, (y + 0.5) * FEIN) for x, y in wege]
    for _ in range(2):
        neu = [pts[0]]
        for a, b in zip(pts, pts[1:]):
            dx, dy = b[0] - a[0], b[1] - a[1]
            k = r.uniform(-0.22, 0.22)
            neu += [((a[0] + b[0]) / 2 - dy * k, (a[1] + b[1]) / 2 + dx * k), b]
        pts = neu
    out, alle = set(), []
    for a, b in zip(pts, pts[1:]):
        n = max(1, int(max(abs(b[0] - a[0]), abs(b[1] - a[1])) * 1.5))
        alle += [(a[0] + (b[0] - a[0]) * i / n, a[1] + (b[1] - a[1]) * i / n) for i in range(n)]
    for i, (x, y) in enumerate(alle):
        out.add((int(x), int(y)))
        if breit and i < len(alle) * 0.55:
            out.add((int(x) + 1, int(y)))
        if r.random() < 0.05:
            a, l = r.uniform(0, 6.28), r.randrange(3, 7)
            out |= {(int(x + np.cos(a) * k), int(y + np.sin(a) * k)) for k in range(l)}
    return out


def stufen() -> list[tuple[np.ndarray, np.ndarray]]:
    r, out = random.Random(4711), []
    risse = np.zeros((H * FEIN, W * FEIN), bool)
    for stufe, linien in enumerate((EINS, ZWEI, DREI)):
        for weg in linien:
            for x, y in linie(weg, r, stufe < 2):
                risse[y % (H * FEIN), x % (W * FEIN)] = True
        loch = np.zeros_like(risse)
        if stufe == 2:
            for x, y in LUECKEN:
                loch[y * FEIN:(y + 1) * FEIN, x * FEIN:(x + 1) * FEIN] = True
            # der Rand ist gezackt: Abstand zum Rand, dazu ein grobes Rauschen
            innen, aussen = ndimage.distance_transform_edt(loch), ndimage.distance_transform_edt(~loch)
            rausch = ndimage.gaussian_filter(np.random.default_rng(5).standard_normal(loch.shape), 0.9)
            loch = innen - aussen + rausch * 5.0 > 0.6
        out.append((risse & ~loch, loch))
    return out


def maske() -> Image.Image:
    img = np.zeros((H * FEIN * 3, W * FEIN, 4), np.uint8)
    img[..., 3] = 255
    for i, (risse, loch) in enumerate(stufen()):
        rand = ndimage.binary_dilation(loch, iterations=1) & ~loch
        dunkel = risse | rand
        hell = np.roll(np.roll(dunkel | loch, 1, 0), 1, 1) & ~dunkel & ~loch
        teil = img[i * H * FEIN:(i + 1) * H * FEIN]
        teil[rand, 0] = 128
        teil[risse, 0] = 255
        teil[loch, 1] = 255
        teil[hell, 2] = 255
    return Image.fromarray(img, "RGBA")


def zerbrochen(img: Image.Image, stufe: int) -> Image.Image:
    """Dieselbe Rechnung wie CrackedArmor.paint."""
    mal = max(1, W * FEIN // img.width)
    a = np.asarray(img.convert("RGBA").resize((img.width * mal, img.height * mal), Image.NEAREST)).astype(np.float32)
    m = np.asarray(maske())[H * FEIN * (stufe - 1):H * FEIN * stufe]
    f = a.shape[1] / (W * FEIN)
    ys, xs = np.mgrid[0:a.shape[0], 0:a.shape[1]]
    k = m[(ys / f).astype(int) % (H * FEIN), (xs / f).astype(int) % (W * FEIN)]
    licht = np.where(k[..., 0] > 200, 0.30, np.where(k[..., 0] > 60, 0.48, np.where(k[..., 2] > 127, 1.30, 1.0)))
    a[..., :3] = np.clip(a[..., :3] * licht[..., None], 0, 255)
    a[k[..., 1] > 127] = 0
    return Image.fromarray(a.astype(np.uint8), "RGBA")


def build(put) -> None:
    """Für tools/generate_textures.py."""
    put("misc/armor_damage", maske())


def main(argv: list[str]) -> None:
    if argv and argv[0] == "--vorschau":
        namen = argv[2].split(",")
        sheet = Image.new("RGBA", (4 * 522, len(namen) * 266), (110, 140, 120, 255))
        for j, name in enumerate(namen):
            img = Image.open(TEX / f"entity/equipment/humanoid/{name}.png").convert("RGBA")
            for i in range(4):
                t = zerbrochen(img, i) if i else img
                sheet.alpha_composite(t.crop((0, 0, t.width, t.width // 2)).resize((512, 256), Image.NEAREST), (5 + i * 522, 5 + j * 266))
        sheet.convert("RGB").save(argv[1])
        return
    (TEX / "misc").mkdir(exist_ok=True)
    build(lambda path, img: img.save(TEX / (path + ".png")))


if __name__ == "__main__":
    main(sys.argv[1:])
