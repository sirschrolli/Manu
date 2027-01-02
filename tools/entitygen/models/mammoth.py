"""
Mammut (3.4.4): ein Wollhaarmammut, gut drei Blöcke hoch – ein hoher Buckel über den Schultern, der Rücken fällt zur Kruppe ab, der
gewaltige Kopf mit gewölbtem Schädel und einem Schopf dunkler Haare ist der höchste Punkt. Das Fell ist rotbraun und zottig, über
Buckel, Stirn und Brust länger und fast schwarz, um den Bauch und an den Wangen hängt es in langen Fransen. Die Ohren sind klein, der
Rüssel hängt behaart in drei Gliedern bis fast auf den Boden, die Stoßzähne schwingen in einem weiten Bogen nach vorn, außen und oben
und biegen die Spitzen nach innen. Die Beine sind Säulen mit runden Füßen und hellen Zehennägeln, der Schwanz kurz mit einer Quaste.

Gezähmt trägt es einen Sattel: eine rote Decke mit goldener Borte über dem Rücken, darauf ein ebener Sattel mit zwei Sitzen
hintereinander (eigene Knochen, die das Modell nur zeigt, wenn es sie trägt), und mit einer Truhe Packtaschen an den Flanken.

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
        "fur": _r("#26170c", "#382215", "#4c2f1b", "#623e23", "#7a4f2c", "#916136", "#a97443", "#c08b55", "#d4a26a"),
        "mane": _r("#120b06", "#1d120a", "#2a1a0f", "#382315", "#472d1b", "#583822", "#6a462b"),
        "skin": _r("#1e1713", "#2d241e", "#3d322a", "#4f4238", "#635347", "#786656"),
        "tusk": _r("#6a5434", "#927a52", "#b8a078", "#d6c49c", "#eadcbc", "#f8f1de"),
        "nail": _r("#8a7c60", "#b4a684", "#d8ccac", "#efe6cc"),
        "eye": _r("#070403", "#1a110c", "#352419", "#5e4634", "#cdb89c"),
        "leather": _r("#22130a", "#331c0e", "#482714", "#5e341b", "#764325", "#8c5330"),
        "wood": _r("#3a2414", "#523420", "#6c472c", "#86593a", "#a06d48"),
        "blanket": _r("#3c0b0b", "#5c1212", "#841c1c", "#a82828", "#c8403a", "#dc5c4c"),
        "gold": _r("#6e5012", "#9a7420", "#c89a2e", "#e8c45a", "#f6e08e"),
        "metal": _r("#38383c", "#56565c", "#7a7a82", "#a2a2aa", "#cacad2"),
        "rope": _r("#4a3a22", "#6e5a38", "#94804e", "#b8a46a", "#d8c890"),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.04, "back": -0.06, "bottom": -0.2}

# Die Stoßzähne: Glieder (Länge, Dicke, Drehung gegen das vorige Glied in Grad – nickend, gierend, rollend), von der Wurzel zur Spitze.
# Der Bogen: erst nach unten, vorn und außen, dann nach vorn und oben, die Spitzen nach innen.
_TUSK = (
    ("tusk", 7.5, 3.2, (-22.0, 0.0, -22.0)),
    ("tusk_a", 6.5, 3.0, (-32.0, 0.0, 4.0)),
    ("tusk_mid", 6.5, 2.7, (-36.0, 0.0, 8.0)),
    ("tusk_b", 5.5, 2.4, (-38.0, 0.0, 12.0)),
    ("tusk_tip", 5.0, 2.0, (-34.0, 0.0, 16.0)),
)


def build() -> Model:
    m = Model("mammoth", 256, 256)
    m.tex_res = 2

    # der Leib (Drehpunkt 22 Pixel über dem Boden): hohe Schultern, der Rücken fällt zur Kruppe ab; Buckel und Rückenkamm dunkel und
    # lang behaart, dazu der lange Behang um Brust und Bauch
    m.bone("body", pivot=(0, 2, 2))
    m.cube("body", (-11.5, -24.0, -18.0), (23, 28, 17), "fur", tag="shoulder")
    m.cube("body", (-11.0, -20.5, -2.0), (22, 24.5, 11), "fur", tag="middle")
    m.cube("body", (-10.5, -17.0, 8.0), (21, 21, 11), "fur", tag="rump")
    m.cube("body", (-8.5, -27.0, -16.0), (17, 3.5, 13), "mane", tag="hump")
    m.cube("body", (-7.0, -23.5, -4.0), (14, 3.5, 9), "mane", tag="ridge")
    m.cube("body", (-12.2, 2.0, -18.6), (24.4, 9, 37.0), "fringe", tag="skirt")
    m.cube("body", (-11.0, -18.0, -19.2), (22, 24, 1.4), "mane", tag="chest")
    m.cube("body", (-11.0, 4.0, -19.2), (22, 8, 1.4), "fringe", tag="beard")

    # der Kopf: gewölbter Schädel mit dunklem Schopf, Stirnhaar über den kleinen Augen, an den Wangen lange Haare; vorn wölbt sich die
    # Wurzel des Rüssels
    m.bone("head", "body", pivot=(0, -15.0, -17.0), rotation=(14, 0, 0))
    m.cube("head", (-8.0, -11.0, -11.0), (16, 17, 12), "fur", tag="skull")
    m.cube("head", (-7.0, -14.5, -10.5), (14, 4.0, 11.0), "mane", tag="dome")
    m.cube("head", (-5.0, -16.3, -8.5), (10, 2.0, 7.0), "mane", tag="crown")
    m.cube("head", (-7.8, -11.4, -11.6), (15.6, 3.0, 0.8), "mane", tag="brow")
    m.cube("head", (-9.0, -5.0, -9.6), (1.4, 12, 9.5), "fringe", tag="cheek")
    m.cube("head", (7.6, -5.0, -9.6), (1.4, 12, 9.5), "fringe", tag="cheek")
    m.cube("head", (-4.5, 0.0, -13.0), (9, 7, 2.6), "fur", tag="muzzle")
    m.cube("head", (-2.5, 6.0, -9.5), (5, 2, 4), "skin", tag="lip")
    for sx in (1, -1):
        # die kleinen Augen sitzen an den vorderen Ecken des Schädels: von vorn wie von der Seite zu sehen
        x0 = 6.0 if sx > 0 else -8.2
        m.cube("head", (x0, -4.6, -11.2), (2.2, 1.8, 2.2), "eye")
    for side, sx in (("l", 1), ("r", -1)):
        m.bone(f"ear_{side}", "head", pivot=(7.7 * sx, -6.5, -3.0), rotation=(0, 16 * sx, 10 * sx))
        m.cube(f"ear_{side}", (0.0 if sx > 0 else -1.6, -3.0, -6.0), (1.6, 7, 6), "ear")

    # der Rüssel in drei Gliedern, behaart, quer gefurcht, die Spitze ein wenig nach vorn eingerollt
    m.bone("trunk", "head", pivot=(0, 5.0, -11.0), rotation=(6, 0, 0))
    m.cube("trunk", (-3.5, -1.0, -3.5), (7, 10, 7), "trunk")
    m.bone("trunk_mid", "trunk", pivot=(0, 8.5, 0), rotation=(5, 0, 0))
    m.cube("trunk_mid", (-3.0, 0.0, -3.0), (6, 8.5, 6), "trunk")
    m.bone("trunk_tip", "trunk_mid", pivot=(0, 8.0, 0), rotation=(-24, 0, 0))
    m.cube("trunk_tip", (-2.5, 0.0, -2.5), (5, 7, 5), "trunk")
    m.cube("trunk_tip", (-2.7, 6.0, -2.7), (5.4, 1.6, 5.4), "trunk", tag="tip")

    # die Stoßzähne: fünf Glieder in einem weiten Bogen; um die Wurzel ein Kranz aus Fell
    for side, sx in (("l", 1), ("r", -1)):
        m.cube("head", (3.0 if sx > 0 else -6.6, 3.0, -12.0), (3.6, 4.0, 3.6), "fur", tag="socket")
        parent = "head"
        pivot = (4.8 * sx, 5.0, -10.4)
        for k, (part, length, thick, (rx, ry, rz)) in enumerate(_TUSK):
            name = f"{part}_{side}" if part in ("tusk",) else f"tusk_{side}_{part.split('_')[1]}"
            m.bone(name, parent, pivot=pivot, rotation=(rx, ry * sx, rz * sx))
            m.cube(name, (-thick / 2, -0.4, -thick / 2), (thick, length + 0.4, thick), "tusk", tag=f"t{k}")
            parent = name
            pivot = (0, length - 0.2, 0)

    # der kurze Schwanz mit Quaste
    m.bone("tail", "body", pivot=(0, -13.0, 19.0), rotation=(24, 0, 0))
    m.cube("tail", (-1.5, 0.0, -1.2), (3, 8, 2.4), "fur")
    m.cube("tail", (-2.0, 7.0, -1.6), (4, 4, 3.2), "mane", tag="tuft")

    # Sattel (nur gesattelt): hoch oben auf dem Buckel, damit der Reiter über den Kopf hinweg sieht – die rote Decke mit goldener Borte
    # liegt über Buckel und Schultern und fällt zu beiden Seiten herab; der vordere Sitz auf dem Buckel mit einem Knauf, der hintere auf
    # dem Rückenkamm mit einer Lehne; Gurte um die Schultern
    m.bone("saddle", "body", pivot=(0, 0, 0))
    m.cube("saddle", (-9.1, -27.6, -16.4), (18.2, 1.0, 13.8), "blanket")
    for sx in (1, -1):
        m.cube("saddle", (9.1 if sx > 0 else -12.1, -24.6, -16.4), (3.0, 1.0, 13.8), "blanket")
        m.cube("saddle", (11.6 if sx > 0 else -12.2, -24.0, -16.4), (0.6, 10.0, 13.8), "blanket", tag="side")
    m.cube("saddle", (-7.6, -24.1, -3.0), (15.2, 1.0, 8.5), "blanket")
    m.cube("saddle", (-6.0, -29.2, -13.5), (12, 1.6, 9.5), "leather", tag="seat")
    m.cube("saddle", (-3.5, -31.6, -14.0), (7, 2.8, 1.8), "leather", tag="pommel")
    m.cube("saddle", (-5.0, -31.0, -4.4), (10, 2.4, 1.8), "leather", tag="cantle")
    m.cube("saddle", (-6.0, -25.7, -2.6), (12, 1.6, 7.6), "leather", tag="seat")
    m.cube("saddle", (-5.0, -27.8, 4.6), (10, 2.4, 1.8), "leather", tag="cantle")
    for sx in (1, -1):
        x0 = 11.6 if sx > 0 else -12.2
        m.cube("saddle", (x0 + 0.6 * sx, -14.0, -13.0), (0.6, 17.0, 1.2), "leather", tag="girth")
        m.cube("saddle", (x0 + 0.6 * sx, -14.0, -6.5), (0.6, 17.0, 1.2), "leather", tag="girth")
        m.cube("saddle", (x0 + 0.5 * sx, -14.4, -13.2), (0.8, 1.4, 1.6), "metal")

    # Packtaschen (nur mit Truhe): zwei große Ledertaschen an den Flanken, über den Rücken verschnürt
    m.bone("bags", "body", pivot=(0, 0, 0))
    for sx in (1, -1):
        x0 = 12.3 if sx > 0 else -17.8
        m.cube("bags", (x0, -16.0, 0.5), (5.5, 12, 14), "bag")
        m.cube("bags", (x0 - 0.3 if sx < 0 else x0, -16.6, 0.1), (5.8, 3, 14.8), "leather", tag="flap")
        m.cube("bags", (x0 + 1.8, -10.0, -0.1), (1.8, 1.8, 0.3), "metal", tag="buckle")
        m.cube("bags", (x0 + 1.8, -10.0, 14.6), (1.8, 1.8, 0.3), "metal", tag="buckle")
    m.cube("bags", (-12.6, -21.6, 7.0), (25.2, 0.8, 1.4), "rope")

    # die Beine: Säulen mit zottigen Knien, runde Füße mit hellen Zehennägeln
    for side, sx in (("left", 1), ("right", -1)):
        for end, z, top in (("front", -10.0, 2.0), ("hind", 13.0, 4.0)):
            leg = f"{side}_{end}_leg"
            m.bone(leg, pivot=(6.8 * sx, top, z))
            m.cube(leg, (-4.5, 0.0, -4.5), (9, 24 - top - 2.5, 9), "fur", tag="leg")
            m.cube(leg, (-5.1, 3.0, -5.1), (10.2, 8, 10.2), "fringe", tag="knee")
            m.cube(leg, (-5.0, 24 - top - 3.0, -5.0), (10, 3, 10), "foot")
            for dx in (-3.0, -0.5, 2.0):
                m.cube(leg, (dx, 24 - top - 2.2, -5.6), (1.6, 1.6, 0.8), "nail")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _strands(ctx: Ctx, long: float = 1.0) -> float:
    """Fell: große, weiche Helligkeitsflächen, darin lange, senkrechte Strähnen."""
    x, y, z = ctx.world
    macro = (noise3(x * 0.1, y * 0.1, z * 0.1, 60) - 0.5) * 0.18
    across = z if ctx.face in ("west", "east") else x
    lane = math.floor(across * 1.2)
    strand = (noise3(lane * 0.7, y * 0.12 / long + hash01(lane, 61) * 3.0, 0.5, 62) - 0.5) * 0.3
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
    v = (seed - 0.5) * 0.1
    if seed > 0.25:
        tip = hh - 1 if ls in (w // 2 - 1, w // 2) else hh - 2
        if lt == tip:
            v -= 0.14
        elif lt == tip - 1:
            v -= 0.04
        elif lt == 0:
            v += 0.06
    return v


def _fur_value(ctx: Ctx) -> float:
    v = 0.6 + _LIT[ctx.face] + _strands(ctx) + _tuft(ctx)
    if ctx.face not in ("top", "bottom"):
        v -= rel_y(ctx) * 0.1
        if ctx.s == 0 or ctx.s == ctx.w - 1:
            v -= 0.05
    if ctx.cube.tag in ("skull", "muzzle", "socket"):
        v -= 0.04
    return v


def _fur(ctx: Ctx):
    return pick(ctx.pal["fur"], _fur_value(ctx))


def _mane(ctx: Ctx):
    """Lang und fast schwarz über Buckel, Schopf und Brust; die Unterkante hängt in Zotteln."""
    if ctx.face not in ("top", "bottom") and ctx.t >= ctx.h - 2:
        if hash01(ctx.u, 0, 71) > (0.4 if ctx.t == ctx.h - 1 else 0.75):
            return (0, 0, 0, 0)
    if ctx.face in ("top", "bottom"):
        # von oben: verfilzte Locken, keine Streifen
        x, y, z = ctx.world
        curl = (noise3(x * 0.45, y * 0.45, z * 0.45, 72) - 0.5) * 0.3 + (hash01(ctx.u // 2, ctx.v // 2, 74) - 0.5) * 0.12
        return pick(ctx.pal["mane"], 0.6 + _LIT[ctx.face] + curl)
    v = 0.55 + _LIT[ctx.face] + _strands(ctx, 1.8) * 1.3 + _tuft(ctx, 5, 9) + (1.0 - rel_y(ctx)) * 0.08
    return pick(ctx.pal["mane"], v)


def _fringe(ctx: Ctx):
    """Fransen: nur die Seiten, nach unten immer lückiger – lange Haare, durch die die Beine sehen."""
    if ctx.face in ("top", "bottom"):
        return (0, 0, 0, 0)
    ry = rel_y(ctx)
    lane = ctx.u // 2
    length = 0.45 + hash01(lane, ctx.cube.bone.name, ctx.cube.tag, 73) * 0.55
    if ry > length:
        return (0, 0, 0, 0)
    v = 0.52 + _LIT[ctx.face] + _strands(ctx, 2.2) * 1.2 - ry * 0.16
    if lane % 2 == 1:
        v -= 0.07
    if ry > length - 0.12:
        v -= 0.12
    if ctx.cube.tag in ("beard", "cheek"):
        v -= 0.08
    return pick(ctx.pal["fur"], v)


def _skin(ctx: Ctx, base: float = 0.5) -> tuple:
    x, y, z = ctx.world
    return pick(ctx.pal["skin"], base + _LIT[ctx.face] * 0.8 + (noise3(x * 0.6, y * 0.6, z * 0.6, 75) - 0.5) * 0.14)


def _skin_plain(ctx: Ctx):
    return _skin(ctx, 0.35)


def _trunk(ctx: Ctx):
    """Der Rüssel: behaart wie der Kopf, quer gefurcht; nach unten wird das Haar kürzer und die Haut dunkler; an der Spitze die Nasenlöcher."""
    if ctx.cube.tag == "tip":
        if ctx.face == "bottom":
            rs = (ctx.s + 0.5) / max(ctx.w, 1)
            rt = (ctx.t + 0.5) / max(ctx.h, 1)
            if 0.3 < rt < 0.7 and (abs(rs - 0.32) < 0.1 or abs(rs - 0.68) < 0.1):
                return pick(ctx.pal["skin"], 0.0)
        return _skin(ctx, 0.32)
    depth = {"trunk": 0.0, "trunk_mid": 0.5, "trunk_tip": 1.0}.get(ctx.cube.bone.name, 0.0) + rel_y(ctx) * 0.4
    groove = ctx.face != "bottom" and ctx.t % 3 == 2
    v = 0.5 + _LIT[ctx.face] + _strands(ctx, 0.6) * 0.8 - depth * 0.16 - (0.12 if groove else 0.0)
    col = pick(ctx.pal["fur"], v)
    if depth > 0.8:
        col = mix(col, _skin(ctx, 0.4), min(1.0, (depth - 0.8) * 1.6))
    return col


def _tusk(ctx: Ctx):
    """Elfenbein: an der Wurzel gelblich und dunkler, zur Spitze hell; feine Ringe."""
    k = int(ctx.cube.tag[1:]) if ctx.cube.tag and ctx.cube.tag.startswith("t") else 0
    stage = (k + rel_y(ctx)) / 5.0
    v = 0.4 + stage * 0.55 + _LIT[ctx.face] * 0.8
    if ctx.t % 5 == 0 and ctx.face not in ("top", "bottom"):
        v -= 0.05
    return pick(ctx.pal["tusk"], v)


def _eye(ctx: Ctx):
    """Ein kleines, dunkles Auge mit einem hellen Glanzpunkt; oben und unten das Fell des Lids."""
    if ctx.face in ("top", "bottom", "back"):
        return pick(ctx.pal["fur"], _fur_value(ctx) - 0.1)
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if rt < 0.45 and 0.3 < rs < 0.7 and ctx.face == "front":
        return pick(ctx.pal["eye"], 0.85)                                  # Glanz
    if ctx.face in ("west", "east") and rt < 0.45 and rs < 0.4:
        return pick(ctx.pal["eye"], 0.85)
    return pick(ctx.pal["eye"], 0.1)


def _ear(ctx: Ctx):
    """Kleine, behaarte Ohren; vorn die dunkle Haut der Muschel mit einem Rand aus Fell."""
    if ctx.face == "front" and 0 < ctx.t < ctx.h - 1:
        return _skin(ctx, 0.36)
    return pick(ctx.pal["fur"], _fur_value(ctx) - 0.05)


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


def _wood(ctx: Ctx):
    x, y, z = ctx.world
    grain = (noise3(x * 0.2, y * 1.5, z * 0.2, 85) - 0.5) * 0.2
    v = 0.5 + _LIT[ctx.face] + grain
    if ctx.face not in ("top", "bottom") and (ctx.t == 0 or ctx.t == ctx.h - 1):
        v -= 0.1
    return pick(ctx.pal["wood"], v)


def _blanket(ctx: Ctx):
    """Die Satteldecke: rote Wolle mit goldener Borte und einem Rautenband."""
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    edge = min(rs, 1.0 - rs, rt, 1.0 - rt)
    if ctx.face in ("top", "west", "east") and edge < 0.06:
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
            "nail": _nail, "skin": _skin_plain, "leather": _leather, "wood": _wood, "blanket": _blanket, "bag": _bag, "metal": _metal,
            "rope": _rope}
