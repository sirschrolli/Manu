#!/usr/bin/env python3
"""
Der Angelwettbewerb (3.7.8): die Bilder der Angelpokale.

  Metall        Gold, Silber und Bronze, poliert: ein heller Glanzstreif links der Mitte, zu den Rändern dunkler, oben etwas heller
                als unten (die Seiten der Quader zeigen den Ausschnitt, an dem sie im Block liegen – so glänzt jeder Teil ein wenig anders)
  innen         derselbe Ton tief im Schatten (das Innere des Kelchs, das Auge des Fischs)
  Sockel        dunkles, poliertes Nussholz mit feiner Maserung

Aufruf (aus dem Projektordner):
    python3 tools/trophy_textures.py [VORSCHAU.png]     eine Vorschau (zehnfach, die Bilder nebeneinander)
    python3 tools/trophy_textures.py --install          schreibt die Grafiken in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

# je Metall: Schatten, Grundton, Licht, Glanz
METALS = {
    "gold": ((150, 98, 22), (222, 168, 46), (248, 212, 94), (255, 246, 196)),
    "silver": ((104, 110, 124), (184, 190, 202), (224, 228, 238), (255, 255, 255)),
    "bronze": ((100, 54, 24), (172, 104, 52), (212, 146, 88), (246, 206, 160)),
}
WALNUT = {"base": (70, 44, 28), "dark": (50, 30, 18), "light": (94, 62, 40)}


def mix(a: tuple, b: tuple, t: float) -> tuple:
    t = max(0.0, min(1.0, t))
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def metal(colors: tuple, seed: int) -> Image.Image:
    """Poliertes Metall: Glanzstreif bei u = 5, ein schwächerer bei u = 11, dunkle Ränder; oben etwas heller."""
    shadow, base, light, shine = colors
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        u = x + 0.5
        glow = math.exp(-((u - 5.0) / 1.6) ** 2) + 0.45 * math.exp(-((u - 11.5) / 1.3) ** 2)
        edge = max(0.0, abs(u - 8.0) - 5.0) / 3.0
        for y in range(16):
            v = y / 15.0
            color = mix(base, light, 0.55 * glow)
            if glow > 0.8:
                color = mix(color, shine, (glow - 0.8) * 2.5)
            color = mix(color, shadow, 0.55 * edge + 0.22 * v)
            n = rnd.uniform(-0.025, 0.025)
            img.putpixel((x, y), tuple(max(0, min(255, round(c * (1 + n)))) for c in color) + (255,))
    return img


def dark(colors: tuple, seed: int) -> Image.Image:
    """Das Innere: der Schatten des Metalls, nach innen noch dunkler."""
    shadow = colors[0]
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            r = math.hypot(x - 7.5, y - 7.5) / 10.6
            color = mix(tuple(round(c * 0.45) for c in shadow), shadow, r)
            n = rnd.uniform(-0.03, 0.03)
            img.putpixel((x, y), tuple(max(0, min(255, round(c * (1 + n)))) for c in color) + (255,))
    return img


def walnut(seed: int) -> Image.Image:
    """Dunkles Nussholz: waagrechte Maserung, hier und da ein heller Streif, poliert."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    rows = [rnd.uniform(-0.08, 0.08) for _ in range(16)]
    for y in range(16):
        for x in range(16):
            n = rows[y] + 0.05 * math.sin((x + 3 * y) * 0.7) + rnd.uniform(-0.03, 0.03)
            color = tuple(max(0, min(255, round(c * (1 + n)))) for c in WALNUT["base"])
            img.putpixel((x, y), color + (255,))
    for y in (2, 6, 7, 11, 14):
        for x in range(16):
            if rnd.random() < 0.8:
                img.putpixel((x, y), WALNUT["dark"] + (255,))
    for _ in range(3):
        y = rnd.randrange(16)
        x0 = rnd.randrange(10)
        for x in range(x0, x0 + rnd.randrange(3, 7)):
            img.putpixel((x % 16, y), WALNUT["light"] + (255,))
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    for seed, (name, colors) in enumerate(METALS.items()):
        put(f"block/angler_trophy_{name}", metal(colors, 380 + seed))
        put(f"block/angler_trophy_{name}_dark", dark(colors, 390 + seed))
    put("block/angler_trophy_plinth", walnut(399))


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafiken der Angelpokale geschrieben")
    elif len(sys.argv) > 1:
        zoom = 10
        keys = list(images)
        sheet = Image.new("RGBA", (len(keys) * (16 * zoom + 12) + 12, 16 * zoom + 24), (139, 139, 139, 255))
        for i, key in enumerate(keys):
            big = images[key].resize((16 * zoom, 16 * zoom), Image.NEAREST)
            sheet.alpha_composite(big, (12 + i * (16 * zoom + 12), 12))
        sheet.save(sys.argv[1])
