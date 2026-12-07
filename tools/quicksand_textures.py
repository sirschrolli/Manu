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


def build(put) -> None:
    put("block/quicksand", quicksand())


if __name__ == "__main__":
    img = quicksand()
    out = sys.argv[1] if len(sys.argv) > 1 else "quicksand.png"
    frames = [img.crop((0, k * N, N, (k + 1) * N)) for k in (0, 4, 8, 12)]
    sheet = Image.new("RGBA", (len(frames) * (N * 3 * 8 + 8), N * 3 * 8), (60, 60, 70, 255))
    for i, fr in enumerate(frames):
        tile = Image.new("RGBA", (N * 3, N * 3))
        for ty in range(3):
            for tx in range(3):
                tile.paste(fr, (tx * N, ty * N))
        sheet.paste(tile.resize((N * 3 * 8, N * 3 * 8), Image.NEAREST), (i * (N * 3 * 8 + 8), 0))
    sheet.save(out)
