"""
Yeti (3.4.3): der Schneemensch der Gletscher – ein gebeugter, zottiger Riese, gut zweieinhalb Blöcke groß. Weißes Fell mit
kalten, blaugrauen Schatten, über Schultern und Scheitel länger und struppig, an Unterarmen, Waden und um die Hüfte in Zotteln,
an denen Eiszapfen hängen. Gesicht, Brust, Handflächen und Fußsohlen sind nackt, blaugrau wie Gletschereis im Schatten; unter
dem dicken Stirnwulst sitzen tief zwei klein, eisblau glühende Augen, aus dem Unterkiefer ragen zwei Hauer. Lange Arme mit
gewaltigen Händen (sie reichen fast bis zum Boden), kurze, stämmige Beine mit breiten Füßen.

Knochen (für YetiModel in Java): hips → body → head → jaw; body → <seite>_arm → <seite>_forearm; <seite>_leg → <seite>_shin.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, hexc, mix, noise3, pick, rel_y


def _r(*cols: str):
    return [hexc(c) for c in cols]


PALETTES = {
    "yeti": {
        "fur": _r("#3a4762", "#55647f", "#76869f", "#9cabc0", "#c1cddb", "#dee6ef", "#f2f6fa", "#ffffff"),
        "skin": _r("#1c2436", "#2b3751", "#405070", "#586b8d", "#7386a8", "#91a4c2", "#b3c4da"),
        "mouth": _r("#10060c", "#260c1a", "#44182c", "#66283f"),
        "tooth": _r("#857c68", "#c4b9a0", "#e9e0c8", "#fffaf0"),
        "claw": _r("#1a2030", "#2e3646", "#485264", "#6a7586", "#8e98a8"),
        "eye": _r("#06243e", "#1060a0", "#38a6ea", "#98e2ff", "#e8fbff"),
        "ice": _r("#3c7ea6", "#5fa6ca", "#90cce4", "#c0e7f4", "#e8f9fe", "#ffffff"),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.04, "back": -0.07, "bottom": -0.2}


def build() -> Model:
    m = Model("yeti", 256, 128)
    m.tex_res = 2

    # Becken: der Ansatz der Beine, rundum ein Zottelrock
    m.bone("hips", pivot=(0, 5, 1))
    m.cube("hips", (-7.0, -2.0, -5.0), (14, 7, 10), "fur")
    m.cube("hips", (-7.6, 1.5, -5.6), (15.2, 5.0, 11.2), "fringe")

    # Rumpf: weit nach vorn gebeugt, breiter Brustkorb mit nackter Brust, struppige Mähne über Schultern und Nacken
    m.bone("body", "hips", pivot=(0, -1, 0), rotation=(32, 0, 0))
    m.cube("body", (-9.0, -17.0, -6.0), (18, 17, 12), "fur")
    m.cube("body", (-6.5, -15.5, -6.6), (13, 10.5, 0.6), "chest")
    m.cube("body", (-10.5, -19.5, -5.5), (21, 6.5, 12), "mane")
    m.cube("body", (-9.5, -3.0, -6.6), (19, 3.5, 13.2), "fringe")             # Bauchzotteln
    m.cube("body", (-8.0, -18.0, 6.0), (16, 11, 1.6), "fringe", tag="back")   # vom Nacken über den Rücken herab
    for k, (x, z, h) in enumerate(((-6.5, -1.5, 2.0), (-2.0, 0.5, 2.5), (3.0, -0.5, 2.0), (7.0, 1.5, 1.5))):
        m.cube("body", (x, -19.5 - h, z), (1.2, h, 1.2), "ice", tag="frost")   # Raureif in der Mähne

    # Kopf: tief zwischen den Schultern; Stirnwulst, flaches Gesicht, Schnauze, Backenbart, Unterkiefer mit Hauern
    m.bone("head", "body", pivot=(0, -16.0, -5.0), rotation=(-40, 0, 0))
    m.cube("head", (-5.0, -9.0, -6.5), (10, 9.5, 9), "fur")
    m.cube("head", (-5.5, -10.8, -5.6), (11, 3.0, 9.0), "mane")               # Schopf
    m.cube("head", (-4.0, -5.6, -6.9), (8, 5.0, 0.4), "face")
    m.cube("head", (-4.6, -7.0, -7.6), (9.2, 1.6, 1.4), "brow")              # Stirnwulst
    m.cube("head", (-3.4, -5.0, -7.05), (2.0, 1.0, 0.2), "eye")
    m.cube("head", (1.4, -5.0, -7.05), (2.0, 1.0, 0.2), "eye")
    m.cube("head", (-3.4, -3.2, -9.0), (6.8, 3.0, 2.6), "muzzle")
    for side, sx in (("left", 1), ("right", -1)):
        m.cube("head", (4.4 if sx > 0 else -6.4, -6.2, -6.0), (2.0, 7.0, 6.0), "mane", tag="cheek")
    m.bone("jaw", "head", pivot=(0, -0.2, -5.6), rotation=(4, 0, 0))
    m.cube("jaw", (-3.5, 0.0, -3.4), (7.0, 2.4, 4.4), "jaw")
    m.cube("jaw", (-3.2, 2.0, -3.0), (6.4, 2.2, 4.2), "fringe", tag="beard")
    m.cube("jaw", (-3.1, -1.9, -3.7), (0.8, 2.0, 0.8), "tooth")
    m.cube("jaw", (2.3, -1.9, -3.7), (0.8, 2.0, 0.8), "tooth")

    # Arme: lang und schwer, die Unterarme dicker als die Oberarme, gewaltige Hände; Zotteln mit Eiszapfen
    for side, sx in (("left", 1), ("right", -1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(9.5 * sx, -14.0, -1.0), rotation=(-47, 0, -6 * sx))
        m.cube(arm, (-3.5, -2.5, -3.5), (7, 14, 7), "fur")
        m.cube(arm, (-4.3, -3.6, -4.3), (8.6, 6.5, 8.6), "mane", tag="shoulder")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 11.0, 0), rotation=(-14, 0, 0))
        m.cube(fore, (-4.0, -0.5, -4.0), (8, 11.5, 8), "fur")
        m.cube(fore, (-4.6, 3.5, -4.6), (9.2, 7.0, 9.2), "fringe")
        m.cube(fore, (-3.6, 10.5, -4.2), (7.2, 4.5, 7.0), "hand")
        m.cube(fore, (-3.6, 14.5, -4.6), (7.2, 1.8, 4.6), "hand", tag="fingers")
        for k, dx in enumerate((-2.9, -1.2, 0.5, 2.2)):
            m.cube(fore, (dx, 15.4, -5.2), (0.9, 1.0, 0.9), "claw")
        m.cube(fore, (3.4 * sx - 0.45, 12.5, -4.6), (0.9, 1.6, 0.9), "claw")        # Daumen
        m.cube(fore, (1.2 * sx - 0.5, 10.5, 3.6), (1.0, 3.0, 1.0), "ice", tag="icicle")
        m.cube(fore, (-2.2 * sx - 0.4, 10.5, 2.8), (0.8, 2.2, 0.8), "ice", tag="icicle")

    # Beine: kurz und stämmig, zottige Waden, breite Füße mit Krallen
    for side, sx in (("left", 1), ("right", -1)):
        leg = f"{side}_leg"
        m.bone(leg, pivot=(4.5 * sx, 8.0, 1.0))
        m.cube(leg, (-3.5, -1.0, -3.5), (7, 9, 7), "fur")
        shin = f"{side}_shin"
        m.bone(shin, leg, pivot=(0, 8.0, 0.5))
        m.cube(shin, (-3.0, 0.0, -3.0), (6, 6, 6), "fur")
        m.cube(shin, (-3.6, 0.5, -3.6), (7.2, 5.5, 7.2), "fringe")
        m.cube(shin, (-3.5, 6.0, -6.5), (7, 2, 9), "foot")
        for dx in (-2.6, -0.5, 1.6):
            m.cube(shin, (dx, 6.8, -7.3), (1.0, 1.2, 1.0), "claw")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _strands(ctx: Ctx, long: float = 1.0) -> float:
    """Fell: große, weiche Helligkeitsflächen, darin feine senkrechte Strähnen."""
    x, y, z = ctx.world
    macro = (noise3(x * 0.12, y * 0.12, z * 0.12, 30) - 0.5) * 0.14
    col = math.floor(x * 1.1) * 7 + math.floor(z * 1.1) * 13
    strand = (noise3(x * 0.9, y * 0.1 / long + hash01(col, 31) * 3.0, z * 0.9, 32) - 0.5) * 0.1
    return macro + strand


def _tuft(ctx: Ctx, w: int = 4, h: int = 6) -> float:
    """
    Büschel wie Dachziegel: versetzte Reihen, jedes Büschel unten mit einer dunkleren, in der Mitte spitz herabhängenden Kante
    und ein wenig eigener Helligkeit – so wirkt das Fell zottig und geschichtet.
    """
    if ctx.face in ("top", "bottom"):
        return 0.0
    # die Spalten der Büschel sind unterschiedlich lang, und nicht jedes Büschel zeichnet seine Kante
    col0 = ctx.s // w
    hh = h + int(hash01(col0, ctx.cube.bone.name, 34) * 3)
    shift = int(hash01(col0, 36) * hh)
    row = (ctx.t + shift) // hh
    lt = (ctx.t + shift) % hh
    ls = ctx.s % w
    seed = hash01(row, col0, ctx.cube.bone.name, ctx.face, 35)
    v = (seed - 0.5) * 0.07
    if seed > 0.35:
        # die Spitze hängt in der Mitte eine Reihe tiefer: ein kleiner Winkel
        tip = hh - 1 if ls in (w // 2 - 1, w // 2) else hh - 2
        if lt == tip:
            v -= 0.09
        elif lt == tip - 1:
            v -= 0.02
    return v


def _fur_value(ctx: Ctx) -> float:
    v = 0.8 + _LIT[ctx.face] + _strands(ctx) + _tuft(ctx)
    # unten am Quader (und an den Unterseiten) leicht blaugrau verschattet, oben schneeweiß
    v -= rel_y(ctx) * 0.06 if ctx.face not in ("top", "bottom") else 0.0
    if ctx.face not in ("top", "bottom") and (ctx.s == 0 or ctx.s == ctx.w - 1):
        v -= 0.04                                                       # Kanten etwas dunkler: wirkt rund
    return v


def _fur(ctx: Ctx):
    return pick(ctx.pal["fur"], _fur_value(ctx))


def _mane(ctx: Ctx):
    """Länger und struppig: größere Büschel, helle Spitzen, die Unterkante in Zotteln."""
    if ctx.face not in ("top", "bottom") and ctx.t >= ctx.h - 2:
        if hash01(ctx.u, 0, 41) > (0.4 if ctx.t == ctx.h - 1 else 0.75):
            return (0, 0, 0, 0)
    v = 0.82 + _LIT[ctx.face] + _strands(ctx, 1.6) * 1.2 + _tuft(ctx, 5, 7) + (1.0 - rel_y(ctx)) * 0.04
    return pick(ctx.pal["fur"], v)


def _fringe(ctx: Ctx):
    """Zotteln: nur die Seiten, nach unten immer lückiger – lange Fransen, durch die das Fell darunter sieht."""
    if ctx.face in ("top", "bottom"):
        return (0, 0, 0, 0)
    ry = rel_y(ctx)
    # jede Franse (zwei Texel breit) endet in einer eigenen Länge
    lane = ctx.u // 2
    length = 0.5 + hash01(lane, ctx.cube.bone.name, ctx.cube.tag, 43) * 0.55
    if ry > length:
        return (0, 0, 0, 0)
    v = 0.84 + _LIT[ctx.face] + _strands(ctx, 2.0) - ry * 0.1
    if lane % 2 == 1:
        v -= 0.05                                                        # Strähne neben Strähne
    if ry > length - 0.1:
        v -= 0.1                                                         # das Ende der Franse wirft Schatten
    return pick(ctx.pal["fur"], v)


def _skin(ctx: Ctx, base: float = 0.62) -> tuple:
    x, y, z = ctx.world
    v = base + _LIT[ctx.face] * 0.8 + (noise3(x * 0.5, y * 0.5, z * 0.5, 51) - 0.5) * 0.1
    return pick(ctx.pal["skin"], v)


def _chest(ctx: Ctx):
    """Die Brust: zwei flache Wölbungen, das Fell darauf heller und kürzer."""
    if ctx.face != "front":
        return _fur(ctx)
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    v = 0.86 + _strands(ctx) + _tuft(ctx, 4, 5) * 0.7
    if abs(rs - 0.5) < 0.04:
        v -= 0.08                                                        # die Furche zwischen den Brustmuskeln
    return pick(ctx.pal["fur"], v)


def _face(ctx: Ctx):
    """Das flache Gesicht: dunkle Augenhöhlen, Falten unter den Augen."""
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if ctx.face != "front":
        return _skin(ctx, 0.55)
    v = 0.66
    if rt < 0.36 and (abs(rs - 0.3) < 0.19 or abs(rs - 0.7) < 0.19):
        v = 0.3                                                          # Augenhöhlen
    elif 0.42 < rt < 0.52 and (abs(rs - 0.3) < 0.14 or abs(rs - 0.7) < 0.14):
        v = 0.5                                                          # Falte unter dem Auge
    elif abs(rs - 0.5) < 0.08 and rt > 0.4:
        v = 0.74                                                         # Nasenrücken
    return mix(_skin(ctx, v), pick(ctx.pal["skin"], v), 0.5)


def _brow(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["skin"], 0.18)
    return pick(ctx.pal["fur"], _fur_value(ctx) - 0.04)


def _eye(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    if ctx.face == "front" and abs(rs - 0.5) < 0.2:
        col = pick(ctx.pal["eye"], 0.95)
    else:
        col = pick(ctx.pal["eye"], 0.6)
    ctx.glow = col
    return col


def _muzzle(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if ctx.face == "bottom":
        return pick(ctx.pal["mouth"], 0.3)                               # Gaumen
    if ctx.face == "front":
        if rt > 0.8:
            return pick(ctx.pal["mouth"], 0.15)                          # Oberlippe
        if rt < 0.42 and 0.22 < abs(rs - 0.5) * 2.0 < 0.62:
            return pick(ctx.pal["skin"], 0.12)                           # Nasenlöcher
        return _skin(ctx, 0.7 - rt * 0.12)
    if ctx.face == "top":
        return _skin(ctx, 0.74)
    if rt > 0.78:
        return pick(ctx.pal["mouth"], 0.2)                               # Mundwinkel
    return _skin(ctx, 0.6)


def _jaw(ctx: Ctx):
    if ctx.face == "top":
        x, y, z = ctx.world
        return pick(ctx.pal["mouth"], 0.55 + (noise3(x, y, z, 55) - 0.5) * 0.3)   # Zunge
    if ctx.face == "front" and rel_y(ctx) < 0.3:
        return pick(ctx.pal["mouth"], 0.2)                               # Unterlippe
    return _skin(ctx, 0.58)


def _tooth(ctx: Ctx):
    return pick(ctx.pal["tooth"], 0.8 - rel_y(ctx) * 0.35 + _LIT[ctx.face] * 0.6)


def _claw(ctx: Ctx):
    return pick(ctx.pal["claw"], 0.6 - rel_y(ctx) * 0.4 + _LIT[ctx.face] * 0.6)


def _hand(ctx: Ctx):
    """Der Handrücken trägt Fell, Handfläche und Fingerglieder sind nackt."""
    if ctx.cube.tag == "fingers":
        if ctx.face in ("front", "bottom"):
            seg = ctx.s % 4 == 3 if ctx.face == "front" else False
            return _skin(ctx, 0.42 if seg else 0.64)
        return _skin(ctx, 0.56)
    if ctx.face in ("bottom",):
        return _skin(ctx, 0.5)
    if ctx.face == "front":
        return _skin(ctx, 0.62) if rel_y(ctx) > 0.35 else _fur(ctx)
    return _fur(ctx)


def _foot(ctx: Ctx):
    if ctx.face == "bottom":
        return _skin(ctx, 0.4)
    if ctx.face == "front":
        return _skin(ctx, 0.6) if ctx.s % 5 != 4 else _skin(ctx, 0.42)
    if ctx.face == "top":
        return _fur(ctx) if (ctx.t + 0.5) / max(ctx.h, 1) > 0.25 else _skin(ctx, 0.66)
    return _fur(ctx) if rel_y(ctx) < 0.55 else _skin(ctx, 0.56)


def _ice(ctx: Ctx):
    """Eis: klar und kalt, an der Spitze und an den Kanten heller, mit einem Glanzlicht."""
    ry = rel_y(ctx)
    v = 0.5 + _LIT[ctx.face] * 1.2 + (ry * 0.3 if ctx.cube.tag == "icicle" else (1.0 - ry) * 0.3)
    if ctx.s == 0 and ctx.face in ("front", "west"):
        v += 0.25                                                        # Glanzkante
    v += (hash01(ctx.u, ctx.v, 57) - 0.5) * 0.12
    return pick(ctx.pal["ice"], v)


def materials(variant: str) -> dict:
    return {"fur": _fur, "mane": _mane, "fringe": _fringe, "chest": _chest, "face": _face, "brow": _brow, "eye": _eye,
            "muzzle": _muzzle, "jaw": _jaw, "tooth": _tooth, "claw": _claw, "hand": _hand, "foot": _foot, "ice": _ice}
