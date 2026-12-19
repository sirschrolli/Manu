"""
Spinnling (3.3.4, Spinnennest; seit 1.0 Beta 2 auf dem naturgetreuen Skelett, siehe spider_rig.py): eine junge Spinne,
kaum größer als eine Katze – bleich wie die Seide, aus der sie geschlüpft ist, die Haut noch dünn: die Kopfbrust cremefarben
mit einem dunklen Mittelstreif, der runde Hinterleib mit dunklen Winkeln und feinen, hellen Härchen. Acht dünne Beine aus
Schenkel, Schiene und Fuß mit dunklen Gelenken; vorn zwei kleine Kieferklauen, daneben die Taster, und acht winzige rote
Augen, die im Dunkeln glimmen. Gezeichnet in Spinnengröße, im Spiel 0,42-fach (DungeonRenderers).

Knochen wie beim Skelett (Java: SpiderRig, animiert von DungeonSpiderModel).
"""
from __future__ import annotations

from ..paint import ramp
from . import rig_paint, spider_rig
from .spider_rig import Leg, Rig

PALETTES = {
    "spiderling": {
        "chitin": ramp("#5a4a36", "#f4ead2", steps=8, hue_shift=0.0),
        "light": ramp("#e8dcc0", "#ffffff", steps=4, hue_shift=0.0),
        "dark": ramp("#1e140c", "#6a4a2e", steps=5, hue_shift=0.0),
        "joint": ramp("#2a1e14", "#7a6248", steps=5, hue_shift=0.0),
        "belly": ramp("#6a5a44", "#d8ccb0", steps=5, hue_shift=0.0),
        "eye": ramp("#0a0202", "#2a0a08", steps=4, hue_shift=0.0),
        "shine": ramp("#5a0204", "#ff5a3a", steps=5, hue_shift=0.0),
        "fang": ramp("#0c0806", "#5a4030", steps=5, hue_shift=0.0),
    },
}

# dünne Beine, ein runder Hinterleib (jung und weich)
RIG = Rig(hair=0.0, eyes="wolf", fang=0.8, abdomen_scale=(1.05, 1.1, 0.95), legs=[
    Leg((-2.6, 17.3, -4.3), 58, 6.8, 6.6, 7.6, 48, 66, (1.1, 0.95, 0.75)),
    Leg((-3.0, 17.4, -2.6), 22, 6.2, 6.0, 6.6, 50, 68, (1.1, 0.95, 0.75)),
    Leg((-3.0, 17.4, -0.9), -16, 5.8, 5.6, 6.2, 52, 70, (1.1, 0.95, 0.75)),
    Leg((-2.6, 17.3, 0.6), -52, 7.2, 7.0, 8.4, 46, 64, (1.1, 0.95, 0.75)),
])
_CENTRE, _RADII = spider_rig.abdomen_frame(RIG)
STYLE = rig_paint.Style(base=0.66, gloss=0.08, median="stripe", abdomen="chevron", hairs=0.08, eyes_glow="all",
                        centre=_CENTRE, radii=_RADII)


def build():
    return spider_rig.build(RIG, "spiderling", 128, 128)


def materials(variant: str) -> dict:
    return rig_paint.materials(STYLE)
