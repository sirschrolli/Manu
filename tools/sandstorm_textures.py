#!/usr/bin/env python3
"""
Sandsturm (3.3.8), selbst gezeichnet: die Teilchen, die der Wind vorbeiträgt – weiß, die Farbe des Sands gibt das Spiel dazu.

  particle/sand_grain_0..3   winzige, weiche Körner (8 x 8): ein Punkt, ein länglicher Splitter, ein Doppelkorn, ein Krümel
  particle/sand_cloud_0..5   blasse Schwaden (32 x 32): weich auslaufend, zerfasert, jeder anders

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py sandstorm_textures
Vorschau:                        python3 tools/sandstorm_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys

import numpy as np
from PIL import Image

SEED = 33308


def _soft(size: int, spots: list[tuple[float, float, float, float]]) -> np.ndarray:
    """Weiche Punkte (Mitte x, y, Halbmesser, Deckkraft) auf einem Feld size x size, Deckkraft 0..1."""
    ys, xs = np.mgrid[0:size, 0:size] + 0.5
    alpha = np.zeros((size, size))
    for cx, cy, r, a in spots:
        d = np.sqrt((xs - cx) ** 2 + (ys - cy) ** 2) / r
        alpha = np.maximum(alpha, a * np.clip(1.0 - d * d, 0.0, 1.0) ** 0.8)
    return alpha


def _rgba(alpha: np.ndarray, tint: np.ndarray | None = None) -> Image.Image:
    size = alpha.shape[0]
    rgb = np.full((size, size, 3), 255.0) if tint is None else tint
    out = np.concatenate([rgb, (np.clip(alpha, 0.0, 1.0) * 255.0)[..., None]], -1)
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA")


def grains() -> list[Image.Image]:
    """Vier Körner: Punkt, Splitter, Doppelkorn, Krümel – mit hellem Kern und leicht gelblichem Rand (vom Spiel eingefärbt)."""
    shapes = [
        [(4.0, 4.0, 2.8, 1.0)],
        [(2.8, 4.0, 2.2, 1.0), (4.6, 4.1, 2.2, 0.95), (6.0, 4.2, 1.6, 0.75)],
        [(3.2, 3.4, 2.1, 1.0), (5.0, 5.0, 1.9, 0.9)],
        [(4.0, 4.0, 2.4, 0.95), (2.6, 5.4, 1.3, 0.65), (5.6, 2.6, 1.2, 0.55)],
    ]
    out = []
    for spots in shapes:
        alpha = _soft(8, spots)
        shade = 230.0 + 25.0 * np.clip(alpha, 0, 1)
        tint = np.stack([shade, shade, shade * 0.97], -1)
        out.append(_rgba(alpha, tint))
    return out


def _noise(size: int, rnd: random.Random, octaves: int = 4) -> np.ndarray:
    """Weiches, kachelfreies Rauschen 0..1 (Summe weich verblendeter Gitter)."""
    total = np.zeros((size, size))
    weight = 0.0
    for o in range(octaves):
        cells = 2 ** (o + 1)
        grid = np.array([[rnd.random() for _ in range(cells + 1)] for _ in range(cells + 1)])
        ys, xs = np.mgrid[0:size, 0:size] / size * cells
        ix = np.floor(xs).astype(int)
        iy = np.floor(ys).astype(int)
        tx = xs - ix
        ty = ys - iy
        tx = tx * tx * (3 - 2 * tx)
        ty = ty * ty * (3 - 2 * ty)
        a = grid[iy, ix]
        b = grid[iy, ix + 1]
        c = grid[iy + 1, ix]
        d = grid[iy + 1, ix + 1]
        layer = (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty
        w = 0.55 ** o
        total += layer * w
        weight += w
    return total / weight


def clouds() -> list[Image.Image]:
    """Sechs Schwaden: rund auslaufend, vom Rauschen zerfasert, in eine Richtung gezogen (wie vom Wind gekämmt)."""
    rnd = random.Random(SEED)
    size = 32
    out = []
    for k in range(6):
        n = _noise(size, rnd)
        ys, xs = np.mgrid[0:size, 0:size] + 0.5
        stretch = 1.25 + 0.35 * rnd.random()
        angle = rnd.random() * math.pi
        cx = size / 2 + (rnd.random() - 0.5) * 3
        cy = size / 2 + (rnd.random() - 0.5) * 3
        dx = xs - cx
        dy = ys - cy
        u = dx * math.cos(angle) + dy * math.sin(angle)
        v = -dx * math.sin(angle) + dy * math.cos(angle)
        d = np.sqrt((u / stretch) ** 2 + v ** 2) / (size * 0.42)
        body = np.clip(1.0 - d, 0.0, 1.0) ** 1.4
        alpha = body * np.clip(0.35 + 1.1 * (n - 0.3), 0.0, 1.0)
        alpha = alpha / max(alpha.max(), 1e-6) * 0.92
        shade = 238.0 + 17.0 * n
        tint = np.stack([shade, shade * 0.99, shade * 0.95], -1)
        out.append(_rgba(alpha, tint))
    return out


def build(put) -> None:
    for i, img in enumerate(grains()):
        put(f"particle/sand_grain_{i}", img)
    for i, img in enumerate(clouds()):
        put(f"particle/sand_cloud_{i}", img)


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else "sandstorm.png"
    images = grains() + clouds()
    scale = 8
    sheet = Image.new("RGBA", (len(images) * (32 * scale + 8), 32 * scale), (196, 170, 120, 255))
    x = 0
    for img in images:
        big = img.resize((img.width * scale * (32 // img.width), img.height * scale * (32 // img.height)), Image.NEAREST)
        sheet.alpha_composite(big, (x, 0))
        x += 32 * scale + 8
    sheet.save(target)
