"""
Brieftaube (3.4.9): eine rundliche Taube mit vollem Kropf, kleinem Kopf und schlankem Schnabel mit weißer Wachshaut; der Hals
schillert grün und violett, die Augen leuchten orange, die kurzen Läufe sind korallenrot. Lange, spitze Flügel, ein gerader
Schwanz mit dunkler Endbinde.

Gestalten: blaugrau (die klassische Brieftaube: taubenblau mit zwei schwarzen Flügelbinden, hellem Bürzel und schillerndem
Hals), weiss (die weiße Taube, dunkle Augen und rosiger Schnabel) und braun (rotgehämmert: beige mit rotbraunen Flügelbinden,
Hammerflecken und kupfern schillerndem Hals).

Gezähmt trägt sie einen blauen Fußring (eigener Knochen "ring", nur sichtbar, wenn sie zahm ist). Was sie trägt, sitzt am Bein:
ein Briefröhrchen aus Messing mit rotem Siegel ("capsule", linkes Bein) oder ein Lederbeutelchen ("pouch", rechtes Bein).

Knochen (für PigeonModel in Java): body (mit head → crop; wing_l → wing_l_tip, wing_r → wing_r_tip; tail), die Beine
left_leg (→ ring, capsule) und right_leg (→ pouch). Ruhehaltung: Flügel ausgebreitet (Gleitflug); zum Stehen legt sie das
Modell an.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

CLEAR = (0, 0, 0, 0)

_COMMON = {
    "leg": ramp("#5a1418", "#ff8a80", steps=6, hue_shift=0.02),
    "claw": ramp("#140e0e", "#4a3e3e", steps=4),
    "cere": ramp("#a8a49a", "#ffffff", steps=4),
    "brass": ramp("#5a3a0a", "#ffe08a", steps=6, hue_shift=0.02),
    "seal": ramp("#4a0808", "#e84a3a", steps=5),
    "leather": ramp("#2a1408", "#b07040", steps=6),
    "string": ramp("#6a5a3a", "#f4e6bc", steps=4),
    "ring": ramp("#0a2264", "#6aa8ff", steps=5),
}


def _look(plumage, head, green, purple, bar, beak, eye) -> dict:
    pal = dict(_COMMON)
    pal["plumage"] = ramp(*plumage, steps=8)
    pal["head"] = ramp(*head, steps=7)
    pal["green"] = ramp(*green, steps=6)
    pal["purple"] = ramp(*purple, steps=6)
    pal["bar"] = ramp(*bar, steps=5)
    pal["beak"] = ramp(*beak, steps=5)
    pal["eye"] = ramp(*eye, steps=5)
    return pal


PALETTES = {
    "blaugrau": _look(("#3a4250", "#d4dbe6"), ("#2c323e", "#a4aebe"), ("#0e3426", "#74dca8"), ("#36163e", "#c888e0"),
                      ("#0c0e12", "#464c56"), ("#161618", "#6a6a72"), ("#6a1a04", "#ffa848")),
    "weiss": _look(("#8e8a82", "#ffffff"), ("#8e8a82", "#ffffff"), ("#8e8a82", "#ffffff"), ("#8e8a82", "#ffffff"),
                   ("#8e8a82", "#ffffff"), ("#7a5452", "#f0c8c0"), ("#120806", "#6a3a26")),
    "braun": _look(("#5c4c46", "#ece2d8"), ("#4a2e26", "#c89a84"), ("#3a1e12", "#dca070"), ("#4a1626", "#e888a8"),
                   ("#3a1206", "#b0542e"), ("#2a2224", "#8a7a7a"), ("#6a1a04", "#ffa848")),
}

_LIT = {"top": 0.1, "front": 0.03, "west": 0.0, "east": -0.02, "back": -0.04, "bottom": -0.12}


def build() -> Model:
    m = Model("carrier_pigeon", 64, 48)
    m.tex_res = 2
    # Leib: rundlich, vorn die volle Brust, hinten schmaler zum Bürzel
    m.bone("body", pivot=(0, 18.95, 0))
    m.cube("body", (-2.0, -2.0, -2.8), (4.0, 4.0, 5.8), "body")
    m.cube("body", (-1.7, -2.45, -2.2), (3.4, 0.5, 4.8), "back")                # der runde Rücken
    m.cube("body", (-1.7, 1.95, -2.2), (3.4, 0.5, 4.2), "belly")                # der runde Bauch
    m.cube("body", (-1.85, -1.5, -3.75), (3.7, 3.4, 1.0), "breast")             # die volle Brust
    m.cube("body", (-1.5, -1.7, 2.95), (3.0, 2.6, 1.2), "rump")                 # zum Bürzel hin schmaler
    # kleiner Kopf auf kurzem, dickem Hals; der Kropf (eigener Knochen) bläht sich beim Gurren
    m.bone("head", "body", pivot=(0, -1.7, -2.9))
    m.bone("crop", "head", pivot=(0, -0.3, -0.6))
    m.cube("crop", (-1.35, -1.25, -1.0), (2.7, 2.4, 2.1), "crop")
    m.cube("head", (-1.1, -3.35, -2.45), (2.2, 2.15, 2.3), "head")
    m.cube("head", (-0.27, -2.3, -3.45), (0.54, 0.48, 1.2), "beak")              # der schlanke Schnabel
    m.cube("head", (-0.4, -2.68, -2.75), (0.8, 0.42, 0.5), "cere")               # die weiße Wachshaut
    m.cube("head", (1.05, -2.95, -1.75), (0.1, 0.65, 0.65), "eye")
    m.cube("head", (-1.15, -2.95, -1.75), (0.1, 0.65, 0.65), "eye")
    # Flügel: lang und spitz; ausgebreitet in der Ruhehaltung
    # (angelegt hängen sie senkrecht an den Flanken – darum sitzt die Schulter außen am Leib)
    m.bone("wing_l", "body", pivot=(2.0, -1.8, -1.9))
    m.cube("wing_l", (0, -0.3, -0.4), (4.2, 0.6, 3.6), "wing")
    m.bone("wing_l_tip", "wing_l", pivot=(4.2, 0, 0))
    m.cube("wing_l_tip", (0, -0.25, -0.3), (5.4, 0.5, 3.2), "wing_tip")
    m.bone("wing_r", "body", pivot=(-2.0, -1.8, -1.9))
    m.cube("wing_r", (-4.2, -0.3, -0.4), (4.2, 0.6, 3.6), "wing")
    m.bone("wing_r_tip", "wing_r", pivot=(-4.2, 0, 0))
    m.cube("wing_r_tip", (-5.4, -0.25, -0.3), (5.4, 0.5, 3.2), "wing_tip")
    # gerader Schwanz mit dunkler Endbinde
    m.bone("tail", "body", pivot=(0, -1.0, 3.9))
    m.cube("tail", (-1.4, -0.3, -0.5), (2.8, 0.6, 3.8), "tail")
    # Beine: kurze, korallenrote Läufe, oben befiedert; drei Zehen vorn, eine hinten
    for side, sx in (("left", 1), ("right", -1)):
        m.bone(f"{side}_leg", pivot=(0.85 * sx, 21.15, 0.3))
        m.cube(f"{side}_leg", (-0.3, 0, -0.3), (0.6, 2.6, 0.6), "leg")
        m.cube(f"{side}_leg", (-0.75, 2.6, -1.55), (1.5, 0.25, 1.5), "foot")
        m.cube(f"{side}_leg", (-0.15, 2.6, -0.05), (0.3, 0.25, 0.75), "foot")
    # gezähmt: der Fußring; die Fracht: Briefröhrchen (links) oder Beutelchen (rechts)
    m.bone("ring", "left_leg", pivot=(0, 1.75, 0))
    m.cube("ring", (-0.45, 0, -0.45), (0.9, 0.45, 0.9), "ring")
    m.bone("capsule", "left_leg", pivot=(0.3, 0.85, 0))
    m.cube("capsule", (0, -0.5, -0.55), (1.1, 1.8, 1.1), "capsule")
    m.bone("pouch", "right_leg", pivot=(-0.3, 0.8, 0))
    m.cube("pouch", (-1.7, -0.35, -0.85), (1.7, 1.8, 1.7), "pouch")
    m.cube("pouch", (-1.45, -0.75, -0.6), (1.2, 0.4, 1.2), "pouch_neck")        # zugeschnürt
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _variant(ctx: Ctx) -> str:
    return ctx.params.get("variant", "blaugrau")


def _feather(ctx: Ctx, key: str, v: float) -> tuple:
    """Weiches Gefieder: große, ruhige Flächen, dazu kurze Federreihen mit hellen Kanten."""
    x, y, z = ctx.world
    n = noise3(x * 0.35, y * 0.35, z * 0.35, 17)
    edge = 0.07 if ctx.v % 3 == 0 and (ctx.u + ctx.v // 3) % 2 == 0 else 0.0
    return pick(ctx.pal[key], v + _LIT[ctx.face] + (n - 0.5) * 0.16 + edge + (hash01(ctx.u, ctx.v // 2, 811) - 0.5) * 0.05)


def _sheen(ctx: Ctx, v: float) -> tuple:
    """Der schillernde Hals: grüne und violette Flecken, die ineinander übergehen."""
    if _variant(ctx) == "weiss":
        return _feather(ctx, "plumage", v + 0.05)
    x, y, z = ctx.world
    n = noise3(x * 0.55, y * 0.7, z * 0.55, 41)
    green = pick(ctx.pal["green"], v + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 7) - 0.5) * 0.12)
    purple = pick(ctx.pal["purple"], v + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 9) - 0.5) * 0.12)
    t = min(1.0, max(0.0, (n - 0.38) * 4.0))
    return mix(purple, green, t)


def _checker(ctx: Ctx) -> float:
    """Rotgehämmert: ein Muster kleiner, rotbrauner Hammerflecken auf den Deckfedern der Flügel (0 = keiner, 1 = voll)."""
    if _variant(ctx) != "braun":
        return 0.0
    cell = (ctx.u // 2 + ctx.v // 2) % 2 == 0
    return 1.0 if cell and hash01(ctx.u // 2, ctx.v // 2, 313) > 0.2 else 0.0


def _body(ctx: Ctx):
    if ctx.face == "bottom":
        return _feather(ctx, "plumage", 0.6)
    if ctx.face == "front":
        return _sheen(ctx, 0.48)
    # der Hals schillert bis auf die Schultern
    if ctx.face in ("west", "east") and ctx.local[2] < -2.0 and rel_y(ctx) < 0.5:
        return _sheen(ctx, 0.5)
    v = 0.6 if ctx.face != "top" else 0.55
    return _feather(ctx, "plumage", v)


def _back(ctx: Ctx):
    v = 0.55 if ctx.face == "top" else 0.6
    return _feather(ctx, "plumage", v)


def _belly(ctx: Ctx):
    return _feather(ctx, "plumage", 0.64 if ctx.face != "bottom" else 0.58)


def _breast(ctx: Ctx):
    # oben schillert die Brust noch, darunter wird sie hell und taubengrau (bei der braunen rosig-beige)
    if ctx.face == "top" or rel_y(ctx) < 0.4:
        return _sheen(ctx, 0.52)
    return _feather(ctx, "plumage", 0.66)


def _rump(ctx: Ctx):
    # der helle Bürzel der Felsentaube
    if ctx.face == "top" and _variant(ctx) == "blaugrau":
        return _feather(ctx, "plumage", 0.86)
    return _feather(ctx, "plumage", 0.62)


def _crop(ctx: Ctx):
    if ctx.face == "top":
        return _feather(ctx, "head", 0.5)
    if ctx.face == "front" and _variant(ctx) != "weiss":
        # vorn an der Kehle schimmert der Hals nur matt und geht nach unten in das Grau der Brust über
        return mix(_sheen(ctx, 0.46), _feather(ctx, "plumage", 0.56), 0.45 + 0.35 * rel_y(ctx))
    return _sheen(ctx, 0.5)


def _head(ctx: Ctx):
    v = 0.5 if _variant(ctx) != "weiss" else 0.82
    if ctx.face == "front":
        v += 0.05
    return _feather(ctx, "head", v)


def _beak(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    v = 0.45 + _LIT[ctx.face]
    if ctx.face == "top" and 0.2 < rs < 0.8:
        v += 0.15
    return pick(ctx.pal["beak"], v)


def _cere(ctx: Ctx):
    # die Wachshaut: weiß und etwas körnig
    v = 0.75 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 5) - 0.5) * 0.25
    return pick(ctx.pal["cere"], v)


def _eye(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if ctx.face not in ("west", "east"):
        return _feather(ctx, "head", 0.5)
    if abs(rs - 0.5) < 0.2 and abs(rt - 0.5) < 0.2:
        return (14, 10, 10, 255)                                                 # die Pupille
    if abs(rs - 0.36) < 0.12 and abs(rt - 0.32) < 0.12:
        return (255, 246, 230, 255)                                              # das Glanzlicht
    return pick(ctx.pal["eye"], 0.7)


def _wing(ctx: Ctx):
    """
    Innenflügel: taubenblau mit zwei Binden quer über die hinteren Deckfedern. Angelegt kehrt der Flügel seine Unterseite nach
    außen (er hängt an der Flanke) – darum tragen beide Seiten die Binden, die Unterseite etwas heller.
    """
    lx = abs(ctx.local[0])
    if ctx.face not in ("top", "bottom"):
        return _feather(ctx, "plumage", 0.5)
    under = ctx.face == "bottom"
    if _variant(ctx) != "weiss" and (2.25 < lx < 2.8 or 3.35 < lx < 3.9):
        return pick(ctx.pal["bar"], 0.48 + (0.12 if under else 0.0) + (hash01(ctx.u, ctx.v, 3) - 0.5) * 0.1)
    col = _feather(ctx, "plumage", 0.78 if under else 0.6)                    # unten gegen den Schatten der Unterseite
    if _checker(ctx) > 0 and 0.5 < lx < 2.2:
        col = mix(col, pick(ctx.pal["bar"], 0.68), 0.55)
    return col


def _wing_tip(ctx: Ctx):
    """Handschwingen: lang und spitz, nach außen dunkler (bei der weißen ganz weiß)."""
    lx = abs(ctx.local[0])
    lz = ctx.local[2]
    front = -0.3 + max(0.0, lx - 3.8) * 0.55                                      # Vorderkante biegt zur Spitze hin nach hinten
    back = 2.9 - lx * 0.38                                                       # Hinterkante läuft zur Spitze hin nach vorn
    if lz < front or lz > back:
        return CLEAR
    if ctx.face == "east":
        return CLEAR
    dark = 0.0 if _variant(ctx) == "weiss" else min(1.0, max(0.0, (lx - 2.4) / 3.0))
    if ctx.face not in ("top", "bottom"):
        return _feather(ctx, "plumage", 0.45 - dark * 0.2)
    # einzelne Schwungfedern: feine dunkle Schäfte schräg nach außen (auch unten: angelegt liegt die Unterseite außen)
    shaft = -0.08 if int((lz + lx * 0.35) * 2.2) % 3 == 0 else 0.0
    col = _feather(ctx, "plumage", (0.72 if ctx.face == "bottom" else 0.56) - dark * 0.38 + shaft)
    if _variant(ctx) == "braun":
        col = mix(col, pick(ctx.pal["bar"], 0.7), dark * 0.5)
    return col


def _tail(ctx: Ctx):
    """Gerade, am Ende leicht gerundet; dunkle Endbinde, die äußeren Federn mit hellem Saum."""
    lx = abs(ctx.local[0])
    lz = ctx.local[2]
    if lz > 2.9 and lx > 1.45 - (lz - 2.9) * 0.9:
        return CLEAR
    if ctx.face in ("west", "east"):
        return _feather(ctx, "plumage", 0.5)
    if ctx.face == "bottom":
        return _feather(ctx, "plumage", 0.55)
    band = 2.55 < lz < 3.25 and _variant(ctx) != "weiss"
    if band:
        return pick(ctx.pal["bar"], 0.4 + (hash01(ctx.u, ctx.v, 21) - 0.5) * 0.1)
    if lx > 1.15 and _variant(ctx) == "blaugrau":
        return _feather(ctx, "plumage", 0.85)                                    # heller Außensaum
    stripe = 0.05 if int(lx * 3) % 2 == 0 else 0.0
    return _feather(ctx, "plumage", 0.55 + stripe)


def _leg(ctx: Ctx):
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if rt < 0.28:
        return _feather(ctx, "plumage", 0.6)                                     # oben befiedert
    return pick(ctx.pal["leg"], 0.55 + _LIT[ctx.face] + (0.08 if ctx.t % 2 == 0 else -0.04))


def _foot(ctx: Ctx):
    lz = ctx.local[2]
    if lz < -1.25 and ctx.face in ("top", "front"):
        return pick(ctx.pal["claw"], 0.45)                                       # die Krallen
    return pick(ctx.pal["leg"], 0.5 + _LIT[ctx.face] + (0.06 if (ctx.u + ctx.v) % 3 == 0 else 0.0))


def _ring(ctx: Ctx):
    v = 0.55 + _LIT[ctx.face]
    if ctx.face in ("west", "east", "front", "back") and ctx.t == 0:
        v += 0.25                                                                # die blanke Oberkante
    return pick(ctx.pal["ring"], v)


def _capsule(ctx: Ctx):
    """Das Briefröhrchen: Messing mit zwei dunklen Ringen, unten das rote Siegel."""
    rt = rel_y(ctx) if ctx.face not in ("top", "bottom") else (0.0 if ctx.face == "top" else 1.0)
    if rt > 0.78:
        return pick(ctx.pal["seal"], 0.55 + _LIT[ctx.face] + (0.15 if (ctx.u + ctx.v) % 2 == 0 else 0.0))
    if 0.18 < rt < 0.28 or 0.58 < rt < 0.68:
        return pick(ctx.pal["brass"], 0.3 + _LIT[ctx.face])
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    glint = 0.2 if 0.25 < rs < 0.45 and ctx.face in ("west", "east", "front", "back") else 0.0
    return pick(ctx.pal["brass"], 0.6 + _LIT[ctx.face] + glint)


def _pouch(ctx: Ctx):
    """Das Beutelchen: weiches Leder mit einer Schnur über Kreuz."""
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if ctx.face in ("west", "east", "front", "back") and (abs(rs - 0.5) < 0.12 or abs(rt - 0.42) < 0.1):
        return pick(ctx.pal["string"], 0.6 + _LIT[ctx.face])
    if ctx.face == "top" and (abs(rs - 0.5) < 0.12 or abs(rt - 0.5) < 0.12):
        return pick(ctx.pal["string"], 0.65)
    n = hash01(ctx.u, ctx.v, 77)
    return pick(ctx.pal["leather"], 0.55 + _LIT[ctx.face] + (n - 0.5) * 0.14 - (0.08 if rt > 0.8 else 0.0))


def _pouch_neck(ctx: Ctx):
    if ctx.face in ("west", "east", "front", "back") and ctx.t == ctx.h - 1:
        return pick(ctx.pal["string"], 0.55)
    return pick(ctx.pal["leather"], 0.62 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 78) - 0.5) * 0.12)


def materials(variant: str) -> dict:
    return {"body": _body, "back": _back, "belly": _belly, "breast": _breast, "rump": _rump, "crop": _crop, "head": _head, "beak": _beak, "cere": _cere,
            "eye": _eye, "wing": _wing, "wing_tip": _wing_tip, "tail": _tail, "leg": _leg, "foot": _foot, "ring": _ring,
            "capsule": _capsule, "pouch": _pouch, "pouch_neck": _pouch_neck}
