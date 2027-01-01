"""
Bemalung der Truppen (seit 2.0): kodiert wie bei den kleineren Herrschern (siehe lords.py) – im Bild steht je Bildpunkt nur, welche
Tonleiter an welcher Stelle liegt; die Farben des Reichs, sein Stahl, Leder und Tuch kommen erst im Spiel dazu (TroopTextures.java).
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from ..geometry import Model, face_rects
from ..paint import Ctx, hash01, mix, noise3, paint_model
from ..stage import occlusion
from . import lords, truppen, waffen
from . import paint as P
from .knight import OUTLINE
from .lords import CREST, CodeRamp, _r, crest
from .paint import tone

#: schlichtes Tuch: Steppröcke, Hosen, Roben
CLOTHS = {
    "grey": _r("#141518", "#26282d", "#3d4046", "#585c63", "#787c84", "#9ea2a9", "#c9ccd1"),
    "brown": _r("#17100a", "#2d2015", "#483524", "#665037", "#87704f", "#ab9474", "#d3c1a5"),
    "ochre": _r("#241a08", "#463410", "#6c521c", "#93742e", "#b8984c", "#d8bd7c", "#f0deb2"),
    "moss": _r("#0e130b", "#1d2616", "#313d25", "#4a5837", "#69784f", "#8f9d73", "#bcc6a4"),
    "night": _r("#090b12", "#141823", "#232938", "#363e52", "#505a72", "#76819a", "#a9b2c6"),
    "wine": _r("#17080b", "#2d1117", "#491e26", "#683038", "#894a50", "#ad7275", "#d5a8a6"),
}
#: was das Reich bestimmt
CHOICES = {"field": lords.DYES, "charge": lords.DYES, "border": lords.DYES, "trim": lords.TRIMS, "steel": lords.STEELS, "leather": lords.LEATHERS, "hide": lords.LEATHERS,
           "fur": lords.FURS, "cloth": CLOTHS, "gem": lords.GEMS}
#: was die Leute bestimmen
PEOPLE = {"skin": lords.SKINS, "hair": lords.HAIRS, "eye": lords.EYES}
FIXED = {k: lords.FIXED[k] for k in ("under", "linen", "tail", "blade", "wood", "blood", "mail", "bone", "glass", "pearl")} | {
    "dark": _r("#050506", "#0c0c0f", "#16161b", "#222229", "#32323b", "#474752", "#656572"),
    "fire": _r("#5c1404", "#a5300a", "#e05a12", "#f98d24", "#ffbd4a", "#ffe28c", "#fffbe0"),
    "clay": _r("#2a120a", "#4d2414", "#743a21", "#9b5433", "#bd744d", "#d99d78", "#f1ccb0"),
    "herb": _r("#0a1408", "#172a11", "#28451c", "#3d652b", "#5b8a42", "#87b268", "#bcd9a2"),
    "scale": _r("#12070a", "#281016", "#451b21", "#672c2f", "#8b4742", "#b06d5f", "#d8a48f"),
    "white": _r("#5d626c", "#8a909a", "#b3b8c0", "#d4d7dc", "#ebedf0", "#f8f9fa", "#ffffff"),
    # (neue nur hinten anhängen: In den Bildern steht die Nummer)
    "rot": _r("#2c0406", "#5a0b10", "#8e161a", "#c02a26", "#e04c3c", "#f08068", "#fac0ac"),
    "gelb": _r("#4a2c04", "#7c4e08", "#b47a10", "#e0a820", "#f6ca3c", "#fde27a", "#fff6c8"),
    "blau": _r("#0a1238", "#16246a", "#253c9c", "#3a5cc8", "#5c82e4", "#90acf2", "#cbdafb"),
    "jute": _r("#241808", "#443116", "#6a5028", "#8f7140", "#b2945e", "#d0b684", "#ead9b2"),
}
KEYS = tuple(CHOICES) + tuple(PEOPLE) + tuple(FIXED)
CODED = {k: CodeRamp(i) for i, k in enumerate(KEYS)}


def ramps(key: str) -> dict | None:
    return CHOICES.get(key) or PEOPLE.get(key)


# =============================================================================================
# Maler
# =============================================================================================

def _along(ctx: Ctx) -> tuple[float, float]:
    x, y, z = ctx.world
    return (x if ctx.face in ("front", "back", "top", "bottom") else z), (z if ctx.face in ("top", "bottom") else y)


def quilt(key: str = "cloth", base: float = 0.50):
    """Gesteppt: Wülste mit tiefen Nähten, je Kammer eine leichte Rundung."""
    def paint(ctx: Ctx):
        a, b = _along(ctx)
        p = P.Pos(ctx)
        k = (a + 80.4) % 1.6
        v = base + P.curve(p, ctx.face, 0.10) + (0.5 - p.v) * 0.08 + P.grain(ctx, 51) * 0.05 + P.n3(ctx, 0.6, 0.3, 0.6, 52) * 0.08
        v += -0.21 if k < 0.45 else 0.07 if 0.7 < k < 1.2 else 0.0
        if k < 0.45 and int((b + 50) * 2) % 3 == 0:
            v += 0.12
        return tone(ctx.pal[key], v)
    return paint


def brigantine(ctx: Ctx):
    a, b = _along(ctx)
    p = P.Pos(ctx)
    k, q = (a + 50) % 2.0, (b + 50) % 1.5
    v = 0.44 + P.curve(p, ctx.face, 0.12) + P.grain(ctx, 41) * 0.05 + (0.06 if q < 0.5 else -0.06 if q > 1.0 else 0.0)
    if ctx.face in P.SIDES and k < 0.99 and 0.5 <= q < 1.0:
        return tone(ctx.pal["trim"], 0.78 if k < 0.5 else 0.56)
    return tone(ctx.pal["field"], v)


def slashes(vertical: bool = True, bulge: float = 0.12, width: float = 2.0, long: float = 4.6):
    """Geschlitzt: Streifen in beiden Farben des Wappens, aus den Schlitzen quillt helles Futter."""
    def paint(ctx: Ctx):
        a, b = _along(ctx)
        if not vertical:
            a, b = b, a
        p = P.Pos(ctx)
        i = math.floor((a + 65) / width)
        u = ((a + 65) / width) % 1.0
        row = ((b + 60) / long + (i % 2) * 0.5) % 1.0
        v = 0.50 + P.curve(p, ctx.face, bulge) + (0.5 - abs(p.v - 0.45)) * 0.14 + math.sin(u * math.pi) * 0.10 - 0.05 + P.grain(ctx, 42) * 0.04
        gap = 0.24 * max(0.0, 1.0 - (abs(row - 0.5) / 0.32) ** 2)
        if ctx.face in P.SIDES and abs(u - 0.5) < gap:
            return tone(ctx.pal["linen"], 0.70 - abs(u - 0.5) * 0.6 + (0.5 - row) * 0.3)
        if ctx.face in P.SIDES and abs(u - 0.5) < gap + 0.13 and gap > 0:
            v -= 0.16
        if u < 0.13:
            v -= 0.16
        return tone(ctx.pal["field" if i % 2 == 0 else "charge"], v)
    return paint


def stripes(first: str, second: str, width: float = 1.2, base: float = 0.48):
    def paint(ctx: Ctx):
        a, b = _along(ctx)
        p = P.Pos(ctx)
        i = math.floor((a + 60) / width)
        v = base + P.curve(p, ctx.face, 0.12) + (0.5 - p.v) * 0.08 + P.grain(ctx, 43) * 0.05
        return tone(ctx.pal[first if i % 2 else second], v)
    return paint


def halves(base: float = 0.48, hem=None, fold: float = 0.13):
    """Links und rechts in den vertauschten Farben des Wappens."""
    a, b = P.cloth("field", base, fold, 2.1, hem=hem), P.cloth("charge", base + 0.02, fold, 2.1, hem=hem)

    def paint(ctx: Ctx):
        x = ctx.world[0]
        return (a if (x < 0) == (ctx.face != "back") else b)(ctx)
    return paint


def coat(key: str, base: float, hem: str = "", seed: int = 43):
    """Weiches Leder mit Falten, auf Wunsch mit Borte."""
    lea = P.leather(key, base)

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        col = lea(ctx)
        if ctx.face in P.SIDES:
            col = col.lit(1.0 + P.folds(ctx, 2.2, seed) * 0.10) if hasattr(col, "lit") else col
            d = min([e for s, e in (("l", p.l), ("r", p.r), ("t", p.t), ("b", p.b)) if s in hem] or [99.0])
            if d < 0.5 - 1e-6:
                return tone(ctx.pal["field"], 0.52 + P.grain(ctx, 44) * 0.06)
        return col
    return paint


def ragged(key: str, base: float, bite: float = 2.6):
    """Tuch mit zerrissenem Saum."""
    cl = P.cloth(key, base, 0.14, 2.0)

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        a, _ = _along(ctx)
        if ctx.face in P.SIDES and p.b < bite * (0.15 + 0.9 * abs(noise3(a * 0.6, 1.7, 2.2, 95) - 0.2) + 0.5 * hash01(int(math.floor(a)), 96)):
            return None
        return cl(ctx)
    return paint


def scales(ctx: Ctx):
    """Drachenschuppen: große, spitze Schuppen mit Kiel."""
    a, b = _along(ctx)
    r = math.floor(b / 1.5)
    a2 = a / 1.5 + (r % 2) * 0.5
    c = math.floor(a2)
    fu, fv = a2 - c - 0.5, (b / 1.5) % 1.0
    p = P.Pos(ctx)
    v = 0.44 + (hash01(c, r, 7) - 0.5) * 0.18 + fv * 0.14 + P.curve(p, ctx.face, 0.12) + P.grain(ctx, 8) * 0.04
    rim = fv + abs(fu) * 1.1
    if rim > 1.05:
        v -= 0.26
    elif rim > 0.80:
        v += 0.18
    if abs(fu) < 0.13 and 0.15 < fv < 0.8:
        v += 0.10
    return tone(ctx.pal["scale"], v)


def tooth(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.62 + P.curve(p, ctx.face, 0.16) + (0.07 if ctx.t % 3 == 0 else 0.0) - (p.v - 0.5) * 0.2 + P.grain(ctx, 63) * 0.05
    return tone(ctx.pal["bone"], v)


def horn(ctx: Ctx):
    p = P.Pos(ctx)
    y = ctx.local[1]
    v = 0.48 + P.curve(p, ctx.face, 0.16) + (0.12 if (y * 2.2) % 2.0 < 0.7 else -0.04) + P.grain(ctx, 64) * 0.05
    return tone(ctx.pal["bone"], v)


def strip(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.42 + P.curve(p, ctx.face, 0.12) + (0.5 - p.v) * 0.12 + P.n3(ctx, 0.9, 0.9, 0.9, 61) * 0.18 + P.grain(ctx, 62) * 0.07
    if p.l < p.px or p.r < p.px:
        v -= 0.14
    if ctx.face in P.SIDES and abs(p.u - 0.5) * p.w < 0.5 and 0.5 < p.b < 1.5:
        return tone(ctx.pal["trim"], 0.7 if p.b > 1.0 else 0.5)
    return tone(ctx.pal["leather"], v)


def rope(ctx: Ctx):
    k = (ctx.s + ctx.t) % 3 if ctx.face in P.SIDES else 1
    return tone(ctx.pal["linen"], 0.40 + (0.16 if k == 0 else -0.12 if k == 2 else 0.04) + P.grain(ctx, 21) * 0.05)


def eyes_visor(slit: float = 0.30, wide: float = 0.34):
    """Ein geschlossenes Visier mit zwei dunklen Sehschlitzen."""
    base = P.plate("steel", None, 0.50, rnd=0.2, worn=0.5)

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        if ctx.face == "front" and abs(p.v - slit) < 0.55 / max(1.0, p.h) and 0.12 < abs(p.u - 0.5) < 0.12 + wide:
            return tone(ctx.pal["dark"], 0.10)
        if ctx.face == "front" and abs(p.v - slit) < 1.05 / max(1.0, p.h) and 0.10 < abs(p.u - 0.5) < 0.14 + wide:
            return tone(ctx.pal["trim"], 0.60 if p.v < slit else 0.42)
        return base(ctx)
    return paint


def holes(ctx: Ctx):
    col = P.plate("steel", None, 0.55, rnd=0.2, worn=0.5)(ctx)
    p = P.Pos(ctx)
    if ctx.face in ("front", "west", "east") and ctx.s % 3 == 1 and ctx.t % 3 == 1 and 0.12 < p.v < 0.9:
        return tone(ctx.pal["dark"], 0.12)
    return col


def sun_face(ctx: Ctx):
    """Das Visier der Leibgarde von Dornfels: ein goldenes Gesicht."""
    p = P.Pos(ctx)
    col = P.plate("trim", None, 0.58, rnd=0.2, worn=0.4)(ctx)
    if ctx.face == "front":
        for a in (0.27, 0.73):
            if abs(p.u - a) < 0.10 and abs(p.v - 0.36) < 0.05:
                return tone(ctx.pal["dark"], 0.10)
            if abs(p.u - a) < 0.13 and 0.24 < p.v < 0.29:
                return tone(ctx.pal["trim"], 0.86)
        if 0.36 < p.u < 0.64 and abs(p.v - 0.72) < 0.035:
            return tone(ctx.pal["dark"], 0.14)
        if 0.70 < p.v < 0.78 and 0.28 < p.u < 0.36 or 0.70 < p.v < 0.78 and 0.64 < p.u < 0.72:
            return tone(ctx.pal["trim"], 0.40)
    return col


def goggle(ctx: Ctx):
    v = 0.62 - abs(ctx.s - 0.5) * 0.2 + (0.3 if ctx.s == 0 and ctx.t == 0 else 0.0)
    return tone(ctx.pal["glass"], v)


def drum_side(ctx: Ctx):
    """Zacken in beiden Farben, dazwischen eine Linie."""
    x, y, z = ctx.local
    p = P.Pos(ctx)
    ang = math.atan2(z, x) / math.tau * 12
    k = abs((ang % 1.0) - 0.5) * 2
    t = (y + 2.9) / 5.8
    v = 0.52 + P.curve(p, ctx.face, 0.08) + P.grain(ctx, 33) * 0.05
    if abs(t - (0.12 + 0.76 * k)) < 0.09:
        return tone(ctx.pal["trim"], 0.70)
    return tone(ctx.pal["field" if t > 0.12 + 0.76 * k else "charge"], v)


def spiral(first: str = "field", second: str = "linen"):
    def paint(ctx: Ctx):
        x, y, z = ctx.local
        a = math.atan2(z, x) / math.tau
        k = (y / 5.2 + a) % 1.0
        p = P.Pos(ctx)
        v = 0.52 + P.curve(p, ctx.face, 0.12) + P.grain(ctx, 34) * 0.05
        return tone(ctx.pal[first if k < 0.5 else second], v if k < 0.5 else v + 0.08)
    return paint


def flame(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face in P.SIDES and hash01(ctx.s, ctx.t // 2, 5) > 0.45 + 0.6 * p.v:
        return None
    return tone(ctx.pal["fire"], 0.35 + 0.6 * p.v + P.grain(ctx, 6) * 0.2)


def net(ctx: Ctx):
    if (ctx.s + ctx.t) % 4 == 0 or (ctx.s - ctx.t) % 4 == 0:
        return tone(ctx.pal["linen"], 0.46 + P.grain(ctx, 7) * 0.2)
    return None


def wicker(ctx: Ctx):
    k = (ctx.s // 2 + ctx.t // 2) % 2
    return tone(ctx.pal["wood"], 0.56 + (0.12 if k else -0.12) + (0.08 if ctx.t % 2 == 0 else 0.0) + P.grain(ctx, 8) * 0.08)


def vial(key: str):
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        v = 0.62 - abs(p.u - 0.3) * 0.5 + (0.24 if ctx.s == 0 else 0.0)
        return tone(ctx.pal[key], v if p.v > 0.3 else 0.9)
    return paint


def plume(key: str):
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        d = abs(p.u - 0.5) * p.w
        v = 0.56 + (0.16 if d < p.px * 0.7 else 0.0) - d * 0.2 + (0.10 if (ctx.t + int(d * 2)) % 3 == 0 else 0.0) + (hash01(ctx.u, ctx.v // 2, 5) - 0.5) * 0.1
        return tone(ctx.pal[key], v)
    return paint


def cap_half(ctx: Ctx):
    x = ctx.world[0]
    p = P.Pos(ctx)
    v = 0.50 + P.curve(p, ctx.face, 0.12) + P.folds(ctx, 2.0, 44) * 0.08 + P.grain(ctx, 45) * 0.04
    return tone(ctx.pal["field" if x < 0 else "charge"], v)


def fangs(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face in ("bottom", "top"):
        return tone(ctx.pal["blood"], 0.12)
    big = ctx.face == "front" and (ctx.s <= 1 or ctx.s >= ctx.w - 2)
    return None if ctx.s % 3 == 2 and not big else tone(ctx.pal["bone"], 0.85 - p.v * 0.4)


FUR = P.fur("fur", None, 0.46, length=2.4)


def beast_head(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face == "front" and 0.30 < p.v < 0.62:
        for a in (0.2, 0.8):
            if abs(p.u - a) < 0.13:
                return tone(ctx.pal["tail"], 0.15) if abs(p.u - a) > 0.05 else tone(ctx.pal["fire"], 0.72)
    return FUR(ctx)


def crest_flag(shift: float, torn: bool = False):
    return crest(-5.0, 5.0, -shift, 20.0 - shift, base=0.50, fold=0.13, width=2.6, faces=("front", "back"), under=P.cloth("field", 0.42), local=True)


def links(ctx: Ctx):
    """Glieder einer goldenen Kette: breites Glied, schmale Lücke."""
    i = ctx.t % 2
    return tone(ctx.pal["trim"], (0.66 if ctx.face == "front" else 0.5) - 0.26 * i)


def writing(ctx: Ctx):
    """Eine Urkunde: Zeilen in Tinte auf Pergament, oben eine rote Zierzeile, unten bleibt Platz für das Siegel."""
    base = 0.76 + 0.05 * (hash01(ctx.u, ctx.v, 211) - 0.5)
    if ctx.face != "front" and ctx.face != "back":
        return tone(ctx.pal["linen"], 0.56)
    x, y, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    if 1 <= x < w - 1 and 1 <= y < h - 3:
        if y == 1:
            return tone(ctx.pal["blood"], 0.5) if hash01(x, y, 213) < 0.8 else tone(ctx.pal["linen"], base)
        if y % 2 == 1 and hash01(x, y, 212) < 0.74:
            return tone(ctx.pal["hide"], 0.30)
    return tone(ctx.pal["linen"], base)


def materials() -> dict:
    s = "steel"
    pl = lambda b=0.5, **kw: P.plate(s, None, b, **{**dict(rnd=0.2, worn=0.5), **kw})  # noqa: E731
    gold = lambda b=0.5, **kw: P.plate(s, "trim", b, **{**dict(rnd=0.2, worn=0.4), **kw})  # noqa: E731
    side = lambda x0: crest(-5.0 - x0, 5.0 - x0, OUTLINE[0][0], OUTLINE[0][0] + 14.0, 0.14, 0.84, base=0.52, metal=True, local=True, faces=("front",), under=P.wood("wood", 0.42))  # noqa: E731
    lea = P.leather
    return {
        # ---- Leib
        "quilt": quilt(), "quilt_collar": quilt(base=0.44), "surcoat": P.cloth("field", 0.48, 0.12, 2.3), "surcoat_low": P.cloth("field", 0.45, 0.13, 2.3),
        "surcoat_cap": P.cloth("charge", 0.5, 0.12, 1.8, hem=(("b", 0.5, "trim", 0.6),)),
        "crest_chest": crest(-3.56, 3.56, -2.26, 4.86, 0.25, 0.75, base=0.52, fold=0.06, faces=("front",), under=P.cloth("field", 0.45)),
        "shirt": P.cloth("linen", 0.58, 0.12, 1.6), "shirt_sleeve": P.cloth("linen", 0.60, 0.15, 1.4), "jerkin": coat("leather", 0.46), "jerkin_collar": lea("leather", 0.52, stitch="t"),
        "lace": lea("hide", 0.30), "strap": lea("hide", 0.38, studs=1.7, stud_key="steel"), "buckle": P.plate("trim", None, 0.58, rnd=0.2, worn=0.4), "brig": brigantine,
        "brig_band": pl(0.52), "mail": P.mail("mail"), "mail_low": P.mail("mail", 0.40), "cuirass": pl(0.5), "breast": pl(0.56, ridge=True), "gorget": pl(0.5), "trim": P.band("trim", 0.62),
        "lame": gold(0.52, trim_sides="b", rnd=0.2), "slash_v": slashes(), "slash_h": stripes("field", "charge", 1.0), "puff": slashes(bulge=0.20, width=2.2, long=5.2), "puff_band": P.band("trim", 0.55),
        "ruffle": P.cloth("linen", 0.74, 0.26, 0.9), "fur": FUR, "fur_dark": P.fur("fur", None, 0.34, length=1.6, seed=74), "trim_plate": P.plate("trim", None, 0.58, rnd=0.2, worn=0.4), "gem": P.gem("gem"),
        "robe": P.cloth("cloth", 0.44, 0.14, 2.2), "robe_front": P.cloth("field", 0.50, 0.08, 2.0, hem=(("lr", 0.5, "trim", 0.6),)), "robe_low": P.cloth("cloth", 0.42, 0.16, 2.2),
        "robe_hem": P.cloth("cloth", 0.40, 0.16, 2.2, hem=(("b", 1.0, "field", 0.5), ("b", 1.5, "trim", 0.58))), "robe_cuff": P.cloth("cloth", 0.46, 0.14, 1.6, hem=(("b", 1.0, "field", 0.52),)),
        # (der Gesandte: Samt in der zweiten Farbe seines Reichs, der Überrock in der ersten)
        "velvet": P.cloth("charge", 0.40, 0.10, 2.6), "velvet_low": P.cloth("charge", 0.38, 0.12, 2.6, hem=(("b", 0.5, "trim", 0.6),)), "coat": P.cloth("field", 0.44, 0.13, 2.6),
        "coat_low": P.cloth("field", 0.42, 0.15, 2.6), "links": links, "roll": P.cloth("field", 0.52, 0.18, 1.3), "band_end": P.cloth("field", 0.48, 0.14, 1.5, hem=(("b", 1.0, "trim", 0.6),)),
        "paper": P.cloth("linen", 0.74, 0.05, 3.0), "paper_edge": P.cloth("linen", 0.60, 0.05, 2.0), "writing": writing, "wax": P.plate("blood", None, 0.55, rnd=0.2, worn=0.3),
        "mantle": P.cloth("field", 0.46, 0.13, 2.0, hem=(("b", 0.5, "trim", 0.6),)), "mantle_neck": P.cloth("field", 0.40, 0.10, 1.6), "apron": lea("hide", 0.44, stitch="lrtb"), "apron_low": lea("hide", 0.40, stitch="lrb"),
        "dark": coat("dark", 0.46), "dark_wrap": lea("dark", 0.60, stitch="tb"), "dark_hem": ragged("dark", 0.44), "dark_boot": lea("dark", 0.36), "dark_hood": P.cloth("dark", 0.50, 0.12, 2.0),
        "cowl": ragged("dark", 0.52, 0.8), "mask": P.cloth("field", 0.36, 0.14, 1.2), "scales": scales, "tooth": tooth, "horn": horn,
        "under": P.cloth("under", 0.44, 0.10, 1.5), "belt": lea("hide", 0.40, stitch="tb"), "pouch": lea("leather", 0.48, stitch="lrb"), "pouch_flap": lea("leather", 0.58, stitch="b"),
        "sash": P.cloth("charge", 0.52, 0.20, 1.0), "sash_end": P.cloth("charge", 0.50, 0.14, 1.0, hem=(("b", 0.5, "trim", 0.6),)), "rope": rope,
        "tabard": halves(0.49), "tabard_low": halves(0.47, hem=(("b", 1.0, "trim", 0.6),)), "strip": strip, "tasset": gold(0.52, trim_sides="b", rivets=0),
        # ---- Arme und Beine
        "bracer": lea("leather", 0.46, stitch="tb"), "plain": pl(0.47, worn=0.6, scratch=0.03), "vambrace": pl(0.54, ridge=True), "couter": pl(0.58), "pauldron": gold(0.55, trim_sides="b"),
        "feather": P.feathers("tail", "under", 0.50, row=2.0, width=1.5), "feather_long": P.feathers("tail", "under", 0.54, row=3.0, width=1.8), "glove": lea("hide", 0.40),
        "gauntlet": P.plate(s, None, 0.5, engrave=lambda p, c: 1.0 if c.t % 2 == 0 else 0.0), "gauntlet_cuff": P.plate(s, "trim", 0.52, trim_sides="t"),
        "hose": P.cloth("cloth", 0.46, 0.10, 1.5), "hose_a": stripes("field", "charge", 0.9), "hose_b": P.cloth("field", 0.50, 0.08, 1.5), "boot": lea("hide", 0.38), "boot_cuff": lea("hide", 0.54, stitch="b"),
        "knee": pl(0.55, rnd=0.22), "greave": pl(0.48, ridge=True), "cuisse": pl(0.5, ridge=True), "sabaton": P.plate(s, None, 0.46, engrave=lambda p, c: 1.0 if c.t % 3 == 0 else 0.0),
        "trousers": P.cloth("cloth", 0.40, 0.16, 1.5), "fur_boot": P.fur("fur", None, 0.42, length=2.0, seed=77),
        # ---- Köpfe
        "helm": pl(0.53, rnd=0.22, worn=0.45, scratch=0.025), "helm_ridge": pl(0.62), "helm_edge": pl(0.50, worn=0.8), "helm_band": P.plate("trim", None, 0.54, rnd=0.2, worn=0.4), "helm_gold": P.plate("trim", None, 0.58, rnd=0.2, worn=0.4),
        "visor": pl(0.56, ridge=True), "visor_eyes": eyes_visor(), "visor_holes": holes, "visor_up": gold(0.5), "bevor": pl(0.5, ridge=True), "beret": P.cloth("field", 0.48, 0.12, 2.2), "beret_slash": P.cloth("charge", 0.52, 0.12, 1.6),
        "beret_band": P.cloth("charge", 0.44, 0.06, 2.0), "beast_head": beast_head, "beast_snout": P.fur("fur", None, 0.58, length=1.6, seed=73), "beast_nose": lea("tail", 0.5), "beast_ear": P.fur("fur", None, 0.38, length=1.2, seed=78),
        "fangs": fangs, "hood": P.cloth("field", 0.44, 0.13, 2.4), "hood_edge": P.cloth("field", 0.38, 0.08, 2.0, hem=(("lr", 0.5, "charge", 0.55),)), "linen_cap": P.cloth("linen", 0.70, 0.10, 1.8),
        "cap_band": P.cloth("charge", 0.50, 0.06, 2.0), "cap_half": cap_half, "goggle": goggle, "slit": lambda c: tone(c.pal["dark"], 0.10), "beak": P.plate("dark", None, 0.56, rnd=0.2, worn=0.6),
        "ray": P.plate("trim", None, 0.62, rnd=0.1, worn=0.6), "sun_face": sun_face, "swan_feather": P.feathers("white", None, 0.60, row=2.2, width=1.7), "front_plate": P.plate("field", "trim", 0.52, rnd=0.1),
        "plume": plume("charge"), "plume_b": plume("field"),
        # ---- Umhang und Gepäck
        "cape": lords.cape_paint(-6.0, 4.7, torn=0.0), "cape_low": lords.cape_paint(-6.0, 4.7, torn=0.0), "half_cape": P.cloth("field", 0.46, 0.15, 2.2, hem=(("lr", 0.5, "charge", 0.52),)),
        "half_cape_low": P.cloth("field", 0.44, 0.15, 2.2, hem=(("b", 1.0, "trim", 0.58), ("lr", 0.5, "charge", 0.52))), "quiver": lea("leather", 0.42, stitch="lr"), "arrow_shaft": P.wood("wood", 0.66),
        "fletch": P.feathers("charge", None, 0.62, row=0.8, width=0.5), "bedroll": stripes("cloth", "linen", 1.4, 0.44), "satchel": lea("leather", 0.46, stitch="lrb"), "satchel_flap": lea("leather", 0.54, stitch="lrb"),
        "herb": P.feathers("herb", None, 0.56, row=0.8, width=0.6), "vial": vial("glass"), "vial_red": vial("blood"), "cork": P.wood("wood", 0.72), "wicker": wicker, "clay": P.plate("clay", None, 0.50, rnd=0.2, worn=0.2),
        "scabbard": lea("hide", 0.36, stitch="lr"), "net": net, "steel_part": pl(0.52, rnd=0.16, worn=0.6),
        # ---- Waffen
        "grip": lea("leather", 0.50), "grip_core": lea("hide", 0.22), "guard": P.plate("trim", None, 0.50, rnd=0.16), "blade": waffen.side("blade", 0.56, "x"), "blade_edge": waffen.edge("blade", 0.92),
        "fuller": P.plate("blade", None, 0.36, worn=0.1, rnd=0.05), "blade_ridge": waffen.side("blade", 0.46, "x"), "blade_dark": waffen.side("blade", 0.30, "x"), "crest_c": side(0.0), "crest_r": side(-2.6), "crest_l": side(2.6),
        "shield_rim": P.band("steel", 0.56), "iron": P.plate("mail", None, 0.4), "wood": P.wood("wood", 0.44), "shaft": P.wood("wood", 0.46), "bow_wood": P.wood("wood", 0.40, seed=112), "string": P.cloth("linen", 0.72, 0.02),
        "stock": P.wood("wood", 0.42), "stock_top": P.wood("wood", 0.56), "pavise": crest(-5.0, 5.0, -19.2, 0.2, 0.0, 1.0, base=0.54, metal=True, local=True, faces=("front",), under=P.wood("wood", 0.44)),
        "rag": P.cloth("linen", 0.40, 0.2, 0.8), "flame": flame, "drum_side": drum_side, "drum_rim": P.band("trim", 0.56), "drum_skin": lea("linen", 0.62), "stick": P.wood("wood", 0.60),
        "flag": None, "flag_low": crest_flag(13.8), "crystal": P.gem("gem"), "lance_wood": spiral(), "pennon": halves(0.52, fold=0.10),
        "pommel": P.plate("trim", None, 0.56, rnd=0.1),
    }


def bare_chest(ctx: Ctx):
    """Nackte Brust mit drei Streifen Kriegsbemalung (schlichtes Blau, für alle Reiche gleich) und alten Narben."""
    x, y, z = ctx.world
    p = P.Pos(ctx)
    v = 0.60 + P.curve(p, ctx.face, 0.12) + P.n3(ctx, 0.6, 0.6, 0.6, 104) * 0.08 + P.grain(ctx, 105) * 0.03
    if ctx.face in ("front", "back") and abs(x) < 0.3:
        v -= 0.13
    col = tone(ctx.pal["skin"], v)
    if ctx.face in P.SIDES:
        k = (y + x * 0.55) % 9.0
        if (k < 0.9 or 1.7 < k < 2.6) and hash01(ctx.u, ctx.v // 2, 9) > 0.18:
            col = mix(col, tone(ctx.pal["tail"], 0.62 + P.grain(ctx, 106) * 0.1), 0.75)
    for x0, y0, ln, sl in ((-2.6, -1.4, 3.6, 0.5), (1.4, 1.2, 2.8, -0.4)):
        t = x - x0
        if 0 <= t < ln and abs(y - (y0 + t * sl)) < 0.30 and ctx.face == "front":
            col = mix(tone(ctx.pal["skin"], 0.84), tone(ctx.pal["blood"], 0.80), 0.35)
    return col


def muscle(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.60 + P.curve(p, ctx.face, 0.16) + (0.5 - p.v) * 0.12 + P.n3(ctx, 0.7, 0.7, 0.7, 101) * 0.08 + P.grain(ctx, 102) * 0.03
    if ctx.face in P.SIDES and abs(p.u - 0.62) < 0.06 and 0.2 < p.v < 0.8:
        v -= 0.10
    return tone(ctx.pal["skin"], v)


def bare_belly(ctx: Ctx):
    x, y, z = ctx.world
    p = P.Pos(ctx)
    v = 0.58 + P.curve(p, ctx.face, 0.12) + P.grain(ctx, 107) * 0.03
    if ctx.face == "front" and (abs(x) < 0.3 or abs(y - 6.2) < 0.3 or abs(y - 7.7) < 0.3):
        v -= 0.11
    return tone(ctx.pal["skin"], v)


def scar(v: float, red: float):
    """Altes Narbengewebe: heller als die Haut, ein wenig gerötet (``v`` Helligkeit, ``red`` Anteil Rot)."""
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        k = v + P.curve(p, ctx.face, 0.05) + P.grain(ctx, 211) * 0.05
        return mix(tone(ctx.pal["skin"], k), tone(ctx.pal["blood"], 0.72), red)
    return paint


def lid(ctx: Ctx):
    """Ein geschlossenes Lid: Haut, ein Hauch Schatten in der Höhle, unten die Wimpern."""
    p = P.Pos(ctx)
    if ctx.face == "front" and p.v > 0.70:
        return mix(tone(ctx.pal["hair"], 0.16), tone(ctx.pal["skin"], 0.22), 0.35)
    return tone(ctx.pal["skin"], 0.50 + (0.06 if ctx.face == "front" and p.v < 0.3 else 0.0) + P.grain(ctx, 31) * 0.03)


def folk_materials() -> dict:
    fix = lords.common_materials()
    keep = {f"face_{n}": lords._face_paint(n) for n in truppen.FACES}
    own = {k: fix[k] for k in ("skin", "nose_skin", "hair", "hair_low", "beard", "brow", "braid")}
    return keep | own | {"lid": lid, "scar": scar(0.86, 0.20), "scar_low": scar(0.62, 0.34), "patch": P.leather("tail", 0.20), "hair_ring": P.leather("tail", 0.6), "trim": P.leather("tail", 0.6), "gem": P.gem("blood"), "bare": bare_chest, "muscle": muscle, "bare_belly": bare_belly}


# =============================================================================================
# Schatten und Bilder
# =============================================================================================

def outfit(role: str, choice: int = 0) -> list[str]:
    """Die Stücke einer Rolle, bei jeder Auswahl die Möglichkeit Nummer ``choice``."""
    r = truppen.ROLES[role]
    return [p for p in list(r["wear"]) + [row[choice % len(row)] for row in r["pick"]] if p]


def option_bones(k) -> set[str]:
    return {b for bones in k.pieces.values() for b in bones}


def hidden(k, wear) -> list[str]:
    """Alle Knochen, die mit diesen Stücken nicht zu sehen sind (bei Bögen und Armbrüsten nur die erste Spannung)."""
    seen = {b for p in wear for b in k.pieces.get(p, ())}
    out = [b for b in option_bones(k) if b not in seen]
    return out + [b for b in k.m.bones if b[-3:] in ("_d1", "_d2", "_d3", "_d4")]


#: Waffen dunkeln den Leib nicht ab und umgekehrt
HELD = {"weapon_r": (2, 2), "weapon_l": (4, 4)}


def shadows(k, sets: list[list[str]], groups: dict) -> np.ndarray:
    """Die Fugenschatten, gemittelt über alle Aufmachungen, in denen ein Teil vorkommt."""
    m = k.m
    cubes = m.all_cubes()
    total = np.zeros((m.tex_h * m.tex_res, m.tex_w * m.tex_res), np.float32)
    count = np.zeros_like(total)
    seen_all: set[int] = set()

    def under(b, names):
        while b is not None:
            if b.name in names:
                return True
            b = b.parent
        return False

    jobs = [hidden(k, s) for s in sets] + [None]
    for hid in jobs:
        if hid is None:                                                                      # was nie vorkam (weitere Spannungen der Bögen): ohne den Rest
            left = [i for i in range(len(cubes)) if i not in seen_all]
            if not left:
                break
            ao, show = np.zeros_like(total), left
        else:
            gone = set(hid)
            show = [i for i, c in enumerate(cubes) if not under(c.bone, gone)]
            ao = occlusion(m, None, groups=groups, reach=5.0, hidden=hid, skip=True)
            seen_all.update(show)
        for i in show:
            for u, v, w, h in face_rects(cubes[i]).values():
                r = m.tex_res
                s = np.s_[v * r:(v + h) * r, u * r:(u + w) * r]
                total[s] += ao[s]
                count[s] += 1
    return total / np.maximum(count, 1)


def coded(m: Model, mats: dict, ao: np.ndarray) -> tuple[Image.Image, Image.Image]:
    """Das kodierte Bilderpaar (Aufbau wie lords.coded, mit den Tonleitern der Truppen)."""
    old = lords.CODED
    lords.CODED = CODED
    try:
        return lords.coded(m, mats, {"res": m.tex_res, "broken": False}, ao)
    finally:
        lords.CODED = old


def compose(pair, colors: dict, arms: np.ndarray) -> Image.Image:
    """Setzt die Farben ein (so rechnet auch TroopTextures.java)."""
    a, b = (np.asarray(i) for i in pair)
    table = np.stack([lords._ramp(colors.get(k) or FIXED.get(k) or lords.FIXED["under"]) for k in KEYS])
    k1, p1, light = a[..., 0].astype(int), a[..., 1].astype(int), a[..., 2].astype(np.float32) / 128
    k2, p2, w2 = b[..., 0].astype(int), b[..., 1].astype(int), b[..., 2].astype(np.float32)[..., None] / 255
    is_crest = k1 == CREST
    k1s, k2s = np.where(is_crest, 0, k1), np.where(is_crest, 0, k2)
    rgb = table[k1s, p1] * (1 - w2) + table[k2s, p2] * w2
    au, av = np.minimum(19, p1 * 20 // 256), np.minimum(39, k2 * 40 // 256)
    rgb = np.where(is_crest[..., None], table[arms[av, au], p2], rgb)
    cool = 1 - (1 - np.minimum(light, 1.0))[..., None] * np.array([0.05, 0.08, 0.0], dtype=np.float32)
    out = np.zeros(a.shape, np.uint8)
    out[..., :3] = np.clip(rgb * light[..., None] * cool, 0, 255)
    out[..., 3] = a[..., 3]
    return Image.fromarray(out, "RGBA")


def gear_pair(m: Model, k) -> tuple[Image.Image, Image.Image]:
    mats = materials()
    one, two = crest_flag(0.0), crest_flag(6.9)
    mats["flag"] = lambda ctx: (one if ctx.cube.bone.name == "flag1" else two)(ctx)
    sets = [outfit(r, i) for r in truppen.ROLES for i in range(max([1] + [len(row) for row in truppen.ROLES[r]["pick"]]))]
    sets += [outfit("guard") + list(x) for x in truppen.GUARDS.values()] + [outfit("pavisier") + ["k_pavise"], ["wp_pavise"]]
    return coded(m, mats, shadows(k, sets, HELD | {b: (0, 0) for b in m.bones if "_head" in b}))


def folk_pair(m: Model, k) -> tuple[Image.Image, Image.Image]:
    """Die Gesichter ohne Bart und Narben gerechnet: Sonst läge deren Schatten auch auf jedem, der keinen Bart trägt (bis Vorschau 18 sahen sie um Mund und Nase schmutzig aus)."""
    base = ["n_neck", "n_hands", "n_arms", "n_chest"]
    scars = ["scar_cheek", "scar_brow", "scar_nose", "scar_burn", "scar_eye"]
    plain = [base + [f"face_{f}", f"hair_{truppen.HAIR[i % len(truppen.HAIR)]}"] for i, f in enumerate(truppen.FACES)]
    extra = [base + scars + [f"face_{f}", f"beard_{truppen.BEARD[i % len(truppen.BEARD)]}"] for i, f in enumerate(truppen.FACES)]
    ao, more = shadows(k, plain, {}), shadows(k, extra, {})
    own = {b for p, bones in k.pieces.items() if p.startswith(("beard_", "scar_")) for b in bones}
    for cube in m.all_cubes():
        b = cube.bone
        while b is not None and b.name not in own:
            b = b.parent
        if b is not None:
            r = m.tex_res
            for u, v, w, h in face_rects(cube).values():
                s = np.s_[v * r:(v + h) * r, u * r:(u + w) * r]
                ao[s] = more[s]
    return coded(m, folk_materials(), ao)
