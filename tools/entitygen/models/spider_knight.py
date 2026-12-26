"""
Spinnenritter (3.3.4, Wächter im Spinnennest; seit 1.0 Beta 2 auf dem naturgetreuen Skelett, siehe spider_rig.py): halb
Ritter, halb Spinne. Unten der Leib einer großen schwarzen Spinne – Kopfbrust und Hinterleib an einem Stiel, glänzendes Chitin
mit feinen violetten Lichtern, acht lange, gepanzerte Beine aus Schenkel, Schiene und Fuß mit roten Gelenkplatten, ein
mächtiger Hinterleib mit Plattenfugen und der roten Sanduhr; vorn noch die Kieferklauen mit einem Tropfen Gift. Wo bei der
Spinne der Kopf säße, erhebt sich der Oberkörper eines Kriegers in Platten aus Chitin: Brustpanzer mit rotem Saum,
Schulterstücke, der Helm geschlossen, im Visier sechs rot glühende Augen, auf dem Kamm zwei gebogene Dornen. In der Rechten
eine lange Lanze mit Widerhaken, am linken Arm ein Schild mit der roten Sanduhr.

Knochen wie beim Skelett ohne Kopfteil (Java: SpiderRig, animiert von SpiderKnightModel), dazu am Leib torso mit helm
(<seite>_horn), right_arm mit lance, left_arm mit shield.
"""
from __future__ import annotations

from ..paint import Ctx, mix, noise3, pick, ramp, rel_y
from . import rig_paint, spider_rig
from .spider_rig import Leg, Rig

PALETTES = {
    "spider_knight": {
        "chitin": ramp("#050407", "#3a3446", steps=6, hue_shift=0.0) + ramp("#4c4060", "#9a8ab8", steps=3, hue_shift=0.0),
        "light": ramp("#5a5068", "#b4a8c8", steps=4, hue_shift=0.0),
        "dark": ramp("#020203", "#16121c", steps=5, hue_shift=0.0),
        "joint": ramp("#2a0204", "#b02a20", steps=5, hue_shift=0.0),
        "belly": ramp("#040306", "#201a28", steps=5, hue_shift=0.0),
        "red": ramp("#3a0204", "#ff3a2a", steps=6, hue_shift=0.0),
        "violet": ramp("#3a1a5a", "#c8a0ff", steps=5, hue_shift=0.0),
        "steel": ramp("#141218", "#a8a2b4", steps=6, hue_shift=0.0),
        "leather": ramp("#120a08", "#5a3a28", steps=5, hue_shift=0.0),
        "eye": ramp("#5a0204", "#ffd0b0", steps=5, hue_shift=0.0),
        "shine": ramp("#5a0204", "#ffd0b0", steps=5, hue_shift=0.0),
        "venom": ramp("#1a3a08", "#c8ff6a", steps=5, hue_shift=0.0),
        "fang": ramp("#0a080c", "#4a4252", steps=5, hue_shift=0.0),
    },
}

_THICK = (1.75, 1.55, 1.2)
RIG = Rig(hair=0.0, head=False, fang=1.1, abdomen_scale=(1.25, 1.25, 1.15), legs=[
    Leg((-2.6, 17.3, -4.3), 58, 7.6, 7.4, 8.6, 50, 66, _THICK),
    Leg((-3.0, 17.4, -2.6), 22, 7.0, 6.8, 7.4, 52, 68, _THICK),
    Leg((-3.0, 17.4, -0.9), -16, 6.6, 6.4, 7.0, 54, 70, _THICK),
    Leg((-2.6, 17.3, 0.6), -52, 8.0, 7.8, 9.4, 48, 64, _THICK),
])
_CENTRE, _RADII = spider_rig.abdomen_frame(RIG)
STYLE = rig_paint.Style(base=0.3, gloss=0.22, abdomen="knight", plates=True, venom=True, eyes_glow="none",
                        centre=_CENTRE, radii=_RADII)
_LIT = rig_paint.LIT


def build():
    m = spider_rig.build(RIG, "spider_knight", 256, 256)
    bp = spider_rig.BODY_PIVOT
    # der Oberkörper des Ritters, vorn auf der Kopfbrust
    m.bone("torso", "body", pivot=(0.0 - bp[0], 15.2 - bp[1], -4.4 - bp[2]), rotation=(-6, 0, 0))
    m.cube("torso", (-2.8, -1.6, -2.2), (5.6, 2.2, 4.4), "chitin", tag="waist")
    m.cube("torso", (-3.4, -8.0, -2.0), (6.8, 6.6, 4.0), "armor", tag="chest")
    m.cube("torso", (-3.0, -7.6, -2.5), (6.0, 4.4, 0.6), "armor", tag="breast")
    m.bone("helm", "torso", pivot=(0, -8.0, 0))
    m.cube("helm", (-2.4, -5.0, -2.5), (4.8, 5.0, 5.0), "helm")
    m.cube("helm", (-0.5, -6.2, -2.6), (1.0, 1.4, 5.0), "helm", tag="crest")
    for side, sx in (("right", -1), ("left", 1)):
        horn = f"{side}_horn"
        m.bone(horn, "helm", pivot=(1.9 * sx, -4.4, 0.2), rotation=(24, 0, 34 * sx))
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
# Bemalung des Ritters (die Spinne malt rig_paint)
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


def _face_uv(ctx: Ctx) -> tuple[float, float]:
    """Lage auf einer Fläche in Blockpixeln: quer von der Mitte, hoch von der Oberkante."""
    res = ctx.w / max(0.01, ctx.cube.size[0]) if ctx.face in ("front", "back") else ctx.w / max(0.01, ctx.cube.size[2])
    return (ctx.s + 0.5) / res - ctx.w / res / 2.0, (ctx.t + 0.5) / res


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


def _armor(ctx: Ctx):
    """Plattenpanzer aus Chitin mit roten Säumen; die Brustplatte trägt eine geschwungene rote Linie."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    tag = ctx.cube.tag
    edge = s == 0 or s == w - 1 or t == 0 or t == h - 1
    if edge and face in ("front", "back", "west", "east") and tag in ("breast", "pauldron", "chest"):
        return pick(ctx.pal["red"], 0.55 + _LIT[face])
    if tag == "breast" and face == "front":
        # ein Bogen wie das Rückgrat eines Spinnenbeins
        u, v = _face_uv(ctx)
        if abs(abs(u) - (v * 0.35 + 0.3)) < 0.22 and t < h - 1:
            return pick(ctx.pal["red"], 0.65)
    if tag == "pauldron" and face == "top" and ctx.s % 6 == 2:
        return pick(ctx.pal["chitin"], 0.2)
    return _chitin(ctx)


def _helm(ctx: Ctx):
    """Helm: geschlossen; im Visier sechs rot glühende Augen in zwei Reihen, der Kamm mit rotem Saum."""
    face = ctx.face
    if ctx.cube.tag == "crest":
        return pick(ctx.pal["red"], 0.5 + _LIT[face]) if face == "top" else _chitin(ctx)
    if face == "front":
        u, v = _face_uv(ctx)
        for ex, ey, rr in ((-0.6, 2.05, 0.42), (0.6, 2.05, 0.42), (-1.55, 1.85, 0.3), (1.55, 1.85, 0.3),
                           (-1.1, 2.75, 0.28), (1.1, 2.75, 0.28)):
            d = ((u - ex) ** 2 + (v - ey) ** 2) ** 0.5
            if d <= rr:
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 - d / rr * 0.4))
        if 1.45 <= v <= 3.35:
            return pick(ctx.pal["chitin"], 0.05)                                  # der Schlitz des Visiers
        if v >= 3.75 and abs(u) < 0.3:
            return pick(ctx.pal["red"], 0.45)                                     # ein roter Grat über das Kinn
    return _chitin(ctx)


def _leather(ctx: Ctx):
    return pick(ctx.pal["leather"], 0.45 + _LIT[ctx.face] + _n(ctx, 1.0, 503) * 0.1)


def _lance(ctx: Ctx):
    """Lanze: Schaft aus dunklem Holz mit Ringen, die Spitze aus Stahl mit Widerhaken, in der Rinne Gift."""
    tag = ctx.cube.tag
    face = ctx.face
    if tag in ("tip", "barb"):
        if tag == "tip" and face in ("front", "back") and abs(ctx.s - (ctx.w - 1) / 2) < 1.2:
            return _glow(ctx, pick(ctx.pal["venom"], 0.8), 0.6)
        return pick(ctx.pal["steel"], 0.72 + _LIT[face])
    if tag == "guard":
        return pick(ctx.pal["red"], 0.45 + _LIT[face])
    v = 0.4 + _LIT[face] + _n(ctx, 1.2, 504) * 0.08
    if ctx.t % 12 == 0:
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
        if dx < 1.0 + abs(dy) * 0.55 and abs(dy) < h * 0.36:
            return pick(ctx.pal["red"], 0.75 - abs(dy) / h * 0.3)
        if ctx.s <= 1 or ctx.s >= w - 2:
            return pick(ctx.pal["red"], 0.45)
    return _chitin(ctx)


def materials(variant: str) -> dict:
    mats = rig_paint.materials(STYLE)
    mats.update({"chitin": _chitin, "armor": _armor, "helm": _helm, "leather": _leather, "lance": _lance, "shield": _shield})
    return mats
