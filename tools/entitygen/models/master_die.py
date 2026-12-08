"""
Manuels Würfel (3.2.8): ein großer Zwanzigseiter aus violettem Kristall, den Manuel der Dungeon Master im Kampf wirft. Zwei gegeneinander
verdrehte Quader ergeben den funkelnden Vielflächner; jede Fläche trägt goldene Kanten, ein goldenes Dreieck und eine leuchtende Zahl.

Knochen "die" (die Mitte des Würfels, fünf Einheiten über dem Boden) mit dem verdrehten "twist"; MasterDieRenderer dreht "die" im Flug.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, mix, pick, ramp

PALETTES = {
    "master_die": {
        "die": ramp("#1e0846", "#e8cfff", steps=8),
        "gold": ramp("#5a3a0a", "#fff4c0", steps=6, hue_shift=-0.03),
        "glyph": ramp("#c8a8ff", "#ffffff", steps=4),
    },
}

# eine kleine Ziffern-Schrift (3×5)
_FONT = {
    "0": ("111", "101", "101", "101", "111"),
    "1": ("010", "110", "010", "010", "111"),
    "2": ("111", "001", "111", "100", "111"),
    "3": ("111", "001", "011", "001", "111"),
    "4": ("101", "101", "111", "001", "001"),
    "5": ("111", "100", "111", "001", "111"),
    "6": ("111", "100", "111", "101", "111"),
    "7": ("111", "001", "010", "010", "010"),
    "8": ("111", "101", "111", "101", "111"),
    "9": ("111", "101", "111", "001", "111"),
}

# welche Zahl auf welcher Fläche steht (wie bei einem echten W20 liegen sich Zahlen gegenüber, die zusammen 21 ergeben)
_NUMBERS = {
    ("main", "front"): "20", ("main", "back"): "1", ("main", "west"): "7", ("main", "east"): "14",
    ("main", "top"): "17", ("main", "bottom"): "4",
    ("twist", "front"): "11", ("twist", "back"): "10", ("twist", "west"): "3", ("twist", "east"): "18",
    ("twist", "top"): "8", ("twist", "bottom"): "13",
}


def build() -> Model:
    m = Model("master_die", 64, 32)
    m.tex_res = 2
    m.bone("die", pivot=(0, 19.0, 0))
    m.cube("die", (-3.0, -3.0, -3.0), (6.0, 6.0, 6.0), "die", tag="main")
    m.bone("twist", "die", pivot=(0, 0, 0), rotation=(35, 45, 0))
    m.cube("twist", (-2.75, -2.75, -2.75), (5.5, 5.5, 5.5), "die", tag="twist")
    return m


def _glyph(text: str, s: int, t: int, w: int, h: int) -> bool:
    """Liegt das Texel (s, t) in der Zahl (unten in der Mitte der Fläche)?"""
    width = len(text) * 4 - 1
    left = (w - width) // 2
    top = h - 5 - max(1, h // 6)
    if not (left <= s < left + width and top <= t < top + 5):
        return False
    i, col = divmod(s - left, 4)
    if col == 3:
        return False
    return _FONT[text[i]][t - top][col] == "1"


def _die(ctx: Ctx):
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    # goldene Kanten
    if s in (0, w - 1) or t in (0, h - 1):
        ctx.glow = pick(ctx.pal["gold"], 0.7)
        return pick(ctx.pal["gold"], 0.78 if (s + t) % 3 else 0.95)
    number = _NUMBERS.get((ctx.cube.tag, ctx.lface or ctx.face), "20")
    if _glyph(number, s, t, w, h):
        col = pick(ctx.pal["glyph"], 0.9)
        ctx.glow = col
        return col
    # ein goldenes Dreieck (die Fläche eines Zwanzigseiters)
    apex, base = 1.5, h - 1.5
    if apex <= t <= base:
        half = (t - apex) / (base - apex) * (w / 2.0 - 1.2)
        d = abs(s + 0.5 - w / 2.0)
        if abs(d - half) < 0.7 or (t >= base - 0.6 and d <= half):
            ctx.glow = mix((0, 0, 0, 255), pick(ctx.pal["gold"], 0.8), 0.6)
            return pick(ctx.pal["gold"], 0.7)
    # Kristall: innen heller, zum Rand dunkler, ein Lichtfleck oben links
    cx, cy = (s + 0.5) / w - 0.5, (t + 0.5) / h - 0.5
    v = 0.62 - (abs(cx) + abs(cy)) * 0.5
    if -0.4 < cx < -0.15 and -0.4 < cy < -0.15:
        v += 0.25
    col = pick(ctx.pal["die"], v)
    ctx.glow = mix((0, 0, 0, 255), col, 0.7)
    return col


def materials(variant: str) -> dict:
    return {"die": _die}
