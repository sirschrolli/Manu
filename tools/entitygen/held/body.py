"""
Der Spieler für die Vorschau: der Mensch von Minecraft mit Gelenken (so teilt ihn im Spiel ``ZombieJoints``) in einer eigenen Haut, dazu einfache Waffen. Im Spiel
trägt jeder seine eigene Skin; hiervon kommt nichts in die Mod.
"""
from __future__ import annotations

from types import SimpleNamespace

import numpy as np
from PIL import Image

from ..geometry import Model
from ..stage import Mesh, Stage
from .rig import DRIVEN, HIP_Y, PIVOTS, SHIN, THIGH, UPPER, WAIST

# Quader wie in der Skin von Minecraft: Größe, Ort im Bild (64 × 64)
PARTS = {"head": ((8, 8, 8), (0, 0)), "body": ((8, 12, 4), (16, 16)), "arm_r": ((4, 12, 4), (40, 16)), "arm_l": ((4, 12, 4), (32, 48)),
         "leg_r": ((4, 12, 4), (0, 16)), "leg_l": ((4, 12, 4), (16, 48))}


def _cut(m: Model, bone: str, part: str, y0: float, y1: float, origin, thin: float = 0.0):
    size, uv = PARTS[part]
    c = m.cube(bone, origin, (size[0], y1 - y0, size[2]), inflate=-thin)
    c.uv = (uv[0], uv[1] + int(y0))


def build() -> Model:
    m = Model("held", 64, 64)
    for name in DRIVEN:
        parent, pivot = PIVOTS[name]
        m.bone(name, parent or "root", pivot=pivot)
    top = int(HIP_Y - WAIST)
    _cut(m, "chest", "body", 0, top, (-4, -top, -2))
    _cut(m, "hips", "body", top - 1, 12, (-4, top - 1 - HIP_Y, -2), 0.06)
    _cut(m, "head", "head", 0, 8, (-4, -8, -4))
    for side in "rl":
        a, k = int(UPPER) + 2, int(THIGH)
        _cut(m, f"arm_{side}", f"arm_{side}", 0, a, (-2, -2, -2))
        _cut(m, f"forearm_{side}", f"arm_{side}", a - 1, 12, (-2, -1, -2), 0.06)
        _cut(m, f"thigh_{side}", f"leg_{side}", 0, k, (-2, 0, -2))
        _cut(m, f"shin_{side}", f"leg_{side}", k - 1, k + int(SHIN), (-2, -1, -2), 0.06)
        _cut(m, f"foot_{side}", f"leg_{side}", k + int(SHIN) - 1, 12, (-2, -1, -2), 0.03)
    return m


def texture() -> Image.Image:
    """Ein Abenteurer: braunes Haar, grüner Wappenrock über Leder, dunkle Hose, Stiefel."""
    rng = np.random.default_rng(4)
    a = np.zeros((64, 64, 4), np.uint8)

    def fill(x, y, w, h, c, n=9):
        base = np.array(c, float) + rng.integers(-n, n + 1, (h, w, 1)) + rng.integers(-3, 4, (h, w, 3))
        a[y:y + h, x:x + w, :3], a[y:y + h, x:x + w, 3] = np.clip(base, 0, 255), 255

    skin, hair, tunic, leather, trouser, boot, steel = (222, 176, 140), (96, 62, 38), (62, 104, 62), (112, 74, 44), (74, 66, 72), (62, 44, 32), (150, 154, 164)
    fill(0, 0, 32, 16, skin)
    fill(8, 0, 16, 8, hair)
    for x0 in (0, 16, 24):                                                      # Seiten und Hinterkopf
        fill(x0, 8, 8, 5, hair)
    fill(24, 8, 8, 8, hair)
    fill(8, 8, 8, 2, hair)
    fill(8, 10, 1, 2, hair)
    fill(15, 10, 1, 2, hair)
    for x, c in ((10, (240, 240, 240)), (11, (60, 92, 140)), (13, (60, 92, 140)), (14, (240, 240, 240))):
        fill(x, 12, 1, 1, c, 0)
    fill(11, 14, 3, 1, (170, 104, 88), 3)
    fill(12, 13, 1, 1, (200, 150, 118), 2)
    # Leib
    fill(16, 16, 24, 16, tunic)
    fill(16, 28, 24, 1, leather)
    fill(23, 28, 2, 1, (214, 178, 84), 4)
    fill(22, 20, 4, 1, leather)
    fill(23, 21, 2, 1, skin)
    for x, y in ((40, 16), (32, 48)):                                           # Arme: Ärmel, Lederstulpen, Hände
        fill(x, y, 16, 16, tunic)
        fill(x, y + 4, 16, 2, steel, 6)
        fill(x, y + 10, 16, 4, leather)
        fill(x, y + 14, 16, 2, skin)
        fill(x + 8, y, 4, 4, skin)
    for x, y in ((0, 16), (16, 48)):
        fill(x, y, 16, 16, trouser)
        fill(x, y + 11, 16, 5, boot)
        fill(x, y + 11, 16, 1, leather)
    return Image.fromarray(a, "RGBA")


# ------------------------------------------------------------------ Waffen: Quader (von, bis, Farbe) längs −y (oben die Spitze), −z ist die Schneide
STAHL, STAHL2, HOLZ, LEDER, GOLD, KNOCHEN = (196, 204, 216), (150, 158, 172), (122, 84, 50), (92, 58, 36), (214, 176, 80), (226, 218, 196)
WAFFEN = {
    "schwert": [((-.7, -2, -.7), (.7, 4.4, .7), LEDER), ((-.9, 4.2, -.9), (.9, 5.8, .9), GOLD), ((-.8, -3.2, -3), (.8, -2, 3), GOLD),
                ((-.45, -12.4, -1.4), (.45, -3.2, 1.4), STAHL), ((-.45, -13.8, -.8), (.45, -12.4, .8), STAHL)],
    "dolch": [((-.6, -1.5, -.6), (.6, 2.6, .6), LEDER), ((-.7, -2.3, -2), (.7, -1.5, 2), STAHL2), ((-.4, -8, -1), (.4, -2.3, 1), STAHL)],
    "gross": [((-.8, -3, -.8), (.8, 6.6, .8), LEDER), ((-1, 6.4, -1), (1, 8.2, 1), GOLD), ((-.9, -4.4, -4.4), (.9, -3, 4.4), GOLD),
              ((-.6, -20, -2.2), (.6, -4.4, 2.2), STAHL), ((-.6, -22.5, -1.2), (.6, -20, 1.2), STAHL)],
    "axt": [((-.7, -11, -.7), (.7, 6, .7), HOLZ), ((-.6, -12.5, -4.6), (.6, -6.5, 0), STAHL), ((-.7, -11.5, 0), (.7, -8, 1.6), STAHL2)],
    "hammer": [((-.8, -15, -.8), (.8, 9, .8), HOLZ), ((-2.2, -17.5, -4), (2.2, -12.5, 4), STAHL2), ((-2.4, -17.8, -4.4), (2.4, -12.2, -3.4), STAHL)],
    "stange": [((-.7, -16, -.7), (.7, 16, .7), HOLZ), ((-.45, -23, -1.2), (.45, -16, 1.2), STAHL), ((-.5, -17, -3.8), (.5, -12.5, -.5), STAHL2)],
    "rapier": [((-.5, -1.4, -.5), (.5, 3.4, .5), LEDER), ((-.7, 3.2, -.7), (.7, 4.6, .7), GOLD), ((-1.4, -2.4, -2), (1.4, -1.2, 2), GOLD), ((-.35, -1.4, -2.2), (.35, 3, -1.8), GOLD),
               ((-.3, -17.5, -.5), (.3, -2.4, .5), STAHL)],
    "stab": [((-.7, -17, -.7), (.7, 17, .7), HOLZ), ((-.9, -17.4, -.9), (.9, -14, .9), STAHL2), ((-.9, 14, -.9), (.9, 17.4, .9), STAHL2)],
    "rohr": [((-.75, -24.4, -.75), (.75, 3.4, .75), (178, 166, 88)), ((-1, 2.6, -1), (1, 3.9, 1), KNOCHEN), ((-.9, -1.8, -.9), (.9, 1.6, .9), (150, 48, 40)), ((-.9, -24.8, -.9), (.9, -23.8, .9), KNOCHEN)],
    "buechse": [((-1, -8, -1.3), (1, 2, 1), HOLZ), ((-.95, 1.6, -1.9), (.95, 6.6, .7), HOLZ), ((-1, 6.2, -2.4), (1, 6.8, .8), GOLD), ((-.9, -17.6, -.4), (.9, -2, 1.4), STAHL2), ((-.8, -15.4, -1.4), (.8, -8, -.4), HOLZ),
                ((-1.5, -19.6, -1), (1.5, -17.4, 2), GOLD), ((-2.4, -21.6, -1.9), (2.4, -19.6, 2.9), GOLD), ((1, -6.4, -.9), (1.4, -1.5, 1), STAHL)],
    "faust": [],
    "werkzeug": [((-.7, -10, -.7), (.7, 5, .7), HOLZ), ((-.7, -11.6, -5), (.7, -9.6, 5), STAHL2)],
}


def waffe(st: Stage, name: str, turn: np.ndarray, at: np.ndarray, place) -> list:
    """Zeichnet eine Waffe in ihrer Lage (``place``: von Modell- zu Bühnenkoordinaten); gibt ihre Ecken für den Schatten zurück."""
    faces = [((0, 0, -1), ((-1, -1, -1), (1, -1, -1), (1, 1, -1), (-1, 1, -1))), ((0, 0, 1), ((1, -1, 1), (-1, -1, 1), (-1, 1, 1), (1, 1, 1))),
             ((-1, 0, 0), ((-1, -1, 1), (-1, -1, -1), (-1, 1, -1), (-1, 1, 1))), ((1, 0, 0), ((1, -1, -1), (1, -1, 1), (1, 1, 1), (1, 1, -1))),
             ((0, -1, 0), ((-1, -1, 1), (1, -1, 1), (1, -1, -1), (-1, -1, -1))), ((0, 1, 0), ((-1, 1, -1), (1, 1, -1), (1, 1, 1), (-1, 1, 1)))]
    out = []
    for lo, hi, color in WAFFEN[name]:
        lo, hi = np.array(lo, float), np.array(hi, float)
        c, h = (lo + hi) / 2, (hi - lo) / 2
        tex = np.zeros((2, 2, 4), np.uint8)
        tex[..., :3], tex[..., 3] = color, 255
        co, li = [], []
        for n, corners in faces:
            pts = place(np.array([at + turn @ (c + np.array(k) * h) for k in corners]))
            nn = place(np.array([at, at + turn @ np.array(n, float)]))
            nn = nn[1] - nn[0]
            co.append(pts)
            li.append([0.62 + 0.30 * max(0.0, -nn[1]) + 0.16 * max(0.0, -nn[2]) + 0.06 * nn[0]] * 3)
        co = np.array(co)
        st._emit(co, np.zeros((len(faces), 4, 2)) + 0.5, np.array(li), tex, None)
        out.append(co)
    return out


def mesh() -> Mesh:
    return Mesh(build())


SPITZE = SimpleNamespace(**{k: (min((b[0][1] for b in v), default=-3.0)) for k, v in WAFFEN.items()})
