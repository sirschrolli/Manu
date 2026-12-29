"""
König Harald der Graue (Königreich Eisenmark, silberner Turm auf Purpur): ein alter Hüne mit grauer Mähne und geflochtenem Bart,
eine Narbe über dem linken Auge. Auf dem Kopf eine Eisenkrone wie die Zinnen einer Burg, über den Schultern der Pelz eines grauen
Wolfs (sein Kopf liegt auf der linken Schulter), rechts ein Schulterstück mit Zinnen; dunkler Plattenharnisch mit silbernen Kanten,
purpurner Waffenrock und ein langer Umhang mit Hermelinsaum.

Waffen: ein Kriegshammer (Kopf mit Zinnenkranz, hinten ein Dorn) und ein Turmschild, der wirklich wie ein Turm aussieht. In der
zweiten Phase bricht der Harnisch, er wirft den Schild fort und führt den Hammer mit beiden Händen.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, shade
from . import paint as P
from .parts import TOWER, box, mirror, relief, sbox
from .paint import stops, tone
from .rig import skeleton

PALETTE = {
    "steel": stops("#101218", "#1e2129", "#2f343f", "#454c59", "#5f6877", "#808a99", "#a9b2be", "#d6dce3"),
    "silver": stops("#2b2f38", "#4d545f", "#78828f", "#a3adb9", "#cbd3db", "#eaeff3", "#ffffff"),
    "iron": stops("#0c0d11", "#181a20", "#262930", "#373b44", "#4c515c", "#686e7a", "#8f96a2"),
    "purple": stops("#170a24", "#281340", "#3c1d5e", "#532b7d", "#6c3f9b", "#8a5bb6", "#ab80d0"),
    "quilt": stops("#1b1422", "#2b2035", "#3f304c", "#574564", "#716080", "#8f7f9c"),
    "mail": stops("#16181d", "#282b32", "#3e434c", "#59606b", "#7b838f", "#a4acb6", "#ced4da"),
    "fur": stops("#1c1d21", "#303238", "#494c53", "#676a72", "#888c94", "#acb0b6", "#d0d3d6"),
    "furtip": stops("#6d7078", "#92969d", "#b7babf", "#dadcdf", "#f6f6f4"),
    "ermine": stops("#b9b2a8", "#d5cfc6", "#e9e5de", "#f7f5f1", "#ffffff"),
    "tail": stops("#0d0c0f", "#19171c", "#2a272e"),
    "hair": stops("#2c2e33", "#474a51", "#686c74", "#8d9199", "#b2b6bc", "#d6d9dc", "#f1f2f3"),
    "skin": stops("#3c261e", "#614235", "#8a6352", "#ac8270", "#c9a392", "#dfc0b0", "#efd9cc"),
    "scar": stops("#8f4d45", "#bb766b", "#dd9f93"),
    "eye": stops("#0b0d10", "#27404f", "#5e8ea6", "#a8d2e0", "#f2f4f2"),
    "leather": stops("#140c08", "#25170f", "#3a2418", "#533524", "#6e4a33", "#8c6448"),
    "amethyst": stops("#22083c", "#481a78", "#7a35b8", "#ab68e0", "#d6a8f8", "#f8ecff"),
    "tooth": stops("#7d6f58", "#b3a487", "#ddd2b6", "#f6f0dc"),
    "blood": stops("#2e0606", "#4f0c0b", "#771513", "#9c2320"),
    "linen": stops("#6b6353", "#968c78", "#beb49e", "#ddd5c2", "#f0eadb"),
}
PALETTES = {"harald": PALETTE, "harald_broken": PALETTE}

#: sein Gesicht, 16 × 16 Bildpunkte (die Vorderseite des Kopfs): h Haar, s/S/d/D Haut (mittel, hell, dunkel, tief), B Brauen,
#: w Augenweiß, i Iris, p Pupille, x Narbe, r Lippen, f Falten
FACE = (
    "hhhhhhhhhhhhhhhh",
    "hhHhhhhhhhhhhHhh",
    "hhssssssssssxshh",
    "hsSSSSSSSSSSxxsh",
    "hsffffffffffxfsh",
    "hsSSSSSSSSSSxSsh",
    "hsdddddssdddxdsh",
    "hsDDDDDddDDDDDsh",
    "hsDwwipddpiwwDsh",
    "hssDddddddddDxsh",
    "hsSSSssSSssSSxsh",
    "hssSSsdSSdsSSsxh",
    "hhssssdssdssssxh",
    "hhhsdddddddddhhh",
    "hhhhddrrrrddhhhh",
    "hhhhhhddddhhhhhh",
)

#: das Fallgitter unten auf dem Schild
GRATE = (
    "X..X..X..X..X",
    "X..X..X..X..X",
    "XXXXXXXXXXXXX",
    "X..X..X..X..X",
    "X..X..X..X..X",
    "XXXXXXXXXXXXX",
    "X..X..X..X..X",
    "v..v..v..v..v",
)

#: was in der zweiten Phase fort ist – und was erst dann zu sehen ist
WHOLE = ("plate_chest", "plate_belly", "gorget", "plate_shoulder_r", "vambrace_l", "cuisse_l", "tasset_l", "shield")
BROKEN = ("shard_chest", "shard_shoulder")


def build() -> Model:
    m = Model("harald", 256, 256)
    m.tex_res = 2
    skeleton(m)

    # ================================================================== Leib unter der Rüstung
    box(m, "chest", -4.5, 4.5, -7, 0, -2.5, 2.5, "quilt", 0.05)
    box(m, "chest", -3, 3, -8, -7, -2, 2, "quilt")
    box(m, "belly", -4, 4, -4.8, 0.4, -2.5, 2.5, "quilt_low", -0.05)
    box(m, "hips", -4, 4, -1.2, 1.8, -2.5, 2.5, "mail", 0.1)
    box(m, "neck", -1.5, 1.5, -1.6, 1.0, -1.5, 1.5, "skin")

    # ================================================================== der Harnisch
    m.bone("plate_chest", "chest")
    box(m, "plate_chest", -5, 5, -7, 0, -3, 3, "cuirass", 0.12)
    box(m, "plate_chest", -4, 4, -6.4, -0.4, -4, -3, "breast")
    box(m, "plate_chest", -3, 3, -5.8, -1.3, -4.6, -3.6, "breast")

    m.bone("plate_belly", "belly")
    for i, (w, y) in enumerate(((4.7, -4.4), (4.5, -2.9), (4.6, -1.4))):
        box(m, "plate_belly", -w, w, y, y + 1.7, -2.85 - 0.12 * i, 2.85 + 0.12 * i, "lame")
    box(m, "hips", -4.75, 4.75, -0.2, 1.4, -3.1, 3.1, "lame")
    box(m, "hips", -5.0, 5.0, 1.1, 2.7, -3.3, 3.3, "lame")
    m.bone("gorget", "chest")
    box(m, "gorget", -3.4, 3.4, -8.5, -6.7, -3.0, 2.8, "gorget")
    # der Gürtel mit der Schnalle
    box(m, "hips", -4.9, 4.9, -1.5, 0.0, -3.25, 3.25, "belt")
    box(m, "hips", -1.6, 1.6, -2.1, 0.7, -3.9, -3.1, "buckle")
    box(m, "hips", -0.6, 0.6, -1.3, -0.1, -4.2, -3.8, "amethyst")
    # die Reste des Harnischs (zweite Phase)
    m.bone("shard_chest", "chest")
    box(m, "shard_chest", -5, -0.8, -7, -3.2, -3, 3, "cuirass_torn", 0.1)
    box(m, "shard_chest", 0.4, 5, -2.4, 0, -3, 3, "cuirass_torn", 0.08)
    box(m, "shard_chest", -4.7, 4.7, -5.6, -4.8, -2.8, 2.8, "strap")

    # ================================================================== der Wolfspelz
    m.bone("pelt", "chest", pivot=(0, -7, 0))
    box(m, "pelt", -6.2, 6.2, -1.8, 0.7, -2.2, 4.2, "fur")
    box(m, "pelt", -5.2, 5.2, -2.6, -1.6, 0.4, 4.0, "fur")
    box(m, "pelt", -5.4, 5.4, 0.5, 2.6, 2.4, 4.4, "fur")
    mirror(lambda s, sx: (
        sbox(m, "pelt", sx, 1.9, 6.0, -1.5, 1.2, -4.0, -2.0, "fur"),
        sbox(m, "pelt", sx, 2.9, 5.6, 1.0, 2.7, -4.3, -2.9, "fur"),
    ))
    # zwei runde Spangen mit Amethyst, dazwischen eine Kette (unter dem Bart hindurch)
    box(m, "pelt", -3.2, 3.2, 2.4, 3.0, -4.95, -4.45, "chain")
    mirror(lambda s, sx: (
        sbox(m, "pelt", sx, 2.7, 4.7, 1.7, 3.7, -4.95, -4.0, "clasp"),
        sbox(m, "pelt", sx, 3.25, 4.15, 2.25, 3.15, -5.25, -4.8, "amethyst"),
    ))
    # der Kopf des Wolfs auf der linken Schulter, blickt nach vorn
    m.bone("wolf", "pelt", pivot=(6.0, -2.0, -0.6), rotation=(8, -16, 6))
    box(m, "wolf", -2.1, 2.1, -2.3, 0.9, -2.6, 2.2, "wolf_head")
    box(m, "wolf", -2.7, 2.7, -1.0, 1.4, -1.2, 1.8, "fur")
    box(m, "wolf", -1.2, 1.2, -1.2, 0.5, -5.8, -2.4, "wolf_snout")
    box(m, "wolf", -0.7, 0.7, -1.5, -0.8, -6.2, -5.4, "nose")
    box(m, "wolf", -1.05, 1.05, 0.4, 0.9, -5.6, -2.8, "fangs")
    mirror(lambda s, sx: (
        m.bone(f"wolf_ear_{s}", "wolf", pivot=(1.35 * sx, -2.1, 0.7), rotation=(-14, 0, 14 * sx)),
        box(m, f"wolf_ear_{s}", -0.8, 0.8, -1.9, 0.2, -0.4, 0.4, "wolf_ear"),
    ))
    # eine Pranke hängt vorn über die Brust
    m.bone("paw", "pelt", pivot=(4.3, 3.0, -3.7), rotation=(-3, 0, 6))
    box(m, "paw", -1.1, 1.1, 0, 3.6, -0.8, 0.4, "fur")
    box(m, "paw", -1.3, 1.3, 3.0, 4.6, -1.1, 0.5, "paw")
    box(m, "paw", -1.1, 1.1, 4.4, 5.1, -1.3, -0.5, "claws")

    # ================================================================== Umhang
    m.bone("cape1", "chest", pivot=(0, -5.6, 3.5), rotation=(5, 0, 0))
    box(m, "cape1", -5.7, 5.7, 0, 8.2, 0, 0.8, "cape_top")
    m.bone("cape2", "cape1", pivot=(0, 8.0, 0.0), rotation=(1, 0, 0))
    box(m, "cape2", -6.0, 6.0, 0, 8.4, 0.02, 0.78, "cape")
    relief(m, "cape2", TOWER, {"X": "embroidery", "o": None}, (0, 1.4, 0.78), px=0.62, depth=0.16, plane="back", sink=0.05)
    m.bone("cape3", "cape2", pivot=(0, 8.2, 0.0), rotation=(1, 0, 0))
    box(m, "cape3", -6.3, 6.3, 0, 4.0, 0.0, 0.8, "cape_low")
    box(m, "cape3", -6.5, 6.5, 3.7, 5.8, -0.25, 1.05, "ermine")

    # ================================================================== Kopf
    m.cube("head", (-4, -8, -4), (8, 8, 8), {"front": "face", "*": "head"}, inflate=-0.5)
    box(m, "head", -0.7, 0.7, -4.5, -2.5, -4.4, -3.4, "nose_skin")
    mirror(lambda s, sx: (
        m.bone(f"brow_{s}", "head", pivot=(1.9 * sx, -4.75, -3.6), rotation=(0, 0, -11 * sx)),
        box(m, f"brow_{s}", -1.35, 1.35, -0.5, 0.35, -0.55, 0.3, "brow"),
        sbox(m, "head", sx, 3.4, 4.1, -4.8, -2.8, -0.9, 0.6, "ear"),
        m.bone(f"moustache_{s}", "head", pivot=(0.25 * sx, -2.1, -3.8), rotation=(0, 0, 24 * sx)),
        sbox(m, f"moustache_{s}", sx, -0.3, 2.7, -0.5, 0.55, -0.7, 0.5, "beard"),
        sbox(m, f"moustache_{s}", sx, 2.3, 3.3, -0.25, 1.1, -0.6, 0.4, "beard"),
        # Backenbart und Strähnen neben dem Gesicht
        sbox(m, "head", sx, 2.7, 3.8, -3.6, 0.2, -3.3, -0.9, "beard"),
        sbox(m, "head", sx, 3.3, 4.2, -6.6, 0.4, -1.0, 1.4, "hair"),
        sbox(m, "head", sx, 3.4, 4.35, -6.6, 1.6, 1.0, 3.2, "hair"),
        m.bone(f"lock_{s}", "head", pivot=(3.7 * sx, 0.0, -0.4), rotation=(-6, 0, -4 * sx)),
        box(m, f"lock_{s}", -0.5, 0.5, -0.3, 3.4, -0.7, 0.7, "hair"),
        box(m, f"lock_{s}", -0.55, 0.55, 1.9, 2.5, -0.75, 0.75, "ring"),
    ))
    box(m, "head", -3.8, 3.8, -7.7, -1.0, 0.8, 4.0, "hair")
    box(m, "head", -3.2, 3.2, -7.9, -7.1, -3.0, 3.4, "hair")
    m.bone("hair1", "head", pivot=(0, -1.6, 3.0), rotation=(5, 0, 0))
    box(m, "hair1", -3.7, 3.7, 0, 4.6, -0.7, 1.2, "hair")
    box(m, "hair1", -2.2, 2.6, -0.4, 5.4, 0.4, 1.6, "hair")
    m.bone("hair2", "hair1", pivot=(0, 4.4, 0.2), rotation=(2, 0, 0))
    box(m, "hair2", -3.4, -1.3, 0, 2.6, -0.6, 0.8, "hair_low")
    box(m, "hair2", -1.4, 1.2, 0, 4.2, -0.5, 1.0, "hair_low")
    box(m, "hair2", 1.0, 3.3, 0, 3.2, -0.6, 0.7, "hair_low")
    # der Bart: gestuft, die Mitte am längsten, unten ein Zopf mit Silberringen
    m.bone("beard1", "head", pivot=(0, -1.5, -3.3), rotation=(-5, 0, 0))
    box(m, "beard1", -3.1, 3.1, -0.3, 2.2, -0.9, 0.9, "beard")
    box(m, "beard1", -2.2, 2.2, 0.0, 3.2, -1.4, -0.6, "beard")
    box(m, "beard1", -2.6, -0.6, 1.9, 3.7, -1.0, 0.7, "beard")
    box(m, "beard1", 0.5, 2.5, 1.9, 3.4, -1.0, 0.7, "beard")
    m.bone("beard2", "beard1", pivot=(0, 3.0, -0.3), rotation=(3, 0, 0))
    box(m, "beard2", -1.7, 1.7, 0, 1.9, -0.95, 0.7, "beard")
    m.bone("braid", "beard2", pivot=(0, 1.8, -0.2), rotation=(2, 0, 0))
    box(m, "braid", -0.95, 0.95, 0, 0.8, -0.8, 0.6, "ring")
    box(m, "braid", -0.75, 0.75, 0.7, 2.6, -0.65, 0.5, "braid")
    box(m, "braid", -0.65, 0.65, 2.5, 3.1, -0.6, 0.45, "ring")
    box(m, "braid", -0.45, 0.45, 3.0, 3.9, -0.45, 0.3, "braid")
    # die Krone: ein eiserner Reif mit Zinnen, vorn ein Turm mit Amethyst
    m.bone("crown", "head", pivot=(0, -6.6, 0))
    box(m, "crown", -3.8, 3.8, -1.2, 0.4, -4.1, -3.3, "crown")
    box(m, "crown", -3.8, 3.8, -1.2, 0.4, 3.4, 4.2, "crown")
    box(m, "crown", -4.15, -3.35, -1.2, 0.4, -3.9, 4.0, "crown")
    box(m, "crown", 3.35, 4.15, -1.2, 0.4, -3.9, 4.0, "crown")
    for x in (-3.35, 3.35):
        box(m, "crown", x - 0.6, x + 0.6, -2.4, -1.1, -4.05, -3.35, "merlon")
    for x in (-3.35, -1.15, 1.15, 3.35):
        box(m, "crown", x - 0.6, x + 0.6, -2.4, -1.1, 3.45, 4.15, "merlon")
    for z in (-1.9, 0.6):
        for sx in (-1, 1):
            sbox(m, "crown", sx, 3.4, 4.1, -2.4, -1.1, z, z + 1.2, "merlon")
    box(m, "crown", -1.15, 1.15, -3.1, 0.6, -4.5, -3.4, "crown_tower")
    box(m, "crown", -1.4, 1.4, -3.7, -2.9, -4.65, -3.25, "merlon")
    for x in (-1.1, 0.0, 1.1):
        box(m, "crown", x - 0.32, x + 0.32, -4.5, -3.6, -4.6, -3.3, "merlon")
    box(m, "crown", -0.5, 0.5, -2.2, -0.7, -4.85, -4.4, "amethyst")

    # ================================================================== Arme
    mirror(lambda s, sx: (
        m.cube(f"arm_{s}", (-2, -1.6, -2), (4, 7, 4), "mail", inflate=0.02),
        box(m, f"arm_{s}", -2.25, 2.25, 2.4, 4.6, -2.25, 2.25, "plate_arm"),
        m.cube(f"forearm_{s}", (-2, -0.6, -2), (4, 6, 4), "sleeve", inflate=-0.12),
        m.bone(f"vambrace_{s}", f"forearm_{s}"),
        box(m, f"vambrace_{s}", -2.2, 2.2, 0.9, 4.2, -2.2, 2.2, "vambrace"),
        box(m, f"vambrace_{s}", -2.55, 2.55, 3.6, 5.1, -2.55, 2.55, "cuff"),
        box(m, f"vambrace_{s}", -2.4, 2.4, -1.2, 1.1, -2.2, 2.6, "couter"),
        box(m, f"vambrace_{s}", -1.0, 1.0, -0.9, 0.8, 2.5, 3.4, "spike"),
        m.cube(f"hand_{s}", (-2, 0, -2), (4, 3, 4), "glove", inflate=-0.2),
        box(m, f"hand_{s}", -1.95, 1.95, 0.2, 1.7, -1.95, 1.95, "gauntlet"),
    ))
    # das rechte Schulterstück: drei Lamellen, darauf Zinnen, innen ein hochgezogener Halsschutz
    m.bone("plate_shoulder_r", "shoulder_r")
    b = "plate_shoulder_r"
    box(m, b, -3.6, 2.2, -2.9, -0.4, -3.3, 3.3, "pauldron")
    box(m, b, -3.9, 1.0, -0.8, 1.2, -3.1, 3.1, "pauldron")
    box(m, b, -3.6, 0.2, 0.9, 2.8, -2.8, 2.8, "pauldron")
    box(m, b, 1.4, 2.4, -5.0, -2.5, -2.7, 2.7, "haute")
    for z in (-2.6, -0.65, 1.3):
        box(m, b, -3.7, -2.5, -4.1, -2.7, z, z + 1.3, "merlon")
    for z in (-3.35, 2.15):
        box(m, b, -1.7, -0.4, -4.1, -2.7, z, z + 1.2, "merlon")
    m.bone("plate_shoulder_l", "shoulder_l")
    box(m, "plate_shoulder_l", -1.6, 3.5, -1.4, 0.9, -2.9, 2.9, "pauldron")
    box(m, "plate_shoulder_l", -0.2, 3.3, 0.6, 2.6, -2.6, 2.6, "pauldron")
    m.bone("shard_shoulder", "shoulder_r")
    box(m, "shard_shoulder", -3.3, 1.4, -2.4, -0.5, -2.7, 1.1, "cuirass_torn")

    # ================================================================== Beine
    mirror(lambda s, sx: (
        m.cube(f"thigh_{s}", (-2, -0.6, -2), (4, 7, 4), "trousers", inflate=0.08),
        m.bone(f"cuisse_{s}", f"thigh_{s}"),
        box(m, f"cuisse_{s}", -2.25, 2.25, 1.2, 5.4, -2.45, 0.9, "cuisse"),
        m.cube(f"shin_{s}", (-2, -0.6, -2), (4, 6, 4), "boot", inflate=-0.15),
        box(m, f"shin_{s}", -2.05, 2.05, 1.2, 5.3, -2.2, 2.05, "greave"),
        box(m, f"shin_{s}", -2.2, 2.2, -1.5, 1.3, -2.6, 0.4, "poleyn"),
        box(m, f"shin_{s}", -0.8, 0.8, -0.9, 0.7, -3.05, -2.5, "boss"),
        sbox(m, f"shin_{s}", sx, 2.0, 2.55, -1.4, 1.0, -1.7, 1.2, "poleyn"),
        box(m, f"foot_{s}", -1.95, 1.95, -0.8, 1.5, -2.1, 2.2, "sabaton"),
        box(m, f"foot_{s}", -1.85, 1.85, 0.0, 1.5, -3.7, -1.9, "sabaton"),
        box(m, f"foot_{s}", -1.45, 1.45, 0.55, 1.48, -4.6, -3.5, "sabaton"),
    ))
    # Waffenrock vorn und hinten (in zwei Gliedern), Beintaschen an den Seiten
    for part, z in (("skirt_f", -1), ("skirt_b", 1)):
        box(m, part, -3.0, 3.0, 0, 5.4, -0.35, 0.35, "tabard")
        box(m, part + "2", -3.05, 3.05, 0, 5.0, -0.36, 0.36, "tabard_low")
    relief(m, "skirt_f", TOWER, {"X": "embroidery", "o": None}, (0, 2.9, -0.35), px=0.40, depth=0.2, plane="front", sink=0.05)
    mirror(lambda s, sx: (
        box(m, f"tasset_{s}", -0.55, 0.55, 0, 2.6, -2.8, 2.8, "tasset"),
        box(m, f"tasset_{s}", -0.45, 0.45, 2.3, 4.6, -2.5, 2.5, "tasset"),
    ))

    # ================================================================== der Kriegshammer
    w = "weapon_r"
    m.bone("hammer", w)
    box(m, "hammer", -0.7, 0.7, -16.5, 9.0, -0.7, 0.7, "shaft")
    box(m, "hammer", -0.9, 0.9, -3.4, 3.4, -0.9, 0.9, "grip")
    box(m, "hammer", -0.9, 0.9, 5.0, 8.4, -0.9, 0.9, "grip")
    for y in (-4.4, 3.4, 4.2):
        box(m, "hammer", -1.05, 1.05, y, y + 0.8, -1.05, 1.05, "ring")
    box(m, "hammer", -1.3, 1.3, 8.4, 10.4, -1.3, 1.3, "pommel")
    box(m, "hammer", -1.0, 1.0, -15.2, -9.6, -1.0, 1.0, "langet")
    # der Kopf: Block, vorn die Schlagfläche, hinten der Dorn, oben ein Zinnenkranz
    box(m, "hammer", -2.7, 2.7, -21.0, -15.0, -4.6, 4.4, "hammer_side")
    box(m, "hammer", -3.4, 3.4, -21.8, -14.2, -6.8, -4.2, "hammer_face")
    box(m, "hammer", -2.9, 2.9, -21.2, -14.8, -7.6, -6.6, "hammer_face")
    box(m, "hammer", -3.1, 3.1, -21.5, -14.5, 3.4, 4.8, "hammer_rim")
    box(m, "hammer", -2.2, 2.2, -20.3, -15.7, 4.7, 6.6, "hammer_spike")
    box(m, "hammer", -1.5, 1.5, -19.4, -16.4, 6.5, 8.3, "hammer_spike")
    box(m, "hammer", -0.8, 0.8, -18.6, -17.0, 8.2, 10.0, "hammer_spike")
    box(m, "hammer", -1.9, 1.9, -22.3, -20.8, -1.9, 1.9, "hammer_rim")
    for x in (-1.75, 0.75):
        for z in (-1.75, 0.75):
            box(m, "hammer", x, x + 1.0, -23.3, -22.1, z, z + 1.0, "merlon")
    for plane, x in (("west", -2.7), ("east", 2.7)):
        relief(m, "hammer", TOWER, {"X": "silver_relief", "o": ("amethyst_glow", 0.1)}, (x, -18.0, -0.2), px=0.42, depth=0.3, plane=plane)

    # ================================================================== der Turmschild (am Riegel gehalten; −y oben, −z außen)
    m.bone("shield", "weapon_l", pivot=(0, 0, 0))
    box(m, "shield", -2.6, 2.6, -0.5, 0.5, -0.5, 0.5, "grip")
    mirror(lambda s, sx: sbox(m, "shield", sx, 2.0, 3.0, -0.9, 0.9, -3.7, 0.4, "iron_bar"))
    box(m, "shield", -4.0, 4.0, -11, 10, -4.7, -3.5, "shield")
    box(m, "shield", -4.3, 4.3, -12, -10.4, -5.1, -3.2, "shield_rim")
    box(m, "shield", -4.3, 4.3, 9.4, 11.0, -5.1, -3.2, "shield_rim")
    for x in (-4.3, -1.2, 1.9):
        box(m, "shield", x, x + 2.4, -14.0, -11.9, -5.05, -3.3, "merlon_big")
    relief(m, "shield", TOWER, {"X": "silver_relief", "o": ("silver_dark", 0.15)}, (0, -4.4, -4.7), px=0.66, depth=0.4)
    relief(m, "shield", GRATE, {"X": ("iron_bar", 0.3), "v": ("iron_bar", 0.25)}, (0, 5.2, -4.7), px=0.52, depth=0.3)
    mirror(lambda s, sx: (
        m.bone(f"shield_{s}", "shield", pivot=(3.9 * sx, 0, -4.2), rotation=(0, -24 * sx, 0)),
        sbox(m, f"shield_{s}", sx, 0, 3.7, -10.6, 9.6, -0.5, 0.6, "shield"),
        sbox(m, f"shield_{s}", sx, -0.1, 4.1, -11.6, -10.1, -0.9, 0.9, "shield_rim"),
        sbox(m, f"shield_{s}", sx, -0.1, 4.1, 9.0, 10.5, -0.9, 0.9, "shield_rim"),
        sbox(m, f"shield_{s}", sx, 3.2, 4.3, -10.4, 9.2, -0.85, 0.85, "shield_rim"),
        sbox(m, f"shield_{s}", sx, 1.2, 3.5, -13.4, -11.5, -0.8, 0.8, "merlon_big"),
    ))
    return m


# =============================================================================================
# Bemalen
# =============================================================================================

def _face(ctx: Ctx):
    p = P.Pos(ctx)
    row = FACE[min(15, int(p.v * 16))]
    c = row[min(15, int(p.u * 16))]
    pal = ctx.pal
    j = P.grain(ctx, 3) * 0.05
    if c in "hH":
        return tone(pal["hair"], (0.42 if c == "h" else 0.6) + (hash01(ctx.s, 5) - 0.5) * 0.2 + j)
    if c == "B":
        return tone(pal["hair"], 0.5 + (hash01(ctx.s, ctx.t, 6) - 0.5) * 0.3)
    if c == "w":
        return tone(pal["eye"], 0.95)
    if c == "i":
        return tone(pal["eye"], 0.55)
    if c == "p":
        return tone(pal["eye"], 0.05)
    if c == "x":
        return tone(pal["scar"], 0.6 + j)
    if c == "r":
        return mix(tone(pal["skin"], 0.35), tone(pal["blood"], 0.7), 0.35)
    v = {"s": 0.58, "S": 0.7, "d": 0.42, "D": 0.24, "f": 0.5}[c]
    if c == "f":
        v = 0.44 if ctx.t % 2 == 0 else 0.66
    v += P.curve(p, "front", 0.08) + j
    col = tone(pal["skin"], v)
    if c == "s" and 0.55 < p.v < 0.75:
        col = mix(col, tone(pal["scar"], 0.5), 0.18)                          # wettergerötete Wangen
    if ctx.params.get("broken") and hash01(ctx.s // 2, ctx.t // 2, 9) > 0.93:
        col = tone(pal["blood"], 0.6)
    return col


def _merlon(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.52 + P.curve(p, ctx.face, 0.12) + (0.14 if ctx.face == "top" else 0.0) + P.n3(ctx, 0.9, 0.9, 0.9, 211) * 0.2 + P.grain(ctx, 212) * 0.08
    if ctx.face in P.SIDES and p.t < p.px:
        v += 0.18
    if ctx.face in P.SIDES and p.b < p.px:
        v -= 0.14
    return tone(ctx.pal["silver"], v - 0.06)


def _wolf_head(ctx: Ctx):
    p = P.Pos(ctx)
    col = FUR(ctx)
    if ctx.face == "front":
        # die Augen des Wolfs: schmale dunkle Schlitze mit einem Rest Bernstein
        for a in (0.2, 0.8):
            if abs(p.u - a) < 0.13 and 0.38 < p.v < 0.56:
                return tone(ctx.pal["tail"], 0.2) if abs(p.u - a) > 0.05 else (150, 112, 50, 255)
    if ctx.face == "top" and abs(p.u - 0.5) < 0.12:
        col = shade(col, 0.72)
    return col


def _ear_wolf(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face == "front" and 0.25 < p.u < 0.75 and p.v > 0.3:
        return tone(ctx.pal["quilt"], 0.4)
    if ctx.face in ("front", "back") and p.v < 0.34 and (p.u < 0.2 or p.u > 0.8):
        return None
    return FUR(ctx)


def _fangs(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face == "bottom" or ctx.face == "top":
        return tone(ctx.pal["scar"], 0.1)
    n = ctx.s % 3
    big = ctx.face == "front" and (ctx.s <= 1 or ctx.s >= ctx.w - 2)
    if n == 2 and not big:
        return None
    return tone(ctx.pal["tooth"], 0.85 - p.v * 0.4)


def _braid(ctx: Ctx):
    k = (ctx.s + ctx.t) % 4 if ctx.face in ("front", "west") else (ctx.s - ctx.t) % 4
    v = 0.62 - (0.22 if k == 0 else 0.0) + (0.1 if k == 2 else 0.0) + P.grain(ctx, 77) * 0.08
    return tone(ctx.pal["hair"], v)


def _belt_motif(ctx: Ctx):
    return P.leather("leather", 0.42, stitch="tb", studs=1.6, stud_key="silver")(ctx)


def _strap(ctx: Ctx):
    return P.leather("leather", 0.35)(ctx) if ctx.params.get("broken") else None


def _lines(period: float, width: float, vertical: bool = False):
    def f(p, ctx):
        a = (ctx.s if vertical else ctx.t) * p.px
        return 1.0 if a % period < width - 1e-6 else 0.0
    return f


def _filigree(p, ctx):
    """Ranken auf dem Harnisch: zwei gegenläufige Wellen (nur auf den Seiten nahe der Kante)."""
    x, y, z = ctx.world
    import math
    a = math.sin(y * 1.7) * 0.9
    c = abs(x if ctx.face in ("front", "back") else z)
    lim = p.w / 2 - 1.3
    d = abs(c - lim - a * 0.35)
    return 0.8 if d < 0.24 and 0.8 < p.t and 0.8 < p.b else 0.0


FUR = P.fur("fur", "furtip", 0.46, length=2.4)


def _quilt(ctx: Ctx):
    """Das gesteppte Wams unter dem Harnisch; in der zweiten Phase mit Blutflecken, Verband und Rissen."""
    p = P.Pos(ctx)
    x, y, z = ctx.world
    a = x if ctx.face in ("front", "back") else z
    k1, k2 = (a + y) % 2.4, (a - y) % 2.4
    seam = min(k1, k2) < 0.45
    v = 0.6 + P.curve(p, ctx.face, 0.14) - (0.24 if seam else 0.0) + (0.08 if 0.9 < k1 < 1.7 and 0.9 < k2 < 1.7 else 0.0)
    v += P.grain(ctx, 51) * 0.05
    col = tone(ctx.pal["quilt"], v)
    if ctx.params.get("broken"):
        if ctx.face in P.SIDES:
            d = (y - 3.2) + (x if ctx.face in ("front", "back") else -4.5) * 0.35
            if abs(d) < 1.3:                                                    # der Verband quer über die Rippen
                w = 0.62 + (0.12 if int((y + x * 0.35) * 2) % 2 else -0.05) + P.grain(ctx, 52) * 0.06
                col = tone(ctx.pal["linen"], w)
                if P.n3(ctx, 0.9, 0.9, 0.9, 53) > 0.16 and ctx.face == "front":
                    col = mix(col, tone(ctx.pal["blood"], 0.8), 0.75)
        if P.n3(ctx, 0.5, 0.5, 0.5, 54) > 0.27:
            col = mix(col, tone(ctx.pal["blood"], 0.45), 0.6)
    return col


def materials(variant: str) -> dict:
    silver, steel = "silver", "steel"
    torn = P.cracked(P.plate(steel, silver, 0.46, rivets=2.0, scratch=0.03), 2.2)

    def cuirass_torn(ctx: Ctx):
        x, y, z = ctx.world
        a = x if ctx.face in ("front", "back") else z
        # gezackter Bruchrand
        bite = 0.5 + 0.9 * hash01(int(a * 1.3), 7) + 0.4 * hash01(int(a * 2.6), 8)
        p = P.Pos(ctx)
        if ctx.face in P.SIDES and ((y > 2.0 and p.t < bite) or (y <= 2.0 and p.b < bite)):
            return None
        return torn(ctx)

    crk = lambda f, a=1.0: P.cracked(f, a)  # noqa: E731
    mats = {
        # Haut, Haar, Kopf
        "skin": P.skin(), "nose_skin": P.skin(base=0.55), "ear": P.skin(base=0.5), "face": _face,
        "head": P.hair("hair", 0.42), "hair": P.hair("hair", 0.45, shine=0.22), "hair_low": P.hair("hair", 0.4),
        "beard": P.hair("hair", 0.56, wave=0.9, seed=83), "brow": P.hair("hair", 0.62, seed=84), "braid": _braid,
        # Stoff
        "quilt": _quilt, "quilt_low": _quilt, "trousers": P.cloth("quilt", 0.3, 0.1), "sleeve": P.leather("leather", 0.36),
        "tabard": P.cloth("purple", 0.5, 0.12, 2.2, hem=(("lr", 0.5, silver, 0.5),)),
        "tabard_low": P.cloth("purple", 0.42, 0.12, 2.2, hem=(("lr", 0.5, silver, 0.5), ("b", 1.0, silver, 0.52)), torn=2.6),
        "cape_top": P.cloth("purple", 0.42, 0.16, 2.9, hem=(("lr", 0.5, silver, 0.45),)),
        "cape": P.cloth("purple", 0.42, 0.17, 2.9, hem=(("lr", 0.5, silver, 0.45),)),
        "cape_low": P.cloth("purple", 0.38, 0.17, 2.9, hem=(("lr", 0.5, silver, 0.42),)),
        "embroidery": P.cloth(silver, 0.62, 0.12, 2.9, weave=0.12),
        "ermine": P.fur("ermine", None, 0.62, length=2.0, spots="tail", seed=75),
        "fur": FUR,
        # der Wolf
        "wolf_head": _wolf_head, "wolf_snout": P.fur("fur", "furtip", 0.55, length=1.6, seed=73), "wolf_ear": _ear_wolf,
        "nose": P.leather("tail", 0.5), "fangs": _fangs, "paw": P.fur("fur", "furtip", 0.58, length=1.4, seed=74),
        "claws": lambda ctx: tone(ctx.pal["tooth"], 0.6 - P.Pos(ctx).v * 0.5) if ctx.s % 3 != 2 or ctx.face not in ("front", "back") else None,
        # Metall
        "mail": P.mail(), "cuirass": crk(P.plate(steel, silver, 0.42, engrave=_filigree, engrave_key=silver, rivets=0)),
        "breast": crk(P.plate(steel, silver, 0.5, ridge=True, rnd=0.2)), "lame": crk(P.plate(steel, silver, 0.46, rim=0.5, trim_sides="b", rivets=0)),
        "gorget": P.plate(steel, silver, 0.48, trim_sides="t", rivets=1.6),
        "pauldron": crk(P.plate(steel, silver, 0.48, rivets=2.0, engrave=None)), "haute": P.plate(steel, silver, 0.5),
        "plate_arm": P.plate(steel, silver, 0.44, trim_sides="tb"), "vambrace": crk(P.plate(steel, silver, 0.46, trim_sides="tb", ridge=True)),
        "cuff": P.plate(steel, silver, 0.5, trim_sides="b", rivets=1.5), "couter": P.plate(steel, silver, 0.52),
        "gauntlet": P.plate(steel, None, 0.44, engrave=_lines(1.0, 0.5)), "glove": P.leather("leather", 0.3),
        "cuisse": crk(P.plate(steel, silver, 0.46, ridge=True)), "greave": crk(P.plate(steel, silver, 0.45, ridge=True, trim_sides="tb")),
        "poleyn": P.plate(steel, silver, 0.54), "sabaton": P.plate(steel, silver, 0.42, trim_sides="t", engrave=_lines(1.5, 0.5)),
        "tasset": crk(P.plate(steel, silver, 0.48, rivets=1.8)), "boot": P.leather("leather", 0.3),
        "spike": P.plate(silver, None, 0.5), "boss": P.plate(silver, None, 0.62), "cuirass_torn": cuirass_torn, "strap": _strap,
        "belt": _belt_motif, "buckle": P.plate(silver, silver, 0.55), "chain": lambda ctx: tone(ctx.pal[silver], 0.72 if ctx.s % 3 else 0.2),
        "clasp": P.plate(silver, silver, 0.6), "ring": P.band(silver, 0.6),
        "silver_relief": P.plate(silver, None, 0.62, rnd=0.1, worn=0.5), "silver_dark": P.plate("iron", None, 0.3),
        "crown": P.band("silver", 0.5, motif=lambda p, ctx: 0.85 if (ctx.s // 2) % 3 == 1 and 0.35 < p.v < 0.65 else 0.0, motif_key="amethyst"),
        "crown_tower": P.plate(silver, silver, 0.52), "merlon": _merlon, "amethyst": P.gem("amethyst"),
        # Hammer und Schild
        "shaft": P.wood("leather", 0.4), "grip": P.leather("leather", 0.5, stitch=None), "pommel": P.plate(silver, None, 0.52),
        "langet": P.plate("iron", None, 0.55), "hammer_side": P.plate("iron", silver, 0.52, rivets=2.0, scratch=0.03),
        "hammer_face": P.plate("iron", silver, 0.62, scratch=0.06, rivets=0), "hammer_rim": P.plate(silver, None, 0.5),
        "hammer_spike": P.plate("iron", None, 0.6, scratch=0.04), "amethyst_glow": P.gem("amethyst"),
        "shield": P.plate("purple", "iron", 0.5, rim=0.5, rnd=0.12, scratch=0.025, seed=17),
        "shield_rim": P.plate("iron", silver, 0.55, rivets=2.0), "merlon_big": P.plate("iron", silver, 0.6), "iron_bar": P.plate("iron", None, 0.55),
    }
    return mats
