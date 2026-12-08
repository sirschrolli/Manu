"""
Der Schakalwächter (3.3.3, Wächter im Sandgrab): ein Hüter der Toten mit dem Kopf eines Schakals – schwarz wie die Nacht, mit
hohen, spitzen Ohren (innen golden), langer Schnauze und goldenen, glühenden Augen. Über Hinterkopf und Schultern fällt ein
gestreiftes Tuch aus Gold und Lapis, um den Hals liegt ein breiter Kragen aus Gold, Lapis und Türkis. Arme und Beine tragen
goldene Reifen, um die Hüften ein weißer, gefältelter Schurz mit goldenem Gürtel und einer goldenen Mittelbahn, an den Füßen
goldene Sandalen. In der Rechten das Sichelschwert (Chopesch) aus Bronze, in der Linken ein langer Stab mit einem Schakalkopf
aus Gold und gegabeltem Fuß.

Knochen-Namen werden in JackalWardenModel (Java) animiert. Gebaut wie ein Mensch (Boden bei y = 24), im Spiel 1,3-mal so groß.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "jackal_warden": {
        "skin": ramp("#05060b", "#3a4560", steps=7, hue_shift=0.0),
        "fur": ramp("#040508", "#2e3448", steps=6, hue_shift=0.0),
        "gold": ramp("#5a3a08", "#fff2a6", steps=7, hue_shift=0.02),
        "lapis": ramp("#0a1440", "#4a7ad8", steps=5, hue_shift=0.0),
        "turq": ramp("#0a4a50", "#86f0dc", steps=5, hue_shift=0.0),
        "linen": ramp("#6a5a40", "#fbf6e8", steps=7, hue_shift=0.0),
        "bronze": ramp("#3a2410", "#f6cc7a", steps=7, hue_shift=0.02),
        "wood": ramp("#140c06", "#5a4026", steps=5, hue_shift=0.0),
        "eye": ramp("#8a5a00", "#fff8c8", steps=6, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.14}


def build() -> Model:
    m = Model("jackal_warden", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 0, 0))
    m.cube("body", (-4.5, 0, -2.5), (9.0, 12.0, 5.0), "skin", tag="torso")
    m.cube("body", (-5.2, -0.4, -2.9), (10.4, 3.2, 5.8), "collar")
    m.cube("body", (-4.8, 10.4, -2.8), (9.6, 1.8, 5.6), "gold", tag="belt")
    # der Schurz (schwingt beim Gehen)
    m.bone("kilt", "body", pivot=(0, 12.0, 0))
    m.cube("kilt", (-4.7, 0, -2.75), (9.4, 5.6, 5.5), "kilt")
    m.cube("kilt", (-1.6, 0, -3.05), (3.2, 6.6, 0.4), "gold", tag="panel")
    # der Kopf des Schakals
    m.bone("head", "body", pivot=(0, 0, 0))
    m.cube("head", (-3.5, -7.0, -3.5), (7.0, 7.0, 7.0), "head")
    m.cube("head", (-1.8, -3.9, -8.4), (3.6, 2.8, 5.0), "fur", tag="snout")
    m.bone("jaw", "head", pivot=(0, -1.1, -3.4))
    m.cube("jaw", (-1.5, 0, -4.6), (3.0, 1.1, 4.6), "fur", tag="jaw")
    for side, sx in (("right", -1), ("left", 1)):
        ear = f"{side}_ear"
        m.bone(ear, "head", pivot=(2.3 * sx, -6.8, -0.4), rotation=(-4, 0, 8 * sx))
        m.cube(ear, (-1.2, -6.6, -0.7), (2.4, 6.6, 1.4), "ear")
        lap = f"{side}_lappet"
        m.bone(lap, "head", pivot=(3.6 * sx, -4.6, -1.0), rotation=(0, 0, 6 * sx))
        m.cube(lap, (-0.7, 0, -1.3), (1.4, 8.4, 2.6), "nemes", tag="lappet")
    m.cube("head", (-3.9, -6.4, 2.9), (7.8, 8.6, 1.1), "nemes", tag="back")
    # Arme mit Reifen und Armschienen
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(5.6 * sx, 2.0, 0))
        m.cube(arm, (-3.0 if sx < 0 else -1.0, -2.0, -2.0), (4.0, 12.0, 4.0), "skin", tag="arm")
        m.cube(arm, (-3.3 if sx < 0 else -1.3, 1.4, -2.3), (4.6, 1.5, 4.6), "gold", tag="band")
        m.cube(arm, (-3.3 if sx < 0 else -1.3, 7.2, -2.3), (4.6, 3.0, 4.6), "gold", tag="bracer")
    # das Sichelschwert in der Rechten (nach vorn gerichtet)
    m.bone("khopesh", "right_arm", pivot=(-1.0, 10.0, 0), rotation=(-82, 0, 0))
    m.cube("khopesh", (-0.5, -3.0, -0.5), (1.0, 4.0, 1.0), "wood", tag="grip")
    m.cube("khopesh", (-0.7, -3.6, -1.2), (1.4, 0.8, 2.4), "gold", tag="guard")
    m.cube("khopesh", (-0.3, -9.4, -0.9), (0.6, 5.8, 1.6), "bronze", tag="blade")
    m.cube("khopesh", (-0.3, -11.8, -3.4), (0.6, 2.4, 4.1), "bronze", tag="hook")
    m.cube("khopesh", (-0.3, -10.2, -3.6), (0.6, 1.8, 1.2), "bronze", tag="tip")
    # der Stab in der Linken: Schakalkopf aus Gold, gegabelter Fuß
    m.bone("staff", "left_arm", pivot=(1.0, 10.0, 0), rotation=(-12, 0, 0))
    m.cube("staff", (-0.5, -15.0, -0.5), (1.0, 27.0, 1.0), "wood", tag="shaft")
    m.cube("staff", (-0.65, -17.0, -2.4), (1.3, 2.2, 3.4), "gold", tag="top")
    m.cube("staff", (-0.5, 12.0, -1.0), (1.0, 2.0, 0.7), "gold", tag="fork")
    m.cube("staff", (-0.5, 12.0, 0.3), (1.0, 2.0, 0.7), "gold", tag="fork")
    # Beine mit Reifen und Sandalen
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, pivot=(2.2 * sx, 12.0, 0))
        m.cube(leg, (-2.0, 0, -2.0), (4.0, 12.0, 4.0), "skin", tag="leg")
        m.cube(leg, (-2.25, 5.8, -2.25), (4.5, 1.3, 4.5), "gold", tag="band")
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


def _skin(ctx: Ctx):
    """Haut: Nachtschwarz mit blauem Schimmer auf den Muskeln (oben heller, unten dunkler)."""
    v = 0.36 - rel_y(ctx) * 0.18 + _LIT[ctx.face] + _n(ctx, 0.35, 401) * 0.14
    if ctx.cube.tag == "torso" and ctx.face == "front":
        # Brustmuskeln und Bauch: zwei hellere Flächen, eine dunkle Mittellinie
        cx = (ctx.w - 1) / 2
        if abs(ctx.s - cx) < 0.6:
            v -= 0.12
        elif ctx.t < ctx.h * 0.4:
            v += 0.08
    return pick(ctx.pal["skin"], v)


def _fur(ctx: Ctx):
    v = 0.4 - rel_y(ctx) * 0.15 + _LIT[ctx.face] + _n(ctx, 0.6, 402) * 0.1
    if hash01(ctx.u, ctx.v, "hair") > 0.88:
        v += 0.14
    col = pick(ctx.pal["fur"], v)
    if ctx.cube.tag == "snout" and ctx.face == "front" and ctx.t <= 1:
        return pick(ctx.pal["fur"], 0.05)                                       # die Nase
    if ctx.cube.tag == "jaw" and ctx.face in ("west", "east", "front") and ctx.t == 0 and ctx.s % 2 == 0:
        return pick(ctx.pal["linen"], 0.9)                                      # Zähne
    return col


def _head(ctx: Ctx):
    """Schädel: Fell; vorn (über der Schnauze) die goldenen, glühenden Augen."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        cx = (w - 1) / 2
        for ex in (cx - 3.4, cx + 3.4):
            dx = s - ex
            if 5 <= t <= 6 and abs(dx) <= 1.3:
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 - abs(dx) * 0.2))
            if t == 4 and abs(dx) <= 1.6:
                return pick(ctx.pal["gold"], 0.35)                              # goldener Lidstrich
    return _fur(ctx)


def _ear(ctx: Ctx):
    """Ohren: außen Fell, innen golden."""
    if ctx.face == "front" and 1 <= ctx.s <= ctx.w - 2 and ctx.t >= 2:
        return pick(ctx.pal["gold"], 0.5 + (ctx.t / ctx.h) * 0.3)
    return _fur(ctx)


def _collar(ctx: Ctx):
    """Der breite Kragen: Bänder aus Gold, Lapis, Türkis und wieder Gold, unten Perlen."""
    y = ctx.local[1] - ctx.cube.origin[1]
    band = int(y * 2.0)
    v = 0.6 + _LIT[ctx.face] + _n(ctx, 1.0, 403) * 0.06
    if ctx.face == "bottom":
        return pick(ctx.pal["gold"], 0.35)
    if band >= 5 and ctx.s % 2 == 0:
        return pick(ctx.pal["turq"], 0.75)                                      # die Perlenreihe
    pal = ("gold", "lapis", "gold", "turq", "gold", "lapis", "gold")[min(band, 6)]
    return pick(ctx.pal[pal], v)


def _kilt(ctx: Ctx):
    """Der Schurz: weißes Leinen in Falten, oben ein Saum."""
    v = 0.78 + _LIT[ctx.face] - rel_y(ctx) * 0.1 + _n(ctx, 0.7, 404) * 0.05
    if ctx.face in ("front", "back", "west", "east") and ctx.s % 2 == 1:
        v -= 0.12
    if ctx.t == 0:
        return pick(ctx.pal["gold"], 0.55)
    return pick(ctx.pal["linen"], v)


def _nemes(ctx: Ctx):
    x, y, z = ctx.world
    v = 0.55 + _LIT[ctx.face] + _n(ctx, 0.9, 405) * 0.06
    if int(y * 1.0) % 2 == 0:
        return pick(ctx.pal["gold"], v + 0.05)
    return pick(ctx.pal["lapis"], v - 0.05)


def _gold(ctx: Ctx):
    v = 0.62 + _LIT[ctx.face] - rel_y(ctx) * 0.15 + _n(ctx, 1.0, 406) * 0.08
    if ctx.cube.tag in ("band", "bracer", "belt") and ctx.face not in ("top", "bottom") and ctx.t == 1:
        return pick(ctx.pal["lapis"], 0.5)                                      # ein Lapisband im Reif
    return pick(ctx.pal["gold"], v)


def _bronze(ctx: Ctx):
    """Die Klinge: Bronze, die Schneide hell."""
    edge = ctx.s == 0 or ctx.s == ctx.w - 1 or (ctx.cube.tag == "hook" and ctx.t == 0)
    v = 0.55 + _LIT[ctx.face] + _n(ctx, 1.2, 407) * 0.08 + (0.3 if edge else 0.0)
    return pick(ctx.pal["bronze"], v)


def _wood(ctx: Ctx):
    if ctx.cube.tag == "shaft" and int(ctx.local[1]) % 6 == 0:
        return pick(ctx.pal["gold"], 0.6 + _LIT[ctx.face])                      # goldene Ringe
    return pick(ctx.pal["wood"], 0.45 + _LIT[ctx.face] + _n(ctx, 1.4, 408) * 0.12)


def materials(variant: str) -> dict:
    return {"skin": _skin, "fur": _fur, "head": _head, "ear": _ear, "collar": _collar, "kilt": _kilt, "nemes": _nemes,
            "gold": _gold, "bronze": _bronze, "wood": _wood}
