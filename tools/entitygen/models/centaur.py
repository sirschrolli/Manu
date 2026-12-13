"""
Zentaur (3.4.6): das Reitervolk der Steppen. Unten ein kräftiges Steppenpferd – tiefe Brust, runde Kruppe, Beine mit Gelenk und
Hufen, ein langer Schweif –, oben ein Mensch: ein Wams aus Lamellen (gehärtete Lederplättchen, mit Riemen verschnürt), um die
Hüfte eine gewebte Schärpe mit Knoten, vorn über der Pferdebrust ein Lederschurz mit Fransen, die Unterarme in Lederschienen, über
der linken Schulter ein Fellkragen. Auf dem Rücken hängt schräg der Köcher (der Riemen läuft quer über die Brust), auf dem
Pferderücken liegt eine Filzdecke mit Borte und Rautenmuster. Den Bogen hält der Zentaur in der Hand (das Bild des Gegenstands,
nicht im Modell).

Kopf: ein Stirnband in der Farbe der Schärpe mit einer Bronzescheibe, das Haar im Zopf am Hinterkopf; die Frauen tragen dazu zwei
lange Zöpfe vor den Schultern, der alte Schimmel einen langen Bart. Was eine Gestalt nicht trägt, ist in ihrem Bild durchsichtig
(ein Modell für alle).

Gestalten (Fell, Haar, Haut, Stoffe): Fuchs (rotbraun, kupfernes Haar, kurzer Bart, eine weiße Fessel), Rappe (schwarz mit blauem
Glanz, eine Frau mit schwarzen Zöpfen), Schimmel (apfelgrau, ein alter Mann mit weißem Bart), Falbe (goldgelb mit Aalstrich und
dunklen Beinen, eine Frau mit dunklen Zöpfen) und Schecke (weiß und braun gefleckt, ein junger Mann).

Knochen (für CentaurModel in Java): body (der Pferdeleib; Drehpunkt über der Hinterhand, damit er sich aufbäumen kann) mit torso
(→ head → ponytail → ponytail_tip, braid_l, braid_r, beard; left_arm, right_arm; quiver), tail → tail_hair und den Beinen
left_front_leg → left_front_shin, right_front_leg → right_front_shin, left_hind_leg → left_hind_shin, right_hind_leg →
right_hind_shin.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, Voronoi3D, hash01, mix, noise3, pick, ramp, rel_y

# ---------------------------------------------------------------------------------------------- Farben

_GEAR = {
    "leather": ramp("#24120a", "#a8703e", steps=7),
    "lamellar": ramp("#240c06", "#b8643a", steps=8, hue_shift=0.02),
    "lace": ramp("#140806", "#5a3420", steps=4),
    "bronze": ramp("#4a2a0a", "#ffe28a", steps=7, hue_shift=0.02),
    "fur": ramp("#231e1c", "#d2c8ba", steps=7, hue_shift=0.0),
    "feather": ramp("#6a6a6e", "#ffffff", steps=5, hue_shift=0.0),
    "feather_dark": ramp("#140c0a", "#5a3e30", steps=4),
    "shaft": ramp("#3a2410", "#c89a5a", steps=5),
    "white": ramp("#9c9a96", "#ffffff", steps=6, hue_shift=0.0),
    "eyewhite": ramp("#b8b0a8", "#fffaf4", steps=4, hue_shift=0.0),
    "paint": ramp("#5a1406", "#e0602a", steps=5),
    "lip": ramp("#5a2018", "#d0786a", steps=5),
}


def _look(coat, points, hair, skin, iris, sash, accent, felt, felt_accent, horn=("#1c1614", "#6a5a50")) -> dict:
    pal = dict(_GEAR)
    pal["coat"] = ramp(*coat, steps=9)
    pal["points"] = ramp(*points, steps=7)
    pal["hair"] = ramp(*hair, steps=8)
    pal["skin"] = ramp(*skin, steps=8, hue_shift=-0.02)
    pal["iris"] = ramp(*iris, steps=5)
    pal["sash"] = ramp(*sash, steps=7)
    pal["accent"] = ramp(*accent, steps=6)
    pal["felt"] = ramp(*felt, steps=7)
    pal["felt_accent"] = ramp(*felt_accent, steps=6)
    pal["horn"] = ramp(*horn, steps=5)
    pal["horn_light"] = ramp("#6a5a44", "#e8dcc0", steps=5)
    return pal


PALETTES = {
    "fuchs": _look(("#5a1c06", "#ffa850"), ("#2a1006", "#9a522a"), ("#2e0a04", "#d0603a"), ("#7a4a32", "#f6d0ae"),
                   ("#1a3a14", "#8ad06a"), ("#4a0c08", "#e8583a"), ("#5a3e08", "#f4cc58"), ("#0c1634", "#5a7ac8"),
                   ("#4a0c08", "#e8583a")),
    "rappe": _look(("#060608", "#5a5e74"), ("#040406", "#2c2e3a"), ("#040406", "#4a4c5e"), ("#3a2014", "#b8805a"),
                   ("#2a1404", "#c08a42"), ("#04282c", "#4ac0b4"), ("#5a3e08", "#f4cc58"), ("#4a2e06", "#e0a840"),
                   ("#04282c", "#4ac0b4")),
    "schimmel": _look(("#4e4e54", "#fafafc"), ("#2e2e34", "#8e8e96"), ("#9a9aa2", "#ffffff"), ("#8a5a40", "#fadcc2"),
                      ("#14304e", "#8ac4f4"), ("#240a34", "#a874d8"), ("#7a7468", "#f8f2e4"), ("#40080e", "#d04050"),
                      ("#7a7468", "#f8f2e4")),
    "falbe": _look(("#5a3a12", "#f0d294"), ("#100a06", "#4a3420"), ("#120a06", "#6a4626"), ("#6a3e24", "#e8b88e"),
                   ("#3a2a08", "#d0aa4a"), ("#0c260c", "#72b84e"), ("#5a3e08", "#f4cc58"), ("#401608", "#cc6a3e"),
                   ("#0c260c", "#72b84e")),
    "schecke": _look(("#2e180a", "#b87644"), ("#2a160a", "#8a5634"), ("#0e0806", "#4e3424"), ("#5a3420", "#dca47c"),
                     ("#1a1006", "#7a5432"), ("#400808", "#de4a40"), ("#6a6660", "#faf6ee"), ("#120e12", "#5e505e"),
                     ("#400808", "#de4a40")),
}

LOOKS = tuple(PALETTES)

# Was jede Gestalt trägt und wie ihr Fell gezeichnet ist
_TRAITS = {
    "fuchs": {"female": False, "beard": "short", "socks": {"left_hind"}},
    "rappe": {"female": True, "beard": None, "socks": set(), "sheen": True},
    "schimmel": {"female": False, "beard": "long", "socks": set(), "dapple": True},
    "falbe": {"female": True, "beard": None, "socks": set(), "dun": True},
    "schecke": {"female": False, "beard": None, "socks": {"left_front", "right_hind"}, "pinto": True},
}

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.05, "back": -0.06, "bottom": -0.2}

# Drehpunkte in Weltkoordinaten (Pixel, y nach unten, Boden bei 24)
_BODY = (0.0, 11.0, 9.0)          # über der Hinterhand: dort hebt sich der Leib beim Aufbäumen
_TORSO = (0.0, 5.5, -8.5)         # die Hüfte des Menschen über der Pferdebrust
_HEAD = (0.0, -9.6, -8.4)


def _rel(p, base):
    return tuple(a - b for a, b in zip(p, base))


def build() -> Model:
    m = Model("centaur", 256, 128)
    m.tex_res = 2

    def body_cube(origin, size, mat, tag="", faces=None):
        m.cube("body", _rel(origin, _BODY), size, mat, tag=tag, faces=faces)

    # ------------------------------------------------------------------ der Pferdeleib
    m.bone("body", pivot=_BODY)
    body_cube((-4.8, 3.0, -11.0), (9.6, 9.5, 24.0), "coat", tag="barrel")
    body_cube((-4.4, 2.8, -12.6), (8.8, 9.4, 2.0), "coat", tag="breast")
    body_cube((-5.2, 3.6, -11.6), (10.4, 7.8, 6.6), "coat", tag="shoulder")
    body_cube((-5.2, 2.6, 5.0), (10.4, 8.6, 7.6), "coat", tag="haunch")
    body_cube((-4.0, 2.0, 6.4), (8.0, 0.8, 5.2), "coat", tag="croup")
    body_cube((-4.2, 12.2, -7.0), (8.4, 0.9, 12.0), "coat", tag="belly")

    # die Filzdecke auf dem Rücken, an den Seiten mit Quasten
    body_cube((-5.95, 2.3, -4.6), (11.9, 0.8, 12.0), "felt", tag="top")
    body_cube((5.35, 3.0, -4.6), (0.6, 5.6, 12.0), "felt", tag="flap")
    body_cube((-5.95, 3.0, -4.6), (0.6, 5.6, 12.0), "felt", tag="flap")

    # der Schweif: Rübe und langes Haar in zwei Gliedern
    m.bone("tail", "body", pivot=_rel((0.0, 3.6, 12.4), _BODY), rotation=(42, 0, 0))
    m.cube("tail", (-1.3, -0.5, -1.1), (2.6, 3.4, 2.2), "coat", tag="dock")
    m.bone("tail_hair", "tail", pivot=(0, 2.8, 0), rotation=(-14, 0, 0))
    m.cube("tail_hair", (-2.0, 0.0, -1.6), (4.0, 6.5, 3.2), "tail")
    m.bone("tail_end", "tail_hair", pivot=(0, 6.2, 0), rotation=(-10, 0, 0))
    m.cube("tail_end", (-2.2, 0.0, -1.7), (4.4, 6.0, 3.4), "tail")

    # die Beine: oben kräftig, unten schlank, darunter die Hufe
    for side, sx in (("left", 1), ("right", -1)):
        for end, z, upper in (("front", -8.4, ((-1.7, 0.0, -1.7), (3.4, 6.6, 3.4))),
                              ("hind", 9.2, ((-1.9, 0.0, -2.1), (3.8, 6.6, 4.2)))):
            leg = f"{side}_{end}_leg"
            shin = f"{side}_{end}_shin"
            m.bone(leg, "body", pivot=_rel((2.7 * sx, 11.8, z), _BODY))
            m.cube(leg, upper[0], upper[1], "coat", tag="upper")
            m.bone(shin, leg, pivot=(0, 6.4, 0))
            m.cube(shin, (-1.25, -0.2, -1.25), (2.5, 4.4, 2.5), "shin")
            m.cube(shin, (-1.55, 4.2, -1.55), (3.1, 1.6, 3.1), "hoof")

    # ------------------------------------------------------------------ der Mensch
    m.bone("torso", "body", pivot=_rel(_TORSO, _BODY))

    def torso_cube(origin, size, mat, tag="", faces=None):
        m.cube("torso", _rel(origin, _TORSO), size, mat, tag=tag, faces=faces)

    torso_cube((-4.0, 1.2, -11.8), (8.0, 5.0, 6.6), "hips")
    torso_cube((-4.3, 0.9, -12.1), (8.6, 2.0, 7.2), "sash")
    torso_cube((1.1, 0.6, -12.6), (1.9, 2.6, 0.7), "knot")
    torso_cube((1.3, 2.9, -12.45), (1.5, 5.0, 0.35), "sash_end")
    torso_cube((-3.2, 2.6, -13.0), (6.4, 5.8, 0.4), "skirt")
    torso_cube((-3.6, -3.0, -11.1), (7.2, 4.4, 5.4), "vest", tag="belly")
    torso_cube((-4.4, -8.8, -11.6), (8.8, 6.0, 6.2), "vest", tag="chest")
    torso_cube((-1.6, -10.1, -10.0), (3.2, 1.7, 3.0), "neck")

    # der Köcher, schräg über dem Rücken (oben an der linken Schulter, dort greift die Zughand hin)
    m.bone("quiver", "torso", pivot=_rel((0.5, -4.4, -4.8), _TORSO), rotation=(-8, 0, 28))
    m.cube("quiver", (-1.3, -5.2, -0.2), (2.6, 10.4, 2.3), "quiver")
    m.cube("quiver", (-1.15, -7.6, 0.0), (2.3, 2.5, 1.9), "fletching")

    # der Kopf: Stirnband, Haarkappe, Haar im Nacken, Zopf; Zöpfe und Bart je nach Gestalt
    m.bone("head", "torso", pivot=_rel(_HEAD, _TORSO))
    m.cube("head", (-3.5, -7.0, -3.5), (7, 7, 7), "face")
    m.cube("head", (-3.8, -7.45, -3.8), (7.6, 2.1, 7.6), "hair_cap")
    m.cube("head", (-3.75, -5.4, 3.15), (7.5, 6.2, 0.9), "hair_back")
    m.cube("head", (-3.7, -5.6, -3.7), (7.4, 0.9, 7.4), "headband", faces=("front", "back", "west", "east"))
    m.cube("head", (-2.9, -1.2, -3.95), (5.8, 3.6, 1.0), "beard")
    m.bone("ponytail", "head", pivot=(0, -4.6, 3.8), rotation=(28, 0, 0))
    m.cube("ponytail", (-1.0, -0.6, -0.7), (2.0, 1.3, 1.5), "tie")
    m.cube("ponytail", (-0.95, 0.7, -0.75), (1.9, 5.0, 1.7), "ponytail")
    m.bone("ponytail_tip", "ponytail", pivot=(0, 5.5, 0), rotation=(-16, 0, 0))
    m.cube("ponytail_tip", (-0.8, 0.0, -0.7), (1.6, 3.8, 1.4), "ponytail")
    for side, sx in (("l", 1), ("r", -1)):
        braid = f"braid_{side}"
        m.bone(braid, "head", pivot=(3.0 * sx, -3.6, -2.6), rotation=(-14, 0, 4 * sx))
        m.cube(braid, (-0.75, 0.0, -0.75), (1.5, 8.6, 1.5), "braid")
        m.cube(braid, (-0.9, 7.8, -0.9), (1.8, 1.3, 1.8), "bead")

    # die Arme: Lederschienen an den Unterarmen, links ein Fellkragen, rechts (der Bogenarm) ein Bronzering
    for side, sx in (("left", 1), ("right", -1)):
        arm = f"{side}_arm"
        m.bone(arm, "torso", pivot=_rel((5.75 * sx, -7.4, -8.4), _TORSO))
        m.cube(arm, (-1.5, -2.0, -1.5), (3.0, 12.0, 3.0), "arm")
        m.cube(arm, (-1.75, 4.8, -1.75), (3.5, 4.0, 3.5), "bracer")
        if sx > 0:
            m.cube(arm, (-2.0, -2.6, -2.0), (4.0, 3.3, 4.0), "fur")
        else:
            m.cube(arm, (-1.7, 1.2, -1.7), (3.4, 0.8, 3.4), "bronze", tag="armring")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _traits(ctx: Ctx) -> dict:
    return _TRAITS.get(ctx.params.get("variant", "fuchs"), _TRAITS["fuchs"])


def _grain(ctx: Ctx, amount: float = 0.05) -> float:
    return (hash01(ctx.u, ctx.v, 301) - 0.5) * amount


_DAPPLE = Voronoi3D(3.4, 311)


def _coat_value(ctx: Ctx) -> float:
    x, y, z = ctx.world
    v = 0.56 + _LIT[ctx.face] + (noise3(x * 0.14, y * 0.14, z * 0.14, 303) - 0.5) * 0.12 + _grain(ctx)
    if ctx.face in ("west", "east", "front", "back"):
        # die Muskeln: oben im Licht, zum Bauch hin dunkler
        v -= max(0.0, (y - 7.0) / 5.5) * 0.12
        if ctx.cube.tag in ("shoulder", "haunch") and ctx.face in ("west", "east"):
            v += 0.03
    return v


def _pinto(x: float, y: float, z: float) -> bool:
    n = noise3(x * 0.085, y * 0.085, z * 0.085, 321) + (noise3(x * 0.25, y * 0.25, z * 0.25, 322) - 0.5) * 0.3
    return n > 0.56


def _coat_color(ctx: Ctx, v: float):
    tr = _traits(ctx)
    x, y, z = ctx.world
    if tr.get("pinto") and _pinto(x, y, z):
        return pick(ctx.pal["white"], v + 0.12)
    if tr.get("dapple"):
        # Apfelschimmel: helle Äpfel in einem dunkleren Netz, nach unten und zu den Beinen dunkler
        val, edge = _DAPPLE(x, y, z)
        v += 0.06 + (min(edge, 0.7) - 0.35) * 0.16                         # weiche Äpfel, ein helleres Grau dazwischen
        v -= max(0.0, (y - 10.0) / 10.0) * 0.25
    if tr.get("dun") and ctx.face == "top" and abs(x) < 0.9 and ctx.cube.bone.name in ("body", "tail"):
        return pick(ctx.pal["points"], 0.45 + _grain(ctx))                 # Aalstrich
    if tr.get("sheen") and ctx.face in ("top", "west", "east") and y < 9.0:
        v += 0.06
    return pick(ctx.pal["coat"], v)


def _coat(ctx: Ctx):
    tag = ctx.cube.tag
    v = _coat_value(ctx)
    if tag == "breast" and ctx.face == "front":
        v -= 0.03
    if tag == "upper":
        v -= rel_y(ctx) * 0.08
        tr = _traits(ctx)
        if tr.get("dun") and ctx.face != "top" and (ctx.t // 3) % 3 == 0:
            v -= 0.12                                                     # Zebrastreifen an den Beinen der Falben
    return _coat_color(ctx, v)


def _leg_name(ctx: Ctx) -> str:
    name = ctx.cube.bone.name
    return name.replace("_shin", "").replace("_leg", "")


def _sock(ctx: Ctx) -> bool:
    return _leg_name(ctx) in _traits(ctx).get("socks", set())


def _shin(ctx: Ctx):
    """Die Röhren: schlank; die Falben und Rappen mit dunklen Beinen, der Schimmel nach unten dunkler, weiße Fesseln."""
    tr = _traits(ctx)
    ry = rel_y(ctx)
    v = 0.52 + _LIT[ctx.face] + _grain(ctx) - ry * 0.06
    if _sock(ctx) and ry > 0.25:
        return pick(ctx.pal["white"], 0.7 + _LIT[ctx.face] + _grain(ctx))
    if tr.get("dun") or tr.get("sheen"):
        return pick(ctx.pal["points"], v - 0.05)
    if tr.get("dapple"):
        return pick(ctx.pal["points"], v + 0.1 - ry * 0.15)
    if tr.get("pinto"):
        x, y, z = ctx.world
        return pick(ctx.pal["white"], v + 0.1) if _pinto(x, y, z) else pick(ctx.pal["coat"], v - 0.04)
    return pick(ctx.pal["coat"], v - 0.06)


def _hoof(ctx: Ctx):
    """Huf: oben der Kronrand mit Haar, darunter Horn mit feinen senkrechten Linien; unter weißen Fesseln helles Horn."""
    light = _sock(ctx) or _traits(ctx).get("dapple")
    ramp_ = ctx.pal["horn_light"] if light else ctx.pal["horn"]
    if ctx.face == "bottom":
        return pick(ramp_, 0.25)
    if ctx.face == "top":
        return _shin(ctx)
    if ctx.t == 0:
        return mix(_shin(ctx), pick(ramp_, 0.5), 0.5)                       # Kronrand
    v = 0.5 + _LIT[ctx.face] + (0.08 if ctx.s % 3 == 0 else 0.0) - rel_y(ctx) * 0.1
    return pick(ramp_, v)


def _hair(ctx: Ctx, extra: float = 0.0, long: float = 1.0, contrast: float = 1.0):
    """Haar: feine Strähnen entlang der Länge (oben von vorn nach hinten), dazwischen dunklere Spalten und ein heller Glanz."""
    x, y, z = ctx.world
    if ctx.face in ("top", "bottom"):
        across, along_ = x, z
    elif ctx.face in ("west", "east"):
        across, along_ = z, y
    else:
        across, along_ = x, y
    # lange, weiche Büschel: ein Rauschen, das in Wuchsrichtung gestreckt ist, darüber feinere Strähnen
    clump = noise3(across * 1.1, along_ * 0.45 / long, 0.3, 332) - 0.5
    fine = noise3(across * 2.8, along_ * 0.9 / long, 1.7, 336) - 0.5
    v = 0.52 + _LIT[ctx.face] + (clump * 0.24 + fine * 0.1) * contrast + extra
    if hash01(ctx.u, ctx.v, 333) > 0.965:
        v += 0.08
    return pick(ctx.pal["hair"], v)


def _tail(ctx: Ctx):
    """Der Schweif: oben dicht, unten ausgefranst und etwas heller."""
    ry = rel_y(ctx)
    end = ctx.cube.bone.name == "tail_end"
    if end and ctx.face not in ("top", "bottom") and ry > 0.6:
        if hash01(ctx.s, ctx.face, 335) < (ry - 0.6) * 2.2:
            return None                                                     # ausgefranstes Ende
    if ctx.face == "top" and end:
        return None
    # Fülle: an den Kanten des Schweifs dunkler
    edge = min(ctx.s, ctx.w - 1 - ctx.s) / max(1.0, (ctx.w - 1) / 2.0)
    return _hair(ctx, (0.04 if end else 0.0) - (0.05 if ctx.face == "bottom" else 0.0) - (1.0 - edge) * 0.06, long=3.0,
                 contrast=1.1)


# ------------------------------------------------------------------ Filzdecke, Schärpe, Schurz

def _felt(ctx: Ctx):
    """Filz: eine Borte in der zweiten Farbe mit Punkten, innen Rauten; die Seitenlappen enden in Quasten."""
    tag = ctx.cube.tag
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    x, y, z = ctx.world
    if tag == "flap" and ctx.face in ("west", "east", "front", "back"):
        if ctx.t == ctx.h - 1 and ctx.s % 4 in (1, 2):
            return None                                                     # Quasten
        if ctx.t >= ctx.h - 2:
            return pick(ctx.pal["felt_accent"], 0.55 + _LIT[ctx.face])
    edge = min(rs, 1.0 - rs, rt, 1.0 - rt)
    if ctx.face in ("top", "west", "east") and edge < (0.12 if tag == "top" else 0.1):
        dot = (ctx.s + ctx.t) % 4 == 0
        return pick(ctx.pal["bronze" if dot else "felt_accent"], 0.6 + _LIT[ctx.face])
    if ctx.face in ("top", "west", "east"):
        k = (ctx.s % 8) - 3.5
        j = (ctx.t % 8) - 3.5
        if abs(abs(k) + abs(j) - 3.0) < 0.6:
            return pick(ctx.pal["felt_accent"], 0.5 + _LIT[ctx.face])     # Rauten
    v = 0.52 + _LIT[ctx.face] + (noise3(x * 0.7, y * 0.7, z * 0.7, 341) - 0.5) * 0.14
    return pick(ctx.pal["felt"], v)


def _sash(ctx: Ctx):
    """Gewebte Schärpe: dunkle Ränder, ein heller Mittelstreifen, kleine Rauten."""
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["sash"], 0.35 + _LIT[ctx.face])
    if ctx.t == 0 or ctx.t == ctx.h - 1:
        return pick(ctx.pal["sash"], 0.25)
    if ctx.t == ctx.h // 2:
        return pick(ctx.pal["accent"], 0.6 if ctx.s % 3 else 0.35)
    return pick(ctx.pal["sash"], 0.58 + _LIT[ctx.face] + (0.06 if (ctx.s + ctx.t) % 2 else 0.0))


def _knot(ctx: Ctx):
    return pick(ctx.pal["sash"], 0.45 + _LIT[ctx.face] + (0.1 if ctx.t % 2 else -0.04))


def _sash_end(ctx: Ctx):
    if ctx.t >= ctx.h - 2 and ctx.s % 2 == 1:
        return None                                                         # Fransen
    if ctx.t == ctx.h - 4:
        return pick(ctx.pal["accent"], 0.6)
    return pick(ctx.pal["sash"], 0.55 + _LIT[ctx.face] - rel_y(ctx) * 0.1)


def _skirt(ctx: Ctx):
    """Lederschurz über der Pferdebrust: eine Naht am Rand, zwei Bronzeknöpfe, unten Fransen."""
    if ctx.face in ("front", "back"):
        if ctx.t >= ctx.h - 3:
            if ctx.s % 2 == 1:
                return None
            return pick(ctx.pal["leather"], 0.5 - (ctx.t - (ctx.h - 3)) * 0.06)
        if ctx.t == 2 and ctx.s in (2, ctx.w - 3):
            return pick(ctx.pal["bronze"], 0.75)
        if ctx.s in (1, ctx.w - 2) or ctx.t == ctx.h - 4:
            return pick(ctx.pal["leather"], 0.35)
    x, y, z = ctx.world
    return pick(ctx.pal["leather"], 0.55 + _LIT[ctx.face] + (noise3(x * 0.6, y * 0.6, z * 0.6, 351) - 0.5) * 0.12)


def _hips(ctx: Ctx):
    """Der Übergang: unter der Schärpe beginnt das Fell des Pferdes."""
    return _coat_color(ctx, _coat_value(ctx) - 0.02)


# ------------------------------------------------------------------ Wams, Haut, Arme

def _skin(ctx: Ctx, base: float = 0.58):
    x, y, z = ctx.world
    return pick(ctx.pal["skin"], base + _LIT[ctx.face] * 0.9 + (noise3(x * 0.7, y * 0.7, z * 0.7, 361) - 0.5) * 0.07)


def _strap(ctx: Ctx) -> bool:
    """Der Köcherriemen: von der linken Schulter quer über Brust und Rücken zur rechten Hüfte."""
    if ctx.face not in ("front", "back"):
        return False
    x, y, _ = ctx.world
    line = 4.0 - (y + 8.8) * (8.0 / 10.2)
    return abs(x - line) < 0.7


def _vest(ctx: Ctx):
    """Lamellenwams: Reihen kleiner, gewölbter Lederplättchen, versetzt, mit dunklen Schnüren; am Hals ein Ausschnitt, unten
    eine Borte aus Bronze; quer darüber der Köcherriemen."""
    x, y, z = ctx.world
    tag = ctx.cube.tag
    face = ctx.face
    if tag == "chest" and face == "top" and abs(x) < 2.1:
        return _skin(ctx, 0.6)                                              # Schultern um den Hals
    if tag == "chest" and face == "front":
        depth = y + 8.8                                                     # Pixel unter der Oberkante
        if depth < 2.2 - abs(x) * 0.85:
            return _skin(ctx, 0.62 - depth * 0.05)                          # Ausschnitt
        if abs(depth - (2.2 - abs(x) * 0.85)) < 0.32:
            return pick(ctx.pal["bronze"], 0.65)                            # Saum am Ausschnitt
    if _strap(ctx):
        if abs(y + 4.4) < 0.6 and face == "front":
            return pick(ctx.pal["bronze"], 0.8)                             # Schnalle
        return pick(ctx.pal["leather"], 0.3 + _LIT[face] + _grain(ctx, 0.06))
    if tag == "belly" and face in ("front", "back", "west", "east") and ctx.t >= ctx.h - 2:
        return pick(ctx.pal["bronze"], 0.55 + _LIT[face] + (0.12 if ctx.s % 3 == 0 else 0.0))
    if face in ("top", "bottom"):
        return pick(ctx.pal["lamellar"], 0.42 + _LIT[face])
    # Lamellen: schmale, hohe Plättchen (2 Texel breit, 4 hoch), jede Reihe um einen versetzt; zwischen den Reihen eine Schnur
    row = ctx.t // 5
    lt = ctx.t % 5
    if lt == 4:
        return pick(ctx.pal["lace"], 0.65 if (ctx.s + row) % 2 == 0 else 0.3)
    shift = row % 2
    col = (ctx.s + shift) // 2
    ls = (ctx.s + shift) % 2
    v = 0.56 + _LIT[face] + (hash01(row, col, tag, face, 371) - 0.5) * 0.1 - rel_y(ctx) * 0.06
    v += 0.07 if ls == 0 else -0.06                                         # jede Lamelle gewölbt: links Licht, rechts Schatten
    if lt == 0:
        v += 0.06
    return pick(ctx.pal["lamellar"], v)


def _neck(ctx: Ctx):
    return _skin(ctx, 0.5 - (0.05 if ctx.t < 2 else 0.0))


def _arm(ctx: Ctx):
    """Haut, Schultern im Licht; die Hand am Ende etwas dunkler, mit Fingerlinien."""
    ry = rel_y(ctx)
    if ry > 0.84:
        v = 0.5 - (ry - 0.84) * 0.4
        if ctx.face in ("front", "back") and ctx.s % 2 == 1 and ry > 0.9:
            v -= 0.08
        return _skin(ctx, v)
    if ctx.face == "bottom":
        return _skin(ctx, 0.42)
    return _skin(ctx, 0.6 - ry * 0.1)


def _bracer(ctx: Ctx):
    """Lederschienen mit zwei Reihen Bronzenieten und einer Schnürung."""
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["leather"], 0.35)
    if ctx.t in (1, ctx.h - 2) and ctx.s % 3 == 1:
        return pick(ctx.pal["bronze"], 0.75)
    if ctx.face in ("front",) and ctx.s == ctx.w // 2 and ctx.t % 2 == 0:
        return pick(ctx.pal["lace"], 0.5)
    v = 0.5 + _LIT[ctx.face] + _grain(ctx, 0.08)
    if ctx.t == 0 or ctx.t == ctx.h - 1:
        v -= 0.1
    return pick(ctx.pal["leather"], v)


def _fur(ctx: Ctx):
    """Fellkragen: graues Wolfsfell, unten in Zotteln."""
    if ctx.face not in ("top", "bottom") and ctx.t >= ctx.h - 2:
        if hash01(ctx.u, 381) > (0.5 if ctx.t == ctx.h - 1 else 0.8):
            return None
    x, y, z = ctx.world
    v = 0.55 + _LIT[ctx.face] + (noise3(x * 0.9, y * 0.4, z * 0.9, 382) - 0.5) * 0.3 + _grain(ctx, 0.1)
    return pick(ctx.pal["fur"], v)


def _bronze(ctx: Ctx):
    return pick(ctx.pal["bronze"], 0.6 + _LIT[ctx.face] + (0.18 if ctx.s % 4 == 0 else 0.0))


# ------------------------------------------------------------------ Köcher

def _quiver(ctx: Ctx):
    """Köcher aus Leder: Bronzebänder oben und unten, dazwischen ein Band mit Rauten aus Bronze."""
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["leather"], 0.25)
    rt = rel_y(ctx) if ctx.wrel is None else (ctx.t + 0.5) / max(ctx.h, 1)
    if ctx.t < 2 or ctx.t >= ctx.h - 2:
        return pick(ctx.pal["bronze"], 0.6 + _LIT[ctx.face] + (0.15 if ctx.s % 3 == 0 else 0.0))
    if 0.35 < rt < 0.62 and ctx.face in ("back", "front"):
        k = (ctx.s % 4) - 1.5
        j = ((ctx.t // 1) % 4) - 1.5
        if abs(k) + abs(j) < 1.6:
            return pick(ctx.pal["bronze"], 0.7)
        return pick(ctx.pal["leather"], 0.3)
    v = 0.5 + _LIT[ctx.face] + _grain(ctx, 0.08) + (0.06 if ctx.s == 1 else 0.0)
    return pick(ctx.pal["leather"], v)


def _fletching(ctx: Ctx):
    """Die Federn der Pfeile, die aus dem Köcher ragen: hell, mit einem Band in der Farbe des Stammes, oben die Nocken."""
    if ctx.face == "bottom":
        return pick(ctx.pal["leather"], 0.2)
    if ctx.face == "top":
        if (ctx.s % 2 == 1) and (ctx.t % 2 == 1):
            return pick(ctx.pal["shaft"], 0.3)                              # Nocken
        return None
    if ctx.t == 0 and hash01(ctx.s, ctx.face, 395) < 0.45:
        return None                                                         # die Spitzen der Federn
    v = 0.62 + _LIT[ctx.face] + (hash01(ctx.s, ctx.face, 396) - 0.5) * 0.25 - rel_y(ctx) * 0.1
    if ctx.t == 2:
        return pick(ctx.pal["accent"], 0.5 + _LIT[ctx.face])
    return pick(ctx.pal["feather"], v)


# ------------------------------------------------------------------ Kopf

def _face(ctx: Ctx):
    """Gesicht (14×14 Texel, die obersten fünf Reihen liegen unter Haar und Stirnband): Brauen, Augen mit Iris, Pupille und
    Glanzpunkt, Nase, Mund, Kinn; unter den Augen ein Strich Ocker. Die Frauen mit Wimpern und Lippen, der Fuchs mit kurzem Bart."""
    tr = _traits(ctx)
    face, s, t, w = ctx.face, ctx.s, ctx.t, ctx.w
    if face == "front":
        m = min(s, w - 1 - s)                                               # 0 = Rand … 6 = Mitte
        female = tr["female"]
        short = tr["beard"] == "short"
        if t <= 5:
            return _skin(ctx, 0.62 - (0.06 if t == 5 and 1 <= m <= 4 else 0.0))
        if t == 6:
            if 1 <= m <= 4:
                return pick(ctx.pal["hair"], 0.16 if m in (2, 3) else 0.28)  # Brauen
            return _skin(ctx, 0.58 if m >= 5 else 0.55)
        if t in (7, 8) and 1 <= m <= 4:
            return _eye(ctx, m, t, female)
        if t == 7 and m == 0 and female:
            return pick(ctx.pal["lace"], 0.25)                              # Wimpernschwung
        if t in (7, 8) and m >= 5:
            return _skin(ctx, 0.6 if m == 6 else 0.54)                      # Nasenwurzel
        if t == 9:
            if m == 6:
                return _skin(ctx, 0.68)                                     # Nasenrücken im Licht
            if m == 5:
                return _skin(ctx, 0.55)
        if t == 10:
            if m == 5:
                return _skin(ctx, 0.44)                                     # Nasenflügel
            if m == 6:
                return _skin(ctx, 0.6)
            if short and m <= 4 and m >= 3:
                return _hair(ctx, 0.02)                                     # Schnurrbart
        if short and t >= 10 and m <= 1:
            return _hair(ctx, -0.04)                                        # Backenbart
        if t == 11:
            if 4 <= m <= 6:
                if female:
                    return _skin(ctx, 0.5) if m == 4 else mix(_skin(ctx, 0.5), pick(ctx.pal["lip"], 0.42), 0.6)
                return _skin(ctx, 0.36 if m >= 5 else 0.44)                 # Mund
            if short:
                return _hair(ctx, 0.0)
        if t == 12:
            if 5 <= m <= 6:
                if female:
                    return mix(_skin(ctx, 0.62), pick(ctx.pal["lip"], 0.65), 0.3)
                return _hair(ctx, 0.04) if short else _skin(ctx, 0.66)
            if short:
                return _hair(ctx, -0.02)
            return _skin(ctx, 0.6 - (0.04 if m <= 1 else 0.0))
        if t == 13:
            if short:
                return _hair(ctx, -0.06)
            return _skin(ctx, 0.5 if m <= 2 else 0.56)                      # Kinn
        return _skin(ctx, 0.62 - (0.05 if m == 0 else 0.0))
    if face in ("west", "east"):
        z = ctx.local[2]
        if z > 0.2 or t <= 5:
            return _hair(ctx)
        if 7 <= t <= 10 and -1.2 < z <= 0.2:
            return _skin(ctx, 0.46 if (t in (7, 10) or z > -0.2) else 0.56)  # Ohr
        if tr["beard"] == "short" and t >= 9:
            return _hair(ctx, -0.04)
        return _skin(ctx, 0.56 - (0.04 if t >= 12 else 0.0))
    if face in ("top", "back"):
        return _hair(ctx)
    if tr["beard"] == "short":
        return _hair(ctx, -0.1)
    return _skin(ctx, 0.4)


def _eye(ctx: Ctx, m: int, t: int, female: bool):
    # m: 1 (außen) … 4 (innen); t 7 oben, 8 unten
    if t == 7:
        if m == 1:
            return pick(ctx.pal["lace"], 0.2) if female else _skin(ctx, 0.46)
        if m == 2:
            return pick(ctx.pal["iris"], 0.55)
        if m == 3:
            return pick(ctx.pal["eyewhite"], 1.0)                          # Glanzpunkt
        return pick(ctx.pal["eyewhite"], 0.7)
    if m == 1:
        return pick(ctx.pal["eyewhite"], 0.5)
    if m == 2:
        return pick(ctx.pal["iris"], 0.1)                                   # Pupille
    if m == 3:
        return pick(ctx.pal["iris"], 0.5)
    return pick(ctx.pal["eyewhite"], 0.55)


def _hair_cap(ctx: Ctx):
    """Die Haarkappe: oben gescheitelt, vorn ein unregelmäßiger Haaransatz."""
    if ctx.face == "bottom":
        return None
    if ctx.face == "front" and ctx.t >= ctx.h - 2:
        if hash01(ctx.s, 391) < (0.45 if ctx.t == ctx.h - 1 else 0.15):
            return None
    if ctx.face == "top":
        x = ctx.world[0]
        if abs(x + 0.8) < 0.3:
            return pick(ctx.pal["hair"], 0.22)                              # Scheitel
        return _hair(ctx, 0.03)
    return _hair(ctx, 0.03 + (0.08 if ctx.t == 1 else 0.0))                 # ein heller Glanz rundum


def _hair_back(ctx: Ctx):
    if ctx.face == "front":
        return pick(ctx.pal["hair"], 0.2)
    if ctx.face not in ("top",) and ctx.t >= ctx.h - 2 and hash01(ctx.s, 392) < (0.6 if ctx.t == ctx.h - 1 else 0.25):
        return None
    return _hair(ctx, -0.02 - rel_y(ctx) * 0.06, long=2.0)


def _headband(ctx: Ctx):
    """Stirnband in der Farbe der Schärpe, vorn eine Bronzescheibe."""
    m = min(ctx.s, ctx.w - 1 - ctx.s)
    if ctx.face == "front" and m >= ctx.w // 2 - 2:
        return pick(ctx.pal["bronze"], 0.85 if ctx.t == 0 else 0.6)
    if ctx.t == 0 or ctx.t == ctx.h - 1:
        return pick(ctx.pal["sash"], 0.3)
    return pick(ctx.pal["sash"], 0.55 + _LIT[ctx.face] + (0.08 if ctx.s % 3 == 0 else 0.0))


def _beard(ctx: Ctx):
    """Nur der alte Schimmel trägt einen langen Bart: in Strähnen, unten spitz zulaufend."""
    if _traits(ctx)["beard"] != "long":
        return None
    ry = rel_y(ctx)
    if ctx.face in ("front", "back", "west", "east"):
        m = min(ctx.s, ctx.w - 1 - ctx.s) / max(1.0, (ctx.w - 1) / 2.0)
        if ry > 0.55 and m < (ry - 0.55) * 1.8:
            return None
        if ctx.face == "front" and ctx.t == 0 and 0.4 < m < 0.95:
            return None                                                     # der Mund bleibt frei
    if ctx.face == "top":
        return None
    return _hair(ctx, 0.04 - ry * 0.08, long=1.5)


def _tie(ctx: Ctx):
    return pick(ctx.pal["bronze"], 0.55 + _LIT[ctx.face] + (0.15 if ctx.t == 0 else 0.0))


def _ponytail(ctx: Ctx):
    ry = rel_y(ctx)
    if ctx.cube.bone.name == "ponytail_tip" and ctx.face not in ("top", "bottom") and ry > 0.7:
        if hash01(ctx.s, ctx.t, 393) < (ry - 0.7) * 2.5:
            return None
    return _hair(ctx, 0.02, long=1.5)


def _braid(ctx: Ctx):
    """Zöpfe (nur die Frauen): geflochten – schräge Glieder, die abwechselnd hell und dunkel sind."""
    if not _traits(ctx)["female"]:
        return None
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["hair"], 0.35)
    link = (ctx.t + (ctx.s if ctx.s < ctx.w // 2 else ctx.w - 1 - ctx.s)) % 4
    return _hair(ctx, 0.08 if link < 2 else -0.08)


def _bead(ctx: Ctx):
    if not _traits(ctx)["female"]:
        return None
    return pick(ctx.pal["bronze"], 0.6 + _LIT[ctx.face] + (0.15 if ctx.s == 1 else 0.0))


def materials(variant: str) -> dict:
    return {"coat": _coat, "shin": _shin, "hoof": _hoof, "tail": _tail, "felt": _felt, "sash": _sash, "knot": _knot,
            "sash_end": _sash_end, "skirt": _skirt, "hips": _hips, "vest": _vest, "neck": _neck, "arm": _arm, "bracer": _bracer,
            "fur": _fur, "bronze": _bronze, "quiver": _quiver, "fletching": _fletching, "face": _face, "hair_cap": _hair_cap,
            "hair_back": _hair_back, "headband": _headband, "beard": _beard, "tie": _tie, "ponytail": _ponytail,
            "braid": _braid, "bead": _bead}
