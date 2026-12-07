"""
Korallengolem (3.2.11, Versunken): ein gebeugter Riese aus abgestorbenem Korallenstein, auf dessen Buckel ein ganzes Riff wächst –
rosa Röhrenkorallen, gelbe Hirschgeweihkorallen, blaue Fächer, dazwischen ein Hirnkorallen-Höcker. Die langen Arme enden in
Fäusten voller Seepocken, auf der Brust klebt ein Seestern. Der kleine Kopf sitzt tief zwischen den Schultern; zwei Seeanemonen
leuchten darin wie Augen.

Knochen-Namen werden in CoralGolemModel (Java) animiert.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, Voronoi3D, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "coral_golem": {
        "stone": ramp("#3a2a2e", "#9a7e80", steps=4, hue_shift=0.0) + ramp("#b4989a", "#f0dcd6", steps=4, hue_shift=0.0),
        "brain": ramp("#3a1a2e", "#e890c0", steps=7, hue_shift=0.0),
        "pink": ramp("#5a0a2a", "#ff8ab4", steps=6, hue_shift=0.0),
        "yellow": ramp("#5a3a06", "#ffe27a", steps=6, hue_shift=0.0),
        "blue": ramp("#0a1a5a", "#7ab0ff", steps=6, hue_shift=0.0),
        "fan": ramp("#4a0620", "#ff5a7a", steps=6, hue_shift=0.0),
        "barnacle": ramp("#4a4440", "#f0ece0", steps=5, hue_shift=0.0),
        "star": ramp("#5a1a06", "#ff9a4a", steps=5, hue_shift=0.0),
        "eye": ramp("#0a6a6a", "#d0fff0", steps=6, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.18}
_POCKS = Voronoi3D(3.0, 141)


def build() -> Model:
    m = Model("coral_golem", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 10.0, 0))
    m.cube("body", (-5.0, -3.0, -3.5), (10.0, 4.0, 7.0), "stone")
    m.bone("chest", "body", pivot=(0, -3.0, 1.0), rotation=(20, 0, 0))
    m.cube("chest", (-7.0, -12.0, -4.5), (14.0, 12.0, 9.0), "stone", tag="torso")
    m.cube("chest", (-1.8, -8.8, -5.1), (3.6, 3.6, 0.8), "star")                 # der Seestern
    m.cube("chest", (-5.0, -14.5, -1.0), (10.0, 3.6, 7.0), "brain")              # der Hirnkorallen-Höcker
    # das Riff auf dem Buckel: (Name, Material, Ansatz, Drehung, Quader)
    for name, mat, pivot, rot, cubes in (
            ("coral_tube_a", "pink", (-4.6, -13.0, 2.0), (-24, 0, -18), (((-0.9, -6.0, -0.9), (1.8, 6.0, 1.8)),)),
            ("coral_tube_b", "pink", (-3.0, -13.4, 4.2), (-36, 0, -6), (((-0.8, -4.4, -0.8), (1.6, 4.4, 1.6)),)),
            ("coral_stag", "yellow", (4.0, -13.6, 1.4), (-14, 0, 22), (((-0.7, -6.4, -0.7), (1.4, 6.4, 1.4)),
                                                                        ((-0.6, -4.6, -0.6), (3.4, 1.2, 1.2)),
                                                                        ((2.0, -7.6, -0.6), (1.2, 3.2, 1.2)))),
            ("coral_fan", "fan", (1.0, -14.0, 4.0), (-30, 10, 0), (((-3.4, -6.0, -0.2), (6.8, 6.0, 0.4)),)),
            ("coral_blue", "blue", (-6.4, -11.0, -1.4), (0, 0, -40), (((-0.8, -5.0, -0.8), (1.6, 5.0, 1.6)),
                                                                       ((-0.6, -3.6, -0.6), (2.6, 1.2, 1.2)))),
            ("coral_pink_shoulder", "pink", (6.6, -11.4, -0.8), (10, 0, 38), (((-0.8, -4.0, -0.8), (1.6, 4.0, 1.6)),))):
        m.bone(name, "chest", pivot=pivot, rotation=rot)
        for origin, size in cubes:
            m.cube(name, origin, size, mat, tag="branch")
    m.bone("head", "chest", pivot=(0, -10.0, -4.0), rotation=(-20, 0, 0))
    m.cube("head", (-3.0, -4.4, -4.2), (6.0, 5.4, 5.2), "head")
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "chest", pivot=(8.4 * sx, -10.0, 0), rotation=(-16, 0, -8 * sx))
        m.cube(arm, (-2.6, -1.8, -2.6), (5.2, 10.0, 5.2), "stone")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 8.4, 0), rotation=(-14, 0, 0))
        m.cube(fore, (-2.2, 0, -2.2), (4.4, 8.4, 4.4), "stone")
        fist = f"{side}_fist"
        m.bone(fist, fore, pivot=(0, 8.2, 0))
        m.cube(fist, (-3.2, 0, -3.2), (6.4, 5.4, 6.4), "fist")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(3.4 * sx, 1.0, 0))
        m.cube(leg, (-2.6, 0, -2.6), (5.2, 13.0, 5.2), "stone")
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


def _stone_col(ctx: Ctx, base: float):
    """Korallenstein: porös, rosagrau, mit Löchern; hier und da Seepocken und grüner Algenflaum."""
    x, y, z = ctx.world
    v = base + _LIT[ctx.face] + _n(ctx, 0.5, 142) * 0.16 - rel_y(ctx) * 0.08
    if hash01(ctx.u // 2, ctx.v // 2, "pore") > 0.93:
        v -= 0.22                                                                 # Poren (je 2 x 2 Texel)
    val, edge = _POCKS(x, y, z)
    if val > 0.93 and edge > 0.22 and ctx.face != "bottom":
        # eine Seepocke: heller Ring, dunkle Öffnung
        return pick(ctx.pal["barnacle"], 0.2 if edge > 0.4 else 0.85)
    col = pick(ctx.pal["stone"], v)
    if ctx.face in ("top", "west", "east") and _n(ctx, 0.35, 143) > 0.2:
        return mix(col, (60, 120, 70, 255), 0.3)                                  # Algen
    return col


def _stone(ctx: Ctx):
    return _stone_col(ctx, 0.48)


def _fist(ctx: Ctx):
    if ctx.face == "front" and ctx.t in (1, 2, 3) and ctx.s % 4 in (1, 2):
        return pick(ctx.pal["stone"], 0.7)                                        # Knöchel
    x, y, z = ctx.world
    val, edge = _POCKS(x * 1.3, y * 1.3, z * 1.3)
    if val > 0.6 and edge > 0.22:
        return pick(ctx.pal["barnacle"], 0.25 if edge > 0.4 else 0.85)            # dicht mit Seepocken besetzt
    return _stone_col(ctx, 0.44)


def _brain(ctx: Ctx):
    """Hirnkoralle: gewundene Rillen."""
    x, y, z = ctx.world
    groove = abs(math.sin(x * 1.3 + math.sin(z * 0.9) * 2.0 + math.sin(y * 0.7) * 1.5))
    v = 0.6 + _LIT[ctx.face] + (0.15 if groove > 0.6 else -0.2) + _n(ctx, 1.0, 144) * 0.06
    return pick(ctx.pal["brain"], v)


def _branch_col(ctx: Ctx, pal: str):
    r = rel_y(ctx)
    v = 0.4 + (1.0 - r) * 0.35 + _LIT[ctx.face] + (0.1 if ctx.s == 0 else 0.0)
    if ctx.face == "top":
        return _glow(ctx, pick(ctx.pal[pal], 0.95), 0.35)                          # die Spitzen schimmern
    if hash01(ctx.u, ctx.v, "polyp") > 0.82:
        v += 0.2
    return pick(ctx.pal[pal], v)


def _pink(ctx: Ctx):
    return _branch_col(ctx, "pink")


def _yellow(ctx: Ctx):
    return _branch_col(ctx, "yellow")


def _blue(ctx: Ctx):
    return _branch_col(ctx, "blue")


def _fan(ctx: Ctx):
    """Fächerkoralle: ein Gitter aus roten Adern mit Löchern; der obere Rand gebogen."""
    if ctx.face not in ("front", "back"):
        return pick(ctx.pal["fan"], 0.4)
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    cx = (w - 1) / 2
    if (abs(s - cx) / (w / 2)) ** 2 + ((h - t) / h) ** 2 > 1.05:
        return None
    if s % 3 != 0 and t % 3 != 0:
        return None if hash01(s, t, "hole") > 0.35 else pick(ctx.pal["fan"], 0.5)
    return pick(ctx.pal["fan"], 0.55 + (1.0 - t / h) * 0.35)


def _star(ctx: Ctx):
    """Seestern: fünf Arme, orange mit hellen Pünktchen."""
    if ctx.face != "front":
        return pick(ctx.pal["star"], 0.35)
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    dx, dy = s - (w - 1) / 2, (h - 1) / 2 - t
    d = math.hypot(dx, dy) / (w / 2)
    a = math.atan2(dx, dy)
    arm = (math.cos(a * 5) + 1) / 2
    if d > 0.35 + arm * 0.7:
        return _stone_col(ctx, 0.45)
    if hash01(s, t, "dot") > 0.75:
        return pick(ctx.pal["star"], 0.95)
    return pick(ctx.pal["star"], 0.65 - d * 0.3)


def _head(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        for ex in (w * 0.27, w * 0.73 - 1):
            d = math.hypot(s - ex, t - 4.0)
            if d <= 1.9:
                # Seeanemone: leuchtende Mitte, Fransen ringsum
                if d <= 0.9:
                    return _glow(ctx, pick(ctx.pal["eye"], 0.98))
                return _glow(ctx, pick(ctx.pal["eye"], 0.6 if (s + t) % 2 else 0.4), 0.8)
        if t in (7, 8) and 2 <= s <= w - 3:
            return pick(ctx.pal["barnacle"], 0.15 if t == 7 else 0.6)              # ein Maul aus Seepocken
    return _stone_col(ctx, 0.5)


def materials(variant: str) -> dict:
    return {"stone": _stone, "fist": _fist, "brain": _brain, "pink": _pink, "yellow": _yellow, "blue": _blue, "fan": _fan,
            "star": _star, "head": _head}
