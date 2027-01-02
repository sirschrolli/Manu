"""
Schlackengolem (3.2.11, Schmiede): ein Koloss aus erkalteter Schlacke, gut zwei Blöcke hoch und breit wie ein Tor. Der Rumpf
ist ein Brocken aus schwarzgrauer, blasiger Schlacke in Schollen; durch die Fugen zwischen den Schollen glüht das Innere
orange, und in der Brust brennt hinter zwei Basaltrippen ein offener Kern aus Glut wie in einem Ofen. Aus den Schultern ragen
Basaltsäulen mit glühenden Spitzen. Der kleine Kopf sitzt tief zwischen den Schultern unter einer Basaltbraue, Augen und Maul
glühen. Die Arme sind lang und enden in Fäusten wie Schmiedehämmer, die Beine kurz und stämmig.

Knochen-Namen werden in SlagGolemModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, Voronoi3D, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "slag_golem": {
        "slag": ramp("#0e0c10", "#6c6470", steps=8, hue_shift=0.0),
        "basalt": ramp("#15161c", "#5e6270", steps=7),
        # Glut in drei Stufen: tiefrot – orange – gelb (nicht über Braun gemischt)
        "ember": ramp("#3a0702", "#e8400a", steps=5, hue_shift=0.0) + ramp("#ff6c12", "#ffd25a", steps=4, hue_shift=0.0),
        "core": ramp("#5c0a02", "#ff5a0c", steps=4, hue_shift=0.0) + ramp("#ff7a18", "#fff0a0", steps=4, hue_shift=0.0),
        "ash": ramp("#4a4648", "#9a9494", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}
_CELLS = Voronoi3D(7.0, 71)


def build() -> Model:
    m = Model("slag_golem", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 9.0, 0))
    m.cube("body", (-6.0, -3.0, -4.0), (12.0, 5.0, 8.0), "slag")
    m.bone("chest", "body", pivot=(0, -3.0, 0), rotation=(12, 0, 0))
    m.cube("chest", (-9.0, -14.0, -6.0), (18.0, 14.0, 12.0), "slag", tag="chest")
    m.cube("chest", (-3.5, -11.0, -6.7), (7.0, 6.5, 1.0), "core")                 # der Glutkern hinter den Rippen
    m.cube("chest", (-8.0, -15.5, -4.0), (7.0, 2.0, 8.0), "basalt")              # Basaltplatten auf den Schultern
    m.cube("chest", (1.0, -15.0, -4.5), (7.0, 1.5, 8.0), "basalt")
    m.cube("chest", (-5.0, -12.0, 5.5), (10.0, 9.0, 1.5), "basalt")              # Rückenplatte
    # Basaltsäulen mit glühenden Spitzen aus Schultern und Rücken
    for name, pivot, rot, size in (("shard_right", (-5.5, -15.0, 1.5), (-18, 0, -22), (2.4, 7.0, 2.4)),
                                   ("shard_right_small", (-7.8, -14.5, -1.0), (-8, 0, -38), (1.8, 4.5, 1.8)),
                                   ("shard_left", (5.0, -14.5, 2.0), (-24, 0, 18), (2.2, 6.0, 2.2)),
                                   ("shard_back", (0.5, -12.5, 5.5), (-48, 0, 6), (2.6, 7.5, 2.6))):
        m.bone(name, "chest", pivot=pivot, rotation=rot)
        m.cube(name, (-size[0] / 2, -size[1], -size[2] / 2), size, "shard")
    m.bone("head", "chest", pivot=(0, -13.0, -4.0))
    m.cube("head", (-3.0, -4.0, -4.5), (6.0, 5.0, 5.5), "head")
    m.cube("head", (-3.6, -4.8, -5.1), (7.2, 1.8, 3.2), "basalt")                # die Braue
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "chest", pivot=(10.5 * sx, -11.0, 0), rotation=(-6, 0, -6 * sx))
        m.cube(arm, (-3.0, -2.5, -3.0), (6.0, 11.0, 6.0), "slag")
        m.cube(arm, (-3.6, -3.4, -3.6), (7.2, 4.0, 7.2), "basalt")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 8.5, 0), rotation=(-10, 0, 0))
        m.cube(fore, (-2.5, 0, -2.5), (5.0, 9.0, 5.0), "slag")
        fist = f"{side}_fist"
        m.bone(fist, fore, pivot=(0, 9.0, 0))
        m.cube(fist, (-4.0, -0.5, -4.0), (8.0, 7.0, 8.0), "fist")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(3.6 * sx, 1.5, 0))
        m.cube(leg, (-3.0, 0, -3.0), (6.0, 11.0, 6.0), "slag")
        m.cube(leg, (-3.5, 9.5, -4.2), (7.0, 3.5, 7.5), "basalt")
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


def _slag_col(ctx: Ctx, base: float, cracks: float = 1.0):
    """Schlacke in Schollen (Zellen); in den Fugen zwischen den Schollen glüht es – durchgehende Linien, keine Sprenkel."""
    x, y, z = ctx.world
    val, edge = _CELLS(x, y, z)
    v = base + (val - 0.5) * 0.3 + _LIT[ctx.face] + _n(ctx, 0.9, 72) * 0.06
    if hash01(ctx.u, ctx.v, "pore") > 0.95:
        v -= 0.14                                                                 # Poren
    col = pick(ctx.pal["slag"], v)
    if ctx.face == "top":
        # Asche auf den Oberseiten
        if _n(ctx, 0.5, 75) > 0.05:
            col = mix(col, pick(ctx.pal["ash"], 0.4 + _n(ctx, 1.3, 76)), 0.55)
        return pick(ctx.pal["slag"], v - 0.25) if edge < 0.05 else col
    # nur ein Teil der Fugen glüht (große Flecken), der Rest ist erkaltet
    hot = _n(ctx, 0.11, 74) > -0.1 * cracks
    width = 0.085 * cracks
    if hot and edge < width:
        heat = 0.55 + (1.0 - edge / width) * 0.4 + rel_y(ctx) * 0.05
        return _glow(ctx, pick(ctx.pal["ember"], heat))
    if hot and edge < width * 2.2:
        return mix(col, pick(ctx.pal["ember"], 0.25), 0.55)                       # angeglühter Rand
    if edge < 0.05:
        return pick(ctx.pal["slag"], v - 0.22)                                    # erkaltete Fuge
    return col


def _slag(ctx: Ctx):
    return _slag_col(ctx, 0.42, 1.0 if ctx.cube.tag != "chest" else 1.2)


def _basalt(ctx: Ctx):
    """Basaltplatten: kühler, glatter, in Säulen (senkrechte Fugen)."""
    lx, ly, lz = ctx.local
    v = 0.42 + _LIT[ctx.face] + _n(ctx, 0.6, 73) * 0.1
    if ctx.face in ("front", "back") and int((lx + 20) * 1.2) % 3 == 0:
        v -= 0.16
    if ctx.face in ("west", "east") and int((lz + 20) * 1.2) % 3 == 0:
        v -= 0.16
    if ctx.face == "top" and hash01(ctx.u, ctx.v, "ash") > 0.7:
        return pick(ctx.pal["ash"], 0.3)
    return pick(ctx.pal["basalt"], v)


def _shard(ctx: Ctx):
    """Basaltsäule: dunkel, mit Kanten; die Spitze glüht (oben am heißesten)."""
    r = rel_y(ctx)
    if ctx.face == "top" or r < 0.22:
        heat = 0.95 if ctx.face == "top" else 0.6 + (0.22 - r) * 1.6
        return _glow(ctx, pick(ctx.pal["ember"], heat))
    v = 0.36 + _LIT[ctx.face] + (0.12 if ctx.s == 0 else 0.0) - r * 0.18
    return pick(ctx.pal["basalt"], v)


def _core(ctx: Ctx):
    """Der Kern: gelbweiße Glut in der Mitte, nach außen orange und tiefrot, davor zwei Basaltrippen wie ein Ofenrost."""
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if ctx.face != "front":
        return _glow(ctx, pick(ctx.pal["core"], 0.3)) if ctx.face in ("west", "east") else _slag_col(ctx, 0.35)
    d = (((s - (w - 1) / 2) / (w / 2)) ** 2 + ((t - (h - 1) / 2) / (h / 2)) ** 2) ** 0.5
    if d > 1.05:
        return _slag_col(ctx, 0.3)
    third = w / 3.0
    if abs(s - third + 0.5) < 1.0 or abs(s - 2 * third + 0.5) < 1.0:
        # die Rippen: Basalt, die Kanten von der Glut angestrahlt
        return mix(pick(ctx.pal["basalt"], 0.35 - t / h * 0.15), pick(ctx.pal["ember"], 0.4), 0.25)
    flicker = hash01(s // 2, t // 2, "flick") * 0.12
    return _glow(ctx, pick(ctx.pal["core"], 0.98 - d * 0.62 - flicker))


def _head(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        # (12 x 10 Texel) – Augen unter der Braue, darunter das glühende Maul
        if t in (3, 4) and (1 <= s <= 3 or w - 4 <= s <= w - 2):
            return _glow(ctx, pick(ctx.pal["ember"], 0.97 if t == 3 else 0.8))
        if t in (7, 8) and 3 <= s <= w - 4:
            jag = (s + t) % 3 == 0
            return _glow(ctx, pick(ctx.pal["ember"], 0.5 if jag else 0.72))
        if t == 6 and 3 <= s <= w - 4:
            return pick(ctx.pal["slag"], 0.1)
    return _slag_col(ctx, 0.4, 0.8)


def _fist(ctx: Ctx):
    """Die Faust: zerschlagen und heiß – vorn die Knöchel, unten glüht sie dunkelrot."""
    if ctx.face == "front" and ctx.t in (1, 2, 3) and ctx.s % 4 in (1, 2):
        return pick(ctx.pal["slag"], 0.6 + _LIT[ctx.face])                        # Knöchel
    if ctx.face == "bottom":
        return _glow(ctx, pick(ctx.pal["ember"], 0.3 + hash01(ctx.u, ctx.v) * 0.25), 0.8)
    return _slag_col(ctx, 0.45, 1.25)


def materials(variant: str) -> dict:
    return {"slag": _slag, "basalt": _basalt, "core": _core, "head": _head, "fist": _fist, "shard": _shard}
