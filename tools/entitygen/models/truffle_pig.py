"""
Trüffelschwein (3.4.7): ein Waldschwein mit tonnenrundem Leib, kräftigen Schinken und kurzen Beinen, einem keilförmigen Kopf mit
breiten Backen und einem langen Rüssel; die Ohren stehen halb und kippen nach vorn über die Stirn. Über Nacken und Rücken ein Kamm
aus Borsten, am Ende ein Ringelschwanz. Die Rüsselscheibe ist groß und feucht – damit findet es die Trüffel unter den Wurzeln.

Gezähmt trägt es ein Geschirr: ein rotes Halsband mit Messingnieten und einem Glöckchen unter der Kehle, dazu ein Gurt um die
Brust (eigener Knochen "harness", nur sichtbar, wenn es zahm ist).

Gestalten: rotbraun (wie das Tamworth-Schwein, rotgolden mit hellem Bauch), schwarz (wie das Berkshire-Schwein: schwarz mit weißer
Blesse, weißen Socken und weißer Schwanzspitze) und gefleckt (weiß mit schwarzen Flecken, wie das Gloucester-Schwein).

Knochen (für TrufflePigModel in Java): body (mit head → snout, ear_l, ear_r; tail; harness), die Beine left_front_leg,
right_front_leg, left_hind_leg, right_hind_leg.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

_GEAR = {
    "leather": ramp("#3a0c08", "#d0503a", steps=6),
    "brass": ramp("#5a3a0a", "#ffe08a", steps=6, hue_shift=0.02),
    "hoof": ramp("#1a1412", "#6a5a50", steps=5),
    "eye": ramp("#0a0606", "#5a4030", steps=4),
    "white": ramp("#9a9294", "#fffaf6", steps=6),
}


def _look(coat, belly, bristle, snout, spots=None) -> dict:
    pal = dict(_GEAR)
    pal["coat"] = ramp(*coat, steps=8)
    pal["belly"] = ramp(*belly, steps=6)
    pal["bristle"] = ramp(*bristle, steps=6)
    pal["snout"] = ramp(*snout, steps=6)
    pal["spot"] = ramp(*(spots or coat), steps=6)
    return pal


PALETTES = {
    "rotbraun": _look(("#5e2008", "#f6a058"), ("#86401c", "#f6c08a"), ("#3a1206", "#c86a2e"), ("#6a3230", "#e8a090")),
    "schwarz": _look(("#100e12", "#6a6470"), ("#1c181c", "#605860"), ("#060506", "#34303a"), ("#3a2a2c", "#a08888")),
    "gefleckt": _look(("#b09490", "#fff2ea"), ("#bca29e", "#fff6f0"), ("#a08884", "#f8e6de"), ("#a85e5c", "#f8c0b6"),
                      ("#100e10", "#4a4446")),
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.05, "back": -0.06, "bottom": -0.2}


def build() -> Model:
    m = Model("truffle_pig", 128, 64)
    m.tex_res = 2

    # der Leib: eine Tonne mit gerundetem Rücken und Bauch, vorn der Nacken, hinten die Kruppe, darüber ein Borstenkamm
    m.bone("body", pivot=(0, 14.5, 0))
    m.cube("body", (-4.25, -4.0, -7.0), (8.5, 8.0, 14.0), "coat", tag="barrel")
    m.cube("body", (-3.5, -4.9, -6.4), (7.0, 1.0, 12.6), "coat", tag="back")
    m.cube("body", (-3.6, 3.9, -5.6), (7.2, 1.0, 11.0), "belly", tag="belly")
    m.cube("body", (-3.8, -3.5, -9.0), (7.6, 7.0, 2.2), "coat", tag="neck")
    m.cube("body", (-3.8, -3.6, 6.8), (7.6, 7.2, 1.6), "coat", tag="rump")
    m.cube("body", (-0.6, -5.2, -9.2), (1.2, 0.8, 6.4), "bristle", tag="crest")

    # der Kopf: ein Keil – breite Backen, eine schmalere Stirn, der lange Rüssel mit der Scheibe
    m.bone("head", "body", pivot=(0, -1.3, -8.8), rotation=(10, 0, 0))
    m.cube("head", (-3.1, -3.3, -4.8), (6.2, 5.6, 5.2), "face", tag="skull")
    m.cube("head", (-3.6, 0.0, -4.0), (7.2, 3.1, 4.0), "face", tag="jowl")
    m.cube("head", (-0.8, -4.0, -4.4), (1.6, 0.8, 4.0), "bristle", tag="topknot")
    for side, sx in (("l", 1), ("r", -1)):
        m.cube("head", (2.85 if sx > 0 else -3.35, -1.6, -4.3), (0.5, 1.0, 1.0), "eye")
    m.bone("snout", "head", pivot=(0, 0.6, -4.8), rotation=(6, 0, 0))
    m.cube("snout", (-1.9, -1.6, -4.8), (3.8, 3.4, 4.9), "muzzle", tag="muzzle")
    m.cube("snout", (-1.6, 1.7, -4.2), (3.2, 0.8, 4.0), "muzzle", tag="lip")
    m.cube("snout", (-2.2, -1.9, -5.4), (4.4, 4.0, 0.6), "disc")
    # die Ohren: halb aufgerichtet, nach vorn und zur Seite gekippt; vorn die rosige Innenseite
    for side, sx in (("l", 1), ("r", -1)):
        ear = f"ear_{side}"
        m.bone(ear, "head", pivot=(2.3 * sx, -3.0, -2.2), rotation=(50, 0, 30 * sx))
        m.cube(ear, (-1.7, -2.8, -0.3), (3.4, 2.8, 0.6), "ear", tag="ear")
        m.cube(ear, (-1.1, -3.9, -0.3), (2.2, 1.1, 0.6), "ear", tag="ear_tip")

    # der Ringelschwanz
    m.bone("tail", "body", pivot=(0, -2.8, 8.2), rotation=(-35, 0, 0))
    m.cube("tail", (-0.5, -1.6, 0.0), (1.0, 1.6, 1.0), "coat", tag="tail")
    m.cube("tail", (-0.5, -2.6, 0.8), (1.0, 1.0, 1.0), "coat", tag="tail")
    m.cube("tail", (0.3, -2.2, 1.6), (1.0, 1.0, 1.0), "coat", tag="tail")
    m.cube("tail", (0.4, -1.2, 1.4), (1.0, 1.0, 0.8), "bristle", tag="tuft")

    # das Geschirr (nur zahm): Halsband mit Nieten und Glöckchen, ein Gurt um die Brust
    m.bone("harness", "body", pivot=(0, 0, 0))
    m.cube("harness", (-4.0, -3.8, -8.6), (8.0, 7.6, 1.2), "collar", faces=("top", "bottom", "west", "east", "front"))
    m.cube("harness", (-0.8, 3.6, -9.2), (1.6, 1.6, 1.6), "bell")
    m.cube("harness", (-4.55, -5.1, -3.4), (9.1, 10.2, 1.2), "girth", faces=("top", "bottom", "west", "east"))

    # die Beine: kurz und kräftig, oben die Schultern und Schinken, unten dunkle Klauen
    for side, sx in (("left", 1), ("right", -1)):
        for end, z in (("front", -4.6), ("hind", 4.6)):
            leg = f"{side}_{end}_leg"
            m.bone(leg, pivot=(2.45 * sx, 18.5, z))
            if end == "hind":
                m.cube(leg, (-1.9, -2.6, -1.7), (3.8, 4.2, 3.6), "coat", tag="ham")
            else:
                m.cube(leg, (-1.7, -2.2, -1.5), (3.4, 3.6, 3.0), "coat", tag="shoulder")
            m.cube(leg, (-1.35, 0.0, -1.35), (2.7, 4.4, 2.7), "leg")
            m.cube(leg, (-1.45, 4.2, -1.45), (2.9, 1.3, 2.9), "hoof")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _grain(ctx: Ctx, amount: float = 0.05) -> float:
    return (hash01(ctx.u, ctx.v, 501) - 0.5) * amount


def _variant(ctx: Ctx) -> str:
    return ctx.params.get("variant", "")


def _spotted(ctx: Ctx) -> bool:
    if _variant(ctx) != "gefleckt":
        return False
    x, y, z = ctx.world
    n = noise3(x * 0.3, y * 0.3, z * 0.3, 503) + (noise3(x * 0.9, y * 0.9, z * 0.9, 504) - 0.5) * 0.14
    return n > 0.73


def _soft(ctx: Ctx, base: float = 0.54) -> float:
    """Ruhiges Fell: große, weiche Helligkeitsflächen, kurze senkrechte Borstenstriche, oben heller, die Flächenkanten dunkler."""
    x, y, z = ctx.world
    n = noise3(x * 0.26, y * 0.26, z * 0.26, 505)
    strand = hash01(int(x // 1), int((y * 0.5 + hash01(int(x // 1), int(z // 1), 506) * 2.0) // 1), int(z // 1), 506)
    v = base + _LIT[ctx.face] + (n - 0.5) * 0.24 + (strand - 0.5) * 0.08
    if ctx.face in ("west", "east", "front", "back"):
        v -= rel_y(ctx) * 0.12
        if ctx.s == 0 or ctx.s == ctx.w - 1 or ctx.t == ctx.h - 1:
            v -= 0.06
    return v


def _coat(ctx: Ctx):
    v = _soft(ctx)
    if _spotted(ctx):
        return pick(ctx.pal["spot"], v - 0.04)
    tag = ctx.cube.tag
    if tag == "tail" and _variant(ctx) == "schwarz" and ctx.cube.origin[0] > 0.0:
        return pick(ctx.pal["white"], v + 0.1)                              # die weiße Schwanzspitze
    if ctx.face == "bottom" or (tag in ("barrel", "neck") and ctx.face != "top" and rel_y(ctx) > 0.82):
        return mix(pick(ctx.pal["coat"], v), pick(ctx.pal["belly"], v + 0.04), 0.7)
    return pick(ctx.pal["coat"], v)


def _belly(ctx: Ctx):
    return pick(ctx.pal["belly"], 0.45 + _LIT[ctx.face] + _grain(ctx, 0.08))


def _bristle(ctx: Ctx):
    """Der Borstenkamm: oben ausgefranst, dunkler als das Fell."""
    if ctx.face == "bottom":
        return None
    if ctx.face != "top" and ctx.t == 0 and hash01(ctx.u, 507) < 0.35:
        return None
    if _spotted(ctx) or _variant(ctx) == "gefleckt" and hash01(ctx.s // 3, 509) < 0.3:
        return pick(ctx.pal["spot"], 0.45 + _LIT[ctx.face])
    return pick(ctx.pal["bristle"], 0.5 + _LIT[ctx.face] + (hash01(ctx.s, ctx.cube.tag, 508) - 0.5) * 0.3)


def _blaze(ctx: Ctx) -> bool:
    """Die weiße Blesse des schwarzen Schweins: ein Streif über Stirn und Rücken des Rüssels."""
    if _variant(ctx) != "schwarz":
        return False
    x, _, _ = ctx.world
    return abs(x) < 1.1 and ctx.face in ("front", "top")


def _face(ctx: Ctx):
    """Die Stirn wie das Fell, über den Augen ein dunklerer Brauenwulst; die Backen unten heller."""
    if _blaze(ctx) and ctx.cube.tag == "skull":
        return pick(ctx.pal["white"], 0.6 + _LIT[ctx.face] + _grain(ctx, 0.06))
    if ctx.cube.tag == "skull" and ctx.face in ("west", "east") and 0.22 < rel_y(ctx) < 0.34:
        return pick(ctx.pal["coat"], _soft(ctx) - 0.12)
    return _coat(ctx)


def _muzzle(ctx: Ctx):
    """Der Rüssel: zur Scheibe hin heller und kahler, mit Querfalten; unten die dunklere Lippe."""
    x, y, z = ctx.world
    toward = max(0.0, min(1.0, (-z - 14.0) / 4.2))
    v = 0.52 + _LIT[ctx.face] + _grain(ctx, 0.06)
    if ctx.face not in ("front", "back") and ctx.s % 3 == 0:
        v -= 0.06
    if ctx.cube.tag == "lip":
        return pick(ctx.pal["snout"], v - 0.18)
    if _blaze(ctx):
        fur = pick(ctx.pal["white"], 0.6 + _LIT[ctx.face] + _grain(ctx, 0.06))
    else:
        fur = _coat(ctx)
    bare = pick(ctx.pal["snout"], v)
    return mix(fur, bare, toward)


def _disc(ctx: Ctx):
    """Die Rüsselscheibe: groß, feucht glänzend, zwei Nasenlöcher."""
    if ctx.face != "front":
        return pick(ctx.pal["snout"], 0.45 + _LIT[ctx.face])
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if 0.35 < rt < 0.7 and (abs(rs - 0.3) < 0.1 or abs(rs - 0.7) < 0.1):
        return pick(ctx.pal["snout"], 0.05)
    edge = min(rs, 1 - rs, rt, 1 - rt)
    if rt < 0.3 and 0.25 < rs < 0.5:
        return pick(ctx.pal["snout"], 0.95)                                # Glanz
    return pick(ctx.pal["snout"], 0.6 - (0.14 if edge < 0.12 else 0.0))


def _ear(ctx: Ctx):
    """Die Ohren: hinten Fell, vorn die rosige, dunklere Haut mit Fellrand."""
    if ctx.face == "front":
        edge = ctx.s == 0 or ctx.s == ctx.w - 1 or (ctx.cube.tag == "ear_tip" and ctx.t == 0)
        if not edge:
            return pick(ctx.pal["snout"], 0.42 + _grain(ctx, 0.06))
    if _variant(ctx) == "gefleckt" and ctx.cube.tag == "ear_tip":
        return pick(ctx.pal["spot"], 0.45 + _LIT[ctx.face])
    return _coat(ctx)


def _eye(ctx: Ctx):
    if ctx.face in ("west", "east"):
        return pick(ctx.pal["eye"], 0.85 if ctx.t == 0 and ctx.s == 1 else 0.1)
    return pick(ctx.pal["eye"], 0.1)


def _leg(ctx: Ctx):
    v = _soft(ctx, 0.5) - rel_y(ctx) * 0.06
    if _variant(ctx) == "schwarz" and rel_y(ctx) > 0.45:
        return pick(ctx.pal["white"], v + 0.12)                            # weiße Socken wie beim Berkshire
    if _spotted(ctx):
        return pick(ctx.pal["spot"], v)
    return pick(ctx.pal["coat"], v)


def _hoof(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["hoof"], 0.2)
    v = 0.45 + _LIT[ctx.face] - rel_y(ctx) * 0.15
    if ctx.face in ("front", "back") and ctx.s == ctx.w // 2:
        return pick(ctx.pal["hoof"], 0.05)                                 # der Spalt zwischen den Klauen
    return pick(ctx.pal["hoof"], v)


def _collar(ctx: Ctx):
    """Das rote Halsband mit Messingnieten."""
    if ctx.face in ("west", "east") and ctx.t == ctx.h // 2 and ctx.s % 3 == 1:
        return pick(ctx.pal["brass"], 0.8)
    if ctx.face in ("west", "east") and (ctx.s == 0 or ctx.s == ctx.w - 1):
        return pick(ctx.pal["leather"], 0.3)
    return pick(ctx.pal["leather"], 0.55 + _LIT[ctx.face] + _grain(ctx, 0.06))


def _bell(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["brass"], 0.15)
    return pick(ctx.pal["brass"], 0.65 + _LIT[ctx.face] + (0.2 if ctx.s == 0 else 0.0))


def _girth(ctx: Ctx):
    if ctx.face in ("west", "east") and abs(ctx.t - ctx.h // 2) <= 1:
        return pick(ctx.pal["brass"], 0.7)                                 # die Schnalle
    return pick(ctx.pal["leather"], 0.4 + _LIT[ctx.face] + _grain(ctx, 0.06))


def materials(variant: str) -> dict:
    return {"coat": _coat, "belly": _belly, "bristle": _bristle, "face": _face, "muzzle": _muzzle, "disc": _disc, "ear": _ear,
            "eye": _eye, "leg": _leg, "hoof": _hoof, "collar": _collar, "bell": _bell, "girth": _girth}
