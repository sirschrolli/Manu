"""
Funkenkobold (3.2.11, Schmiede): ein kleiner, flinker Kobold aus der Esse, gut einen Block groß – ziegelrote Haut voller Ruß,
große spitze Ohren, zwei Stummelhörner, ein breites Grinsen mit spitzen Zähnen und große, gelb glühende Augen. Er trägt eine
angesengte Lederschürze, an den Handgelenken Messingreife; seine Finger sind lang und krallig. Der dünne Schwanz endet in einer
Funkenquaste, die ständig glüht. Er wirft mit Funken.

Knochen-Namen werden in SparkImpModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "spark_imp": {
        "skin": ramp("#2a0a04", "#e8784a", steps=8, hue_shift=-0.03),
        "soot": ramp("#060404", "#3a2a26", steps=5),
        "horn": ramp("#1a1210", "#a8968a", steps=6),
        "eye": ramp("#6a3a02", "#fff8b0", steps=7),
        "tooth": ramp("#8a7a60", "#fff6e0", steps=5),
        "mouth": ramp("#1a0402", "#8a1a0a", steps=5),
        "leather": ramp("#140a04", "#86562e", steps=6),
        "brass": ramp("#3a2406", "#f2d27a", steps=6),
        "spark": ramp("#8a2a02", "#fffbe0", steps=7),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("spark_imp", 64, 64)
    m.tex_res = 2

    m.bone("body", pivot=(0, 15.0, 0), rotation=(10, 0, 0))
    m.cube("body", (-2.5, -6.0, -1.8), (5.0, 6.5, 3.6), "skin_body")
    m.cube("body", (-2.8, -2.5, -2.3), (5.6, 4.5, 0.6), "apron")
    m.bone("head", "body", pivot=(0, -6.0, -0.3), rotation=(-10, 0, 0))
    m.cube("head", (-3.0, -5.0, -3.0), (6.0, 5.0, 5.0), "head")
    for side, sx in (("right", -1), ("left", 1)):
        ear = f"{side}_ear"
        m.bone(ear, "head", pivot=(3.0 * sx, -2.8, -0.5), rotation=(0, 20 * sx, -14 * sx))
        m.cube(ear, (0 if sx > 0 else -4.0, -1.2, -0.25), (4.0, 2.4, 0.5), "ear")
        m.cube(ear, (0 if sx > 0 else -6.0, -0.6, -0.2), (6.0, 1.2, 0.4), "ear")
        horn = f"{side}_horn"
        m.bone(horn, "head", pivot=(1.6 * sx, -5.0, -0.6), rotation=(-20, 0, 12 * sx))
        m.cube(horn, (-0.6, -1.8, -0.6), (1.2, 2.0, 1.2), "horn")
        m.cube(horn, (-0.35, -3.0, -0.35), (0.7, 1.3, 0.7), "horn")
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(3.2 * sx, -5.0, 0), rotation=(-10, 0, -12 * sx))
        m.cube(arm, (-0.75, -0.5, -0.75), (1.5, 5.0, 1.5), "skin")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 4.5, 0), rotation=(-20, 0, 0))
        m.cube(fore, (-0.7, 0, -0.7), (1.4, 4.0, 1.4), "skin")
        m.cube(fore, (-0.9, 1.0, -0.9), (1.8, 0.8, 1.8), "brass")
        m.cube(fore, (-1.0, 3.8, -1.2), (2.0, 1.6, 2.2), "skin", tag="hand")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(1.4 * sx, 0.3, 0), rotation=(-16, 0, 0))
        m.cube(leg, (-0.9, 0, -0.9), (1.8, 4.5, 1.8), "skin")
        shin = f"{side}_shin"
        m.bone(shin, leg, pivot=(0, 4.2, 0), rotation=(26, 0, 0))
        m.cube(shin, (-0.8, 0, -0.8), (1.6, 4.5, 1.6), "skin")
        m.cube(shin, (-1.0, 4.0, -2.4), (2.0, 1.0, 3.2), "skin", tag="foot")
    m.bone("tail", "body", pivot=(0, -0.5, 1.6), rotation=(28, 0, 0))
    m.cube("tail", (-0.4, -0.4, 0), (0.8, 0.8, 5.0), "skin")
    m.bone("tail_tip", "tail", pivot=(0, 0, 5.0), rotation=(42, 0, 0))
    m.cube("tail_tip", (-0.3, -0.3, 0), (0.6, 0.6, 4.0), "skin")
    m.cube("tail_tip", (-1.0, -1.0, 3.6), (2.0, 2.0, 2.0), "spark")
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


def _skin_col(ctx: Ctx, base: float):
    v = base + _LIT[ctx.face] + _n(ctx, 0.5, 81) * 0.1 - rel_y(ctx) * 0.06
    col = pick(ctx.pal["skin"], v)
    # Ruß: an Händen und Füßen, sonst nur ein paar Schlieren
    soot = _n(ctx, 0.45, 82) + (0.45 if ctx.cube.tag in ("hand", "foot") else 0.0)
    if soot > 0.34:
        col = mix(col, pick(ctx.pal["soot"], 0.4), 0.55)
    return col


def _skin(ctx: Ctx):
    if ctx.cube.tag == "hand" and ctx.face in ("front", "back") and ctx.s % 2 == 1 and rel_y(ctx) > 0.5:
        return pick(ctx.pal["soot"], 0.3)                                          # Krallenfinger
    return _skin_col(ctx, 0.56)


def _skin_body(ctx: Ctx):
    if ctx.face == "front" and ctx.t in (3, 5) and 2 <= ctx.s <= ctx.w - 3:
        return _skin_col(ctx, 0.44)                                                # Rippen unter der dünnen Haut
    return _skin_col(ctx, 0.56)


def _head(ctx: Ctx):
    """Große, gelb glühende Augen, eine Stupsnase, ein breites Grinsen mit spitzen Zähnen."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        for ex in (w * 0.27, w * 0.73 - 1):
            if abs(s - ex) <= 1.0 and 3 <= t <= 4:
                return _glow(ctx, pick(ctx.pal["eye"], 0.98 if t == 3 else 0.8))
            if abs(s - ex) <= 1.5 and t == 2:
                return pick(ctx.pal["soot"], 0.4)                                 # schräge Brauen
        if t in (6, 7) and 2 <= s <= w - 3:
            if t == 6 and s % 2 == 0:
                return pick(ctx.pal["tooth"], 0.85)
            return pick(ctx.pal["mouth"], 0.35)
        if t == 5 and s in (1, w - 2):
            return pick(ctx.pal["mouth"], 0.4)                                    # Mundwinkel hoch
    return _skin_col(ctx, 0.58)


def _ear(ctx: Ctx):
    if ctx.face in ("front", "back") and ctx.t == ctx.h // 2:
        return pick(ctx.pal["skin"], 0.72)
    return _skin_col(ctx, 0.52)


def _horn(ctx: Ctx):
    return pick(ctx.pal["horn"], 0.3 + _LIT[ctx.face] + (1.0 - rel_y(ctx)) * 0.4)


def _apron(ctx: Ctx):
    v = 0.4 + _LIT[ctx.face] + _n(ctx, 0.9, 83) * 0.14
    if _n(ctx, 0.6, 84) > 0.2:
        return pick(ctx.pal["soot"], 0.5)                                         # Brandflecken
    return pick(ctx.pal["leather"], v)


def _brass(ctx: Ctx):
    return pick(ctx.pal["brass"], 0.5 + _LIT[ctx.face] + (0.2 if ctx.t == 0 else 0.0))


def _spark(ctx: Ctx):
    return _glow(ctx, pick(ctx.pal["spark"], 0.6 + hash01(ctx.u, ctx.v) * 0.4))


def materials(variant: str) -> dict:
    return {"skin": _skin, "skin_body": _skin_body, "head": _head, "ear": _ear, "horn": _horn, "apron": _apron,
            "brass": _brass, "spark": _spark}
