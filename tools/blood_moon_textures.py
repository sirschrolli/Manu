#!/usr/bin/env python3
"""Der Blutmondsplitter (2.4.0): ein schmaler, gezackter Kristallsplitter in tiefem Rot mit glühendem Kern.

Aufruf: python3 tools/blood_moon_textures.py [--preview DATEI]
"""
import math
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures/item/blood_moon_shard.png")

SHAPE = [(4.2, 15.0), (3.0, 12.0), (4.8, 9.4), (4.0, 7.0), (7.4, 3.8), (10.0, 1.5), (12.8, 1.0), (12.2, 3.6), (13.4, 6.2),
         (10.9, 8.8), (11.6, 11.0), (8.4, 13.2), (6.2, 15.2)]
AXIS = ((5.0, 13.6), (11.6, 2.4))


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


def main():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = img.load()
    mask = {(x, y) for y in range(16) for x in range(16) if inside(x + 0.5, y + 0.5, SHAPE)}
    (ax, ay), (bx, by) = AXIS
    dx, dy = bx - ax, by - ay
    length = math.hypot(dx, dy)
    ux, uy = dx / length, dy / length
    for (x, y) in mask:
        cx, cy = x + 0.5 - ax, y + 0.5 - ay
        along = (cx * ux + cy * uy) / length            # 0 unten, 1 oben
        side = cx * -uy + cy * ux                       # links (negativ) / rechts (positiv) der Achse
        edge = any((x + ex, y + ey) not in mask for ex, ey in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            col = (74, 8, 14) if side > 0 or y > 11 else (112, 14, 22)
        else:
            light = 0.55 + 0.35 * (1.0 if side < 0 else 0.0) + 0.15 * along
            core = max(0.0, 1.0 - abs(side) / 1.1)
            r = int(min(255, 120 * light + 135 * core))
            g = int(min(255, 10 * light + 60 * core * core))
            b = int(min(255, 18 * light + 40 * core * core))
            col = (r, g, b)
        p[x, y] = col + (255,)
    # Glanzlichter auf der linken Fläche, ein Funke an der Spitze
    for (x, y), col in (((6, 7), (255, 150, 140)), ((7, 6), (240, 110, 100)), ((5, 11), (220, 80, 76)), ((11, 2), (255, 190, 180))):
        if (x, y) in mask:
            p[x, y] = col + (255,)
    img.save(OUT)
    print("geschrieben:", OUT)
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        big = Image.new("RGBA", (16 * 16 * 2 + 16, 16 * 16), (139, 139, 139, 255))
        big.alpha_composite(img.resize((256, 256), Image.NEAREST), (0, 0))
        dark = Image.new("RGBA", (256, 256), (24, 22, 34, 255))
        dark.alpha_composite(img.resize((256, 256), Image.NEAREST), (0, 0))
        big.alpha_composite(dark, (272, 0))
        big.save(out)


if __name__ == "__main__":
    main()
