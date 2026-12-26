"""
Asterion, der Minotaurus (3.1.1): ein Stiermensch, fast drei Blöcke groß – breite, vorgebeugte Brust unter dunkelbraunem,
fast schwarzem Fell, ein mächtiger Stierkopf mit hellen, nach vorn geschwungenen Hörnern, glühend roten Augen und einem
goldenen Ring in den Nüstern, ein Buckel aus zottigem Fell über Nacken und Schultern, Arme wie Baumstämme mit Armschienen aus
Bronze, eine Schulterplatte links, ein Lendenschurz aus altem Rot an einem Ledergurt; Hinterläufe wie ein Stier (auf den
Hufen), ein Schwanz mit Quaste. In der Rechten die Labrys – eine Doppelaxt mit zwei Halbmonden aus Stahl.

Knochen-Namen werden in MinotaurModel (Java) für die Animationen verwendet (schwerer Gang, Atmen, Schwanz, Hieb, Ansturm mit
gesenktem Kopf, Hufschlag, Wirbel, Brüllen, Taumeln, Schlaf).
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, hexc, mix, noise3, pick, rel_y

PALETTES = {
    "minotaur": {
        "fur": [hexc(c) for c in ("#1c120c", "#2e1e14", "#43301f", "#5a4029", "#735336", "#8c6845", "#a68057")],
        "hump": [hexc(c) for c in ("#0e0a08", "#1a120e", "#291c14", "#3a291d", "#4e3828", "#664a34")],
        "muzzle": [hexc(c) for c in ("#2a201c", "#3e302a", "#54443c", "#6e5c52", "#8a786c", "#a8968a")],
        "nose": [hexc(c) for c in ("#0a0808", "#181212", "#281e1c", "#3a2e2a")],
        "horn": [hexc(c) for c in ("#5a4e3e", "#7e705a", "#a49478", "#c8ba9c", "#e6dcc2", "#f8f2e2")],
        "horn_tip": [hexc(c) for c in ("#100c0a", "#221c16", "#3a3026", "#5a4c3e")],
        "hoof": [hexc(c) for c in ("#0c0a0a", "#1a1614", "#2c2622", "#423a34")],
        "gold": [hexc(c) for c in ("#5a3c0a", "#8a6016", "#b88a26", "#e0b440", "#f8d870", "#fff0b0")],
        "bronze": [hexc(c) for c in ("#3a2210", "#5c3818", "#80522a", "#a8703c", "#cc9454", "#ecc282")],
        "leather": [hexc(c) for c in ("#1a0e08", "#2a180e", "#3e2416", "#543220", "#6c442c")],
        "cloth": [hexc(c) for c in ("#260806", "#3a0e0a", "#521612", "#6c201a", "#862c22", "#9e3a2c")],
        "eye": [hexc(c) for c in ("#5a0a00", "#a81a06", "#e83a12", "#ff7a3a", "#ffc08a")],
        "wood": [hexc(c) for c in ("#20140a", "#33210f", "#4a3018", "#624024", "#7c5432")],
        "steel": [hexc(c) for c in ("#1e2126", "#30343c", "#464c56", "#626a76", "#8a929e", "#b8c0ca", "#e4eaf0")],
    },
}


def build() -> Model:
    m = Model("minotaur", 256, 256)
    m.tex_res = 2
    # Becken mit Ledergurt und Lendenschurz
    m.bone("hips", pivot=(0, -2.0, 1.0))
    m.cube("hips", (-5.5, -3.0, -3.5), (11, 6, 7), "fur")
    m.cube("hips", (-5.9, -3.4, -3.9), (11.8, 2.2, 7.8), "belt")
    m.cube("hips", (-1.6, -3.7, -4.2), (3.2, 2.8, 0.5), "gold", tag="buckle")
    m.cube("hips", (-3.5, -1.2, -4.1), (7, 8, 0.6), "cloth", tag="front")       # Schurz vorn
    m.cube("hips", (-4.0, -1.2, 3.6), (8, 7, 0.6), "cloth", tag="back")         # Schurz hinten
    # Rumpf: mächtig, vorgebeugt; der Buckel über Nacken und Schultern
    m.bone("body", "hips", pivot=(0, -2.5, 0), rotation=(11, 0, 0))
    m.cube("body", (-8.0, -15.0, -4.5), (16, 15, 9), "chest")
    m.cube("body", (-6.5, -5.5, -5.2), (13, 5.5, 1.0), "chest", tag="belly")
    m.cube("body", (-7.0, -19.0, -2.5), (14, 5.5, 8.5), "hump")
    m.cube("body", (-5.0, -20.5, -0.5), (10, 2.5, 6.0), "hump")
    # Kopf: Schädel, breites Maul mit Nüstern und Ring, Stirnlocke, Ohren, Hörner
    m.cube("body", (-4.0, -18.5, -6.0), (8, 6.0, 5.0), "hump", tag="neck")     # der Stiernacken
    m.bone("head", "body", pivot=(0, -15.5, -4.5), rotation=(-9, 0, 0))
    m.cube("head", (-4.5, -8.0, -7.5), (9, 8.5, 8), "head")
    m.cube("head", (-3.6, -4.6, -12.5), (7.2, 5.4, 5.4), "muzzle")
    m.cube("head", (-2.6, -3.9, -12.8), (1.6, 1.4, 0.4), "nostril")
    m.cube("head", (1.0, -3.9, -12.8), (1.6, 1.4, 0.4), "nostril")
    m.cube("head", (-1.6, -2.6, -13.1), (3.2, 3.0, 0.5), "gold", tag="ring")
    m.cube("head", (-4.6, -6.4, -7.7), (2.0, 1.2, 0.4), "eye")
    m.cube("head", (2.6, -6.4, -7.7), (2.0, 1.2, 0.4), "eye")
    m.cube("head", (-4.6, -7.8, -7.9), (9.2, 1.3, 1.4), "head", tag="brow")    # Stirnwulst
    m.cube("head", (-2.5, -9.6, -6.8), (5.0, 2.4, 3.6), "hump", tag="lock")   # Stirnlocke
    m.cube("head", (-3.0, 0.2, -7.5), (6.0, 2.2, 6.5), "hump", tag="beard")   # zottiger Hals unter dem Kinn
    for side, sx in (("left", 1), ("right", -1)):
        ear = f"{side}_ear"
        m.bone(ear, "head", pivot=(4.4 * sx, -5.6, -3.2), rotation=(0, -10 * sx, 28 * sx))
        m.cube(ear, (0 if sx > 0 else -3.6, -0.9, -0.6), (3.6, 1.8, 1.2), "ear")
        # die Hörner: kräftig zur Seite, dann nach vorn und oben geschwungen, die Spitzen dunkel
        horn = f"{side}_horn"
        m.bone(horn, "head", pivot=(4.0 * sx, -7.4, -4.4), rotation=(0, 0, -10 * sx))
        m.cube(horn, (0 if sx > 0 else -5.6, -1.5, -1.5), (5.6, 3.0, 3.0), "horn")
        mid = f"{side}_horn_mid"
        m.bone(mid, horn, pivot=(5.2 * sx, 0, 0), rotation=(0, 32 * sx, -36 * sx))
        m.cube(mid, (0 if sx > 0 else -4.8, -1.2, -1.2), (4.8, 2.4, 2.4), "horn")
        tip = f"{side}_horn_tip"
        m.bone(tip, mid, pivot=(4.5 * sx, 0, 0), rotation=(0, 24 * sx, -32 * sx))
        m.cube(tip, (0 if sx > 0 else -3.8, -0.8, -0.8), (3.8, 1.6, 1.6), "horn", tag="tip")
    # Arme wie Baumstämme: Schulter im Fell, Armschienen aus Bronze, große Fäuste; links eine Schulterplatte
    for side, sx in (("left", 1), ("right", -1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(9.6 * sx, -13.0, 0), rotation=(-14, 0, -6 * sx))
        m.cube(arm, (-2.9, -2.0, -2.9), (5.8, 12.0, 5.8), "fur")
        m.cube(arm, (-3.4, -2.6, -3.3), (6.8, 4.4, 6.6), "hump")              # zottige Schulter
        if sx > 0:
            m.cube(arm, (-3.6, -3.4, -3.6), (7.2, 3.0, 7.2), "bronze", tag="pauldron")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 9.6, 0), rotation=(-22, 0, 0))
        m.cube(fore, (-2.5, 0, -2.5), (5.0, 10.5, 5.0), "fur")
        m.cube(fore, (-2.85, 3.0, -2.85), (5.7, 4.6, 5.7), "bronze", tag="bracer")
        m.cube(fore, (-2.7, 9.6, -2.9), (5.4, 4.6, 5.8), "fist")
    # die Labrys in der Rechten: langer Schaft mit Lederwicklung, oben die Doppelaxt mit zwei stählernen Halbmonden
    # (in Ruhe aufrecht vor der rechten Schulter, ein wenig nach außen geneigt)
    m.bone("labrys", "right_forearm", pivot=(0, 12.0, -0.4), rotation=(37, 0, -20))
    m.cube("labrys", (-0.85, -18.0, -0.85), (1.7, 26.0, 1.7), "wood")
    m.cube("labrys", (-1.05, -3.0, -1.05), (2.1, 6.0, 2.1), "leather", tag="grip")
    m.cube("labrys", (-1.5, -22.0, -1.5), (3.0, 6.0, 3.0), "bronze", tag="collar")
    m.cube("labrys", (-0.6, -24.6, -0.6), (1.2, 2.6, 1.2), "steel", tag="spike")
    for sx in (1, -1):
        # jeder Halbmond: ein Blatt, das sich zur Schneide hin weitet (drei Stufen), die Schneide hell
        m.cube("labrys", (1.5 if sx > 0 else -5.0, -21.5, -0.45), (3.5, 5.0, 0.9), "steel", tag="blade")
        m.cube("labrys", (5.0 if sx > 0 else -7.6, -23.5, -0.4), (2.6, 9.0, 0.8), "steel", tag="blade")
        m.cube("labrys", (7.6 if sx > 0 else -9.2, -25.2, -0.35), (1.6, 12.4, 0.7), "steel", tag="edge")
    # Hinterläufe wie ein Stier: kräftiger Schenkel, das Sprunggelenk zurück, auf den Hufen
    for side, sx in (("left", 1), ("right", -1)):
        thigh = f"{side}_leg"
        m.bone(thigh, "hips", pivot=(3.6 * sx, 0.5, 0.5), rotation=(-22, 0, 0))
        m.cube(thigh, (-3.1, -1.0, -3.2), (6.2, 11.0, 6.4), "fur")
        shin = f"{side}_shin"
        m.bone(shin, thigh, pivot=(0, 9.4, 0.4), rotation=(46, 0, 0))
        m.cube(shin, (-2.2, 0, -2.3), (4.4, 9.0, 4.6), "fur")
        foot = f"{side}_foot"
        m.bone(foot, shin, pivot=(0, 8.6, 0), rotation=(-24, 0, 0))
        m.cube(foot, (-1.8, 0, -1.9), (3.6, 5.6, 3.8), "fur")
        m.cube(foot, (-2.4, 4.8, -3.4), (4.8, 2.6, 5.2), "hoof")
    # der Schwanz mit dunkler Quaste
    m.bone("tail", "hips", pivot=(0, -2.0, 3.6), rotation=(24, 0, 0))
    m.cube("tail", (-0.7, 0, -0.7), (1.4, 9.0, 1.4), "fur")
    m.bone("tail_tip", "tail", pivot=(0, 8.6, 0), rotation=(-10, 0, 0))
    m.cube("tail_tip", (-1.3, 0, -1.3), (2.6, 3.8, 2.6), "hump", tag="tuft")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

_LIT = {"top": 0.12, "front": 0.04, "west": 0.0, "east": -0.04, "back": -0.06, "bottom": -0.18}


def _strands(ctx: Ctx, scale: float = 1.0) -> float:
    """Fell: große, weiche Helligkeitsflächen, darin längs gestreckte Strähnen und kleine Büschel."""
    x, y, z = ctx.world
    macro = (noise3(x * 0.15, y * 0.15, z * 0.15, 140) - 0.5) * 0.22
    strand = (noise3(x * 0.8 * scale, y * 0.17 * scale, z * 0.8 * scale, 141) - 0.5) * 0.16
    tuft = (hash01(ctx.u // 2, ctx.v // 2, 143) - 0.5) * 0.06
    return macro + strand + tuft


def _fur(ctx: Ctx):
    v = 0.5 + _LIT[ctx.face] - rel_y(ctx) * 0.08 + _strands(ctx)
    name = ctx.cube.bone.name
    if "leg" in name or "shin" in name or "foot" in name:
        v -= 0.06 * rel_y(ctx)                                         # zu den Hufen hin dunkler
    if ctx.face not in ("top", "bottom") and ctx.t >= ctx.h - 2 and hash01(ctx.u, 0, 147) > 0.6:
        v -= 0.12                                                      # zottige Unterkante
    return pick(ctx.pal["fur"], v)


def _chest(ctx: Ctx):
    """Die Brust: vorn zwei Wölbungen (heller, die Rinne dazwischen dunkel), darunter der Bauch."""
    if ctx.face == "front":
        rs = (ctx.s + 0.5) / max(ctx.w, 1) - 0.5
        rt = (ctx.t + 0.5) / max(ctx.h, 1)
        v = 0.55 + _strands(ctx) * 0.8
        if ctx.cube.tag == "belly":
            return pick(ctx.pal["fur"], 0.46 + _strands(ctx) * 0.7 - (0.08 if abs(rs) < 0.04 else 0.0))
        if rt < 0.45 and abs(rs) < 0.05:
            v -= 0.16                                                  # die Rinne zwischen den Brustmuskeln
        elif rt < 0.45:
            v += 0.06 * (1.0 - abs(abs(rs) - 0.25) * 4)                 # die Wölbungen
        if 0.45 <= rt < 0.5:
            v -= 0.1                                                   # Unterkante der Brust
        return pick(ctx.pal["fur"], v)
    return _fur(ctx)


def _hump(ctx: Ctx):
    # zottiges, fast schwarzes Fell: lange Strähnen, die Kante ausgefranst
    v = 0.4 + _LIT[ctx.face] + _strands(ctx, 1.4) * 1.3 + (1.0 - rel_y(ctx)) * 0.08
    if ctx.face not in ("top", "bottom") and ctx.t >= ctx.h - 1 and hash01(ctx.u, 0, 149) > 0.45:
        return (0, 0, 0, 0)
    return pick(ctx.pal["hump"], v)


def _head(ctx: Ctx):
    if ctx.cube.tag == "brow" and ctx.face == "bottom":
        return pick(ctx.pal["fur"], 0.15)
    v = 0.52 + _LIT[ctx.face] + _strands(ctx) * 0.8
    return pick(ctx.pal["fur"], v)


def _muzzle(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    if ctx.face == "front":
        if rel_y(ctx) > 0.82:
            return pick(ctx.pal["nose"], 0.3)                          # das Maul
        return pick(ctx.pal["muzzle"], 0.7 + (noise3(ctx.u * 0.5, ctx.v * 0.5, 0, 151) - 0.5) * 0.14)
    if ctx.face in ("west", "east") and rel_y(ctx) > 0.8:
        return pick(ctx.pal["nose"], 0.3)                              # Maulspalte an den Seiten
    if ctx.face == "top":
        return pick(ctx.pal["fur"], 0.56 + _strands(ctx) * 0.5 + (0.06 if abs(rs - 0.5) < 0.2 else 0.0))
    if ctx.face == "bottom":
        return pick(ctx.pal["muzzle"], 0.3)
    return mix(pick(ctx.pal["fur"], 0.5 + _strands(ctx)), pick(ctx.pal["muzzle"], 0.45), 0.35 + rel_y(ctx) * 0.3)


def _nostril(ctx: Ctx):
    return pick(ctx.pal["nose"], 0.15)


def _eye(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    col = pick(ctx.pal["eye"], 0.85 if 0.25 < rs < 0.75 else 0.5)
    ctx.glow = col
    return col


def _ear(ctx: Ctx):
    if ctx.face in ("front", "bottom") and 0.2 < (ctx.s + 0.5) / max(ctx.w, 1) < 0.8:
        return pick(ctx.pal["muzzle"], 0.4)                            # Innenseite
    return _fur(ctx)


def _horn(ctx: Ctx):
    # hell, mit Rillen quer zum Horn; die Spitze dunkel
    x, y, z = ctx.world
    if ctx.cube.tag == "tip":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        far = rs if ctx.cube.bone.name.startswith("left") else 1.0 - rs
        if ctx.face in ("top", "bottom", "front", "back"):
            if far > 0.45:
                return pick(ctx.pal["horn_tip"], 0.6 - far * 0.4)
        elif ctx.face in ("west", "east"):
            return pick(ctx.pal["horn_tip"], 0.3)
    ring = 0.06 if int((x + y + z) * 1.4) % 3 == 0 else 0.0
    return pick(ctx.pal["horn"], 0.6 + _LIT[ctx.face] - ring + (hash01(ctx.u, ctx.v, 153) - 0.5) * 0.08)


def _hoof(ctx: Ctx):
    if ctx.face == "front" and abs((ctx.s + 0.5) / max(ctx.w, 1) - 0.5) < 0.1:
        return pick(ctx.pal["hoof"], 0.0)                              # gespaltener Huf
    return pick(ctx.pal["hoof"], 0.55 + _LIT[ctx.face] - rel_y(ctx) * 0.2)


def _metal(name: str):
    def paint(ctx: Ctx):
        v = 0.55 + _LIT[ctx.face] * 1.5 + (hash01(ctx.u, ctx.v, 155) - 0.5) * 0.1
        if ctx.face not in ("top", "bottom") and (ctx.t == 0 or ctx.t == ctx.h - 1):
            v += 0.12                                                  # helle Kante
        if ctx.cube.tag == "ring":
            # der Nasenring: ein goldener Rahmen, innen durchsichtig
            if 0 < ctx.s < ctx.w - 1 and 0 < ctx.t < ctx.h - 1 and ctx.face in ("front", "back"):
                return (0, 0, 0, 0)
        if ctx.cube.tag == "pauldron" and ctx.face in ("top", "west", "east") and hash01(ctx.u, ctx.v, 157) > 0.93:
            return pick(ctx.pal[name], 0.95)                           # Nieten
        return pick(ctx.pal[name], v)
    return paint


def _fist(ctx: Ctx):
    if ctx.face == "bottom" or (ctx.face == "front" and rel_y(ctx) > 0.55):
        if ctx.face == "front" and ctx.s % 3 == 2:
            return pick(ctx.pal["fur"], 0.15)                          # Finger
    return pick(ctx.pal["fur"], 0.42 + _LIT[ctx.face] + _strands(ctx) * 0.6)


def _belt(ctx: Ctx):
    v = 0.5 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 159) - 0.5) * 0.1
    if ctx.face not in ("top", "bottom") and (ctx.t == 0 or ctx.t == ctx.h - 1):
        v -= 0.16
    return pick(ctx.pal["leather"], v)


def _cloth(ctx: Ctx):
    """Der Lendenschurz: altes Rot, ausgeblichen, der Saum zerrissen, eine dunkle Borte oben."""
    x, y, z = ctx.world
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["cloth"], 0.3)
    if ctx.t >= ctx.h - 2 and hash01(ctx.u, 0, 161) > (0.45 if ctx.t == ctx.h - 1 else 0.75):
        return (0, 0, 0, 0)                                            # zerrissener Saum
    if ctx.t <= 1:
        return pick(ctx.pal["cloth"], 0.15)                            # Borte
    v = 0.5 + (noise3(x * 0.3, y * 0.12, z * 0.3, 163) - 0.5) * 0.3 - rel_y(ctx) * 0.1
    if int(x * 2) % 4 == 0:
        v -= 0.06                                                      # Falten
    return pick(ctx.pal["cloth"], v)


def _wood(ctx: Ctx):
    x, y, z = ctx.world
    v = 0.48 + _LIT[ctx.face] + (noise3(x, y * 0.25, z, 165) - 0.5) * 0.2
    return pick(ctx.pal["wood"], v)


def _leather(ctx: Ctx):
    # die Wicklung am Griff: schräge Bänder
    if (ctx.t + ctx.s) % 3 == 0:
        return pick(ctx.pal["leather"], 0.2)
    return pick(ctx.pal["leather"], 0.55 + _LIT[ctx.face])


def _steel(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    v = 0.5 + _LIT[ctx.face] * 1.4 + (noise3(ctx.u * 0.4, ctx.v * 0.4, 0, 167) - 0.5) * 0.14
    if ctx.cube.tag == "edge":
        v += 0.22                                                      # die geschliffene Schneide
        if ctx.face in ("west", "east"):
            v += 0.1
    elif ctx.cube.tag == "blade" and ctx.face in ("front", "back"):
        v += (rs - 0.5) * 0.2
        if ctx.t == 0 or ctx.t == ctx.h - 1:
            v -= 0.12
    elif ctx.cube.tag == "spike":
        v += 0.1
    return pick(ctx.pal["steel"], v)


def materials(variant: str) -> dict:
    return {"fur": _fur, "chest": _chest, "hump": _hump, "head": _head, "muzzle": _muzzle, "nostril": _nostril, "eye": _eye, "ear": _ear,
            "horn": _horn, "hoof": _hoof, "gold": _metal("gold"), "bronze": _metal("bronze"), "fist": _fist, "belt": _belt, "cloth": _cloth,
            "wood": _wood, "leather": _leather, "steel": _steel}
