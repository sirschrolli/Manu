"""
Schlickkrake (3.2.11, Versunken): ein kleiner Krake aus dem Schlick der versunkenen Hallen. Der Mantel ist ein runzliger, nach hinten
geneigter Sack in Schlammbraun und Violett mit hellen Flecken; vorn sitzen zwei große, bernsteinfarben glimmende Augen mit
waagrechten Pupillen. Acht Arme liegen ringsum auf dem Boden, die Spitzen eingerollt; unten tragen sie helle Saugnäpfe.

Knochen-Namen werden in SiltKrakenModel (Java) animiert (tentacle_0..7 mit tentacle_0_tip … ).
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "silt_kraken": {
        "skin": ramp("#2a121e", "#b07088", steps=7, hue_shift=0.0),
        "spot": ramp("#6a4a3a", "#e0c8a8", steps=5, hue_shift=0.0),
        "sucker": ramp("#6a3a42", "#f4c8c8", steps=5, hue_shift=0.0),
        "eye": ramp("#6a3a06", "#ffd27a", steps=6, hue_shift=0.0),
        "pupil": ramp("#020202", "#1a1010", steps=3, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.2}
TENTACLES = 8


def build() -> Model:
    m = Model("silt_kraken", 128, 96)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 19.0, 0))
    m.cube("body", (-3.2, -3.0, -3.4), (6.4, 4.2, 6.6), "head")
    m.bone("mantle", "body", pivot=(0, -2.6, 0.6), rotation=(-24, 0, 0))
    m.cube("mantle", (-3.6, -7.6, -3.2), (7.2, 7.6, 7.0), "mantle")
    m.cube("mantle", (-2.6, -9.6, -2.2), (5.2, 2.2, 5.0), "mantle")
    for k in range(TENTACLES):
        angle = 360.0 / TENTACLES * k + 22.5
        rad = math.radians(angle)
        name = f"tentacle_{k}"
        # (die Arme gehen ringsum vom Körper aus, schräg hinab, die Spitzen rollen sich auf)
        m.bone(name, "body", pivot=(math.sin(rad) * 2.4, 0.9, math.cos(rad) * 2.4), rotation=(-30, angle, 0))
        m.cube(name, (-0.95, -0.9, 0), (1.9, 1.8, 5.4), "tentacle")
        tip = f"{name}_tip"
        m.bone(tip, name, pivot=(0, 0, 5.2), rotation=(26, 0, 0))
        m.cube(tip, (-0.65, -0.65, 0), (1.3, 1.3, 4.6), "tentacle", tag="tip")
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
    """Runzlige Haut in Schlammbraun und Violett, helle Flecken."""
    v = base + _LIT[ctx.face] + _n(ctx, 0.45, 151) * 0.16 - rel_y(ctx) * 0.08
    if abs(_n(ctx, 0.8, 152)) < 0.03:
        v -= 0.14                                                                 # Runzeln
    if _n(ctx, 0.9, 153) > 0.3:
        return pick(ctx.pal["spot"], 0.4 + _n(ctx, 1.5, 154) * 0.3)                # Flecken
    return pick(ctx.pal["skin"], v)


def _mantle(ctx: Ctx):
    return _skin_col(ctx, 0.5)


def _head(ctx: Ctx):
    """Vorn die großen Augen: bernsteinfarben, mit waagrechter Pupille."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        for ex in (2.6, w - 3.6):
            d = math.hypot((s - ex) * 0.9, t - 3.2)
            if d <= 2.4:
                if abs(t - 3.2) <= 0.5 and abs(s - ex) <= 1.6:
                    return pick(ctx.pal["pupil"], 0.3)
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 - d * 0.18))
            if d <= 2.9:
                return pick(ctx.pal["skin"], 0.25)                                # Lidrand
    if face == "bottom":
        return pick(ctx.pal["sucker"], 0.3)
    return _skin_col(ctx, 0.52)


def _tentacle(ctx: Ctx):
    """Arme: oben gefleckt wie der Mantel, unten helle Saugnäpfe in einer Reihe."""
    if ctx.face == "bottom":
        z = ctx.local[2]
        if int(z * 1.6) % 2 == 0 and abs(ctx.s - (ctx.w - 1) / 2) <= 1.0:
            return pick(ctx.pal["sucker"], 0.85)
        return pick(ctx.pal["sucker"], 0.45)
    return _skin_col(ctx, 0.46 if ctx.cube.tag != "tip" else 0.4)


def materials(variant: str) -> dict:
    return {"mantle": _mantle, "head": _head, "tentacle": _tentacle}
