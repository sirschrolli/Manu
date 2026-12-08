"""
Gemeinsame Farben und Maler des Uhrwerks (3.3.6): Uhrbronze, Messing, Kupfer mit Grünspan, geschwärztes Eisen und Stahl, Email und
Tinte für Zifferblätter, Bernstein für glühende Augen und Lampen – und die Formen, die auf flachen Scheiben gemalt werden (Zahnräder,
Zifferblätter, Linsen). Die Modelle des Uhrwerks (Aufziehsoldat, Zahnradroller, Messingwächter, Uhrmacher) nehmen diese Farben in ihre
Paletten auf und rufen diese Maler.
"""
from __future__ import annotations

import math

from ..paint import Ctx, hash01, hexc, mix, noise3, pick, rel_y

BASE = {
    "bronze": [hexc(c) for c in ("#1e1006", "#331c0a", "#4e2d10", "#6c4016", "#8c561e", "#aa6e28", "#c38634", "#d8a046",
                                 "#e8bc62", "#f6d88e", "#fff2c8")],
    "brass": [hexc(c) for c in ("#3a2608", "#5a3c0e", "#7c5716", "#a07420", "#c4942e", "#deb44a", "#f0d27a", "#fff0b8")],
    "copper": [hexc(c) for c in ("#2e1208", "#4c1e0e", "#6e2e16", "#90401e", "#b05428", "#cc6c36", "#e28a52", "#f2ac7a",
                                 "#ffd2aa")],
    "patina": [hexc(c) for c in ("#1a2a24", "#24443a", "#346a58", "#4a8e78", "#6cb49a", "#9ad4bc")],
    "iron": [hexc(c) for c in ("#07080b", "#0e1015", "#16191f", "#20242c", "#2c313b", "#3a404c", "#4c5361", "#646c7b",
                               "#838b9a")],
    "steel": [hexc(c) for c in ("#2a2e36", "#3e444e", "#565d69", "#727a86", "#9098a4", "#b0b8c2", "#d0d6de", "#eef2f6")],
    "enamel": [hexc(c) for c in ("#6e6250", "#8f826c", "#ad9f86", "#c7baa0", "#dcd0b6", "#ebe1ca", "#f6efdd", "#fffaf0")],
    "ink": [hexc(c) for c in ("#0a0a12", "#141626", "#1f233a", "#2d324e")],
    "amber": [hexc(c) for c in ("#6a2c06", "#a2480c", "#d26a16", "#f08f24", "#ffb347", "#ffd27e", "#fff0c4")],
    "blued": [hexc(c) for c in ("#06081a", "#0b1030", "#121a4a", "#1b2766", "#283a86", "#3a52a6", "#5670c2", "#7e96dc")],
}

LIT = {"top": 0.08, "front": 0.03, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.14}


def palette(**extra) -> dict:
    """Die gemeinsamen Farben, ergänzt um die eigenen eines Modells."""
    pal = dict(BASE)
    pal.update(extra)
    return pal


# =============================================================================================
# Metalle
# =============================================================================================

def edge(ctx: Ctx) -> float:
    """Kanten heller (das Licht fängt sich), die äußerste Reihe etwas dunkler – so wirken Platten gewölbt."""
    if ctx.face not in ("front", "west", "east", "back") or ctx.w < 4:
        return 0.0
    e = min(ctx.s, ctx.w - 1 - ctx.s)
    return -0.07 if e == 0 else 0.06 if e == 1 else 0.0


def rivet(ctx: Ctx, spacing: int = 6) -> int:
    """Nieten an der oberen und unteren Kante großer Flächen: 1 = Niet (hell), 2 = sein Schatten, 0 = keiner."""
    if ctx.face not in ("front", "back", "west", "east") or ctx.w < 8 or ctx.h < 8:
        return 0
    if ctx.s % spacing != spacing // 2 or not 2 <= ctx.s <= ctx.w - 3:
        return 0
    if ctx.t in (1, ctx.h - 3):
        return 1
    if ctx.t in (2, ctx.h - 2):
        return 2
    return 0


def metal_value(ctx: Ctx, base: float, grain: float = 0.05, seed: int = 3101) -> float:
    """Poliertes Metall: oben im Licht, unten im Schatten, je Seite anders, eine Spur Unruhe."""
    x, y, z = ctx.world
    v = base + LIT[ctx.face] + (noise3(x * 0.3, y * 0.3, z * 0.3, seed) - 0.5) * grain
    v += (0.4 - rel_y(ctx)) * 0.1
    return v + edge(ctx)


def bronze(ctx: Ctx, base: float = 0.55):
    r = rivet(ctx)
    if r == 1:
        return pick(ctx.pal["brass"], 0.88)
    v = metal_value(ctx, base) - (0.14 if r == 2 else 0.0)
    # Grünspan in den Fugen ganz unten (selten)
    if rel_y(ctx) > 0.88 and ctx.face in ("front", "west", "east", "back") and hash01(ctx.u, ctx.v, 3103) > 0.82:
        return pick(ctx.pal["patina"], 0.4 + hash01(ctx.u, 3104) * 0.3)
    return pick(ctx.pal["bronze"], v)


def brass(ctx: Ctx, base: float = 0.58):
    """Messing: hell und warm, mit einer gravierten Mittellinie auf schmalen Bändern."""
    v = metal_value(ctx, base, 0.04)
    if ctx.face in ("front", "back", "west", "east") and 3 <= ctx.h <= 8 and ctx.t == ctx.h // 2:
        v -= 0.16
    return pick(ctx.pal["brass"], v)


def copper(ctx: Ctx, base: float = 0.55):
    """Kupfer mit Nieten und einem Hauch Grünspan in den Ecken und Fugen."""
    r = rivet(ctx, 5)
    if r == 1:
        return pick(ctx.pal["copper"], 0.85)
    x, y, z = ctx.world
    v = metal_value(ctx, base, 0.07, 3121) - (0.14 if r == 2 else 0.0)
    green = noise3(x * 0.45, y * 0.45, z * 0.45, 3122) + (rel_y(ctx) - 0.5) * 0.3
    if green > 0.72:
        return pick(ctx.pal["patina"], 0.35 + (green - 0.72) * 2.0)
    return pick(ctx.pal["copper"], v)


def iron(ctx: Ctx, base: float = 0.42):
    x, y, z = ctx.world
    v = base + LIT[ctx.face] + (noise3(x * 0.8, y * 0.8, z * 0.8, 3105) - 0.5) * 0.14 + edge(ctx)
    return pick(ctx.pal["iron"], v)


def steel(ctx: Ctx, base: float = 0.55):
    """Blanker Stahl: ein Glanzstreifen längs, sonst glatt."""
    v = base + LIT[ctx.face] + edge(ctx) * 1.4
    if ctx.face in ("front", "back", "west", "east") and ctx.w >= 3 and ctx.s == ctx.w // 3:
        v += 0.18
    return pick(ctx.pal["steel"], v)


# =============================================================================================
# Scheiben: Zahnräder, Zifferblätter, Linsen
# =============================================================================================

def plane(ctx: Ctx) -> tuple[float, float, float]:
    """Lage des Texels auf einer flachen Scheibe: (u, v, Halbmesser) – u, v von der Mitte aus (v nach oben bzw. nach vorn positiv).
    Die Scheibe liegt quer zu ihrer dünnsten Achse."""
    ox, oy, oz = ctx.cube.origin
    sx, sy, sz = ctx.cube.size
    lx, ly, lz = ctx.local
    thin = min(range(3), key=lambda i: (sx, sy, sz)[i])
    if thin == 0:                                          # Ebene z–y (quer zu x)
        cz = oz + sz / 2.0
        u = (lz - cz) * (1.0 if ctx.lface == "east" else -1.0)
        return u, oy + sy / 2.0 - ly, min(sy, sz) / 2.0
    if thin == 1:                                          # waagerecht (Ebene x–z)
        cx = ox + sx / 2.0
        cz = oz + sz / 2.0
        return lx - cx, cz - lz, min(sx, sz) / 2.0
    cx = ox + sx / 2.0                                     # Ebene x–y (quer zu z)
    u = (lx - cx) * (1.0 if ctx.lface == "front" else -1.0)
    return u, oy + sy / 2.0 - ly, min(sx, sy) / 2.0


def gear(ctx: Ctx, teeth: int = 10, holes: int = 4, hub: str | None = "amber", root_k: float = 0.8):
    """Ein Zahnrad: Zähne außen, ein Kranz, Speichen mit Fenstern dazwischen, die Nabe (glühend, wenn {hub} gegeben). None =
    durchsichtig (außerhalb oder in einem Fenster)."""
    u, v, R = plane(ctx)
    r = math.hypot(u, v)
    a = math.atan2(v, u)
    if r > R:
        return None
    root = R * root_k
    if r > root:
        k = (a / (2.0 * math.pi) * teeth) % 1.0
        width = 0.5 - (r - root) / (R - root) * 0.18
        if abs(k - 0.5) > width / 2.0 + 0.04:
            return None
    if holes and R * 0.32 < r < R * 0.6:
        k = (a / (2.0 * math.pi) * holes) % 1.0
        if 0.2 < k < 0.8:
            return None
    if r < R * 0.2:
        if hub is not None:
            col = pick(ctx.pal[hub], 0.82 - r / (R * 0.2) * 0.25)
            ctx.glow = col
            return col
        return pick(ctx.pal["brass"], 0.7 - r / R)
    shade = 0.62 if r > root else 0.5 if r > R * 0.6 else 0.56
    if abs(r - root) < R * 0.07 or abs(r - R * 0.6) < R * 0.06:
        shade -= 0.12
    if ctx.lface in ("back", "west", "bottom"):
        shade -= 0.08
    shade += 0.08 if v > 0 else -0.04
    return pick(ctx.pal["brass"] if r > R * 0.6 else ctx.pal["bronze"], shade)


def dial(ctx: Ctx, glow_marks: bool = True):
    """Ein Zifferblatt: Lünette aus Bronze, Email mit Minutenring und zwölf Stundenmarken (die vier Hauptstunden aus leuchtendem
    Bernstein), in der Mitte feine wellige Ringe."""
    u, v, R = plane(ctx)
    r = math.hypot(u, v)
    if r > R:
        return None
    k = r / R
    a = math.atan2(u, v)
    if k > 0.88:
        knurl = (int(a * 40) % 2) * 0.08
        return pick(ctx.pal["bronze"], 0.62 + knurl + (0.12 if v > 0 else -0.06))
    if k > 0.83:
        return pick(ctx.pal["bronze"], 0.3)
    hour = a / (2.0 * math.pi) * 12.0
    nearest = round(hour)
    off = abs(hour - nearest) * 2.0 * math.pi / 12.0 * r
    main = nearest % 3 == 0
    if 0.6 < k <= 0.83:
        if off < (0.55 if main else 0.32) and k > 0.64:
            if main and glow_marks:
                col = pick(ctx.pal["amber"], 0.75)
                ctx.glow = col
                return col
            return pick(ctx.pal["ink"], 0.4)
        return pick(ctx.pal["enamel"], 0.72 + (0.05 if v > 0 else 0.0))
    if 0.58 < k <= 0.6:
        return pick(ctx.pal["ink"], 0.5)
    if k < 0.12:
        return pick(ctx.pal["brass"], 0.7)
    wave = math.sin(k * 40.0 + math.sin(a * 12.0) * 1.2)
    return pick(ctx.pal["enamel"], 0.6 + wave * 0.06 + (0.06 if v > 0 else 0.0))


def lens(ctx: Ctx, key: str = "amber", rim: float = 0.78):
    """Eine glühende Linse in einem Messingring (Augen, Lampen, Lupen)."""
    u, v, R = plane(ctx)
    r = math.hypot(u, v)
    if r > R:
        return None
    if r > R * rim:
        return pick(ctx.pal["brass"], 0.72 - (r - R * rim) / (R * (1.0 - rim)) * 0.3 + (0.08 if v > 0 else 0.0))
    shine = 0.12 if u - v < -R * 0.4 else 0.0
    col = pick(ctx.pal[key], 0.5 + (1.0 - r / (R * rim)) * 0.4 + shine)
    ctx.glow = col
    return col


def hand(ctx: Ctx):
    """Ein gebläuter Zeiger (schmal, zur Spitze hin heller)."""
    return pick(ctx.pal["blued"], 0.45 + (1.0 - rel_y(ctx)) * 0.35)


def glowing(ctx: Ctx, col, k: float = 1.0):
    ctx.glow = col if k >= 1.0 else mix((0, 0, 0, 255), col, k)
    return col
