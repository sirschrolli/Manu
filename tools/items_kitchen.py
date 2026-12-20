#!/usr/bin/env python3
"""
Die Gerichte der großen Küche (1.0 Beta 9) im Vanilla-Stil (siehe tools/item_style.py): einundsechzig Gerichte aus allen Welten.

Statt jedes Bild von Hand zu zeichnen, gibt es Vorlagen – Schüssel mit Suppe oder Gehäuftem, Teller mit Fisch, Fleisch oder Stücken,
Pfanne, Spieß, Laib, Pastete und Torte, Kuchenstück, Auflaufform, Pfannkuchenstapel, Röllchen auf dem Brett, Paellapfanne, Glas,
Brotzeitbrett und die goldene Platte des Festmahls –, die je Gericht ihre Farben und Zutaten bekommen. Licht von oben links, der
Umriss ist die dunkelste Stufe des angrenzenden Materials (wie bei den Gegenständen von Minecraft).

    python3 tools/items_kitchen.py VORSCHAU.png     eine Vorschau (achtfach)
    python3 tools/items_kitchen.py --install         schreibt die Bilder nach textures/item
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable, Iterable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402
import items_cuisine as cu  # noqa: E402

Px = tuple[str, int]
Bits = list[tuple[str, int, int, int]]

# =============================================================================
# Tonleitern
# =============================================================================

BOWL = cu.BOWL
PLATE = st.fixed("#6c7382", "#8e96a5", "#b1b8c4", "#cfd4dc", "#e3e7ec", "#f1f3f6", "#ffffff")
GOLD = st.ramp("#e0a838", dark=0.26, light=0.98, cool=40, warm=95, chroma_light=0.6)
IRON = st.fixed("#15151a", "#23242a", "#32343c", "#444751", "#595d69", "#727785", "#8f95a3")
TERRA = st.ramp("#b4582e", dark=0.22, light=0.9, cool=20, warm=60, chroma_light=0.6)
WOOD = st.ramp("#c08a4e", dark=0.26, light=0.92, cool=30, warm=80, chroma_light=0.55)
STICK = cu.STICK
STEAM = st.fixed("#b8bcc4", "#c8ccd2", "#d8dbe0", "#e6e8ec", "#f0f1f4", "#f8f9fa", "#ffffff")
GLASS = cu.JAR
BONE = st.fixed("#9c9284", "#b8ae9e", "#d0c8b8", "#e2dccf", "#eeeae1", "#f7f5ef", "#ffffff")

BROTH = cu.BROTH
CREAM = st.ramp("#efe0b8", dark=0.42, light=0.99, cool=60, warm=95, chroma_light=0.4)
POTATO_SOUP = st.ramp("#e8c678", dark=0.38, light=0.98, cool=50, warm=95, chroma_light=0.5)
GOULASH = st.ramp("#a43c1a", dark=0.2, light=0.86, cool=10, hue_dark=10, warm=50, chroma_light=0.7)
RAGOUT = st.ramp("#7a321c", dark=0.16, light=0.8, cool=10, warm=45, chroma_light=0.7)
ONION_SOUP = st.ramp("#c07c34", dark=0.24, light=0.92, cool=30, warm=80, chroma_light=0.6)
GLOW_SOUP = st.ramp("#38b8cc", dark=0.24, light=0.98, cool=240, warm=170, chroma_light=0.45)
SEAFOOD = st.ramp("#dc6c3a", dark=0.26, light=0.95, cool=20, warm=60, chroma_light=0.6)
WINE_BROTH = st.ramp("#e8daa0", dark=0.42, light=0.99, cool=60, warm=95, chroma_light=0.4)
EMBER_STEW = st.ramp("#c8422c", dark=0.2, light=0.92, cool=350, hue_dark=10, warm=60, chroma_light=0.65)
COMPOTE = st.ramp("#b48ee0", dark=0.3, light=0.97, cool=290, warm=320, chroma_light=0.45)
ENDER_SOUP = st.ramp("#6a8c88", dark=0.2, light=0.92, cool=220, warm=150, chroma_light=0.5)
SHADOW_STEW = st.ramp("#6a5aa8", dark=0.18, light=0.9, cool=280, warm=300, chroma_light=0.5)
FAE_SOUP = st.ramp("#f29cc4", dark=0.36, light=0.99, cool=330, warm=350, chroma_light=0.45)
SEA_SOUP = st.ramp("#3eae9a", dark=0.22, light=0.95, cool=200, warm=150, chroma_light=0.5)
ABYSS_STEW = st.ramp("#a23e8e", dark=0.16, light=0.9, cool=300, warm=330, chroma_light=0.55)
RISOTTO = st.ramp("#e6d6a4", dark=0.4, light=0.99, cool=60, warm=95, chroma_light=0.4)

FISH = cu.FISH
FISH_SKIN = cu.FISH_SKIN
FRIED = st.ramp("#c88a3a", dark=0.26, light=0.95, cool=30, hue_dark=12, warm=85, chroma_light=0.6)
CRUST = cu.CRUST
PASTRY = st.ramp("#dca25a", dark=0.3, light=0.97, cool=40, hue_dark=12, warm=85, chroma_light=0.55)
DARK_CRUST = st.ramp("#5a2c1a", dark=0.12, light=0.72, cool=10, warm=40)
SALT_CRUST = st.fixed("#8e9098", "#acaeb6", "#c6c8ce", "#dcdde2", "#eceef1", "#f6f7f9", "#ffffff")
SALMON = st.ramp("#f0825a", dark=0.34, light=0.97, cool=10, warm=60, chroma_light=0.55)
TUNA = st.ramp("#c83a4a", dark=0.24, light=0.92, cool=350, warm=20, chroma_light=0.6)
RICE = st.fixed("#a8a49c", "#c4c0b6", "#d8d4cc", "#e8e6e0", "#f2f1ec", "#faf9f6", "#ffffff")
NORI = st.ramp("#2a4228", dark=0.1, light=0.58, cool=160, warm=110)
MEAT = st.ramp("#9c4a2c", dark=0.18, light=0.86, cool=10, warm=50, chroma_light=0.7)
PORK = st.ramp("#dca084", dark=0.3, light=0.97, cool=20, warm=60, chroma_light=0.5)
CRACKLING = st.ramp("#9a5a1c", dark=0.2, light=0.9, cool=30, warm=70, chroma_light=0.7)
GRAVY = st.ramp("#6a3a1c", dark=0.14, light=0.7, cool=20, warm=50)
CHICKEN = st.ramp("#d0883a", dark=0.24, light=0.95, cool=30, hue_dark=12, warm=85, chroma_light=0.65)
CABBAGE = st.ramp("#8cc062", dark=0.24, light=0.95, cool=150, warm=110, chroma_light=0.6)
LETTUCE = cu.LETTUCE
HERB = cu.HERB
TOMATO = st.ramp("#e03a2a", dark=0.24, light=0.95, cool=350, warm=40, chroma_light=0.6)
CARROT = st.ramp("#f08a28", dark=0.3, light=0.97, cool=30, warm=80, chroma_light=0.6)
POTATO = st.ramp("#e8c070", dark=0.34, light=0.98, cool=50, warm=95, chroma_light=0.5)
ONION = st.ramp("#e8d8b8", dark=0.42, light=0.99, cool=60, warm=90, chroma_light=0.4)
MUSHROOM = st.ramp("#9a7454", dark=0.2, light=0.9, cool=30, warm=70)
CHEESE = cu.CHEESE
BUTTER = st.ramp("#f6e08a", dark=0.44, light=1.0, cool=60, warm=95, chroma_light=0.5)
EGG = st.ramp("#f6c83a", dark=0.36, light=0.99, cool=50, warm=95)
APPLE_FLESH = cu.APPLE_SLICE
MELON = st.ramp("#f0605a", dark=0.3, light=0.97, cool=350, warm=30, chroma_light=0.55)
BERRY = st.ramp("#c0283c", dark=0.2, light=0.9, cool=340, warm=10, chroma_light=0.6)
GRAPE = st.ramp("#7a3c9a", dark=0.16, light=0.88, cool=280, warm=320, chroma_light=0.6)
GREEN_GRAPE = st.ramp("#9cc84a", dark=0.26, light=0.96, cool=150, warm=100, chroma_light=0.6)
TRUFFLE = st.ramp("#3a2a24", dark=0.1, light=0.6, cool=300, warm=40)
PEPPER = cu.PEPPER
EMBER = cu.EMBER
CRIMSON = cu.CRIMSON
WARPED = cu.WARPED
STARFRUIT = st.ramp("#f2e04a", dark=0.4, light=1.0, cool=60, warm=100, chroma_light=0.5)
FLOAT_BERRY = st.ramp("#c89ae8", dark=0.32, light=0.99, cool=280, warm=320, chroma_light=0.45)
CHORUS = cu.CHORUS
ENDER_CAP = st.ramp("#5a9a8e", dark=0.18, light=0.92, cool=220, warm=160, chroma_light=0.55)
SOUL = cu.SOUL
DUSK = st.ramp("#5e4a86", dark=0.14, light=0.86, cool=280, warm=300, chroma_light=0.5)
SHADOW_TUBER = st.ramp("#7a5aa0", dark=0.16, light=0.9, cool=280, warm=320, chroma_light=0.55)
FAE_BERRY = st.ramp("#f04c8c", dark=0.26, light=0.97, cool=330, warm=10, chroma_light=0.6)
PETAL = st.ramp("#f6b0d6", dark=0.42, light=1.0, cool=320, warm=350, chroma_light=0.45)
MOON = st.ramp("#c8c8f0", dark=0.4, light=1.0, cool=260, warm=230, chroma_light=0.35)
NIGHT = st.ramp("#3c3c84", dark=0.12, light=0.78, cool=260, warm=240, chroma_light=0.5)
SEA_GRAPE = st.ramp("#4cc8a0", dark=0.24, light=0.98, cool=200, warm=150, chroma_light=0.5)
KELP = st.ramp("#3c6a2a", dark=0.14, light=0.78, cool=160, warm=100)
CRAB = st.ramp("#e8704a", dark=0.3, light=0.97, cool=10, warm=60, chroma_light=0.55)
CRAB_CAKE = st.ramp("#d88a46", dark=0.26, light=0.96, cool=25, hue_dark=12, warm=75, chroma_light=0.6)
SHRIMP = st.ramp("#f49a7a", dark=0.34, light=0.99, cool=10, warm=50, chroma_light=0.5)
MUSSEL = st.ramp("#2c2c48", dark=0.08, light=0.62, cool=260, warm=230)
CHAOS = st.ramp("#c03cae", dark=0.18, light=0.95, cool=300, warm=330, chroma_light=0.55)
SAFFRON = st.ramp("#f0b828", dark=0.36, light=0.99, cool=50, warm=95, chroma_light=0.55)
PEA = st.ramp("#6cbc3c", dark=0.24, light=0.95, cool=150, warm=110)
HONEY = st.ramp("#f0a018", dark=0.3, light=0.98, cool=40, warm=90, chroma_light=0.6)
GLOW = st.ramp("#ffd84a", dark=0.5, light=1.0, cool=60, warm=95, chroma_light=0.5)
LAVA_FISH = st.ramp("#d8542a", dark=0.2, light=0.95, cool=10, warm=60, chroma_light=0.6)
END_FISH = st.ramp("#9a84c8", dark=0.22, light=0.96, cool=270, warm=300, chroma_light=0.5)
SHADOW_FISH = st.ramp("#6a6a9a", dark=0.16, light=0.9, cool=260, warm=280, chroma_light=0.45)
FAE_FISH = st.ramp("#f0a0c8", dark=0.34, light=0.99, cool=320, warm=350, chroma_light=0.45)
ABYSS_FISH = st.ramp("#8a3a7a", dark=0.14, light=0.86, cool=300, warm=330, chroma_light=0.55)
PRIMAL_FISH = st.ramp("#4aa8b8", dark=0.2, light=0.96, cool=220, warm=180, chroma_light=0.5)
ROYAL_FISH = st.ramp("#e8a43a", dark=0.26, light=1.0, cool=30, hue_dark=12, warm=90, chroma_light=0.55)
VINEGAR = st.ramp("#e8d6a0", dark=0.44, light=0.99, cool=60, warm=90, chroma_light=0.35)
SUGAR = cu.ICING
FLOUR = cu.FLOUR
CAKE = cu.CAKE


# =============================================================================
# Hilfen
# =============================================================================

def render(s: st.Spr, ramps: dict[str, st.Ramp], prefer: tuple[str, ...] = ()) -> Image.Image:
    """Umriss und Farben; Dampf (Slot G) bekommt keinen Umriss und ist halb durchsichtig."""
    steam = [(x, y) for x, y, p in s.cells() if p[0] == "G"]
    for x, y in steam:
        s.set(x, y, None)
    img = s.outline(prefer=prefer).image(ramps)
    if steam and "G" in ramps:
        for x, y in steam:
            if img.getpixel((x, y))[3] == 0:
                c = ramps["G"][5]
                img.putpixel((x, y), (c[0], c[1], c[2], 150))
    return img


def dots(s: st.Spr, points: Iterable[tuple[int, int]], px: Px) -> None:
    for x, y in points:
        s.set(x, y, px)


def put_bits(s: st.Spr, bits: Bits) -> None:
    for slot, x, y, lvl in bits:
        s.set(x, y, (slot, lvl))


def blob(s: st.Spr, mask: set[tuple[int, int]], slot: str, cuts=(-0.05, 0.35, 0.65, 0.88), low: int = 2, radius: float = 2.0,
         grain: float = 0.0, seed: int = 0) -> None:
    """Eine gewölbte Form, schattiert, über das Sprite gelegt."""
    s.over(st.shaded(mask, slot, cuts=cuts, low=low, radius=radius, grain=grain, seed=seed))


def piece(slot: str, x: int, y: int) -> Bits:
    """Ein Brocken aus 2 × 2 Pixeln: oben links hell, unten rechts dunkel."""
    return [(slot, x, y, 5), (slot, x + 1, y, 4), (slot, x, y + 1, 4), (slot, x + 1, y + 1, 3)]


def bit(slot: str, x: int, y: int) -> Bits:
    """Ein Brocken aus zwei Pixeln übereinander."""
    return [(slot, x, y, 5), (slot, x, y + 1, 3)]


def shrimp(x: int, y: int, slot: str = "S") -> Bits:
    """Eine Garnele als kleiner Bogen (3 × 2)."""
    return [(slot, x, y, 5), (slot, x + 1, y, 6), (slot, x + 2, y + 1, 4), (slot, x, y + 1, 4), (slot, x + 1, y + 1, 3)]


def mussel(x: int, y: int) -> Bits:
    """Eine offene Miesmuschel: dunkle Schale, orangefarbenes Fleisch (Slot M und S)."""
    return [("M", x, y, 4), ("M", x + 1, y, 5), ("M", x + 2, y, 3), ("M", x, y + 1, 2), ("S", x + 1, y + 1, 5), ("M", x + 2, y + 1, 1)]


# =============================================================================
# Schüssel: Suppe (eine Oberfläche) oder Gehäuftes (eine Kuppe)
# =============================================================================

def soup(bits: Bits, steam: bool = True) -> st.Spr:
    """Suppe in der Holzschüssel (Slot D): die Oberfläche in Slot A, hinten heller; {@code bits} darin; Dampf in Slot G."""
    def fill(s: st.Spr) -> None:
        for x in range(4, 12):
            s.set(x, 7, ("A", 5))
        for x in range(2, 14):
            s.set(x, 8, ("A", 4))
        for x in range(1, 15):
            s.set(x, 9, ("A", 3 if x in (1, 14) else 4))
        for x, y in ((5, 7), (6, 7), (4, 8)):
            s.set(x, y, ("A", 6))
        put_bits(s, bits)
        if steam:
            dots(s, ((6, 5), (7, 4), (6, 3), (10, 5), (9, 4)), ("G", 6))
    return cu.bowl(fill)


def heap(bits: Bits, top: float = 4.6, slot: str = "A", grain: float = 0.12, seed: int = 1, steam: bool = False) -> st.Spr:
    """Gehäuftes in der Holzschüssel: eine Kuppe in Slot {@code slot} (bis Zeile {@code top}), darauf {@code bits}."""
    def fill(s: st.Spr) -> None:
        mask = {(x, y) for x, y in st.ellipse(8.0, 9.8, 6.9, 9.8 - top) if y <= 9}
        blob(s, mask, slot, grain=grain, seed=seed, radius=2.5)
        put_bits(s, bits)
        if steam:
            dots(s, ((6, 3), (7, 2), (6, 1), (10, 3), (9, 2)), ("G", 6))
    return cu.bowl(fill)


def bowls(put: Callable[[str, Image.Image], None]) -> None:
    def go(name: str, s: st.Spr, ramps: dict[str, st.Ramp]) -> None:
        put(name, render(s, {"D": BOWL, "G": STEAM, **ramps}, prefer=("D", "A")))

    go("river_fish_soup", soup(piece("B", 4, 6) + piece("B", 9, 7) + bit("C", 7, 8) + bit("C", 12, 8)
                               + [("E", 6, 8, 4), ("E", 11, 7, 4), ("E", 3, 9, 4), ("E", 13, 9, 5)]),
       {"A": BROTH, "B": FISH, "C": POTATO, "E": HERB})
    go("seafood_stew", soup(shrimp(3, 7) + shrimp(10, 6) + mussel(6, 8) + [("E", 9, 9, 4), ("E", 13, 8, 4), ("E", 5, 7, 5)]),
       {"A": SEAFOOD, "S": SHRIMP, "M": MUSSEL, "E": HERB})
    mussels = heap(mussel(3, 6) + mussel(7, 5) + mussel(10, 6) + mussel(5, 8) + mussel(9, 8) + [("E", 12, 8, 4), ("E", 7, 4, 4)],
                   top=4.6, slot="A", grain=0.1, seed=5)
    go("mussels_in_wine", mussels, {"A": WINE_BROTH, "M": MUSSEL, "S": SHRIMP, "E": HERB})
    go("deep_sea_glow_soup", soup(piece("C", 4, 7) + [("B", 9, 7, 6), ("B", 12, 8, 6), ("B", 7, 9, 6), ("B", 3, 9, 5), ("E", 10, 8, 3),
                                                      ("E", 10, 9, 2), ("E", 11, 9, 3)]),
       {"A": GLOW_SOUP, "B": GLOW, "C": FISH, "E": KELP})
    go("smoked_fish_salad", heap(piece("B", 4, 5) + piece("B", 9, 6) + [("C", 7, 7, 6), ("C", 8, 7, 5), ("C", 3, 8, 6), ("C", 12, 8, 6),
                                                                        ("C", 12, 9, 5)], top=4.2, slot="A", grain=0.32, seed=3),
       {"A": CABBAGE, "B": FRIED, "C": ONION})
    go("goulash", soup(piece("B", 3, 7) + piece("B", 9, 6) + [("C", 6, 7, 6), ("C", 7, 8, 5), ("C", 12, 8, 6), ("E", 11, 9, 4),
                                                              ("B", 6, 9, 3)]),
       {"A": GOULASH, "B": MEAT, "C": PEPPER, "E": HERB})
    go("potato_soup", soup([("B", 5, 7, 5), ("B", 10, 8, 5), ("B", 3, 9, 4), ("C", 8, 8, 3), ("C", 12, 9, 3), ("E", 7, 7, 4), ("E", 11, 7, 4),
                            ("E", 6, 9, 4)]),
       {"A": POTATO_SOUP, "B": CARROT, "C": MEAT, "E": HERB})
    onion = cu.bowl(lambda s: None)
    mask = {(x, y) for x, y in st.ellipse(8.0, 9.6, 6.8, 3.6) if y <= 9}
    blob(onion, mask, "B", cuts=(-0.05, 0.4, 0.7, 0.9), low=3, grain=0.22, seed=8)
    dots(onion, ((5, 7), (9, 7), (11, 8), (7, 9), (3, 9)), ("C", 3))
    dots(onion, ((6, 7), (10, 8)), ("C", 4))
    dots(onion, ((1, 9), (14, 9)), ("A", 3))
    go("onion_soup", onion, {"A": ONION_SOUP, "B": CHEESE, "C": CRUST})
    go("venison_ragout", soup(piece("B", 3, 7) + piece("B", 8, 6) + piece("B", 11, 8) + [("C", 6, 7, 5), ("C", 6, 8, 4), ("C", 7, 8, 3),
                                                                                         ("E", 10, 8, 4)]),
       {"A": RAGOUT, "B": MEAT, "C": MUSHROOM, "E": HERB})
    go("truffle_risotto", heap([("B", 6, 5, 4), ("B", 7, 5, 2), ("B", 10, 6, 3), ("B", 4, 7, 3), ("B", 12, 8, 2), ("C", 8, 6, 6), ("C", 3, 8, 6),
                                ("E", 11, 7, 4), ("E", 7, 8, 4)], top=4.4, slot="A", grain=0.2, seed=6, steam=True),
       {"A": RISOTTO, "B": TRUFFLE, "C": CHEESE, "E": HERB})
    go("farmers_salad", heap(piece("B", 4, 5) + piece("B", 10, 7) + [("C", 8, 5, 6), ("C", 3, 8, 6), ("C", 9, 6, 5), ("E", 12, 6, 6),
                                                                      ("E", 13, 6, 5), ("E", 7, 8, 6), ("E", 7, 9, 5)],
                             top=4.2, slot="A", grain=0.35, seed=9),
       {"A": CABBAGE, "B": TOMATO, "C": ONION, "E": CHEESE})
    fruit = heap([], top=4.6, slot="A", grain=0.2, seed=4)
    for slot, x, y in (("B", 4, 6), ("C", 7, 5), ("E", 10, 6), ("F", 12, 8), ("B", 9, 8), ("C", 3, 8), ("E", 6, 8), ("F", 8, 7)):
        put_bits(fruit, [(slot, x, y, 5), (slot, x + 1, y, 4), (slot, x, y + 1, 3)])
    go("fruit_salad", fruit, {"A": APPLE_FLESH, "B": MELON, "C": BERRY, "E": GREEN_GRAPE, "F": GRAPE})
    go("ember_fish_stew", soup(piece("B", 3, 7) + [("C", 8, 6, 5), ("C", 9, 7, 4), ("C", 9, 8, 3), ("C", 12, 8, 5), ("E", 6, 9, 6), ("E", 11, 9, 6),
                                                   ("E", 5, 8, 6)]),
       {"A": EMBER_STEW, "B": LAVA_FISH, "C": PEPPER, "E": EMBER})
    go("float_berry_compote", soup(piece("B", 3, 7) + piece("B", 7, 6) + piece("B", 11, 8) + [("B", 9, 9, 4)], steam=False),
       {"A": COMPOTE, "B": FLOAT_BERRY})
    star = heap([], top=4.8, slot="B", grain=0.2, seed=2)
    for cx, cy in ((5, 6), (10, 6), (8, 8)):
        dots(star, ((cx, cy - 1), (cx - 1, cy), (cx + 1, cy), (cx, cy + 1)), ("A", 5))
        star.set(cx, cy, ("A", 6))
    go("starfruit_salad", star, {"A": STARFRUIT, "B": FLOAT_BERRY})
    go("ender_shroom_soup", soup(piece("B", 3, 7) + piece("B", 10, 6) + [("C", 7, 8, 5), ("C", 8, 8, 4), ("C", 13, 9, 4), ("C", 6, 9, 3)]),
       {"A": ENDER_SOUP, "B": ENDER_CAP, "C": CHORUS})
    go("shadow_fish_stew", soup(piece("B", 3, 7) + piece("C", 9, 6) + [("E", 7, 8, 6), ("E", 12, 9, 6), ("E", 5, 9, 5), ("B", 12, 8, 4)]),
       {"A": SHADOW_STEW, "B": SHADOW_TUBER, "C": SHADOW_FISH, "E": SOUL})
    go("fae_berry_cold_soup", soup(piece("B", 3, 7) + piece("B", 9, 7) + [("C", 7, 7, 6), ("C", 12, 8, 6), ("C", 13, 8, 5), ("C", 6, 9, 6)],
                                   steam=False),
       {"A": FAE_SOUP, "B": FAE_BERRY, "C": PETAL})
    go("blossom_salad", heap([("B", 5, 5, 6), ("B", 6, 5, 5), ("B", 5, 6, 4), ("B", 10, 6, 6), ("B", 11, 6, 5), ("B", 3, 8, 6), ("C", 8, 6, 6),
                              ("C", 12, 8, 6), ("E", 7, 8, 5), ("E", 11, 9, 5)], top=4.2, slot="A", grain=0.35, seed=11),
       {"A": LETTUCE, "B": PETAL, "C": GLOW, "E": FAE_BERRY})
    go("primal_fish_pot", soup(piece("B", 3, 7) + [("C", 8, 7, 6), ("C", 9, 7, 5), ("C", 8, 8, 5), ("C", 9, 8, 4), ("E", 12, 7, 4), ("E", 12, 8, 3),
                                                   ("E", 11, 9, 3), ("C", 6, 9, 5)]),
       {"A": SEA_SOUP, "B": PRIMAL_FISH, "C": SEA_GRAPE, "E": KELP})
    go("abyss_fish_ragout", soup(piece("B", 4, 6) + [("C", 9, 7, 5), ("C", 10, 8, 4), ("C", 12, 8, 6), ("C", 3, 9, 5), ("E", 7, 9, 5),
                                                     ("E", 8, 8, 5)]),
       {"A": ABYSS_STEW, "B": ABYSS_FISH, "C": CHAOS, "E": ONION})


# =============================================================================
# Teller, Pfanne, Brett und goldene Platte
# =============================================================================

def plate(slot: str = "P") -> st.Spr:
    """Ein flacher Teller in Aufsicht von schräg oben (Zeilen 8–15): hinten der helle Rand, vorn die dunkle Kante."""
    s = st.Spr()
    outer = st.ellipse(8.0, 11.8, 7.7, 3.7)
    inner = st.ellipse(8.0, 11.4, 5.5, 2.2)
    for x, y in outer:
        if (x, y) in inner:
            lvl = 4
        elif y <= 9:
            lvl = 6
        elif y >= 15:
            lvl = 2
        elif y >= 14:
            lvl = 3
        else:
            lvl = 5
        s.set(x, y, (slot, lvl))
    return s


def platter(slot: str = "Y") -> st.Spr:
    """Die Platte des Festmahls: weißes Porzellan (Slot P) mit goldenem Rand (Slot {@code slot}), breiter als ein Teller."""
    s = st.Spr()
    outer = st.ellipse(8.0, 11.4, 8.0, 4.4)
    inner = st.ellipse(8.0, 11.0, 6.4, 3.0)
    for x, y in outer:
        if (x, y) in inner:
            s.set(x, y, ("P", 5 if y <= 10 else 4))
        else:
            s.set(x, y, (slot, 6 if y <= 8 else 2 if y >= 15 else 3 if y >= 14 else 5))
    for x, y in ((3, 8), (12, 8)):
        s.set(x, y, (slot, 6))
    return s


def skillet() -> st.Spr:
    """Eine gusseiserne Pfanne von schräg oben, der Stiel nach rechts oben (Slot I)."""
    s = st.Spr()
    rim = st.ellipse(7.0, 10.0, 6.9, 4.9)
    inside = st.ellipse(7.0, 9.6, 5.5, 3.5)
    for x, y in rim:
        s.set(x, y, ("I", 4 if y <= 7 else 2 if y >= 13 else 3))
    for x, y in inside:
        s.set(x, y, ("I", 1))
    for x, y in ((12, 7), (13, 6), (14, 5), (15, 4)):
        s.set(x, y, ("I", 4))
        s.set(x, y + 1, ("I", 2))
    return s


def board() -> st.Spr:
    """Ein Holzbrett von schräg oben (Slot W): oben die Fläche, vorn die Kante."""
    s = st.Spr()
    for y in range(8, 15):
        for x in range(1, 15):
            if y <= 12:
                lvl = 5 if (x + y * 3) % 7 else 4
                if y == 8:
                    lvl = 6
            else:
                lvl = 3 if y == 13 else 2
            s.set(x, y, ("W", lvl))
    return s


def fish(slot: str, cx: float = 7.0, cy: float = 8.4, length: float = 5.4, height: float = 2.6, tail: bool = True,
         eye: bool = True) -> tuple[set[tuple[int, int]], list[tuple[int, int]]]:
    """Ein Fischfilet als Form (für Pfannen): die Maske und wo ein Auge säße."""
    body = st.ellipse(cx, cy, length, height)
    eyes = [(int(cx - length + 2.0), int(cy - 0.6))] if eye else []
    return body, eyes


# Ein ganzer Fisch von der Seite, Kopf links (Ziffern: Stufen der Haut, e: das Auge, f: Flossen etwas dunkler)
FISH_ART = """
.....334.........
...45666654...45.
..4566666665..45.
.456e66666655544.
..3455555554..34.
...33444443...33.
.....223.........
"""


def whole_fish(s: st.Spr, slot: str, dx: int = 0, dy: int = 3, eye: Px = ("K", 0)) -> list[tuple[int, int]]:
    """Legt einen ganzen Fisch (Slot {@code slot}) auf das Sprite; gibt die Pixel des Leibs zurück (für Streifen und Garnitur)."""
    rows = FISH_ART[1:].rstrip("\n").split("\n")
    body = []
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            X, Y = x + dx, y + dy
            if ch == "." or not (0 <= X < 16 and 0 <= Y < 16):
                continue
            if ch == "e":
                s.set(X, Y, eye)
            else:
                s.set(X, Y, (slot, int(ch)))
                body.append((X, Y))
    return body


def on_plate(s: st.Spr, mask: set[tuple[int, int]], slot: str, grain: float = 0.0, seed: int = 0, radius: float = 2.0,
             cuts=(-0.05, 0.35, 0.65, 0.88)) -> None:
    blob(s, mask, slot, cuts=cuts, grain=grain, seed=seed, radius=radius)


def plates(put: Callable[[str, Image.Image], None]) -> None:
    def go(name: str, s: st.Spr, ramps: dict[str, st.Ramp], prefer: tuple[str, ...] = ("A",)) -> None:
        put(name, render(s, {"P": PLATE, "I": IRON, "K": IRON, "W": WOOD, "Y": GOLD, "G": STEAM, **ramps}, prefer=prefer))

    # Fisch nach Müllerin Art: goldbraun gebraten, in brauner Butter, Petersilie
    s = plate()
    dots(s, [(x, y) for x, y in st.ellipse(8.0, 11.2, 5.2, 1.7)], ("B", 4))
    whole_fish(s, "A", dy=4)
    dots(s, ((6, 6), (9, 6)), ("A", 6))
    put_bits(s, [("E", 12, 11, 5), ("E", 13, 11, 4), ("E", 12, 12, 3), ("B", 3, 12, 6), ("B", 4, 12, 5), ("B", 9, 12, 6)])
    go("fish_meuniere", s, {"A": FRIED, "B": BUTTER, "E": HERB})

    # Fisch in Salzkruste: weißer Panzer auf dem Holzbrett, vorn aufgebrochen – darunter rosiges Fleisch
    s = board()
    body = whole_fish(s, "A", dy=4, eye=("A", 2))
    for x, y in ((6, 6), (7, 6), (5, 7), (6, 7), (7, 7), (8, 7)):
        s.set(x, y, ("B", 6 if y == 6 else 5))
    dots(s, ((5, 6), (8, 6), (4, 7), (9, 7), (6, 8), (7, 8)), ("A", 2))
    dots(s, ((11, 6), (12, 7), (3, 6)), ("A", 3))
    put_bits(s, [("E", 12, 11, 5), ("E", 13, 11, 4), ("E", 3, 12, 5)])
    go("salt_crusted_fish", s, {"A": SALT_CRUST, "B": SALMON, "E": HERB})

    # Fischfrikadellen und Krabbenküchlein: drei goldbraune Laibchen
    for name, ramp, seed in (("fish_cakes", FRIED, 23), ("crab_cakes", CRAB_CAKE, 24)):
        s = plate()
        for cx, cy in ((4.8, 10.6), (11.2, 10.6), (8.0, 7.6)):
            on_plate(s, st.ellipse(cx, cy, 3.1, 2.2), "A", grain=0.25, seed=seed, radius=1.6)
        extra = [("E", 7, 12, 5), ("E", 8, 12, 4)] if name == "fish_cakes" else [("B", 7, 12, 6), ("B", 8, 12, 5), ("B", 8, 11, 6)]
        put_bits(s, extra)
        go(name, s, {"A": ramp, "B": CRAB, "E": HERB})

    # Schnitzel: großes paniertes Schnitzel, Petersilie
    s = plate()
    on_plate(s, st.polygon([(1.6, 8.6), (4.0, 5.4), (9.6, 4.6), (14.0, 6.6), (13.6, 10.4), (9.0, 12.2), (3.4, 11.4)]), "A", grain=0.35,
             seed=25, radius=2.2)
    put_bits(s, [("E", 11, 5, 5), ("E", 12, 5, 4), ("E", 12, 4, 5), ("E", 11, 4, 3)])
    go("schnitzel", s, {"A": FRIED, "E": HERB})

    # Brathähnchen: der ganze Vogel, glänzend braun, vorn die Keule mit hellem Knochen
    s = plate()
    s.draw("""
................
................
...........cd...
.........cd.cd..
....4555.65.65..
..456666666665..
.45666666666654.
.45666666666654.
.34555555555443.
..344444444432..
...3333333322...
""", legend={"c": ("B", 6), "d": ("B", 4)})
    put_bits(s, [("E", 3, 4, 5), ("E", 4, 3, 4), ("A", 4, 6, 6), ("A", 5, 5, 6), ("A", 6, 6, 6)])
    go("roast_chicken", s, {"A": CHICKEN, "B": BONE, "E": HERB})

    # Schweinebraten: zwei Scheiben mit Kruste in dunkler Soße
    s = plate()
    dots(s, [(x, y) for x, y in st.ellipse(8.0, 11.4, 5.6, 2.2)], ("C", 3))
    for x0 in (2, 8):
        for x in range(x0, x0 + 6):
            for y in range(6, 11):
                if (x == x0 or x == x0 + 5) and y in (6, 10):
                    continue
                if y == 6:
                    s.set(x, y, ("B", 5 if x < x0 + 3 else 4))
                elif y == 7:
                    s.set(x, y, ("B", 3))
                else:
                    s.set(x, y, ("A", 5 if (x == x0 or y == 8) else 4 if y < 10 else 3))
    dots(s, ((4, 9), (10, 8)), ("A", 6))
    put_bits(s, [("C", 7, 11, 5), ("C", 13, 11, 4), ("E", 12, 5, 5), ("E", 13, 5, 4)])
    go("roast_pork", s, {"A": PORK, "B": CRACKLING, "C": GRAVY, "E": HERB})

    # Gegrillter Lavafisch: rot-orange mit dunklen Grillstreifen, Glutschoten daneben
    s = plate()
    whole_fish(s, "A", dy=4)
    for x in (6, 9, 12):
        dots(s, [(x, 5), (x - 1, 6), (x - 2, 7), (x - 3, 8)], ("A", 1))
    put_bits(s, [("B", 12, 11, 5), ("B", 13, 11, 4), ("B", 14, 12, 3), ("B", 3, 12, 5), ("B", 4, 12, 4), ("E", 13, 10, 4), ("E", 2, 11, 4)])
    go("grilled_lava_fish", s, {"A": LAVA_FISH, "B": PEPPER, "E": cu.PEPPER_STEM})

    # Leerenfisch-Pfanne: violetter Fisch mit Enderpilzen und Chorus
    s = plate()
    whole_fish(s, "A", dy=4)
    dots(s, ((6, 6), (9, 6)), ("A", 6))
    put_bits(s, piece("B", 3, 11) + piece("B", 11, 11) + [("C", 8, 12, 5), ("C", 9, 12, 4)])
    go("void_fish_pan", s, {"A": END_FISH, "B": ENDER_CAP, "C": CHORUS})

    # Feenfisch in Blütenbutter: rosa Fisch, ein Klecks Butter, Blütenblätter, Glitzer
    s = plate()
    whole_fish(s, "A", dy=4)
    put_bits(s, [("B", 7, 5, 6), ("B", 8, 5, 5), ("B", 7, 6, 4), ("C", 3, 11, 6), ("C", 4, 12, 5), ("C", 12, 12, 6), ("C", 11, 11, 5),
                 ("E", 10, 3, 6), ("E", 3, 3, 6), ("E", 14, 2, 6)])
    go("fae_fish_blossom_butter", s, {"A": FAE_FISH, "B": BUTTER, "C": PETAL, "E": cu.SPARK})

    # Gebratener Abgrundfisch: goldbraun paniert, nur Kopf und Schwanz zeigen die magentafarbene Haut, Salzkörner
    s = plate()
    body = whole_fish(s, "B", dy=4)
    for x, y in body:
        if 5 <= x <= 11:
            p = s.get(x, y)
            s.set(x, y, ("A", p[1] if p else 4))
    put_bits(s, [("C", 6, 6, 6), ("C", 9, 5, 6), ("C", 8, 8, 6), ("E", 12, 11, 5), ("E", 13, 11, 4)])
    go("fried_abyss_fish", s, {"A": FRIED, "B": ABYSS_FISH, "C": SALT_CRUST, "E": HERB}, prefer=("B", "A"))

    # Bratkartoffeln: in der Pfanne, goldene Scheiben, Speck und Zwiebel
    s = skillet()
    for cx, cy in ((4, 8), (7, 7), (10, 8), (5, 11), (8, 10), (11, 11), (3, 10)):
        put_bits(s, [("A", cx, cy, 5), ("A", cx + 1, cy, 6), ("A", cx, cy + 1, 4), ("A", cx + 1, cy + 1, 3)])
    put_bits(s, [("B", 6, 9, 4), ("B", 9, 11, 3), ("B", 12, 9, 4), ("C", 7, 12, 6), ("C", 2, 9, 6), ("E", 9, 7, 4), ("E", 6, 12, 4)])
    go("fried_potatoes", s, {"A": POTATO, "B": MEAT, "C": ONION, "E": HERB}, prefer=("I",))

    # Höhlenfisch-Pilzpfanne: Fischfilet und braune Pilze in der Pfanne
    s = skillet()
    body, _ = fish("A", cx=6.6, cy=9.0, length=4.2, height=1.9, tail=False, eye=False)
    on_plate(s, body, "A", grain=0.15, seed=34, radius=1.4)
    put_bits(s, piece("B", 2, 10) + piece("B", 9, 11) + [("B", 11, 8, 5), ("B", 11, 9, 3), ("C", 5, 12, 6), ("C", 4, 7, 6)])
    go("cave_fish_pan", s, {"A": FISH, "B": MUSHROOM, "C": ONION}, prefer=("I",))

    # Netherpilzpfanne: Karmesin- und Wirrpilz mit Fleisch
    s = skillet()
    for cx, cy, slot in ((4, 8, "A"), (8, 7, "B"), (5, 11, "B"), (9, 10, "A"), (11, 8, "C"), (2, 10, "C")):
        put_bits(s, piece(slot, cx, cy))
    go("nether_fungus_pan", s, {"A": CRIMSON, "B": WARPED, "C": MEAT}, prefer=("I",))

    # Feuerfisch-Tatar: ein flacher runder Turm aus gehacktem Fisch, darauf ein Ring Glutschote, Zwiebeln ringsum
    s = plate()
    top = st.ellipse(8.0, 7.6, 4.4, 1.8)
    for x, y in top:
        for d in (1, 2, 3):
            if (x, y + d) not in top:
                s.set(x, y + d, ("A", 3 if d < 3 else 2))
    blob(s, top, "A", cuts=(-0.2, 0.2, 0.55, 0.85), radius=1.2, grain=0.45, seed=35)
    put_bits(s, [("B", 7, 6, 6), ("B", 8, 6, 5), ("B", 6, 7, 5), ("B", 9, 7, 4), ("B", 7, 8, 4), ("B", 8, 8, 3), ("E", 3, 11, 6), ("E", 4, 12, 5),
                 ("E", 12, 11, 6), ("E", 11, 12, 5), ("C", 13, 10, 4)])
    go("fire_fish_tartare", s, {"A": LAVA_FISH, "B": PEPPER, "C": cu.PEPPER_STEM, "E": ONION})

    # Schattenfisch-Carpaccio: dünne Scheiben im Kreis, in der Mitte Seelenbeeren
    s = plate()
    for cx, cy in ((4.2, 10.6), (6.4, 8.8), (9.6, 8.8), (11.8, 10.6), (8.0, 12.2)):
        on_plate(s, st.ellipse(cx, cy, 2.3, 1.4), "A", cuts=(0.0, 0.4, 0.7, 0.95), radius=1.0, seed=36)
    put_bits(s, [("B", 7, 10, 6), ("B", 8, 10, 5), ("B", 8, 11, 4), ("C", 5, 9, 6), ("C", 11, 10, 6)])
    go("shadow_fish_carpaccio", s, {"A": SHADOW_FISH, "B": SOUL, "C": SALT_CRUST})

    # Urmeer-Sashimi: drei schräg geschnittene Scheiben mit hellen Fettstreifen, Meertrauben
    s = plate()
    for i, x0 in enumerate((2, 5, 8)):
        y0 = 6 + (i % 2)
        for x in range(x0, x0 + 3):
            for y in range(y0, y0 + 4):
                s.set(x, y, ("A", 6 if y == y0 else 5 if x == x0 else 4 if y < y0 + 3 else 3))
        dots(s, ((x0, y0 + 2), (x0 + 1, y0 + 1), (x0 + 2, y0 + 3)), ("B", 6))
    put_bits(s, [("C", 12, 9, 6), ("C", 13, 9, 5), ("C", 12, 10, 5), ("C", 13, 10, 4), ("C", 11, 10, 6), ("C", 12, 11, 4), ("E", 13, 8, 4),
                 ("E", 14, 9, 3)])
    go("primal_sashimi", s, {"A": PRIMAL_FISH, "B": RICE, "C": SEA_GRAPE, "E": KELP})

    # Riesentang-Wickel: zwei grüne Rollen, an den Enden Reis und Krabbe
    s = plate()
    for y0 in (6, 9):
        for x in range(3, 13):
            for y in (y0, y0 + 1, y0 + 2):
                s.set(x, y, ("A", 5 if y == y0 else 4 if y == y0 + 1 else 2))
        put_bits(s, [("B", 12, y0, 6), ("B", 12, y0 + 1, 5), ("C", 12, y0 + 1, 6), ("B", 12, y0 + 2, 4), ("A", 2, y0 + 1, 3)])
        dots(s, ((6, y0 + 1), (9, y0 + 1)), ("A", 2))
    go("kelp_wraps", s, {"A": KELP, "B": RICE, "C": CRAB})

    # Sushiplatte: drei Maki und ein Nigiri auf dem Holzbrett
    s = board()

    def maki(x: int, y: int, filling: str) -> None:
        for dx, dy in ((1, 0), (2, 0), (0, 1), (3, 1), (0, 2), (3, 2), (1, 3), (2, 3)):
            s.set(x + dx, y + dy, ("N", 2 if dy >= 2 else 3))
        for dx, dy in ((1, 1), (2, 1), (1, 2), (2, 2)):
            s.set(x + dx, y + dy, ("R", 6 if dy == 1 else 5))
        s.set(x + 2, y + 2, (filling, 5))
    maki(1, 5, "A")
    maki(5, 6, "B")
    maki(9, 5, "A")
    for x in range(10, 15):
        s.set(x, 10, ("R", 6))
        s.set(x, 11, ("R", 4))
    for x in range(10, 15):
        s.set(x, 9, ("A", 5 if x < 13 else 4))
    dots(s, ((11, 9), (13, 9)), ("A", 6))
    go("sushi_platter", s, {"A": SALMON, "B": TUNA, "N": NORI, "R": RICE}, prefer=("W",))

    # Sternensushi: Maki mit Sternfrucht, ein Nigiri mit violettem Fisch
    s = plate()
    for x0, y0 in ((3, 6), (8, 5)):
        for dx, dy in ((1, 0), (2, 0), (0, 1), (3, 1), (0, 2), (3, 2), (1, 3), (2, 3)):
            s.set(x0 + dx, y0 + dy, ("N", 2 if dy >= 2 else 3))
        for dx, dy in ((1, 1), (2, 1), (1, 2), (2, 2)):
            s.set(x0 + dx, y0 + dy, ("R", 6 if dy == 1 else 5))
        s.set(x0 + 1, y0 + 1, ("B", 6))
        s.set(x0 + 2, y0 + 2, ("B", 5))
    for x in range(8, 13):
        s.set(x, 11, ("R", 5))
        s.set(x, 10, ("A", 5 if x < 11 else 4))
    s.set(9, 10, ("A", 6))
    go("star_sushi", s, {"A": END_FISH, "B": STARFRUIT, "N": NORI, "R": RICE})

    # Meeresfrüchtespieß: Holzspieß mit drei Garnelen und Knoblauch
    s = st.Spr()
    for x, y in st.line(1, 14, 14, 1):
        s.set(x, y, ("T", 4))
    for x, y in st.line(2, 14, 14, 2):
        s.set(x, y, ("T", 3))
    for cx, cy in ((3, 10), (6, 7), (9, 4)):
        put_bits(s, [("S", cx, cy, 5), ("S", cx + 1, cy, 6), ("S", cx + 2, cy, 5), ("S", cx, cy + 1, 4), ("S", cx + 2, cy + 1, 4),
                     ("S", cx + 1, cy + 2, 3), ("S", cx + 2, cy + 2, 3), ("S", cx + 1, cy + 1, 5)])
    put_bits(s, [("O", 12, 3, 6), ("O", 13, 3, 5), ("E", 5, 9, 4), ("E", 8, 6, 4)])
    go("seafood_skewer", s, {"S": SHRIMP, "T": STICK, "O": ONION, "E": HERB}, prefer=("S",))

    # Brotzeitbrett: Bauernbrot, Käse, Schinken auf dem Brett
    s = board()
    on_plate(s, {(x, y) for x, y in st.ellipse(4.6, 8.0, 3.6, 3.4)}, "B", grain=0.2, seed=37, radius=1.6)
    on_plate(s, {(x, y) for x, y in st.ellipse(4.6, 8.4, 2.4, 2.2)}, "C", cuts=(0.2, 0.6, 0.9, 1.0), radius=1.0)
    for x, y in ((9, 7), (10, 7), (11, 6), (12, 6), (9, 8), (10, 8), (11, 8), (12, 7), (13, 7), (13, 8), (12, 8)):
        s.set(x, y, ("D", 6 if y <= 6 else 5 if y == 7 else 4))
    for x, y in ((8, 10), (9, 10), (10, 10), (11, 11), (12, 11), (9, 11), (10, 11), (13, 11), (11, 10)):
        s.set(x, y, ("E", 5 if y == 10 else 4))
    dots(s, ((9, 11), (12, 11)), ("E", 6))
    go("bread_platter", s, {"B": CRUST, "C": CREAM, "D": CHEESE, "E": PORK}, prefer=("W",))

    # Urmeer-Paella: weite Pfanne, Safranreis, Garnelen, Muscheln, Erbsen
    s = st.Spr()
    rim = st.ellipse(8.0, 9.6, 7.6, 4.6)
    inner = st.ellipse(8.0, 9.4, 6.4, 3.5)
    for x, y in rim:
        s.set(x, y, ("I", 4 if y <= 6 else 2 if y >= 13 else 3))
    blob(s, inner, "A", grain=0.25, seed=38, radius=2.2)
    s.set(0, 9, ("I", 3))
    s.set(15, 9, ("I", 3))
    put_bits(s, shrimp(3, 7) + shrimp(10, 9) + mussel(7, 6) + mussel(4, 10) + [("E", 10, 7, 5), ("E", 12, 8, 5), ("E", 8, 11, 5),
                                                                              ("B", 7, 9, 5), ("B", 8, 9, 4)])
    go("primal_paella", s, {"A": SAFFRON, "B": PRIMAL_FISH, "S": SHRIMP, "M": MUSSEL, "E": PEA}, prefer=("I", "A"))

    # Eingelegter Fisch: ein Glas mit Rollmöpsen und Zwiebelringen
    s = st.Spr()
    for y in range(4, 15):
        for x in range(4, 12):
            s.set(x, y, ("J", 6 if x == 5 else 5 if x < 8 else 4))
    for x in range(5, 11):
        s.set(x, 3, ("L", 4))
        s.set(x, 2, ("L", 5))
    for x in range(4, 12):
        s.set(x, 4, ("J", 6))
    for y in range(6, 14):
        for x in range(5, 11):
            s.set(x, y, ("V", 5 if y == 6 else 4))
    for cx, cy in ((6, 8), (8, 11), (8, 7)):
        put_bits(s, [("F", cx, cy, 5), ("F", cx + 1, cy, 4), ("F", cx, cy + 1, 3), ("F", cx + 1, cy + 1, 2), ("S", cx + 1, cy, 6)])
    put_bits(s, [("O", 9, 9, 6), ("O", 10, 10, 5), ("O", 6, 12, 6), ("O", 5, 11, 5), ("J", 5, 6, 6), ("J", 5, 7, 6)])
    go("pickled_fish", s, {"J": GLASS, "L": IRON, "V": VINEGAR, "F": FISH_SKIN, "S": FISH, "O": ONION}, prefer=("J", "L"))

    # Kohlrouladen: drei grüne Rollen in Tomatensoße in der Tonform
    s = st.Spr()
    for x in range(1, 15):
        for y in range(9, 14):
            s.set(x, y, ("T", 5 if y == 9 else 4 if y < 12 else 3))
    for x in range(2, 14):
        s.set(x, 9, ("B", 4))
    for cx in (4.0, 8.0, 12.0):
        on_plate(s, st.ellipse(cx, 8.0, 2.2, 2.4), "A", grain=0.1, seed=39, radius=1.4)
        s.set(int(cx), 6, ("A", 6))
    put_bits(s, [("B", 6, 10, 5), ("B", 10, 10, 5), ("B", 2, 10, 4), ("E", 8, 5, 5)])
    go("cabbage_rolls", s, {"A": CABBAGE, "B": TOMATO, "T": TERRA, "E": HERB}, prefer=("T", "A"))

    # Das Königliche Fischfestmahl: ein goldglänzender Fisch mit einer kleinen Krone auf der goldenen Platte, Trauben, Trüffel
    s = platter()
    whole_fish(s, "A", dy=4)
    dots(s, ((5, 5), (6, 5), (9, 5)), ("A", 6))
    for x in (7, 10):
        dots(s, ((x, 6), (x, 7)), ("A", 3))
    # die Krone auf dem Kopf
    put_bits(s, [("C", 2, 2, 6), ("C", 4, 2, 6), ("C", 6, 2, 6), ("C", 2, 3, 5), ("C", 3, 3, 5), ("C", 4, 3, 6), ("C", 5, 3, 5),
                 ("C", 6, 3, 4), ("R", 4, 2, 5)])
    put_bits(s, [("B", 12, 11, 5), ("B", 13, 11, 4), ("B", 12, 12, 3), ("B", 11, 12, 4), ("B", 13, 12, 3), ("T", 3, 12, 2), ("T", 4, 12, 3),
                 ("E", 1, 11, 5), ("E", 2, 11, 4), ("E", 14, 10, 5)])
    go("royal_fish_feast", s, {"A": ROYAL_FISH, "B": GRAPE, "C": GOLD, "R": BERRY, "T": TRUFFLE, "E": HERB}, prefer=("A", "C", "Y"))


# =============================================================================
# Gebackenes: Laib, Pastete und Torte, Kuchenstück, Strudel, Auflauf, Pfannkuchen
# =============================================================================

def loaf(slot: str = "A") -> st.Spr:
    """Ein runder Laib (Boule) mit eingeschnittenem Kreuz."""
    s = st.Spr()
    blob(s, st.ellipse(8.0, 9.2, 7.0, 5.6), slot, cuts=(-0.1, 0.3, 0.6, 0.85), radius=3.0, grain=0.12, seed=41)
    for x, y in st.line(4, 7, 11, 11):
        s.set(x, y, (slot, 6))
    for x, y in st.line(4, 11, 11, 7):
        s.set(x, y, (slot, 6))
    return s


def pie(filling: str, crust: str = "C", rim: float = 5.6) -> st.Spr:
    """Eine runde Pastete oder Torte von schräg oben: oben die Füllung (oder Deckel), ringsum der Rand, vorn die Seite."""
    s = st.Spr()
    top = st.ellipse(8.0, 7.6, 7.3, 4.6)
    inner = st.ellipse(8.0, 7.6, rim, 3.2) if rim > 0 else set()
    for x, y in top:
        # die Seite darunter
        for d in (1, 2, 3):
            if (x, y + d) not in top and 0 <= y + d < 16:
                s.set(x, y + d, (crust, 3 if (x + d) % 2 else 2))
    for x, y in top:
        s.set(x, y, (crust, 5 if y <= 6 else 4))
    if rim > 0:
        blob(s, inner, filling, cuts=(-0.1, 0.3, 0.6, 0.9), radius=2.4, grain=0.12, seed=42)
    return s


def baking_dish(top: str, grain: float = 0.3, seed: int = 43) -> st.Spr:
    """Eine rechteckige Auflaufform aus Ton (Slot T) mit goldbraun überbackener Oberfläche in Slot {@code top}."""
    s = st.Spr()
    for x in range(1, 15):
        for y in range(9, 14):
            s.set(x, y, ("T", 5 if y == 9 else 4 if y < 12 else 3 if y < 13 else 2))
    s.set(0, 10, ("T", 3))
    s.set(15, 10, ("T", 3))
    mask = {(x, y) for x in range(2, 14) for y in range(5, 10)}
    blob(s, mask, top, cuts=(-0.2, 0.25, 0.6, 0.9), radius=2.0, grain=grain, seed=seed)
    return s


def pancakes(slot: str = "A") -> st.Spr:
    """Ein Stapel aus drei Pfannkuchen."""
    s = st.Spr()
    for k, cy in enumerate((11.4, 9.2, 7.0)):
        disc = st.ellipse(8.0, cy, 6.6 - k * 0.3, 2.2)
        for x, y in disc:
            if (x, y + 1) not in disc:
                s.set(x, y + 1, (slot, 2))
        for x, y in disc:
            s.set(x, y, (slot, 5 if y < cy - 0.5 else 4))
    return s


def baked(put: Callable[[str, Image.Image], None]) -> None:
    def go(name: str, s: st.Spr, ramps: dict[str, st.Ramp], prefer: tuple[str, ...] = ("A", "C")) -> None:
        put(name, render(s, {"T": TERRA, "G": STEAM, **ramps}, prefer=prefer))

    # Bauernbrot: runder Laib mit Mehl
    s = loaf()
    dots(s, ((6, 5), (10, 6), (8, 5), (5, 8), (12, 8)), ("B", 6))
    go("farmhouse_bread", s, {"A": CRUST, "B": FLOUR})
    # Glutbrot: dunkler Laib, aus den Rissen glüht es
    s = loaf()
    for x, y in st.line(4, 7, 11, 11):
        s.set(x, y, ("B", 5))
    for x, y in st.line(4, 11, 11, 7):
        s.set(x, y, ("B", 6))
    dots(s, ((3, 9), (12, 9), (8, 5)), ("B", 4))
    go("ember_bread", s, {"A": DARK_CRUST, "B": EMBER})

    # Fischpastete: goldener Deckel, aus dem zwei Fischköpfe schauen
    s = pie("C", rim=0.0)
    blob(s, st.ellipse(8.0, 7.6, 6.2, 3.8), "C", cuts=(-0.1, 0.3, 0.6, 0.9), radius=2.6, grain=0.1, seed=44)
    # die Köpfe schauen aus dem Teig nach oben (wie bei der Sternguckerpastete)
    for x0, y0 in ((3, 3), (7, 2), (11, 3)):
        put_bits(s, [("F", x0 + 1, y0, 6), ("F", x0, y0 + 1, 5), ("F", x0 + 1, y0 + 1, 5), ("F", x0 + 2, y0 + 1, 4), ("F", x0, y0 + 2, 4),
                     ("K", x0 + 1, y0 + 2, 0), ("F", x0 + 2, y0 + 2, 3), ("C", x0, y0 + 3, 2), ("C", x0 + 1, y0 + 3, 2), ("C", x0 + 2, y0 + 3, 2)])
    dots(s, ((6, 8), (9, 9), (11, 8), (4, 9)), ("C", 3))
    go("fish_pie", s, {"C": PASTRY, "F": FISH_SKIN, "K": IRON})
    # Feenfisch-Pastete: rosiger Deckel, ein Fischkopf, Feenstaub
    s = pie("C", rim=0.0)
    blob(s, st.ellipse(8.0, 7.6, 6.2, 3.8), "C", cuts=(-0.1, 0.3, 0.6, 0.9), radius=2.6, grain=0.1, seed=45)
    put_bits(s, [("F", 7, 3, 5), ("F", 8, 3, 6), ("F", 7, 4, 4), ("F", 8, 4, 4), ("F", 7, 5, 3), ("F", 8, 5, 3), ("K", 8, 4, 0),
                 ("E", 4, 6, 6), ("E", 11, 6, 6), ("E", 10, 9, 6), ("E", 5, 9, 6)])
    go("fae_fish_pie", s, {"C": PETAL, "F": FAE_FISH, "K": IRON, "E": cu.SPARK})
    # Zwiebelkuchen: helle Eierfüllung mit Zwiebeln und Speck
    s = pie("A")
    put_bits(s, [("B", 5, 6, 6), ("B", 6, 6, 5), ("B", 9, 7, 6), ("B", 10, 7, 5), ("B", 7, 9, 6), ("E", 8, 6, 3), ("E", 11, 8, 3), ("E", 5, 8, 3)])
    go("onion_tart", s, {"A": EGG, "B": ONION, "C": PASTRY, "E": MEAT})
    # Mondtorte: nachtblau, eine goldene Mondsichel und Sterne, Feenbeeren am Rand
    s = pie("A")
    for x, y in ((7, 4), (6, 5), (5, 6), (5, 7), (6, 8), (7, 9), (8, 9)):
        s.set(x, y, ("B", 6))
    for x, y in ((7, 5), (6, 6), (6, 7), (7, 8)):
        s.set(x, y, ("B", 4))
    dots(s, ((10, 5), (11, 8), (9, 7)), ("S", 6))
    put_bits(s, [("E", 3, 8, 5), ("E", 12, 6, 5), ("E", 13, 9, 4)])
    go("moon_cake", s, {"A": NIGHT, "B": GOLD, "C": PASTRY, "E": FAE_BERRY, "S": cu.SPARK})

    # Käsekuchen: ein Stück von der Seite – goldene Oberseite, cremig, Boden aus Mürbeteig, Beerensoße obenauf
    s = st.Spr()
    s.draw("""
................
................
................
...........rr...
.........rr655..
.......rr666554.
.....rr66665544.
...r666665554433
.77777777777774.
.66666666666653.
.55555555555543.
.55555555555543.
.ccccccccccccc3.
.bbbbbbbbbbbbb2.
................
""", legend={"r": ("E", 5), "7": ("B", 6), "6": ("B", 5), "5": ("B", 4), "4": ("B", 3), "3": ("B", 2), "c": ("C", 4), "b": ("C", 3),
             "2": ("C", 2)})
    # die Oberseite in Slot A (etwas goldener als das Innere)
    for x, y in list(s.mask()):
        p = s.get(x, y)
        if p and p[0] == "B" and y <= 7:
            s.set(x, y, ("A", p[1] + 1))
    go("cheesecake", s, {"A": cu.CHEESE_PALE, "B": CREAM, "C": PASTRY, "E": BERRY}, prefer=("B", "C", "A"))
    # Honigkuchen: ein Würfel, Honigglasur läuft herab
    s = st.Spr()
    for x in range(2, 14):
        for y in range(5, 8):
            s.set(x, y, ("A", 6 if y == 5 else 5))
    for x in range(2, 14):
        for y in range(8, 14):
            s.set(x, y, ("B", 5 if x < 5 else 4 if y != 10 else 3))
    for x, y in ((4, 8), (4, 9), (8, 8), (11, 8), (11, 9), (11, 10)):
        s.set(x, y, ("A", 4))
    dots(s, ((6, 6), (9, 6)), ("C", 6))
    go("honey_cake", s, {"A": HONEY, "B": CAKE, "C": FLOUR}, prefer=("B",))
    # Apfelstrudel: eine Rolle Blätterteig mit Puderzucker, vorn die Schnittfläche
    s = st.Spr()
    body = st.polygon([(1.0, 11.0), (11.0, 3.0), (15.0, 6.5), (5.0, 14.5)])
    blob(s, body, "A", cuts=(-0.1, 0.3, 0.6, 0.85), radius=2.4, grain=0.2, seed=46)
    for x, y in ((2, 12), (3, 11), (3, 12), (4, 13), (2, 11), (3, 13), (4, 12)):
        s.set(x, y, ("B", 5))
    s.set(3, 12, ("A", 3))
    dots(s, ((6, 7), (8, 6), (10, 5), (9, 8), (12, 7), (7, 9)), ("C", 6))
    go("apple_strudel", s, {"A": PASTRY, "B": APPLE_FLESH, "C": SUGAR})

    # Aufläufe in der Tonform: Chorus (violett), Schattenknolle (lila), Chaosbohnen (magenta)
    s = baking_dish("A", seed=47)
    put_bits(s, piece("B", 3, 6) + piece("B", 9, 7) + [("A", 6, 6, 2), ("A", 12, 6, 2)])
    go("chorus_gratin", s, {"A": CHEESE, "B": CHORUS}, prefer=("T", "A"))
    s = baking_dish("A", seed=48)
    put_bits(s, piece("B", 4, 7) + piece("B", 10, 6) + [("A", 7, 6, 2), ("A", 12, 8, 2)])
    go("tuber_gratin", s, {"A": CHEESE, "B": SHADOW_TUBER}, prefer=("T", "A"))
    s = baking_dish("A", seed=49)
    put_bits(s, [("B", 4, 6, 5), ("B", 5, 7, 4), ("B", 8, 6, 6), ("B", 11, 7, 5), ("B", 10, 8, 4), ("B", 6, 8, 5), ("A", 9, 7, 2)])
    go("chaos_bean_bake", s, {"A": CHEESE, "B": CHAOS}, prefer=("T", "A"))

    # Pfannkuchen: drei, Ahornsirup läuft herab, Butter obenauf
    s = pancakes()
    put_bits(s, [("B", 7, 6, 6), ("B", 8, 6, 5), ("C", 5, 7, 4), ("C", 4, 8, 4), ("C", 4, 9, 3), ("C", 10, 7, 4), ("C", 11, 8, 4),
                 ("C", 11, 9, 4), ("C", 11, 10, 3)])
    go("pancakes", s, {"A": CAKE, "B": BUTTER, "C": HONEY})
    # Seelenbeer-Pfannkuchen: dunkler Teig aus Dämmerkorn, leuchtende Seelenbeeren
    s = pancakes()
    put_bits(s, [("B", 6, 5, 6), ("B", 7, 6, 5), ("B", 9, 5, 6), ("B", 10, 6, 5), ("B", 8, 7, 6), ("B", 4, 9, 6), ("B", 12, 10, 5)])
    go("soul_berry_pancakes", s, {"A": DUSK, "B": SOUL})


# =============================================================================
# Ausgabe
# =============================================================================

def build(put: Callable[[str, Image.Image], None]) -> None:
    bowls(put)
    plates(put)
    baked(put)


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures" / "item"
        for key, img in images.items():
            img.save(root / f"{key}.png")
        print(len(images), "Gerichte der Küche geschrieben")
    else:
        st.preview(images, sys.argv[1] if len(sys.argv) > 1 else "items_kitchen.png", zoom=8, cols=8)
        print(len(images), "Gerichte")
