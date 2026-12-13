"""
Kobold (3.4.2): ein kleiner Höhlenkobold, der in den Höhlen Erz und Fackeln stiehlt – schiefergraue, leicht bläuliche Haut (wie das
Kobalt, das nach ihm heißt), ein breiter, flacher Kopf mit zwei riesigen, gelb glühenden Nachtaugen und großen Fledermausohren, eine
Stupsnase und ein breites Grinsen voller spitzer Zähnchen. Auf dem Kopf eine rote Zipfelmütze mit einem Messingglöckchen am Zipfel,
um die Schultern ein roter Kragen, am Leib ein geflickter brauner Kittel mit Strickgürtel und einem Beutel, hinten das Arschleder
der Bergleute und ein dünner Schwanz mit Quaste; die Füße sind nackt und haben Krallen. Über dem Rücken hängt an einem Strick der
Diebessack (er wächst mit der Beute), im Gürtel steckt eine kleine Spitzhacke (zum Graben nimmt er sie in die rechte Hand), in der
linken trägt er – wenn er eine gestohlen hat – eine Fackel, deren Flamme glüht (gelb, blau oder grün, je nach Fackel).

Knochen (für KoboldModel in Java): body → head → <seite>_ear, cap → cap_tip → cap_mid → cap_end; body → <seite>_arm →
<seite>_forearm (rechts mit pick, links mit torch → torch_fire | torch_soul | torch_copper); body → pick_belt (die Hacke im Gürtel);
body → <seite>_leg → <seite>_shin; body → sack, strap; body → tail → tail_end.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp

PALETTES = {
    "kobold": {
        "skin": ramp("#1b2333", "#a9b6c9", steps=8, hue_shift=0.02),
        "inner": ramp("#4a2a36", "#eab0b8", steps=6),
        "eye": ramp("#6a2a00", "#fff08a", steps=7),
        "mouth": ramp("#120406", "#6a2028", steps=5),
        "tooth": ramp("#9a9078", "#fffaf0", steps=5),
        "claw": ramp("#141010", "#d8d0c0", steps=5),
        "cap": ramp("#3a0808", "#e8503c", steps=7),
        "tunic": ramp("#20140a", "#9a7448", steps=7),
        "patch": ramp("#1a1e2a", "#6a7c9e", steps=5),
        "leather": ramp("#160c06", "#7c5230", steps=6),
        "rope": ramp("#3a2c18", "#dcc898", steps=5),
        "brass": ramp("#3a2406", "#ffe08a", steps=6),
        "sack": ramp("#2e2414", "#d6c094", steps=7),
        "wood": ramp("#2a1606", "#a8763e", steps=6),
        "iron": ramp("#1a1a20", "#c4c8d2", steps=6),
        "flame": ramp("#a83a00", "#fff8c0", steps=7),
        "soul": ramp("#08485a", "#c8fff8", steps=7),
        "copper": ramp("#1a5a20", "#d8ffb8", steps=7),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("kobold", 128, 64)
    m.tex_res = 2

    # der Leib: krumm nach vorn gebeugt; Kittel mit zerfranstem Saum, Strickgürtel, Beutel, roter Kragen, hinten das Arschleder
    m.bone("body", pivot=(0, 18.75, 0.3), rotation=(12, 0, 0))
    m.cube("body", (-2.5, -5.0, -1.75), (5.0, 5.0, 3.5), "tunic")
    m.cube("body", (-2.75, -0.5, -2.0), (5.5, 1.5, 4.0), "tunic", tag="hem")
    m.cube("body", (-2.75, -1.5, -2.0), (5.5, 0.5, 4.0), "rope")
    m.cube("body", (-3.0, -5.5, -2.25), (6.0, 1.5, 4.5), "collar")
    m.cube("body", (0.75, -1.25, -2.5), (1.5, 1.5, 0.5), "pouch")
    m.cube("body", (-2.25, 0.0, 1.75), (4.5, 3.0, 0.5), "apron")
    # der Strick des Sacks, schräg über die Brust
    m.bone("strap", "body", pivot=(0, -2.5, -1.75), rotation=(0, 0, -40))
    m.cube("strap", (-0.25, -3.5, -0.5), (0.5, 7.0, 0.5), "rope")

    # der Kopf: breit und flach, riesige Augen, Stupsnase, Fledermausohren
    m.bone("head", "body", pivot=(0, -5.25, -0.25), rotation=(-12, 0, 0))
    m.cube("head", (-3.5, -5.0, -3.0), (7.0, 5.0, 5.5), "head")
    m.cube("head", (-0.5, -2.75, -3.75), (1.0, 1.25, 0.75), "nose")
    for side, sx in (("right", -1), ("left", 1)):
        # große, spitze Fledermausohren: in drei Stufen vom breiten Grund am Kopf zur Spitze oben außen
        ear = f"{side}_ear"
        m.bone(ear, "head", pivot=(3.25 * sx, -2.5, -0.5), rotation=(0, -20 * sx, -24 * sx))
        for k, (start, length, y0, h) in enumerate(((0.0, 3.0, -2.0, 3.5), (2.5, 2.0, -2.75, 3.0), (4.0, 1.5, -3.5, 2.0))):
            x0 = start if sx > 0 else -(start + length)
            m.cube(ear, (x0, y0, -0.25), (length, h, 0.5), "ear", tag=f"ear{k}")

    # die rote Zipfelmütze: Krempe, flaches Kopfteil und drei Glieder des Zipfels, der nach hinten und zur Seite fällt; am Ende ein
    # Messingglöckchen
    m.bone("cap", "head", pivot=(0, -5.0, 0.25), rotation=(-4, 0, 0))
    m.cube("cap", (-3.75, -0.75, -3.5), (7.5, 1.25, 7.0), "cap", tag="rim")
    m.cube("cap", (-3.25, -2.0, -3.0), (6.5, 1.5, 6.0), "cap")
    m.bone("cap_tip", "cap", pivot=(0, -1.75, 1.25), rotation=(-50, 0, 8))
    m.cube("cap_tip", (-2.5, -2.5, -2.25), (5.0, 2.75, 4.5), "cap")
    m.bone("cap_mid", "cap_tip", pivot=(0, -2.25, 0.0), rotation=(-30, 0, 14))
    m.cube("cap_mid", (-1.75, -2.5, -1.5), (3.5, 2.75, 3.0), "cap")
    m.bone("cap_end", "cap_mid", pivot=(0, -2.25, 0.0), rotation=(-30, 0, 16))
    m.cube("cap_end", (-1.0, -2.5, -0.75), (2.0, 2.75, 1.5), "cap")
    m.cube("cap_end", (-0.75, -3.75, -0.75), (1.5, 1.5, 1.5), "bell")

    # lange, dünne Arme mit großen Diebeshänden
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "body", pivot=(2.75 * sx, -4.5, -0.25), rotation=(-10, 0, -8 * sx))
        m.cube(arm, (-0.75, -0.5, -0.75), (1.5, 2.5, 1.5), "sleeve")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 2.0, 0), rotation=(-20, 0, 0))
        m.cube(fore, (-0.5, 0, -0.5), (1.0, 2.5, 1.0), "arm")
        m.cube(fore, (-0.75, 2.0, -0.75), (1.5, 1.5, 1.5), "hand")
    # die kleine Spitzhacke: zum Graben in der rechten Hand (der Stiel nach vorn, das Eisen quer), sonst hinten im Gürtel
    m.bone("pick", "right_forearm", pivot=(0, 2.75, 0))
    m.cube("pick", (-0.25, -0.25, -3.75), (0.5, 0.5, 5.0), "wood")
    m.cube("pick", (-0.25, -2.0, -4.25), (0.5, 4.0, 0.5), "iron")
    m.bone("pick_belt", "body", pivot=(-2.95, -1.0, 0.6), rotation=(-12, 0, 16))
    m.cube("pick_belt", (-0.25, -3.75, -0.25), (0.5, 5.0, 0.5), "wood")
    m.cube("pick_belt", (-2.0, -4.25, -0.25), (4.0, 0.5, 0.5), "iron", tag="belt")
    # links die gestohlene Fackel, mitten in der Faust gepackt (KoboldModel hält sie aufrecht, wie auch der Arm schwingt), oben die
    # Flamme je nach Fackel
    m.bone("torch", "left_forearm", pivot=(0, 2.75, 0))
    m.cube("torch", (-0.25, -3.5, -0.25), (0.5, 4.5, 0.5), "stick")
    for name, mat in (("torch_fire", "flame"), ("torch_soul", "soul_flame"), ("torch_copper", "copper_flame")):
        m.bone(name, "torch", pivot=(0, -3.5, 0))
        m.cube(name, (-0.75, -1.5, -0.75), (1.5, 1.5, 1.5), mat)

    # kurze, nackte Beine mit Krallenfüßen
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(1.25 * sx, 0.5, 0), rotation=(-12, 0, 0))
        m.cube(leg, (-0.75, 0, -0.75), (1.5, 2.5, 1.5), "leg")
        shin = f"{side}_shin"
        m.bone(shin, leg, pivot=(0, 2.25, 0))
        m.cube(shin, (-0.5, 0, -0.5), (1.0, 1.75, 1.0), "leg")
        m.cube(shin, (-1.0, 1.5, -2.25), (2.0, 1.0, 3.0), "foot")

    # der Diebessack auf dem Rücken (in Java mit der Beute größer), oben zugebunden
    m.bone("sack", "body", pivot=(0, -4.75, 1.75), rotation=(14, 0, 0))
    m.cube("sack", (-2.0, -0.25, 0.0), (4.0, 4.5, 3.75), "sack")
    m.cube("sack", (-2.5, 0.75, 0.5), (5.0, 3.0, 2.75), "sack", tag="belly")
    m.cube("sack", (-1.0, -1.25, 1.0), (2.0, 1.0, 2.0), "sack", tag="neck")
    m.cube("sack", (-1.5, -2.0, 0.75), (3.0, 0.75, 2.5), "sack", tag="tuft")

    # der dünne Schwanz mit der Quaste: kommt unter dem Arschleder hervor, steht nach hinten und rollt sich am Ende nach oben
    m.bone("tail", "body", pivot=(0, 0.25, 2.25), rotation=(-20, 0, 0))
    m.cube("tail", (-0.25, -0.25, 0.0), (0.5, 0.5, 3.0), "tail")
    m.bone("tail_end", "tail", pivot=(0, 0, 3.0), rotation=(55, 0, 0))
    m.cube("tail_end", (-0.25, -0.25, 0.0), (0.5, 0.5, 2.5), "tail")
    m.cube("tail_end", (-0.5, -0.5, 2.25), (1.0, 1.0, 1.25), "tuft")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _rs(ctx: Ctx) -> float:
    return (ctx.s + 0.5) / max(ctx.w, 1)


def _rt(ctx: Ctx) -> float:
    return (ctx.t + 0.5) / max(ctx.h, 1)


def _skin_v(ctx: Ctx, base: float) -> float:
    """Schiefergraue Haut mit feinen Falten und dunkleren Flecken."""
    v = base + _LIT[ctx.face] + _n(ctx, 0.55, 301) * 0.14
    if hash01(ctx.u, ctx.v, 302) > 0.93:
        v -= 0.1                                                    # Fältchen
    return v


def _skin(ctx: Ctx):
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.5))


def _head(ctx: Ctx):
    """Vorn das Gesicht: riesige gelbe Augen mit großen Pupillen (ein wenig zur Seite, verschlagen), schräge Brauen, ein breites
    Grinsen mit spitzen Zähnchen; sonst Haut."""
    if ctx.face != "front":
        return pick(ctx.pal["skin"], _skin_v(ctx, 0.52))
    s, t, w = ctx.s, ctx.t, ctx.w
    for k, ex in enumerate((2, w - 6)):                             # die Augen: je 4 × 4 Texel
        es, et = s - ex, t - 3
        if 0 <= es <= 3 and 0 <= et <= 3:
            corner = es in (0, 3) and et in (0, 3)
            if corner:
                return pick(ctx.pal["skin"], 0.3)                   # runde Ecken
            if es in (1, 2) and et in (1, 2) and (es, et) != (1, 1):
                return pick(ctx.pal["mouth"], 0.0)                  # die große Pupille
            if (es, et) == (1, 1):
                ctx.glow = (255, 255, 236, 255)
                return (255, 255, 236, 255)                         # Glanzpunkt
            col = pick(ctx.pal["eye"], 0.95 if et <= 1 else 0.7)
            ctx.glow = col
            return col
        if t == 2 and -1 <= es <= 4:
            # schräge Brauen: eine hochgezogen, eine tief – das verschlagene Gesicht
            raised = (k == 1)
            if (raised and es >= 1) or (not raised and es <= 3):
                return pick(ctx.pal["skin"], 0.12)
        if t == 1 and k == 1 and 2 <= es <= 4:
            return pick(ctx.pal["skin"], 0.18)
    if t == 8 and 3 <= s <= w - 4:
        if s in (4, 6, 7, 9) or s == w - 5:
            return pick(ctx.pal["tooth"], 0.85)                     # Zähnchen
        return pick(ctx.pal["mouth"], 0.25)
    if t == 7 and s in (2, w - 3):
        return pick(ctx.pal["mouth"], 0.3)                          # die Mundwinkel, hochgezogen
    if t == 9 and s in (4, w - 5):
        return pick(ctx.pal["tooth"], 0.7)                          # zwei Spitzzähne über der Lippe
    if t == 9 and 3 <= s <= w - 4:
        return pick(ctx.pal["skin"], 0.36)                          # Kinn im Schatten
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.55))


def _nose(ctx: Ctx):
    if ctx.face == "bottom" or (ctx.face == "front" and ctx.t == ctx.h - 1 and ctx.s in (0, ctx.w - 1)):
        return pick(ctx.pal["skin"], 0.22)                          # Nasenlöcher
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.62))


def _ear(ctx: Ctx):
    """Große, spitze Fledermausohren: innen rosig mit dunklen Adern und hellem Rand, außen Haut; zur Spitze hin dunkler."""
    stage = int(ctx.cube.tag[-1]) if ctx.cube.tag.startswith("ear") else 0
    if ctx.face == "front":
        edge = ctx.t == 0 or ctx.t == ctx.h - 1 or (stage == 2 and ctx.s in (0, ctx.w - 1))
        if edge:
            return pick(ctx.pal["skin"], 0.58 - stage * 0.06)       # heller Rand
        v = 0.5 - stage * 0.08 + (hash01(ctx.u, ctx.v, 318) - 0.5) * 0.08
        if (ctx.s + ctx.t) % 4 == 0 and stage < 2:
            v -= 0.14                                               # Adern
        return pick(ctx.pal["inner"], v)
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.47 - stage * 0.05))


def _cap(ctx: Ctx):
    """Rote Wolle; die umgeschlagene Krempe heller, der Zipfel zur Spitze dunkler."""
    v = 0.48 + _LIT[ctx.face] + _n(ctx, 0.9, 303) * 0.16
    if ctx.cube.tag == "rim":
        v += 0.1
        if ctx.face != "top" and ctx.t == ctx.h - 1:
            v -= 0.18                                               # Unterkante der Krempe
    bone = ctx.cube.bone.name
    if bone == "cap_tip":
        v -= 0.04
    elif bone == "cap_mid":
        v -= 0.08
    elif bone == "cap_end":
        v -= 0.12
    if hash01(ctx.u, ctx.v, 304) > 0.9:
        v += 0.08                                                   # Wollfusseln
    return pick(ctx.pal["cap"], v)


def _bell(ctx: Ctx):
    if ctx.face == "bottom":
        rs, rt = _rs(ctx), _rt(ctx)
        if abs(rs - 0.5) < 0.2 or abs(rt - 0.5) < 0.2:
            return pick(ctx.pal["brass"], 0.05)                     # der Schlitz
    return pick(ctx.pal["brass"], 0.6 + _LIT[ctx.face] + (0.2 if ctx.face == "top" else 0.0))


def _collar(ctx: Ctx):
    v = 0.42 + _LIT[ctx.face] + _n(ctx, 0.9, 305) * 0.14
    if ctx.face != "top" and ctx.t == ctx.h - 1:
        if ctx.s % 2 == 0:
            return None                                             # gezackter Saum
        v -= 0.12
    return pick(ctx.pal["cap"], v)


def _tunic(ctx: Ctx):
    """Grobes braunes Tuch mit einem blauen Flicken (vorn) und Stichen; der Saum zerfranst."""
    v = 0.45 + _LIT[ctx.face] + _n(ctx, 0.8, 306) * 0.14
    if (ctx.s + ctx.t) % 2 == 0:
        v += 0.04                                                   # Webmuster
    if ctx.cube.tag == "hem" and ctx.face not in ("top", "bottom"):
        if ctx.t == ctx.h - 1 and hash01(ctx.u, 307) > 0.55:
            return None                                             # Fransen
        if ctx.t >= ctx.h - 2:
            v -= 0.1
    if ctx.cube.tag == "" and ctx.face == "front":
        rs, rt = _rs(ctx), _rt(ctx)
        if 0.2 < rs < 0.48 and 0.45 < rt < 0.78:
            edge = rs < 0.25 or rs > 0.43 or rt < 0.5 or rt > 0.73
            return pick(ctx.pal["patch"], 0.5 + (0.12 if edge and ctx.t % 2 == 0 else 0.0))
    if ctx.cube.tag == "" and ctx.face == "back":
        rs, rt = _rs(ctx), _rt(ctx)
        if 0.55 < rs < 0.85 and 0.15 < rt < 0.45:
            return pick(ctx.pal["leather"], 0.45 + _n(ctx, 1.4, 308) * 0.1)   # ein Lederflicken hinten
    return pick(ctx.pal["tunic"], v)


def _sleeve(ctx: Ctx):
    v = 0.42 + _LIT[ctx.face] + _n(ctx, 0.9, 309) * 0.12
    if ctx.face not in ("top", "bottom") and ctx.t == ctx.h - 1:
        v -= 0.12                                                   # umgeschlagener Ärmel
    return pick(ctx.pal["tunic"], v)


def _rope(ctx: Ctx):
    twist = (ctx.s + ctx.t) % 3 == 0
    return pick(ctx.pal["rope"], 0.5 + _LIT[ctx.face] + (-0.18 if twist else 0.05))


def _pouch(ctx: Ctx):
    v = 0.5 + _LIT[ctx.face] + _n(ctx, 1.2, 310) * 0.1
    if ctx.face == "front" and ctx.t == 0:
        v -= 0.15                                                   # die Klappe
    return pick(ctx.pal["leather"], v)


def _apron(ctx: Ctx):
    """Das Arschleder der Bergleute: dunkles Leder mit hellen Stichen am Rand."""
    v = 0.32 + _LIT[ctx.face] + _n(ctx, 1.0, 311) * 0.12
    if ctx.face in ("front", "back") and (ctx.s in (0, ctx.w - 1) or ctx.t == ctx.h - 1) and (ctx.s + ctx.t) % 2 == 0:
        return pick(ctx.pal["rope"], 0.6)
    return pick(ctx.pal["leather"], v)


def _arm(ctx: Ctx):
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.48))


def _hand(ctx: Ctx):
    """Große Diebeshände: lange Finger (dunkle Fugen) und helle Krallen an den Spitzen."""
    rt = _rt(ctx)
    if ctx.face in ("front", "back", "west", "east") and rt > 0.55 and ctx.s % 2 == 1:
        return pick(ctx.pal["skin"], 0.25)                          # Fugen zwischen den Fingern
    if ctx.face == "bottom" and ctx.s % 2 == 0:
        return pick(ctx.pal["claw"], 0.7)                           # Krallen
    if ctx.face in ("front", "west", "east") and ctx.t == ctx.h - 1:
        return pick(ctx.pal["claw"], 0.55)
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.52))


def _leg(ctx: Ctx):
    v = _skin_v(ctx, 0.44)
    if ctx.cube.bone.name.endswith("_leg") and ctx.t <= 1 and ctx.face != "top":
        v -= 0.08                                                   # unter dem Kittel im Schatten
    return pick(ctx.pal["skin"], v)


def _foot(ctx: Ctx):
    """Nackte Krallenfüße: drei Zehen, vorn dunkle Krallen."""
    lx, _, lz = ctx.local
    if lz < -1.75 and ctx.face in ("front", "top") and int((lx + 1.0) / 0.67) % 2 == 0:
        return pick(ctx.pal["claw"], 0.3 if ctx.face == "front" else 0.5)
    if ctx.face == "top" and int((lx + 1.0) / 0.67) % 2 == 1 and lz < -0.75:
        return pick(ctx.pal["skin"], 0.3)                           # Furchen zwischen den Zehen
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.46))


def _wood(ctx: Ctx):
    v = 0.45 + _LIT[ctx.face] + _n(ctx, 2.0, 312) * 0.16
    return pick(ctx.pal["wood"], v)


def _iron(ctx: Ctx):
    """Das Eisen der Hacke: zur Mitte dunkler, die Spitzen blank."""
    along_ = _rs(ctx) if ctx.cube.tag == "belt" else _rt(ctx)
    v = 0.4 + _LIT[ctx.face] + abs(along_ - 0.5) * 0.7
    if ctx.face in (("west", "east") if ctx.cube.tag == "belt" else ("top", "bottom")):
        v = 0.75
    return pick(ctx.pal["iron"], v)


def _stick(ctx: Ctx):
    """Der Fackelstiel: Holz, oben verkohlt."""
    ly = ctx.local[1]
    if ly < -2.75:
        return pick(ctx.pal["wood"], 0.08)
    return pick(ctx.pal["wood"], 0.5 + _LIT[ctx.face] + _n(ctx, 2.0, 313) * 0.1)


def _flame(key: str):
    def paint(ctx: Ctx):
        ly = ctx.local[1]
        rel = min(1.0, max(0.0, -ly / 1.5))                         # 0 am Stiel, 1 an der Spitze
        core = ctx.face in ("west", "east", "front", "back") and abs(_rs(ctx) - 0.5) < 0.3
        v = 0.84 - rel * 0.42 + (0.08 if core else -0.12) + (hash01(ctx.u, ctx.v, 314) - 0.5) * 0.1
        if ctx.face in ("west", "east", "front", "back") and rel > 0.66 and not core:
            return None                                             # die Spitze züngelt schmaler
        if ctx.face == "bottom":
            v = 0.5
        col = pick(ctx.pal[key], v)
        ctx.glow = col
        return col
    return paint


def _tail(ctx: Ctx):
    return pick(ctx.pal["skin"], _skin_v(ctx, 0.42))


def _tuft(ctx: Ctx):
    """Die Quaste: struppig, dunkler als die Haut."""
    v = 0.2 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 315) - 0.5) * 0.25
    return pick(ctx.pal["skin"], v)


def _sack(ctx: Ctx):
    """Grobes Sackleinen mit Webmuster und einem Flicken; oben zugeschnürt."""
    tag = ctx.cube.tag
    if tag == "neck" and ctx.face not in ("top", "bottom"):
        return pick(ctx.pal["rope"], 0.55 + (-0.18 if (ctx.s + ctx.t) % 3 == 0 else 0.05))
    v = 0.48 + _LIT[ctx.face] + _n(ctx, 0.7, 316) * 0.16
    if ctx.s % 2 == 0 and ctx.t % 2 == 1:
        v -= 0.07                                                   # Webmuster
    if tag == "tuft":
        v += 0.04 + (hash01(ctx.u, ctx.v, 317) - 0.5) * 0.15
        return pick(ctx.pal["sack"], v)
    if ctx.face == "back" and tag == "":
        rs, rt = _rs(ctx), _rt(ctx)
        if 0.18 < rs < 0.5 and 0.55 < rt < 0.85:
            stitch = rs < 0.24 or rs > 0.44 or rt < 0.61 or rt > 0.79
            return pick(ctx.pal["patch"], 0.42 + (0.18 if stitch and (ctx.s + ctx.t) % 2 == 0 else 0.0))
    if ctx.face not in ("top", "bottom"):
        rs, rt = _rs(ctx), _rt(ctx)
        v -= max(0.0, abs(rs - 0.5) - 0.3) * 0.6                    # rund: zu den Kanten dunkler
        if rt > 0.82:
            v -= 0.1                                                # unten bauchig, im Schatten
    return pick(ctx.pal["sack"], v)


def materials(variant: str) -> dict:
    return {"head": _head, "nose": _nose, "ear": _ear, "cap": _cap, "bell": _bell, "collar": _collar, "tunic": _tunic,
            "sleeve": _sleeve, "rope": _rope, "pouch": _pouch, "apron": _apron, "arm": _arm, "hand": _hand, "leg": _leg,
            "foot": _foot, "wood": _wood, "iron": _iron, "stick": _stick, "flame": _flame("flame"),
            "soul_flame": _flame("soul"), "copper_flame": _flame("copper"), "tail": _tail, "tuft": _tuft, "sack": _sack,
            "skin": _skin}
