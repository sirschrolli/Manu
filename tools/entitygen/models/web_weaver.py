"""
Netzweberin (3.3.4, Spinnennest; seit 1.0 Beta 2 auf dem naturgetreuen Skelett, siehe spider_rig.py): eine bleiche,
langbeinige Spinne – der Panzer aschgrau mit einem violetten Hauch, die Beine lang und dünn, an den Gelenken dunkel und
geringelt. Ihr Hinterleib ist ein großer, seidenweißer Ballen, über den sich feine graue Fäden schlingen, als hätte sie sich
selbst eingesponnen; hinten die Spinnwarzen, aus denen stets ein Faden hängt. Acht Augen glimmen blass violett, vorn zwei
lange Kieferklauen, daneben die Taster.

Knochen wie beim Skelett (Java: SpiderRig, animiert von DungeonSpiderModel), dazu der Faden (thread) an den Spinnwarzen.
"""
from __future__ import annotations

from ..paint import Ctx, pick, ramp
from . import rig_paint, spider_rig
from .spider_rig import Leg, Rig

PALETTES = {
    "web_weaver": {
        "chitin": ramp("#1c1a22", "#c8c4d2", steps=8, hue_shift=0.0),
        "light": ramp("#d8d4e2", "#ffffff", steps=4, hue_shift=0.0),
        "dark": ramp("#0c0a10", "#3a3644", steps=5, hue_shift=0.0),
        "joint": ramp("#0c0a10", "#4a4652", steps=5, hue_shift=0.0),
        "belly": ramp("#1a1820", "#5a5664", steps=5, hue_shift=0.0),
        "silk": ramp("#8a8a90", "#fbfbf6", steps=7, hue_shift=0.0),
        "eye": ramp("#06040a", "#1e1428", steps=4, hue_shift=0.0),
        "shine": ramp("#3a1a5a", "#f0d8ff", steps=5, hue_shift=0.0),
        "fang": ramp("#08060a", "#5a5262", steps=5, hue_shift=0.0),
    },
}

# sehr lange, dünne Beine; ein großer Seidenballen als Hinterleib
RIG = Rig(hair=0.0, eyes="orb", fang=1.05, abdomen_scale=(1.25, 1.3, 1.2), legs=[
    Leg((-2.6, 17.3, -4.3), 60, 8.8, 8.6, 10.2, 56, 68, (1.15, 1.0, 0.8)),
    Leg((-3.0, 17.4, -2.6), 24, 7.8, 7.6, 8.8, 56, 70, (1.15, 1.0, 0.8)),
    Leg((-3.0, 17.4, -0.9), -18, 7.2, 7.0, 8.2, 58, 72, (1.15, 1.0, 0.8)),
    Leg((-2.6, 17.3, 0.6), -54, 9.2, 9.0, 10.8, 54, 66, (1.15, 1.0, 0.8)),
])
_CENTRE, _RADII = spider_rig.abdomen_frame(RIG)
STYLE = rig_paint.Style(base=0.5, gloss=0.1, abdomen="silk", rings=2, eyes_glow="all", centre=_CENTRE, radii=_RADII)


def build():
    m = spider_rig.build(RIG, "web_weaver", 256, 128)
    # der Faden hängt aus den Spinnwarzen
    m.bone("thread", "spinnerets", pivot=(0, 0, 1.0), rotation=(25, 0, 0))
    m.cube("thread", (-0.25, 0, -0.25), (0.5, 9.0, 0.5), "thread")
    return m


def _thread(ctx: Ctx):
    return pick(ctx.pal["silk"], 0.8 + rig_paint.LIT[ctx.face] * 0.5)


def materials(variant: str) -> dict:
    mats = rig_paint.materials(STYLE)
    mats["thread"] = _thread
    return mats
