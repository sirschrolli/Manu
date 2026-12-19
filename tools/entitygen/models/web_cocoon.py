"""
Netzgefängnis (3.3.4, die Spinnen des Nests): ein Kokon aus Spinnenseide, der einen stehenden Spieler einspinnt. Acht Seidenbahnen
wachsen ringsum aus dem Boden und neigen sich oben zur Mitte, quer darüber spannen sich Fäden von Bahn zu Bahn; über dem Kopf ein
Knoten aus Seide. Halb durchsichtig – man sieht, wer darin hängt. Boden-Regel wie beim Eisgefängnis: y = 24 ist der Boden, oben -y.

Knochen (wie beim Eisgefängnis, damit dasselbe Modell sie wachsen lässt):
  * shard0 … shard7   je eine Seidenbahn (Drehpunkt am Fuß auf dem Boden, lokal -Z zur Mitte), aus vier Stücken, die sich nach
                      oben zur Mitte neigen; dazu je zwei Querfäden zur nächsten Bahn.
  * cap               der Seidenknoten über dem Kopf (Drehpunkt 0, -14, 0).
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hexc, noise3, pick

PALETTES = {
    "web_cocoon": {
        "silk": [hexc(c) for c in ("#6e6c66", "#8e8c86", "#aeaca6", "#c8c6c0", "#dedcd6", "#efeee8", "#fbfaf6", "#ffffff")],
    },
}

RADIUS = 9.5
# die Stücke einer Bahn: (von y, bis y, Versatz zur Mitte) – y oben negativ, Fuß bei 0
_SEGMENTS = ((1.0, -9.0, 0.0), (-8.6, -17.0, 1.4), (-16.6, -24.0, 3.6), (-23.6, -29.0, 6.4))
# die Querfäden: (Höhe, Versatz zur Mitte)
_CROSS = ((-5.0, 0.0), (-15.0, 1.2), (-22.0, 3.2))


def build() -> Model:
    m = Model("web_cocoon", 128, 64)
    m.tex_res = 2
    for i in range(8):
        a = math.radians(i * 45.0 + 22.5)
        px, pz = RADIUS * math.cos(a), RADIUS * math.sin(a)
        dx, dz = -math.cos(a), -math.sin(a)
        psi = math.degrees(math.atan2(-dx, -dz))
        name = f"shard{i}"
        m.bone(name, pivot=(round(px, 3), 24, round(pz, 3)), rotation=(0, round(psi, 3), 0))
        for k, (y0, y1, inward) in enumerate(_SEGMENTS):
            width = 3.0 - k * 0.5
            m.cube(name, (-width / 2, y1, -inward - 0.4), (width, y0 - y1, 0.8), "silk", tag="band")
        # Querfäden zur nächsten Bahn (der Ring hat dort etwa sieben Pixel Abstand)
        gap = 2 * RADIUS * math.sin(math.radians(22.5))
        for y, inward in _CROSS:
            m.cube(name, (0.0, y - 0.3, -inward - 0.25), (round(gap, 3), 0.6, 0.5), "silk", tag="thread")
    m.bone("cap", pivot=(0, -14.0, 0))
    m.cube("cap", (-3.4, -2.6, -3.4), (6.8, 3.6, 6.8), "silk", tag="knot")
    m.cube("cap", (-2.4, -4.2, -2.4), (4.8, 1.8, 4.8), "silk", tag="knot")
    m.cube("cap", (-0.4, -9.0, -0.4), (0.8, 5.0, 0.8), "silk", tag="thread")
    return m


def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _shine(ctx: Ctx, col, k: float):
    """Die Fäden fangen das Licht: ein schwacher Schimmer, auch im Dunkeln."""
    ctx.glow = (round(col[0] * k), round(col[1] * k), round(col[2] * k), 255)
    return col


def _silk(ctx: Ctx):
    """Seide: weiß, durchscheinend; auf den Bahnen schräge Fäden, die Knoten dichter, die Querfäden fast deckend."""
    tag = ctx.cube.tag
    if tag == "thread":
        return _shine(ctx, pick(ctx.pal["silk"], 0.9)[:3] + (225,), 0.22)
    if tag == "knot":
        v = 0.75 + _n(ctx, 0.8, 701) * 0.2
        return pick(ctx.pal["silk"], v)[:3] + (235,)
    # Bahnen: schräge Fäden (zwei Richtungen), dazwischen dünner Schleier
    s, t = ctx.s, ctx.t
    strand = (s + t) % 5 == 0 or (s - t) % 7 == 0
    if strand:
        return _shine(ctx, pick(ctx.pal["silk"], 0.95)[:3] + (230,), 0.22)
    v = 0.7 + _n(ctx, 0.6, 702) * 0.2
    return pick(ctx.pal["silk"], v)[:3] + (120,)


def materials(variant: str) -> dict:
    return {"silk": _silk}
