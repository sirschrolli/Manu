#!/usr/bin/env python3
"""
Texturen der Werkzeuge und Waffen in 3D (0.88), im Vanilla-Stil: je Stück ein Atlas (32x32) für das 3D-Modell in der Hand
und eine Leuchtmaske. Die Bereiche legt tools/toolset_models.py fest (SWORD, TOOL); hier werden sie je Werkstoff
ausgemalt. Das Bild im Inventar (16x16) bleibt das bisherige.

Aufruf:  python3 tools/toolset_textures.py     schreibt textures/item/<name>_model.png und <name>_model_glow.png
"""
from __future__ import annotations

import os
import sys
from dataclasses import dataclass

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import armory_textures as at  # noqa: E402
import item_style as st  # noqa: E402
import toolset_models as models  # noqa: E402
from armory_textures import _lv, h01, paint  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures/item")

DARK_WOOD = st.ramp("#3e2c4a", dark=0.1, light=0.66, cool=290)
ABYSS_WOOD = st.ramp("#2a2036", dark=0.07, light=0.56, cool=290)
MOONSILVER = st.ramp("#c8d0ee", dark=0.32, light=1.0, chroma_dark=1.5, cool=250)
MIDNIGHT = st.ramp("#22306a", dark=0.1, light=0.62, cool=270)
CLUB_WOOD = st.ramp("#7a5230", dark=0.13, light=0.78, cool=20)
IRON = st.ramp("#7e848e", dark=0.18, light=0.9, chroma_dark=1.3)
BATON_BLUE = st.ramp("#2c4aa0", dark=0.14, light=0.82, cool=270)
ROD_RED = st.ramp("#b8282a", dark=0.18, light=0.85, cool=350)
ROD_WHITE = st.ramp("#e8e2d6", dark=0.4, light=1.0, chroma_dark=0.8, cool=60)
MITHRIL = st.ramp("#cddcee", dark=0.3, light=1.0, chroma_dark=1.3, cool=230)
BIRCH = st.ramp("#d6c296", dark=0.26, light=0.93, chroma_dark=0.7)
ICE_LEATHER = st.ramp("#3c5a86", dark=0.14, light=0.74, cool=230)
MITHRIL_GLOW = st.fixed("#0a2a4a", "#124a7a", "#1e74b0", "#3aa6e0", "#7ad2ff", "#c0ecff", "#f2fbff")
SAPPHIRE_GLOW = st.fixed("#0c1e5a", "#16348a", "#2452c0", "#3c78f0", "#78a8ff", "#bcd6ff", "#f0f6ff")
# Meteoreisen (2.4.2): dunkles, bläuliches Eisen, die Schneiden hell geschliffen; der Griff eine Lohenrute
METEORIC = st.ramp("#4a505e", dark=0.1, light=0.78, chroma_dark=1.2, cool=230)
METEORIC_EDGE = st.ramp("#8e98aa", dark=0.3, light=1.0, chroma_dark=1.1, cool=220)
BLAZE_ROD = st.ramp("#e09a1c", dark=0.3, light=1.0, cool=40)
# die Labrys (3.1.1): heller Eschenschaft, Beschläge aus Bronze
ASH_WOOD = st.ramp("#9a7a52", dark=0.2, light=0.86, cool=30)
BRONZE = st.ramp("#b8803e", dark=0.2, light=0.95, cool=35)


@dataclass
class Mat:
    """Die Farben eines Stücks (Tonleitern als Tupel)."""
    head: tuple                     # Klinge / Kopf
    edge: tuple | None = None       # Schneide (sonst wie der Kopf)
    handle: tuple = tuple(at.OAK)
    wrap: tuple = tuple(at.LEATHER)
    fitting: tuple = tuple(at.STEEL)   # Zwingen, Knauf, Parierstange
    glow: tuple | None = None       # Leuchten (Adern, Stein)
    guard: tuple | None = None      # Parierstange (sonst wie die Zwingen)

    def __post_init__(self):
        for f in ("head", "edge", "handle", "wrap", "fitting", "glow", "guard"):
            v = getattr(self, f)
            if isinstance(v, list):
                object.__setattr__(self, f, tuple(v))


MATS: dict[str, Mat] = {
    "steel_sword": Mat(at.STEEL, handle=at.OAK, wrap=at.LEATHER, fitting=at.GOLD),
    "steel_axe": Mat(at.STEEL),
    "steel_pickaxe": Mat(at.STEEL),
    "steel_shovel": Mat(at.STEEL),
    "steel_hoe": Mat(at.STEEL),
    "nightsteel_sword": Mat(at.NIGHTSTEEL, wrap=at.DARK_LEATHER, fitting=at.NIGHTSTEEL, glow=at.CYAN),
    "nightsteel_axe": Mat(at.NIGHTSTEEL, handle=DARK_WOOD, wrap=at.DARK_LEATHER, fitting=at.NIGHTSTEEL, glow=at.CYAN),
    "nightsteel_pickaxe": Mat(at.NIGHTSTEEL, handle=DARK_WOOD, wrap=at.DARK_LEATHER, fitting=at.NIGHTSTEEL, glow=at.CYAN),
    "nightsteel_shovel": Mat(at.NIGHTSTEEL, handle=DARK_WOOD, wrap=at.DARK_LEATHER, fitting=at.NIGHTSTEEL, glow=at.CYAN),
    "nightsteel_hoe": Mat(at.NIGHTSTEEL, handle=DARK_WOOD, wrap=at.DARK_LEATHER, fitting=at.NIGHTSTEEL, glow=at.CYAN),
    "abyssite_sword": Mat(at.ABYSS, wrap=at.DARK_LEATHER, fitting=at.ABYSS, glow=at.MAGENTA),
    "abyssite_axe": Mat(at.ABYSS, handle=ABYSS_WOOD, wrap=at.DARK_LEATHER, fitting=at.ABYSS, glow=at.MAGENTA),
    "abyssite_pickaxe": Mat(at.ABYSS, handle=ABYSS_WOOD, wrap=at.DARK_LEATHER, fitting=at.ABYSS, glow=at.MAGENTA),
    "abyssite_shovel": Mat(at.ABYSS, handle=ABYSS_WOOD, wrap=at.DARK_LEATHER, fitting=at.ABYSS, glow=at.MAGENTA),
    "abyssite_hoe": Mat(at.ABYSS, handle=ABYSS_WOOD, wrap=at.DARK_LEATHER, fitting=at.ABYSS, glow=at.MAGENTA),
    "draconium_sword": Mat(at.DRACONIUM, edge=at.GOLD, wrap=at.DARK_LEATHER, fitting=at.GOLD, glow=at.EMBER),
    "draconium_axe": Mat(at.DRACONIUM, edge=at.GOLD, handle=at.CHARRED, wrap=at.DARK_LEATHER, fitting=at.GOLD, glow=at.EMBER),
    "moonsilver_blade": Mat(MOONSILVER, wrap=MIDNIGHT, fitting=MOONSILVER, glow=at.MOON),
    "mithril_sword": Mat(MITHRIL, wrap=ICE_LEATHER, fitting=MITHRIL, glow=MITHRIL_GLOW),
    "mithril_axe": Mat(MITHRIL, handle=BIRCH, wrap=ICE_LEATHER, fitting=MITHRIL, glow=MITHRIL_GLOW),
    "mithril_pickaxe": Mat(MITHRIL, handle=BIRCH, wrap=ICE_LEATHER, fitting=MITHRIL, glow=MITHRIL_GLOW),
    "mithril_shovel": Mat(MITHRIL, handle=BIRCH, wrap=ICE_LEATHER, fitting=MITHRIL, glow=MITHRIL_GLOW),
    "mithril_hoe": Mat(MITHRIL, handle=BIRCH, wrap=ICE_LEATHER, fitting=MITHRIL, glow=MITHRIL_GLOW),
    "meteor_blade": Mat(METEORIC, edge=METEORIC_EDGE, handle=BLAZE_ROD, wrap=at.DARK_LEATHER, fitting=at.GOLD, glow=at.EMBER),
    "troll_club": Mat(CLUB_WOOD, handle=CLUB_WOOD, wrap=at.LEATHER, fitting=IRON),
    "command_baton": Mat(BATON_BLUE, handle=BATON_BLUE, fitting=at.GOLD, glow=SAPPHIRE_GLOW),
    "surveyors_rod": Mat(ROD_RED, handle=ROD_RED, fitting=at.BRASS),
    # die Labrys (3.1.1): Stahl, Esche, dunkles Leder, Bronze
    "labrys": Mat(at.STEEL, handle=ASH_WOOD, wrap=at.DARK_LEATHER, fitting=BRONZE),
    # das Entermesser (3.1.3): Stahl, Messing, dunkler Griff mit Drahtwicklung
    "cutlass": Mat(at.STEEL, wrap=at.DARK_LEATHER, fitting=at.BRASS),
}


def _cutlass(name: str, m: Mat) -> tuple[Image.Image, Image.Image]:
    """Das Entermesser: die Klinge zum Rücken (links) dunkler, zur Schneide (rechts) hell geschliffen, eine feine Linie, wo der
    Schliff beginnt; das Messing des Korbs mit durchbrochenem Blech (dunkle Löcher), der Griff schwarz mit Messingdraht."""
    R = models.CUTLASS
    img, glow = at._blank()
    edge = m.edge or m.head

    def blade(x, y, w, h):
        u = x / max(1, w - 1)
        if u > 0.86:
            return _lv(edge, 6)
        if abs(u - 0.66) < 0.06:
            return _lv(m.head, 3)                                          # wo die Schneide angeschliffen ist
        if u < 0.12:
            return _lv(m.head, 2)                                          # der Rücken
        level = 4 if u < 0.6 else 5
        if h01(x, y, 131) < 0.05:
            level -= 1
        return _lv(m.head, level)
    paint(img, R["blade"], blade)
    paint(img, R["blade_edge"], lambda x, y, w, h: _lv(edge, 5 if y % 4 else 6))
    paint(img, R["guard"], at.metal(m.fitting))
    paint(img, R["guard_side"], at.metal(m.fitting, 3.5))
    paint(img, R["bow"], lambda x, y, w, h: _lv(m.fitting, 5 if x == 0 else 4))
    paint(img, R["bow_edge"], lambda x, y, w, h: _lv(m.fitting, 3))

    def shell(x, y, w, h):
        if x in (0, w - 1) or y in (0, h - 1):
            return _lv(m.fitting, 5 if y == 0 else 3)
        if (x + y) % 3 == 0:
            return _lv(m.fitting, 1)                                       # die Löcher im Korbblech
        return _lv(m.fitting, 4)
    paint(img, R["shell"], shell)
    paint(img, R["metal"], at.metal(m.fitting))
    paint(img, R["metal_top"], at.top(m.fitting))
    paint(img, R["grip"], lambda x, y, w, h: _lv(m.fitting, 4) if y % 3 == 1 else _lv(m.wrap, 2 if x == 0 else 3))
    paint(img, R["quillon"], lambda x, y, w, h: _lv(m.fitting, 5 if x == 0 else 4))
    paint(img, R["quillon_edge"], lambda x, y, w, h: _lv(m.fitting, 3))
    return img, glow


# =============================================================================
# Schwerter
# =============================================================================

def _sword(name: str, m: Mat) -> tuple[Image.Image, Image.Image]:
    R = models.SWORD
    img, glow = at._blank()
    edge = m.edge or m.head

    def blade(x, y, w, h):
        # zweischneidig: beide Schneiden hell geschliffen, zur Mitte hin dunkler (der Grat wirft einen Schatten)
        u = x / max(1, w - 1)
        d = min(u, 1 - u)
        if d < 0.1:
            return _lv(edge, 6 if m.edge is None else 5)
        if d < 0.26:
            return _lv(edge if m.edge else m.head, 5 if m.edge is None else 4)
        level = 4 if d < 0.4 else 3
        if h01(x, y, 61) < 0.05:
            level -= 1
        return _lv(m.head, level)
    paint(img, R["blade"], blade)
    # die Spitze liegt gedreht: gleichmäßig hell, zur Mitte etwas dunkler
    paint(img, R["tip"], lambda x, y, w, h: _lv(edge, 5 if 0 < x < w - 1 and 0 < y < h - 1 else 6))
    paint(img, R["blade_edge"], lambda x, y, w, h: _lv(edge, 5 if y % 5 else 6))
    paint(img, R["fuller"], lambda x, y, w, h: _lv(m.head, 2 if x == 0 else 3))
    guard = m.guard or m.fitting

    def guard_front(x, y, w, h):
        if y == 0:
            return _lv(guard, 6)
        if y == h - 1:
            return _lv(guard, 2)
        cx = (w - 1) / 2
        if abs(x - cx) <= 0.5 and m.glow is not None:
            return _lv(guard, 1)                                           # die Fassung des Steins
        return _lv(guard, 5 if x % 4 == 0 else 4)
    paint(img, R["guard"], guard_front)
    paint(img, R["guard_side"], at.metal(guard, 3.5))
    paint(img, R["quillon"], at.strand(guard, 6.0, 3.0, True, 5))
    paint(img, R["quillon_edge"], at.strand(guard, 4.5, 2.5, False))
    paint(img, R["grip"], at.wrap(m.wrap))
    paint(img, R["metal"], at.metal(m.fitting))
    paint(img, R["metal_top"], at.top(m.fitting))
    if m.glow is not None:
        paint(glow, R["gem"], at.glow_fill(m.glow))
        paint(glow, R["glow"], lambda x, y, w, h: _lv(m.glow, 6 if y % 6 == 0 else (5 if y % 3 == 0 else 4)))
        paint(glow, R["glow_edge"], at.glow_strand(m.glow))
    else:
        paint(img, R["gem"], at.metal(m.fitting))
    return img, glow


# =============================================================================
# Werkzeuge
# =============================================================================

def _tool(name: str, m: Mat) -> tuple[Image.Image, Image.Image]:
    R = models.TOOL
    img, glow = at._blank()
    kind = name.rsplit("_", 1)[-1]
    edge = m.edge or m.head
    paint(img, R["handle"], at.wood(m.handle, 3 + len(name)))
    paint(img, R["handle_side"], at.wood(m.handle, 7 + len(name)))
    paint(img, R["wrap"], at.wrap(m.wrap))
    paint(img, R["metal"], at.metal(m.fitting))
    paint(img, R["metal_top"], at.top(m.fitting))

    seed = 71 + len(name)

    def forged(x, y) -> int:
        """Hammerspuren (seit 1.0 Beta 17, vorher war das Eisen spiegelglatt): unregelmäßige Dellen, hell und dunkel."""
        dent = h01((x + (y // 2) % 2) // 2, y // 2, seed)
        return -1 if dent < 0.3 else 1 if dent > 0.8 else 0

    def head(x, y, w, h):
        u = x / max(1, w - 1)
        v = y / max(1, h - 1)
        if kind == "axe":
            # links die geschliffene Schneide, dahinter die Kante des Schliffs, dann geschmiedetes Eisen mit einer Zierrille, die der
            # Schneide folgt; am Auge zwei Nieten
            if (x, y) in ((w - 2, 2), (w - 2, h - 3)):
                return _lv(m.fitting, 6)
            if (x, y) in ((w - 2, 3), (w - 2, h - 2)):
                return _lv(m.head, 1)
            groove = u - 0.56 - 0.14 * (2 * v - 1) ** 2
            if u < 0.08:
                return _lv(edge, 6)
            if u < 0.27:
                level = 5 if (x + 2 * y) % 7 else 4
            elif u < 0.34:
                level = 2
            elif abs(groove) < 0.035:
                level = 1
            elif 0.035 <= groove < 0.1:
                level = 6
            else:
                level = (4 if u < 0.62 else 3) + forged(x, y)
            if u >= 0.27 and y in (0, h - 1):
                level = 5 if y == 0 else 2                                 # Rand: oben Licht, unten Schatten
        elif kind == "shovel":
            # gewölbtes Blatt: oben die blank gestoßene Schneide, ein umgebördelter Rand, in der Mitte der Grat
            if v < 0.08:
                return _lv(edge, 6)
            if v < 0.2:
                level = 5 if (x + y) % 6 else 4
            elif abs(u - 0.5) < 0.05:
                level = 2
            elif abs(u - 0.5) < 0.12:
                level = 5 if u < 0.5 else 3
            elif x == 0 or x == w - 1:
                level = 5 if x == 0 else 2
            elif x == 1 or x == w - 2:
                level = 2 if x == 1 else 4
            else:
                level = (4 if v < 0.7 else 3) + (forged(x, y) if h01(x // 2, y // 2, seed + 9) < 0.55 else 0)
        elif kind == "hoe":
            # das Blatt: unten die Schneide hell, darüber die Kante des Schliffs, oben zum Arm hin dunkler
            if v > 0.9:
                return _lv(edge, 6)
            if v > 0.7:
                level = 5 if (x + y) % 6 else 4
            elif v > 0.6:
                level = 2
            else:
                level = (4 if v > 0.3 else 3) + (forged(x, y) if h01(x // 2, y // 2, seed + 9) < 0.55 else 0)
            if x == 0:
                level = 5
            elif y == 0:
                level = 5
        else:
            level = 3 if h01(x, y, seed) < 0.05 else 4
        return _lv(m.head, level)

    def pick(x, y, w, h):
        # die Arme der Spitzhacke: blanke Spitzen, dahinter ein Schmiedegrat und Hammerspuren
        t = y / max(1, h - 1)
        if t < 0.16:
            return _lv(edge, 6 if x else 5)
        if t < 0.22:
            return _lv(m.head, 2)
        middle = (w - 1) / 2
        level = 4.4 - 1.2 * t + (1 if x == 0 else -1 if x == w - 1 else 0)
        if abs(x - middle) < 0.6:
            level += 1
        elif 0 < x < w - 1:
            level += forged(x, y)
        return _lv(m.head, level)

    plain = kind in ("baton", "rod", "club")
    paint(img, R["head"], head)
    paint(img, R["head_side"], at.metal(m.head, 3.5))
    paint(img, R["edge"], lambda x, y, w, h: _lv(edge, 6 if x == 0 else 5 if plain or y % 5 else 4))
    paint(img, R["edge_side"], lambda x, y, w, h: _lv(edge, 4))
    paint(img, R["pick"], at.strand(m.head, 6.0, 3.0, True, 31 + len(name)) if plain else pick)
    paint(img, R["pick_edge"], at.strand(m.head, 4.5, 2.5, False))

    def socket(x, y, w, h):
        # das Auge: ein Ring oben und unten, dazwischen eine Kerbe
        level = at_level(y, h)
        if 0 < y < h - 1:
            level += forged(x + 5, y)
        return _lv(m.head, level)

    def at_level(y, h) -> int:
        return 5 if y == 0 else 2 if y == 1 else 1 if y == h - 1 else 5 if y == h - 2 else 4
    paint(img, R["socket"], at.metal(m.fitting if plain else m.head, 3.5) if plain else socket)
    paint(img, R["socket_top"], at.top(m.head))
    paint(img, R["spike"], at.strand(m.fitting, 6.0, 2.5, True, 41))
    paint(img, R["spike_edge"], at.strand(m.fitting, 4.5, 2.0, False))
    if m.glow is not None:
        paint(glow, R["gem"], at.glow_fill(m.glow))
        paint(glow, R["glow"], at.glow_strand(m.glow))
        paint(glow, R["glow_edge"], at.glow_strand(m.glow))
    return img, glow


def _club(name: str, m: Mat) -> tuple[Image.Image, Image.Image]:
    """Die Trollkeule: knorriges Holz mit Astlöchern, Wicklung, Eisen."""
    img, glow = _tool(name, m)
    R = models.TOOL

    def wood(x, y, w, h):
        level = 4 if x % 3 else 3
        if x == 0:
            level = 5
        if h01(x // 2, y // 3, 5) < 0.12:
            level = 2                                                      # Astlöcher und Kerben
        if h01(x, y, 9) < 0.08:
            level -= 1
        return _lv(m.head, level)
    paint(img, R["head"], wood)
    paint(img, R["head_side"], wood)
    paint(img, R["spike"], at.strand(IRON, 6.0, 2.0, True, 43))
    paint(img, R["spike_edge"], at.strand(IRON, 4.0, 2.0, False))
    return img, glow


def _baton(name: str, m: Mat) -> tuple[Image.Image, Image.Image]:
    """Kommandostab: blau mit feinen goldenen Spirallinien."""
    img, glow = _tool(name, m)
    R = models.ROD

    def band(x, y, w, h):
        if (y + x) % 7 == 0:
            return _lv(at.GOLD, 5)
        return _lv(m.head, 5 if x == 0 else 3 if x == w - 1 else 4)
    paint(img, R["band"], band)
    return img, glow


def _rod(name: str, m: Mat) -> tuple[Image.Image, Image.Image]:
    """Messlatte: abwechselnd rote und weiße Felder, je vier Pixel, mit feinem Rand."""
    img, glow = _tool(name, m)
    R = models.ROD

    def band(x, y, w, h):
        ramp = ROD_RED if (y // 4) % 2 == 0 else ROD_WHITE
        level = 5 if x == 0 else 3 if x == w - 1 else 4
        if y % 4 == 3:
            level -= 1
        return _lv(ramp, level)
    paint(img, R["band"], band)
    return img, glow


def _labrys(name: str, m: Mat) -> tuple[Image.Image, Image.Image]:
    """Die Labrys: Eschenschaft mit Lederwicklung, Bronze mit Zierlinien, die Halbmonde aus Stahl – zur Schneide hin heller, an der
    Tülle dunkler, mit einer feinen Linie, wo das Blatt dünner geschliffen ist."""
    R = models.LABRYS
    img, glow = at._blank()
    paint(img, R["handle"], at.wood(m.handle, 13))
    paint(img, R["handle_side"], at.wood(m.handle, 17))
    paint(img, R["wrap"], at.wrap(m.wrap))
    paint(img, R["metal"], at.metal(m.fitting))
    paint(img, R["metal_top"], at.top(m.fitting))
    edge = m.edge or m.head

    def blade(x, y, w, h):
        # seit 1.0 Beta 17 geschmiedet statt glatt: Schliff an der Schneide, eine Zierrille im Bogen der Schneide mit Bronze-Punzen
        # dahinter, Hammerspuren bis zur Tülle, oben Licht und unten Schatten
        u = x / max(1, w - 1)
        v = 2 * y / max(1, h - 1) - 1
        if u < 0.1:
            return _lv(edge, 6)
        if u < 0.3:
            return _lv(m.head, 5 if (x + 2 * y) % 7 else 4)
        if u < 0.38:
            return _lv(m.head, 2)                                          # wo die Schneide angeschliffen ist
        groove = u - 0.52 - 0.1 * v * v
        if abs(groove) < 0.04:
            return _lv(m.head, 1)
        if 0.04 <= groove < 0.11:
            return _lv(m.head, 5)
        if 0.16 < groove < 0.24 and y % 4 == 2 and 1 < y < h - 2:
            return _lv(m.fitting, 5)
        if y in (0, h - 1):
            return _lv(m.head, 5 if y == 0 else 1)
        dent = h01((x + (y // 2) % 2) // 2, y // 2, 113)
        return _lv(m.head, (4 if u < 0.7 else 3) + (-1 if dent < 0.32 else 1 if dent > 0.8 else 0))
    paint(img, R["blade"], blade)
    paint(img, R["blade_side"], at.metal(m.head, 3.5))
    paint(img, R["edge"], lambda x, y, w, h: _lv(edge, 6 if x == 0 else 4 if h01(x, y // 2, 57) < 0.25 else 5))
    paint(img, R["edge_side"], lambda x, y, w, h: _lv(edge, 5 if h01(x, y, 59) > 0.2 else 4))

    def collar(x, y, w, h):
        # Bronze mit zwei Zierlinien und Punzen dazwischen
        if y in (1, h - 2):
            return _lv(m.fitting, 2)
        if 1 < y < h - 2 and x % 3 == 1 and y % 2 == 0:
            return _lv(m.fitting, 6)
        return _lv(m.fitting, 5 if x == 0 else 3 if x == w - 1 else 4)
    paint(img, R["collar"], collar)
    paint(img, R["collar_top"], at.top(m.fitting))
    paint(img, R["spike"], at.strand(m.head, 6.0, 2.5, True, 117))
    paint(img, R["spike_edge"], at.strand(m.head, 4.5, 2.0, False))
    return img, glow


def atlas(name: str) -> tuple[Image.Image, Image.Image]:
    m = MATS[name]
    if name == "labrys":
        return _labrys(name, m)
    if name == "cutlass":
        return _cutlass(name, m)
    if name.endswith("_sword") or name in ("moonsilver_blade", "meteor_blade"):
        return _sword(name, m)
    if name == "troll_club":
        return _club(name, m)
    if name == "command_baton":
        return _baton(name, m)
    if name == "surveyors_rod":
        return _rod(name, m)
    return _tool(name, m)


def build(put) -> None:
    """Für tools/generate_textures.py: die Atlanten aller Stücke."""
    for const, (name, _fn) in models.ITEMS.items():
        img, glow = atlas(name)
        put("item/" + name + "_model", img)
        put("item/" + name + "_model_glow", glow)


def main() -> None:
    for const, (name, _fn) in models.ITEMS.items():
        img, glow = atlas(name)
        img.save(os.path.join(OUT, name + "_model.png"))
        glow.save(os.path.join(OUT, name + "_model_glow.png"))
    print(f"{len(models.ITEMS)} Atlanten geschrieben")


if __name__ == "__main__":
    main()
