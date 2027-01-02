"""
Maler für die besonderen Spinnen auf dem naturgetreuen Skelett (spider_rig, seit 1.0 Beta 2): Eisspinne, Spinnling,
Netzweberin, Spinnenkönigin und Spinnenritter. Jede Art beschreibt ihr Aussehen mit einem Stil (Style) und ihren Farben
(Rampen chitin, light, dark, joint, belly, eye, shine, fang – je nach Stil dazu red, bone, frost, silk, violet, venom);
eigene Teile (Kristalle, Krone, Ritter) malt jede Art selbst.
"""
from __future__ import annotations

import math
from dataclasses import dataclass

from ..paint import Ctx, hash01, mix, noise3, pick
from .spider_rig import leg_along

LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.22}


@dataclass(frozen=True)
class Style:
    base: float = 0.42                      # Helligkeit des Panzers (in der Rampe chitin)
    gloss: float = 0.12                     # Glanz oben auf glattem Chitin
    furrows: bool = True                    # strahlenförmige Rillen auf der Kopfbrust
    median: str = ""                        # "band": helles Mittelband, "stripe": dunkler Mittelstreif
    abdomen: str = "plain"                  # plain, frost, silk, chevron, hourglass, queen, knight
    rings: int = 0                          # helle/dunkle Ringel je Beinglied
    eyes_glow: str = "big"                  # big, all, none
    fern: bool = False                      # Frostfarne auf Panzer und Beinen
    hairs: float = 0.0                      # Anteil heller Härchen
    spikes: bool = False                    # helle Stacheln oben auf Schenkel und Schiene
    venom: bool = False                     # grünes, leuchtendes Gift an den Klauenspitzen
    plates: bool = False                    # Plattenfugen quer über den Hinterleib (gepanzert)
    centre: tuple = (0.0, 16.2, 7.5)        # Mitte des Hinterleibs (spider_rig.abdomen_frame)
    radii: tuple = (4.5, 3.55, 5.4)


def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _gloss(ctx: Ctx, col, amount: float):
    if ctx.face == "top" and amount > 0:
        return mix(col, (255, 255, 255, 255), amount * (0.5 + 0.5 * hash01(ctx.u // 3, ctx.v // 3, 31)))
    return col


def fern(ctx: Ctx) -> bool:
    """Frostfarne: verzweigte helle Linien (zwei Rausch-Lagen, wo sie fast null sind)."""
    return abs(_n(ctx, 0.42, 91)) < 0.022 or abs(_n(ctx, 0.9, 92)) < 0.016


def _abdomen_coords(st: Style, ctx: Ctx):
    """Lage auf dem Hinterleib: u quer (-1..1), w längs (-1 vorn .. 1 hinten), h hoch (-1 oben .. 1 unten)."""
    x, y, z = ctx.world
    (cx, cy, cz), (rx, ry, rz) = st.centre, st.radii
    return (x - cx) / rx, (z - cz) / rz, (y - cy) / ry


# ------------------------------------------------------------------ Kopfbrust

def carapace(st: Style):
    def paint(ctx: Ctx):
        if ctx.face == "bottom":
            return pick(ctx.pal["belly"], 0.45 + _n(ctx, 0.8, 11) * 0.2)
        x, y, z = ctx.world
        v = st.base + LIT[ctx.face] + _n(ctx, 0.7, 12) * 0.12 + (hash01(ctx.u, ctx.v, 13) - 0.5) * 0.04
        col = pick(ctx.pal["chitin"], v)
        dz = z + 1.2
        if st.furrows and ctx.face == "top" and abs(math.sin(math.atan2(dz, x) * 4.0)) < 0.16 and math.hypot(x, dz) > 1.0:
            col = mix(col, pick(ctx.pal["dark"], 0.5), 0.45)                       # Rillen
        if ctx.face == "top" and abs(x) < 0.35 and -1.9 < z < -0.5:
            return pick(ctx.pal["dark"], 0.25)                                      # Mittelgrube
        if st.median == "band" and ctx.face == "top" and abs(x) < 1.1:
            col = mix(col, pick(ctx.pal["light"], 0.6), 0.7)
        elif st.median == "stripe" and ctx.face == "top" and abs(x) < 0.75:
            col = mix(col, pick(ctx.pal["dark"], 0.45), 0.85)
        if st.fern and fern(ctx):
            col = mix(col, pick(ctx.pal["frost"], 0.95), 0.8)
        if ctx.face != "top" and (ctx.t >= ctx.h - 1):
            col = mix(col, pick(ctx.pal["dark"], 0.35), 0.6)                       # dunkler Rand unten
        return _gloss(ctx, col, st.gloss)
    return paint


def cephalic(st: Style):
    base = carapace(st)

    def paint(ctx: Ctx):
        col = base(ctx)
        x, y, z = ctx.world
        if ctx.face == "front" and ctx.t >= ctx.h * 0.45:
            col = mix(col, pick(ctx.pal["dark"], 0.3), 0.45)                       # unter den Augen dunkler
        if ctx.face == "top" and z < -5.8 and abs(x) < 2.1:
            col = mix(col, pick(ctx.pal["dark"], 0.25), 0.5)                       # das Augenfeld
        return col
    return paint


def sternum(st: Style):
    return lambda ctx: pick(ctx.pal["belly"], 0.5 + _n(ctx, 0.9, 14) * 0.16)


def eye(st: Style, size: str):
    def paint(ctx: Ctx):
        if ctx.face not in ("front", "top"):
            return pick(ctx.pal["eye"], 0.05)
        if (ctx.s, ctx.t) == (0, 0):
            return (228, 234, 238, 255)                                             # Lichtpunkt
        col = pick(ctx.pal["eye"], 0.12 + hash01(ctx.u, ctx.v, 15) * 0.08)
        lit = st.eyes_glow == "all" or (st.eyes_glow == "big" and size == "big")
        if lit and (ctx.s >= 1 or ctx.t >= 1):
            ctx.glow = pick(ctx.pal["shine"], 0.75 if size == "big" else 0.5)
            return mix(col, pick(ctx.pal["shine"], 0.55), 0.6)
        return col
    return paint


def chelicera(st: Style):
    def paint(ctx: Ctx):
        v = st.base - 0.08 + LIT[ctx.face] + _n(ctx, 1.2, 16) * 0.1
        return _gloss(ctx, pick(ctx.pal["chitin"], v), st.gloss * 1.2)
    return paint


def fang(st: Style):
    def paint(ctx: Ctx):
        x, y, z = ctx.world
        tip = ctx.t >= ctx.h - 1 if ctx.face not in ("top", "bottom") else ctx.face == "bottom"
        if st.venom and tip:
            col = pick(ctx.pal["venom"], 0.8)
            ctx.glow = pick(ctx.pal["venom"], 0.6)
            return col
        return pick(ctx.pal["fang"], 0.85 if ctx.face in ("front", "top") else 0.45)
    return paint


def pedicel(st: Style):
    return lambda ctx: pick(ctx.pal["joint"], 0.35)


def spinneret(st: Style):
    return lambda ctx: pick(ctx.pal["joint"], 0.3 + hash01(ctx.u, ctx.v, 17) * 0.1 + LIT[ctx.face])


# ------------------------------------------------------------------ Hinterleib

def abdomen(st: Style):
    def hourglass(u, w) -> bool:
        return abs(w) < 0.5 and abs(u) < 0.07 + 0.42 * abs(w)

    def paint(ctx: Ctx):
        u, w, h = _abdomen_coords(st, ctx)
        face = ctx.face
        if face == "bottom" and st.abdomen not in ("silk",):
            return pick(ctx.pal["belly"], 0.4 + _n(ctx, 0.8, 18) * 0.2)
        v = st.base + 0.04 + LIT[face] - max(0.0, h) * 0.18 + _n(ctx, 0.6, 19) * 0.12
        col = pick(ctx.pal["chitin"], v)
        top = h < -0.45
        kind = st.abdomen
        if kind == "frost":
            if top and hash01(ctx.u // 2, ctx.v // 2, 20) > 0.86:
                col = pick(ctx.pal["frost"], 0.7)                                   # Raureif
            if fern(ctx):
                col = mix(col, pick(ctx.pal["frost"], 0.95), 0.8)
        elif kind == "silk":
            # ein seidenweißer Ballen, um den sich feine graue Fäden winden
            col = pick(ctx.pal["silk"], 0.74 + LIT[face] * 0.8 + _n(ctx, 0.5, 21) * 0.2)
            line = math.sin(u * 3.1 + w * 5.3 + h * 1.7 + _n(ctx, 0.3, 22) * 3.0)
            line2 = math.sin(-u * 4.2 + w * 2.6 - h * 3.1 + _n(ctx, 0.3, 23) * 3.0)
            if abs(line) < 0.07 or abs(line2) < 0.06:
                col = pick(ctx.pal["silk"], 0.25)
        elif kind == "chevron":
            if top or face in ("west", "east"):
                k = (w + 0.75 * abs(u)) * 3.2
                if -0.4 < w < 0.95 and abs(u) < 0.7 and (k - math.floor(k)) < 0.22:
                    col = pick(ctx.pal["dark"], 0.45)                               # dunkle Winkel
            if hash01(ctx.u, ctx.v, 24) > 1.0 - st.hairs:
                col = mix(col, pick(ctx.pal["light"], 0.85), 0.6)                  # feine helle Härchen
        elif kind in ("hourglass", "queen", "knight"):
            if top and hourglass(u, w):
                col = pick(ctx.pal["red"], 0.62 + _n(ctx, 1.0, 25) * 0.2)          # die rote Sanduhr
                if kind == "knight":
                    ctx.glow = pick(ctx.pal["red"], 0.35)
            elif top and hourglass(u * 0.8, w * 0.9):
                col = pick(ctx.pal["dark"], 0.2)                                    # dunkler Saum
            if kind == "queen" and face in ("west", "east"):
                # bleiche Zeichen wie Eiersäcke an den Seiten
                for su, sw, sh in ((0.0, -0.25, 0.05), (0.0, 0.3, -0.05), (0.0, 0.0, 0.42)):
                    if (w - sw) ** 2 / 0.05 + (h - sh) ** 2 / 0.04 < 1.0:
                        col = pick(ctx.pal["bone"], 0.6 + _n(ctx, 1.4, 26) * 0.25)
            if kind == "knight" and hash01(ctx.u, ctx.v, 27) > 0.988:
                col = pick(ctx.pal["violet"], 0.85)                                 # feine violette Lichter
                ctx.glow = pick(ctx.pal["violet"], 0.6)
            if kind == "queen" and top and hash01(ctx.u // 2, ctx.v // 2, 28) > 0.9:
                col = mix(col, pick(ctx.pal["violet"], 0.6), 0.35)                  # violetter Schimmer
        if st.plates and face == "top" and not hourglass(u, w):
            k = (w + 1.0) * 3.0
            if (k - math.floor(k)) < 0.1:
                col = pick(ctx.pal["joint"], 0.4)                                   # Plattenfugen
        return _gloss(ctx, col, st.gloss * (0.4 if kind == "silk" else 1.0))
    return paint


# ------------------------------------------------------------------ Beine

def leg(st: Style, part: str):
    def paint(ctx: Ctx):
        a = leg_along(ctx)
        face = ctx.face
        v = st.base + 0.06 + LIT[face] + _n(ctx, 1.1, 41) * 0.08 + (hash01(ctx.u, ctx.v, 42) - 0.5) * 0.04
        key = "chitin"
        if part in ("coxa", "patella"):
            key, v = "joint", 0.45 + LIT[face]
        elif part in ("femur", "tibia", "metatarsus") and a > 0.9:
            key, v = "joint", 0.4 + LIT[face]                                     # dunkles Gelenk am Ende
        elif part == "tarsus" and a > 0.7:
            key, v = "joint", 0.22 + LIT[face]                                    # dunkle Fußspitze
        elif st.rings and part in ("femur", "tibia", "metatarsus"):
            if int(a * st.rings * 2.0) % 2 == 1:
                key, v = "joint", 0.5 + LIT[face]                                 # geringelt
        col = pick(ctx.pal[key], v)
        if st.hairs and key == "chitin" and hash01(ctx.u, ctx.v, 43) > 1.0 - st.hairs:
            col = mix(col, pick(ctx.pal["light"], 0.8), 0.5)
        if st.spikes and part in ("femur", "tibia") and face == "top" and ctx.t % 3 == 1 and ctx.s == ctx.w // 2:
            col = pick(ctx.pal["bone"], 0.85)                                       # Stacheln
        if st.fern and key == "chitin" and fern(ctx):
            col = mix(col, pick(ctx.pal["frost"], 0.95), 0.6)
        return _gloss(ctx, col, st.gloss * 0.6)
    return paint


def materials(st: Style) -> dict:
    """Die Maler für alle Teile des Spinnen-Skeletts (ohne die eigenen Teile einer Art)."""
    mats = {
        "carapace": carapace(st), "cephalic": cephalic(st), "sternum": sternum(st),
        "eye_big": eye(st, "big"), "eye_small": eye(st, "small"), "eye_side": eye(st, "side"),
        "chelicera": chelicera(st), "fang": fang(st), "palp": leg(st, "tibia"), "pedicel": pedicel(st),
        "abdomen": abdomen(st), "spinneret": spinneret(st),
    }
    for part in ("coxa", "femur", "patella", "tibia", "metatarsus", "tarsus"):
        mats[part] = leg(st, part)
    return mats
