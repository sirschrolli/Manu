"""
Tiefenaal (3.2.11, Versunken): ein langer Aal aus der Tiefe, gut zweieinhalb Blöcke lang, an Land schlängelnd, im Wasser blitzschnell.
Die Haut ist glatt und schwarzblau, der Bauch fahl; an den Flanken laufen Reihen leuchtender, elektrisch blauer Flecken, die bei
seinem Stromschlag aufflammen. Der Kopf ist breit mit einem Maul voller nadelspitzer Zähne und kleinen, kalt leuchtenden Augen; über den
Rücken zieht sich ein Flossensaum bis zur Schwanzflosse.

Knochen-Namen werden in DeepEelModel (Java) animiert (die Glieder als Kette: body, seg1, seg2, seg3, tail).
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "deep_eel": {
        "skin": ramp("#04060e", "#2a3e5a", steps=7, hue_shift=0.0),
        "belly": ramp("#2a3a3e", "#a8bcb4", steps=5, hue_shift=0.0),
        "spark": ramp("#0a4aa0", "#e8ffff", steps=6, hue_shift=0.0),
        "fin": ramp("#0a1428", "#4a6aa0", steps=5, hue_shift=0.0),
        "mouth": ramp("#100408", "#5a1a2a", steps=4, hue_shift=0.0),
        "tooth": ramp("#a0a8a8", "#ffffff", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.2}
# die Glieder: (Name, Elternteil, Breite, Höhe, Länge)
SEGMENTS = (("seg1", "body", 5.0, 5.2, 6.0), ("seg2", "seg1", 4.4, 4.6, 6.0), ("seg3", "seg2", 3.6, 3.8, 6.0))


def build() -> Model:
    m = Model("deep_eel", 128, 96)
    m.tex_res = 2

    m.bone("body", pivot=(0, 21.2, -14.0))
    m.cube("body", (-2.7, -2.8, 0), (5.4, 5.6, 6.0), "skin")
    m.cube("body", (-0.3, -4.0, 0.6), (0.6, 1.2, 5.0), "fin", tag="dorsal")
    m.bone("head", "body", pivot=(0, -0.2, 0.2))
    m.cube("head", (-2.9, -2.8, -6.2), (5.8, 4.2, 6.4), "head")
    m.bone("jaw", "head", pivot=(0, 1.4, -0.6))
    m.cube("jaw", (-2.5, 0, -5.4), (5.0, 1.4, 5.4), "jaw")
    for name, parent, w, h, length in SEGMENTS:
        m.bone(name, parent, pivot=(0, 0, 6.0))
        m.cube(name, (-w / 2, -h / 2, 0), (w, h, length), "skin")
        m.cube(name, (-0.3, -h / 2 - 1.2, 0.4), (0.6, 1.2, length - 0.8), "fin", tag="dorsal")
    m.bone("tail", "seg3", pivot=(0, 0, 6.0))
    m.cube("tail", (-1.4, -1.6, 0), (2.8, 3.0, 5.0), "skin")
    m.cube("tail", (-0.3, -4.2, 1.0), (0.6, 7.0, 6.0), "fin", tag="tailfin")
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


def _skin(ctx: Ctx):
    """Glatte, schwarzblaue Haut, der Bauch fahl; an den Flanken zwei Reihen leuchtender Flecken."""
    face = ctx.face
    if face == "bottom":
        return pick(ctx.pal["belly"], 0.45 + _n(ctx, 0.8, 131) * 0.1)
    r = rel_y(ctx)
    if face in ("west", "east"):
        if r > 0.78:
            return pick(ctx.pal["belly"], 0.35)
        # Leuchtflecken: zwei Reihen, im Takt entlang des Körpers
        z = ctx.world[2]
        for row_y, phase in ((0.35, 0.0), (0.58, 1.3)):
            if abs(r - row_y) < 0.09 and (z * 0.55 + phase) % 2.0 < 0.75:
                return _glow(ctx, pick(ctx.pal["spark"], 0.8))
    v = 0.42 + _LIT[face] + _n(ctx, 0.6, 132) * 0.12 - r * 0.1
    if hash01(ctx.u, ctx.v, "sheen") > 0.95:
        v += 0.2                                                                  # Schleimglanz
    return pick(ctx.pal["skin"], v)


def _head(ctx: Ctx):
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face in ("west", "east"):
        # kleines, kaltes Auge vorn oben (vorn: bei west s klein? – beide Seiten gleich weit vom vorderen Rand)
        front = s if face == "west" else w - 1 - s
        if t in (1, 2) and front in (w - 4, w - 3):
            return _glow(ctx, pick(ctx.pal["spark"], 0.95 if t == 1 else 0.75))
        if t >= h - 2:
            return pick(ctx.pal["mouth"], 0.3)                                    # Maulspalte
    if face == "front":
        if t >= h - 2:
            if s % 2 == 0:
                return pick(ctx.pal["tooth"], 0.8)
            return pick(ctx.pal["mouth"], 0.2)
        if t == 2 and s in (w // 2 - 2, w // 2 + 1):
            return pick(ctx.pal["skin"], 0.1)                                     # Nasenlöcher
    return _skin(ctx)


def _jaw(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["mouth"], 0.45 + _n(ctx, 1.0, 133) * 0.2)
    if ctx.face == "front" and ctx.t == 0 and ctx.s % 2 == 1:
        return pick(ctx.pal["tooth"], 0.8)
    if ctx.face == "bottom":
        return pick(ctx.pal["belly"], 0.45)
    return pick(ctx.pal["skin"], 0.35 + _LIT[ctx.face])


def _fin(ctx: Ctx):
    """Flossensaum: dunkel, durchscheinend wirkend, mit Strahlen und einer leuchtenden Kante."""
    if ctx.face not in ("west", "east"):
        return pick(ctx.pal["fin"], 0.4)
    r = rel_y(ctx)
    lz = ctx.local[2]
    tag = ctx.cube.tag
    if tag == "tailfin":
        # die Schwanzflosse: oben und unten spitz zulaufend
        depth = (lz - ctx.cube.origin[2]) / ctx.cube.size[2]
        if abs(r - 0.5) > 0.12 + depth * 0.42:
            return None
    elif r < 0.25 and hash01(int(lz * 2), "fr") < 0.5:
        return None
    ray = int(lz * 2.0) % 2 == 0
    if r < 0.18 or (tag == "tailfin" and abs(r - 0.5) > 0.42):
        return _glow(ctx, pick(ctx.pal["spark"], 0.55), 0.6)
    return pick(ctx.pal["fin"], (0.55 if ray else 0.38) + _LIT[ctx.face])


def materials(variant: str) -> dict:
    return {"skin": _skin, "head": _head, "jaw": _jaw, "fin": _fin}
