#!/usr/bin/env python3
"""Das Bild im Fenster der Belagerung (2.0, Teil 10): die Burg über dem eigenen Lager – satt, knapp, hungrig, mit weißer Fahne.

Aufruf: python3 tools/belagerung_bild.py [--bild AUS.png]   schreibt textures/gui/leaguer/{satt,knapp,hunger,fahne}.png (104 × 80 Pixel)
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ZIEL = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/kingdomsatwar/textures/gui/leaguer'
B, H = 104, 80
STEIN = [(58, 60, 72), (78, 80, 92), (100, 102, 112), (124, 126, 132), (148, 149, 150), (172, 171, 166)]
DACH = [(46, 40, 62), (64, 54, 84), (86, 72, 106), (112, 96, 128)]
HOLZ = [(58, 38, 26), (84, 56, 36), (112, 78, 48), (142, 104, 66)]
PLANE = [(134, 116, 88), (170, 150, 116), (204, 186, 150), (230, 216, 184)]
LAGEN = {
    # Himmel (oben, unten), ferne Hügel, Wiese, Rauchfahnen, erleuchtete Fenster, Fahne
    'satt': ([(96, 148, 206), (178, 210, 232)], [(112, 146, 160), (92, 132, 118)], [(76, 122, 58), (98, 146, 68), (58, 98, 50)], 2, 8, False),
    'knapp': ([(108, 140, 178), (196, 204, 206)], [(118, 138, 146), (100, 124, 108)], [(84, 114, 56), (106, 136, 64), (64, 92, 48)], 1, 4, False),
    'hunger': ([(92, 98, 116), (170, 164, 156)], [(104, 110, 118), (92, 102, 94)], [(86, 98, 56), (106, 116, 62), (66, 78, 46)], 0, 1, False),
    'fahne': ([(116, 134, 184), (244, 206, 172)], [(134, 130, 156), (112, 122, 118)], [(88, 112, 60), (112, 138, 70), (68, 90, 52)], 0, 2, True),
}


def mische(a, b, t):
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


def mauer(im, x0, y0, x1, y1, rng, hell=0.0, rund=False):
    """Mauerwerk mit Fugen; rund: ein Turm, links hell, rechts dunkel."""
    px = im.load()
    for y in range(y0, y1):
        for x in range(x0, x1):
            t = (x - x0) / max(1, x1 - x0 - 1)
            s = 3.2 + hell - (2.4 * t if rund else 0.7 * t)
            reihe = (y - y0) // 3
            fuge = (y - y0) % 3 == 2 or (x + (reihe % 2) * 3) % 6 == 0
            s += -0.75 if fuge else rng.random() * 0.9 - 0.3
            px[x, y] = STEIN[int(np.clip(round(s), 0, 5))]


def zinnen(im, x0, x1, y, rng, hell=0.0):
    for i, x in enumerate(range(x0, x1 - 1, 4)):
        mauer(im, x, y - 3, min(x + 2, x1), y, rng, hell + 0.4)


def dach(d, x0, x1, y, hoch):
    m = (x0 + x1 - 1) / 2
    for i in range(hoch):
        t = i / (hoch - 1)
        w = (x1 - x0) / 2 * t + 0.5
        for x in range(int(np.floor(m - w)), int(np.ceil(m + w)) + 1):
            s = (x - (m - w)) / max(1, 2 * w)
            d.point((x, y - hoch + i), fill=DACH[3 if s < 0.22 else 2 if s < 0.5 else 1 if s < 0.82 else 0])


def rauch(im, x, y, lang, rng):
    px = im.load()
    for i in range(lang):
        t = i / lang
        cx = x + 7 * t * t + 1.6 * np.sin(i * 0.55)
        r = 0.8 + 2.4 * t
        for yy in range(int(y - i - r), int(y - i + r) + 1):
            for xx in range(int(cx - r), int(cx + r) + 1):
                if 0 <= xx < B and 0 <= yy < H and (xx - cx) ** 2 + (yy - y + i) ** 2 <= r * r and rng.random() < 0.8 - 0.5 * t:
                    px[xx, yy] = mische(px[xx, yy], (226, 224, 224), 0.55 * (1 - 0.7 * t))


def zelt(d, x, y, w, h, wimpel=None):
    m = x + w // 2
    for i in range(h):
        t = (i + 1) / h
        l, r = int(round(m - w / 2 * t)), int(round(m + w / 2 * t))
        for xx in range(l, r + 1):
            s = (xx - l) / max(1, r - l)
            d.point((xx, y - h + i), fill=PLANE[3 if s < 0.3 else 2 if s < 0.52 else 1 if s < 0.86 else 0])
    for i in range(int(h * 0.62)):
        b = int(i * 0.34)
        d.line((m - b, y - int(h * 0.62) + i, m + b, y - int(h * 0.62) + i), fill=(48, 36, 32))
    d.line((m, y - h - 4, m, y - h), fill=HOLZ[1])
    if wimpel:
        d.rectangle((m + 1, y - h - 4, m + 4, y - h - 3), fill=wimpel)
        d.point((m + 1, y - h - 2), fill=wimpel)


def bild(art):
    himmel, ferne, wiese, rauchfahnen, fenster, fahne = LAGEN[art]
    rng = np.random.default_rng(4)
    im = Image.new('RGB', (B, H))
    d = ImageDraw.Draw(im)
    for y in range(H):
        for x in range(B):
            t = y / 52 + ((x + y) % 2) * 0.03
            im.putpixel((x, y), mische(himmel[0], himmel[1], min(1.0, round(t * 7) / 7)))
    # Wolken
    for cx, cy, w in ((16, 10, 9), (84, 15, 11), (55, 5, 7)):
        for i in range(-w, w + 1):
            h = int(2.6 * np.sqrt(max(0, 1 - (i / w) ** 2)) + (i % 3 == 0))
            d.line((cx + i, cy - h, cx + i, cy), fill=mische(himmel[1], (255, 255, 255), 0.6))
    # ferne Hügel
    for k, f in enumerate(ferne):
        for x in range(B):
            y = 44 + k * 5 + 4.5 * np.sin(x / (15 - 4 * k) + k * 2.2) + 1.5 * np.sin(x / 5.0 + k)
            d.line((x, int(y), x, H), fill=f)
    # der Burghügel
    for x in range(B):
        y = 66 - 9 * np.exp(-((x - 52) / 34) ** 4)
        d.line((x, int(y), x, H), fill=wiese[0])
        d.point((x, int(y)), fill=wiese[1])
    # der Palas mit dem hohen Turm, davor Mauer, Rundtürme und Torhaus
    mauer(im, 36, 22, 68, 48, rng, -0.5)
    zinnen(im, 36, 68, 22, rng, -0.5)
    dach(d, 38, 56, 21, 9)
    mauer(im, 58, 13, 69, 48, rng, -0.2, True)
    zinnen(im, 57, 70, 13, rng)
    dach(d, 58, 69, 11, 9)
    mauer(im, 20, 42, 84, 62, rng)
    zinnen(im, 20, 84, 42, rng)
    for x0 in (14, 78):
        mauer(im, x0, 32, x0 + 13, 63, rng, 0.2, True)
        zinnen(im, x0 - 1, x0 + 14, 32, rng, 0.2)
        dach(d, x0, x0 + 13, 30, 10)
    mauer(im, 43, 35, 61, 63, rng, 0.5)
    zinnen(im, 42, 62, 35, rng, 0.6)
    # das Tor mit dem Fallgitter
    for y in range(47, 63):
        b = 5 if y > 50 else [2, 3, 4, 5][y - 47]
        d.line((52 - b, y, 51 + b, y), fill=(34, 26, 28))
        for x in range(52 - b, 52 + b):
            if x % 3 == 0 or y % 4 == 3:
                d.point((x, y), fill=(92, 72, 52))
    # Fenster
    orte = [(44, 30), (52, 30), (63, 20), (63, 29), (19, 41), (85, 41), (47, 41), (56, 41)]
    for i, (x, y) in enumerate(orte):
        hell = i in (0, 2, 4, 5, 6, 7, 1, 3)[:fenster]
        d.line((x, y, x, y + 2), fill=(255, 214, 110) if hell else (30, 28, 40))
        if hell:
            d.point((x, y), fill=(255, 240, 180))
    # Wimpel auf den Dächern
    if not fahne:
        for x, y in ((20, 19), (84, 19), (63, 1)):
            d.line((x, y, x, y + 4), fill=HOLZ[1])
            d.rectangle((x + 1, y, x + 4, y + 1), fill=(178, 44, 40))
            d.point((x + 1, y + 2), fill=(134, 30, 32))
    else:
        d.line((52, 12, 52, 34), fill=HOLZ[0])
        for i in range(15):
            w = int(round(1.2 * np.sin(i * 0.75)))
            for y in range(9):
                d.point((53 + i, 12 + y + w), fill=(255, 255, 255) if (i + 2) % 6 < 4 else (214, 218, 228))
    for i in range(rauchfahnen):
        rauch(im, (47, 40)[i], (13, 20)[i], (13, 18)[i], rng)
    # Efeu, Gras, der Weg zum Tor
    px = im.load()
    for y in range(62, H):
        b = 3 + (y - 62) * 0.42
        for x in range(int(52 - b + (y - 62) * 0.25), int(52 + b + (y - 62) * 0.25)):
            px[x, y] = [(140, 116, 82), (122, 98, 70), (156, 132, 96)][rng.integers(3)]
    for _ in range(190):
        x, y = rng.integers(0, B), rng.integers(60, H)
        if px[x, y] in (wiese[0], wiese[1]):
            px[x, y] = wiese[2] if rng.random() < .6 else wiese[1]
    # vorn das eigene Lager: Zelte, Feuer, Spieße
    zelt(d, 4, 76, 17, 11, (52, 88, 170))
    zelt(d, 21, 79, 15, 9)
    zelt(d, 80, 77, 18, 12, (52, 88, 170))
    for x, y in ((69, 74), (73, 75), (76, 73), (39, 75), (43, 77)):
        d.line((x + 2, y - 8, x + 2, y), fill=HOLZ[1])
        d.point((x + 2, y - 9), fill=(214, 220, 226))
        d.rectangle((x - 1, y - 3, x + 1, y), fill=(52, 88, 170))
        d.rectangle((x - 1, y - 5, x + 1, y - 4), fill=(196, 150, 118))
        d.line((x - 1, y - 6, x + 1, y - 6), fill=(150, 154, 160))
        d.point((x - 1, y + 1), fill=(44, 34, 32))
        d.point((x + 1, y + 1), fill=(44, 34, 32))
    for x, y, f in ((61, 76, (120, 60, 30)), (62, 76, (96, 48, 26)), (63, 76, (120, 60, 30)), (62, 75, (255, 176, 60)), (61, 75, (240, 110, 34)), (63, 75, (240, 110, 34)),
                    (62, 74, (255, 224, 130)), (62, 73, (250, 150, 50))):
        d.point((x, y), fill=f)
    # Rahmen innen abdunkeln
    a = np.asarray(im).astype(float)
    y, x = np.mgrid[0:H, 0:B]
    rand = np.minimum.reduce([x, B - 1 - x, y, H - 1 - y])
    a *= (0.72 + 0.28 * np.clip(rand / 5, 0, 1))[..., None]
    return Image.fromarray(a.astype(np.uint8))


def main():
    if '--bild' in sys.argv:
        g = Image.new('RGB', (2 * B * 5 + 10, 2 * H * 5 + 10), (40, 34, 30))
        for i, art in enumerate(LAGEN):
            g.paste(bild(art).resize((B * 5, H * 5), Image.NEAREST), (i % 2 * (B * 5 + 10), i // 2 * (H * 5 + 10)))
        g.save(sys.argv[sys.argv.index('--bild') + 1])
        return
    ZIEL.mkdir(parents=True, exist_ok=True)
    for art in LAGEN:
        bild(art).convert('RGBA').save(ZIEL / f'{art}.png', optimize=True)
    print('fertig')


if __name__ == '__main__':
    main()
