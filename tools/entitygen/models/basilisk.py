"""
Basilisk (3.4.0): der König der Schlangen – eine schwere, flach gebaute Echse mit langem Schlangenschwanz. Auf dem Kopf trägt
er eine Krone aus fünf Knochenzacken mit goldenen Spitzen und auf der Stirn das helle Mal wie ein Diadem; die großen Augen
glühen gelbgrün mit schmalen Schlitzpupillen. Hinter dem Kopf liegen zwei Hautkragen an, die er zum Blick aufspannt –
karmesinrot mit dunklen Rippen. Die Schuppen sind dunkel olivgrün mit einem Zickzackband und hellen Rauten auf dem Rücken,
der Bauch blass, den Rücken hinab ziehen sich Platten wie verwitterter Stein.

Zwei Häute: "basilisk" (lebend, mit Leuchten in Augen und Krone) und "basilisk_stone" (wenn ihn sein eigener Blick getroffen
hat: grauer Stein, dieselben Muster, kein Leuchten).

Knochen (für BasiliskModel in Java): body → neck → head (jaw, crown_mid, crown_left, crown_right, crown_left2, crown_right2),
neck → left_frill, right_frill; body → left_front_leg → left_front_shin (ebenso rechts, hinten: *_hind_leg → *_hind_shin);
body → tail1 → tail2 → tail3 → tail4 → tail5. Ruhehaltung: der Hals leicht erhoben, die Kragen angelegt.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, Voronoi3D, along, belly_plates, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "basilisk": {
        "back": ramp("#141c12", "#7f8e58"), "belly": ramp("#5a4826", "#e4d49c"), "stone": ramp("#2a2c28", "#b2b2a2"),
        "moss": ramp("#2c3a18", "#8ea04c"), "crown": ramp("#43351f", "#f4e6bc"), "gold": ramp("#6a4806", "#ffe27a"),
        "eye": ramp("#3a5200", "#f6ff8e"), "frill": ramp("#360810", "#f0702c"), "claw": ramp("#15110e", "#dacfb4"),
        "mouth": ramp("#2a080a", "#b04038"), "mark": ramp("#8a8460", "#f2ecc8"),
    },
    "basilisk_stone": {
        "back": ramp("#353533", "#a6a69c", hue_shift=0.0), "belly": ramp("#484844", "#c2c2b8", hue_shift=0.0),
        "stone": ramp("#2c2c2a", "#a0a096", hue_shift=0.0), "moss": ramp("#3a3c34", "#8a8c80", hue_shift=0.0),
        "crown": ramp("#45453f", "#cfcfc4", hue_shift=0.0), "gold": ramp("#4a4a44", "#c4c4b8", hue_shift=0.0),
        "eye": ramp("#3c3c38", "#b8b8ae", hue_shift=0.0), "frill": ramp("#3a3a36", "#a8a89e", hue_shift=0.0),
        "claw": ramp("#262624", "#9c9c94", hue_shift=0.0), "mouth": ramp("#2a2a28", "#7c7c74", hue_shift=0.0),
        "mark": ramp("#5c5c56", "#d6d6cc", hue_shift=0.0),
    },
}

_PLATES = Voronoi3D(1.7, 4311)


def build() -> Model:
    m = Model("basilisk", 128, 128)
    m.tex_res = 2
    m.world_faces = True
    # Leib: breit und flach, die Brust etwas höher; die Steinplatten den Rücken hinab
    m.bone("body", pivot=(0, 15, 0))
    m.cube("body", (-5.5, -4.5, -7.5), (11, 8, 14.5), "scales")
    for z, h in ((-6.4, 2.0), (-3.0, 2.3), (0.4, 2.1), (3.8, 1.7)):
        m.cube("body", (-1.2, -4.5 - h, z), (2.4, h, 2.6), "plate")

    # Hals (leicht erhoben) mit einer Platte
    m.bone("neck", "body", pivot=(0, -1.0, -7.2), rotation=(-18, 0, 0))
    m.cube("neck", (-3.6, -3.6, -6.6), (7.2, 7.2, 7.2), "scales")
    m.cube("neck", (-1.0, -5.1, -4.6), (2.0, 1.5, 2.4), "plate")

    # Kopf: Schädel, Schnauze, Brauenwulst, große Augen, Zähne, Unterkiefer
    m.bone("head", "neck", pivot=(0, -0.6, -6.0), rotation=(18, 0, 0))
    m.cube("head", (-4.2, -3.6, -7.0), (8.4, 6.6, 7.2), "head")
    m.cube("head", (-2.8, -2.0, -12.2), (5.6, 4.0, 5.4), "snout")
    m.cube("head", (-4.6, -4.4, -7.5), (9.2, 1.2, 3.4), "brow")
    m.cube("head", (2.3, -3.25, -7.6), (2.3, 2.0, 1.6), "eye")
    m.cube("head", (-4.6, -3.25, -7.6), (2.3, 2.0, 1.6), "eye")
    m.cube("head", (-2.4, 2.0, -12.0), (4.8, 0.7, 4.8), "teeth")
    m.bone("jaw", "head", pivot=(0, 2.4, -6.6))
    m.cube("jaw", (-2.7, 0.0, -5.6), (5.4, 1.6, 5.9), "jaw")
    m.cube("jaw", (-2.2, -0.6, -5.4), (4.4, 0.6, 4.2), "teeth")

    # die Krone: fünf Knochenzacken im Bogen, nach hinten geneigt
    m.bone("crown_mid", "head", pivot=(0, -3.6, -3.3), rotation=(-24, 0, 0))
    m.cube("crown_mid", (-0.85, -5.6, -0.85), (1.7, 5.6, 1.7), "crown")
    for side, sx in (("left", 1), ("right", -1)):
        m.bone(f"crown_{side}", "head", pivot=(2.3 * sx, -3.4, -2.8), rotation=(-18, 0, 24 * sx))
        m.cube(f"crown_{side}", (-0.75, -4.6, -0.75), (1.5, 4.6, 1.5), "crown")
        m.bone(f"crown_{side}2", "head", pivot=(3.5 * sx, -2.9, -1.4), rotation=(-12, 0, 46 * sx))
        m.cube(f"crown_{side}2", (-0.6, -3.5, -0.6), (1.2, 3.5, 1.2), "crown")

    # die Hautkragen: angelegt längs des Halses (zum Blick spreizt er sie auf)
    for side, sx in (("left", 1), ("right", -1)):
        m.bone(f"{side}_frill", "neck", pivot=(3.3 * sx, -1.2, -5.2), rotation=(0, 14 * sx, 0))
        m.cube(f"{side}_frill", (-0.3, -6.2, 0.0), (0.6, 12.4, 7.6), "frill")

    # Beine: Oberschenkel seitlich abgespreizt und etwas gesenkt, Unterschenkel senkrecht hinab, Fuß mit drei Krallen
    tilt = 22.0
    for side, sx in (("left", 1), ("right", -1)):
        lo = (lambda a, w, s=sx: a if s > 0 else -a - w)
        for part, pz, py, thick in (("front", -4.2, 0.6, 3.2), ("hind", 4.4, 1.0, 3.7)):
            leg, shin = f"{side}_{part}_leg", f"{side}_{part}_shin"
            m.bone(leg, "body", pivot=(5.0 * sx, py, pz), rotation=(0, 0, tilt * sx))
            m.cube(leg, (lo(-0.5, 5.0), -thick / 2, -thick / 2), (5.0, thick, thick), "scales")
            m.bone(shin, leg, pivot=(4.0 * sx, 0.3, 0.0), rotation=(0, 0, -tilt * sx))
            top = 15 + py + 4.0 * math.sin(math.radians(tilt)) + 0.3 * math.cos(math.radians(tilt))
            length = 24 - top
            m.cube(shin, (-1.45, -0.6, -1.45), (2.9, length - 0.4, 2.9), "scales")
            m.cube(shin, (-2.0, length - 1.0, -3.2), (4.0, 1.0, 4.6), "foot")
            for cx in (-1.75, -0.25, 1.25):
                m.cube(shin, (cx, length - 1.0, -4.3), (0.5, 0.9, 1.1), "claw")

    # der lange Schlangenschwanz in fünf Gliedern, die ersten drei mit Steinplatten
    tail = [(8.4, 7.0, 8.5, 6), (6.6, 5.6, 8.0, 5), (5.0, 4.4, 8.0, 4), (3.4, 3.2, 7.5, 3), (2.2, 2.2, 7.0, 2)]
    parent, pivot = "body", (0, -0.4, 6.6)
    for i, (w, h, length, tilt) in enumerate(tail, start=1):
        name = f"tail{i}"
        m.bone(name, parent, pivot=pivot, rotation=(tilt, 0, 0))
        m.cube(name, (-w / 2, -h / 2, 0), (w, h, length), "scales")
        if i <= 3:
            ph = 1.6 - i * 0.3
            m.cube(name, (-0.9, -h / 2 - ph, length * 0.35), (1.8, ph, 2.2), "plate")
        parent, pivot = name, (0, 0.1, length - 0.6)
    m.cube("tail5", (-0.6, -0.6, 6.6), (1.2, 1.2, 2.4), "tip")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _stone(ctx: Ctx) -> bool:
    return ctx.params.get("variant", "").endswith("_stone")


def _glow(ctx: Ctx, col):
    if not _stone(ctx):
        ctx.glow = col
    return col


def _scales(ctx: Ctx):
    """
    Kleine Schuppen in versetzten Reihen; den Rücken hinab ein dunkles Zickzackband mit hellen Rauten, an den Flanken blasse
    Tupfen, unten der blasse Bauch mit Querplatten.
    """
    x, y, z = ctx.world
    if ctx.face == "bottom":
        return belly_plates(ctx, "belly", plate=1.5)
    ry = rel_y(ctx) if ctx.face != "top" else 0.0
    v = 0.5 + (noise3(x * 0.15, y * 0.15, z * 0.15, 811) - 0.5) * 0.24 + (0.5 - ry) * 0.08
    along_ax = z if ctx.face in ("top", "west", "east") else x
    across = x if ctx.face == "top" else y
    row = math.floor(along_ax / 0.95)
    col = math.floor(across / 0.8 + (row % 2) * 0.5)
    v += 0.045 if (row + col) % 2 == 0 else -0.03
    if (along_ax / 0.95) % 1.0 > 0.78:
        v -= 0.07                                              # die Kante jeder Schuppenreihe
    if ctx.face == "top":
        zig = 1.35 + 0.65 * abs(((z / 2.6) % 2.0) - 1.0)        # Zickzack um die Rückenmitte
        if abs(x) < zig:
            v -= 0.3 if abs(x) < zig - 0.35 else 0.12
            dz = (z % 5.2) - 2.6
            if abs(x) * 1.1 + abs(dz) * 0.75 < 1.0:
                return pick(ctx.pal["mark"], 0.5 + hash01(int(z // 5.2), 812) * 0.2)     # helle Raute
    elif ry < 0.62 and noise3(x * 0.42, y * 0.42, z * 0.42, 813) > 0.74:
        v += 0.22                                              # blasse Tupfen an den Flanken
    out = pick(ctx.pal["back"], v)
    if ry > 0.66 and ctx.face in ("west", "east", "front", "back"):
        t = (ry - 0.66) / 0.34
        out = mix(out, pick(ctx.pal["belly"], 0.55), t * 0.9)
    return out


def _head(ctx: Ctx):
    """Wie die Schuppen, oben dunkler, auf der Stirn das helle Mal wie ein Diadem (drei Zacken nach vorn)."""
    lx, ly, lz = ctx.local
    if ctx.lface == "top":
        band = -4.4 < lz < -3.5 and abs(lx) < 2.3
        point = any(abs(lx - px) * 1.8 < (lz + 6.3) * 0.55 and -6.3 < lz <= -4.2 for px in (-1.55, 0.0, 1.55))
        if band or point:
            return pick(ctx.pal["mark"], 0.7 + (hash01(ctx.u, ctx.v, 814) - 0.5) * 0.12)
    out = _scales(ctx)
    if ctx.lface == "top":
        out = mix(out, pick(ctx.pal["back"], 0.12), 0.35)
    return out


def _snout(ctx: Ctx):
    lx, ly, lz = ctx.local
    if ctx.lface == "front" and -1.6 < ly < -0.9 and 0.8 < abs(lx) < 1.5:
        return pick(ctx.pal["back"], 0.02)                       # die Nüstern
    if ctx.lface in ("west", "east", "front") and ly > 1.4:
        return pick(ctx.pal["mouth"], 0.2)                       # der Mundspalt
    return _head(ctx)


def _brow(ctx: Ctx):
    """Der Brauenwulst: Schuppen mit steinernen Höckern."""
    x, y, z = ctx.world
    _, edge = _PLATES(x * 1.6, y * 1.6, z * 1.6)
    v = 0.3 + (noise3(x * 0.5, y * 0.5, z * 0.5, 815) - 0.5) * 0.2
    if edge < 0.3:
        v -= 0.12
    return pick(ctx.pal["back"], v + (0.08 if ctx.face == "top" else 0.0))


def _plate(ctx: Ctx):
    """Platten wie verwitterter Stein: Zellen mit dunklen Fugen, hier und da Flechten."""
    x, y, z = ctx.world
    val, edge = _PLATES(x, y, z)
    v = 0.48 + (val - 0.5) * 0.3 + (0.08 if ctx.face == "top" else -0.04)
    if edge < 0.28:
        v -= 0.25 * (1.0 - edge / 0.28)
    if noise3(x * 0.6, y * 0.6, z * 0.6, 816) > 0.7 and ctx.face in ("top", "west", "east"):
        return pick(ctx.pal["moss"], 0.4 + val * 0.4)
    return pick(ctx.pal["stone"], v)


def _crown(ctx: Ctx):
    """Die Kronenzacken: elfenbeinfarben, zur Spitze golden – die Spitzen glimmen."""
    a = along(ctx)                         # 0 = Spitze (oben), 1 = Ansatz
    if a < 0.28:
        return _glow(ctx, pick(ctx.pal["gold"], 0.85 - a * 1.2)) if a < 0.12 else pick(ctx.pal["gold"], 0.75 - a)
    v = 0.55 + (1.0 - a) * 0.3 - (0.08 if int(a * 7) % 2 == 0 else 0.0)
    return pick(ctx.pal["crown"], v + (hash01(ctx.u, ctx.v, 817) - 0.5) * 0.06)


def _eye(ctx: Ctx):
    """Gelbgrün glühende Augen mit schmaler, senkrechter Schlitzpupille (nach vorn und zur Seite)."""
    if ctx.lface in ("top", "bottom", "back"):
        return pick(ctx.pal["back"], 0.1)
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if abs(rs - 0.5) < 0.12 and 0.12 < rt < 0.9:
        return pick(ctx.pal["back"], 0.0) if not _stone(ctx) else pick(ctx.pal["eye"], 0.15)
    v = 0.9 - abs(rs - 0.5) * 0.5 - rt * 0.25
    return _glow(ctx, pick(ctx.pal["eye"], v))


def _teeth(ctx: Ctx):
    if ctx.lface in ("front", "west", "east"):
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        if ctx.lface == "front" and int(rs * 8) % 2 == 1:
            return pick(ctx.pal["mouth"], 0.15)
        return pick(ctx.pal["claw"], 0.9)
    return pick(ctx.pal["mouth"], 0.4)


def _jaw(ctx: Ctx):
    if ctx.lface == "top":
        return pick(ctx.pal["mouth"], 0.5 + (hash01(ctx.u, ctx.v, 818) - 0.5) * 0.1)
    if ctx.lface == "bottom":
        return belly_plates(ctx, "belly", plate=1.2)
    return mix(_scales(ctx), pick(ctx.pal["belly"], 0.5), 0.35)


def _frill(ctx: Ctx):
    """
    Der Hautkragen: ein Fächer mit fünf dunklen Rippen, deren Spitzen über den gewellten Rand hinausstehen; innen dunkles
    Karmesin, außen leuchtendes Orange, am Rand ein dunkles Band. Außerhalb des Fächers durchsichtig.
    """
    lx, ly, lz = ctx.local
    if ctx.lface not in ("west", "east"):
        return None
    r = math.hypot(ly, lz)
    a = math.degrees(math.atan2(ly, lz))                         # -90 (oben) .. 90 (unten), 0 = nach hinten
    ribs = (-72.0, -36.0, 0.0, 36.0, 72.0)
    near = min(abs(a - rb) for rb in ribs)
    edge = 5.3 + 1.9 * max(0.0, 1.0 - near / 9.0) + 0.3 * math.cos(math.radians(a))
    if r > edge or lz < 0.05:
        return None
    if near < 3.2 + 2.0 / max(r, 0.6):
        return pick(ctx.pal["frill"], 0.1)                       # die Rippen
    if r > edge - 0.55:
        return pick(ctx.pal["frill"], 0.18)                      # das dunkle Randband
    v = 0.3 + min(1.0, r / 5.3) * 0.6 + (noise3(ly * 0.9, lz * 0.9, 0.0, 819) - 0.5) * 0.1
    return pick(ctx.pal["frill"], v)


def _foot(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["belly"], 0.3)
    return pick(ctx.pal["back"], 0.3 + (hash01(ctx.u, ctx.v, 820) - 0.5) * 0.1 + (0.06 if ctx.face == "top" else 0.0))


def _claw(ctx: Ctx):
    rs = (ctx.t + 0.5) / max(ctx.h, 1)
    return pick(ctx.pal["claw"], 0.35 + (0.3 if ctx.lface == "front" else 0.0) - rs * 0.1)


def _tip(ctx: Ctx):
    return pick(ctx.pal["stone"], 0.35 + along(ctx) * 0.25)


def materials(variant: str) -> dict:
    return {"scales": _scales, "head": _head, "snout": _snout, "brow": _brow, "plate": _plate, "crown": _crown, "eye": _eye,
            "teeth": _teeth, "jaw": _jaw, "frill": _frill, "foot": _foot, "claw": _claw, "tip": _tip}
