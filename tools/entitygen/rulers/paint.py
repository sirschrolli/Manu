"""
Maler für die Herrscher (seit 2.0): Harnisch mit Kanten, Nieten und Gravur, schwerer Stoff mit Falten und Borten, Pelz, Haar,
Haut, Leder, Federn. Alles rechnet in Modelleinheiten (unabhängig von der Feinheit der Textur); die Schatten in den Fugen kommen
später dazu (stage.bake).
"""
from __future__ import annotations

import math

from ..paint import Ctx, hash01, hexc, mix, noise3, pick, shade

SIDES = ("front", "back", "west", "east")


def stops(*colors: str) -> list:
    """Handverlesene Tonleiter (dunkel → hell)."""
    return [hexc(c) for c in colors]


def tone(ramp: list, v: float):
    """Wie pick, aber zwischen den Stufen weich (halbe Stufe Übergang): ruhige Flächen ohne Bänder."""
    v = max(0.0, min(0.9999, v)) * (len(ramp) - 1)
    i = int(v)
    f = v - i
    f = 0.0 if f < 0.25 else 1.0 if f > 0.75 else (f - 0.25) * 2.0
    return mix(ramp[i], ramp[min(i + 1, len(ramp) - 1)], f)


def n3(ctx: Ctx, sx: float, sy: float, sz: float, seed: int) -> float:
    """Weiches Rauschen −0,5 … 0,5 am Ort im Modell."""
    x, y, z = ctx.world
    return noise3(x * sx, y * sy, z * sz, seed) - 0.5


def grain(ctx: Ctx, seed: int = 0) -> float:
    return hash01(ctx.u, ctx.v, seed) - 0.5


class Pos:
    """Wo auf der Fläche: u, v (0…1), Abstände zu den Kanten in Einheiten, Breite und Höhe in Einheiten."""
    __slots__ = ("u", "v", "l", "r", "t", "b", "w", "h", "px", "s", "q")

    def __init__(self, ctx: Ctx):
        res = ctx.params.get("res", 2)
        self.px = 1.0 / res
        self.w, self.h = ctx.w / res, ctx.h / res
        self.s, self.q = ctx.s, ctx.t
        self.u, self.v = (ctx.s + 0.5) / max(ctx.w, 1), (ctx.t + 0.5) / max(ctx.h, 1)
        self.l, self.r = ctx.s / res, (ctx.w - 1 - ctx.s) / res
        self.t, self.b = ctx.t / res, (ctx.h - 1 - ctx.t) / res

    def edge(self) -> float:
        return min(self.l, self.r, self.t, self.b)


def curve(p: Pos, face: str, amount: float) -> float:
    """Rundung: links von der Mitte heller, zu den Rändern dunkler (Licht von oben links)."""
    if face == "top":
        return amount * 0.5
    if face == "bottom":
        return -amount * 0.9
    x = (p.u - 0.42) / 0.58
    return amount * (0.55 - 1.25 * x * x)


# =============================================================================================
# Metall
# =============================================================================================

def plate(key: str = "steel", trim: str | None = "gold", base: float = 0.5, rim: float = 0.5, rnd: float = 0.16, grad: float = 0.16,
          rivets: float = 0.0, ridge: bool = False, engrave=None, engrave_key: str | None = None, scratch: float = 0.012,
          trim_sides: str = "ltrb", worn: float = 0.35, seed: int = 11):
    """Eine Harnischplatte: gerundet, mit Kante aus ``trim``, dunkler Fuge daneben, Nieten, Kratzern und blank gescheuerten Rändern.
    ``engrave(p, ctx)`` gibt 0…1 zurück (Gravur; mit ``engrave_key`` in dieser Farbe eingelegt, sonst dunkel mit hellem Grat)."""

    def paint(ctx: Ctx):
        p = Pos(ctx)
        f = ctx.face
        pal = ctx.pal
        v = base + curve(p, f, rnd) + (0.5 - p.v) * grad * (1.0 if f in SIDES else 0.0)
        v += n3(ctx, 0.35, 0.35, 0.35, seed) * 0.12 + n3(ctx, 2.2, 0.35, 2.2, seed + 1) * 0.05
        lim = min(p.w, p.h)
        sides = trim_sides if f in SIDES else "ltrb"
        d = 99.0
        for k, e in (("l", p.l), ("r", p.r), ("t", p.t), ("b", p.b)):
            if k in sides:
                d = min(d, e)
        if trim and rim > 0 and d < rim - 1e-6 and lim > rim * 3.2:
            t = 0.52 + (0.16 if p.t < p.px or p.l < p.px else 0.0) - (0.16 if p.b < p.px or p.r < p.px else 0.0)
            t += curve(p, f, 0.10) + n3(ctx, 0.8, 0.8, 0.8, seed + 2) * 0.18 + grain(ctx, seed) * 0.05
            return tone(pal[trim], t)
        if trim and rim > 0 and rim - 1e-6 <= d < rim + p.px - 1e-6 and lim > rim * 3.2:
            v -= 0.17                                                        # die Fuge neben der Kante
        if ridge and f == "front" and abs(p.u - 0.5) < 0.5 * p.px / p.w * 1.01:
            v += 0.2
        elif ridge and f == "front":
            v += 0.07 if p.u < 0.5 else -0.09
        if rivets and d < 90 and lim > 2.0:
            q = rim + p.px * 1.5
            along = ctx.s * p.px if (p.t < q + p.px and p.t >= q - 1e-6) or (p.b < q + p.px and p.b >= q - 1e-6) else None
            if along is None and ((p.l < q + p.px and p.l >= q - 1e-6) or (p.r < q + p.px and p.r >= q - 1e-6)):
                along = ctx.t * p.px
            if along is not None:
                k = (along - q) % rivets
                if k < p.px * 0.99:
                    return tone(pal[trim or key], 0.8 if (ctx.s + ctx.t) % 2 == 0 else 0.66)
        if engrave is not None:
            e = engrave(p, ctx)
            if e and e > 0:
                if engrave_key:
                    return mix(tone(pal[key], v), tone(pal[engrave_key], 0.55 + curve(p, f, 0.14) + grain(ctx, seed + 5) * 0.08), min(1.0, e))
                v -= 0.24 * e
            elif e and e < 0:
                v += 0.14 * -e
        if worn and (p.t < p.px or p.l < p.px) and not (trim and rim > 0):
            v += worn * 0.35 * (0.6 + hash01(ctx.u // 3, ctx.v // 3, seed))
        if worn and (p.b < p.px or p.r < p.px) and not (trim and rim > 0):
            v -= worn * 0.3
        if scratch and hash01((ctx.u + ctx.v) // 2, (ctx.u - ctx.v) // 5, seed + 7) > 1.0 - scratch * 3 and grain(ctx, seed + 8) > -0.2:
            v += 0.13
        v += grain(ctx, seed + 9) * 0.035
        return tone(pal[key], v)

    return paint


def band(key: str = "gold", base: float = 0.55, motif=None, motif_key: str = "steel", rnd: float = 0.18, seed: int = 21):
    """Ein Reif oder Beschlag: oben hell, unten dunkel, dazwischen ein Muster (``motif(p, ctx)`` → 0…1)."""

    def paint(ctx: Ctx):
        p = Pos(ctx)
        v = base + curve(p, ctx.face, rnd) + n3(ctx, 0.6, 0.6, 0.6, seed) * 0.14 + grain(ctx, seed) * 0.05
        if ctx.face in SIDES and p.h > p.px * 2:
            if p.t < p.px:
                v += 0.2
            elif p.b < p.px:
                v -= 0.22
        if motif is not None:
            m = motif(p, ctx)
            if m:
                return mix(tone(ctx.pal[key], v), tone(ctx.pal[motif_key], 0.55 + curve(p, ctx.face, 0.1)), min(1.0, abs(m)))
        return tone(ctx.pal[key], v)

    return paint


def mail(key: str = "mail", base: float = 0.42, seed: int = 31):
    """Kettengeflecht: versetzte Reihen kleiner Ringe mit Glanz auf der Rundung."""

    def paint(ctx: Ctx):
        p = Pos(ctx)
        row = ctx.t
        k = (ctx.s + (row % 2)) % 2
        v = base + (0.17 if k == 0 else -0.12) + curve(p, ctx.face, 0.16) + n3(ctx, 0.5, 0.5, 0.5, seed) * 0.14 + grain(ctx, seed) * 0.07
        return tone(ctx.pal[key], v)

    return paint


def gem(key: str, glow: float = 0.0):
    """Ein geschliffener Stein: heller Lichtpunkt oben links, dunkler Grund, Schimmer unten rechts."""

    def paint(ctx: Ctx):
        p = Pos(ctx)
        d = p.u * 0.6 + p.v
        v = 0.78 - abs(d - 0.45) * 0.75
        if ctx.s == 0 and ctx.t == 0:
            v = 1.0
        if p.u > 0.6 and p.v > 0.6:
            v += 0.2
        col = tone(ctx.pal[key], v)
        if glow:
            ctx.glow = tone(ctx.pal[key], min(1.0, v * glow + 0.2))
        return col

    return paint


# =============================================================================================
# Stoff, Leder, Pelz, Haar, Federn, Haut
# =============================================================================================

def folds(ctx: Ctx, width: float = 2.4, seed: int = 41) -> float:
    """Faltenwurf −1 … 1: senkrechte Falten, die nach unten breiter werden und wandern."""
    x, y, z = ctx.world
    a = x if ctx.face in ("front", "back", "top", "bottom") else z
    warp = noise3(a * 0.18, y * 0.10, 3.3, seed) * 5.0
    k = math.sin((a + warp) / width * math.tau * 0.5 + y * 0.05)
    k2 = math.sin((a * 1.7 - warp * 0.8) / width * math.tau * 0.5 + 1.3)
    return 0.72 * k + 0.28 * k2


def cloth(key: str = "cloth", base: float = 0.45, fold: float = 0.13, width: float = 2.4, hem=None, pattern=None, pattern_key: str = "gold",
          grad: float = 0.12, rnd: float = 0.08, torn: float = 0.0, weave: float = 0.03, seed: int = 41):
    """Schwerer Stoff. ``hem``: Liste (Seiten "b"/"lr"/…, Breite, Farbe, Ton) für Borten; ``pattern(p, ctx)`` 0…1 legt ein Muster ein;
    ``torn``: im zweiten Teil des Kampfs ausgefranst (unten fehlen so viele Einheiten)."""

    def paint(ctx: Ctx):
        p = Pos(ctx)
        f = ctx.face
        fo = folds(ctx, width, seed) if f in SIDES else 0.0
        if torn and ctx.params.get("broken") and f in SIDES:
            x, y, z = ctx.world
            a = x if f in ("front", "back") else z
            bite = torn * (0.25 + 0.9 * abs(noise3(a * 0.55, 1.7, 2.2, seed + 50) - 0.2) + 0.5 * hash01(int(math.floor(a * 1.0)), seed + 51))
            if p.b < bite:
                return None
        v = base + fo * fold + curve(p, f, rnd) + (0.5 - p.v) * grad * (1.0 if f in SIDES else 0.3)
        v += n3(ctx, 0.4, 0.25, 0.4, seed + 1) * 0.1 + ((ctx.s + ctx.t) % 2 - 0.5) * weave + grain(ctx, seed) * 0.03
        for sides, width_, k, ton in hem or ():
            d = min([e for s, e in (("l", p.l), ("r", p.r), ("t", p.t), ("b", p.b)) if s in sides] or [99.0])
            if d < width_ - 1e-6 and f in SIDES:
                t = ton + fo * fold * 0.9 + grain(ctx, seed + 3) * 0.06
                if d < p.px:
                    t -= 0.1
                elif d >= width_ - p.px - 1e-6:
                    t += 0.12
                return tone(ctx.pal[k], t)
        if pattern is not None and f in SIDES:
            m = pattern(p, ctx)
            if m:
                return mix(tone(ctx.pal[key], v), tone(ctx.pal[pattern_key], 0.55 + fo * fold + grain(ctx, seed + 4) * 0.06), min(1.0, abs(m)))
        return tone(ctx.pal[key], v)

    return paint


def leather(key: str = "leather", base: float = 0.45, stitch: str | None = None, studs: float = 0.0, stud_key: str = "steel", seed: int = 61):
    """Leder: matt, narbig, dunkle Ränder; auf Wunsch eine Naht (``stitch``: Seiten) oder Nieten im Abstand ``studs``."""

    def paint(ctx: Ctx):
        p = Pos(ctx)
        v = base + curve(p, ctx.face, 0.13) + n3(ctx, 0.9, 0.9, 0.9, seed) * 0.2 + grain(ctx, seed) * 0.08
        if p.edge() < p.px:
            v -= 0.1
        if stitch:
            d = min([e for s, e in (("l", p.l), ("r", p.r), ("t", p.t), ("b", p.b)) if s in stitch])
            if p.px <= d < 2 * p.px and (ctx.s + ctx.t) % 3 != 0:
                v += 0.22
        if studs and ctx.face in SIDES and p.h >= 1.0:
            k = (p.s * p.px + 0.25) % studs
            if k < 2 * p.px - 1e-6 and abs(p.v - 0.5) < 1.01 * p.px / p.h:
                return tone(ctx.pal[stud_key], 0.85 if k < p.px and p.v < 0.5 else 0.6)
        return tone(ctx.pal[key], v)

    return paint


def fur(key: str = "fur", tip: str | None = None, base: float = 0.5, length: float = 2.2, seed: int = 71, spots: str | None = None):
    """Pelz: versetzte Büschel mit hellen Spitzen und dunklem Grund; ``spots``: Schwänzchen (Hermelin)."""

    def paint(ctx: Ctx):
        x, y, z = ctx.world
        f = ctx.face
        a = x if f in ("front", "back", "top", "bottom") else z
        y2 = z if f in ("top", "bottom") else y
        col = math.floor(a * 1.0)
        off = hash01(col, seed) * length
        k = ((y2 + off) / length) % 1.0
        row = math.floor((y2 + off) / length)
        v = base + (k - 0.5) * 0.42 + (hash01(col, row, seed + 1) - 0.5) * 0.26 + (hash01(math.floor(a * 2), row, seed + 2) - 0.5) * 0.12
        v += {"top": 0.08, "bottom": -0.22}.get(f, 0.0) + n3(ctx, 0.3, 0.3, 0.3, seed + 3) * 0.16
        if spots:
            cx, cy = math.floor(a / 3.0 + (math.floor(y2 / 2.6) % 2) * 0.5), math.floor(y2 / 2.6)
            fx = (a / 3.0 + (cy % 2) * 0.5) % 1.0 * 3.0
            fy = (y2 / 2.6) % 1.0 * 2.6
            if abs(fx - 1.5) < 0.5 and 0.7 < fy < 2.0 and hash01(cx, cy, seed + 4) > 0.25:
                return tone(ctx.pal[spots], 0.25 + (fy - 0.7) * 0.15)
        if tip and k > 0.72:
            return tone(ctx.pal[tip], v + 0.05)
        return tone(ctx.pal[key], v)

    return paint


def hair(key: str = "hair", base: float = 0.45, shine: float = 0.0, seed: int = 81, wave: float = 0.6, streak: str | None = None,
         streak_at=None):
    """Haar: Strähnen nach unten, je eigene Helligkeit, ein Glanzband in Höhe ``shine`` (Anteil der Fläche; 0: keins)."""

    def paint(ctx: Ctx):
        x, y, z = ctx.world
        p = Pos(ctx)
        f = ctx.face
        a = (x if f in ("front", "back", "top", "bottom") else z) + math.sin(y * 0.45 + z * 0.2) * wave
        col = math.floor(a * 1.35)
        fine = math.floor(a * 2.0)
        v = base + (hash01(col, seed) - 0.5) * 0.32 + (hash01(fine, math.floor(y * 0.33 + hash01(fine, seed) * 3), seed + 1) - 0.5) * 0.18
        v += {"top": 0.1, "bottom": -0.25}.get(f, 0.0) + (0.5 - p.v) * 0.1
        if shine and f in SIDES:
            d = abs(p.v - shine + (hash01(col, seed + 2) - 0.5) * 0.08)
            if d < 0.09:
                v += 0.2 * (1 - d / 0.09)
        k = key
        if streak and streak_at is not None and streak_at(ctx):
            k = streak
        return tone(ctx.pal[k], v)

    return paint


def feathers(key: str = "feather", sheen: str | None = None, base: float = 0.42, row: float = 2.0, width: float = 1.5, seed: int = 91, dirn: int = 1):
    """Gefieder: überlappende Reihen mit hellem Saum, dunklem Kiel und (bei ``sheen``) farbigem Schimmer."""

    def paint(ctx: Ctx):
        x, y, z = ctx.world
        f = ctx.face
        a = x if f in ("front", "back", "top", "bottom") else z
        b = (z if f in ("top", "bottom") else y) * dirn
        r = math.floor(b / row)
        a2 = a / width + (r % 2) * 0.5
        c = math.floor(a2)
        fu, fv = a2 - c - 0.5, (b / row) % 1.0
        rim = fv + abs(fu) * abs(fu) * 1.6
        v = base + (hash01(c, r, seed) - 0.5) * 0.2 + fv * 0.12 + {"top": 0.08, "bottom": -0.15}.get(f, 0.0) + grain(ctx, seed) * 0.04
        if rim > 0.98:
            v -= 0.22
        elif rim > 0.74:
            v += 0.16
        if abs(fu) < 0.14 and fv < 0.8:
            v -= 0.1
        col = tone(ctx.pal[key], v)
        if sheen and hash01(c, r, seed + 5) > 0.45 and 0.25 < fv < 0.75:
            col = mix(col, tone(ctx.pal[sheen], 0.5 + fv * 0.3), 0.38)
        return col

    return paint


def skin(key: str = "skin", base: float = 0.55, seed: int = 101):
    def paint(ctx: Ctx):
        p = Pos(ctx)
        v = base + curve(p, ctx.face, 0.1) + (0.5 - p.v) * 0.1 + n3(ctx, 0.7, 0.7, 0.7, seed) * 0.1 + grain(ctx, seed) * 0.03
        return tone(ctx.pal[key], v)

    return paint


def wood(key: str = "wood", base: float = 0.45, seed: int = 111):
    def paint(ctx: Ctx):
        x, y, z = ctx.local
        a = x if ctx.face in ("front", "back") else z
        v = base + math.sin(y * 1.1 + noise3(a, y * 0.3, 0, seed) * 6) * 0.06 + (hash01(math.floor(a * 2), math.floor(y * 0.4), seed) - 0.5) * 0.2
        v += {"west": 0.03, "east": -0.06, "back": -0.05}.get(ctx.face, 0.05) + grain(ctx, seed) * 0.05
        return tone(ctx.pal[key], v)

    return paint


# =============================================================================================
# Bilder aus Zeichen
# =============================================================================================

def stamp(art, colors: dict, box=(0.0, 0.0, 1.0, 1.0), under=None):
    """Malt eine Zeichnung (Zeilen aus Zeichen) in den Ausschnitt ``box`` (u0, v0, u1, v1) der Fläche. ``colors``: Zeichen →
    (Tonleiter, Ton) oder Funktion(ctx, p) → Farbe; alles andere malt ``under``."""
    rows = [r for r in art]
    h, w = len(rows), max(len(r) for r in rows)
    u0, v0, u1, v1 = box

    def paint(ctx: Ctx):
        p = Pos(ctx)
        a, b = (p.u - u0) / (u1 - u0), (p.v - v0) / (v1 - v0)
        if 0 <= a < 1 and 0 <= b < 1:
            row = rows[int(b * h)]
            i = int(a * w)
            ch = row[i] if i < len(row) else "."
            c = colors.get(ch)
            if c is not None:
                if callable(c):
                    return c(ctx, p)
                k, t = c
                return tone(ctx.pal[k], t + curve(p, ctx.face, 0.06) + grain(ctx, 7) * 0.05)
        return under(ctx) if under is not None else None

    return paint


def by_face(**kw):
    """Je Seite ein eigener Maler (``other`` für den Rest)."""
    other = kw.pop("other")

    def paint(ctx: Ctx):
        return kw.get(ctx.face, other)(ctx)

    return paint


def cracked(under, amount: float = 1.0, dark: str = "steel", seed: int = 131):
    """Im zweiten Teil des Kampfs: Sprünge und Beulen in der Platte."""

    def paint(ctx: Ctx):
        col = under(ctx)
        if col is None or not ctx.params.get("broken"):
            return col
        x, y, z = ctx.world
        a = noise3(x * 0.42 + 9, y * 0.42, z * 0.42, seed) - 0.5
        b = noise3(x * 0.95, y * 0.95 + 4, z * 0.95, seed + 1) - 0.5
        if abs(a) < 0.022 * amount or abs(b) < 0.012 * amount:
            return shade(col, 0.32)
        if abs(a) < 0.045 * amount:
            return shade(col, 1.22)
        if noise3(x * 0.3, y * 0.3, z * 0.3, seed + 2) > 0.66:
            col = shade(col, 0.8)
        return col

    return paint
