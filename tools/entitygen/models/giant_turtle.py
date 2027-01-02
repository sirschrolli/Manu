"""
Riesenschildkröte (3.4.5): eine gewaltige Meeresschildkröte, gut drei Blöcke lang, die Flossen weiter ausgebreitet als ein Haus breit.
Der Panzer ist eine flache, gestufte Kuppel aus großen Platten – eine Reihe Rückenschilde in der Mitte, je vier Flankenschilde, ein
Kranz kleiner Randschilde –, olivbraun mit hellen Wachstumsringen, darauf Seepocken und ein Hauch Algen. Haut grau-oliv mit großen,
hell gesäumten Schuppen; der Kopf mit hakigem Hornschnabel und kleinen, dunklen Augen; vorn lange, flügelartige Flossen in zwei
Gliedern, hinten kurze Ruderflossen, ein kurzer Schwanz. Der Bauchpanzer ist hell und in Felder geteilt.

Gezähmt trägt sie einen Sattel: eine türkise Decke mit goldener Borte auf dem Panzer, darauf zwei Sitze hintereinander, mit Gurten
über die Panzerflanken (eigener Knochen, den das Modell nur zeigt, wenn sie gesattelt ist).

Knochen (für GiantTurtleModel in Java): body (mit head → jaw, tail, saddle, den Flossen left_flipper → left_flipper_tip,
right_flipper → right_flipper_tip, left_rear_flipper, right_rear_flipper).
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, Voronoi3D, hash01, hexc, mix, noise3, pick, rel_y


def _r(*cols: str):
    return [hexc(c) for c in cols]


PALETTES = {
    "giant_turtle": {
        "shell": _r("#30271a", "#423520", "#554528", "#6a5631", "#7f683b", "#957c46", "#aa8f52", "#bea362", "#d0b673"),
        "skin": _r("#262c22", "#333b2d", "#424b3a", "#525c47", "#636f56", "#768366", "#8a9778"),
        "scale": _r("#7f7a52", "#9a9463", "#b2ab76", "#c8c18a", "#dcd59f"),
        "plastron": _r("#5e5236", "#7a6c47", "#968858", "#b2a46c", "#cabd84", "#ddd29c"),
        "beak": _r("#2a241a", "#3c3324", "#524631", "#6a5b40", "#857252", "#a08b66"),
        "barnacle": _r("#5c5a54", "#7e7b72", "#a29e94", "#c2beb2", "#dedacd"),
        "algae": _r("#1f3a1a", "#2c4f24", "#3b6630", "#4e7e3d"),
        "eye": _r("#050505", "#15100c", "#2e231a", "#c9b994"),
        "leather": _r("#22130a", "#331c0e", "#482714", "#5e341b", "#764325", "#8c5330"),
        "cloth": _r("#0b2e30", "#114245", "#18595b", "#1f7270", "#2b8c87", "#3ea69e"),
        "gold": _r("#6e5012", "#9a7420", "#c89a2e", "#e8c45a", "#f6e08e"),
        "metal": _r("#38383c", "#56565c", "#7a7a82", "#a2a2aa", "#cacad2"),
        "rope": _r("#4a3a22", "#6e5a38", "#94804e", "#b8a46a", "#d8c890"),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.04, "back": -0.06, "bottom": -0.18}
_SCALES = Voronoi3D(3.3, 151)
_HEAD_SCALES = Voronoi3D(3.6, 152)


def build() -> Model:
    m = Model("giant_turtle", 256, 256)
    m.tex_res = 2

    # der Leib (Drehpunkt 10 Pixel über dem Boden): der Panzer als flache, gestufte Kuppel mit überstehendem Rand, darunter der
    # Bauchpanzer, hinten der kurze Schwanz
    m.bone("body", pivot=(0, 14, 0))
    m.cube("body", (-15.0, -6.0, -17.0), (30, 6, 34), "shell", tag="main")
    m.cube("body", (-11.5, -9.0, -13.5), (23, 3, 27), "shell", tag="upper")
    m.cube("body", (-7.0, -10.6, -9.5), (14, 1.6, 19), "shell", tag="crown")
    m.cube("body", (-16.0, -1.6, -18.0), (32, 2.0, 36), "shell", tag="rim")
    m.cube("body", (-12.5, 0.4, -14.5), (25, 3.4, 29), "plastron")
    m.bone("tail", "body", pivot=(0, 1.0, 17.0), rotation=(-12, 0, 0))
    m.cube("tail", (-2.0, -1.5, -1.0), (4, 3, 6), "skin", tag="tail")
    m.cube("tail", (-1.2, -0.9, 4.6), (2.4, 2, 3), "skin", tag="tail")

    # der Kopf auf dem dicken Hals: große Kopfschilde, seitlich die kleinen Augen, vorn der Hakenschnabel, darunter der Unterkiefer
    m.bone("head", "body", pivot=(0, -1.0, -16.0), rotation=(5, 0, 0))
    m.cube("head", (-4.5, -3.5, -6.0), (9, 7, 7), "skin", tag="neck")
    m.cube("head", (-4.5, -6.5, -12.5), (9, 6.5, 7.5), "head", tag="skull")
    m.cube("head", (-3.5, -7.2, -11.8), (7, 0.7, 6.0), "head", tag="crown")
    m.cube("head", (-4.8, -3.0, -12.0), (9.6, 3.0, 5.0), "head", tag="cheek")
    m.cube("head", (-3.5, -4.8, -15.2), (7, 4.6, 2.8), "head", tag="snout")
    m.cube("head", (-2.5, -3.0, -16.6), (5, 2.8, 1.5), "beak", tag="upper")
    m.cube("head", (-1.0, -0.6, -17.0), (2.0, 1.2, 0.5), "beak", tag="hook")
    for sx in (1, -1):
        # die Augen an den vorderen Ecken des Schädels: von vorn wie von der Seite zu sehen
        m.cube("head", (3.4 if sx > 0 else -4.8, -5.4, -12.7), (1.4, 2.0, 2.4), "eye")
    m.bone("jaw", "head", pivot=(0, 1.0, -9.0))
    m.cube("jaw", (-3.6, -0.4, -6.0), (7.2, 2.0, 6.0), "skin", tag="chin")
    m.cube("jaw", (-2.2, -0.3, -6.6), (4.4, 1.4, 1.0), "beak", tag="lower")

    # die Vorderflossen: lang und flügelartig in zwei Gliedern, nach hinten geschwungen
    for side, sx in (("left", 1), ("right", -1)):
        m.bone(f"{side}_flipper", "body", pivot=(13.0 * sx, -1.0, -10.0), rotation=(0, -24 * sx, 6 * sx))
        m.cube(f"{side}_flipper", (0.0 if sx > 0 else -11.0, -1.3, -4.5), (11, 2.6, 9), "flipper", tag="inner")
        m.bone(f"{side}_flipper_tip", f"{side}_flipper", pivot=(10.5 * sx, 0.0, 0.0), rotation=(0, -14 * sx, 0))
        m.cube(f"{side}_flipper_tip", (0.0 if sx > 0 else -10.0, -1.0, -3.6), (10, 2.0, 7), "flipper", tag="outer")
        m.cube(f"{side}_flipper_tip", (9.5 if sx > 0 else -13.5, -0.8, -2.6), (4, 1.6, 4.6), "flipper", tag="tip")
        # die Hinterflossen: kurze, breite Ruder
        m.bone(f"{side}_rear_flipper", "body", pivot=(11.0 * sx, -0.5, 13.0), rotation=(0, 32 * sx, 6 * sx))
        m.cube(f"{side}_rear_flipper", (0.0 if sx > 0 else -10.0, -1.0, -3.8), (10, 2.0, 7.6), "flipper", tag="rear")

    # Sattel (nur gesattelt): türkise Decke mit goldener Borte auf dem Panzer, zwei Sitze hintereinander mit Knauf und Lehne, Gurte
    # über die Flanken
    m.bone("saddle", "body", pivot=(0, 0, 0))
    m.cube("saddle", (-9.5, -11.4, -8.0), (19, 0.8, 18), "cloth")
    for sx in (1, -1):
        m.cube("saddle", (9.5 if sx > 0 else -11.8, -10.2, -8.0), (2.3, 0.8, 18), "cloth", tag="drape")
        m.cube("saddle", (11.6 if sx > 0 else -12.1, -9.6, -8.0), (0.5, 3.6, 18), "cloth", tag="side")
    m.cube("saddle", (-5.0, -12.8, -6.0), (10, 1.6, 7.5), "leather", tag="seat")
    m.cube("saddle", (-3.0, -15.0, -6.6), (6, 2.4, 1.4), "leather", tag="pommel")
    m.cube("saddle", (-5.0, -12.8, 2.5), (10, 1.6, 7.0), "leather", tag="seat")
    m.cube("saddle", (-4.5, -14.8, 1.6), (9, 2.0, 1.2), "leather", tag="cantle")
    m.cube("saddle", (-4.5, -15.2, 9.0), (9, 2.6, 1.4), "leather", tag="cantle")
    for sx in (1, -1):
        for z in (-3.0, 6.0):
            m.cube("saddle", (15.0 if sx > 0 else -15.6, -6.2, z), (0.6, 6.4, 1.2), "rope", tag="strap")
        m.cube("saddle", (15.1 if sx > 0 else -15.9, -6.6, -3.2), (0.8, 1.2, 1.6), "metal")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _scute(x: float, z: float):
    """Die Platte des Panzers an dieser Stelle (von oben gesehen): (Kennung, Abstand zur Fuge in Pixeln, Ring 0..1)."""
    ax = abs(x)
    side = 1 if x >= 0 else -1
    if abs(z) > 15.0 or ax >= 13.0:
        # Randschilde: ein Kranz kleiner Platten rundherum (über den Umfang geteilt)
        perim = z if ax >= 13.0 else x
        step = 3.6
        k = math.floor((perim + 40.0) / step)
        a = (perim + 40.0) - k * step
        d = min(a, step - a)
        if ax >= 13.0:
            inner = ax - 13.0
        else:
            inner = abs(z) - 15.0
        d = min(d, max(0.0, inner))
        ring = abs(a / step * 2.0 - 1.0)
        return ("rand", k, side, z > 0), d, ring
    if ax < 5.5:
        z0, step, n, x0, x1 = -15.0, 6.0, 5, -5.5, 5.5
        kind = "ruecken"
    else:
        z0, step, n = -15.0, 7.5, 4
        x0, x1 = (5.5, 13.0) if x > 0 else (-13.0, -5.5)
        kind = "flanke"
    k = max(0, min(n - 1, int((z - z0) // step)))
    za, zb = z0 + k * step, z0 + (k + 1) * step
    d = min(z - za, zb - z, x - x0, x1 - x)
    u = (x - x0) / (x1 - x0) * 2.0 - 1.0
    v = (z - za) / step * 2.0 - 1.0
    ring = max(abs(u), abs(v))
    return (kind, k, side if kind == "flanke" else 0), d, ring


def _barnacles(ctx: Ctx):
    """Seepocken in wenigen kleinen Kolonien: graue Pünktchen mit dunklem Loch."""
    x, y, z = ctx.world
    if noise3(x * 0.28, y * 0.28, z * 0.28, 140) < 0.76:
        return None
    if hash01(ctx.u // 2, ctx.v // 2, 141) < 0.6:
        return None
    if ctx.u % 2 == 0 and ctx.v % 2 == 0:
        return pick(ctx.pal["barnacle"], 0.1)
    return pick(ctx.pal["barnacle"], 0.45 + _LIT[ctx.face] + hash01(ctx.u, ctx.v, 142) * 0.25)


def _shell(ctx: Ctx):
    """Panzer: große olivbraune Platten mit hellen Nähten, dunklen Strahlen und hellen Wachstumsringen; Seepocken, ein Hauch Algen."""
    x, y, z = ctx.world
    if ctx.face == "bottom":
        return pick(ctx.pal["shell"], 0.22)
    if ctx.face == "top":
        key, d, ring = _scute(x, z)
    else:
        # an den Seiten: die Randschilde, senkrecht geteilt
        along = z if ctx.face in ("west", "east") else x
        k = math.floor((along + 40.0) / 6.0)
        a = (along + 40.0) - k * 6.0
        d = min(a, 6.0 - a) + 0.2
        key, ring = ("seite", k, ctx.face), 1.0 - rel_y(ctx)
    barn = _barnacles(ctx)
    if barn is not None and ctx.cube.tag != "crown":
        return barn
    if d < 0.45:
        if ctx.face != "top":
            return pick(ctx.pal["shell"], 0.62 + _LIT[ctx.face] - rel_y(ctx) * 0.14)   # dezente Naht an den Seiten
        return pick(ctx.pal["scale"], 0.3 + _LIT[ctx.face])                         # helle Naht
    tone = (hash01(*key, 143) - 0.5) * 0.12
    v = 0.52 + tone + _LIT[ctx.face] + _n(ctx, 0.6, 144) * 0.08
    if ctx.face == "top":
        # dunkle Strahlen, die vom hinteren Rand jeder Platte ausgehen
        ang = math.atan2(x * 0.6, z + 30.0)
        if math.sin(ang * 60.0 + hash01(*key, 147) * 6.0) > 0.55:
            v -= 0.1
        if 0.55 < ring < 0.66:
            v += 0.09                                                               # Wachstumsring
        if d < 1.1:
            v -= 0.06
    else:
        v -= rel_y(ctx) * 0.14
    col = pick(ctx.pal["shell"], v)
    if _n(ctx, 0.22, 145) > 0.22 and z > -2:
        col = mix(col, pick(ctx.pal["algae"], 0.5 + _n(ctx, 1.2, 146)), 0.35)         # ein Hauch Algen
    return col


def _scaled(ctx: Ctx, cells: Voronoi3D, base: float = 0.42, seam: float = 0.16):
    """Die typische Haut der Meeresschildkröten: dunkle, oliv-graue Schuppen, jede hell gesäumt."""
    x, y, z = ctx.world
    val, edge = cells(x, y, z)
    if edge < seam:
        return pick(ctx.pal["scale"], 0.2 + _LIT[ctx.face] + val * 0.15)             # heller Saum
    v = base + (val - 0.5) * 0.18 + _LIT[ctx.face] + _n(ctx, 0.5, 150) * 0.05
    return pick(ctx.pal["skin"], v)


def _skin(ctx: Ctx):
    """Haut: dunkle Schuppen mit hellen Säumen; unten hell und gelblich."""
    if ctx.face == "bottom":
        return pick(ctx.pal["scale"], 0.5 + _n(ctx, 0.8, 153) * 0.2)
    return _scaled(ctx, _SCALES)


def _head(ctx: Ctx):
    """Der Kopf: große Kopfschilde mit hellen Säumen; unten hell."""
    if ctx.face == "bottom":
        return pick(ctx.pal["scale"], 0.55)
    return _scaled(ctx, _HEAD_SCALES, base=0.45, seam=0.2)


def _flipper(ctx: Ctx):
    """Flossen: Schuppen mit hellen Säumen, die Vorderkante heller; unten gelblich."""
    if ctx.face == "bottom":
        return pick(ctx.pal["scale"], 0.45 + _n(ctx, 0.9, 154) * 0.18)
    if ctx.face == "front":
        return pick(ctx.pal["scale"], 0.5 + _n(ctx, 1.0, 158) * 0.2)
    return _scaled(ctx, _SCALES, base=0.4 if ctx.face != "back" else 0.34)


def _plastron(ctx: Ctx):
    """Bauchpanzer: hell, in Felder geteilt (eine Mittelnaht, Quernähte)."""
    x, y, z = ctx.world
    if ctx.face != "bottom":
        return pick(ctx.pal["plastron"], 0.3 + _LIT[ctx.face] - rel_y(ctx) * 0.1)
    if abs(x) < 0.5 or any(abs(z - s) < 0.5 for s in (-9.0, -2.0, 5.0, 11.0)):
        return pick(ctx.pal["plastron"], 0.12)
    return pick(ctx.pal["plastron"], 0.55 + _n(ctx, 0.7, 155) * 0.16)


def _beak(ctx: Ctx):
    v = 0.4 + _LIT[ctx.face] + (1.0 - rel_y(ctx)) * 0.15 + _n(ctx, 1.2, 156) * 0.08
    if ctx.cube.tag == "hook" and ctx.face == "front":
        v += 0.1
    return pick(ctx.pal["beak"], v)


def _eye(ctx: Ctx):
    """Ein dunkles Auge mit einem Glanzpunkt, oben und unten ein Lid aus Haut."""
    if ctx.face in ("top", "bottom", "back"):
        return _scaled(ctx, _HEAD_SCALES, base=0.45, seam=0.2)
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if rt < 0.45 and 0.3 < rs < 0.7:
        return pick(ctx.pal["eye"], 0.95)                                           # Glanz
    return pick(ctx.pal["eye"], 0.1)


def _ring(ctx: Ctx):
    """Der helle Ring kleiner Schuppen um das Auge."""
    return pick(ctx.pal["scale"], 0.12 + _LIT[ctx.face] + hash01(ctx.u, ctx.v, 159) * 0.15)


def _leather(ctx: Ctx):
    x, y, z = ctx.world
    v = 0.5 + _LIT[ctx.face] + (noise3(x * 0.5, y * 0.5, z * 0.5, 81) - 0.5) * 0.16
    if ctx.face not in ("top", "bottom") and (ctx.s == 0 or ctx.s == ctx.w - 1 or ctx.t == 0 or ctx.t == ctx.h - 1):
        v -= 0.12
    if ctx.cube.tag == "seat" and ctx.face == "top" and (ctx.s + ctx.t) % 6 == 0:
        v -= 0.08
    return pick(ctx.pal["leather"], v)


def _cloth(ctx: Ctx):
    """Die Satteldecke: türkise Wolle mit goldener Borte, am herabhängenden Rand Wellen."""
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    edge = min(rs, 1.0 - rs, rt, 1.0 - rt)
    if ctx.face in ("top", "west", "east") and edge < 0.07:
        return pick(ctx.pal["gold"], 0.6 + _LIT[ctx.face])
    if ctx.cube.tag == "side" and ctx.face in ("west", "east") and rt > 0.6:
        wave = int(2.0 + 1.5 * math.sin(ctx.s * 0.9))
        if ctx.t >= ctx.h - wave:
            return pick(ctx.pal["gold"], 0.7)
    x, y, z = ctx.world
    v = 0.55 + _LIT[ctx.face] + (noise3(x * 0.8, y * 0.8, z * 0.8, 157) - 0.5) * 0.14
    return pick(ctx.pal["cloth"], v)


def _metal(ctx: Ctx):
    return pick(ctx.pal["metal"], 0.6 + _LIT[ctx.face] + (0.2 if ctx.s == 0 else 0.0))


def _rope(ctx: Ctx):
    return pick(ctx.pal["rope"], 0.55 + _LIT[ctx.face] + (0.15 if (ctx.s + ctx.t) % 3 == 0 else -0.05))


def materials(variant: str) -> dict:
    return {"shell": _shell, "skin": _skin, "head": _head, "flipper": _flipper, "plastron": _plastron, "beak": _beak, "eye": _eye,
            "ring": _ring, "leather": _leather, "cloth": _cloth, "metal": _metal, "rope": _rope}
