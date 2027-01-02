#!/usr/bin/env python3
"""
Die verschollene Expedition (3.3.10), selbst gezeichnet:

  item/expedition_note   Aldrics Kartenblatt: ein vergilbtes, an den Rändern eingerissenes Blatt, einmal gefaltet; darauf eine
                         gestrichelte rote Route über ein paar Hügelstriche zu einem X, oben links eine kleine Windrose

Aufruf (aus dem Projektordner):
    python3 tools/expedition_textures.py              # schreibt das Bild
    python3 tools/expedition_textures.py --preview D  # nur eine Vorschau nach D
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"

PAPER = st.ramp("#d9c08c", dark=0.3, light=0.95)
INK = st.ramp("#6a4a2e", dark=0.2, light=0.7)
RED = st.ramp("#b8322a", dark=0.22, light=0.85)

SHEET = [
    # Ein Blatt, leicht schief, die Ränder eingerissen (".": frei)
    "................",
    "..##########....",
    "..############..",
    ".#############..",
    ".#############..",
    ".##############.",
    "..#############.",
    "..#############.",
    "..############..",
    ".#############..",
    ".##############.",
    ".##############.",
    "..#############.",
    "..###########...",
    "...########.##..",
    "................",
]


def note() -> Image.Image:
    s = st.Spr()
    pts = {(x, y) for y, row in enumerate(SHEET) for x, ch in enumerate(row) if ch == "#"}
    # das Papier: oben links heller, unten rechts dunkler, die Falte in der Mitte
    for (x, y) in pts:
        lvl = 4
        if x + y < 9:
            lvl = 5
        elif x + y > 22:
            lvl = 3
        if st.noise(331, x, y) > 0.75:
            lvl -= 1
        s.set(x, y, ("A", lvl))
    for y in range(1, 15):
        if (8, y) in pts:
            s.set(8, y, ("A", 3))
        if (9, y) in pts:
            s.set(9, y, ("A", 5))
    # Hügelstriche
    for (x, y) in [(3, 9), (4, 8), (5, 9), (10, 5), (11, 4), (12, 5)]:
        s.set(x, y, ("B", 3))
    # die Windrose oben links
    for (x, y), lvl in {(4, 2): 2, (3, 3): 2, (4, 3): 4, (5, 3): 2, (4, 4): 2}.items():
        s.set(x, y, ("B", lvl))
    # die gestrichelte Route von unten links zum X oben rechts
    route = [(3, 12), (4, 12), (6, 11), (7, 11), (8, 10), (10, 9), (10, 8), (12, 7)]
    for (x, y) in route:
        s.set(x, y, ("C", 3))
    # das X
    for (x, y) in [(11, 3), (13, 3), (12, 4), (11, 5), (13, 5)]:
        s.set(x, y, ("C", 2))
    s.set(12, 4, ("C", 4))
    out = s.outline(prefer=("A",))
    return out.image({"A": PAPER, "B": INK, "C": RED})


def images() -> dict[str, Image.Image]:
    return {"item/expedition_note.png": note()}


def main() -> None:
    if len(sys.argv) >= 3 and sys.argv[1] == "--preview":
        img = note().resize((160, 160), Image.NEAREST)
        bg = Image.new("RGBA", img.size, (139, 139, 139, 255))
        bg.alpha_composite(img)
        bg.save(sys.argv[2])
        print(sys.argv[2])
        return
    for rel, img in images().items():
        path = TEX / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
    print(f"{len(images())} Bild geschrieben")


if __name__ == "__main__":
    main()
