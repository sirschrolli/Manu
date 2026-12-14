#!/usr/bin/env python3
"""
Die Sternkarte (3.6.4): ein Pergamentblatt mit nachtblauem Feld, darauf ein kleines Sternbild aus hellen und goldenen Sternen,
verbunden durch zarte blaue Linien, dazu ein paar blasse Sterne im Hintergrund (Bild im Inventar, sky/StarChartItem).

Aufruf (aus dem Projektordner):
    python3 tools/star_chart_textures.py [VORSCHAU.png]     eine Vorschau (achtfach)
    python3 tools/star_chart_textures.py --install          schreibt die Grafik in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

PALETTE = {
    ".": (0, 0, 0, 0),
    "o": (74, 52, 30, 255),     # Rand des Pergaments (oben/links)
    "O": (52, 34, 20, 255),     # Rand des Pergaments (unten/rechts)
    "P": (242, 230, 196, 255),  # Pergament, Licht
    "p": (218, 196, 148, 255),  # Pergament
    "q": (176, 146, 96, 255),   # Pergament, Schatten
    "N": (44, 58, 120, 255),    # Nachthimmel, oben
    "n": (30, 40, 88, 255),     # Nachthimmel
    "m": (20, 27, 62, 255),     # Nachthimmel, unten
    "l": (98, 118, 196, 255),   # die Linien des Sternbilds
    "s": (150, 168, 230, 255),  # blasse Sterne
    "g": (255, 214, 102, 255),  # goldene Sterne
    "W": (255, 251, 232, 255),  # helle Sterne
}

CHART = [
    "................",
    "..oooooooooooo..",
    ".oPPPPPPPPPPPpO.",
    ".oPNNNNNNsNNNqO.",
    ".oPNWlNNNNNNNqO.",
    ".oPnnngnnnnsnqO.",
    ".oPnnnnlnnnnnqO.",
    ".oPnnnnnWllnnqO.",
    ".oPnnnnnlnngnqO.",
    ".oPmsmmlmmmlmqO.",
    ".oPmmmmgmmlmmqO.",
    ".oPmmmmmllWmmqO.",
    ".oPmmmmmmmmmsqO.",
    ".oppqqqqqqqqqqO.",
    "..OOOOOOOOOOOO..",
    "................",
]


def art(rows: list[str]) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            img.putpixel((x, y), PALETTE[ch])
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("item/star_chart", art(CHART))


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafik der Sternkarte geschrieben")
    elif len(sys.argv) > 1:
        img = images["item/star_chart"]
        img.resize((img.width * 8, img.height * 8), Image.NEAREST).save(sys.argv[1])
