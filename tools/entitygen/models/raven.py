"""
Rabe (2.5.4): der Kolkrabe – ganz schwarz mit blauviolettem Schimmer, ein schwerer, gebogener Schnabel mit Borsten über den
Nasenlöchern, struppige Kehlfedern, lange Flügel mit gespreizten Handschwingen und ein keilförmiger Schwanz; dunkle Augen,
schwarze Beine. Dazu die Nebelkrähe: Kopf, Kehle, Flügel und Schwanz schwarz, Rücken und Bauch aschgrau.

Knochen (für RavenModel in Java): body (mit head → jaw; wing_l → wing_l_tip, wing_r → wing_r_tip; tail), die Beine
left_leg, right_leg. Ruhehaltung: Flügel ausgebreitet (Gleitflug); zum Stehen legt sie das Modell an.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, hexc, pick, rel_y

CLEAR = (0, 0, 0, 0)

_COMMON = {
    "black": [hexc(c) for c in ("#0c0c0e", "#151517", "#1e1e22", "#29292e", "#36363c", "#47474f")],
    "sheen": [hexc(c) for c in ("#1c1a2c", "#262440", "#302f55", "#3d3d6a", "#4d4f82")],
    "beak": [hexc(c) for c in ("#050506", "#0e0e10", "#1a1a1d", "#2a2a2e", "#3e3e44")],
    "eye": [hexc(c) for c in ("#050505", "#2a1c10", "#4a3420", "#7a6048")],
    "leg": [hexc(c) for c in ("#060607", "#111114", "#1d1d22", "#2a2a30")],
}

PALETTES = {
    "raven": {**_COMMON, "mantle": _COMMON["black"]},
    "hooded_crow": {**_COMMON, "mantle": [hexc(c) for c in ("#4a4c52", "#5e6066", "#73767c", "#888b91", "#9da0a6", "#b2b5ba")]},
}

_LIT = {"top": 0.1, "front": 0.03, "west": 0.0, "east": -0.02, "back": -0.04, "bottom": -0.12}


def build() -> Model:
    m = Model("raven", 64, 48)
    m.tex_res = 2
    # Leib: kräftig, vorn die volle Brust, hinten schmaler zum Schwanz
    m.bone("body", pivot=(0, 18.0, 0))
    m.cube("body", (-2.2, -2.1, -4.0), (4.4, 4.2, 7.8), "body")
    m.cube("body", (-1.9, -1.4, -4.9), (3.8, 3.4, 1.0), "chest")                 # die Brust
    m.cube("body", (-1.7, -1.7, 3.7), (3.4, 2.8, 1.6), "body")                  # zum Schwanz hin schmaler
    m.bone("head", "body", pivot=(0, -1.4, -3.7))
    m.cube("head", (-1.55, -3.4, -3.0), (3.1, 3.2, 3.4), "head")
    m.cube("head", (-1.25, -0.45, -2.7), (2.5, 1.0, 1.9), "hackles")             # die struppige Kehle
    m.cube("head", (-0.55, -2.4, -5.7), (1.1, 1.05, 2.9), "beak")                 # der schwere Schnabel
    m.cube("head", (-0.5, -1.65, -5.85), (1.0, 0.5, 0.6), "beak_tip")             # der Haken
    m.cube("head", (-0.6, -2.55, -3.55), (1.2, 0.4, 0.9), "bristle")              # Borsten über den Nasenlöchern
    m.cube("head", (1.5, -2.75, -2.1), (0.12, 0.7, 0.7), "eye")
    m.cube("head", (-1.62, -2.75, -2.1), (0.12, 0.7, 0.7), "eye")
    m.bone("jaw", "head", pivot=(0, -1.35, -3.0))
    m.cube("jaw", (-0.5, 0, -2.5), (1.0, 0.55, 2.5), "beak_lower")
    # Flügel: lang, mit gespreizten Handschwingen; ausgebreitet in der Ruhehaltung
    m.bone("wing_l", "body", pivot=(2.1, -1.7, -2.3))
    m.cube("wing_l", (0, -0.3, -0.6), (5.0, 0.6, 4.6), "wing")
    m.bone("wing_l_tip", "wing_l", pivot=(5.0, 0, 0))
    m.cube("wing_l_tip", (0, -0.25, -0.4), (6.6, 0.5, 3.8), "wing_tip")
    m.bone("wing_r", "body", pivot=(-2.1, -1.7, -2.3))
    m.cube("wing_r", (-5.0, -0.3, -0.6), (5.0, 0.6, 4.6), "wing")
    m.bone("wing_r_tip", "wing_r", pivot=(-5.0, 0, 0))
    m.cube("wing_r_tip", (-6.6, -0.25, -0.4), (6.6, 0.5, 3.8), "wing_tip")
    # keilförmiger Schwanz
    m.bone("tail", "body", pivot=(0, -1.0, 5.0))
    m.cube("tail", (-1.8, -0.3, -0.4), (3.6, 0.6, 4.4), "tail")
    # Beine: kräftige Läufe, drei Zehen vorn, eine hinten
    for side, sx in (("left", 1), ("right", -1)):
        m.bone(f"{side}_leg", pivot=(0.95 * sx, 20.0, 0.5))
        m.cube(f"{side}_leg", (-0.35, 0, -0.35), (0.7, 3.8, 0.7), "leg")
        m.cube(f"{side}_leg", (-0.85, 3.75, -1.7), (1.7, 0.25, 1.6), "foot")
        m.cube(f"{side}_leg", (-0.2, 3.75, -0.1), (0.4, 0.25, 0.9), "foot")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _feather(ctx: Ctx, key: str, v: float) -> tuple:
    return pick(ctx.pal[key], v + _LIT[ctx.face] + (hash01(ctx.u, ctx.v // 2, 811) - 0.5) * 0.08)


def _glossy(ctx: Ctx, v: float) -> tuple:
    """Schwarz mit leisem blauviolettem Schimmer: nur hier und da eine Federkante, oben und an den Flanken."""
    h = hash01(ctx.u // 2, ctx.v, 923)
    if ctx.face in ("top", "west", "east") and h > 0.88:
        return pick(ctx.pal["sheen"], 0.1 + (h - 0.88) * 4.0)
    # Federreihen: jede dritte Zeile mit helleren Kanten (versetzt wie Schuppen)
    edge = 0.1 if ctx.v % 3 == 0 and (ctx.u + ctx.v // 3) % 2 == 0 else 0.0
    return _feather(ctx, "black", v + edge)


def _is_crow(ctx: Ctx) -> bool:
    return ctx.params.get("variant") == "hooded_crow"


def _body(ctx: Ctx):
    if _is_crow(ctx):
        shaft = -0.14 if (ctx.u * 3 + ctx.v) % 7 == 0 else 0.0                 # feine dunkle Federschäfte
        return _feather(ctx, "mantle", 0.62 + shaft)                           # aschgrauer Rücken und Bauch
    return _glossy(ctx, 0.55 if ctx.face != "bottom" else 0.42)


def _chest(ctx: Ctx):
    if _is_crow(ctx):
        # die schwarze Kehle reicht als Latz auf die Brust
        if rel_y(ctx) < 0.45 or ctx.face == "top":
            return _glossy(ctx, 0.5)
        return _feather(ctx, "mantle", 0.66)
    return _glossy(ctx, 0.5)


def _head(ctx: Ctx):
    return _glossy(ctx, 0.6)


def _hackles(ctx: Ctx):
    """Struppige Kehlfedern: dunkel, mit hellen Spitzen in Streifen."""
    if (ctx.u + ctx.v) % 3 == 0:
        return _feather(ctx, "black", 0.78)
    return _feather(ctx, "black", 0.42)


def _beak(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    v = 0.5 + _LIT[ctx.face]
    if ctx.face == "top" and 0.2 < rs < 0.8:
        v += 0.18                                                              # der Glanz auf dem First
    return pick(ctx.pal["beak"], v)


def _beak_tip(ctx: Ctx):
    return pick(ctx.pal["beak"], 0.62 + _LIT[ctx.face])


def _beak_lower(ctx: Ctx):
    return pick(ctx.pal["beak"], 0.4 + _LIT[ctx.face])


def _bristle(ctx: Ctx):
    if ctx.face in ("top", "west", "east", "front") and (ctx.u + ctx.v) % 2 == 0:
        return _feather(ctx, "black", 0.7)
    return _feather(ctx, "black", 0.5)


def _eye(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if ctx.face not in ("west", "east"):
        return _feather(ctx, "black", 0.5)
    if abs(rs - 0.4) < 0.15 and abs(rt - 0.4) < 0.15:
        return pick(ctx.pal["eye"], 0.95)                                       # das Glanzlicht
    if abs(rs - 0.5) < 0.38 and abs(rt - 0.5) < 0.38:
        return pick(ctx.pal["eye"], 0.25)
    return _feather(ctx, "black", 0.45)


def _wing(ctx: Ctx):
    """Innenflügel: oben schwarz glänzend mit Deckfedern in Reihen, unten matter."""
    lz = ctx.local[2]
    if ctx.face == "bottom":
        return _feather(ctx, "black", 0.32)
    if ctx.face == "top":
        row = int((lz + 0.6) * 1.5) % 2
        return _glossy(ctx, 0.52 + row * 0.06)
    return _feather(ctx, "black", 0.4)


def _wing_tip(ctx: Ctx):
    """Handschwingen: außen gespreizte 'Finger' mit Lücken dazwischen."""
    lx = abs(ctx.local[0])
    lz = ctx.local[2]
    if lx > 4.6:
        k = (lz + 0.4) / 3.8                                                    # 0 vorn .. 1 hinten
        finger = int(k * 5.0)
        frac = k * 5.0 - finger
        tip = 6.6 - finger * 0.35                                               # die hinteren Finger kürzer
        if frac > 0.72 or lx > tip:
            return CLEAR
        if ctx.face == "east":
            return _feather(ctx, "black", 0.35)
    if ctx.face == "east":
        return CLEAR
    if ctx.face == "bottom":
        return _feather(ctx, "black", 0.28)
    if ctx.face == "top":
        return _glossy(ctx, 0.5 + (0.05 if int(lx * 2) % 3 == 0 else 0.0))
    return _feather(ctx, "black", 0.38)


def _tail(ctx: Ctx):
    """Keilförmig: hinten in der Mitte am längsten."""
    lx = abs(ctx.local[0])
    lz = ctx.local[2]
    limit = 1.8 - max(0.0, lz - 2.2) * 0.85
    if lx > limit:
        return CLEAR
    if ctx.face == "back":
        return _feather(ctx, "black", 0.3)
    if ctx.face in ("west", "east"):
        return CLEAR if lz > 2.2 else _feather(ctx, "black", 0.35)
    if ctx.face == "bottom":
        return _feather(ctx, "black", 0.3)
    stripe = 0.06 if int(lx * 3) % 2 == 0 else 0.0
    return _glossy(ctx, 0.48 + stripe)


def _leg(ctx: Ctx):
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if rt < 0.3:
        return _feather(ctx, "black", 0.45)                                     # oben befiedert
    return pick(ctx.pal["leg"], 0.45 + _LIT[ctx.face] + (0.1 if ctx.t % 2 == 0 else 0.0))


def _foot(ctx: Ctx):
    return pick(ctx.pal["leg"], 0.5 + _LIT[ctx.face])


def materials(variant: str) -> dict:
    return {"body": _body, "chest": _chest, "head": _head, "hackles": _hackles, "beak": _beak, "beak_tip": _beak_tip,
            "beak_lower": _beak_lower, "bristle": _bristle, "eye": _eye, "wing": _wing, "wing_tip": _wing_tip, "tail": _tail,
            "leg": _leg, "foot": _foot}
