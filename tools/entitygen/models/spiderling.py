"""
Spinnling (3.3.4, Spinnennest): eine junge Spinne, kaum größer als eine Katze – bleich wie die Seide, aus der sie geschlüpft ist, die
Haut noch dünn, der Vorderleib cremefarben mit einem dunklen Mittelstreif, der runde Hinterleib mit dunklen Winkeln und feinen,
hellen Härchen. Acht dünne Beine mit dunklen Gelenken; vorn zwei kleine Klauen und acht winzige rote Augen, die im Dunkeln glimmen.

Knochen-Namen wie bei der Eisspinne (body, head, <seite>_fang, abdomen, <seite>_<paar>_leg, <seite>_<paar>_shin), dazu die Spinnwarzen;
NestSpiderModel (Java) animiert sie.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "spiderling": {
        "chitin": ramp("#5a4a36", "#f4ead2", steps=8, hue_shift=0.0),
        "mark": ramp("#1e140c", "#6a4a2e", steps=5, hue_shift=0.0),
        "joint": ramp("#2a1e14", "#7a6248", steps=5, hue_shift=0.0),
        "eye": ramp("#5a0204", "#ff5a3a", steps=5, hue_shift=0.0),
        "fang": ramp("#0c0806", "#5a4030", steps=5, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.22}
# die Beine: (Name, Ansatz z, Spreizung nach vorn in Grad)
LEGS = (("front", -1.5, 38), ("mid_front", -0.5, 14), ("mid_back", 0.5, -12), ("back", 1.4, -38))


def build() -> Model:
    m = Model("spiderling", 64, 64)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 20.4, 0))
    m.cube("body", (-2.0, -1.5, -2.3), (4.0, 3.0, 4.4), "carapace", tag="thorax")
    m.bone("head", "body", pivot=(0, -0.2, -2.3))
    m.cube("head", (-1.6, -1.5, -2.5), (3.2, 2.7, 2.6), "head")
    for side, sx in (("right", -1), ("left", 1)):
        fang = f"{side}_fang"
        m.bone(fang, "head", pivot=(0.7 * sx, 0.9, -2.3), rotation=(-24, 0, 6 * sx))
        m.cube(fang, (-0.4, 0, -0.4), (0.8, 1.5, 0.8), "fang")
    # der Hinterleib: rund und weich (drei Quader), hinten die Spinnwarzen
    m.bone("abdomen", "body", pivot=(0, -0.4, 1.9), rotation=(-18, 0, 0))
    m.cube("abdomen", (-2.9, -2.6, 0.2), (5.8, 4.8, 6.0), "abdomen", tag="abdomen")
    m.cube("abdomen", (-2.2, -3.3, 0.9), (4.4, 0.8, 4.6), "abdomen", tag="abdomen")
    m.cube("abdomen", (-2.2, -2.0, 6.1), (4.4, 3.4, 0.8), "abdomen", tag="abdomen")
    m.cube("abdomen", (-0.6, -0.2, 6.8), (1.2, 1.0, 0.7), "fang", tag="spinneret")
    for side, sx in (("right", -1), ("left", 1)):
        for name, z, spread in LEGS:
            leg = f"{side}_{name}_leg"
            m.bone(leg, "body", pivot=(1.8 * sx, 0.4, z), rotation=(0, spread * sx, -40 * sx))
            m.cube(leg, (0 if sx > 0 else -4.3, -0.35, -0.35), (4.3, 0.7, 0.7), "leg", tag="upper")
            low = f"{side}_{name}_shin"
            m.bone(low, leg, pivot=(4.3 * sx, 0, 0), rotation=(0, 0, 112 * sx))
            m.cube(low, (0 if sx > 0 else -5.7, -0.3, -0.3), (5.7, 0.6, 0.6), "leg", tag="lower")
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
    """Vorderleib: bleich, oben ein dunkler Mittelstreif, unten dunkler."""
    if ctx.face == "bottom":
        return pick(ctx.pal["joint"], 0.45 + _n(ctx, 0.8, 401) * 0.15)
    v = 0.74 - rel_y(ctx) * 0.35 + _LIT[ctx.face] + _n(ctx, 0.7, 402) * 0.08
    if ctx.face == "top" and abs(ctx.world[0]) < 0.6:
        return pick(ctx.pal["mark"], 0.45 + _n(ctx, 1.2, 403) * 0.2)
    if hash01(ctx.u, ctx.v, "hair") > 0.9:
        v += 0.12
    return pick(ctx.pal["chitin"], v)


def _head(ctx: Ctx):
    """Kopf: acht winzige rote Augen oben auf der Stirn (zwei große in der Mitte), darunter das bleiche Gesicht."""
    face, s, t, w = ctx.face, ctx.s, ctx.t, ctx.w
    if face == "front":
        cx = (w - 1) / 2
        eyes = ((cx - 0.8, 1.6, 0.75), (cx + 0.8, 1.6, 0.75), (cx - 2.2, 0.9, 0.45), (cx + 2.2, 0.9, 0.45),
                (cx - 2.5, 2.4, 0.4), (cx + 2.5, 2.4, 0.4), (cx - 0.9, 0.2, 0.35), (cx + 0.9, 0.2, 0.35))
        for ex, ey, rr in eyes:
            d = ((s - ex) ** 2 + (t - ey) ** 2) ** 0.5
            if d <= rr + 0.15:
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 - d * 0.3))
    return _carapace(ctx)


def _abdomen(ctx: Ctx):
    """Hinterleib: bleich mit dunklen Winkeln längs der Mitte, an den Seiten Tupfen, überall feine helle Härchen."""
    face = ctx.face
    if ctx.cube.tag == "spinneret":
        return pick(ctx.pal["fang"], 0.6 + _LIT[face])
    if face == "bottom":
        return pick(ctx.pal["joint"], 0.5 + _n(ctx, 0.8, 404) * 0.15)
    x, y, z = ctx.world
    v = 0.78 - rel_y(ctx) * 0.3 + _LIT[face] + _n(ctx, 0.5, 405) * 0.08
    col = pick(ctx.pal["chitin"], v)
    if face in ("top", "back"):
        # Winkel: ein V, das nach vorn zeigt, alle 1,6 Pixel
        chevron = (z * 1.0 - abs(x) * 0.9) % 1.6
        if abs(x) < 2.0 and chevron < 0.45:
            return pick(ctx.pal["mark"], 0.35 + _n(ctx, 1.1, 406) * 0.2)
    if face in ("west", "east") and hash01(ctx.u // 2, ctx.v // 2, "dot") > 0.82:
        return mix(col, pick(ctx.pal["mark"], 0.5), 0.6)
    if hash01(ctx.u, ctx.v, "hair") > 0.88:
        return mix(col, pick(ctx.pal["chitin"], 0.98), 0.7)
    return col


def _fang(ctx: Ctx):
    return pick(ctx.pal["fang"], 0.45 + rel_y(ctx) * 0.3 + _LIT[ctx.face])


def _leg(ctx: Ctx):
    """Beine: bleich, mit dunklen Gelenken und dunklen Spitzen, hier und da ein Härchen."""
    lx = abs(ctx.local[0])
    tag = ctx.cube.tag
    size = ctx.cube.size[0]
    if lx < 0.6 or (tag == "upper" and lx > size - 0.5):
        return pick(ctx.pal["joint"], 0.4 + _LIT[ctx.face])
    if tag == "lower" and lx > size - 1.4:
        return pick(ctx.pal["joint"], 0.2 + (lx - size + 1.4) * 0.1)
    v = 0.68 + _LIT[ctx.face] - (0.2 if ctx.face == "bottom" else 0.0) + _n(ctx, 1.2, 407) * 0.08
    if hash01(ctx.u, ctx.v, "hair") > 0.9:
        v += 0.15
    return pick(ctx.pal["chitin"], v)


def materials(variant: str) -> dict:
    return {"carapace": _carapace, "head": _head, "abdomen": _abdomen, "fang": _fang, "leg": _leg}
