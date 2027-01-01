#!/usr/bin/env python3
"""Die Funken des Feuerwerks (seit 2.0): textures/entity/crown/sparks.png, 128 × 64. Oben Lichthof, Kern und Blitz (je 32 × 32), unten der Schweif (links hell, rechts verloschen).
Weiß mit Deckkraft: Die Farbe bekommt jeder Funke im Spiel (client/renderer/festival/SkyShowRenderer).

    python3 tools/funken_bild.py [ZIEL.png]
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image

ZIEL = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/kingdomsatwar/textures/entity/crown/sparks.png'


def bild() -> Image.Image:
    a = np.zeros((64, 128))
    y, x = np.mgrid[0:32, 0:32] - 15.5
    r = np.hypot(x, y) / 15.5
    a[0:32, 0:32] = np.clip(1 - r, 0, 1) ** 2.2                                               # Lichthof
    kern = np.clip(1.25 - r * 1.9, 0, 1) ** 1.4
    strahl = np.maximum(np.clip(1 - np.abs(x) / 1.6, 0, 1) * np.clip(1 - np.abs(y) / 15.5, 0, 1) ** 1.6, np.clip(1 - np.abs(y) / 1.6, 0, 1) * np.clip(1 - np.abs(x) / 15.5, 0, 1) ** 1.6)
    d1, d2 = (x + y) / 1.4142, (x - y) / 1.4142
    schraeg = np.maximum(np.clip(1 - np.abs(d1) / 1.3, 0, 1) * np.clip(1 - np.abs(d2) / 11, 0, 1) ** 1.8, np.clip(1 - np.abs(d2) / 1.3, 0, 1) * np.clip(1 - np.abs(d1) / 11, 0, 1) ** 1.8)
    a[0:32, 32:64] = np.clip(kern + 0.35 * strahl + 0.35 * schraeg, 0, 1)                     # Kern: acht kurze Strahlen (kein Kreuz)
    w = np.arctan2(y, x)
    zacken = 0.55 + 0.45 * np.cos(w * 7 + 0.6) * np.cos(w * 3 + 1.1)
    a[0:32, 64:96] = np.clip(1.15 - r / np.clip(zacken, 0.28, 1), 0, 1) ** 1.2                # Blitz
    v, u = np.mgrid[0:32, 0:128]
    q = np.abs(v - 15.5) / 15.5
    u = u / 127.0
    a[32:64] = np.clip(1 - q / (1.0 - 0.72 * u), 0, 1) ** 1.5 * (1 - u) ** 1.35                # Schweif
    rgba = np.zeros((64, 128, 4), np.uint8)
    rgba[..., :3] = 255
    rgba[..., 3] = np.round(a * 255)
    return Image.fromarray(rgba, 'RGBA')


if __name__ == '__main__':
    ziel = Path(sys.argv[1]) if len(sys.argv) > 1 else ZIEL
    ziel.parent.mkdir(parents=True, exist_ok=True)
    bild().save(ziel, optimize=True)
    print(ziel, ziel.stat().st_size, 'Byte')
