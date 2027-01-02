"""
Goblin-Händler (3.3.2): ein kleiner, krummer Goblin, gut einen Block groß, der in den Dungeons seinen Stand hat – grüne, warzige Haut,
lange spitze Ohren mit einem Messingring, eine große Hakennase, ein breites, schiefes Grinsen mit einem Goldzahn und schlaue,
bernsteingelbe Augen. Auf dem Kopf eine schlaffe Zipfelmütze, am Leib ein geflicktes Wams über einem Hemd, um den Bauch ein Gurt mit
Beutel. Auf dem Rücken eine riesige Kiepe voller Waren (eine Deckenrolle obenauf, eine Pfanne an der Seite), an der Hüfte eine kleine
Laterne, die warm glüht.

Knochen-Namen werden in GoblinTraderModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "goblin_trader": {
        "skin": ramp("#14240a", "#9ccc58", steps=8, hue_shift=0.02),
        "wart": ramp("#1e3010", "#6a8a3a", steps=5),
        "eye": ramp("#5a3202", "#ffe27a", steps=7),
        "tooth": ramp("#8a7a60", "#fff6e0", steps=5),
        "gold": ramp("#5a3a06", "#ffe48a", steps=6),
        "mouth": ramp("#140402", "#6a1a0a", steps=5),
        "cloth": ramp("#1a0c06", "#a0522a", steps=7),
        "shirt": ramp("#2a2418", "#d8cca6", steps=6),
        "hood": ramp("#0c1008", "#4c6a2e", steps=6, hue_shift=0.04),
        "leather": ramp("#140a04", "#86562e", steps=6),
        "wicker": ramp("#2a1a08", "#c8a060", steps=6),
        "blanket": ramp("#1a0a14", "#a03a5a", steps=6),
        "iron": ramp("#141418", "#8a8c96", steps=6),
        "flame": ramp("#8a3a02", "#fff4b0", steps=7),
        "brass": ramp("#3a2406", "#f2d27a", steps=6),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("goblin_trader", 128, 64)
    m.tex_res = 2

    m.bone("body", pivot=(0, 14.0, 0), rotation=(8, 0, 0))
    m.cube("body", (-3.0, -6.5, -2.2), (6.0, 7.0, 4.4), "vest")
    m.cube("body", (-3.3, -2.2, -2.6), (6.6, 1.2, 5.2), "belt")
    m.cube("body", (1.2, -2.6, -3.3), (2.0, 2.2, 1.0), "pouch")
    m.bone("head", "body", pivot=(0, -6.5, -0.4), rotation=(-8, 0, 0))
    m.cube("head", (-3.5, -6.0, -3.5), (7.0, 6.0, 6.0), "head")
    m.cube("head", (-0.8, -3.4, -5.2), (1.6, 2.6, 1.8), "nose")
    m.cube("head", (-0.6, -1.4, -5.0), (1.2, 0.8, 1.2), "nose")
    m.bone("hood", "head", pivot=(0, -6.0, 0), rotation=(-18, 0, 0))
    m.cube("hood", (-3.8, -1.6, -3.8), (7.6, 2.2, 6.8), "hood")
    m.cube("hood", (-2.6, -3.4, -2.2), (5.2, 2.0, 4.8), "hood")
    m.bone("hood_tip", "hood", pivot=(0, -3.2, 1.6), rotation=(-48, 0, 0))
    m.cube("hood_tip", (-1.4, -3.4, -1.2), (2.8, 3.6, 2.6), "hood")
    m.cube("hood_tip", (-0.6, -5.4, -0.6), (1.2, 2.2, 1.2), "hood_end")
    for side, sx in (("right", -1), ("left", 1)):
        ear = f"{side}_ear"
        m.bone(ear, "head", pivot=(3.5 * sx, -3.2, -0.5), rotation=(0, 14 * sx, -8 * sx))
        m.cube(ear, (0 if sx > 0 else -5.0, -1.4, -0.25), (5.0, 2.8, 0.5), "ear")
        m.cube(ear, (0 if sx > 0 else -7.5, -0.7, -0.2), (7.5, 1.4, 0.4), "ear")
        if sx > 0:
            m.cube(ear, (2.0, 1.2, -0.4), (0.8, 0.8, 0.8), "brass")
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(3.6 * sx, -5.6, 0), rotation=(-12, 0, -10 * sx))
        m.cube(arm, (-0.9, -0.6, -0.9), (1.8, 4.6, 1.8), "sleeve")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 4.2, 0), rotation=(-26, 0, 0))
        m.cube(fore, (-0.75, 0, -0.75), (1.5, 3.8, 1.5), "skin")
        m.cube(fore, (-1.1, 3.6, -1.3), (2.2, 2.0, 2.4), "skin", tag="hand")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(1.5 * sx, 0.4, 0), rotation=(-10, 0, 0))
        m.cube(leg, (-1.0, 0, -1.0), (2.0, 4.6, 2.0), "trousers")
        shin = f"{side}_shin"
        m.bone(shin, leg, pivot=(0, 4.4, 0), rotation=(18, 0, 0))
        m.cube(shin, (-0.85, 0, -0.85), (1.7, 4.4, 1.7), "skin")
        m.cube(shin, (-1.2, 3.9, -3.0), (2.4, 1.1, 3.8), "skin", tag="foot")
    # die Kiepe: ein Weidenkorb voller Waren, obenauf die Deckenrolle, seitlich eine Pfanne
    m.bone("pack", "body", pivot=(0, -6.0, 2.2), rotation=(-6, 0, 0))
    m.cube("pack", (-3.6, -1.5, 0), (7.2, 8.0, 4.4), "wicker")
    m.cube("pack", (-3.9, -2.8, 0.4), (7.8, 1.6, 3.6), "blanket")
    m.cube("pack", (3.6, 1.5, 1.0), (0.6, 3.6, 3.0), "iron")
    m.cube("pack", (-3.0, 7.0, 0.4), (6.0, 0.6, 3.6), "leather")
    # die Laterne an der linken Hüfte
    m.bone("lantern", "body", pivot=(3.4, -1.8, -0.6), rotation=(0, 0, 6))
    m.cube("lantern", (-0.2, 0, -0.9), (0.4, 1.0, 0.4), "iron")
    m.cube("lantern", (-0.9, 1.0, -1.6), (1.8, 2.4, 1.8), "lamp")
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
    v = base + _LIT[ctx.face] + _n(ctx, 0.5, 91) * 0.12 - rel_y(ctx) * 0.05
    col = pick(ctx.pal["skin"], v)
    # Warzen
    if hash01(ctx.u * 7 + 3, ctx.v * 5 + 1) > 0.965:
        col = pick(ctx.pal["wart"], 0.6)
    return col


def _skin(ctx: Ctx):
    if ctx.cube.tag == "hand" and ctx.face in ("front", "back") and ctx.s % 2 == 1 and rel_y(ctx) > 0.55:
        return pick(ctx.pal["wart"], 0.2)                                          # Knotenfinger
    if ctx.cube.tag == "foot" and ctx.face == "top" and ctx.s % 2 == 0 and ctx.t <= 1:
        return pick(ctx.pal["wart"], 0.3)                                          # Zehen
    return _skin_col(ctx, 0.55)


def _head(ctx: Ctx):
    """Schlaue Bernsteinaugen unter schweren Brauen, ein breites, schiefes Grinsen mit einem Goldzahn."""
    face, s, t, w = ctx.face, ctx.s, ctx.t, ctx.w
    if face == "front":
        for k, ex in enumerate((w * 0.25, w * 0.75 - 1)):
            if abs(s - ex) <= 1.0 and 4 <= t <= 5:
                if t == 5 and (s - ex) > 0:
                    return pick(ctx.pal["mouth"], 0.2)                             # Pupille
                return _glow(ctx, pick(ctx.pal["eye"], 0.9 if t == 4 else 0.7), 0.6)
            if abs(s - ex) <= 1.6 and t == 3:
                return pick(ctx.pal["wart"], 0.15)                                 # schwere Brauen
        if t in (8, 9) and 2 <= s <= w - 3:
            if t == 8 and s % 2 == 0:
                return pick(ctx.pal["gold"], 0.85) if s == w // 2 + 2 else pick(ctx.pal["tooth"], 0.8)
            return pick(ctx.pal["mouth"], 0.35)
        if t == 7 and s in (2, w - 2):
            return pick(ctx.pal["mouth"], 0.4)                                     # Mundwinkel
    return _skin_col(ctx, 0.58)


def _nose(ctx: Ctx):
    return _skin_col(ctx, 0.62 + (0.06 if ctx.face == "top" else 0.0))


def _ear(ctx: Ctx):
    if ctx.face in ("front", "back") and ctx.t == ctx.h // 2:
        return pick(ctx.pal["skin"], 0.74)
    return _skin_col(ctx, 0.5)


def _vest(ctx: Ctx):
    """Das geflickte Wams: vorn offen, darunter das helle Hemd; ein paar Flicken und Messingknöpfe."""
    if ctx.face == "front" and ctx.w // 2 - 1 <= ctx.s <= ctx.w // 2:
        if ctx.t % 3 == 1:
            return pick(ctx.pal["brass"], 0.7)
        return pick(ctx.pal["shirt"], 0.55 + _LIT[ctx.face])
    v = 0.45 + _LIT[ctx.face] + _n(ctx, 0.8, 92) * 0.14
    if _n(ctx, 0.35, 93) > 0.3:
        return pick(ctx.pal["leather"], v)                                         # Flicken
    return pick(ctx.pal["cloth"], v)


def _sleeve(ctx: Ctx):
    return pick(ctx.pal["shirt"], 0.5 + _LIT[ctx.face] + _n(ctx, 0.9, 94) * 0.12)


def _trousers(ctx: Ctx):
    return pick(ctx.pal["cloth"], 0.3 + _LIT[ctx.face] + _n(ctx, 0.9, 95) * 0.1)


def _belt(ctx: Ctx):
    if ctx.face == "front" and abs(ctx.s - ctx.w // 2) <= 1:
        return pick(ctx.pal["brass"], 0.75)
    return pick(ctx.pal["leather"], 0.35 + _LIT[ctx.face])


def _pouch(ctx: Ctx):
    return pick(ctx.pal["leather"], 0.55 + _LIT[ctx.face] + _n(ctx, 1.0, 96) * 0.1)


def _hood(ctx: Ctx):
    return pick(ctx.pal["hood"], 0.42 + _LIT[ctx.face] + _n(ctx, 0.7, 97) * 0.14 + (0.08 if ctx.t == 0 else 0.0))


def _hood_end(ctx: Ctx):
    return pick(ctx.pal["gold"], 0.6 + _LIT[ctx.face])                             # ein Messingglöckchen am Zipfel


def _wicker(ctx: Ctx):
    weave = (ctx.s + (ctx.t // 2)) % 2 == 0
    v = 0.4 + _LIT[ctx.face] + (0.12 if weave else -0.05) + _n(ctx, 1.1, 98) * 0.08
    if ctx.face == "top":
        # oben ragen Waren heraus: Flaschen, ein Brot, eine Schriftrolle
        h = hash01(ctx.s // 2, ctx.t // 2)
        if h > 0.7:
            return pick(ctx.pal["shirt"], 0.75)
        if h > 0.45:
            return pick(ctx.pal["cloth"], 0.6)
        return pick(ctx.pal["leather"], 0.3)
    return pick(ctx.pal["wicker"], v)


def _blanket(ctx: Ctx):
    stripe = ctx.s % 4 in (0, 1)
    return pick(ctx.pal["blanket"], 0.45 + _LIT[ctx.face] + (0.15 if stripe else 0.0))


def _leather(ctx: Ctx):
    return pick(ctx.pal["leather"], 0.4 + _LIT[ctx.face])


def _iron(ctx: Ctx):
    return pick(ctx.pal["iron"], 0.4 + _LIT[ctx.face] + _n(ctx, 1.2, 99) * 0.1)


def _lamp(ctx: Ctx):
    if ctx.face in ("top", "bottom") or ctx.s in (0, ctx.w - 1):
        return pick(ctx.pal["iron"], 0.45 + _LIT[ctx.face])
    return _glow(ctx, pick(ctx.pal["flame"], 0.7 + hash01(ctx.u, ctx.v) * 0.3))


def _brass(ctx: Ctx):
    return pick(ctx.pal["brass"], 0.55 + _LIT[ctx.face])


def materials(variant: str) -> dict:
    return {"skin": _skin, "head": _head, "nose": _nose, "ear": _ear, "vest": _vest, "sleeve": _sleeve, "trousers": _trousers,
            "belt": _belt, "pouch": _pouch, "hood": _hood, "hood_end": _hood_end, "wicker": _wicker, "blanket": _blanket,
            "leather": _leather, "iron": _iron, "lamp": _lamp, "brass": _brass}
