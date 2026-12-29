"""
Herzogin Morwen (Herzogtum Rabenstein, schwarzer Rabe auf Rot): groß, schmal und bleich, das schwarze Haar bis zur Hüfte mit einer
weißen Strähne. Hinter ihrem Kopf steht ein Fächer aus Rabenfedern, die Schultern liegen unter Gefieder, der Umhang endet in langen
Schwungfedern (innen blutrot). Ein geschwärztes Mieder mit roten Kanten, ein geschlitztes Kleid, hohe Stiefel, Panzerhandschuhe mit
Krallen. Auf der Stirn ein dunkler Reif mit Schwingen und einem Granat.

Waffe: die Rabensense – oben am Schaft sitzt ein stählerner Rabenkopf, sein Schnabel ist das lange, gebogene Blatt. In der zweiten
Phase zerreißt der Federmantel (die Federn fliegen als Raben davon), das Haar löst sich, die Schultern sind frei.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, shade
from . import paint as P
from .parts import RAVEN, box, mirror, relief, sbox
from .paint import stops, tone
from .rig import skeleton

PALETTE = {
    "feather": stops("#07070a", "#111118", "#1d1d28", "#2c2d3c", "#3f4255", "#5a5e76", "#80869f"),
    "sheen": stops("#0f1538", "#212a68", "#3e3c9a", "#6456bf", "#9684e2"),
    "black": stops("#08070a", "#131116", "#211d25", "#312b36", "#443b4c", "#5c5167", "#7c6f88"),
    "red": stops("#1f0306", "#3a060b", "#5a0c13", "#80141d", "#a5232b", "#c8413f", "#e27060"),
    "steel": stops("#0b0c10", "#15171d", "#22252d", "#333741", "#484e5a", "#666d7b", "#9098a6", "#c4cad4"),
    "edge": stops("#5a616e", "#8a93a1", "#b8c0cb", "#dfe4ea", "#ffffff"),
    "silver": stops("#1f2228", "#393e47", "#5b626d", "#848c98", "#b0b7c1", "#d9dee4", "#f8fafb"),
    "hair": stops("#050407", "#0b0a0f", "#141219", "#201d28", "#312c3d", "#494259", "#6d6484"),
    "white": stops("#8d8a94", "#b5b2bb", "#d6d4da", "#efeef1", "#ffffff"),
    "skin": stops("#5a3a3c", "#8a6262", "#b58e8a", "#d6b4ac", "#ead0c8", "#f6e4dd", "#fdf4ef"),
    "lip": stops("#3e060c", "#6e0f18", "#9c1f27", "#c4433f"),
    "eye": stops("#0a0608", "#4a1210", "#a03820", "#e08a40", "#fbf3ee"),
    "garnet": stops("#26020a", "#5c0614", "#a01222", "#dc2c36", "#ff7a6e", "#ffe0d4"),
    "leather": stops("#070608", "#110f13", "#1d1a20", "#2c2730", "#3f3844", "#574e5d"),
    "blood": stops("#2e0606", "#4f0c0b", "#771513", "#9c2320"),
    "linen": stops("#6b6353", "#968c78", "#beb49e", "#ddd5c2", "#f0eadb"),
}
PALETTES = {"morwen": PALETTE, "morwen_broken": PALETTE}

#: ihr Gesicht: h Haar, W weiße Strähne, s/S/d/D Haut, B Brauen, k Lidstrich, w/i/p Auge, l/L Lippen, r Wange
FACE = (
    "hhhhhhhhhhhhhhWh",
    "hhhhhhShhhhhhhWh",
    "hhhsSSSSSSSshhWh",
    "hhsSSSSSSSSSshWh",
    "hhSSSSSSSSSSSsWh",
    "hhSSSSSSSSSSSSWh",
    "hsBBBSSSSSSBBBsh",
    "hsSBBBdSSdBBBSsh",
    "hskkkkSSSSkkkksh",
    "hskwipkSSkpiwksh",
    "hssdddsSSsdddssh",
    "hsrrsSSddSSsrrsh",
    "hhsrSSSddSSSrshh",
    "hhssSSLllLSSsshh",
    "hhhssSSddSSsshhh",
    "hhhhsssddssshhhh",
)

WHOLE = ("mantle", "cape1", "plate_shoulder_r", "plate_shoulder_l", "hair_tied")
BROKEN = ("hair_loose", "torn_cape")


def feather(m: Model, bone: str, name: str, pivot, rot, length: float, width: float, mat="quill", thick: float = 0.34, bend: float = 10.0,
            tip: float = 0.55):
    """Eine lange Feder aus zwei Gliedern, nach oben (−y), zur Spitze schmaler und leicht gebogen."""
    m.bone(name, bone, pivot=pivot, rotation=rot)
    a = length * 0.58
    box(m, name, -width / 2, width / 2, -a, 0, -thick / 2, thick / 2, mat)
    m.bone(name + "t", name, pivot=(0, -a + 0.1, 0), rotation=(bend, 0, 0))
    box(m, name + "t", -width * 0.42, width * 0.42, -(length - a) * 0.62, 0, -thick / 2, thick / 2, mat)
    box(m, name + "t", -width * 0.42 * tip, width * 0.42 * tip, -(length - a), -(length - a) * 0.6, -thick / 2, thick / 2, "quill_tip")


def build() -> Model:
    m = Model("morwen", 256, 256)
    m.tex_res = 2
    skeleton(m)

    # ================================================================== Leib, Mieder
    box(m, "chest", -3.6, 3.6, -7, 0, -2, 2, "bodice", 0.02)
    box(m, "chest", -3.1, 3.1, -5.4, -2.3, -2.95, -1.9, "bust")
    box(m, "chest", -2.6, 2.6, -4.9, -3.0, -3.35, -2.8, "bust")
    box(m, "chest", -2.2, 2.2, -7.9, -7, -1.6, 1.6, "skin")
    box(m, "belly", -3.05, 3.05, -4.8, 0.4, -1.8, 1.8, "corset")
    box(m, "belly", -0.55, 0.55, -4.6, 0.2, -2.15, -1.7, "busk")
    box(m, "belly", -3.35, 3.35, -4.9, -4.1, -2.1, 2.1, "trim_red")
    box(m, "hips", -3.7, 3.7, -1.2, 1.8, -2.3, 2.3, "gown", 0.05)
    box(m, "neck", -1.25, 1.25, -1.7, 1.0, -1.25, 1.25, "skin")
    # Rippen aus Stahl auf dem Mieder, darüber das Rabenmedaillon
    mirror(lambda s, sx: (
        sbox(m, "chest", sx, 2.5, 3.8, -6.4, -0.2, -2.3, 2.3, "rib"),
        m.bone(f"rib_{s}", "belly", pivot=(2.9 * sx, -4.2, -1.7), rotation=(0, 0, 14 * sx)),
        box(m, f"rib_{s}", -0.35, 0.35, 0, 4.3, -0.45, 0.35, "rib_thin"),
    ))
    box(m, "chest", -3.0, 3.0, -7.4, -6.5, -2.5, 2.4, "collar")
    box(m, "chest", -0.8, 0.8, -7.0, -5.2, -3.0, -2.3, "medal")
    box(m, "chest", -0.42, 0.42, -6.5, -5.7, -3.3, -2.9, "garnet")
    # der Gürtel: eine Kette mit dem Raben auf rotem Grund
    box(m, "hips", -3.95, 3.95, -1.0, -0.1, -2.6, 2.6, "chain")
    box(m, "hips", -2.2, 2.2, -2.2, 2.2, -3.2, -2.5, "shieldlet")
    relief(m, "hips", RAVEN, {"X": "raven_relief", "x": ("raven_relief", 0.12), "o": ("garnet", 0.3), "B": ("beak", 0.3)}, (0.1, 0.0, -3.2),
           px=0.25, depth=0.26)

    # ================================================================== das Kleid: vorn geschlitzt, die Säume laufen in Federn aus
    def strips(bone, x0, x1, y1, z, count, mat, seed, long=1.6):
        w = (x1 - x0) / count
        for i in range(count):
            h = 0.6 + long * hash01(seed, i)
            box(m, bone, x0 + i * w, x0 + (i + 1) * w, y1 - 0.05, y1 + h, z - 0.28, z + 0.28, mat)

    for part, wide in (("skirt_f", 3.5), ("skirt_b", 3.7)):
        box(m, part, -wide, wide, 0, 5.4, -0.32, 0.32, "gown_panel" if part == "skirt_b" else "gown_front")
        if part == "skirt_b":
            box(m, "skirt_b2", -4.0, 4.0, 0, 5.4, -0.34, 0.34, "gown_panel")
            strips("skirt_b2", -4.0, 4.0, 5.4, 0, 6, "hem_feather", 11, 2.0)
        else:
            sbox(m, "skirt_f2", -1, 0.5, 3.7, 0, 5.2, -0.33, 0.33, "gown_front")
            sbox(m, "skirt_f2", 1, 0.5, 3.7, 0, 5.2, -0.33, 0.33, "gown_front")
            strips("skirt_f2", -3.7, -0.5, 5.2, 0, 3, "hem_feather", 12)
            strips("skirt_f2", 0.5, 3.7, 5.2, 0, 3, "hem_feather", 13)
    mirror(lambda s, sx: (
        box(m, f"tasset_{s}", -0.35, 0.35, -0.6, 6.0, -3.0, 3.0, "gown_side"),
        m.bone(f"side_{s}", f"tasset_{s}", pivot=(0, 5.8, 0), rotation=(0, 0, 3 * sx)),
        box(m, f"side_{s}", -0.33, 0.33, 0, 3.6, -3.1, 3.1, "gown_side"),
        [box(m, f"side_{s}", -0.3, 0.3, 3.5, 4.4 + 1.8 * hash01(21, i, sx), -3.1 + i * 1.55, -1.55 + i * 1.55, "hem_feather") for i in range(4)],
    ))

    # ================================================================== Federmantel: Kragenfächer, Schultern, Umhang
    m.bone("mantle", "chest", pivot=(0, -6.6, 1.2))
    box(m, "mantle", -4.4, 4.4, -0.9, 1.6, 0.2, 2.2, "down")
    mirror(lambda s, sx: sbox(m, "mantle", sx, 2.6, 5.4, -0.8, 1.4, -2.9, 1.0, "down"))
    n = 9
    for i in range(n):
        t = (i - (n - 1) / 2) / ((n - 1) / 2)                       # −1 … 1
        ang = t * 62
        ln = 10.4 - 3.4 * abs(t) ** 1.5 + (0.7 if i % 2 else 0)
        feather(m, "mantle", f"fan{i}", (t * 4.0, -0.2, 1.9 - 0.9 * abs(t) - (0.18 if i % 2 else 0)), (-17 + 5 * abs(t), -t * 24, ang), ln, 2.1)
    for i in range(n - 1):                                            # eine zweite, kürzere Reihe davor
        t = (i - (n - 2) / 2) / ((n - 2) / 2)
        feather(m, "mantle", f"fen{i}", (t * 3.8, 0.0, 1.45 - 0.9 * abs(t)), (-12 + 5 * abs(t), -t * 24, t * 58), 6.0 - 1.6 * abs(t), 1.9, "quill2")
    mirror(lambda s, sx: _shoulder(m, s, sx))
    m.bone("cape1", "chest", pivot=(0, -5.8, 2.7), rotation=(6, 0, 0))
    box(m, "cape1", -4.6, 4.6, 0, 8.2, 0, 0.7, "cape")
    m.bone("cape2", "cape1", pivot=(0, 8.0, 0), rotation=(1, 0, 0))
    box(m, "cape2", -5.0, 5.0, 0, 7.6, 0.02, 0.68, "cape")
    relief(m, "cape2", RAVEN, {"X": "embroidery", "x": ("embroidery_dark", 0.08), "o": None, "B": "embroidery"}, (0.2, 3.2, 0.7), px=0.56,
           depth=0.16, plane="back", sink=0.05)
    m.bone("cape3", "cape2", pivot=(0, 7.4, 0), rotation=(1, 0, 0))
    for i in range(7):
        w = 10.4 / 7
        x = -5.2 + i * w
        h = 4.2 + 2.0 * (1 - abs(i - 3) / 3.0) + 0.7 * hash01(31, i)
        box(m, "cape3", x, x + w, -0.1, h, -0.02 + (0.12 if i % 2 else 0), 0.62 + (0.12 if i % 2 else 0), "flight")
    # was vom Mantel bleibt (zweite Phase)
    m.bone("torn_cape", "chest", pivot=(0, -5.8, 2.7), rotation=(6, 0, 0))
    box(m, "torn_cape", -3.4, 3.4, 0, 7.0, 0, 0.6, "cape_torn")
    m.bone("torn_cape2", "torn_cape", pivot=(0, 6.8, 0))
    box(m, "torn_cape2", -3.2, 0.2, 0, 5.2, 0, 0.55, "cape_torn")
    box(m, "torn_cape2", 0.6, 3.0, 0, 3.4, 0, 0.55, "cape_torn")

    # ================================================================== Kopf
    m.cube("head", (-4, -8, -4), (8, 8, 8), {"front": "face", "*": "head"}, inflate=-0.6)
    box(m, "head", -0.45, 0.45, -3.9, -2.6, -3.85, -3.3, "nose_skin")
    mirror(lambda s, sx: (
        m.bone(f"brow_{s}", "head", pivot=(1.8 * sx, -4.75, -3.42), rotation=(0, 0, -13 * sx)),
        box(m, f"brow_{s}", -1.2, 1.2, -0.25, 0.25, -0.22, 0.2, "brow"),
        # Haar, das das Gesicht rahmt
        sbox(m, "head", sx, 2.6, 3.8, -7.0, -0.2, -3.75, -1.8, "hair"),
        sbox(m, "head", sx, 3.1, 4.1, -7.2, 1.0, -2.2, 3.0, "hair"),
        m.bone(f"lock_{s}", "head", pivot=(3.3 * sx, -0.6, -2.4), rotation=(-3, 0, -3 * sx)),
        box(m, f"lock_{s}", -0.65, 0.65, 0, 6.2, -0.6, 0.6, "hair" if sx < 0 else "hair_white"),
        box(m, f"lock_{s}", -0.4, 0.4, 6.0, 8.2, -0.4, 0.4, "hair" if sx < 0 else "hair_white"),
    ))
    box(m, "head", -3.7, 3.7, -7.8, -7.0, -3.5, 3.4, "hair")
    box(m, "head", -3.7, 3.7, -7.4, 0.4, 2.6, 4.0, "hair")
    m.bone("hair_tied", "head", pivot=(0, 0.2, 3.1), rotation=(3, 0, 0))
    box(m, "hair_tied", -3.0, 3.0, 0, 6.0, -0.5, 1.0, "hair")
    m.bone("hair_tied2", "hair_tied", pivot=(0, 5.8, 0.1))
    box(m, "hair_tied2", -2.4, 2.4, 0, 5.0, -0.45, 0.8, "hair")
    m.bone("hair_loose", "head", pivot=(0, 0.2, 3.1), rotation=(3, 0, 0))
    for i, (x, w, h) in enumerate(((-3.6, 1.6, 9.0), (-2.1, 1.7, 11.5), (-0.5, 1.6, 10.0), (1.0, 1.6, 12.0), (2.4, 1.4, 8.6))):
        box(m, "hair_loose", x, x + w, -0.2, h * 0.55, -0.5 + 0.15 * (i % 2), 0.9 + 0.15 * (i % 2), "hair" if i != 3 else "hair_white")
    m.bone("hair_loose2", "hair_loose", pivot=(0, 5.6, 0.1))
    for i, (x, w, h) in enumerate(((-3.4, 1.3, 9.0), (-2.0, 1.5, 11.5), (-0.4, 1.4, 10.0), (1.1, 1.4, 12.0), (2.5, 1.1, 8.6))):
        box(m, "hair_loose2", x, x + w, -0.5 if h > 10 else -1.0, h * 0.45, -0.4 + 0.15 * (i % 2), 0.7 + 0.15 * (i % 2), "hair" if i != 3 else "hair_white")
    # der Reif: dunkles Silber, vorn ein Rabenschnabel mit Granat, an den Schläfen Schwingen, darüber schmale Federn
    m.bone("crown", "head", pivot=(0, -6.0, 0))
    box(m, "crown", -3.6, 3.6, -0.7, 0.3, -3.85, -3.2, "circlet")
    box(m, "crown", -3.75, -3.1, -0.7, 0.3, -3.7, 3.9, "circlet")
    box(m, "crown", 3.1, 3.75, -0.7, 0.3, -3.7, 3.9, "circlet")
    m.bone("beak_f", "crown", pivot=(0, -0.2, -3.7), rotation=(-12, 0, 0))
    box(m, "beak_f", -0.75, 0.75, -1.5, 0.5, -0.5, 0.3, "circlet")
    box(m, "beak_f", -0.45, 0.45, 0.4, 1.2, -0.75, 0.0, "beak")
    box(m, "beak_f", -0.4, 0.4, -1.1, -0.2, -0.85, -0.4, "garnet")
    for x, h in ((-2.9, 1.5), (-1.7, 2.3), (0.0, 3.2), (1.7, 2.3), (2.9, 1.5)):
        m.bone(f"point{int((x + 3) * 10)}", "crown", pivot=(x, -0.5, -3.5), rotation=(-8, 0, x * 5.0))
        box(m, f"point{int((x + 3) * 10)}", -0.35, 0.35, -h, 0, -0.2, 0.2, "point")
    mirror(lambda s, sx: _templewing(m, s, sx))

    # ================================================================== Arme
    mirror(lambda s, sx: (
        m.cube(f"arm_{s}", (-1.5, -1.5, -1.5), (3, 7, 3), "sleeve_arm", inflate=0.08),
        box(m, f"arm_{s}", -1.75, 1.75, 3.0, 4.0, -1.75, 1.75, "trim_red"),
        m.cube(f"forearm_{s}", (-1.5, -0.5, -1.5), (3, 6, 3), "sleeve", inflate=0.02),
        box(m, f"forearm_{s}", -1.75, 1.75, 1.0, 5.2, -1.75, 1.75, "vambrace"),
        box(m, f"forearm_{s}", -1.85, 1.85, -1.0, 1.0, -1.7, 2.1, "couter"),
        m.bone(f"spur_{s}", f"forearm_{s}", pivot=(0, 0.2, 1.9), rotation=(-38, 0, 0)),
        box(m, f"spur_{s}", -0.35, 0.35, -2.6, 0.2, -0.35, 0.35, "point"),
        [box(m, f"forearm_{s}", *( (1.6, 2.1) if sx > 0 else (-2.1, -1.6)), 1.3 + 1.2 * i, 2.7 + 1.2 * i, -1.2 + 0.2 * i, 1.6 - 0.2 * i, "rib") for i in range(3)],
        m.cube(f"hand_{s}", (-1.5, 0, -1.5), (3, 3, 3), "glove", inflate=-0.05),
        box(m, f"hand_{s}", -1.6, 1.6, 0.1, 1.4, -1.6, 1.6, "gauntlet"),
        [box(m, f"hand_{s}", -1.35 + 0.72 * i, -0.85 + 0.72 * i, 2.3, 3.3, -1.85, -1.35, "claw") for i in range(4)],
    ))

    # ================================================================== Beine: hohe Stiefel mit Stahl, schmaler Fuß mit Absatz
    mirror(lambda s, sx: (
        m.cube(f"thigh_{s}", (-1.5, -0.6, -1.5), (3, 7, 3), "leggings", inflate=0.2),
        m.cube(f"shin_{s}", (-1.5, -0.6, -1.5), (3, 6, 3), "boot", inflate=0.1),
        box(m, f"thigh_{s}", -1.95, 1.95, 4.6, 6.0, -1.95, 1.95, "boot_cuff"),
        box(m, f"shin_{s}", -1.75, 1.75, -1.0, 1.2, -2.2, 0.2, "poleyn"),
        box(m, f"shin_{s}", -1.35, 1.35, 1.2, 5.2, -2.0, -1.0, "greave"),
        box(m, f"foot_{s}", -1.45, 1.45, -0.7, 1.1, -1.7, 1.5, "boot"),
        box(m, f"foot_{s}", -1.35, 1.35, 0.3, 1.5, -3.9, -1.2, "boot_toe"),
        box(m, f"foot_{s}", -0.8, 0.8, 0.9, 1.5, 0.4, 1.5, "boot_toe"),
        box(m, f"foot_{s}", -0.9, 0.9, 0.7, 1.49, -4.8, -3.7, "steel_toe"),
    ))

    # ================================================================== die Rabensense
    m.bone("scythe", "weapon_r")
    box(m, "scythe", -0.62, 0.62, -9.0, 5.0, -0.62, 0.62, "shaft")
    box(m, "scythe", -0.8, 0.8, -2.6, 2.6, -0.8, 0.8, "wrap")
    box(m, "scythe", -0.95, 0.95, -3.3, -2.6, -0.95, 0.95, "ferrule")
    box(m, "scythe", -0.95, 0.95, 2.6, 3.3, -0.95, 0.95, "ferrule")
    m.bone("shaft_low", "scythe", pivot=(0, 4.8, 0), rotation=(7, 0, 0))
    box(m, "shaft_low", -0.6, 0.6, 0, 10.0, -0.6, 0.6, "shaft")
    box(m, "shaft_low", -0.8, 0.8, 1.6, 6.4, -0.8, 0.8, "wrap")
    box(m, "shaft_low", -0.9, 0.9, 9.6, 11.0, -0.9, 0.9, "ferrule")
    box(m, "shaft_low", -0.45, 0.45, 10.9, 13.0, -0.45, 0.45, "point")
    m.bone("shaft_top", "scythe", pivot=(0, -8.8, 0), rotation=(-6, 0, 0))
    box(m, "shaft_top", -0.62, 0.62, -9.0, 0, -0.62, 0.62, "shaft")
    box(m, "shaft_top", -0.9, 0.9, -8.6, -7.4, -0.9, 0.9, "ferrule")
    # der Rabenkopf aus Stahl
    m.bone("raven", "shaft_top", pivot=(0, -9.4, 0), rotation=(6, 0, 0))
    box(m, "raven", -1.55, 1.55, -3.4, 1.0, -2.0, 2.2, "raven_head")
    box(m, "raven", -1.25, 1.25, -4.0, -3.2, -1.2, 2.6, "raven_head")
    box(m, "raven", -1.2, 1.2, -2.8, 1.8, 2.0, 3.2, "raven_head")
    mirror(lambda s, sx: sbox(m, "raven", sx, 1.35, 1.85, -2.5, -1.4, -1.3, -0.2, "garnet_glow"))
    for i, (y, r, ln) in enumerate(((-3.4, 52, 4.6), (-2.4, 74, 5.4), (-1.0, 96, 4.8), (0.3, 116, 3.8))):   # Nackenfedern
        m.bone(f"nape{i}", "raven", pivot=(0, y, 2.4), rotation=(-r, 0, 0))
        box(m, f"nape{i}", -0.3, 0.3, -ln * 0.7, 0, -0.8, 0.8, "steel_feather")
        box(m, f"nape{i}", -0.28, 0.28, -ln, -ln * 0.65, -0.8, 0.1, "steel_feather")
    # das Blatt: der Schnabel, in sieben Gliedern gebogen
    m.bone("blade0", "raven", pivot=(0, -1.6, -1.7), rotation=(10, 0, 0))
    seg = [(4.0, 3.5), (4.0, 3.3), (3.9, 3.0), (3.8, 2.6), (3.6, 2.1), (3.2, 1.5), (3.0, 0.8)]
    for i, (ln, h) in enumerate(seg):
        b = f"blade{i}"
        if i:
            m.bone(b, f"blade{i - 1}", pivot=(0, 0.0, -seg[i - 1][0] + 0.12), rotation=(8.6, 0, 0))
        box(m, b, -0.42, 0.42, -0.5 + 0.05 * i, h * 0.45, -ln, 0.1, "blade_back")
        box(m, b, -0.24, 0.24, h * 0.42, h, -ln, 0.1, "blade_edge")
        if i in (1, 3):
            box(m, b, -0.6, 0.6, -0.75, 0.05, -ln * 0.75, -ln * 0.25, "ferrule")
    box(m, "blade0", -1.0, 1.0, -1.1, 2.4, -2.4, 0.4, "beak_steel")
    return m


def _shoulder(m: Model, s: str, sx: int):
    """Schulterstück aus drei Lagen Gefieder, außen spitz zulaufend."""
    b = f"plate_shoulder_{s}"
    m.bone(b, f"shoulder_{s}")
    sbox(m, b, sx, -1.9, 2.4, -2.5, -0.2, -2.6, 2.6, "down")
    sbox(m, b, sx, -0.6, 3.0, -1.0, 1.6, -2.4, 2.4, "down")
    for k, (y, z0, ln) in enumerate(((-1.6, 0, 5.0), (0.2, 0, 4.4))):
        for i in range(4):
            z = -1.9 + i * 1.27
            n = f"sf_{s}{k}{i}"
            m.bone(n, b, pivot=((1.6 + 0.5 * k) * sx, y, z), rotation=(0, (i - 1.5) * 9 * -sx, (118 + 16 * k) * sx))
            box(m, n, -0.62, 0.62, -ln * (0.86 + 0.14 * (i % 2)), 0, -0.6, 0.6, "quill2", faces=None)
    sbox(m, b, sx, -1.4, 1.2, -3.0, -2.3, -1.6, 1.6, "rib")


def _templewing(m: Model, s: str, sx: int):
    b = f"wing_{s}"
    m.bone(b, "crown", pivot=(3.7 * sx, -0.3, -1.6), rotation=(0, 12 * sx, 0))
    for i, (ln, r) in enumerate(((3.8, -58), (3.2, -78), (2.5, -98))):
        n = f"wing_{s}{i}"
        m.bone(n, b, pivot=(0.1 * sx * i, 0.35 * i, 0.3 * i), rotation=(r, 0, 0))
        box(m, n, -0.22, 0.22, -ln, 0, -0.5, 0.5, "circlet")


# =============================================================================================
# Bemalen
# =============================================================================================

def _face(ctx: Ctx):
    p = P.Pos(ctx)
    c = FACE[min(15, int(p.v * 16))][min(15, int(p.u * 16))]
    pal = ctx.pal
    j = P.grain(ctx, 3) * 0.03
    if c == "h":
        return tone(pal["hair"], 0.42 + (hash01(ctx.s, 5) - 0.5) * 0.25 + j)
    if c == "W":
        return tone(pal["white"], 0.6 + (hash01(ctx.t, 5) - 0.5) * 0.2)
    if c == "B" or c == "k":
        return tone(pal["hair"], 0.3 if c == "k" else 0.45)
    if c == "w":
        return tone(pal["eye"], 0.97)
    if c == "i":
        return tone(pal["eye"], 0.68)
    if c == "p":
        return tone(pal["eye"], 0.06)
    if c in "lL":
        return tone(pal["lip"], 0.55 if c == "l" else 0.4)
    v = {"s": 0.62, "S": 0.74, "d": 0.5, "D": 0.35, "r": 0.6}[c] + P.curve(p, "front", 0.06) + j
    col = tone(pal["skin"], v)
    if c == "r":
        col = mix(col, tone(pal["lip"], 0.8), 0.14)
    if ctx.params.get("broken") and ctx.s in (4, 5) and 9 < ctx.t < 13 and ctx.s + ctx.t < 17:
        col = tone(pal["blood"], 0.7)
    return col


def _corset(ctx: Ctx):
    """Geschwärzter Stahl in senkrechten Bahnen, dazwischen rote Säume."""
    p = P.Pos(ctx)
    x, y, z = ctx.world
    a = x if ctx.face in ("front", "back") else z
    k = (a + 0.75) % 1.5
    v = 0.42 + P.curve(p, ctx.face, 0.2) + (0.1 if 0.5 <= k < 1.0 else 0.0) + P.grain(ctx, 41) * 0.05 - p.v * 0.06
    if k < 0.5:
        return tone(ctx.pal["red"], 0.42 + P.curve(p, ctx.face, 0.15) + P.grain(ctx, 42) * 0.08)
    if ctx.face == "back" and abs(x) < 1.6:                                    # hinten geschnürt
        q = (ctx.t % 4)
        if (ctx.s + (ctx.t // 2)) % 3 == 0 or q == 0:
            return tone(ctx.pal["red"], 0.62)
    return tone(ctx.pal["steel"], v)


def _bodice(ctx: Ctx):
    p = P.Pos(ctx)
    x, y, z = ctx.world
    if ctx.face == "top":
        return P.skin()(ctx)
    k = P.feathers("steel", None, 0.4, row=1.6, width=1.3, seed=95)(ctx)
    if ctx.face == "front" and p.v < 0.24 and abs(x) < 2.0 - p.v * 6:
        return P.skin(base=0.66)(ctx)                                          # der Ausschnitt unter dem Kragen
    return shade(k, 1.0 + P.curve(p, ctx.face, 0.25))


def _bust(ctx: Ctx):
    p = P.Pos(ctx)
    k = P.feathers("steel", "red", 0.46, row=1.5, width=1.2, seed=96)(ctx)
    x = ctx.world[0]
    m = 1.0 + 0.2 * (0.5 - p.v) * 2 - 0.22 * (1.0 if abs(x) < 0.5 else 0.0)
    if p.t < p.px and ctx.face in P.SIDES:
        return tone(ctx.pal["red"], 0.62 + P.grain(ctx, 5) * 0.08)
    return shade(k, m)


def _gown(base=0.4, front=False):
    c = P.cloth("black", base, 0.2, 2.1, hem=(("lr", 0.5, "red", 0.42),) if front else (), torn=0.0, seed=43)

    def paint(ctx: Ctx):
        # die Innenseite des Kleids ist rot
        inner = (ctx.cube.bone.name.startswith("skirt_f") and ctx.face == "back") or (ctx.cube.bone.name.startswith("skirt_b") and ctx.face == "front")
        if inner:
            return P.cloth("red", 0.34, 0.14, 2.1)(ctx)
        col = c(ctx)
        x, y, z = ctx.world
        # feine rote Ranken im schwarzen Stoff
        a = x if ctx.face in ("front", "back") else z
        d = abs(math.sin(a * 0.9 + math.sin(y * 0.55) * 1.7) * 1.4 - math.sin(y * 0.8))
        if d < 0.1 and hash01(int(y), 7) > 0.35:
            col = mix(col, tone(ctx.pal["red"], 0.5), 0.6)
        return col

    return paint


def _cape(ctx: Ctx):
    if ctx.face == "front":
        return P.cloth("red", 0.36, 0.16, 2.6)(ctx)                            # innen blutrot
    return FEATHER(ctx)


def _flight(ctx: Ctx):
    """Schwungfedern am Saum: Kiel in der Mitte, zur Spitze schmaler."""
    p = P.Pos(ctx)
    if ctx.face == "front":
        return P.cloth("red", 0.3, 0.1, 2.6)(ctx) if p.b > 1.0 else tone(ctx.pal["feather"], 0.4)
    if ctx.face in ("front", "back"):
        d = abs(p.u - 0.5) * p.w
        if p.b < 1.0 and d > p.w * 0.5 * (0.3 + 0.7 * p.b):
            return None
        v = 0.42 + (0.2 if d < p.px else 0.0) - d * 0.12 + (0.12 if (ctx.t + int(d * 2)) % 4 == 0 else 0.0) - (0.12 if p.l < p.px or p.r < p.px else 0)
        col = tone(ctx.pal["feather"], v)
        return mix(col, tone(ctx.pal["sheen"], 0.5), 0.3) if 0.3 < p.v < 0.7 else col
    return tone(ctx.pal["feather"], 0.35)


def _quill(length_row=4, base=0.46, sheen=0.36):
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        if ctx.face in ("front", "back"):
            d = abs(p.u - 0.5) * p.w
            v = base + (0.24 if d < p.px * 0.6 else 0.0) - d * 0.1
            v += 0.1 if (ctx.t + int(d / p.px)) % length_row == 0 else 0.0
            if p.l < p.px or p.r < p.px:
                v -= 0.14
            col = tone(ctx.pal["feather"], v + P.grain(ctx, 91) * 0.05)
            return mix(col, tone(ctx.pal["sheen"], 0.55), sheen * (0.4 + 0.6 * hash01(ctx.cube.bone.name, 1)))
        return tone(ctx.pal["feather"], base - 0.08)
    return paint


def _quill_tip(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face in ("front", "back") and p.t < 0.55 and (p.l < p.px or p.r < p.px) and p.w > 0.9:
        return None
    return tone(ctx.pal["feather"], 0.6 - p.v * 0.15)


def _raven_head(ctx: Ctx):
    k = P.feathers("steel", None, 0.44, row=1.3, width=1.0, seed=97)(ctx)
    return shade(k, 1.05 if ctx.face == "top" else 1.0)


def _blade_back(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.44 + (0.5 - p.v) * 0.2 + P.n3(ctx, 0.5, 0.5, 0.5, 61) * 0.16 + P.grain(ctx, 62) * 0.05
    if ctx.face in ("west", "east"):
        if p.t < p.px:
            v += 0.16
        # eingravierte Federkiele
        if (ctx.s + ctx.t * 2) % 7 == 0:
            v -= 0.16
        elif (ctx.s + ctx.t * 2) % 7 == 1:
            v += 0.07
    return tone(ctx.pal["steel"], v)


def _blade_edge(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face in ("west", "east"):
        v = 0.3 + p.v * 0.62 + P.grain(ctx, 63) * 0.06
        if hash01(ctx.u // 2, 64) > 0.9 and p.b < p.px:
            v -= 0.3                                                          # Scharten
        return tone(ctx.pal["edge"], v)
    return tone(ctx.pal["edge"], 0.85 if ctx.face == "bottom" else 0.3)


def _claw(ctx: Ctx):
    return tone(ctx.pal["steel"], 0.85 - P.Pos(ctx).v * 0.4)


def _sleeve_arm(ctx: Ctx):
    """Der Oberarm: schwarzer Ärmel; in der zweiten Phase abgerissen – bloße Schulter mit Schrammen."""
    if ctx.params.get("broken"):
        lx, ly, lz = ctx.local
        a = lx if ctx.face in ("front", "back") else lz
        if ctx.face != "bottom" and ly < 2.3 + 1.1 * hash01(int(math.floor(a * 1.4)), 27):
            if hash01(int((ly + a) * 2), 28) > 0.86 and abs(a) < 1.0:
                return tone(ctx.pal["blood"], 0.75)
            return P.skin(base=0.62)(ctx)
    return P.cloth("black", 0.42, 0.12, 1.6)(ctx)


def _cape_torn(ctx: Ctx):
    x, y, z = ctx.world
    p = P.Pos(ctx)
    bite = 0.4 + 2.4 * hash01(int(math.floor(x * 1.1)), 17) + 0.8 * hash01(int(math.floor(x * 2.2)), 18)
    if ctx.face in P.SIDES and p.b < bite:
        return None
    if P.n3(ctx, 0.5, 0.5, 0.5, 19) > 0.31:
        return None
    return _cape(ctx)


FEATHER = P.feathers("feather", "sheen", 0.42, row=2.0, width=1.6)


def materials(variant: str) -> dict:
    steel, silver = "steel", "silver"
    circ = P.band(silver, 0.46)
    return {
        "skin": P.skin(base=0.66), "nose_skin": P.skin(base=0.74), "face": _face, "head": P.hair("hair", 0.42, shine=0.25),
        "hair": P.hair("hair", 0.46, shine=0.2, wave=0.8), "hair_white": P.hair("white", 0.5, wave=0.8), "brow": P.hair("hair", 0.4),
        "bodice": _bodice, "bust": _bust, "corset": _corset, "busk": P.plate(silver, None, 0.45, engrave=lambda p, c: 1.0 if c.t % 3 == 1 else 0.0),
        "trim_red": P.band("red", 0.5), "rib": P.plate(steel, "red", 0.46, rim=0.5), "rib_thin": P.plate(steel, None, 0.6),
        "collar": P.plate(steel, "red", 0.42, trim_sides="t"), "medal": P.plate(silver, None, 0.5), "garnet": P.gem("garnet"),
        "garnet_glow": P.gem("garnet", glow=0.85),
        "chain": lambda ctx: tone(ctx.pal[silver], 0.68 if ctx.s % 3 != 2 else 0.16) if ctx.t % 2 == 0 or ctx.s % 3 == 0 else tone(ctx.pal[silver], 0.3),
        "shieldlet": P.plate("red", silver, 0.62, rim=0.5), "raven_relief": P.feathers("feather", None, 0.2, row=1.0, width=0.8),
        "beak": P.plate(silver, None, 0.6),
        "gown": _gown(), "gown_panel": _gown(), "gown_front": _gown(front=True), "gown_side": _gown(0.36),
        "hem_feather": _flight, "down": P.feathers("feather", "sheen", 0.44, row=1.4, width=1.2, seed=93),
        "quill": _quill(), "quill2": _quill(3, 0.36, 0.2), "quill_tip": _quill_tip, "cape": _cape, "cape_torn": _cape_torn, "flight": _flight,
        "sleeve_arm": _sleeve_arm,
        "embroidery": P.cloth("red", 0.62, 0.1, 2.6, weave=0.14), "embroidery_dark": P.cloth("red", 0.4, 0.1, 2.6, weave=0.14),
        "circlet": circ, "point": P.plate(silver, None, 0.52, rnd=0.1), "sleeve": P.cloth("black", 0.42, 0.12, 1.6),
        "vambrace": P.plate(steel, "red", 0.46, trim_sides="tb", ridge=True), "couter": P.plate(steel, "red", 0.5), "gauntlet": P.plate(steel, "red", 0.5, trim_sides="t"),
        "glove": P.leather("leather", 0.5), "claw": _claw, "leggings": P.leather("leather", 0.36), "boot": P.leather("leather", 0.46),
        "boot_cuff": P.plate(steel, "red", 0.44, trim_sides="tb"), "poleyn": P.plate(steel, "red", 0.5), "greave": P.plate(steel, "red", 0.5, ridge=True),
        "boot_toe": P.leather("leather", 0.5), "steel_toe": P.plate(steel, None, 0.62),
        "shaft": P.wood("leather", 0.55), "wrap": P.leather("red", 0.36, stitch=None), "ferrule": P.band(silver, 0.5),
        "raven_head": _raven_head, "steel_feather": P.plate(steel, None, 0.55, engrave=lambda p, c: 0.7 if c.t % 3 == 0 else 0.0), "beak_steel": P.plate(steel, silver, 0.5),
        "blade_back": _blade_back, "blade_edge": _blade_edge,
    }
