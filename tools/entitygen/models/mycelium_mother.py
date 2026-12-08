"""
Myzelmutter (3.3.5, Endgegnerin der Pilzhöhle): eine hagere, gebeugte Gestalt, gewoben aus weißem Myzel. Statt der Beine schleppt sie
einen glockenförmigen Rock aus tausend Fäden, der am Saum ausfranst; über die Schultern fällt ein Schleier aus Gespinst, das Haupt steckt
in einer spitzen Kapuze, in deren Schatten nur zwei schmale türkise Augen leuchten. Auf der Kapuze trägt sie eine Krone aus leuchtend
türkisen Glimmhütchen. Die Arme sind lang und dünn und enden in Wurzelfingern; auf dem Rücken wachsen Stufen von Baumpilzen, deren
Ränder im Dunkeln glimmen, und durch Leib und Arme ziehen sich feine, leuchtende Adern.

Knochen-Namen (skirt, skirt_mid, skirt_low, body, veil, shoulder_cap_0..2, head, crown_0..4, <seite>_arm, <seite>_forearm,
<seite>_hand, bracket_0..2) werden in MyceliumMotherModel (Java) animiert. Gebaut wie eine große Frau (Boden bei y = 24), im Spiel 1,6-mal so groß.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "mycelium_mother": {
        "mycel": ramp("#7a6c86", "#fffdf8", steps=9, hue_shift=0.0),
        "thread": ramp("#6a5c78", "#fffaf2", steps=8, hue_shift=0.0),
        "glow": ramp("#087a70", "#c4fff4", steps=7, hue_shift=0.0),
        "bracket": ramp("#3a2418", "#ecd4a6", steps=7, hue_shift=0.0),
        "root": ramp("#3a3036", "#b0a29e", steps=6, hue_shift=0.0),
        "eye": ramp("#088a7c", "#eafffc", steps=6, hue_shift=0.0),
        "shade": ramp("#0c0810", "#3e344a", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.08, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}
# die Glimmhütchen der Krone: (Ansatz, Drehung, Stiel-Höhe, Hut-Breite)
CROWN = (((0.0, -6.4, -1.4), (-14, 0, 0), 3.4, 3.0),
         ((-2.1, -6.2, -0.6), (-6, 0, -30), 2.8, 2.6),
         ((2.1, -6.2, -0.6), (-6, 0, 30), 2.8, 2.6),
         ((-1.6, -6.4, 1.6), (22, 0, -18), 2.2, 2.2),
         ((1.6, -6.4, 1.6), (22, 0, 18), 2.2, 2.2))
# Glimmhütchen auf den Schultern (am Schleier): (Ansatz, Drehung, Stiel-Höhe, Hut-Breite)
SHOULDER = (((3.6, -0.4, -0.6), (0, 0, 18), 1.8, 2.0),
            ((2.4, -0.4, 1.4), (12, 0, 8), 1.3, 1.5),
            ((-3.4, -0.4, 0.4), (4, 0, -16), 1.5, 1.7))
# die Baumpilze auf dem Rücken: (Ansatz, Drehung, Breite, Tiefe)
BRACKETS = (((-1.4, -8.0, 2.6), (-18, 0, -6), 5.4, 3.2),
            ((1.8, -5.2, 2.6), (-16, 0, 8), 4.6, 2.8),
            ((-0.8, -2.6, 2.6), (-14, 0, -4), 3.8, 2.4))


def build() -> Model:
    m = Model("mycelium_mother", 128, 128)
    m.tex_res = 2

    # der Rock aus Fäden: eine Glocke in drei Stufen, unten ausgefranst
    m.bone("skirt", "root", pivot=(0, 10.0, 0))
    m.cube("skirt", (-5.0, 0, -4.2), (10.0, 5.0, 8.4), "thread", tag="skirt")
    m.bone("skirt_mid", "skirt", pivot=(0, 5.0, 0))
    m.cube("skirt_mid", (-6.4, 0, -5.4), (12.8, 4.6, 10.8), "thread", tag="skirt")
    m.bone("skirt_low", "skirt_mid", pivot=(0, 4.6, 0))
    m.cube("skirt_low", (-7.8, 0, -6.8), (15.6, 4.4, 13.6), "thread", tag="hem")
    # der hagere, gebeugte Leib
    m.bone("body", "root", pivot=(0, 10.5, 0), rotation=(18, 0, 0))
    m.cube("body", (-3.2, -1.6, -2.4), (6.4, 2.2, 4.8), "mycel", tag="waist")
    m.cube("body", (-3.8, -10.0, -2.6), (7.6, 8.6, 5.2), "mycel", tag="torso")
    # der Schleier über den Schultern
    m.bone("veil", "body", pivot=(0, -10.0, 0))
    m.cube("veil", (-4.8, -0.4, -3.2), (9.6, 6.0, 6.4), "veil", tag="veil")
    # das Haupt in der spitzen Kapuze (vorn offen, mit Saum), darauf die Krone aus Glimmhütchen
    m.bone("head", "body", pivot=(0, -10.2, -1.0), rotation=(-14, 0, 0))
    m.cube("head", (-2.2, -5.0, -2.4), (4.4, 5.0, 4.4), "face")
    m.cube("head", (-3.2, -6.2, -3.2), (6.4, 7.0, 6.6), "hood", faces=("top", "west", "east", "back"))
    m.cube("head", (-3.2, -6.2, -3.6), (1.0, 7.0, 0.4), "hood", tag="rim")
    m.cube("head", (2.2, -6.2, -3.6), (1.0, 7.0, 0.4), "hood", tag="rim")
    m.cube("head", (-2.2, -6.2, -3.6), (4.4, 1.0, 0.4), "hood", tag="rim")
    m.cube("head", (-2.0, -7.0, 1.4), (4.0, 2.4, 3.6), "hood", tag="tip", faces=("top", "west", "east", "back", "bottom"))
    for i, (pivot, rot, stem, capw) in enumerate(CROWN):
        name = f"crown_{i}"
        m.bone(name, "head", pivot=pivot, rotation=rot)
        m.cube(name, (-0.4, -stem, -0.4), (0.8, stem, 0.8), "glow_stem")
        m.cube(name, (-capw / 2, -stem - 0.9, -capw / 2), (capw, 0.9, capw), "glow_cap")
        m.cube(name, (-capw / 2 + 0.5, -stem - 1.4, -capw / 2 + 0.5), (capw - 1.0, 0.5, capw - 1.0), "glow_cap")
    # Glimmhütchen auf den Schultern
    for i, (pivot, rot, stem, capw) in enumerate(SHOULDER):
        name = f"shoulder_cap_{i}"
        m.bone(name, "veil", pivot=pivot, rotation=rot)
        m.cube(name, (-0.35, -stem, -0.35), (0.7, stem, 0.7), "glow_stem")
        m.cube(name, (-capw / 2, -stem - 0.8, -capw / 2), (capw, 0.8, capw), "glow_cap")
    # die Baumpilze auf dem Rücken
    for i, (pivot, rot, w, d) in enumerate(BRACKETS):
        name = f"bracket_{i}"
        m.bone(name, "body", pivot=pivot, rotation=rot)
        m.cube(name, (-w / 2, -0.6, 0), (w, 1.2, d), "bracket")
    # lange, dünne Arme mit Wurzelfingern
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(4.4 * sx, -9.0, 0), rotation=(-6, 0, -12 * sx))
        m.cube(arm, (-1.2, -1.0, -1.2), (2.4, 9.6, 2.4), "mycel", tag="arm")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 8.4, 0), rotation=(-26, 0, 0))
        m.cube(fore, (-1.0, 0, -1.0), (2.0, 8.0, 2.0), "mycel", tag="arm")
        hand = f"{side}_hand"
        m.bone(hand, fore, pivot=(0, 7.8, 0))
        m.cube(hand, (-1.2, 0, -0.9), (2.4, 1.4, 1.8), "root", tag="palm")
        for k in range(4):
            m.cube(hand, (-1.15 + k * 0.75, 1.2, -0.5 + (0.25 if k in (0, 3) else 0.0)), (0.5, 4.0 - abs(k - 1.5) * 0.6, 0.5),
                   "root", tag="finger")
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


def _vein(ctx: Ctx, seed: int) -> bool:
    """Liegt das Texel auf einer der feinen, leuchtenden Adern (Grate eines Rauschens, nur hier und da)?"""
    x, y, z = ctx.world
    r = abs(noise3(x * 0.38, y * 0.26, z * 0.38, seed) - 0.5)
    return r < 0.02 and noise3(x * 0.2, y * 0.2, z * 0.2, seed + 1) > 0.42


def _mycel_col(ctx: Ctx, base: float):
    """Gewobenes Myzel: verfilzt, fast weiß mit lila Schatten und feinen Fäden; hier und da eine leuchtende Ader."""
    if ctx.face == "bottom":
        return pick(ctx.pal["mycel"], base - 0.3)
    v = base + _LIT[ctx.face] + _n(ctx, 0.7, 541) * 0.1 - rel_y(ctx) * 0.1
    if hash01(ctx.u, ctx.v, "felt") > 0.86:
        v += 0.08
    elif hash01(ctx.u, ctx.v, "dark") > 0.9:
        v -= 0.16
    if ctx.face != "top" and _vein(ctx, 542):
        return _glow(ctx, pick(ctx.pal["glow"], 0.85), 0.75)
    return pick(ctx.pal["mycel"], v)


def _mycel(ctx: Ctx):
    return _mycel_col(ctx, 0.84)


def _thread(ctx: Ctx):
    """Der Rock: tausend senkrechte Fäden in Weiß und Lila, ein paar leuchtende darunter; der Saum franst aus."""
    tag = ctx.cube.tag
    if ctx.face == "top":
        return pick(ctx.pal["thread"], 0.62 + _n(ctx, 1.0, 543) * 0.1)
    if ctx.face == "bottom":
        return pick(ctx.pal["shade"], 0.7)
    col_h = hash01(ctx.u, "strand")
    r = rel_y(ctx)
    if tag == "hem" and r > 0.45 + col_h * 0.55:
        return None                                                                   # jede Faser endet in einer anderen Höhe
    y = ctx.world[1]
    sway = math.sin(ctx.world[0] * 0.9 + ctx.world[2] * 0.7) * 0.05                  # weiche Falten
    v = 0.72 + col_h * 0.24 + sway + _LIT[ctx.face] - (y - 10.0) * 0.016 + _n(ctx, 0.6, 544) * 0.05
    if hash01(ctx.u, "lit") > 0.95 and ctx.face != "top":
        return _glow(ctx, pick(ctx.pal["glow"], 0.8 - r * 0.2), 0.6)                # leuchtende Fäden
    if hash01(ctx.u, ctx.v // 3, "knot") > 0.94:
        v += 0.08                                                                      # Knoten im Faden
    return pick(ctx.pal["thread"], v)


def _veil(ctx: Ctx):
    """Der Schleier: dünnes Gespinst, das von den Schultern fällt – Fäden mit Lücken, unten in Spitzen ausfransend."""
    if ctx.face == "top":
        return pick(ctx.pal["thread"], 0.84 + _n(ctx, 1.0, 545) * 0.1)
    if ctx.face == "bottom":
        return None
    r = rel_y(ctx)
    col_h = hash01(ctx.u, "veil")
    if r > 0.45 + col_h * 0.55:
        return None
    if r > 0.3 and hash01(ctx.u, ctx.v, "gap") > 0.82:
        return None
    return pick(ctx.pal["thread"], 0.78 + col_h * 0.2 + _LIT[ctx.face] - r * 0.15)


def _hood(ctx: Ctx):
    """Die spitze Kapuze aus Fäden: dicht gewoben, der Saum vorn etwas dunkler; unten fallen die Fäden auf die Schultern."""
    tag = ctx.cube.tag
    if ctx.face == "bottom":
        return pick(ctx.pal["thread"], 0.45)
    if tag == "rim":
        return pick(ctx.pal["thread"], 0.66 + hash01(ctx.u, ctx.v) * 0.1 + _LIT[ctx.face])
    if ctx.face == "top":
        return pick(ctx.pal["thread"], 0.84 + _n(ctx, 1.2, 546) * 0.08)
    col_h = hash01(ctx.u, "hood")
    if tag != "tip" and rel_y(ctx) > 0.74 + col_h * 0.26:
        return None
    return pick(ctx.pal["thread"], 0.74 + col_h * 0.22 + _LIT[ctx.face] - rel_y(ctx) * 0.12)


def _face(ctx: Ctx):
    """Das Gesicht im Schatten der Kapuze: fast schwarz, nur zwei schmale, türkis leuchtende Augen und ein bleicher Schimmer am Kinn."""
    if ctx.face != "front":
        return pick(ctx.pal["shade"], 0.3)
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    cx = (w - 1) / 2
    for ex in (cx - 2.0, cx + 2.0):
        dx, dy = s - ex, t - 4.0
        if abs(dx) <= 1.5 and abs(dy) <= 0.55:
            return _glow(ctx, pick(ctx.pal["eye"], 0.98 if abs(dx) < 0.8 else 0.82))
        if abs(dx) <= 1.0 and 0.55 < dy <= 1.5:
            return _glow(ctx, pick(ctx.pal["glow"], 0.35), 0.35)                     # ein schwacher Schein unter den Augen
    return pick(ctx.pal["shade"], 0.22 + t / h * 0.12 + (hash01(ctx.u, ctx.v) - 0.5) * 0.08)


def _glow_stem(ctx: Ctx):
    return _glow(ctx, pick(ctx.pal["glow"], 0.55 + (1.0 - rel_y(ctx)) * 0.25 + _LIT[ctx.face]), 0.6)


def _glow_cap(ctx: Ctx):
    """Glimmhütchen: leuchtend türkis, oben am hellsten, mit hellen Punkten."""
    if ctx.face == "bottom":
        return _glow(ctx, pick(ctx.pal["glow"], 0.55), 0.6)
    v = 0.74 + _LIT[ctx.face] + (0.14 if ctx.face == "top" else 0.0)
    if hash01(ctx.u, ctx.v, "spark") > 0.82:
        v = 1.0
    return _glow(ctx, pick(ctx.pal["glow"], v))


def _bracket(ctx: Ctx):
    """Baumpilze: oben braune und ockerfarbene Ringe (Zuwachszonen), der äußere Rand leuchtet türkis, unten helle Poren."""
    if ctx.face == "bottom":
        return pick(ctx.pal["mycel"], 0.66 + (0.08 if (ctx.s + ctx.t) % 2 else 0.0))
    _, _, lz = ctx.local
    edge = lz / ctx.cube.size[2]                                                     # 0 am Rücken .. 1 am Rand
    if ctx.face == "back":
        # der Rand: oben eine leuchtende Linie, darunter ocker
        if ctx.t == 0:
            return _glow(ctx, pick(ctx.pal["glow"], 0.85), 0.9)
        return pick(ctx.pal["bracket"], 0.78 - ctx.t * 0.06)
    if ctx.face == "top" and edge > 0.88:
        return _glow(ctx, pick(ctx.pal["glow"], 0.8 + hash01(ctx.u, ctx.v) * 0.15), 0.9)
    band = math.sin(edge * 16.0 + _n(ctx, 1.0, 548) * 2.0)
    return pick(ctx.pal["bracket"], 0.42 + band * 0.18 + edge * 0.3 + _LIT[ctx.face])


def _root(ctx: Ctx):
    """Wurzelfinger: grau-braun, knotig, die Spitzen dunkler."""
    v = 0.62 + _LIT[ctx.face] + _n(ctx, 1.2, 549) * 0.1
    if ctx.cube.tag == "finger":
        v -= rel_y(ctx) * 0.35
    if hash01(ctx.u, ctx.v, "knot") > 0.88:
        v += 0.12
    return pick(ctx.pal["root"], v)


def materials(variant: str) -> dict:
    return {"mycel": _mycel, "thread": _thread, "veil": _veil, "hood": _hood, "face": _face, "glow_stem": _glow_stem,
            "glow_cap": _glow_cap, "bracket": _bracket, "root": _root}
