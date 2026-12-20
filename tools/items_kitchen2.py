#!/usr/bin/env python3
"""
Noch mehr Essen (1.0 Beta 10): die fünfzig neuen Gerichte der großen Küche im Vanilla-Stil – aus den neuen Pflanzen der Welten,
mit Süßem und Getränken. Nutzt die Vorlagen der Küche (tools/items_kitchen.py: Schüssel, Teller, Pfanne, Brett, Torte, Laib …)
und bringt neue mit: die bauchige Flasche (Tee und Punsch), die hohe Flasche (Milch, Saft, Limonade), den Spieß, Bonbons und
Würfel, das Kuchenstück und den Gugelhupf.

    python3 tools/items_kitchen2.py VORSCHAU.png      eine Vorschau (achtfach)
    python3 tools/write_textures.py items_kitchen2    schreibt die Bilder ins Projekt
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402
import items_cuisine as cu  # noqa: E402
import items_garden as ga  # noqa: E402
import items_kitchen as ki  # noqa: E402
from items_kitchen import (Bits, blob, board, dots, loaf, on_plate, pie, piece, plate, put_bits, render, skillet, soup, heap,  # noqa: E402
                           whole_fish, shrimp)

# =============================================================================
# Tonleitern
# =============================================================================

ROAST = st.ramp("#7a3a1e", dark=0.16, light=0.84, cool=15, hue_dark=10, warm=55, chroma_light=0.7)
QUARK = st.fixed("#8e9a8a", "#b2bcae", "#ccd4c8", "#e0e6dc", "#eef2ea", "#f8faf6", "#ffffff")
SAUERKRAUT = st.ramp("#e2d282", dark=0.42, light=0.99, cool=75, warm=100, chroma_light=0.4)
SAUSAGE = st.ramp("#a4562c", dark=0.2, light=0.88, cool=15, hue_dark=10, warm=60, chroma_light=0.65)
FLAMMKUCHEN = st.ramp("#f2e6c8", dark=0.5, light=1.0, cool=60, warm=90, chroma_light=0.35)
MINT_TEA = st.ramp("#9cb03a", dark=0.3, light=0.96, cool=120, warm=95, chroma_light=0.5)
PINK_MILK = st.ramp("#f4a2b6", dark=0.42, light=1.0, cool=340, warm=10, chroma_light=0.35)
LEEK_SOUP = st.ramp("#b4bf96", dark=0.36, light=0.97, cool=150, warm=100, chroma_light=0.45)
WART_RISOTTO = st.ramp("#c4664c", dark=0.3, light=0.95, cool=10, warm=50, chroma_light=0.5)
WART = st.ramp("#8a1a22", dark=0.16, light=0.8, cool=350, warm=20, chroma_light=0.7)
PUNCH = st.ramp("#c4322a", dark=0.2, light=0.9, cool=345, hue_dark=10, warm=40, chroma_light=0.6)
CARAMEL = cu.CARAMEL
BEEF_STEW = st.ramp("#5c2e1a", dark=0.15, light=0.76, cool=20, warm=50)
GLAZED = st.ramp("#e8c47a", dark=0.36, light=1.0, cool=50, warm=90, chroma_light=0.5)
CURRY = st.ramp("#e2a224", dark=0.32, light=0.98, cool=45, hue_dark=12, warm=90, chroma_light=0.5)
COOKIE = st.ramp("#e0b06a", dark=0.34, light=0.98, cool=40, warm=90, chroma_light=0.5)
LEMONADE = st.ramp("#cc7ade", dark=0.3, light=0.98, cool=290, warm=330, chroma_light=0.4)
STAR_PUNCH = st.ramp("#34389a", dark=0.14, light=0.82, cool=260, warm=230, chroma_light=0.5)
MOON_SOUP = st.ramp("#c6cde8", dark=0.4, light=1.0, cool=255, warm=220, chroma_light=0.35)
UMBRER = st.ramp("#4a3262", dark=0.14, light=0.82, cool=280, warm=310, chroma_light=0.55)
DUMPLING = st.ramp("#ead9ae", dark=0.44, light=1.0, cool=60, warm=90, chroma_light=0.4)
CRUMBS = st.ramp("#a86c2c", dark=0.26, light=0.9, cool=30, warm=75)
DUSK_BREAD = st.ramp("#7a5a7a", dark=0.18, light=0.88, cool=300, warm=40, hue_light=20, chroma_light=0.6)
SHADOW_TEA = st.ramp("#3e2a6c", dark=0.12, light=0.78, cool=270, warm=300, chroma_light=0.5)
ALMOND_MILK = st.fixed("#b4a88e", "#ccc2aa", "#e0d8c4", "#eee8da", "#f6f2ea", "#fbf9f4", "#ffffff")
CAP_SOUP = st.ramp("#eebcd0", dark=0.44, light=1.0, cool=330, warm=350, chroma_light=0.4)
MARZIPAN_PINK = st.ramp("#f4a8c4", dark=0.42, light=1.0, cool=330, warm=355, chroma_light=0.4)
MARZIPAN_GREEN = st.ramp("#a8d8a0", dark=0.42, light=1.0, cool=170, warm=110, chroma_light=0.4)
MARZIPAN = st.ramp("#f0dcb0", dark=0.46, light=1.0, cool=60, warm=90, chroma_light=0.4)
DOILY = st.fixed("#b8b8c0", "#d0d0d6", "#e2e2e6", "#eeeef0", "#f6f6f8", "#fbfbfc", "#ffffff")
KELP_SOUP = st.ramp("#5c8a4a", dark=0.2, light=0.9, cool=170, warm=110, chroma_light=0.55)
CRAB_SALAD = st.ramp("#f0b494", dark=0.42, light=1.0, cool=20, warm=60, chroma_light=0.4)
PUDDING = st.ramp("#efe2c2", dark=0.48, light=1.0, cool=60, warm=90, chroma_light=0.35)
KELP_TEA = st.ramp("#7a8c3a", dark=0.22, light=0.92, cool=120, warm=90, chroma_light=0.5)
TANGLE_STEW = st.ramp("#6a2a4c", dark=0.14, light=0.82, cool=310, warm=20, chroma_light=0.55)
BEAN_BROTH = st.ramp("#8a6a3a", dark=0.2, light=0.88, cool=40, warm=80, chroma_light=0.55)
BACON = st.ramp("#d6786a", dark=0.3, light=0.97, cool=350, warm=30, chroma_light=0.5)
CHOCOLATE = st.ramp("#4c2616", dark=0.12, light=0.72, cool=20, warm=50, chroma_light=0.7)
PEAR_JUICE = st.ramp("#f2d23c", dark=0.38, light=1.0, cool=70, warm=100, chroma_light=0.4)
ROOT_CAKE = st.ramp("#94604a", dark=0.22, light=0.9, cool=10, warm=60, chroma_light=0.6)
ROOT_CRUST = st.ramp("#6a3e3a", dark=0.16, light=0.84, cool=330, warm=40, hue_light=20, chroma_light=0.65)
FROSTING = st.fixed("#b4b0b4", "#ccc8cc", "#dedadc", "#ecead8", "#f6f4ea", "#fcfbf6", "#ffffff")
LABEL = cu.LABEL
GLASS = cu.JAR
CORK = cu.CORK


# =============================================================================
# Vorlagen
# =============================================================================

def flask(level: int = 9, extra: Bits = ()) -> st.Spr:
    """Eine bauchige Flasche wie ein Trank (Glas A, Getränk B, Korken C), bis zur Zeile {@code level} gefüllt; {@code extra} darin."""
    body = st.ellipse(8.0, 10.6, 5.2, 4.8)
    s = st.shaded(body, "A", cuts=(-0.1, 0.35, 0.7, 0.9), radius=3.0)
    s.draw("""
................
.......kk.......
.......jj.......
.......66.......
......5665......
""", legend={"k": ("C", 5), "j": ("C", 4)})
    for x, y in body:
        if y >= level:
            s.set(x, y, ("B", st.clamp(s.get(x, y)[1])))
    for x in range(16):
        if (x, level) in body:
            s.set(x, level, ("B", 6))
    put_bits(s, list(extra))
    s.set(5, level - 1, ("A", 6))
    s.set(4, level + 1, ("A", 5))
    return s


def tall_bottle(level: int = 6, label: bool = False, extra: Bits = ()) -> st.Spr:
    """Eine hohe Flasche (Glas A, Getränk B, Korken C), bis zur Zeile {@code level} gefüllt; mit {@code label} ein Etikett (L, E)."""
    s = st.Spr()
    s.draw("""
................
......kkk.......
......jjj.......
......656.......
......545.......
.....65554......
....6555554.....
....6555554.....
....6555543.....
....6555543.....
....6555543.....
....6555543.....
....6555543.....
....6555543.....
.....33333......
""", legend={"k": ("C", 5), "j": ("C", 4)})
    for y in range(max(level, 4), 14):
        for x in range(5, 10):
            if s.get(x, y) and s.get(x, y)[0] == "A":
                s.set(x, y, ("B", 6 if y == level else 5 if x < 7 else 4 if x < 9 else 3))
    if label:
        for x in range(4, 11):
            for y in (9, 10, 11):
                s.set(x, y, ("L", 6 if y == 9 else 5 if x < 9 else 4))
    put_bits(s, list(extra))
    s.set(5, 7, ("A", 6))
    s.set(5, 8, ("A", 6))
    return s


def skewer(chunks: list[tuple[str, int, int]]) -> st.Spr:
    """Ein Holzspieß von links unten nach rechts oben (T), darauf Stücke aus drei mal drei Pixeln ({@code chunks}: Slot, x, y)."""
    s = st.Spr()
    for x, y in st.line(1, 14, 14, 1):
        s.set(x, y, ("T", 4))
    for x, y in st.line(2, 14, 14, 2):
        s.set(x, y, ("T", 3))
    for slot, x, y in chunks:
        put_bits(s, [(slot, x, y, 5), (slot, x + 1, y, 6), (slot, x + 2, y, 5), (slot, x, y + 1, 4), (slot, x + 1, y + 1, 5),
                     (slot, x + 2, y + 1, 4), (slot, x, y + 2, 3), (slot, x + 1, y + 2, 3), (slot, x + 2, y + 2, 2)])
    return s


def cube(s: st.Spr, x: int, y: int, slot: str) -> None:
    """Ein Würfel (Bonbon, Karamell) von schräg oben, vier Pixel breit: oben hell, vorn dunkler."""
    put_bits(s, [(slot, x + 1, y, 6), (slot, x + 2, y, 6), (slot, x, y + 1, 5), (slot, x + 1, y + 1, 6), (slot, x + 2, y + 1, 5),
                 (slot, x + 3, y + 1, 5), (slot, x, y + 2, 4), (slot, x + 1, y + 2, 4), (slot, x + 2, y + 2, 3), (slot, x + 3, y + 2, 3),
                 (slot, x, y + 3, 3), (slot, x + 1, y + 3, 3), (slot, x + 2, y + 3, 2), (slot, x + 3, y + 3, 2)])


def capsule(x0: float, y0: float, x1: float, y1: float, r: float) -> set[tuple[int, int]]:
    """Alle Pixel, deren Mitte höchstens {@code r} von der Strecke entfernt liegt (Würstchen, Stangen)."""
    dx, dy = x1 - x0, y1 - y0
    length2 = dx * dx + dy * dy

    def inside(px: float, py: float) -> bool:
        t = max(0.0, min(1.0, ((px - x0) * dx + (py - y0) * dy) / length2))
        return math.hypot(px - (x0 + t * dx), py - (y0 + t * dy)) <= r
    return ga.mask_of(inside)


def fig_half(x: int, y: int) -> Bits:
    """Eine halbe Feuerfeige (3 × 3): dunkle Haut ringsum (F), innen glühend (H)."""
    return [("F", x + 1, y, 4), ("F", x, y + 1, 3), ("H", x + 1, y + 1, 6), ("F", x + 2, y + 1, 2), ("F", x + 1, y + 2, 2),
            ("H", x, y + 2, 4), ("F", x + 2, y + 2, 1)]


def pearl(x: int, y: int, slot: str = "B") -> Bits:
    """Eine Perlzwiebel (2 × 2, oben links das Licht)."""
    return [(slot, x, y, 6), (slot, x + 1, y, 5), (slot, x, y + 1, 4), (slot, x + 1, y + 1, 3)]


def slice_of(top: str, body: str, base: str, layer: str | None = None) -> st.Spr:
    """Ein Kuchenstück von der Seite (wie der Käsekuchen): oben {@code top}, der Kuchen {@code body}, unten {@code base};
    mit {@code layer} eine Schicht in der Mitte (Creme)."""
    s = st.Spr()
    s.draw("""
................
................
................
...........tt...
.........tt655..
.......tt666554.
.....tt66665544.
...t666665554433
.77777777777774.
.66666666666653.
.55555555555543.
.55555555555543.
.ccccccccccccc3.
.bbbbbbbbbbbbb2.
................
""", legend={"t": (top, 5), "7": (body, 6), "6": (body, 5), "5": (body, 4), "4": (body, 3), "3": (body, 2), "c": (base, 4),
             "b": (base, 3), "2": (base, 2)})
    for x, y in list(s.mask()):
        p = s.get(x, y)
        if p and p[0] == body and y <= 7:
            s.set(x, y, (top, min(6, p[1] + 1)))
    if layer:
        for x in range(1, 15):
            p = s.get(x, 10)
            if p:
                s.set(x, 10, (layer, 5 if x < 13 else 3))
    return s


# =============================================================================
# Oberwelt: Erdbeeren und Minze
# =============================================================================

def overworld(go: Callable) -> None:
    # Lammbraten mit Minze: die Keule, oben rechts der Knochen, Kartoffeln, Minzblätter
    s = plate()
    on_plate(s, st.ellipse(6.6, 8.4, 5.0, 3.3), "A", grain=0.25, seed=61, radius=2.2)
    put_bits(s, [("B", 11, 6, 5), ("B", 12, 5, 6), ("B", 12, 4, 6), ("B", 13, 4, 5), ("B", 13, 3, 6), ("B", 14, 4, 4), ("B", 11, 5, 4)])
    put_bits(s, piece("C", 11, 10) + piece("C", 2, 11) + [("E", 5, 6, 5), ("E", 6, 5, 6), ("E", 6, 6, 4), ("E", 7, 5, 4), ("E", 9, 7, 5)])
    go("roast_lamb_mint", s, {"A": ROAST, "B": ki.BONE, "C": ki.POTATO, "E": ga.MINT})

    # Kräuterquark mit Pellkartoffeln: drei gelbe Kartoffeln, ein weißer Klecks Quark mit grünen Kräutern
    s = plate()
    for cx, cy in ((4.2, 10.2), (11.8, 10.4), (10.8, 6.8)):
        on_plate(s, st.ellipse(cx, cy, 2.6, 2.0), "A", grain=0.15, seed=62, radius=1.4)
    quark = st.ellipse(6.6, 7.6, 3.2, 2.4)
    on_plate(s, quark, "B", cuts=(-0.2, 0.3, 0.7, 0.92), radius=1.6)
    # ein dunkler Saum, wo der weiße Quark auf dem weißen Teller liegt
    for x, y in list(s.mask()):
        p = s.get(x, y)
        if p and p[0] == "P" and any((x + dx, y + dy) in quark for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))):
            s.set(x, y, ("P", 2))
    dots(s, ((5, 7), (7, 8), (8, 7), (4, 8), (6, 9)), ("E", 3))
    dots(s, ((6, 8), (7, 6)), ("E", 4))
    go("herb_quark_potatoes", s, {"A": ki.POTATO, "B": QUARK, "E": ga.MINT}, prefer=("A", "B"))

    # Bratwurst mit Sauerkraut: zwei Würste schräg auf einem Berg hellem Kraut
    s = plate()
    on_plate(s, st.ellipse(8.0, 10.6, 6.0, 2.6), "B", grain=0.6, seed=63, radius=1.0, cuts=(-0.3, 0.2, 0.6, 0.9))
    back = capsule(3.6, 8.6, 12.4, 5.6, 1.5)
    on_plate(s, back, "A", radius=1.2)
    front = capsule(3.4, 11.0, 12.6, 8.2, 1.6)
    on_plate(s, front, "A", radius=1.2)
    ga.behind(s, back, front)
    dots(s, ((6, 7), (9, 6), (6, 10), (9, 9)), ("A", 2))
    go("bratwurst_sauerkraut", s, {"A": SAUSAGE, "B": SAUERKRAUT}, prefer=("A",))

    # Flammkuchen: dünn und eckig auf dem Brett, weiße Creme, Zwiebeln und Speck, braune Blasen am Rand
    s = board()
    top = st.polygon([(2.0, 4.4), (14.0, 4.4), (14.8, 11.0), (1.2, 11.0)])
    on_plate(s, top, "A", cuts=(-0.2, 0.3, 0.7, 0.92), radius=1.2, grain=0.3, seed=64)
    for x, y in top:
        if any((x + dx, y + dy) not in top for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))):
            s.set(x, y, ("C", 4 if y < 8 else 3))
    put_bits(s, [("C", 4, 6, 2), ("C", 11, 9, 2), ("C", 8, 5, 3), ("B", 5, 7, 6), ("B", 6, 7, 5), ("B", 10, 6, 6), ("B", 9, 9, 6), ("B", 4, 9, 5),
                 ("E", 7, 6, 4), ("E", 12, 7, 3), ("E", 6, 9, 3), ("E", 10, 8, 4), ("E", 3, 8, 3)])
    go("tarte_flambee", s, {"A": FLAMMKUCHEN, "B": ki.ONION, "C": ki.CRUST, "E": ki.MEAT}, prefer=("C", "W"))

    # Erdbeertorte: Biskuit, ringsum Sahne, obenauf Erdbeerhälften im Kreis und ein Minzblatt
    s = pie("A")
    for cx, cy in ((3, 7), (6, 5), (10, 5), (12, 7), (9, 8), (5, 8)):
        put_bits(s, [("B", cx, cy, 5), ("B", cx + 1, cy, 6), ("B", cx, cy + 1, 3), ("B", cx + 1, cy + 1, 4)])
    put_bits(s, [("E", 8, 6, 5), ("E", 8, 7, 3)])
    go("strawberry_cake", s, {"A": ki.CREAM, "B": ga.STRAWBERRY, "C": cu.CAKE, "E": ga.MINT})

    # Kaiserschmarrn: zerrissene, goldene Stücke auf dem Teller, Puderzucker und Rosinen
    s = plate()
    for cx, cy, rx in ((4.4, 8.6, 2.4), (8.4, 7.2, 2.6), (11.6, 9.0, 2.4), (7.2, 10.6, 2.6), (10.0, 11.4, 2.0)):
        on_plate(s, st.ellipse(cx, cy, rx, 1.6), "A", grain=0.35, seed=int(cx * 10), radius=1.0)
    dots(s, ((5, 7), (9, 6), (12, 8), (7, 10), (3, 9), (10, 11), (8, 8)), ("B", 6))
    dots(s, ((6, 9), (11, 10), (9, 7), (4, 10)), ("C", 1))
    go("kaiserschmarrn", s, {"A": ki.FRIED, "B": cu.ICING, "C": ki.GRAPE})

    # Minztee: grün-goldener Tee in der bauchigen Flasche, ein Minzblatt schwimmt darin
    go("mint_tea", flask(9, [("E", 7, 11, 5), ("E", 8, 11, 6), ("E", 8, 12, 4), ("E", 9, 12, 3), ("E", 7, 12, 3)]),
       {"A": GLASS, "B": MINT_TEA, "C": CORK, "E": ga.MINT}, prefer=("A",))

    # Erdbeermilch: rosa Milch in der hohen Flasche, auf dem Etikett eine Erdbeere
    go("strawberry_milk", tall_bottle(5, label=True, extra=[("E", 7, 10, 5), ("E", 6, 10, 4), ("E", 7, 11, 3), ("H", 7, 9, 4)]),
       {"A": GLASS, "B": PINK_MILK, "C": CORK, "L": LABEL, "E": ga.STRAWBERRY, "H": ga.LEAF}, prefer=("A",))


# =============================================================================
# Nether: Feuerfeigen und Aschenlauch
# =============================================================================

def nether(go: Callable) -> None:
    # Glutkeilerbraten mit Feuerfeigen: ein dunkler Braten mit Kruste, ringsum halbe Feigen
    s = plate()
    roast = st.ellipse(7.6, 7.8, 4.8, 3.2)
    on_plate(s, roast, "A", grain=0.3, seed=71, radius=2.0)
    for x, y in roast:
        if y <= 5:
            s.set(x, y, ("B", 5 if x < 8 else 4))
    put_bits(s, fig_half(1, 9) + fig_half(11, 9) + fig_half(6, 11) + [("E", 9, 5, 5), ("E", 10, 6, 4)])
    go("hoglin_roast_figs", s, {"A": ROAST, "B": ki.CRACKLING, "F": ga.FIG, "H": ga.FIG_FLESH, "E": ga.LEEK})

    # Aschenlauchsuppe: blass graugrüne Suppe, Lauchringe und Kartoffelwürfel
    go("ash_leek_soup", soup([("B", 4, 7, 5), ("B", 5, 7, 6), ("B", 10, 7, 5), ("B", 11, 7, 6), ("B", 7, 9, 5), ("B", 8, 9, 4), ("B", 12, 9, 5),
                              ("C", 6, 8, 5), ("C", 9, 8, 4), ("C", 3, 9, 4), ("E", 13, 8, 6)]),
       {"A": LEEK_SOUP, "B": ga.LEEK, "C": ki.POTATO, "E": cu.ICING})

    # Höllenspieß: Fleisch, Glutschote und Aschenlauch im Wechsel, die Schote glüht
    s = skewer([("A", 2, 10), ("B", 5, 7), ("C", 8, 4), ("A", 11, 1)])
    put_bits(s, [("E", 6, 7, 6), ("E", 7, 9, 5)])
    go("inferno_skewer", s, {"A": ki.MEAT, "B": cu.PEPPER, "C": ga.LEEK, "T": cu.STICK, "E": cu.EMBER}, prefer=("A", "B", "C"))

    # Netherwarzen-Risotto: rötlicher Reis, Warzen, Karmesinpilz, Aschenlauch
    go("nether_wart_risotto", heap([("B", 5, 5, 4), ("B", 6, 5, 3), ("B", 10, 6, 4), ("B", 4, 8, 3), ("C", 8, 6, 5), ("C", 9, 6, 4),
                                    ("C", 12, 8, 4), ("E", 7, 8, 5), ("E", 11, 7, 6), ("E", 3, 7, 5)], top=4.4, slot="A", grain=0.25, seed=72,
                                   steam=True),
       {"A": WART_RISOTTO, "B": WART, "C": cu.CRIMSON, "E": ga.LEEK})

    # Feuerfeigentarte: glühende Füllung, darauf halbe Feigen im Kreis
    s = pie("A")
    put_bits(s, fig_half(2, 5) + fig_half(6, 4) + fig_half(10, 5) + fig_half(6, 8))
    go("fire_fig_tart", s, {"A": ga.FIG_FLESH, "C": ki.PASTRY, "F": ga.FIG, "H": ga.FIG_FLESH})

    # Feigenpunsch: tiefroter Punsch, eine Feigenscheibe schwimmt darin
    go("fig_punch", flask(9, fig_half(7, 11)), {"A": GLASS, "B": PUNCH, "C": CORK, "F": ga.FIG, "H": ga.FIG_FLESH}, prefer=("A",))

    # Lohenkaramell: ein Häufchen Karamellwürfel mit glühenden Funken darin
    s = st.Spr()
    for x, y in ((2, 9), (7, 10), (10, 6), (5, 5)):
        cube(s, x, y, "A")
    dots(s, ((3, 10), (8, 11), (11, 7), (6, 6), (12, 8)), ("B", 6))
    go("blaze_caramels", s, {"A": CARAMEL, "B": cu.EMBER})


# =============================================================================
# End und Leere: Sternanis und Perlzwiebeln
# =============================================================================

def end(go: Callable) -> None:
    # Perlzwiebel-Schmortopf: dunkelbraun, weiße Perlzwiebeln, violetter Chorus
    go("pearl_onion_stew", soup(pearl(3, 7) + pearl(7, 6) + pearl(11, 7) + pearl(9, 8) + [("C", 6, 8, 5), ("C", 13, 9, 4), ("C", 5, 9, 4),
                                                                                       ("E", 4, 9, 4)]),
       {"A": BEEF_STEW, "B": ga.PEARL, "C": cu.CHORUS, "E": ki.MEAT})

    # Glasierte Perlzwiebeln: golden glänzend in der Pfanne
    s = skillet()
    for x, y in ((3, 7), (6, 6), (9, 7), (4, 10), (7, 9), (10, 10), (2, 9)):
        put_bits(s, pearl(x, y))
    dots(s, ((4, 7), (7, 6), (10, 7), (5, 10), (8, 9)), ("C", 6))
    go("glazed_pearl_onions", s, {"B": GLAZED, "C": ki.HONEY}, prefer=("I",))

    # Sternanis-Huhn: eine glasierte Keule, daneben Reis, obenauf ein Sternanis
    s = plate()
    on_plate(s, st.ellipse(9.8, 8.6, 3.2, 2.4), "R", cuts=(0.0, 0.4, 0.75, 0.95), radius=1.4)
    # die Keule: dick und rund, zum Knochen hin schmal
    leg = st.ellipse(4.8, 9.4, 3.0, 2.6) | capsule(5.0, 9.0, 7.4, 6.6, 1.2)
    on_plate(s, leg, "A", radius=1.6)
    put_bits(s, [("B", 7, 5, 5), ("B", 8, 5, 6), ("B", 8, 4, 5), ("B", 7, 4, 6)])
    put_bits(s, [("S", 11, 6, 4), ("S", 10, 7, 4), ("S", 12, 7, 3), ("S", 11, 8, 3), ("S", 11, 7, 2), ("S", 10, 6, 3), ("S", 12, 8, 2),
                 ("Y", 11, 6, 6)])
    go("star_anise_chicken", s, {"A": ki.CHICKEN, "B": ki.BONE, "R": ki.RICE, "S": ga.ANISE, "Y": ga.ANISE_SEED}, prefer=("A",))

    # Leerenfisch-Curry: goldgelbes Curry, violette Fischstücke, ein Sternanis
    go("void_fish_curry", soup(piece("B", 3, 7) + piece("B", 10, 7) + [("S", 7, 7, 4), ("S", 6, 8, 4), ("S", 8, 8, 3), ("S", 7, 9, 3),
                                                                      ("S", 7, 8, 2), ("E", 12, 9, 4), ("E", 4, 9, 3)]),
       {"A": CURRY, "B": ki.END_FISH, "S": ga.ANISE, "E": cu.PEPPER})

    # Sternanis-Kekse: drei sternförmige Kekse mit weißem Guss in der Mitte
    s = st.Spr()
    previous: set[tuple[int, int]] = set()
    for cx, cy, r in ((10.4, 5.6, 3.6), (5.0, 7.0, 3.6), (8.6, 11.0, 3.8)):
        pts = []
        for k in range(10):
            ang = math.radians(-90 + k * 36)
            rad = r if k % 2 == 0 else r * 0.5
            pts.append((cx + math.cos(ang) * rad, cy + math.sin(ang) * rad))
        star = st.polygon(pts)
        blob(s, star, "A", cuts=(-0.1, 0.3, 0.62, 0.9), radius=1.2)
        s.set(int(cx), int(cy), ("B", 6))
        if previous:
            ga.behind(s, previous, star)
        previous |= star
    go("star_anise_cookies", s, {"A": COOKIE, "B": FROSTING})

    # Choruslimonade: violett-rosa, mit Bläschen
    go("chorus_lemonade", tall_bottle(6, extra=[("E", 6, 9, 6), ("E", 8, 11, 6), ("E", 7, 7, 6), ("E", 6, 12, 5)]),
       {"A": GLASS, "B": LEMONADE, "C": CORK, "E": FROSTING}, prefer=("A",))

    # Sternenpunsch: tiefblau, goldene Funken
    go("star_punch", flask(9, [("E", 6, 11, 6), ("E", 9, 10, 6), ("E", 10, 12, 5), ("E", 7, 13, 5), ("E", 8, 11, 4), ("E", 11, 11, 5)]),
       {"A": GLASS, "B": STAR_PUNCH, "C": CORK, "E": ki.STARFRUIT}, prefer=("A",))


# =============================================================================
# Schattenwelt: Mondkürbis und Schattenpflaumen
# =============================================================================

def shadow(go: Callable) -> None:
    # Mondkürbissuppe: bleich bläuliche Cremesuppe, ein weißer Sahnekringel, Kerne
    go("moon_squash_soup", soup([("B", 5, 7, 6), ("B", 6, 7, 6), ("B", 7, 8, 6), ("B", 8, 8, 6), ("B", 9, 7, 6), ("C", 11, 8, 3), ("C", 4, 9, 3),
                                 ("C", 12, 9, 3), ("E", 10, 9, 4)]),
       {"A": MOON_SOUP, "B": cu.ICING, "C": ki.DUSK, "E": cu.HERB})

    # Gefüllter Mondkürbis: die bleiche Hälfte, gefüllt mit Reis, Fleisch und Schattenknolle
    s = plate()
    shell = {(x, y) for x, y in st.ellipse(8.0, 7.6, 6.2, 4.6) if y >= 7}
    on_plate(s, shell, "A", radius=2.0, cuts=(-0.1, 0.35, 0.75, 0.95))
    for x, y in shell:
        if x in (4, 8, 12) and y >= 9:
            s.set(x, y, ("A", 2))
    fill = st.ellipse(8.0, 7.4, 5.2, 1.6)
    on_plate(s, fill, "B", grain=0.3, seed=81, radius=1.0)
    put_bits(s, [("C", 5, 6, 5), ("C", 6, 6, 4), ("E", 9, 7, 5), ("E", 10, 7, 4), ("C", 11, 7, 4), ("E", 4, 7, 4), ("A", 8, 11, 2), ("A", 5, 10, 3),
                 ("A", 11, 10, 3)])
    go("stuffed_moon_squash", s, {"A": st.ramp("#9aa8d8", dark=0.3, light=0.96, cool=255, warm=220, chroma_light=0.4), "B": ki.RICE,
                                  "C": ki.MEAT, "E": ki.SHADOW_TUBER}, prefer=("A",))

    # Umbrer-Eintopf: dunkelviolett, Knollen, Fleisch, Pflaume, Dämmerkorn
    go("umbrer_stew", soup(piece("B", 3, 7) + piece("C", 9, 6) + [("E", 7, 8, 5), ("E", 12, 8, 4), ("E", 12, 9, 3), ("H", 6, 9, 5), ("H", 13, 9, 5),
                                                                  ("H", 10, 8, 6)]),
       {"A": UMBRER, "B": ki.SHADOW_TUBER, "C": ki.MEAT, "E": ga.PLUM, "H": ki.DUSK})

    # Dämmerkorn-Fladen: zwei flache, dunkle Fladen auf dem Brett, verkohlte Flecken, Kürbisstücke
    s = board()
    for cx, cy in ((10.0, 7.6), (5.6, 9.4)):
        flat = st.ellipse(cx, cy, 4.2, 2.2)
        on_plate(s, flat, "A", grain=0.35, seed=int(cx * 7), radius=1.2)
    dots(s, ((4, 9), (7, 10), (11, 7), (9, 6)), ("A", 1))
    put_bits(s, [("B", 6, 8, 6), ("B", 3, 10, 5), ("B", 12, 8, 6)])
    go("duskgrain_flatbread", s, {"A": DUSK_BREAD, "B": ga.MOON}, prefer=("A", "W"))

    # Schattenpflaumenknödel: drei helle Knödel in Bröseln, einer offen mit Pflaume
    s = plate()
    previous = set()
    for cx, cy in ((10.4, 6.8), (4.6, 8.0), (8.6, 10.4)):
        m = st.ellipse(cx, cy, 2.9, 2.6)
        on_plate(s, m, "A", radius=1.6, cuts=(-0.15, 0.3, 0.7, 0.92))
        if previous:
            ga.behind(s, previous, m)
        previous |= m
    # die Brösel: goldbraun, dicht über die Knödel gestreut (unten mehr als oben)
    for x, y in previous:
        if (x * 3 + y * 5) % 4 == 0 and s.get(x, y) and s.get(x, y)[0] == "A" and s.get(x, y)[1] >= 2:
            s.set(x, y, ("B", 5 if s.get(x, y)[1] >= 5 else 4))
    put_bits(s, [("C", 8, 9, 5), ("C", 9, 9, 3), ("C", 8, 10, 3), ("C", 9, 10, 2), ("C", 7, 10, 4)])
    dots(s, ((3, 5), (12, 4)), ("E", 6))
    go("shadow_plum_dumplings", s, {"A": DUMPLING, "B": CRUMBS, "C": ga.PLUM, "E": cu.ICING})

    # Schattenpflaumenkuchen: ein Stück vom Blech, obenauf dunkle Pflaumen, Streusel
    s = slice_of("A", "B", "C")
    dots(s, ((5, 7), (9, 5), (12, 4), (7, 6)), ("D", 6))
    go("shadow_plum_cake", s, {"A": ga.PLUM, "B": cu.CAKE, "C": ki.PASTRY, "D": DUMPLING}, prefer=("B", "C", "A"))

    # Schattentee: dunkelvioletter Tee mit leuchtenden Seelenbeeren
    go("shadow_tea", flask(9, [("E", 6, 11, 6), ("E", 9, 12, 6), ("E", 10, 10, 5), ("E", 7, 13, 5)]),
       {"A": GLASS, "B": SHADOW_TEA, "C": CORK, "E": cu.SOUL}, prefer=("A",))


# =============================================================================
# Feenreich: Feenmandeln und Zuckerpilze
# =============================================================================

def fae(go: Callable) -> None:
    # Feenfisch mit Mandelkruste: rosa Fisch, goldbraune Kruste auf dem Rücken, Blütenblätter
    s = plate()
    body = whole_fish(s, "A", dy=4)
    for x, y in body:
        if y <= 6 and 4 <= x <= 12:
            s.set(x, y, ("B", 5 if (x + y) % 2 else 4))
    put_bits(s, [("C", 3, 11, 6), ("C", 4, 12, 5), ("C", 12, 12, 6), ("C", 11, 11, 5), ("E", 14, 3, 6), ("E", 2, 3, 6)])
    go("almond_crusted_fae_fish", s, {"A": ki.FAE_FISH, "B": ga.ALMOND, "C": ki.PETAL, "E": cu.SPARK})

    # Zuckerpilz-Omelett: ein gelber Halbmond, aus dem rosa Pilzscheiben schauen
    s = plate()
    omelette = {(x, y) for x, y in st.ellipse(8.0, 10.0, 6.2, 4.6) if y <= 10}
    on_plate(s, omelette, "A", radius=2.0)
    for x in range(3, 14):
        if (x, 10) in omelette:
            s.set(x, 10, ("A", 3))
    put_bits(s, [("B", 4, 10, 6), ("B", 5, 10, 5), ("B", 4, 11, 4), ("B", 9, 10, 6), ("B", 10, 10, 5), ("B", 10, 11, 4), ("C", 5, 11, 6),
                 ("C", 9, 11, 6), ("E", 7, 6, 5), ("E", 8, 7, 4)])
    go("sugar_cap_omelette", s, {"A": ki.EGG, "B": ga.CAP, "C": ga.CAP_STEM, "E": ga.MINT}, prefer=("A",))

    # Feengarten-Spieß: Zuckerpilz, Möhre, Mandel
    s = skewer([("A", 2, 10), ("B", 5, 7), ("C", 8, 4), ("A", 11, 1)])
    put_bits(s, [("D", 3, 10, 6), ("D", 12, 1, 6)])
    go("fae_garden_skewer", s, {"A": ga.CAP, "B": ki.CARROT, "C": ga.ALMOND, "D": DOILY, "T": cu.STICK}, prefer=("A", "B", "C"))

    # Zuckerpilz-Rahmsuppe: rosa Rahm, Pilzscheiben
    go("sugar_cap_soup", soup([("B", 4, 7, 5), ("B", 5, 7, 6), ("C", 4, 8, 5), ("B", 9, 7, 5), ("B", 10, 7, 6), ("C", 10, 8, 5), ("B", 12, 9, 5),
                               ("C", 12, 10, 5), ("E", 7, 9, 4), ("E", 13, 8, 6)]),
       {"A": CAP_SOUP, "B": ga.CAP, "C": ga.CAP_STEM, "E": cu.HERB})

    # Marzipan: drei pastellfarbene Kugeln auf einem Spitzendeckchen
    s = st.Spr()
    doily = st.ellipse(8.0, 11.6, 7.2, 3.2)
    for x, y in doily:
        s.set(x, y, ("D", 5 if (x + y) % 2 else 4))
    for (cx, cy, slot) in ((10.6, 7.4, "C"), (5.2, 8.6, "A"), (9.0, 10.6, "B")):
        m = st.ellipse(cx, cy, 2.8, 2.6)
        blob(s, m, slot, cuts=(-0.15, 0.3, 0.7, 0.92), radius=1.6)
    go("marzipan", s, {"A": MARZIPAN_PINK, "B": MARZIPAN_GREEN, "C": MARZIPAN, "D": DOILY}, prefer=("A", "B", "C"))

    # Mandelmilch: cremig weiß in der hohen Flasche, auf dem Etikett eine Mandel
    go("almond_milk", tall_bottle(5, label=True, extra=[("E", 7, 9, 6), ("E", 6, 10, 5), ("E", 7, 10, 4), ("E", 6, 11, 3), ("E", 7, 11, 2)]),
       {"A": GLASS, "B": ALMOND_MILK, "C": CORK, "L": LABEL, "E": ga.ALMOND}, prefer=("A",))

    # Zuckerpilz-Gugelhupf: der gerippte Ring, oben rosa Guss mit weißen Tupfen (wie ein Zuckerpilz)
    s = st.Spr()
    body = {(x, y) for x, y in st.ellipse(8.0, 10.0, 6.6, 5.0) if y >= 6}
    for x, y in body:
        rib = (x - 1) % 3 == 0
        s.set(x, y, ("A", (3 if rib else 5 if x < 8 else 4) - (1 if y >= 13 else 0)))
    glaze = {(x, y) for x, y in st.ellipse(8.0, 7.2, 6.6, 3.2) if y <= 8}
    blob(s, glaze, "B", cuts=(-0.1, 0.3, 0.65, 0.9), radius=1.8)
    for x, y in ((2, 8), (5, 9), (9, 9), (13, 8), (11, 9)):
        s.set(x, y, ("B", 4))
    for x, y in ((7, 4), (8, 4), (7, 5), (8, 5)):
        s.set(x, y, ("A", 2))
    dots(s, ((4, 6), (10, 5), (12, 7), (6, 7)), ("D", 6))
    go("sugar_cap_gugelhupf", s, {"A": ki.PASTRY, "B": ga.CAP, "D": DOILY}, prefer=("B", "A"))


# =============================================================================
# Urmeer: Meersalat und Meerspargel
# =============================================================================

def sea(go: Callable) -> None:
    # Tangsuppe mit Meersalat: grüne Brühe, dunkle Tangstreifen, Fisch, Meersalat
    go("kelp_soup", soup(piece("B", 9, 7) + [("C", 3, 7, 3), ("C", 4, 8, 3), ("C", 5, 8, 2), ("C", 12, 9, 3), ("C", 13, 9, 2), ("E", 6, 7, 6),
                                             ("E", 7, 7, 5), ("E", 6, 9, 5), ("E", 11, 8, 6)]),
       {"A": KELP_SOUP, "B": ki.PRIMAL_FISH, "C": ki.KELP, "E": ga.SEA_LETTUCE})

    # Meeresfrüchte mit Meerspargel: zwei Garnelen und eine Scherenhälfte, grüne Meerspargelzweige
    s = plate()
    put_bits(s, shrimp(3, 7) + shrimp(8, 6))
    on_plate(s, st.ellipse(10.6, 10.0, 2.4, 1.6), "S", radius=1.0)
    for x0, y0 in ((2, 11), (5, 10)):
        for k in range(4):
            s.set(x0 + k, y0 - (k // 2), ("E", 5 if k % 2 else 4))
        s.set(x0 + 3, y0 - 2, ("E", 6))
    put_bits(s, [("H", 7, 10, 5), ("H", 13, 8, 4)])
    go("shellfish_sea_asparagus", s, {"S": ki.SHRIMP, "E": ga.SAMPHIRE, "H": cu.ICING})

    # Fisch im Meersalatblatt: ein grünes Päckchen, hinten schaut der Fischschwanz heraus
    s = plate()
    parcel = st.ellipse(7.2, 8.6, 5.0, 3.2)
    on_plate(s, parcel, "A", grain=0.2, seed=91, radius=2.0)
    for x, y in ((4, 8), (5, 9), (8, 7), (9, 8), (10, 9)):
        s.set(x, y, ("A", 3))
    put_bits(s, [("B", 12, 6, 5), ("B", 13, 5, 6), ("B", 13, 7, 4), ("B", 14, 4, 5), ("B", 14, 8, 3), ("E", 3, 12, 5), ("E", 4, 12, 4), ("E", 5, 11, 5)])
    go("fish_in_sea_lettuce", s, {"A": ga.SEA_LETTUCE, "B": ki.PRIMAL_FISH, "E": ga.SAMPHIRE})

    # Krabbensalat: rosa Salat in der Schüssel, Krabbenstücke, Ei, Meerspargel
    go("crab_salad", heap(piece("B", 4, 5) + piece("B", 9, 6) + [("C", 7, 5, 6), ("C", 8, 5, 6), ("F", 7, 6, 6), ("E", 12, 7, 5), ("E", 13, 7, 4),
                                                                 ("E", 3, 8, 5), ("E", 6, 8, 4)], top=4.4, slot="A", grain=0.3, seed=92),
       {"A": CRAB_SALAD, "B": ki.CRAB, "C": cu.ICING, "F": ki.EGG, "E": ga.SAMPHIRE})

    # Perlenpudding: heller Pudding in der Schüssel, darauf grüne Meertrauben wie Perlen
    go("pearl_pudding", heap([("B", 5, 5, 6), ("B", 7, 4, 5), ("B", 9, 5, 6), ("B", 11, 6, 5), ("B", 4, 7, 5), ("B", 8, 6, 4), ("B", 6, 7, 6),
                              ("B", 10, 7, 4)], top=4.4, slot="A", grain=0.05, seed=93),
       {"A": PUDDING, "B": ki.SEA_GRAPE})

    # Meersalz-Karamell: drei Karamellbonbons, jedes in Wachspapier mit gedrehten Enden, obenauf Salzflocken
    s = st.Spr()
    for cx, cy in ((10, 4), (5, 7), (9, 11)):
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                s.set(cx + dx, cy + dy, ("A", 5 if dy < 0 else 4 if dy == 0 else 3))
        s.set(cx - 1, cy - 1, ("A", 6))
        put_bits(s, [("W", cx - 2, cy, 5), ("W", cx - 3, cy - 1, 6), ("W", cx - 3, cy + 1, 4), ("W", cx + 2, cy, 4), ("W", cx + 3, cy - 1, 5),
                     ("W", cx + 3, cy + 1, 3)])
        s.set(cx, cy - 1, ("B", 6))
    go("sea_salt_caramels", s, {"A": CARAMEL, "B": cu.SALT, "W": FROSTING})

    # Tangtee: olivgrün, ein Tangstreifen darin
    go("kelp_tea", flask(9, [("E", 7, 10, 4), ("E", 8, 11, 3), ("E", 7, 12, 4), ("E", 8, 13, 3), ("E", 9, 12, 5)]),
       {"A": GLASS, "B": KELP_TEA, "C": CORK, "E": ki.KELP}, prefer=("A",))


# =============================================================================
# Abgrund: Wirrwurz und Glimmbirnen
# =============================================================================

def abyss(go: Callable) -> None:
    # Wirrwurz-Eintopf: dunkles Magenta, gedrehte Wurzelstücke, Chaosbohnen
    go("tangleroot_stew", soup([("B", 3, 7, 5), ("B", 4, 8, 3), ("B", 5, 7, 4), ("B", 9, 6, 5), ("B", 10, 7, 3), ("B", 11, 6, 4), ("C", 7, 8, 5),
                                ("F", 12, 9, 5), ("C", 5, 9, 4), ("F", 8, 7, 5), ("E", 13, 8, 5)]),
       {"A": TANGLE_STEW, "B": ga.TANGLE, "C": ki.CHAOS, "F": ki.PEA, "E": ki.GLOW})

    # Wurzelbrot: dunkler Laib mit violetten Wurzelstückchen
    s = loaf()
    dots(s, ((6, 6), (10, 7), (5, 10), (11, 10), (8, 12)), ("B", 4))
    go("root_bread", s, {"A": ROOT_CRUST, "B": ga.TANGLE})

    # Birnen, Bohnen und Speck: Brühe mit Birnenhälften, Chaosbohnen und Speckscheiben
    go("pears_beans_bacon", soup([("B", 3, 7, 6), ("B", 4, 7, 5), ("B", 3, 8, 4), ("B", 4, 8, 3), ("B", 10, 6, 6), ("B", 11, 6, 5),
                                  ("B", 10, 7, 4), ("B", 11, 7, 3), ("C", 6, 8, 6), ("C", 7, 8, 5), ("C", 8, 8, 6), ("H", 13, 9, 5),
                                  ("E", 7, 9, 5), ("F", 12, 8, 5), ("H", 9, 9, 4)]),
       {"A": BEAN_BROTH, "B": ga.PEAR, "C": BACON, "H": ki.CHAOS, "E": ki.PEA, "F": ki.SAFFRON})

    # Abgrundfisch auf Wirrwurz: magentafarbener Fisch auf einem Bett gedrehter Wurzelstreifen
    s = plate()
    for x0 in (3, 6, 9, 12):
        for k in range(4):
            s.set(x0 + (k % 2), 9 + k // 2 + 1, ("B", 5 if k % 2 == 0 else 3))
    whole_fish(s, "A", dy=3)
    put_bits(s, [("E", 2, 3, 5), ("E", 3, 2, 4)])
    go("abyss_fish_tangleroot", s, {"A": ki.ABYSS_FISH, "B": ga.TANGLE, "E": cu.HERB})

    # Birne Helene: eine leuchtende Birne in der Schüssel, Schokoladensoße läuft über ihre Schultern
    def fill(s: st.Spr) -> None:
        pear = ga._pear_mask(8.0, 5.8, 0.95)
        blob(s, {(x, y) for x, y in pear if y <= 9}, "B", cuts=(-0.25, 0.2, 0.55, 0.85), radius=2.2)
        for x, y in ((7, 2), (8, 2), (6, 3), (9, 3), (7, 3), (8, 3), (6, 4), (10, 5), (5, 6), (10, 6)):
            s.set(x, y, ("C", 3 if x > 8 else 4))
        s.set(8, 1, ("E", 3))
        s.set(8, 0, ("E", 4))
        for x in range(2, 14):
            s.set(x, 9, ("C", 3 if x % 3 else 4))
        dots(s, ((3, 8), (12, 8)), ("F", 6))
    go("pear_helene", cu.bowl(fill), {"B": ga.PEAR, "C": CHOCOLATE, "F": FROSTING, "E": ki.CRUST}, prefer=("D", "B"))

    # Glimmbirnensaft: leuchtend gelb in der hohen Flasche
    go("glow_pear_juice", tall_bottle(6, extra=[("E", 6, 9, 6), ("E", 8, 12, 6)]),
       {"A": GLASS, "B": PEAR_JUICE, "C": CORK, "E": ki.GLOW}, prefer=("A",))

    # Wirrwurz-Kuchen: ein Stück wie Rüblikuchen, mit Frischkäsecreme und einer kleinen Marzipanwurzel obenauf
    s = slice_of("A", "B", "B", layer="A")
    put_bits(s, [("E", 9, 3, 5), ("E", 10, 3, 4), ("E", 10, 2, 5), ("H", 11, 1, 5), ("H", 10, 1, 4)])
    dots(s, ((4, 10), (8, 11), (12, 9)), ("B", 2))
    go("tangleroot_cake", s, {"A": FROSTING, "B": ROOT_CAKE, "E": ga.TANGLE, "H": ga.TANGLE_LEAF}, prefer=("B", "A"))


# =============================================================================
# Ausgabe
# =============================================================================

NAMES = (
    "roast_lamb_mint", "herb_quark_potatoes", "bratwurst_sauerkraut", "tarte_flambee", "strawberry_cake", "kaiserschmarrn", "mint_tea",
    "strawberry_milk", "hoglin_roast_figs", "ash_leek_soup", "inferno_skewer", "nether_wart_risotto", "fire_fig_tart", "fig_punch",
    "blaze_caramels", "pearl_onion_stew", "glazed_pearl_onions", "star_anise_chicken", "void_fish_curry", "star_anise_cookies",
    "chorus_lemonade", "star_punch", "moon_squash_soup", "stuffed_moon_squash", "umbrer_stew", "duskgrain_flatbread",
    "shadow_plum_dumplings", "shadow_plum_cake", "shadow_tea", "almond_crusted_fae_fish", "sugar_cap_omelette", "fae_garden_skewer",
    "sugar_cap_soup", "marzipan", "almond_milk", "sugar_cap_gugelhupf", "kelp_soup", "shellfish_sea_asparagus", "fish_in_sea_lettuce",
    "crab_salad", "pearl_pudding", "sea_salt_caramels", "kelp_tea", "tangleroot_stew", "root_bread", "pears_beans_bacon",
    "abyss_fish_tangleroot", "pear_helene", "glow_pear_juice", "tangleroot_cake",
)

BASE_RAMPS = {"D": ki.BOWL, "G": ki.STEAM, "P": ki.PLATE, "I": ki.IRON, "K": ki.IRON, "W": ki.WOOD, "Y": ki.GOLD, "T": ki.TERRA}


def build(put: Callable[[str, Image.Image], None]) -> None:
    done: dict[str, Image.Image] = {}

    def go(name: str, s: st.Spr, ramps: dict[str, st.Ramp], prefer: tuple[str, ...] = ("A",)) -> None:
        base = dict(BASE_RAMPS)
        base.update(ramps)
        done[name] = render(s, base, prefer=prefer + ("D", "P", "I", "W"))

    for part in (overworld, nether, end, shadow, fae, sea, abyss):
        part(go)
    missing = [n for n in NAMES if n not in done]
    extra = [n for n in done if n not in NAMES]
    if missing or extra:
        raise ValueError(f"Gerichte fehlen: {missing}, zu viel: {extra}")
    for name in NAMES:
        put(f"item/{name}", done[name])


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key.split("/")[-1], img))
    st.preview(images, sys.argv[1] if len(sys.argv) > 1 else "items_kitchen2.png", zoom=8, cols=10)
    print(len(images), "Gerichte")
