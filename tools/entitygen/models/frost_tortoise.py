"""
Frostpanzer (3.2.11, Eis): eine gewaltige Schildkröte der Gletscher. Ihr hoher Panzer aus graublauen, bereiften Platten trägt einen
Wald aus Eisstacheln, die von innen schwach leuchten; der Rand ist mit Schnee verkrustet. Kopf und Beine sind schuppig und dunkel
schiefergrau, der Kopf hat einen hakigen Schnabel und kleine, eisblaue Augen. Bei Gefahr zieht sie Kopf und Beine ein.

Knochen-Namen werden in FrostTortoiseModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, Voronoi3D, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "frost_tortoise": {
        "shell": ramp("#141c2a", "#8ea4bc", steps=8, hue_shift=0.0),
        "scale": ramp("#10141c", "#6a7a8a", steps=7, hue_shift=0.0),
        "snow": ramp("#9ab0c4", "#ffffff", steps=5, hue_shift=0.0),
        "ice": ramp("#2a6aa8", "#f0ffff", steps=7, hue_shift=0.0),
        "beak": ramp("#1a1a1e", "#7a7468", steps=5, hue_shift=0.0),
        "eye": ramp("#2a8aff", "#eaffff", steps=5, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.2}
_SCUTES = Voronoi3D(5.5, 111)


def build() -> Model:
    m = Model("frost_tortoise", 128, 128)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 16.0, 0))
    m.cube("body", (-6.0, -2.0, -7.0), (12.0, 4.0, 14.0), "scales", tag="belly")
    m.bone("shell", "body", pivot=(0, -1.5, 0))
    m.cube("shell", (-8.0, -1.0, -9.0), (16.0, 1.8, 18.0), "shell", tag="rim")
    m.cube("shell", (-7.5, -5.0, -8.5), (15.0, 4.2, 17.0), "shell", tag="low")
    m.cube("shell", (-6.2, -8.0, -7.2), (12.4, 3.2, 14.4), "shell", tag="mid")
    m.cube("shell", (-4.2, -9.8, -5.0), (8.4, 2.0, 10.0), "shell", tag="top")
    # der Wald aus Eisstacheln
    for k, (x, z, y, h, rx, rz) in enumerate(((0.0, -1.0, -9.6, 7.0, -6, 0), (-3.0, 2.6, -9.0, 5.4, 10, -14), (3.2, 2.2, -9.0, 5.8, 8, 16),
                                             (-2.6, -4.4, -8.8, 4.8, -16, -12), (2.8, -4.8, -8.6, 4.4, -18, 14),
                                             (-5.8, -0.6, -6.2, 4.2, 0, -40), (6.0, 0.4, -6.2, 4.0, 0, 42),
                                             (0.4, 5.6, -8.4, 4.6, 26, 4), (-5.2, 5.4, -5.4, 3.4, 30, -32),
                                             (5.4, -5.6, -5.6, 3.2, -30, 34))):
        m.bone(f"spike_{k}", "shell", pivot=(x, y, z), rotation=(rx, 0, rz))
        m.cube(f"spike_{k}", (-1.0, -h, -1.0), (2.0, h, 2.0), "ice")
    m.bone("head", "body", pivot=(0, -0.2, -7.4))
    m.cube("head", (-2.0, -2.0, -4.2), (4.0, 3.8, 4.6), "scales", tag="neck")
    m.cube("head", (-2.8, -3.6, -8.6), (5.6, 4.8, 5.0), "head")
    m.cube("head", (-1.6, -1.6, -10.0), (3.2, 2.8, 1.6), "beak")
    for side, sx in (("right", -1), ("left", 1)):
        for end, z in (("front", -5.0), ("back", 5.2)):
            leg = f"{side}_{end}_leg"
            m.bone(leg, "body", pivot=(5.0 * sx, 1.0, z), rotation=(0, 0, 10 * sx))
            m.cube(leg, (-2.1, 0, -2.1), (4.2, 6.6, 4.2), "scales", tag="leg")
            m.cube(leg, (-2.5, 5.4, -2.8), (5.0, 1.6, 5.2), "beak", tag="foot")
    m.bone("tail", "body", pivot=(0, 0.5, 7.0), rotation=(30, 0, 0))
    m.cube("tail", (-1.0, -0.8, 0), (2.0, 1.8, 3.5), "scales")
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


def _shell(ctx: Ctx):
    """Panzer: große Platten (Schilde) mit dunklen Fugen und Wachstumsringen; oben Raureif, am Rand Schneekrusten."""
    tag = ctx.cube.tag
    x, y, z = ctx.world
    val, edge = _SCUTES(x, y * 0.6, z)
    if ctx.face == "bottom":
        return pick(ctx.pal["scale"], 0.25)
    if edge < 0.08:
        return pick(ctx.pal["shell"], 0.12)                                       # Fuge zwischen den Schilden
    v = 0.45 + (val - 0.5) * 0.18 + _LIT[ctx.face] + _n(ctx, 0.8, 112) * 0.08
    if 0.2 < edge < 0.26 or 0.4 < edge < 0.45:
        v -= 0.12                                                                 # Wachstumsringe
    col = pick(ctx.pal["shell"], v)
    if tag == "rim" and ctx.face != "top" and rel_y(ctx) > 0.3:
        if _n(ctx, 0.7, 113) > -0.05:
            return pick(ctx.pal["snow"], 0.55 + _n(ctx, 1.5, 114) * 0.4)         # Schneekruste
    if ctx.face == "top" and _n(ctx, 0.5, 115) > 0.0:
        return mix(col, pick(ctx.pal["snow"], 0.8), 0.45)                         # Raureif
    if tag in ("low", "rim") and ctx.face in ("west", "east", "front", "back") and hash01(ctx.u // 2, ctx.v // 2, "icicle") > 0.9:
        return pick(ctx.pal["ice"], 0.7)
    return col


def _scales(ctx: Ctx):
    """Haut: schuppig, dunkles Schiefergrau mit hellen Schuppenrändern."""
    s, t = ctx.s, ctx.t
    row = t // 2
    v = 0.42 + _LIT[ctx.face] + _n(ctx, 0.9, 116) * 0.1 - rel_y(ctx) * 0.08
    if (s + (row % 2) * 2) % 4 == 0 or t % 2 == 1 and (s + (row % 2) * 2) % 4 == 1:
        v += 0.14
    return pick(ctx.pal["scale"], v)


def _head(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face in ("west", "east") and t in (2, 3) and 1 <= s <= 2:
        return _glow(ctx, pick(ctx.pal["eye"], 0.9 if t == 2 else 0.7))           # Augen seitlich
    if face == "front" and t in (2, 3) and (s in (0, 1) or s in (w - 2, w - 1)):
        return _glow(ctx, pick(ctx.pal["eye"], 0.85))
    if face == "top" and _n(ctx, 0.9, 117) > 0.15:
        return pick(ctx.pal["snow"], 0.6)
    return _scales(ctx)


def _beak(ctx: Ctx):
    if ctx.cube.tag == "foot":
        if ctx.face == "front" and ctx.s % 3 == 1:
            return pick(ctx.pal["beak"], 0.8)                                     # Krallen
        return _scales(ctx)
    v = 0.4 + _LIT[ctx.face] + rel_y(ctx) * 0.2
    if ctx.face == "front" and ctx.t == ctx.h // 2:
        return pick(ctx.pal["beak"], 0.1)                                         # Schnabelspalt
    return pick(ctx.pal["beak"], v)


def _ice(ctx: Ctx):
    """Eisstachel: unten trüb blau, zur Spitze hin klar und leuchtend."""
    r = rel_y(ctx)
    v = 0.4 + (1.0 - r) * 0.5 + _LIT[ctx.face] + (0.1 if ctx.s == 0 else 0.0)
    col = pick(ctx.pal["ice"], v)
    if r < 0.4:
        return _glow(ctx, col, 0.6 - r)
    return col


def materials(variant: str) -> dict:
    return {"shell": _shell, "scales": _scales, "head": _head, "beak": _beak, "ice": _ice}
