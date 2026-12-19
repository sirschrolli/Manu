"""
Klagegeist (3.2.11, Gruft): der Geist einer Frau, die in der Gruft um ihre Toten klagt – fahl, halb durchsichtig, bläulich weiß.
Sie schwebt eine Handbreit über dem Boden; ihr zerschlissenes Totenhemd läuft nach unten in Nebelfetzen aus. Langes weißes Haar
weht hinter ihr, ein zerrissener Schleier liegt über dem Kopf. Das Gesicht ist hohlwangig, die Augen schwarze Höhlen mit einem
blassen Licht darin, der Mund ein offener Schrei. Die dürren Arme mit langen Fingern streckt sie nach den Lebenden aus.

Knochen-Namen werden in WailingSpiritModel (Java) animiert. Die Textur hat halbdurchsichtige Bereiche (Darstellung durchscheinend).
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "wailing_spirit": {
        "ghost": ramp("#16303e", "#bfeaf4", steps=8, hue_shift=-0.02),
        "hair": ramp("#4a6874", "#f4ffff", steps=7),
        "veil": ramp("#2a4450", "#cfe8ee", steps=6),
        "hollow": ramp("#020406", "#10202a", steps=4),
        "eye": ramp("#3a8aa0", "#f0ffff", steps=6),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.12}


def build() -> Model:
    m = Model("wailing_spirit", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 9.0, 0))
    m.cube("body", (-3.0, -2.0, -2.0), (6.0, 3.0, 4.0), "gown")
    m.bone("chest", "body", pivot=(0, -2.0, 0), rotation=(8, 0, 0))
    m.cube("chest", (-3.5, -9.0, -2.2), (7.0, 9.0, 4.4), "gown", tag="bodice")
    m.cube("chest", (-1.2, -10.2, -1.2), (2.4, 1.4, 2.4), "skin")                 # Hals
    m.bone("head", "chest", pivot=(0, -10.0, 0), rotation=(-6, 0, 0))
    m.cube("head", (-3.0, -7.0, -3.2), (6.0, 7.0, 6.0), "face")
    m.cube("head", (-3.5, -7.6, -3.4), (7.0, 1.6, 6.8), "hair", tag="crown")
    m.cube("head", (-3.6, -6.6, -2.6), (1.0, 6.4, 6.0), "hair", tag="side")
    m.cube("head", (2.6, -6.6, -2.6), (1.0, 6.4, 6.0), "hair", tag="side")
    # langes Haar, das nach hinten weht (zwei Teile, damit es schwingt)
    m.bone("hair", "head", pivot=(0, -6.0, 3.0), rotation=(24, 0, 0))
    m.cube("hair", (-3.4, 0, 0), (6.8, 9.0, 1.4), "hair", tag="long")
    m.bone("hair_low", "hair", pivot=(0, 8.6, 0.4), rotation=(18, 0, 0))
    m.cube("hair_low", (-3.0, 0, -0.6), (6.0, 8.0, 1.2), "hair", tag="tips")
    # der zerrissene Schleier über dem Kopf
    m.bone("veil", "head", pivot=(0, -7.8, -1.0), rotation=(10, 0, 0))
    m.cube("veil", (-4.0, -0.4, -2.8), (8.0, 0.6, 8.0), "veil", tag="top")
    m.cube("veil", (-4.0, 0, 4.6), (8.0, 9.0, 0.5), "veil", tag="drape")
    # dürre Arme, nach vorn gestreckt
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "chest", pivot=(4.0 * sx, -8.0, 0), rotation=(-60, 0, -8 * sx))
        m.cube(arm, (-1.0, -0.5, -1.0), (2.0, 7.0, 2.0), "sleeve")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 6.5, 0), rotation=(-16, 0, 0))
        m.cube(fore, (-0.8, 0, -0.8), (1.6, 6.0, 1.6), "skin")
        m.cube(fore, (-1.2, 5.6, -0.7), (2.4, 3.6, 1.4), "skin", tag="hand")
    # das Totenhemd läuft unten in Nebel aus
    m.bone("gown", "body", pivot=(0, 1.0, 0))
    m.cube("gown", (-3.6, 0, -2.4), (7.2, 7.0, 4.8), "gown", tag="skirt")
    m.bone("gown_low", "gown", pivot=(0, 6.8, 0), rotation=(6, 0, 0))
    m.cube("gown_low", (-3.0, 0, -2.0), (6.0, 6.0, 4.0), "gown", tag="mist")
    m.bone("gown_tip", "gown_low", pivot=(0, 5.8, 0.4), rotation=(12, 0, 0))
    m.cube("gown_tip", (-2.0, 0, -1.4), (4.0, 4.0, 2.8), "gown", tag="wisp")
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


def _skin(ctx: Ctx):
    v = 0.68 + _LIT[ctx.face] + _n(ctx, 0.6, 61) * 0.1
    if ctx.cube.tag == "hand" and ctx.face in ("front", "back") and ctx.s % 2 == 1 and rel_y(ctx) > 0.35:
        return None                                                               # lange, einzelne Finger
    return _alpha(pick(ctx.pal["ghost"], v), 0.68)


def _face(ctx: Ctx):
    """Hohlwangig: schwarze Augenhöhlen mit blassem Licht, ein weit offener Mund."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        for ex in (w * 0.27, w * 0.73 - 1):
            if abs(s - ex) <= 1.5 and 4 <= t <= 7:
                if abs(s - ex) <= 0.5 and t in (5, 6):
                    return _glow(ctx, pick(ctx.pal["eye"], 0.95 if t == 5 else 0.7))
                return _alpha(pick(ctx.pal["hollow"], 0.4), 0.95)
        # der offene Mund: ein langes, dunkles Oval
        if abs(s - (w - 1) / 2) <= 1.6 - abs(t - 10.5) * 0.35 and 8 <= t <= 13:
            return _alpha(pick(ctx.pal["hollow"], 0.2 + (t - 8) * 0.05), 0.95)
        # eingefallene Wangen
        if t in (8, 9, 10) and s in (1, 2, w - 3, w - 2):
            return _alpha(pick(ctx.pal["ghost"], 0.48), 0.8)
        return _alpha(pick(ctx.pal["ghost"], 0.8 - rel_y(ctx) * 0.08 + _n(ctx, 0.8, 62) * 0.06), 0.82)
    return _alpha(pick(ctx.pal["ghost"], 0.62 + _LIT[face]), 0.72)


def _hair(ctx: Ctx):
    """Langes weißes Haar in Strähnen, zu den Spitzen hin durchsichtiger und ausgefranst."""
    tag = ctx.cube.tag
    r = rel_y(ctx)
    strand = (ctx.s + (1 if ctx.face in ("west", "east") else 0)) % 3
    if tag in ("long", "tips") and ctx.face in ("front", "back", "west", "east"):
        if tag == "tips" and hash01(ctx.s, "tip") < (r - 0.3) * 1.4:
            return None
    v = 0.66 + _LIT[ctx.face] + (0.12 if strand == 0 else 0.0) - (0.08 if strand == 2 else 0.0) + _n(ctx, 0.7, 63) * 0.06
    a = 0.85 if tag != "tips" else 0.85 - r * 0.45
    return _alpha(pick(ctx.pal["hair"], v), a)


def _veil(ctx: Ctx):
    """Der Schleier: dünn, zerrissen, mit Löchern; hinten hängt er herab und franst aus."""
    r = rel_y(ctx)
    if ctx.cube.tag == "drape":
        if hash01(ctx.s // 2, "veil") < (r - 0.4) * 1.5 or _n(ctx, 0.6, 64) > 0.3:
            return None
    elif _n(ctx, 0.7, 65) > 0.34:
        return None
    return _alpha(pick(ctx.pal["veil"], 0.55 + _LIT[ctx.face] + _n(ctx, 1.0, 66) * 0.12), 0.6)


def _sleeve(ctx: Ctx):
    r = rel_y(ctx)
    if ctx.face in ("front", "back", "west", "east") and r > 0.7 and hash01(ctx.s, ctx.face, "cuff") < (r - 0.7) * 2.5:
        return None
    return _alpha(pick(ctx.pal["ghost"], 0.58 + _LIT[ctx.face] + _n(ctx, 0.8, 67) * 0.1), 0.6)


def _gown(ctx: Ctx):
    """Das Totenhemd: oben noch Stoff, nach unten immer mehr Nebel – durchsichtiger, in Fetzen."""
    tag = ctx.cube.tag
    r = rel_y(ctx)
    depth = {"bodice": 0.0, "": 0.15, "skirt": 0.3, "mist": 0.62, "wisp": 0.85}.get(tag, 0.3) + r * 0.2
    if ctx.face in ("front", "back", "west", "east", "bottom") and depth > 0.5:
        if hash01(ctx.u // 2, ctx.v // 3, "mist") < (depth - 0.5) * 1.3 or _n(ctx, 0.5, 68) > 0.42 - depth * 0.3:
            return None
    v = 0.6 + _LIT[ctx.face] + _n(ctx, 0.5, 69) * 0.12 - depth * 0.2 + (0.05 if (ctx.s // 2) % 2 else 0.0)
    return _alpha(pick(ctx.pal["ghost"], v), 0.66 - depth * 0.4)


def materials(variant: str) -> dict:
    return {"skin": _skin, "face": _face, "hair": _hair, "veil": _veil, "sleeve": _sleeve, "gown": _gown}
