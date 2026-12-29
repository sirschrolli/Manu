"""
Fürst Kasimir (Fürstentum Dornfels, goldene Sonne): ein eitler, durchtrainierter Fechter in den besten Jahren – kastanienbraunes
Haar, gestutzter Bart, ein goldener Ohrring. Hinter seinem Kopf steht eine Sonnenkrone aus Strahlen, auf der vergoldeten Brust
leuchtet ein Sonnengesicht. Geschlitzte Puffärmel in Orange und Gelb, eine Schärpe, der halbe Umhang nur auf der linken Schulter,
hohe Stulpenstiefel.

Waffe: die Doppelklinge – zwei geflammte Klingen an einem Griff, an jeder Klinge eine kleine Sonne. In der zweiten Phase springt sie
in der Mitte auseinander: dann ficht er mit zwei Schwertern, ohne Harnisch und ohne Umhang, das Hemd zerrissen.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, shade
from . import paint as P
from .parts import SUN, box, mirror, relief, sbox
from .paint import stops, tone
from .rig import skeleton

PALETTE = {
    "gold": stops("#3a2206", "#65400d", "#96661a", "#c38e2b", "#e3b64a", "#f6d97e", "#fff3c0"),
    "orange": stops("#3e1604", "#6b2a08", "#9c420e", "#c9611a", "#e6822c", "#f6a552", "#ffcb8c"),
    "yellow": stops("#6b4708", "#9c6d10", "#cb961f", "#ecbb3c", "#fbd968", "#fff0a6"),
    "brown": stops("#170c06", "#29170c", "#402515", "#5b3820", "#784d2f", "#976a46", "#b98d68"),
    "steel": stops("#181a1e", "#2c3037", "#474d57", "#69717d", "#8f98a4", "#b8c0ca", "#e2e7ec"),
    "blade": stops("#5a4a34", "#8d7a5a", "#bfae8c", "#e2d6bb", "#f8f1df", "#ffffff"),
    "linen": stops("#7a6c54", "#a39478", "#c9bb9e", "#e6dbc3", "#f8f1e1", "#ffffff"),
    "hair": stops("#1c0d06", "#351a0c", "#512b15", "#704021", "#8f5930", "#ad7646", "#c99463"),
    "skin": stops("#4a2a1a", "#744630", "#9f684a", "#c48c69", "#dfad8a", "#f0c8a8", "#fae0c8"),
    "eye": stops("#100806", "#3c2410", "#7c5424", "#c69a4c", "#f8f4ea"),
    "leather": stops("#170d07", "#2b190d", "#432a17", "#5f3e25", "#7d5737", "#9f7752"),
    "ruby": stops("#3e0a04", "#7e1c08", "#c23c10", "#f07424", "#ffb45c", "#fff0cc"),
    "blood": stops("#2e0606", "#4f0c0b", "#771513", "#9c2320"),
    "fur": stops("#20120a", "#392213", "#573720", "#785033", "#9a6f4b", "#bd946d"),
}
PALETTES = {"kasimir": PALETTE, "kasimir_broken": PALETTE}

FACE = (
    "hhhhhhhhhhhhhhhh",
    "hhhhhhhhhhhhhhhh",
    "hhhsSSShhSSSshhh",
    "hhsSSSSSSSSSSshh",
    "hhSSSSSSSSSSSShh",
    "hsSSSSSSSSSSSSsh",
    "hsBBBBSSSSBBBBsh",
    "hssddddSSddddssh",
    "hsdwwipddpiwwdsh",
    "hssdddsSSsdddssh",
    "hsrSSssSSssSSrsh",
    "hssrSSdSSdSSrssh",
    "hbssmmmmmmmmssbh",
    "bbbmmddrrddmmbbb",
    "bbbbbbbrrbbbbbbb",
    "hbbbbbbbbbbbbbbh",
)

WHOLE = ("plate_chest", "plate_belly", "gorget", "cape1", "plate_shoulder_l", "blade_b", "center")
BROKEN = ("blade_c", "bandage")


def sword(m: Model, bone: str, sign: int):
    """Eine geflammte Klinge mit kleiner Sonne am Ansatz, nach oben (sign −1) oder unten (+1)."""
    def y(a, b):
        return (min(a * sign, b * sign), max(a * sign, b * sign))
    # Griffhälfte, Zwinge, Sonne
    y0, y1 = y(0.0, 5.4)
    box(m, bone, -0.62, 0.62, y0, y1, -0.62, 0.62, "grip")
    y0, y1 = y(5.2, 6.4)
    box(m, bone, -1.0, 1.0, y0, y1, -1.0, 1.0, "gold")
    y0, y1 = y(6.2, 9.4)
    box(m, bone, -0.62, 0.62, y0, y1, -1.6, 1.6, "gold")
    for sx in (-1, 1):
        sbox(m, bone, sx, 0.5, 0.95, y(7.2, 8.4)[0], y(7.2, 8.4)[1], -0.6, 0.6, "ruby")
    # Strahlen der Parierstange
    for i, (r, ln) in enumerate(((58, 3.0), (90, 3.4), (122, 3.0))):
        for q in (-1, 1):
            n = f"{bone}_ray{i}{'a' if q < 0 else 'b'}"
            m.bone(n, bone, pivot=(0, 7.8 * sign, 0), rotation=(q * r if sign < 0 else 180 - q * r, 0, 0))
            box(m, n, -0.4, 0.4, -1.3 - ln, -1.3, -0.45, 0.45, "gold_ray")
    # die Klinge: neun Glieder, wellenförmig versetzt, zur Spitze schmaler
    n = 9
    for i in range(n):
        a, b = 9.2 + i * 1.9, 9.2 + (i + 1) * 1.9 + 0.05
        w = 1.55 - 0.055 * i
        off = 0.42 * math.sin(i * math.pi / 1.5) * (1 - i / (n + 2))
        y0, y1 = y(a, b)
        box(m, bone, -0.3, 0.3, y0, y1, -w + off, w + off, "blade")
        box(m, bone, -0.42, 0.42, y0, y1, -0.4 + off * 0.6, 0.4 + off * 0.6, "blade_core")
    y0, y1 = y(9.2 + n * 1.9, 9.2 + n * 1.9 + 1.5)
    box(m, bone, -0.26, 0.26, y0, y1, -0.7, 0.7, "blade")
    y0, y1 = y(9.2 + n * 1.9 + 1.4, 9.2 + n * 1.9 + 2.6)
    box(m, bone, -0.22, 0.22, y0, y1, -0.35, 0.35, "blade")


def build() -> Model:
    m = Model("kasimir", 256, 256)
    m.tex_res = 2
    skeleton(m)

    # ================================================================== Hemd und Wams
    box(m, "chest", -4.1, 4.1, -7, 0, -2.2, 2.2, "shirt", 0.02)
    box(m, "chest", -3.4, 3.4, -5.9, -2.6, -2.7, -2.1, "shirt")
    box(m, "chest", -2.5, 2.5, -7.8, -7, -1.8, 1.8, "ruff")
    box(m, "belly", -3.5, 3.5, -4.8, 0.4, -2.05, 2.05, "shirt")
    box(m, "hips", -3.8, 3.8, -1.2, 1.8, -2.35, 2.35, "breeches")
    box(m, "neck", -1.4, 1.4, -1.6, 1.0, -1.4, 1.4, "skin")
    m.bone("bandage", "belly")
    box(m, "bandage", -3.65, 3.65, -3.6, -1.2, -2.25, 2.25, "bandage")

    # ================================================================== der vergoldete Harnisch mit dem Sonnengesicht
    m.bone("plate_chest", "chest")
    box(m, "plate_chest", -4.5, 4.5, -6.9, 0.1, -2.7, 2.7, "cuirass", 0.06)
    box(m, "plate_chest", -3.7, 3.7, -6.2, -0.6, -3.6, -2.6, "breast")
    relief(m, "plate_chest", SUN, {"X": "sun_relief", "o": ("sun_dark", 0.12)}, (0, -3.4, -3.6), px=0.5, depth=0.42)
    for sx in (-1, 1):                                                         # Armlochkragen
        sbox(m, "plate_chest", sx, 3.7, 4.8, -6.6, -1.8, -3.0, 3.0, "gold")
    m.bone("plate_belly", "belly")
    for i, (w, y) in enumerate(((4.1, -4.5), (3.95, -3.1), (4.05, -1.7))):
        box(m, "plate_belly", -w, w, y, y + 1.6, -2.55 - 0.08 * i, 2.55 + 0.08 * i, "lame")
    m.bone("gorget", "chest")
    box(m, "gorget", -3.0, 3.0, -8.3, -6.6, -2.7, 2.5, "gorget")
    # Schärpe und Gürtel mit Sonnenschnalle
    box(m, "hips", -4.15, 4.15, -1.7, 0.4, -2.8, 2.8, "sash")
    box(m, "hips", -4.0, 4.0, -0.2, 1.0, -2.95, 2.95, "belt")
    box(m, "hips", -1.3, 1.3, -1.2, 1.4, -3.5, -2.8, "gold")
    box(m, "hips", -0.6, 0.6, -0.5, 0.7, -3.8, -3.4, "ruby")
    m.bone("sash_end", "hips", pivot=(-3.6, 0.2, -2.4), rotation=(-4, 0, 8))
    box(m, "sash_end", -1.0, 1.0, 0, 6.2, -0.35, 0.35, "sash_end")
    box(m, "sash_end", -1.0, 1.0, 6.1, 7.3, -0.3, 0.3, "fringe")

    # ================================================================== Schöße (kurz, gezackt) und Pluderhosen
    for part in ("skirt_f", "skirt_b"):
        for i in range(4):
            x = -3.6 + i * 1.8
            box(m, part, x + 0.06, x + 1.74, 0, 3.2 + (0.5 if i in (1, 2) else 0), -0.32, 0.32, "tab_a" if i % 2 else "tab_b")
    mirror(lambda s, sx: [box(m, f"tasset_{s}", -0.35, 0.35, -0.2, 3.4, -2.7 + i * 1.8, -1.0 + i * 1.8, "tab_b" if i % 2 else "tab_a") for i in range(3)])

    # ================================================================== der halbe Umhang (linke Schulter)
    m.bone("cape1", "chest", pivot=(1.6, -6.2, 2.9), rotation=(6, 8, -3))
    box(m, "cape1", -3.6, 4.6, 0, 8.0, 0, 0.75, "cape")
    m.bone("cape2", "cape1", pivot=(0.4, 7.8, 0))
    box(m, "cape2", -4.0, 4.6, 0, 7.4, 0.02, 0.73, "cape")
    relief(m, "cape2", SUN, {"X": "embroidery", "o": None}, (0.3, 1.2, 0.74), px=0.56, depth=0.16, plane="back", sink=0.05)
    m.bone("cape3", "cape2", pivot=(0, 7.2, 0))
    box(m, "cape3", -4.3, 4.8, 0, 3.0, 0, 0.75, "cape_low")
    box(m, "cape3", -4.5, 5.0, 2.7, 4.2, -0.2, 0.95, "fur")
    # der Umhang liegt vorn über der linken Schulter, gehalten von einer Sonnenspange und einer Kordel
    m.bone("plate_shoulder_l", "shoulder_l")
    box(m, "plate_shoulder_l", -2.0, 3.0, -2.9, 0.4, -2.9, 3.4, "drape")
    box(m, "plate_shoulder_l", 0.2, 3.3, 0.2, 2.6, -2.7, 3.2, "drape")
    box(m, "plate_shoulder_l", 0.9, 3.5, 2.4, 4.4, -2.3, 3.0, "drape_hem")
    box(m, "plate_shoulder_l", -2.4, 1.2, -3.3, -1.9, -3.1, 3.4, "fur")
    box(m, "plate_shoulder_l", -2.2, -0.2, -2.3, -0.3, -3.7, -2.8, "gold")
    box(m, "plate_shoulder_l", -1.7, -0.7, -1.8, -0.8, -4.0, -3.6, "ruby")

    # ================================================================== Kopf
    m.cube("head", (-4, -8, -4), (8, 8, 8), {"front": "face", "*": "head"}, inflate=-0.55)
    box(m, "head", -0.6, 0.6, -4.4, -2.5, -4.25, -3.4, "nose_skin")
    mirror(lambda s, sx: (
        m.bone(f"brow_{s}", "head", pivot=(1.9 * sx, -4.8, -3.5), rotation=(0, 0, -7 * sx)),
        box(m, f"brow_{s}", -1.3, 1.3, -0.35, 0.25, -0.35, 0.2, "brow"),
        sbox(m, "head", sx, 3.35, 4.0, -4.6, -2.7, -0.9, 0.5, "ear"),
        m.bone(f"moustache_{s}", "head", pivot=(0.2 * sx, -1.95, -3.7), rotation=(0, 0, 8 * sx)),
        sbox(m, f"moustache_{s}", sx, -0.2, 1.9, -0.35, 0.35, -0.5, 0.3, "beard"),
        sbox(m, f"moustache_{s}", sx, 1.7, 2.4, -0.95, -0.1, -0.45, 0.2, "beard"),
        # kinnlanges Haar, nach hinten gelegt
        sbox(m, "head", sx, 3.1, 4.05, -7.3, -0.6, -2.0, 3.0, "hair"),
        sbox(m, "head", sx, 2.6, 3.7, -7.4, -4.6, -3.8, -1.8, "hair"),
        m.bone(f"curl_{s}", "head", pivot=(3.7 * sx, -0.8, 0.6), rotation=(4, 0, -5 * sx)),
        box(m, f"curl_{s}", -0.6, 0.6, -0.4, 2.2, -1.6, 1.6, "hair"),
    ))
    box(m, "head", 3.6, 4.1, -2.6, -1.4, -0.4, 0.1, "gold")                       # der Ohrring
    box(m, "head", -3.6, 3.6, -8.0, -7.1, -3.7, 3.4, "hair")
    m.bone("quiff", "head", pivot=(0, -7.4, -3.2), rotation=(14, 0, 0))
    box(m, "quiff", -2.8, 2.6, -1.0, 0.6, -0.9, 1.6, "hair")
    box(m, "head", -3.6, 3.6, -7.6, -0.4, 2.6, 4.1, "hair")
    m.bone("hair1", "head", pivot=(0, -0.6, 3.2), rotation=(6, 0, 0))
    box(m, "hair1", -3.3, 3.3, 0, 2.6, -0.8, 0.9, "hair")
    # Kinnbart
    m.bone("beard1", "head", pivot=(0, -0.9, -3.3), rotation=(-4, 0, 0))
    box(m, "beard1", -2.0, 2.0, -0.2, 0.9, -0.5, 0.8, "beard")
    box(m, "beard1", -1.0, 1.0, 0.6, 1.9, -0.55, 0.6, "beard")
    # die Sonnenkrone: goldener Reif, dahinter ein Kranz aus Strahlen (lang und kurz im Wechsel)
    m.bone("crown", "head", pivot=(0, -6.3, 0))
    box(m, "crown", -3.75, 3.75, -0.8, 0.45, -4.0, -3.3, "circlet")
    box(m, "crown", -3.75, 3.75, -0.8, 0.45, 3.3, 4.25, "circlet")
    for sx in (-1, 1):
        sbox(m, "crown", sx, 3.25, 4.2, -0.8, 0.45, -3.8, 4.0, "circlet")
    box(m, "crown", -1.0, 1.0, -1.5, 0.8, -4.35, -3.5, "gold")
    box(m, "crown", -0.55, 0.55, -0.95, 0.25, -4.65, -4.2, "ruby")
    m.bone("halo", "crown", pivot=(0, 0.0, 0.6), rotation=(-7, 0, 0))
    n = 11
    for i in range(n):
        t = (i - (n - 1) / 2) / ((n - 1) / 2)
        long = i % 2 == 1
        m.bone(f"ray{i}", "halo", rotation=(0, 0, t * 84))
        ln = 5.4 if long else 3.4
        box(m, f"ray{i}", -0.68, 0.68, -3.6 - ln * 0.55, -1.6, -0.35, 0.35, "ray")
        box(m, f"ray{i}", -0.38, 0.38, -3.6 - ln, -3.5 - ln * 0.5, -0.28, 0.28, "ray_tip")
    for i in range(9):                                                          # der Kamm, aus dem die Strahlen wachsen
        t = (i - 4) / 4.5
        m.bone(f"arc{i}", "halo", rotation=(0, 0, t * 84))
        box(m, f"arc{i}", -0.95, 0.95, -3.9, -2.6, -0.5, 0.5, "circlet")

    # ================================================================== Arme: geschlitzte Puffärmel, goldene Armschienen
    mirror(lambda s, sx: (
        m.cube(f"arm_{s}", (-2, -1.4, -2), (4, 7, 4), "sleeve_in", inflate=-0.35),
        m.bone(f"puff_{s}", f"arm_{s}"),
        box(m, f"puff_{s}", -2.5, 2.5, -2.0, 1.1, -2.5, 2.5, "puff"),
        box(m, f"puff_{s}", -2.8, 2.8, -1.4, 0.6, -2.8, 2.8, "puff"),
        box(m, f"puff_{s}", -2.0, 2.0, 1.0, 1.8, -2.0, 2.0, "cuff_gold"),
        box(m, f"puff_{s}", -2.3, 2.3, 1.7, 4.0, -2.3, 2.3, "puff2"),
        box(m, f"puff_{s}", -1.95, 1.95, 3.9, 4.6, -1.95, 1.95, "cuff_gold"),
        m.cube(f"forearm_{s}", (-2, -0.6, -2), (4, 6, 4), "sleeve_in", inflate=-0.4),
        box(m, f"forearm_{s}", -1.9, 1.9, 1.0, 5.0, -1.9, 1.9, "vambrace"),
        box(m, f"forearm_{s}", -2.05, 2.05, -1.1, 1.0, -1.9, 2.3, "couter"),
        box(m, f"forearm_{s}", -0.8, 0.8, -0.8, 0.7, 2.2, 2.9, "ruby_mount"),
        m.cube(f"hand_{s}", (-1.5, 0, -1.5), (3, 3, 3), "glove", inflate=0.1),
        box(m, f"hand_{s}", -1.85, 1.85, -0.3, 0.9, -1.85, 1.85, "glove_cuff"),
    ))
    m.bone("plate_shoulder_r", "shoulder_r")
    box(m, "plate_shoulder_r", -3.0, 1.8, -2.8, -0.9, -3.0, 3.0, "pauldron")
    box(m, "plate_shoulder_r", -3.3, 0.8, -1.2, 0.4, -2.8, 2.8, "pauldron")
    for i, (r, ln) in enumerate(((-64, 2.6), (-32, 3.2), (0, 3.6), (32, 3.2), (64, 2.6))):   # Strahlen am Schulterstück
        m.bone(f"sray{i}", "plate_shoulder_r", pivot=(-2.4, -1.8, 0), rotation=(r, 0, -58))
        box(m, f"sray{i}", -0.4, 0.4, -0.8 - ln, -0.6, -0.45, 0.45, "ray")

    # ================================================================== Beine: Pluderhosen, Stulpenstiefel mit goldenen Knien
    mirror(lambda s, sx: (
        m.cube(f"thigh_{s}", (-2, -0.6, -2), (4, 7, 4), "hose", inflate=-0.1),
        box(m, f"thigh_{s}", -2.5, 2.5, -0.4, 3.6, -2.55, 2.55, "pluder"),
        box(m, f"thigh_{s}", -2.05, 2.05, 3.5, 4.2, -2.1, 2.1, "cuff_gold"),
        m.cube(f"shin_{s}", (-2, -0.6, -2), (4, 6, 4), "boot", inflate=-0.2),
        box(m, f"shin_{s}", -2.3, 2.3, -1.9, 0.9, -2.3, 2.3, "boot_fold"),
        box(m, f"shin_{s}", -1.3, 1.3, -1.6, 0.9, -2.95, -2.2, "gold"),
        box(m, f"shin_{s}", -0.5, 0.5, -0.8, 0.2, -3.25, -2.85, "ruby"),
        box(m, f"foot_{s}", -1.75, 1.75, -0.7, 1.5, -1.9, 1.9, "boot"),
        box(m, f"foot_{s}", -1.65, 1.65, 0.2, 1.5, -3.9, -1.7, "boot_toe"),
        box(m, f"foot_{s}", -1.2, 1.2, 0.6, 1.48, -4.7, -3.7, "boot_toe"),
        box(m, f"foot_{s}", -1.85, 1.85, -0.9, -0.1, -2.0, 2.0, "belt"),
        box(m, f"foot_{s}", -0.3, 0.3, -0.7, -0.1, 1.9, 3.1, "gold"),
    ))

    # ================================================================== die Doppelklinge
    m.bone("blade_a", "weapon_r")
    sword(m, "blade_a", -1)
    m.bone("blade_b", "weapon_r")
    sword(m, "blade_b", 1)
    m.bone("center", "weapon_r")
    box(m, "center", -0.95, 0.95, -0.7, 0.7, -0.95, 0.95, "gold")
    m.bone("blade_c", "weapon_l")
    sword(m, "blade_c", -1)
    return m


# =============================================================================================
# Bemalen
# =============================================================================================

def _face(ctx: Ctx):
    p = P.Pos(ctx)
    c = FACE[min(15, int(p.v * 16))][min(15, int(p.u * 16))]
    pal = ctx.pal
    j = P.grain(ctx, 3) * 0.04
    if c == "h":
        return tone(pal["hair"], 0.46 + (hash01(ctx.s, 5) - 0.5) * 0.22 + j)
    if c in "bm":
        return mix(tone(pal["hair"], 0.42 + (hash01(ctx.s, ctx.t, 6) - 0.5) * 0.22), tone(pal["skin"], 0.45), 0.25 if c == "b" else 0.0)
    if c == "B":
        return tone(pal["hair"], 0.3)
    if c == "w":
        return tone(pal["eye"], 0.97)
    if c == "i":
        return tone(pal["eye"], 0.55)
    if c == "p":
        return tone(pal["eye"], 0.05)
    if c == "r":
        if ctx.t >= 13:
            return mix(tone(pal["skin"], 0.45), tone(pal["blood"], 0.95), 0.45)
        return mix(tone(pal["skin"], 0.66), tone(pal["orange"], 0.6), 0.2)
    v = {"s": 0.6, "S": 0.71, "d": 0.44}[c] + P.curve(p, "front", 0.07) + j
    col = tone(pal["skin"], v)
    if ctx.params.get("broken") and hash01(ctx.s // 2, ctx.t // 2, 19) > 0.94:
        col = tone(pal["blood"], 0.7)
    return col


def _sun_metal(ctx: Ctx):
    return P.plate("gold", None, 0.66, rnd=0.1, worn=0.5)(ctx)


def _stripes(a: str, b: str, width: float, base: float = 0.5, puff: float = 0.24, slit: float = 0.0):
    """Geschlitzter Stoff: Streifen in zwei Farben, gewölbt; ``slit``: Anteil, in dem das Hemd hervorschaut."""

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        x, y, z = ctx.local
        q = x if ctx.face in ("front", "back", "top", "bottom") else z
        k = (q + 20.0) / width
        i, f = math.floor(k), k % 1.0
        v = base + puff * (0.5 - abs(p.v - 0.42) * 1.5) + P.curve(p, ctx.face, 0.1) + P.grain(ctx, 33) * 0.05
        v += 0.10 * math.cos((f - 0.5) * math.pi) - 0.05
        if slit and abs(f - 0.5) > 0.5 - slit / 2:
            return tone(ctx.pal["linen"], v + 0.12)
        return tone(ctx.pal[a if i % 2 == 0 else b], v)

    return paint


def _shirt(ctx: Ctx):
    p = P.Pos(ctx)
    x, y, z = ctx.world
    v = 0.62 + P.folds(ctx, 1.7, 44) * 0.12 + P.curve(p, ctx.face, 0.12) + P.grain(ctx, 45) * 0.04
    if ctx.face == "front" and ctx.cube.bone.name == "chest":
        if abs(x) < 1.6 - (y + 2.4) * 0.35 and y < 2.2:                           # offener Kragen, darunter Haut
            return P.skin(base=0.58)(ctx)
    col = tone(ctx.pal["linen"], v)
    if ctx.params.get("broken"):
        if P.n3(ctx, 0.55, 0.55, 0.55, 46) > 0.24:
            return P.skin(base=0.5)(ctx)
        if P.n3(ctx, 0.8, 0.8, 0.8, 47) > 0.24:
            return mix(col, tone(ctx.pal["blood"], 0.75), 0.7)
    return col


def _bandage(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.7 + (0.14 if ctx.t % 3 == 1 else -0.08 if ctx.t % 3 == 2 else 0.02) + P.grain(ctx, 48) * 0.06
    col = tone(ctx.pal["linen"], v)
    if P.n3(ctx, 0.8, 0.8, 0.8, 49) > 0.14 and ctx.face in ("front", "west"):
        col = mix(col, tone(ctx.pal["blood"], 0.85), 0.8)
    return col


def _blade(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face in ("west", "east"):
        d = min(p.l, p.r)
        v = 0.62 + (0.3 if d < p.px else 0.0) - 0.1 * (d > 1.0) + P.n3(ctx, 0.8, 0.8, 0.8, 71) * 0.14 + P.grain(ctx, 72) * 0.05
        return tone(ctx.pal["blade"], v)
    return tone(ctx.pal["blade"], 0.92 if ctx.face in ("front", "back") else 0.6)


def _blade_core(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.62 + P.n3(ctx, 0.6, 0.6, 0.6, 73) * 0.16 + (0.12 if (ctx.t % 6) == 0 else 0.0)
    col = tone(ctx.pal["gold"], v)
    return col


def _cape(ctx: Ctx):
    if ctx.face == "front":
        return P.cloth("yellow", 0.42, 0.14, 2.4)(ctx)
    return P.cloth("orange", 0.5, 0.16, 2.5, hem=(("lr", 0.5, "gold", 0.6),))(ctx)


def materials(variant: str) -> dict:
    gold, steel = "gold", "steel"
    g = P.plate(gold, None, 0.56, worn=0.5)
    return {
        "skin": P.skin(), "nose_skin": P.skin(base=0.66), "ear": P.skin(base=0.55), "face": _face, "head": P.hair("hair", 0.42, shine=0.2),
        "hair": P.hair("hair", 0.5, shine=0.25, wave=1.0), "beard": P.hair("hair", 0.42), "brow": P.hair("hair", 0.28),
        "shirt": _shirt, "ruff": P.cloth("linen", 0.75, 0.2, 0.9), "bandage": _bandage,
        "breeches": P.cloth("brown", 0.42, 0.1), "hose": P.cloth("brown", 0.38, 0.1, 1.5), "pluder": _stripes("orange", "brown", 1.25, 0.5, 0.26, 0.0),
        "puff": _stripes("orange", "yellow", 1.25, 0.52, 0.26, 0.22), "puff2": _stripes("orange", "yellow", 1.15, 0.48, 0.24, 0.22),
        "sleeve_in": P.cloth("linen", 0.62, 0.12, 1.4), "cuff_gold": P.band(gold, 0.6), "tab_a": P.cloth("orange", 0.5, 0.08, hem=(("lrb", 0.5, gold, 0.6),)),
        "tab_b": P.cloth("brown", 0.5, 0.08, hem=(("lrb", 0.5, gold, 0.6),)),
        "cuirass": P.plate(gold, None, 0.46, rnd=0.2, engrave=lambda p, c: 0.7 if (c.s + c.t) % 6 == 0 and p.edge() > 1 else 0.0),
        "breast": P.plate("orange", gold, 0.36, rim=0.5, rnd=0.24, seed=23), "sun_relief": _sun_metal, "sun_dark": P.plate("brown", None, 0.4),
        "gold": g, "lame": P.plate(gold, "brown", 0.52, trim_sides="b"), "gorget": P.plate(gold, None, 0.5, rivets=0), "sash": P.cloth("yellow", 0.52, 0.18, 1.6),
        "belt": P.leather("leather", 0.44, stitch="tb"), "ruby": P.gem("ruby"), "ruby_mount": g, "sash_end": P.cloth("yellow", 0.5, 0.14, 1.2, torn=0.8),
        "fringe": lambda ctx: tone(ctx.pal[gold], 0.6 - P.Pos(ctx).v * 0.2) if ctx.s % 2 == 0 else None,
        "cape": _cape, "cape_low": _cape, "embroidery": P.cloth(gold, 0.7, 0.12, 2.5, weave=0.14), "fur": P.fur("fur", None, 0.52, length=1.8),
        "drape": P.cloth("orange", 0.5, 0.16, 2.3), "drape_hem": P.cloth("orange", 0.46, 0.16, 2.3, hem=(("b", 1.0, gold, 0.62),)),
        "circlet": P.band(gold, 0.58, motif=lambda p, c: 0.8 if c.s % 4 == 1 and 0.3 < p.v < 0.7 else 0.0, motif_key="orange"),
        "ray": P.plate(gold, None, 0.6, ridge=True, rnd=0.06, worn=0.6), "ray_tip": P.plate(gold, None, 0.78, rnd=0.05, worn=0.5), "gold_ray": P.plate(gold, None, 0.64),
        "vambrace": P.plate(gold, "brown", 0.54, trim_sides="tb", ridge=True), "couter": P.plate(gold, None, 0.6), "glove": P.leather("leather", 0.5),
        "glove_cuff": P.leather("leather", 0.6, stitch="t"), "pauldron": P.plate(gold, "brown", 0.56, trim_sides="b"),
        "boot": P.leather("leather", 0.42), "boot_fold": P.leather("leather", 0.62, stitch="tb"), "boot_toe": P.leather("leather", 0.46),
        "grip": P.leather("brown", 0.5), "blade": _blade, "blade_core": _blade_core,
    }
