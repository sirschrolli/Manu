"""
Netzweberin (3.3.4, Spinnennest): eine bleiche, langbeinige Spinne – der Panzer aschgrau mit einem violetten Hauch, die Beine lang und
dünn, an den Gelenken dunkel und geringelt. Ihr Hinterleib ist ein großer, seidenweißer Ballen, über den sich feine graue Fäden
schlingen, als hätte sie sich selbst eingesponnen; hinten die Spinnwarzen, aus denen stets ein Faden hängt. Acht Augen glimmen blass
violett, vorn zwei lange, gebogene Klauen.

Knochen-Namen wie bei der Eisspinne (body, head, <seite>_fang, abdomen, <seite>_<paar>_leg, <seite>_<paar>_shin), dazu der Faden
(thread) an den Spinnwarzen; NestSpiderModel (Java) animiert sie.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "web_weaver": {
        "chitin": ramp("#1c1a22", "#c8c4d2", steps=8, hue_shift=0.0),
        "silk": ramp("#8a8a90", "#fbfbf6", steps=7, hue_shift=0.0),
        "joint": ramp("#0c0a10", "#4a4652", steps=5, hue_shift=0.0),
        "eye": ramp("#3a1a5a", "#f0d8ff", steps=5, hue_shift=0.0),
        "fang": ramp("#08060a", "#5a5262", steps=5, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.22}
# die Beine: (Name, Ansatz z, Spreizung nach vorn in Grad) – lang und weit gespreizt
LEGS = (("front", -2.6, 44), ("mid_front", -0.9, 16), ("mid_back", 0.8, -14), ("back", 2.4, -42))


def build() -> Model:
    m = Model("web_weaver", 128, 128)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 16.6, 0))
    m.cube("body", (-3.2, -2.2, -3.8), (6.4, 4.4, 6.8), "carapace", tag="thorax")
    m.bone("head", "body", pivot=(0, -0.3, -3.8))
    m.cube("head", (-2.3, -2.0, -3.4), (4.6, 3.8, 3.6), "head")
    for side, sx in (("right", -1), ("left", 1)):
        fang = f"{side}_fang"
        m.bone(fang, "head", pivot=(1.0 * sx, 1.3, -3.2), rotation=(-30, 0, 8 * sx))
        m.cube(fang, (-0.6, 0, -0.6), (1.2, 2.6, 1.2), "fang")
        m.cube(fang, (-0.4, 2.2, -1.6), (0.8, 0.8, 1.4), "fang", tag="tip")
    # der Seidenballen: ein großer, weicher Hinterleib (vier Quader), hinten die Spinnwarzen und ein Faden
    m.bone("abdomen", "body", pivot=(0, -0.8, 2.9), rotation=(-16, 0, 0))
    m.cube("abdomen", (-5.4, -4.6, 0.4), (10.8, 8.6, 11.4), "silk", tag="abdomen")
    m.cube("abdomen", (-4.4, -5.8, 1.4), (8.8, 1.4, 9.2), "silk", tag="abdomen")
    m.cube("abdomen", (-4.4, -3.4, 11.6), (8.8, 6.2, 1.4), "silk", tag="abdomen")
    m.cube("abdomen", (-6.2, -3.4, 2.0), (0.9, 6.0, 8.0), "silk", tag="abdomen")
    m.cube("abdomen", (5.3, -3.4, 2.0), (0.9, 6.0, 8.0), "silk", tag="abdomen")
    m.cube("abdomen", (-1.2, -0.2, 12.8), (2.4, 1.8, 1.0), "fang", tag="spinneret")
    m.bone("thread", "abdomen", pivot=(0, 1.0, 13.4))
    m.cube("thread", (-0.25, 0, -0.25), (0.5, 9.0, 0.5), "silk", tag="thread")
    for side, sx in (("right", -1), ("left", 1)):
        for name, z, spread in LEGS:
            leg = f"{side}_{name}_leg"
            m.bone(leg, "body", pivot=(2.9 * sx, 0.6, z), rotation=(0, spread * sx, -42 * sx))
            m.cube(leg, (0 if sx > 0 else -9.5, -0.55, -0.55), (9.5, 1.1, 1.1), "leg", tag="upper")
            low = f"{side}_{name}_shin"
            m.bone(low, leg, pivot=(9.5 * sx, 0, 0), rotation=(0, 0, 112 * sx))
            m.cube(low, (0 if sx > 0 else -12.0, -0.45, -0.45), (12.0, 0.9, 0.9), "leg", tag="lower")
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


def _carapace(ctx: Ctx):
    """Vorderleib: aschgrau mit violettem Hauch, oben zwei helle Streifen, unten dunkel."""
    if ctx.face == "bottom":
        return pick(ctx.pal["joint"], 0.45 + _n(ctx, 0.8, 411) * 0.15)
    v = 0.66 - rel_y(ctx) * 0.4 + _LIT[ctx.face] + _n(ctx, 0.6, 412) * 0.1
    if ctx.face == "top" and 0.9 < abs(ctx.world[0]) < 1.7:
        v += 0.18
    if hash01(ctx.u, ctx.v, "pit") > 0.92:
        v -= 0.15
    return pick(ctx.pal["chitin"], v)


def _head(ctx: Ctx):
    """Kopf: acht blass violett glimmende Augen in zwei Reihen, darunter das dunkle Gesicht."""
    face, s, t, w = ctx.face, ctx.s, ctx.t, ctx.w
    if face == "front":
        cx = (w - 1) / 2
        eyes = ((cx - 1.0, 2.2, 0.9), (cx + 1.0, 2.2, 0.9), (cx - 2.9, 1.3, 0.6), (cx + 2.9, 1.3, 0.6),
                (cx - 3.3, 3.2, 0.5), (cx + 3.3, 3.2, 0.5), (cx - 1.1, 0.4, 0.45), (cx + 1.1, 0.4, 0.45))
        for ex, ey, rr in eyes:
            d = ((s - ex) ** 2 + (t - ey) ** 2) ** 0.5
            if d <= rr + 0.12:
                return _glow(ctx, pick(ctx.pal["eye"], 0.96 - d * 0.25))
        if t >= 4:
            return pick(ctx.pal["joint"], 0.4 + (t - 4) * 0.03)
    return _carapace(ctx)


def _silk(ctx: Ctx):
    """Der Seidenballen: weiß und weich, darüber geschlungene graue Fäden (zwei Lagen), unten etwas grauer; der Faden fast weiß."""
    if ctx.cube.tag == "thread":
        return pick(ctx.pal["silk"], 0.92 if ctx.t % 3 else 0.78)
    face = ctx.face
    x, y, z = ctx.world
    v = 0.86 - rel_y(ctx) * 0.28 + _LIT[face] * 0.7 + _n(ctx, 0.45, 413) * 0.1
    col = pick(ctx.pal["silk"], v)
    # Fäden: Wellen in zwei Richtungen, wo sie nahe null sind
    a = abs(_n(ctx, 0.32, 414))
    b = abs(((x * 0.7 + y * 0.35 + z * 0.55) % 3.2) - 1.6)
    if a < 0.025 or b < 0.12:
        return mix(col, pick(ctx.pal["silk"], 0.3), 0.55)
    if hash01(ctx.u, ctx.v, "fluff") > 0.9:
        return pick(ctx.pal["silk"], 0.99)
    return col


def _fang(ctx: Ctx):
    if ctx.cube.tag in ("tip", "spinneret"):
        return pick(ctx.pal["fang"], 0.75 + _LIT[ctx.face])
    return pick(ctx.pal["fang"], 0.35 + rel_y(ctx) * 0.3 + _LIT[ctx.face])


def _leg(ctx: Ctx):
    """Beine: aschgrau, geringelt, mit dunklen Gelenken und dunklen Spitzen."""
    lx = abs(ctx.local[0])
    tag = ctx.cube.tag
    size = ctx.cube.size[0]
    if lx < 0.8 or (tag == "upper" and lx > size - 0.7):
        return pick(ctx.pal["joint"], 0.45 + _LIT[ctx.face])
    if tag == "lower" and lx > size - 2.4:
        return pick(ctx.pal["joint"], 0.25 + (lx - size + 2.4) * 0.06)
    v = 0.6 + _LIT[ctx.face] - (0.2 if ctx.face == "bottom" else 0.0) + _n(ctx, 1.1, 415) * 0.08
    if int(lx * 1.2) % 4 == 0:
        v -= 0.2                                                                   # Ringel
    if hash01(ctx.u, ctx.v, "hair") > 0.9:
        v += 0.15
    return pick(ctx.pal["chitin"], v)


def materials(variant: str) -> dict:
    return {"carapace": _carapace, "head": _head, "silk": _silk, "fang": _fang, "leg": _leg}
