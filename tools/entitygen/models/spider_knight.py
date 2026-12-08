"""
Spinnenritter (3.3.4, Wächter im Spinnennest): halb Ritter, halb Spinne. Unten der Leib einer großen schwarzen Spinne – glänzendes
Chitin mit feinen violetten Lichtern, acht lange, gepanzerte Beine mit rot gesäumten Gelenkplatten, ein mächtiger Hinterleib mit der
roten Sanduhr. Wo bei der Spinne der Kopf säße, erhebt sich der Oberkörper eines Kriegers in Platten aus Chitin: Brustpanzer mit rotem
Saum, Schulterstücke wie Spinnenbeine, der Helm geschlossen, im Visier sechs rot glühende Augen, auf dem Kamm zwei gebogene Dornen.
In der Rechten eine lange Lanze mit Widerhaken, am linken Arm ein Schild mit der roten Sanduhr.

Knochen: body (Vorderleib der Spinne), abdomen, <seite>_fang, <seite>_<paar>_leg / _shin, torso mit head (<seite>_horn), right_arm mit
lance, left_arm mit shield. SpiderKnightModel (Java) animiert sie.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "spider_knight": {
        "chitin": ramp("#050407", "#3a3446", steps=6, hue_shift=0.0) + ramp("#4c4060", "#9a8ab8", steps=3, hue_shift=0.0),
        "red": ramp("#3a0204", "#ff3a2a", steps=6, hue_shift=0.0),
        "steel": ramp("#141218", "#a8a2b4", steps=6, hue_shift=0.0),
        "leather": ramp("#120a08", "#5a3a28", steps=5, hue_shift=0.0),
        "eye": ramp("#5a0204", "#ffd0b0", steps=5, hue_shift=0.0),
        "venom": ramp("#1a3a08", "#c8ff6a", steps=5, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.22}
LEGS = (("front", -3.6, 42), ("mid_front", -1.3, 16), ("mid_back", 1.0, -14), ("back", 3.2, -40))


def build() -> Model:
    m = Model("spider_knight", 128, 128)
    m.tex_res = 2
    m.world_faces = True

    # der Vorderleib der Spinne
    m.bone("body", pivot=(0, 15.2, 0))
    m.cube("body", (-4.0, -2.6, -4.8), (8.0, 5.2, 8.8), "chitin", tag="thorax")
    m.cube("body", (-3.2, -3.4, -3.6), (6.4, 0.8, 6.6), "chitin", tag="plate")
    for side, sx in (("right", -1), ("left", 1)):
        fang = f"{side}_fang"
        m.bone(fang, "body", pivot=(1.4 * sx, 1.4, -4.6), rotation=(-20, 0, 6 * sx))
        m.cube(fang, (-0.6, 0, -0.6), (1.2, 2.6, 1.2), "fang")
    # der Hinterleib mit der Sanduhr
    m.bone("abdomen", "body", pivot=(0, -1.0, 3.8), rotation=(-12, 0, 0))
    m.cube("abdomen", (-5.8, -4.9, 0.4), (11.6, 9.2, 12.2), "abdomen", tag="abdomen")
    m.cube("abdomen", (-4.8, -6.2, 1.4), (9.6, 1.4, 9.6), "abdomen", tag="abdomen")
    m.cube("abdomen", (-4.8, -3.6, 12.4), (9.6, 6.4, 1.4), "abdomen", tag="abdomen")
    m.cube("abdomen", (-1.0, -0.4, 13.6), (2.0, 1.6, 0.8), "fang", tag="spinneret")
    # acht gepanzerte Beine
    for side, sx in (("right", -1), ("left", 1)):
        for name, z, spread in LEGS:
            leg = f"{side}_{name}_leg"
            m.bone(leg, "body", pivot=(3.7 * sx, 0.6, z), rotation=(0, spread * sx, -40 * sx))
            m.cube(leg, (0 if sx > 0 else -10.0, -0.75, -0.75), (10.0, 1.5, 1.5), "leg", tag="upper")
            low = f"{side}_{name}_shin"
            m.bone(low, leg, pivot=(10.0 * sx, 0, 0), rotation=(0, 0, 112 * sx))
            m.cube(low, (0 if sx > 0 else -13.0, -0.6, -0.6), (13.0, 1.2, 1.2), "leg", tag="lower")
    # der Oberkörper des Ritters
    m.bone("torso", "body", pivot=(0, -2.6, -2.8), rotation=(-6, 0, 0))
    m.cube("torso", (-2.8, -1.6, -2.2), (5.6, 2.2, 4.4), "chitin", tag="waist")
    m.cube("torso", (-3.4, -8.0, -2.0), (6.8, 6.6, 4.0), "armor", tag="chest")
    m.cube("torso", (-3.0, -7.6, -2.5), (6.0, 4.4, 0.6), "armor", tag="breast")
    m.bone("head", "torso", pivot=(0, -8.0, 0))
    m.cube("head", (-2.4, -5.0, -2.5), (4.8, 5.0, 5.0), "helm")
    m.cube("head", (-0.5, -6.2, -2.6), (1.0, 1.4, 5.0), "helm", tag="crest")
    for side, sx in (("right", -1), ("left", 1)):
        horn = f"{side}_horn"
        m.bone(horn, "head", pivot=(1.9 * sx, -4.4, 0.2), rotation=(24, 0, 34 * sx))
        m.cube(horn, (-0.45, -3.4, -0.45), (0.9, 3.4, 0.9), "chitin", tag="spike")
        m.cube(horn, (-0.3, -4.6, -0.3 + 0.6), (0.6, 1.4, 0.6), "chitin", tag="spike")
    # die Arme: Schulterstücke, die Lanze rechts, der Schild links
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "torso", pivot=(4.4 * sx, -7.0, 0), rotation=(-10, 0, 0))
        m.cube(arm, (-1.2, -0.6, -1.2), (2.4, 7.4, 2.4), "armor", tag="arm")
        m.cube(arm, (-1.9, -1.4, -1.6), (3.8, 2.4, 3.2), "armor", tag="pauldron")
        m.cube(arm, (-1.0, 6.6, -1.0), (2.0, 1.6, 2.0), "leather", tag="hand")
    # (die Lanze nach vorn und etwas aufwärts, wie eingelegt)
    m.bone("lance", "right_arm", pivot=(0, 7.2, -0.2), rotation=(70, 0, 0))
    m.cube("lance", (-0.45, -16.0, -0.45), (0.9, 24.0, 0.9), "lance", tag="shaft")
    m.cube("lance", (-0.9, -19.6, -0.9), (1.8, 3.6, 1.8), "lance", tag="tip")
    m.cube("lance", (-1.6, -17.4, -0.3), (3.2, 0.8, 0.6), "lance", tag="barb")
    m.cube("lance", (-1.1, -3.0, -1.1), (2.2, 1.2, 2.2), "lance", tag="guard")
    m.bone("shield", "left_arm", pivot=(1.4, 3.6, 0))
    m.cube("shield", (0, -4.2, -4.0), (1.0, 8.4, 8.0), "shield", tag="face")
    m.cube("shield", (-0.3, -4.8, -4.6), (1.0, 0.6, 9.2), "shield", tag="rim")
    m.cube("shield", (-0.3, 4.2, -4.6), (1.0, 0.6, 9.2), "shield", tag="rim")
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


def _sheen(ctx: Ctx) -> float:
    """Ein Glanzlicht, das schräg über das Chitin läuft."""
    x, y, z = ctx.world
    return max(0.0, 1.0 - abs(((x * 0.5 + z * 0.4 - y * 0.2) % 7.0) - 3.5) / 1.1)


def _chitin(ctx: Ctx):
    """Chitin: tiefschwarz mit violetten Glanzlichtern; die Dornen am Helm mit roter Spitze."""
    face = ctx.face
    if ctx.cube.tag == "spike":
        r = rel_y(ctx)
        return pick(ctx.pal["red"], 0.75) if r < 0.25 else pick(ctx.pal["chitin"], 0.35 + _LIT[face])
    if face == "bottom":
        return pick(ctx.pal["chitin"], 0.1)
    v = 0.3 - rel_y(ctx) * 0.18 + _LIT[face] + _n(ctx, 0.6, 501) * 0.08 + 0.45 * _sheen(ctx) * (1.0 if face == "top" else 0.6)
    return pick(ctx.pal["chitin"], min(0.98, v))


def _abdomen(ctx: Ctx):
    """Hinterleib: Chitin wie der Leib, oben die rote Sanduhr, an den Seiten rote Tupfen."""
    face = ctx.face
    if face == "bottom":
        return pick(ctx.pal["chitin"], 0.12)
    x, y, z = ctx.world
    if face in ("top", "back") and ctx.cube.tag == "abdomen":
        # die Sanduhr: zwei Dreiecke, Spitze an Spitze, längs auf dem Rücken
        zc = z - 9.6
        wdt = 0.6 + abs(zc) * 0.62
        if abs(zc) < 3.6 and abs(x) < wdt:
            return pick(ctx.pal["red"], 0.78 - abs(x) / wdt * 0.25 + _n(ctx, 1.0, 502) * 0.08)
    if face in ("west", "east") and hash01(ctx.u // 3, ctx.v // 3, "dot") > 0.86:
        return pick(ctx.pal["red"], 0.5)
    return _chitin(ctx)


def _armor(ctx: Ctx):
    """Plattenpanzer aus Chitin mit roten Säumen; die Brustplatte trägt eine geschwungene rote Linie."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    tag = ctx.cube.tag
    edge = s == 0 or s == w - 1 or t == 0 or t == h - 1
    if edge and face in ("front", "back", "west", "east") and tag in ("breast", "pauldron", "chest"):
        return pick(ctx.pal["red"], 0.55 + _LIT[face])
    if tag == "breast" and face == "front":
        # ein Bogen wie das Rückgrat eines Spinnenbeins
        cx = (w - 1) / 2
        if abs(abs(s - cx) - (t * 0.35 + 0.6)) < 0.5 and t < h - 1:
            return pick(ctx.pal["red"], 0.65)
    if tag == "pauldron" and face == "top" and ctx.s % 3 == 1:
        return pick(ctx.pal["chitin"], 0.2)
    return _chitin(ctx)


def _helm(ctx: Ctx):
    """Helm: geschlossen; im Visier sechs rot glühende Augen in zwei Reihen, der Kamm mit rotem Saum."""
    face, s, t, w = ctx.face, ctx.s, ctx.t, ctx.w
    if ctx.cube.tag == "crest":
        return pick(ctx.pal["red"], 0.5 + _LIT[face]) if face == "top" else _chitin(ctx)
    if face == "front":
        cx = (w - 1) / 2
        eyes = ((cx - 1.2, 3.6, 0.8), (cx + 1.2, 3.6, 0.8), (cx - 3.1, 3.2, 0.55), (cx + 3.1, 3.2, 0.55),
                (cx - 2.2, 5.0, 0.5), (cx + 2.2, 5.0, 0.5))
        for ex, ey, rr in eyes:
            d = ((s - ex) ** 2 + (t - ey) ** 2) ** 0.5
            if d <= rr + 0.15:
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 - d * 0.3))
        if 2.4 <= t <= 6.2:
            return pick(ctx.pal["chitin"], 0.05)                                  # der Schlitz des Visiers
        if t >= 7 and abs(s - cx) < 0.6:
            return pick(ctx.pal["red"], 0.45)                                     # ein roter Grat über das Kinn
    return _chitin(ctx)


def _fang(ctx: Ctx):
    if ctx.cube.tag == "spinneret":
        return pick(ctx.pal["chitin"], 0.45 + _LIT[ctx.face])
    r = rel_y(ctx)
    if r > 0.7:
        return pick(ctx.pal["venom"], 0.7)                                         # ein Tropfen Gift an der Spitze
    return pick(ctx.pal["chitin"], 0.35 + r * 0.2 + _LIT[ctx.face])


def _leg(ctx: Ctx):
    """Beine: gepanzerte Glieder mit roten Gelenkplatten und schwarzen Stacheln, die Spitzen wie Dolche."""
    lx = abs(ctx.local[0])
    tag = ctx.cube.tag
    size = ctx.cube.size[0]
    if lx < 0.9 or (tag == "upper" and lx > size - 0.8):
        return pick(ctx.pal["red"], 0.4 + _LIT[ctx.face])
    if tag == "lower" and lx > size - 2.2:
        return pick(ctx.pal["steel"], 0.55 + (lx - size + 2.2) * 0.12 + _LIT[ctx.face])
    if int(lx) % 3 == 0 and ctx.face in ("top", "front"):
        return pick(ctx.pal["chitin"], 0.55 + _LIT[ctx.face])                    # Plattenkante
    return _chitin(ctx)


def _leather(ctx: Ctx):
    return pick(ctx.pal["leather"], 0.45 + _LIT[ctx.face] + _n(ctx, 1.0, 503) * 0.1)


def _lance(ctx: Ctx):
    """Lanze: Schaft aus dunklem Holz mit Ringen, die Spitze aus Stahl mit Widerhaken, in der Rinne Gift."""
    tag = ctx.cube.tag
    face = ctx.face
    if tag in ("tip", "barb"):
        if tag == "tip" and face in ("front", "back") and abs(ctx.s - (ctx.w - 1) / 2) < 0.6:
            return _glow(ctx, pick(ctx.pal["venom"], 0.8), 0.6)
        return pick(ctx.pal["steel"], 0.72 + _LIT[face])
    if tag == "guard":
        return pick(ctx.pal["red"], 0.45 + _LIT[face])
    v = 0.4 + _LIT[face] + _n(ctx, 1.2, 504) * 0.08
    if ctx.t % 6 == 0:
        return pick(ctx.pal["steel"], 0.45)
    return pick(ctx.pal["leather"], v)


def _shield(ctx: Ctx):
    """Schild: schwarzes Chitin mit rotem Rand, vorn die rote Sanduhr."""
    face = ctx.face
    if ctx.cube.tag == "rim":
        return pick(ctx.pal["red"], 0.5 + _LIT[face])
    if face == "east":
        w, h = ctx.w, ctx.h
        cx, cy = (w - 1) / 2, (h - 1) / 2
        dx, dy = abs(ctx.s - cx), ctx.t - cy
        if dx < 0.5 + abs(dy) * 0.55 and abs(dy) < h * 0.36:
            return pick(ctx.pal["red"], 0.75 - abs(dy) * 0.02)
        if ctx.s == 0 or ctx.s == w - 1:
            return pick(ctx.pal["red"], 0.45)
    return _chitin(ctx)


def materials(variant: str) -> dict:
    return {"chitin": _chitin, "abdomen": _abdomen, "armor": _armor, "helm": _helm, "fang": _fang, "leg": _leg, "leather": _leather,
            "lance": _lance, "shield": _shield}
