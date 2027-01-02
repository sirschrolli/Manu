"""
Polyphem, der Zyklop (3.5.1, Zyklopeninsel): ein Riese von gut dreieinhalb Blöcken, breit und vorgebeugt, mit sonnengegerbter
Haut, Bauch und Armen wie Eichenstämme. Mitten in der Stirn sitzt sein eines, großes Auge – bernsteingelb, mit schwarzer Pupille
und einem schweren, zusammengewachsenen Brauenwulst darüber; ein Lid kann es schließen (im Schlaf und wenn er geblendet ist). Darunter
eine breite Nase, ein Unterbiss mit zwei Hauern und ein wilder, schwarzer Bart; der Schädel vorn kahl, hinten eine zottige Mähne.
Um die Hüften ein Schurz aus Schaffell an einem Ledergurt, über der linken Schulter ein Fell, quer über die Brust ein Lederriemen,
am rechten Oberarm ein Bronzering, Lederbinden um die Handgelenke. In der Rechten hält er seine Keule (das schwere Ende am Boden): einen knorrigen
Stamm aus Olivenholz mit Aststümpfen, das dicke Ende mit Riemen umwickelt.

Knochen: hips → body → head (→ jaw, eyelid), body → <seite>_arm → <seite>_forearm (right_forearm → club); <seite>_leg → <seite>_shin.
Rechts ist -x, vorn ist -z, der Boden bei y = 24. Die Knochen werden in CyclopsModel (Java) animiert.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "cyclops": {
        "skin": ramp("#3a1a0a", "#f2b884", steps=9, hue_shift=0.03),
        "lip": ramp("#2a0a08", "#c46a58", steps=6, hue_shift=0.0),
        "mouth": ramp("#140404", "#7a2a22", steps=5, hue_shift=0.0),
        "hair": ramp("#0b0806", "#6a5038", steps=7, hue_shift=0.0),
        "fleece": ramp("#4e4536", "#fbf6ea", steps=8, hue_shift=0.0),
        "leather": ramp("#160c06", "#86603c", steps=7, hue_shift=0.0),
        "bronze": ramp("#2e1a0a", "#f6d08a", steps=7, hue_shift=0.0),
        "wood": ramp("#1a1008", "#94744e", steps=7, hue_shift=0.0),
        "sclera": ramp("#6e5e4e", "#fffcf2", steps=6, hue_shift=0.0),
        "iris": ramp("#3a1600", "#ffe890", steps=7, hue_shift=0.0),
        "tooth": ramp("#6e5c40", "#fff6dc", steps=6, hue_shift=0.0),
        "nail": ramp("#5a4030", "#f0d6bc", steps=5, hue_shift=0.0),
        "scar": ramp("#6a3428", "#f4b8a4", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("cyclops", 256, 128)
    m.tex_res = 2

    # ------------------------------------------------------------------ Becken: Schurz aus Schaffell an einem Ledergurt
    m.bone("hips", pivot=(0, 2, 1))
    m.cube("hips", (-8.0, -5.0, -5.0), (16, 7.5, 10), "skin", tag="pelvis")
    m.cube("hips", (-8.6, -2.6, -5.6), (17.2, 9.6, 11.2), "fleece", tag="skirt")
    m.cube("hips", (-8.5, -5.5, -5.5), (17, 2.8, 11), "leather", tag="belt")
    m.cube("hips", (-1.8, -5.9, -5.9), (3.6, 3.4, 0.6), "bronze", tag="buckle")

    # ------------------------------------------------------------------ Rumpf: breit, vorgebeugt, mit Bauch und Nacken
    m.bone("body", "hips", pivot=(0, -4, 0), rotation=(12, 0, 0))
    m.cube("body", (-10.0, -20.0, -6.0), (20, 20.5, 12), "torso")
    m.cube("body", (-8.6, -19.2, -7.0), (17.2, 8.4, 1.2), "torso", tag="pecs")
    m.cube("body", (-7.5, -10.5, -8.2), (15, 10, 2.4), "belly")
    m.cube("body", (-7.0, -23.0, -4.0), (14, 3.5, 9), "skin", tag="traps")

    # ------------------------------------------------------------------ Kopf: das eine Auge, Brauenwulst, Nase, Hauer, Bart, Mähne
    m.bone("head", "body", pivot=(0, -21.0, -3.5), rotation=(-14, 0, 0))
    m.cube("head", (-7.0, -13.5, -6.0), (14, 14, 12), "face")
    m.cube("head", (-3.75, -11.0, -6.5), (7.5, 5.0, 0.6), "eye")
    m.cube("head", (-5.8, -12.9, -7.7), (11.6, 2.3, 1.9), "brow")
    m.cube("head", (-1.7, -5.7, -8.3), (3.4, 3.6, 2.5), "nose")
    m.cube("head", (-8.1, -8.8, -1.6), (1.2, 4.0, 2.8), "ear")
    m.cube("head", (6.9, -8.8, -1.6), (1.2, 4.0, 2.8), "ear")
    m.cube("head", (-7.4, -12.2, 0.4), (14.8, 11.2, 6.2), "hair", tag="mane")
    m.cube("head", (-6.4, -14.8, 0.0), (12.8, 1.6, 6.8), "hair", tag="crown")
    m.cube("head", (-7.5, -7.0, -5.6), (1.6, 7.2, 6.2), "hair", tag="whisker")
    m.cube("head", (5.9, -7.0, -5.6), (1.6, 7.2, 6.2), "hair", tag="whisker")
    m.bone("eyelid", "head", pivot=(0, -11.1, -6.55))
    m.cube("eyelid", (-3.95, 0.0, -0.35), (7.9, 5.2, 0.6), "lid")
    m.bone("jaw", "head", pivot=(0, -1.0, -1.5), rotation=(3, 0, 0))
    m.cube("jaw", (-5.4, 0.0, -4.4), (10.8, 3, 8.6), "jaw")
    m.cube("jaw", (-4.2, -1.8, -4.7), (1.4, 2.0, 1.0), "tooth")
    m.cube("jaw", (2.8, -1.8, -4.7), (1.4, 2.0, 1.0), "tooth")
    m.cube("jaw", (-6.0, 1.5, -5.0), (12.0, 7.5, 6.6), "beard")

    # ------------------------------------------------------------------ Arme: links das Fell auf der Schulter, rechts ein Bronzering
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        fore = f"{side}_forearm"
        if sx < 0:
            m.bone(arm, "body", pivot=(-11.5, -17.5, -0.5), rotation=(-10, 0, 8))
            m.bone(fore, arm, pivot=(0, 10.0, 0), rotation=(-30, 0, 0))
        else:
            m.bone(arm, "body", pivot=(11.5, -17.5, -0.5), rotation=(-8, 0, -8))
            m.bone(fore, arm, pivot=(0, 10.0, 0), rotation=(-18, 0, 0))
        m.cube(arm, (-4.0, -2.5, -4.0), (8, 13, 8), "arm")
        if sx > 0:
            m.cube(arm, (-4.8, -4.4, -4.8), (9.6, 7.4, 9.6), "fleece", tag="pelt")
        else:
            m.cube(arm, (-4.3, 3.6, -4.3), (8.6, 2.2, 8.6), "bronze", tag="ring")
        m.cube(fore, (-3.6, -0.5, -3.6), (7.2, 10.5, 7.2), "arm", tag="fore")
        m.cube(fore, (-3.9, 2.8, -3.9), (7.8, 4.6, 7.8), "leather", tag="wrap")
        m.cube(fore, (-4.0, 9.5, -4.2), (8, 6.5, 8.2), "hand")

    # ------------------------------------------------------------------ die Keule (in der Rechten, das schwere Ende am Boden)
    m.bone("club", "right_forearm", pivot=(0, 12.6, -0.3), rotation=(-25, 0, 0))
    m.cube("club", (-1.7, -3.0, -1.7), (3.4, 10.0, 3.4), "wood", tag="grip")
    m.cube("club", (-2.4, 7.0, -2.4), (4.8, 9.0, 4.8), "wood", tag="shaft")
    m.cube("club", (-3.3, 16.0, -3.3), (6.6, 12.0, 6.6), "wood", tag="head")
    m.cube("club", (-3.6, 17.5, -3.6), (7.2, 2.0, 7.2), "leather", tag="band")
    m.cube("club", (2.6, 20.5, -1.2), (2.0, 2.4, 2.2), "wood", tag="knot")
    m.cube("club", (-4.6, 23.0, 0.2), (1.8, 2.2, 2.0), "wood", tag="knot")
    m.cube("club", (-0.8, 25.0, 2.7), (2.2, 2.0, 1.8), "wood", tag="knot")
    m.cube("club", (0.6, 11.0, -3.6), (1.8, 1.8, 1.6), "wood", tag="knot")
    m.cube("club", (-2.6, 28.0, -2.6), (5.2, 1.6, 5.2), "wood", tag="end")

    # ------------------------------------------------------------------ Beine: stämmig, nackte Füße mit Zehen
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        shin = f"{side}_shin"
        m.bone(leg, pivot=(5.0 * sx, 3.0, 1.0))
        m.cube(leg, (-4.0, -1.5, -4.0), (8, 12, 8), "leg")
        m.bone(shin, leg, pivot=(0, 10.5, 0))
        m.cube(shin, (-3.5, 0.0, -3.5), (7, 8.5, 7), "leg", tag="shin")
        m.cube(shin, (-4.0, 8.0, -6.5), (8, 2.5, 9.5), "foot")
        for k, dx in enumerate((-3.6, -1.7, 0.2, 2.0)):
            m.cube(shin, (dx, 8.9, -8.2), (1.7 if k else 1.9, 1.6, 1.8), "toe")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _skin_v(ctx: Ctx, base: float = 0.6) -> float:
    """Sonnengegerbte Haut: weiche Flecken, ein Hauch Poren, zu den Kanten hin dunkler (wirkt rund)."""
    v = base + _LIT[ctx.face] + _n(ctx, 0.35, 3) * 0.1 + _n(ctx, 1.6, 4) * 0.05 + (hash01(ctx.u, ctx.v, 5) - 0.5) * 0.035
    if ctx.face not in ("top", "bottom"):
        edge = min(ctx.s, ctx.w - 1 - ctx.s)
        if edge == 0:
            v -= 0.07
        elif edge == 1:
            v -= 0.03
    return v


def _hairy(ctx: Ctx, v: float, density: float) -> tuple:
    """Haut mit Körperhaaren (vereinzelt, kurze senkrechte Striche, kaum dunkler als die Haut)."""
    if density > 0 and ctx.face not in ("bottom",):
        col = ctx.u
        if hash01(col // 1, ctx.v // 2, 9) < density and hash01(col, 10) < 0.6:
            return mix(pick(ctx.pal["skin"], v), pick(ctx.pal["hair"], 0.3), 0.45)
    return pick(ctx.pal["skin"], v)


def _skin(ctx: Ctx):
    return pick(ctx.pal["skin"], _skin_v(ctx))


def _scar(ctx: Ctx, lx: float, ly: float, x0: float, y0: float, x1: float, y1: float) -> bool:
    """Liegt (lx, ly) auf der Narbe von (x0, y0) nach (x1, y1)?"""
    dx, dy = x1 - x0, y1 - y0
    length2 = dx * dx + dy * dy
    k = max(0.0, min(1.0, ((lx - x0) * dx + (ly - y0) * dy) / length2))
    px, py = x0 + k * dx - lx, y0 + k * dy - ly
    return px * px + py * py < 0.12


def _torso(ctx: Ctx):
    """Brust und Rücken: zwei Brustmuskeln, der Lederriemen quer darüber, eine alte Narbe, Haare auf der Brust."""
    lx, ly, lz = ctx.local
    v = _skin_v(ctx, 0.6)
    if ctx.face in ("front", "back"):
        # der Riemen von der linken Schulter (+x oben) zur rechten Hüfte (-x unten), vorn wie hinten
        band = (lx - 10.0) * -1.0 - (ly + 20.0) * 1.05
        k = abs(band + 1.0)
        if k < 1.8:
            lv = 0.5 + (0.12 if k < 0.5 else 0.0) - (0.18 if k > 1.35 else 0.0) + (hash01(ctx.u, ctx.v, 13) - 0.5) * 0.06
            if int(band * 2.0 + ly * 0.0) % 7 == 0 and k < 0.9:
                lv -= 0.2                                                     # Naht
            return pick(ctx.pal["leather"], lv)
    if ctx.face == "front":
        ax = abs(lx)
        if -19.0 < ly < -11.0:
            if ax < 0.6:
                v -= 0.16                                                     # die Rinne zwischen den Brustmuskeln
            elif ax < 8.5:
                v += 0.1 * math.cos((ax - 4.5) / 4.0 * 1.4) - 0.05 * (ly + 15.0) / 4.0   # die Wölbung
            if -12.2 < ly < -11.0 and ax < 8.0:
                v -= 0.15                                                     # Unterkante der Brust
            if ax < 3.5 and hash01(ctx.u // 1, ctx.v // 2, 15) < 0.22:
                return pick(ctx.pal["hair"], 0.3)                             # Brusthaar
        if _scar(ctx, lx, ly, -7.5, -17.5, -3.0, -13.5):
            return pick(ctx.pal["scar"], 0.65)
        if -11.0 <= ly < -9.0 and ax < 7.0:
            v -= 0.05
    elif ctx.face == "back":
        if abs(lx) < 0.7 and ly > -18:
            v -= 0.1                                                          # Wirbelsäule
        if -20 < ly < -12 and 2.5 < abs(lx) < 8.5:
            v += 0.04 * math.cos((abs(lx) - 5.5) / 3.0 * 1.2)                 # Schulterblätter
    return pick(ctx.pal["skin"], v)


def _belly(ctx: Ctx):
    """Der Bauch: rund gewölbt (Mitte heller), der Nabel, eine Haarlinie nach unten."""
    lx, ly, lz = ctx.local
    v = _skin_v(ctx, 0.6)
    if ctx.face == "front":
        rx = lx / 7.5
        ry = (ly + 5.5) / 5.0
        v += 0.08 * (1.0 - min(1.0, rx * rx + ry * ry))
        if abs(lx) < 0.6 and -4.0 < ly < -2.8:
            return pick(ctx.pal["skin"], 0.22)                                # der Nabel
        if abs(lx) < 0.8 and ly > -2.5 and hash01(ctx.u, ctx.v // 2, 17) < 0.5:
            return pick(ctx.pal["hair"], 0.3)
    if ctx.face == "bottom":
        v -= 0.08
    return pick(ctx.pal["skin"], v)


def _arm(ctx: Ctx):
    """Arme wie Stämme: Muskeln vorn heller, behaarte Unterarme, rechts eine Narbe."""
    lx, ly, lz = ctx.local
    v = _skin_v(ctx, 0.6)
    fore = ctx.cube.tag == "fore"
    if ctx.face not in ("top", "bottom"):
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        v += 0.05 * math.cos((rs - 0.5) * 2.6)                                # rund
        if not fore:
            v += 0.04 * math.exp(-((rel_y(ctx) - 0.45) ** 2) / 0.04)          # der Bizeps
    if not fore and ctx.cube.bone.name == "right_arm" and ctx.face == "west" and _scar(ctx, lz, ly, -2.5, 0.0, 2.0, 5.5):
        return pick(ctx.pal["scar"], 0.6)
    return _hairy(ctx, v, 0.07 if fore else 0.0)


def _leg(ctx: Ctx):
    v = _skin_v(ctx, 0.56)
    if ctx.face not in ("top", "bottom"):
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        v += 0.05 * math.cos((rs - 0.5) * 2.6)
        if ctx.cube.tag == "shin" and rel_y(ctx) < 0.15:
            v -= 0.04                                                         # das Knie
    if ctx.cube.tag == "shin" and rel_y(ctx) > 0.75:
        v -= 0.05 * (rel_y(ctx) - 0.75) * 4.0                                 # staubige Knöchel
    return _hairy(ctx, v, 0.05 if ctx.cube.tag == "shin" else 0.0)


def _hand(ctx: Ctx):
    """Die Faust: Fingerglieder vorn und unten, Knöchel, der Daumen seitlich, Nägel."""
    v = _skin_v(ctx, 0.6)
    ry = rel_y(ctx)
    if ctx.face == "front":
        if ry > 0.45:
            seg = int((ctx.s + 0.5) / max(ctx.w, 1) * 4.0)
            edge = (ctx.s + 0.5) / max(ctx.w, 1) * 4.0 - seg
            if edge < 0.16:
                return pick(ctx.pal["skin"], 0.28)                            # zwischen den Fingern
            if ry > 0.9:
                return pick(ctx.pal["nail"], 0.6)
            return pick(ctx.pal["skin"], v - 0.02 + (0.05 if 0.6 < ry < 0.7 else 0.0))
        if 0.36 < ry < 0.45:
            return pick(ctx.pal["skin"], v + 0.08)                           # die Knöchel
    if ctx.face == "bottom":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        if int(rs * 4.0) != int(rs * 4.0 + 0.12):
            return pick(ctx.pal["skin"], 0.3)
        return pick(ctx.pal["skin"], 0.48)
    if ctx.face in ("west", "east"):
        thumb = (ctx.cube.bone.name.startswith("left") and ctx.face == "west") or (ctx.cube.bone.name.startswith("right") and ctx.face == "east")
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        if thumb and ry > 0.35 and rs > 0.55:
            return pick(ctx.pal["skin"], v + 0.05 if ry < 0.85 else 0.5)
    return _hairy(ctx, v, 0.05 if ctx.face in ("back", "top") else 0.0)


def _foot(ctx: Ctx):
    v = _skin_v(ctx, 0.56)
    if ctx.face == "bottom":
        return pick(ctx.pal["skin"], 0.34)
    if ctx.face == "top":
        return pick(ctx.pal["skin"], v + 0.03 - (0.06 if (ctx.t + 0.5) / max(ctx.h, 1) > 0.85 else 0.0))
    return pick(ctx.pal["skin"], v - rel_y(ctx) * 0.08)


def _toe(ctx: Ctx):
    if ctx.face == "front" and rel_y(ctx) < 0.6:
        return pick(ctx.pal["nail"], 0.55 + _LIT[ctx.face])
    if ctx.face == "bottom":
        return pick(ctx.pal["skin"], 0.34)
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.58))


def _face(ctx: Ctx):
    """
    Das Gesicht (vorn am Kopf): die Augenhöhle (ein dunkler Rand um das Auge), Krähenfüße, breite Wangen, die Oberlippe über dem
    Mund; der Schädel kahl und runzlig, wo die Mähne nicht hinreicht.
    """
    lx, ly, lz = ctx.local
    face = ctx.face
    v = _skin_v(ctx, 0.6)
    if face == "front":
        ax = abs(lx)
        # die Augenhöhle: ein dunkler Rand um das Auge (x ±3.75, y -11 .. -6)
        if ax < 4.6 and -11.6 < ly < -5.4 and not (ax < 3.75 and -11.0 < ly < -6.0):
            return pick(ctx.pal["skin"], 0.26 if ly > -6.0 or ax > 4.1 else 0.34)
        if 4.6 <= ax < 6.2 and -10.0 < ly < -6.6 and int(ly * 2) % 2 == 0 and hash01(ctx.u, 19) < 0.7:
            v -= 0.09                                                         # Krähenfüße
        if -5.4 < ly < -1.8 and 2.1 < ax < 6.6:
            v += 0.05 - (0.05 if ax > 5.6 else 0.0)                           # Wangen
        if 1.7 < ax < 3.6 and -3.2 < ly < -1.9:
            v -= 0.1                                                          # Nasenfalte
        if ly > -1.9 and ax < 5.0:
            if ly > -0.8:
                return pick(ctx.pal["mouth"], 0.18)                           # der Mund
            return pick(ctx.pal["lip"], 0.58 + (hash01(ctx.u, ctx.v, 21) - 0.5) * 0.06)
        if ly < -12.0:
            v -= 0.04 if int(lx * 1.5) % 3 == 0 else 0.0                      # Stirnfalten
        return pick(ctx.pal["skin"], v)
    if face == "top":
        if int(lx * 2 + lz) % 5 == 0:
            v -= 0.05                                                         # runzliger, kahler Schädel
        return pick(ctx.pal["skin"], v + 0.03)
    if face == "bottom":
        return pick(ctx.pal["skin"], 0.34)
    return pick(ctx.pal["skin"], v)


def _eye(ctx: Ctx):
    """Das Auge: weiß und ein wenig blutunterlaufen, die bernsteingelbe Iris (glüht schwach), die Pupille, ein Glanzlicht."""
    lx, ly, lz = ctx.local
    if ctx.face != "front":
        return pick(ctx.pal["sclera"], 0.4)
    cx, cy = 0.0, -8.5
    dx, dy = lx - cx, (ly - cy) * 1.05
    r = math.sqrt(dx * dx + dy * dy)
    edge_x = 3.75 - abs(lx)
    edge_y = min(ly + 11.0, -6.0 - ly)
    if edge_y < 0.3:
        return pick(ctx.pal["skin"], 0.18)                                     # Wimpernrand oben und unten
    if edge_x < 0.3 and edge_y < 1.2:
        return pick(ctx.pal["skin"], 0.24)                                     # die Augenwinkel
    if r < 1.0:
        if -1.0 < dx < -0.35 and -1.05 < dy < -0.4:
            col = pick(ctx.pal["sclera"], 1.0)                                 # das Glanzlicht
            ctx.glow = mix((0, 0, 0, 255), col, 0.55)
            return col
        return (14, 8, 6, 255)                                                 # die Pupille
    if r < 2.3:
        k = (r - 1.0) / 1.3
        col = pick(ctx.pal["iris"], 0.95 - k * 0.45 + (hash01(ctx.u, ctx.v, 23) - 0.5) * 0.12)
        if r > 2.05:
            col = pick(ctx.pal["iris"], 0.2)                                   # dunkler Rand der Iris
        ctx.glow = mix((0, 0, 0, 255), col, 0.9)
        return col
    v = 0.9 - (0.22 if edge_x < 0.6 or edge_y < 0.7 else 0.0)
    if hash01(ctx.u, ctx.v, 25) < 0.14 and edge_x < 1.5:
        return pick(ctx.pal["lip"], 0.6)                                       # Äderchen
    return pick(ctx.pal["sclera"], v)


def _lid(ctx: Ctx):
    """Das Lid (nur zu sehen, wenn das Auge zu ist): Haut mit einer Falte, unten der Wimpernrand."""
    ry = rel_y(ctx)
    if ctx.face == "front":
        if ry > 0.9:
            return pick(ctx.pal["hair"], 0.12)
        if 0.82 < ry <= 0.9:
            return pick(ctx.pal["lip"], 0.5)
        if 0.3 < ry < 0.38:
            return pick(ctx.pal["skin"], 0.44)                                 # die Lidfalte
        return pick(ctx.pal["skin"], 0.6 - abs(ry - 0.55) * 0.12 + (hash01(ctx.u, ctx.v, 27) - 0.5) * 0.04)
    return pick(ctx.pal["skin"], 0.5)


def _brow(ctx: Ctx):
    """Der Brauenwulst: vorn die buschige, zusammengewachsene Braue, unten tiefer Schatten über dem Auge."""
    ry = rel_y(ctx)
    if ctx.face == "bottom":
        return pick(ctx.pal["skin"], 0.16)
    if ctx.face == "front":
        lx = ctx.local[0]
        if ry > 0.3 and abs(lx) < 5.6:
            h = hash01(ctx.u, ctx.v // 2, 29)
            return pick(ctx.pal["hair"], 0.18 + h * 0.28 + (0.1 if ry < 0.5 else 0.0))
        return pick(ctx.pal["skin"], _skin_v(ctx, 0.62))
    if ctx.face == "top":
        return pick(ctx.pal["skin"], _skin_v(ctx, 0.62))
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.5))


def _nose(ctx: Ctx):
    """Eine breite, knollige Nase: vorn heller, unten die Nasenlöcher."""
    ry = rel_y(ctx)
    if ctx.face == "bottom":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        rt = (ctx.t + 0.5) / max(ctx.h, 1)
        if 0.12 < abs(rs - 0.5) < 0.36 and rt > 0.35:
            return pick(ctx.pal["mouth"], 0.12)
        return pick(ctx.pal["skin"], 0.38)
    v = _skin_v(ctx, 0.62) + (0.05 if ctx.face == "front" and ry > 0.4 else 0.0)
    if ctx.face == "front" and ry > 0.8:
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        if abs(rs - 0.5) > 0.3:
            v -= 0.1                                                          # Nasenflügel
    return pick(ctx.pal["skin"], v + 0.02)


def _ear(ctx: Ctx):
    if ctx.face in ("west", "east"):
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        ry = rel_y(ctx)
        if 0.25 < rs < 0.75 and 0.2 < ry < 0.8:
            return pick(ctx.pal["lip"], 0.42)                                  # die Ohrmuschel
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.56))


def _jaw(ctx: Ctx):
    """Der Unterkiefer: vorn die wulstige Unterlippe, oben das Maul (Zunge), seitlich Haut."""
    if ctx.face == "top":
        lx, ly, lz = ctx.local
        if lz < -3.6:
            return pick(ctx.pal["tooth"], 0.6)                                 # die unteren Zähne
        return pick(ctx.pal["mouth"], 0.45 + _n(ctx, 1.0, 31) * 0.2)
    if ctx.face == "front":
        if rel_y(ctx) < 0.55:
            return pick(ctx.pal["lip"], 0.5 + (0.08 if rel_y(ctx) < 0.2 else 0.0))
        return pick(ctx.pal["skin"], _skin_v(ctx, 0.54))
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.54))


def _tooth(ctx: Ctx):
    v = 0.75 - rel_y(ctx) * 0.3 + _LIT[ctx.face] * 0.6 + (hash01(ctx.u, ctx.v, 33) - 0.5) * 0.08
    if ctx.face == "top":
        v += 0.08
    return pick(ctx.pal["tooth"], v)


def _strands(ctx: Ctx, seed: int) -> float:
    """Haar: große, weiche Flächen und darin feine, längs laufende Strähnen."""
    x, y, z = ctx.world
    macro = _n(ctx, 0.18, seed) * 0.16
    lane = math.floor(x * 1.6) * 7 + math.floor(z * 1.6) * 13
    strand = (noise3(x * 1.2, y * 0.16 + hash01(lane, seed) * 3.0, z * 1.2, seed + 1) - 0.5) * 0.2
    return macro + strand


def _hair(ctx: Ctx):
    """Die Mähne und der Backenbart: schwarzbraun, zottig, der untere Rand ausgefranst."""
    tag = ctx.cube.tag
    if ctx.face == "bottom":
        return None if tag == "mane" and ctx.local[2] < 5.5 else pick(ctx.pal["hair"], 0.15)
    if tag == "mane" and ctx.face == "front":
        return None                                                            # vorn sitzt der Schädel
    ry = rel_y(ctx)
    if ctx.face not in ("top",) and ry > 0.8:
        lane = ctx.u // 2
        if ry > 0.8 + hash01(lane, tag, 35) * 0.2:
            return None                                                        # zottiger Rand
    v = 0.32 + _LIT[ctx.face] + _strands(ctx, 37) + (0.06 if (ctx.u // 2) % 2 else 0.0) - ry * 0.08
    return pick(ctx.pal["hair"], v)


def _beard(ctx: Ctx):
    """Der Bart: wild und schwarz, lange Strähnen, unten in Zotteln, die Spitzen ein wenig heller."""
    if ctx.face == "top":
        return pick(ctx.pal["hair"], 0.18)
    if ctx.face == "bottom":
        return None
    ry = rel_y(ctx)
    lane = ctx.u // 2
    length = 0.62 + hash01(lane, 39) * 0.38
    if ry > length:
        return None
    v = 0.3 + _LIT[ctx.face] + _strands(ctx, 41) * 1.2 + (0.07 if lane % 2 else 0.0)
    if ry > length - 0.12:
        v += 0.08
    return pick(ctx.pal["hair"], v)


def _fleece(ctx: Ctx):
    """Schaffell: cremeweiße Locken (kleine, dunkel umrandete Kringel), unten am Schurz ausgefranst."""
    tag = ctx.cube.tag
    ry = rel_y(ctx)
    if tag == "skirt" and ctx.face in ("top", "bottom"):
        return None if ctx.face == "bottom" else pick(ctx.pal["fleece"], 0.4)
    if tag in ("skirt", "pelt") and ctx.face not in ("top", "bottom") and ry > 0.72:
        lane = ctx.u // 2
        if ry > 0.72 + hash01(lane, tag, 43) * 0.28:
            return None
    if tag == "pelt" and ctx.face == "bottom":
        return None
    cx, cy = ctx.u // 3, ctx.v // 3
    off = (ctx.u % 3, ctx.v % 3)
    curl = hash01(cx, cy, 45)
    v = 0.76 + _LIT[ctx.face] + _n(ctx, 0.25, 47) * 0.14 - ry * 0.1
    if off in ((0, 0), (2, 2)) and curl > 0.45:
        v -= 0.14                                                              # zwischen den Locken
    elif off == (1, 1):
        v += 0.05
    v += (curl - 0.5) * 0.06
    if tag == "pelt" and ctx.face == "top":
        v += 0.04
    return pick(ctx.pal["fleece"], v)


def _leather(ctx: Ctx):
    """Leder: Riemen mit hellen Kanten und Nähten; die Binden an den Handgelenken gewickelt."""
    tag = ctx.cube.tag
    v = 0.48 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 49) - 0.5) * 0.08
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["leather"], 0.3)
    if tag == "wrap":
        if (ctx.t + ctx.s // 3) % 4 == 0:
            v -= 0.18                                                          # die Wicklung
        return pick(ctx.pal["leather"], v)
    if ctx.t == 0 or ctx.t == ctx.h - 1:
        v += 0.12
    elif ctx.t == 1 or ctx.t == ctx.h - 2:
        if ctx.s % 3 == 0:
            v -= 0.16                                                          # Naht
    return pick(ctx.pal["leather"], v)


def _bronze(ctx: Ctx):
    v = 0.56 + _LIT[ctx.face] * 1.4 + (hash01(ctx.u, ctx.v, 51) - 0.5) * 0.1
    if ctx.face not in ("top", "bottom") and (ctx.t == 0 or ctx.t == ctx.h - 1):
        v += 0.14
    if ctx.cube.tag == "buckle" and ctx.face == "front":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        ry = rel_y(ctx)
        if 0.3 < rs < 0.7 and 0.3 < ry < 0.7:
            v -= 0.3
    if hash01(ctx.u, ctx.v, 53) > 0.94:
        v -= 0.2                                                               # Grünspan, Dellen
    return pick(ctx.pal["bronze"], v)


def _wood(ctx: Ctx):
    """Olivenholz: knorrige Rinde mit Längsrillen, am Griff Lederwicklung, das dicke Ende dunkler und narbig."""
    tag = ctx.cube.tag
    x, y, z = ctx.world
    if tag == "grip" and ctx.face not in ("top", "bottom"):
        if (ctx.t + ctx.s // 2) % 3 == 0:
            return pick(ctx.pal["leather"], 0.24)
        return pick(ctx.pal["leather"], 0.5 + _LIT[ctx.face])
    if ctx.face in ("top", "bottom"):
        # Schnittfläche oder Ende: Jahresringe
        lx, ly, lz = ctx.local
        r = math.sqrt(lx * lx + lz * lz)
        return pick(ctx.pal["wood"], 0.55 - (0.16 if int(r * 2.2) % 2 else 0.0))
    groove = (ctx.s + int(_n(ctx, 0.5, 55) * 4)) % 3 == 0
    v = 0.48 + _LIT[ctx.face] + _n(ctx, 0.6, 57) * 0.18 - (0.14 if groove else 0.0)
    if tag in ("head", "end"):
        v -= 0.05
        if hash01(ctx.u, ctx.v, 59) > 0.93:
            v -= 0.22                                                          # Kerben von vielen Schlägen
    if tag == "knot":
        v = 0.4 + _LIT[ctx.face] + _n(ctx, 1.4, 61) * 0.2
    return pick(ctx.pal["wood"], v)


def materials(variant: str) -> dict:
    return {"skin": _skin, "torso": _torso, "belly": _belly, "arm": _arm, "leg": _leg, "hand": _hand, "foot": _foot, "toe": _toe,
            "face": _face, "eye": _eye, "lid": _lid, "brow": _brow, "nose": _nose, "ear": _ear, "jaw": _jaw, "tooth": _tooth,
            "hair": _hair, "beard": _beard, "fleece": _fleece, "leather": _leather, "bronze": _bronze, "wood": _wood}
