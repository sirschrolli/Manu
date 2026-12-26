"""
Zahnradroller (3.3.6, Uhrwerk): ein Rollwerk, so groß wie ein Fass. Zwei große Zahnräder aus Messing sind seine Räder (Knochen
wheel_l, wheel_r: sie drehen sich in Java um x, wenn er rollt), dazwischen hängt ein Kessel aus geschwärztem Eisen mit Kupferbändern und
Nieten, vorn ein großes, glühendes Bernsteinauge in einem Messingring; obenauf dreht sich ein kleineres Zahnrad (top_gear, um y), und
hinten sitzt ein Federhaus mit einem Schlüsselloch.

Knochen: body (> core, wheel_l, wheel_r, top_gear). Vorn ist -z, der Boden bei y = 24; die Mitte der Räder liegt 7,5 über dem Boden.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, pick, rel_y
from . import clockwork_common as cw

PALETTES = {
    "gear_roller": cw.palette(),
}

R = 7.5


def build() -> Model:
    m = Model("gear_roller", 128, 128)
    m.tex_res = 2
    m.bone("body", pivot=(0.0, 24.0 - R, 0.0))
    # der Kessel: ein Kasten mit abgeschrägten Kanten (drei Quader), vorn das Auge, hinten das Federhaus
    m.bone("core", "body")
    m.cube("core", (-4.2, -4.0, -4.6), (8.4, 8.0, 9.2), "boiler")
    m.cube("core", (-3.6, -4.8, -3.8), (7.2, 9.6, 7.6), "boiler")
    m.cube("core", (-2.0, -2.0, -5.5), (4.0, 4.0, 1.0), "eye", faces=("front",))
    m.cube("core", (-2.6, -2.6, -5.1), (5.2, 5.2, 0.6), "eye_ring", faces=("front",))
    m.cube("core", (-2.2, -2.2, 4.4), (4.4, 4.4, 1.4), "spring_box")
    # ein Schlot hinten oben (Rauch und Funken kommen von hier)
    m.cube("core", (-1.0, -7.6, 2.0), (2.0, 3.2, 2.0), "axle", tag="chimney")
    m.cube("core", (-1.3, -8.2, 1.7), (2.6, 0.8, 2.6), "brass", tag="chimney_rim")
    # die Räder: große Zahnräder links und rechts (die Nabe glüht)
    for side, sx in (("right", -1), ("left", 1)):
        wheel = f"wheel_{side[0]}"
        m.bone(wheel, "body", pivot=(4.7 * sx, 0.0, 0.0))
        m.cube(wheel, (-0.5, -R, -R), (1.0, 2 * R, 2 * R), "wheel", faces=("west", "east"))
        # der Kranz: acht Stücke rundum (so hat das Rad auch von vorn gesehen Leib)
        for k in range(8):
            seg = f"{wheel}_rim{k}"
            m.bone(seg, wheel, rotation=(k * 45.0, 0.0, 0.0))
            m.cube(seg, (-0.75, -6.5, -2.75), (1.5, 1.1, 5.5), "rim", faces=("top", "west", "east", "bottom"))
    # obenauf ein kleines Zahnrad, waagerecht
    m.bone("top_gear", "body", pivot=(0.0, -4.8, 0.0))
    m.cube("top_gear", (-0.6, -1.6, -0.6), (1.2, 1.6, 1.2), "axle")
    m.cube("top_gear", (-3.4, -1.4, -3.4), (6.8, 0.6, 6.8), "small_gear", faces=("top", "bottom"))
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _boiler(ctx: Ctx):
    """Geschwärztes Eisen mit zwei Kupferbändern und Nieten."""
    _, y, _ = ctx.world
    band = abs(y - (24.0 - R - 2.6)) < 0.6 or abs(y - (24.0 - R + 2.6)) < 0.6
    if band and ctx.face in ("front", "back", "west", "east"):
        if ctx.s % 4 == 1:
            return pick(ctx.pal["copper"], 0.85)
        return cw.copper(ctx, 0.55)
    return cw.iron(ctx, 0.45 + (0.08 if ctx.face == "top" else 0.0))


def _eye(ctx: Ctx):
    return cw.lens(ctx, "amber", 0.86)


def _eye_ring(ctx: Ctx):
    """Der Messingring um das Auge (rund, außen durchsichtig), mit vier Schrauben."""
    u, v, rr = cw.plane(ctx)
    r = math.hypot(u, v)
    if r > rr:
        return None
    a = math.atan2(v, u)
    if r > rr * 0.72 and abs(math.sin(a * 2.0)) > 0.97:
        return pick(ctx.pal["iron"], 0.3)
    return pick(ctx.pal["brass"], 0.66 + (0.1 if v > 0 else -0.04) - (0.12 if r > rr * 0.92 else 0.0))


def _brass(ctx: Ctx):
    return cw.brass(ctx, 0.62)


def _spring_box(ctx: Ctx):
    """Das Federhaus hinten: ein Messingdeckel mit Schlüsselloch."""
    if ctx.face == "back":
        u, v, _ = cw.plane(ctx)
        if math.hypot(u, v - 0.4) < 0.5 or abs(u) < 0.22 and -0.9 < v < 0.4:
            return pick(ctx.pal["iron"], 0.1)
        if math.hypot(u, v) > 1.9:
            return pick(ctx.pal["brass"], 0.48)
    return cw.brass(ctx, 0.6)


def _wheel(ctx: Ctx):
    col = cw.gear(ctx, teeth=14, holes=5, hub="amber", root_k=0.84)
    if col is None or ctx.glow is not None:
        return col
    return cw.mix(col, pick(ctx.pal["brass"], 0.8), 0.18)                         # (etwas heller, sie glänzen)


def _rim(ctx: Ctx):
    """Der Kranz: Messing mit Querrillen (wie die Zahnlücken, von der Seite gesehen)."""
    v = 0.6 + cw.LIT.get(ctx.face, 0.0)
    if ctx.face == "top" and ctx.t % 3 == 0:
        v -= 0.2
    return pick(ctx.pal["brass"], v)


def _small_gear(ctx: Ctx):
    return cw.gear(ctx, teeth=9, holes=3, hub=None, root_k=0.78)


def _axle(ctx: Ctx):
    return cw.iron(ctx, 0.55)


def materials(variant: str) -> dict:
    return {"boiler": _boiler, "eye": _eye, "eye_ring": _eye_ring, "brass": _brass, "spring_box": _spring_box, "wheel": _wheel,
            "small_gear": _small_gear, "axle": _axle, "rim": _rim}
