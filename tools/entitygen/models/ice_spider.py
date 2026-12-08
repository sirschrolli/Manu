"""
Eisspinne (3.2.11, Eis): eine große Spinne der Eishöhlen, weiß und eisblau gepanzert. Auf ihrem schweren Hinterleib wachsen
Eiskristalle, über den Panzer ziehen sich Frostfarne. Acht lange, gegliederte Beine, an den Gelenken dunkelblau; vorn zwei
gebogene Giftklauen und acht Augen, die kalt blau leuchten.

Knochen-Namen werden in IceSpiderModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "ice_spider": {
        # Panzer in zwei Stufen, damit die Mitte eisblau bleibt (nicht grau)
        "chitin": ramp("#101c34", "#4a78b0", steps=4, hue_shift=0.0) + ramp("#6a98c8", "#f2f9ff", steps=5, hue_shift=0.0),
        "joint": ramp("#0a1428", "#3a5a8a", steps=5, hue_shift=0.0),
        "frost": ramp("#7ab4e0", "#ffffff", steps=5, hue_shift=0.0),
        "crystal": ramp("#2a6aa8", "#f0ffff", steps=7, hue_shift=0.0),
        "eye": ramp("#2a7aff", "#e8ffff", steps=5, hue_shift=0.0),
        "fang": ramp("#1a2030", "#a8c0d8", steps=5, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.2}
# die Beine: (Name, Ansatz z, Spreizung nach vorn in Grad)
LEGS = (("front", -2.6, 38), ("mid_front", -0.9, 14), ("mid_back", 0.8, -12), ("back", 2.4, -38))


def build() -> Model:
    m = Model("ice_spider", 128, 128)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 17.0, 0))
    m.cube("body", (-3.5, -2.5, -4.0), (7.0, 5.0, 7.0), "carapace", tag="thorax")
    m.bone("head", "body", pivot=(0, -0.2, -4.0))
    m.cube("head", (-2.6, -2.2, -3.6), (5.2, 4.2, 3.8), "head")
    for side, sx in (("right", -1), ("left", 1)):
        fang = f"{side}_fang"
        m.bone(fang, "head", pivot=(1.1 * sx, 1.4, -3.3), rotation=(-24, 0, 6 * sx))
        m.cube(fang, (-0.7, 0, -0.7), (1.4, 2.4, 1.4), "fang")
        m.cube(fang, (-0.45, 2.0, -1.6), (0.9, 0.9, 1.4), "fang", tag="tip")
    # der Hinterleib: ein großer, rundlicher Ballen (drei Quader)
    m.bone("abdomen", "body", pivot=(0, -0.6, 3.0), rotation=(-14, 0, 0))
    m.cube("abdomen", (-5.0, -4.0, 0.5), (10.0, 7.5, 10.0), "carapace", tag="abdomen")
    m.cube("abdomen", (-4.0, -5.2, 1.5), (8.0, 1.4, 8.0), "carapace", tag="abdomen")
    m.cube("abdomen", (-4.0, -3.0, 10.2), (8.0, 5.6, 1.6), "carapace", tag="abdomen")
    # Eiskristalle auf dem Hinterleib
    for k, (x, z, h, rx, rz) in enumerate(((0.0, 4.0, 6.0, -20, 0), (-2.6, 6.5, 4.4, -28, -22), (2.6, 6.0, 4.8, -24, 20),
                                          (-1.2, 8.8, 3.4, -40, -10), (1.6, 2.0, 3.0, -8, 14))):
        m.bone(f"crystal_{k}", "abdomen", pivot=(x, -5.0, z), rotation=(rx, 0, rz))
        m.cube(f"crystal_{k}", (-0.9, -h, -0.9), (1.8, h, 1.8), "crystal")
    for side, sx in (("right", -1), ("left", 1)):
        for name, z, spread in LEGS:
            leg = f"{side}_{name}_leg"
            m.bone(leg, "body", pivot=(3.2 * sx, 0.6, z), rotation=(0, spread * sx, -40 * sx))
            m.cube(leg, (0 if sx > 0 else -8.5, -0.6, -0.6), (8.5, 1.2, 1.2), "leg", tag="upper")
            low = f"{side}_{name}_shin"
            m.bone(low, leg, pivot=(8.5 * sx, 0, 0), rotation=(0, 0, 112 * sx))
            m.cube(low, (0 if sx > 0 else -11.5, -0.45, -0.45), (11.5, 0.9, 0.9), "leg", tag="lower")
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


def _fern(ctx: Ctx) -> bool:
    """Frostfarne: verzweigte helle Linien (zwei Rausch-Lagen, wo sie fast null sind)."""
    return abs(_n(ctx, 0.42, 91)) < 0.022 or abs(_n(ctx, 0.9, 92)) < 0.016


def _carapace(ctx: Ctx):
    """Panzer: oben weiß bereift, zu den Flanken eisblau, unten dunkel; Plattenfugen und Frostfarne."""
    tag = ctx.cube.tag
    r = rel_y(ctx)
    v = 0.72 - r * 0.45 + _LIT[ctx.face] + _n(ctx, 0.6, 93) * 0.1
    if ctx.face == "bottom":
        return pick(ctx.pal["joint"], 0.45 + _n(ctx, 0.8, 94) * 0.2)
    # Plattenfugen: quer über den Hinterleib, längs über den Vorderleib
    lz = ctx.local[2]
    if tag == "abdomen" and ctx.face in ("top", "west", "east") and (lz % 2.75) < 0.35:
        return pick(ctx.pal["joint"], 0.5)
    col = pick(ctx.pal["chitin"], v)
    if ctx.face in ("top", "west", "east", "back") and _fern(ctx):
        return mix(col, pick(ctx.pal["frost"], 0.95), 0.8)
    if tag == "abdomen" and ctx.face == "top" and hash01(ctx.u // 2, ctx.v // 2, "rime") > 0.85:
        return pick(ctx.pal["frost"], 0.7)                                        # Raureif
    return col


def _head(ctx: Ctx):
    """Kopf: acht Augen (zwei große in der Mitte, kleine darum)."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        # acht Augen als Haufen oben auf der Stirn: zwei große vorn, sechs kleine darum (10 x 8 Texel)
        cx = (w - 1) / 2
        eyes = ((cx - 1.1, 2.6, 0.95), (cx + 1.1, 2.6, 0.95), (cx - 3.0, 1.4, 0.6), (cx + 3.0, 1.4, 0.6),
                (cx - 3.4, 3.4, 0.55), (cx + 3.4, 3.4, 0.55), (cx - 1.2, 0.5, 0.5), (cx + 1.2, 0.5, 0.5))
        for ex, ey, rr in eyes:
            d = ((s - ex) ** 2 + (t - ey) ** 2) ** 0.5
            if d <= rr + 0.1:
                return _glow(ctx, pick(ctx.pal["eye"], 0.97 - d * 0.25))
        if t >= 4:
            return pick(ctx.pal["joint"], 0.35 + (t - 4) * 0.03)                  # dunkles Gesicht unter den Augen
    return _carapace(ctx)


def _fang(ctx: Ctx):
    if ctx.cube.tag == "tip":
        return pick(ctx.pal["fang"], 0.85 + _LIT[ctx.face])
    return pick(ctx.pal["fang"], 0.4 + rel_y(ctx) * 0.3 + _LIT[ctx.face])


def _leg(ctx: Ctx):
    """Beine: weiß bereift mit dunkelblauen Gelenken und feinen Härchen."""
    lx = abs(ctx.local[0])
    tag = ctx.cube.tag
    size = ctx.cube.size[0]
    if lx < 0.8 or (tag == "upper" and lx > size - 0.6):
        return pick(ctx.pal["joint"], 0.45 + _LIT[ctx.face])                      # Gelenk
    if tag == "lower" and lx > size - 2.0:
        return pick(ctx.pal["joint"], 0.25 + (lx - size + 2.0) * 0.08)             # dunkle Spitze
    v = 0.62 + _LIT[ctx.face] - (0.2 if ctx.face == "bottom" else 0.0) + _n(ctx, 1.2, 95) * 0.1
    if hash01(ctx.u, ctx.v, "hair") > 0.9:
        v += 0.18
    return pick(ctx.pal["chitin"], v)


def _crystal(ctx: Ctx):
    r = rel_y(ctx)
    v = 0.85 - r * 0.45 + _LIT[ctx.face] + (0.1 if ctx.s == 0 else 0.0)
    col = pick(ctx.pal["crystal"], v)
    if r < 0.25:
        return _glow(ctx, col, 0.5)
    return col


def materials(variant: str) -> dict:
    return {"carapace": _carapace, "head": _head, "fang": _fang, "leg": _leg, "crystal": _crystal}
