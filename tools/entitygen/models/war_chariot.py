"""
Streitwagen (2.0): zwei schwere Rosse vor einem leichten Wagen auf zwei hohen Rädern. Vorn schützt eine gebogene Brustwehr aus Planken mit
Eisenbändern und Wappentafeln den Lenker und seinen Schützen, hinten ist der Wagen offen; an den Naben drehen sich Sensenklingen mit. Auf
dem Wagen: Köcher, Wurfspieße, eine Feldstandarte. Die Rosse tragen Rossstirn, Kanze und eine halbe Decke.

Decke, Tafeln und Fahne ("cloth") und ihre Borten ("trim") stehen grau in eigenen Bildern (decke, borte); das Spiel färbt sie mit den
Farben des Reichs.

Der Ursprung liegt zwischen Wagen und Rossen. Knochen (für WarChariotModel in Java): car (mit flag1 → flag2 → flag3), wheel_l, wheel_r, pole;
je Ross a (links) und b (rechts): <p>_body → <p>_neck → <p>_head → <p>_jaw, <p>_tail → <p>_tail2, <p>_fl/_fr/_hl/_hr → _shin → _hoof.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

_GEAR = {
    "wood": ramp("#2a1608", "#a8743e", steps=8),
    "steel": ramp("#1c2026", "#dfe6ee", steps=9),
    "brass": ramp("#4a2c08", "#ffdf86", steps=7, hue_shift=0.02),
    "leather": ramp("#1c0e06", "#9a5e34", steps=7),
    "lining": ramp("#121214", "#4a4648", steps=5),
    "rope": ramp("#4a3818", "#d8c088", steps=5),
    "fletch": ramp("#6a6660", "#f4f0e6", steps=5),
    "eye": ramp("#0a0604", "#6a4426", steps=4),
    "hoof": ramp("#100e0c", "#5a5046", steps=5),
    "grey": ramp("#3a3a3a", "#ffffff", steps=9, hue_shift=0.0),
}


def _look(fur, mane, sock: float) -> dict:
    pal = dict(_GEAR)
    pal["fur"] = ramp(*fur, steps=9)
    pal["mane"] = ramp(*mane, steps=7)
    pal["_sock"] = sock
    return pal


PALETTES = {
    "rappen": _look(("#08080c", "#4c4e5a"), ("#050507", "#33353e"), 0.0),
    "braune": _look(("#2e1408", "#a85e30"), ("#0a0808", "#38302e"), 0.0),
    "schimmel": _look(("#5a5c64", "#e2e2e8"), ("#7a7a82", "#f6f6fa"), 0.0),
    "fuechse": _look(("#4e1e0a", "#d47c40"), ("#6a3414", "#eeb878"), 0.45),
}

_LIT = {"top": 0.14, "front": 0.04, "west": 0.0, "east": -0.05, "back": -0.07, "bottom": -0.22}

# alles rückt nach hinten (der Ursprung liegt zwischen Rossen und Wagen)
CAR = 15.0
HORSE = -9.0
#: wo die Fäuste des Lenkers sind (er steht links vorn auf dem Wagen, siehe WarChariotEntity.positionRider)
HANDS = (4.5, -9.4, 7.0)
#: die Ringe am Rückengurt der Rosse, durch die die Zügel laufen (vom Leib des Rosses aus)
RING = (3.5, -7.0, -7.6)
NECK_AT, NECK_TURN = (0.0, -2.0, -9.6), 27.0


def _strap(m: Model, name: str, parent, start, end) -> None:
    """Ein Riemen von hier nach dort."""
    dx, dy, dz = (b - a for a, b in zip(start, end))
    far = math.sqrt(dx * dx + dy * dy + dz * dz)
    m.bone(name, parent, pivot=start, rotation=(math.degrees(-math.asin(dy / far)), math.degrees(math.atan2(dx, dz)), 0))
    m.cube(name, (-0.2, -0.25, 0.0), (0.4, 0.5, far), "leather", tag="rein")


def _wheel(m: Model, name: str, sx: int) -> None:
    m.bone(name, pivot=(15.0 * sx, 12.2, CAR + 2.0))
    r = 10.2
    for k in range(12):
        seg = f"{name}_r{k}"
        m.bone(seg, name, rotation=(30.0 * k, 0, 0))
        m.cube(seg, (-1.1, -r - 0.7, -2.9), (2.2, 1.7, 5.8), "wood", tag="rim")
        m.cube(seg, (-1.3, -r - 1.5, -3.15), (2.6, 0.9, 6.3), "steel", tag="tyre")
    for k in range(4):
        seg = f"{name}_s{k}"
        m.bone(seg, name, rotation=(45.0 * k, 0, 0))
        m.cube(seg, (-0.75, -r + 0.6, -0.8), (1.5, 2 * r - 1.2, 1.6), "wood", tag="spoke")
    m.cube(name, (-2.0, -2.2, -2.2), (4.0, 4.4, 4.4), "wood", tag="hub")
    m.bone(f"{name}_h", name, rotation=(45, 0, 0))
    m.cube(f"{name}_h", (-1.9, -2.1, -2.1), (3.8, 4.2, 4.2), "steel", tag="hubband")
    m.cube(name, ((2.0 if sx > 0 else -3.4), -1.3, -1.3), (1.4, 2.6, 2.6), "brass", tag="cap")
    # die Sensen: zwei Klingen an der Nabe, nach außen und in Drehrichtung gebogen
    for k in range(2):
        arm = f"{name}_k{k}"
        m.bone(arm, name, pivot=(3.0 * sx, 0, 0), rotation=(180.0 * k + 20.0, 0, 0))
        last = arm
        m.cube(arm, ((0.0 if sx > 0 else -4.6), -0.7, -0.6), (4.6, 1.4, 1.2), "steel", tag="arm")
        for j, (length, width) in enumerate(((3.4, 1.9), (3.2, 1.6), (2.9, 1.2), (2.4, 0.7))):
            part = f"{arm}_{j}"
            m.bone(part, last, pivot=((4.4 if j == 0 else [3.3, 3.1, 2.8][j - 1]) * sx, 0, 0), rotation=(0, 0, (-15.0 if j else -8.0) * sx))
            m.cube(part, ((0.0 if sx > 0 else -length), -width * 0.5, -0.22), (length, width, 0.44), "blade", tag=f"blade{j}")
            last = part


def _horse(m: Model, p: str, x: float) -> None:
    """Ein schweres Ross im Geschirr."""
    z = HORSE
    m.bone(f"{p}_body", pivot=(x, 8.4, z))
    b = f"{p}_body"
    m.cube(b, (-4.4, -4.8, -10.6), (8.8, 9.4, 9.8), "coat", tag="barrel")
    m.cube(b, (-4.6, -5.0, -1.4), (9.2, 9.0, 10.6), "coat", tag="croup")
    m.cube(b, (-3.7, 4.2, -9.8), (7.4, 1.2, 15.0), "coat", tag="belly")
    m.cube(b, (-3.5, -5.6, -10.0), (7.0, 1.0, 18.0), "coat", tag="spine")
    m.cube(b, (-3.8, -3.2, -12.0), (7.6, 7.2, 1.8), "coat", tag="breast")
    m.bone(f"{p}_neck", b, pivot=NECK_AT, rotation=(NECK_TURN, 0, 0))
    n = f"{p}_neck"
    m.cube(n, (-2.6, -8.0, -2.6), (5.2, 10.6, 6.6), "coat", tag="neck")
    m.cube(n, (-2.2, -13.4, -2.0), (4.4, 6.0, 5.4), "coat", tag="neck")
    # die Mähne in Strähnen: oben ein Kamm aus Büscheln, die Strähnen fallen nach links über den Hals
    for i in range(7):
        w = (1.7, 1.5, 1.8, 1.4, 1.7, 1.5, 1.3)[i]
        m.cube(n, (-w * 0.5, -14.7 + 2.3 * i, 3.1 - 0.12 * (i % 2)), (w, 2.7, (2.0, 2.7, 2.3, 2.9, 2.4, 2.6, 1.8)[i]), "mane", tag="crest")
    for i in range(6):
        lock = f"{p}_lock{i}"
        m.bone(lock, n, pivot=(0.6, -12.6 + 2.35 * i, 4.4), rotation=(0, (6, 2, 8, 3, 7, 4)[i], (-9, -5, -12, -6, -10, -7)[i]))
        m.cube(lock, (1.5, -0.4, -(3.4, 4.2, 3.7, 4.5, 3.9, 3.2)[i]), (0.9, (2.5, 2.8, 2.4, 2.9, 2.6, 2.3)[i], (3.4, 4.2, 3.7, 4.5, 3.9, 3.2)[i]), "mane", tag="drape")
    m.bone(f"{p}_head", n, pivot=(0, -12.4, 0.8), rotation=(4, 0, 0))
    h = f"{p}_head"
    m.cube(h, (-2.7, -2.6, -4.2), (5.4, 5.0, 6.2), "coat", tag="skull")
    m.cube(h, (-2.2, -2.2, -8.4), (4.4, 4.0, 4.6), "coat", tag="nose")
    m.cube(h, (-1.9, -1.9, -11.2), (3.8, 3.5, 3.2), "coat", tag="muzzle")
    m.cube(h, (-1.2, -3.5, -3.0), (2.4, 1.2, 4.6), "mane", tag="forelock")
    for sx in (1, -1):
        m.cube(h, (2.4 if sx > 0 else -2.95, -1.5, -3.7), (0.55, 1.3, 1.5), "eye")
        m.bone(f"{p}_ear_{'l' if sx > 0 else 'r'}", h, pivot=(1.6 * sx, -2.4, 1.0), rotation=(-8, 0, 12 * sx))
        m.cube(f"{p}_ear_{'l' if sx > 0 else 'r'}", (-0.8, -3.0, -0.5), (1.6, 3.2, 1.0), "coat", tag="ear")
        m.cube(f"{p}_ear_{'l' if sx > 0 else 'r'}", (-0.45, -3.9, -0.4), (0.9, 1.0, 0.8), "coat", tag="ear")
    m.bone(f"{p}_jaw", h, pivot=(0, 1.8, -3.6))
    m.cube(f"{p}_jaw", (-1.7, -0.2, -7.0), (3.4, 1.4, 6.8), "coat", tag="jaw")
    m.bone(f"{p}_tail", b, pivot=(0, -4.0, 9.0), rotation=(24, 0, 0))
    m.cube(f"{p}_tail", (-1.5, -0.6, -0.4), (3.0, 7.0, 3.0), "mane", tag="tail")
    m.bone(f"{p}_tail2", f"{p}_tail", pivot=(0, 6.0, 0.6), rotation=(-10, 0, 0))
    m.cube(f"{p}_tail2", (-1.9, -0.2, -0.9), (3.8, 7.6, 3.4), "mane", tag="tail")
    m.cube(f"{p}_tail2", (-1.3, 6.8, -0.5), (2.6, 3.4, 2.4), "mane", tag="tail")
    for name, lx, lz, front in (("fl", 2.9, -8.4, True), ("fr", -2.9, -8.4, True), ("hl", 2.9, 6.4, False), ("hr", -2.9, 6.4, False)):
        leg = f"{p}_{name}"
        m.bone(leg, pivot=(x + lx, 11.0, z + lz))
        if front:
            m.cube(leg, (-1.7, -2.2, -1.9), (3.4, 7.6, 3.8), "coat", tag="upper")
        else:
            m.cube(leg, (-1.9, -3.4, -2.5), (3.8, 7.2, 5.0), "coat", tag="thigh")
            m.cube(leg, (-1.5, 3.2, -1.2), (3.0, 2.6, 3.2), "coat", tag="upper")
        shin = f"{leg}_shin"
        m.bone(shin, leg, pivot=(0, 5.2, 0.2 if front else 0.6))
        m.cube(shin, (-1.25, -0.5, -1.3), (2.5, 5.6, 2.6), "leg", tag="lower")
        hoof = f"{leg}_hoof"
        m.bone(hoof, shin, pivot=(0, 4.8, 0))
        m.cube(hoof, (-1.7, -0.9, -1.7), (3.4, 2.0, 3.4), "mane", tag="feather")
        m.cube(hoof, (-1.55, 1.0, -1.9), (3.1, 2.0, 3.5), "hoof")

    # ---- Rüstung und Geschirr
    # die halbe Decke über Kruppe und Rücken
    m.cube(b, (-5.0, -5.5, -0.8), (10.0, 8.2, 9.6), "cloth", tag="blanket", faces=("top", "west", "east", "back", "front"))
    m.cube(b, (-5.15, 2.4, -0.95), (10.3, 1.0, 9.9), "trim", tag="hem", faces=("west", "east", "back", "front", "bottom", "top"))
    # Brustschutz mit Buckel und Fransen
    m.cube(b, (-4.4, -2.6, -12.8), (8.8, 3.6, 1.0), "steel", tag="peytral")
    m.cube(b, (-1.1, -1.9, -13.3), (2.2, 2.2, 0.7), "brass", tag="boss")
    m.cube(b, (-4.6, 1.0, -12.6), (9.2, 1.6, 0.8), "cloth", tag="fringe")
    # Kumt und Rückengurt
    m.cube(b, (-5.0, -6.2, -8.6), (10.0, 1.2, 1.8), "leather", tag="pad")
    for sx in (1, -1):
        m.cube(b, ((4.5 if sx > 0 else -5.1), -5.6, -8.4), (0.6, 10.4, 1.4), "leather", tag="girth")
        m.cube(b, ((4.7 if sx > 0 else -5.4), -0.8, -11.6), (0.7, 1.1, 20.6), "leather", tag="trace")
        m.cube(b, ((4.9 if sx > 0 else -5.7), -1.1, -8.6), (0.8, 1.7, 1.7), "brass", tag="buckle")
    m.cube(b, (-0.9, -7.2, -8.4), (1.8, 1.2, 1.4), "brass", tag="terret")
    # die Zügel: vom Gebiss am Hals entlang zu den Ringen am Rückengurt (hängen am Hals und gehen mit ihm)
    c, s = math.cos(math.radians(NECK_TURN)), math.sin(math.radians(NECK_TURN))
    dy, dz = RING[1] - NECK_AT[1], RING[2] - NECK_AT[2]
    for k in (-1, 1):
        m.cube(b, (RING[0] * k - 0.5, RING[1] - 0.5, RING[2] - 0.5), (1.0, 1.0, 1.0), "brass", tag="ring")
        _strap(m, f"{p}_rein_{'a' if k < 0 else 'b'}", n, (3.0 * k, -12.05, -7.9), (RING[0] * k, dy * c + dz * s, -dy * s + dz * c))
    # die Kanze am Hals: vier Schienen
    for k in range(4):
        m.cube(n, (-2.9 + 0.12 * k, -3.2 - k * 2.9, 2.0 - 0.1 * k), (5.8 - 0.24 * k, 2.9, 2.6), "steel", tag="crinet")
    # Zaumzeug und Rossstirn
    m.cube(h, (-1.9, -3.1, -8.0), (3.8, 0.7, 8.0), "steel", tag="chanfron")
    m.cube(h, (-0.45, -3.6, -7.6), (0.9, 0.6, 7.0), "brass", tag="keel")
    m.cube(h, (-0.5, -5.4, -1.8), (1.0, 2.2, 1.0), "steel", tag="spike")
    for sx in (1, -1):
        m.cube(h, ((2.3 if sx > 0 else -2.6), -1.4, -9.4), (0.3, 0.9, 10.2), "leather", tag="cheek")
        m.cube(h, ((2.25 if sx > 0 else -2.75), -0.9, -9.4), (0.5, 1.3, 1.3), "brass", tag="bit")
    # der Federbusch in den Farben des Reichs
    m.cube(h, (-0.8, -8.2, -2.0), (1.6, 3.0, 1.6), "cloth", tag="plume")
    m.cube(h, (-0.6, -7.8, -0.6), (1.2, 2.6, 2.2), "trim", tag="plume")


def build() -> Model:
    m = Model("war_chariot", 512, 256)
    m.tex_res = 2
    z = CAR

    m.bone("car", pivot=(0, 12.2, z + 2.0))
    c = "car"
    # Achse und Boden
    m.cube(c, (-14.6, -1.0, -1.0), (29.2, 2.0, 2.0), "steel", tag="axle")
    m.cube(c, (-11.5, -3.6, -9.5), (23.0, 1.6, 21.0), "wood", tag="floor")
    m.cube(c, (-11.8, -2.4, -8.5), (2.2, 1.8, 19.0), "wood", tag="beam")
    m.cube(c, (9.6, -2.4, -8.5), (2.2, 1.8, 19.0), "wood", tag="beam")
    m.cube(c, (-11.7, -3.8, 10.8), (23.4, 2.0, 1.0), "steel", tag="edge")
    # die Brustwehr: Mitte, zwei schräge Felder, zwei Seiten in drei Stufen
    m.cube(c, (-7.0, -19.4, -11.4), (14.0, 16.0, 1.5), "wood", tag="board")
    m.cube(c, (-7.4, -20.6, -11.9), (14.8, 1.6, 2.5), "leather", tag="rail")
    m.cube(c, (-7.3, -9.0, -11.9), (14.6, 1.3, 2.2), "steel", tag="band")
    m.cube(c, (-7.3, -4.9, -11.9), (14.6, 1.3, 2.2), "steel", tag="band")
    m.cube(c, (-4.6, -18.4, -12.2), (9.2, 9.0, 0.9), "cloth", tag="shield")
    m.cube(c, (-5.0, -18.9, -12.0), (10.0, 0.9, 0.9), "trim", tag="shieldrim")
    m.cube(c, (-5.0, -9.8, -12.0), (10.0, 0.9, 0.9), "trim", tag="shieldrim")
    m.cube(c, (-1.7, -15.6, -13.0), (3.4, 3.4, 1.0), "brass", tag="boss")
    for sx, s in ((1, "l"), (-1, "r")):
        d = f"wing_{s}"
        m.bone(d, c, pivot=(7.0 * sx, 0, -11.0), rotation=(0, -48 * sx, 0))
        x0 = 0.0 if sx > 0 else -6.6
        m.cube(d, (x0, -18.6, -0.4), (6.6, 15.2, 1.4), "wood", tag="board")
        m.cube(d, (x0 - 0.2, -19.8, -0.9), (7.0, 1.6, 2.4), "leather", tag="rail")
        m.cube(d, (x0 - 0.1, -9.0, -0.8), (6.8, 1.3, 2.1), "steel", tag="band")
        m.cube(d, (x0 + 1.0, -17.6, -1.0), (4.6, 7.4, 0.8), "trim", tag="shield")
        side = 11.4 if sx > 0 else -12.8
        for k, (z0, length, top) in enumerate(((-6.2, 6.4, -17.0), (0.0, 5.6, -13.6), (5.4, 5.4, -10.0))):
            m.cube(c, (side, top, z0), (1.4, -3.4 - top, length), "wood", tag="board")
            m.cube(c, (side - 0.4, top - 1.1, z0 - 0.1), (2.2, 1.5, length + 0.2), "leather", tag="rail")
        m.cube(c, (side - 0.3, -8.4, -6.4), (2.0, 1.3, 17.4), "steel", tag="band")
        out = 12.7 if sx > 0 else -13.4
        m.cube(c, (out, -15.4, -5.2), (0.7, 6.4, 4.4), "cloth", tag="shield")
        m.cube(c, (out - (0.0 if sx > 0 else 0.2), -13.0, -3.8), (0.9, 1.6, 1.6), "brass", tag="boss")
    # Köcher mit Pfeilen (rechts), Wurfspieße (links)
    m.bone("quiver", c, pivot=(-9.6, -4.0, -6.0), rotation=(-9, 0, 5))
    m.cube("quiver", (-1.7, -10.5, -1.7), (3.4, 10.5, 3.4), "leather", tag="quiver")
    m.cube("quiver", (-1.9, -10.9, -1.9), (3.8, 1.2, 3.8), "brass", tag="edge")
    for k, (ax, az) in enumerate(((-0.9, -0.8), (0.5, -0.9), (-0.2, 0.3), (0.9, 0.7), (-1.0, 0.9))):
        m.cube("quiver", (ax - 0.2, -14.6 - k % 3 * 0.7, az - 0.2), (0.4, 4.6, 0.4), "wood", tag="shaft")
        m.cube("quiver", (ax - 0.55, -15.6 - k % 3 * 0.7, az - 0.2), (1.1, 2.4, 0.4), "fletch")
    m.bone("javelins", c, pivot=(9.6, -4.0, -5.0), rotation=(-12, 0, -4))
    m.cube("javelins", (-1.5, -7.0, -1.8), (3.0, 7.0, 3.6), "leather", tag="quiver")
    for k, (ax, az) in enumerate(((-0.7, -0.9), (0.6, -0.2), (-0.4, 0.9))):
        m.cube("javelins", (ax - 0.3, -24.0 - k * 0.9, az - 0.3), (0.6, 19.0, 0.6), "wood", tag="shaft")
        m.cube("javelins", (ax - 0.5, -26.6 - k * 0.9, az - 0.25), (1.0, 2.8, 0.5), "steel", tag="tip")
    # die Feldstandarte hinten rechts
    m.cube(c, (-12.3, -36.0, 9.0), (1.0, 33.0, 1.0), "wood", tag="shaft")
    m.cube(c, (-12.5, -38.4, 8.8), (1.4, 2.6, 1.4), "brass", tag="finial")
    m.bone("flag1", c, pivot=(-11.8, -35.4, 10.2))
    m.cube("flag1", (-0.25, 0.0, 0.0), (0.5, 9.0, 4.4), "cloth", tag="flag")
    m.bone("flag2", "flag1", pivot=(0, 0.3, 4.3))
    m.cube("flag2", (-0.24, 0.0, 0.0), (0.48, 8.2, 4.4), "trim", tag="flag")
    m.bone("flag3", "flag2", pivot=(0, 0.4, 4.3))
    m.cube("flag3", (-0.23, 0.0, 0.0), (0.46, 6.8, 4.2), "cloth", tag="flag")

    # Deichsel, Joch und Zügel
    m.bone("pole", pivot=(0, 9.4, z - 7.0), rotation=(7, 0, 0))
    m.cube("pole", (-1.0, -1.0, -27.0), (2.0, 2.0, 28.0), "wood", tag="shaft")
    m.cube("pole", (-1.3, -1.3, -26.6), (2.6, 2.6, 2.2), "steel", tag="band")
    m.cube("pole", (-9.0, -0.8, -2.6), (18.0, 1.6, 1.6), "wood", tag="swingle")
    m.bone("yoke", "pole", pivot=(0, -1.2, -25.4), rotation=(-7, 0, 0))
    m.cube("yoke", (-10.8, -0.9, -0.9), (21.6, 1.8, 1.8), "wood", tag="yoke")
    for sx in (1, -1):
        m.cube("yoke", ((10.4 if sx > 0 else -11.6), -1.2, -1.2), (1.2, 2.4, 2.4), "brass", tag="cap")
        # von den Ringen am Rückengurt laufen die Zügel in die Fäuste des Lenkers (er steht links: die linken Zügel in die linke Faust);
        # im Spiel spannt WarChariotModel sie zwischen Ring und Faust neu
        for k in (-1, 1):
            _strap(m, f"strap_{'l' if sx > 0 else 'r'}{'a' if k < 0 else 'b'}", "root", (6.9 * sx + RING[0] * k, 8.4 + RING[1], HORSE + RING[2]), (HANDS[0] + 2.7 * k, HANDS[1], HANDS[2]))

    _wheel(m, "wheel_l", 1)
    _wheel(m, "wheel_r", -1)
    _horse(m, "a", 6.9)
    _horse(m, "b", -6.9)
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _grain(ctx: Ctx, amount: float = 0.06) -> float:
    return (hash01(ctx.u, ctx.v, 801) - 0.5) * amount


def _wood(ctx: Ctx):
    """Planken: Fugen, Maserung, helle Kanten."""
    x, y, z = ctx.world
    v = 0.5 + _LIT[ctx.face] + _grain(ctx, 0.08)
    tag = ctx.cube.tag
    if tag == "board" and ctx.face in ("front", "back"):
        if ctx.s % 7 == 0:
            v -= 0.24
        elif ctx.s % 7 == 1:
            v += 0.07
        v += (hash01(ctx.s // 7, 802) - 0.5) * 0.16 + (noise3(x * 0.9, y * 0.16, z * 0.9, 803) - 0.5) * 0.2
    elif tag == "board" and ctx.face in ("west", "east"):
        if ctx.s % 7 == 0:
            v -= 0.22
        v += (noise3(x * 0.9, y * 0.16, z * 0.9, 803) - 0.5) * 0.2
    elif tag == "floor" and ctx.face in ("top", "bottom"):
        if ctx.s % 9 == 0:
            v -= 0.24
        v += (noise3(x * 0.6, 0.0, z * 0.14, 804) - 0.5) * 0.24
    else:
        v += (noise3(x * 0.4, y * 0.4, z * 0.4, 805) - 0.5) * 0.2
        if ctx.w > 1 and (ctx.s == 0 or ctx.t == 0):
            v += 0.08
    return pick(ctx.pal["wood"], v)


def _steel(ctx: Ctx):
    x, y, z = ctx.world
    v = 0.52 + _LIT[ctx.face] * 1.2 + (noise3(x * 0.7, y * 0.7, z * 0.7, 806) - 0.5) * 0.18 + _grain(ctx, 0.05)
    if ctx.h > 1 and ctx.t == 0:
        v += 0.14
    if ctx.h > 2 and ctx.t == ctx.h - 1:
        v -= 0.16
    if ctx.cube.tag in ("band", "tyre", "edge", "peytral", "crinet") and ctx.face in ("front", "back", "west", "east", "top") and ctx.s % 9 in (4, 5) and ctx.t in (ctx.h // 2, max(0, ctx.h // 2 - 1)):
        return pick(ctx.pal["brass"] if ctx.cube.tag in ("peytral", "crinet") else ctx.pal["steel"], 0.95)
    return pick(ctx.pal["steel"], v)


def _blade(ctx: Ctx):
    v = 0.72 + _LIT[ctx.face]
    if ctx.h > 1 and ctx.t == 0 and ctx.face in ("front", "back"):
        v = 1.0
    return pick(ctx.pal["steel"], v + _grain(ctx, 0.05))


def _brass(ctx: Ctx):
    return pick(ctx.pal["brass"], 0.58 + _LIT[ctx.face] + (0.25 if ctx.s == 0 and ctx.t == 0 else 0.0) + _grain(ctx, 0.08))


def _leather(ctx: Ctx):
    v = 0.42 + _LIT[ctx.face] + _grain(ctx, 0.1)
    if min(ctx.w, ctx.h) > 2 and (ctx.t in (0, ctx.h - 1) or ctx.s in (0, ctx.w - 1)):
        v -= 0.14
    elif min(ctx.w, ctx.h) > 3 and (ctx.t in (1, ctx.h - 2) or ctx.s in (1, ctx.w - 2)) and (ctx.s + ctx.t) % 3 == 0:
        v += 0.26                                                          # die Naht
    return pick(ctx.pal["leather"], v)


def _fletch(ctx: Ctx):
    return pick(ctx.pal["fletch"], 0.7 + _LIT[ctx.face] + _grain(ctx, 0.2))


def _coat(ctx: Ctx):
    """Kurzes, glänzendes Fell über Muskeln."""
    x, y, z = ctx.world
    v = 0.5 + _LIT[ctx.face] + (noise3(x * 0.28, y * 0.28, z * 0.2, 807) - 0.5) * 0.26 + _grain(ctx, 0.05)
    if ctx.face in ("west", "east", "front", "back"):
        ry = rel_y(ctx)
        v -= ry * 0.14
        if ctx.cube.tag in ("barrel", "croup") and 0.12 < ry < 0.32:
            v += 0.1                                                        # Glanz auf der Rundung
    if ctx.cube.tag == "muzzle":
        v -= 0.16
        if ctx.face == "front" and ctx.t == ctx.h // 2 and (ctx.s == 0 or ctx.s == ctx.w - 1):
            return pick(ctx.pal["hoof"], 0.0)                               # die Nüstern
    if ctx.cube.tag == "nose" and ctx.face == "top":
        v += 0.05
    return pick(ctx.pal["fur"], v)


def _leg(ctx: Ctx):
    col = _coat(ctx)
    if ctx.pal["_sock"] > 0.0 and rel_y(ctx) > 1.0 - ctx.pal["_sock"]:
        return pick(ctx.pal["fletch"], 0.8 + _LIT[ctx.face])
    return mix(col, pick(ctx.pal["mane"], 0.3), 0.45 * rel_y(ctx))


def _mane(ctx: Ctx):
    x, y, z = ctx.world
    v = 0.5 + _LIT[ctx.face] + (hash01(ctx.s, ctx.t // 9, 808) - 0.5) * 0.3 + _grain(ctx, 0.08)
    if ctx.face in ("west", "east", "front", "back") and ctx.t == ctx.h - 1 and hash01(ctx.s, 809) > 0.5:
        v -= 0.2
    return pick(ctx.pal["mane"], v)


def _eye(ctx: Ctx):
    if ctx.face in ("west", "east"):
        return pick(ctx.pal["eye"], 1.0 if ctx.s == 0 and ctx.t == 0 else 0.1)
    return pick(ctx.pal["fur"], 0.3)


def _hoof(ctx: Ctx):
    return pick(ctx.pal["hoof"], 0.5 + _LIT[ctx.face] + _grain(ctx, 0.12) - (0.15 if ctx.t == ctx.h - 1 else 0.0))


def _lining(ctx: Ctx):
    return pick(ctx.pal["lining"], 0.45 + _LIT[ctx.face] + _grain(ctx, 0.08))


def materials(variant: str) -> dict:
    return {"wood": _wood, "steel": _steel, "blade": _blade, "brass": _brass, "leather": _leather, "fletch": _fletch, "coat": _coat, "leg": _leg, "mane": _mane, "eye": _eye,
            "hoof": _hoof, "cloth": _lining, "trim": _lining}


def _clear(ctx: Ctx):
    return (0, 0, 0, 0)


def _cloth(ctx: Ctx):
    """Tuch und bemalte Tafeln: Falten, unten dunkler, ein heller Rand."""
    v = 0.66 + _LIT[ctx.face] * 1.1 + _grain(ctx, 0.07)
    if ctx.cube.tag in ("blanket", "flag"):
        v += math.sin(ctx.s * 0.62) * 0.08
        if ctx.face in ("west", "east", "back"):
            v -= rel_y(ctx) * 0.12
    if ctx.cube.tag == "fringe" and ctx.s % 3 == 0:
        v -= 0.25
    if ctx.cube.tag == "shield" and (ctx.s == 0 or ctx.t == 0):
        v += 0.12
    return pick(ctx.pal["grey"], v)


def _trim(ctx: Ctx):
    v = 0.7 + _LIT[ctx.face] + _grain(ctx, 0.07)
    if ctx.cube.tag == "hem" and ctx.s % 4 == 0:
        v -= 0.14
    if ctx.cube.tag == "flag":
        v += math.sin(ctx.s * 0.62) * 0.08
    return pick(ctx.pal["grey"], v)


def overlay(which: str) -> dict:
    out = {name: _clear for name in materials("rappen")}
    out["cloth" if which == "decke" else "trim"] = _cloth if which == "decke" else _trim
    return out
