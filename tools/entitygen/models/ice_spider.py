"""
Eisspinne (3.2.11, Eis; seit 1.0 Beta 2 auf dem naturgetreuen Skelett, siehe spider_rig.py): eine große Spinne der
Eishöhlen, weiß und eisblau gepanzert. Kopfbrust und schwerer, runder Hinterleib an einem Stiel; auf dem Hinterleib wachsen
Eiskristalle, über den Panzer ziehen sich Frostfarne und Plattenfugen. Acht lange Beine aus Schenkel, Schiene und Fuß, an
den Gelenken dunkelblau, die Knie über dem Rücken; vorn zwei kräftige Kieferklauen, daneben die Taster, und acht Augen, die
kalt blau leuchten. Im Spiel 1,3-fach.

Knochen wie beim Skelett (Java: SpiderRig, animiert von DungeonSpiderModel), dazu crystal_0..4 am Hinterleib.
"""
from __future__ import annotations

from ..paint import Ctx, mix, pick, ramp
from . import rig_paint, spider_rig
from .spider_rig import Leg, Rig

PALETTES = {
    "ice_spider": {
        # Panzer in zwei Stufen, damit die Mitte eisblau bleibt (nicht grau)
        "chitin": ramp("#101c34", "#4a78b0", steps=4, hue_shift=0.0) + ramp("#6a98c8", "#f2f9ff", steps=5, hue_shift=0.0),
        "light": ramp("#c8e0f4", "#ffffff", steps=4, hue_shift=0.0),
        "dark": ramp("#0a1428", "#3a5a8a", steps=5, hue_shift=0.0),
        "joint": ramp("#0a1428", "#3a5a8a", steps=5, hue_shift=0.0),
        "belly": ramp("#0c1830", "#3a5a80", steps=5, hue_shift=0.0),
        "frost": ramp("#7ab4e0", "#ffffff", steps=5, hue_shift=0.0),
        "crystal": ramp("#2a6aa8", "#f0ffff", steps=7, hue_shift=0.0),
        "eye": ramp("#04081a", "#1a2a4a", steps=4, hue_shift=0.0),
        "shine": ramp("#2a7aff", "#e8ffff", steps=5, hue_shift=0.0),
        "fang": ramp("#1a2030", "#a8c0d8", steps=5, hue_shift=0.0),
    },
}

RIG = Rig(hair=0.0, eyes="wolf", fang=1.1, abdomen_scale=(1.15, 1.15, 1.1), legs=[
    Leg((-2.6, 17.3, -4.3), 58, 7.6, 7.4, 8.6, 50, 66, (1.4, 1.2, 0.95)),
    Leg((-3.0, 17.4, -2.6), 22, 7.0, 6.8, 7.4, 52, 68, (1.4, 1.2, 0.95)),
    Leg((-3.0, 17.4, -0.9), -16, 6.6, 6.4, 7.0, 54, 70, (1.4, 1.2, 0.95)),
    Leg((-2.6, 17.3, 0.6), -52, 8.0, 7.8, 9.4, 48, 64, (1.4, 1.2, 0.95)),
])
_CENTRE, _RADII = spider_rig.abdomen_frame(RIG)
STYLE = rig_paint.Style(base=0.68, gloss=0.16, abdomen="frost", fern=True, plates=True, eyes_glow="all",
                        centre=_CENTRE, radii=_RADII)

# Eiskristalle oben auf dem Hinterleib: (x, z, Höhe, Neigung um x, Neigung um z)
_CRYSTALS = ((0.0, 7.6, 6.0, -14, 0), (-2.6, 9.6, 4.4, -24, -24), (2.6, 9.0, 4.8, -20, 22), (-1.1, 12.0, 3.4, -42, -10),
             (1.5, 5.0, 3.0, -4, 16))


def build():
    m = spider_rig.build(RIG, "ice_spider", 256, 128)
    ap = spider_rig.ABDOMEN_PIVOT
    top = _CENTRE[1] - _RADII[1] * 0.92
    for k, (x, z, h, rx, rz) in enumerate(_CRYSTALS):
        # der Fuß des Kristalls sitzt in der Rundung des Hinterleibs
        dz = (z - _CENTRE[2]) / _RADII[2]
        dx = x / _RADII[0]
        y = top + _RADII[1] * 0.9 * (dz * dz + dx * dx)
        m.bone(f"crystal_{k}", "abdomen", pivot=(x - ap[0], y - ap[1], z - ap[2]), rotation=(rx, 0, rz))
        m.cube(f"crystal_{k}", (-0.9, -h, -0.9), (1.8, h + 0.6, 1.8), "crystal")
        m.cube(f"crystal_{k}", (-0.5, -h - 1.2, -0.5), (1.0, 1.2, 1.0), "crystal")
    return m


def _crystal(ctx: Ctx):
    """Eiskristall: unten satt eisblau, zur Spitze hell und leuchtend; die Kanten blitzen."""
    oy, h = ctx.cube.origin[1], ctx.cube.size[1]
    r = 0.0 if h <= 0 else max(0.0, min(1.0, (ctx.local[1] - oy) / h))           # 0 oben .. 1 unten
    tip = ctx.cube.size[0] < 1.5
    v = (0.95 if tip else 0.82) - r * 0.45 + rig_paint.LIT[ctx.face] + (0.1 if ctx.s == 0 else 0.0)
    col = pick(ctx.pal["crystal"], v)
    if tip or r < 0.3:
        ctx.glow = mix((0, 0, 0, 255), col, 0.55)
    return col


def materials(variant: str) -> dict:
    mats = rig_paint.materials(STYLE)
    mats["crystal"] = _crystal
    return mats
