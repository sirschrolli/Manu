#!/usr/bin/env python3
"""
Das Gestein ganz unten im Urmeer (2.0) im Vanilla-Stil (siehe tools/vanilla_style.py):

  * Druckstein: fast schwarzer, blauvioletter Fels, von sechshundert Blöcken Wasser zu dünnen Lagen zusammengepresst; hier und da blitzt ein Kristallsplitter
  * Drucksteinziegel und gemeißelter Druckstein (ein Auge, das aus der Tiefe schaut – sein Rand leuchtet)
  * Knochensand: bleicher Grund aus zerriebenen Knochen und Schalen
  * Leuchtschlick: schwarzgrüner Schlamm, in dem winzige Lichter wohnen (eigene leuchtende Ebene)
  * Tiefenkristall: violettblaue, von innen leuchtende Facetten
  * Aquamarin und Seesilber im Druckstein (nur die Ebene darüber kommt vom vorhandenen Erz; hier steht nichts)

Wird von tools/generate_textures.py aufgerufen: build(put).
"""
from __future__ import annotations

import math
import random
from typing import Callable

from PIL import Image

import pixelart as pa
import vanilla_style as vs
from pixelart import hexc

N = 16

DRUCK = vs.tones("#333a55", 5, spread=0.30, cool=255, warm=225, hue=10, sat=0.05)
DRUCK_ZIEGEL = vs.tones("#39405e", 7, spread=0.34, cool=255, warm=225, hue=10, sat=0.06)
DRUCK_PLATTE = vs.tones("#414a6b", 7, spread=0.30, cool=255, warm=225, hue=10, sat=0.06)
SPLITTER = [hexc("#6a5cd8"), hexc("#8fb8ff")]
KNOCHEN = vs.tones("#a9a292", 5, spread=0.20, cool=40, warm=50, hue=4, sat=0.04)     # (grauer als Knochen: die Gerippe sollen sich davon abheben)
KNOCHEN_DUNKEL = hexc("#7d7566")
KNOCHEN_HELL = hexc("#f4efe0")
SCHLICK = vs.tones("#1d3a3c", 5, spread=0.26, cool=195, warm=165, hue=12, sat=0.10)
LICHT = [hexc("#2fa89c"), hexc("#58e8cc"), hexc("#c8fff0")]
LICHT_GOLD = [hexc("#c98a2e"), hexc("#ffcf5e")]
KRISTALL = [hexc(c) for c in ("#1e1650", "#2e2278", "#4334a8", "#5b49d6", "#7a6cf2", "#9c96ff", "#bfd0ff", "#eefaff")]
AUGE = [hexc("#3a2fa0"), hexc("#7a66ff"), hexc("#b8d0ff"), hexc("#ffffff")]


def druckstein() -> Image.Image:
    """Dünne, zusammengepresste Lagen; jede läuft in ihrer eigenen, flachen Welle und reißt an anderer Stelle ab. Wenige Splitter."""
    rnd = random.Random(70101)
    koerner = vs.noise(70102, 8, 16)
    weit = vs.noise(70103, 2, 2)
    lagen = [(0.0, 1, 1.7), (1.9, 3, 0.9), (3.6, 2, 2.9), (5.4, 0, 4.2), (6.9, 3, 5.1), (8.8, 2, 0.2), (10.3, 1, 3.3), (12.1, 4, 2.2), (13.4, 2, 5.7), (14.9, 3, 4.6)]
    g = vs.grid(2)
    for x in range(N):
        kanten = [(y0 + 0.75 * math.sin(2 * math.pi * x / N + ph) + 0.45 * math.sin(4 * math.pi * x / N + ph * 2.3), ton) for y0, ton, ph in lagen]
        for y in range(N):
            ton = kanten[-1][1]
            for k, t in kanten:
                if y >= k:
                    ton = t
            v = ton + (koerner[y][x] - 0.5) * 2.4 + (weit[y][x] - 0.5) * 1.6
            g[y][x] = max(0, min(4, int(round(v))))
    img = vs.paint(vs.despeckle(g, passes=1), DRUCK)
    for _ in range(3):
        x, y = rnd.randrange(N), rnd.randrange(N)
        img.putpixel((x, y), pa.mix(img.getpixel((x, y)), SPLITTER[rnd.randrange(2)], 0.55))
    return img


def druckziegel() -> Image.Image:
    g = vs.bricks(70201, [(4, [3, 11]), (4, [7, 15]), (4, [2, 9]), (4, [6, 13])])
    img = vs.paint(g, DRUCK_ZIEGEL)
    rnd = random.Random(70202)
    for _ in range(2):
        x, y = rnd.randrange(N), rnd.randrange(N)
        if g[y][x] >= 3:
            img.putpixel((x, y), pa.mix(img.getpixel((x, y)), SPLITTER[rnd.randrange(2)], 0.5))
    return img


def gemeisselt() -> tuple[Image.Image, Image.Image]:
    """Eine glatte Platte, darin ein Auge mit geschlitztem Stern; Rand und Stern leuchten."""
    g = vs.polished(70301, shares=(0.2, 0.45, 0.35))
    for y in range(N):
        for x in range(N):
            g[y][x] = 4 + g[y][x]
    for y in range(1, 15):
        for x in range(1, 15):
            g[y][x] = 1 + (1 if (x * 3 + y) % 7 == 0 else 0)
    vs.bevel_frame(g, 1, 1, 14, 14, light=6, dark=0)
    img = vs.paint(g, DRUCK_PLATTE)
    glow = pa.new()
    for x in range(2, 14):
        t = (x - 7.5) / 5.5
        h = 3.4 * math.sqrt(max(0.0, 1 - t * t)) * (1 - 0.18 * abs(t))
        for y in (int(round(7.5 - h)), int(round(7.5 + h))):
            c = AUGE[1] if abs(t) < 0.8 else AUGE[0]
            img.putpixel((x, y), c)
            glow.putpixel((x, y), c)
    for y in range(5, 11):
        c = AUGE[3] if y in (7, 8) else AUGE[2] if y in (6, 9) else AUGE[1]
        for x in ((7, 8) if 6 <= y <= 9 else (7,)):
            img.putpixel((x, y), c)
            glow.putpixel((x, y), c)
    return img, glow


def knochensand() -> Image.Image:
    """Feiner, bleicher Sand; darin helle und dunkle Splitter von zwei, drei Bildpunkten."""
    img = vs.paint(vs.quantize(vs.layered(70401, [(8, 8, 0.5), (4, 4, 0.3), (16, 16, 0.5)]), (0.10, 0.26, 0.34, 0.20, 0.10)), KNOCHEN)
    rnd = random.Random(70402)
    for i in range(7):
        x, y = rnd.randrange(N), rnd.randrange(N)
        dx, dy = rnd.choice(((1, 0), (0, 1), (1, 1), (1, -1)))
        for k in range(rnd.choice((2, 2, 3))):
            q = ((x + dx * k) % N, (y + dy * k) % N)
            img.putpixel(q, KNOCHEN_HELL if i % 2 == 0 else KNOCHEN_DUNKEL)
        if i % 2 == 0:                                                  # der Schatten unter dem hellen Splitter
            img.putpixel((x, (y + 1) % N), pa.mix(img.getpixel((x, (y + 1) % N)), KNOCHEN_DUNKEL, 0.6))
    return img


def leuchtschlick() -> tuple[Image.Image, Image.Image]:
    img = vs.paint(vs.quantize(vs.layered(70501, [(3, 3, 0.5), (6, 6, 0.35), (16, 16, 0.25)]), (0.16, 0.28, 0.28, 0.18, 0.10)), SCHLICK)
    glow = pa.new()
    for x, y, art in ((2, 3, 2), (7, 1, 1), (12, 4, 0), (5, 8, 1), (10, 9, 2), (14, 12, 1), (1, 12, 0), (7, 14, 3), (13, 7, 3), (4, 5, 0)):
        c = LICHT[art] if art < 3 else LICHT_GOLD[1]
        rand = LICHT[0] if art < 3 else LICHT_GOLD[0]
        img.putpixel((x, y), c)
        glow.putpixel((x, y), c)
        if art == 2:
            for q in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
                q = (q[0] % N, q[1] % N)
                img.putpixel(q, pa.mix(img.getpixel(q), rand, 0.7))
                glow.putpixel(q, rand[:3] + (110,))
    return img, glow


def kristall() -> tuple[Image.Image, Image.Image]:
    """Dicht an dicht gewachsene Kristalle: schräge, schlanke Säulen; links fängt jede das Licht, rechts liegt sie im Schatten, oben eine helle Spitze.
    Zweites Bild: was davon im Dunkeln leuchtet (die hellen Kanten ganz, das Innere halb)."""
    rnd = random.Random(70611)
    g = vs.grid(1)
    # Säulen: Mitte unten, Breite, Höhe der Spitze, Neigung
    saeulen = [(13.2, 3.6, 12, 0.10), (4.6, 3.4, 11, -0.08), (9.6, 3.8, 6, 0.12), (0.6, 4.2, 4, 0.10), (14.0, 3.2, 1, -0.14), (6.0, 4.6, 0, 0.0)]
    for mitte, breit, spitze, neig in saeulen:
        hell = rnd.choice((4, 5, 5))
        for dy in range(N):
            y = (spitze + dy) % N
            if dy > 11:
                break
            m = mitte + neig * (N - dy)
            halb = min(breit / 2, 0.35 + dy * 0.62)
            for x in range(-4, N + 4):
                d = x - m
                if abs(d) > halb:
                    continue
                u = d / max(0.4, halb)
                v = hell + 1 if u < -0.4 else hell - 1 if u < 0.3 else hell - 3
                if dy == 0:
                    v = 7
                elif dy == 1 and u < 0.3:
                    v = 6
                elif u < -0.4 and dy % 6 == 3:
                    v += 1
                g[y][x % N] = max(0, min(7, v))
    img = vs.paint(g, KRISTALL)
    glow = pa.new()
    for y in range(N):
        for x in range(N):
            if g[y][x] >= 2:
                glow.putpixel((x, y), img.getpixel((x, y))[:3] + ({2: 70, 3: 110, 4: 160, 5: 215}.get(g[y][x], 255),))
    return img, glow


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/pressure_stone", druckstein())
    put("block/pressure_stone_bricks", druckziegel())
    a, b = gemeisselt()
    put("block/chiseled_pressure_stone", a)
    put("block/chiseled_pressure_stone_glow", b)
    put("block/bone_sand", knochensand())
    a, b = leuchtschlick()
    put("block/lantern_silt", a)
    put("block/lantern_silt_glow", b)
    a, b = kristall()
    put("block/deep_crystal", a)
    put("block/deep_crystal_glow", b)


if __name__ == "__main__":
    import sys
    bilder: dict[str, Image.Image] = {}
    build(lambda n, i: bilder.__setitem__(n.split("/")[-1], i))
    vs.preview({k: v.convert("RGBA") for k, v in bilder.items() if not k.endswith("_glow")}, sys.argv[1], zoom=8, tile=2, cols=4)
