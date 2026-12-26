#!/usr/bin/env python3
"""
Der Rucksack von 2.0: verstärktes Leder, der Rucksack (braunes Leder, Klappe mit zwei Mithrilschnallen, Riemen, Vortasche),
der große Rucksack (dunkles Leder, aufgerollte Decke obenauf, Schnallen aus Chaoseisen, Ecken aus Seesilber) und die
Rucksack-Erweiterung (ein Bündel Riemen mit Schnalle und Ring).

Wird von tools/generate_textures.py aufgerufen: build(put). Zeichen wie in item_style: Ziffern = A (Leder), a-g = B (Metall),
h-n = C (Riemen), o-u = D (Decke/Naht).
"""
from __future__ import annotations

from typing import Callable

from PIL import Image

import item_style as st

LEATHER = st.ramp("#9a6436", dark=0.2, light=0.84, chroma_dark=0.9)
TANNED = st.ramp("#7a4426", dark=0.16, light=0.76, chroma_dark=0.9)
DARK_LEATHER = st.ramp("#6a4024", dark=0.14, light=0.74, chroma_dark=1.0)
STRAP = st.ramp("#5c3820", dark=0.15, light=0.82, chroma_dark=0.9)
MITHRIL = st.ramp("#cddcee", dark=0.3, light=1.0, chroma_dark=1.3, cool=230)
CHAOS_IRON = st.ramp("#6a4a86", dark=0.14, light=0.8, cool=300)
SEA_SILVER = st.ramp("#a2dcd2", dark=0.26, light=0.99, cool=185)
BLANKET = st.ramp("#b83a30", dark=0.2, light=0.84, chroma_dark=1.1)
IRON = st.ramp("#b4b9c0", dark=0.25, light=0.97)
THREAD = st.ramp("#d8c29a", dark=0.3, light=0.95)

# Rucksack: Tragegriff, Deckel mit zwei Riemen und Mithrilschnallen, darunter der runde Sack.
BACKPACK = """
................
......kllk......
.....k,,,,j.....
...4566666544...
..45lj6665lj43..
..45lj5555lj43..
..44lj5555lj33..
..33fd4444fd32..
..21cb1111cb12..
..23lj4444lj32..
..34lj5544lj32..
..34lj5444lj32..
..33lj4443lj22..
..23lj3333lj22..
...2ij2222ij2...
................
"""

# Großer Rucksack: aufgerollte Decke obenauf, dunkles Leder, Schnallen aus Chaoseisen, Ecken und Nieten aus Seesilber.
LARGE_BACKPACK = """
................
...tkttttttkt...
..rskssssssksr..
...qjqqqqqqjq...
..345555555543..
.e4lj555555lj4e.
.34lj455554lj32.
.23ED333333ED22.
.21CB111111CB12.
.33lj444444lj32.
.34lj555444lj32.
.34lj554444lj32.
.33lj444443lj32.
.d3lj333333lj2d.
..d2ij2222ij2d..
................
"""

# Verstärktes Leder: gegerbte Haut, mit zwei Eisenplatten vernietet.
REINFORCED_LEATHER = """
................
.34..........43.
..45........54..
...4566655554...
...56cddc5554...
..456dffd55554..
.4456dfeb555554.
..455cbbc555554.
..4555555cddc5..
...55555dffd54..
...4555ddfeb54..
..445555cbbc5...
..45........44..
.34..........43.
................
................
"""


# Rucksack-Erweiterung: eine Bügeltasche – ein zusätzliches Fach mit Rahmen aus Seesilber und Kugelverschluss aus Chaoseisen.
BACKPACK_UPGRADE = """
................
.....FE..FE.....
.....DC..DC.....
...cefeeeefeec..
...bcdddddddcb..
..3455666655433.
..3456666555443.
.345566655554432
.345566555544432
.344555555444332
.334455544443322
..3344444433322.
..2233333322222.
...222222222222.
................
................
"""


def render(art: str, ramps: dict[str, st.Ramp], prefer: tuple[str, ...] = ("A",), legend: dict | None = None) -> Image.Image:
    return st.Spr.art(art, legend).outline(prefer=prefer).image(ramps)


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("item/backpack", render(BACKPACK, {"A": LEATHER, "B": MITHRIL, "C": STRAP}))
    put("item/large_backpack", render(LARGE_BACKPACK, {"A": DARK_LEATHER, "B": SEA_SILVER, "C": STRAP, "D": BLANKET, "E": CHAOS_IRON}))
    put("item/reinforced_leather", render(REINFORCED_LEATHER, {"A": TANNED, "B": IRON, "C": THREAD}))
    put("item/backpack_upgrade", render(BACKPACK_UPGRADE, {"A": TANNED, "B": SEA_SILVER, "E": CHAOS_IRON}, prefer=("A", "B")))


if __name__ == "__main__":
    import sys

    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "backpack_textures.png", zoom=10, cols=4)
