#!/usr/bin/env python3
"""
Das Uhrwerk (3.3.6), selbst gezeichnet:

* block/clockwork/spring_plate_top – die Platte der Sprungfeder: Messing mit einem Rautenmuster gegen das Ausrutschen, ein dunkler
  Rand, vier Nieten in den Ecken und in der Mitte ein eingeschlagenes Zahnrad.
* block/clockwork/spring_plate_edge – die Kante der Platte: Messing, oben im Licht, unten eine dunkle Fase (jede Reihe gleich, so passt
  sie bei jeder Höhe).
* block/clockwork/spring_plate_base – der Sockel: geschwärztes Eisen mit Nieten.
* block/clockwork/spring_plate_coil – die Feder: Windungen aus blankem Stahl vor dunklem Grund (senkrecht kachelbar).
* entity/spell/cog – das Zahnrad der Zauberwirkung (64 x 64): zwölf Zähne (wie die Zähne des Kranzes im Renderer), ein Kranz, sechs
  Speichen mit Fenstern, die Nabe aus Uhrbronze mit der Achse; Licht von oben links.
* entity/spell/cog_rim – der Kranz des Zahnrads (16 x 16): Messing, quer zur Dicke gewölbt.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py clockwork_textures
Vorschau:                        python3 tools/clockwork_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys

import numpy as np
from PIL import Image

N = 16

BRASS = [(0.0, (58, 36, 8)), (0.2, (110, 76, 20)), (0.42, (168, 120, 34)), (0.62, (212, 166, 62)), (0.8, (240, 208, 120)),
         (1.0, (255, 242, 196))]
BRONZE = [(0.0, (40, 22, 8)), (0.3, (98, 58, 20)), (0.6, (160, 102, 40)), (0.85, (214, 160, 78)), (1.0, (244, 210, 140))]
IRON = [(0.0, (10, 11, 14)), (0.3, (28, 31, 38)), (0.6, (54, 60, 72)), (0.85, (92, 100, 116)), (1.0, (140, 148, 162))]
STEEL = [(0.0, (40, 44, 52)), (0.35, (90, 98, 110)), (0.7, (160, 168, 180)), (1.0, (232, 238, 246))]


def _ramp(heat: np.ndarray, ramp) -> np.ndarray:
    xs = [p[0] for p in ramp]
    return np.stack([np.interp(heat, xs, [c[1][j] for c in ramp]) for j in range(3)], -1)


def _image(rgb: np.ndarray, alpha: np.ndarray | None = None) -> Image.Image:
    h, w = rgb.shape[:2]
    a = np.full((h, w, 1), 255.0) if alpha is None else alpha[..., None]
    return Image.fromarray(np.clip(np.concatenate([rgb, a], -1), 0, 255).astype(np.uint8), "RGBA")


def spring_plate_top() -> Image.Image:
    rnd = random.Random(3361)
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    # Rautenmuster: zwei Scharen schräger Rillen
    diamond = (np.abs(((xx + yy) % 4) - 1.5) < 0.6) | (np.abs(((xx - yy) % 4) - 1.5) < 0.6)
    heat = np.where(diamond, 0.5, 0.66) + (0.06 - (xx + yy) / (2 * N) * 0.12)
    heat += np.array([[rnd.uniform(-0.02, 0.02) for _ in range(N)] for _ in range(N)])
    rim = np.minimum(np.minimum(xx, yy), np.minimum(N - 1 - xx, N - 1 - yy))
    heat = np.where(rim == 0, 0.24, np.where(rim == 1, np.where(xx + yy < N, 0.8, 0.42), heat))
    # in der Mitte ein eingeschlagenes Zahnrad
    cx = cy = 7.5
    r = np.hypot(xx - cx, yy - cy)
    ang = np.arctan2(yy - cy, xx - cx)
    tooth = (np.abs(((ang / (2 * math.pi) * 8.0) % 1.0) - 0.5) < 0.22) & (r > 2.6) & (r < 3.7)
    gear = (r <= 2.7) | tooth
    heat = np.where(gear, np.where(r < 1.0, 0.3, 0.56 - (xx + yy - 15) * 0.02), heat)
    heat = np.where((r > 2.7) & (r < 3.2) & ~tooth, 0.34, heat)
    rgb = _ramp(np.clip(heat, 0, 1), BRASS)
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        rgb[y, x] = _ramp(np.array([0.95]), BRASS)[0]
        rgb[y + 1, x] = _ramp(np.array([0.3]), BRASS)[0]
    return _image(rgb)


def spring_plate_edge() -> Image.Image:
    heat = np.zeros((N, N))
    for x in range(N):
        heat[:, x] = 0.62 + (0.08 if x % 4 == 1 else 0.0) - x * 0.006
    rgb = _ramp(np.clip(heat, 0, 1), BRASS)
    return _image(rgb)


def spring_plate_base() -> Image.Image:
    rnd = random.Random(3362)
    heat = np.array([[0.4 + rnd.uniform(-0.05, 0.05) for _ in range(N)] for _ in range(N)])
    for x in range(N):
        heat[:, x] += 0.04 if x % 8 == 3 else 0.0
    for x in range(2, N, 4):
        heat[N - 1, x] = 0.9                                                  # Nieten an der Kante
    heat[0, :] = 0.25
    return _image(_ramp(np.clip(heat, 0, 1), IRON))


def spring_plate_coil() -> Image.Image:
    """Die Feder von der Seite: schräge Windungen aus Stahl (je vier Pixel eine), dazwischen der dunkle Grund."""
    rgb = np.zeros((N, N, 3))
    alpha = np.full((N, N), 255.0)
    for y in range(N):
        for x in range(N):
            # eine Windung: ein Band, das von links unten nach rechts oben steigt
            u = (y + x * 0.25) % 4.0
            if u < 1.6:
                light = 1.0 - abs(u - 0.6) / 1.0
                v = 0.35 + 0.55 * max(0.0, light) * (1.0 - abs(x - 7.5) / 12.0)
                rgb[y, x] = _ramp(np.array([v]), STEEL)[0]
            else:
                rgb[y, x] = _ramp(np.array([0.18]), IRON)[0]
    return _image(rgb, alpha)


def cog() -> Image.Image:
    """Das Zahnrad der Zauberwirkung: 64 x 64, außen durchsichtig, die Fenster zwischen den Speichen auch."""
    size = 64
    c = (size - 1) / 2.0
    R = size / 2.0
    root = R * 0.8
    rgb = np.zeros((size, size, 3))
    alpha = np.zeros((size, size))
    for y in range(size):
        for x in range(size):
            dx, dy = x - c, c - y                      # dy: nach oben positiv
            r = math.hypot(dx, dy)
            if r > R - 0.3:
                continue
            a = math.atan2(dy, dx)
            if r > root:
                # die Zähne: bei 0°, 30°, 60° … – oben 7° breit (halbe Breite), am Fuß etwas breiter
                k = (math.degrees(a) % 30.0)
                d = min(k, 30.0 - k)
                half = 7.0 + (R - r) / (R - root) * 2.5
                if d > half:
                    continue
            if R * 0.34 < r < R * 0.64:
                k = (math.degrees(a) + 30.0) % 60.0
                if 10.0 < k < 50.0:
                    continue                           # die Fenster
            lit = (-dx + dy) / max(1.0, r) * 0.5    # Licht von oben links
            if r < R * 0.1:
                v, ramp = 0.12, IRON                   # die Achse
            elif r < R * 0.34:
                v, ramp = 0.55 + 0.25 * lit - (0.15 if abs(r - R * 0.32) < 1.0 else 0.0), BRONZE
            elif r > root:
                v, ramp = 0.66 + 0.2 * lit, BRASS
            elif r > R * 0.64:
                v, ramp = 0.58 + 0.2 * lit - (0.2 if abs(r - root) < 1.0 or abs(r - R * 0.65) < 1.0 else 0.0), BRASS
            else:
                v, ramp = 0.5 + 0.2 * lit, BRONZE      # die Speichen
            rgb[y, x] = _ramp(np.array([min(1.0, max(0.0, v))]), ramp)[0]
            alpha[y, x] = 255.0
    return _image(rgb, alpha)


def cog_rim() -> Image.Image:
    heat = np.zeros((N, N))
    for x in range(N):
        heat[:, x] = 0.5 + 0.28 * (1.0 - abs(x - 7.5) / 7.5)
    for y in range(0, N, 4):
        heat[y, :] -= 0.12
    return _image(_ramp(np.clip(heat, 0, 1), BRASS))


def build(put) -> None:
    put("block/clockwork/spring_plate_top", spring_plate_top())
    put("block/clockwork/spring_plate_edge", spring_plate_edge())
    put("block/clockwork/spring_plate_base", spring_plate_base())
    put("block/clockwork/spring_plate_coil", spring_plate_coil())
    put("entity/spell/cog", cog())
    put("entity/spell/cog_rim", cog_rim())


if __name__ == "__main__":
    images = [spring_plate_top(), spring_plate_edge(), spring_plate_base(), spring_plate_coil(), cog().resize((N, N), Image.LANCZOS),
              cog_rim()]
    out = sys.argv[1] if len(sys.argv) > 1 else "clockwork.png"
    scale = 10
    sheet = Image.new("RGBA", (len(images) * (N * scale + 10), N * scale + 10 + 64 * 4), (60, 60, 70, 255))
    for i, img in enumerate(images):
        sheet.paste(img.resize((N * scale, N * scale), Image.NEAREST), (i * (N * scale + 10), 0))
    big = cog().resize((64 * 4, 64 * 4), Image.NEAREST)
    sheet.alpha_composite(big, (0, N * scale + 10))
    sheet.save(out)
