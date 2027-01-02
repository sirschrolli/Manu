"""
Gruftkriecher (3.2.11, Gruft): ein Ghul, der auf allen vieren durch die Grüfte hetzt – ausgemergelt, die Haut fahl und
grünlich-grau, über den Flanken zeichnen sich die Rippen ab, über den krummen Rücken läuft der Grat der Wirbel. Die Arme sind
lang und dürr, die Hände enden in schwarzen Krallen; die Hinterbeine sind angewinkelt wie zum Sprung. Der Kopf hängt tief, kahl,
mit eingesunkenen, gelb glimmenden Augen und einem weit aufklappbaren Kiefer voller spitzer Zähne. Um die Hüfte hängen
Fetzen eines Leichentuchs.

Knochen-Namen werden in CryptCrawlerModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "crypt_crawler": {
        "skin": ramp("#2a2e26", "#c8ccb6", steps=8, hue_shift=-0.02),
        "vein": ramp("#1a1e24", "#5a6470", steps=5),
        "claw": ramp("#0a0806", "#5a4a3a", steps=5),
        "tooth": ramp("#6a6048", "#f4ecd0", steps=6),
        "mouth": ramp("#140404", "#6a1a1a", steps=5),
        "eye": ramp("#4a3a06", "#fff6a0", steps=7),
        "rag": ramp("#1a1812", "#8a826a", steps=6),
        "blood": ramp("#1a0404", "#7a1612", steps=5),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.2}


def build() -> Model:
    m = Model("crypt_crawler", 64, 96)
    m.tex_res = 2

    # der Rumpf: lang, schmal, der Rücken gekrümmt (vorn höher als die Hüfte)
    m.bone("body", pivot=(0, 12.0, 1.0), rotation=(-14, 0, 0))
    m.cube("body", (-3.5, -3.0, -8.0), (7.0, 6.0, 9.5), "torso")
    m.bone("hips", "body", pivot=(0, 0.5, 1.5), rotation=(18, 0, 0))
    m.cube("hips", (-3.0, -2.5, 0), (6.0, 5.0, 4.5), "torso")
    m.cube("hips", (-3.4, 0.5, -0.5), (6.8, 3.0, 5.3), "rag", tag="loin")
    m.bone("rag_back", "hips", pivot=(0, 2.8, 4.6), rotation=(8, 0, 0))
    m.cube("rag_back", (-2.5, 0, -0.4), (5.0, 5.0, 0.4), "rag", tag="flap")

    # Hals und Kopf, tief vor der Brust
    m.bone("neck", "body", pivot=(0, -0.5, -8.0), rotation=(30, 0, 0))
    m.cube("neck", (-1.4, -1.4, -2.6), (2.8, 2.8, 3.0), "torso")
    m.bone("head", "neck", pivot=(0, 0, -2.6), rotation=(-22, 0, 0))
    m.cube("head", (-2.6, -3.2, -4.6), (5.2, 4.6, 5.0), "head")
    m.cube("head", (-2.0, 1.4, -4.4), (4.0, 0.9, 3.8), "teeth", tag="upper")   # obere Zahnreihe
    m.bone("jaw", "head", pivot=(0, 1.2, -0.6), rotation=(22, 0, 0))
    m.cube("jaw", (-2.3, 0, -4.3), (4.6, 1.4, 4.3), "jaw")
    m.cube("jaw", (-1.9, -0.7, -4.0), (3.8, 0.7, 3.5), "teeth", tag="lower")

    # lange, dürre Arme mit Krallen
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(3.7 * sx, -1.0, -6.2), rotation=(-20, 0, -8 * sx))
        m.cube(arm, (-1.0, -0.5, -1.0), (2.0, 8.0, 2.0), "limb")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 7.5, 0), rotation=(26, 0, 0))
        m.cube(fore, (-0.9, 0, -0.9), (1.8, 7.0, 1.8), "limb")
        hand = f"{side}_hand"
        m.bone(hand, fore, pivot=(0, 6.8, 0), rotation=(-6, 0, 0))
        m.cube(hand, (-1.5, 0, -2.6), (3.0, 1.2, 3.4), "limb")
        for k, x in enumerate((-1.3, -0.25, 0.8)):
            m.cube(hand, (x, 0.3, -4.6), (0.6, 0.7, 2.2), "claw")

    # die Hinterbeine, angewinkelt wie zum Sprung
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "hips", pivot=(2.6 * sx, 1.0, 3.0), rotation=(-35, 0, 0))
        m.cube(leg, (-1.2, -0.5, -1.2), (2.4, 7.0, 2.4), "limb")
        shin = f"{side}_shin"
        m.bone(shin, leg, pivot=(0, 6.5, 0), rotation=(70, 0, 0))
        m.cube(shin, (-0.9, 0, -0.9), (1.8, 6.0, 1.8), "limb")
        foot = f"{side}_foot"
        m.bone(foot, shin, pivot=(0, 5.6, 0), rotation=(-35, 0, 0))
        m.cube(foot, (-1.2, -0.4, -3.2), (2.4, 1.0, 3.6), "limb")
        for x in (-1.0, 0.3):
            m.cube(foot, (x, -0.2, -4.6), (0.6, 0.6, 1.6), "claw")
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


def _skin_col(ctx: Ctx, base: float):
    v = base + _LIT[ctx.face] + _n(ctx, 0.22, 41) * 0.16 + (hash01(ctx.u, ctx.v) - 0.5) * 0.025
    col = pick(ctx.pal["skin"], v)
    # dunkle Adern (fein, nur hier und da)
    if abs(_n(ctx, 0.6, 42)) < 0.012 and ctx.face != "bottom" and _n(ctx, 0.2, 47) > 0.0:
        col = mix(col, pick(ctx.pal["vein"], 0.45), 0.4)
    return col


def _torso(ctx: Ctx):
    """Rumpf: oben der Grat der Wirbel, an den Flanken die Rippen, der Bauch eingefallen und dunkler."""
    face = ctx.face
    lx, ly, lz = ctx.local
    if face == "top":
        if abs(lx) < 0.7:
            return pick(ctx.pal["skin"], 0.78 if int(lz * 2) % 3 else 0.5)      # Wirbel
        if abs(lx) < 1.3:
            return pick(ctx.pal["skin"], 0.34)                                    # Schatten neben dem Grat
    if face in ("west", "east") and ctx.cube.size[2] > 8:
        if int(lz * 2 + 40) % 4 == 0 and rel_y(ctx) < 0.75:
            return pick(ctx.pal["skin"], 0.3 + _LIT[face])                        # Furchen zwischen den Rippen
        if int(lz * 2 + 40) % 4 == 1 and rel_y(ctx) < 0.75:
            return pick(ctx.pal["skin"], 0.78 + _LIT[face])                       # Rippe
    if face == "bottom":
        return pick(ctx.pal["skin"], 0.32 + _n(ctx, 0.8, 43) * 0.1)
    return _skin_col(ctx, 0.6)


def _limb(ctx: Ctx):
    col = _skin_col(ctx, 0.62 - rel_y(ctx) * 0.08)
    # die Hände dunkel vor Dreck und Blut
    if ctx.cube.size[0] >= 2.9 or rel_y(ctx) > 0.85 and ctx.cube.size[1] < 7:
        col = mix(col, pick(ctx.pal["blood"], 0.35), 0.35)
    return col


def _head(ctx: Ctx):
    """Der Kopf: kahl, eingesunkene Augenhöhlen mit gelber Glut, Nasenlöcher, der Mund klafft (Kiefer ist eigen)."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        # Augenhöhlen
        for ex in (w * 0.27, w * 0.73 - 1):
            if abs(s - ex) <= 1.5 and 2 <= t <= 4:
                if abs(s - ex) <= 0.5 and t == 3:
                    return _glow(ctx, pick(ctx.pal["eye"], 0.95))
                if abs(s - ex) <= 1.0 and t in (3, 4):
                    return _glow(ctx, pick(ctx.pal["eye"], 0.5), 0.55)
                return pick(ctx.pal["skin"], 0.18)
        if t in (5, 6) and s in (w // 2 - 1, w // 2):
            return pick(ctx.pal["skin"], 0.2 if t == 6 else 0.4)                  # Nasenlöcher
        if t >= h - 2:
            return pick(ctx.pal["mouth"], 0.3)                                    # Mundwinkel
    if face == "bottom":
        return pick(ctx.pal["mouth"], 0.35)
    if face == "top":
        return _skin_col(ctx, 0.66 + (0.06 if (ctx.s + ctx.t) % 5 == 0 else 0.0))
    return _skin_col(ctx, 0.6)


def _jaw(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["mouth"], 0.42 + _n(ctx, 1.0, 44) * 0.2)              # die Zunge, das Innere
    return _skin_col(ctx, 0.52)


def _teeth(ctx: Ctx):
    face = ctx.face
    if face in ("front", "west", "east"):
        upper = ctx.cube.tag == "upper"
        k = ctx.s % 2
        tip = (ctx.t == ctx.h - 1) if upper else (ctx.t == 0)
        if k == 1 and tip:
            return pick(ctx.pal["mouth"], 0.25)                                   # Lücken zwischen den Spitzen
        return pick(ctx.pal["tooth"], 0.7 - (0.12 if tip else 0.0) + hash01(ctx.u, ctx.v) * 0.1)
    if face == "top" and ctx.cube.tag == "lower":
        return pick(ctx.pal["tooth"], 0.6)
    if face == "bottom" and ctx.cube.tag == "upper":
        return pick(ctx.pal["tooth"], 0.55)
    return pick(ctx.pal["mouth"], 0.3)


def _claw(ctx: Ctx):
    return pick(ctx.pal["claw"], 0.3 + _LIT[ctx.face] + (0.25 if ctx.face == "top" else 0.0))


def _rag(ctx: Ctx):
    """Fetzen eines Leichentuchs: grau-braun, fleckig, unten ausgefranst."""
    face = ctx.face
    if ctx.cube.tag == "flap" and face in ("front", "back") and rel_y(ctx) > 0.55:
        if hash01(ctx.s, "fray") < (rel_y(ctx) - 0.55) * 2.2:
            return None
    if ctx.cube.tag == "loin" and face in ("front", "back", "west", "east") and rel_y(ctx) > 0.6:
        if hash01(ctx.s, face, "fray2") < (rel_y(ctx) - 0.6) * 2.0:
            return None
    v = 0.42 + _LIT[face] + _n(ctx, 0.7, 45) * 0.14 - rel_y(ctx) * 0.1
    col = pick(ctx.pal["rag"], v)
    if _n(ctx, 0.5, 46) > 0.25:
        col = mix(col, pick(ctx.pal["blood"], 0.3), 0.4)
    return col


def materials(variant: str) -> dict:
    return {"torso": _torso, "limb": _limb, "head": _head, "jaw": _jaw, "teeth": _teeth, "claw": _claw, "rag": _rag}
