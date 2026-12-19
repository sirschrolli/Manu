"""
Rußschwinge (3.2.11, Schmiede): eine große Fledermaus aus den Schloten der Esse – die Spannweite gut zwei Blöcke, das Fell rußschwarz
und struppig, über den Rücken ein Kamm aus glimmenden Schlackenkörnern. Durch die dünnen, ledrigen Flughäute schimmern glühende Adern
wie Risse in erkaltender Lava; die Augen sind zwei Glutpunkte, die großen Ohren an den Rändern angesengt. Wenn sie schlägt, rieselt
Asche.

Knochen-Namen werden in SootWingModel (Java) animiert.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "soot_wing": {
        "fur": ramp("#060506", "#4a4246", steps=7),
        "skin": ramp("#120c0c", "#5a3e36", steps=6),
        "membrane": ramp("#140908", "#5a2c22", steps=6),
        # Glut in drei Stufen: tiefrot – orange – gelb
        "ember": ramp("#4a0a02", "#f0500e", steps=4, hue_shift=0.0) + ramp("#ff7a1a", "#ffd060", steps=4, hue_shift=0.0),
        "claw": ramp("#0a0808", "#7a6a60", steps=5),
        "tooth": ramp("#8a7a68", "#f6eee0", steps=5),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("soot_wing", 128, 64)
    m.tex_res = 2

    m.bone("body", pivot=(0, 14.0, 0))
    m.cube("body", (-3.0, -2.5, -4.0), (6.0, 5.0, 8.0), "fur")
    m.cube("body", (-1.0, -3.5, -2.5), (2.0, 1.2, 6.0), "crest")                  # glimmender Kamm auf dem Rücken
    m.bone("head", "body", pivot=(0, -0.5, -4.0))
    m.cube("head", (-2.5, -2.5, -4.0), (5.0, 5.0, 4.5), "head")
    m.cube("head", (-1.2, 0.0, -5.4), (2.4, 2.0, 1.6), "snout")
    for side, sx in (("right", -1), ("left", 1)):
        ear = f"{side}_ear"
        m.bone(ear, "head", pivot=(1.6 * sx, -2.4, -1.5), rotation=(-10, 0, 18 * sx))
        m.cube(ear, (-1.2, -4.5, -0.4), (2.4, 4.5, 0.8), "ear")
    for side, sx in (("right", -1), ("left", 1)):
        wing = f"{side}_wing"
        m.bone(wing, "body", pivot=(3.0 * sx, -1.5, -2.0))
        m.cube(wing, (0 if sx > 0 else -10.0, -0.6, -0.6), (10.0, 1.2, 1.2), "arm")
        m.cube(wing, (0 if sx > 0 else -10.0, 0.0, 0.4), (10.0, 0.4, 7.5), "membrane", tag="inner")
        tip = f"{side}_wing_tip"
        m.bone(tip, wing, pivot=(10.0 * sx, 0, 0))
        m.cube(tip, (0 if sx > 0 else -11.0, -0.4, -0.4), (11.0, 0.8, 0.8), "arm")
        m.cube(tip, (0 if sx > 0 else -11.0, 0.0, 0.4), (11.0, 0.4, 8.5), "membrane", tag="outer")
        m.cube(tip, (0.0 if sx > 0 else -1.5, -1.2, -1.6), (1.5, 1.5, 1.5), "claw")   # Daumenkralle am Gelenk
    for side, sx in (("right", -1), ("left", 1)):
        foot = f"{side}_foot"
        m.bone(foot, "body", pivot=(1.8 * sx, 2.0, 3.0), rotation=(30, 0, 0))
        m.cube(foot, (-0.6, 0, -0.6), (1.2, 3.5, 1.2), "skin")
        m.cube(foot, (-1.0, 3.2, -1.2), (2.0, 0.8, 2.0), "claw")
    m.bone("tail", "body", pivot=(0, 0.5, 4.0), rotation=(20, 0, 0))
    m.cube("tail", (-2.5, 0, 0), (5.0, 0.4, 4.0), "membrane", tag="tail")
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


def _fur(ctx: Ctx):
    v = 0.42 + _LIT[ctx.face] + _n(ctx, 0.8, 101) * 0.16 + (hash01(ctx.u, ctx.v) - 0.5) * 0.12
    if ctx.face == "bottom":
        v -= 0.08
    col = pick(ctx.pal["fur"], v)
    if hash01(ctx.u, ctx.v, "cinder") > 0.97 and ctx.face in ("top", "west", "east"):
        return _glow(ctx, pick(ctx.pal["ember"], 0.6), 0.7)                     # ein glimmendes Rußkorn
    return col


def _crest(ctx: Ctx):
    if ctx.face == "top" or (ctx.face in ("west", "east") and ctx.t == 0):
        return _glow(ctx, pick(ctx.pal["ember"], 0.5 + hash01(ctx.u, ctx.v) * 0.45), 0.9)
    return _fur(ctx)


def _head(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        if t in (3, 4) and (s in (1, 2) or s in (w - 3, w - 2)):
            return _glow(ctx, pick(ctx.pal["ember"], 0.95 if t == 3 else 0.75))  # Glutaugen
        if t >= h - 2 and 2 <= s <= w - 3:
            if s % 2 == 0 and t == h - 2:
                return pick(ctx.pal["tooth"], 0.8)                               # Fangzähne
            return pick(ctx.pal["skin"], 0.15)
    return _fur(ctx)


def _snout(ctx: Ctx):
    if ctx.face == "front" and ctx.t == 1 and ctx.s in (1, 3):
        return pick(ctx.pal["skin"], 0.1)                                         # Nüstern
    return pick(ctx.pal["skin"], 0.45 + _LIT[ctx.face])


def _ear(ctx: Ctx):
    if ctx.face in ("front", "back"):
        edge = ctx.s == 0 or ctx.s == ctx.w - 1 or ctx.t == 0
        if edge:
            return _glow(ctx, pick(ctx.pal["ember"], 0.35), 0.4)                  # angesengte, glimmende Ränder
        return pick(ctx.pal["skin"], 0.4 + (0.1 if ctx.face == "front" else 0.0))
    return pick(ctx.pal["fur"], 0.35)


def _arm(ctx: Ctx):
    return pick(ctx.pal["skin"], 0.35 + _LIT[ctx.face] + _n(ctx, 1.0, 102) * 0.1)


# Fingerknochen der Flughaut: (Spannweiten-Anteil am Hinterrand, Tiefe dort) – zwischen ihnen buchtet der Rand ein
_FINGERS = {"inner": ((0.0, 1.0), (1.0, 0.96)),
            "outer": ((0.0, 0.96), (0.42, 0.8), (0.8, 0.5), (1.0, 0.12))}


def _wing_edge(tag: str, u: float) -> float:
    """Wie tief die Flughaut an dieser Stelle der Spannweite reicht (Bogen zwischen zwei Fingern)."""
    pts = _FINGERS.get(tag, ((0.0, 1.0), (1.0, 1.0)))
    for (ua, da), (ub, db) in zip(pts, pts[1:]):
        if ua <= u <= ub:
            f = (u - ua) / max(ub - ua, 1e-6)
            return da + (db - da) * f - 0.2 * math.sin(math.pi * f) * min(da, db + 0.3)
    return pts[-1][1]


def _membrane(ctx: Ctx):
    """Flughaut: dunkles Leder zwischen den Fingerknochen, der Hinterrand in Bögen, durchzogen von glühenden Adern."""
    face = ctx.face
    tag = ctx.cube.tag
    lx, ly, lz = ctx.local
    u = abs(lx) / max(ctx.cube.size[0], 1e-3)                                     # 0 am Ansatz, 1 an der Spitze
    depth = (lz - ctx.cube.origin[2]) / max(ctx.cube.size[2], 1e-3)               # 0 vorn, 1 hinten
    if tag in ("inner", "outer"):
        if depth > _wing_edge(tag, u):
            return None
        if face not in ("top", "bottom"):
            return pick(ctx.pal["skin"], 0.3)
        # die Fingerknochen: vom Gelenk vorn zu den Spitzen am Hinterrand
        for uf, df in _FINGERS[tag][1:-1] if tag == "outer" else ():
            # Abstand zur Linie (0, 0) – (uf, df), in Pixeln
            px, pz = u * ctx.cube.size[0], depth * ctx.cube.size[2]
            ax, az = uf * ctx.cube.size[0], df * ctx.cube.size[2]
            k = max(0.0, min(1.0, (px * ax + pz * az) / (ax * ax + az * az)))
            if math.hypot(px - ax * k, pz - az * k) < 0.45:
                return pick(ctx.pal["skin"], 0.32 + (0.06 if face == "top" else 0.0))
    elif face not in ("top", "bottom"):
        return pick(ctx.pal["skin"], 0.3)
    x, y, z = ctx.world
    vein = abs(_n(ctx, 0.4, 103)) < 0.024
    v = 0.42 + _n(ctx, 0.5, 104) * 0.14 - depth * 0.12 + (0.05 if face == "top" else -0.04)
    col = pick(ctx.pal["membrane"], v)
    if vein:
        return _glow(ctx, pick(ctx.pal["ember"], 0.45 + (1.0 - depth) * 0.4), 0.85)
    return col


def _claw(ctx: Ctx):
    return pick(ctx.pal["claw"], 0.3 + _LIT[ctx.face] + (0.25 if ctx.face == "top" else 0.0))


def _skin(ctx: Ctx):
    return pick(ctx.pal["skin"], 0.4 + _LIT[ctx.face])


def materials(variant: str) -> dict:
    return {"fur": _fur, "crest": _crest, "head": _head, "snout": _snout, "ear": _ear, "arm": _arm, "membrane": _membrane,
            "claw": _claw, "skin": _skin}
