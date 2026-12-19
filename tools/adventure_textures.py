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


STEEL = st.ramp("#a9b2bc", dark=0.22, light=0.98, chroma_dark=1.3)
BRONZE = st.ramp("#b8803e", dark=0.22, light=0.96, cool=35)
ASH = st.ramp("#9a7a52", dark=0.24, light=0.86, cool=30)
DARK_LEATHER = st.ramp("#3e2c3a", dark=0.12, light=0.72, cool=290)


def labrys() -> st.Spr:
    """Die Labrys (3.1.1), schräg wie eine Axt: unten der Knauf aus Bronze und die dunkle Wicklung, der Eschenschaft, oben rechts
    die Doppelaxt – zwei stählerne Halbmonde quer zum Schaft, nach außen breiter, die Schneiden hell – an der bronzenen Tülle,
    darüber ein kurzer Dorn."""
    import math
    s = st.Spr(16, 16)
    r = 1.0 / math.sqrt(2.0)
    head = (10.2, 5.8)
    for y in range(16):
        for x in range(16):
            cx, cy = x + 0.5 - head[0], y + 0.5 - head[1]
            a = (cx - cy) * r                                    # längs des Schafts (zur Spitze positiv)
            b = (cx + cy) * r                                    # quer dazu
            ab = abs(b)
            px = None
            if 1.0 <= ab <= 4.3 and abs(a) <= 0.8 + (ab - 1.0) * 0.62:
                # ein Halbmond: an der Schneide hell, innen dunkler, an der Tülle am dunkelsten
                edge = ab > 3.5 or abs(a) > 0.8 + (ab - 1.0) * 0.62 - 0.55
                px = ("A", 6 if edge and ab > 3.5 else 4 if edge else 3 if ab > 2.2 else 2)
            elif ab < 1.25 and abs(a) <= 1.35:
                px = ("B", 5 if a > 0.3 else 3 if a < -0.6 else 4)          # die Tülle
            elif ab < 0.55 and 1.35 < a <= 2.6:
                px = ("A", 5)                                             # der Dorn
            elif ab < 0.62 and -10.6 <= a < -1.35:
                if a < -9.3:
                    px = ("B", 4)                                         # der Knauf
                elif a < -6.4:
                    px = ("D", 3 if (x + y) % 2 else 4)                   # die Wicklung
                else:
                    px = ("C", 4 if b < 0 else 3)                         # der Schaft
            if px is not None:
                s.set(x, y, px)
    return s


GRIP = st.ramp("#4a2e1e", dark=0.16, light=0.8, cool=20)


def cutlass() -> st.Spr:
    """Das Entermesser (3.1.3), schräg wie ein Schwert: unten der Messingknauf und der dunkle Griff, um die Hand der Korb – ein
    Messingbügel vom Knauf bis zur Parierstange –, oben die kurze, breite, leicht gebogene Klinge, zur Spitze breiter, die Schneide
    hell, der Rücken dunkler, die Spitze schräg abgesetzt."""
    import math
    s = st.Spr(16, 16)
    r = 1.0 / math.sqrt(2.0)
    hilt = (5.0, 11.0)
    for y in range(16):
        for x in range(16):
            cx, cy = x + 0.5 - hilt[0], y + 0.5 - hilt[1]
            a = (cx - cy) * r                                    # längs der Klinge (zur Spitze positiv)
            b = (cx + cy) * r                                    # quer dazu (positiv: Seite der Schneide)
            px = None
            if 0.9 < a <= 11.4:
                c = 0.011 * a * a                                # die Biegung
                hw = 1.0 + 0.06 * a                              # zur Spitze breiter
                lo, hi = c - hw, c + hw
                if a > 9.2:
                    lo += (a - 9.2) * 1.1                        # die Spitze: vom Rücken her schräg abgesetzt
                if lo <= b <= hi:
                    if b > hi - 0.75:
                        px = ("A", 6 if a > 2.5 else 5)          # die Schneide
                    elif b < lo + 0.6:
                        px = ("A", 2)                            # der Rücken
                    else:
                        px = ("A", 4 if (a + b) % 3 < 2 else 3)
            if px is None and abs(a) <= 0.75 and -1.5 <= b <= 2.9:
                px = ("B", 5 if a > 0 else 3)                    # die Parierstange
            elif px is None and 2.1 <= b <= 2.9 and -5.2 <= a <= 0:
                px = ("B", 4)                                    # der Korb: der Bügel vor der Hand
            elif px is None and -5.9 <= a <= -5.0 and -0.8 <= b <= 2.9:
                px = ("B", 5 if b < 0.6 else 4)                  # der Knauf und der Fuß des Bügels
            elif px is None and abs(b) <= 0.62 and -4.9 < a < -0.9:
                px = ("C", 4 if (x + y) % 2 else 2)              # der umwickelte Griff
            if px is not None:
                s.set(x, y, px)
    return s


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("item/caravan_casket", casket().outline(prefer=("B", "A")).image({"A": WOOD, "B": BRASS, "C": SEAL}))
    put("item/labrys", labrys().outline(prefer=("A", "B")).image({"A": STEEL, "B": BRONZE, "C": ASH, "D": DARK_LEATHER}))
    put("item/cutlass", cutlass().outline(prefer=("A", "B")).image({"A": STEEL, "B": BRASS, "C": GRIP}))


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "adventure_textures.png", zoom=16, cols=4)
