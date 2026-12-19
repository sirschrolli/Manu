"""
Mooslinge – der Arachnophobie-Modus: Statt Spinnen kugeln runde, freundliche Moosbälle mit großen Augen durch die Welt.
Sie haben das Skelett der Vanilla-Spinne (Kopf, Taille, Hinterleib und acht Beine mit den Vanilla-Namen), damit
Minecrafts Spinnenmodell sie bewegt – aber keine Beine: Der ganze Moosball ist der "Kopf" und dreht sich, wohin der
Moosling schaut; darunter tragen ihn vier Stummelfüße, oben wächst ein Blattschopf.

  * moosling: sattgrünes Moos mit hellen Polstern und winzigen Blüten, braune Füße, große braune Augen
  * moosling_hoehle: blaugrauer Stein mit türkis leuchtenden Moosflecken und glimmenden Augen
Seit 1.0 Beta 2 vertreten Mooslinge auch die besonderen Spinnen; jede trägt ein eigenes Erkennungszeichen (die Zusatzteile
sind eigene Knochen am Moosball, der Renderer blendet nur die passenden ein):
  * moosling_frost (Eisspinne): eisblaues, bereiftes Moos, drei Eiskristalle statt des Blattschopfs, kalt glimmende Augen
  * moosling_klein (Spinnling): ein junger, hellgrüner Moossprössling (winzig gezeichnet)
  * moosling_weberin (Netzweberin): silbrig-weißes Seidenmoos mit gestreifter Strickmütze und Bommel
  * moosling_koenigin (Spinnenkönigin): königsviolettes Moos mit goldenen Blüten, goldene Krone mit Rubin
  * moosling_ritter (Spinnenritter): dunkles Waldmoos, obenauf ein kleiner Ritter mit Federbusch, Lanze und Blattschild
  * moosling_stern (Sternenweberin, Sternspinnling): nachtblaues Moos voller Sterne, violette Kristalle der Leere
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp

# Farben der Zusatzteile (Krone, Mütze, Kristalle, Ritter) – jede Art kann sie überschreiben
_EXTRAS = {"gold": ramp("#6a4206", "#ffe9a0", steps=6), "gem": ramp("#5a0a2a", "#ff7ab0"), "knit": ramp("#4a3a6a", "#b4a0dc", steps=6),
           "knit2": ramp("#d8d4e4", "#ffffff"), "pom": ramp("#c8c4d4", "#ffffff"), "crystal": ramp("#3a7ab8", "#f0ffff", steps=7),
           "armor": ramp("#16141c", "#a8a4b8", steps=6), "trim": ramp("#5a0606", "#ff4a3a"), "leather": ramp("#2a160a", "#8a5a30"),
           "wood": ramp("#3a2412", "#a8784a"), "plume": ramp("#6a0610", "#ff6a5a", steps=6), "emblem": ramp("#1e4a12", "#8ad25a")}


def _palette(**colors) -> dict:
    return {**_EXTRAS, **colors}


PALETTES = {
    "moosling": _palette(moss=ramp("#1c3812", "#a6d45e", steps=7), tuft=ramp("#3a6a1e", "#d4f08a"), foot=ramp("#2e1e10", "#8a6440"),
                         leaf=ramp("#245414", "#9ae25a"), white=ramp("#d6dcc8", "#ffffff"), iris=ramp("#2a1a0c", "#8a5a2a"),
                         pupil=ramp("#060504", "#1a120a"), mouth=ramp("#1e1008", "#5a3018"), cheek=ramp("#b8604a", "#f4a08a"),
                         flower=ramp("#e8e0a0", "#fff8e0"), glow=ramp("#000000", "#000000")),
    "moosling_hoehle": _palette(moss=ramp("#161e24", "#7c8c98", steps=7), tuft=ramp("#24343e", "#9aaab4"), foot=ramp("#14181c", "#4e5a64"),
                                leaf=ramp("#0e4a4a", "#5ae0c8"), white=ramp("#a8f0e4", "#e8fffa"), iris=ramp("#0a5a5a", "#5affe0"),
                                pupil=ramp("#02100e", "#0a2a26"), mouth=ramp("#0a1216", "#28343c"), cheek=ramp("#2a6a6a", "#5ab4aa"),
                                flower=ramp("#3affd8", "#c8fff4"), glow=ramp("#0a6a5a", "#8affe8")),
    "moosling_frost": _palette(moss=ramp("#4a86bc", "#f2faff", steps=7), tuft=ramp("#c8e6fa", "#ffffff"), foot=ramp("#1a2a3a", "#5a7a96"),
                               leaf=ramp("#4a7a9a", "#c8ecff"), white=ramp("#d8f0ff", "#ffffff"), iris=ramp("#1a4a8a", "#7ac8ff"),
                               pupil=ramp("#04101e", "#0e2a4a"), mouth=ramp("#1a2a3a", "#3a5a7a"), cheek=ramp("#8ab0d8", "#c8e0ff"),
                               flower=ramp("#f4fbff", "#ffffff"), glow=ramp("#1a4a8a", "#aee6ff"), crystal=ramp("#4a8ac8", "#f4ffff", steps=7)),
    "moosling_klein": _palette(moss=ramp("#34561a", "#d8f0a0", steps=7), tuft=ramp("#8ac04a", "#f0ffc0"), foot=ramp("#4a3420", "#a8845a"),
                               leaf=ramp("#4a8a2a", "#c8f08a"), white=ramp("#dce4cc", "#ffffff"), iris=ramp("#2a1a0c", "#8a5a2a"),
                               pupil=ramp("#060504", "#1a120a"), mouth=ramp("#1e1008", "#5a3018"), cheek=ramp("#d87a6a", "#ffb4a4"),
                               flower=ramp("#fff4c0", "#ffffff"), glow=ramp("#000000", "#000000")),
    "moosling_weberin": _palette(moss=ramp("#8e8a9c", "#ffffff", steps=7), tuft=ramp("#e8e4f2", "#ffffff"), foot=ramp("#2a2630", "#7a7488"),
                                 leaf=ramp("#4a6a3a", "#a8d48a"), white=ramp("#e4e0ec", "#ffffff"), iris=ramp("#3a1a5a", "#b08ae0"),
                                 pupil=ramp("#08040e", "#1a1028"), mouth=ramp("#2a1e30", "#5a4466"), cheek=ramp("#c88aa8", "#f0b8d0"),
                                 flower=ramp("#e8d8ff", "#ffffff"), glow=ramp("#000000", "#000000")),
    "moosling_koenigin": _palette(moss=ramp("#241634", "#b28ad8", steps=7), tuft=ramp("#6a4a9a", "#e0c8ff"), foot=ramp("#1a1020", "#5a4070"),
                                  leaf=ramp("#3a2a5a", "#a88ad8"), white=ramp("#ece4f4", "#ffffff"), iris=ramp("#6a3a00", "#ffc04a"),
                                  pupil=ramp("#0a0602", "#2a1a06"), mouth=ramp("#2a0e1e", "#6a2a4a"), cheek=ramp("#c86a9a", "#ffa8d0"),
                                  flower=ramp("#ffd84a", "#fff4b0"), glow=ramp("#000000", "#000000"), gold=ramp("#7a4a06", "#fff0a8", steps=6),
                                  gem=ramp("#6a0a1a", "#ff5a6a")),
    "moosling_ritter": _palette(moss=ramp("#162612", "#8ab45a", steps=7), tuft=ramp("#4a6a2a", "#c0e08a"), foot=ramp("#2a1e14", "#7a5a3a"),
                                leaf=ramp("#245414", "#9ae25a"), white=ramp("#d6dcc8", "#ffffff"), iris=ramp("#2a1a0c", "#8a5a2a"),
                                pupil=ramp("#060504", "#1a120a"), mouth=ramp("#1e1008", "#5a3018"), cheek=ramp("#b8604a", "#f4a08a"),
                                flower=ramp("#e8e0a0", "#fff8e0"), glow=ramp("#000000", "#000000")),
    "moosling_stern": _palette(moss=ramp("#0a0c24", "#4a5ab0", steps=7), tuft=ramp("#2a2a6a", "#8a8ae0"), foot=ramp("#0a0a1a", "#3a3a6a"),
                               leaf=ramp("#2a1a5a", "#8a6ad8"), white=ramp("#c8d8ff", "#ffffff"), iris=ramp("#4a2a9a", "#e0c8ff"),
                               pupil=ramp("#02020a", "#0a0a2a"), mouth=ramp("#0a0a1e", "#2a2a5a"), cheek=ramp("#6a4aa8", "#a88ae0"),
                               flower=ramp("#fff4d0", "#ffffff"), glow=ramp("#3a2a8a", "#e8e0ff"), crystal=ramp("#4a1a8a", "#f0d8ff", steps=7),
                               nebula=ramp("#3a1a6a", "#d88ae8")),
}

# leuchtende Augen bzw. leuchtende Moosflecken
_GLOW_EYES = {"moosling_hoehle", "moosling_frost", "moosling_stern"}

_LEGS = {
    "right_hind_leg": ((-4, 15, 2), (0, 45, -45)),
    "left_hind_leg": ((4, 15, 2), (0, -45, 45)),
    "right_middle_hind_leg": ((-4, 15, 1), (0, 22.5, -33.3)),
    "left_middle_hind_leg": ((4, 15, 1), (0, -22.5, 33.3)),
    "right_middle_front_leg": ((-4, 15, 0), (0, -22.5, -33.3)),
    "left_middle_front_leg": ((4, 15, 0), (0, 22.5, 33.3)),
    "right_front_leg": ((-4, 15, -1), (0, -45, -45)),
    "left_front_leg": ((4, 15, -1), (0, 45, 45)),
}


def build() -> Model:
    m = Model("moosling", 128, 128)
    # der Moosball: Kern und abgerundete Kanten (Kappen oben/unten, Wülste an den Seiten), Mitte bei y=16
    m.bone("head", pivot=(0, 16, 0))
    m.cube("head", (-7, -6, -7), (14, 12, 14), "ball")
    m.cube("head", (-6, -7, -6), (12, 1, 12), "cap")
    m.cube("head", (-6, 6, -6), (12, 1, 12), "underside")
    m.cube("head", (-8, -5, -6), (1, 10, 12), "bulge")
    m.cube("head", (7, -5, -6), (1, 10, 12), "bulge")
    m.cube("head", (-6, -5, 7), (12, 10, 1), "bulge")
    # Gesicht etwas vorgewölbt (darauf Augen und Mund)
    m.cube("head", (-6, -5, -8), (12, 10, 1), "face")
    # Blattschopf: ein Stiel und zwei Blätter
    m.bone("sprout", "head", pivot=(0, -7, 0))
    m.cube("sprout", (-0.5, -3, -0.5), (1, 3, 1), "stem")
    m.bone("leaf_left", "sprout", pivot=(0, -3, 0), rotation=(0, 0, 32))
    m.cube("leaf_left", (0, -1, -1.5), (5, 1, 3), "leaf")
    m.bone("leaf_right", "sprout", pivot=(0, -3, 0), rotation=(0, 0, -32))
    m.cube("leaf_right", (-5, -1, -1.5), (5, 1, 3), "leaf")
    # Taille und Hinterleib der Spinne: hier die vier Stummelfüße (bewegen sich nicht)
    m.bone("body0", pivot=(0, 15, 0))
    m.cube("body0", (-5.5, 8, -5), (4, 1, 4), "foot")
    m.cube("body0", (1.5, 8, -5), (4, 1, 4), "foot")
    m.bone("body1", pivot=(0, 15, 0))
    m.cube("body1", (-5.5, 8, 1), (4, 1, 4), "foot")
    m.cube("body1", (1.5, 8, 1), (4, 1, 4), "foot")
    # die acht Beinknochen bleiben leer (Minecrafts Spinnenmodell braucht sie)
    for name, (pivot, rot) in _LEGS.items():
        m.bone(name, pivot=pivot, rotation=rot)
    _crown(m)
    _knit_cap(m)
    _crystals(m)
    _rider(m)
    return m


# ------------------------------------------------------------------ Zusatzteile (alle oben auf dem Moosball, y=-7 am Kopf)

def _crown(m: Model):
    """Die Krone der Königin: ein Goldreif mit acht Zacken und einem Rubin vorn."""
    m.bone("crown", "head", pivot=(0, -7, 0))
    m.cube("crown", (-5, -3, -5), (10, 3, 1), "gold")
    m.cube("crown", (-5, -3, 4), (10, 3, 1), "gold")
    m.cube("crown", (-5, -3, -4), (1, 3, 8), "gold")
    m.cube("crown", (4, -3, -4), (1, 3, 8), "gold")
    for x, z in ((-5, -5), (4, -5), (-5, 4), (4, 4)):
        m.cube("crown", (x, -5, z), (1, 2, 1), "gold_tip")
    m.cube("crown", (-1, -6, -5), (2, 3, 1), "gold_tip")
    m.cube("crown", (-1, -6, 4), (2, 3, 1), "gold_tip")
    m.cube("crown", (-5, -6, -1), (1, 3, 2), "gold_tip")
    m.cube("crown", (4, -6, -1), (1, 3, 2), "gold_tip")
    m.cube("crown", (-1, -3, -6), (2, 2, 1), "gem")


def _knit_cap(m: Model):
    """Die Strickmütze der Weberin: geripptes Bündchen, gestreifte Kuppe, Bommel."""
    m.bone("knit_cap", "head", pivot=(0, -7, 0))
    m.cube("knit_cap", (-7.5, -1, -7.5), (15, 3, 15), "knit_band")
    m.cube("knit_cap", (-6.5, -3, -6.5), (13, 2, 13), "knit")
    m.cube("knit_cap", (-5, -4, -5), (10, 1, 10), "knit")
    m.cube("knit_cap", (-3, -5, -3), (6, 1, 6), "knit")
    m.cube("knit_cap", (-2, -8, -2), (4, 3, 4), "pom")


def _crystals(m: Model):
    """Drei Kristalle statt des Blattschopfs (Eis bei der Eisspinne, Leere bei den Sternspinnen)."""
    m.bone("crystals", "head", pivot=(0, -7, 0))
    m.bone("crystal_mid", "crystals", pivot=(0, 0, 0.5), rotation=(-6, 45, 0))
    m.cube("crystal_mid", (-1.5, -6, -1.5), (3, 6, 3), "crystal")
    m.cube("crystal_mid", (-1, -8, -1), (2, 2, 2), "crystal")
    m.cube("crystal_mid", (-0.5, -9, -0.5), (1, 1, 1), "crystal")
    m.bone("crystal_left", "crystals", pivot=(3, 0, 1.5), rotation=(8, -20, 24))
    m.cube("crystal_left", (-1, -4, -1), (2, 4, 2), "crystal")
    m.cube("crystal_left", (-0.5, -5, -0.5), (1, 1, 1), "crystal")
    m.bone("crystal_right", "crystals", pivot=(-3, 0, -0.5), rotation=(-10, 15, -26))
    m.cube("crystal_right", (-1, -3, -1), (2, 3, 2), "crystal")
    m.cube("crystal_right", (-0.5, -4, -0.5), (1, 1, 1), "crystal")


def _rider(m: Model):
    """Der Ritter des Spinnenritters in klein: Sattel, Rüstung mit rotem Saum, geschlossener Helm mit Federbusch, in der
    Rechten (-x) die Lanze mit Wimpel, an der Linken (+x) der Schild mit einem grünen Blatt."""
    m.bone("rider", "head", pivot=(0, -7, 0))
    m.cube("rider", (-4, -1, -3.5), (8, 1, 7), "leather")
    m.cube("rider", (-2.5, -3, -1.5), (5, 2, 3), "trim")
    m.cube("rider", (-3, -8, -1.5), (6, 5, 3), "armor")
    m.cube("rider", (-4.5, -8.5, -2), (2, 2, 4), "armor")
    m.cube("rider", (2.5, -8.5, -2), (2, 2, 4), "armor")
    # die Beine links und rechts über den Ball
    m.cube("rider", (-6, -3, -1.5), (3.5, 2, 3), "armor")
    m.cube("rider", (2.5, -3, -1.5), (3.5, 2, 3), "armor")
    m.cube("rider", (-7.5, -2, -1.5), (2, 4, 3), "armor")
    m.cube("rider", (5.5, -2, -1.5), (2, 4, 3), "armor")
    # Kopf: Helm und Federbusch
    m.bone("rider_head", "rider", pivot=(0, -8, 0))
    m.cube("rider_head", (-2.5, -5, -2.5), (5, 5, 5), "helmet")
    m.cube("rider_head", (-0.5, -8, -1), (1, 3, 5), "plume")
    # rechter Arm mit Lanze (nach vorn, -z)
    m.bone("rider_arm_right", "rider", pivot=(-4, -7, 0), rotation=(-50, 0, 0))
    m.cube("rider_arm_right", (-1, 0, -1), (2, 5, 2), "armor")
    m.bone("lance", "rider_arm_right", pivot=(0, 4.5, 0), rotation=(40, 0, 0))
    m.cube("lance", (-0.5, -0.5, -14), (1, 1, 19), "wood")
    m.cube("lance", (-1, -1, -17), (2, 2, 3), "steel")
    m.cube("lance", (-0.5, -4, -14), (1, 3, 4), "trim")
    # linker Arm mit Schild
    m.bone("rider_arm_left", "rider", pivot=(4, -7, 0), rotation=(-20, 0, 0))
    m.cube("rider_arm_left", (-1, 0, -1), (2, 5, 2), "armor")
    m.cube("rider_arm_left", (1, -1, -3), (1, 7, 6), "shield")


# =============================================================================================
# Malen
# =============================================================================================

def _variant(ctx: Ctx) -> str:
    return ctx.params.get("variant")


def _cave(ctx: Ctx) -> bool:
    """Leuchtende Augen (Höhle, Frost, Sterne)."""
    return _variant(ctx) in _GLOW_EYES


def _moss(ctx: Ctx, base: float = 0.5):
    """Moospolster: weich gefleckt, helle Spitzen, dazwischen winzige Blüten (in der Höhle leuchtende Flecken, beim Frost
    Reif und Schneeglitzer, bei den Sternspinnen Sterne und ein violetter Nebel obenauf)."""
    x, y, z = ctx.world
    variant = _variant(ctx)
    n = noise3(x * 0.45, y * 0.45, z * 0.45, 611)
    fine = noise3(x * 1.3, y * 1.3, z * 1.3, 612)
    v = base + (n - 0.5) * 0.34 + (fine - 0.5) * 0.14 + (hash01(ctx.u, ctx.v, 613) - 0.5) * 0.06
    if ctx.face == "top":
        v += 0.08
    elif ctx.face == "bottom":
        v -= 0.18
    col = pick(ctx.pal["moss"], v)
    h = hash01(ctx.u, ctx.v, 614)
    if variant == "moosling_stern":
        if ctx.face != "bottom" and y < 13.0:
            # der Nebel: wie eine Milchstraße schräg über den Rücken
            band = noise3(x * 0.22 + z * 0.12, y * 0.3, z * 0.22, 616)
            if band > 0.52:
                col = mix(col, pick(ctx.pal["nebula"], 0.3 + (band - 0.52) * 1.6), min(0.75, (band - 0.52) * 3.0))
        if ctx.face != "bottom" and h > 0.972:
            star = pick(ctx.pal["flower"], 0.3 + hash01(ctx.v, ctx.u, 617) * 0.7)
            ctx.glow = star
            return star
        return col
    if fine > 0.62 and h > 0.55:
        col = mix(col, pick(ctx.pal["tuft"], 0.4 + fine * 0.5), 0.55)                     # helle Moosspitzen (Reif)
    if ctx.face != "bottom" and h > (0.96 if variant == "moosling_frost" else 0.985):
        col = pick(ctx.pal["flower"], 0.4 + hash01(ctx.v, ctx.u, 615) * 0.6)               # winzige Blüte, Schneeglitzer
        if variant == "moosling_hoehle":
            ctx.glow = col
    if variant == "moosling_hoehle" and n > 0.66 and fine > 0.5 and ctx.face != "bottom":
        glow = pick(ctx.pal["glow"], 0.45 + (n - 0.66) * 1.5)                               # leuchtende Moosflecken
        ctx.glow = glow
        return mix(col, glow, 0.8)
    return col


def _ball(ctx: Ctx):
    return _moss(ctx, 0.5)


def _cap(ctx: Ctx):
    return _moss(ctx, 0.58)


def _underside(ctx: Ctx):
    return _moss(ctx, 0.3)


def _bulge(ctx: Ctx):
    return _moss(ctx, 0.48)


# Gesicht (12 x 10): große Kulleraugen mit Glanzpunkt, rosige Wangen, kleines Lächeln
_FACE = ["............",
         ".WWWW..WWWW.",
         ".WPHW..WPHW.",
         ".WPPW..WPPW.",
         ".WWWW..WWWW.",
         "............",
         "cc........cc",
         "....m..m....",
         ".....mm.....",
         "............"]


def _face(ctx: Ctx):
    if ctx.face != "front":
        return _moss(ctx, 0.5)
    c = _FACE[ctx.t][ctx.s] if ctx.t < len(_FACE) and ctx.s < len(_FACE[0]) else "."
    if c == "W":
        col = pick(ctx.pal["white"], 0.75 + hash01(ctx.s, ctx.t, 621) * 0.2)
        if _cave(ctx):
            ctx.glow = mix(col, pick(ctx.pal["glow"], 0.3), 0.6)
        return col
    if c == "I":
        col = pick(ctx.pal["iris"], 0.45 + (ctx.t - 2) * 0.12)
        if _cave(ctx):
            ctx.glow = col
        return col
    if c == "P":
        return pick(ctx.pal["pupil"], 0.3)
    if c == "H":
        col = pick(ctx.pal["white"], 1.0)                                                    # Glanzpunkt
        if _cave(ctx):
            ctx.glow = col
        return col
    if c == "c":
        return mix(_moss(ctx, 0.55), pick(ctx.pal["cheek"], 0.6), 0.55)                     # Wangen
    if c == "m":
        return pick(ctx.pal["mouth"], 0.4)
    return _moss(ctx, 0.52)


def _foot(ctx: Ctx):
    v = 0.45 + (hash01(ctx.u, ctx.v, 631) - 0.5) * 0.12
    if ctx.face == "top":
        v -= 0.15
    return pick(ctx.pal["foot"], v)


def _stem(ctx: Ctx):
    return pick(ctx.pal["leaf"], 0.3 + hash01(ctx.u, ctx.v, 641) * 0.1)


def _leaf(ctx: Ctx):
    # Blatt mit heller Mittelrippe
    lx, ly, lz = ctx.local
    oz = ctx.cube.origin[2]
    d = ctx.cube.size[2]
    zr = abs((lz - oz) / d * 2 - 1)
    v = 0.55 + (hash01(ctx.u, ctx.v, 651) - 0.5) * 0.12 - zr * 0.12
    if ctx.face in ("top", "bottom") and zr < 0.3:
        v += 0.22
    col = pick(ctx.pal["leaf"], v)
    if _variant(ctx) == "moosling_hoehle" and ctx.face == "top":
        ctx.glow = pick(ctx.pal["glow"], 0.5 + v * 0.3)
    return col


# ------------------------------------------------------------------ Zusatzteile

_SHADE = {"top": 0.2, "front": 0.04, "west": -0.04, "east": -0.04, "back": -0.1, "bottom": -0.3}


def _edge(ctx: Ctx) -> bool:
    return ctx.s == 0 or ctx.t == 0 or ctx.s == ctx.w - 1 or ctx.t == ctx.h - 1


def _gold(ctx: Ctx, tip: bool = False):
    v = 0.5 + _SHADE[ctx.face] + (hash01(ctx.u, ctx.v, 701) - 0.5) * 0.1
    if not tip and ctx.face not in ("top", "bottom") and ctx.t == 1:
        v -= 0.16                                                                          # eingravierte Linie
    if tip and ctx.t == 0:
        v += 0.2
    return pick(ctx.pal["gold"], v)


def _gem(ctx: Ctx):
    if (ctx.s, ctx.t) == (0, 0):
        return pick(ctx.pal["gem"], 0.98)
    return pick(ctx.pal["gem"], 0.5 + _SHADE[ctx.face])


def _knit(ctx: Ctx, band: bool = False):
    """Gestrickt: Maschen als feine V-Reihen; die Kuppe gestreift, das Bündchen gerippt."""
    x, y, z = ctx.world
    stitch = ((ctx.s + ctx.t) % 2) * 0.06 - 0.03
    if band:
        v = 0.55 + (0.08 if ctx.s % 2 == 0 else -0.06) + _SHADE[ctx.face] * 0.5
        return pick(ctx.pal["knit"], v + stitch)
    stripe = int(math.floor(y)) % 2 == 0
    key = "knit2" if stripe else "knit"
    return pick(ctx.pal[key], 0.55 + _SHADE[ctx.face] * 0.6 + stitch)


def _pom(ctx: Ctx):
    x, y, z = ctx.world
    fluff = noise3(x * 1.4, y * 1.4, z * 1.4, 711)
    return pick(ctx.pal["pom"], 0.45 + fluff * 0.5 + _SHADE[ctx.face] * 0.5)


def _crystal(ctx: Ctx):
    """Kristall: unten satt, zur Spitze hin hell; die Kanten blitzen. Bei den Sternspinnen leuchten sie violett."""
    x, y, z = ctx.world
    k = max(0.0, min(1.0, (9.0 - y) / 9.0))
    v = 0.3 + k * 0.5 + _SHADE[ctx.face] * 0.6 + (hash01(ctx.u, ctx.v, 721) - 0.5) * 0.06
    if _edge(ctx):
        v += 0.12
    col = pick(ctx.pal["crystal"], v)
    variant = _variant(ctx)
    if variant == "moosling_stern":
        ctx.glow = pick(ctx.pal["crystal"], 0.3 + k * 0.6)
    elif variant == "moosling_frost" and k > 0.55:
        ctx.glow = pick(ctx.pal["glow"], 0.2 + (k - 0.55) * 0.8)
    return col


def _armor(ctx: Ctx):
    v = 0.42 + _SHADE[ctx.face] + (hash01(ctx.u, ctx.v, 731) - 0.5) * 0.08
    if _edge(ctx):
        v += 0.12                                                                          # helle Plattenkanten
    if ctx.face not in ("top", "bottom") and ctx.t == ctx.h - 1:
        return pick(ctx.pal["trim"], 0.55)                                                # roter Saum
    return pick(ctx.pal["armor"], v)


def _helmet(ctx: Ctx):
    if ctx.face == "front" and ctx.t == 2 and 1 <= ctx.s <= 3:
        return pick(ctx.pal["armor"], 0.02)                                               # Sehschlitz
    if ctx.face == "front" and ctx.t >= 3 and ctx.s == 2:
        return pick(ctx.pal["armor"], 0.75)                                               # Nasengrat
    v = 0.48 + _SHADE[ctx.face] + (hash01(ctx.u, ctx.v, 741) - 0.5) * 0.08
    return pick(ctx.pal["armor"], v + (0.1 if _edge(ctx) else 0.0))


def _plume(ctx: Ctx):
    x, y, z = ctx.world
    v = 0.45 + _SHADE[ctx.face] + (noise3(x * 1.5, y * 1.5, z * 1.5, 751) - 0.5) * 0.3
    return pick(ctx.pal["plume"], v)


def _trim(ctx: Ctx):
    return pick(ctx.pal["trim"], 0.5 + _SHADE[ctx.face] + (hash01(ctx.u, ctx.v, 761) - 0.5) * 0.1)


def _leather(ctx: Ctx):
    v = 0.5 + _SHADE[ctx.face] + (hash01(ctx.u, ctx.v, 771) - 0.5) * 0.12
    if ctx.face == "top" and _edge(ctx):
        v -= 0.18                                                                          # Naht am Rand
    return pick(ctx.pal["leather"], v)


def _wood(ctx: Ctx):
    grain = (hash01(ctx.s, 0, 781) - 0.5) * 0.16
    return pick(ctx.pal["wood"], 0.5 + _SHADE[ctx.face] + grain)


def _steel(ctx: Ctx):
    return pick(ctx.pal["armor"], 0.8 + _SHADE[ctx.face] * 0.5)


# Wappen auf dem Schild (Außenseite 6 x 7): roter Grund, Stahlrand, ein grünes Blatt mit Stiel
_EMBLEM = ["SSSSSS",
           "S..L.S",
           "S.LLLS",
           "SLLLLS",
           "S.LL.S",
           "S..l.S",
           "SSSSSS"]


def _shield(ctx: Ctx):
    if ctx.face == "east":
        c = _EMBLEM[ctx.t][ctx.s] if ctx.t < 7 and ctx.s < 6 else "S"
        if c == "S":
            return pick(ctx.pal["armor"], 0.72)
        if c == "L":
            return pick(ctx.pal["emblem"], 0.55 + (0.15 if ctx.s <= 2 else 0.0))
        if c == "l":
            return pick(ctx.pal["emblem"], 0.3)
        return pick(ctx.pal["trim"], 0.5 + (hash01(ctx.u, ctx.v, 791) - 0.5) * 0.08)
    return pick(ctx.pal["wood"], 0.4 + _SHADE[ctx.face])


def materials(variant: str) -> dict:
    return {
        "ball": _ball,
        "cap": _cap,
        "underside": _underside,
        "bulge": _bulge,
        "face": _face,
        "foot": _foot,
        "stem": _stem,
        "leaf": _leaf,
        "gold": _gold,
        "gold_tip": lambda ctx: _gold(ctx, tip=True),
        "gem": _gem,
        "knit": _knit,
        "knit_band": lambda ctx: _knit(ctx, band=True),
        "pom": _pom,
        "crystal": _crystal,
        "armor": _armor,
        "helmet": _helmet,
        "plume": _plume,
        "trim": _trim,
        "leather": _leather,
        "wood": _wood,
        "steel": _steel,
        "shield": _shield,
    }
