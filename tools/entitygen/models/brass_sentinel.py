"""
Der Messingwächter (3.3.6, Uhrwerk): ein Automat aus Messing und Uhrbronze, breit wie ein Schrank (im Spiel 1,4-fach). Ein mächtiger,
genieteter Brustkessel, in dem hinter Glas ein Zifferblatt tickt (Knochen dial mit den Zeigern hand_hour und hand_minute, die in Java
laufen); auf dem Rücken ein Dampfkessel aus Kupfer, auf den Schultern zwei Schlote aus geschwärztem Eisen mit Messingkränzen, aus denen
Dampf steigt. Der kleine, kuppelförmige Kopf sitzt tief zwischen den Schultern, zwei runde Bernsteinaugen glühen darin. Die Arme:
Kugelgelenke aus Messing, Oberarme aus Stahl mit Messingbändern, schwere Unterarme aus Bronze, die in Hämmern enden. Die Beine sind
Kolben: Oberschenkel aus Messing, darunter blanke Kolbenstangen in Manschetten, und breite, eiserne Füße.

Knochen: hips, body (> head, dial > hand_hour, hand_minute, <seite>_arm > <seite>_forearm), <seite>_leg > <seite>_shin. Rechts ist
-x, vorn ist -z, der Boden bei y = 24.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, pick, rel_y
from . import clockwork_common as cw

PALETTES = {
    "brass_sentinel": cw.palette(),
}

_LIT = cw.LIT


def build() -> Model:
    m = Model("brass_sentinel", 256, 128)
    m.tex_res = 2

    # ------------------------------------------------------------------ Beine: Messingschenkel, Kolben, eiserne Füße
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, pivot=(4.2 * sx, 10.0, 0.0))
        m.cube(leg, (-2.5, 0.0, -2.5), (5.0, 6.2, 5.0), "bronze", tag="thigh")
        m.cube(leg, (-2.7, 4.8, -2.7), (5.4, 1.2, 5.4), "brass", tag="band")
        shin = f"{side}_shin"
        m.bone(shin, leg, pivot=(0.0, 6.0, 0.0))
        m.cube(shin, (-1.2, 0.0, -1.2), (2.4, 5.0, 2.4), "piston")
        m.cube(shin, (-1.9, 1.6, -1.9), (3.8, 2.4, 3.8), "brass", tag="sleeve")
        m.cube(shin, (-3.3, 4.6, -4.4), (6.6, 3.4, 7.8), "foot")
        m.cube(shin, (-2.6, 5.4, -5.4), (5.2, 2.6, 1.2), "foot", tag="toe")

    # ------------------------------------------------------------------ Hüfte: ein Rock aus Bronzeplatten
    m.bone("hips", pivot=(0.0, 10.0, 0.0))
    m.cube("hips", (-6.8, -3.0, -4.2), (13.6, 4.4, 8.4), "skirt")

    # ------------------------------------------------------------------ der Brustkessel mit Zifferblatt, Dampfkessel und Schloten
    m.bone("body", pivot=(0.0, 8.0, 0.0))
    m.cube("body", (-8.0, -13.0, -5.5), (16.0, 13.0, 11.0), "chest")
    m.cube("body", (-7.0, -14.2, -4.6), (14.0, 1.4, 9.2), "brass", tag="collar")
    m.cube("body", (-7.6, -1.6, -5.0), (15.2, 1.8, 10.0), "brass", tag="belt")
    m.cube("body", (-5.0, -11.5, 5.4), (10.0, 9.0, 2.6), "boiler")
    for sx in (-1, 1):
        x0 = -6.6 if sx < 0 else 4.0
        m.cube("body", (x0, -19.5, 1.0), (2.6, 6.6, 2.6), "chimney")
        m.cube("body", (x0 - 0.3, -20.2, 0.7), (3.2, 1.0, 3.2), "brass", tag="chimney_rim")
    m.bone("dial", "body", pivot=(0.0, -7.0, -5.6))
    m.cube("dial", (-4.2, -4.2, -0.3), (8.4, 8.4, 0.6), "dial", faces=("front",))
    m.bone("hand_hour", "dial", pivot=(0.0, 0.0, -0.45))
    m.cube("hand_hour", (-0.45, -2.6, -0.15), (0.9, 2.9, 0.3), "hand", faces=("front",))
    m.bone("hand_minute", "dial", pivot=(0.0, 0.0, -0.6))
    m.cube("hand_minute", (-0.3, -3.5, -0.15), (0.6, 3.8, 0.3), "hand", faces=("front",))

    # ------------------------------------------------------------------ der Kopf: eine Kuppel mit zwei Bernsteinaugen
    m.bone("head", "body", pivot=(0.0, -13.6, -1.2))
    m.cube("head", (-3.6, -5.2, -3.6), (7.2, 5.6, 7.2), "helm")
    m.cube("head", (-2.6, -6.2, -2.6), (5.2, 1.2, 5.2), "helm", tag="dome")
    m.cube("head", (-0.6, -7.8, -0.6), (1.2, 1.8, 1.2), "brass", tag="knob")
    for sx in (-1, 1):
        m.cube("head", (1.6 * sx - 1.1, -3.6, -4.0), (2.2, 2.2, 0.5), "eye", faces=("front",))

    # ------------------------------------------------------------------ die Arme: Kugelgelenk, Stahlarm, Bronzearm, Hammer
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(9.6 * sx, -10.4, 0.0))
        m.cube(arm, (-2.9, -2.9, -2.9), (5.8, 5.8, 5.8), "bronze", tag="shoulder")
        m.cube(arm, (-1.8, 2.4, -1.8), (3.6, 6.6, 3.6), "steel_arm")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0.0, 9.0, 0.0))
        m.cube(fore, (-2.4, 0.0, -2.4), (4.8, 6.0, 4.8), "bronze", tag="forearm")
        m.cube(fore, (-2.6, 0.4, -2.6), (5.2, 1.0, 5.2), "brass", tag="cuff")
        m.cube(fore, (-3.8, 6.0, -3.4), (7.6, 5.4, 6.8), "hammer")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _bronze(ctx: Ctx):
    return cw.bronze(ctx, 0.55)


def _brass(ctx: Ctx):
    return cw.brass(ctx, 0.6)


def _skirt(ctx: Ctx):
    """Der Hüftrock: senkrechte Bronzeplatten mit Fugen."""
    if ctx.face in ("front", "back", "west", "east") and ctx.s % 6 == 0:
        return pick(ctx.pal["bronze"], 0.3)
    return cw.bronze(ctx, 0.5)


def _chest(ctx: Ctx):
    """Der Brustkessel: genietete Bronze, um das Zifferblatt ein Messingrahmen; an den Seiten Lüftungsschlitze."""
    if ctx.face == "front":
        x, y, _ = ctx.world
        r = math.hypot(x, y - 1.0)
        if r < 4.4:
            return pick(ctx.pal["iron"], 0.2)                                       # (hinter dem Zifferblatt)
        if r < 5.4:
            return pick(ctx.pal["brass"], 0.7 + (0.08 if y < 1.0 else -0.04) - (0.14 if r > 5.1 else 0.0))
    if ctx.face in ("west", "east"):
        y = ctx.world[1]
        if -3.0 < y < 2.0 and 3 <= ctx.s <= ctx.w - 4 and ctx.t % 3 == 0:
            return pick(ctx.pal["iron"], 0.15)                                      # die Schlitze
    return cw.bronze(ctx, 0.56)


def _boiler(ctx: Ctx):
    return cw.copper(ctx, 0.56)


def _chimney(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["iron"], 0.05)                                          # die Öffnung
    return cw.iron(ctx, 0.42 - rel_y(ctx) * 0.1)


def _dial(ctx: Ctx):
    return cw.dial(ctx)


def _hand(ctx: Ctx):
    return cw.hand(ctx)


def _helm(ctx: Ctx):
    """Der Kuppelhelm: Messing mit einer Reihe Nieten um die Stirn."""
    if ctx.cube.tag != "dome" and ctx.face in ("front", "west", "east", "back") and ctx.t == 2 and ctx.s % 3 == 1:
        return pick(ctx.pal["brass"], 0.88)
    if ctx.face == "front" and ctx.cube.tag != "dome" and 5 <= ctx.t <= 8:
        return pick(ctx.pal["iron"], 0.25 + (0.06 if ctx.t == 5 else 0.0))       # die dunkle Maske um die Augen
    return cw.brass(ctx, 0.55)


def _eye(ctx: Ctx):
    return cw.lens(ctx, "amber", 0.7)


def _steel_arm(ctx: Ctx):
    y = rel_y(ctx)
    if abs(y - 0.3) < 0.08 or abs(y - 0.75) < 0.08:
        return pick(ctx.pal["brass"], 0.62 + _LIT[ctx.face])                      # Messingbänder
    return cw.steel(ctx, 0.45)


def _piston(ctx: Ctx):
    return cw.steel(ctx, 0.62)


def _foot(ctx: Ctx):
    if ctx.face == "top" and ctx.cube.tag != "toe" and ctx.s % 4 == 2 and ctx.t % 4 == 2:
        return pick(ctx.pal["brass"], 0.8)                                          # Nieten
    return cw.iron(ctx, 0.4)


def _hammer(ctx: Ctx):
    """Der Hammer: ein Block aus Uhrbronze, an den Schlagflächen blank geschlagen, mit Messingkanten."""
    if ctx.face == "bottom":
        return pick(ctx.pal["bronze"], 0.72 + (hash01(ctx.u, ctx.v, 41) - 0.5) * 0.08)
    e = min(ctx.s, ctx.w - 1 - ctx.s, ctx.t, ctx.h - 1 - ctx.t)
    if e == 0:
        return pick(ctx.pal["brass"], 0.66 + _LIT[ctx.face])
    return cw.bronze(ctx, 0.5)


def materials(variant: str) -> dict:
    return {"bronze": _bronze, "brass": _brass, "skirt": _skirt, "chest": _chest, "boiler": _boiler, "chimney": _chimney,
            "dial": _dial, "hand": _hand, "helm": _helm, "eye": _eye, "steel_arm": _steel_arm, "piston": _piston, "foot": _foot,
            "hammer": _hammer}
