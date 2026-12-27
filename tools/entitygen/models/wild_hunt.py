"""
Die Wilde Jagd (3.5.2): Geisterreiter auf Geisterrossen, die in Sturmnächten über den Himmel jagen. Ein Modell für den Wilden
Jäger und seine Reiter – ein Ross mit Reiter in einem Stück.

Das Ross: ein hagerer, hochbeiniger Renner aus nachtblauem Geisterlicht, die Rippen schimmern durch das Fell, die Augen glühen
eisblau. Mähne und Schweif sind Nebelfahnen, die im Wind wehen; an den Fesseln hängt Nebel statt Behang. Auf dem Rücken ein alter
Sattel auf einer zerschlissenen Decke mit dem Zeichen der Jagd (ein Hirschgeweih), am Kopf ein Zaum.

Der Reiter: vorgebeugt im Sattel, die Kapuze tief im Gesicht, darunter ein fahles, hohlwangiges Gesicht mit glühenden Augen; ein
Lederwams, ein Pelzkragen, ein zerfetzter Umhang, der weit nach hinten weht (drei Glieder). In der Rechten der Jagdspieß mit
leuchtendem Blatt. Der Wilde Jäger trägt dazu ein mächtiges Hirschgeweih über der Kapuze, einen Silberreif, einen langen grauen
Bart und in der Linken das Jagdhorn. Was eine Gestalt nicht trägt, ist in ihrem Bild durchsichtig (ein Modell für beide).

Gestalten: huntsman (der Wilde Jäger: Ross nachtblau, Umhang jägergrün) und rider (seine Reiter: Ross graublau, Umhang grau).

Knochen (für WildHuntModel in Java): body (der Pferdeleib) mit neck (→ head → jaw, ear_l, ear_r; mane_1, mane_2, mane_3),
tail → tail_hair → tail_end, den Beinen left_front_leg → left_front_shin, right_front_leg → right_front_shin, left_hind_leg →
left_hind_shin, right_hind_leg → right_hind_shin, und rider (der Reiter) mit left_thigh → left_shin, right_thigh → right_shin,
torso (→ head_rider → antler_l, antler_r; cloak → cloak_2 → cloak_3; right_arm → right_forearm → spear; left_arm →
left_forearm → horn).
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

# ---------------------------------------------------------------------------------------------- Farben

_GEAR = {
    "leather": ramp("#120a06", "#6e4c34", steps=7),
    "metal": ramp("#161c22", "#d4e2ea", steps=7, hue_shift=0.0),
    "silver": ramp("#3a4650", "#f4fbff", steps=6, hue_shift=0.0),
    "shaft": ramp("#140e0a", "#6a5038", steps=6),
    "blade": ramp("#2a6a8a", "#f2ffff", steps=7, hue_shift=0.0),
    "antler": ramp("#3a3026", "#f2eadc", steps=7),
    "horn": ramp("#4e3e26", "#f6ecd0", steps=7),
    "hoof": ramp("#04070a", "#3a4854", steps=5, hue_shift=0.0),
    "eye": ramp("#1a7a9a", "#eaffff", steps=6, hue_shift=0.0),
    "hollow": ramp("#010204", "#0c1820", steps=4, hue_shift=0.0),
    "beard": ramp("#5a6a72", "#eef6f8", steps=7, hue_shift=0.0),
    "jerkin": ramp("#0e0906", "#5a4430", steps=7),
    "glove": ramp("#0c0806", "#4e3828", steps=6),
}


def _look(coat, mist, face, hood, cloak, fur, cloth) -> dict:
    pal = dict(_GEAR)
    pal["coat"] = ramp(*coat, steps=9, hue_shift=0.0)
    pal["mist"] = ramp(*mist, steps=7, hue_shift=0.0)
    pal["face"] = ramp(*face, steps=7, hue_shift=0.0)
    pal["hood"] = ramp(*hood, steps=7, hue_shift=0.0)
    pal["cloak"] = ramp(*cloak, steps=7, hue_shift=0.0)
    pal["fur"] = ramp(*fur, steps=7)
    pal["cloth"] = ramp(*cloth, steps=7, hue_shift=0.0)
    return pal


PALETTES = {
    "huntsman": _look(("#060c18", "#8ab8d4"), ("#2a4a60", "#eafcff"), ("#2a4250", "#d2eaf2"), ("#040c08", "#3a5a46"),
                      ("#030806", "#2c4c3c"), ("#18120e", "#8a7a66"), ("#06100c", "#36604a")),
    "rider": _look(("#0a0e16", "#8a9cac"), ("#34485a", "#e4f4fa"), ("#2c3c46", "#c6dae2"), ("#08090c", "#46505c"),
                   ("#050608", "#3a4452"), ("#141210", "#6a6258"), ("#0a0c10", "#3e4856")),
}

LOOKS = tuple(PALETTES)

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.05, "back": -0.06, "bottom": -0.2}

# Drehpunkte in Weltkoordinaten (Pixel, y nach unten, Boden bei 24, vorn ist -z)
_BODY = (0.0, 8.0, 0.0)            # die Mitte des Leibs: um sie neigt sich das Ross im Flug
_RIDER = (0.0, 1.4, -1.2)          # der Sitz des Reiters (oben auf dem Sattel)


def _rel(p, base):
    return tuple(a - b for a, b in zip(p, base))


def build() -> Model:
    m = Model("wild_hunt", 256, 256)
    m.tex_res = 2

    def body_cube(origin, size, mat, tag="", faces=None):
        m.cube("body", _rel(origin, _BODY), size, mat, tag=tag, faces=faces)

    # ------------------------------------------------------------------ das Ross
    m.bone("body", pivot=_BODY)
    body_cube((-4.2, 2.6, -10.0), (8.4, 8.8, 20.6), "coat", tag="barrel")
    body_cube((-4.6, 3.0, -10.6), (9.2, 7.4, 6.0), "coat", tag="shoulder")
    body_cube((-3.8, 3.4, -11.8), (7.6, 8.0, 1.8), "coat", tag="breast")
    body_cube((-4.7, 2.2, 4.4), (9.4, 8.2, 6.8), "coat", tag="haunch")
    body_cube((-3.4, 1.7, 5.4), (6.8, 0.6, 5.2), "coat", tag="croup")
    body_cube((-2.4, 1.9, -10.0), (4.8, 0.8, 4.0), "coat", tag="withers")
    body_cube((-3.4, 11.2, -6.0), (6.8, 0.7, 10.0), "coat", tag="belly")

    # Sattel und Decke
    body_cube((-3.2, 1.8, -5.6), (6.4, 1.0, 8.0), "leather", tag="seat")
    body_cube((-1.4, 0.5, -6.4), (2.8, 1.6, 1.2), "leather", tag="pommel")
    body_cube((-2.6, 0.3, 2.0), (5.2, 1.7, 1.2), "leather", tag="cantle")
    body_cube((-4.6, 2.25, -6.6), (9.2, 0.4, 10.8), "cloth", tag="cloth_top", faces=("top", "front", "back", "west", "east"))
    body_cube((4.25, 2.6, -4.4), (0.45, 6.0, 8.6), "cloth", tag="flap")
    body_cube((-4.7, 2.6, -4.4), (0.45, 6.0, 8.6), "cloth", tag="flap")

    # der Hals, schräg nach vorn oben; darauf der Kamm
    m.bone("neck", "body", pivot=_rel((0.0, 5.0, -9.6), _BODY), rotation=(28, 0, 0))
    m.cube("neck", (-2.1, -13.4, -2.6), (4.2, 14.4, 5.4), "coat", tag="neck")
    m.cube("neck", (-1.0, -13.8, 2.4), (2.0, 14.0, 1.2), "mist", tag="crest")

    # der Kopf: Schädel, lange Schnauze, Unterkiefer, spitze Ohren, Stirnschopf
    m.bone("head", "neck", pivot=(0.0, -12.4, -0.4), rotation=(8, 0, 0))
    m.cube("head", (-2.6, -2.8, -2.6), (5.2, 4.8, 6.4), "skull", tag="skull")
    m.cube("head", (-1.8, -2.4, -8.6), (3.6, 3.8, 6.2), "muzzle", tag="muzzle")
    m.cube("head", (-1.4, -3.4, -1.4), (2.8, 0.7, 3.6), "mist", tag="forelock")
    m.cube("head", (-1.2, -2.9, -2.75), (2.4, 2.4, 0.2), "mist", tag="forelock_fall")
    m.bone("jaw", "head", pivot=(0.0, 1.4, -2.4))
    m.cube("jaw", (-1.5, 0.0, -6.0), (3.0, 1.2, 6.0), "muzzle", tag="jaw")
    for side, sx in (("l", 1), ("r", -1)):
        ear = f"ear_{side}"
        m.bone(ear, "head", pivot=(1.5 * sx, -2.8, 2.4), rotation=(-20, 0, 10 * sx))
        m.cube(ear, (-0.6, -2.8, -0.5), (1.2, 2.8, 1.0), "skull", tag="ear")

    # die Mähne: drei Nebelfahnen entlang des Kamms, die nach hinten wehen
    for i, y in enumerate((-12.0, -8.0, -4.0), start=1):
        m.bone(f"mane_{i}", "neck", pivot=(0.0, y, 3.0), rotation=(-44, 0, 0))
        m.cube(f"mane_{i}", (-0.8, -1.0, 0.0), (1.6, 4.4, 6.6), "mist", tag="strand")

    # der Schweif: Rübe und zwei Glieder aus Nebel, im Bogen nach hinten unten
    m.bone("tail", "body", pivot=_rel((0.0, 3.0, 10.8), _BODY), rotation=(24, 0, 0))
    m.cube("tail", (-1.2, -1.1, -0.4), (2.4, 2.4, 3.4), "coat", tag="dock")
    m.bone("tail_hair", "tail", pivot=(0.0, 0.0, 2.8), rotation=(-46, 0, 0))
    m.cube("tail_hair", (-1.9, -1.3, 0.0), (3.8, 3.2, 7.5), "mist", tag="tail_hair")
    m.bone("tail_end", "tail_hair", pivot=(0.0, 0.2, 7.2), rotation=(-22, 0, 0))
    m.cube("tail_end", (-2.3, -1.4, 0.0), (4.6, 3.2, 7.0), "mist", tag="tail_end")

    # die Beine: oben kräftig, unten schlank, an der Fessel Nebel, darunter der Huf
    for side, sx in (("left", 1), ("right", -1)):
        for end, z, y, upper in (("front", -7.6, 10.6, ((-1.5, -0.6, -1.6), (3.0, 7.0, 3.2))),
                                 ("hind", 7.4, 10.2, ((-1.7, -1.0, -2.0), (3.4, 7.6, 4.0)))):
            leg = f"{side}_{end}_leg"
            shin = f"{side}_{end}_shin"
            m.bone(leg, "body", pivot=_rel((2.5 * sx, y, z), _BODY))
            m.cube(leg, upper[0], upper[1], "coat", tag="upper")
            m.bone(shin, leg, pivot=(0.0, 6.2 if end == "front" else 6.4, 0.0 if end == "front" else 0.6))
            m.cube(shin, (-1.1, 0.0, -1.1), (2.2, 5.8, 2.2), "coat", tag="shin")
            m.cube(shin, (-1.55, 3.3, -1.0), (3.1, 2.6, 2.7), "mist", tag="feather")
            m.cube(shin, (-1.35, 5.6, -1.45), (2.7, 1.5, 2.9), "hoof")

    # ------------------------------------------------------------------ der Reiter
    m.bone("rider", "body", pivot=_rel(_RIDER, _BODY))
    m.cube("rider", (-3.2, -2.4, -2.2), (6.4, 2.8, 4.4), "jerkin", tag="hips")
    m.cube("rider", (-3.4, -2.9, -2.4), (6.8, 0.9, 4.8), "belt")
    for side, sx in (("left", 1), ("right", -1)):
        thigh = f"{side}_thigh"
        shin = f"{side}_shin"
        m.bone(thigh, "rider", pivot=(3.0 * sx, -0.4, -0.6), rotation=(-38, 0, -16 * sx))
        m.cube(thigh, (-1.4, -0.4, -1.5), (2.8, 6.4, 3.0), "jerkin", tag="thigh")
        m.bone(shin, thigh, pivot=(0.0, 5.8, 0.0), rotation=(52, 0, 0))
        m.cube(shin, (-1.25, 0.0, -1.3), (2.5, 5.0, 2.6), "boot", tag="boot")
        m.cube(shin, (-1.4, 4.6, -2.6), (2.8, 1.5, 4.0), "boot", tag="foot")
        m.cube(shin, (-1.7, 5.9, -1.8), (3.4, 0.5, 1.8), "metal", tag="stirrup")

    m.bone("torso", "rider", pivot=(0.0, -2.6, -0.2), rotation=(14, 0, 0))
    m.cube("torso", (-3.6, -9.0, -2.2), (7.2, 9.0, 4.4), "jerkin", tag="chest")
    m.cube("torso", (-4.3, -9.7, -2.7), (8.6, 2.6, 5.4), "fur", tag="mantle")

    # der Umhang: an den Schultern, drei Glieder, weht nach hinten
    m.bone("cloak", "torso", pivot=(0.0, -9.0, 2.4), rotation=(38, 0, 0))
    m.cube("cloak", (-4.2, 0.0, -0.3), (8.4, 9.0, 0.6), "cloak", tag="cloak_1")
    m.bone("cloak_2", "cloak", pivot=(0.0, 8.8, 0.0), rotation=(14, 0, 0))
    m.cube("cloak_2", (-4.5, 0.0, -0.3), (9.0, 8.0, 0.6), "cloak", tag="cloak_2")
    m.bone("cloak_3", "cloak_2", pivot=(0.0, 7.8, 0.0), rotation=(12, 0, 0))
    m.cube("cloak_3", (-4.8, 0.0, -0.3), (9.6, 7.0, 0.6), "cloak", tag="cloak_3")

    # der Kopf: das Gesicht unter der Kapuze; der Jäger mit Silberreif und Geweih
    m.bone("head_rider", "torso", pivot=(0.0, -9.4, -0.4), rotation=(-12, 0, 0))
    m.cube("head_rider", (-2.8, -6.0, -2.8), (5.6, 6.0, 5.6), "face")
    m.cube("head_rider", (-3.4, -6.8, -3.2), (6.8, 7.2, 6.6), "hood", tag="hood")
    m.cube("head_rider", (-2.6, -7.5, -2.4), (5.2, 0.8, 5.4), "hood", tag="hood_top")
    m.cube("head_rider", (-3.6, -7.0, -4.0), (7.2, 1.5, 1.0), "hood", tag="hood_brim")
    m.cube("head_rider", (-1.6, -6.0, 3.2), (3.2, 3.0, 2.2), "hood", tag="hood_tip")
    m.cube("head_rider", (-1.0, -4.6, 5.2), (2.0, 2.0, 1.6), "hood", tag="hood_tip")
    m.cube("head_rider", (-3.6, -5.4, -3.4), (7.2, 0.8, 7.0), "circlet", faces=("front", "back", "west", "east"))
    m.cube("head_rider", (-2.6, -0.4, -3.0), (5.2, 4.2, 1.0), "beard")
    for side, sx in (("l", 1), ("r", -1)):
        a = f"antler_{side}"
        # Stange schräg nach außen, oben wieder aufwärts gebogen; Augspross nach vorn, Mittelspross, Krone mit zwei Enden
        m.bone(a, "head_rider", pivot=(2.2 * sx, -6.4, -0.4), rotation=(10, 0, 58 * sx))
        m.cube(a, (-0.55, -5.4, -0.55), (1.1, 5.6, 1.1), "antler", tag="beam")
        m.bone(f"{a}_brow", a, pivot=(0.0, -1.8, -0.2), rotation=(-70, 0, -30 * sx))
        m.cube(f"{a}_brow", (-0.4, -3.2, -0.4), (0.8, 3.2, 0.8), "antler", tag="tine")
        m.bone(f"{a}_top", a, pivot=(0.0, -5.2, 0.0), rotation=(14, 0, -36 * sx))
        m.cube(f"{a}_top", (-0.5, -6.0, -0.5), (1.0, 6.2, 1.0), "antler", tag="beam2")
        m.bone(f"{a}_tine", f"{a}_top", pivot=(0.0, -1.6, -0.2), rotation=(-62, 0, -8 * sx))
        m.cube(f"{a}_tine", (-0.4, -3.4, -0.4), (0.8, 3.4, 0.8), "antler", tag="tine")
        m.bone(f"{a}_crown", f"{a}_top", pivot=(0.0, -5.6, 0.0), rotation=(-30, 0, 26 * sx))
        m.cube(f"{a}_crown", (-0.4, -3.0, -0.4), (0.8, 3.0, 0.8), "antler", tag="tip")
        m.bone(f"{a}_back", f"{a}_top", pivot=(0.0, -5.2, 0.2), rotation=(34, 0, -16 * sx))
        m.cube(f"{a}_back", (-0.4, -2.8, -0.4), (0.8, 2.8, 0.8), "antler", tag="tip")

    # die Arme: rechts der Spieß (vorgestreckt), links die Zügel – beim Jäger mit dem Horn
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        fore = f"{side}_forearm"
        m.bone(arm, "torso", pivot=(4.6 * sx, -8.2, -0.2), rotation=(-58 if sx < 0 else -36, 0, 0))
        m.cube(arm, (-1.4, -1.2, -1.4), (2.8, 5.8, 2.8), "jerkin", tag="arm")
        m.bone(fore, arm, pivot=(0.0, 5.2, 0.0), rotation=(-22 if sx < 0 else -34, 0, 0))
        m.cube(fore, (-1.2, 0.0, -1.2), (2.4, 5.0, 2.4), "jerkin", tag="fore")
        m.cube(fore, (-1.35, 4.2, -1.35), (2.7, 2.4, 2.7), "glove")

    m.bone("spear", "right_forearm", pivot=(0.0, 5.6, 0.0), rotation=(72, 0, 0))
    m.cube("spear", (-0.45, -0.45, -15.0), (0.9, 0.9, 25.0), "shaft")
    m.cube("spear", (-0.3, -1.3, -20.6), (0.6, 2.6, 5.6), "blade")
    m.cube("spear", (-1.7, -0.35, -15.6), (3.4, 0.7, 0.7), "metal", tag="lugs")

    m.bone("horn", "left_forearm", pivot=(0.0, 5.6, 0.0), rotation=(60, 0, 0))
    m.cube("horn", (-0.45, -0.45, -1.2), (0.9, 0.9, 3.0), "horn", tag="mouthpiece")
    m.bone("horn_bell", "horn", pivot=(0.0, 0.0, -1.2), rotation=(-30, 0, 0))
    m.cube("horn_bell", (-0.7, -0.7, -3.4), (1.4, 1.4, 3.4), "horn", tag="body")
    m.cube("horn_bell", (-1.1, -1.1, -4.9), (2.2, 2.2, 1.6), "horn_rim", tag="bell")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _hunter(ctx: Ctx) -> bool:
    return ctx.params.get("variant") == "huntsman"


def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _grain(ctx: Ctx, amount: float = 0.05) -> float:
    return (hash01(ctx.u, ctx.v, 701) - 0.5) * amount


def _alpha(col, a: float):
    return col[0], col[1], col[2], max(0, min(255, round(a * 255)))


def _glow(ctx: Ctx, col, k: float = 1.0):
    ctx.glow = col if k >= 1.0 else mix((0, 0, 0, 255), col, k)
    return col


def _coat(ctx: Ctx):
    """Das Geisterfell: nachtblau, oben heller; auf den Flanken schimmern die Rippen durch; feine Lichtadern."""
    tag = ctx.cube.tag
    x, y, z = ctx.world
    v = 0.4 + _LIT[ctx.face] + _n(ctx, 0.22, 711) * 0.16 + _grain(ctx, 0.04)
    if ctx.face in ("west", "east", "front", "back"):
        v -= rel_y(ctx) * 0.12
    if tag in ("barrel", "shoulder") and ctx.face in ("west", "east") and 4.0 < y < 9.5 and -8.0 < z < 3.0:
        rib = (z + 8.0) % 2.6
        if rib < 0.7:
            v += 0.16                                                     # die Rippen schimmern durch
        elif rib < 1.1:
            v -= 0.06
    if tag in ("shin",) and rel_y(ctx) > 0.45:
        v -= 0.08
    col = pick(ctx.pal["coat"], v)
    # oben, wo das Licht des Sturms das Fell trifft, ein fahler Schimmer
    if ctx.face == "top" and tag in ("barrel", "croup", "withers", "neck", "haunch"):
        return _glow(ctx, col, 0.22)
    return col


def _skull(ctx: Ctx):
    """Der Schädel: wie das Fell, die Augen glühen eisblau; der Zaum (Stirn- und Backenriemen)."""
    tag = ctx.cube.tag
    if tag == "ear":
        v = 0.42 + _LIT[ctx.face] - rel_y(ctx) * -0.1
        if ctx.face in ("front",) and 0 < ctx.s < ctx.w - 1 and ctx.t > 1:
            return pick(ctx.pal["coat"], 0.18)                            # innen dunkel
        return pick(ctx.pal["coat"], v)
    lx, ly, lz = ctx.local
    if ctx.face in ("west", "east"):
        # das Auge: vorn oben an der Seite des Schädels
        if -1.9 <= ly <= -0.7 and -2.3 <= lz <= -0.6:
            core = -1.5 <= ly <= -1.0 and -1.8 <= lz <= -1.0
            return _glow(ctx, pick(ctx.pal["eye"], 0.95 if core else 0.62))
        if abs(lz - 1.2) < 0.35 and ly > -2.6:
            return pick(ctx.pal["leather"], 0.32)                         # der Backenriemen
    if ctx.face == "top" and abs(lz + 1.6) < 0.35:
        return pick(ctx.pal["leather"], 0.36)                             # das Stirnband
    if ctx.face == "front" and ly < -1.9:
        return pick(ctx.pal["leather"], 0.3)
    return _coat(ctx)


def _muzzle(ctx: Ctx):
    """Die lange Schnauze: vorn dunkler, die Nüstern glimmen; der Nasenriemen."""
    lx, ly, lz = ctx.local
    tag = ctx.cube.tag
    if tag == "muzzle":
        if abs(lz + 4.0) < 0.4 and ctx.face in ("west", "east", "top"):
            return pick(ctx.pal["leather"], 0.34)                         # der Nasenriemen
        if ctx.face == "front":
            rs = (ctx.s + 0.5) / max(ctx.w, 1)
            rt = (ctx.t + 0.5) / max(ctx.h, 1)
            if rt < 0.55 and (abs(rs - 0.22) < 0.12 or abs(rs - 0.78) < 0.12):
                return _glow(ctx, pick(ctx.pal["eye"], 0.5), 0.6)        # glimmende Nüstern
            return pick(ctx.pal["coat"], 0.2 + _grain(ctx, 0.04))
        front = max(0.0, min(1.0, (-lz - 4.5) / 4.0))
        v = 0.38 + _LIT[ctx.face] + _n(ctx, 0.3, 713) * 0.1 - front * 0.14
        return pick(ctx.pal["coat"], v)
    # der Unterkiefer: innen das Maul (dunkel, ein Glimmen)
    if ctx.face == "top":
        return pick(ctx.pal["hollow"], 0.6)
    return pick(ctx.pal["coat"], 0.3 + _LIT[ctx.face] + _grain(ctx, 0.05))


def _mist(ctx: Ctx):
    """Mähne, Schweif, Schopf und Fesselnebel: helle Nebelfahnen, zur Spitze hin durchsichtiger und zerfasert, leise leuchtend."""
    tag = ctx.cube.tag
    lx, ly, lz = ctx.local
    w, h, d = ctx.cube.size
    ox, oy, oz = ctx.cube.origin
    if tag in ("strand", "tail_hair", "tail_end"):
        along = (lz - oz) / d if d > 0 else 0.0
        depth = along * (0.6 if tag == "tail_hair" else 1.0) + (0.35 if tag == "tail_end" else 0.0)
    elif tag == "feather":
        depth = 0.25 + rel_y(ctx) * 0.55
    elif tag == "crest":
        depth = 0.1
    else:
        depth = 0.15 + rel_y(ctx) * 0.3
    strand = (ctx.s + (ctx.t if ctx.face in ("top", "bottom") else 0)) % 3
    if ctx.face != "top" and depth > 0.45 and hash01(ctx.u // 2, ctx.v, 721) < (depth - 0.45) * 1.6:
        return None                                                       # zerfaserte Spitzen
    v = 0.5 + _LIT[ctx.face] * 0.5 + (0.12 if strand == 0 else 0.0) - (0.1 if strand == 2 else 0.0) + _n(ctx, 0.5, 722) * 0.16
    col = pick(ctx.pal["mist"], v - depth * 0.3)
    col = _glow(ctx, col, 0.2 + (1.0 - depth) * 0.2)
    return _alpha(col, 0.9 - depth * 0.55)


def _hoof(ctx: Ctx):
    if ctx.face == "bottom":
        return _glow(ctx, pick(ctx.pal["eye"], 0.55), 0.5)               # die Hufe glimmen unten
    return pick(ctx.pal["hoof"], 0.4 + _LIT[ctx.face] + _grain(ctx, 0.08))


def _leather(ctx: Ctx):
    """Der alte Sattel: dunkles Leder mit Nähten, abgegriffen."""
    v = 0.48 + _LIT[ctx.face] + _n(ctx, 0.5, 731) * 0.14 + _grain(ctx, 0.06)
    if ctx.face == "top" and (ctx.s == 1 or ctx.s == ctx.w - 2 or ctx.t == 1 or ctx.t == ctx.h - 2) and (ctx.s + ctx.t) % 2 == 0:
        v += 0.18                                                         # die Naht
    return pick(ctx.pal["leather"], v)


# das Zeichen der Jagd: ein Hirschkopf von vorn (nur ein Geweih auf einem Stamm sah aus wie ein Kreuz)
_STAG = ("#..#......#..#",
         "##.#......#.##",
         ".###......###.",
         "...##....##...",
         "....######....",
         ".....####.....",
         ".....####.....",
         "......##......")


def _cloth(ctx: Ctx):
    """Die Satteldecke: dunkles Tuch mit heller Borte, zerschlissen; auf den Seiten das Zeichen der Jagd (ein Hirschkopf)."""
    tag = ctx.cube.tag
    v = 0.4 + _LIT[ctx.face] + _n(ctx, 0.6, 741) * 0.12 + _grain(ctx, 0.05)
    if tag == "flap" and ctx.face in ("west", "east"):
        rt = (ctx.t + 0.5) / max(ctx.h, 1)
        if rt > 0.86 and hash01(ctx.s, ctx.face, 742) < (rt - 0.86) * 6.0:
            return None                                                   # ausgefranster Saum
        if rt > 0.74 and rt < 0.84:
            return pick(ctx.pal["silver"], 0.55 + _grain(ctx, 0.1))      # die Borte
        column, row = ctx.s - (ctx.w - len(_STAG[0])) // 2, ctx.t - 1
        if 0 <= row < len(_STAG) and 0 <= column < len(_STAG[0]) and _STAG[row][column] == "#":
            return _glow(ctx, pick(ctx.pal["mist"], 0.8), 0.5)
    return pick(ctx.pal["cloth"], v)


def _jerkin(ctx: Ctx):
    """Das Lederwams: aufgenähte Platten, Schnürung vorn; quer über die Brust der Riemen des Horns (beim Jäger)."""
    tag = ctx.cube.tag
    x, y, z = ctx.world
    v = 0.44 + _LIT[ctx.face] + _n(ctx, 0.5, 751) * 0.14 + _grain(ctx, 0.05)
    if tag == "chest":
        if ctx.face == "front":
            rs = (ctx.s + 0.5) / max(ctx.w, 1)
            if abs(rs - 0.5) < 0.05:
                return pick(ctx.pal["jerkin"], 0.15)                      # die Naht vorn
            if abs(rs - 0.5) < 0.12 and ctx.t % 3 == 0:
                return pick(ctx.pal["leather"], 0.7)                      # die Schnürung
            if _hunter(ctx) and abs((ctx.s - ctx.w * 0.15) - ctx.t * 0.7) < 1.2:
                return pick(ctx.pal["leather"], 0.25)                     # der Hornriemen
        if ctx.face in ("west", "east", "front", "back") and ctx.t % 5 == 0:
            v -= 0.1                                                      # die Plattenreihen
    if tag in ("arm", "fore") and ctx.t % 4 == 0:
        v -= 0.07
    return pick(ctx.pal["jerkin"], v)


def _belt(ctx: Ctx):
    if ctx.face == "front" and abs((ctx.s + 0.5) / max(ctx.w, 1) - 0.5) < 0.08:
        return pick(ctx.pal["silver"], 0.6)                               # die Schnalle
    return pick(ctx.pal["leather"], 0.3 + _LIT[ctx.face] + _grain(ctx, 0.06))


def _boot(ctx: Ctx):
    v = 0.34 + _LIT[ctx.face] + _n(ctx, 0.6, 761) * 0.1 + _grain(ctx, 0.05)
    if ctx.cube.tag == "boot" and ctx.t <= 1 and ctx.face != "bottom":
        v += 0.12                                                         # der Stulpenrand
    return pick(ctx.pal["leather"], v)


def _metal(ctx: Ctx):
    return pick(ctx.pal["metal"], 0.5 + _LIT[ctx.face] + _grain(ctx, 0.12) + (0.2 if ctx.s == 0 else 0.0))


def _fur(ctx: Ctx):
    """Der Pelzkragen: dichte, zottige Büschel."""
    v = 0.5 + _LIT[ctx.face] + _n(ctx, 0.9, 771) * 0.2 + (hash01(ctx.u // 2, ctx.v, 772) - 0.5) * 0.24
    if ctx.face in ("west", "east", "front", "back") and ctx.t == ctx.h - 1 and hash01(ctx.u, 773) < 0.4:
        return None
    return pick(ctx.pal["fur"], v)


def _cloak(ctx: Ctx):
    """Der Umhang: schwerer, dunkler Stoff in Falten, nach unten zerfetzt und durchscheinend, die Risse leuchten fahl."""
    tag = ctx.cube.tag
    depth = {"cloak_1": 0.0, "cloak_2": 0.33, "cloak_3": 0.66}.get(tag, 0.0) + rel_y(ctx) * 0.33
    if ctx.face in ("front", "back", "west", "east", "bottom") and depth > 0.5:
        rag = hash01(ctx.u // 2, 781) * 0.6 + _n(ctx, 0.4, 782) * 0.6
        if (depth - 0.5) * 2.2 > rag + 0.35:
            return None                                                   # die Fetzen
    fold = math.sin((ctx.world[0] + _n(ctx, 0.3, 783) * 3.0) * 1.3)
    v = 0.42 + _LIT[ctx.face] + fold * 0.1 + _n(ctx, 0.5, 784) * 0.08 - depth * 0.12
    col = pick(ctx.pal["cloak"], v)
    if ctx.face in ("front", "back") and depth > 0.45 and abs(_n(ctx, 0.6, 785)) < 0.02:
        col = _glow(ctx, mix(col, pick(ctx.pal["mist"], 0.8), 0.6), 0.5)  # fahle Risse
    return _alpha(col, 0.98 - max(0.0, depth - 0.4) * 0.6)


def _hood(ctx: Ctx):
    """Die Kapuze: tief ins Gesicht gezogen, vorn offen (dort sieht man das Gesicht im Schatten)."""
    tag = ctx.cube.tag
    v = 0.4 + _LIT[ctx.face] + _n(ctx, 0.7, 791) * 0.12 + _grain(ctx, 0.05)
    if tag == "hood" and ctx.face == "front":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        rt = (ctx.t + 0.5) / max(ctx.h, 1)
        if 0.16 < rs < 0.84 and rt > 0.2:
            return None                                                   # die Öffnung
        v -= 0.05
    if tag == "hood" and ctx.face == "bottom":
        return None
    if ctx.face in ("west", "east") and ctx.s % 3 == 0:
        v -= 0.06                                                         # Falten
    return pick(ctx.pal["hood"], v)


def _face(ctx: Ctx):
    """Das Gesicht im Schatten der Kapuze: fahl und hohlwangig, die Augen glühen; der Jäger mit Stirnfalten und buschigen Brauen."""
    if ctx.face != "front":
        return pick(ctx.pal["face"], 0.25 + _LIT[ctx.face] * 0.5)
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    rs = (s + 0.5) / max(w, 1)
    rt = (t + 0.5) / max(h, 1)
    shade = max(0.0, 0.32 - rt) * 0.9                                    # oben liegt der Schatten der Kapuze
    for ex in (0.3, 0.7):
        if abs(rs - ex) < 0.11 and 0.36 < rt < 0.52:
            core = abs(rs - ex) < 0.05 and 0.4 < rt < 0.48
            if core:
                return _glow(ctx, pick(ctx.pal["eye"], 0.98))
            return pick(ctx.pal["hollow"], 0.35)
    if _hunter(ctx) and 0.3 < rt < 0.36 and (abs(rs - 0.3) < 0.14 or abs(rs - 0.7) < 0.14):
        return pick(ctx.pal["beard"], 0.5)                                # buschige Brauen
    if abs(rs - 0.5) < 0.06 and 0.48 < rt < 0.66:
        return pick(ctx.pal["face"], 0.62 - shade)                         # der Nasenrücken
    if 0.74 < rt < 0.8 and abs(rs - 0.5) < 0.2:
        return pick(ctx.pal["hollow"], 0.5)                                # der Mund
    v = 0.52 - shade + _n(ctx, 0.9, 801) * 0.06
    if (abs(rs - 0.18) < 0.08 or abs(rs - 0.82) < 0.08) and 0.55 < rt < 0.8:
        v -= 0.14                                                          # eingefallene Wangen
    return pick(ctx.pal["face"], v)


def _beard(ctx: Ctx):
    """Der lange graue Bart des Jägers (bei den Reitern unsichtbar)."""
    if not _hunter(ctx):
        return None
    if ctx.face in ("top", "back"):
        return None
    r = rel_y(ctx)
    strand = (ctx.s + (1 if ctx.face in ("west", "east") else 0)) % 3
    if r > 0.7 and hash01(ctx.s, ctx.face, 811) < (r - 0.7) * 2.6:
        return None
    v = 0.55 + (0.14 if strand == 0 else 0.0) - (0.1 if strand == 2 else 0.0) - r * 0.12 + _grain(ctx, 0.06)
    return pick(ctx.pal["beard"], v)


def _circlet(ctx: Ctx):
    """Der Silberreif des Jägers mit einem leuchtenden Stein vorn."""
    if not _hunter(ctx):
        return None
    if ctx.face == "front" and abs((ctx.s + 0.5) / max(ctx.w, 1) - 0.5) < 0.07:
        return _glow(ctx, pick(ctx.pal["eye"], 0.9))
    return pick(ctx.pal["silver"], 0.5 + _LIT[ctx.face] + (0.25 if ctx.t == 0 else 0.0) + _grain(ctx, 0.08))


def _antler(ctx: Ctx):
    """Das Geweih: knöchern, gerillt, zu den Enden heller; die Spitzen glimmen fahl."""
    if not _hunter(ctx):
        return None
    tag = ctx.cube.tag
    r = rel_y(ctx)
    v = 0.42 + _LIT[ctx.face] + (1.0 - r) * 0.24 + _grain(ctx, 0.08)
    if tag in ("beam", "beam2") and (ctx.t + int(hash01(ctx.s, 821) * 2)) % 3 == 0:
        v -= 0.12                                                         # die Rillen
    col = pick(ctx.pal["antler"], v)
    if tag in ("tine", "tip") and r < 0.28:
        return _glow(ctx, mix(col, pick(ctx.pal["eye"], 0.9), 0.4), 0.45)
    return col


def _shaft(ctx: Ctx):
    v = 0.45 + _LIT[ctx.face] + _grain(ctx, 0.08)
    if ctx.face in ("west", "east", "top", "bottom") and (ctx.s // 2) % 7 == 0:
        v -= 0.14                                                         # Wicklungen
    return pick(ctx.pal["shaft"], v)


def _blade(ctx: Ctx):
    """Das Blatt des Jagdspießes: blank, mit einem Grat, es leuchtet wie Sturmlicht."""
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    edge = abs(rs - 0.5) * 2.0
    v = 0.86 - edge * 0.3 + _grain(ctx, 0.06)
    return _glow(ctx, pick(ctx.pal["blade"], v), 0.85)


def _horn(ctx: Ctx):
    """Das Jagdhorn des Jägers (die Reiter tragen keins): Elfenbein mit Silberringen."""
    if not _hunter(ctx):
        return None
    v = 0.55 + _LIT[ctx.face] + _grain(ctx, 0.06)
    if ctx.face in ("west", "east", "top", "bottom") and ctx.s % 4 == 0:
        return pick(ctx.pal["silver"], 0.55)
    return pick(ctx.pal["horn"], v)


def _horn_rim(ctx: Ctx):
    if not _hunter(ctx):
        return None
    if ctx.face == "front":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        rt = (ctx.t + 0.5) / max(ctx.h, 1)
        if 0.22 < rs < 0.78 and 0.22 < rt < 0.78:
            return pick(ctx.pal["hollow"], 0.5)                           # die Öffnung des Schallbechers
    return pick(ctx.pal["silver"], 0.55 + _LIT[ctx.face] + _grain(ctx, 0.08))


def _glove(ctx: Ctx):
    return pick(ctx.pal["glove"], 0.42 + _LIT[ctx.face] + _grain(ctx, 0.06))


def materials(variant: str) -> dict:
    return {"coat": _coat, "skull": _skull, "muzzle": _muzzle, "mist": _mist, "hoof": _hoof, "leather": _leather, "cloth": _cloth,
            "jerkin": _jerkin, "belt": _belt, "boot": _boot, "metal": _metal, "fur": _fur, "cloak": _cloak, "hood": _hood,
            "face": _face, "beard": _beard, "circlet": _circlet, "antler": _antler, "shaft": _shaft, "blade": _blade, "horn": _horn,
            "horn_rim": _horn_rim, "glove": _glove}
