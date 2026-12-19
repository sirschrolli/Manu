"""
Spinnen (seit 1.0 Beta 2 naturgetreu, siehe spider_rig.py): Kopfbrust und Hinterleib an einem dünnen Stiel, acht Beine mit
Schenkel, Knie, Schiene und Fuß, die Knie über dem Rücken; Kieferklauen mit Giftklauen, Taster, Spinnwarzen; acht echte
Augen in der Anordnung ihrer Familie. Haar-Hüllen um Beine und Hinterleib (fast durchsichtig) lassen behaarte Arten
pelzig aussehen. Vorbilder aus der Natur:

  * Waldspinne: eine Wolfsspinne – braun, ein breites helles Mittelband auf der Kopfbrust und helle Seitenbänder, auf dem
    Hinterleib das dunkle Herzmal und helle Winkel, geringelte Beine; die zwei großen Augen leuchten im Dunkeln grünlich
  * Wüstenspinne: eine blonde Vogelspinne – goldene Kopfbrust, dunkler, langhaariger Hinterleib, dunkle Schenkel, goldene Knie
  * Dschungelspinne: eine Rotknie-Vogelspinne – schwarz mit orangem Rand um die Kopfbrust, leuchtend orangen Knien und
    rotbraunen Haaren
  * Schneespinne: eine helle Wolfsspinne – weißgrau mit grauen Bändern und Winkeln
  * Brutmutter (im Spiel 2,3-fach vergrößert): schwarzviolett, ein knochenbleicher Totenkopf auf dem Hinterleib, rote Augen

Die Höhlenspinne (eigene Geometrie, cave_spider.py) malt mit denselben Malern.
"""
from __future__ import annotations

import math

from ..paint import Ctx, hash01, mix, noise3, pick, ramp
from . import spider_rig
from .spider_rig import Rig, leg_along, rel_x

PALETTES = {
    "spinne_wald": {"chitin": ramp("#22170e", "#9a7650", steps=8, hue_shift=0.0), "light": ramp("#8a7050", "#e4caa0", steps=6),
                    "dark": ramp("#0a0705", "#3a2a1c", steps=5), "hair": ramp("#5e4a32", "#e6d2ae", steps=6),
                    "belly": ramp("#0c0907", "#3a2e24", steps=5), "eye": ramp("#020203", "#3a3438", steps=4),
                    "shine": ramp("#0e4a26", "#b4ffd0", steps=4), "fang": ramp("#040303", "#5a3a26", steps=5)},
    "spinne_wueste": {"chitin": ramp("#3a2814", "#dcb87e", steps=8, hue_shift=0.0), "light": ramp("#a8844e", "#f6e4b8", steps=6),
                      "dark": ramp("#140c07", "#4e3622", steps=5), "hair": ramp("#8a6640", "#f8e8c2", steps=6),
                      "belly": ramp("#140d08", "#4a3622", steps=5), "eye": ramp("#030202", "#3e3428", steps=4),
                      "shine": ramp("#4a2a06", "#ffd27a", steps=4), "fang": ramp("#050302", "#4a2e1a", steps=5),
                      "abdomen": ramp("#1c120a", "#5e4028", steps=6), "long": ramp("#7a4426", "#eab27c", steps=5)},
    "spinne_dschungel": {"chitin": ramp("#050405", "#38322f", steps=8, hue_shift=0.0), "light": ramp("#8a2c08", "#ff9244", steps=6),
                         "dark": ramp("#010101", "#141213", steps=5), "hair": ramp("#3a2620", "#b4805e", steps=6),
                         "belly": ramp("#030303", "#1e1c1d", steps=5), "eye": ramp("#020202", "#2a2426", steps=4),
                         "shine": ramp("#3a0606", "#ff6a4a", steps=4), "fang": ramp("#030202", "#3a1e16", steps=5),
                         "rim": ramp("#7a4a22", "#f2b878", steps=5), "abdomen": ramp("#040303", "#2a2220", steps=6),
                         "long": ramp("#4a2014", "#c4683e", steps=5)},
    "spinne_schnee": {"chitin": ramp("#5c636c", "#f6f8fa", steps=8, hue_shift=0.0), "light": ramp("#d2d8de", "#ffffff", steps=6),
                      "dark": ramp("#2a3038", "#7a838e", steps=5), "hair": ramp("#b4bcc6", "#ffffff", steps=6),
                      "belly": ramp("#5a626c", "#c8ced6", steps=5), "eye": ramp("#030304", "#363a42", steps=4),
                      "shine": ramp("#1a3a5a", "#c8e8ff", steps=4), "fang": ramp("#0c0d10", "#4e5660", steps=5)},
    # die Brutmutter (1.15, im Spiel 2,3-fach vergrößert): schwarzviolett, ein knochenbleicher Totenkopf auf dem Hinterleib
    "brutmutter": {"chitin": ramp("#050308", "#3e2c4c", steps=8, hue_shift=0.0), "light": ramp("#5e5248", "#f4ecde", steps=6),
                   "dark": ramp("#010102", "#1a1222", steps=5), "hair": ramp("#241a2e", "#9a88aa", steps=6),
                   "belly": ramp("#0c0810", "#3e2e48", steps=5), "eye": ramp("#030103", "#3a1a22", steps=4),
                   "shine": ramp("#5a0204", "#ff5a3a", steps=4), "fang": ramp("#040204", "#5a1e2e", steps=5),
                   "violet": ramp("#2a1a3e", "#9a6ac8", steps=5)},
}

RIG = Rig(hair=0.45, fang=0.85)


def build():
    return spider_rig.build(RIG, "spider", 256, 128)


# =============================================================================================
# Malen
# =============================================================================================

def _variant(ctx: Ctx) -> str:
    return ctx.params.get("variant")


def _fur(ctx: Ctx, base: float, key: str = "chitin", streak: int = 2, spread: float = 0.12) -> tuple:
    """Behaarter Panzer: feine Haarstriche längs einer Achse, einzelne helle Haarspitzen."""
    x, y, z = ctx.world
    c = [x * 2.2, y * 2.2, z * 2.2]
    c[streak] *= 0.3
    n = noise3(c[0], c[1], c[2], 901)
    v = base + (n - 0.5) * spread + (hash01(ctx.u, ctx.v, 902) - 0.5) * 0.05
    col = pick(ctx.pal[key], v)
    h = hash01(ctx.u, ctx.v // 2, 903)
    if h > 0.95:
        col = mix(col, pick(ctx.pal["hair"], 0.5 + (h - 0.95) * 8), 0.28)
    return col


def _gloss(ctx: Ctx, col: tuple, amount: float) -> tuple:
    """Glanz auf glattem Chitin: oben ein heller Hauch."""
    if ctx.face == "top":
        return mix(col, (255, 255, 255, 255), amount * (0.6 + 0.4 * hash01(ctx.u // 3, ctx.v // 3, 904)))
    return col


def _side_pos(ctx: Ctx) -> float:
    """0 oben .. 1 unten auf einem Quader (Weltrichtung)."""
    if ctx.wrel is not None:
        return ctx.wrel
    oy = ctx.cube.origin[1]
    h = ctx.cube.size[1]
    return 0.5 if h <= 0 else (ctx.local[1] - oy) / h


# ------------------------------------------------------------------ Kopfbrust

def _carapace(ctx: Ctx):
    v = _variant(ctx)
    x, y, z = ctx.world
    ax = abs(x)
    if ctx.face == "bottom":
        return _fur(ctx, 0.45, "belly")
    sp = _side_pos(ctx) if ctx.face != "top" else 0.0
    # Rillen strahlenförmig um die Mittelgrube (bei z = -1.2)
    dz = z + 1.2
    ang = math.atan2(dz, x)
    rad = math.hypot(x, dz)
    furrow = abs(math.sin(ang * 4.0)) < 0.16 and rad > 1.0
    if v in ("spinne_wald", "spinne_schnee", "brutmutter"):
        col = _fur(ctx, 0.34 if v != "spinne_schnee" else 0.6)
        if furrow:
            col = mix(col, pick(ctx.pal["dark"], 0.5), 0.45)
        if v != "brutmutter":
            band = 1.05 + 0.35 * math.sin((z + 5.0) / 6.2 * math.pi)        # helles Mittelband, in der Mitte am breitesten
            if ax < band and ctx.face == "top":
                col = mix(_fur(ctx, 0.5, "light"), col, 0.25)
            if ctx.face != "top" and sp < 0.55 or (ctx.face == "top" and ax > 2.3):
                col = mix(col, pick(ctx.pal["light"], 0.35), 0.55)           # helle Seitenbänder
        else:
            col = mix(col, pick(ctx.pal["violet"], 0.4), 0.18 * (1 - sp))
        if abs(x) < 0.35 and -1.9 < z < -0.5 and ctx.face == "top":
            return pick(ctx.pal["dark"], 0.2)                                   # Mittelgrube
        if ctx.face != "top" and sp > 0.8:
            return pick(ctx.pal["dark"], 0.35)                                  # dunkler Rand
        return col
    if v == "spinne_wueste":
        col = _fur(ctx, 0.62, "chitin", spread=0.1)
        if furrow:
            col = mix(col, pick(ctx.pal["chitin"], 0.3), 0.5)
        if abs(x) < 0.4 and -1.8 < z < -0.6 and ctx.face == "top":
            return pick(ctx.pal["dark"], 0.3)
        if ctx.face != "top" and sp > 0.7:
            return _fur(ctx, 0.5, "light")
        return col
    if v == "spinne_dschungel":
        col = _fur(ctx, 0.25)
        if furrow:
            col = pick(ctx.pal["dark"], 0.4)
        rim = ctx.face != "top" or ax > 2.25
        if rim:
            col = mix(col, _fur(ctx, 0.55, "rim"), 0.85)                        # der orange-beige Rand
        if abs(x) < 0.35 and -1.9 < z < -0.5 and ctx.face == "top":
            return pick(ctx.pal["dark"], 0.1)
        return col
    if v == "hoehlenspinne":
        # glattes, glänzendes Rotbraun, eine dunkle Gabel in der Mitte, dunkler Rand
        col = _gloss(ctx, _fur(ctx, 0.5, spread=0.08), 0.18)
        if ctx.face == "top" and (abs(x) < 0.3 and z > -3.5 or (abs(abs(x) - 0.3 - (-3.5 - z) * 0.35) < 0.28 and z <= -3.5)):
            return pick(ctx.pal["dark"], 0.35)
        if furrow:
            col = mix(col, pick(ctx.pal["dark"], 0.5), 0.3)
        if ctx.face != "top" and sp > 0.6:
            return pick(ctx.pal["dark"], 0.4)
        return col
    return _fur(ctx, 0.4)


def _cephalic(ctx: Ctx):
    v = _variant(ctx)
    x, y, z = ctx.world
    if ctx.face == "bottom":
        return _fur(ctx, 0.4, "belly")
    col = _carapace(ctx)
    # das Augenfeld vorn oben ist dunkler, die Wolfsspinnen haben dort ein schwarzes Feld
    if (ctx.face == "front" and _side_pos(ctx) < 0.45) or (ctx.face == "top" and z < -5.8 and abs(x) < 2.1):
        dark = 0.2 if v != "spinne_schnee" else 0.45
        col = mix(col, pick(ctx.pal["dark"], dark), 0.7)
    elif ctx.face == "front":
        # der Clypeus unter den Augen: behaart, bei der Wolfsspinne hell gesäumt
        col = _fur(ctx, 0.36 if v != "spinne_wueste" else 0.6)
        if v in ("spinne_wald", "spinne_schnee") and _side_pos(ctx) > 0.75:
            col = mix(col, pick(ctx.pal["light"], 0.45), 0.6)
    return col


def _sternum(ctx: Ctx):
    return _fur(ctx, 0.5, "belly")


# ------------------------------------------------------------------ Augen

def _eye(ctx: Ctx, size: str):
    """Glänzend schwarze Linse mit Lichtpunkt; die großen Augen werfen im Dunkeln Licht zurück."""
    col = pick(ctx.pal["eye"], 0.1 + hash01(ctx.u, ctx.v, 905) * 0.08)
    facing = ctx.face in ("front", "top")
    if not facing:
        return pick(ctx.pal["eye"], 0.05)
    if ctx.s == 0 and ctx.t == 0:
        return (226, 232, 236, 255)                                              # Lichtpunkt
    if ctx.s <= 1 and ctx.t <= 1:
        return pick(ctx.pal["eye"], 0.7)
    if size == "big" and 1 <= ctx.s <= 3 and 1 <= ctx.t <= 3:
        # Augenleuchten: nur im Dunkeln zu sehen (die Leucht-Textur), bei Tag bleibt die Linse schwarz
        ctx.glow = pick(ctx.pal["shine"], 0.3 if (ctx.s, ctx.t) == (2, 2) else 0.05)
    return col


# ------------------------------------------------------------------ Mundwerkzeuge

def _chelicera(ctx: Ctx):
    v = _variant(ctx)
    if ctx.face == "front":
        if v in ("spinne_wueste", "spinne_dschungel", "brutmutter"):
            return mix(_fur(ctx, 0.25, "chitin", streak=1), pick(ctx.pal["hair"], 0.45), 0.3)   # dicht behaart
        if v == "spinne_schnee":
            return _fur(ctx, 0.45, "dark", streak=1)
        return _fur(ctx, 0.3, "fang", streak=1)
    if v == "spinne_schnee":
        return _fur(ctx, 0.55, "chitin", streak=1)
    return _gloss(ctx, _fur(ctx, 0.22, "chitin", streak=1), 0.12)


def _fang(ctx: Ctx):
    return pick(ctx.pal["fang"], 0.85 if ctx.face in ("front", "top") else 0.45)


def _palp(ctx: Ctx):
    a = leg_along(ctx)
    v = _variant(ctx)
    col = _fur(ctx, 0.36, streak=2)
    if v == "spinne_dschungel" and a < 0.25:
        return mix(col, pick(ctx.pal["light"], 0.5), 0.6)
    if v in ("spinne_wald", "spinne_schnee") and a > 0.8:
        return pick(ctx.pal["dark"], 0.4)
    return col


def _pedicel(ctx: Ctx):
    return pick(ctx.pal["dark"], 0.4)


def _spinneret(ctx: Ctx):
    return pick(ctx.pal["chitin"], 0.28 + hash01(ctx.u, ctx.v) * 0.08)


# ------------------------------------------------------------------ Hinterleib

# Der Totenkopf der Brutmutter (12 Felder breit, 14 lang; Zeile 0 vorn am Stiel)
_SKULL = ["............",
          "....xXXx....",
          "...XXXXXX...",
          "..xXXXXXXx..",
          "..XooXXooX..",
          "..XooXXooX..",
          "..xXXooXXx..",
          "...xXXXXx...",
          "...X.XX.X...",
          "....x..x....",
          "............",
          "............",
          "............",
          "............"]


def _abdomen_top(ctx: Ctx, xr: float, zr: float):
    """Zeichnung auf dem Rücken des Hinterleibs. xr -1..1 quer, zr 0 vorn (Stiel) .. 1 hinten."""
    v = _variant(ctx)
    if v in ("spinne_wald", "spinne_schnee"):
        light = "light"
        base = _fur(ctx, 0.42 if v == "spinne_wald" else 0.62)
        mott = noise3(ctx.world[0] * 1.3, ctx.world[1], ctx.world[2] * 1.3, 911)
        if mott > 0.62:
            base = mix(base, pick(ctx.pal["dark"], 0.45), 0.35)
        elif mott < 0.3:
            base = mix(base, pick(ctx.pal[light], 0.3), 0.3)
        # vorn das lanzenförmige Herzmal: dunkel, hell gesäumt
        heart_w = 0.26 * (1.0 - zr / 0.48)
        if zr < 0.48:
            if abs(xr) < heart_w:
                return pick(ctx.pal["dark"], 0.4 if v == "spinne_wald" else 0.7)
            if abs(xr) < heart_w + 0.12:
                return pick(ctx.pal[light], 0.55)
        # hinten helle Winkel und Punktpaare
        if zr > 0.45:
            k = (zr - 0.45) * 5.0
            cell = k % 1.0
            chevron = abs(cell - abs(xr) * 0.75) < 0.14 and abs(xr) < 0.7
            if chevron:
                return pick(ctx.pal[light], 0.6)
            if abs(cell - abs(xr) * 0.75 - 0.2) < 0.1 and abs(xr) < 0.6:
                return pick(ctx.pal["dark"], 0.45)
        return base
    if v == "spinne_wueste":
        base = _fur(ctx, 0.4, "abdomen", spread=0.18)
        if hash01(ctx.u, ctx.v // 3, 912) > 0.78:
            base = pick(ctx.pal["long"], 0.4 + hash01(ctx.u, ctx.v, 913) * 0.5)    # lange rötliche Haare
        return base
    if v == "spinne_dschungel":
        base = _fur(ctx, 0.35, "abdomen", spread=0.14)
        if hash01(ctx.u, ctx.v // 3, 914) > 0.74:
            base = pick(ctx.pal["long"], 0.35 + hash01(ctx.u, ctx.v, 915) * 0.55)
        return base
    if v == "hoehlenspinne":
        # ockergelb mit dunklem, gewelltem Blatt (Folium) in der Mitte und dunklen Querwinkeln hinten; glänzend
        base = _gloss(ctx, _fur(ctx, 0.62, "light", spread=0.14), 0.12)
        wave = 0.08 * math.sin(zr * 22.0)
        leaf = (0.62 - 0.4 * abs(zr - 0.42) * 1.6) + wave
        if abs(xr) < leaf:
            col = _fur(ctx, 0.32)
            if abs(xr) > leaf - 0.1:
                col = pick(ctx.pal["dark"], 0.3)                                 # dunkler Saum des Blatts
            if zr > 0.55 and abs(((zr - 0.55) * 6.0) % 1.0 - abs(xr) * 0.6) < 0.16:
                col = pick(ctx.pal["light"], 0.45)                               # helle Winkel im Blatt
            return col
        if noise3(ctx.world[0] * 1.6, ctx.world[1], ctx.world[2] * 1.6, 917) > 0.66:
            return mix(base, pick(ctx.pal["dark"], 0.5), 0.45)                   # Sprenkel
        return base
    if v == "brutmutter":
        base = _fur(ctx, 0.3)
        base = mix(base, pick(ctx.pal["violet"], 0.35), 0.15)
        row = int(zr * len(_SKULL))
        col_i = int((xr + 1.0) / 2.0 * len(_SKULL[0]))
        if 0 <= row < len(_SKULL) and 0 <= col_i < len(_SKULL[0]):
            c = _SKULL[row][col_i]
            if c == "X":
                return mix(pick(ctx.pal["light"], 0.82), base, 0.12)
            if c == "x":
                return mix(pick(ctx.pal["light"], 0.6), base, 0.2)
            if c == "o":
                return pick(ctx.pal["dark"], 0.1)
        return base
    return _fur(ctx, 0.4)


def _abdomen(ctx: Ctx):
    v = _variant(ctx)
    x, y, z = ctx.world
    zr = max(0.0, min(1.0, (z - 2.0) / 11.2))
    xr = max(-1.0, min(1.0, x / 4.6))
    if ctx.face == "bottom":
        col = _fur(ctx, 0.42, "belly")
        if abs(xr) < 0.3 and zr < 0.22:
            return pick(ctx.pal["belly"], 0.75)                                  # Buchlungen
        return col
    if ctx.face == "top":
        return _abdomen_top(ctx, xr, zr)
    sp = _side_pos(ctx)
    if sp > 0.78:
        return _fur(ctx, 0.4, "belly")
    if ctx.face in ("front", "back"):
        return _fur(ctx, 0.3 if v not in ("spinne_schnee",) else 0.55, "chitin" if v not in ("spinne_wueste", "spinne_dschungel") else "abdomen")
    # Flanken: gesprenkelt, zur Mitte hin wie der Rücken
    if sp < 0.3:
        return _abdomen_top(ctx, xr, zr)
    if v in ("spinne_wueste", "spinne_dschungel"):
        return _fur(ctx, 0.32, "abdomen", spread=0.16)
    if v == "hoehlenspinne":
        col = _gloss(ctx, _fur(ctx, 0.5, "light", spread=0.14), 0.08)
        if noise3(ctx.world[0] * 1.6, ctx.world[1] * 1.6, ctx.world[2] * 1.6, 918) > 0.6:
            col = mix(col, pick(ctx.pal["dark"], 0.45), 0.5)
        return col
    col = _fur(ctx, 0.36 if v != "spinne_schnee" else 0.58)
    if hash01(ctx.u // 2, ctx.v // 2, 916) > 0.8:
        col = mix(col, pick(ctx.pal["light"], 0.4), 0.5)
    return col


# ------------------------------------------------------------------ Beine

def _leg(ctx: Ctx, part: str):
    v = _variant(ctx)
    a = leg_along(ctx)
    top = ctx.face == "top"
    if v in ("spinne_wald", "spinne_schnee"):
        base = 0.36 if v == "spinne_wald" else 0.62
        col = _fur(ctx, base, streak=2)
        # geringelt: dunkle Ringe vor den Gelenken, helle Flecken auf den Schenkeln
        if part == "femur" and (0.35 < a < 0.45 or a > 0.88):
            col = mix(col, pick(ctx.pal["dark"], 0.4), 0.65)
        if part == "tibia" and (0.42 < a < 0.55 or a > 0.9):
            col = mix(col, pick(ctx.pal["dark"], 0.4), 0.6)
        if part == "metatarsus" and a > 0.85:
            col = mix(col, pick(ctx.pal["dark"], 0.45), 0.5)
        if part == "patella":
            col = mix(col, pick(ctx.pal["dark"], 0.45), 0.5)
        if part == "femur" and top and 0.1 < a < 0.33:
            col = mix(col, pick(ctx.pal["light"], 0.5), 0.5)
        return col
    if v == "spinne_wueste":
        if part in ("coxa", "femur"):
            return _fur(ctx, 0.32, "dark", streak=2)                              # dunkle Schenkel
        if part == "patella":
            return _fur(ctx, 0.55, "light", streak=2)
        return _fur(ctx, 0.5 if part == "tibia" else 0.58, "chitin", streak=2)
    if v == "spinne_dschungel":
        col = _fur(ctx, 0.2, streak=2)
        if part == "patella":
            return _fur(ctx, 0.62 if top else 0.4, "light", streak=2)            # die roten Knie
        if part == "tibia" and a < 0.22 and ctx.face in ("top", "west", "east"):
            return _fur(ctx, 0.5, "light", streak=2)
        if part in ("tibia", "metatarsus") and a > 0.92:
            return mix(col, pick(ctx.pal["rim"], 0.6), 0.6)                    # helle Säume an den Gelenken
        return col
    if v == "brutmutter":
        col = _fur(ctx, 0.28, streak=2)
        if part == "patella" or a > 0.9:
            col = mix(col, pick(ctx.pal["violet"], 0.45), 0.6)
        return col
    if v == "hoehlenspinne":
        # glatte, lange Beine: rotbraun, vor jedem Gelenk dunkel geringelt
        col = _gloss(ctx, _fur(ctx, 0.48, spread=0.06, streak=2), 0.1)
        if part in ("femur", "tibia", "metatarsus") and a > 0.8:
            col = pick(ctx.pal["dark"], 0.35)
        if part == "femur" and 0.45 < a < 0.55:
            col = mix(col, pick(ctx.pal["dark"], 0.45), 0.5)
        if part == "patella":
            col = pick(ctx.pal["dark"], 0.45)
        return col
    return _fur(ctx, 0.4, streak=2)


def _tarsus(ctx: Ctx):
    v = _variant(ctx)
    a = leg_along(ctx)
    if a > 0.82:
        return pick(ctx.pal["dark"], 0.25)                                       # Krallen
    if v == "spinne_dschungel":
        return _fur(ctx, 0.22, streak=2)
    return _leg(ctx, "tarsus")


# ------------------------------------------------------------------ Haare (fast durchsichtige Hüllen)

_HAIR = {"spinne_wald": 0.05, "spinne_schnee": 0.05, "spinne_wueste": 0.3, "spinne_dschungel": 0.34, "brutmutter": 0.12}


def _hair(ctx: Ctx, body: bool):
    v = _variant(ctx)
    density = _HAIR.get(v, 0.0) * (1.1 if body else 1.0)
    if ctx.face == "bottom":
        density *= 0.5
    # Haarbüschel: je zwei Texel lang in Richtung des Glieds (z)
    h = hash01(ctx.u, ctx.v // 2, 921 + (1 if body else 0))
    if h > density:
        return None
    level = 0.25 + hash01(ctx.u, ctx.v, 922) * 0.5
    if v in ("spinne_wueste", "spinne_dschungel") and body:
        return pick(ctx.pal["long"], level)
    # die Haare kaum heller als der Panzer darunter
    return mix(pick(ctx.pal["chitin"], 0.45), pick(ctx.pal["hair"], level), 0.6)


def materials(variant: str) -> dict:
    return {
        "carapace": _carapace,
        "cephalic": _cephalic,
        "sternum": _sternum,
        "eye_big": lambda ctx: _eye(ctx, "big"),
        "eye_small": lambda ctx: _eye(ctx, "small"),
        "eye_side": lambda ctx: _eye(ctx, "small"),
        "chelicera": _chelicera,
        "fang": _fang,
        "palp": _palp,
        "pedicel": _pedicel,
        "abdomen": _abdomen,
        "spinneret": _spinneret,
        "coxa": lambda ctx: _leg(ctx, "coxa"),
        "femur": lambda ctx: _leg(ctx, "femur"),
        "patella": lambda ctx: _leg(ctx, "patella"),
        "tibia": lambda ctx: _leg(ctx, "tibia"),
        "metatarsus": lambda ctx: _leg(ctx, "metatarsus"),
        "tarsus": _tarsus,
        "hair_leg": lambda ctx: _hair(ctx, False),
        "hair_body": lambda ctx: _hair(ctx, True),
    }
