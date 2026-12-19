"""
Knochenrufer (3.2.11, Gruft): ein Gerippe, das einmal ein Totenbeschwörer war – hager und groß, in einer zerschlissenen Kutte aus
schwarzviolettem Tuch mit tiefer Kapuze, vorn offen, sodass Rippen und Wirbelsäule zu sehen sind. Im Schatten der Kapuze ein
Schädel mit violett glühenden Augen, um den Hals eine Kette aus Fingerknochen. In der Rechten ein krummer Knochenstab, oben ein
Schädel, in dem ein Seelenfeuer flackert. Von den Ärmeln hängen Fetzen.

Knochen-Namen werden in BoneCallerModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "bone_caller": {
        "bone": ramp("#3a3428", "#f4ecd2", steps=8),
        "robe": ramp("#08060c", "#5a3e74", steps=8, hue_shift=0.02),
        "trim": ramp("#1a1008", "#a0804a", steps=6),
        "eye": ramp("#3a0a5a", "#f0d0ff", steps=7),
        "soul": ramp("#0a2a4a", "#d8f4ff", steps=7),
        "void": ramp("#030204", "#1c1424", steps=4),
        "wood": ramp("#14100c", "#8a7660", steps=6),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("bone_caller", 128, 128)
    m.tex_res = 2

    m.bone("body", pivot=(0, 11.0, 0))
    m.cube("body", (-2.5, -2.0, -1.5), (5.0, 3.0, 3.0), "pelvis")
    m.bone("chest", "body", pivot=(0, -2.0, 0), rotation=(6, 0, 0))
    m.cube("chest", (-0.75, -10.0, -0.5), (1.5, 10.0, 1.5), "bone")             # Wirbelsäule
    m.cube("chest", (-3.5, -10.0, -2.0), (7.0, 6.5, 3.5), "ribs")
    # die Kutte über Schultern und Rücken, vorn offen
    m.cube("chest", (-4.5, -11.0, -2.6), (9.0, 2.5, 5.2), "robe", tag="mantle")
    m.cube("chest", (-4.5, -9.0, 1.2), (9.0, 9.5, 1.4), "robe", tag="back")
    m.cube("chest", (-4.5, -9.0, -2.4), (1.6, 9.5, 3.8), "robe", tag="side")
    m.cube("chest", (2.9, -9.0, -2.4), (1.6, 9.5, 3.8), "robe", tag="side")
    m.cube("chest", (-3.0, -9.6, -2.8), (6.0, 1.0, 0.6), "bead")                  # Kette aus Fingerknochen
    m.bone("head", "chest", pivot=(0, -11.0, 0))
    m.cube("head", (-3.0, -7.0, -3.4), (6.0, 6.5, 6.0), "skull")
    m.cube("head", (-2.4, -0.8, -3.2), (4.8, 1.6, 3.6), "jaw")
    # die Kapuze, tief ins Gesicht gezogen
    m.cube("head", (-4.0, -8.2, -3.6), (8.0, 1.4, 8.0), "robe", tag="hood")
    m.cube("head", (-4.0, -7.0, -2.8), (1.0, 7.0, 7.2), "robe", tag="hood")
    m.cube("head", (3.0, -7.0, -2.8), (1.0, 7.0, 7.2), "robe", tag="hood")
    m.cube("head", (-4.0, -7.0, 3.4), (8.0, 7.5, 1.0), "robe", tag="hood")
    m.bone("hood_tip", "head", pivot=(0, -7.6, 4.0), rotation=(24, 0, 0))
    m.cube("hood_tip", (-2.0, -0.5, 0), (4.0, 2.0, 3.0), "robe", tag="hood")
    # Arme: Knochen, weite Ärmel bis zum Ellbogen
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        # (der rechte Arm hält den Stab vor sich: etwas nach vorn, der Unterarm angewinkelt)
        m.bone(arm, "chest", pivot=(5.0 * sx, -9.0, 0), rotation=(-18 if sx < 0 else 0, 0, 18 if sx < 0 else -6))
        m.cube(arm, (-0.75, -0.5, -0.75), (1.5, 6.5, 1.5), "bone")
        m.cube(arm, (-2.0, -1.5, -2.0), (4.0, 6.0, 4.0), "robe", tag="sleeve")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 6.0, 0), rotation=(-22 if sx < 0 else -14, 0, 0))
        m.cube(fore, (-0.7, 0, -0.7), (1.4, 6.0, 1.4), "bone")
        m.cube(fore, (-1.3, 5.6, -1.4), (2.6, 2.2, 2.4), "bone", tag="hand")
        m.bone(f"{side}_rag", arm, pivot=(0, 4.5, 2.0), rotation=(12, 0, 0))
        m.cube(f"{side}_rag", (-1.8, 0, 0), (3.6, 5.0, 0.4), "robe", tag="rag")
    # der Knochenstab in der Rechten: senkrecht, oben ein Schädel mit Seelenfeuer
    # (Drehung gegen Arm und Unterarm: der Stab steht senkrecht)
    m.bone("staff", "right_forearm", pivot=(0, 6.8, -0.4), rotation=(40, 0, -18))
    m.cube("staff", (-0.6, -20.0, -0.6), (1.2, 26.0, 1.2), "staff")
    m.cube("staff", (-0.9, -16.0, -0.9), (1.8, 1.2, 1.8), "bone")                 # Knochenring
    m.cube("staff", (-2.0, -24.0, -2.0), (4.0, 4.0, 4.0), "staff_skull")
    m.bone("soul", "staff", pivot=(0, -22.0, 0))
    m.cube("soul", (-1.2, -1.2, -1.2), (2.4, 2.4, 2.4), "soul")
    # die Kutte unten, und die Beine darin
    m.bone("robe", "body", pivot=(0, -0.5, 0))
    m.cube("robe", (-4.0, 0, -2.6), (8.0, 11.0, 5.2), "robe", tag="skirt")
    m.cube("robe", (-4.4, 10.0, -3.0), (8.8, 3.5, 6.0), "robe", tag="hem")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(1.6 * sx, 1.0, 0))
        m.cube(leg, (-0.75, 0, -0.75), (1.5, 12.0, 1.5), "bone")
        m.cube(leg, (-1.1, 11.6, -2.6), (2.2, 1.4, 3.6), "bone", tag="foot")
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


def _bone(ctx: Ctx):
    v = 0.62 + _LIT[ctx.face] + _n(ctx, 0.9, 51) * 0.12 - rel_y(ctx) * 0.06
    if ctx.cube.tag == "hand" and ctx.face in ("front", "back") and ctx.s % 2 == 1 and rel_y(ctx) > 0.45:
        v -= 0.3                                                                 # Finger
    return pick(ctx.pal["bone"], v)


def _pelvis(ctx: Ctx):
    if ctx.face == "front" and abs(ctx.s - ctx.w / 2 + 0.5) < 1.5 and rel_y(ctx) > 0.4:
        return pick(ctx.pal["void"], 0.3)
    return _bone(ctx)


def _ribs(ctx: Ctx):
    """Der Brustkorb: Rippenbögen, dazwischen Dunkel; das Brustbein in der Mitte."""
    face, s, t, w = ctx.face, ctx.s, ctx.t, ctx.w
    if face in ("front", "west", "east"):
        if face == "front" and abs(s - w / 2 + 0.5) < 1:
            return pick(ctx.pal["bone"], 0.7 + _LIT[face])                       # Brustbein
        if t % 3 == 0:
            return pick(ctx.pal["bone"], 0.66 + _LIT[face] - rel_y(ctx) * 0.1)
        return pick(ctx.pal["void"], 0.4)
    if face == "back":
        return pick(ctx.pal["void"], 0.3)
    return pick(ctx.pal["bone"], 0.55 + _LIT[face])


def _skull(ctx: Ctx):
    """Der Schädel im Schatten der Kapuze: tiefe Augenhöhlen mit violetter Glut, ein Nasenloch, Zähne."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        for ex in (w * 0.28, w * 0.72 - 1):
            if abs(s - ex) <= 1.5 and int(h * 0.4) <= t <= int(h * 0.4) + 2:
                if abs(s - ex) <= 0.5 and t == int(h * 0.4) + 1:
                    return _glow(ctx, pick(ctx.pal["eye"], 0.96))
                if abs(s - ex) <= 1.0:
                    return _glow(ctx, pick(ctx.pal["eye"], 0.45), 0.5)
                return pick(ctx.pal["void"], 0.2)
        if t == int(h * 0.62) and s in (w // 2 - 1, w // 2):
            return pick(ctx.pal["void"], 0.2)
        if t >= h - 2 and s % 2 == 0 and 2 <= s <= w - 3:
            return pick(ctx.pal["bone"], 0.82)
        if t >= h - 2:
            return pick(ctx.pal["void"], 0.3)
        return pick(ctx.pal["bone"], 0.54 - (0.1 if t < 3 else 0.0))             # im Schatten der Kapuze dunkler
    return pick(ctx.pal["bone"], 0.5 + _LIT[face])


def _jaw(ctx: Ctx):
    if ctx.face == "front" and ctx.t == 0 and ctx.s % 2 == 1:
        return pick(ctx.pal["bone"], 0.85)
    return pick(ctx.pal["bone"], 0.5 + _LIT[ctx.face])


def _robe(ctx: Ctx):
    """Schwarzviolettes Tuch mit verblasster Goldborte, unten und an den Ärmeln zerfetzt."""
    face, tag = ctx.face, ctx.cube.tag
    r = rel_y(ctx)
    if tag in ("hem", "rag") and face in ("front", "back", "west", "east") and r > 0.35:
        if hash01(ctx.s, face, tag, "fray") < (r - 0.35) * 1.6:
            return None
    if tag == "sleeve" and face in ("front", "back", "west", "east") and r > 0.7:
        if hash01(ctx.s, face, "sleeve") < (r - 0.7) * 3.0:
            return None
    if tag == "sleeve" and face == "bottom":
        return None                                                              # offen: der Arm schaut heraus
    v = 0.32 + _LIT[face] + _n(ctx, 0.5, 52) * 0.12 + (0.05 if (ctx.s // 2) % 2 else 0.0) - r * 0.06
    if tag == "hood" and face in ("west", "east"):
        v -= 0.06
    col = pick(ctx.pal["robe"], v)
    # die Borte: an der Kapuzenkante und am Saum
    if (tag == "hem" and 0.1 < r < 0.28) or (tag == "mantle" and face == "front" and ctx.t == ctx.h - 1):
        return pick(ctx.pal["trim"], 0.42 + _n(ctx, 1.0, 53) * 0.25)
    return col


def _bead(ctx: Ctx):
    if ctx.s % 2 == 0:
        return pick(ctx.pal["bone"], 0.7 + _LIT[ctx.face])
    return pick(ctx.pal["trim"], 0.3)


def _staff(ctx: Ctx):
    """Der Stab: knotiger, gebleichter Knochen – Ringe aus Wülsten, dazwischen Risse."""
    lx, ly, lz = ctx.local
    v = 0.48 + _LIT[ctx.face] + (0.14 if int(ly * 1.5) % 5 == 0 else 0.0) + _n(ctx, 1.4, 54) * 0.1
    return pick(ctx.pal["bone"], v)


def _staff_skull(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        if t in (2, 3) and s in (1, 2, 5, 6):
            return _glow(ctx, pick(ctx.pal["soul"], 0.9 if t == 3 else 0.6), 0.85)
        if t >= 6 and s % 2 == 0:
            return pick(ctx.pal["bone"], 0.85)
    return pick(ctx.pal["bone"], 0.58 + _LIT[face] + _n(ctx, 1.2, 55) * 0.1)


def _soul(ctx: Ctx):
    return _glow(ctx, pick(ctx.pal["soul"], 0.7 + hash01(ctx.u, ctx.v) * 0.3))


def materials(variant: str) -> dict:
    return {"bone": _bone, "pelvis": _pelvis, "ribs": _ribs, "skull": _skull, "jaw": _jaw, "robe": _robe, "bead": _bead,
            "staff": _staff, "staff_skull": _staff_skull, "soul": _soul}
