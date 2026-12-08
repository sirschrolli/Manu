#!/usr/bin/env python3
"""
Die Erze von 2.0 und was daraus wird: Mithril, Steinsalz, Rosenquarz, Seesilber und Chaoseisen.

- Einschlüsse im Gestein (wie die anderen Erze: durchsichtige Ebene über Stein, Tiefenschiefer, Feenstein,
  Gezeitenstein oder Chaosgestein; Chaoseisen glimmt violett).
- Rohstücke, Barren, ein Mithrilnugget, der Rosenquarz, das Salz.
- Rohstoffblöcke: vier Platten mit Fasen und Nieten (Mithril, Seesilber, Chaoseisen), geschliffene Facetten
  (Rosenquarz) und körniges Salz.
- Mithrilwerkzeuge: die eleganten Formen der Nachtstahlwerkzeuge in hellem, kühlem Silber mit eisblauer Schneide und
  Stielen aus hellem Birkenholz.
- Speisen mit Salz: Salzfisch, Pökelfleisch, Salzkartoffeln.

Wird von tools/generate_textures.py aufgerufen: build(put).
"""
from __future__ import annotations

import random
from typing import Callable

from PIL import Image

import block_textures as bt
import item_style as st
import items_gear as gear
import items_materials as mat
import ores_art as ores

# =============================================================================
# Tonleitern
# =============================================================================

MITHRIL = st.ramp("#cddcee", dark=0.3, light=0.99, chroma_dark=1.3, cool=230, hue_dark=14)
MITHRIL_GLEAM = st.ramp("#9ee8ff", dark=0.34, light=1.0, cool=205)
PALE_WOOD = st.ramp("#d6c296", dark=0.26, light=0.93, chroma_dark=0.7)
MOON_GEM = st.ramp("#7fb4ff", dark=0.3, light=0.99, cool=240)
SEA_SILVER = st.ramp("#a2dcd2", dark=0.26, light=0.99, chroma_dark=1.2, cool=185)
SEA_TINT = st.ramp("#4fc6e2", dark=0.3, light=0.97, cool=200)
CHAOS_IRON = st.ramp("#3c3248", dark=0.1, light=0.64, chroma_dark=1.0, cool=300)
CHAOS_GLOW = st.fixed("#2a0a36", "#44105a", "#6a1a8a", "#9a2ac0", "#c64ae8", "#e48cff", "#f8d4ff")
ROSE = st.ramp("#f0a6c2", dark=0.3, light=0.99, chroma_dark=1.1, cool=330)
SALT = st.ramp("#efe4e0", dark=0.5, light=1.0, chroma_dark=0.7, cool=20)
SALT_PINK = st.ramp("#eebcc0", dark=0.45, light=0.99, cool=350)
FISH = st.ramp("#b08a5a", dark=0.22, light=0.9, chroma_dark=0.9)
MEAT = st.ramp("#b0443a", dark=0.2, light=0.86, chroma_dark=1.1)
FAT = st.ramp("#f2dccc", dark=0.5, light=1.0)
POTATO = st.ramp("#d0a456", dark=0.24, light=0.95, chroma_dark=0.9)
BOWL = st.ramp("#8a5e34", dark=0.22, light=0.82, chroma_dark=0.8)
HERB = st.ramp("#5aa040", dark=0.24, light=0.9)

# =============================================================================
# Bilder
# =============================================================================

SALT_PILE = """
................
................
................
................
................
.......6........
......656.......
.....65e54......
....6555e43.....
...65e554433....
..6555544e432...
..55e5444433f...
..444433333322..
...3332222221...
................
................
"""

SALTED_FISH = """
................
................
.............55.
............5654
...........56543
..........5664..
.....66656654...
...6655b5554....
..665b555b4.....
.6b5555b544.....
.555b5554432....
6555544433......
.4544433........
..432...........
.43.............
................
"""

CURED_MEAT = """
................
................
................
......5555......
....55666655....
...566hhh6655...
..56hhhhhhh554..
..5hhhhbhhhh54..
.56hhhhhhhbh543.
.5hbhhhhhhhh543.
.5hhhhhhbhhh443.
..44hhhhhhh443..
..34444444444...
...333333332....
................
................
"""

SALTED_POTATOES = """
................
................
................
................
.....hhh..hhh...
....hjjkhhjjkh..
...hjjjjkjjjjkh.
..hhjjkjhjjkjkh.
.33aaaaaaaaaaa33
.34666666666644.
..355555555554..
...4444444444...
....33333333....
................
................
................
"""


def render(art: str, ramps: dict[str, st.Ramp], prefer: tuple[str, ...] = ("A",), override: dict[str, str] | None = None,
           legend: dict | None = None) -> Image.Image:
    return st.Spr.art(art, legend).outline(prefer=prefer, override=override).image(ramps)


def plates(palette: list) -> Image.Image:
    """Vier Platten mit Fasen und Nieten (wie der Stahlblock, in den Farben des Metalls)."""
    return bt.from_indices(bt.digits("""
5555555355555553
5644464256444642
5424442254244422
5443344254443342
5444434254434442
5644464256444642
5424442254244422
3222222132222221
5555555355555553
5644464256444642
5424442254244422
5444334254334442
5443444254444342
5644464256444642
5424442254244422
3222222132222221
"""), palette)


def facets(palette: list) -> Image.Image:
    """Geschliffene Facetten: Rauten aus Licht und Schatten, dazwischen feine Kanten."""
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            u = (x + y) % 8
            v = (x - y) % 8
            if u == 0 or v == 0:
                level = 1
            elif u < 4 and v < 4:
                level = 6 if u + v <= 3 else 5
            elif u < 4:
                level = 4
            elif v < 4:
                level = 3
            else:
                level = 2
            row.append(level)
        rows.append(row)
    return bt.from_indices(rows, palette)


def grains(base: list, seed: int) -> Image.Image:
    """Körniges Salz: helle Kristalle, dazwischen rosige und graue Körner."""
    rng = random.Random(seed)
    rows = [[4 for _ in range(16)] for _ in range(16)]
    for _ in range(70):
        x, y = rng.randrange(16), rng.randrange(16)
        rows[y][x] = rng.choice((2, 3, 5, 5, 6))
        if rng.random() < 0.45:
            rows[y][(x + 1) % 16] = max(1, rows[y][x] - 2)
    return bt.from_indices(rows, base)


def build(put: Callable[[str, Image.Image], None]) -> None:
    # --- Einschlüsse ---
    put("block/mithril_ore_overlay", ores.overlay(ores.mirror(ores.METAL_B), ores.tones("#6c84a8", "#9cb4d4", "#d0e2f6", "#ffffff")))
    put("block/rock_salt_ore_overlay", ores.overlay(ores.GEM_C, ores.tones("#a8908c", "#d6c0bc", "#f0e2de", "#ffffff")))
    put("block/rose_quartz_ore_overlay", ores.overlay(ores.mirror(ores.GEM_C), ores.tones("#98406a", "#cc7096", "#f2a6c4", "#ffe6f0")))
    put("block/sea_silver_ore_overlay", ores.overlay(ores.METAL_A, ores.tones("#2e7070", "#56aaa4", "#9adcd4", "#e8fffa")))
    chaos_tones = ores.tones("#2a1236", "#55247a", "#9a3ccc", "#f0a0ff")
    chaos = ores.overlay(ores.mirror(ores.METAL_A), chaos_tones)
    put("block/chaos_iron_ore_overlay", chaos)
    put("block/chaos_iron_ore_glow", ores.glow_of(chaos, chaos_tones[2:]))

    # --- Rohstoffe ---
    put("item/raw_mithril", mat.render(mat.raw_chunk(), {"A": mat.RAW_ROCK_PALE, "B": MITHRIL}, prefer=("A",)))
    put("item/mithril_ingot", mat.render(mat.MOONSILVER_INGOT, {"A": MITHRIL, "E": MITHRIL_GLEAM}, override={"E": "A"}))
    put("item/mithril_nugget", mat.render(mat.NUGGET, {"A": MITHRIL}))
    put("item/raw_sea_silver", mat.render(mat.raw_chunk(), {"A": mat.RAW_ROCK_PALE, "B": SEA_SILVER}, prefer=("A",)))
    put("item/sea_silver_ingot", mat.render(mat.MOONSILVER_INGOT, {"A": SEA_SILVER, "E": SEA_TINT}, override={"E": "A"}))
    put("item/raw_chaos_iron", mat.render(mat.raw_chunk(), {"A": mat.RAW_ROCK_DARK, "B": CHAOS_IRON}, prefer=("A",)))
    put("item/chaos_iron_ingot", mat.render(mat.ABYSSITE_INGOT, {"A": CHAOS_IRON, "D": CHAOS_GLOW}, override={"D": "A"}))
    put("item/rose_quartz", mat.render(mat.AETHERIT_GEM, {"A": ROSE}))
    put("item/salt", render(SALT_PILE, {"A": SALT, "B": SALT_PINK}, legend={"e": ("B", 4), "f": ("B", 3)}))

    # --- Rohstoffblöcke ---
    put("block/mithril_block", plates(bt.pal("#4a5a72", "#6a7c96", "#8ea2bc", "#b2c4dc", "#cfdcee", "#e6eef9", "#ffffff")))
    put("block/sea_silver_block", plates(bt.pal("#1c4848", "#2a6262", "#3d8280", "#58a4a0", "#7cc4bc", "#a6e2d8", "#e0fff8")))
    put("block/chaos_iron_block", plates(bt.pal("#120c18", "#1c1424", "#281c32", "#362642", "#4a3258", "#6c3c84", "#b456d4")))
    put("block/rose_quartz_block", facets(bt.pal("#7a2e50", "#a24c72", "#c46a92", "#dc8aae", "#eca8c4", "#f6c8dc", "#fff0f6")))
    put("block/salt_block", grains(bt.pal("#8e7a78", "#b4a2a0", "#d4c6c4", "#e2c8c8", "#ece2e0", "#f6f0ee", "#ffffff"), 2026))

    # --- Mithrilwerkzeuge: elegante Formen, helles Silber, eisblaue Schneide, Birkenholz ---
    mithril = {"A": MITHRIL, "B": MITHRIL_GLEAM, "C": PALE_WOOD, "D": MITHRIL_GLEAM}
    put("item/mithril_sword", gear.render(gear.NIGHT_SWORD, {**mithril, "E": MOON_GEM}))
    put("item/mithril_pickaxe", gear.render(gear.NIGHT_PICKAXE, mithril))
    put("item/mithril_axe", gear.render(gear.NIGHT_AXE, mithril))
    put("item/mithril_shovel", gear.render(gear.NIGHT_SHOVEL, mithril))
    put("item/mithril_hoe", gear.render(gear.NIGHT_HOE, mithril))

    # --- Speisen mit Salz ---
    put("item/salted_fish", render(SALTED_FISH, {"A": FISH, "B": SALT}, legend={"b": ("B", 6)}))
    put("item/cured_meat", render(CURED_MEAT, {"A": MEAT, "B": SALT, "C": FAT}, legend={"h": ("A", 4), "b": ("C", 6)}))
    put("item/salted_potatoes", render(SALTED_POTATOES, {"A": BOWL, "B": SALT, "C": POTATO},
                                       legend={"h": ("C", 4), "j": ("C", 5), "k": ("B", 6), "a": ("C", 3)}, prefer=("C", "A")))


if __name__ == "__main__":
    import sys

    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "minerals_textures.png", zoom=8, cols=8)
