"""Große Platten und Torten werden Stück für Stück weniger: was bei jedem Stück fehlt."""
from __future__ import annotations

import math

from form import halbraum, schnitt, vereint
from szene import Szene, stoff

BRATEN = stoff("#c4815c", dunkel=0.2, hell=0.98, glanz=0.4, korn=0.8, zelle=0.8, kuehl=0)
ROSA = stoff("#bd6054", dunkel=0.18, hell=0.96, glanz=0.5, korn=0.8, zelle=0.8, kuehl=350)
HELLES = stoff("#efd8b8", dunkel=0.3, hell=1.0, glanz=0.3, korn=0.7, zelle=0.8, kuehl=15)
FISCH = stoff("#f3dcc6", dunkel=0.32, hell=1.0, glanz=0.4, korn=0.8, zelle=0.7, kuehl=10)

#: von rechts her abgeschnitten; dazu, wie es innen aussieht (None: wie es ist)
LAENGS = {
    "tarte_flambee": None, "bread_platter": None, "spare_ribs": None, "aspic": None, "apple_strudel": None, "honey_cake": None, "smoked_fish_board": FISCH, "royal_fish_feast": FISCH,
    "suckling_pig": HELLES, "venison_haunch": ROSA, "roast_goose": BRATEN, "spit_lamb": BRATEN, "sauerbraten": BRATEN, "roast_chicken": HELLES, "roast_pork": HELLES, "hoglin_roast_figs": BRATEN,
    "star_anise_chicken": HELLES,
}


def keil(von: float, bis: float, m=(8.0, 0.0, 8.0)):
    """Ein Tortenstück ohne Ende zwischen zwei Winkeln (Grad)."""
    if bis - von > 170:
        mitte = (von + bis) / 2
        weit = min(40.0, 172.0 - (bis - von) / 2)
        return vereint(keil(von, mitte + weit, m), keil(mitte - weit, bis, m))
    a, b = math.radians(von), math.radians(bis)
    return schnitt(halbraum(m, (math.sin(a), 0, -math.cos(a))), halbraum(m, (-math.sin(b), 0, math.cos(b))))


def angeschnitten(name: str, sz: Szene, k: int, n: int) -> Szene:
    """Die Speise, wenn {@code k} von {@code n} Stücken schon gegessen sind."""
    if name in LAENGS:
        essen = Szene([t for t in sz.teile if not t.geschirr])
        lo, hi = essen.raum()
        x = float(hi[0] - (hi[0] - lo[0]) * (k / n * 0.94 + 0.03))
        # leicht schräg angesetzt, wie mit dem Messer
        weg = halbraum((x, 0, 8), (-1.0, 0.06, 0.12))
        return sz.geschnitten(weg, LAENGS[name])
    von = 35.0
    return sz.geschnitten(keil(von, von + max(52.0, 360.0 * k / n)))
