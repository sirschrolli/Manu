#!/usr/bin/env python3
"""Greif zähmen (2.5.3): der Sattel des Greifen.

  * entity/griffin/griffin_saddle – 128 x 64 (doppelt so fein wie die UV-Fläche 64 x 32 von GriffinSaddleGeometry, wie der Greif
                                    selbst): die blaue Satteldecke mit Goldborte und einem goldenen Rautenzeichen an den Flanken,
                                    der Ledersitz mit Ziernaht, Vorder- und Hinterzwiesel mit Messingkappe, der Bauchgurt mit
                                    Messingschnalle und zwei Satteltaschen mit Klappe und Schnalle.

Die Würfel (UV-Einheiten, texOffs u/v, Größe w x h x d) müssen zu GriffinSaddleGeometry passen.

Aufruf: python3 tools/griffin_saddle_texture.py [--preview DATEI]
"""
from __future__ import annotations

import os
import random
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures/entity/griffin/griffin_saddle.png")
S = 2  # Pixel je UV-Einheit
W, H = 64, 32

CLOTH = [(22, 32, 74), (30, 44, 100), (38, 56, 124), (48, 70, 148), (62, 88, 170)]
GOLD = [(120, 82, 22), (168, 122, 34), (214, 168, 58), (240, 204, 104), (255, 236, 160)]
LEATHER = [(52, 30, 16), (76, 46, 25), (102, 63, 35), (128, 82, 47), (154, 104, 62)]
STITCH = (214, 184, 132)
BRASS = [(110, 78, 28), (156, 114, 40), (204, 160, 70), (236, 200, 118), (252, 232, 170)]

rnd = random.Random(253)
img = Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0))
px = img.load()


def put(x, y, c):
    if 0 <= x < W * S and 0 <= y < H * S:
        px[x, y] = (c[0], c[1], c[2], 255)


def shade(ramp, base, jitter=1):
    i = max(0, min(len(ramp) - 1, base + rnd.randint(-jitter, jitter) if jitter else base))
    return ramp[i]


def fill(u, v, w, h, ramp, base=2, jitter=1, weave=False):
    """Füllt eine Fläche (UV-Einheiten) mit leichtem Rauschen (Tuch: feines Gewebe)."""
    for y in range(int(v * S), int((v + h) * S)):
        for x in range(int(u * S), int((u + w) * S)):
            b = base
            if weave:
                b += 0 if (x + y) % 2 else -1
                if rnd.random() < 0.12:
                    b += rnd.choice((-1, 1))
            elif rnd.random() < 0.35:
                b += rnd.choice((-1, 1))
            put(x, y, ramp[max(0, min(len(ramp) - 1, b))])


def faces(u, v, w, h, d):
    """Die sechs Flächen eines Würfels: oben, unten, Seite 1, vorn, Seite 2, hinten (jeweils u, v, Breite, Höhe)."""
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "side1": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "side2": (u + d + w, v + d, d, h),
        "back": (u + 2 * d + w, v + d, w, h),
    }


def border(u, v, w, h, ramp, base, inset=0, sides="tblr"):
    """Ein Rahmen (in Pixeln innerhalb der Fläche)."""
    x0, y0 = int(u * S) + inset, int(v * S) + inset
    x1, y1 = int((u + w) * S) - 1 - inset, int((v + h) * S) - 1 - inset
    for x in range(x0, x1 + 1):
        if "t" in sides:
            put(x, y0, ramp[base])
        if "b" in sides:
            put(x, y1, ramp[base])
    for y in range(y0, y1 + 1):
        if "l" in sides:
            put(x0, y, ramp[base])
        if "r" in sides:
            put(x1, y, ramp[base])


def stitches(u, v, w, h, inset=1, sides="tblr"):
    """Eine Ziernaht: helle Stiche mit Lücken."""
    x0, y0 = int(u * S) + inset, int(v * S) + inset
    x1, y1 = int((u + w) * S) - 1 - inset, int((v + h) * S) - 1 - inset
    for x in range(x0, x1 + 1, 2):
        if "t" in sides:
            put(x, y0, STITCH)
        if "b" in sides:
            put(x, y1, STITCH)
    for y in range(y0, y1 + 1, 2):
        if "l" in sides:
            put(x0, y, STITCH)
        if "r" in sides:
            put(x1, y, STITCH)


def trim_bottom(u, v, w, h):
    """Goldborte am unteren Rand einer Tuchfläche: ein breites Band, darüber eine feine Linie."""
    y_band = int((v + h) * S) - 3
    for x in range(int(u * S), int((u + w) * S)):
        put(x, y_band + 2, GOLD[1])
        put(x, y_band + 1, GOLD[3] if x % 4 else GOLD[4])
        put(x, y_band, GOLD[2])
        put(x, y_band - 2, GOLD[2] if x % 3 else GOLD[3])


def diamond(cx, cy, r):
    """Ein goldenes Rautenzeichen mit blauem Kern (Mitte in Pixeln)."""
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            m = abs(dx) + abs(dy)
            if m <= r:
                c = GOLD[3] if m == r else GOLD[2]
                if m <= r - 2:
                    c = CLOTH[1] if m > 0 else GOLD[4]
                if dx + dy < -r // 2 and m == r:
                    c = GOLD[4]
                put(cx + dx, cy + dy, c)


def brass_cap(u, v, w, h):
    """Messing obenauf: hell mit Glanz und dunklem Rand."""
    fill(u, v, w, h, BRASS, base=2, jitter=0)
    border(u, v, w, h, BRASS, 1)
    x0, y0 = int(u * S) + 1, int(v * S) + 1
    put(x0, y0, BRASS[4])
    put(x0 + 1, y0, BRASS[3])


def rivet(x, y):
    put(x, y, BRASS[3])
    put(x + 1, y, BRASS[2])
    put(x, y + 1, BRASS[2])
    put(x + 1, y + 1, BRASS[1])


def buckle(x0, y0, w, h):
    """Eine Schnalle (Rahmen aus Messing, Dorn in der Mitte)."""
    for x in range(x0, x0 + w):
        put(x, y0, BRASS[3])
        put(x, y0 + h - 1, BRASS[1])
    for y in range(y0, y0 + h):
        put(x0, y, BRASS[2])
        put(x0 + w - 1, y, BRASS[1])
    for y in range(y0 + 1, y0 + h - 1):
        put(x0 + w // 2, y, BRASS[4] if y == y0 + 1 else BRASS[2])


# ------------------------------------------------------------------ die Satteldecke (0, 0) – 9 x 5 x 7
f = faces(0, 0, 9, 5, 7)
for name in ("top", "bottom"):
    fill(*f[name], CLOTH, base=2, weave=True)
for name in ("side1", "side2", "front", "back"):
    fill(*f[name], CLOTH, base=2, weave=True)
    trim_bottom(*f[name])
    # die Kanten etwas dunkler (Falten)
    u, v, w, h = f[name]
    border(u, v, w, h, CLOTH, 1, sides="lr")
# das Rautenzeichen an beiden Flanken
for name in ("side1", "side2"):
    u, v, w, h = f[name]
    diamond(int((u + w / 2) * S), int((v + h / 2) * S) - 1, 3)
# oben: die Borte entlang der Ränder (unter dem Sitz sieht man sie vorn und hinten)
u, v, w, h = f["top"]
border(u, v, w, h, GOLD, 2, sides="tb")
border(u, v, w, h, GOLD, 1, inset=1, sides="tb")

# ------------------------------------------------------------------ der Sitz (0, 12) – 7 x 2 x 6
f = faces(0, 12, 7, 2, 6)
for name, base in (("top", 3), ("bottom", 1), ("side1", 2), ("front", 2), ("side2", 2), ("back", 2)):
    fill(*f[name], LEATHER, base=base)
u, v, w, h = f["top"]
border(u, v, w, h, LEATHER, 1)
stitches(u, v, w, h, inset=1)
# die Sitzfläche glänzt in der Mitte
for y in range(int((v + 1.5) * S), int((v + h - 1.5) * S)):
    for x in range(int((u + 2) * S), int((u + w - 2) * S)):
        if rnd.random() < 0.5:
            put(x, y, LEATHER[4])
for name in ("side1", "front", "side2", "back"):
    u, v, w, h = f[name]
    border(u, v, w, h, LEATHER, 0, sides="b")
    stitches(u, v, w, h, inset=1, sides="t")

# ------------------------------------------------------------------ Vorderzwiesel (26, 12) – 3 x 2 x 2
f = faces(26, 12, 3, 2, 2)
for name in ("bottom", "side1", "front", "side2", "back"):
    fill(*f[name], LEATHER, base=2)
    border(*f[name], LEATHER, 0, sides="b")
brass_cap(*f["top"])
u, v, w, h = f["front"]
rivet(int((u + w / 2) * S) - 1, int((v + 0.5) * S))

# ------------------------------------------------------------------ Hinterzwiesel (36, 12) – 6 x 2 x 2
f = faces(36, 12, 6, 2, 2)
for name in ("bottom", "side1", "front", "side2", "back"):
    fill(*f[name], LEATHER, base=2)
    border(*f[name], LEATHER, 0, sides="b")
u, v, w, h = f["top"]
fill(u, v, w, h, LEATHER, base=3)
border(u, v, w, h, BRASS, 2, sides="tb")
u, v, w, h = f["back"]
for k in range(3):
    rivet(int((u + 1 + k * 2) * S), int((v + 0.5) * S))

# ------------------------------------------------------------------ der Bauchgurt (0, 20) – 9 x 9 x 1
f = faces(0, 20, 9, 9, 1)
for name in f:
    fill(*f[name], LEATHER, base=1)
for name in ("side1", "side2"):
    u, v, w, h = f[name]
    border(u, v, w, h, LEATHER, 0, sides="lr")
    # die Schnalle unten an der Flanke
    buckle(int(u * S), int((v + 5.5) * S), int(w * S), 5)
for name in ("front", "back"):
    u, v, w, h = f[name]
    border(u, v, w, h, LEATHER, 0)
u, v, w, h = f["top"]
border(u, v, w, h, LEATHER, 0, sides="tb")

# ------------------------------------------------------------------ die Satteltaschen (44, 0) – 2 x 3 x 3
f = faces(44, 0, 2, 3, 3)
for name in f:
    fill(*f[name], LEATHER, base=2)
for name in ("side1", "side2"):
    u, v, w, h = f[name]
    # die Klappe: dunkler, mit Naht, darunter die Schnalle
    for y in range(int(v * S), int((v + 1.4) * S)):
        for x in range(int(u * S), int((u + w) * S)):
            put(x, y, LEATHER[3] if rnd.random() < 0.6 else LEATHER[2])
    for x in range(int(u * S), int((u + w) * S)):
        put(x, int((v + 1.4) * S), LEATHER[0])
    buckle(int((u + w / 2) * S) - 1, int((v + 1.4) * S) - 1, 3, 3)
    border(u, v, w, h, LEATHER, 0, sides="lrb")
for name in ("front", "back", "top"):
    u, v, w, h = f[name]
    border(u, v, w, h, LEATHER, 0, sides="lr")


def main():
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    img.save(OUT)
    print("geschrieben:", os.path.relpath(OUT, ROOT))
    if len(sys.argv) > 2 and sys.argv[1] == "--preview":
        img.resize((W * S * 6, H * S * 6), Image.NEAREST).save(sys.argv[2])
        print("Vorschau:", sys.argv[2])


if __name__ == "__main__":
    main()
