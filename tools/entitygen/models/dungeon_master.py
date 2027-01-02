"""
Manuel der Dungeon Master (3.2.8): ein hochgewachsener Spielleiter, gut zwei Blöcke groß (mit dem Hut drei). Er trägt einen langen
mitternachtsvioletten Mantel bis zum Boden mit Goldborten und eingestickten Würfeln, einen breiten Gürtel mit einer Schnalle in Form
eines Zwanzigseiters, einen hohen steifen Kragen und einen Umhang, außen violett, innen tiefrot. Auf dem Kopf ein breitkrempiger
Spitzhut mit Goldband, dessen Spitze nach hinten kippt; darunter ein verschmitztes Gesicht mit buschigen, schräg gezogenen Brauen,
einem Zwirbelbart, einem breiten Grinsen und einem grauen Spitzbart. Weite Glockenärmel, darunter Lederhandschuhe. In der linken Hand
das dicke Regelwerk (Leder, Goldecken, auf dem Deckel ein Würfel), über der rechten Schulter schwebt ein leuchtender Zwanzigseiter.
Vor ihm – nur im Kampf, wenn er ihn aufstellt – der Spielleiterschirm: drei Tafeln aus Holz und Pergament.

Knochen-Namen werden in DungeonMasterModel (Java) animiert.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, hexc, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "dungeon_master": {
        "skin": ramp("#7a4c3a", "#ffe2cc", steps=7, hue_shift=-0.02),
        "beard": ramp("#2a262e", "#ecebf2", steps=7),
        "robe": ramp("#140c26", "#9474dc", steps=8, hue_shift=0.02),
        "robe_dark": ramp("#08050f", "#3a2a5a", steps=6),
        "gold": ramp("#4a2e08", "#fff2b4", steps=7, hue_shift=-0.03),
        "lining": ramp("#2a0610", "#e8505e", steps=7),
        "hat": ramp("#120a20", "#8466c0", steps=7),
        "leather": ramp("#1e1008", "#9a6a40", steps=7),
        "glove": ramp("#140a06", "#6a4a32", steps=6),
        "page": ramp("#8a7a5a", "#fff6dc", steps=6),
        "wood": ramp("#1a0e06", "#7a5232", steps=6),
        "parchment": ramp("#7a6440", "#f6e6c0", steps=6),
        "ink": ramp("#2a1a0a", "#6a4a2a", steps=4),
        "die": ramp("#2a0a5a", "#f0d8ff", steps=8),
        "eye": ramp("#7a5a10", "#fff6c8", steps=6),
        "white": ramp("#8a8494", "#ffffff", steps=6),
        "mouth": ramp("#1a0606", "#7a2a2a", steps=5),
        "red": ramp("#4a0606", "#ff5a4a", steps=6),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("dungeon_master", 256, 256)
    m.tex_res = 2

    # ---------------------------------------------------------------- Leib: Hüfte mit Gürtel, Brust, Kragen
    m.bone("body", pivot=(0, 9.0, 0))
    m.cube("body", (-3.75, -3.0, -2.5), (7.5, 3.0, 5.0), "robe")
    m.cube("body", (-4.0, -2.0, -2.75), (8.0, 1.75, 5.5), "belt")
    m.cube("body", (-1.25, -2.4, -3.1), (2.5, 2.5, 0.6), "buckle")
    m.bone("chest", "body", pivot=(0, -3.0, 0))
    m.cube("chest", (-4.25, -10.0, -2.6), (8.5, 10.0, 5.2), "coat")
    m.cube("chest", (-4.5, -10.6, -2.9), (9.0, 2.0, 5.8), "mantle")              # Schulterstück über dem Mantel
    m.cube("chest", (-1.25, -11.0, -1.25), (2.5, 1.25, 2.5), "skin")            # Hals
    # der hohe, steife Kragen hinter dem Kopf (leicht nach hinten aufgestellt), zu den Seiten niedriger
    m.cube("chest", (-4.6, -12.8, -1.6), (0.9, 2.8, 5.4), "collar")
    m.cube("chest", (3.7, -12.8, -1.6), (0.9, 2.8, 5.4), "collar")
    m.bone("collar", "chest", pivot=(0, -10.2, 3.6), rotation=(-14, 0, 0))
    m.cube("collar", (-4.75, -5.0, 0), (9.5, 5.0, 0.8), "collar")

    # ---------------------------------------------------------------- Kopf, Bart, Hut
    m.bone("head", "chest", pivot=(0, -10.75, 0))
    m.cube("head", (-3.5, -8.0, -3.5), (7, 8, 7), "face")
    m.cube("head", (-0.6, -4.2, -4.1), (1.2, 2.0, 0.7), "nose")
    m.cube("head", (-1.0, -0.6, -3.7), (2.0, 2.6, 1.2), "goatee")              # Spitzbart unter dem Kinn
    m.cube("head", (-3.6, -5.2, -2.0), (0.6, 2.2, 1.6), "ear")
    m.cube("head", (3.0, -5.2, -2.0), (0.6, 2.2, 1.6), "ear")
    m.bone("hat", "head", pivot=(0, -7.5, 0), rotation=(-4, 0, 5))
    m.cube("hat", (-7.5, -0.75, -7.5), (15.0, 0.75, 15.0), "hat_brim")
    m.cube("hat", (-4.0, -4.25, -4.0), (8.0, 3.5, 8.0), "hat")
    m.cube("hat", (-4.2, -1.9, -4.2), (8.4, 1.25, 8.4), "band")
    m.cube("hat", (-0.9, -2.2, -4.55), (1.8, 1.8, 0.5), "charm")               # ein goldener Würfel am Band
    m.bone("hat_mid", "hat", pivot=(0, -4.25, 0), rotation=(-16, 0, 0))
    m.cube("hat_mid", (-3.0, -3.5, -3.0), (6.0, 3.5, 6.0), "hat")
    m.bone("hat_tip", "hat_mid", pivot=(0, -3.5, 0.3), rotation=(-38, 0, 0))
    m.cube("hat_tip", (-2.0, -3.0, -2.0), (4.0, 3.0, 4.0), "hat")
    m.cube("hat_tip", (-1.0, -5.0, -1.0), (2.0, 2.25, 2.0), "hat")
    m.cube("hat_tip", (-0.5, -5.9, -0.5), (1.0, 1.0, 1.0), "gold")              # eine kleine Goldkugel an der Spitze

    # ---------------------------------------------------------------- Arme: Schulter, Glockenärmel, Handschuh
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "chest", pivot=(5.0 * sx, -8.75, 0), rotation=(0, 0, -5 * sx))
        m.cube(arm, (-1.75, -1.5, -1.9), (3.5, 6.5, 3.8), "sleeve")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 5.0, 0), rotation=(-14, 0, 0))
        m.cube(fore, (-1.6, 0, -1.6), (3.2, 3.0, 3.2), "sleeve")
        m.cube(fore, (-2.4, 2.2, -2.4), (4.8, 3.4, 4.8), "cuff")                  # der weite Glockenärmel
        m.cube(fore, (-1.15, 4.8, -1.3), (2.3, 2.8, 2.6), "glove")
    # das Regelwerk in der linken Hand (aufrecht, der Rücken zur Hand)
    m.bone("book", "left_forearm", pivot=(0.4, 6.6, -0.6), rotation=(0, 55, 0))
    m.cube("book", (-0.4, -3.2, -4.2), (2.4, 6.4, 5.0), "book")
    m.cube("book", (-0.15, -2.95, -4.45), (1.9, 5.9, 0.4), "pages")
    # der Zwanzigseiter über der rechten Schulter: zwei verdrehte Würfel ergeben einen funkelnden Vielflächner
    m.bone("die", "root", pivot=(-8.5, -2.5, -1.0))
    m.cube("die", (-1.8, -1.8, -1.8), (3.6, 3.6, 3.6), "die")
    m.bone("die_twist", "die", pivot=(0, 0, 0), rotation=(35, 45, 0))
    m.cube("die_twist", (-1.6, -1.6, -1.6), (3.2, 3.2, 3.2), "die")

    # ---------------------------------------------------------------- der Mantel bis zum Boden, der Umhang
    m.bone("robe", "body", pivot=(0, 0, 0))
    m.cube("robe", (-4.25, -0.25, -2.75), (8.5, 12.5, 5.5), "skirt")
    m.cube("robe", (-4.75, 11.0, -3.25), (9.5, 4.0, 6.5), "hem")
    m.bone("cape", "chest", pivot=(0, -9.6, 2.6), rotation=(6, 0, 0))
    m.cube("cape", (-4.75, 0, 0), (9.5, 22.5, 0.6), "cape")
    # Beine unter dem Mantel – nur die Stiefelspitzen schauen hervor
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(1.9 * sx, 0.5, 0))
        m.cube(leg, (-1.4, 0, -1.4), (2.8, 12.0, 2.8), "boot")
        m.cube(leg, (-1.5, 12.5, -3.9), (3.0, 2.0, 4.0), "boot")

    # ---------------------------------------------------------------- der Spielleiterschirm (nur im Kampf zu sehen)
    # (der Drehpunkt liegt an der Unterkante auf dem Boden: so klappt Manuel ihn auf)
    m.bone("screen", "root", pivot=(0, 24.0, -10.0))
    m.cube("screen", (-5.5, -16.0, 0), (11.0, 16.0, 0.6), "screen", tag="mid")
    m.bone("screen_left", "screen", pivot=(5.5, 0, 0), rotation=(0, -38, 0))
    m.cube("screen_left", (0, -16.0, 0), (9.0, 16.0, 0.6), "screen", tag="side")
    m.bone("screen_right", "screen", pivot=(-5.5, 0, 0), rotation=(0, 38, 0))
    m.cube("screen_right", (-9.0, -16.0, 0), (9.0, 16.0, 0.6), "screen", tag="side")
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


def _skin(ctx: Ctx):
    return pick(ctx.pal["skin"], 0.78 + _LIT[ctx.face] - rel_y(ctx) * 0.05 + (hash01(ctx.u, ctx.v) - 0.5) * 0.03)


def _face(ctx: Ctx):
    """
    Gesicht (14×16 vorn): graue Schläfen, buschige Brauen – die linke schelmisch hochgezogen –, helle Augen mit einem goldenen Funken,
    eine kräftige Nase, ein Zwirbelbart, darunter ein breites Grinsen mit einer Reihe Zähne, ein grauer Spitzbart.
    """
    face, s, t = ctx.face, ctx.s, ctx.t
    if face == "front":
        if t <= 2:
            return pick(ctx.pal["beard"], 0.5 + (s % 3) * 0.05)                 # graues Haar unter dem Hut
        if t == 3 and (s <= 1 or s >= 12):
            return pick(ctx.pal["beard"], 0.56)
        # Brauen, dunkel und buschig: die linke (Bildseite rechts) schelmisch hochgezogen
        if (t == 4 and 2 <= s <= 5) or (t == 5 and s == 2):
            return pick(ctx.pal["beard"], 0.14 + (0.06 if s == 3 else 0.0))
        if (t == 3 and 8 <= s <= 11) or (t == 4 and s == 8):
            return pick(ctx.pal["beard"], 0.14 + (0.06 if s == 10 else 0.0))
        # Augen: weiß, die Iris golden, ein heller Funke
        if t in (5, 6) and s in (3, 4, 9, 10):
            if s in (4, 9) and t == 6:
                return _glow(ctx, pick(ctx.pal["eye"], 0.62), 0.85)
            if s in (4, 9) and t == 5:
                return _glow(ctx, pick(ctx.pal["eye"], 0.98), 1.0)
            return pick(ctx.pal["white"], 0.9 if t == 5 else 0.78)
        if t == 7 and s in (3, 4, 9, 10):
            return pick(ctx.pal["skin"], 0.6)                                   # Falten unter den Augen
        # der Schatten der Nase (die Nase ist ein eigener Quader)
        if t in (8, 9) and s in (6, 7):
            return pick(ctx.pal["skin"], 0.62)
        # Zwirbelbart: über dem Mund, die Enden nach oben gedreht
        if t == 10 and 4 <= s <= 9:
            return pick(ctx.pal["beard"], 0.58 - abs(s - 6.5) * 0.03)
        if t == 9 and s in (3, 10):
            return pick(ctx.pal["beard"], 0.52)
        if t == 8 and s in (2, 11):
            return pick(ctx.pal["beard"], 0.46)
        # das Grinsen, schief: der rechte Mundwinkel (Bildseite rechts) höher, eine Reihe Zähne
        if t == 10 and s == 10:
            return pick(ctx.pal["mouth"], 0.3)
        if t == 11:
            if s == 3:
                return pick(ctx.pal["mouth"], 0.3)
            if 4 <= s <= 10:
                return pick(ctx.pal["white"], 0.94 - (0.1 if s in (4, 10) else 0.0))
        if t == 12 and 4 <= s <= 9:
            return pick(ctx.pal["mouth"], 0.22 + (0.2 if s in (6, 7) else 0.0))
        if t in (13, 14) and 5 <= s <= 8:
            return pick(ctx.pal["beard"], 0.52 + (s % 2) * 0.06)               # Kinnbart
        if t == 15 and s in (6, 7):
            return pick(ctx.pal["beard"], 0.48)
        v = 0.84 - (0.06 if s in (0, 13) else 0.0) + (hash01(ctx.u, ctx.v) - 0.5) * 0.03
        if t in (9, 10) and s in (1, 2, 11, 12):
            return mix(pick(ctx.pal["skin"], v), pick(ctx.pal["lining"], 0.92), 0.3)     # gerötete Wangen
        return pick(ctx.pal["skin"], v)
    if face in ("west", "east"):
        back = ctx.s >= 8 if face == "west" else ctx.s <= 5
        if ctx.t <= 1 or (back and ctx.t <= 10):
            return pick(ctx.pal["beard"], 0.4 + (0.1 if ctx.t % 3 == 0 else 0.0) + hash01(ctx.s, ctx.t, "temple") * 0.08)  # graues Haar
        jaw = ctx.s <= 5 if face == "west" else ctx.s >= 8
        if ctx.t >= 12 and jaw:
            return pick(ctx.pal["beard"], 0.5)                                  # Bartansatz
        return _skin(ctx)
    if face in ("top", "back"):
        # das Haar, nach hinten gekämmt: graue Strähnen, im Nacken länger
        return pick(ctx.pal["beard"], 0.34 + (0.12 if ctx.s % 3 == 0 else 0.0) + hash01(ctx.u, ctx.v, "hair") * 0.08 - rel_y(ctx) * 0.08)
    return pick(ctx.pal["beard"], 0.4)


def _nose(ctx: Ctx):
    v = 0.8 + _LIT[ctx.face] + (0.06 if ctx.face == "front" and ctx.t <= 1 else 0.0)
    if ctx.face == "bottom":
        v = 0.56
    return pick(ctx.pal["skin"], v)


def _goatee(ctx: Ctx):
    if ctx.face == "top":
        return None
    r = rel_y(ctx)
    if r > 0.75 and ctx.s in (0, ctx.w - 1):
        return None                                                             # spitz zulaufend
    return pick(ctx.pal["beard"], 0.5 + _LIT[ctx.face] - r * 0.12 + (ctx.s % 2) * 0.05)


def _ear(ctx: Ctx):
    return pick(ctx.pal["skin"], 0.72 + _LIT[ctx.face])


def _hat(ctx: Ctx):
    """Der Spitzhut: violetter Filz mit weichem Glanz, hier und da ein goldener Stern."""
    face = ctx.face
    if face == "bottom":
        return pick(ctx.pal["hat"], 0.12)
    v = 0.44 + _LIT[face] + _n(ctx, 0.5, 41) * 0.1
    if face in ("front", "west"):
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        v += max(0.0, 0.16 - abs(rs - 0.35) * 0.7)
    if hash01(ctx.u, ctx.v, "star") > 0.985:
        return _glow(ctx, pick(ctx.pal["gold"], 0.95), 0.5)
    return pick(ctx.pal["hat"], v)


def _hat_brim(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["lining"], 0.32)
    if ctx.face == "top":
        lx, _, lz = ctx.local
        r = max(abs(lx), abs(lz))
        if r > 6.9:
            return pick(ctx.pal["gold"], 0.62)                                  # Goldsaum am Rand
        return pick(ctx.pal["hat"], 0.4 + _n(ctx, 0.6, 42) * 0.08 + (0.05 if r > 5.6 else 0.0))
    return pick(ctx.pal["gold"], 0.5 + _LIT[ctx.face])


def _band(ctx: Ctx):
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["gold"], 0.4)
    if ctx.t in (0, ctx.h - 1):
        return pick(ctx.pal["gold"], 0.78)
    # eine Reihe kleiner Würfelaugen auf dem Band
    if ctx.t == 1 and ctx.s % 3 == 1:
        return pick(ctx.pal["robe_dark"], 0.3)
    return pick(ctx.pal["gold"], 0.62 + _LIT[ctx.face])


def _charm(ctx: Ctx):
    if ctx.face == "front" and (ctx.s + ctx.t) % 2 == 0:
        return _glow(ctx, pick(ctx.pal["gold"], 0.95), 0.6)
    return pick(ctx.pal["gold"], 0.7 + _LIT[ctx.face])


def _gold(ctx: Ctx):
    v = 0.64 + _LIT[ctx.face] - rel_y(ctx) * 0.12 + _n(ctx, 1.5, 43) * 0.1
    if hash01(ctx.u, ctx.v, "glint") > 0.93:
        v += 0.25
    return pick(ctx.pal["gold"], v)


def _robe_value(ctx: Ctx) -> float:
    return 0.44 + _LIT[ctx.face] - rel_y(ctx) * 0.05 + _n(ctx, 0.5, 44) * 0.08


def _embroidery(ctx: Ctx) -> bool:
    """Eingestickte Würfel: kleine goldene Rauten mit einem Auge, locker verstreut (aus der Lage im Raum)."""
    x, y, z = ctx.world
    cx, cy = math.floor((x + z * 0.7) / 3.2), math.floor(y / 3.4)
    if hash01(cx, cy, "embroider") < 0.7:
        return False
    fx = ((x + z * 0.7) / 3.2) - cx - 0.5
    fy = (y / 3.4) - cy - 0.5
    return abs(fx) + abs(fy) < 0.26


def _robe(ctx: Ctx):
    if ctx.face in ("west", "east", "front", "back") and _embroidery(ctx):
        return pick(ctx.pal["gold"], 0.6)
    return pick(ctx.pal["robe"], _robe_value(ctx))


def _coat(ctx: Ctx):
    """
    Die Brust: Mantel mit einer Knopfleiste aus goldenen Würfeln, vorn zwei Goldborten, die zum Gürtel laufen, und eingestickte Würfel.
    """
    face, s, t = ctx.face, ctx.s, ctx.t
    if face == "front":
        d = abs(s - 8.0)
        if d < 0.6:
            if t % 4 == 1:
                return _glow(ctx, pick(ctx.pal["gold"], 0.9), 0.3)               # Würfelknöpfe
            return pick(ctx.pal["robe_dark"], 0.4)
        if 2.6 < d < 3.6:
            return pick(ctx.pal["gold"], 0.62 - t * 0.008)                       # die Borten
    if face in ("west", "east") and ctx.s in (0, ctx.w - 1):
        return pick(ctx.pal["gold"], 0.5)
    return _robe(ctx)


def _mantle(ctx: Ctx):
    """Das Schulterstück: dunkler, mit goldenem Saum unten und kleinen Goldnieten."""
    if ctx.face == "top":
        return pick(ctx.pal["robe"], 0.42 + _n(ctx, 0.8, 45) * 0.06)
    if ctx.t >= ctx.h - 1:
        return pick(ctx.pal["gold"], 0.68)
    if ctx.t == 1 and ctx.s % 4 == 2:
        return pick(ctx.pal["gold"], 0.85)
    return pick(ctx.pal["robe"], 0.28 + _LIT[ctx.face])


def _collar(ctx: Ctx):
    """Der hohe Kragen: außen violett, innen tiefrot gefüttert, die Kante golden."""
    if ctx.face == "top" or ctx.t == 0:
        return pick(ctx.pal["gold"], 0.7)
    if ctx.cube.size[2] < 2:
        inner = ctx.face == "front"                                             # die Rückwand: innen zum Kopf
    else:
        inner = ctx.face == ("east" if ctx.cube.origin[0] < 0 else "west")      # die Seiten: innen zum Hals
    if inner:
        return pick(ctx.pal["lining"], 0.5 + _LIT[ctx.face] - rel_y(ctx) * 0.12)
    return pick(ctx.pal["robe"], 0.4 + _LIT[ctx.face] + _n(ctx, 0.8, 50) * 0.06)


def _belt(ctx: Ctx):
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["leather"], 0.25)
    v = 0.42 + _LIT[ctx.face] + (0.1 if ctx.t == 0 else 0.0)
    if ctx.t in (0, ctx.h - 1):
        return pick(ctx.pal["gold"], 0.55)
    return pick(ctx.pal["leather"], v)


def _buckle(ctx: Ctx):
    """Die Gürtelschnalle: ein goldener Zwanzigseiter (ein Dreieck in einer Raute)."""
    if ctx.face != "front":
        return pick(ctx.pal["gold"], 0.55)
    w, h = ctx.w, ctx.h
    cx, cy = (ctx.s + 0.5) / w - 0.5, (ctx.t + 0.5) / h - 0.5
    if abs(cx) + abs(cy) > 0.5:
        return pick(ctx.pal["leather"], 0.45)
    tri = cy > -0.2 and abs(cx) < (cy + 0.2) * 0.75
    if tri:
        return _glow(ctx, pick(ctx.pal["gold"], 0.98), 0.45)
    return pick(ctx.pal["gold"], 0.66)


def _sleeve(ctx: Ctx):
    v = _robe_value(ctx)
    if ctx.face in ("west", "east") and ctx.s == ctx.w // 2:
        v -= 0.08
    return pick(ctx.pal["robe"], v)


def _cuff(ctx: Ctx):
    """Der Glockenärmel: weit, innen rot, am Saum eine breite Goldborte."""
    if ctx.face == "bottom":
        lx, _, lz = ctx.local
        inner = abs(lx) < 1.6 and abs(lz) < 1.6
        return pick(ctx.pal["lining"], 0.25 if inner else 0.4)
    if ctx.face == "top":
        return pick(ctx.pal["robe"], 0.3)
    if ctx.t >= ctx.h - 2:
        return pick(ctx.pal["gold"], 0.66 + _LIT[ctx.face] - (0.08 if ctx.t == ctx.h - 1 else 0.0))
    return _robe(ctx)


def _glove(ctx: Ctx):
    v = 0.46 + _LIT[ctx.face] - rel_y(ctx) * 0.08
    if ctx.face in ("front", "bottom") and ctx.s % 2 == 1 and rel_y(ctx) > 0.5:
        v -= 0.12
    return pick(ctx.pal["glove"], v)


def _book(ctx: Ctx):
    """Das Regelwerk: dunkles Leder, Goldecken, auf den Deckeln ein Würfel; der Rücken mit Goldbünden."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face in ("west", "east"):
        corner = (s <= 1 or s >= w - 2) and (t <= 1 or t >= h - 2)
        if corner:
            return pick(ctx.pal["gold"], 0.72)
        cx, cy = (s + 0.5) / w - 0.5, (t + 0.5) / h - 0.5
        if abs(cx) + abs(cy) * 0.8 < 0.2:
            return _glow(ctx, pick(ctx.pal["gold"], 0.9), 0.3) if abs(cx) + abs(cy) * 0.8 > 0.12 else pick(ctx.pal["red"], 0.6)
        return pick(ctx.pal["leather"], 0.34 + _LIT[face] + _n(ctx, 2.0, 46) * 0.08)
    if face == "back":
        if t % 4 == 0:
            return pick(ctx.pal["gold"], 0.6)
        return pick(ctx.pal["leather"], 0.3)
    return pick(ctx.pal["page"], 0.7 - (0.1 if t % 2 else 0.0))


def _pages(ctx: Ctx):
    return pick(ctx.pal["page"], 0.78 + (0.06 if ctx.s % 2 else 0.0) + _LIT[ctx.face] * 0.5)


def _die(ctx: Ctx):
    """Der Zwanzigseiter: violetter Kristall mit Goldkanten und leuchtenden Augen."""
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if s in (0, w - 1) or t in (0, h - 1):
        return _glow(ctx, pick(ctx.pal["gold"], 0.85), 0.7)
    cx, cy = (s + 0.5) / w - 0.5, (t + 0.5) / h - 0.5
    if abs(cx) < 0.14 and abs(cy) < 0.14:
        return _glow(ctx, pick(ctx.pal["die"], 0.99), 1.0)
    v = 0.45 + 0.3 * (1.0 - math.hypot(cx, cy) * 1.6) + _LIT[ctx.face] * 0.5
    return _glow(ctx, pick(ctx.pal["die"], v), 0.75)


def _skirt(ctx: Ctx):
    """Der Mantel unter dem Gürtel: vorn ein Schlitz mit Goldborten, unten heller vom Staub der Dungeons."""
    face, s = ctx.face, ctx.s
    if face == "front":
        d = abs(s - ctx.w / 2.0 + 0.5)
        if d < 0.8:
            return pick(ctx.pal["robe_dark"], 0.3)
        if d < 1.8:
            return pick(ctx.pal["gold"], 0.6 - rel_y(ctx) * 0.1)
    if face == "back" and abs(s - ctx.w / 2.0 + 0.5) < 0.6:
        return pick(ctx.pal["robe"], _robe_value(ctx) - 0.08)
    return _robe(ctx)


def _hem(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["robe_dark"], 0.2)
    if ctx.face == "top":
        return pick(ctx.pal["robe"], 0.3)
    if ctx.t >= ctx.h - 2:
        return pick(ctx.pal["gold"], 0.6 + _LIT[ctx.face])
    return _skirt(ctx)


def _cape(ctx: Ctx):
    """Der Umhang: außen dunkelviolett mit Goldsaum, innen (zum Rücken) tiefrot."""
    if ctx.face == "front":
        return pick(ctx.pal["lining"], 0.38 - rel_y(ctx) * 0.1 + _n(ctx, 0.6, 47) * 0.08)
    if ctx.face in ("top", "bottom", "west", "east"):
        return pick(ctx.pal["gold"], 0.5)
    if ctx.s in (0, 1, ctx.w - 2, ctx.w - 1) or ctx.t >= ctx.h - 2:
        return pick(ctx.pal["gold"], 0.6)
    return pick(ctx.pal["robe"], 0.3 + _n(ctx, 0.4, 48) * 0.1 - rel_y(ctx) * 0.06 + (0.05 if (ctx.s // 3) % 2 else 0.0))


def _boot(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["leather"], 0.08)
    v = 0.3 + _LIT[ctx.face]
    if ctx.face == "front" and ctx.s == ctx.w // 2:
        v += 0.2
    return pick(ctx.pal["leather"], v)


def _screen(ctx: Ctx):
    """
    Eine Tafel des Spielleiterschirms: ein Rahmen aus dunklem Holz, darin Pergament mit Tabellen in brauner Tinte; die große Mitteltafel
    zeigt nach vorn einen roten Drachen über einem Würfel, die Seitentafeln Würfelreihen.
    """
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face in ("top", "bottom", "west", "east"):
        return pick(ctx.pal["wood"], 0.45)
    if s <= 1 or s >= w - 2 or t <= 1 or t >= h - 2:
        return pick(ctx.pal["wood"], 0.4 + (0.1 if (s + t) % 5 == 0 else 0.0))
    base = pick(ctx.pal["parchment"], 0.7 + _n(ctx, 1.2, 49) * 0.12)
    cx, cy = (s + 0.5) / w - 0.5, (t + 0.5) / h - 0.5
    if face == "front" and ctx.cube.tag == "mid":
        # der Drache: ein Flügelpaar und ein Leib als Schattenriss, darunter ein Würfel
        wing = abs(cx) < 0.36 and -0.32 < cy < -0.02 and cy > -0.32 + abs(cx) * 0.55
        bodyp = abs(cx) < 0.06 and -0.3 < cy < 0.06
        if wing or bodyp:
            return pick(ctx.pal["red"], 0.45 + (0.1 if wing and (s % 3 == 0) else 0.0))
        if abs(cx) + abs(cy - 0.24) < 0.14:
            return _glow(ctx, pick(ctx.pal["gold"], 0.85), 0.35)
    if face == "front" and ctx.cube.tag == "side":
        # Reihen kleiner Würfel
        if t % 5 == 3 and s % 4 in (1, 2) and 2 < t < h - 3:
            return pick(ctx.pal["ink"], 0.4)
    # Tabellen: Zeilen aus Tinte
    if t % 3 == 0 and 3 <= s <= w - 4:
        return mix(base, pick(ctx.pal["ink"], 0.5), 0.5)
    return base


def materials(variant: str) -> dict:
    return {
        "skin": _skin, "face": _face, "nose": _nose, "goatee": _goatee, "ear": _ear, "hat": _hat, "hat_brim": _hat_brim,
        "band": _band, "charm": _charm, "gold": _gold, "robe": _robe, "coat": _coat, "mantle": _mantle, "collar": _collar,
        "belt": _belt, "buckle": _buckle, "sleeve": _sleeve, "cuff": _cuff, "glove": _glove, "book": _book, "pages": _pages,
        "die": _die, "skirt": _skirt, "hem": _hem, "cape": _cape, "boot": _boot, "screen": _screen,
    }
