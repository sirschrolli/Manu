"""
Hammerknecht (3.2.11, Schmiede): ein riesiger, gebeugter Schmiedeknecht der alten Esse – kahl, rußgeschwärzt, die Haut grau wie
Asche und von Brandnarben gezeichnet, die Augen zwei glühende Kohlen. Er trägt eine schwere Lederschürze mit Nieten, um die
Handgelenke zerbrochene Eisenschellen mit Kettenresten. Über der rechten Schulter trägt er einen gewaltigen Schmiedehammer, dessen
Kopf noch glüht – wen er trifft, dem zerschlägt er die Rüstung.

Knochen-Namen werden in HammerThrallModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "hammer_thrall": {
        "skin": ramp("#1c1a1a", "#a8a09a", steps=8),
        "scar": ramp("#3a0e06", "#e0784a", steps=6),
        "leather": ramp("#120a06", "#7a5432", steps=7),
        "iron": ramp("#141518", "#9ca2a8", steps=7),
        "ember": ramp("#5a1202", "#ffe08a", steps=7, hue_shift=-0.04),
        "wood": ramp("#120a06", "#6a4a2c", steps=6),
        "soot": ramp("#050404", "#2a2624", steps=4),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("hammer_thrall", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 10.0, 0))
    m.cube("body", (-5.0, -3.0, -3.0), (10.0, 4.0, 6.0), "skin")
    m.cube("body", (-5.4, -3.4, -3.4), (10.8, 2.0, 6.8), "belt")
    m.bone("chest", "body", pivot=(0, -3.0, 0.5), rotation=(22, 0, 0))
    m.cube("chest", (-7.0, -11.0, -4.0), (14.0, 11.0, 8.0), "torso")
    m.cube("chest", (-5.5, -10.0, -4.6), (11.0, 10.5, 0.8), "apron", tag="bib")
    m.cube("chest", (-3.0, -13.0, -3.0), (6.0, 3.0, 5.0), "torso")               # Nacken, ein Buckel
    m.bone("head", "chest", pivot=(0, -11.0, -3.5), rotation=(-18, 0, 0))
    m.cube("head", (-3.0, -5.5, -5.0), (6.0, 6.0, 6.0), "head")
    m.cube("head", (-3.2, -1.0, -5.4), (6.4, 2.2, 4.0), "jaw")                    # schwerer Unterkiefer
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        # (rechts ist der Arm angewinkelt, die Hand vor der Schulter hält den geschulterten Hammer; links greift er nach vorn)
        m.bone(arm, "chest", pivot=(8.5 * sx, -9.0, 0), rotation=(-42 if sx < 0 else -34, 0, 8 if sx < 0 else -6))
        m.cube(arm, (-2.5, -2.0, -2.5), (5.0, 9.0, 5.0), "skin")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 8.0, 0), rotation=(-140 if sx < 0 else -36, 0, 0))
        m.cube(fore, (-2.2, 0, -2.2), (4.4, 8.0, 4.4), "skin")
        m.cube(fore, (-2.6, 4.5, -2.6), (5.2, 2.0, 5.2), "iron", tag="shackle")
        m.cube(fore, (-2.0, 8.0, -2.2), (4.0, 3.0, 4.4), "skin", tag="hand")
        # (die Kette hängt auch am erhobenen Unterarm nach unten)
        m.bone(f"{side}_chain", fore, pivot=(1.8 * sx, 6.0, 0), rotation=(160 if sx < 0 else 0, 0, 10 * sx))
        m.cube(f"{side}_chain", (-0.5, 0, -0.5), (1.0, 5.0, 1.0), "chain")
    # der Hammer: in der Rechten, über die Schulter gelegt – der glühende Kopf hinter der Schulter
    m.bone("hammer", "right_forearm", pivot=(0, 9.5, 0), rotation=(-60, 0, 0))
    m.cube("hammer", (-0.8, -4.0, -0.8), (1.6, 17.0, 1.6), "haft")
    m.cube("hammer", (-3.0, 11.5, -4.5), (6.0, 6.0, 9.0), "hammer_head")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(3.0 * sx, 0.5, 0))
        m.cube(leg, (-2.5, 0, -2.5), (5.0, 13.5, 5.0), "trousers")
        m.cube(leg, (-2.8, 11.0, -3.6), (5.6, 2.5, 6.4), "boot")
    m.bone("apron", "body", pivot=(0, -1.0, -3.2))
    m.cube("apron", (-4.5, 0, -0.6), (9.0, 10.0, 0.6), "apron", tag="skirt")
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
    v = base + _LIT[ctx.face] + _n(ctx, 0.35, 91) * 0.14 - rel_y(ctx) * 0.05
    col = pick(ctx.pal["skin"], v)
    if abs(_n(ctx, 0.5, 92)) < 0.02:
        col = mix(col, pick(ctx.pal["scar"], 0.45), 0.6)                         # Brandnarben
    if _n(ctx, 0.6, 93) > 0.26:
        col = mix(col, pick(ctx.pal["soot"], 0.4), 0.5)                          # Ruß
    return col


def _skin(ctx: Ctx):
    if ctx.cube.tag == "hand" and ctx.face in ("front", "back") and ctx.s % 3 == 2 and rel_y(ctx) > 0.4:
        return pick(ctx.pal["soot"], 0.35)
    return _skin_col(ctx, 0.5)


def _torso(ctx: Ctx):
    return _skin_col(ctx, 0.48)


def _head(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        for ex in (w * 0.28, w * 0.72 - 1):
            if abs(s - ex) <= 0.75 and t in (4, 5):
                return _glow(ctx, pick(ctx.pal["ember"], 0.95 if t == 4 else 0.7))
            if abs(s - ex) <= 1.5 and t == 3:
                return pick(ctx.pal["soot"], 0.5)                                # tiefe Brauen
        if t in (7, 8) and s in (w // 2 - 1, w // 2):
            return pick(ctx.pal["soot"], 0.6)                                    # Nase
    return _skin_col(ctx, 0.5)


def _jaw(ctx: Ctx):
    if ctx.face == "front" and ctx.t == 0 and ctx.s % 3 == 1:
        return pick(ctx.pal["iron"], 0.75)                                        # Eisenzähne
    return _skin_col(ctx, 0.45)


def _apron(ctx: Ctx):
    tag = ctx.cube.tag
    v = 0.38 + _LIT[ctx.face] + _n(ctx, 0.7, 94) * 0.14 - rel_y(ctx) * 0.08
    if ctx.face == "front" and (ctx.s in (1, ctx.w - 2)) and ctx.t % 4 == 1:
        return pick(ctx.pal["iron"], 0.7)                                        # Nieten
    if _n(ctx, 0.5, 95) > 0.22:
        return pick(ctx.pal["soot"], 0.6)                                         # angesengt
    if tag == "skirt" and ctx.face in ("front", "back") and rel_y(ctx) > 0.85 and hash01(ctx.s, "cut") > 0.6:
        return None
    return pick(ctx.pal["leather"], v)


def _belt(ctx: Ctx):
    if ctx.face == "front" and abs(ctx.s - ctx.w / 2 + 0.5) < 2:
        return pick(ctx.pal["iron"], 0.6)
    return pick(ctx.pal["leather"], 0.3 + _LIT[ctx.face])


def _iron(ctx: Ctx):
    v = 0.4 + _LIT[ctx.face] + _n(ctx, 1.0, 96) * 0.14
    if ctx.face in ("front", "back", "west", "east") and ctx.t == 0:
        v += 0.2
    return pick(ctx.pal["iron"], v)


def _chain(ctx: Ctx):
    k = int((ctx.local[1] + 10) * 1.2) % 2
    if ctx.face in ("west", "east") and k == 1:
        return None
    return pick(ctx.pal["iron"], 0.45 + _LIT[ctx.face] + (0.15 if k == 0 else 0.0))


def _trousers(ctx: Ctx):
    v = 0.3 + _LIT[ctx.face] + _n(ctx, 0.6, 97) * 0.12
    return pick(ctx.pal["leather"], v - 0.06)


def _boot(ctx: Ctx):
    return pick(ctx.pal["soot"], 0.6 + _LIT[ctx.face] * 0.5) if ctx.face != "top" else pick(ctx.pal["leather"], 0.25)


def _haft(ctx: Ctx):
    y = ctx.local[1]
    v = 0.42 + _LIT[ctx.face] + (0.08 if int((y + 10) * 1.5) % 4 == 0 else 0.0)
    if y < -3.2:
        return pick(ctx.pal["iron"], 0.45 + _LIT[ctx.face])                      # Endkappe
    if y < 2.6:
        return pick(ctx.pal["leather"], 0.3 + (int((y + 10) * 2) % 2) * 0.12)    # Griffwicklung
    if y > 10.2:
        return pick(ctx.pal["iron"], 0.5 + _LIT[ctx.face])                       # Eisenring am Kopf
    return pick(ctx.pal["wood"], v)


def _hammer_head(ctx: Ctx):
    """Der Hammerkopf: schwarzes Eisen, die Schlagflächen glühen noch rot-orange."""
    face = ctx.face
    if face in ("front", "back"):
        r = max(abs(ctx.s - (ctx.w - 1) / 2) / (ctx.w / 2), abs(ctx.t - (ctx.h - 1) / 2) / (ctx.h / 2))
        return _glow(ctx, pick(ctx.pal["ember"], 0.85 - r * 0.6), 0.9)
    v = 0.3 + _LIT[face] + _n(ctx, 1.0, 98) * 0.1
    col = pick(ctx.pal["iron"], v)
    lz = ctx.local[2]
    edge = min(abs(lz - ctx.cube.origin[2]), abs(lz - ctx.cube.origin[2] - ctx.cube.size[2]))
    if edge < 1.2:
        return _glow(ctx, mix(col, pick(ctx.pal["ember"], 0.5), 0.6), 0.5)
    return col


def materials(variant: str) -> dict:
    return {"skin": _skin, "torso": _torso, "head": _head, "jaw": _jaw, "apron": _apron, "belt": _belt, "iron": _iron,
            "chain": _chain, "trousers": _trousers, "boot": _boot, "haft": _haft, "hammer_head": _hammer_head}
