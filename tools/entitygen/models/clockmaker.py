"""
Der Uhrmacher (3.3.6, Uhrwerk): ein hagerer, alter Meister (im Spiel 1,5-fach). Ein langer, dunkler Gehrock mit hohem Kragen und
Messingknöpfen, darüber eine Lederschürze mit Taschen voller Werkzeug; dünne Beine in gestreiften Hosen, spitze Schuhe. Das Gesicht
ist schmal und faltig, mit einer langen Nase, buschigen weißen Brauen, einem weißen Schnauzer und Spitzbart; vor dem rechten Auge
sitzt eine Uhrmacherlupe aus Messing, deren Glas golden glüht (Knochen loupe). Auf dem Kopf ein hoher Zylinder mit einem Messingband,
auf dem eine Schutzbrille sitzt. Vor der Brust hängt an einer Kette eine große Taschenuhr (watch mit dem Zeiger watch_hand, der in
Java rückwärts läuft). Aus seinem Rücken greifen zwei weitere Arme aus Messing über die Schultern nach vorn – Stangen mit
Zahnradgelenken und feinen Zangen (mech_<seite> > mech_<seite>_fore > pincer_<seite>).

Knochen: body (> head > loupe, watch > watch_hand, <seite>_arm > <seite>_forearm, mech_<seite> > mech_<seite>_fore >
pincer_<seite>), <seite>_leg. Rechts ist -x, vorn ist -z, der Boden bei y = 24.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, pick, ramp, rel_y
from . import clockwork_common as cw

PALETTES = {
    "clockmaker": cw.palette(
        coat=ramp("#0e0a14", "#6a5a7e", steps=7, hue_shift=0.0),
        cloth=ramp("#1a1612", "#8a7a66", steps=6, hue_shift=0.0),
        leather=ramp("#1e0e06", "#a8683a", steps=7, hue_shift=0.0),
        skin=ramp("#6a4a3a", "#f6d8c4", steps=8, hue_shift=0.0),
        white=ramp("#8a8a90", "#ffffff", steps=6, hue_shift=0.0),
        black=ramp("#050508", "#3a3a46", steps=5, hue_shift=0.0),
        gold=ramp("#7a4a06", "#fff4b0", steps=6, hue_shift=0.0),
    ),
}

_LIT = cw.LIT


def build() -> Model:
    m = Model("clockmaker", 256, 128)
    m.tex_res = 2

    # ------------------------------------------------------------------ dünne Beine in gestreiften Hosen, spitze Schuhe
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, pivot=(1.8 * sx, 12.0, 0.0))
        m.cube(leg, (-1.3, 0.0, -1.3), (2.6, 10.5, 2.6), "trousers")
        m.cube(leg, (-1.5, 10.0, -2.4), (3.0, 2.0, 3.8), "shoe")
        m.cube(leg, (-1.0, 10.8, -3.6), (2.0, 1.2, 1.4), "shoe", tag="tip")

    # ------------------------------------------------------------------ der Gehrock, die Schürze, die Taschenuhr
    m.bone("body", pivot=(0.0, 12.0, 0.0))
    m.cube("body", (-4.0, -12.0, -2.2), (8.0, 12.0, 4.4), "coat")
    m.cube("body", (-4.3, -1.0, -2.4), (8.6, 8.5, 4.8), "coat_skirt")
    m.cube("body", (-3.5, -12.8, -2.6), (7.0, 2.2, 5.2), "collar")
    m.cube("body", (-3.3, -7.5, -2.75), (6.6, 14.0, 0.6), "apron")
    m.bone("watch", "body", pivot=(1.7, -5.8, -3.2))
    m.cube("watch", (-2.1, -2.1, -0.3), (4.2, 4.2, 0.6), "watch", faces=("front", "back"))
    m.cube("watch", (-0.5, -3.1, -0.25), (1.0, 1.1, 0.5), "brass", tag="crown")
    m.bone("watch_hand", "watch", pivot=(0.0, 0.0, -0.45))
    m.cube("watch_hand", (-0.2, -1.7, -0.1), (0.4, 1.9, 0.2), "hand", faces=("front",))

    # ------------------------------------------------------------------ der Kopf: Gesicht, Nase, Spitzbart, Lupe, Zylinder
    m.bone("head", "body", pivot=(0.0, -12.6, 0.0))
    m.cube("head", (-3.0, -6.6, -3.0), (6.0, 6.6, 6.0), "face")
    m.cube("head", (-0.6, -3.9, -3.9), (1.2, 2.2, 0.9), "nose")
    m.cube("head", (-1.2, -1.1, -3.35), (2.4, 1.9, 0.7), "beard")
    m.cube("head", (-3.0, -12.0, -3.0), (6.0, 5.6, 6.0), "hat")
    m.cube("head", (-4.4, -6.9, -4.4), (8.8, 0.7, 8.8), "hat_brim")
    m.bone("loupe", "head", pivot=(-1.4, -4.4, -3.0))
    m.cube("loupe", (-1.0, -1.0, -1.7), (2.0, 2.0, 1.7), "loupe")
    m.cube("loupe", (-0.9, -0.9, -1.8), (1.8, 1.8, 0.2), "lens", faces=("front",))

    # ------------------------------------------------------------------ die Arme in den Rockärmeln, knochige Hände, eine Pinzette
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(5.2 * sx, -10.6, 0.0))
        m.cube(arm, (-1.3, -1.0, -1.3), (2.6, 7.4, 2.6), "sleeve")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0.0, 6.2, 0.0))
        m.cube(fore, (-1.2, 0.0, -1.2), (2.4, 4.4, 2.4), "sleeve")
        m.cube(fore, (-1.35, 3.6, -1.35), (2.7, 0.9, 2.7), "cuff")
        m.cube(fore, (-1.0, 4.4, -1.1), (2.0, 2.6, 2.2), "hand_skin")
        if sx < 0:
            m.cube(fore, (-0.2, 6.2, -1.6), (0.4, 2.6, 0.4), "steel", tag="tweezer")

    # ------------------------------------------------------------------ die Messingarme aus dem Rücken: hinauf, dann über die Schulter
    for side, sx in (("right", -1), ("left", 1)):
        mech = f"mech_{side}"
        m.bone(mech, "body", pivot=(2.6 * sx, -9.0, 2.4), rotation=(-12.0, 0.0, 16.0 * sx))
        m.cube(mech, (-0.7, -9.6, -0.7), (1.4, 9.6, 1.4), "rod")
        m.cube(mech, (-1.1, -1.0, -1.1), (2.2, 2.0, 2.2), "brass", tag="socket")
        m.cube(mech, (-0.4, -11.3, -1.7), (0.8, 3.4, 3.4), "joint_gear", faces=("west", "east"))
        fore = f"mech_{side}_fore"
        m.bone(fore, mech, pivot=(0.0, -9.6, 0.0), rotation=(16.0, 0.0, -16.0 * sx))
        m.cube(fore, (-0.6, -0.6, -8.6), (1.2, 1.2, 8.6), "rod")
        pincer = f"pincer_{side}"
        m.bone(pincer, fore, pivot=(0.0, 0.0, -8.6))
        m.cube(pincer, (-1.1, -1.0, -1.3), (2.2, 2.0, 1.3), "brass", tag="claw_base")
        m.cube(pincer, (-1.0, -0.35, -3.8), (0.6, 0.7, 2.6), "steel", tag="jaw")
        m.cube(pincer, (0.4, -0.35, -3.8), (0.6, 0.7, 2.6), "steel", tag="jaw")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _cloth(ctx: Ctx, key: str, base: float):
    """Tuch: weich schattiert, feine Webstruktur, Falten längs."""
    x, y, z = ctx.world
    v = base + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 51) - 0.5) * 0.05 + math.sin(x * 1.7 + z * 1.3) * 0.03
    return pick(ctx.pal[key], v)


def _coat(ctx: Ctx):
    if ctx.face == "front":
        # zwei Reihen Messingknöpfe neben der Schürze
        w = ctx.w
        if (ctx.s in (1, w - 2)) and ctx.t % 4 == 2 and ctx.t < ctx.h - 2:
            return pick(ctx.pal["brass"], 0.8)
    if ctx.face == "back" and ctx.s == ctx.w // 2:
        return _cloth(ctx, "coat", 0.3)                                            # die Rückennaht
    return _cloth(ctx, "coat", 0.48)


def _coat_skirt(ctx: Ctx):
    """Die Schöße des Gehrocks: vorn offen (dort sieht man die Hosen), hinten mit einem Schlitz."""
    if ctx.face == "front" and abs(ctx.s - (ctx.w - 1) / 2) < ctx.w * 0.3:
        return None
    if ctx.face == "back" and ctx.s == ctx.w // 2 and rel_y(ctx) > 0.4:
        return pick(ctx.pal["coat"], 0.12)
    if ctx.face == "bottom":
        return None
    return _cloth(ctx, "coat", 0.44 - rel_y(ctx) * 0.08)


def _collar(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["coat"], 0.25)
    return _cloth(ctx, "coat", 0.55 + (0.08 if ctx.t == 0 else 0.0))


def _apron(ctx: Ctx):
    """Die Lederschürze: Nähte am Rand, zwei Taschen mit Werkzeug (Schraubendreher, Feile)."""
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if ctx.face != "front":
        return pick(ctx.pal["leather"], 0.35)
    if s in (0, w - 1) or t == 0:
        return pick(ctx.pal["leather"], 0.3)
    if t == 1 and s % 2 == 0:
        return pick(ctx.pal["leather"], 0.62)                                      # die Naht
    pocket_top = int(h * 0.55)
    if pocket_top <= t <= pocket_top + 6 and (2 <= s <= w // 2 - 2 or w // 2 + 1 <= s <= w - 3):
        if t == pocket_top:
            return pick(ctx.pal["leather"], 0.25)
        return pick(ctx.pal["leather"], 0.5)
    if pocket_top - 3 <= t < pocket_top:
        if s == 3:
            return pick(ctx.pal["steel"], 0.7)                                      # ein Schraubendreher
        if s == 4:
            return pick(ctx.pal["leather"], 0.15 if t == pocket_top - 3 else 0.7)
        if s == w - 4:
            return pick(ctx.pal["steel"], 0.5 + (0.2 if t % 2 == 0 else 0.0))     # eine Feile
    x, y, _ = ctx.world
    return pick(ctx.pal["leather"], 0.46 + math.sin(y * 0.9 + x * 0.4) * 0.03 + (hash01(ctx.u, ctx.v, 52) - 0.5) * 0.05)


def _trousers(ctx: Ctx):
    """Gestreifte Hosen (grau auf Schwarz)."""
    stripe = ctx.face in ("front", "back", "west", "east") and ctx.s % 3 == 0
    return pick(ctx.pal["cloth"], (0.42 if stripe else 0.2) + _LIT[ctx.face])


def _shoe(ctx: Ctx):
    v = 0.3 + _LIT[ctx.face] + (0.3 if ctx.face == "top" and ctx.s == 1 else 0.0)
    return pick(ctx.pal["black"], v)


def _sleeve(ctx: Ctx):
    return _cloth(ctx, "coat", 0.46)


def _cuff(ctx: Ctx):
    return pick(ctx.pal["white"], 0.76 + _LIT[ctx.face])


def _hand(ctx: Ctx):
    """Knochige, lange Finger: helle Knöchel, dunkle Fugen dazwischen."""
    if ctx.face in ("front", "back", "west", "east") and rel_y(ctx) > 0.45 and ctx.s % 2 == 1:
        return pick(ctx.pal["skin"], 0.45)
    return pick(ctx.pal["skin"], 0.66 + _LIT[ctx.face] - rel_y(ctx) * 0.08)


def _face(ctx: Ctx):
    """Schmal und faltig: buschige weiße Brauen, tiefliegende Augen, Falten an Stirn und Wangen, ein weißer Schnauzer; hinten und an
    den Seiten weißes Haar, das unter dem Hut hervorquillt."""
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if ctx.face == "front":
        cx = (w - 1) / 2.0
        # die Brauen: buschig und weiß, nach außen gesträubt
        if t in (4, 5) and 0.8 < abs(s - cx) < 4.6 and not (t == 4 and abs(s - cx) < 1.6):
            return pick(ctx.pal["white"], 0.85 if t == 4 else 0.68)
        # die Augen: tief und dunkel, ein Glanzpunkt (das rechte liegt hinter der Lupe)
        if t in (6, 7) and 1.4 < abs(s - cx) < 3.6:
            if t == 6 and 2.0 < abs(s - cx) < 2.8:
                return pick(ctx.pal["ink"], 0.9)
            return pick(ctx.pal["skin"], 0.3)
        # Falten auf der Stirn
        if t in (1, 3) and abs(s - cx) < 3.2 and (s + t) % 4 != 0:
            return pick(ctx.pal["skin"], 0.5)
        # der Schnauzer: weiß, links und rechts herabhängend
        if t in (10, 11) and abs(s - cx) < 3.4 or t == 12 and 2.0 < abs(s - cx) < 3.6:
            return pick(ctx.pal["white"], 0.8 - (0.12 if t == 11 else 0.0))
        # Wangenfalten
        if 8 <= t <= 10 and abs(abs(s - cx) - 3.6) < 0.6:
            return pick(ctx.pal["skin"], 0.48)
        if t == 13 and abs(s - cx) < 1.0:
            return pick(ctx.pal["skin"], 0.35)                                       # der schmale Mund
    if ctx.face in ("west", "east", "back"):
        z = ctx.world[2]
        if ctx.face == "back" or z > 0.4 or t < 3:
            return pick(ctx.pal["white"], 0.7 + (0.12 if (s + t * 2) % 5 == 0 else 0.0) - rel_y(ctx) * 0.1)
        if 6 <= t <= 9 and abs(s - (w - 1) / 2.0) < 1.0:
            return pick(ctx.pal["skin"], 0.5)                                        # das Ohr
    return pick(ctx.pal["skin"], 0.68 + _LIT[ctx.face] - rel_y(ctx) * 0.06)


def _nose(ctx: Ctx):
    return pick(ctx.pal["skin"], 0.66 + _LIT[ctx.face] + (0.06 if ctx.face == "front" and ctx.t >= ctx.h - 2 else 0.0))


def _beard(ctx: Ctx):
    """Der Spitzbart: weiß, mit Strähnen."""
    return pick(ctx.pal["white"], 0.72 + (0.12 if ctx.s % 2 == 0 else 0.0) - rel_y(ctx) * 0.12 + _LIT[ctx.face])


def _hat(ctx: Ctx):
    """Der Zylinder: schwarzer Filz mit Glanz, unten ein Messingband mit einer Schutzbrille (zwei runde Gläser) vorn."""
    if ctx.face == "top":
        return pick(ctx.pal["black"], 0.35)
    if ctx.t >= ctx.h - 4:
        if ctx.face == "front":
            cx = (ctx.w - 1) / 2.0
            for gx in (cx - 2.6, cx + 2.6):
                d = math.hypot(ctx.s - gx, ctx.t - (ctx.h - 2.5))
                if d < 1.3:
                    return cw.glowing(ctx, pick(ctx.pal["gold"], 0.55 + (0.25 if ctx.s < gx else 0.0)), 0.6)
                if d < 2.0:
                    return pick(ctx.pal["brass"], 0.75)
        return pick(ctx.pal["brass"], 0.62 + _LIT[ctx.face] - (0.14 if ctx.t == ctx.h - 1 else 0.0))
    v = 0.28 + _LIT[ctx.face] + (0.22 if ctx.face in ("front", "west") and ctx.s == 2 else 0.0)
    return pick(ctx.pal["black"], v)


def _hat_brim(ctx: Ctx):
    return pick(ctx.pal["black"], 0.26 + _LIT[ctx.face])


def _watch(ctx: Ctx):
    if ctx.lface == "back":
        col = cw.gear(ctx, teeth=12, holes=0, hub=None, root_k=0.96)
        return col
    return cw.dial(ctx)


def _hand_paint(ctx: Ctx):
    return cw.hand(ctx)


def _loupe(ctx: Ctx):
    if ctx.face == "back":
        return pick(ctx.pal["iron"], 0.2)
    return cw.brass(ctx, 0.64)


def _lens(ctx: Ctx):
    return cw.lens(ctx, "gold", 0.74)


def _rod(ctx: Ctx):
    return cw.brass(ctx, 0.58)


def _joint_gear(ctx: Ctx):
    return cw.gear(ctx, teeth=8, holes=0, hub="amber", root_k=0.74)


def _brass(ctx: Ctx):
    return cw.brass(ctx, 0.62)


def _steel(ctx: Ctx):
    return cw.steel(ctx, 0.6)


def materials(variant: str) -> dict:
    return {"trousers": _trousers, "shoe": _shoe, "coat": _coat, "coat_skirt": _coat_skirt, "collar": _collar, "apron": _apron,
            "watch": _watch, "brass": _brass, "hand": _hand_paint, "face": _face, "nose": _nose, "beard": _beard, "hat": _hat,
            "hat_brim": _hat_brim, "loupe": _loupe, "lens": _lens, "sleeve": _sleeve, "cuff": _cuff, "steel": _steel,
            "rod": _rod, "joint_gear": _joint_gear, "hand_skin": _hand}
