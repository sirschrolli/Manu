"""
Frostgeist (3.2.11, Eis): ein Geist aus Eis und Schneetreiben, der durch die gefrorenen Hallen schwebt. Der Leib ist aus kantigen,
bläulich durchscheinenden Eisschollen gefügt, in der Brust leuchtet ein Herz aus blauem Licht; auf den Schultern sitzen Eiskristalle,
über dem Kopf eine Krone aus Eiszapfen. Das Gesicht ist eine glatte Eismaske mit zwei hellen Augenschlitzen. Die Arme enden in drei
langen Eiskrallen. Nach unten zerfällt der Leib in Schneetreiben, und um ihn kreisen drei Eissplitter.

Knochen-Namen werden in FrostSpiritModel (Java) animiert. Die Textur hat halbdurchsichtige Bereiche (Darstellung durchscheinend).
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, Voronoi3D, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "frost_spirit": {
        # Eis in zwei Stufen, damit die Mitte blau bleibt (nicht grau)
        "ice": ramp("#0e2a5a", "#3c7cc0", steps=4, hue_shift=0.0) + ramp("#5a9ad8", "#f0fbff", steps=5, hue_shift=0.0),
        "deep": ramp("#102a58", "#4a86c8", steps=5, hue_shift=0.0),
        "core": ramp("#1e6aff", "#f2ffff", steps=6, hue_shift=0.0),
        "eye": ramp("#4ab0ff", "#f6ffff", steps=5, hue_shift=0.0),
        "snow": ramp("#8aa8c0", "#ffffff", steps=5, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.14}
_FACETS = Voronoi3D(3.2, 81)


def build() -> Model:
    m = Model("frost_spirit", 128, 128)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 10.0, 0))
    m.cube("body", (-3.0, -1.5, -2.0), (6.0, 3.0, 4.0), "ice")
    m.bone("chest", "body", pivot=(0, -1.5, 0), rotation=(6, 0, 0))
    m.cube("chest", (-4.0, -9.0, -2.5), (8.0, 9.0, 5.0), "ice", tag="chest")
    m.cube("chest", (-1.6, -7.2, -3.0), (3.2, 3.2, 0.6), "core")                  # das blaue Herz
    for side, sx in (("right", -1), ("left", 1)):
        # Eiskristalle auf den Schultern, schräg nach außen
        m.bone(f"{side}_shoulder", "chest", pivot=(3.6 * sx, -8.6, 0), rotation=(0, 0, 28 * sx))
        m.cube(f"{side}_shoulder", (-1.2, -4.5, -1.2), (2.4, 4.5, 2.4), "crystal")
        m.bone(f"{side}_shoulder_small", "chest", pivot=(4.2 * sx, -7.6, 1.4), rotation=(-20, 0, 48 * sx))
        m.cube(f"{side}_shoulder_small", (-0.8, -3.0, -0.8), (1.6, 3.0, 1.6), "crystal")
    m.bone("head", "chest", pivot=(0, -9.0, -0.3))
    m.cube("head", (-2.5, -5.4, -2.6), (5.0, 5.4, 5.0), "mask")
    # die Krone aus Eiszapfen
    for k, (x, h, rz, rx) in enumerate(((0.0, 5.0, 0, -12), (-1.9, 3.6, -16, -8), (1.9, 3.6, 16, -8), (-2.4, 2.4, -34, 6),
                                        (2.4, 2.4, 34, 6))):
        m.bone(f"crown_{k}", "head", pivot=(x, -5.2, -0.2 + abs(x) * 0.3), rotation=(rx, 0, rz))
        m.cube(f"crown_{k}", (-0.6, -h, -0.6), (1.2, h, 1.2), "crystal")
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "chest", pivot=(4.6 * sx, -7.6, 0), rotation=(-28, 0, -10 * sx))
        m.cube(arm, (-1.2, -0.6, -1.2), (2.4, 6.2, 2.4), "ice")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 5.6, 0), rotation=(-24, 0, 0))
        m.cube(fore, (-1.0, 0, -1.0), (2.0, 5.0, 2.0), "ice")
        for k, (x, z) in enumerate(((-0.7, -0.6), (0.0, 0.6), (0.7, -0.6))):
            m.cube(fore, (x - 0.3, 4.8, z - 0.3), (0.6, 3.4 if k != 1 else 4.2, 0.6), "claw")
    # nach unten zerfällt der Leib in Schneetreiben
    m.bone("tail", "body", pivot=(0, 1.2, 0))
    m.cube("tail", (-2.8, 0, -1.8), (5.6, 5.0, 3.6), "drift", tag="upper")
    m.bone("tail_low", "tail", pivot=(0, 4.8, 0), rotation=(8, 0, 0))
    m.cube("tail_low", (-2.0, 0, -1.3), (4.0, 4.5, 2.6), "drift", tag="lower")
    m.bone("tail_tip", "tail_low", pivot=(0, 4.3, 0.2), rotation=(12, 0, 0))
    m.cube("tail_tip", (-1.1, 0, -0.8), (2.2, 3.5, 1.6), "drift", tag="tip")
    # drei kreisende Eissplitter (der Knochen dreht sich)
    m.bone("orbit", "body", pivot=(0, -4.0, 0))
    for k, (x, z, y) in enumerate(((7.5, 0.0, -1.0), (-3.75, 6.5, 1.0), (-3.75, -6.5, -2.5))):
        m.cube("orbit", (x - 0.6, y - 1.8, z - 0.6), (1.2, 3.6, 1.2), "crystal", tag="shard")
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


def _ice_col(ctx: Ctx, base: float, a: float = 0.9):
    """Kantiges Eis: Facetten (Zellen) mit hellen Graten, innen dunklere Tiefe, feine leuchtende Risse."""
    x, y, z = ctx.world
    val, edge = _FACETS(x, y, z)
    v = base + (val - 0.5) * 0.32 + _LIT[ctx.face] + _n(ctx, 0.7, 82) * 0.06
    if edge < 0.07:
        return _alpha(pick(ctx.pal["ice"], v + 0.3), min(1.0, a + 0.08))          # heller Grat
    if abs(_n(ctx, 0.5, 83)) < 0.018:
        return _alpha(_glow(ctx, pick(ctx.pal["core"], 0.55), 0.6), a)            # Lichtader im Eis
    if val < 0.12:
        return _alpha(pick(ctx.pal["deep"], 0.5 + v * 0.4), a)                    # blaue Tiefe
    return _alpha(pick(ctx.pal["ice"], v), a)


def _ice(ctx: Ctx):
    return _ice_col(ctx, 0.5 if ctx.cube.tag != "chest" else 0.46)


def _core(ctx: Ctx):
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if ctx.face != "front":
        return _alpha(_glow(ctx, pick(ctx.pal["core"], 0.4)), 0.95)
    d = max(abs(s - (w - 1) / 2) / (w / 2), abs(t - (h - 1) / 2) / (h / 2))
    # eine Raute: innen weiß, nach außen tiefblau
    dd = abs(s - (w - 1) / 2) / (w / 2) + abs(t - (h - 1) / 2) / (h / 2)
    if dd > 1.15:
        return _ice_col(ctx, 0.4)
    return _glow(ctx, pick(ctx.pal["core"], 1.0 - dd * 0.7 - d * 0.05))


def _crystal(ctx: Ctx):
    """Eiskristall: durchscheinend, an der Spitze fast weiß; die Splitter leuchten schwach."""
    r = rel_y(ctx)
    v = 0.78 - r * 0.3 + _LIT[ctx.face] + (0.1 if ctx.s == 0 else 0.0)
    col = pick(ctx.pal["ice"], v)
    if ctx.cube.tag == "shard" or r < 0.2:
        return _alpha(_glow(ctx, mix(col, pick(ctx.pal["core"], 0.8), 0.3), 0.55), 0.92)
    return _alpha(col, 0.82)


def _mask(ctx: Ctx):
    """Die Eismaske: glatt und ohne Mund, mit schräg nach innen abfallenden, hellen Augenschlitzen (finster)."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        # (10 x 11 Texel) die Schlitze fallen zur Mitte hin um eine Zeile ab
        for lo, hi, inner in ((1, 3, 3), (w - 4, w - 2, w - 4)):
            if lo <= s <= hi:
                row = 5 if s == inner else 4
                if t == row:
                    return _glow(ctx, pick(ctx.pal["eye"], 0.98))
                if t == row + 1 and s != inner:
                    return _glow(ctx, pick(ctx.pal["eye"], 0.7))
                if t == row - 1:
                    return _alpha(pick(ctx.pal["deep"], 0.05), 0.95)              # finstere Braue
        # eine Kante die Maske hinab (Nasengrat)
        if abs(s - (w - 1) / 2) < 0.6 and 5 <= t <= 8:
            return _alpha(pick(ctx.pal["ice"], 0.92), 0.95)
        v = 0.66 - rel_y(ctx) * 0.16 + _n(ctx, 0.9, 84) * 0.05
        return _alpha(pick(ctx.pal["ice"], v), 0.95)
    return _ice_col(ctx, 0.55, 0.92)


def _claw(ctx: Ctx):
    r = rel_y(ctx)
    return _alpha(pick(ctx.pal["ice"], 0.62 + r * 0.3 + _LIT[ctx.face]), 0.9)


def _drift(ctx: Ctx):
    """Schneetreiben: nach unten immer lichter, in Fetzen; dazwischen Flocken."""
    tag = ctx.cube.tag
    r = rel_y(ctx)
    depth = {"upper": 0.15, "lower": 0.5, "tip": 0.8}.get(tag, 0.3) + r * 0.2
    if ctx.face != "top" and depth > 0.4:
        if hash01(ctx.u // 2, ctx.v // 2, "drift") < (depth - 0.4) * 1.4 or _n(ctx, 0.6, 85) > 0.4 - depth * 0.3:
            return None
    if hash01(ctx.u, ctx.v, "flake") > 0.93:
        return _alpha(pick(ctx.pal["snow"], 0.95), 0.95)                          # Flocke
    if tag == "upper" and r < 0.5:
        return _ice_col(ctx, 0.5, 0.88)
    return _alpha(pick(ctx.pal["snow"], 0.45 + _n(ctx, 0.6, 86) * 0.3 + _LIT[ctx.face]), 0.7 - depth * 0.35)


def materials(variant: str) -> dict:
    return {"ice": _ice, "core": _core, "crystal": _crystal, "mask": _mask, "claw": _claw, "drift": _drift}
