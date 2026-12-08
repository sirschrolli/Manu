"""
Der Sandpharao (3.3.3, Endgegner des Sandgrabs): ein König, der sich weigerte zu sterben – sein Leib in vergilbte Binden gewickelt,
darüber aller Prunk seines Grabes. Das Gesicht eine Totenmaske aus Gold mit schwarz umrandeten, türkis glühenden Augen und dem
geflochtenen Königsbart, auf der Stirn die goldene Kobra. Das Kopftuch in Gold und Lapis fällt in zwei Zipfeln über die Brust, um
den Hals liegt ein breiter Kragen mit Karneol, auf der Brust ein Skarabäus mit ausgebreiteten Flügeln. Um die Hüften ein königlicher
Schurz mit goldenen Falten und einer Schürze aus Lapis und Gold. In der Rechten der Krummstab, in der Linken der Wedel mit drei
Perlenschnüren. Lose Binden flattern von Armen und Rücken.

Knochen-Namen werden in SandPharaohModel (Java) animiert. Gebaut wie ein Mensch (Boden bei y = 24), im Spiel 1,5-mal so groß.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "sand_pharaoh": {
        "linen": ramp("#3e3020", "#eadcb4", steps=7, hue_shift=0.0),
        "body": ramp("#140c06", "#4e3a26", steps=5, hue_shift=0.0),
        "gold": ramp("#5a3806", "#fff4a8", steps=7, hue_shift=0.02),
        "lapis": ramp("#081238", "#4a7ad8", steps=5, hue_shift=0.0),
        "turq": ramp("#08484a", "#8af6e0", steps=5, hue_shift=0.0),
        "carnelian": ramp("#4a0e06", "#f07a4a", steps=5, hue_shift=0.0),
        "kohl": ramp("#040203", "#241a1a", steps=3, hue_shift=0.0),
        "eye": ramp("#0a5a60", "#d8fff8", steps=6, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.14}


def build() -> Model:
    m = Model("sand_pharaoh", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 0, 0))
    m.cube("body", (-4.5, 0, -2.5), (9.0, 12.0, 5.0), "linen", tag="torso")
    m.cube("body", (-5.5, -0.5, -3.0), (11.0, 3.6, 6.0), "collar")
    m.cube("body", (-2.2, 3.4, -3.2), (4.4, 3.0, 0.5), "pectoral")
    m.cube("body", (-4.8, 10.4, -2.8), (9.6, 1.8, 5.6), "gold", tag="belt")
    m.bone("kilt", "body", pivot=(0, 12.0, 0))
    m.cube("kilt", (-4.8, 0, -2.85), (9.6, 6.0, 5.7), "kilt")
    m.cube("kilt", (-1.9, 0, -3.2), (3.8, 7.4, 0.4), "apron")
    m.bone("strip", "body", pivot=(0, 2.0, 2.5), rotation=(10, 0, 0))
    m.cube("strip", (-2.6, 0, 0), (5.2, 11.0, 0.4), "linen", tag="strip")
    # der Kopf: Totenmaske, Kopftuch, Kobra, Bart
    m.bone("head", "body", pivot=(0, 0, 0))
    m.cube("head", (-3.5, -7.6, -3.5), (7.0, 7.6, 7.0), "mask")
    m.cube("head", (-4.2, -8.6, -3.9), (8.4, 2.2, 7.8), "nemes", tag="crown")
    m.cube("head", (-4.0, -6.6, 3.0), (8.0, 9.0, 1.2), "nemes", tag="back")
    m.cube("head", (-0.6, -10.2, -4.4), (1.2, 2.6, 1.0), "gold", tag="uraeus")
    m.bone("beard", "head", pivot=(0, 0, -2.6), rotation=(10, 0, 0))
    m.cube("beard", (-0.8, 0, -0.8), (1.6, 3.4, 1.6), "beard")
    for side, sx in (("right", -1), ("left", 1)):
        lap = f"{side}_lappet"
        m.bone(lap, "head", pivot=(3.9 * sx, -5.6, -1.0), rotation=(-6, 0, 4 * sx))
        m.cube(lap, (-0.75, 0, -1.5), (1.5, 9.4, 2.9), "nemes", tag="lappet")
    # Arme in Binden, mit goldenen Armschienen
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(5.7 * sx, 2.0, 0))
        m.cube(arm, (-3.0 if sx < 0 else -1.0, -2.0, -2.0), (4.0, 12.0, 4.0), "linen", tag="arm")
        m.cube(arm, (-3.3 if sx < 0 else -1.3, 6.6, -2.3), (4.6, 3.6, 4.6), "gold", tag="bracer")
        strip = f"{side}_strip"
        m.bone(strip, arm, pivot=(0.9 * sx, 1.0, 2.0), rotation=(20, 0, 6 * sx))
        m.cube(strip, (-0.6, 0, 0), (1.2, 7.0, 0.4), "linen", tag="strip")
    # der Krummstab in der Rechten
    m.bone("crook", "right_arm", pivot=(-1.0, 10.0, 0), rotation=(-20, 0, 0))
    m.cube("crook", (-0.5, -14.0, -0.5), (1.0, 17.0, 1.0), "regalia", tag="shaft")
    m.cube("crook", (-0.5, -16.0, -0.5), (1.0, 2.0, 1.0), "regalia", tag="shaft")
    m.cube("crook", (-0.5, -17.0, -3.4), (1.0, 1.2, 3.9), "regalia", tag="hook")
    m.cube("crook", (-0.5, -16.2, -3.6), (1.0, 2.2, 1.0), "regalia", tag="hook")
    # der Wedel in der Linken: Griff, drei Perlenschnüre
    m.bone("flail", "left_arm", pivot=(1.0, 10.0, 0), rotation=(-30, 0, 0))
    m.cube("flail", (-0.5, -7.0, -0.5), (1.0, 9.0, 1.0), "regalia", tag="shaft")
    m.bone("flail_beads", "flail", pivot=(0, -7.0, 0), rotation=(150, 0, 0))
    for k, x in enumerate((-1.1, 0.0, 1.1)):
        m.cube("flail_beads", (x - 0.3, 0, -0.3 + 0.2 * k), (0.6, 5.6, 0.6), "beads")
    # Beine in Binden, goldene Sandalen
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, pivot=(2.2 * sx, 12.0, 0))
        m.cube(leg, (-2.0, 0, -2.0), (4.0, 12.0, 4.0), "linen", tag="leg")
        m.cube(leg, (-2.2, 10.8, -2.5), (4.4, 1.2, 4.9), "gold", tag="sandal")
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
    """Vergilbte Binden in schrägen Bahnen; selten eine Lücke, durch die der dunkle Leib schaut."""
    x, y, z = ctx.world
    tag = ctx.cube.tag
    band = (y * 1.0 + (x + z) * 0.3) % 2.4
    if tag != "strip" and band < 0.28 and hash01(int(y * 2), int(x + z) // 2, "gap") > 0.72:
        return pick(ctx.pal["body"], 0.3 + _n(ctx, 0.9, 501) * 0.2)
    v = 0.62 + _LIT[ctx.face] - rel_y(ctx) * 0.08 + _n(ctx, 0.5, 502) * 0.08
    if band < 0.6:
        v -= 0.16
    elif band > 2.0:
        v += 0.05
    if tag == "strip" and ctx.t >= ctx.h - 2:
        v -= 0.2
    return pick(ctx.pal["linen"], v)


def _mask(ctx: Ctx):
    """Die Totenmaske: Gold; vorn das Gesicht mit den glühenden, schwarz umrandeten Augen, der Nase und dem Mund."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    v = 0.62 + _LIT[face] + _n(ctx, 0.7, 503) * 0.06
    if face == "front":
        cx = (w - 1) / 2
        for ex in (cx - 3.0, cx + 3.0):
            dx = s - ex
            outward = dx * (1 if ex > cx else -1)
            if 5 <= t <= 6 and abs(dx) <= 1.4:
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 - abs(dx) * 0.15))
            if (t in (4, 7) and abs(dx) <= 1.8) or (t == 6 and 1.4 < outward <= 3.0):
                return pick(ctx.pal["kohl"], 0.2)
            if t == 3 and abs(dx) <= 1.6:
                return pick(ctx.pal["lapis"], 0.45)                               # die Brauen
        if abs(s - cx) <= 0.6 and 7 <= t <= 9:
            return pick(ctx.pal["gold"], v + 0.18)
        if t == 11 and abs(s - cx) <= 1.6:
            return pick(ctx.pal["carnelian"], 0.45)                               # der Mund
    return pick(ctx.pal["gold"], v)


def _nemes(ctx: Ctx):
    x, y, z = ctx.world
    tag = ctx.cube.tag
    stripe = int((y if tag != "crown" else (x + 20)) * 1.0) % 2 == 0
    v = 0.56 + _LIT[ctx.face] + _n(ctx, 0.9, 504) * 0.06
    return pick(ctx.pal["gold"], v + 0.05) if stripe else pick(ctx.pal["lapis"], v - 0.05)


def _collar(ctx: Ctx):
    """Der Kragen: Gold, Lapis, Karneol, Türkis – unten eine Reihe Tropfenperlen."""
    y = ctx.local[1] - ctx.cube.origin[1]
    band = int(y * 2.0)
    v = 0.6 + _LIT[ctx.face] + _n(ctx, 1.0, 505) * 0.06
    if ctx.face == "bottom":
        return pick(ctx.pal["gold"], 0.35)
    if band >= 6 and ctx.s % 2 == 0:
        return pick(ctx.pal["carnelian"], 0.7)
    pal = ("gold", "lapis", "gold", "carnelian", "gold", "turq", "gold", "lapis")[min(band, 7)]
    return pick(ctx.pal[pal], v)


def _pectoral(ctx: Ctx):
    """Der Brustschmuck: ein Skarabäus aus Lapis mit ausgebreiteten Flügeln aus Gold und Türkis."""
    if ctx.face != "front":
        return pick(ctx.pal["gold"], 0.5 + _LIT[ctx.face])
    cx = (ctx.w - 1) / 2
    dx = abs(ctx.s - cx)
    if dx <= 1.2 and 1 <= ctx.t <= ctx.h - 2:
        return pick(ctx.pal["lapis"], 0.6 + (0.2 if ctx.t == 1 else 0.0))
    if ctx.t in (1, 2) and dx > 1.2:
        return pick(ctx.pal["turq"] if (ctx.s + ctx.t) % 2 else ctx.pal["gold"], 0.65)
    return pick(ctx.pal["gold"], 0.5)


def _kilt(ctx: Ctx):
    """Der königliche Schurz: goldene Falten."""
    v = 0.6 + _LIT[ctx.face] - rel_y(ctx) * 0.12
    if ctx.face in ("front", "back", "west", "east") and ctx.s % 2 == 1:
        v -= 0.16
    return pick(ctx.pal["gold"], v)


def _apron(ctx: Ctx):
    """Die Schürze vorn: Streifen aus Lapis und Gold, unten zwei Kobras."""
    if ctx.face != "front":
        return pick(ctx.pal["gold"], 0.5 + _LIT[ctx.face])
    if ctx.t >= ctx.h - 3:
        return pick(ctx.pal["carnelian"] if ctx.s in (1, ctx.w - 2) else ctx.pal["gold"], 0.6)
    return pick(ctx.pal["lapis"] if (ctx.t // 2) % 2 == 0 else ctx.pal["gold"], 0.58)


def _beard(ctx: Ctx):
    """Der geflochtene Bart: Lapis mit goldenen Ringen."""
    return pick(ctx.pal["gold"] if ctx.t % 3 == 0 else ctx.pal["lapis"], 0.55 + _LIT[ctx.face])


def _gold(ctx: Ctx):
    v = 0.62 + _LIT[ctx.face] - rel_y(ctx) * 0.15 + _n(ctx, 1.0, 506) * 0.08
    if ctx.cube.tag == "uraeus" and ctx.face == "front" and ctx.t == 1:
        return _glow(ctx, pick(ctx.pal["carnelian"], 0.9), 0.7)                   # die Augen der Kobra
    if ctx.cube.tag in ("bracer", "belt") and ctx.face not in ("top", "bottom") and ctx.t in (1, ctx.h - 2):
        return pick(ctx.pal["lapis"], 0.5)
    return pick(ctx.pal["gold"], v)


def _regalia(ctx: Ctx):
    """Krummstab und Wedel: Bänder aus Gold und Lapis."""
    k = int((ctx.local[1] + ctx.local[2]) * 1.0) % 3
    pal = ctx.pal["gold"] if k else ctx.pal["lapis"]
    return pick(pal, 0.55 + _LIT[ctx.face])


def _beads(ctx: Ctx):
    k = int(ctx.local[1] * 1.5) % 3
    pal = (ctx.pal["gold"], ctx.pal["carnelian"], ctx.pal["turq"])[k]
    return pick(pal, 0.6 + _LIT[ctx.face])


def materials(variant: str) -> dict:
    return {"linen": _linen, "mask": _mask, "nemes": _nemes, "collar": _collar, "pectoral": _pectoral, "kilt": _kilt, "apron": _apron,
            "beard": _beard, "gold": _gold, "regalia": _regalia, "beads": _beads}
