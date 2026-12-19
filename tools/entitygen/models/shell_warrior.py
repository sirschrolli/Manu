"""
Muschelkrieger (3.2.11, Versunken): ein Fischmensch aus den versunkenen Hallen, aufrecht und sehnig, mit grünblau schimmernden
Schuppen und hellem Bauch. Der Kopf ist ein Fischkopf mit großen, gelb glimmenden Augen, einem breiten Maul voller spitzer Zähne,
einem Flossenkamm und Kiemenflossen. Er trägt einen Brustpanzer aus einer großen Muschelschale und Schulterstücke aus Jakobsmuscheln,
in der Rechten einen Dreizack aus roter Koralle, in der Linken eine fächerförmige Muschel als Schild.

Knochen-Namen werden in ShellWarriorModel (Java) animiert.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "shell_warrior": {
        "scale": ramp("#06222a", "#2a7a80", steps=4, hue_shift=0.0) + ramp("#3a9a98", "#9ae0c8", steps=4, hue_shift=0.0),
        "belly": ramp("#4a6a5a", "#e4eed0", steps=6, hue_shift=0.0),
        "fin": ramp("#1a2a5a", "#8a9ae8", steps=6, hue_shift=0.0),
        # Muschel: lachsrosa bis cremeweiß (zwei Stufen, damit sie nicht grau wird)
        "shell": ramp("#6a3a3a", "#d89a8a", steps=4, hue_shift=0.0) + ramp("#f0c8b0", "#fff8f0", steps=4, hue_shift=0.0),
        "coral": ramp("#4a0a1a", "#ff8a9a", steps=7, hue_shift=0.0),
        "wood": ramp("#1a140e", "#6a5a46", steps=5, hue_shift=0.0),
        "eye": ramp("#6a7a10", "#f6ff9a", steps=5, hue_shift=0.0),
        "mouth": ramp("#100408", "#5a1a22", steps=4, hue_shift=0.0),
        "tooth": ramp("#9a9a88", "#ffffff", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.18}


def build() -> Model:
    m = Model("shell_warrior", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 12.0, 0))
    m.cube("body", (-3.5, -2.0, -2.0), (7.0, 3.0, 4.0), "scales")
    m.cube("body", (-3.8, -0.4, -2.4), (7.6, 1.6, 4.8), "kelp", tag="belt")
    m.cube("body", (-3.2, 1.0, -2.5), (6.4, 4.0, 0.4), "kelp", tag="loin")
    m.bone("chest", "body", pivot=(0, -2.0, 0), rotation=(6, 0, 0))
    m.cube("chest", (-4.0, -10.0, -2.4), (8.0, 10.0, 4.8), "scales", tag="torso")
    m.cube("chest", (-4.4, -9.6, -3.2), (8.8, 7.4, 1.2), "shell", tag="breast")      # die Muschelschale als Brustpanzer
    for side, sx in (("right", -1), ("left", 1)):
        m.bone(f"{side}_pauldron", "chest", pivot=(4.8 * sx, -10.2, 0), rotation=(0, 0, 18 * sx))
        m.cube(f"{side}_pauldron", (-2.2, -1.2, -3.0), (4.4, 2.4, 6.0), "shell", tag="pauldron")
    m.bone("head", "chest", pivot=(0, -10.0, -0.4))
    m.cube("head", (-3.0, -6.0, -3.6), (6.0, 6.0, 6.2), "fishhead")
    m.cube("head", (-2.8, -1.4, -4.4), (5.6, 1.6, 1.2), "mouth")
    m.bone("crest", "head", pivot=(0, -6.0, -2.0), rotation=(-8, 0, 0))
    m.cube("crest", (-0.4, -3.6, 0), (0.8, 3.6, 6.8), "fin", tag="crest")
    for side, sx in (("right", -1), ("left", 1)):
        m.bone(f"{side}_gill", "head", pivot=(3.0 * sx, -3.0, 0.6), rotation=(0, -28 * sx, 0))
        m.cube(f"{side}_gill", (-0.2 if sx > 0 else -0.2, -2.2, 0), (0.4, 4.4, 3.6), "fin", tag="gill")
    # rechts: der Dreizack aus Koralle
    m.bone("right_arm", "chest", pivot=(-5.4, -8.6, 0), rotation=(-20, 0, 6))
    m.cube("right_arm", (-1.5, -1.0, -1.5), (3.0, 7.0, 3.0), "scales")
    m.bone("right_forearm", "right_arm", pivot=(0, 5.8, 0), rotation=(-30, 0, 0))
    m.cube("right_forearm", (-1.3, 0, -1.3), (2.6, 5.6, 2.6), "scales")
    m.cube("right_forearm", (-1.4, 5.4, -1.5), (2.8, 2.2, 3.0), "skin", tag="hand")
    m.bone("trident", "right_forearm", pivot=(0, 6.4, -0.2), rotation=(44, 0, -6))
    m.cube("trident", (-0.5, -17.0, -0.5), (1.0, 25.0, 1.0), "haft")
    m.cube("trident", (-2.4, -17.8, -0.7), (4.8, 1.2, 1.4), "coral", tag="bar")
    m.cube("trident", (-0.6, -23.0, -0.6), (1.2, 5.4, 1.2), "coral", tag="prong")
    m.cube("trident", (-2.4, -21.4, -0.55), (1.1, 3.8, 1.1), "coral", tag="prong")
    m.cube("trident", (1.3, -21.4, -0.55), (1.1, 3.8, 1.1), "coral", tag="prong")
    # links: der Muschelschild
    m.bone("left_arm", "chest", pivot=(5.4, -8.6, 0), rotation=(-34, 0, -8))
    m.cube("left_arm", (-1.5, -1.0, -1.5), (3.0, 7.0, 3.0), "scales")
    m.bone("left_forearm", "left_arm", pivot=(0, 5.8, 0), rotation=(-50, 0, 0))
    m.cube("left_forearm", (-1.3, 0, -1.3), (2.6, 5.6, 2.6), "scales")
    m.cube("left_forearm", (-1.4, 5.4, -1.5), (2.8, 2.2, 3.0), "skin", tag="hand")
    m.bone("shield", "left_forearm", pivot=(1.6, 3.4, -0.6), rotation=(84, 0, 0))
    m.cube("shield", (-0.6, -5.2, -5.0), (1.0, 10.4, 10.0), "scallop")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(2.0 * sx, 1.0, 0))
        m.cube(leg, (-1.6, 0, -1.6), (3.2, 10.0, 3.2), "scales")
        m.cube(leg, (-0.3, 2.0, 1.4), (0.6, 5.0, 2.0), "fin", tag="calf")
        m.cube(leg, (-2.0, 9.8, -3.4), (4.0, 1.2, 4.8), "skin", tag="foot")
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


def _alpha(col, a: float):
    return col[0], col[1], col[2], max(0, min(255, round(a * 255)))


def _scale_col(ctx: Ctx, base: float):
    """Schuppen: versetzte Reihen kleiner Bögen, jede Schuppe oben heller; vorn am Bauch heller und glatter."""
    s, t = ctx.s, ctx.t
    row = t // 2
    col_i = (s + (row % 2)) // 2
    # (jede Schuppe: oben ein heller Bogen, sonst nur ein Hauch Unterschied – keine harten Streifen)
    arc = t % 2 == 0 and (s + (row % 2)) % 2 == 0
    v = base + _LIT[ctx.face] + _n(ctx, 0.5, 121) * 0.12 + (0.07 if arc else 0.0)
    v += (hash01(col_i, row, ctx.face, "sc") - 0.5) * 0.12
    if ctx.face == "front" and ctx.cube.tag in ("torso", "") and abs(s - (ctx.w - 1) / 2) < ctx.w * 0.3:
        return pick(ctx.pal["belly"], 0.6 + _LIT[ctx.face] + (0.06 if t % 3 == 0 else 0.0))
    if hash01(ctx.u, ctx.v, "glint") > 0.97:
        v += 0.25                                                                 # Schimmer
    return pick(ctx.pal["scale"], v)


def _scales(ctx: Ctx):
    return _scale_col(ctx, 0.5)


def _skin(ctx: Ctx):
    if ctx.cube.tag == "foot" and ctx.face == "front" and ctx.s % 3 == 1:
        return pick(ctx.pal["fin"], 0.3)                                          # Schwimmhäute
    if ctx.cube.tag == "hand" and ctx.face in ("front", "back") and ctx.s % 2 == 1 and rel_y(ctx) > 0.5:
        return pick(ctx.pal["fin"], 0.35)
    return pick(ctx.pal["belly"], 0.45 + _LIT[ctx.face])


def _fishhead(ctx: Ctx):
    """Fischkopf: große runde Augen seitlich vorn, Schuppen, hell zum Kinn."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face in ("west", "east"):
        # das Auge: rund, gelb glimmend, mit dunkler Pupille (12 x 12 Texel, vorn = kleines s bei west)
        ex = 3.0 if face == "east" else w - 4.0
        d = math.hypot(s - ex, t - 4.5)
        if d <= 1.0:
            return pick(ctx.pal["mouth"], 0.05)                                   # Pupille
        if d <= 2.6:
            return _glow(ctx, pick(ctx.pal["eye"], 0.95 - d * 0.15))
        if d <= 3.2:
            return pick(ctx.pal["scale"], 0.25)
    if face == "front":
        for ex in (1.5, w - 2.5):
            d = math.hypot(s - ex, t - 4.5)
            if d <= 1.6:
                return _glow(ctx, pick(ctx.pal["eye"], 0.9 - d * 0.1)) if d > 0.6 else pick(ctx.pal["mouth"], 0.05)
        if t >= h - 3:
            return pick(ctx.pal["belly"], 0.55)
    if face == "bottom":
        return pick(ctx.pal["belly"], 0.5)
    return _scale_col(ctx, 0.55)


def _mouth(ctx: Ctx):
    if ctx.face == "front":
        if ctx.t <= 1 and ctx.s % 2 == 0:
            return pick(ctx.pal["tooth"], 0.8)
        return pick(ctx.pal["mouth"], 0.3 + ctx.t * 0.05)
    if ctx.face == "bottom":
        return pick(ctx.pal["belly"], 0.45)
    return pick(ctx.pal["mouth"], 0.4)


def _fin(ctx: Ctx):
    """Flossen: durchscheinend blauviolett, mit Strahlen; der Rand ausgefranst."""
    tag = ctx.cube.tag
    r = rel_y(ctx)
    if ctx.face in ("west", "east"):
        lz = ctx.local[2] - ctx.cube.origin[2]
        depth = lz / max(ctx.cube.size[2], 1e-3)
        if tag == "crest" and r < 0.5 and hash01(int(lz * 2), "rag") < (0.5 - r) * (0.6 + depth):
            return None
        if tag == "gill" and depth > 0.7 and r > depth * 0.9:
            return None
        ray = int(lz * 2.2) % 3 == 0
        return _alpha(pick(ctx.pal["fin"], (0.65 if ray else 0.45) + _LIT[ctx.face]), 0.85 if ray else 0.7)
    return _alpha(pick(ctx.pal["fin"], 0.6 + _LIT[ctx.face]), 0.9)


def _shell(ctx: Ctx):
    """Muschelschale: cremefarben bis rosa, mit Rippen (radial) und Anwachsstreifen; am Rand dunkler."""
    tag = ctx.cube.tag
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if tag == "breast" and ctx.face == "front":
        cx, cy = (w - 1) / 2, h + 2.0
        dx, dy = s - cx, cy - t
        angle = math.atan2(dx, dy)
        d = math.hypot(dx, dy)
        rib = int((angle + 1.6) * 6.0) % 2 == 0
        band = int(d * 0.9) % 3 == 0
        v = 0.62 + (0.12 if rib else -0.04) - (0.08 if band else 0.0) + _n(ctx, 1.0, 122) * 0.06 - (d / (h + 2.0)) * 0.12
        return pick(ctx.pal["shell"], v)
    if tag == "pauldron" and ctx.face == "top":
        rib = (s // 2) % 2 == 0
        return pick(ctx.pal["shell"], 0.68 + (0.1 if rib else -0.05) + _n(ctx, 1.0, 123) * 0.05)
    v = 0.5 + _LIT[ctx.face] + ((s // 2) % 2) * 0.08 - rel_y(ctx) * 0.1
    return pick(ctx.pal["shell"], v)


def _scallop(ctx: Ctx):
    """Der Muschelschild: ein Fächer mit Rippen; Ecken frei (Bogenrand), innen perlmuttfarben."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face in ("west", "east"):
        # Blick auf die Schildfläche: Fächer um den Angelpunkt unten in der Mitte
        cx, cy = (w - 1) / 2, h - 0.5
        dx, dy = s - cx, cy - t
        d = math.hypot(dx, dy)
        angle = math.atan2(dx, dy)
        if d > h * 0.98 or abs(angle) > 1.25 or (d > h * 0.9 and int((angle + 2) * 9) % 2 == 0):
            return None
        rib = int((angle + 2) * 9) % 2 == 0
        if face == "west":
            # innen: Perlmutt
            return pick(ctx.pal["shell"], 0.82 + _n(ctx, 0.8, 124) * 0.1)
        v = 0.6 + (0.14 if rib else -0.04) - (0.1 if int(d * 0.8) % 3 == 0 else 0.0) - d / h * 0.1
        return pick(ctx.pal["shell"], v)
    return pick(ctx.pal["shell"], 0.4)


def _kelp(ctx: Ctx):
    tag = ctx.cube.tag
    v = 0.3 + _LIT[ctx.face] + _n(ctx, 1.2, 125) * 0.1
    if tag == "loin" and ctx.face in ("front", "back"):
        if ctx.s % 3 == 2 or (rel_y(ctx) > 0.6 and hash01(ctx.s, "kelp") < rel_y(ctx) - 0.5):
            return None
        return mix(pick(ctx.pal["scale"], 0.3 + rel_y(ctx) * 0.2), (60, 90, 30, 255), 0.5)
    return mix(pick(ctx.pal["wood"], v + 0.2), (50, 80, 30, 255), 0.45)


def _haft(ctx: Ctx):
    y = ctx.local[1]
    v = 0.45 + _LIT[ctx.face] + (0.1 if int((y + 30) * 0.8) % 4 == 0 else 0.0)
    if -1.5 < y < 2.0:
        return mix(pick(ctx.pal["wood"], 0.4), (50, 80, 30, 255), 0.5)            # Griff aus Seetang
    return pick(ctx.pal["wood"], v)


def _coral(ctx: Ctx):
    r = rel_y(ctx)
    v = 0.55 + _LIT[ctx.face] + _n(ctx, 1.4, 126) * 0.12 + (0.2 if ctx.cube.tag == "prong" and r < 0.25 else 0.0)
    if hash01(ctx.u, ctx.v, "polyp") > 0.85:
        v += 0.18                                                                 # Polypen
    return pick(ctx.pal["coral"], v)


def materials(variant: str) -> dict:
    return {"scales": _scales, "skin": _skin, "fishhead": _fishhead, "mouth": _mouth, "fin": _fin, "shell": _shell,
            "scallop": _scallop, "kelp": _kelp, "haft": _haft, "coral": _coral}
