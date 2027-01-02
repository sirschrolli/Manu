"""
Schreitpilz (3.3.5, Pilzhöhle): ein mannshoher Pilz, der sich aus dem Myzel gerissen hat und auf zwei Wurzelbeinen umherstapft. Der
Stiel ist bleich und faserig, unten zu einer Knolle verdickt, oben hängt ein zerrissener Ring (die Manschette); darüber glimmen zwei
grüne Augen im Schatten der Lamellen. Die Arme sind Wurzelstränge mit krallenartigen Fasern, die Füße knollige Wurzelballen. Der Hut
ist ein großer, gewölbter, roter Schirm mit weißen Tupfen, unten dicht mit hellen, schwach leuchtenden Lamellen besetzt.

Knochen-Namen (body, head, cap, <seite>_arm, <seite>_hand, <seite>_leg) werden in ShroomWalkerModel (Java) animiert.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "shroom_walker": {
        "stem": ramp("#7a6c58", "#fffaf0", steps=8, hue_shift=0.0),
        "root": ramp("#3a2818", "#c0a07a", steps=7, hue_shift=0.0),
        "cap": ramp("#5a0a06", "#ff7058", steps=8, hue_shift=0.0),
        "flake": ramp("#d8d0c4", "#ffffff", steps=4, hue_shift=0.0),
        "gill": ramp("#8a7a6a", "#fff4e6", steps=6, hue_shift=0.0),
        "eye": ramp("#0a5a2a", "#d0ffc0", steps=6, hue_shift=0.0),
        "shade": ramp("#1e140c", "#5e4c3a", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.18}


def build() -> Model:
    m = Model("shroom_walker", 128, 64)
    m.tex_res = 2

    m.bone("body", pivot=(0, 12.0, 0))
    m.cube("body", (-3.4, -5.6, -2.8), (6.8, 5.6, 5.6), "stem", tag="bulb")         # die Knolle
    m.cube("body", (-2.6, -12.0, -2.0), (5.2, 6.6, 4.0), "stem", tag="torso")
    m.cube("body", (-3.6, -12.0, -3.0), (7.2, 2.0, 6.0), "ring", tag="ring")        # die Manschette
    # der Kopf: ein Stück Stiel mit den Augen, darüber der gewölbte Hut
    m.bone("head", "body", pivot=(0, -12.0, 0))
    m.cube("head", (-2.4, -3.0, -2.0), (4.8, 3.0, 4.0), "face")
    m.bone("cap", "head", pivot=(0, -3.0, 0))
    m.cube("cap", (-7.5, -2.0, -7.5), (15.0, 2.0, 15.0), "cap_low")
    m.cube("cap", (-6.5, -4.4, -6.5), (13.0, 2.4, 13.0), "cap")
    m.cube("cap", (-5.0, -6.2, -5.0), (10.0, 1.8, 10.0), "cap")
    m.cube("cap", (-2.8, -7.2, -2.8), (5.6, 1.0, 5.6), "cap")
    # Wurzelarme mit Krallenfasern
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(3.4 * sx, -10.6, 0), rotation=(0, 0, -8 * sx))
        m.cube(arm, (-1.0, -0.8, -1.0), (2.0, 7.6, 2.0), "root", tag="arm")
        hand = f"{side}_hand"
        m.bone(hand, arm, pivot=(0, 6.6, 0), rotation=(-10, 0, 0))
        m.cube(hand, (-0.8, 0, -0.8), (1.6, 4.2, 1.6), "root", tag="arm")
        for i, (fx, fz) in enumerate(((-0.6, -0.6), (0.5, -0.5), (-0.1, 0.5))):
            m.cube(hand, (fx - 0.3, 4.0, fz - 0.3), (0.6, 2.6 - i * 0.4, 0.6), "root", tag="claw")
    # Wurzelbeine mit knolligen Füßen
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "root", pivot=(1.9 * sx, 12.0, 0))
        m.cube(leg, (-1.4, 0, -1.4), (2.8, 9.8, 2.8), "root", tag="leg")
        m.cube(leg, (-2.0, 9.6, -2.8), (4.0, 2.4, 4.6), "root", tag="foot")
        m.cube(leg, (-1.8, 10.8, -4.0), (1.0, 1.2, 1.4), "root", tag="toe")
        m.cube(leg, (0.8, 10.8, -3.8), (1.0, 1.2, 1.2), "root", tag="toe")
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


def _stem_col(ctx: Ctx, base: float):
    """Bleicher, faseriger Stiel: feine Längsfasern, unten ein Hauch Braun."""
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["stem"], base - 0.12 + _n(ctx, 1.0, 511) * 0.06)
    fibre = (hash01(ctx.u, "fibre") - 0.5) * 0.1
    v = base + _LIT[ctx.face] + fibre + _n(ctx, 0.5, 512) * 0.06
    col = pick(ctx.pal["stem"], v)
    dirt = _n(ctx, 0.7, 513) + (ctx.world[1] - 6.0) * 0.04
    if dirt > 0.18:
        col = mix(col, pick(ctx.pal["root"], 0.65), min(0.45, (dirt - 0.18) * 2.0))
    return col


def _stem(ctx: Ctx):
    return _stem_col(ctx, 0.78)


def _ring(ctx: Ctx):
    """Die Manschette: ein herabhängender, zerrissener Hautring – unten ausgefranst."""
    if ctx.face == "top":
        return pick(ctx.pal["stem"], 0.62)
    if ctx.face == "bottom":
        return pick(ctx.pal["stem"], 0.45)
    r = rel_y(ctx)
    if r > 0.5 and hash01(ctx.u, "tear") > 0.6:
        return None                                                                 # Risse im Saum
    v = 0.86 + _LIT[ctx.face] - r * 0.2 + (hash01(ctx.u, "fold") - 0.5) * 0.1
    return pick(ctx.pal["stem"], v)


def _face(ctx: Ctx):
    """Das Stück Stiel unter dem Hut: im Schatten, zwei grün glimmende Augen."""
    if ctx.face != "front":
        return mix(_stem_col(ctx, 0.62), pick(ctx.pal["shade"], 0.6), 0.35)
    s, t, w = ctx.s, ctx.t, ctx.w
    cx = (w - 1) / 2
    for ex in (cx - 2.0, cx + 2.0):
        d = math.hypot(s - ex, (t - 2.6) * 1.2)
        if d <= 1.0:
            return _glow(ctx, pick(ctx.pal["eye"], 0.98 if d < 0.5 else 0.72))
        if d <= 1.55:
            return pick(ctx.pal["shade"], 0.2)
    # der Schatten unter dem Hut: oben dunkler
    return mix(_stem_col(ctx, 0.66), pick(ctx.pal["shade"], 0.55), max(0.0, 0.7 - t * 0.1))


def _spot(ctx: Ctx) -> float | None:
    """Weiße Tupfen: runde Flecken, je Zelle von 2,4 Einheiten höchstens einer (Abstand zur Mitte oder None)."""
    x, y, z = ctx.world
    k = 1.0 / 2.6
    cell = (math.floor(x * k), math.floor(y * k), math.floor(z * k))
    if hash01(*cell, 17) < 0.42:
        return None
    cxw = (cell[0] + 0.35 + hash01(*cell, 18) * 0.3) / k
    cyw = (cell[1] + 0.35 + hash01(*cell, 19) * 0.3) / k
    czw = (cell[2] + 0.35 + hash01(*cell, 20) * 0.3) / k
    r = 0.75 + hash01(*cell, 21) * 0.5
    d = math.dist((x, y, z), (cxw, cyw, czw)) / r
    return d if d <= 1.0 else None


def _cap_paint(ctx: Ctx, base: float):
    """Roter, glänzender Hut mit weißen, runden Tupfen; oben ein Lichtschimmer."""
    if ctx.face != "bottom":
        d = _spot(ctx)
        if d is not None:
            return pick(ctx.pal["flake"], 0.95 - d * 0.5)
    x, _, z = ctx.world
    sheen = 0.08 if ctx.face == "top" and -3.0 < x < 1.0 and -3.0 < z < 0.5 else 0.0
    v = base + _LIT[ctx.face] + sheen + _n(ctx, 0.45, 514) * 0.08 + (hash01(ctx.u, ctx.v) - 0.5) * 0.04
    return pick(ctx.pal["cap"], v)


def _cap_low(ctx: Ctx):
    if ctx.face == "bottom":
        # Lamellen: strahlenförmig, hell, schwach leuchtend; innen der Ansatz des Stiels
        lx, _, lz = ctx.local
        a = math.atan2(lz, lx)
        r = math.hypot(lx, lz)
        if r < 2.4:
            return pick(ctx.pal["stem"], 0.5)
        stripe = math.sin(a * 18.0) > 0.25
        col = pick(ctx.pal["gill"], (0.78 if stripe else 0.36) - (7.5 - min(r, 7.5)) * 0.02)
        return _glow(ctx, col, 0.22) if stripe else col
    if ctx.face == "top":
        return _cap_paint(ctx, 0.56)
    if ctx.t >= ctx.h - 1:
        return pick(ctx.pal["cap"], 0.5)                                             # die Kante des Randes
    return _cap_paint(ctx, 0.5)


def _cap(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["cap"], 0.25)
    return _cap_paint(ctx, 0.66 if ctx.face == "top" else 0.6)


def _root(ctx: Ctx):
    """Wurzeln: braun, gedreht, mit dunklen Furchen; die Krallen an den Spitzen dunkler."""
    tag = ctx.cube.tag
    if tag == "claw":
        return pick(ctx.pal["root"], 0.5 - rel_y(ctx) * 0.35 + _LIT[ctx.face])
    x, y, z = ctx.world
    twist = math.sin(y * 1.2 + (x + z) * 1.1)
    v = 0.55 + _LIT[ctx.face] + (0.06 if twist > 0.55 else -0.08 if twist < -0.75 else 0.0) + _n(ctx, 0.8, 515) * 0.08
    if tag in ("foot", "toe"):
        v -= 0.08
        if ctx.face == "bottom":
            return pick(ctx.pal["root"], 0.15)
    if hash01(ctx.u, ctx.v, "fibre") > 0.95:
        v += 0.18
    return pick(ctx.pal["root"], v)


def materials(variant: str) -> dict:
    return {"stem": _stem, "ring": _ring, "face": _face, "cap_low": _cap_low, "cap": _cap, "root": _root}
