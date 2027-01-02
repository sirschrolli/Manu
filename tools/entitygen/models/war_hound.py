"""
Kriegshund (2.0): ein schwerer Molosser im Harnisch, der mit den Heeren der Reiche zieht und ihre Burgen bewacht. Breite Brust, starker
Nacken, kurze tiefe Schnauze, gestutzte Ohren; darüber eine gesteppte Decke in den Farben des Reichs, eiserne Schuppen über Rücken und
Schultern, ein Brustblech, ein Stachelhalsband und eine Hirnhaube mit Nasenspange.

Die Decke ("cloth") und ihre Borte ("trim") stehen grau in zwei eigenen Bildern (decke, borte); das Spiel färbt sie mit den Farben des
Reichs. In der Haut selbst sind diese Flächen dunkles Futter.

Gestalten: gestromt, schwarz, falb (mit schwarzer Maske), grau.

Knochen (für WarHoundModel in Java): body (mit neck → head → jaw, ear_l, ear_r, helm; collar; loin → tail → tail_tip), die Beine
<seite>_front_leg → <seite>_front_shin → <seite>_front_paw, <seite>_hind_leg → <seite>_hind_shin → <seite>_hind_foot.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

_GEAR = {
    "steel": ramp("#1c2026", "#dfe6ee", steps=9),
    "brass": ramp("#4a2c08", "#ffdf86", steps=7, hue_shift=0.02),
    "leather": ramp("#1c0e06", "#9a5e34", steps=7),
    "lining": ramp("#121214", "#4a4648", steps=5),
    "tooth": ramp("#8a7a58", "#fffbe8", steps=4),
    "mouth": ramp("#2a0a0e", "#c05a62", steps=5),
    "eye": ramp("#1a0c04", "#e0962e", steps=5),
    "paw": ramp("#100c0c", "#4a403c", steps=5),
    "nose": ramp("#060606", "#3a3638", steps=5),
    "grey": ramp("#3a3a3a", "#ffffff", steps=9, hue_shift=0.0),
}


def _look(fur, mark, stripes: bool, mask: bool) -> dict:
    pal = dict(_GEAR)
    pal["fur"] = ramp(*fur, steps=9)
    pal["mark"] = ramp(*mark, steps=7)
    pal["_stripes"] = stripes
    pal["_mask"] = mask
    return pal


PALETTES = {
    "gestromt": _look(("#2e1608", "#c98a4c"), ("#0e0806", "#4a2c1c"), True, True),
    "schwarz": _look(("#08080a", "#565058"), ("#4a200c", "#c47a3e"), False, False),
    "falb": _look(("#5c3414", "#eec08a"), ("#0e0a0a", "#443632"), False, True),
    "grau": _look(("#20242a", "#98a2ac"), ("#0c0e12", "#4a525c"), True, False),
}

_LIT = {"top": 0.14, "front": 0.04, "west": 0.0, "east": -0.05, "back": -0.07, "bottom": -0.22}


def _spike(m: Model, parent: str, name: str, pivot, rotation, size: float = 1.0) -> None:
    """Ein eiserner Stachel: drei Stufen, jede schmaler; er zeigt nach oben (−y) und wird gedreht."""
    m.bone(name, parent, pivot=pivot, rotation=rotation)
    s = size
    m.cube(name, (-0.55 * s, -0.7 * s, -0.55 * s), (1.1 * s, 0.8 * s, 1.1 * s), "spike", tag="foot")
    m.cube(name, (-0.36 * s, -1.4 * s, -0.36 * s), (0.72 * s, 0.8 * s, 0.72 * s), "spike", tag="mid")
    m.cube(name, (-0.18 * s, -2.0 * s, -0.18 * s), (0.36 * s, 0.7 * s, 0.36 * s), "spike", tag="tip")


def build() -> Model:
    m = Model("war_hound", 256, 128)
    m.tex_res = 2

    # der Leib: vorn breit und tief, die Kanten durch schmalere Lagen gerundet
    m.bone("body", pivot=(0, 12.4, 0))
    m.cube("body", (-3.9, -3.7, -8.0), (7.8, 7.6, 8.4), "coat", tag="barrel")
    m.cube("body", (-3.1, -4.4, -7.6), (6.2, 0.9, 7.8), "coat", tag="withers")
    m.cube("body", (-3.1, 3.7, -7.6), (6.2, 1.2, 7.2), "coat", tag="brisket")
    m.cube("body", (-3.0, -2.4, -8.7), (6.0, 6.0, 0.9), "coat", tag="breast")
    # die Lende mit Kruppe: ein eigenes Glied, damit sie sich im Galopp beugt
    m.bone("loin", "body", pivot=(0, -0.5, 0))
    m.cube("loin", (-3.3, -3.1, -0.4), (6.6, 6.0, 5.4), "coat", tag="waist")
    m.cube("loin", (-3.6, -3.4, 4.0), (7.2, 5.9, 4.6), "coat", tag="hips")
    m.cube("loin", (-2.8, -3.9, 0.4), (5.6, 0.8, 7.8), "coat", tag="croup")

    # der Nacken
    m.bone("neck", "body", pivot=(0, -1.9, -7.0), rotation=(-30, 0, 0))
    m.cube("neck", (-2.9, -2.8, -4.8), (5.8, 5.8, 5.8), "coat", tag="neck")
    m.cube("neck", (-2.3, -3.4, -4.4), (4.6, 0.8, 5.2), "coat", tag="scruff")
    m.cube("neck", (-2.1, 2.8, -4.2), (4.2, 1.1, 4.6), "coat", tag="dewlap")

    # der Kopf: breiter Schädel, dicke Backen, kurze tiefe Schnauze
    m.bone("head", "neck", pivot=(0, -0.5, -4.4), rotation=(33, 0, 0))
    m.cube("head", (-2.9, -3.0, -3.8), (5.8, 4.6, 4.4), "skull", tag="skull")
    m.cube("head", (-2.3, -3.5, -3.2), (4.6, 0.7, 3.4), "skull", tag="crown")
    m.cube("head", (-3.3, -0.5, -3.4), (6.6, 2.7, 3.0), "skull", tag="cheek")
    m.cube("head", (-2.6, -1.9, -4.2), (5.2, 0.7, 0.6), "skull", tag="brow")
    for sx in (1, -1):
        m.cube("head", (1.3 if sx > 0 else -2.6, -1.35, -4.3), (1.3, 1.15, 0.7), "eye")
    m.cube("head", (-1.95, -0.7, -7.3), (3.9, 2.7, 3.8), "muzzle", tag="muzzle")
    m.cube("head", (-1.45, -1.15, -7.0), (2.9, 0.6, 3.2), "muzzle", tag="bridge")
    m.cube("head", (-1.15, -1.3, -7.75), (2.3, 1.3, 0.8), "nose")
    for sx in (1, -1):
        m.cube("head", (1.5 if sx > 0 else -2.4, 0.5, -7.1), (0.9, 2.2, 3.6), "flew", tag="flew")
        m.cube("head", (1.0 if sx > 0 else -1.5, 1.9, -7.0), (0.5, 1.1, 0.5), "tooth", tag="fang")
    m.bone("jaw", "head", pivot=(0, 2.0, -3.6))
    m.cube("jaw", (-1.6, 0.0, -3.4), (3.2, 1.0, 3.8), "jaw")
    m.cube("jaw", (-1.2, 0.9, -2.9), (2.4, 0.5, 2.6), "jaw", tag="chin")
    for sx in (1, -1):
        m.cube("jaw", (0.75 if sx > 0 else -1.2, -0.8, -3.3), (0.45, 0.9, 0.45), "tooth", tag="fang")
    # die gestutzten Ohren: drei Stufen, spitz
    for side, sx in (("l", 1), ("r", -1)):
        ear = f"ear_{side}"
        m.bone(ear, "head", pivot=(2.1 * sx, -2.9, -0.9), rotation=(-12, 0, 16 * sx))
        m.cube(ear, (-1.0, -1.3, -0.45), (2.0, 1.6, 0.9), "ear", tag="ear")
        m.cube(ear, (-0.7, -2.5, -0.4), (1.4, 1.3, 0.8), "ear", tag="ear_mid")
        m.cube(ear, (-0.35, -3.4, -0.3), (0.7, 1.0, 0.6), "ear", tag="ear_tip")

    # die Rute
    m.bone("tail", "loin", pivot=(0, -2.6, 8.2), rotation=(-38, 0, 0))
    m.cube("tail", (-1.0, -1.0, -0.4), (2.0, 2.0, 4.6), "coat", tag="tail")
    m.bone("tail_tip", "tail", pivot=(0, 0, 4.0), rotation=(18, 0, 0))
    m.cube("tail_tip", (-0.7, -0.7, -0.2), (1.4, 1.4, 3.6), "coat", tag="tail_tip")
    m.cube("tail_tip", (-0.42, -0.42, 3.2), (0.84, 0.84, 1.8), "coat", tag="tail_end")

    # die Beine: Oberarm und Unterarm, Schenkel, Unterschenkel und Mittelfuß; große Pfoten mit Zehen
    for side, sx in (("left", 1), ("right", -1)):
        leg = f"{side}_front_leg"
        m.bone(leg, pivot=(2.7 * sx, 13.6, -5.4))
        m.cube(leg, (-1.55, -1.9, -1.8), (3.1, 6.6, 3.6), "leg", tag="upper")
        shin = f"{side}_front_shin"
        m.bone(shin, leg, pivot=(0, 4.3, 0.2))
        m.cube(shin, (-1.2, -0.4, -1.25), (2.4, 4.6, 2.5), "leg", tag="lower")
        paw = f"{side}_front_paw"
        m.bone(paw, shin, pivot=(0, 4.2, 0))
        m.cube(paw, (-1.55, 0.0, -2.1), (3.1, 1.9, 3.5), "paw")
        for k in range(3):
            m.cube(paw, (-1.4 + k * 1.0, 1.0, -2.75), (0.8, 0.9, 0.8), "claw")
        hind = f"{side}_hind_leg"
        m.bone(hind, pivot=(2.5 * sx, 13.2, 5.8))
        m.cube(hind, (-1.8, -2.2, -2.3), (3.6, 6.6, 4.7), "coat", tag="thigh")
        hock = f"{side}_hind_shin"
        m.bone(hock, hind, pivot=(0, 4.0, 1.0))
        m.cube(hock, (-1.25, -0.8, -1.2), (2.5, 3.6, 2.7), "leg", tag="lower")
        foot = f"{side}_hind_foot"
        m.bone(foot, hock, pivot=(0, 2.6, 0.5))
        m.cube(foot, (-1.05, -0.3, -0.95), (2.1, 3.0, 2.0), "leg", tag="meta")
        m.cube(foot, (-1.55, 2.4, -2.4), (3.1, 1.8, 3.5), "paw")
        for k in range(3):
            m.cube(foot, (-1.4 + k * 1.0, 3.3, -3.05), (0.8, 0.9, 0.8), "claw")

    # ---- der Harnisch
    # die gesteppte Decke in den Farben des Reichs, mit Borte
    m.cube("body", (-4.3, -4.1, -7.0), (8.6, 6.3, 7.3), "cloth", tag="coat_front", faces=("west", "east", "top", "front", "back"))
    m.cube("body", (-4.45, 1.7, -7.1), (8.9, 0.8, 7.4), "trim", tag="hem", faces=("west", "east", "bottom", "front", "back", "top"))
    m.cube("loin", (-3.95, -3.75, -0.3), (7.9, 5.4, 8.0), "cloth", tag="coat_back", faces=("west", "east", "top", "front", "back"))
    m.cube("loin", (-4.1, 1.2, -0.35), (8.2, 0.8, 8.15), "trim", tag="hem", faces=("west", "east", "bottom", "front", "back", "top"))
    # die Rückenschienen: überlappen wie Dachziegel
    for k in range(3):
        z = -6.6 + k * 2.4
        m.cube("body", (-2.7 + 0.1 * k, -5.0 + 0.12 * k, z), (5.4 - 0.2 * k, 1.1, 2.8), "steel", tag="lame")
        m.cube("body", (-0.45, -5.35 + 0.12 * k, z + 0.3), (0.9, 0.5, 2.1), "brass", tag="keel")
    for k in range(3):
        z = 0.7 + k * 2.4
        m.cube("loin", (-2.4 + 0.1 * k, -4.4 + 0.1 * k, z), (4.8 - 0.2 * k, 1.0, 2.7), "steel", tag="lame")
        m.cube("loin", (-0.4, -4.75 + 0.1 * k, z + 0.3), (0.8, 0.5, 2.0), "brass", tag="keel")
    for sx in (1, -1):
        # die Schulterstücke: drei Lagen
        x = 4.15 if sx > 0 else -4.85
        m.cube("body", (x, -3.7, -6.9), (0.7, 2.7, 5.0), "steel", tag="pauldron")
        m.cube("body", (x + 0.12 * sx, -1.4, -6.7), (0.7, 1.9, 4.4), "steel", tag="pauldron")
        m.cube("body", (x, 0.1, -6.4), (0.7, 1.3, 3.6), "steel", tag="pauldron")
        # Gurt und Schnalle hinter der Schulter
        m.cube("body", ((4.2 if sx > 0 else -4.6), -3.9, -1.7), (0.4, 7.4, 1.2), "leather", tag="strap")
        m.cube("body", ((4.45 if sx > 0 else -4.85), 0.5, -1.95), (0.4, 1.5, 1.7), "brass", tag="buckle")
    m.cube("body", (-4.2, 3.9, -1.7), (8.4, 1.3, 1.2), "leather", tag="girth")
    # das Brustblech
    m.cube("body", (-2.8, -1.7, -9.5), (5.6, 4.7, 0.9), "steel", tag="breastplate")
    m.cube("body", (-1.6, 2.6, -9.3), (3.2, 1.3, 0.8), "steel", tag="breastplate")
    m.cube("body", (-0.8, -0.3, -9.85), (1.6, 1.6, 0.5), "brass", tag="boss")

    # das Stachelhalsband
    m.bone("collar", "neck", pivot=(0, 0.1, -2.0))
    m.cube("collar", (-3.35, -3.55, -1.0), (6.7, 7.2, 2.0), "leather", tag="collar", faces=("top", "bottom", "west", "east", "front", "back"))
    for sx in (1, -1):
        _spike(m, "collar", f"spike_a_{'l' if sx > 0 else 'r'}", (3.3 * sx, -1.6, 0), (0, 0, 78 * sx), 1.05)
        _spike(m, "collar", f"spike_b_{'l' if sx > 0 else 'r'}", (3.3 * sx, 1.5, 0), (0, 0, 104 * sx), 1.05)
        _spike(m, "collar", f"spike_c_{'l' if sx > 0 else 'r'}", (1.9 * sx, -3.5, 0), (0, 0, 24 * sx), 1.05)
    _spike(m, "collar", "spike_d", (0, -3.5, 0), (0, 0, 0), 1.15)
    m.cube("collar", (-0.7, 3.3, -1.3), (1.4, 1.5, 0.5), "brass", tag="tag")

    # die Hirnhaube mit Stirnkamm, Augenrand, Nasenspange und Backenriemen
    m.bone("helm", "head", pivot=(0, 0, 0))
    m.cube("helm", (-3.15, -3.75, -4.0), (6.3, 1.9, 4.2), "steel", tag="cap")
    m.cube("helm", (-2.5, -4.25, -3.6), (5.0, 0.7, 3.4), "steel", tag="cap_top")
    m.cube("helm", (-3.25, -2.35, -4.35), (6.5, 0.65, 1.0), "steel", tag="rim")
    m.cube("helm", (-0.45, -4.75, -4.1), (0.9, 0.8, 4.2), "brass", tag="keel")
    m.cube("helm", (-0.95, -1.75, -6.6), (1.9, 0.6, 2.6), "steel", tag="nasal")
    for sx in (1, -1):
        m.cube("helm", ((3.05 if sx > 0 else -3.45), -2.0, -2.3), (0.4, 4.0, 1.1), "leather", tag="strap")
        m.cube("helm", ((3.2 if sx > 0 else -3.6), -2.5, -2.45), (0.4, 1.2, 1.4), "brass", tag="stud")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _grain(ctx: Ctx, amount: float = 0.05) -> float:
    return (hash01(ctx.u, ctx.v, 701) - 0.5) * amount


def _fur(ctx: Ctx, base: float = 0.52) -> float:
    """Kurzes, glattes Fell über Muskeln: weiche Helligkeitsflächen, feine Striche nach hinten."""
    x, y, z = ctx.world
    n = noise3(x * 0.3, y * 0.3, z * 0.22, 702)
    v = base + _LIT[ctx.face] + (n - 0.5) * 0.26 + _grain(ctx, 0.06)
    if ctx.face in ("west", "east", "top") and hash01(ctx.t, ctx.s // 3, 703) > 0.84:
        v -= 0.07
    if ctx.face in ("west", "east", "front", "back"):
        v -= rel_y(ctx) * 0.12
    return v


def _stripe(ctx: Ctx) -> float:
    """Stromung: dunkle, unruhige Bänder quer über den Leib."""
    x, y, z = ctx.world
    w = math.sin(z * 1.15 + math.sin(y * 0.55 + 1.3) * 1.2 + noise3(x * 0.3, y * 0.3, z * 0.3, 704) * 3.0)
    return max(0.0, min(1.0, (w - 0.25) * 2.2))


def _coat(ctx: Ctx):
    v = _fur(ctx)
    col = pick(ctx.pal["fur"], v)
    if ctx.pal["_stripes"]:
        col = mix(col, pick(ctx.pal["mark"], v), _stripe(ctx) * 0.85)
    elif not ctx.pal["_mask"] and ctx.cube.tag in ("breast", "brisket", "dewlap"):
        col = mix(col, pick(ctx.pal["mark"], v + 0.1), 0.75)                # der schwarze trägt lohfarbene Abzeichen
    return col


def _skull(ctx: Ctx):
    v = _fur(ctx, 0.54)
    tag = ctx.cube.tag
    if tag == "brow":
        v -= 0.12
    if tag in ("skull", "cheek") and ctx.face in ("front", "west", "east") and ctx.t % 3 == 0 and hash01(ctx.s // 3, ctx.t, 705) > 0.35:
        v -= 0.09
    col = pick(ctx.pal["fur"], v)
    if ctx.pal["_mask"]:
        x, y, z = ctx.world
        col = mix(col, pick(ctx.pal["mark"], v), max(0.0, min(0.9, (-z - 13.0) / 3.0)))
    elif not ctx.pal["_stripes"] and tag == "brow":
        col = pick(ctx.pal["mark"], 0.7)                                    # die lohfarbenen Brauen des schwarzen
    return col


def _muzzle(ctx: Ctx):
    v = _fur(ctx, 0.5)
    if ctx.face in ("west", "east") and ctx.t % 3 == 1:
        v -= 0.08
    if ctx.pal["_mask"] or ctx.pal["_stripes"]:
        return pick(ctx.pal["mark"], v - 0.02)
    return pick(ctx.pal["mark"], v + 0.08)


def _flew(ctx: Ctx):
    if ctx.t == ctx.h - 1 and ctx.face in ("west", "east", "front"):
        return pick(ctx.pal["mouth"], 0.3)
    return _muzzle(ctx)


def _jaw(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["mouth"], 0.5 + _grain(ctx, 0.1))
    return pick(ctx.pal["mark"] if ctx.pal["_mask"] or ctx.pal["_stripes"] else ctx.pal["fur"], _fur(ctx, 0.46))


def _tooth(ctx: Ctx):
    return pick(ctx.pal["tooth"], 0.85 - rel_y(ctx) * 0.25 + _LIT[ctx.face] * 0.5)


def _nose(ctx: Ctx):
    if ctx.face == "front":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        rt = (ctx.t + 0.5) / max(ctx.h, 1)
        if rt > 0.45 and (rs < 0.3 or rs > 0.7):
            return pick(ctx.pal["nose"], 0.0)
        return pick(ctx.pal["nose"], 0.85 if rt < 0.4 and 0.2 < rs < 0.5 else 0.45)
    return pick(ctx.pal["nose"], 0.45 + _LIT[ctx.face] + _grain(ctx, 0.08))


def _ear(ctx: Ctx):
    v = _fur(ctx, 0.46)
    if ctx.face == "front" and 0 < ctx.s < ctx.w - 1 and ctx.cube.tag != "ear_tip":
        return mix(pick(ctx.pal["mouth"], 0.35), pick(ctx.pal["fur"], v), 0.35)
    return pick(ctx.pal["mark"] if ctx.pal["_mask"] else ctx.pal["fur"], v)


def _eye(ctx: Ctx):
    if ctx.face != "front":
        return pick(ctx.pal["mark"], 0.2)
    if ctx.t == 0:
        return pick(ctx.pal["mark"], 0.05)
    outer = ctx.s == 0 or ctx.s == ctx.w - 1
    return pick(ctx.pal["eye"], 0.3 if outer else 0.95)


def _leg(ctx: Ctx):
    v = _fur(ctx, 0.5)
    col = pick(ctx.pal["fur"], v)
    if ctx.pal["_stripes"]:
        col = mix(col, pick(ctx.pal["mark"], v), _stripe(ctx) * 0.7)
    if not ctx.pal["_stripes"] and not ctx.pal["_mask"] and ctx.cube.tag in ("lower", "meta"):
        col = mix(col, pick(ctx.pal["mark"], v + 0.05), 0.7)
    return col


def _paw(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["paw"], 0.2)
    v = _fur(ctx, 0.48)
    if ctx.face == "front" and ctx.s % 2 == 1:
        v -= 0.1
    base = ctx.pal["mark"] if not ctx.pal["_mask"] or ctx.pal["_stripes"] else ctx.pal["fur"]
    return pick(base, v)


def _claw(ctx: Ctx):
    return pick(ctx.pal["paw"], 0.6 + _LIT[ctx.face])


def _steel(ctx: Ctx):
    """Blech: gehämmert, oben ein Lichtstreif, unten ein dunkler Rand; vorn und hinten Niete aus Messing."""
    x, y, z = ctx.world
    v = 0.56 + _LIT[ctx.face] * 1.3 + (noise3(x * 0.7, y * 0.7, z * 0.7, 706) - 0.5) * 0.16 + _grain(ctx, 0.05)
    edge_s = ctx.s == 0 or ctx.s == ctx.w - 1
    edge_t = ctx.t == 0 or ctx.t == ctx.h - 1
    if ctx.w > 2 and ctx.h > 2:
        if ctx.t == 0:
            v += 0.2
        elif ctx.t == ctx.h - 1:
            v -= 0.22
        elif edge_s:
            v += 0.08 if ctx.s == 0 else -0.1
        if ctx.w >= 6 and ctx.h >= 4 and ctx.t == ctx.h - 2 and (ctx.s == 1 or ctx.s == ctx.w - 2):
            return pick(ctx.pal["brass"], 0.85)
    elif edge_t and ctx.h > 1:
        v += 0.12 if ctx.t == 0 else -0.12
    if hash01(ctx.u // 3, ctx.v // 2, 707) > 0.93:
        v -= 0.14                                                          # Scharten
    return pick(ctx.pal["steel"], v)


def _brass(ctx: Ctx):
    return pick(ctx.pal["brass"], 0.6 + _LIT[ctx.face] + (0.25 if ctx.s == 0 and ctx.t == 0 else 0.0) + _grain(ctx, 0.08))


def _spike_paint(ctx: Ctx):
    return pick(ctx.pal["steel"], {"foot": 0.45, "mid": 0.66, "tip": 0.95}[ctx.cube.tag] + _LIT[ctx.face])


def _leather(ctx: Ctx):
    v = 0.42 + _LIT[ctx.face] + _grain(ctx, 0.1)
    if ctx.w > 3 and ctx.h > 3 and (ctx.t in (0, ctx.h - 1) or ctx.s in (0, ctx.w - 1)):
        v -= 0.16
    elif ctx.w > 3 and ctx.h > 3 and (ctx.t in (1, ctx.h - 2) or ctx.s in (1, ctx.w - 2)) and (ctx.s + ctx.t) % 2 == 0:
        v += 0.24                                                          # die Naht
    return pick(ctx.pal["leather"], v)


def _lining(ctx: Ctx):
    return pick(ctx.pal["lining"], 0.45 + _LIT[ctx.face] + _grain(ctx, 0.08))


def materials(variant: str) -> dict:
    return {"coat": _coat, "skull": _skull, "muzzle": _muzzle, "nose": _nose, "flew": _flew, "jaw": _jaw, "tooth": _tooth, "ear": _ear, "eye": _eye, "leg": _leg,
            "paw": _paw, "claw": _claw, "steel": _steel, "brass": _brass, "spike": _spike_paint, "leather": _leather, "cloth": _lining, "trim": _lining}


# ---- die gefärbten Lagen (grau; das Spiel legt die Farben des Reichs darüber)

def _clear(ctx: Ctx):
    return (0, 0, 0, 0)


def _cloth(ctx: Ctx):
    """Gesteppte Decke: Rauten aus Nähten, dazwischen wölbt sich das Polster."""
    a = (ctx.s + ctx.t) % 6
    b = (ctx.s - ctx.t) % 6
    v = 0.62 + _LIT[ctx.face] * 1.1 + _grain(ctx, 0.08)
    if a == 0 or b == 0:
        v -= 0.2
    elif a in (2, 3) and b in (2, 3):
        v += 0.12
    if ctx.face in ("west", "east"):
        v -= rel_y(ctx) * 0.12
    return pick(ctx.pal["grey"], v)


def _trim(ctx: Ctx):
    """Die Borte: ein festes Band mit Zierstich."""
    v = 0.68 + _LIT[ctx.face]
    if ctx.face in ("west", "east", "front", "back") and ctx.t == ctx.h - 1:
        v -= 0.18
    if ctx.s % 3 == 0:
        v -= 0.12
    return pick(ctx.pal["grey"], v + _grain(ctx, 0.06))


def overlay(which: str) -> dict:
    out = {name: _clear for name in materials("schwarz")}
    out["cloth" if which == "decke" else "trim"] = _cloth if which == "decke" else _trim
    return out
