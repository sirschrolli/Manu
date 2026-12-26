#!/usr/bin/env python3
"""
Texturen zum Verhandeln (3.0.2), selbst gezeichnet:

- das Ehrenwort (Gegenstand): ein gefalteter Brief aus Pergament, die Falz der Klappe in Tinte, in der Mitte das rote Wachssiegel,
  unten zwei Bändchen;
- die Urkunde des Gesandten (Gegenstand, in der Hand schräg wie ein Werkzeug): eine gerollte Schriftrolle mit dunkleren Rollenden,
  in der Mitte ein Band mit dem roten Siegel.

Aufruf (aus dem Projektordner):  python3 tools/envoy_textures.py [--preview DATEI]
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures/item"

PAPER = st.ramp("#e2cc98", dark=0.36, light=0.97, cool=40, hue_dark=20, chroma_dark=1.5, warm=95)
INK = st.ramp("#6a4826", dark=0.22, light=0.75)
SEAL = st.ramp("#b8261d", dark=0.2, light=0.86, chroma_light=0.7)
RIBBON = st.ramp("#8c1e17", dark=0.18, light=0.7)

# A = Pergament (Ziffern), C = Tinte (h–n), D = Siegel (o–u), G = Bändchen (O–U)
PAROLE = [
    "................",
    "................",
    "................",
    ".23333333333332.",
    ".3k5666666665k3.",
    ".35k56666665k53.",
    ".355k566665k553.",
    ".3555k5qr5k5553.",
    ".35555rsts55553.",
    ".35555rtts55553.",
    ".355555rs555553.",
    ".355555PQ555553.",
    ".12222222222221.",
    ".......PQ.......",
    "......P..Q......",
    "................",
]


def parole() -> Image.Image:
    assert all(len(row) == 16 for row in PAROLE) and len(PAROLE) == 16
    spr = st.Spr.art("\n".join(PAROLE)).outline(prefer=("A", "D", "G", "C"))
    return spr.image({"A": PAPER, "C": INK, "D": SEAL, "G": RIBBON})


def _charter_rows() -> list[str]:
    """Die Rolle schräg von unten links nach oben rechts, vier Pixel dick; die Enden dunkler (die Rolle von der Seite)."""
    grid = [["." for _ in range(16)] for _ in range(16)]
    for i in range(10):
        x, y = 3 + i, 12 - i
        end = i in (0, 9)
        # oben links Licht, unten rechts Schatten (die Rolle ist vier Pixel dick)
        grid[y - 1][x] = "6" if not end else "4"
        grid[y][x] = "5" if not end else "3"
        grid[y][x + 1] = "4" if not end else "2"
        grid[y + 1][x + 1] = "3" if not end else "2"
        if grid[y][x - 1] == ".":
            grid[y][x - 1] = "5" if not end else "3"
    # die Rollenden: dunkle Spiralen an beiden Enden
    for x, y in ((2, 12), (3, 13), (3, 12), (12, 3), (13, 3), (13, 2)):
        grid[y][x] = "2"
    # das Band über der Mitte und das Siegel darunter
    for x, y in ((8, 6), (8, 7), (9, 8), (9, 9)):
        grid[y][x] = "P"
    for x, y, ch in ((8, 10, "q"), (9, 10, "r"), (10, 10, "q"), (8, 11, "r"), (9, 11, "t"), (10, 11, "s"), (9, 12, "r")):
        grid[y][x] = ch
    return ["".join(row) for row in grid]


def charter() -> Image.Image:
    rows = _charter_rows()
    spr = st.Spr.art("\n".join(rows)).outline(prefer=("A", "D", "G"))
    return spr.image({"A": PAPER, "D": SEAL, "G": RIBBON})


def main() -> None:
    out = {"parole.png": parole(), "charter.png": charter()}
    for name, img in out.items():
        img.save(TEX / name)
        print("geschrieben:", TEX / name)
    if "--preview" in sys.argv:
        path = Path(sys.argv[sys.argv.index("--preview") + 1])
        sheet = Image.new("RGBA", (len(out) * (256 + 16), 256), (40, 40, 40, 255))
        for i, img in enumerate(out.values()):
            sheet.paste(img.resize((256, 256), Image.NEAREST), (i * (256 + 16), 0))
        sheet.save(path)
        print("Vorschau:", path)


if __name__ == "__main__":
    main()
