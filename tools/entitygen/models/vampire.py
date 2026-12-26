"""
Vampir (2.0, Vampir-Modus): ein hagerer, hochgewachsener Edelmann – bleiche, kühle Haut, zurückgekämmtes schwarzes Haar
mit spitzem Haaransatz, spitze Ohren, glühend rote Augen unter scharfen Brauen und zwei Fangzähne über der Unterlippe.
Er trägt einen schwarzen Gehrock über einer blutroten Weste mit goldenen Knöpfen, ein weißes Spitzenjabot mit einer
Rubinbrosche, Spitzenmanschetten über langen, dunklen Fingernägeln, schmale Hosen und hohe, blank polierte Stiefel mit
Silberschnallen. Über den Schultern liegt ein langer Umhang – außen schwarz, innen roter Satin, der Saum in Fledermaus-
bögen geschnitten – mit dem hohen, rot gefütterten Stehkragen hinter dem Kopf.

Knochen-Namen werden in VampireModel (Java) für die Animationen verwendet (Gang, Umhang im Wind, Biss, Schattenschritt).
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "vampire": {
        "skin": ramp("#3c3646", "#f7f4f8", steps=8, hue_shift=0.0),
        "hair": ramp("#050508", "#3e3c4e", steps=7, hue_shift=0.0),
        "coat": ramp("#060509", "#36313f", steps=7, hue_shift=0.0),
        "vest": ramp("#24030a", "#b4222f", steps=7, hue_shift=0.0),
        "satin": ramp("#30030a", "#d8363f", steps=8, hue_shift=0.0),
        "gold": ramp("#4a2e08", "#ffe496", steps=6),
        "silver": ramp("#34363e", "#f2f4fa", steps=6, hue_shift=0.0),
        "linen": ramp("#8c867c", "#fdf9f0", steps=6, hue_shift=0.0),
        "eye": ramp("#4a0000", "#ffd2c4", steps=6, hue_shift=0.0),
        "ruby": ramp("#3e0006", "#ff7070", steps=6, hue_shift=0.0),
        "leather": ramp("#040405", "#45404a", steps=7, hue_shift=0.0),
        "lips": ramp("#24050c", "#8a2030", steps=5, hue_shift=0.0),
        "ivory": ramp("#9a9284", "#fffbf2", steps=5, hue_shift=0.0),
    },
}


def build() -> Model:
    m = Model("vampire", 128, 128)
    m.tex_res = 2
    # ------------------------------------------------------------------ Beine: schmale Hose, hohe Stiefel
    for side, sx in (("left", 1), ("right", -1)):
        leg = f"{side}_leg"
        m.bone(leg, pivot=(1.95 * sx, 12, 0))
        m.cube(leg, (-1.9, 0, -1.9), (3.8, 12, 3.8), "trousers")
        m.cube(leg, (-2.05, 6.6, -2.05), (4.1, 5.4, 4.1), "boot")
        m.cube(leg, (-2.3, 6.0, -2.3), (4.6, 1.4, 4.6), "boot_cuff")            # umgeschlagener Schaft
        m.cube(leg, (-1.85, 10.6, -3.1), (3.7, 1.4, 1.2), "boot")               # spitze Stiefelkappe
    # ------------------------------------------------------------------ Rumpf (Drehpunkt an der Hüfte)
    m.bone("body", pivot=(0, 12, 0))
    m.cube("body", (-4, -12, -2), (8, 12, 4), "torso")
    m.cube("body", (-4.25, -1.6, -2.25), (8.5, 1.7, 4.5), "sash")                # Schärpe über der Hüfte
    m.cube("body", (-5.3, -12.5, -2.5), (10.6, 2.4, 5.0), "mantle")              # Umhang über den Schultern
    m.cube("body", (-1.6, -11.6, -2.65), (3.2, 4.4, 0.65), "jabot")              # Spitzenjabot
    m.cube("body", (-0.75, -11.3, -2.95), (1.5, 1.5, 0.35), "brooch")            # Rubinbrosche
    # der hohe Stehkragen hinter dem Kopf, mit zwei Seitenflügeln
    m.bone("collar", "body", pivot=(0, -12.2, 2.1), rotation=(-16, 0, 0))
    m.cube("collar", (-5.4, -7.2, -0.4), (10.8, 7.2, 0.8), "collar")
    for side, sx in (("left", 1), ("right", -1)):
        wing = f"collar_{side[0]}"
        m.bone(wing, "body", pivot=(4.9 * sx, -12.2, 1.6), rotation=(-10, -34 * sx, -8 * sx))
        m.cube(wing, (-0.4, -5.8, -3.4), (0.8, 5.8, 3.4), "collar")
    # der lange Umhang, zweiteilig (er weht im Lauf)
    m.bone("cape", "body", pivot=(0, -11.9, 2.6), rotation=(5, 0, 0))
    m.cube("cape", (-5.7, 0, 0), (11.4, 12, 0.8), "cape")
    m.bone("cape_lower", "cape", pivot=(0, 12, 0.05), rotation=(4, 0, 0))
    m.cube("cape_lower", (-5.9, 0, -0.05), (11.8, 10.4, 0.8), "cape_hem")
    # ------------------------------------------------------------------ Arme: schmal, Spitzenmanschetten, lange Nägel
    for side, sx in (("left", 1), ("right", -1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(5.5 * sx, -10, 0))
        m.cube(arm, (-1.5, -2, -1.5), (3, 9.2, 3), "sleeve")
        m.cube(arm, (-1.75, 6.6, -1.75), (3.5, 1.5, 3.5), "cuff")
        m.cube(arm, (-1.35, 8.1, -1.35), (2.7, 2.7, 2.7), "hand")
        m.cube(arm, (-1.25, 10.8, -1.2), (2.5, 1.3, 0.55), "nail")
    # ------------------------------------------------------------------ Kopf
    m.bone("head", "body", pivot=(0, -12, 0))
    m.cube("head", (-4, -8, -4), (8, 8, 8), "face")
    m.cube("head", (-4.15, -8.2, 1.2), (8.3, 6.2, 3.05), "hair")                 # zurückgekämmtes Haar am Hinterkopf
    m.cube("head", (-1.25, -1.9, -4.3), (0.55, 1.0, 0.35), "fang")               # Fangzähne
    m.cube("head", (0.7, -1.9, -4.3), (0.55, 1.0, 0.35), "fang")
    for side, sx in (("left", 1), ("right", -1)):
        ear = f"{side}_ear"
        m.bone(ear, "head", pivot=(4.0 * sx, -4.4, 0.4), rotation=(-14, 0, -20 * sx))
        m.cube(ear, (-0.3, -3.3, -0.8), (0.6, 3.6, 1.6), "ear")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

_LIT = {"top": 0.10, "front": 0.04, "west": -0.02, "east": -0.02, "back": -0.06, "bottom": -0.16}


def _n(ctx: Ctx, scale: float, seed: int) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _rs(ctx: Ctx) -> float:
    return (ctx.s + 0.5) / max(ctx.w, 1)


def _skin(ctx: Ctx, v: float = 0.62) -> tuple:
    # bleich: die ganze Skala ein Stück heller
    return pick(ctx.pal["skin"], v + 0.14 + _LIT[ctx.face] + _n(ctx, 0.5, 3) * 0.05)


def _hair_col(ctx: Ctx, along_back: bool) -> tuple:
    # zurückgekämmte Strähnen mit einem kühlen Glanz
    x, y, z = ctx.world
    strand = noise3(x * 1.6, y * (0.25 if not along_back else 1.6), z * (0.25 if along_back else 1.6), 11) - 0.5
    v = 0.34 + strand * 0.35 + _LIT[ctx.face]
    if hash01(ctx.u, ctx.v // 3, 13) > 0.86:
        v += 0.22                                                        # Glanzlicht auf einzelnen Strähnen
    return pick(ctx.pal["hair"], v)


def _face(ctx: Ctx):
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if ctx.face == "top":
        return _hair_col(ctx, True)
    if ctx.face == "bottom":
        return _skin(ctx, 0.36)
    if ctx.face == "back":
        # Haar bis fast zum Nacken, darunter bleiche Haut
        return _hair_col(ctx, False)
    if ctx.face in ("west", "east"):
        # s: hinten → vorn (west) bzw. vorn → hinten (east)
        front = 1.0 - _rs(ctx) if ctx.face == "west" else _rs(ctx)
        depth = 1.0 - front                                              # 0 vorn, 1 hinten
        hairline = 4 if depth < 0.25 else 6 if depth < 0.55 else h - 3
        if t < hairline or (depth > 0.18 and depth < 0.3 and t < 10):
            return _hair_col(ctx, False)                                 # Koteletten vor dem Ohr
        v = 0.6 - (0.08 if 9 <= t <= 12 and depth < 0.35 else 0.0)       # eingefallene Wangen
        return _skin(ctx, v)
    # ------------------------------------------------------------ Gesicht (16 × 16 Texel)
    cx = w / 2 - 0.5
    d = abs(s - cx)                                                      # Abstand zur Mitte
    # Haaransatz mit spitzem Haaransatz (Witwenspitze) und Schläfen
    if t <= 1 or (t == 2 and d < 3.0) or (t == 3 and d < 1.0) or (t <= 4 and d > 6.5):
        return _hair_col(ctx, True)
    # Brauen: scharf, zur Mitte hin herabgezogen
    brow = 5 + (6.5 - d) * 0.5 if 1.5 < d < 6.5 else None
    if brow is not None and abs(t - brow) < 0.6:
        return pick(ctx.pal["hair"], 0.2)
    # Augen: glühendes Rot, außen ein dunkler Lidschatten
    if t in (8, 9) and 1.5 < d < 5.5:
        if 2.5 < d < 4.5:
            col = pick(ctx.pal["eye"], 0.92 if t == 8 else 0.7)
            if t == 9 and 3.0 < d < 4.0:
                col = pick(ctx.pal["eye"], 0.98)
            ctx.glow = col
            return col
        return pick(ctx.pal["lips"], 0.25)                               # Lidwinkel
    if t == 10 and 1.5 < d < 5.5:
        return mix(_skin(ctx, 0.5), pick(ctx.pal["lips"], 0.4), 0.25)    # Schatten unter den Augen
    # Nase: schmaler Rücken, dunkle Nasenflügel
    if 9 <= t <= 11 and d < 1.0:
        return _skin(ctx, 0.7 if t < 11 else 0.55)
    if t == 11 and 1.0 <= d < 2.0:
        return _skin(ctx, 0.38)
    # Wangenknochen
    if 10 <= t <= 12 and 5.0 < d < 7.5:
        return _skin(ctx, 0.48)
    # Mund: dunkle, schmale Lippen
    if t == 13 and d < 3.0:
        return pick(ctx.pal["lips"], 0.35 if d < 2.0 else 0.2)
    if t == 12 and d < 2.5:
        return mix(_skin(ctx, 0.5), pick(ctx.pal["lips"], 0.6), 0.35)
    if t == 14 and d < 2.0:
        return mix(_skin(ctx, 0.55), pick(ctx.pal["lips"], 0.6), 0.3)
    # Kinn, Kieferlinie
    if t >= 15:
        return _skin(ctx, 0.5 if d < 3.5 else 0.42)
    return _skin(ctx, 0.62 - max(0.0, d - 5.5) * 0.04)


def _hair(ctx: Ctx):
    return _hair_col(ctx, ctx.face == "top")


def _ear(ctx: Ctx):
    v = 0.58 - rel_y(ctx) * 0.0 + _LIT[ctx.face]
    if rel_y(ctx) < 0.2:
        return mix(_skin(ctx, 0.6), pick(ctx.pal["lips"], 0.7), 0.18)   # die Spitze leicht gerötet
    if ctx.face in ("west", "east") and 0.3 < rel_y(ctx) < 0.85 and 0.3 < _rs(ctx) < 0.7:
        return _skin(ctx, 0.44)                                          # Ohrmuschel
    return _skin(ctx, v)


def _fang(ctx: Ctx):
    return pick(ctx.pal["ivory"], 0.85 - rel_y(ctx) * 0.25 + _LIT[ctx.face] * 0.5)


def _coat_base(ctx: Ctx, v: float = 0.42) -> tuple:
    """Schwarzer Wollstoff mit einem kaum sichtbaren Damastmuster."""
    x, y, z = ctx.world
    dam = 0.0
    a = (ctx.u + ctx.v) % 8
    b = (ctx.u - ctx.v) % 8
    if a == 0 or b == 0:
        dam = 0.05
    return pick(ctx.pal["coat"], v + _LIT[ctx.face] + dam + _n(ctx, 0.35, 21) * 0.12)


def _torso(ctx: Ctx):
    if ctx.face != "front":
        if ctx.face == "back":
            return _coat_base(ctx, 0.36)
        return _coat_base(ctx)
    rs = _rs(ctx)
    t, h = ctx.t, ctx.h
    d = abs(rs - 0.5)
    # Weste in der Mitte, oben breit offen für das Jabot (das als eigener Quader davor sitzt)
    vest = 0.26 - max(0.0, (6 - t) * 0.012)
    if d < vest:
        if d < 0.04 and t % 4 == 2 and t > 8:
            return pick(ctx.pal["gold"], 0.85)                           # goldene Knöpfe
        v = 0.5 + _n(ctx, 0.6, 23) * 0.12 + (0.08 if (ctx.u // 2 + ctx.v // 2) % 2 == 0 else 0.0)
        return pick(ctx.pal["vest"], v)
    # Revers: Satin mit Glanzkante
    if d < vest + 0.1:
        return pick(ctx.pal["coat"], 0.62 if d < vest + 0.03 else 0.5)
    return _coat_base(ctx)


def _sash(ctx: Ctx):
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["satin"], 0.3)
    v = 0.45 + (0.12 if ctx.t == 0 else 0.0) + _n(ctx, 0.8, 25) * 0.18 + _LIT[ctx.face]
    if ctx.face == "front" and abs(_rs(ctx) - 0.5) < 0.06:
        return pick(ctx.pal["gold"], 0.7)                                # goldene Schließe
    return pick(ctx.pal["satin"], v)


def _mantle(ctx: Ctx):
    # Schultertuch des Umhangs: schwarzer Samt, unten ein roter Saum
    if ctx.face not in ("top", "bottom") and ctx.t >= ctx.h - 1:
        return pick(ctx.pal["satin"], 0.45)
    if ctx.face == "bottom":
        return pick(ctx.pal["satin"], 0.3)
    return pick(ctx.pal["coat"], 0.3 + _LIT[ctx.face] + _n(ctx, 0.5, 27) * 0.14)


def _jabot(ctx: Ctx):
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["linen"], 0.6)
    # Rüschen: waagrechte Falten, unten ausgefranst
    ruffle = (ctx.t % 3)
    v = 0.82 - ruffle * 0.14 + _LIT[ctx.face]
    if ctx.face == "front" and ctx.t >= ctx.h - 1 and ctx.s % 2 == 0:
        return (0, 0, 0, 0)
    return pick(ctx.pal["linen"], v)


def _brooch(ctx: Ctx):
    rs = _rs(ctx)
    ry = rel_y(ctx)
    if ctx.face == "front" and 0.25 < rs < 0.75 and 0.25 < ry < 0.75:
        col = pick(ctx.pal["ruby"], 0.85 if rs < 0.5 and ry < 0.5 else 0.6)
        ctx.glow = mix((0, 0, 0, 255), col, 0.75)
        return col
    return pick(ctx.pal["gold"], 0.7 + _LIT[ctx.face])


def _collar(ctx: Ctx):
    # innen (zum Kopf hin) roter Satin, außen schwarz; ein goldener Rand an der Oberkante
    inner = ctx.face == "front" if ctx.cube.bone.name == "collar" else None
    if ctx.cube.bone.name != "collar":
        # Seitenflügel: die zum Kopf zeigende Seite ist innen
        inner = (ctx.face == "west") if ctx.cube.bone.name.endswith("_l") else (ctx.face == "east")
    if ctx.face == "top" or (ctx.face not in ("bottom",) and ctx.t == 0):
        return pick(ctx.pal["gold"], 0.7)
    if inner:
        v = 0.5 + _n(ctx, 0.9, 29) * 0.25 + (1.0 - rel_y(ctx)) * 0.12
        return pick(ctx.pal["satin"], v)
    return pick(ctx.pal["coat"], 0.36 + _LIT[ctx.face] + _n(ctx, 0.6, 31) * 0.12)


def _fold(ctx: Ctx) -> float:
    """Senkrechte Falten des Umhangs."""
    x = ctx.world[0]
    return math.sin(x * 1.1) * 0.08 + math.sin(x * 2.3 + 1.0) * 0.04


def _hem_cut(ctx: Ctx) -> bool:
    """Der Saum in Fledermausbögen: unten fehlen Texel in flachen Bögen."""
    if ctx.face in ("top", "bottom"):
        return False
    period = 10                                                          # Texel je Bogen
    if ctx.face in ("front", "back"):
        p = (ctx.s % period) / period
        depth = 3.2 * (1.0 - abs(p - 0.5) * 2.0) ** 0.7                  # in der Mitte des Bogens am tiefsten
        return ctx.t >= ctx.h - depth
    return ctx.t >= ctx.h - 1


def _cape_col(ctx: Ctx) -> tuple:
    inner = ctx.face == "front"
    if inner:
        return pick(ctx.pal["satin"], 0.44 + _fold(ctx) * 1.6 + _n(ctx, 0.7, 33) * 0.1)
    if ctx.face == "back":
        return pick(ctx.pal["coat"], 0.34 + _fold(ctx) * 1.4 + _n(ctx, 0.5, 35) * 0.08)
    return pick(ctx.pal["satin"], 0.3)


def _cape(ctx: Ctx):
    return _cape_col(ctx)


def _cape_hem(ctx: Ctx):
    if _hem_cut(ctx):
        return (0, 0, 0, 0)
    return _cape_col(ctx)


def _sleeve(ctx: Ctx):
    v = 0.4
    if ctx.face in ("west", "east") and abs(_rs(ctx) - 0.5) < 0.08:
        v -= 0.08                                                        # Naht
    if rel_y(ctx) > 0.86:
        return pick(ctx.pal["gold"], 0.45 + _LIT[ctx.face])              # goldene Stickerei über der Manschette
    return _coat_base(ctx, v)


def _cuff(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["linen"], 0.55)
    # Spitze: kleine Löcher, unten ausgefranst
    if ctx.face != "bottom" and ctx.t >= ctx.h - 1 and ctx.s % 2 == 1:
        return (0, 0, 0, 0)
    hole = (ctx.s + ctx.t) % 3 == 0
    return pick(ctx.pal["linen"], (0.55 if hole else 0.8) + _LIT[ctx.face])


def _hand(ctx: Ctx):
    if ctx.face == "bottom":
        return _skin(ctx, 0.5)
    v = 0.58
    if ctx.face == "front" and ctx.s % 3 == 2:
        v -= 0.07                                                        # lange, knochige Finger
    return _skin(ctx, v)


def _nail(ctx: Ctx):
    return pick(ctx.pal["leather"], 0.3 + (1.0 - rel_y(ctx)) * 0.2 + _LIT[ctx.face])


def _trousers(ctx: Ctx):
    v = 0.36 + _LIT[ctx.face] + _n(ctx, 0.4, 37) * 0.1
    if ctx.s % 5 == 0:
        v += 0.06                                                        # feine Nadelstreifen
    return pick(ctx.pal["coat"], v)


def _boot(ctx: Ctx):
    # blank poliertes Leder: ein heller Glanzstreifen vorn
    v = 0.3 + _LIT[ctx.face] + _n(ctx, 0.5, 39) * 0.08
    if ctx.face == "front" and 0.3 < _rs(ctx) < 0.45:
        v += 0.28
    if ctx.face == "bottom":
        return pick(ctx.pal["leather"], 0.12)
    return pick(ctx.pal["leather"], v)


def _boot_cuff(ctx: Ctx):
    if ctx.face == "front" and abs(_rs(ctx) - 0.5) < 0.16:
        return pick(ctx.pal["silver"], 0.85 if ctx.t == 1 else 0.6)      # Silberschnalle
    return pick(ctx.pal["leather"], 0.42 + _LIT[ctx.face] + (0.08 if ctx.t == 0 else 0.0))


def materials(variant: str) -> dict:
    return {"face": _face, "hair": _hair, "ear": _ear, "fang": _fang, "torso": _torso, "sash": _sash, "mantle": _mantle,
            "jabot": _jabot, "brooch": _brooch, "collar": _collar, "cape": _cape, "cape_hem": _cape_hem, "sleeve": _sleeve,
            "cuff": _cuff, "hand": _hand, "nail": _nail, "trousers": _trousers, "boot": _boot, "boot_cuff": _boot_cuff}
