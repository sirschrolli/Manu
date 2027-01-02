#!/usr/bin/env python3
"""
Texturen des Yetis (3.4.3), selbst gezeichnet:

- item/ice_chunk: ein Eisbrocken – ein kantiger Klotz aus Packeis, die obere Fläche hell und glänzend, die Seiten im kalten Blau, mit einem
  Sprung quer hindurch und Schnee in den Kanten.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py yeti_textures
Vorschau:                        python3 tools/yeti_textures.py VORSCHAU.png
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

def _inside(poly: list[tuple[float, float]], x: float, y: float) -> bool:
    hit = False
    for i in range(len(poly)):
        (x1, y1), (x2, y2) = poly[i], poly[(i + 1) % len(poly)]
        if (y1 > y) != (y2 > y) and x < x1 + (y - y1) * (x2 - x1) / (y2 - y1):
            hit = not hit
    return hit


def _near(a: tuple[float, float], b: tuple[float, float], x: float, y: float) -> float:
    """Abstand des Punkts zur Strecke a–b."""
    ax, ay = a
    bx, by = b
    dx, dy = bx - ax, by - ay
    t = max(0.0, min(1.0, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)))
    return ((ax + t * dx - x) ** 2 + (ay + t * dy - y) ** 2) ** 0.5


def ice_chunk() -> Image.Image:
    """Ein kantiger Brocken: oben eine helle, glänzende Fläche, rechts die Seite im mittleren Blau, vorn die dunkle Bruchfläche mit
    einem Sprung; ringsum eine dunkelblaue Kante."""
    ice = [st.hexc(c) for c in ("#3c78a2", "#4f8db8", "#6eaad0", "#92c8e4", "#b8e0f2", "#dcf2fb", "#ffffff")]
    rim = st.hexc("#1b4566")
    outline = [(6.0, 1.5), (11.5, 2.0), (14.8, 6.2), (14.4, 10.8), (10.8, 13.8), (3.8, 13.9), (1.3, 10.2), (1.8, 5.0)]
    top = [(6.0, 1.5), (11.5, 2.0), (12.2, 6.6), (7.2, 8.2), (1.8, 5.0)]
    side = [(11.5, 2.0), (14.8, 6.2), (14.2, 11.2), (12.2, 6.6)]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    inside = {(x, y) for y in range(16) for x in range(16) if _inside(outline, x + 0.5, y + 0.5)}
    for x, y in inside:
        cx, cy = x + 0.5, y + 0.5
        if _inside(top, cx, cy):
            v = 5 if cx + cy > 9.0 else 6
            if _near((1.8, 5.0), (6.0, 1.5), cx, cy) < 0.8 or _near((6.0, 1.5), (11.5, 2.0), cx, cy) < 0.7:
                v = 6
        elif _inside(side, cx, cy):
            v = 3 if cy < 8.5 else 2
        else:
            v = 3 if cy < 10.0 else 2 if cy < 12.5 else 1
            if cx > 11.0 and cy > 11.0:
                v = 1
        # die Kante zwischen oberer und vorderer Fläche glänzt, der Sprung quer durch die Bruchfläche ist dunkel
        if _near((1.8, 5.0), (7.2, 8.2), cx, cy) < 0.55 or _near((7.2, 8.2), (12.2, 6.6), cx, cy) < 0.55:
            v = 5
        if _near((7.2, 8.2), (6.2, 11.0), cx, cy) < 0.5 or _near((6.2, 11.0), (7.2, 13.0), cx, cy) < 0.5:
            v = 0
        img.putpixel((x, y), ice[v])
    for y in range(16):
        for x in range(16):
            if (x, y) not in inside and any((x + dx, y + dy) in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), rim)
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("item/ice_chunk", ice_chunk())


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "yeti_textures.png", zoom=12, cols=2)
