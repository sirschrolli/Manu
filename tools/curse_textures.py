#!/usr/bin/env python3
"""
Die Grafiken der verfluchten Gegenstände (3.6.3): das Fluchmal – eine kleine violette Flamme mit hellem Kern und dunklem Rand, die oben
rechts im Fach jedes verfluchten Stücks flackert (client/curse/CurseClient.java).

Aufruf (aus dem Projektordner):
    python3 tools/curse_textures.py [VORSCHAU.png]     eine Vorschau (achtfach)
    python3 tools/curse_textures.py --install          schreibt die Grafiken in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

PALETTE = {
    ".": (0, 0, 0, 0),
    "o": (26, 8, 38, 255),      # dunkler Rand – auf jedem Fach zu sehen
    "d": (92, 30, 140, 255),    # tiefes Violett
    "b": (156, 72, 220, 255),   # Violett
    "c": (210, 150, 255, 255),  # helles Violett
    "w": (246, 230, 255, 255),  # der Kern
}

MARK = [
    "...o..",
    "..obo.",
    "..obbo",
    ".obcbo",
    "obccbo",
    "obcwco",
    "odccbo",
    ".oddo.",
]


def art(rows: list[str]) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            img.putpixel((x, y), PALETTE[ch])
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("gui/sprites/curse/mark", art(MARK))


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafiken der Flüche geschrieben")
    else:
        out = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("curse_preview.png")
        z = 16
        sheet = Image.new("RGBA", (200, 200), (139, 139, 139, 255))
        for i, (key, img) in enumerate(images.items()):
            sheet.alpha_composite(img.resize((img.width * z, img.height * z), Image.NEAREST), (20 + i * 120, 20))
        sheet.save(out)
        print("Vorschau:", out)
