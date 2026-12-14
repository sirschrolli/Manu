"""
Die Wahrsagerin (3.6.1, Wahrsagerzelt): eine Frau auf dem Menschen-Skelett (gleiche Teile und Drehpunkte wie das Vanilla-
Menschenmodell, damit sie wie die Bewohner der Mod steht und eine Karte in der Hand halten kann). Ein Kopftuch mit einem Band aus
kleinen Münzen über der Stirn und einem Knoten im Nacken, dessen Enden über den Rücken fallen; darunter lange, lockige Haare, große
Ohrringe. Eine helle Bluse mit Puffärmeln und Stickerei am Ausschnitt, darüber ein Fransentuch über den Schultern; eine Schärpe mit
Quaste und ein weiter Rock in zwei Lagen bis zum Boden, mit Borte am Saum. Armreifen an beiden Handgelenken.

  * zora: violettes Kopftuch mit Goldpunkten, Goldmünzen, petrolgrünes Tuch, weinroter Rock mit Goldblumen, schwarzviolette Unterlage
  * morgana: rotes Kopftuch, Goldmünzen, schwarzes Tuch mit roten Rosen, türkisblauer Rock mit Streifen
  * sibylla: nachtblaues Kopftuch mit Silbersternen, Silbermünzen, graues Tuch, tiefvioletter Rock mit Silbersternen; graues Haar

Knochen: head (> hat, scarf > scarf_knot > scarf_tail_l, scarf_tail_r; coins; long_hair), body (> shawl, skirt), <seite>_arm,
<seite>_leg. Rechts ist -x, vorn ist -z, der Boden bei y = 24. Die Knochen werden in FortuneTellerModel (Java) bewegt.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y


def _pal(**kw) -> dict:
    return {k: ramp(*v) if isinstance(v, tuple) else v for k, v in kw.items()}


PALETTES = {
    "zora": _pal(skin=("#5a3a28", "#e8b890"), hair=("#0c0808", "#4a3428"), scarf=("#24103a", "#9a5ad0"),
                 dot=("#6a4a10", "#ffe08a"), coin=("#5a3a08", "#fff2b0"), blouse=("#6a6258", "#fff8ec"),
                 stitch=("#3a0a1a", "#e0405a"), shawl=("#06201e", "#2a8a80"), fringe=("#6a4a10", "#f0c860"),
                 skirt=("#2a0610", "#a82a40"), flower=("#6a4a10", "#ffd860"), under=("#0e0818", "#4a2a5a"),
                 sash=("#5a3a08", "#f0c040"), eye=("#1a2a0a", "#7ab850"), lip=("#4a0a10", "#c83a40"),
                 shoe=("#100a08", "#3a2a20")),
    "morgana": _pal(skin=("#4a2e20", "#d8a478"), hair=("#080606", "#3a2a22"), scarf=("#3a060a", "#e03a3a"),
                      dot=("#5a3a08", "#ffd060"), coin=("#5a3a08", "#fff2b0"), blouse=("#6a6a66", "#ffffff"),
                      stitch=("#06243a", "#3aa0e0"), shawl=("#060606", "#3a3238"), fringe=("#3a060a", "#e04040"),
                      skirt=("#062a30", "#2ab0b8"), flower=("#5a0a0a", "#ff5050"), under=("#041a20", "#1a6a70"),
                      sash=("#5a1a04", "#ff8a30"), eye=("#2a1808", "#a87038"), lip=("#4a0a10", "#d04048"),
                      shoe=("#100a08", "#3a2a20")),
    "sibylla": _pal(skin=("#5a4438", "#f0d0b8"), hair=("#3a3a40", "#e0e0e8"), scarf=("#060a24", "#3a4aa0"),
                    dot=("#4a4a58", "#ffffff"), coin=("#3a3a46", "#ffffff"), blouse=("#3a3048", "#d8c8f0"),
                    stitch=("#2a2a3a", "#c8c8e0"), shawl=("#2a2a30", "#a0a0aa"), fringe=("#3a3a46", "#e8e8f0"),
                    skirt=("#14061e", "#5a2a7a"), flower=("#4a4a58", "#ffffff"), under=("#06060e", "#24243a"),
                    sash=("#3a3a46", "#dcdce6"), eye=("#0a1a3a", "#5a8ad0"), lip=("#3a1418", "#a04a58"),
                    shoe=("#0a0a0c", "#2a2a30")),
}


def build() -> Model:
    m = Model("fortune_teller", 128, 128)
    m.tex_res = 2
    # ------------------------------------------------------------------ der Kopf mit Kopftuch, Münzband, Haaren und Ohrringen
    m.bone("head")
    m.cube("head", (-4, -8, -4), (8, 8, 8), "face")
    m.cube("head", (4.45, -3.4, -1.0), (0.5, 2.2, 0.6), "earring")
    m.cube("head", (-4.95, -3.4, -1.0), (0.5, 2.2, 0.6), "earring")
    m.bone("hat", "head")                                                       # Vanilla-Überlage: Locken unter dem Tuch
    m.cube("hat", (-4, -8, -4), (8, 8, 8), "fringe", inflate=0.4)
    m.bone("scarf", "head")
    m.cube("scarf", (-4.7, -8.9, -4.6), (9.4, 3.4, 9.3), "scarf")              # über Scheitel und Stirn
    m.cube("scarf", (-4.7, -5.7, 0.0), (9.4, 4.7, 4.7), "scarf")               # über den Hinterkopf bis in den Nacken
    m.bone("scarf_knot", "scarf", pivot=(0, -2.4, 4.6))
    m.cube("scarf_knot", (-1.5, -1.2, -0.4), (3.0, 2.4, 1.7), "knot")
    for side, sx in (("l", 1), ("r", -1)):
        m.bone(f"scarf_tail_{side}", "scarf_knot", pivot=(1.0 * sx, 0.9, 0.7), rotation=(5, 0, 7 * sx))
        m.cube(f"scarf_tail_{side}", (-0.9, 0, -0.3), (1.8, 6.5, 0.6), "scarf_tail")
    m.bone("coins", "head", pivot=(0, -5.6, -4.75))                            # Münzband an der Stirnkante des Tuchs
    for i in range(7):
        x = -3.4 + i * 1.13
        m.cube("coins", (x - 0.45, 0.0 + (0.25 if i % 2 else 0.0), -0.2), (0.9, 0.85, 0.3), "coin")
    m.bone("long_hair", "head", pivot=(0, -1.4, 4.3), rotation=(-8, 0, 0))    # lockige Haare über den Rücken
    m.cube("long_hair", (-4.3, 0, -0.2), (8.6, 10, 1.2), "hair")

    # ------------------------------------------------------------------ Bluse, Tuch, Schärpe, Rock
    m.bone("body")
    m.cube("body", (-4, 0, -2), (8, 12, 4), "blouse")
    m.cube("body", (-4.35, 8.4, -2.35), (8.7, 1.8, 4.7), "sash")
    m.cube("body", (2.6, 9.6, -2.95), (1.4, 3.6, 1.0), "tassel")
    m.bone("shawl", "body")
    m.cube("shawl", (-4.5, -0.6, -2.6), (9.0, 4.0, 5.2), "shawl")              # über den Schultern
    m.cube("shawl", (-4.5, 3.4, 2.05), (9.0, 8.0, 0.6), "shawl_back")          # spitz über den Rücken
    m.cube("shawl", (-4.3, 3.4, -2.75), (2.2, 4.8, 0.5), "shawl_end")          # vorn zwei Enden mit Fransen
    m.cube("shawl", (2.1, 3.4, -2.75), (2.2, 4.8, 0.5), "shawl_end")
    m.bone("skirt", "body")
    m.cube("skirt", (-4.5, 10.0, -2.7), (9.0, 6.5, 5.4), "skirt")
    m.cube("skirt", (-5.5, 15.5, -3.5), (11.0, 8.5, 7.0), "skirt_low")

    # ------------------------------------------------------------------ Arme mit Puffärmeln und Armreifen, Beine unter dem Rock
    for side, sx in (("right", -1), ("left", 1)):
        x0 = -3 if sx < 0 else -1
        m.bone(f"{side}_arm", pivot=(5 * sx, 2, 0))
        m.cube(f"{side}_arm", (x0, -2, -2), (4, 7, 4), "sleeve", inflate=0.35)
        m.cube(f"{side}_arm", (x0, 5, -2), (4, 5, 4), "arm")
        m.cube(f"{side}_arm", (x0, 10, -2), (4, 2, 4), "hand")
        m.cube(f"{side}_arm", (x0 - 0.3, 7.6, -2.3), (4.6, 0.8, 4.6), "bangle")
        m.cube(f"{side}_arm", (x0 - 0.3, 8.9, -2.3), (4.6, 0.6, 4.6), "bangle")
        m.bone(f"{side}_leg", pivot=(1.9 * sx, 12, 0))
        m.cube(f"{side}_leg", (-2, 0, -2), (4, 12, 4), "leg")
    return m


# ======================================================================================================================
# Maler
# ======================================================================================================================

def _variant(ctx: Ctx) -> str:
    return ctx.params.get("variant")


def _skin(ctx: Ctx, base: float = 0.58):
    x, y, z = ctx.world
    v = base + (noise3(x * 0.5, y * 0.5, z * 0.5, 701) - 0.5) * 0.1 + (hash01(ctx.u, ctx.v, 702) - 0.5) * 0.04
    if ctx.face == "top":
        v += 0.05
    elif ctx.face in ("west", "back"):
        v -= 0.04
    return pick(ctx.pal["skin"], v)


def _hair_px(ctx: Ctx, base: float = 0.3):
    curl = 0.07 if (ctx.u // 2 + ctx.v) % 4 == 0 else 0.0
    return pick(ctx.pal["hair"], base + curl + hash01(ctx.u, ctx.v, 705) * 0.18)


def _fabric(ctx: Ctx, key: str, base: float = 0.45, seed: int = 711, folds: bool = True):
    x, y, z = ctx.world
    n = noise3(x * 0.45, y * 0.25, z * 0.45, seed)
    v = base + (n - 0.5) * 0.12 + (hash01(ctx.u, ctx.v, seed) - 0.5) * 0.05
    if folds:
        v += math.sin((x if ctx.face in ("front", "back") else z) * 1.5 + n * 2.0) * 0.07
    if ctx.face == "top":
        v += 0.06
    elif ctx.face == "bottom":
        v -= 0.12
    elif ctx.face in ("west", "back"):
        v -= 0.03
    return pick(ctx.pal[key], v)


def _motif(ctx: Ctx, every: int, seed: int) -> bool:
    """Ein regelmäßiges Muster aus Punkten (Blümchen, Sterne) auf Stoff: jeder {every}. Texel, Reihe um Reihe versetzt."""
    u, v = ctx.u, ctx.v
    return v % every == 0 and (u + (v // every) * (every // 2)) % every == 0 and hash01(u, v, seed) > 0.15


def _face(ctx: Ctx):
    face = ctx.face
    if face in ("top", "back"):
        return _hair_px(ctx)
    if face == "bottom":
        return _skin(ctx, 0.46)
    x, y, z = ctx.local
    if face in ("west", "east"):
        if z > -0.8 or y < -5.2:
            return _hair_px(ctx)                                                         # Haar hinter dem Ohr
        if -3.6 < y < -1.6 and z > -2.2:
            return _skin(ctx, 0.5)                                                       # Ohr
        return _skin(ctx)
    s, t = ctx.s, ctx.t                                                                  # vorn: 16 x 16 Texel
    eye = s in (2, 3, 4, 5) or s in (10, 11, 12, 13)
    if t == 7 and eye:
        return pick(ctx.pal["hair"], 0.22)                                               # Brauen
    if t == 8 and eye:
        return pick(ctx.pal["hair"], 0.06)                                               # dunkler Lidstrich
    if t == 9 and eye:
        if s in (3, 4, 11, 12):
            return pick(ctx.pal["eye"], 0.45 if s in (3, 11) else 0.75)
        return pick(ctx.pal["skin"], 0.97)                                               # Augenweiß
    if s in (7, 8) and t in (10, 11):
        return pick(ctx.pal["skin"], 0.5 if t == 10 else 0.4)                             # Nase
    if t == 12 and 5 <= s <= 10:
        return pick(ctx.pal["lip"], 0.55 if 6 <= s <= 9 else 0.35)                        # Mund
    if t == 13 and s in (7, 8):
        return pick(ctx.pal["lip"], 0.42)
    if t == 12 and s == 12:
        return pick(ctx.pal["skin"], 0.2)                                                # Schönheitsfleck
    if t in (10, 11) and s in (2, 3, 12, 13):
        return mix(_skin(ctx), pick(ctx.pal["lip"], 0.8), 0.22)                          # rosige Wangen
    return _skin(ctx)


def _fringe(ctx: Ctx):
    """Locken unter dem Tuch (Vanilla-Überlage): an den Schläfen, hinter den Ohren und am Hinterkopf."""
    face = ctx.face
    if face in ("top", "bottom"):
        return None
    x, y, z = ctx.local
    if face == "front":
        if abs(x) > 3.1 and y < -3.0 - hash01(ctx.u, 731) * 1.5:
            return _hair_px(ctx, 0.32)                                                   # Strähnen an den Schläfen
        return None
    if face == "back":
        return _hair_px(ctx, 0.3)
    n = hash01(ctx.v, 732)
    if z > -0.9 + n * 0.6 and y < -0.4 - n * 1.6:
        return _hair_px(ctx, 0.3)
    if z > -3.0 and y < -5.0:
        return _hair_px(ctx, 0.34)
    return None


def _scarf(ctx: Ctx):
    col = _fabric(ctx, "scarf", 0.5, 741)
    v = _variant(ctx)
    edge = ctx.face in ("front", "west", "east") and ctx.t >= ctx.h - 2 and ctx.local[1] > -6.0
    if edge:
        return pick(ctx.pal["dot"], 0.5 + (0.28 if ctx.s % 3 == 0 else 0.0))              # Borte über der Stirn
    if v == "sibylla" and _motif(ctx, 6, 742):
        return pick(ctx.pal["dot"], 0.9)                                                 # kleine Sterne
    if v == "zora" and _motif(ctx, 4, 743):
        return pick(ctx.pal["dot"], 0.8)                                                 # Goldpunkte
    return col


def _knot(ctx: Ctx):
    return _fabric(ctx, "scarf", 0.4, 751, folds=False)


def _scarf_tail(ctx: Ctx):
    if ctx.face == "top":
        return None
    ry = rel_y(ctx)
    if ry > 0.9:
        return pick(ctx.pal["dot"], 0.6) if hash01(ctx.u, 752) > 0.3 else None          # Fransen
    return _fabric(ctx, "scarf", 0.46 - ry * 0.1, 753)


def _coin(ctx: Ctx):
    v = 0.62 if ctx.face == "front" else 0.42
    if ctx.face == "front" and ctx.s == 0 and ctx.t == 0:
        v = 0.96                                                                         # Glanz
    return pick(ctx.pal["coin"], v)


def _earring(ctx: Ctx):
    ry = rel_y(ctx)
    if 0.3 < ry < 0.75 and ctx.face in ("west", "east"):
        return None                                                                      # ein Ring, innen hohl
    return pick(ctx.pal["coin"], 0.55 + (0.3 if ctx.face == "front" else 0.0))


def _hair(ctx: Ctx):
    if ctx.face == "top":
        return _hair_px(ctx, 0.36)
    ry = rel_y(ctx)
    strand = hash01(ctx.u // 2, 761)
    if ry > 0.8 + strand * 0.18:
        return None                                                                      # Locken an den Spitzen
    return _hair_px(ctx, 0.26)


def _blouse(ctx: Ctx):
    face, s, t = ctx.face, ctx.s, ctx.t
    if face == "front":
        depth = 6 - abs(s - 7.5) * 0.9                                                   # V-Ausschnitt mit Stickerei
        if t < depth:
            return _skin(ctx, 0.55)
        if t < depth + 1.5:
            return pick(ctx.pal["stitch"], 0.6 if (s + t) % 2 == 0 else 0.4)
    return _fabric(ctx, "blouse", 0.64, 771)


def _shawl(ctx: Ctx):
    if ctx.face == "bottom":
        return None
    if ctx.face != "top" and ctx.t >= ctx.h - 1:
        return pick(ctx.pal["fringe"], 0.55) if hash01(ctx.u, 783) > 0.25 else None     # Fransen
    if _variant(ctx) == "morgana" and _motif(ctx, 6, 782):
        return pick(ctx.pal["flower"], 0.6)                                              # rote Rosen
    return _fabric(ctx, "shawl", 0.45, 781)


def _shawl_back(ctx: Ctx):
    if ctx.face in ("top", "bottom"):
        return None
    ry = rel_y(ctx)
    if abs(ctx.local[0]) > 4.5 * (1.0 - ry * 0.85) + 0.3:
        return None                                                                      # spitz zulaufend
    if ry > 0.88:
        return pick(ctx.pal["fringe"], 0.55) if hash01(ctx.u, 791) > 0.3 else None
    if _variant(ctx) == "morgana" and _motif(ctx, 6, 794):
        return pick(ctx.pal["flower"], 0.6)
    return _fabric(ctx, "shawl", 0.42, 792)


def _shawl_end(ctx: Ctx):
    if ctx.face == "top":
        return None
    ry = rel_y(ctx)
    if ry > 0.8:
        return pick(ctx.pal["fringe"], 0.5 + (0.15 if ctx.u % 2 else 0.0)) if ctx.u % 2 == 0 or ry < 0.9 else None
    return _fabric(ctx, "shawl", 0.46, 793)


def _sash(ctx: Ctx):
    v = 0.5 + (0.15 if ctx.t == 0 else 0.0) + (0.08 if ctx.u % 4 == 0 else 0.0)
    if ctx.face in ("top", "bottom"):
        v -= 0.15
    return pick(ctx.pal["sash"], v)


def _tassel(ctx: Ctx):
    ry = rel_y(ctx)
    if ry < 0.25:
        return pick(ctx.pal["sash"], 0.75)                                               # Knoten
    if ry > 0.9 and hash01(ctx.u, 801) > 0.5:
        return None
    return pick(ctx.pal["sash"], 0.42 + (0.15 if ctx.u % 2 else 0.0))


def _skirt(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["skirt"], 0.3)
    if ctx.face == "bottom":
        return None
    v = _variant(ctx)
    if v in ("zora", "sibylla") and _motif(ctx, 7, 812):
        return pick(ctx.pal["flower"], 0.78)                                             # Goldblumen / Silbersterne
    if v == "morgana" and ctx.t % 6 == 2:
        return pick(ctx.pal["skirt"], 0.72)                                              # Streifen
    return _fabric(ctx, "skirt", 0.48, 811)


def _skirt_low(ctx: Ctx):
    if ctx.face == "top":
        return pick(ctx.pal["under"], 0.3)
    if ctx.face == "bottom":
        return None
    if ctx.t >= ctx.h - 4:
        # Borte am Saum: ein goldenes Zickzack auf dunklem Grund
        k = ctx.u % 6
        zig = k if k < 3 else 6 - k
        if ctx.t == ctx.h - 4 + zig:
            return pick(ctx.pal["flower"], 0.8)
        return pick(ctx.pal["under"], 0.22)
    if _motif(ctx, 8, 822):
        return pick(ctx.pal["flower"], 0.6)
    return _fabric(ctx, "under", 0.46, 821)


def _sleeve(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["blouse"], 0.35)
    if ctx.face != "top" and ctx.t >= ctx.h - 2:
        return pick(ctx.pal["stitch"], 0.55 if ctx.u % 2 == 0 else 0.35)                 # gestickter Saum
    return _fabric(ctx, "blouse", 0.66, 831)


def _arm(ctx: Ctx):
    return _skin(ctx, 0.56)


def _hand(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["skin"], 0.42)
    if ctx.face == "front" and ctx.t == ctx.h - 1:
        return pick(ctx.pal["lip"], 0.5) if ctx.s % 2 == 0 else _skin(ctx, 0.5)          # lackierte Nägel
    return _skin(ctx, 0.55)


def _bangle(ctx: Ctx):
    if ctx.face in ("top", "bottom"):
        return None
    return pick(ctx.pal["coin"], 0.55 + (0.3 if (ctx.u + ctx.v) % 5 == 0 else 0.0))


def _leg(ctx: Ctx):
    if rel_y(ctx) > 0.8 or ctx.face == "bottom":
        return pick(ctx.pal["shoe"], 0.35 + (0.15 if ctx.face == "top" else 0.0))
    return pick(ctx.pal["under"], 0.2 + hash01(ctx.u, ctx.v, 841) * 0.05)


def materials(variant: str) -> dict:
    return {
        "face": _face, "fringe": _fringe, "scarf": _scarf, "knot": _knot, "scarf_tail": _scarf_tail, "coin": _coin,
        "earring": _earring, "hair": _hair, "blouse": _blouse, "shawl": _shawl, "shawl_back": _shawl_back, "shawl_end": _shawl_end,
        "sash": _sash, "tassel": _tassel, "skirt": _skirt, "skirt_low": _skirt_low, "sleeve": _sleeve, "arm": _arm, "hand": _hand,
        "bangle": _bangle, "leg": _leg,
    }
