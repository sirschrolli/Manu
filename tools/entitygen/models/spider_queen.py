"""
Spinnenkönigin (3.3.4, Endgegner des Spinnennests; seit 1.0 Beta 2 auf dem naturgetreuen Skelett, siehe spider_rig.py): die
Mutter des Nests – eine Spinne, so groß wie ein Wagen (gezeichnet 1,3-fach, dazu ihre eigene Größe 1,8). Ihr Panzer ist
schwarz mit einem tiefvioletten Schimmer, über die Kopfbrust laufen Rillen wie bei einer Rüstung. Auf dem Kopf trägt sie eine
Krone aus bleichen, gebogenen Dornen mit goldenen Spitzen; darunter acht Augen, die bernsteinfarben glühen, zwei große vorn.
Mächtige Kieferklauen mit grünem Gift an den Spitzen, daneben zwei Taster. Der gewaltige Hinterleib trägt oben die rote
Sanduhr, an den Seiten bleiche Zeichen wie Eiersäcke; hinten die Spinnwarzen. Acht lange, bestachelte Beine aus Schenkel,
Schiene und Fuß mit violetten Gelenken.

Knochen wie beim Skelett (Java: SpiderRig, animiert von SpiderQueenModel), dazu crown_0..4 am Kopf.
"""
from __future__ import annotations

from ..paint import Ctx, mix, pick, ramp, rel_y
from . import rig_paint, spider_rig
from .spider_rig import Leg, Rig

PALETTES = {
    "spider_queen": {
        "chitin": ramp("#040306", "#2e2438", steps=6, hue_shift=0.0) + ramp("#4a3466", "#b08ad8", steps=3, hue_shift=0.0),
        "light": ramp("#6a5a7a", "#c8b0e0", steps=4, hue_shift=0.0),
        "dark": ramp("#020103", "#1a1022", steps=5, hue_shift=0.0),
        "joint": ramp("#1a0a2a", "#7a4aa8", steps=5, hue_shift=0.0),
        "belly": ramp("#060408", "#241a2e", steps=5, hue_shift=0.0),
        "red": ramp("#3a0206", "#ff2a3a", steps=6, hue_shift=0.0),
        "bone": ramp("#6a5e4e", "#f8f0dc", steps=6, hue_shift=0.0),
        "gold": ramp("#4a2c06", "#ffe48a", steps=5, hue_shift=0.02),
        "eye": ramp("#0a0602", "#2a1404", steps=4, hue_shift=0.0),
        "shine": ramp("#6a2a00", "#ffe8a0", steps=5, hue_shift=0.0),
        "venom": ramp("#1a3a08", "#c8ff6a", steps=5, hue_shift=0.0),
        "fang": ramp("#0a080c", "#4a3a52", steps=5, hue_shift=0.0),
        "violet": ramp("#3a1a5a", "#b08ad8", steps=5, hue_shift=0.0),
    },
}

_THICK = (1.7, 1.5, 1.15)
RIG = Rig(hair=0.0, eyes="wolf", fang=1.35, abdomen_scale=(1.22, 1.25, 1.18), legs=[
    Leg((-2.6, 17.3, -4.3), 58, 7.5, 7.3, 8.4, 50, 66, _THICK),
    Leg((-3.0, 17.4, -2.6), 22, 6.8, 6.6, 7.3, 52, 68, _THICK),
    Leg((-3.0, 17.4, -0.9), -16, 6.4, 6.2, 6.8, 54, 70, _THICK),
    Leg((-2.6, 17.3, 0.6), -52, 7.9, 7.7, 9.2, 48, 64, _THICK),
])
_CENTRE, _RADII = spider_rig.abdomen_frame(RIG)
STYLE = rig_paint.Style(base=0.32, gloss=0.2, abdomen="queen", spikes=True, venom=True, eyes_glow="all",
                        centre=_CENTRE, radii=_RADII)

# die Krone: Dornen im Halbkreis über den Augen – (x, z, Höhe, Neigung nach hinten, Neigung zur Seite)
CROWN = ((0.0, -6.3, 3.8, -10, 0), (-1.5, -6.0, 3.1, -14, -22), (1.5, -6.0, 3.1, -14, 22), (-2.2, -5.2, 2.4, -20, -38),
         (2.2, -5.2, 2.4, -20, 38))


def build():
    m = spider_rig.build(RIG, "spider_queen", 256, 128)
    hp = spider_rig.HEAD_PIVOT
    # ein goldener Reif um den Kopf, darauf die Dornen
    m.cube("head", (-2.5, 13.8 - hp[1], -7.5 - hp[2]), (5.0, 0.7, 2.7), "crown_band")
    for k, (x, z, h, rx, rz) in enumerate(CROWN):
        m.bone(f"crown_{k}", "head", pivot=(x - hp[0], 14.0 - hp[1], z - hp[2]), rotation=(rx, 0, rz))
        m.cube(f"crown_{k}", (-0.5, -h, -0.5), (1.0, h + 0.4, 1.0), "crown")
    return m


def _crown(ctx: Ctx):
    """Die Krone: bleiche Dornen, unten mit Gold gefasst, die Spitzen aus Gold."""
    r = rel_y(ctx)
    lit = rig_paint.LIT[ctx.face]
    if r < 0.2:
        col = pick(ctx.pal["gold"], 0.85 + lit)
        ctx.glow = mix((0, 0, 0, 255), col, 0.35)
        return col
    if r > 0.86:
        return pick(ctx.pal["gold"], 0.6 + lit)
    return pick(ctx.pal["bone"], 0.78 - r * 0.3 + lit)


def _crown_band(ctx: Ctx):
    v = 0.62 + rig_paint.LIT[ctx.face] + (0.18 if ctx.t == 0 else 0.0)
    if ctx.face == "front" and abs(ctx.s - (ctx.w - 1) / 2) < 1.0 and ctx.t >= 1:
        return pick(ctx.pal["red"], 0.85)                                         # ein Rubin vorn
    return pick(ctx.pal["gold"], v)


def materials(variant: str) -> dict:
    mats = rig_paint.materials(STYLE)
    mats["crown"] = _crown
    mats["crown_band"] = _crown_band
    return mats
