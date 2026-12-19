"""
Raureifwolf (3.2.11, Eis): ein großer Wolf der Eishallen, der im Rudel jagt. Das dichte Fell ist weiß mit eisblauen Schatten, an
den Flanken und um die Schnauze vom Raureif gesträubt; über den Nacken und den Rücken läuft ein Kamm aus Eiszapfen. Die Augen
leuchten eisblau, aus dem Maul ragen helle Fänge, der buschige Schwanz endet in einer gefrorenen Spitze.

Knochen-Namen werden in RimeWolfModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "rime_wolf": {
        # Fell: die Schatten kühl blau, die Lichter weiß (zwei Stufen statt Grau dazwischen)
        "fur": ramp("#2a4064", "#94b4d8", steps=4, hue_shift=0.0) + ramp("#bcd2ea", "#ffffff", steps=5, hue_shift=0.0),
        "dark": ramp("#0c1220", "#3a4a64", steps=5, hue_shift=0.0),
        "ice": ramp("#3a7ab8", "#f0ffff", steps=7, hue_shift=0.0),
        "eye": ramp("#2a8aff", "#eaffff", steps=5, hue_shift=0.0),
        "mouth": ramp("#1a0a14", "#6a3046", steps=4, hue_shift=0.0),
        "tooth": ramp("#9aa8b8", "#ffffff", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.18}


def build() -> Model:
    m = Model("rime_wolf", 128, 96)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 11.5, 0))
    m.cube("body", (-3.2, -3.4, -5.0), (6.4, 6.4, 12.0), "fur", tag="torso")
    m.cube("body", (-4.3, -4.6, -6.6), (8.6, 8.8, 6.0), "fur", tag="mane")       # die dichte Halskrause
    # der Kamm aus Eiszapfen über Nacken und Rücken
    for k, (z, h) in enumerate(((-5.6, 4.6), (-3.4, 5.2), (-1.0, 4.2), (1.4, 3.4), (3.6, 2.6), (5.6, 1.8))):
        m.bone(f"spike_{k}", "body", pivot=(0, -3.6 if k else -4.4, z), rotation=(-32, 0, 0))
        m.cube(f"spike_{k}", (-0.6, -h, -0.6), (1.2, h, 1.2), "icicle")
    m.bone("head", "body", pivot=(0, -1.6, -6.4))
    m.cube("head", (-3.3, -3.4, -5.0), (6.6, 6.0, 5.4), "head")
    m.cube("head", (-1.9, -0.6, -9.4), (3.8, 2.8, 4.6), "snout")
    m.cube("head", (-1.5, 1.3, -9.1), (0.6, 1.2, 0.6), "tooth", tag="fang")
    m.cube("head", (0.9, 1.3, -9.1), (0.6, 1.2, 0.6), "tooth", tag="fang")
    for side, sx in (("right", -1), ("left", 1)):
        # spitze Ohren: Grund und Spitze
        m.bone(f"{side}_ear", "head", pivot=(2.0 * sx, -3.2, -1.8), rotation=(-10, 0, 12 * sx))
        m.cube(f"{side}_ear", (-1.2, -2.2, -0.6), (2.4, 2.2, 1.2), "ear")
        m.cube(f"{side}_ear", (-0.6, -3.6, -0.4), (1.2, 1.4, 0.8), "ear", tag="tip")
    m.bone("jaw", "head", pivot=(0, 2.0, -4.6))
    m.cube("jaw", (-1.7, 0, -4.6), (3.4, 1.2, 4.6), "jaw")
    for side, sx in (("right", -1), ("left", 1)):
        for end, z in (("front", -3.6), ("back", 5.0)):
            leg = f"{side}_{end}_leg"
            m.bone(leg, "body", pivot=(2.2 * sx, 2.5, z))
            if end == "back":
                m.cube(leg, (-1.5, -1.0, -1.8), (3.0, 4.5, 3.6), "fur", tag="thigh")   # kräftiger Schenkel
            m.cube(leg, (-0.95, 0, -0.95), (1.9, 9.0, 1.9), "leg")
            m.cube(leg, (-1.2, 8.6, -1.9), (2.4, 1.4, 3.0), "paw")
    m.bone("tail", "body", pivot=(0, -2.0, 6.8), rotation=(48, 0, 0))
    m.cube("tail", (-1.4, 0, -1.4), (2.8, 6.0, 2.8), "fur", tag="tail")
    m.bone("tail_tip", "tail", pivot=(0, 5.8, 0), rotation=(14, 0, 0))
    m.cube("tail_tip", (-1.1, 0, -1.1), (2.2, 3.6, 2.2), "icicle", tag="tail_tip")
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


def _fur_col(ctx: Ctx, base: float):
    """Fell: weiß, zum Bauch und in den Schatten eisblau; Strähnen (längs gezogenes Rauschen) und Raureif-Glitzer."""
    r = rel_y(ctx)
    x, y, z = ctx.world
    v = base + _LIT[ctx.face] - r * 0.24 + _n(ctx, 0.5, 101) * 0.1
    v += (noise3(x * 1.3, y * 1.3, z * 0.3, 103) - 0.5) * 0.22                    # Strähnen längs des Körpers
    if hash01(ctx.u, ctx.v, "rime") > 0.96 and ctx.face != "bottom":
        return pick(ctx.pal["ice"], 0.9)                                          # Raureif-Glitzer
    return pick(ctx.pal["fur"], v)


def _fur(ctx: Ctx):
    tag = ctx.cube.tag
    if tag == "mane":
        # die Krause: dicker, an den Rändern zottig
        if ctx.face in ("west", "east", "bottom") and rel_y(ctx) > 0.75 and hash01(ctx.s, "shag") < (rel_y(ctx) - 0.75) * 3.0:
            return None
        return _fur_col(ctx, 0.78)
    if tag == "tail":
        return _fur_col(ctx, 0.72)
    return _fur_col(ctx, 0.7)


def _head(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        for ex in (w * 0.22, w * 0.78 - 1):
            if abs(s - ex) <= 1.0 and t in (4, 5):
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 if t == 4 else 0.75))
            if abs(s - ex) <= 1.5 and t == 3:
                return pick(ctx.pal["dark"], 0.5)                                 # Brauen
        if 6 <= t and abs(s - (w - 1) / 2) <= 1.5:
            return pick(ctx.pal["fur"], 0.55)
    return _fur_col(ctx, 0.74)


def _snout(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front" and t <= 1 and abs(s - (w - 1) / 2) <= 1.0:
        return pick(ctx.pal["dark"], 0.1)                                         # Nase
    if face == "top" and rel_y(ctx) < 0.3 and t >= h - 3 and abs(s - (w - 1) / 2) <= 1.0:
        return pick(ctx.pal["dark"], 0.15)
    if face in ("west", "east", "front") and rel_y(ctx) > 0.75:
        return pick(ctx.pal["mouth"], 0.4)                                        # Lefzen
    return _fur_col(ctx, 0.72)


def _jaw(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["mouth"], 0.5 + _n(ctx, 1.0, 102) * 0.2)
    if ctx.face == "front" and ctx.t == 0 and ctx.s % 2 == 0:
        return pick(ctx.pal["tooth"], 0.8)
    return _fur_col(ctx, 0.6)


def _ear(ctx: Ctx):
    if ctx.cube.tag == "tip":
        return pick(ctx.pal["ice"], 0.8 + _LIT[ctx.face])                         # bereifte Spitze
    if ctx.face == "front" and 0 < ctx.s < ctx.w - 1 and ctx.t > 0:
        return pick(ctx.pal["dark"], 0.5)
    return _fur_col(ctx, 0.74)


def _leg(ctx: Ctx):
    return _fur_col(ctx, 0.66)


def _paw(ctx: Ctx):
    if ctx.face == "front" and ctx.s % 2 == 1:
        return pick(ctx.pal["dark"], 0.3)                                         # Krallen
    if ctx.face == "bottom":
        return pick(ctx.pal["dark"], 0.2)
    return _fur_col(ctx, 0.6)


def _tooth(ctx: Ctx):
    return pick(ctx.pal["tooth"], 0.75 + _LIT[ctx.face])


def _icicle(ctx: Ctx):
    """Eiszapfen: am Grund bläulich, zur Spitze hin hell und leuchtend."""
    r = rel_y(ctx)
    v = 0.5 + (1.0 - r) * 0.4 + _LIT[ctx.face] + (0.1 if ctx.s == 0 else 0.0)
    col = pick(ctx.pal["ice"], v)
    if ctx.cube.tag == "tail_tip":
        v = 0.45 + r * 0.45 + _LIT[ctx.face]
        col = pick(ctx.pal["ice"], v)
        return _glow(ctx, col, 0.45) if r > 0.6 else col
    return _glow(ctx, col, 0.45) if r < 0.35 else col


def materials(variant: str) -> dict:
    return {"fur": _fur, "head": _head, "snout": _snout, "jaw": _jaw, "ear": _ear, "leg": _leg, "paw": _paw, "tooth": _tooth,
            "icicle": _icicle}
