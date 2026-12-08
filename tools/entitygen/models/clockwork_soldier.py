"""
Aufziehsoldat (3.3.6, Uhrwerk): ein Zinnsoldat, so groß wie ein Mann – lackiertes Blech, ein roter Rock mit zwei Reihen Messingknöpfen
und einer weißen Schärpe, goldene Schulterstücke, ein weißer Gürtel mit Schnalle, blaue Hosen mit weißem Streifen, schwarze Stiefel. Das
Gesicht ist bemaltes Porzellanblech: zwei schwarze Knopfaugen, rote Bäckchen, ein gezwirbelter Schnurrbart. Auf dem Kopf ein hoher
schwarzer Tschako mit Schirm, einem Messingschild (ein Zahnrad darauf) und einem roten Busch. Am rechten Arm ein Bajonett, und im Rücken
steckt ein großer Aufziehschlüssel aus Messing (Knochen key, er dreht sich in Java um seinen Schaft).

Knochen: body (> head, key, <seite>_arm > <seite>_forearm), <seite>_leg. Rechts ist -x, vorn ist -z, der Boden bei y = 24.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, pick, ramp, rel_y
from . import clockwork_common as cw

PALETTES = {
    "clockwork_soldier": cw.palette(
        red=ramp("#3a0806", "#ff6a4a", steps=8, hue_shift=0.0),
        navy=ramp("#080c22", "#5a6ab0", steps=7, hue_shift=0.0),
        white=ramp("#8a8a8e", "#ffffff", steps=6, hue_shift=0.0),
        tin=ramp("#8a7a66", "#fff8ee", steps=8, hue_shift=0.0),
        black=ramp("#06060a", "#4a4a56", steps=6, hue_shift=0.0),
        rouge=ramp("#b0303a", "#ff9a9a", steps=4, hue_shift=0.0),
        plume=ramp("#4a0404", "#ff5a40", steps=6, hue_shift=0.0),
    ),
}

_LIT = cw.LIT


def build() -> Model:
    m = Model("clockwork_soldier", 128, 64)
    m.tex_res = 2

    # ------------------------------------------------------------------ Beine: Hosen mit Streifen, Stiefel
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, pivot=(2.0 * sx, 14.0, 0.0))
        m.cube(leg, (-1.4, 0.0, -1.4), (2.8, 7.5, 2.8), "trousers")
        m.cube(leg, (-1.6, 7.0, -1.9), (3.2, 3.0, 3.6), "boot")
        m.cube(leg, (-1.6, 8.6, -2.8), (3.2, 1.4, 1.0), "boot", tag="toe")

    # ------------------------------------------------------------------ der Rock
    m.bone("body", pivot=(0.0, 14.0, 0.0))
    m.cube("body", (-4.0, -10.0, -2.2), (8.0, 10.0, 4.4), "coat")
    m.cube("body", (-4.3, -2.2, -2.5), (8.6, 1.3, 5.0), "belt")
    m.cube("body", (-4.1, -1.6, 1.7), (8.2, 4.6, 1.2), "coat_tail")
    m.cube("body", (-2.6, -10.8, -2.3), (5.2, 1.0, 4.6), "collar")
    for sx in (-1, 1):
        m.cube("body", (-5.6 if sx < 0 else 3.0, -10.4, -1.9), (2.6, 1.3, 3.8), "epaulette")

    # ------------------------------------------------------------------ der Aufziehschlüssel im Rücken
    m.bone("key", "body", pivot=(0.0, -6.0, 2.2))
    m.cube("key", (-0.5, -0.5, 0.0), (1.0, 1.0, 2.0), "key_shaft")
    m.cube("key", (-0.3, -3.2, 1.6), (0.6, 6.4, 3.0), "key_bow", faces=("west", "east"))

    # ------------------------------------------------------------------ Kopf mit Tschako
    m.bone("head", "body", pivot=(0.0, -10.8, 0.0))
    m.cube("head", (-2.8, -5.4, -2.8), (5.6, 5.4, 5.6), "face")
    m.cube("head", (-0.5, -2.9, -3.4), (1.0, 1.2, 0.6), "nose")
    m.cube("head", (-3.0, -10.6, -3.0), (6.0, 5.4, 6.0), "shako")
    m.cube("head", (-3.0, -5.7, -4.3), (6.0, 0.6, 1.5), "visor")
    m.cube("head", (-1.4, -9.7, -3.3), (2.8, 3.2, 0.3), "plate", faces=("front",))
    m.cube("head", (-0.8, -13.4, -2.4), (1.6, 3.0, 1.6), "plume")

    # ------------------------------------------------------------------ Arme: Ärmel, Aufschläge, Handschuhe; rechts das Bajonett
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(5.0 * sx, -9.0, 0.0))
        m.cube(arm, (-1.3, -1.0, -1.3), (2.6, 6.0, 2.6), "sleeve")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0.0, 5.0, 0.0))
        m.cube(fore, (-1.45, 0.0, -1.45), (2.9, 1.2, 2.9), "cuff")
        m.cube(fore, (-1.2, 1.0, -1.2), (2.4, 3.0, 2.4), "sleeve")
        m.cube(fore, (-1.3, 4.0, -1.3), (2.6, 2.2, 2.6), "glove")
        if sx < 0:
            m.cube(fore, (-0.8, 4.6, -2.0), (1.6, 1.6, 0.7), "brass", tag="guard")
            m.cube(fore, (-0.25, 4.9, -9.6), (0.5, 1.0, 7.8), "blade")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _lacquer(ctx: Ctx, key: str, base: float):
    """Lackiertes Blech: glatt, mit hellen Kanten und einem Glanzlicht oben."""
    v = base + _LIT[ctx.face] + cw.edge(ctx) + (hash01(ctx.u, ctx.v, 31) - 0.5) * 0.03
    if ctx.face in ("front", "west", "east", "back"):
        v += (0.35 - rel_y(ctx)) * 0.12
    return pick(ctx.pal[key], v)


def _coat(ctx: Ctx):
    if ctx.face == "front":
        s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
        # die Schärpe: von der linken Schulter (vom Betrachter rechts) zur rechten Hüfte
        d = (s - (w - 1)) + t * (w - 1) / (h * 0.85)
        if abs(d) < 1.6 and t < h - 3:
            return pick(ctx.pal["white"], 0.82 - (0.1 if abs(d) > 1.0 else 0.0))
        # zwei Reihen Messingknöpfe
        for bx in (w * 0.3, w * 0.7 - 1):
            if abs(s - bx) < 1.0 and t % 4 in (1, 2) and 1 <= t <= h - 5:
                return pick(ctx.pal["brass"], 0.82 if t % 4 == 1 else 0.6)
    if ctx.face == "back":
        # der Ring um das Schlüsselloch
        x, y, _ = ctx.world
        r = math.hypot(x, y - 8.0)
        if r < 0.7:
            return pick(ctx.pal["iron"], 0.2)
        if r < 1.4:
            return pick(ctx.pal["brass"], 0.7 + (0.1 if y < 8.0 else 0.0))
    if ctx.face in ("west", "east") and ctx.s == ctx.w // 2:
        return _lacquer(ctx, "red", 0.42)                                          # die Naht an der Seite
    return _lacquer(ctx, "red", 0.58)


def _coat_tail(ctx: Ctx):
    if ctx.t >= ctx.h - 2 and ctx.face != "top":
        return pick(ctx.pal["white"], 0.78)                                        # das Futter blitzt unten hervor
    return _lacquer(ctx, "red", 0.5)


def _collar(ctx: Ctx):
    if ctx.face == "top" or ctx.t == 0:
        return pick(ctx.pal["brass"], 0.72)
    return _lacquer(ctx, "red", 0.5)


def _epaulette(ctx: Ctx):
    if ctx.face == "top":
        return cw.brass(ctx, 0.66)
    if ctx.face == "bottom":
        return pick(ctx.pal["brass"], 0.3)
    # die Fransen: senkrechte Goldfäden
    return pick(ctx.pal["brass"], 0.62 if ctx.s % 2 == 0 else 0.42 - rel_y(ctx) * 0.1)


def _belt(ctx: Ctx):
    if ctx.face == "front" and abs(ctx.s - (ctx.w - 1) / 2) < 2.2:
        return pick(ctx.pal["brass"], 0.78 if ctx.t == 0 else 0.62)                # die Schnalle
    return pick(ctx.pal["white"], 0.8 + _LIT[ctx.face])


def _trousers(ctx: Ctx):
    if ctx.face in ("west", "east") and abs(ctx.s - (ctx.w - 1) / 2) < 1.0:
        return pick(ctx.pal["white"], 0.75 + _LIT[ctx.face])                      # der Streifen
    return _lacquer(ctx, "navy", 0.5)


def _boot(ctx: Ctx):
    v = 0.3 + _LIT[ctx.face]
    if ctx.face in ("front", "top") and ctx.s == 1:
        v += 0.35                                                                   # der Glanz des Lacks
    return pick(ctx.pal["black"], v)


def _sleeve(ctx: Ctx):
    return _lacquer(ctx, "red", 0.56)


def _cuff(ctx: Ctx):
    return pick(ctx.pal["white"], 0.78 + _LIT[ctx.face] + (0.06 if ctx.t == 0 else 0.0))


def _glove(ctx: Ctx):
    return pick(ctx.pal["white"], 0.7 + _LIT[ctx.face] - rel_y(ctx) * 0.1)


def _face(ctx: Ctx):
    """Bemaltes Porzellanblech: vorn Knopfaugen, Bäckchen, Schnurrbart und Mund; an den Seiten Ohren, hinten schwarzes Haar."""
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if ctx.face == "front":
        cx = (w - 1) / 2.0
        # die Knopfaugen – in ihnen glimmt ein Funke (im Finstern sieht man ihn)
        for ex in (cx - 2.2, cx + 2.2):
            if abs(s - ex) < 0.8 and 3 <= t <= 4:
                if t == 3 and s < ex:
                    return cw.glowing(ctx, pick(ctx.pal["amber"], 0.8), 0.7)
                return pick(ctx.pal["black"], 0.1)
        # die Bäckchen
        for ex in (cx - 3.0, cx + 3.0):
            if math.hypot(s - ex, t - 6.6) < 1.4:
                return pick(ctx.pal["rouge"], 0.5)
        # der gezwirbelte Schnurrbart
        if t == 7 and abs(s - cx) < 2.6 or t == 6 and 2.3 < abs(s - cx) < 3.3:
            return pick(ctx.pal["black"], 0.25)
        if t == 9 and abs(s - cx) < 1.2:
            return pick(ctx.pal["rouge"], 0.2)                                     # der Mund
        if t <= 1:
            return pick(ctx.pal["tin"], 0.55)                                      # der Schatten unter dem Schirm
    if ctx.face in ("west", "east"):
        if abs(s - (w - 1) / 2.0) < 1.2 and 4 <= t <= 7:
            return pick(ctx.pal["rouge"], 0.7 if t in (5, 6) else 0.9)             # die Ohren
        z = ctx.world[2]
        if z > 1.3 or t <= 2 and z > -0.6:
            return _hair(ctx)
    if ctx.face == "back":
        return _hair(ctx)
    return pick(ctx.pal["tin"], 0.74 + _LIT[ctx.face] - rel_y(ctx) * 0.06)


def _hair(ctx: Ctx):
    """Schwarz lackiertes Haar mit ein paar gemalten Strähnen."""
    return pick(ctx.pal["black"], 0.3 + (0.12 if ctx.s % 3 == 1 and ctx.t % 4 != 3 else 0.0) - rel_y(ctx) * 0.08)


def _nose(ctx: Ctx):
    if ctx.face == "front" and ctx.t >= ctx.h - 1:
        return pick(ctx.pal["rouge"], 0.75)
    return pick(ctx.pal["tin"], 0.76 + _LIT[ctx.face])


def _shako(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["red"], 0.45) if min(ctx.s, ctx.t, ctx.w - 1 - ctx.s, ctx.h - 1 - ctx.t) == 0 else pick(ctx.pal["black"], 0.3)
    if ctx.t >= ctx.h - 3:
        return pick(ctx.pal["red"], 0.52 + _LIT[ctx.face])                         # das rote Band unten
    if ctx.t == 0:
        return pick(ctx.pal["brass"], 0.66)                                        # der Messingrand oben
    v = 0.22 + _LIT[ctx.face] + (0.22 if ctx.face in ("front", "west") and ctx.s == 1 else 0.0)
    return pick(ctx.pal["black"], v)


def _visor(ctx: Ctx):
    return pick(ctx.pal["black"], 0.3 + _LIT[ctx.face] + (0.25 if ctx.face == "top" and ctx.t == ctx.h - 2 else 0.0))


def _plate(ctx: Ctx):
    col = cw.gear(ctx, teeth=8, holes=0, hub=None, root_k=0.72)
    if col is not None:
        u, v, R = cw.plane(ctx)
        if math.hypot(u, v) > R * 0.55:
            return mix(col, pick(ctx.pal["bronze"], 0.5), 0.35)
        return col
    return pick(ctx.pal["brass"], 0.74 + (0.06 if ctx.t < 2 else 0.0))


def _plume(ctx: Ctx):
    v = 0.6 + _LIT[ctx.face] - rel_y(ctx) * 0.3 + (0.12 if (ctx.s + ctx.u) % 2 == 0 else -0.05)
    return pick(ctx.pal["plume"], v)


def _key_shaft(ctx: Ctx):
    return cw.brass(ctx, 0.6)


def _key_bow(ctx: Ctx):
    """Der Bart des Aufziehschlüssels: ein Steg vom Schaft, am Ende zwei runde Flügel mit Löchern (wie ein Schmetterling)."""
    u, v, _ = cw.plane(ctx)
    lobe = None
    for cy in (1.65, -1.65):
        d = math.hypot(u - 0.4, v - cy)
        if d <= 1.4:
            lobe = d
            break
    bar = abs(v) < 0.55 and -1.6 < u < 1.2
    if lobe is None and not bar:
        return None
    if lobe is not None and lobe < 0.55:
        return None                                                                 # das Loch im Flügel
    light = 0.08 if v > 0 else -0.04
    if lobe is not None and abs(lobe - 1.0) < 0.2:
        return pick(ctx.pal["brass"], 0.5 + light)                                 # eine Rille im Flügel
    return pick(ctx.pal["brass"], 0.68 + light)


def _blade(ctx: Ctx):
    return cw.steel(ctx, 0.6)


def _brass(ctx: Ctx):
    return cw.brass(ctx, 0.62)


def materials(variant: str) -> dict:
    return {"trousers": _trousers, "boot": _boot, "coat": _coat, "coat_tail": _coat_tail, "belt": _belt, "collar": _collar,
            "epaulette": _epaulette, "key_shaft": _key_shaft, "key_bow": _key_bow, "face": _face, "nose": _nose, "shako": _shako,
            "visor": _visor, "plate": _plate, "plume": _plume, "sleeve": _sleeve, "cuff": _cuff, "glove": _glove, "blade": _blade,
            "brass": _brass}
