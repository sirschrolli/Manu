"""
Spinnenkönigin (3.3.4, Endgegner des Spinnennests): die Mutter des Nests – eine Spinne, so groß wie ein Wagen. Ihr Panzer ist schwarz
mit einem tiefvioletten Schimmer, über den Rücken laufen Grate wie bei einer Rüstung. Auf dem Kopf trägt sie eine Krone aus bleichen,
gebogenen Dornen mit goldenen Spitzen; darunter acht Augen, die bernsteinfarben glühen, zwei große vorn. Mächtige Kieferklauen mit
grünem Gift an den Spitzen, daneben zwei Taster. Der gewaltige Hinterleib trägt oben die rote Sanduhr, an den Seiten bleiche Zeichen
wie Eiersäcke; hinten die Spinnwarzen. Acht lange, bestachelte Beine mit violetten Gelenken.

Knochen: body, head (<seite>_fang, <seite>_palp, crown_<k>), abdomen, <seite>_<paar>_leg / _shin. SpiderQueenModel (Java) animiert sie.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "spider_queen": {
        "chitin": ramp("#040306", "#2e2438", steps=6, hue_shift=0.0) + ramp("#4a3466", "#b08ad8", steps=3, hue_shift=0.0),
        "red": ramp("#3a0206", "#ff2a3a", steps=6, hue_shift=0.0),
        "bone": ramp("#6a5e4e", "#f8f0dc", steps=6, hue_shift=0.0),
        "gold": ramp("#4a2c06", "#ffe48a", steps=5, hue_shift=0.02),
        "eye": ramp("#6a2a00", "#ffe8a0", steps=5, hue_shift=0.0),
        "venom": ramp("#1a3a08", "#c8ff6a", steps=5, hue_shift=0.0),
        "joint": ramp("#1a0a2a", "#7a4aa8", steps=5, hue_shift=0.0),
    },
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.22}
LEGS = (("front", -4.0, 44), ("mid_front", -1.4, 16), ("mid_back", 1.2, -14), ("back", 3.6, -42))
# die Krone: (x, z, Höhe, Neigung nach hinten, Neigung zur Seite)
CROWN = ((0.0, -1.8, 4.2, -8, 0), (-1.9, -1.2, 3.4, -12, -22), (1.9, -1.2, 3.4, -12, 22), (-3.0, 0.0, 2.6, -18, -36),
         (3.0, 0.0, 2.6, -18, 36))


def build() -> Model:
    m = Model("spider_queen", 128, 128)
    m.tex_res = 2
    m.world_faces = True

    m.bone("body", pivot=(0, 15.6, 0))
    m.cube("body", (-4.6, -2.8, -5.0), (9.2, 5.6, 9.8), "chitin", tag="thorax")
    m.cube("body", (-3.6, -3.8, -4.0), (7.2, 1.0, 7.8), "chitin", tag="ridge")
    # der Kopf mit der Krone
    m.bone("head", "body", pivot=(0, -0.6, -5.0))
    m.cube("head", (-3.4, -2.8, -4.6), (6.8, 5.0, 4.8), "head")
    for k, (x, z, h, rx, rz) in enumerate(CROWN):
        crown = f"crown_{k}"
        m.bone(crown, "head", pivot=(x, -2.8, z), rotation=(rx, 0, rz))
        m.cube(crown, (-0.55, -h, -0.55), (1.1, h, 1.1), "crown")
    for side, sx in (("right", -1), ("left", 1)):
        fang = f"{side}_fang"
        m.bone(fang, "head", pivot=(1.5 * sx, 1.6, -4.2), rotation=(-26, 0, 8 * sx))
        m.cube(fang, (-0.9, 0, -0.9), (1.8, 3.4, 1.8), "fang")
        m.cube(fang, (-0.6, 3.0, -2.2), (1.2, 1.2, 1.8), "fang", tag="tip")
        palp = f"{side}_palp"
        m.bone(palp, "head", pivot=(3.0 * sx, 1.0, -3.8), rotation=(-40, 18 * sx, 0))
        m.cube(palp, (-0.5, 0, -0.5), (1.0, 4.0, 1.0), "leg", tag="palp")
    # der gewaltige Hinterleib
    m.bone("abdomen", "body", pivot=(0, -1.2, 4.0), rotation=(-14, 0, 0))
    m.cube("abdomen", (-7.0, -6.2, 0.4), (14.0, 11.6, 15.4), "abdomen", tag="abdomen")
    m.cube("abdomen", (-5.8, -7.6, 1.6), (11.6, 1.4, 12.4), "abdomen", tag="abdomen")
    m.cube("abdomen", (-5.8, -4.6, 15.8), (11.6, 8.2, 1.6), "abdomen", tag="abdomen")
    m.cube("abdomen", (-7.8, -4.4, 2.4), (0.8, 7.6, 10.6), "abdomen", tag="abdomen")
    m.cube("abdomen", (7.0, -4.4, 2.4), (0.8, 7.6, 10.6), "abdomen", tag="abdomen")
    m.cube("abdomen", (-1.4, -0.4, 17.2), (2.8, 2.0, 1.0), "fang", tag="spinneret")
    for side, sx in (("right", -1), ("left", 1)):
        for name, z, spread in LEGS:
            leg = f"{side}_{name}_leg"
            m.bone(leg, "body", pivot=(4.2 * sx, 0.6, z), rotation=(0, spread * sx, -42 * sx))
            m.cube(leg, (0 if sx > 0 else -11.0, -0.85, -0.85), (11.0, 1.7, 1.7), "leg", tag="upper")
            low = f"{side}_{name}_shin"
            m.bone(low, leg, pivot=(11.0 * sx, 0, 0), rotation=(0, 0, 112 * sx))
            m.cube(low, (0 if sx > 0 else -14.0, -0.7, -0.7), (14.0, 1.4, 1.4), "leg", tag="lower")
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


def _sheen(ctx: Ctx) -> float:
    x, y, z = ctx.world
    return max(0.0, 1.0 - abs(((x * 0.45 + z * 0.35 - y * 0.2) % 8.0) - 4.0) / 1.2)


def _chitin(ctx: Ctx):
    """Chitin: schwarz mit violettem Schimmer; auf dem Rücken Grate wie Rüstplatten."""
    face = ctx.face
    if face == "bottom":
        return pick(ctx.pal["chitin"], 0.1)
    v = 0.28 - rel_y(ctx) * 0.16 + _LIT[face] + _n(ctx, 0.55, 601) * 0.08 + 0.5 * _sheen(ctx) * (1.0 if face == "top" else 0.55)
    if ctx.cube.tag == "ridge" and face == "top" and ctx.s % 4 == 0:
        v += 0.25
    return pick(ctx.pal["chitin"], min(0.98, v))


def _head(ctx: Ctx):
    """Kopf: acht bernsteinfarben glühende Augen (zwei große vorn in der Mitte), darunter das Gesicht mit violetten Furchen."""
    face, s, t, w = ctx.face, ctx.s, ctx.t, ctx.w
    if face == "front":
        cx = (w - 1) / 2
        eyes = ((cx - 1.6, 3.0, 1.3), (cx + 1.6, 3.0, 1.3), (cx - 4.2, 2.0, 0.85), (cx + 4.2, 2.0, 0.85),
                (cx - 4.8, 4.4, 0.7), (cx + 4.8, 4.4, 0.7), (cx - 1.7, 0.6, 0.6), (cx + 1.7, 0.6, 0.6))
        for ex, ey, rr in eyes:
            d = ((s - ex) ** 2 + (t - ey) ** 2) ** 0.5
            if d <= rr + 0.15:
                # ein heller Kern, ein dunkler Rand
                return _glow(ctx, pick(ctx.pal["eye"], 0.98 - d / (rr + 0.15) * 0.45))
        if t >= 6 and abs(s - cx) % 3 < 0.8:
            return pick(ctx.pal["joint"], 0.35)
    return _chitin(ctx)


def _crown(ctx: Ctx):
    """Die Krone: bleiche Dornen, unten mit einem goldenen Reif, die Spitzen aus Gold."""
    r = rel_y(ctx)
    if r < 0.2:
        return _glow(ctx, pick(ctx.pal["gold"], 0.85 + _LIT[ctx.face]), 0.35)
    if r > 0.86:
        return pick(ctx.pal["gold"], 0.6 + _LIT[ctx.face])
    return pick(ctx.pal["bone"], 0.78 - r * 0.3 + _LIT[ctx.face])


def _abdomen(ctx: Ctx):
    """Hinterleib: die rote Sanduhr oben, an den Seiten bleiche, runde Zeichen wie Eiersäcke."""
    face = ctx.face
    if face == "bottom":
        return pick(ctx.pal["chitin"], 0.1)
    x, y, z = ctx.world
    if face in ("top", "back"):
        zc = z - 11.0
        wdt = 0.8 + abs(zc) * 0.6
        if abs(zc) < 4.6 and abs(x) < wdt:
            return pick(ctx.pal["red"], 0.82 - abs(x) / wdt * 0.28 + _n(ctx, 1.0, 602) * 0.08)
    if face in ("west", "east"):
        # Eiersäcke: Kreise in einer Reihe längs der Flanke
        for cz in (4.5, 8.5, 12.5):
            d = ((z - cz) ** 2 + ((y + 1.0) * 1.2) ** 2) ** 0.5
            if d < 1.4:
                return pick(ctx.pal["bone"], 0.75 - d * 0.18)
            if d < 1.8:
                return pick(ctx.pal["joint"], 0.4)
    return _chitin(ctx)


def _fang(ctx: Ctx):
    if ctx.cube.tag == "tip":
        return _glow(ctx, pick(ctx.pal["venom"], 0.75 + _LIT[ctx.face]), 0.5)
    if ctx.cube.tag == "spinneret":
        return pick(ctx.pal["joint"], 0.5 + _LIT[ctx.face])
    return pick(ctx.pal["chitin"], 0.3 + rel_y(ctx) * 0.2 + _LIT[ctx.face])


def _leg(ctx: Ctx):
    """Beine: schwarz, an den Gelenken violett, bestachelt; die Spitzen dunkel und scharf."""
    lx = abs(ctx.local[0])
    tag = ctx.cube.tag
    if tag == "palp":
        return pick(ctx.pal["joint"], 0.45 + rel_y(ctx) * 0.3 + _LIT[ctx.face])
    size = ctx.cube.size[0]
    if lx < 1.0 or (tag == "upper" and lx > size - 0.9):
        return pick(ctx.pal["joint"], 0.5 + _LIT[ctx.face])
    if tag == "lower" and lx > size - 2.6:
        return pick(ctx.pal["chitin"], 0.05)
    if ctx.face in ("top", "front") and hash01(int(lx * 2), ctx.v, "spine") > 0.86:
        return pick(ctx.pal["bone"], 0.55)                                         # Stacheln
    return _chitin(ctx)


def materials(variant: str) -> dict:
    return {"chitin": _chitin, "head": _head, "crown": _crown, "abdomen": _abdomen, "fang": _fang, "leg": _leg}
