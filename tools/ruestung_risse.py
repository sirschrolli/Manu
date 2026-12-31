#!/usr/bin/env python3
"""
Risse und Lücken der Rüstung (Version 2.0, „Rüstung bricht sichtbar“): gezeichnet auf die Flächen einer Rüstung von Minecraft (64×32), drei Stufen untereinander.

Im Spiel legt client/arms/CrackedArmor sie auf jedes Rüstungsbild, auch auf die anderer Mods: rot = Riss (dunkel), blau = die helle Kante daneben, grün = hier ist ein
Stück herausgebrochen (durchsichtig), dessen Rand dunkler.

    python3 tools/ruestung_risse.py                               schreibt textures/misc/armor_damage.png
    python3 tools/ruestung_risse.py --vorschau AUS.png NAME,…     die eigenen Rüstungen heil und in den drei Stufen
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures"
W, H = 64, 32

#: feine Risse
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


def stufen() -> list[tuple[set, set]]:
    out, risse = [], set()
    for linien, weg in ((EINS, ()), (ZWEI, ()), (DREI, LUECKEN)):
        for linie in linien:
            risse |= set(linie)
        out.append((risse - set(weg), set(weg)))
    return out


def maske() -> Image.Image:
    img = Image.new("RGBA", (W, H * 3), (0, 0, 0, 255))
    for i, (risse, weg) in enumerate(stufen()):
        for x, y in risse:
            hell = ((x + 1) % W, (y + 1) % H)
            if hell not in risse and hell not in weg:
                r, g, _, a = img.getpixel((hell[0], hell[1] + i * H))
                img.putpixel((hell[0], hell[1] + i * H), (r, g, 255, a))
        for x, y in risse:
            img.putpixel((x, y + i * H), (255, 0, 0, 255))
        for x, y in weg:
            img.putpixel((x, y + i * H), (0, 255, 0, 255))
    return img


def zerbrochen(img: Image.Image, stufe: int) -> Image.Image:
    """Dieselbe Rechnung wie CrackedArmor.paint."""
    img, m = img.convert("RGBA"), maske().crop((0, H * (stufe - 1), W, H * stufe))
    f, out = max(1, img.width // W), img.copy()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = img.getpixel((x, y))
            u, v = x // f % W, y // f % H
            k = m.getpixel((u, v))
            if a == 0:
                continue
            if k[1]:
                out.putpixel((x, y), (0, 0, 0, 0))
                continue
            rand = any(m.getpixel(((u + dx) % W, (v + dy) % H))[1] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            s = 0.34 if k[0] else 0.55 if rand else 1.28 if k[2] else 1.0
            out.putpixel((x, y), (min(255, int(r * s)), min(255, int(g * s)), min(255, int(b * s)), a))
    return out


def build(put) -> None:
    """Für tools/generate_textures.py."""
    put("misc/armor_damage", maske())


def main(argv: list[str]) -> None:
    if argv and argv[0] == "--vorschau":
        namen = argv[2].split(",")
        sheet = Image.new("RGBA", (4 * 330, len(namen) * 170), (110, 140, 120, 255))
        for j, name in enumerate(namen):
            img = Image.open(TEX / f"entity/equipment/humanoid/{name}.png").convert("RGBA")
            for i in range(4):
                t = zerbrochen(img, i) if i else img
                sheet.alpha_composite(t.crop((0, 0, t.width, t.width // 2)).resize((320, 160), Image.NEAREST), (5 + i * 330, 5 + j * 170))
        sheet.convert("RGB").save(argv[1])
        return
    (TEX / "misc").mkdir(exist_ok=True)
    build(lambda path, img: img.save(TEX / (path + ".png")))


if __name__ == "__main__":
    main(sys.argv[1:])
