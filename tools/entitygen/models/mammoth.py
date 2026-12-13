"""
Mammut (3.4.4): ein Wollhaarmammut, gut drei Blöcke hoch – ein hoher Buckel über den Schultern, der Rücken fällt zur Kruppe ab, der
gewaltige Kopf mit gewölbtem Schädel und einem Schopf dunkler Haare. Das Fell ist braun und zottig, über Buckel, Stirn und Brust
länger und fast schwarz, um den Bauch hängt es in langen Fransen bis zu den Knien. Die Ohren sind klein, der Rüssel hängt in drei
Gliedern bis fast auf den Boden, die Stoßzähne schwingen weit nach vorn und oben ein. Die Beine sind Säulen mit runden Füßen und
hellen Zehennägeln, der Schwanz kurz mit einer Quaste.

Gezähmt trägt es einen Sattel mit Decke (zwei Plätze hintereinander) und Packtaschen an den Flanken (eigene Knochen, die das Modell nur
zeigt, wenn es sie trägt).

Knochen (für MammothModel in Java): body (mit head → ear_l, ear_r, trunk → trunk_mid → trunk_tip, tusk_l → tusk_l_mid → tusk_l_tip,
tusk_r → tusk_r_mid → tusk_r_tip; tail; saddle; bags), die Beine left_front_leg, right_front_leg, left_hind_leg, right_hind_leg.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, hexc, mix, noise3, pick, rel_y


def _r(*cols: str):
    return [hexc(c) for c in cols]


PALETTES = {
    "mammoth": {
        "fur": _r("#1d130b", "#2c1d11", "#3d2817", "#50351e", "#644326", "#7a5330", "#90643b", "#a6784a"),
        "mane": _r("#120b06", "#1c120a", "#28190e", "#352113", "#442b19", "#553620"),
        "skin": _r("#1c1816", "#2b2622", "#3c3530", "#4f4640", "#645950", "#7a6e63"),
        "tusk": _r("#5e4c30", "#8a7550", "#b49e76", "#d2c09a", "#e8dcbc", "#f7f0dc"),
        "nail": _r("#8a7c60", "#b4a684", "#d8ccac", "#efe6cc"),
        "eye": _r("#070403", "#1a110c", "#352419", "#5e4634"),
        "leather": _r("#22130a", "#331c0e", "#482714", "#5e341b", "#764325", "#8c5330"),
        "blanket": _r("#3c0b0b", "#5c1212", "#841c1c", "#a82828", "#c8403a", "#dc5c4c"),
        "gold": _r("#6e5012", "#9a7420", "#c89a2e", "#e8c45a", "#f6e08e"),
        "metal": _r("#38383c", "#56565c", "#7a7a82", "#a2a2aa", "#cacad2"),
        "rope": _r("#4a3a22", "#6e5a38", "#94804e", "#b8a46a", "#d8c890"),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.04, "back": -0.06, "bottom": -0.2}


def build() -> Model:
    m = Model("mammoth", 256, 256)
    m.tex_res = 2

    # der Leib: hohe Schultern, die Kruppe tiefer; Buckel, Rückenlinie, zottige Brust und der Fellschurz um den Bauch
    m.bone("body", pivot=(0, 2, 2))
    m.cube("body", (-12.0, -21.0, -20.0), (24, 27, 20), "fur")                    # Schultern
    m.cube("body", (-11.0, -15.0, -1.0), (22, 21, 21), "fur")                     # Kruppe
    m.cube("body", (-10.0, -26.0, -18.0), (20, 6, 15), "mane", tag="hump")       # Buckel
    m.cube("body", (-6.0, -19.5, -4.0), (12, 4.5, 11), "mane", tag="back")       # der Rücken fällt ab
    m.cube("body", (-11.5, -16.0, -21.4), (23, 19, 1.6), "mane", tag="chest")   # lange Haare an der Brust
    m.cube("body", (-13.0, 2.0, -21.0), (26, 10, 43), "fringe", tag="skirt")    # Fransen um den Bauch

    # der Kopf: gewölbter Schädel mit Schopf, kleine Augen, kleine Ohren
    m.bone("head", "body", pivot=(0, -13.0, -19.0), rotation=(14, 0, 0))
    m.cube("head", (-8.0, -10.0, -12.0), (16, 18, 13), "fur", tag="skull")
    m.cube("head", (-6.5, -15.0, -10.0), (13, 6, 10), "mane", tag="dome")
    m.cube("head", (-7.5, -12.0, -12.8), (15, 7, 1.2), "mane", tag="brow")
    m.cube("head", (5.4, -3.2, -12.15), (1.4, 1.4, 0.2), "eye")
    m.cube("head", (-6.8, -3.2, -12.15), (1.4, 1.4, 0.2), "eye")
    for side, sx in (("l", 1), ("r", -1)):
        m.bone(f"ear_{side}", "head", pivot=(7.6 * sx, -4.0, -4.0), rotation=(0, 0, 8 * sx))
        m.cube(f"ear_{side}", (0.0 if sx > 0 else -2.2, -3.0, -2.5), (2.2, 6, 5), "ear")

    # der Rüssel in drei Gliedern, die Spitze ein wenig nach vorn eingerollt
    m.bone("trunk", "head", pivot=(0, 7.0, -9.5), rotation=(8, 0, 0))
    m.cube("trunk", (-3.5, -1.0, -3.5), (7, 11, 7), "trunk")
    m.bone("trunk_mid", "trunk", pivot=(0, 9.5, 0), rotation=(6, 0, 0))
    m.cube("trunk_mid", (-3.0, 0.0, -3.0), (6, 9, 6), "trunk")
    m.bone("trunk_tip", "trunk_mid", pivot=(0, 8.5, 0), rotation=(-28, 0, 0))
    m.cube("trunk_tip", (-2.5, 0.0, -2.5), (5, 7, 5), "trunk")
    m.cube("trunk_tip", (-2.7, 6.0, -2.7), (5.4, 1.6, 5.4), "trunk", tag="tip")

    # die Stoßzähne: erst nach unten und vorn, dann weit nach vorn und oben, die Spitzen nach innen
    for side, sx in (("l", 1), ("r", -1)):
        m.bone(f"tusk_{side}", "head", pivot=(4.6 * sx, 6.0, -9.0), rotation=(-18, -14 * sx, -12 * sx))
        m.cube(f"tusk_{side}", (-1.4, 0.0, -1.4), (2.8, 9, 2.8), "tusk", tag="base")
        m.bone(f"tusk_{side}_mid", f"tusk_{side}", pivot=(0, 8.6, 0), rotation=(-66, 0, 10 * sx))
        m.cube(f"tusk_{side}_mid", (-1.25, 0.0, -1.25), (2.5, 9, 2.5), "tusk", tag="mid")
        m.bone(f"tusk_{side}_tip", f"tusk_{side}_mid", pivot=(0, 8.6, 0), rotation=(-62, 0, 18 * sx))
        m.cube(f"tusk_{side}_tip", (-1.0, 0.0, -1.0), (2.0, 8, 2.0), "tusk", tag="tip")

    # der kurze Schwanz mit Quaste
    m.bone("tail", "body", pivot=(0, -11.0, 20.0), rotation=(28, 0, 0))
    m.cube("tail", (-1.5, 0.0, -1.2), (3, 7, 2.4), "fur")
    m.cube("tail", (-2.0, 6.0, -1.6), (4, 4, 3.2), "mane", tag="tuft")

    # Sattel (nur gesattelt): eine rote Decke mit Borte, darauf zwei Sitze hintereinander, Gurte um den Leib
    m.bone("saddle", "body", pivot=(0, 0, 0))
    m.cube("saddle", (-10.5, -19.6, -8.0), (21, 1.2, 22), "blanket")
    m.cube("saddle", (-11.2, -18.6, -8.0), (0.7, 9, 22), "blanket", tag="side")
    m.cube("saddle", (10.5, -18.6, -8.0), (0.7, 9, 22), "blanket", tag="side")
    m.cube("saddle", (-6.0, -21.6, -6.5), (12, 2, 9), "leather", tag="seat")
    m.cube("saddle", (-5.0, -23.0, -7.0), (10, 1.6, 2), "leather", tag="pommel")
    m.cube("saddle", (-5.5, -22.6, 2.0), (11, 1.4, 1.6), "leather", tag="cantle")
    m.cube("saddle", (-5.5, -21.2, 4.5), (11, 1.6, 8), "leather", tag="seat")
    m.cube("saddle", (-12.4, -9.8, -2.0), (0.6, 1.2, 1.2), "metal")
    m.cube("saddle", (11.8, -9.8, -2.0), (0.6, 1.2, 1.2), "metal")
    m.cube("saddle", (-12.0, -9.6, -1.6), (0.4, 14.5, 0.8), "leather", tag="girth")
    m.cube("saddle", (11.6, -9.6, -1.6), (0.4, 14.5, 0.8), "leather", tag="girth")

    # Packtaschen (nur mit Truhe): zwei große Ledertaschen an den Flanken, über den Rücken verschnürt
    m.bone("bags", "body", pivot=(0, 0, 0))
    for sx in (1, -1):
        x0 = 11.0 if sx > 0 else -16.0
        m.cube("bags", (x0, -14.0, 1.0), (5, 12, 13), "bag")
        m.cube("bags", (x0 - 0.3 if sx < 0 else x0, -14.6, 0.6), (5.3, 3, 13.8), "leather", tag="flap")
        m.cube("bags", (x0 + 1.6, -8.0, 0.4), (1.8, 1.8, 0.3), "metal", tag="buckle")
        m.cube("bags", (x0 + 1.6, -8.0, 13.7), (1.8, 1.8, 0.3), "metal", tag="buckle")
    m.cube("bags", (-11.6, -16.2, 6.0), (23.2, 0.8, 1.4), "rope")

    # die Beine: Säulen mit zottigen Knien, runde Füße mit hellen Zehennägeln
    for side, sx in (("left", 1), ("right", -1)):
        for end, z, top in (("front", -11.0, 4.0), ("hind", 13.0, 6.0)):
            leg = f"{side}_{end}_leg"
            m.bone(leg, pivot=(7.0 * sx, top, z))
            m.cube(leg, (-4.5, 0.0, -4.5), (9, 24 - top - 2.5, 9), "fur", tag="leg")
            m.cube(leg, (-5.1, 4.0, -5.1), (10.2, 7, 10.2), "fringe", tag="knee")
            m.cube(leg, (-5.0, 24 - top - 3.0, -5.0), (10, 3, 10), "foot")
            for k, dx in enumerate((-3.0, -0.5, 2.0)):
                m.cube(leg, (dx, 24 - top - 2.2, -5.6), (1.6, 1.6, 0.8), "nail")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _strands(ctx: Ctx, long: float = 1.0) -> float:
    """Fell: große, weiche Helligkeitsflächen, darin lange, senkrechte Strähnen."""
    x, y, z = ctx.world
    macro = (noise3(x * 0.1, y * 0.1, z * 0.1, 60) - 0.5) * 0.16
    across = z if ctx.face in ("west", "east") else x
    lane = math.floor(across * 1.2)
    strand = (noise3(lane * 0.7, y * 0.12 / long + hash01(lane, 61) * 3.0, 0.5, 62) - 0.5) * 0.22
    return macro + strand


def _tuft(ctx: Ctx, w: int = 4, h: int = 7) -> float:
    """Büschel wie Dachziegel (wie beim Yeti): versetzte Reihen, unten eine dunklere, in der Mitte spitz herabhängende Kante."""
    if ctx.face in ("top", "bottom"):
        return 0.0
    col0 = ctx.s // w
    hh = h + int(hash01(col0, ctx.cube.bone.name, 64) * 3)
    shift = int(hash01(col0, 66) * hh)
    row = (ctx.t + shift) // hh
    lt = (ctx.t + shift) % hh
    ls = ctx.s % w
    seed = hash01(row, col0, ctx.cube.bone.name, ctx.face, 65)
    v = (seed - 0.5) * 0.09
    if seed > 0.3:
        tip = hh - 1 if ls in (w // 2 - 1, w // 2) else hh - 2
        if lt == tip:
            v -= 0.12
        elif lt == tip - 1:
            v -= 0.03
    return v


def _fur_value(ctx: Ctx) -> float:
    v = 0.56 + _LIT[ctx.face] + _strands(ctx) + _tuft(ctx)
    if ctx.face not in ("top", "bottom"):
        v -= rel_y(ctx) * 0.08
        if ctx.s == 0 or ctx.s == ctx.w - 1:
            v -= 0.05
    return v


def _fur(ctx: Ctx):
    return pick(ctx.pal["fur"], _fur_value(ctx))


def _mane(ctx: Ctx):
    """Lang und fast schwarz über Buckel, Schopf und Brust; die Unterkante hängt in Zotteln."""
    if ctx.face not in ("top", "bottom") and ctx.t >= ctx.h - 2:
        if hash01(ctx.u, 0, 71) > (0.4 if ctx.t == ctx.h - 1 else 0.75):
            return (0, 0, 0, 0)
    v = 0.52 + _LIT[ctx.face] + _strands(ctx, 1.8) * 1.3 + _tuft(ctx, 5, 9) + (1.0 - rel_y(ctx)) * 0.06
    return pick(ctx.pal["mane"], v)


def _fringe(ctx: Ctx):
    """Fransen: nur die Seiten, nach unten immer lückiger – lange Haare, durch die die Beine sehen."""
    if ctx.face in ("top", "bottom"):
        return (0, 0, 0, 0)
    ry = rel_y(ctx)
    lane = ctx.u // 2
    length = 0.5 + hash01(lane, ctx.cube.bone.name, ctx.cube.tag, 73) * 0.5
    if ry > length:
        return (0, 0, 0, 0)
    v = 0.5 + _LIT[ctx.face] + _strands(ctx, 2.2) * 1.2 - ry * 0.12
    if lane % 2 == 1:
        v -= 0.06
    if ry > length - 0.12:
        v -= 0.1
    return pick(ctx.pal["fur"], v)


def _skin(ctx: Ctx, base: float = 0.5) -> tuple:
    x, y, z = ctx.world
    return pick(ctx.pal["skin"], base + _LIT[ctx.face] * 0.8 + (noise3(x * 0.6, y * 0.6, z * 0.6, 75) - 0.5) * 0.14)


def _trunk(ctx: Ctx):
    """Der Rüssel: runzlige Haut mit kurzen Haaren, quer gefurcht; an der Spitze die Nasenlöcher."""
    if ctx.cube.tag == "tip" and ctx.face == "bottom":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        rt = (ctx.t + 0.5) / max(ctx.h, 1)
        if 0.3 < rt < 0.7 and (abs(rs - 0.32) < 0.1 or abs(rs - 0.68) < 0.1):
            return pick(ctx.pal["skin"], 0.0)
        return _skin(ctx, 0.35)
    wrinkle = 0.12 if ctx.face != "bottom" and ctx.t % 4 == 3 else 0.0
    col = _skin(ctx, 0.46 - wrinkle)
    # oben noch etwas Fell, das nach unten ausdünnt
    if ctx.face not in ("bottom",) and ctx.cube.bone.name == "trunk" and hash01(ctx.u, ctx.v, 77) > 0.35 + rel_y(ctx) * 0.6:
        col = mix(col, pick(ctx.pal["fur"], 0.45), 0.7)
    return col


def _tusk(ctx: Ctx):
    """Elfenbein: an der Wurzel gelblich und dunkler, zur Spitze hell; feine Ringe."""
    stage = {"base": 0.0, "mid": 0.34, "tip": 0.67}.get(ctx.cube.tag, 0.0) + rel_y(ctx) * 0.33
    v = 0.42 + stage * 0.55 + _LIT[ctx.face] * 0.8
    if ctx.t % 5 == 0 and ctx.face not in ("top", "bottom"):
        v -= 0.06
    return pick(ctx.pal["tusk"], v)


def _eye(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if rs < 0.4 and rt < 0.4:
        return pick(ctx.pal["eye"], 1.0)                                  # Glanz
    return pick(ctx.pal["eye"], 0.15)


def _ear(ctx: Ctx):
    if ctx.face in ("west", "east"):
        return _skin(ctx, 0.4)
    return _fur(ctx)


def _foot(ctx: Ctx):
    if ctx.face == "bottom":
        return _skin(ctx, 0.25)
    rt = rel_y(ctx)
    return _skin(ctx, 0.42 - rt * 0.1) if rt > 0.2 else pick(ctx.pal["fur"], _fur_value(ctx) - 0.08)


def _nail(ctx: Ctx):
    return pick(ctx.pal["nail"], 0.65 + _LIT[ctx.face] - rel_y(ctx) * 0.3)


def _leather(ctx: Ctx):
    x, y, z = ctx.world
    v = 0.5 + _LIT[ctx.face] + (noise3(x * 0.5, y * 0.5, z * 0.5, 81) - 0.5) * 0.16
    if ctx.face not in ("top", "bottom") and (ctx.s == 0 or ctx.s == ctx.w - 1 or ctx.t == 0 or ctx.t == ctx.h - 1):
        v -= 0.12                                                          # Naht am Rand
    if ctx.cube.tag in ("seat",) and ctx.face == "top" and (ctx.s + ctx.t) % 6 == 0:
        v -= 0.08                                                          # Steppnähte
    return pick(ctx.pal["leather"], v)


def _blanket(ctx: Ctx):
    """Die Satteldecke: rote Wolle mit goldener Borte und einem Rautenband."""
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    edge = min(rs, 1.0 - rs, rt, 1.0 - rt)
    if ctx.face in ("top", "west", "east") and edge < 0.08:
        return pick(ctx.pal["gold"], 0.6 + _LIT[ctx.face])
    if ctx.cube.tag == "side" and ctx.face in ("west", "east"):
        if rt > 0.72:
            # Rauten am unteren Rand der herabhängenden Decke
            k = (ctx.s % 6) - 3
            if abs(k) + abs(((ctx.t % 6) - 3)) < 2:
                return pick(ctx.pal["gold"], 0.75)
    x, y, z = ctx.world
    v = 0.55 + _LIT[ctx.face] + (noise3(x * 0.8, y * 0.8, z * 0.8, 83) - 0.5) * 0.14
    return pick(ctx.pal["blanket"], v)


def _bag(ctx: Ctx):
    """Packtaschen: dickes Leder, an den Kanten dunkle Nähte, in der Mitte ein Lederriemen."""
    col = _leather(ctx)
    if ctx.face in ("west", "east") and abs((ctx.s + 0.5) / max(ctx.w, 1) - 0.5) < 0.06:
        return pick(ctx.pal["leather"], 0.25)
    return col


def _metal(ctx: Ctx):
    return pick(ctx.pal["metal"], 0.6 + _LIT[ctx.face] + (0.2 if ctx.s == 0 else 0.0))


def _rope(ctx: Ctx):
    return pick(ctx.pal["rope"], 0.55 + _LIT[ctx.face] + (0.15 if (ctx.s + ctx.t) % 3 == 0 else -0.05))


def materials(variant: str) -> dict:
    return {"fur": _fur, "mane": _mane, "fringe": _fringe, "trunk": _trunk, "tusk": _tusk, "eye": _eye, "ear": _ear, "foot": _foot,
            "nail": _nail, "leather": _leather, "blanket": _blanket, "bag": _bag, "metal": _metal, "rope": _rope}
