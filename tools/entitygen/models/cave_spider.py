"""
Höhlenspinne (seit 1.0 Beta 2 naturgetreu): Vorbild ist die Höhlenkreuzspinne (Meta menardi) – sehr lange, dünne Beine,
die vordersten am längsten; ein glänzend rotbrauner Vorderleib mit dunkler Gabel; ein hoher, runder Hinterleib, ockergelb
mit dunklem, gewelltem Blatt und dunklen Winkeln. Acht Augen in zwei Reihen, kaum behaart. Im Spiel 0,7-fach gezeichnet.

Dasselbe Skelett und dieselben Maler wie die Spinne (spider_rig.py, spider.py).
"""
from __future__ import annotations

from ..paint import ramp
from . import spider, spider_rig
from .spider_rig import Leg, Rig

PALETTES = {
    "hoehlenspinne": {"chitin": ramp("#1c0c07", "#9a5430", steps=8, hue_shift=0.0), "light": ramp("#7a5a24", "#f0cc7c", steps=6),
                      "dark": ramp("#080403", "#3e1c10", steps=5), "hair": ramp("#3a2418", "#9a7a5a", steps=6),
                      "belly": ramp("#0e0705", "#3e2618", steps=5), "eye": ramp("#030202", "#3a2a24", steps=4),
                      "shine": ramp("#1a3a12", "#d2ffa8", steps=4), "fang": ramp("#040202", "#4a2416", steps=5)},
}

RIG = Rig(hair=0.0, eyes="orb", fang=0.9, abdomen_scale=(1.0, 1.15, 0.92), legs=[
    Leg((-2.6, 17.3, -4.3), 60, 8.6, 8.4, 10.0, 56, 62, (1.2, 1.0, 0.8)),
    Leg((-3.0, 17.4, -2.6), 24, 7.6, 7.2, 8.4, 56, 66, (1.2, 1.0, 0.8)),
    Leg((-3.0, 17.4, -0.9), -16, 6.0, 5.6, 6.6, 54, 70, (1.1, 0.95, 0.75)),
    Leg((-2.6, 17.3, 0.6), -50, 7.2, 6.8, 8.2, 52, 66, (1.2, 1.0, 0.8)),
])


def build():
    return spider_rig.build(RIG, "cave_spider", 128, 128)


def materials(variant: str) -> dict:
    return spider.materials(variant)
