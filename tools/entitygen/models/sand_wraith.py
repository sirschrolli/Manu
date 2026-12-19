"""
Sandgeist (3.3.3, Sandgrab): der Wächtergeist eines Grabes, aus Sand gemacht. Oben die Gestalt eines hageren Mannes in zerfetzten
Leinenbinden, über Kopf und Schultern das gestreifte Kopftuch der Pharaonen (Gold und Lapisblau), das Gesicht eine leere Totenmaske aus
Gold mit schwarz umrandeten, bernsteinfarben glühenden Augen. Lange Arme mit dürren Krallenfingern, von den Armen und vom Rücken
flattern lose Binden. Unterhalb der Hüfte löst er sich in einen Wirbel aus Sand auf, der sich dreht und zum Boden hin schmaler wird.

Knochen-Namen werden in SandWraithModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "sand_wraith": {
        "linen": ramp("#4a3a26", "#f2e6c8", steps=7, hue_shift=0.0),
        "body": ramp("#1a120a", "#5a4230", steps=5, hue_shift=0.0),
        "gold": ramp("#5a3606", "#fff0a0", steps=7, hue_shift=0.02),
        "lapis": ramp("#0a1440", "#4a7ad8", steps=5, hue_shift=0.0),
        "kohl": ramp("#050305", "#2a2020", steps=3, hue_shift=0.0),
        "eye": ramp("#8a4000", "#fff4c0", steps=6, hue_shift=0.0),
        "sand": ramp("#6a4a1e", "#f6dc9a", steps=8, hue_shift=0.02),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.14}


def build() -> Model:
    m = Model("sand_wraith", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 8.0, 0))
    m.cube("body", (-3.6, -9.0, -2.1), (7.2, 9.0, 4.2), "linen", tag="chest")
    # der Kopf: Totenmaske unter dem gestreiften Kopftuch
    m.bone("head", "body", pivot=(0, -9.0, 0), rotation=(-4, 0, 0))
    m.cube("head", (-2.8, -6.6, -3.0), (5.6, 6.6, 5.6), "mask")
    m.cube("head", (-3.5, -7.4, -3.3), (7.0, 1.6, 6.8), "nemes", tag="crown")
    m.cube("head", (-3.5, -6.2, 2.4), (7.0, 7.2, 1.2), "nemes", tag="back")
    for side, sx in (("right", -1), ("left", 1)):
        lap = f"{side}_lappet"
        m.bone(lap, "head", pivot=(3.1 * sx, -5.8, -1.2), rotation=(0, 0, 4 * sx))
        m.cube(lap, (-0.7, 0, -1.6), (1.4, 8.0, 3.2), "nemes", tag="lappet")
    # lange Arme mit Krallen
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(4.4 * sx, -8.2, 0), rotation=(-30, 0, -10 * sx))
        m.cube(arm, (-1.1, -0.6, -1.1), (2.2, 7.4, 2.2), "linen", tag="sleeve")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 6.8, 0), rotation=(-24, 0, 0))
        m.cube(fore, (-0.9, 0, -0.9), (1.8, 6.4, 1.8), "linen", tag="wrist")
        m.cube(fore, (-1.2, 6.0, -1.0), (2.4, 3.6, 2.0), "claw")
        strip = f"{side}_strip"
        m.bone(strip, arm, pivot=(0.9 * sx, 2.0, 1.1), rotation=(30, 0, 8 * sx))
        m.cube(strip, (-0.6, 0, 0), (1.2, 6.0, 0.4), "linen", tag="strip")
    m.bone("wrap", "body", pivot=(0, -2.0, 2.1), rotation=(18, 0, 0))
    m.cube("wrap", (-2.4, 0, 0), (4.8, 8.0, 0.4), "linen", tag="strip")
    # der Sandwirbel statt der Beine: drei Ringe, die sich drehen
    m.bone("vortex", "body", pivot=(0, 0.6, 0))
    m.cube("vortex", (-3.4, 0, -2.6), (6.8, 6.0, 5.2), "sand", tag="v0")
    m.bone("vortex_mid", "vortex", pivot=(0, 5.6, 0))
    m.cube("vortex_mid", (-2.5, 0, -2.0), (5.0, 5.2, 4.0), "sand", tag="v1")
    m.bone("vortex_tip", "vortex_mid", pivot=(0, 5.0, 0))
    m.cube("vortex_tip", (-1.5, 0, -1.3), (3.0, 4.6, 2.6), "sand", tag="v2")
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


def _linen(ctx: Ctx):
    """Leinenbinden: schräg gewickelte Bahnen, zwischen ihnen Lücken mit dem dunklen, vertrockneten Leib; Sandstaub darauf."""
    x, y, z = ctx.world
    tag = ctx.cube.tag
    band = (y * 1.0 + (x + z) * 0.3) % 2.4
    if tag != "strip" and band < 0.3 and hash01(int(y * 2), int(x + z) // 2, "gap") > 0.7:
        return pick(ctx.pal["body"], 0.35 + _n(ctx, 0.9, 311) * 0.2)              # eine Lücke zwischen den Bahnen
    v = 0.66 + _LIT[ctx.face] - rel_y(ctx) * 0.1 + _n(ctx, 0.5, 312) * 0.08
    if band < 0.6:
        v -= 0.16                                                                   # die Kante der Bahn (Schatten)
    elif band > 2.0:
        v += 0.06                                                                   # die Wölbung der Bahn (Licht)
    if tag == "strip" and ctx.t >= ctx.h - 2:
        v -= 0.2                                                                    # ausgefranstes Ende
    col = pick(ctx.pal["linen"], v)
    if hash01(ctx.u, ctx.v, "dust") > 0.93:
        col = mix(col, pick(ctx.pal["sand"], 0.55), 0.5)
    return col


def _mask(ctx: Ctx):
    """Die Totenmaske: Gold, vorn ein strenges Gesicht – schwarz umrandete, glühende Augen, eine schmale Nase, ein gerader Mund."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    v = 0.6 + _LIT[face] + _n(ctx, 0.8, 313) * 0.08
    if face == "front":
        cx = (w - 1) / 2
        # die Augen (je drei Texel breit, mit einem schwarzen Strich nach außen)
        for ex in (cx - 2.5, cx + 2.5):
            dx = abs(s - ex)
            if 4 <= t <= 5 and dx <= 1.2:
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 - dx * 0.15))
            if t in (3, 6) and dx <= 1.6 or t == 5 and dx <= 2.6 and (s - ex) * (1 if ex > cx else -1) > 1.0:
                return pick(ctx.pal["kohl"], 0.2)
        if abs(s - cx) <= 0.6 and 6 <= t <= 8:
            return pick(ctx.pal["gold"], v + 0.15)                                    # die Nase
        if t == 10 and abs(s - cx) <= 1.6:
            return pick(ctx.pal["gold"], 0.25)                                        # der Mund
        if t >= h - 2 and abs(s - cx) <= 0.8:
            return pick(ctx.pal["lapis"], 0.45)                                       # der Zeremonialbart
    return pick(ctx.pal["gold"], v)


def _nemes(ctx: Ctx):
    """Das Kopftuch: Streifen aus Gold und Lapisblau."""
    x, y, z = ctx.world
    tag = ctx.cube.tag
    stripe = int((y if tag != "crown" else (x + 20)) * 1.0) % 2 == 0
    v = 0.55 + _LIT[ctx.face] + _n(ctx, 0.9, 314) * 0.08
    if stripe:
        return pick(ctx.pal["gold"], v + 0.05)
    return pick(ctx.pal["lapis"], v - 0.05)


def _claw(ctx: Ctx):
    """Dürre, dunkle Finger mit langen gelben Nägeln."""
    if rel_y(ctx) > 0.72:
        return pick(ctx.pal["linen"], 0.55 + _LIT[ctx.face])
    if ctx.face in ("front", "bottom") and ctx.s % 2 == 1:
        return pick(ctx.pal["body"], 0.15)
    return pick(ctx.pal["body"], 0.45 + _LIT[ctx.face])


def _sand(ctx: Ctx):
    """Der Wirbel: Sand in schrägen Bahnen, hellere Körner, nach unten dunkler und dünner."""
    x, y, z = ctx.world
    tag = ctx.cube.tag
    spiral = (y * 0.9 + (x - z) * 0.7) % 3.0
    depth = {"v0": 0.0, "v1": 0.15, "v2": 0.3}.get(tag, 0.0)
    v = 0.62 - depth - rel_y(ctx) * 0.12 + _LIT[ctx.face] + _n(ctx, 0.8, 315) * 0.16
    if spiral < 0.5:
        v += 0.18
    elif spiral < 0.9:
        v -= 0.1
    if hash01(ctx.u, ctx.v, "grain") > 0.9:
        v += 0.2
    col = pick(ctx.pal["sand"], v)
    if tag == "v0" and rel_y(ctx) < 0.2 and hash01(ctx.u, ctx.v, "glint") > 0.95:
        return _glow(ctx, pick(ctx.pal["gold"], 0.9), 0.5)                            # Goldstaub, der im Wirbel blitzt
    return col


def materials(variant: str) -> dict:
    return {"linen": _linen, "mask": _mask, "nemes": _nemes, "claw": _claw, "sand": _sand}
