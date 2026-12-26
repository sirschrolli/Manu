#!/usr/bin/env python3
"""
Texturen des Trüffelschweins (3.4.7), selbst gezeichnet:

- item/truffle: eine schwarze Trüffel – eine knollige, warzige Kugel, fast schwarz mit warmem Braun im Licht; vorn unten ist ein
  Stück herausgeschnitten, darin das marmorierte Innere (hell mit dunklen Adern).
- item/truffle_ragout: Trüffelragout in der Holzschüssel – braune Soße, Pilzscheiben, Kartoffelstücke, darüber gehobelte
  Trüffel und ein Kräuterblatt.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py truffle_textures
Vorschau:                        python3 tools/truffle_textures.py VORSCHAU.png
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402
from items_cuisine import BOWL, HERB, bowl, render  # noqa: E402

TRUFFLE = st.ramp("#4a2c1a", dark=0.1, light=0.66, cool=15, hue_dark=10, warm=45, chroma_light=0.8)
MARBLE = st.ramp("#c8b49a", dark=0.34, light=0.94, cool=40, warm=70, chroma_light=0.4)
SAUCE = st.ramp("#8a4e22", dark=0.2, light=0.84, cool=20, hue_dark=10, warm=60, chroma_light=0.7)
MUSHROOM = st.ramp("#d8c0a0", dark=0.4, light=0.97, cool=40, warm=70, chroma_light=0.4)
POTATO = st.ramp("#e8c45a", dark=0.4, light=0.97, cool=50, warm=95, chroma_light=0.5)


def truffle() -> st.Spr:
    """Die Knolle: eine unregelmäßige Kugel mit Buckeln, warzig; vorn unten ein Keil, der das helle, geäderte Innere zeigt."""
    mask = st.ellipse(7.6, 8.4, 5.7, 5.1)
    mask |= st.ellipse(4.2, 6.0, 2.4, 2.2) | st.ellipse(11.0, 5.6, 2.4, 2.0) | st.ellipse(9.6, 12.4, 2.6, 1.8)
    mask |= st.ellipse(3.0, 10.6, 1.8, 1.8)
    s = st.shaded(mask, "A", cuts=(0.4, 0.72, 0.9, 0.98), low=1, grain=0.22, seed=347, cell=1.4)
    # Warzen: ein Netz kleiner, heller Buckel mit dunkler Unterkante
    for x, y in sorted(mask):
        if (x * 3 + y * 5) % 7 == 0 and (x, y + 1) in mask:
            p = s.get(x, y)
            if p:
                s.set(x, y, ("A", st.clamp(p[1] + 2)))
                q = s.get(x, y + 1)
                if q:
                    s.set(x, y + 1, ("A", st.clamp(q[1] - 1)))
    # der Anschnitt: ein Keil vorn rechts unten, darin das Innere – hell mit dunklen Adern
    cut = st.polygon([(9.0, 8.0), (13.6, 9.0), (12.6, 13.2), (8.6, 12.4)])
    for x, y in cut & mask:
        vein = (x + 2 * y) % 4 == 0 or (x - y) % 5 == 0
        s.set(x, y, ("B", 2 if vein else (5 if (x + y) % 3 else 4)))
    return st.despeckle(s, ("A",))


def ragout() -> st.Spr:
    def fill(s: st.Spr) -> None:
        s.draw("""
................
................
................
................
................
................
................
.....1232321....
..12323432321...
.1232343432321..
""")
        s.set(13, 9, ("A", 1))
        # Pilzscheiben (hell, mit dunklem Rand), Kartoffelstücke, gehobelte Trüffel, ein Kräuterblatt
        for x, y, l in ((4, 8, 5), (5, 8, 6), (9, 9, 5), (10, 9, 6), (11, 8, 5)):
            s.set(x, y, ("B", l))
        for x, y, l in ((7, 9, 5), (3, 9, 4), (12, 9, 4)):
            s.set(x, y, ("E", l))
        for x, y, l in ((6, 7, 1), (8, 7, 2), (7, 8, 1), (10, 8, 2), (5, 9, 1)):
            s.set(x, y, ("C", l))
        for x, y, l in ((9, 6, 4), (10, 6, 5), (9, 7, 3)):
            s.set(x, y, ("F", l))
    return bowl(fill)


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("item/truffle", render(truffle(), {"A": TRUFFLE, "B": MARBLE}, prefer=("A",)))
    put("item/truffle_ragout", render(ragout(), {"A": SAUCE, "B": MUSHROOM, "C": TRUFFLE, "D": BOWL, "E": POTATO, "F": HERB},
                                      prefer=("D", "A")))


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "truffle_textures.png", zoom=12, cols=2)
