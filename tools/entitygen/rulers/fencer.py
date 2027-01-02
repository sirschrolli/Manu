"""
Der Fechter (seit 2.0): einer der vier Kämpfer unter den kleineren Herrschern. Schlank, elegant, immer in Bewegung – Rapier und Linkhand.

Kleidung nach Rang: 1 Wams mit geschlitzten Puffärmeln und Halskrause; 2 dazu ein leichter Brustharnisch und eine Halsberge; 3 ein
vergoldeter, gravierter Harnisch und ein Pelzkragen, bei Herzögen und Königen die große Schärpe mit Orden. Der Umhang hängt schräg über der
linken Schulter. In der zweiten Phase ist das Wams aufgerissen, das Hemd schaut hervor.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix
from . import lords, waffen
from . import paint as P
from .paint import tone
from .parts import box, mirror, sbox
from .rig import skeleton
from .waffen import octa, wrap

FACES = ("m1", "m4", "m6", "m8", "m3", "f1", "f2", "f5")
HAIR = ("short", "long", "tail", "curls", "bun", "bald")
BEARD = ("goat", "stache", "full")
CLASSES = {
    "breast2": (2, 2), "gorget2": (2, 3), "breast3": (3, 3), "collar3": (3, 3), "puff1_r": (1, 2), "puff1_l": (1, 2), "puff3_r": (3, 3), "puff3_l": (3, 3),
    "ruff": (1, 2),
}
REGAL = ("order",)
HELM = ("hat",)
WHOLE = ("breast2", "breast3", "collar3", "ruff", "gorget2", "order", "hat", "puff3_l", "puff1_l")
BROKEN = ("shirt", "wrap_arm")
#: gibt nach, wenn eine Waffe vorbeistreicht
LOOSE = ("hat", "ruff")


# =============================================================================================
# Rapier und Linkhand
# =============================================================================================

def _thin(m: Model, b: str, y0: float, ln: float, w0: float, w1: float, n: int, thick: float = 0.20):
    """Eine schmale Klinge mit Grat: breite, dünne Schneiden, in der Mitte ein kräftiger Rücken."""
    for i in range(n):
        t = i / (n - 1)
        lo, hi = y0 - ln * (i + 1) / n, y0 - ln * i / n
        half = w0 + (w1 - w0) * t if i < n - 1 else w1 * 0.55
        k = 0.004 * (i % 2)
        box(m, b, -0.055 - k, 0.055 + k, lo, hi, -half, half, "blade_edge")
        box(m, b, -thick * (1 - 0.45 * t) - k, thick * (1 - 0.45 * t) + k, lo, hi, -half * 0.45, half * 0.45, "blade")


def rapier(m: Model, w: str = "weapon_r"):
    """Das Rapier: eine lange, schmale Klinge, ein Glockengefäß mit Bügeln, die um die Faust greifen."""
    b = "rapier"
    m.bone(b, w)
    octa(m, b, -2.6, 2.6, 0.40, "grip_core", False)
    wrap(m, b, -2.2, 2.2, 0.54, "grip", "grip_core", 0.55)
    octa(m, b, 2.3, 2.65, 0.62, "trim")
    octa(m, b, 2.65, 3.6, 0.80, "trim_plate")
    octa(m, b, 3.6, 4.0, 0.42, "gem", False)
    octa(m, b, -3.05, -2.6, 1.30, "trim_plate")                                                    # die Glocke: zur Klinge hin weiter
    octa(m, b, -3.45, -3.0, 2.0, "shell")
    octa(m, b, -3.7, -3.4, 2.25, "trim")
    for d, s in ((-1, "a"), (1, "b")):                                                            # Parierstangen, in S-Form
        m.bone(f"quill_{s}", b, pivot=(0, -2.7, 1.1 * d), rotation=(12, 0, 0))
        box(m, f"quill_{s}", -0.22, 0.22, -0.22, 0.22, *sorted((0, 2.1 * d)), "trim")
        m.bone(f"quill2_{s}", f"quill_{s}", pivot=(0, 0, 2.0 * d), rotation=(22, 0, 0))
        box(m, f"quill2_{s}", -0.18, 0.18, -0.18, 0.18, *sorted((0, 1.2 * d)), "trim")
        box(m, f"quill2_{s}", -0.32, 0.32, -0.32, 0.32, *sorted((1.05 * d, 1.7 * d)), "trim_plate")
    m.bone("bow0", b, pivot=(0, -2.8, -1.7), rotation=(-14, 0, 0))                                 # der Bügel vor den Fingern
    box(m, "bow0", -0.20, 0.20, 0, 2.6, -0.2, 0.2, "trim")
    m.bone("bow1", "bow0", pivot=(0, 2.5, 0), rotation=(26, 0, 0))
    box(m, "bow1", -0.19, 0.19, 0, 2.4, -0.19, 0.19, "trim")
    m.bone("bow2", "bow1", pivot=(0, 2.3, 0), rotation=(42, 0, 0))
    box(m, "bow2", -0.18, 0.18, 0, 1.5, -0.18, 0.18, "trim")
    mirror(lambda s, sx: (                                                                        # Seitenbügel
        m.bone(f"side0_{s}", b, pivot=(1.6 * sx, -2.7, -0.4), rotation=(0, 0, 10 * sx)),
        box(m, f"side0_{s}", -0.17, 0.17, 0, 1.7, -0.17, 0.17, "trim"),
        m.bone(f"side1_{s}", f"side0_{s}", pivot=(0, 1.6, 0), rotation=(34, 0, 26 * sx)),
        box(m, f"side1_{s}", -0.16, 0.16, 0, 1.5, -0.16, 0.16, "trim"),
    ))
    box(m, b, -0.30, 0.30, -5.4, -3.6, -0.62, 0.62, "ricasso")
    _thin(m, b, -5.3, 21.6, 0.62, 0.24, 9)
    box(m, b, -0.04, 0.04, -27.8, -26.9, -0.07, 0.07, "blade_edge")


def dagger(m: Model, w: str = "weapon_l"):
    """Die Linkhand: ein langer Dolch mit einem Segel aus Stahl über den Fingern und weiten Parierstangen, die Klingen fangen."""
    b = "dagger"
    m.bone(b, w)
    octa(m, b, -2.3, 2.4, 0.38, "grip_core", False)
    wrap(m, b, -2.0, 2.0, 0.52, "grip", "grip_core", 0.55)
    octa(m, b, 2.1, 3.0, 0.70, "trim_plate")
    for d, s in ((-1, "a"), (1, "b")):
        m.bone(f"catch_{s}", b, pivot=(0, -2.5, 0), rotation=(16 * d, 0, 0))
        box(m, f"catch_{s}", -0.24, 0.24, -0.24, 0.24, *sorted((0, 3.0 * d)), "trim")
        box(m, f"catch_{s}", -0.36, 0.36, -0.36, 0.36, *sorted((2.8 * d, 3.4 * d)), "trim_plate")
    for i, (y, z, h) in enumerate(((-2.5, 2.1, 0.8), (-1.75, 1.75, 0.8), (-1.0, 1.35, 0.8), (-0.25, 0.95, 0.8), (0.5, 0.6, 0.8), (1.25, 0.34, 0.7))):
        m.bone(f"sail{i}", b, pivot=(0, y, -1.55 + 0.05 * i), rotation=(-4, 0, 0))                 # das Segel: nach unten schmaler
        box(m, f"sail{i}", -z * 0.72, z * 0.72, 0, h, -0.16, 0.16, "shell")
    box(m, b, -0.26, 0.26, -3.9, -2.6, -0.72, 0.72, "ricasso")
    _thin(m, b, -3.8, 10.6, 0.60, 0.22, 7)


# =============================================================================================
# Leib
# =============================================================================================

def build() -> Model:
    m = Model("fencer", 512, 256)
    m.tex_res = 2
    skeleton(m)

    # ================================================================== Wams
    box(m, "chest", -3.8, 3.8, -7, 0, -2.0, 2.0, "doublet", 0.02)
    box(m, "chest", -3.0, 3.0, -6.4, -0.4, -2.5, -1.9, "doublet_front")
    box(m, "chest", -2.1, 2.1, -7.9, -7, -1.7, 1.7, "collar")
    box(m, "belly", -3.2, 3.2, -4.8, 0.4, -1.9, 1.9, "doublet")
    box(m, "belly", -2.0, 2.0, -4.6, 0.6, -2.35, -1.8, "doublet_front")
    box(m, "hips", -3.6, 3.6, -1.2, 1.8, -2.2, 2.2, "doublet", 0.02)
    box(m, "neck", -1.3, 1.3, -1.7, 1.0, -1.3, 1.3, "skin")
    for y in (-6.0, -4.8, -3.6, -2.4, -1.2):
        box(m, "chest", -0.32, 0.32, y, y + 0.62, -2.8, -2.4, "trim_plate")
    for y in (-3.8, -2.6, -1.4):
        box(m, "belly", -0.30, 0.30, y, y + 0.6, -2.6, -2.2, "trim_plate")
    # Schulterwülste und Schöße
    mirror(lambda s, sx: (
        sbox(m, "chest", sx, 3.3, 4.5, -7.2, -5.9, -2.1, 2.1, "roll"),
        [sbox(m, "hips", sx, 0.2 + 1.35 * i, 1.45 + 1.35 * i, 1.0, 3.0, -2.5, -1.9, "tab") for i in range(3)],
        [sbox(m, "hips", sx, 0.2 + 1.35 * i, 1.45 + 1.35 * i, 1.0, 3.0, 1.9, 2.5, "tab") for i in range(3)],
    ))
    # das offene Hemd der zweiten Phase
    b = "shirt"
    m.bone(b, "chest")
    box(m, b, -2.2, 2.2, -7.3, 0.1, -2.7, -1.9, "shirt")
    mirror(lambda s, sx: (m.bone(f"lapel_{s}", b, pivot=(2.0 * sx, -3.6, -2.5), rotation=(0, 26 * sx, 4 * sx)), sbox(m, f"lapel_{s}", sx, -0.4, 1.8, -3.4, 3.2, -0.22, 0.22, "lapel")))

    # ================================================================== Klasse 2 und 3: Brustharnisch, Halsberge
    b = "breast2"
    m.bone(b, "chest")
    box(m, b, -4.0, 4.0, -6.0, 0.2, -2.35, 2.3, "cuirass2", 0.03)
    box(m, b, -3.2, 3.2, -5.6, -0.3, -3.1, -2.2, "breast2")
    box(m, b, -1.7, 1.7, -4.8, -0.6, -3.5, -2.9, "breast2")
    m.bone("gorget2", "chest")
    box(m, "gorget2", -2.9, 2.9, -7.9, -6.4, -2.5, 2.4, "gorget2")
    box(m, "gorget2", -2.0, 2.0, -6.6, -5.6, -2.9, -2.2, "gorget2")
    b = "breast3"
    m.bone(b, "chest")
    box(m, b, -4.1, 4.1, -6.2, 0.2, -2.45, 2.4, "cuirass3", 0.03)
    box(m, b, -3.3, 3.3, -5.7, -0.3, -3.2, -2.3, "breast3")
    m.cube(b, (-5, -8.0, -5.1), (10, 10, 3.0), "crest_enamel", inflate=-1.75)
    m.bone("collar3", "chest", pivot=(0, -7, 0))
    box(m, "collar3", -4.6, 4.6, -1.2, 0.7, -0.6, 3.1, "fur")
    mirror(lambda s, sx: (sbox(m, "collar3", sx, 1.8, 4.5, -1.0, 0.9, -2.7, -0.4, "fur"), sbox(m, "collar3", sx, 1.9, 3.7, 0.8, 3.2, -3.0, -2.2, "fur")))

    # ================================================================== Halskrause
    b = "ruff"
    m.bone(b, "chest", pivot=(0, -7.7, -0.1), rotation=(6, 0, 0))
    for i in range(12):                                                                          # Falten rundum
        q = f"ruff{i}"
        m.bone(q, b, rotation=(0, 30 * i + 15, 0))
        box(m, q, -0.95, 0.95, -0.55 + 0.03 * (i % 2), 0.55 + 0.03 * (i % 2), -3.7, -1.2, "ruff")
        box(m, q, -0.55, 0.55, -0.95, 0.95, -3.45, -1.6, "ruff_dark")

    # ================================================================== Schärpe und Orden (Herzöge und Könige)
    b = "order"
    m.bone(b, "chest", pivot=(0, -3.2, 0), rotation=(0, 0, -42))
    box(m, b, -5.4, 5.4, -0.95, 0.95, -3.62, 2.75, "sash")
    m.bone("star", "chest", pivot=(-1.9, -1.4, -3.65), rotation=(90, 0, 0))
    octa(m, "star", 0.0, 0.35, 1.25, "trim_plate")
    octa(m, "star", 0.3, 0.65, 0.62, "gem", False)

    # ================================================================== Gürtel, Schärpe um die Hüfte, Scheide
    box(m, "hips", -3.95, 3.95, -1.4, 0.2, -2.6, 2.6, "waist")
    box(m, "hips", -0.9, 0.9, -1.7, 0.4, -3.1, -2.5, "trim_plate")
    m.bone("sash1", "hips", pivot=(3.4, -0.3, 1.2), rotation=(4, 0, -7))
    box(m, "sash1", -0.5, 0.5, 0, 5.0, -1.1, 1.1, "waist")
    m.bone("sash2", "sash1", pivot=(0, 4.8, 0), rotation=(2, 0, 0))
    box(m, "sash2", -0.45, 0.45, 0, 3.4, -1.2, 1.2, "waist_end")
    m.bone("scabbard", "hips", pivot=(4.2, 0.3, 0.6), rotation=(44, 4, -6))
    box(m, "scabbard", -0.38, 0.38, -0.6, 13.4, -0.62, 0.62, "scabbard")
    box(m, "scabbard", -0.5, 0.5, -1.0, 0.5, -0.8, 0.8, "trim")
    box(m, "scabbard", -0.46, 0.46, 12.6, 14.4, -0.55, 0.55, "trim")
    for part in ("skirt_f", "skirt_b"):                                                           # kurze Schöße über der Pluderhose
        box(m, part, -2.6, 2.6, 0, 2.6, -0.32, 0.32, "tab_long")

    # ================================================================== Arme: geschlitzte Ärmel, Stulpen
    mirror(lambda s, sx: (
        m.cube(f"arm_{s}", (-1.5, -1.5, -1.5), (3, 7, 3), "sleeve", inflate=0.2),
        m.cube(f"forearm_{s}", (-1.5, -0.6, -1.5), (3, 6, 3), "sleeve", inflate=0.12),
        box(m, f"forearm_{s}", -1.95, 1.95, 2.0, 5.0, -1.95, 1.95, "cuff"),
        box(m, f"forearm_{s}", -2.05, 2.05, 1.7, 2.2, -2.05, 2.05, "cuff_edge"),
        m.cube(f"hand_{s}", (-1.5, 0, -1.5), (3, 3, 3), "glove", inflate=0.02),
        m.bone(f"puff1_{s}", f"shoulder_{s}"),
        sbox(m, f"puff1_{s}", sx, -1.8, 2.4, -2.0, 1.8, -2.4, 2.4, "puff"),
        sbox(m, f"puff1_{s}", sx, -1.4, 2.0, -2.4, 2.4, -2.0, 2.0, "puff"),
        sbox(m, f"puff1_{s}", sx, -1.2, 1.9, 2.3, 2.9, -1.95, 1.95, "roll"),
        m.bone(f"puff3_{s}", f"shoulder_{s}"),
        sbox(m, f"puff3_{s}", sx, -2.0, 2.8, -2.4, 1.4, -2.7, 2.7, "puff"),
        sbox(m, f"puff3_{s}", sx, -1.6, 2.3, -2.8, 2.2, -2.2, 2.2, "puff"),
        sbox(m, f"puff3_{s}", sx, -1.3, 2.5, 1.9, 2.7, -2.3, 2.3, "trim_plate"),
        sbox(m, f"puff3_{s}", sx, -1.2, 1.7, 2.5, 4.4, -1.85, 1.85, "puff"),
        sbox(m, f"puff3_{s}", sx, -2.2, 0.6, -3.2, -2.2, -2.0, 2.0, "wing"),
    ))
    m.bone("wrap_arm", "arm_l")
    box(m, "wrap_arm", -1.85, 1.85, 0.6, 3.6, -1.85, 1.85, "bandage")

    # ================================================================== Beine: Pluderhose, hohe Stulpenstiefel
    mirror(lambda s, sx: (
        m.cube(f"thigh_{s}", (-1.5, -0.6, -1.5), (3, 7, 3), "hose", inflate=0.3),
        box(m, f"thigh_{s}", -2.3, 2.3, -0.6, 3.4, -2.3, 2.3, "breeches"),
        box(m, f"thigh_{s}", -2.0, 2.0, 3.2, 4.2, -2.0, 2.0, "breeches"),
        box(m, f"thigh_{s}", -1.95, 1.95, 4.0, 4.5, -1.95, 1.95, "roll"),
        m.cube(f"shin_{s}", (-1.5, -0.6, -1.5), (3, 6, 3), "boot", inflate=0.2),
        box(m, f"shin_{s}", -2.25, 2.25, -2.2, 0.2, -2.25, 2.25, "boot_cuff"),
        box(m, f"foot_{s}", -1.6, 1.6, -0.7, 1.5, -1.75, 1.75, "boot"),
        box(m, f"foot_{s}", -1.5, 1.5, 0.2, 1.5, -3.8, -1.5, "boot"),
        box(m, f"foot_{s}", -0.7, 0.7, -0.5, 0.7, -2.3, -1.6, "trim_plate"),
        box(m, f"foot_{s}", -0.22, 0.22, -0.5, 0.0, 1.6, 2.8, "trim"),
    ))

    # ================================================================== Kopf, Haar, Krone, Umhang
    lords.faces(m, FACES)
    for h in HAIR:
        lords.HAIR[h](m)
    for h in BEARD:
        lords.BEARD[h](m)
    lords.crowns(m)
    lords.cape(m, y=-5.6, z=2.7, x=0.9, tilt=-4)
    m.bone("cord", "chest", pivot=(1.2, -5.2, -2.7), rotation=(0, 0, 30))                            # die Kordel, die ihn hält
    box(m, "cord", -4.2, 3.6, -0.28, 0.28, -0.3, 0.3, "trim")
    box(m, "cord", 2.6, 4.2, -0.9, 0.9, -0.5, 0.5, "trim_plate")
    # der Hut: ein weiches Barett mit Feder, schräg über der Krone
    b = "hat"
    m.bone(b, "head", pivot=(0, -7.0, 0.2), rotation=(-4, 0, 8))
    box(m, b, -4.7, 4.7, -1.5, 0.0, -4.5, 4.6, "beret")
    box(m, b, -4.2, 4.2, -2.5, -1.3, -4.0, 4.1, "beret")
    box(m, b, -3.0, 3.0, -3.0, -2.3, -2.8, 3.0, "beret")
    box(m, b, 3.5, 4.9, -2.0, -0.4, -1.6, 0.2, "trim_plate")
    for i, (r, ln, w, x) in enumerate(((16, 5.6, 1.5, 0.0), (34, 7.0, 1.7, 0.16), (52, 7.4, 1.6, -0.12), (70, 6.2, 1.3, 0.08))):
        q = f"feather{i}"
        m.bone(q, b, pivot=(4.4 + x, -1.2, -0.6), rotation=(-r, 0, 16))
        box(m, q, -0.26, 0.26, -ln * 0.7, 0.2, -w * 0.5, w * 0.5, "plume")
        box(m, q, -0.2, 0.2, -ln, -ln * 0.66, -w * 0.32, w * 0.32, "plume")

    rapier(m)
    dagger(m)
    return m


# =============================================================================================
# Bemalen
# =============================================================================================

def _brocade(p, ctx):
    """Granatäpfel im Stoff: versetzte Ovale mit Ranken."""
    x, y, z = ctx.world
    a = x if ctx.face in ("front", "back") else z
    r = math.floor(y / 3.2)
    u = ((a / 2.8 + (r % 2) * 0.5) % 1.0 - 0.5) * 2.8
    v = (y / 3.2 % 1.0 - 0.5) * 3.2
    d = math.hypot(u * 1.2, v * 0.9)
    if d < 0.42 or 0.85 < d < 1.15 and v > -0.8:
        return 0.75
    return 0.5 if abs(abs(u) - 1.25 + v * 0.1) < 0.18 else 0.0


def _doublet(base: float = 0.46):
    cloth = P.cloth("field", base, 0.07, 1.8, pattern=_brocade, pattern_key="trim")

    def paint(ctx: Ctx):
        col = cloth(ctx)
        if ctx.params.get("broken"):
            n = P.n3(ctx, 0.55, 0.55, 0.55, 56)
            if n > 0.27:
                return tone(ctx.pal["linen"], 0.66 + P.grain(ctx, 57) * 0.1)
            if P.n3(ctx, 0.8, 0.8, 0.8, 58) > 0.28:
                return mix(col, tone(ctx.pal["blood"], 0.45), 0.6)
        return col
    return paint


def _slashed(ctx: Ctx):
    """Geschlitzt: Aus den Schlitzen quillt das Futter in der Farbe des Wappentiers."""
    x, y, z = ctx.local
    a = x if ctx.face in ("front", "back", "top", "bottom") else z
    p = P.Pos(ctx)
    k = (a + 50) % 1.5
    if ctx.face in P.SIDES and k < 0.62 and 0.45 < p.t and 0.45 < p.b:
        return tone(ctx.pal["charge"], 0.62 - abs(k - 0.31) * 0.5 + P.grain(ctx, 31) * 0.06 + (0.5 - p.v) * 0.2)
    v = 0.48 + P.curve(p, ctx.face, 0.14) + (0.08 if 0.62 <= k < 0.95 else 0.0) + P.grain(ctx, 32) * 0.05 + {"top": 0.06, "bottom": -0.2}.get(ctx.face, 0.0)
    return tone(ctx.pal["field"], v)


def _shirt(ctx: Ctx):
    x, y, z = ctx.world
    p = P.Pos(ctx)
    if ctx.face == "front" and abs(x) < 1.5 - (y + 2.6) * 0.16 and y < 4.0:
        v = 0.62 + P.curve(p, "front", 0.08) - (0.12 if abs(x) < 0.3 else 0.0) + P.grain(ctx, 33) * 0.03
        return tone(ctx.pal["skin"], v)
    v = 0.62 + P.folds(ctx, 1.4, 34) * 0.1 + P.grain(ctx, 35) * 0.05
    col = tone(ctx.pal["linen"], v)
    if P.n3(ctx, 0.7, 0.7, 0.7, 36) > 0.2:
        col = mix(col, tone(ctx.pal["blood"], 0.55), 0.7)
    return col


def _ruff(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.74 + (0.16 if p.t < p.px or p.b < p.px else 0.0) - abs(p.u - 0.5) * 0.24 + P.grain(ctx, 37) * 0.04
    return tone(ctx.pal["linen"], v)


def _vines(p, c):
    x, y, z = c.world
    a = x if c.face in ("front", "back") else z
    k = abs(abs(a) - 2.0 - math.sin(y * 1.5) * 0.6)
    return 0.8 if k < 0.24 else (0.6 if k < 0.62 and (y * 1.0) % 1.6 < 0.5 else 0.0)


def _plume(ctx: Ctx):
    p = P.Pos(ctx)
    d = abs(p.u - 0.5) * p.w
    v = 0.60 + (0.16 if d < p.px * 0.7 else 0.0) - d * 0.2 + (0.10 if (ctx.t + int(d * 2)) % 3 == 0 else 0.0) + (hash01(ctx.u, ctx.v // 2, 5) - 0.5) * 0.1
    return tone(ctx.pal["charge"], v)


def materials(broken: bool) -> dict:
    s = "steel"
    lining = P.cloth("charge", 0.44, 0.14, 2.6)
    return lords.common_materials() | {
        "cape": lords.cape_paint(-5.6, x=0.9, torn=0.0, inner=lining), "cape_low": lords.cape_paint(-5.6, x=0.9, torn=2.4, inner=lining),
        "doublet": _doublet(), "doublet_front": _doublet(0.52), "collar": P.cloth("field", 0.42, 0.06, 2.0, hem=(("t", 0.5, "trim", 0.7),)), "lapel": _doublet(0.5),
        "roll": P.cloth("charge", 0.54, 0.1, 1.2, hem=(("tb", 0.5, "trim", 0.6),)), "tab": P.cloth("field", 0.46, 0.05, 2.0, hem=(("lrb", 0.5, "trim", 0.6),)),
        "tab_long": P.cloth("field", 0.42, 0.08, 2.0, hem=(("lrb", 0.5, "trim", 0.6),)), "shirt": _shirt, "trim_plate": P.plate("trim", None, 0.58, rnd=0.2, worn=0.4),
        "cuirass2": P.plate(s, None, 0.5, rnd=0.22, worn=0.5), "breast2": P.plate(s, None, 0.58, rnd=0.2, ridge=True, worn=0.5), "gorget2": P.plate(s, "trim", 0.54, trim_sides="tb"),
        "cuirass3": P.plate(s, "trim", 0.46, engrave=_vines, engrave_key="trim"), "breast3": P.plate(s, "trim", 0.54, engrave=_vines, engrave_key="trim", trim_sides="tb"),
        "crest_enamel": lords.crest(-3.25, 3.25, -8.0 + 1.75 + 4.6, 2.0 - 1.75 + 4.6, 0.25, 0.75, base=0.56, metal=True, faces=("front",), under=P.plate("trim", None, 0.5)),
        "fur": P.fur("fur", None, 0.52, length=1.8, seed=72), "ruff": _ruff, "ruff_dark": P.cloth("linen", 0.46, 0.05, 1.2), "sash": P.cloth("charge", 0.54, 0.1, 2.0, hem=(("tb", 0.5, "trim", 0.62),)),
        "waist": P.cloth("charge", 0.5, 0.16, 1.2), "waist_end": P.cloth("charge", 0.5, 0.16, 1.4, hem=(("b", 1.0, "trim", 0.62),), torn=1.4), "scabbard": P.leather("hide", 0.36, stitch="lr"),
        "sleeve": P.cloth("linen", 0.62, 0.13, 1.3), "cuff": P.leather("leather", 0.46, stitch="b"), "cuff_edge": P.band("trim", 0.58), "glove": P.leather("leather", 0.42), "puff": _slashed,
        "wing": P.cloth("field", 0.5, 0.06, 1.6, hem=(("lrb", 0.5, "trim", 0.62),)), "hose": P.cloth("under", 0.5, 0.08, 1.4), "breeches": _slashed, "boot": P.leather("hide", 0.40), "boot_cuff": P.leather("hide", 0.54, stitch="tb"),
        "beret": P.cloth("field", 0.46, 0.12, 2.2), "plume": _plume,
        "grip": P.leather("hide", 0.5), "grip_core": P.leather("hide", 0.22), "shell": P.plate(s, "trim", 0.56, rnd=0.1), "ricasso": P.plate("blade", None, 0.5, rnd=0.1),
        "blade": waffen.side("blade", 0.52, "x"), "blade_edge": waffen.edge("blade", 0.92),
    }


__all__ = ["build", "materials"]
