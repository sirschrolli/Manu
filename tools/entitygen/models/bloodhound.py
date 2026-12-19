"""
Bluthund (3.4.8): ein großer, schwerer Spürhund mit tiefer Brust und aufgezogenem Bauch, langem Hals und hoch getragener Säbelrute.
Der Kopf ist lang und hoch gewölbt, die Stirn liegt in Falten, die Lefzen hängen tief, unter der Kehle schlackert die Wamme; die
Ohren sind sehr lang, dünn und hängen weit unter das Kinn. Die Augen liegen tief, das untere Lid hängt und zeigt das Rote.

Gezähmt trägt er ein Lederhalsband mit Messingring und Marke (eigener Knochen "collar", nur sichtbar, wenn er zahm ist).

Gestalten: schwarzloh (lohfarben mit schwarzem Sattel, schwarzen Ohren und Stirn), leberloh (lohfarben mit leberbraunem Sattel) und
rot (ganz rotbraun, am Rücken etwas dunkler).

Knochen (für BloodhoundModel in Java): body (mit neck → head → jaw, ear_l, ear_r; collar; tail → tail_tip), die Beine
left_front_leg, right_front_leg, left_hind_leg, right_hind_leg.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

_GEAR = {
    "leather": ramp("#2a1408", "#a8683a", steps=6),
    "brass": ramp("#5a3a0a", "#ffe08a", steps=6, hue_shift=0.02),
    "paw": ramp("#1a1210", "#5a4a42", steps=5),
    "eye": ramp("#0e0806", "#6a4020", steps=4),
    "haw": ramp("#5a1010", "#e05a50", steps=4),
    "mouth": ramp("#2a0a0e", "#b05a60", steps=5),
}


def _look(tan, saddle, nose) -> dict:
    pal = dict(_GEAR)
    pal["tan"] = ramp(*tan, steps=8)
    pal["saddle"] = ramp(*saddle, steps=7)
    pal["nose"] = ramp(*nose, steps=5)
    return pal


PALETTES = {
    "schwarzloh": _look(("#5a260c", "#f0aa66"), ("#0c0a0a", "#4e423e"), ("#0a0808", "#3a3030")),
    "leberloh": _look(("#5a260c", "#eeaa66"), ("#2a1006", "#8a4a2e"), ("#3a1a12", "#8a5040")),
    "rot": _look(("#5a1c08", "#f09450"), ("#4a1806", "#c4683a"), ("#1a0c08", "#5a3a30")),
}


def _dark_ears(ctx: Ctx) -> bool:
    """Der schwarzlohe trägt schwarze Ohren und eine schwarze Stirn."""
    return ctx.params.get("variant") == "schwarzloh"

_LIT = {"top": 0.12, "front": 0.03, "west": 0.0, "east": -0.05, "back": -0.06, "bottom": -0.2}


def build() -> Model:
    m = Model("bloodhound", 128, 64)
    m.tex_res = 2

    # der Leib: vorn tief (Brust und Vorbrust), hinten aufgezogen; über den Schultern der Widerrist, hinten die Kruppe
    m.bone("body", pivot=(0, 14.0, 0))
    m.cube("body", (-3.25, -3.0, -7.0), (6.5, 5.8, 14.0), "coat", tag="barrel")
    m.cube("body", (-3.0, 2.6, -7.0), (6.0, 1.5, 8.0), "coat", tag="chest")
    m.cube("body", (-2.6, 2.8, -7.4), (5.2, 2.5, 4.0), "coat", tag="brisket")
    m.cube("body", (-2.9, -3.6, -7.0), (5.8, 1.0, 5.0), "coat", tag="withers")
    m.cube("body", (-3.0, -3.4, 3.0), (6.0, 0.8, 4.0), "coat", tag="croup")

    # der Hals, schräg nach vorn oben, darunter die Wamme; das Halsband (nur zahm)
    m.bone("neck", "body", pivot=(0, -1.5, -6.5), rotation=(-25, 0, 0))
    m.cube("neck", (-2.2, -2.5, -4.5), (4.4, 5.0, 5.0), "coat", tag="neck")
    m.cube("neck", (-1.7, 1.8, -4.2), (3.4, 2.0, 3.6), "coat", tag="dewlap")
    m.bone("collar", "neck", pivot=(0, 0, 0))
    m.cube("collar", (-2.5, -2.8, -2.6), (5.0, 5.6, 1.0), "collar", faces=("top", "bottom", "west", "east"))
    m.cube("collar", (-0.5, 2.7, -3.0), (1.0, 1.0, 0.6), "brass", tag="ring")
    m.cube("collar", (-0.6, 3.4, -3.1), (1.2, 1.3, 0.3), "brass", tag="tag")

    # der Kopf: hoch gewölbter Schädel mit Hinterhauptstachel und Stirnfalten, die lange, tiefe Schnauze mit hängenden Lefzen
    m.bone("head", "neck", pivot=(0, -0.6, -4.0), rotation=(30, 0, 0))
    m.cube("head", (-2.5, -3.2, -4.2), (5.0, 4.6, 4.6), "skull", tag="skull")
    m.cube("head", (-0.8, -3.7, -1.2), (1.6, 0.5, 1.6), "skull", tag="peak")
    m.cube("head", (-2.4, -2.3, -4.6), (4.8, 0.6, 0.5), "skull", tag="brow")
    m.cube("head", (-2.7, 0.2, -4.0), (5.4, 1.8, 3.6), "skull", tag="cheek")
    for sx in (1, -1):
        m.cube("head", (1.55 if sx > 0 else -2.55, -1.75, -4.45), (1.0, 1.5, 0.2), "eye")
    # die Schnauze: schmaler und tiefer als der Schädel (die Augen sitzen darüber), oben vorn die große Nase
    m.cube("head", (-1.75, -0.9, -9.6), (3.5, 3.4, 5.4), "muzzle", tag="muzzle")
    m.cube("head", (-1.3, -1.15, -9.9), (2.6, 1.3, 0.6), "nose")
    for sx in (1, -1):
        m.cube("head", (1.25 if sx > 0 else -2.05, 1.3, -9.3), (0.8, 2.3, 4.4), "flew", tag="flew")
    m.bone("jaw", "head", pivot=(0, 2.5, -4.2))
    m.cube("jaw", (-1.4, 0.0, -5.0), (2.8, 0.8, 5.0), "jaw")
    # die langen Ohren: dünn und weich, eng an den Backen, weit unter das Kinn, unten nach innen gerollt
    for side, sx in (("l", 1), ("r", -1)):
        ear = f"ear_{side}"
        m.bone(ear, "head", pivot=(2.6 * sx, -1.4, -1.4), rotation=(3, 0, -4 * sx))
        m.cube(ear, (-0.3, 0.0, -1.5), (0.6, 5.2, 3.0), "ear", tag="ear")
        m.cube(ear, (-0.3 - 0.2 * sx, 5.0, -1.2), (0.6, 2.2, 2.4), "ear", tag="ear_tip")

    # die Säbelrute: hoch getragen, zur Spitze schmaler
    m.bone("tail", "body", pivot=(0, -2.6, 6.8), rotation=(50, 0, 0))
    m.cube("tail", (-0.8, -0.8, 0.0), (1.6, 1.6, 5.5), "coat", tag="tail")
    m.bone("tail_tip", "tail", pivot=(0, 0, 5.3), rotation=(-20, 0, 0))
    m.cube("tail_tip", (-0.6, -0.6, 0.0), (1.2, 1.2, 3.6), "coat", tag="tail_tip")

    # die Beine: vorn gerade, hinten kräftige Schenkel; große Pfoten
    for side, sx in (("left", 1), ("right", -1)):
        front = f"{side}_front_leg"
        m.bone(front, pivot=(2.0 * sx, 17.0, -5.0))
        m.cube(front, (-1.2, -1.0, -1.2), (2.4, 7.1, 2.4), "leg")
        m.cube(front, (-1.4, 6.0, -1.9), (2.8, 1.0, 3.0), "paw")
        hind = f"{side}_hind_leg"
        m.bone(hind, pivot=(2.0 * sx, 16.0, 5.0))
        m.cube(hind, (-1.6, -1.5, -1.6), (3.2, 4.4, 3.4), "coat", tag="thigh")
        m.cube(hind, (-1.1, 2.6, -0.4), (2.2, 4.4, 2.2), "leg")
        m.cube(hind, (-1.4, 7.0, -1.4), (2.8, 1.0, 3.0), "paw")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _grain(ctx: Ctx, amount: float = 0.05) -> float:
    return (hash01(ctx.u, ctx.v, 601) - 0.5) * amount


def _soft(ctx: Ctx, base: float = 0.55) -> float:
    """Kurzes, glattes Fell: weiche Helligkeitsflächen, kaum Striche, oben heller, die Flächenkanten etwas dunkler."""
    x, y, z = ctx.world
    n = noise3(x * 0.24, y * 0.24, z * 0.24, 602)
    v = base + _LIT[ctx.face] + (n - 0.5) * 0.2 + _grain(ctx, 0.04)
    if ctx.face in ("west", "east", "front", "back"):
        v -= rel_y(ctx) * 0.1
        if ctx.s == 0 or ctx.s == ctx.w - 1 or ctx.t == ctx.h - 1:
            v -= 0.05
    return v


def _saddle(ctx: Ctx) -> bool:
    """Liegt das Texel im Sattel (Rücken, oberer Hals, Rute)? Der Rand ist leicht unruhig."""
    tag = ctx.cube.tag
    wobble = (hash01(ctx.u // 2, ctx.v // 3, 603) - 0.5) * 0.16
    if tag in ("withers", "croup"):
        return True
    if tag in ("barrel",):
        return ctx.face == "top" or ctx.face in ("west", "east", "back") and rel_y(ctx) < 0.55 + wobble
    if tag == "neck":
        return ctx.face == "top" or ctx.face in ("west", "east") and rel_y(ctx) < 0.45 + wobble
    if tag in ("tail", "tail_tip"):
        return ctx.face != "bottom"
    if tag == "thigh":
        return ctx.face in ("west", "east", "back", "top") and rel_y(ctx) < 0.3 + wobble
    return False


def _coat(ctx: Ctx):
    v = _soft(ctx)
    if _saddle(ctx):
        return pick(ctx.pal["saddle"], v - 0.02)
    if ctx.cube.tag in ("dewlap", "brisket", "chest") and ctx.face in ("west", "east", "front"):
        # die lose Haut: weiche Falten
        if (ctx.t + int(hash01(ctx.s // 2, 604) * 2)) % 3 == 0:
            v -= 0.08
    return pick(ctx.pal["tan"], v)


def _wrinkle(ctx: Ctx, period: int = 3) -> bool:
    """Querfalten: wellige, dunklere Linien."""
    shift = int(hash01(ctx.s // 2, ctx.cube.tag, 605) * 2.0)
    return (ctx.t + shift) % period == 0


def _skull(ctx: Ctx):
    """Der Schädel: lohfarben, oben (beim schwarzlohen) dunkel; die Stirn und die Wangen in Falten."""
    v = _soft(ctx)
    tag = ctx.cube.tag
    if ctx.face == "top" or tag == "peak":
        if _dark_ears(ctx):
            return pick(ctx.pal["saddle"], v)
        return mix(pick(ctx.pal["tan"], v), pick(ctx.pal["saddle"], v), 0.45)   # der dunklere Scheitel
    if tag == "brow":
        return pick(ctx.pal["tan"], v - 0.14)
    if ctx.face in ("front", "west", "east") and rel_y(ctx) < 0.6 and tag == "skull" and _wrinkle(ctx, 2):
        v -= 0.14                                                          # die tiefen Stirnfalten
    if ctx.face in ("west", "east") and (rel_y(ctx) > 0.6 or tag == "cheek") and _wrinkle(ctx, 3):
        v -= 0.1
    return pick(ctx.pal["tan"], v)


def _muzzle(ctx: Ctx):
    """Die Schnauze: lang und tief, oben glatt, an den Seiten ein paar Falten, nach vorn etwas dunkler."""
    x, y, z = ctx.world
    v = _soft(ctx, 0.52)
    if ctx.face in ("west", "east") and _wrinkle(ctx, 3):
        v -= 0.09
    front = max(0.0, min(1.0, (-z - 16.0) / 4.0))
    col = pick(ctx.pal["tan"], v - front * 0.06)
    if ctx.face in ("top", "front", "west", "east"):
        col = mix(col, pick(ctx.pal["saddle"], v), 0.3 * front)            # die dunklere Maske zur Nase hin
    return col


def _nose(ctx: Ctx):
    """Die große, feuchte Hundenase: dunkel und glänzend, die Nasenlöcher unten an den Seiten, in der Mitte die Furche."""
    if ctx.face == "front":
        rs = (ctx.s + 0.5) / max(ctx.w, 1)
        rt = (ctx.t + 0.5) / max(ctx.h, 1)
        if rt > 0.5 and (rs < 0.25 or rs > 0.75):
            return pick(ctx.pal["nose"], 0.0)                               # die Nasenlöcher
        if rt > 0.5 and abs(rs - 0.5) < 0.1:
            return pick(ctx.pal["nose"], 0.1)                               # die Furche
        if rt < 0.5 and 0.25 < rs < 0.5:
            return pick(ctx.pal["nose"], 0.85)                              # Glanz
        return pick(ctx.pal["nose"], 0.4)
    return pick(ctx.pal["nose"], 0.45 + _LIT[ctx.face] + _grain(ctx, 0.06))


def _flew(ctx: Ctx):
    """Die hängenden Lefzen: oben wie die Schnauze, unten dunkler, ganz unten der feuchte, dunkle Rand."""
    if ctx.t == ctx.h - 1 and ctx.face in ("west", "east", "front"):
        return pick(ctx.pal["mouth"], 0.25)
    v = _soft(ctx, 0.5) - rel_y(ctx) * 0.08
    if ctx.face in ("west", "east") and _wrinkle(ctx, 3):
        v -= 0.06
    return pick(ctx.pal["tan"], v)


def _jaw(ctx: Ctx):
    """Der Unterkiefer: außen Fell, oben das Maul (rosig, dunkel)."""
    if ctx.face == "top":
        return pick(ctx.pal["mouth"], 0.45 + _grain(ctx, 0.08))
    return pick(ctx.pal["tan"], _soft(ctx, 0.48))


def _ear(ctx: Ctx):
    """Die langen Ohren: weich und samtig, schwer gefaltet; beim schwarzlohen dunkel, sonst ein wenig dunkler als das Fell."""
    v = _soft(ctx, 0.5) - rel_y(ctx) * 0.08
    if ctx.face in ("west", "east") and (ctx.s + int(hash01(ctx.t // 2, 606) * 2)) % 4 == 0:
        v -= 0.07                                                          # die Falten der Ohren laufen schräg nach unten
    if _dark_ears(ctx):
        return pick(ctx.pal["saddle"], v + 0.05)
    return mix(pick(ctx.pal["tan"], v - 0.06), pick(ctx.pal["saddle"], v), 0.6)


def _eye(ctx: Ctx):
    """Tief liegende Augen: das schwere Oberlid, darunter das dunkelbraune Auge mit einem Lichtpunkt, darunter das hängende rote Lid."""
    if ctx.face != "front":
        return pick(ctx.pal["tan"], 0.4)
    if ctx.t >= ctx.h - 1:
        return pick(ctx.pal["haw"], 0.5)
    if ctx.t == 0:
        return pick(ctx.pal["tan"], 0.28)                                   # das schwere Oberlid
    return pick(ctx.pal["eye"], 0.9 if ctx.s == 0 else 0.12)


def _leg(ctx: Ctx):
    v = _soft(ctx, 0.52) - rel_y(ctx) * 0.05
    return pick(ctx.pal["tan"], v)


def _paw(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["paw"], 0.2)
    if ctx.face == "front" and ctx.t >= ctx.h - 1 and ctx.s % 2 == 1:
        return pick(ctx.pal["paw"], 0.35)                                   # die Krallen
    v = _soft(ctx, 0.5)
    if ctx.face in ("front",) and ctx.s % 2 == 0:
        v -= 0.06                                                           # die Zehen
    return pick(ctx.pal["tan"], v)


def _collar(ctx: Ctx):
    """Das Lederhalsband mit Nähten."""
    if ctx.face in ("west", "east") and (ctx.t == 0 or ctx.t == ctx.h - 1):
        return pick(ctx.pal["leather"], 0.25)
    if ctx.face in ("west", "east") and ctx.t == ctx.h // 2 and ctx.s % 2 == 0:
        return pick(ctx.pal["leather"], 0.75)                               # die Naht
    return pick(ctx.pal["leather"], 0.5 + _LIT[ctx.face] + _grain(ctx, 0.06))


def _brass(ctx: Ctx):
    if ctx.face == "bottom":
        return pick(ctx.pal["brass"], 0.2)
    return pick(ctx.pal["brass"], 0.62 + _LIT[ctx.face] + (0.22 if ctx.s == 0 and ctx.t == 0 else 0.0))


def materials(variant: str) -> dict:
    return {"coat": _coat, "skull": _skull, "muzzle": _muzzle, "nose": _nose, "flew": _flew, "jaw": _jaw, "ear": _ear, "eye": _eye,
            "leg": _leg, "paw": _paw, "collar": _collar, "brass": _brass}
