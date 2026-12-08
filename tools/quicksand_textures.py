#!/usr/bin/env python3
"""
Treibsand (3.3.3), selbst gezeichnet: block/quicksand – auf den ersten Blick Sand wie jeder andere (dieselben warmen Körner, nur ein
wenig dunkler und feuchter), doch wer genau hinsieht, sieht ihn sich bewegen: Ganz langsam ziehen helle Ringe über die Fläche, als
atme etwas darunter. Bewegt (16 Bilder) und kachelbar über die Kanten.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py quicksand_textures
Vorschau:                        python3 tools/quicksand_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys

import numpy as np
from PIL import Image

N = 16
FRAMES = 16

# vom dunkelsten Korn bis zum hellsten Glanz: etwas dunkler und brauner als trockener Sand
RAMP = [(0.0, (172, 150, 104)), (0.3, (194, 176, 128)), (0.5, (208, 193, 146)), (0.7, (217, 204, 158)), (0.88, (226, 216, 172)),
        (1.0, (236, 229, 190))]
SEED = 33303


def _ramp(heat: np.ndarray) -> np.ndarray:
    xs = [p[0] for p in RAMP]
    return np.stack([np.interp(heat, xs, [c[1][j] for c in RAMP]) for j in range(3)], -1)


def grains() -> np.ndarray:
    """Die Körner: meist die Mitte, hier und da ein dunkles oder helles Korn (wie Sand, ruhig verteilt)."""
    rnd = random.Random(SEED)
    out = np.zeros((N, N))
    for y in range(N):
        for x in range(N):
            r = rnd.random()
            out[y, x] = 0.18 if r < 0.08 else 0.36 if r < 0.3 else 0.78 if r > 0.93 else 0.62 if r > 0.72 else 0.5
    return out


def quicksand() -> Image.Image:
    """Die Bildfolge: die Körner, darüber zwei sanfte, verzerrte Wellen, deren Kämme als helle Ringe wandern (nahtlos über 16 Bilder)."""
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    base = grains()
    sheet = np.zeros((N * FRAMES, N, 4), dtype=np.uint8)
    for f in range(FRAMES):
        t = f / FRAMES
        u = 2 * math.pi * xx / N
        v = 2 * math.pi * yy / N
        a = np.sin(u + 0.9 * np.sin(v + 2 * math.pi * t))
        b = np.sin(v + 0.9 * np.sin(u - 2 * math.pi * t) + math.pi / 3)
        field = 0.5 * (a + b)
        ridge = (1 - np.abs(field)) ** 7                       # schmale Kämme
        trough = np.clip(-field, 0, 1) ** 2                    # in den Mulden etwas dunkler, wie feucht
        heat = np.clip(base + 0.2 * ridge - 0.1 * trough, 0, 1)
        rgb = _ramp(heat)
        alpha = np.full((N, N, 1), 255.0)
        sheet[f * N:(f + 1) * N] = np.clip(np.concatenate([rgb, alpha], -1), 0, 255).astype(np.uint8)
    return Image.fromarray(sheet, "RGBA")


# Morast (3.3.7): nasser, fast schwarzer Schlamm, etwas wärmer als der gewöhnliche – glatter als Sand, mit nassem Glanz
MUD_RAMP = [(0.0, (42, 36, 36)), (0.3, (58, 50, 48)), (0.5, (71, 62, 57)), (0.7, (84, 74, 67)), (0.88, (106, 96, 86)),
            (1.0, (156, 146, 128))]
MUD_SEED = 33307
# zwei Blasen: Stelle (x, y) und wann sie aufsteigt (Anteil des Umlaufs)
BUBBLES = [(4.5, 5.5, 0.0), (11.5, 11.0, 0.5)]


def _mud_ramp(heat: np.ndarray) -> np.ndarray:
    xs = [p[0] for p in MUD_RAMP]
    return np.stack([np.interp(heat, xs, [c[1][j] for c in MUD_RAMP]) for j in range(3)], -1)


def mud_grains() -> np.ndarray:
    """Der Schlamm: ruhiger als Sand – fast überall die Mitte, nur hier und da etwas dunkler oder heller (nasse Klumpen)."""
    rnd = random.Random(MUD_SEED)
    out = np.zeros((N, N))
    for y in range(N):
        for x in range(N):
            r = rnd.random()
            out[y, x] = 0.26 if r < 0.1 else 0.4 if r < 0.35 else 0.6 if r > 0.85 else 0.48
    return out


def quagmire() -> Image.Image:
    """Die Bildfolge: der Schlamm, darüber ein matter, nasser Glanz, der langsam wandert, und zwei Blasen, die aufsteigen, sich weiten
    und platzen (nahtlos über 16 Bilder)."""
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    base = mud_grains()
    sheet = np.zeros((N * FRAMES, N, 4), dtype=np.uint8)
    for f in range(FRAMES):
        t = f / FRAMES
        u = 2 * math.pi * xx / N
        v = 2 * math.pi * yy / N
        a = np.sin(u + v + 2 * math.pi * t + 0.8 * np.sin(v - 2 * math.pi * t))
        b = np.sin(u - v + 0.7 * np.sin(u + 2 * math.pi * t) + math.pi / 4)
        field = 0.5 * (a + b)
        sheen = np.clip(field, 0, 1) ** 5                      # ein schmaler, nasser Glanz
        heat = base + 0.42 * sheen
        for bx, by, phase in BUBBLES:
            p = (t - phase) % 1.0
            if p < 0.4:
                # die Blase steigt auf und weitet sich: ein heller Ring, innen dunkel
                s = p / 0.4
                r = 0.6 + 1.6 * s
                dx = np.minimum(np.abs(xx + 0.5 - bx), N - np.abs(xx + 0.5 - bx))
                dy = np.minimum(np.abs(yy + 0.5 - by), N - np.abs(yy + 0.5 - by))
                d = np.sqrt(dx * dx + dy * dy)
                ring = np.clip(1 - np.abs(d - r) / 0.7, 0, 1) * (1 - 0.6 * s)
                inner = np.clip(1 - d / max(r, 0.6), 0, 1) * 0.15
                heat = heat + 0.5 * ring - inner
            elif p < 0.5:
                # geplatzt: ein paar dunkle Spritzer, die gleich vergehen
                dx = np.minimum(np.abs(xx + 0.5 - bx), N - np.abs(xx + 0.5 - bx))
                dy = np.minimum(np.abs(yy + 0.5 - by), N - np.abs(yy + 0.5 - by))
                d = np.sqrt(dx * dx + dy * dy)
                heat = heat - 0.12 * np.clip(1 - np.abs(d - 2.4) / 0.8, 0, 1)
        rgb = _mud_ramp(np.clip(heat, 0, 1))
        alpha = np.full((N, N, 1), 255.0)
        sheet[f * N:(f + 1) * N] = np.clip(np.concatenate([rgb, alpha], -1), 0, 255).astype(np.uint8)
    return Image.fromarray(sheet, "RGBA")


def build(put) -> None:
    put("block/quicksand", quicksand())
    put("block/quagmire", quagmire())


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "quicksand.png"
    rows = [quicksand(), quagmire()]
    sheet = Image.new("RGBA", (4 * (N * 3 * 8 + 8), len(rows) * (N * 3 * 8 + 8)), (60, 60, 70, 255))
    for row, img in enumerate(rows):
        frames = [img.crop((0, k * N, N, (k + 1) * N)) for k in (0, 4, 8, 12)]
        for i, fr in enumerate(frames):
            tile = Image.new("RGBA", (N * 3, N * 3))
            for ty in range(3):
                for tx in range(3):
                    tile.paste(fr, (tx * N, ty * N))
            sheet.paste(tile.resize((N * 3 * 8, N * 3 * 8), Image.NEAREST), (i * (N * 3 * 8 + 8), row * (N * 3 * 8 + 8)))
    sheet.save(out)
