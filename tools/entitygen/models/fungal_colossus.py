"""
Pilzkoloss (3.3.5, Wächter der Pilzhöhle): ein Riese, in dem ein ganzer Hain gewachsen ist – Beine wie gedrungene Stiele auf knolligen
Wurzelballen, ein massiger, vorgebeugter Leib aus hellem, faserigem Pilzfleisch, über Schultern und Rücken ein Mantel aus Moos, darin
kleine braune Pilze und zwei warm leuchtende Pilzlichter. Die langen Arme enden in schweren, knolligen Fäusten. Statt eines Kopfes trägt
er einen gewaltigen, gewölbten braunen Hut mit hellen Tupfen; darunter, im Schatten der Lamellen, glühen zwei bernsteingelbe Augen.

Knochen-Namen (body, chest, head, cap, <seite>_arm, <seite>_forearm, <seite>_fist, <seite>_leg, shroom_a..d) werden in
FungalColossusModel (Java) animiert. Gebaut wie ein großer Mensch (Boden bei y = 24), im Spiel 1,5-mal so groß.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "fungal_colossus": {
        "flesh": ramp("#7a6240", "#fff4d6", steps=9, hue_shift=0.0),
        "moss": ramp("#183010", "#a8d85a", steps=7, hue_shift=0.0),
        "cap": ramp("#2e1408", "#e4a264", steps=9, hue_shift=0.0),
        "spot": ramp("#c8b898", "#fffaee", steps=4, hue_shift=0.0),
        "gill": ramp("#3a2818", "#d8b896", steps=6, hue_shift=0.0),
        "root": ramp("#24180e", "#9a7a54", steps=7, hue_shift=0.0),
        "small": ramp("#4a2a12", "#e0aa70", steps=6, hue_shift=0.0),
        "light": ramp("#b04a08", "#fff4b0", steps=6, hue_shift=0.0),
        "eye": ramp("#8a5200", "#fff8b8", steps=6, hue_shift=0.0),
        "shade": ramp("#140e08", "#4e3c2a", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("fungal_colossus", 256, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 12.0, 0))
    m.cube("body", (-6.0, -2.5, -4.0), (12.0, 4.5, 8.0), "flesh", tag="hip")
    m.bone("chest", "body", pivot=(0, -2.5, 0.5), rotation=(12, 0, 0))
    m.cube("chest", (-8.0, -12.0, -5.0), (16.0, 12.0, 10.0), "flesh", tag="torso")
    m.cube("chest", (-8.6, -12.8, -2.0), (17.2, 4.4, 7.6), "moss", tag="mantle")     # der Moosmantel über Schultern und Rücken
    m.cube("chest", (-6.4, -9.0, 5.0), (12.8, 7.4, 1.0), "moss", tag="back")
    m.cube("chest", (1.4, -7.4, 5.6), (2.6, 2.6, 1.2), "light", tag="light")      # zwei Pilzlichter im Moos
    m.cube("chest", (-4.4, -4.6, 5.6), (2.0, 2.0, 1.0), "light", tag="light")
    # der Kopf: ein breites Stück Stiel mit den Augen, darüber der große, gewölbte Hut
    m.bone("head", "chest", pivot=(0, -12.0, -1.0), rotation=(-12, 0, 0))
    m.cube("head", (-5.0, -5.0, -4.0), (10.0, 5.0, 8.0), "face")
    m.bone("cap", "head", pivot=(0, -5.0, 0))
    m.cube("cap", (-10.5, -2.4, -10.5), (21.0, 2.4, 21.0), "cap_low")
    m.cube("cap", (-9.0, -5.0, -9.0), (18.0, 2.6, 18.0), "cap")
    m.cube("cap", (-6.8, -7.2, -6.8), (13.6, 2.2, 13.6), "cap")
    m.cube("cap", (-3.8, -8.4, -3.8), (7.6, 1.2, 7.6), "cap")
    # lange Arme mit knolligen Fäusten
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "chest", pivot=(9.4 * sx, -10.0, 0), rotation=(-12, 0, -5 * sx))
        m.cube(arm, (-2.6, -2.0, -2.6), (5.2, 9.6, 5.2), "flesh", tag="arm")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 7.4, 0), rotation=(-10, 0, 0))
        m.cube(fore, (-2.3, 0, -2.3), (4.6, 7.0, 4.6), "flesh", tag="arm")
        fist = f"{side}_fist"
        m.bone(fist, fore, pivot=(0, 6.8, 0))
        m.cube(fist, (-3.2, 0, -3.2), (6.4, 5.0, 6.4), "fist")
    # kleine braune Pilze, die aus Armen und Buckel wachsen: (Name, Knochen, Ansatz, Drehung, Stiel-Höhe, Hut-Breite)
    for name, parent, pivot, rot, stem, capw in (("shroom_a", "right_arm", (-2.6, 1.6, 0.4), (0, 0, -64), 2.6, 3.8),
                                                 ("shroom_b", "chest", (4.2, -10.6, 5.4), (-38, 0, 18), 2.4, 3.6),
                                                 ("shroom_c", "chest", (-2.0, -8.6, 6.0), (-56, 0, -10), 2.8, 4.2),
                                                 ("shroom_d", "left_forearm", (2.3, 1.6, -0.4), (0, 0, 66), 1.8, 2.8)):
        m.bone(name, parent, pivot=pivot, rotation=rot)
        m.cube(name, (-0.7, -stem, -0.7), (1.4, stem, 1.4), "flesh", tag="small_stem")
        m.cube(name, (-capw / 2, -stem - 1.2, -capw / 2), (capw, 1.2, capw), "small", tag="small_cap")
        m.cube(name, (-capw / 2 + 0.8, -stem - 1.9, -capw / 2 + 0.8), (capw - 1.6, 0.7, capw - 1.6), "small", tag="small_top")
    # Beine wie gedrungene Stiele auf Wurzelballen
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "root", pivot=(3.7 * sx, 13.0, 0))
        m.cube(leg, (-3.0, 0, -3.0), (6.0, 9.0, 6.0), "flesh", tag="leg")
        m.cube(leg, (-3.7, 8.4, -4.4), (7.4, 2.6, 8.0), "root", tag="foot")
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


def _flesh_col(ctx: Ctx, base: float):
    """Pilzfleisch: hell und warm, faserig (Längsfasern), mit braunen Druckstellen, Moosflecken und weißem Myzelflaum."""
    tag = ctx.cube.tag
    if ctx.face == "bottom":
        return pick(ctx.pal["flesh"], base - 0.25 + _n(ctx, 1.0, 521) * 0.08)
    fibre = (hash01(ctx.u, "fibre") - 0.5) * 0.1
    v = base + _LIT[ctx.face] + fibre + _n(ctx, 0.45, 522) * 0.08 - rel_y(ctx) * 0.08
    col = pick(ctx.pal["flesh"], v)
    bruise = _n(ctx, 0.6, 523)
    if bruise > 0.24:
        col = mix(col, pick(ctx.pal["root"], 0.6), min(0.45, (bruise - 0.24) * 2.5))   # braune Druckstellen
    moss = _n(ctx, 0.35, 524) - (0.12 if ctx.face == "front" else 0.0)
    if tag in ("torso", "arm", "leg", "hip") and ctx.face != "bottom" and moss > 0.2:
        return mix(col, pick(ctx.pal["moss"], 0.5 + _n(ctx, 1.5, 525) * 0.3), 0.8)     # Moos
    if hash01(ctx.u, ctx.v, "fuzz") > 0.95:
        return mix(col, (252, 250, 244, 255), 0.6)                                      # Myzelflaum
    return col


def _flesh(ctx: Ctx):
    if ctx.cube.tag == "small_stem":
        return pick(ctx.pal["flesh"], 0.8 + _LIT[ctx.face] - rel_y(ctx) * 0.2)
    return _flesh_col(ctx, 0.72)


def _moss(ctx: Ctx):
    """Der Moosmantel: dichtes, buschiges Grün mit hellen Spitzen, dunklen Tiefen und hier und da Flechten."""
    if ctx.face == "bottom":
        return pick(ctx.pal["moss"], 0.15)
    v = 0.5 + _LIT[ctx.face] + _n(ctx, 0.9, 527) * 0.25 + (hash01(ctx.u, ctx.v) - 0.5) * 0.14
    if hash01(ctx.u, ctx.v, "tip") > 0.9:
        v += 0.25
    # unten franst das Moos aus
    if ctx.face in ("front", "west", "east", "back") and rel_y(ctx) > 0.72 and hash01(ctx.u, "hang") > 0.5:
        return None
    if _n(ctx, 0.5, 528) > 0.32:
        return mix(pick(ctx.pal["moss"], v), (196, 204, 160, 255), 0.4)                 # Flechten
    return pick(ctx.pal["moss"], v)


def _light(ctx: Ctx):
    """Pilzlichter: warm leuchtend, innen heller."""
    edge = ctx.s in (0, ctx.w - 1) or ctx.t in (0, ctx.h - 1)
    return _glow(ctx, pick(ctx.pal["light"], 0.6 if edge else 0.9 + hash01(ctx.u, ctx.v) * 0.1))


def _small(ctx: Ctx):
    """Die kleinen braunen Pilze: glatt, oben heller, unten Lamellen."""
    if ctx.face == "bottom":
        return pick(ctx.pal["gill"], 0.55 if (ctx.s + ctx.t) % 2 else 0.3)
    v = 0.55 + _LIT[ctx.face] + (0.15 if ctx.face == "top" else 0.0) + _n(ctx, 1.3, 529) * 0.08
    if ctx.cube.tag == "small_top":
        v += 0.08
    return pick(ctx.pal["small"], v)


def _face(ctx: Ctx):
    """Das Stück Stiel unter dem Hut: im tiefen Schatten, zwei bernsteingelb glühende Augen und eine schiefe Spalte."""
    if ctx.face != "front":
        return mix(_flesh_col(ctx, 0.6), pick(ctx.pal["shade"], 0.5), 0.4)
    s, t, w = ctx.s, ctx.t, ctx.w
    cx = (w - 1) / 2
    for ex in (cx - 4.2, cx + 4.2):
        d = math.hypot(s - ex, (t - 3.8) * 1.1)
        # zornig: oben zur Mitte hin schräg abgeschnitten
        toward = (ex - s) if ex > cx else (s - ex)
        cut = 2.5 + 0.55 * (toward + 1.5)
        if d <= 1.5 and t >= cut:
            return _glow(ctx, pick(ctx.pal["eye"], 0.98 if d < 0.75 else 0.74))
        if d <= 2.3:
            return pick(ctx.pal["shade"], 0.1)
    return mix(_flesh_col(ctx, 0.56), pick(ctx.pal["shade"], 0.45), max(0.0, 0.8 - t * 0.09))


def _spot(ctx: Ctx) -> float | None:
    """Helle Tupfen: runde Flecken, je Zelle von 3,4 Einheiten höchstens einer (Abstand zur Mitte oder None)."""
    x, y, z = ctx.world
    k = 1.0 / 3.4
    cell = (math.floor(x * k), math.floor(y * k), math.floor(z * k))
    if hash01(*cell, 23) < 0.5:
        return None
    cxw = (cell[0] + 0.3 + hash01(*cell, 24) * 0.4) / k
    cyw = (cell[1] + 0.3 + hash01(*cell, 25) * 0.4) / k
    czw = (cell[2] + 0.3 + hash01(*cell, 26) * 0.4) / k
    r = 0.8 + hash01(*cell, 27) * 0.6
    d = math.dist((x, y, z), (cxw, cyw, czw)) / r
    return d if d <= 1.0 else None


def _cap_paint(ctx: Ctx, base: float):
    """Brauner Hut: samtig, mit runden, hellen Tupfen und feiner, dunkler Maserung zum Rand hin."""
    x, y, z = ctx.world
    if ctx.face != "bottom":
        d = _spot(ctx)
        if d is not None:
            return pick(ctx.pal["spot"], 0.95 - d * 0.55)
    grain = math.sin(math.hypot(x, z) * 1.7 + _n(ctx, 0.5, 530) * 4.0) * 0.04
    sheen = 0.06 if ctx.face == "top" and -5.0 < x < 1.0 and -5.0 < z < 0.0 else 0.0
    v = base + _LIT[ctx.face] + grain + sheen + _n(ctx, 0.4, 531) * 0.1 + (hash01(ctx.u, ctx.v) - 0.5) * 0.04
    return pick(ctx.pal["cap"], v)


def _cap_low(ctx: Ctx):
    if ctx.face == "bottom":
        # Lamellen: strahlenförmig, braun; in der Mitte der Stielansatz
        lx, _, lz = ctx.local
        a = math.atan2(lz, lx)
        r = math.hypot(lx, lz)
        if r < 5.2:
            return pick(ctx.pal["shade"], 0.6)
        stripe = math.sin(a * 26.0) > 0.2
        return pick(ctx.pal["gill"], (0.72 if stripe else 0.28) - (10.5 - min(r, 10.5)) * 0.02)
    if ctx.face == "top":
        return _cap_paint(ctx, 0.56)
    if ctx.t >= ctx.h - 1:
        return pick(ctx.pal["cap"], 0.46)                                            # die Kante des Randes
    return _cap_paint(ctx, 0.5)


def _cap(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["cap"], 0.2)
    return _cap_paint(ctx, 0.64 if ctx.face == "top" else 0.58)


def _fist(ctx: Ctx):
    """Knollige Fäuste: verdichtetes Pilzfleisch mit Wurzelfasern; vorn die Knöchel."""
    if ctx.face == "front" and ctx.t in (2, 3, 4) and ctx.s % 4 in (1, 2):
        return pick(ctx.pal["flesh"], 0.78)
    v = 0.52 + _LIT[ctx.face] + _n(ctx, 0.9, 532) * 0.12 - rel_y(ctx) * 0.1
    if hash01(ctx.u, ctx.v, "fibre") > 0.9:
        return pick(ctx.pal["root"], 0.55)
    return pick(ctx.pal["flesh"], v)


def _root(ctx: Ctx):
    """Die Wurzelballen der Füße: braun, verdreht, mit hellen Faserenden."""
    if ctx.face == "bottom":
        return pick(ctx.pal["root"], 0.12)
    x, y, z = ctx.world
    twist = math.sin(y * 1.3 + (x - z) * 0.8)
    v = 0.5 + _LIT[ctx.face] + (0.07 if twist > 0.5 else -0.08 if twist < -0.7 else 0.0) + _n(ctx, 0.8, 533) * 0.08
    if hash01(ctx.u, ctx.v, "fibre") > 0.94:
        return pick(ctx.pal["flesh"], 0.55)
    return pick(ctx.pal["root"], v)


def materials(variant: str) -> dict:
    return {"flesh": _flesh, "moss": _moss, "light": _light, "small": _small, "face": _face, "cap_low": _cap_low, "cap": _cap,
            "fist": _fist, "root": _root}
