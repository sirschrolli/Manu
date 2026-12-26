"""
Geisterhund (3.5.2): die Meute der Wilden Jagd. Ein hagerer Windhund aus fahlem Geisterlicht – tiefe Brust, schmale Taille, lange
Läufe, ein langer, schmaler Kopf –, schneeweiß und halb durchscheinend, mit blutroten Ohren und rot glühenden Augen (wie die Hunde
der Anderswelt in den alten Sagen). Die Rute läuft in Nebel aus, an den Läufen hängen Nebelfetzen, im Nacken steht ein Nebelkamm.

Knochen (für GhostHoundModel in Java): body (mit neck → head → jaw, ear_l, ear_r; tail → tail_tip), die Beine left_front_leg,
right_front_leg, left_hind_leg → left_hind_shin, right_hind_leg → right_hind_shin.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "ghost_hound": {
        "coat": ramp("#2e4654", "#f4feff", steps=9, hue_shift=0.0),
        "mist": ramp("#4a6a7a", "#f2feff", steps=7, hue_shift=0.0),
        "ear": ramp("#3a0604", "#ee4a3c", steps=6),
        "eye": ramp("#a01a08", "#ffe6b8", steps=6),
        "mouth": ramp("#1a0406", "#8a2a2a", steps=5),
        "nose": ramp("#0a0e12", "#3a4650", steps=4, hue_shift=0.0),
        "claw": ramp("#2a3640", "#c8d6de", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.05, "back": -0.06, "bottom": -0.2}


def build() -> Model:
    m = Model("ghost_hound", 128, 64)
    m.tex_res = 2

    # der Leib: vorn die tiefe Brust, dann die schmale, hochgezogene Taille, hinten die Kruppe
    m.bone("body", pivot=(0, 12.5, 0))
    m.cube("body", (-2.7, -3.2, -7.0), (5.4, 6.2, 6.2), "coat", tag="chest")
    m.cube("body", (-2.1, -3.0, -1.2), (4.2, 3.8, 5.2), "coat", tag="loin")
    m.cube("body", (-2.5, -3.4, 3.6), (5.0, 4.6, 4.4), "coat", tag="hips")
    m.cube("body", (-0.7, -4.0, -6.6), (1.4, 0.9, 11.0), "mist", tag="ridge")

    # der Hals, schräg nach vorn oben, mit dem Nebelkamm
    m.bone("neck", "body", pivot=(0, -1.6, -6.2), rotation=(42, 0, 0))
    m.cube("neck", (-1.6, -5.4, -2.0), (3.2, 6.0, 3.6), "coat", tag="neck")
    m.cube("neck", (-0.6, -5.8, 1.4), (1.2, 5.6, 1.2), "mist", tag="crest")

    # der Kopf: schmaler Schädel, lange Schnauze, Unterkiefer (öffnet sich zum Bellen), kleine rote Rosenohren
    m.bone("head", "neck", pivot=(0, -5.0, -0.4), rotation=(-42, 0, 0))
    m.cube("head", (-2.0, -2.4, -2.8), (4.0, 3.6, 4.4), "coat", tag="skull")
    m.cube("head", (-1.2, -1.7, -8.4), (2.4, 2.4, 5.8), "coat", tag="muzzle")
    m.cube("head", (-0.75, -1.9, -8.7), (1.5, 0.9, 0.6), "nose")
    m.bone("jaw", "head", pivot=(0, 0.7, -2.6))
    m.cube("jaw", (-1.0, 0.0, -5.6), (2.0, 0.8, 5.4), "mouth")
    for side, sx in (("l", 1), ("r", -1)):
        ear = f"ear_{side}"
        m.bone(ear, "head", pivot=(1.3 * sx, -2.2, 0.9), rotation=(-62, 0, 26 * sx))
        m.cube(ear, (-0.4, -2.0, -0.4), (0.8, 2.0, 1.5), "ear")

    # die Rute: lang und dünn, am Ende Nebel
    m.bone("tail", "body", pivot=(0, -2.2, 7.8), rotation=(28, 0, 0))
    m.cube("tail", (-0.5, -0.5, 0.0), (1.0, 1.0, 6.4), "coat", tag="tail")
    m.bone("tail_tip", "tail", pivot=(0, 0, 6.0), rotation=(-12, 0, 0))
    m.cube("tail_tip", (-0.9, -0.9, 0.0), (1.8, 1.8, 4.6), "mist", tag="tip")

    # die Läufe: lang und dünn, an den Pfoten Nebel
    for side, sx in (("left", 1), ("right", -1)):
        front = f"{side}_front_leg"
        m.bone(front, pivot=(1.6 * sx, 15.0, -5.0))
        m.cube(front, (-0.9, -0.6, -0.9), (1.8, 8.6, 1.8), "coat", tag="leg")
        m.cube(front, (-1.2, 5.6, -0.6), (2.4, 2.4, 2.0), "mist", tag="wisp")
        m.cube(front, (-1.0, 8.0, -1.5), (2.0, 1.0, 2.3), "claw", tag="paw")
        hind = f"{side}_hind_leg"
        m.bone(hind, pivot=(1.6 * sx, 13.4, 5.4))
        m.cube(hind, (-1.2, -1.0, -1.5), (2.4, 5.2, 3.0), "coat", tag="thigh")
        shin = f"{side}_hind_shin"
        m.bone(shin, hind, pivot=(0, 3.8, 0.9))
        m.cube(shin, (-0.8, 0.0, -0.8), (1.6, 5.8, 1.6), "coat", tag="leg")
        m.cube(shin, (-1.15, 3.0, -0.4), (2.3, 2.4, 1.9), "mist", tag="wisp")
        m.cube(shin, (-1.0, 5.4, -1.6), (2.0, 1.0, 2.3), "claw", tag="paw")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _alpha(col, a: float):
    return col[0], col[1], col[2], max(0, min(255, round(a * 255)))


def _glow(ctx: Ctx, col, k: float = 1.0):
    ctx.glow = col if k >= 1.0 else mix((0, 0, 0, 255), col, k)
    return col


def _coat(ctx: Ctx):
    """Das fahle Fell: schneeweiß und kühl, oben heller, unten bläulich und durchscheinender; die Rippen zeichnen sich ab; die Augen
    glühen rot."""
    tag = ctx.cube.tag
    x, y, z = ctx.world
    if tag == "skull" and ctx.face in ("west", "east"):
        lx, ly, lz = ctx.local
        if -1.7 <= ly <= -0.8 and -2.8 <= lz <= -1.4:
            core = -1.5 <= ly <= -1.0 and -2.6 <= lz <= -1.8
            return _glow(ctx, pick(ctx.pal["eye"], 0.95 if core else 0.55))
    v = 0.8 + _LIT[ctx.face] + _n(ctx, 0.3, 901) * 0.12 + (hash01(ctx.u, ctx.v, 902) - 0.5) * 0.04
    if ctx.face in ("west", "east", "front", "back"):
        v -= rel_y(ctx) * 0.16
    if tag == "chest" and ctx.face in ("west", "east") and 10.5 < y < 14.0:
        if (z + 7.0) % 1.8 < 0.55:
            v -= 0.12                                                     # die Rippen
    if tag == "muzzle" and ctx.face == "front":
        v -= 0.1
    col = pick(ctx.pal["coat"], v)
    a = 0.94 - (rel_y(ctx) * 0.18 if ctx.face in ("west", "east", "front", "back", "bottom") else 0.0)
    return _alpha(_glow(ctx, col, 0.28), a)


def _mist(ctx: Ctx):
    """Nebelfetzen: hell, leuchtend, zur Spitze hin durchsichtig und zerfasert."""
    tag = ctx.cube.tag
    if tag == "tip":
        w, h, d = ctx.cube.size
        depth = 0.2 + (ctx.local[2] - ctx.cube.origin[2]) / d * 0.8
    elif tag == "wisp":
        depth = 0.3 + rel_y(ctx) * 0.6
    else:
        depth = 0.25 + (1.0 - rel_y(ctx)) * 0.4
    if ctx.face != "top" and depth > 0.45 and hash01(ctx.u // 2, ctx.v, 911) < (depth - 0.45) * 1.7:
        return None
    v = 0.62 + _LIT[ctx.face] * 0.5 + _n(ctx, 0.6, 912) * 0.18 - depth * 0.2
    col = _glow(ctx, pick(ctx.pal["mist"], v), 0.4)
    return _alpha(col, 0.85 - depth * 0.5)


def _ear(ctx: Ctx):
    """Die blutroten Ohren, innen dunkler."""
    v = 0.6 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 921) - 0.5) * 0.1
    if ctx.face == "front" and 0 < ctx.s < ctx.w - 1:
        v -= 0.25
    return _glow(ctx, pick(ctx.pal["ear"], v), 0.3)


def _nose(ctx: Ctx):
    return pick(ctx.pal["nose"], 0.4 + _LIT[ctx.face] + (0.3 if ctx.face == "front" and ctx.t == 0 else 0.0))


def _mouth(ctx: Ctx):
    if ctx.face == "top":
        if ctx.t % 2 == 0 and (ctx.s == 0 or ctx.s == ctx.w - 1):
            return pick(ctx.pal["claw"], 0.9)                             # Zähne
        return _glow(ctx, pick(ctx.pal["mouth"], 0.45), 0.25)
    return _coat(ctx)


def _claw(ctx: Ctx):
    if ctx.face == "front" and ctx.t == ctx.h - 1 and ctx.s % 2 == 1:
        return pick(ctx.pal["claw"], 0.85)
    if ctx.face == "bottom":
        return _glow(ctx, pick(ctx.pal["mist"], 0.7), 0.5)
    return _alpha(pick(ctx.pal["coat"], 0.55 + _LIT[ctx.face]), 0.9)


def materials(variant: str) -> dict:
    return {"coat": _coat, "mist": _mist, "ear": _ear, "nose": _nose, "mouth": _mouth, "claw": _claw}
