#!/usr/bin/env python3
"""
Texturen der Abenteuer (3.1), selbst gezeichnet:

- item/caravan_casket: die Schatulle der Karawane – ein kleiner Kasten aus dunklem Holz, schräg von vorn (oben der Deckel),
  Messingbeschläge an Kanten und zwei Bändern, vorn am Deckelrand ein rotes Wachssiegel, darunter das Schlüsselloch.

Das Wagenrad nimmt Vanilla-Texturen (entrindete Fichte, Amboss, Fichtenstamm).

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py adventure_textures
Vorschau:                        python3 tools/adventure_textures.py VORSCHAU.png
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

WOOD = st.ramp("#6e4326", dark=0.24, light=0.84, cool=20, warm=60)
BRASS = st.ramp("#d6aa3c", dark=0.34, light=1.0, cool=30, warm=80)
SEAL = st.ramp("#b0242a", dark=0.3, light=0.9, cool=10, warm=40)


def casket() -> st.Spr:
    """Die Schatulle: Deckel (oben, heller), Vorderseite mit zwei Messingbändern, Siegel am Deckelrand, Schlüsselloch."""
    return st.Spr.art("""
................
................
................
....f555555f....
...e44444444e...
..d4433333344d..
..ceeeeeeeeeec..
..c2c22lk22c2c..
..c2c2lmkj2c2c..
..c2c22kj22c2c..
..c2c220022c2c..
..c1c111111c1c..
..cddddddddddc..
...1111111111...
""")


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("item/caravan_casket", casket().outline(prefer=("B", "A")).image({"A": WOOD, "B": BRASS, "C": SEAL}))


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "adventure_textures.png", zoom=16, cols=4)
