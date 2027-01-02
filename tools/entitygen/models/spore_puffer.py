"""
Sporenbovist (3.3.5, Pilzhöhle): ein kniehoher, praller Bovist auf zwei Stummelbeinen – cremeweiß, nach unten ockergelb, über und
über mit winzigen, hellbraunen Stachelwarzen besetzt, oben ein dunkler, ausgefranster Schlot, um den sich der braune Sporenstaub legt.
Vorn ein mürrisches Gesicht: zwei gelbgrün glimmende Augen unter dicken, herabgezogenen Wülsten und ein kleines, rundes Maul. Um den
Fuß ein Kranz aus weißem Myzel.

Knochen-Namen (body, vent, right_leg, left_leg) werden in SporePufferModel (Java) animiert.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "spore_puffer": {
        "puff": ramp("#8a6e46", "#fffbf0", steps=9, hue_shift=0.0),
        "wart": ramp("#5a3c1c", "#d8b884", steps=5, hue_shift=0.0),
        "vent": ramp("#140c06", "#7a5a34", steps=5, hue_shift=0.0),
        "spore": ramp("#6a4a22", "#d2aa6a", steps=5, hue_shift=0.0),
        "mycel": ramp("#8a847a", "#fbf8f2", steps=5, hue_shift=0.0),
        "eye": ramp("#3a5a06", "#f4ffa8", steps=6, hue_shift=0.0),
        "mouth": ramp("#140a04", "#5a3c20", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.08, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.05, "bottom": -0.2}


def build() -> Model:
    m = Model("spore_puffer", 128, 64)
    m.tex_res = 2

    m.bone("body", pivot=(0, 21.0, 0))
    # der Ball: ein Kern und zwei Wülste über Kreuz, damit er rund wirkt
    m.cube("body", (-5.5, -11.0, -5.5), (11.0, 10.0, 11.0), "puff", tag="core")
    m.cube("body", (-6.5, -9.5, -4.0), (13.0, 7.0, 8.0), "puff", tag="side")
    m.cube("body", (-4.0, -9.5, -6.5), (8.0, 7.0, 13.0), "face", tag="face")
    m.cube("body", (-4.0, -12.0, -4.0), (8.0, 1.0, 8.0), "puff", tag="top")
    m.cube("body", (-4.5, -1.0, -4.5), (9.0, 1.0, 9.0), "base", tag="base")
    # der Schlot oben, aus dem die Sporen stäuben
    m.bone("vent", "body", pivot=(0, -12.0, 0))
    m.cube("vent", (-2.0, -1.0, -2.0), (4.0, 1.0, 4.0), "vent", tag="rim")
    m.cube("vent", (-1.2, -2.0, -1.2), (2.4, 1.0, 2.4), "vent", tag="tube")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(2.6 * sx, -0.4, 0))
        m.cube(leg, (-1.4, 0, -1.6), (2.8, 3.4, 3.2), "leg")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _glow(ctx: Ctx, col, k: float = 1.0):
    ctx.glow = col if k >= 1.0 else mix((0, 0, 0, 255), col, k)
    return col


def _height(ctx: Ctx) -> float:
    """0 oben am Ball (y = 9) .. 1 unten (y = 21)."""
    return min(1.0, max(0.0, (ctx.world[1] - 9.0) / 12.0))


def _puff_col(ctx: Ctx):
    """Bovisthaut: oben cremeweiß, nach unten ockergelb; winzige Stachelwarzen (heller Kopf, Schatten darunter); oben Sporenstaub."""
    if ctx.face == "bottom":
        return pick(ctx.pal["puff"], 0.3 + _n(ctx, 0.9, 501) * 0.1)
    h = _height(ctx)
    v = 0.9 - h * h * 0.45 + _LIT[ctx.face] + _n(ctx, 0.55, 502) * 0.07
    col = pick(ctx.pal["puff"], v)
    # Sporenstaub rings um den Schlot, fleckig
    if h < 0.28 and _n(ctx, 0.9, 503) + (0.28 - h) * 1.2 > 0.18:
        col = mix(col, pick(ctx.pal["spore"], 0.6 + _n(ctx, 1.4, 504) * 0.3), 0.45)
    # Stachelwarzen: in jeder Zelle von 4 x 4 Texeln vielleicht eine – Kopf hell, darunter ein dunkler Schatten
    cu, cv = ctx.u // 4, ctx.v // 4
    if hash01(cu, cv, "wart") > 0.45:
        wx = cu * 4 + int(hash01(cu, cv, "wx") * 3)
        wy = cv * 4 + int(hash01(cu, cv, "wy") * 3)
        if ctx.u == wx and ctx.v == wy:
            return pick(ctx.pal["wart"], 0.95 - h * 0.3)
        if ctx.u == wx and ctx.v == wy + 1:
            return mix(col, pick(ctx.pal["wart"], 0.35), 0.55)
    return col


def _puff(ctx: Ctx):
    return _puff_col(ctx)


def _face(ctx: Ctx):
    """Vorn das mürrische Gesicht: dicke, nach innen herabgezogene Wülste, zwei gelbgrün glimmende Augen, ein kleines Maul."""
    if ctx.face != "front":
        return _puff_col(ctx)
    s, t, w = ctx.s, ctx.t, ctx.w
    cx = (w - 1) / 2
    for ex in (cx - 3.6, cx + 3.6):
        d = math.hypot((s - ex) * 0.85, t - 5.4)
        if d <= 1.3:
            return _glow(ctx, pick(ctx.pal["eye"], 0.98 if d < 0.6 else 0.72))
        if d <= 1.9 and t >= 5:
            return pick(ctx.pal["mouth"], 0.4)                                    # die dunkle Augenhöhle
        if abs(s - ex) < 2.6:
            inner = abs(ex - cx) - abs(s - cx)
            brow = 3.0 + 0.5 * inner
            if abs(t - brow) < 0.75:
                return pick(ctx.pal["puff"], 0.55 if t < brow else 0.42)          # der Wulst
    dm = math.hypot((s - cx) * 0.95, (t - 10.2) * 1.1)
    if dm <= 1.25:
        return pick(ctx.pal["mouth"], 0.05 + dm * 0.2)                           # das Maul
    if dm <= 1.9 and t > 10.2:
        return pick(ctx.pal["puff"], 0.5)                                         # die Unterlippe
    return _puff_col(ctx)


def _base(ctx: Ctx):
    """Der Fuß: ein Kranz aus weißem Myzel mit Fäden."""
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["mycel"], 0.55 + _n(ctx, 1.0, 505) * 0.2)
    if hash01(ctx.u, "strand") > 0.55:
        return pick(ctx.pal["mycel"], 0.9 + _n(ctx, 1.5, 506) * 0.1)
    return pick(ctx.pal["mycel"], 0.6 + _n(ctx, 1.0, 507) * 0.15)


def _vent(ctx: Ctx):
    """Der Schlot: ein ausgefranster Kragen und darin das dunkle Loch."""
    tag = ctx.cube.tag
    if ctx.face == "top":
        lx, _, lz = ctx.local
        if tag == "tube" and math.hypot(lx, lz) < 0.75:
            return pick(ctx.pal["vent"], 0.02)
        return pick(ctx.pal["spore"], 0.45 + _n(ctx, 2.0, 508) * 0.3)
    if tag == "rim":
        return pick(ctx.pal["spore"], 0.55 + hash01(ctx.u, "fray") * 0.3)
    return pick(ctx.pal["vent"], 0.55 + _LIT[ctx.face] + (0.2 if hash01(ctx.u, ctx.v, "fray") > 0.6 else 0.0))


def _leg(ctx: Ctx):
    """Die Stummelbeine: ockergelb, unten dunkler, mit weißen Myzelfäden."""
    v = 0.5 + _LIT[ctx.face] - rel_y(ctx) * 0.18 + _n(ctx, 1.0, 509) * 0.06
    if ctx.face != "bottom" and hash01(ctx.u, "thread") > 0.8 and rel_y(ctx) > 0.4:
        return pick(ctx.pal["mycel"], 0.8)
    return pick(ctx.pal["puff"], v)


def materials(variant: str) -> dict:
    return {"puff": _puff, "face": _face, "base": _base, "vent": _vent, "leg": _leg}
