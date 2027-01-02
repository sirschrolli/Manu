#!/usr/bin/env python3
"""
Die Pilzhöhle (3.3.5), selbst gezeichnet – der Riesenbovist:

* block/fungal/puffball_side – die pralle Haut: cremeweiß, nach unten ockergelb, über und über mit winzigen Stachelwarzen (heller
  Kopf, dunkler Schatten darunter); ganz unten weiße Myzelfäden, die ihn im Boden halten.
* block/fungal/puffball_top – oben: cremeweiß mit Warzen, in der Mitte der dunkle Schlot, ringsum brauner Sporenstaub.
* block/fungal/puffball_puffed_side – nach dem Puff: eingefallen, ocker und braun, die Haut liegt in waagrechten Falten.
* block/fungal/puffball_puffed_top – oben aufgerissen: ein gezackter Riss, darin die dunkelbraune Sporenmasse.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py fungal_textures
Vorschau:                        python3 tools/fungal_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys

import numpy as np
from PIL import Image

N = 16

SKIN = [(0.0, (110, 84, 46)), (0.25, (170, 138, 88)), (0.5, (222, 200, 150)), (0.7, (240, 228, 196)), (0.86, (250, 244, 226)),
        (1.0, (255, 252, 242))]
WART = [(0.0, (88, 60, 30)), (0.5, (150, 112, 66)), (1.0, (222, 190, 136))]
SPORE = [(0.0, (60, 40, 20)), (0.5, (112, 80, 42)), (1.0, (176, 136, 82))]
MYCEL = [(0.0, (150, 144, 134)), (1.0, (248, 246, 240))]
DEFLATED = [(0.0, (70, 50, 26)), (0.3, (120, 92, 54)), (0.6, (172, 140, 94)), (0.85, (210, 186, 140)), (1.0, (232, 214, 176))]


def _ramp(heat: np.ndarray, ramp) -> np.ndarray:
    xs = [p[0] for p in ramp]
    return np.stack([np.interp(heat, xs, [c[1][j] for c in ramp]) for j in range(3)], -1)


def _image(rgb: np.ndarray) -> Image.Image:
    a = np.full((N, N, 1), 255.0)
    return Image.fromarray(np.clip(np.concatenate([rgb, a], -1), 0, 255).astype(np.uint8), "RGBA")


def _warts(rgb: np.ndarray, heat: np.ndarray, rnd: random.Random, chance: float, fade_from: int = 16) -> None:
    """Stachelwarzen: in Zellen von 4 x 4 Pixeln je höchstens eine – ein heller Kopf, darunter ein Schatten."""
    for cy in range(0, N, 4):
        for cx in range(0, N, 4):
            if rnd.random() > chance:
                continue
            x = cx + rnd.randrange(3)
            y = cy + rnd.randrange(3)
            if y >= fade_from:
                continue
            tip = 0.8 - max(0.0, (y - 8) / 16)
            rgb[y, x] = _ramp(np.array([tip]), WART)[0]
            if y + 1 < N:
                rgb[y + 1, x] = rgb[y + 1, x] * 0.55 + _ramp(np.array([0.25]), WART)[0] * 0.45


def puffball_side() -> Image.Image:
    rnd = random.Random(3305)
    yy, xx = np.mgrid[0:N, 0:N].astype(float) + 0.5
    # oben cremeweiß, nach unten (die Seite zeigt im Modell nur den unteren Teil des Bildes) ockergelb
    heat = 0.95 - np.clip((yy - 4.0) / 12.0, 0, 1) ** 1.6 * 0.55
    heat += 0.03 * np.sin(2 * math.pi * xx / N * 2 + 0.6) + np.array([[rnd.uniform(-0.025, 0.025) for _ in range(N)] for _ in range(N)])
    rgb = _ramp(np.clip(heat, 0, 1), SKIN)
    _warts(rgb, heat, rnd, 0.7, fade_from=14)
    # ganz unten: weiße Myzelfäden
    for x in range(N):
        if rnd.random() < 0.55:
            length = rnd.randrange(1, 3)
            for y in range(N - length, N):
                rgb[y, x] = _ramp(np.array([0.85 - (N - 1 - y) * 0.1]), MYCEL)[0]
    return _image(rgb)


def puffball_top() -> Image.Image:
    rnd = random.Random(3306)
    yy, xx = np.mgrid[0:N, 0:N].astype(float) + 0.5
    r = np.hypot(xx - 8.0, yy - 8.0)
    heat = 0.93 - np.clip((r - 5.0) / 5.0, 0, 1) * 0.12 + np.array([[rnd.uniform(-0.02, 0.02) for _ in range(N)] for _ in range(N)])
    rgb = _ramp(np.clip(heat, 0, 1), SKIN)
    _warts(rgb, heat, rnd, 0.6)
    # Sporenstaub rings um den Schlot (fleckig), dann der Kragen und das Loch
    for y in range(N):
        for x in range(N):
            d = r[y, x]
            if d < 1.3:
                rgb[y, x] = _ramp(np.array([0.05]), SPORE)[0]
            elif d < 2.2:
                rgb[y, x] = _ramp(np.array([0.55 + rnd.uniform(-0.1, 0.1)]), SPORE)[0]
            elif d < 4.2 and rnd.random() < 0.75 - (d - 2.2) * 0.3:
                rgb[y, x] = rgb[y, x] * 0.45 + _ramp(np.array([0.8]), SPORE)[0] * 0.55
    return _image(rgb)


def puffball_puffed_side() -> Image.Image:
    rnd = random.Random(3307)
    yy, xx = np.mgrid[0:N, 0:N].astype(float) + 0.5
    # waagrechte Falten der eingefallenen Haut, leicht gewellt
    fold = np.sin(2 * math.pi * (yy + 0.6 * np.sin(2 * math.pi * xx / N * 2)) / 3.2)
    heat = 0.55 + 0.18 * fold - np.clip((yy - 8.0) / 8.0, 0, 1) * 0.2
    heat += np.array([[rnd.uniform(-0.04, 0.04) for _ in range(N)] for _ in range(N)])
    rgb = _ramp(np.clip(heat, 0, 1), DEFLATED)
    for _ in range(9):
        x, y = rnd.randrange(N), rnd.randrange(6, N)
        rgb[y, x] = _ramp(np.array([0.2]), SPORE)[0]                       # Sporenflecken
    return _image(rgb)


def puffball_puffed_top() -> Image.Image:
    rnd = random.Random(3308)
    yy, xx = np.mgrid[0:N, 0:N].astype(float) + 0.5
    r = np.hypot(xx - 8.0, yy - 8.0)
    a = np.arctan2(yy - 8.0, xx - 8.0)
    fold = np.sin(a * 7.0 + r * 0.8)
    heat = 0.6 + 0.16 * fold + np.array([[rnd.uniform(-0.04, 0.04) for _ in range(N)] for _ in range(N)])
    rgb = _ramp(np.clip(heat, 0, 1), DEFLATED)
    # der gezackte Riss: ein Stern aus Lappen, darin die Sporenmasse
    edge = 3.2 + 1.1 * np.sin(a * 5.0 + 0.4)
    inside = r < edge
    mass = 0.3 + 0.25 * np.array([[rnd.random() for _ in range(N)] for _ in range(N)])
    rgb[inside] = _ramp(mass[inside], SPORE)
    rim = (r >= edge) & (r < edge + 1.0)
    rgb[rim] = _ramp(np.full(int(rim.sum()), 0.9), DEFLATED)
    return _image(rgb)


def build(put) -> None:
    put("block/fungal/puffball_side", puffball_side())
    put("block/fungal/puffball_top", puffball_top())
    put("block/fungal/puffball_puffed_side", puffball_puffed_side())
    put("block/fungal/puffball_puffed_top", puffball_puffed_top())


if __name__ == "__main__":
    images = [puffball_side(), puffball_top(), puffball_puffed_side(), puffball_puffed_top()]
    out = sys.argv[1] if len(sys.argv) > 1 else "fungal.png"
    scale = 10
    sheet = Image.new("RGBA", (len(images) * (N * scale + 10), N * scale), (60, 60, 70, 255))
    for i, img in enumerate(images):
        sheet.paste(img.resize((N * scale, N * scale), Image.NEAREST), (i * (N * scale + 10), 0))
    sheet.save(out)
