#!/usr/bin/env python3
"""
Texturen der Dungeons (3.2.5), selbst gezeichnet:

- block/dungeon_gate_<art>: der Schlund eines Dungeons, bewegt und kachelbar wie ein Netherportal – ein wogendes Feld, durch das
  helle Adern wandern, je Art in eigener Farbe und mit eigenem Treiben darin:
    Gruft (crypt)       violettes Dunkel, fahle Seelenfunken steigen langsam auf
    Schmiede (forge)    Glut und Schlacke, Funken stieben nach oben
    Eis (ice)           tiefes Frostblau, Schneeflocken sinken
    Versunkenes (sunken) Meergrün, Luftblasen perlen auf
- block/dungeon_exit: der Rückweg – warmes, goldweißes Licht, in dem es funkelt.
- item/dungeon_gate, item/dungeon_exit: ein steinerner Torbogen, darin der dunkle (bzw. goldene) Wirbel.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py dungeon_textures
Vorschau:                        python3 tools/dungeon_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

N = 16
FRAMES = 32

# Farbverläufe der Schlunde: (Wert, Farbe) von ganz dunkel bis zur hellsten Ader
RAMPS = {
    "crypt": [(0.0, (5, 3, 9)), (0.22, (22, 12, 34)), (0.42, (52, 30, 80)), (0.6, (98, 66, 140)), (0.76, (150, 120, 196)),
              (0.9, (206, 190, 236)), (1.0, (244, 240, 255))],
    "forge": [(0.0, (8, 2, 0)), (0.22, (44, 8, 2)), (0.42, (112, 24, 6)), (0.6, (196, 62, 12)), (0.76, (246, 132, 30)),
              (0.9, (255, 204, 96)), (1.0, (255, 246, 210))],
    "ice": [(0.0, (2, 6, 16)), (0.22, (8, 26, 58)), (0.42, (20, 66, 120)), (0.6, (50, 126, 186)), (0.76, (110, 190, 232)),
            (0.9, (190, 236, 255)), (1.0, (246, 254, 255))],
    "sunken": [(0.0, (1, 8, 8)), (0.22, (4, 34, 30)), (0.42, (10, 78, 66)), (0.6, (26, 130, 110)), (0.76, (76, 196, 168)),
               (0.9, (170, 240, 220)), (1.0, (236, 255, 248))],
    "exit": [(0.0, (70, 40, 8)), (0.22, (128, 84, 18)), (0.42, (190, 140, 40)), (0.6, (236, 190, 76)), (0.76, (255, 222, 128)),
             (0.9, (255, 244, 200)), (1.0, (255, 255, 255))],
}
SEEDS = {"crypt": 32501, "forge": 32502, "ice": 32503, "sunken": 32504, "exit": 32505}


def _ramp(heat: np.ndarray, ramp) -> np.ndarray:
    xs = [p[0] for p in ramp]
    return np.stack([np.interp(heat, xs, [c[1][j] for c in ramp]) for j in range(3)], -1)


def gate(kind: str) -> Image.Image:
    """
    Der Schlund als Bildfolge: wie der Abgrundriss ein verzerrtes Wellenfeld, dessen Nullstellen als helle Adern wandern – darüber
    das Treiben der Art (Funken, Flocken, Blasen). Nahtlos über 32 Bilder und über die Kanten.
    """
    rnd = random.Random(SEEDS[kind])
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    waves = [(k, rnd.choice([1, -1]), rnd.uniform(0, 2 * math.pi), a)
             for k, a in (((1, 0), 1.0), ((0, 1), 0.9), ((1, 1), 0.7), ((1, -1), 0.6), ((2, 1), 0.35), ((1, 2), 0.3))]
    warp_x = ((rnd.choice([1, 2]), rnd.choice([-1, 1])), rnd.uniform(0, 2 * math.pi))
    warp_y = ((rnd.choice([1, 2]), rnd.choice([-1, 1])), rnd.uniform(0, 2 * math.pi))
    ramp = RAMPS[kind]
    # das Treiben: (x, y, Geschwindigkeit in Kacheln je Umlauf, Helligkeit); Richtung je Art
    motes = [(rnd.uniform(0, N), rnd.uniform(0, N), rnd.choice([1, 1, 2]), rnd.uniform(0.55, 0.95)) for _ in range(5)]
    rising = kind in ("crypt", "forge", "sunken")
    sheet = np.zeros((N * FRAMES, N, 4), dtype=np.uint8)
    for f in range(FRAMES):
        t = f / FRAMES
        (kx, ky), px0 = warp_x
        (qx, qy), py0 = warp_y
        px = xx + 1.6 * np.sin(2 * math.pi * (kx * xx + ky * yy) / N + 2 * math.pi * t + px0)
        py = yy + 1.6 * np.cos(2 * math.pi * (qy * xx - qx * yy) / N - 2 * math.pi * t + py0)
        v = np.zeros((N, N))
        total = 0.0
        for (k0, k1), m, ph, a in waves:
            v += a * np.sin(2 * math.pi * (k0 * px + k1 * py) / N + 2 * math.pi * m * t + ph)
            total += a
        v /= total
        ridge = (1 - np.abs(v)) ** (6.0 if kind != "exit" else 3.5)
        body = 0.5 + 0.5 * v
        if kind == "exit":
            heat = np.clip(0.42 + 0.26 * body + 0.4 * ridge, 0, 1)
        else:
            heat = np.clip(0.08 + 0.34 * body ** 1.5 + 0.6 * ridge, 0, 1)
        rgb = _ramp(heat, ramp)
        for mx, my, speed, b in motes:
            drift = t * N * speed
            y = (my - drift) % N if rising else (my + drift) % N
            sway = 0.8 if kind in ("ice", "crypt") else 0.4
            x = (mx + sway * math.sin(2 * math.pi * (t * speed + my / N))) % N
            ix, iy = int(x) % N, int(y) % N
            top = _ramp(np.array([1.0]), ramp)[0]
            if kind == "sunken":
                # eine Blase: heller Punkt, darüber ein Schimmer
                rgb[iy, ix] = rgb[iy, ix] * (1 - b) + top * b
                rgb[(iy - 1) % N, ix] = rgb[(iy - 1) % N, ix] * (1 - 0.35 * b) + top * 0.35 * b
            elif kind == "exit":
                # Funkeln: ein Kreuz, das auf- und abschwillt
                pulse = 0.5 + 0.5 * math.sin(2 * math.pi * (t * 2 + mx / N))
                for dx, dy, w in ((0, 0, 1.0), (1, 0, 0.45), (-1, 0, 0.45), (0, 1, 0.45), (0, -1, 0.45)):
                    jx, jy = (ix + dx) % N, (iy + dy) % N
                    a = b * w * pulse
                    rgb[jy, jx] = rgb[jy, jx] * (1 - a) + np.array([255, 255, 255]) * a
            else:
                rgb[iy, ix] = rgb[iy, ix] * (1 - b) + top * b
        alpha = np.full((N, N, 1), 226.0 if kind != "exit" else 214.0)
        sheet[f * N:(f + 1) * N] = np.clip(np.concatenate([rgb, alpha], -1), 0, 255).astype(np.uint8)
    return Image.fromarray(sheet, "RGBA")


# =============================================================================
# Gegenstände: der Torbogen mit dem Wirbel
# =============================================================================

STONE = [(38, 38, 44), (62, 62, 70), (88, 88, 96), (112, 112, 120), (138, 138, 146)]


def icon(kind: str) -> Image.Image:
    """Ein Torbogen aus grauem Stein (Licht von links oben, Fugen), darin ein Wirbel mit drei Armen, der zur Mitte hin hell wird."""
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 7.5, 7.5
    ramp = RAMPS[kind]
    for y in range(N):
        for x in range(N):
            fx, fy = x + 0.5, y + 0.5
            outer = abs(fx - 8) <= 7.6 and (fy >= cy or math.hypot(fx - 8, fy - cy) <= 7.6)
            inner = abs(fx - 8) <= 4.6 and (fy >= cy or math.hypot(fx - 8, fy - cy) <= 4.6) and fy <= 14
            if inner:
                r = math.hypot(fx - 8, fy - 9.5)
                th = math.atan2(fy - 9.5, fx - 8)
                arm = 0.5 + 0.5 * math.sin(3 * th + 3.2 * math.log(r + 0.6))
                heat = max(0.0, min(1.0, 0.12 + 0.42 * arm * (1 - r / 7) + 0.62 * max(0.0, 1 - r / 3.2)))
                if kind == "exit":
                    heat = min(1.0, heat * 0.75 + 0.3)
                c = _ramp(np.array([heat]), ramp)[0]
                px[x, y] = (int(c[0]), int(c[1]), int(c[2]), 255)
            elif outer:
                # Fugen: im Bogen strahlenförmig, in den Pfeilern waagerecht
                in_arch = fy < cy
                if in_arch:
                    ang = math.degrees(math.atan2(cy - fy, fx - 8))
                    seam = any(abs(ang - a) < 7 for a in (30, 60, 90, 120, 150))
                else:
                    seam = y in (10, 13) and (x <= 2 or x >= 13)
                edge = not (abs(fx - 8) <= 6.6 and (fy >= cy - 0.5 or math.hypot(fx - 8, fy - cy) <= 6.6)) or y == N - 1
                shade = 3 if (fx < 8) else 2
                if y >= 14:
                    shade = 2
                if seam:
                    shade = 1
                if edge:
                    shade = 0
                # Innenkante des Bogens: eine helle Kante oben links, dunkel unten rechts
                px[x, y] = STONE[shade] + (255,)
    # Licht auf der Innenkante oben links
    for y in range(N):
        for x in range(N):
            if px[x, y][3] and px[x, y][:3] in (tuple(STONE[2]), tuple(STONE[3])):
                right = px[min(x + 1, N - 1), y]
                if right[3] and right[:3] not in [tuple(s) for s in STONE]:
                    px[x, y] = STONE[4] + (255,)
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    for kind in ("crypt", "forge", "ice", "sunken"):
        put(f"block/dungeon_gate_{kind}", gate(kind))
    put("block/dungeon_exit", gate("exit"))
    put("item/dungeon_gate", icon("crypt"))
    put("item/dungeon_exit", icon("exit"))


def preview(path: str) -> None:
    """Je Schlund drei Bilder der Folge (3×3 gekachelt) und die beiden Gegenstände, achtfach vergrößert."""
    tiles = []
    for kind in ("crypt", "forge", "ice", "sunken", "exit"):
        sheet = gate(kind)
        row = []
        for f in (0, 10, 20):
            frame = sheet.crop((0, f * N, N, (f + 1) * N))
            big = Image.new("RGBA", (N * 3, N * 3))
            for i in range(3):
                for j in range(3):
                    big.paste(frame, (i * N, j * N))
            row.append(big.resize((N * 3 * 4, N * 3 * 4), Image.NEAREST))
        tiles.append(row)
    w = N * 3 * 4
    out = Image.new("RGBA", (w * 3 + 40 + 2 * N * 8, w * 5 + 40), (40, 40, 48, 255))
    for r, row in enumerate(tiles):
        for c, img in enumerate(row):
            out.paste(img, (10 + c * (w + 5), 10 + r * (w + 5)), img)
    for k, kind in enumerate(("crypt", "exit")):
        ic = icon(kind).resize((N * 8, N * 8), Image.NEAREST)
        out.paste(ic, (w * 3 + 30, 10 + k * (N * 8 + 10)), ic)
    out.save(path)


if __name__ == "__main__":
    preview(sys.argv[1] if len(sys.argv) > 1 else "dungeon_preview.png")
