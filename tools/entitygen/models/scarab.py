"""
Skarabäus (3.3.3, Sandgrab): ein Käfer der Gräber, so groß wie ein Hund – der Panzer tiefblau wie Lapislazuli, im Licht türkis und an
den Kanten golden schillernd, mit feinen Längsrillen auf den Deckflügeln. Der Kopf ist eine flache Schaufel mit sechs goldenen Zähnen,
an den Seiten glühen die Augen bernsteinfarben; zwei Kieferzangen, zwei Fühler mit gefächerter Keule. Sechs kräftige Grabbeine mit
gezähnten Schienen. Unter den Deckflügeln liegen die bernsteinfarbenen Hautflügel – zum Flugsprung klappen die Deckflügel auf.

Knochen-Namen werden in ScarabModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "scarab": {
        # der Panzer: tiefes Lapisblau, darüber ein türkiser Schimmer
        "shell": ramp("#03061a", "#1c3a8c", steps=5, hue_shift=0.0) + ramp("#2a6ab0", "#7ae8e0", steps=4, hue_shift=0.0),
        "gold": ramp("#4a2c06", "#ffe68a", steps=6, hue_shift=0.02),
        "under": ramp("#07050a", "#33262a", steps=5, hue_shift=0.0),
        "leg": ramp("#0a0808", "#4a3a2e", steps=5, hue_shift=0.0),
        "eye": ramp("#7a3a00", "#ffeeb0", steps=5, hue_shift=0.0),
        "wing": ramp("#4a2a08", "#f2d08a", steps=5, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.22}
# die Beine: (Name, Ansatz z, Spreizung nach vorn in Grad)
LEGS = (("front", -3.4, 34), ("mid", -0.6, 2), ("back", 2.2, -30))


def build() -> Model:
    m = Model("scarab", 64, 128)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 19.6, 0))
    m.cube("body", (-3.4, -2.4, -4.6), (6.8, 3.6, 4.6), "shell", tag="pronotum")
    m.cube("body", (-2.7, -3.0, -4.1), (5.4, 0.7, 3.8), "shell", tag="dome")
    m.cube("body", (-2.8, -0.6, -0.2), (5.6, 1.7, 7.4), "under", tag="belly")
    # der Kopf: eine flache Schaufel mit Zähnen, darunter die Zangen, seitlich die Fühler
    m.bone("head", "body", pivot=(0, -0.6, -4.6), rotation=(6, 0, 0))
    m.cube("head", (-2.6, -1.2, -2.6), (5.2, 2.4, 2.6), "head")
    m.cube("head", (-2.2, -0.6, -3.4), (4.4, 0.8, 0.9), "gold_edge", tag="teeth")
    for side, sx in (("right", -1), ("left", 1)):
        man = f"{side}_mandible"
        m.bone(man, "head", pivot=(1.1 * sx, 0.9, -2.4), rotation=(0, -18 * sx, 0))
        m.cube(man, (-0.5, -0.4, -1.8), (1.0, 0.8, 1.9), "mandible")
        ant = f"{side}_antenna"
        m.bone(ant, "head", pivot=(2.2 * sx, -0.4, -2.2), rotation=(-30, 40 * sx, 0))
        m.cube(ant, (-0.25, -0.25, -2.4), (0.5, 0.5, 2.4), "antenna", tag="stalk")
        m.cube(ant, (-0.6, -0.6, -3.6), (1.2, 1.2, 1.3), "antenna", tag="club")
    # die Deckflügel (klappen zum Flugsprung auf) und darunter die Hautflügel
    for side, sx in (("right", -1), ("left", 1)):
        wing = f"{side}_wing"
        m.bone(wing, "body", pivot=(0.4 * sx, -1.8, -0.2), rotation=(4, 0, 0))
        m.cube(wing, (0 if sx > 0 else -3.2, -0.15, 0.2), (3.2, 0.3, 7.6), "wing")
        cover = f"{side}_elytron"
        m.bone(cover, "body", pivot=(0.05 * sx, -2.0, -0.6))
        m.cube(cover, (0 if sx > 0 else -3.7, -1.1, 0), (3.7, 2.4, 8.8), "shell", tag="elytron")
        m.cube(cover, (0.2 if sx > 0 else -3.4, -1.8, 0.8), (3.2, 0.7, 7.2), "shell", tag="dome")
    for side, sx in (("right", -1), ("left", 1)):
        for name, z, spread in LEGS:
            leg = f"{side}_{name}_leg"
            m.bone(leg, "body", pivot=(3.0 * sx, 0.8, z), rotation=(0, spread * sx, -30 * sx))
            m.cube(leg, (0 if sx > 0 else -3.6, -0.6, -0.6), (3.6, 1.2, 1.2), "leg", tag="upper")
            low = f"{side}_{name}_shin"
            m.bone(low, leg, pivot=(3.6 * sx, 0, 0), rotation=(0, 0, 84 * sx))
            m.cube(low, (0 if sx > 0 else -4.6, -0.55, -0.55), (4.6, 1.1, 1.1), "leg", tag="lower")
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


def _shell(ctx: Ctx):
    """Panzer: oben tiefes Blau mit türkisem Schimmer, die Kanten golden; Längsrillen auf den Deckflügeln, feine Punkte."""
    tag = ctx.cube.tag
    face = ctx.face
    r = rel_y(ctx)
    if face == "bottom":
        return pick(ctx.pal["under"], 0.4 + _n(ctx, 0.9, 301) * 0.2)
    v = 0.58 - r * 0.35 + _LIT[face] + _n(ctx, 0.55, 302) * 0.12
    # der Schimmer wandert über den Panzer (heller Streifen schräg über den Rücken)
    x, y, z = ctx.world
    sheen = max(0.0, 1.0 - abs(((x * 0.55 + z * 0.35) % 6.0) - 3.0) / 1.2)
    col = pick(ctx.pal["shell"], min(0.99, v + 0.32 * sheen * (1.0 if face == "top" else 0.5)))
    # goldene Säume: an den Rändern der Deckflügel und vorn am Halsschild
    w, h = ctx.w, ctx.h
    edge = ctx.s == 0 or ctx.s == w - 1 or ctx.t == 0 or ctx.t == h - 1
    if edge and tag != "dome" and face in ("top", "west", "east", "front", "back"):
        return pick(ctx.pal["gold"], 0.62 + _LIT[face] + hash01(ctx.u, ctx.v, "rim") * 0.15)
    # Längsrillen auf den Deckflügeln
    if tag in ("elytron", "dome") and face == "top" and ctx.s % 3 == 1:
        return mix(col, pick(ctx.pal["shell"], 0.08), 0.55)
    if hash01(ctx.u, ctx.v, "pit") > 0.93:
        return mix(col, pick(ctx.pal["shell"], 0.05), 0.5)
    return col


def _head(ctx: Ctx):
    """Kopf: die Schaufel wie der Panzer; an den Seiten die glühenden Augen."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face in ("west", "east") and 1 <= t <= 2 and s >= w - 3:
        return _glow(ctx, pick(ctx.pal["eye"], 0.95 - abs(t - 1.5) * 0.2))
    if face == "front" and t <= 1 and (s in (1, 2) or s in (w - 3, w - 2)):
        return _glow(ctx, pick(ctx.pal["eye"], 0.85), 0.7)
    return _shell(ctx)


def _gold_edge(ctx: Ctx):
    """Die Zähne der Schaufel: Gold, dazwischen dunkle Kerben."""
    if ctx.face in ("front", "top") and ctx.s % 3 == 2:
        return pick(ctx.pal["gold"], 0.2)
    return pick(ctx.pal["gold"], 0.75 + _LIT[ctx.face])


def _under(ctx: Ctx):
    """Unterseite: dunkle Bauchringe."""
    v = 0.35 + _LIT[ctx.face] * 0.5 + _n(ctx, 0.8, 303) * 0.12
    if ctx.face == "bottom" and int(ctx.local[2] * 1.0) % 2 == 0:
        v -= 0.12
    return pick(ctx.pal["under"], v)


def _mandible(ctx: Ctx):
    tip = ctx.local[2] < -1.2
    return pick(ctx.pal["gold"] if tip else ctx.pal["leg"], (0.7 if tip else 0.45) + _LIT[ctx.face])


def _antenna(ctx: Ctx):
    if ctx.cube.tag == "club":
        # die gefächerte Keule: goldene Lamellen
        return pick(ctx.pal["gold"], (0.75 if ctx.t % 2 == 0 else 0.45) + _LIT[ctx.face])
    return pick(ctx.pal["leg"], 0.5 + _LIT[ctx.face])


def _leg(ctx: Ctx):
    """Beine: dunkelbraun glänzend, die Schienen mit goldbraunen Dornen, die Gelenke dunkel."""
    lx = abs(ctx.local[0])
    tag = ctx.cube.tag
    size = ctx.cube.size[0]
    if lx < 0.6:
        return pick(ctx.pal["under"], 0.3)
    v = 0.4 + _LIT[ctx.face] + _n(ctx, 1.1, 304) * 0.1
    if tag == "lower" and ctx.face in ("front", "top") and int(lx * 2) % 3 == 0:
        return pick(ctx.pal["gold"], 0.45 + _LIT[ctx.face])                   # Dornen
    if tag == "lower" and lx > size - 1.0:
        return pick(ctx.pal["leg"], 0.2)                                        # dunkle Klaue
    return pick(ctx.pal["leg"], v)


def _wing(ctx: Ctx):
    """Hautflügel: bernsteinfarben mit dunklen Adern."""
    if ctx.s % 4 == 0 or hash01(ctx.u // 2, ctx.v, "vein") > 0.9:
        return pick(ctx.pal["wing"], 0.25)
    return pick(ctx.pal["wing"], 0.7 + _n(ctx, 0.9, 305) * 0.15)


def materials(variant: str) -> dict:
    return {"shell": _shell, "head": _head, "gold_edge": _gold_edge, "under": _under, "mandible": _mandible, "antenna": _antenna,
            "leg": _leg, "wing": _wing}
