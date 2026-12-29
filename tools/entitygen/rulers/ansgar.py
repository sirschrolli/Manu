"""
Graf Ansgar (Grafschaft Silberau, weißer Schwan auf Grün): schlank, aufrecht, das silberblonde Haar im Nacken gebunden, ein schmales,
ruhiges Gesicht. An den Schläfen seines Reifs stehen Schwanenflügel, über der rechten Schulter liegt ein silberner Schwanenflügel als
Schulterstück, um den Hals ein Kragen aus weißen Federn; dunkelgrüner Waffenrock mit Silberstickerei, der Umhang außen weiß wie
Gefieder, innen grün.

Waffen: zwei Silberklingen, schlank und leicht gebogen, die Parierstangen wie Schwingen. In der zweiten Phase reißt er Umhang und
Harnisch ab, sein Haar löst sich – dann tanzt er nur noch.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, shade
from . import paint as P
from .parts import SWAN, box, mirror, relief, sbox
from .paint import stops, tone
from .rig import skeleton

PALETTE = {
    "silver": stops("#2a313a", "#4c5662", "#77838f", "#a4b0bb", "#cdd6de", "#ecf1f5", "#ffffff"),
    "green": stops("#07180e", "#0e2918", "#174026", "#235a37", "#34774b", "#4f9767", "#79b98d"),
    "dark": stops("#080d0b", "#111a16", "#1c2a23", "#2a3d33", "#3c5446", "#567060"),
    "white": stops("#7c868c", "#a7b0b6", "#cbd2d7", "#e5eaed", "#f7f9fa", "#ffffff"),
    "gold": stops("#4b3a12", "#7c6424", "#ac913f", "#d3bb69", "#efdfa2"),
    "hair": stops("#62584d", "#8f8375", "#b9ad9c", "#d8cebe", "#ebe4d7", "#f8f4ec", "#ffffff"),
    "skin": stops("#54382e", "#83604f", "#ad8874", "#cfab97", "#e5c8b7", "#f3dfd3", "#fcf1ea"),
    "eye": stops("#060c0a", "#1c4a38", "#3f8a68", "#8cc9aa", "#f6faf8"),
    "blade": stops("#4d5966", "#7f8c99", "#aebac5", "#d6dee5", "#f3f7fa", "#ffffff"),
    "leather": stops("#0b0f0c", "#161c18", "#252d27", "#384239", "#505c50", "#707d6f"),
    "emerald": stops("#04301c", "#0a6238", "#1a9a5a", "#4ccf8a", "#a6f2c8", "#f0fff6"),
    "blood": stops("#2e0606", "#4f0c0b", "#771513", "#9c2320"),
    "linen": stops("#7f8580", "#a8aea8", "#cdd2cc", "#e8ebe6", "#f9faf8", "#ffffff"),
    "beak": stops("#5a2a08", "#9a4c10", "#d5761f", "#f4a34c"),
}
PALETTES = {"ansgar": PALETTE, "ansgar_broken": PALETTE}

FACE = (
    "hhhhhhhhhhhhhhhh",
    "hhhhhhhhhhhhhhhh",
    "hhhhSSShSSSShhhh",
    "hhhSSSSSSSSSShhh",
    "hhSSSSSSSSSSSShh",
    "hhSSSSSSSSSSSShh",
    "hsBBBBSSSSBBBBsh",
    "hsSSSddSSddSSSsh",
    "hsdwwipSSpiwwdsh",
    "hssdddsSSsdddssh",
    "hssSSssSSssSSssh",
    "hsdSSSdSSdSSSdsh",
    "hhsdSSSddSSSdshh",
    "hhssdSllllSdsshh",
    "hhhssdSddSdsshhh",
    "hhhhsssddssshhhh",
)

WHOLE = ("plate_chest", "ruff", "cape1", "plate_shoulder_r", "ponytail")
BROKEN = ("hair_free", "wrap_arm")


def quill(m: Model, bone: str, name: str, pivot, rot, ln: float, w: float, mat: str, thick: float = 0.36, axis: str = "x"):
    """Eine Feder nach oben (−y), an der Spitze schmaler; ``axis``: in welcher Richtung sie breit ist."""
    m.bone(name, bone, pivot=pivot, rotation=rot)
    a, b = (w / 2, thick / 2) if axis == "x" else (thick / 2, w / 2)
    box(m, name, -a, a, -ln * 0.8, 0, -b, b, mat)
    box(m, name, -a * 0.62, a * 0.62, -ln, -ln * 0.78, -b * 0.8, b * 0.8, mat)


def blade(m: Model, bone: str, length: float):
    """Eine schlanke, leicht gebogene Klinge mit Schwingen als Parierstange und einem Schwanenkopf am Knauf."""
    box(m, bone, -0.52, 0.52, -2.4, 2.6, -0.58, 0.58, "grip")
    box(m, bone, -0.62, 0.62, 2.5, 3.3, -0.7, 0.7, "silver")
    m.bone(bone + "_swan", bone, pivot=(0, 3.2, 0), rotation=(24, 0, 0))
    box(m, bone + "_swan", -0.45, 0.45, 0, 1.6, -0.5, 0.5, "swan_white")
    box(m, bone + "_swan", -0.5, 0.5, 1.2, 2.2, -1.2, 0.5, "swan_white")
    box(m, bone + "_swan", -0.3, 0.3, 1.5, 2.0, -2.0, -1.1, "beak")
    box(m, bone, -0.85, 0.85, -3.3, -2.3, -1.2, 1.2, "silver")
    for i, (r, ln) in enumerate(((52, 4.4), (72, 3.8), (94, 3.0))):
        for q in (-1, 1):
            quill(m, bone, f"{bone}_g{i}{'a' if q < 0 else 'b'}", (0, -2.8, q * 0.7), (-r * q, 0, 0), ln, 0.95, "silver_quill", 0.5, "z")
    n = 6
    seg = length / n
    prev = bone
    for i in range(n):
        b = f"{bone}_b{i}"
        m.bone(b, prev, pivot=(0, -3.2 if i == 0 else -seg + 0.06, 0), rotation=(0 if i == 0 else -2.6, 0, 0))
        w = 0.95 - 0.07 * i
        box(m, b, -0.27, 0.27, -seg, 0, -w, w * 0.8, "blade")
        box(m, b, -0.36, 0.36, -seg, 0, -0.1, 0.35, "fuller")
        prev = b
    m.bone(bone + "_tip", prev, pivot=(0, -seg + 0.05, 0), rotation=(-3, 0, 0))
    box(m, bone + "_tip", -0.24, 0.24, -1.1, 0, -0.5, 0.45, "blade")
    box(m, bone + "_tip", -0.2, 0.2, -2.0, -1.0, -0.2, 0.4, "blade")


def build() -> Model:
    m = Model("ansgar", 256, 256)
    m.tex_res = 2
    skeleton(m)

    # ================================================================== Wams
    box(m, "chest", -3.8, 3.8, -7, 0, -2.0, 2.0, "doublet", 0.02)
    box(m, "chest", -3.1, 3.1, -5.8, -2.2, -2.5, -1.9, "doublet_front")
    box(m, "chest", -2.2, 2.2, -7.9, -7, -1.7, 1.7, "collar")
    box(m, "belly", -3.2, 3.2, -4.8, 0.4, -1.9, 1.9, "doublet")
    box(m, "hips", -3.6, 3.6, -1.2, 1.8, -2.2, 2.2, "doublet")
    box(m, "neck", -1.3, 1.3, -1.7, 1.0, -1.3, 1.3, "skin")
    for y in (-6.2, -4.8, -3.4, -2.0):                                          # silberne Knöpfe
        box(m, "chest", -0.3, 0.3, y, y + 0.6, -2.75, -2.4, "button")

    # ================================================================== der Halbharnisch: polierte Brust mit Schwan
    m.bone("plate_chest", "chest")
    box(m, "plate_chest", -4.1, 4.1, -5.6, 0.2, -2.4, 2.4, "cuirass", 0.06)
    box(m, "plate_chest", -3.4, 3.4, -5.0, -0.2, -3.1, -2.3, "breast")
    relief(m, "plate_chest", SWAN, {"X": "swan_relief", "x": ("swan_dark", 0.22), "o": ("button", 0.4), "B": ("beak", 0.36)}, (0.2, -2.7, -3.1),
           px=0.37, depth=0.36)
    for i, (w, y) in enumerate(((3.65, 0.0), (3.5, 1.3))):
        box(m, "plate_chest", -w, w, y, y + 1.5, -2.3, 2.3, "lame")
    # Gürtel: schmal, Schnalle mit Smaragd, die Scheiden seiner Klingen
    box(m, "hips", -3.85, 3.85, -0.9, 0.3, -2.5, 2.5, "belt")
    box(m, "hips", -1.1, 1.1, -1.4, 0.8, -3.0, -2.4, "silver")
    box(m, "hips", -0.5, 0.5, -0.8, 0.2, -3.3, -2.9, "emerald")
    mirror(lambda s, sx: (
        m.bone(f"sheath_{s}", "hips", pivot=(4.2 * sx, -0.2, 0.4), rotation=(38, 6 * sx, -4 * sx)),
        box(m, f"sheath_{s}", -0.45, 0.45, -0.6, 11.0, -0.8, 0.8, "sheath"),
        box(m, f"sheath_{s}", -0.55, 0.55, -1.0, 0.6, -0.95, 0.95, "silver"),
        box(m, f"sheath_{s}", -0.5, 0.5, 10.4, 12.0, -0.7, 0.7, "silver"),
    ))

    # ================================================================== Federkragen
    m.bone("ruff", "chest", pivot=(0, -6.7, 0))
    box(m, "ruff", -4.3, 4.3, -0.9, 0.8, -0.6, 3.0, "down")
    mirror(lambda s, sx: (
        sbox(m, "ruff", sx, 1.7, 4.6, -0.8, 1.0, -3.0, 0.2, "down"),
        [quill(m, "ruff", f"rf_{s}{i}", ((1.6 + i * 1.0) * sx, 0.4, -2.5 + i * 0.9), (168 - 6 * i, 0, (16 + 13 * i) * -sx * -1.0), 3.0 + 0.2 * i, 1.3, "white_quill") for i in range(4)],
    ))
    box(m, "ruff", -0.9, 0.9, -0.4, 1.3, -3.3, -2.4, "silver")
    box(m, "ruff", -0.45, 0.45, 0.0, 0.9, -3.6, -3.2, "emerald")

    # ================================================================== Umhang: außen Gefieder, innen grün, unten lange Federn
    m.bone("cape1", "chest", pivot=(0, -6.0, 2.6), rotation=(6, 0, 0))
    box(m, "cape1", -4.6, 4.6, 0, 8.2, 0, 0.7, "cape")
    m.bone("cape2", "cape1", pivot=(0, 8.0, 0), rotation=(1, 0, 0))
    box(m, "cape2", -4.9, 4.9, 0, 7.4, 0.02, 0.68, "cape")
    relief(m, "cape2", SWAN, {"X": "embroidery", "x": ("embroidery_dark", 0.08), "o": None, "B": "embroidery"}, (0, 1.4, 0.7), px=0.5, depth=0.16,
           plane="back", sink=0.05)
    m.bone("cape3", "cape2", pivot=(0, 7.2, 0), rotation=(1, 0, 0))
    for i in range(6):
        w = 10.0 / 6
        x = -5.0 + i * w
        h = 3.4 + 1.6 * (1 - abs(i - 2.5) / 2.5) + 0.5 * hash01(33, i)
        box(m, "cape3", x, x + w, -0.1, h, -0.02 + (0.12 if i % 2 else 0), 0.62 + (0.12 if i % 2 else 0), "flight")

    # ================================================================== Waffenrock: lang, vorn und hinten geteilt
    for part in ("skirt_f", "skirt_b"):
        box(m, part, -3.3, 3.3, 0, 5.4, -0.32, 0.32, "tabard")
        for sx in (-1, 1):
            sbox(m, part + "2", sx, 0.25, 3.5, 0, 4.2, -0.33, 0.33, "tabard_low")
    mirror(lambda s, sx: (
        box(m, f"tasset_{s}", -0.32, 0.32, -0.4, 6.4, -2.6, 2.6, "tabard_side"),
    ))

    # ================================================================== Kopf
    m.cube("head", (-4, -8, -4), (8, 8, 8), {"front": "face", "*": "head"}, inflate=-0.6)
    box(m, "head", -0.5, 0.5, -4.3, -2.5, -4.1, -3.3, "nose_skin")
    mirror(lambda s, sx: (
        m.bone(f"brow_{s}", "head", pivot=(1.8 * sx, -4.75, -3.42), rotation=(0, 0, -5 * sx)),
        box(m, f"brow_{s}", -1.25, 1.25, -0.25, 0.22, -0.25, 0.2, "brow"),
        sbox(m, "head", sx, 3.3, 3.9, -4.6, -2.7, -0.8, 0.5, "ear"),
        sbox(m, "head", sx, 3.0, 3.95, -7.2, -0.8, -0.4, 3.0, "hair"),
        sbox(m, "head", sx, 2.7, 3.7, -7.2, -3.4, -3.6, -0.3, "hair"),
        m.bone(f"lock_{s}", "head", pivot=(3.25 * sx, -3.6, -3.0), rotation=(0, 0, -4 * sx)),
        box(m, f"lock_{s}", -0.4, 0.4, 0, 4.2, -0.45, 0.45, "hair"),
    ))
    box(m, "head", -3.55, 3.55, -7.75, -7.0, -3.5, 3.3, "hair")
    box(m, "head", -3.5, 3.5, -7.3, -0.8, 2.6, 3.8, "hair")
    m.bone("ponytail", "head", pivot=(0, -2.6, 3.6), rotation=(18, 0, 0))
    box(m, "ponytail", -0.95, 0.95, -0.6, 0.7, -0.6, 1.1, "silver")
    box(m, "ponytail", -1.3, 1.3, 0.6, 5.4, -0.5, 1.3, "hair")
    m.bone("ponytail2", "ponytail", pivot=(0, 5.2, 0.3), rotation=(-6, 0, 0))
    box(m, "ponytail2", -1.0, 1.0, 0, 4.6, -0.6, 0.8, "hair")
    m.bone("hair_free", "head", pivot=(0, -1.0, 3.1), rotation=(5, 0, 0))
    for i, (x, w, h) in enumerate(((-3.4, 1.8, 6.4), (-1.7, 1.8, 7.8), (0.0, 1.7, 7.0), (1.6, 1.8, 6.0))):
        box(m, "hair_free", x, x + w, -0.4, h * 0.55, -0.5 + 0.15 * (i % 2), 0.9 + 0.15 * (i % 2), "hair")
    m.bone("hair_free2", "hair_free", pivot=(0, 3.6, 0.1))
    for i, (x, w, h) in enumerate(((-3.2, 1.5, 6.4), (-1.6, 1.6, 7.8), (0.1, 1.4, 7.0), (1.7, 1.5, 6.0))):
        box(m, "hair_free2", x, x + w, -0.4, h * 0.5, -0.4 + 0.15 * (i % 2), 0.7 + 0.15 * (i % 2), "hair")
    # der Reif mit den Schwanenflügeln
    m.bone("crown", "head", pivot=(0, -5.9, 0))
    box(m, "crown", -3.6, 3.6, -0.6, 0.3, -3.85, -3.2, "circlet")
    for sx in (-1, 1):
        sbox(m, "crown", sx, 3.1, 3.75, -0.6, 0.3, -3.7, 3.7, "circlet")
    box(m, "crown", -3.6, 3.6, -0.6, 0.3, 3.1, 3.95, "circlet")
    box(m, "crown", -0.7, 0.7, -1.5, 0.6, -4.15, -3.5, "silver")
    box(m, "crown", -0.4, 0.4, -1.0, 0.0, -4.4, -4.05, "emerald")
    for sx, s in ((-1, "r"), (1, "l")):
        m.bone(f"wing_{s}", "crown", pivot=(3.9 * sx, -0.2, -1.4), rotation=(0, 10 * sx, 9 * sx))
        for i, (ln, r) in enumerate(((6.6, -24), (6.2, -40), (5.4, -56), (4.4, -72), (3.3, -90))):
            quill(m, f"wing_{s}", f"wq_{s}{i}", (0.12 * sx * (4 - i), 0.1 * i, 0.25 * i), (r, 0, 0), ln, 1.35, "crest_quill", 0.34, "z")
        box(m, f"wing_{s}", -0.4, 0.4, -0.9, 0.9, -0.8, 1.0, "silver")

    # ================================================================== Arme
    mirror(lambda s, sx: (
        m.cube(f"arm_{s}", (-1.5, -1.5, -1.5), (3, 7, 3), "sleeve", inflate=0.2),
        m.cube(f"forearm_{s}", (-1.5, -0.6, -1.5), (3, 6, 3), "sleeve_white", inflate=0.1),
        box(m, f"forearm_{s}", -1.8, 1.8, 1.0, 4.8, -1.8, 1.8, "vambrace"),
        box(m, f"forearm_{s}", -1.9, 1.9, -1.0, 0.9, -1.8, 2.1, "couter"),
        m.cube(f"hand_{s}", (-1.5, 0, -1.5), (3, 3, 3), "glove", inflate=0.02),
        box(m, f"hand_{s}", -1.75, 1.75, -0.6, 0.8, -1.75, 1.75, "glove_cuff"),
    ))
    m.bone("wrap_arm", "arm_l")
    box(m, "wrap_arm", -1.85, 1.85, 0.6, 3.6, -1.85, 1.85, "bandage")
    # rechts ein Schwanenflügel aus Silber als Schulterstück, links eine schlichte Platte
    m.bone("plate_shoulder_r", "shoulder_r")
    box(m, "plate_shoulder_r", -2.5, 1.9, -2.5, 0.0, -2.5, 2.5, "pauldron")
    for i, (ln, r) in enumerate(((7.4, 100), (7.0, 116), (6.2, 132), (5.2, 148), (4.0, 164))):
        quill(m, "plate_shoulder_r", f"sw{i}", (-2.3 - 0.12 * i, -1.7 + 0.5 * i, 1.5 - 0.55 * i), (-r, 0, 8), ln, 1.7, "silver_quill", 0.42, "z")
    box(m, "plate_shoulder_r", -2.9, -1.9, -2.2, 0.4, -1.8, 1.8, "silver")
    m.bone("plate_shoulder_l", "shoulder_l")
    box(m, "plate_shoulder_l", -1.8, 2.4, -2.3, 0.2, -2.4, 2.4, "pauldron")
    box(m, "plate_shoulder_l", -0.8, 2.6, 0.0, 1.6, -2.2, 2.2, "pauldron")

    # ================================================================== Beine: schlanke Reitstiefel mit Silberschienen
    mirror(lambda s, sx: (
        m.cube(f"thigh_{s}", (-1.5, -0.6, -1.5), (3, 7, 3), "hose", inflate=0.35),
        m.cube(f"shin_{s}", (-1.5, -0.6, -1.5), (3, 6, 3), "boot", inflate=0.2),
        box(m, f"shin_{s}", -1.95, 1.95, -1.9, -0.6, -1.95, 1.95, "boot_cuff"),
        box(m, f"shin_{s}", -1.45, 1.45, -1.5, 5.0, -2.2, -1.2, "greave"),
        box(m, f"foot_{s}", -1.55, 1.55, -0.7, 1.5, -1.7, 1.7, "boot"),
        box(m, f"foot_{s}", -1.45, 1.45, 0.2, 1.5, -3.7, -1.5, "boot"),
        box(m, f"foot_{s}", -1.0, 1.0, 0.6, 1.48, -4.5, -3.5, "greave"),
        box(m, f"foot_{s}", -0.25, 0.25, -0.5, 0.1, 1.6, 2.9, "silver"),
    ))

    # ================================================================== die beiden Silberklingen
    m.bone("sword_r", "weapon_r")
    blade(m, "sword_r", 19.0)
    m.bone("sword_l", "weapon_l")
    blade(m, "sword_l", 17.0)
    return m


# =============================================================================================
# Bemalen
# =============================================================================================

def _face(ctx: Ctx):
    p = P.Pos(ctx)
    c = FACE[min(15, int(p.v * 16))][min(15, int(p.u * 16))]
    pal = ctx.pal
    j = P.grain(ctx, 3) * 0.03
    if c == "h":
        return tone(pal["hair"], 0.5 + (hash01(ctx.s, 5) - 0.5) * 0.2 + j)
    if c == "B":
        return tone(pal["hair"], 0.2)
    if c == "w":
        return tone(pal["eye"], 0.97)
    if c == "i":
        return tone(pal["eye"], 0.5)
    if c == "p":
        return tone(pal["eye"], 0.05)
    if c == "l":
        return mix(tone(pal["skin"], 0.42), tone(pal["blood"], 0.95), 0.3)
    v = {"s": 0.6, "S": 0.72, "d": 0.47}[c] + P.curve(p, "front", 0.06) + j
    if ctx.params.get("broken") and ctx.s in (11, 12) and 9 < ctx.t < 13:
        return tone(pal["blood"], 0.7)
    return tone(pal["skin"], v)


def _vines(ctx: Ctx) -> float:
    """Silberne Ranken: gewundene Stiele mit Blättern."""
    x, y, z = ctx.world
    a = x if ctx.face in ("front", "back") else z
    s = math.sin(y * 0.75) * 1.0
    for off in (-2.1, 2.1):
        if abs(a - off - s * 0.7) < 0.27:
            return 1.0
        if abs(a - off + s * 0.9) < 0.6 and abs((y % 2.1) - 1.0) < 0.3:
            return 0.7
    return 0.0


def _doublet(key="green", base=0.44, vines=True):
    c = P.cloth(key, base, 0.08, 1.8)

    def paint(ctx: Ctx):
        col = c(ctx)
        if vines and ctx.face in P.SIDES:
            v = _vines(ctx)
            if v:
                p = P.Pos(ctx)
                col = mix(col, tone(ctx.pal["silver"], 0.6 + P.curve(p, ctx.face, 0.1)), v * 0.9)
        if ctx.params.get("broken"):
            n = P.n3(ctx, 0.55, 0.55, 0.55, 56)
            if n > 0.27:
                return tone(ctx.pal["linen"], 0.6 + P.grain(ctx, 57) * 0.1)          # aufgeschlitzt, das Hemd schaut hervor
            if P.n3(ctx, 0.8, 0.8, 0.8, 58) > 0.27:
                return mix(col, tone(ctx.pal["blood"], 0.7), 0.6)
        return col

    return paint


def _cape(ctx: Ctx):
    if ctx.face == "front":
        return P.cloth("green", 0.44, 0.15, 2.4)(ctx)
    return DOWN2(ctx)


def _flight(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face == "front":
        return P.cloth("green", 0.4, 0.1, 2.4)(ctx) if p.b > 1.0 else tone(ctx.pal["white"], 0.5)
    if ctx.face == "back":
        d = abs(p.u - 0.5) * p.w
        if p.b < 1.0 and d > p.w * 0.5 * (0.35 + 0.65 * p.b):
            return None
        v = 0.62 + (0.2 if d < p.px else 0.0) - d * 0.12 - (0.2 if p.l < p.px or p.r < p.px else 0) + (0.08 if (ctx.t + int(d * 2)) % 4 == 0 else 0.0)
        return tone(ctx.pal["white"], v)
    return tone(ctx.pal["white"], 0.4)


def _white_quill(key: str, base: float):
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        wide = p.w if p.w > 0.8 else p.w
        d = abs(p.u - 0.5) * wide
        v = base + (0.18 if d < p.px * 0.6 else 0.0) - d * 0.14 + (0.1 if (ctx.t + int(d / p.px)) % 4 == 0 else 0.0)
        if wide > 0.8 and (p.l < p.px or p.r < p.px):
            v -= 0.16
        return tone(ctx.pal[key], v + P.grain(ctx, 91) * 0.05)
    return paint


def _blade(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face in ("west", "east"):
        d = p.l if ctx.face == "east" else p.r
        v = 0.56 + (0.34 if d < p.px else 0.0) + P.n3(ctx, 0.7, 0.25, 0.7, 71) * 0.18 + P.grain(ctx, 72) * 0.04
        return tone(ctx.pal["blade"], v)
    return tone(ctx.pal["blade"], 0.95 if ctx.face == "front" else 0.55)


def _bandage(ctx: Ctx):
    v = 0.6 + (0.14 if ctx.t % 3 == 1 else -0.08 if ctx.t % 3 == 2 else 0.02) + P.grain(ctx, 48) * 0.06
    col = tone(ctx.pal["linen"], v)
    if P.n3(ctx, 0.8, 0.8, 0.8, 49) > 0.1:
        col = mix(col, tone(ctx.pal["blood"], 0.85), 0.75)
    return col


DOWN2 = P.feathers("white", None, 0.62, row=2.0, width=1.6, seed=92)


def materials(variant: str) -> dict:
    s = "silver"
    sil = P.plate(s, None, 0.58, worn=0.5)
    return {
        "skin": P.skin(base=0.62), "nose_skin": P.skin(base=0.7), "ear": P.skin(base=0.58), "face": _face, "head": P.hair("hair", 0.46, shine=0.22),
        "hair": P.hair("hair", 0.55, shine=0.22, wave=0.7), "brow": P.hair("hair", 0.2),
        "doublet": _doublet(), "doublet_front": _doublet(), "collar": P.cloth("green", 0.4, 0.06, hem=(("t", 0.5, s, 0.7),)), "button": P.gem("silver"),
        "cuirass": P.plate(s, None, 0.56, rnd=0.24, engrave=lambda p, c: 0.6 if p.edge() < 1.0 and p.edge() >= 0.5 else 0.0),
        "breast": P.plate("green", s, 0.42, rim=0.5, rnd=0.2, seed=27), "swan_relief": P.plate("white", None, 0.72, rnd=0.06), "swan_dark": P.plate("white", None, 0.45, rnd=0.05),
        "beak": P.plate("beak", None, 0.62), "lame": P.plate(s, "green", 0.58, trim_sides="b"), "belt": P.leather("leather", 0.4, studs=1.6, stud_key=s),
        "silver": sil, "emerald": P.gem("emerald"), "sheath": P.leather("green", 0.4, stitch="lr"),
        "down": P.feathers("white", None, 0.66, row=1.3, width=1.1, seed=94), "white_quill": _white_quill("white", 0.7), "crest_quill": _white_quill("white", 0.74),
        "silver_quill": _white_quill(s, 0.62), "swan_white": P.plate("white", None, 0.72), "cape": _cape, "flight": _flight,
        "embroidery": P.cloth("green", 0.56, 0.08, 2.4, weave=0.14), "embroidery_dark": P.cloth("green", 0.3, 0.08, 2.4, weave=0.1),
        "tabard": P.cloth("green", 0.46, 0.13, 2.1, hem=(("lr", 0.5, s, 0.62),)), "tabard_low": P.cloth("green", 0.42, 0.13, 2.1, hem=(("lr", 0.5, s, 0.62), ("b", 1.0, s, 0.62)), torn=1.6),
        "tabard_side": P.cloth("green", 0.4, 0.12, 2.1, hem=(("b", 1.0, s, 0.6),)),
        "circlet": P.band(s, 0.62, motif=lambda p, c: 0.7 if c.s % 4 == 1 and 0.3 < p.v < 0.7 else 0.0, motif_key="green"),
        "sleeve": P.cloth("green", 0.44, 0.12, 1.5), "sleeve_white": P.cloth("linen", 0.66, 0.12, 1.3), "vambrace": P.plate(s, "green", 0.58, trim_sides="tb", ridge=True),
        "couter": P.plate(s, None, 0.62), "glove": P.leather("white", 0.5), "glove_cuff": P.leather("white", 0.62, stitch="t"), "bandage": _bandage,
        "pauldron": P.plate(s, None, 0.6, rnd=0.2, engrave=lambda p, c: 0.6 if p.edge() < 1.0 and p.edge() >= 0.5 else 0.0),
        "hose": P.cloth("dark", 0.5, 0.08, 1.4), "boot": P.leather("leather", 0.44), "boot_cuff": P.leather("leather", 0.62, stitch="tb"), "greave": P.plate(s, None, 0.58, ridge=True),
        "grip": P.leather("green", 0.46), "blade": _blade, "fuller": P.plate("blade", None, 0.42, worn=0.2),
    }
