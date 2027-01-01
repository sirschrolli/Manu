"""
Was Schrolli der Schöpfer zurücklässt (Vorschau 29): seine Rüstung für Spieler (Flügelreif, Muskelpanzer, Kriegsrock, Stiefel), sein Speer, seine Klinge aus Licht und
die Weltkugel. Alles ist aus denselben Stoffen wie er selbst (schrolli.py) und wird wie er gezeichnet: creator/<name>.mesh, gelesen von CreatorShape.

    python3 -B -m tools.entitygen.rulers.schoepfer_beute [ruestung] [speer] [klinge] [kugel] [schau=BILD.jpg]      (ohne Angabe: alles)

Die Rüstung sitzt auf dem Leib der Spieler (Kopf 8 × 8 × 8, Leib 8 × 12 × 4, Arme und Beine 4 × 12 × 4, Gelenke an Taille, Ellbogen, Knie und Knöchel): Ihre obersten
Knochen („kopf“, „brust“, „becken“, „arm_r“ …) sind die Glieder des Spielers, alles darunter bewegt CreatorArmourLayer.
"""
from __future__ import annotations

import math
import sys
import time

import numpy as np
from PIL import Image

from ..geometry import Model
from ..paint import paint_model
from ..stage import Mesh, Stage, bake, occlusion
from . import schrolli as S
from .parts import box, sbox
from .schrolli_export import ASSETS, TEX, _write, netz

#: wo die Glieder eines stehenden Spielers sind (Modelleinheiten)
GLIEDER = {
    "kopf": (0, 0, 0), "brust": (0, 0, 0), "becken": (0, 9, 0), "arm_r": (-5, 2, 0), "arm_l": (5, 2, 0), "unterarm_r": (-6, 6, 0), "unterarm_l": (6, 6, 0),
    "bein_r": (-1.9, 12, 0), "bein_l": (1.9, 12, 0), "schiene_r": (-1.9, 17, 0), "schiene_l": (1.9, 17, 0), "fuss_r": (-1.9, 22, 0), "fuss_l": (1.9, 22, 0),
}
#: welches Glied zu welchem Rüstungsteil gehört (Kopf, Brust, Beine, Füße)
STREIFEN = 8


def _feder(m: Model, n: str, ln: float, breit: float, dick: float, kiel: float = 0.13):
    """Eine Schwungfeder aus Schmelz mit goldenem Kiel; sie wächst nach oben (−y) aus ihrem Knochen."""
    for lo, hi, k in ((0, 0.16, 0.70), (0.15, 0.62, 1.0), (0.61, 0.83, 0.78), (0.82, 1.0, 0.42)):
        box(m, n, -dick, dick, -ln * hi, 0.35 if lo == 0 else -ln * lo, -breit * k, breit * k, "ivory_leaf")
    box(m, n, -dick - 0.07, dick + 0.07, -ln * 0.88, 0.3, -kiel, kiel, "gold")


def reif(m: Model):
    """Der geflügelte Goldreif: vorn der Sonnenstein unter drei Strahlen, an den Schläfen je vier Schwungfedern."""
    b = "reif"
    m.bone(b, "kopf", pivot=(0, -6.35, 0), rotation=(-3, 0, 0))
    box(m, b, -4.95, 4.95, -0.62, 0.62, -5.25, -4.55, "gold")
    box(m, b, -4.95, 4.95, -0.62, 0.62, 4.55, 5.20, "gold")
    box(m, b, -5.06, 5.06, -0.18, 0.18, -5.36, -5.1, "ivory_leaf")
    for s, sx in (("r", -1), ("l", 1)):
        sbox(m, b, sx, 4.55, 5.20, -0.62, 0.62, -5.1, 5.1, "gold")
        sbox(m, b, sx, 5.1, 5.32, -0.18, 0.18, -5.0, 4.9, "ivory_leaf")
        f = f"fluegel_{s}"
        m.bone(f, b, pivot=(5.15 * sx, 0.0, -0.6))
        for i, (ln, tilt, out) in enumerate(((11.0, 64, 11), (9.3, 50, 14), (7.4, 36, 17), (5.4, 22, 20))):
            n = f"schlaefe_{s}{i}"
            m.bone(n, f, pivot=((0.15 + 0.10 * i) * sx, 0.3 - 0.14 * i, -0.5 + 0.55 * i), rotation=(-tilt, 0, out * sx))
            _feder(m, n, ln, 1.16 - 0.05 * i, 0.20 - 0.015 * i)
        for i in range(2):
            n = f"scheibe_{s}{i}"
            m.bone(n, b, pivot=(5.45 * sx, 0.0, -1.1), rotation=(i * 45, 0, 0))
            box(m, n, -0.50, 0.50, -1.10, 1.10, -1.10, 1.10, "gold")
        box(m, b, sx * 5.45 - 0.72, sx * 5.45 + 0.72, -0.58, 0.58, -1.68, -0.52, "stone")
        # die Zacken werden zur Seite hin kleiner
        for i, (x, ln, tilt) in enumerate(((1.95, 2.2, 10), (3.15, 1.7, 14), (4.25, 1.3, 18))):
            n = f"zacke_{s}{i}"
            m.bone(n, b, pivot=(x * sx, -0.5, -4.9), rotation=(-4, 0, tilt * sx))
            box(m, n, -0.34, 0.34, -ln * 0.62, 0.2, -0.22, 0.24, "gold")
            box(m, n, -0.18, 0.18, -ln, -ln * 0.60, -0.16, 0.18, "gold")
            box(m, n, -0.22, 0.22, -0.35, 0.05, -0.42, 0.0, "stone")
    for i in range(2):
        n = f"fassung{i}"
        m.bone(n, b, pivot=(0, -0.25, -5.1), rotation=(0, 0, i * 45))
        box(m, n, -1.14, 1.14, -1.14, 1.14, -0.42 - 0.05 * i, 0.5, "gold")
    for i in range(2):
        n = f"sonne{i}"
        m.bone(n, b, pivot=(0, -0.25, -5.45), rotation=(0, 0, i * 45))
        box(m, n, -0.66, 0.66, -0.66, 0.66, -0.34 - 0.06 * i, 0.3, "sunstone")
    for i, (x, ln, tilt) in enumerate(((0.0, 4.0, 0), (-0.78, 2.7, -24), (0.78, 2.7, 24))):
        n = f"strahl{i}"
        m.bone(n, b, pivot=(x, -1.05, -5.05), rotation=(-7, 0, tilt))
        box(m, n, -0.36, 0.36, -ln * 0.62, 0.3, -0.24, 0.26, "gold")
        box(m, n, -0.19, 0.19, -ln, -ln * 0.60, -0.17, 0.19, "gold")


def panzer(m: Model):
    """Der Muskelpanzer: Brustmuskeln mit Goldkante, sechs Bauchmuskeln, Schienen an den Flanken, der Sonnenstein mit Strahlen, Schulterlagen, Armschienen, zwei Umhangbahnen."""
    b = "brust"
    box(m, b, -4.60, 4.60, -0.30, 4.50, -2.72, 2.72, "ivory")
    box(m, b, -4.48, 4.48, 4.40, 7.10, -2.60, 2.60, "ivory")
    box(m, b, -4.38, 4.38, 7.00, 9.70, -2.50, 2.50, "ivory")
    for s, sx in (("r", -1), ("l", 1)):
        p = f"muskel_{s}"
        m.bone(p, b, pivot=(0.10 * sx, 2.35, -2.70), rotation=(-5, 5 * sx, 0))
        sbox(m, p, sx, 0.0, 4.42, -1.85, 0.72, -0.84, 0.9, "ivory_fine")
        sbox(m, p, sx, 0.20, 4.15, 0.66, 1.42, -0.70, 0.8, "ivory_fine")
        sbox(m, p, sx, 0.50, 3.60, 1.34, 1.74, -0.50, 0.7, "gold")
        sbox(m, p, sx, 0.9, 4.62, -2.16, -1.74, -0.98, 0.3, "gold")
        for y0, y1, w, t in ((4.25, 5.62, 1.95, 3.14), (5.78, 7.14, 1.88, 3.18), (7.30, 8.70, 1.72, 3.08)):
            sbox(m, b, sx, 0.13, w, y0, y1, -t, -2.3, "ivory_fine")
        for i in range(4):
            n = f"flanke_{s}{i}"
            m.bone(n, b, pivot=(1.98 * sx, 4.25 + 1.24 * i, 0), rotation=(0, 0, -24 * sx))
            sbox(m, n, sx, 0.0, 2.75, 0.0, 1.02, -2.90, 2.80, "lame")
            sbox(m, n, sx, 0.0, 2.82, 0.92, 1.12, -2.98, 2.88, "gold")
        for i, (r, ln) in enumerate(((20, 1.3), (52, 2.0), (86, 2.4), (118, 1.8), (150, 1.2))):
            n = f"schein_{s}{i}"
            m.bone(n, b, pivot=(0, 2.35, -3.58), rotation=(0, 0, r * sx))
            box(m, n, -0.15, 0.15, -0.95 - ln, -0.8, -0.14, 0.25, "gold")
        # Rücken
        sbox(m, b, sx, 0.45, 3.75, 0.55, 4.40, 2.5, 3.16, "ivory_back")
        sbox(m, b, sx, 0.45, 3.10, 4.30, 7.20, 2.4, 2.98, "ivory_back")
        sbox(m, b, sx, 0.45, 2.70, 7.10, 9.30, 2.3, 2.84, "ivory_back")
        # Schließen, an denen der Umhang hängt
        for i in range(2):
            n = f"schliesse_{s}{i}"
            m.bone(n, b, pivot=(3.35 * sx, 0.85, 3.2), rotation=(0, 0, i * 45))
            box(m, n, -0.86, 0.86, -0.86, 0.86, -0.3, 0.42 + 0.05 * i, "gold")
        box(m, b, sx * 3.35 - 0.42, sx * 3.35 + 0.42, 0.43, 1.27, 3.4, 3.88, "stone")
        # der Umhang: zwei schmale Bahnen aus Nacht
        eltern, ort, dreh = b, (2.95 * sx, 1.35, 3.25), (4, 5 * sx, -4 * sx)
        for i, w in enumerate((1.55, 1.80, 2.05, 2.30)):
            n = f"umhang_{s}{i + 1}"
            m.bone(n, eltern, pivot=ort, rotation=dreh)
            box(m, n, -w, w, -0.1, 4.85, -0.15 - 0.01 * i, 0.15 + 0.01 * i, "cloak_hem" if i == 3 else "cloak")
            eltern, ort, dreh = n, (0, 4.7, 0), (2, 0, 0)
    for i in range(4):
        n = f"stern{i}"
        m.bone(n, b, pivot=(0, 2.35, -3.62), rotation=(0, 0, i * 45))
        box(m, n, -0.48, 0.48, -1.18, 1.18, -0.20, 0.7, "gold")
    for i in range(2):
        n = f"stein{i}"
        m.bone(n, b, pivot=(0, 2.35, -3.80), rotation=(0, 0, i * 45))
        box(m, n, -0.66, 0.66, -0.66, 0.66, -0.24 - 0.06 * i, 0.3, "sunstone")
    box(m, b, -0.32, 0.32, 0.2, 9.4, 2.7, 3.38, "gold")
    box(m, b, -4.72, 4.72, 9.20, 9.66, -2.66, 2.66, "gold")
    # der Halsring, vorn mit einem Stein
    box(m, b, -3.15, 3.15, -0.62, 0.10, -3.02, -2.3, "gold")
    box(m, b, -3.15, 3.15, -0.62, 0.10, 2.3, 3.0, "gold")
    for sx in (-1, 1):
        sbox(m, b, sx, 2.6, 4.66, -0.62, -0.18, -2.84, 2.84, "gold")
    box(m, b, -0.48, 0.48, -0.95, 0.15, -3.34, -2.8, "stone")
    for s, sx in (("r", -1), ("l", 1)):
        a, f = f"arm_{s}", f"unterarm_{s}"
        # vier Schulterlagen, dazu drei kurze Federn; (der Arm reicht von −1 innen bis 3 außen)
        for i, (x0, x1, y0, y1, zz) in enumerate(((-1.15, 3.55, -2.85, -0.95, 2.80), (-0.70, 4.05, -1.25, 0.60, 2.98), (0.30, 4.25, 0.25, 1.80, 2.78), (1.20, 4.10, 1.45, 2.85, 2.42))):
            sbox(m, a, sx, x0, x1, y0, y1, -zz, zz, "ivory_fine")
            sbox(m, a, sx, x0 + 0.1, x1 + 0.12, y1 - 0.18, y1 + 0.12, -zz - 0.10, zz + 0.10, "gold")
        sbox(m, a, sx, -1.0, 2.4, -3.35, -2.75, -1.8, 1.8, "gold")
        box(m, a, sx * 1.75 - 0.68, sx * 1.75 + 0.68, -2.30, -0.95, -3.26, -2.6, "stone")
        for i, (ln, tilt, yaw, zz) in enumerate(((6.0, 50, 8, 0.4), (4.9, 38, 26, 1.1), (3.8, 26, 44, 1.7))):
            n = f"schulterfeder_{s}{i}"
            m.bone(n, a, pivot=(2.55 * sx, -2.65, zz), rotation=(-yaw, 0, tilt * sx))
            _feder(m, n, ln, 1.05, 0.19)
        # die Armschiene (der Unterarm reicht von −2 bis 2, die Hand endet bei 6)
        box(m, f, -2.46, 2.46, 1.55, 3.50, -2.46, 2.46, "ivory_fine")
        box(m, f, -2.38, 2.38, 3.40, 5.00, -2.38, 2.38, "ivory_fine")
        for y in (1.30, 3.28, 4.86):
            box(m, f, -2.62, 2.62, y, y + 0.40, -2.62, 2.62, "gold")
        sbox(m, f, sx, 2.3, 2.85, 1.95, 3.10, -0.55, 0.55, "stone")
        sbox(m, f, sx, 1.9, 2.56, 5.10, 6.30, -1.7, 1.7, "gauntlet")
        for i, (ln, y) in enumerate(((3.9, 2.0), (3.0, 3.1))):
            n = f"armfeder_{s}{i}"
            m.bone(n, f, pivot=(2.2 * sx, y, 1.3), rotation=(28, 0, 26 * sx))
            box(m, n, -0.18, 0.18, -ln * 0.74, 0.3, -0.66, 0.66, "ivory_leaf")
            box(m, n, -0.14, 0.14, -ln, -ln * 0.72, -0.36, 0.36, "gold")


def rock(m: Model):
    """Der Kriegsrock: goldener Gürtel, zwei Lagen Streifen ringsum (jeder ein Knochen für sich), vorn der bestickte Schurz."""
    b = "becken"
    box(m, b, -4.72, 4.72, 0.55, 2.35, -2.92, 2.92, "belt")
    box(m, b, -4.84, 4.84, 0.40, 0.78, -3.04, 3.04, "gold")
    box(m, b, -4.84, 4.84, 2.10, 2.48, -3.04, 3.04, "gold")
    for i in range(4):
        n = f"schnalle{i}"
        m.bone(n, b, pivot=(0, 1.45, -3.05), rotation=(0, 0, i * 45))
        box(m, n, -0.52, 0.52, -1.42, 1.42, -0.25, 0.4, "gold")
    box(m, b, -0.62, 0.62, 0.83, 2.07, -3.62, -3.15, "sunstone")
    for s, z, kipp in (("v", -2.78, -4), ("h", 2.78, 4)):
        for i in range(STREIFEN):
            u = (i + 0.5) / STREIFEN * 2 - 1
            n = f"streifen_{s}{i}"
            m.bone(n, b, pivot=(4.22 * u, 2.2, z), rotation=(kipp, 0, -7 * u))
            d = -1 if s == "v" else 1
            ln = 6.3 - 0.5 * abs(u)
            box(m, n, -0.49, 0.49, 0, ln, -0.16, 0.16, "strap")
            box(m, n, -0.54, 0.54, ln - 0.95, ln + 0.18, -0.22, 0.22, "gold")
            for y in (3.1, 4.5):
                box(m, n, -0.20, 0.20, y, y + 0.42, -0.28, 0.28, "gold")
            # die obere Lage: kurze Blätter aus Schmelz
            box(m, n, -0.51, 0.51, 0.0, 2.1, *sorted((0.14 * d, 0.50 * d)), "ivory_leaf")
            box(m, n, -0.33, 0.33, 2.0, 2.75, *sorted((0.14 * d, 0.46 * d)), "ivory_leaf")
            box(m, n, -0.10, 0.10, 0.1, 2.6, *sorted((0.3 * d, 0.60 * d)), "gold")
    for s, sx in (("r", -1), ("l", 1)):
        for i in range(4):
            u = (i + 0.5) / 4 * 2 - 1
            n = f"streifen_{s}{i}"
            m.bone(n, b, pivot=(4.62 * sx, 2.2, 2.3 * u), rotation=(-5 * u, 0, -5 * sx))
            ln = 6.0
            box(m, n, -0.16, 0.16, 0, ln, -0.53, 0.53, "strap")
            box(m, n, -0.22, 0.22, ln - 0.95, ln + 0.18, -0.58, 0.58, "gold")
            for y in (3.1, 4.5):
                box(m, n, -0.28, 0.28, y, y + 0.42, -0.20, 0.20, "gold")
            sbox(m, n, sx, 0.14, 0.50, 0.0, 2.1, -0.55, 0.55, "ivory_leaf")
            sbox(m, n, sx, 0.14, 0.46, 2.0, 2.75, -0.35, 0.35, "ivory_leaf")
            sbox(m, n, sx, 0.3, 0.60, 0.1, 2.6, -0.10, 0.10, "gold")
    m.bone("schurz1", b, pivot=(0, 2.25, -3.10), rotation=(-5, 0, 0))
    box(m, "schurz1", -1.30, 1.30, -0.2, 4.7, -0.26, 0.16, "tabard")
    m.bone("schurz2", "schurz1", pivot=(0, 4.6, 0), rotation=(2, 0, 0))
    box(m, "schurz2", -1.30, 1.30, -0.1, 4.2, -0.25, 0.15, "tabard_low")
    for i in range(5):
        box(m, "schurz2", -1.22 + 0.56 * i, -1.02 + 0.56 * i, 4.1, 4.9 + (0.4 if i == 2 else 0.15 if i in (1, 3) else 0.0), -0.18, 0.08, "gold")


def stiefel(m: Model):
    """Beinschienen mit Kniestein und gepanzerte Schuhe, an den Fersen kleine Schwingen."""
    for s, sx in (("r", -1), ("l", 1)):
        n, f = f"schiene_{s}", f"fuss_{s}"
        box(m, n, -1.85, 1.85, -1.75, 0.95, -3.10, -1.9, "gold")
        box(m, n, -1.25, 1.25, -2.35, -1.65, -2.95, -2.0, "gold")
        box(m, n, -0.66, 0.66, -1.15, 0.30, -3.50, -2.9, "stone")
        box(m, n, -2.42, 2.42, 0.95, 3.10, -2.66, 2.50, "ivory_fine")
        box(m, n, -2.32, 2.32, 3.00, 4.95, -2.50, 2.38, "ivory_fine")
        box(m, n, -0.28, 0.28, 0.8, 4.9, -2.98, -2.3, "gold")
        for y in (0.72, 4.46):
            box(m, n, -2.56, 2.56, y, y + 0.44, -2.80, 2.64, "gold")
        ferse = f"fersen_{s}"
        m.bone(ferse, f, pivot=(2.25 * sx, -0.5, 1.2))
        for i in range(3):
            q = f"fersenfeder_{s}{i}"
            m.bone(q, ferse, pivot=(0.1 * i * sx, 0.15 * i, 0.2 * i), rotation=(36 + 22 * i, 0, 20 * sx))
            ln = 5.4 - 1.1 * i
            box(m, q, -0.16, 0.16, -ln * 0.74, 0.3, -0.62, 0.62, "ivory_leaf")
            box(m, q, -0.13, 0.13, -ln, -ln * 0.72, -0.34, 0.34, "gold")
        sbox(m, f, sx, 2.1, 2.62, -1.0, 0.1, 0.65, 1.75, "gold")
        box(m, f, -2.38, 2.38, -0.35, 2.06, -2.56, 2.46, "ivory_fine")
        box(m, f, -2.46, 2.46, 1.62, 2.10, -2.66, 2.56, "gold")
        box(m, f, -2.12, 2.12, 0.35, 2.06, -3.70, -2.4, "ivory_fine")
        box(m, f, -1.72, 1.72, 0.95, 2.05, -4.60, -3.5, "gold")


def _modell(name: str, w: int, h: int, res: int = 3) -> Model:
    m = Model(name, w, h)
    m.tex_res = res
    return m


def ruestung() -> Model:
    m = _modell("ruestung", 256, 256)
    for n, ort in GLIEDER.items():
        m.bone(n, "root", pivot=ort)
    reif(m)
    panzer(m)
    rock(m)
    stiefel(m)
    return m


def ruestung_beweglich(m: Model) -> list[str]:
    fest = set(GLIEDER) | {f"fluegel_{s}" for s in "rl"} | {f"umhang_{s}{i}" for s in "rl" for i in (1, 2, 3, 4)} | {"schurz1", "schurz2"} | {f"fersen_{s}" for s in "rl"}
    fest |= {f"streifen_{s}{i}" for s in "vh" for i in range(STREIFEN)} | {f"streifen_{s}{i}" for s in "rl" for i in range(4)}
    return [b for b in m.bones if b in fest]


# =============================================================================================
# Speer und Klinge: Der Ursprung liegt in der Faust, die Spitze zeigt nach oben (−y), die Schneiden liegen längs z
# =============================================================================================

def speer() -> Model:
    """Sein Speer, auf Menschenmaß: ein Schaft aus graviertem Gold, das Blatt aus Kristall zwischen zwei goldenen Schwingen, um seinen Hals kreist ein Reif aus Licht."""
    m = _modell("himmelsspeer", 128, 128)
    b = "speer"
    m.bone(b, "root")
    S.rod(m, b, -14.6, 17.4, 0.42, "shaft")
    S.rod(m, b, -2.9, 3.1, 0.56, "grip")
    S.rod(m, b, 7.0, 11.0, 0.55, "grip")
    for y in (-3.2, 3.3, 6.8, 11.2, -9.4):
        S.rod(m, b, y - 0.34, y + 0.34, 0.74, "gold")
        S.rod(m, b, y - 0.12, y + 0.12, 0.88, "gold")
    S.rod(m, b, 17.1, 18.1, 0.78, "gold")
    S.rod(m, b, 18.0, 20.4, 0.42, "crystal")
    S.rod(m, b, 20.3, 21.6, 0.22, "crystal")
    S.rod(m, b, -15.6, -14.0, 0.86, "gold")
    box(m, b, -0.80, 0.80, -17.2, -15.4, -0.80, 0.80, "gold")
    box(m, b, -0.98, 0.98, -16.8, -15.9, -0.46, 0.46, "stone")
    n = 12
    for i in range(n):
        u0, u1 = i / n, (i + 1) / n
        halb = 1.55 * math.sin(math.pi * min(1.0, 0.16 + 0.84 * (u0 + u1) / 2)) ** 0.8 + 0.16
        lo, hi = -18.8 - 13.4 * u1, -18.8 - 13.4 * u0
        box(m, b, -0.30 - 0.10 * halb, 0.30 + 0.10 * halb, lo, hi, -halb * 0.60, halb * 0.60, "crystal")
        box(m, b, -0.13, 0.13, lo, hi, -halb, halb, "crystal_edge")
    for d in (-1, 1):
        for i, (ln, tilt, y) in enumerate(((9.0, 15, -16.6), (7.4, 28, -16.4), (5.8, 43, -16.2), (4.3, 60, -16.0), (2.9, 80, -15.8))):
            q = f"schwinge_{'a' if d < 0 else 'b'}{i}"
            m.bone(q, b, pivot=(0, y, 0.6 * d), rotation=(-tilt * d, 0, 0))
            t = 0.32 - 0.04 * i
            box(m, q, -t, t, -ln * 0.70, 0.3, *sorted((-0.30 * d, 0.74 * d)), "gold")
            box(m, q, -t * 0.8, t * 0.8, -ln * 0.90, -ln * 0.69, *sorted((-0.13 * d, 0.58 * d)), "gold")
            box(m, q, -t * 0.6, t * 0.6, -ln, -ln * 0.89, *sorted((0.04 * d, 0.38 * d)), "gold")
    # der Reif aus Licht, der um den Hals des Blatts kreist
    m.bone("lichtreif", b, pivot=(0, -18.0, 0), rotation=(12, 0, 0))
    for i in range(16):
        q = f"glied{i}"
        m.bone(q, "lichtreif", rotation=(0, i * 22.5, 0))
        box(m, q, -0.68, 0.68, -0.13, 0.13, -3.45, -3.05, "halo_thin")
        if i % 4 == 0:
            box(m, q, -0.34, 0.34, -0.34, 0.34, -3.72, -2.95, "halo_gem")
    return m


def klinge() -> Model:
    """Seine Klinge: goldener Griff mit Schwingen als Parierstange, darüber nur Licht."""
    m = _modell("lichtklinge", 128, 128)
    b = "griff"
    m.bone(b, "root")
    S.rod(m, b, -2.6, 3.2, 0.50, "grip")
    for y in (-1.3, 0.3, 1.9):
        S.rod(m, b, y - 0.14, y + 0.14, 0.60, "gold")
    S.rod(m, b, 3.0, 4.0, 0.80, "gold")
    box(m, b, -0.58, 0.58, 3.9, 4.9, -0.58, 0.58, "stone")
    box(m, b, -0.76, 0.76, -4.5, -2.4, -1.15, 1.15, "gold")
    box(m, b, -0.94, 0.94, -3.95, -3.0, -0.48, 0.48, "stone")
    for d in (-1, 1):
        for i, (ln, tilt) in enumerate(((6.4, 58), (5.2, 76), (4.0, 94), (2.8, 114))):
            n = f"parier_{'a' if d < 0 else 'b'}{i}"
            m.bone(n, b, pivot=(0, -3.7 + 0.32 * i, 0.8 * d), rotation=(-tilt * d, 0, 0))
            t = 0.32 - 0.045 * i
            box(m, n, -t, t, -ln * 0.70, 0.3, *sorted((-0.32 * d, 0.70 * d)), "gold")
            box(m, n, -t * 0.7, t * 0.7, -ln, -ln * 0.69, *sorted((-0.1 * d, 0.46 * d)), "gold")
    m.bone("licht", b, pivot=(0, -4.3, 0))
    n, ln = 14, 24.0
    for i in range(n):
        u = (i + 0.5) / n
        halb = (1.20 + 0.30 * math.sin(math.pi * min(1.0, u * 1.35))) * (1.0 if u < 0.72 else 1.0 - ((u - 0.72) / 0.28) ** 1.4 * 0.78)
        lo, hi = -ln * (i + 1) / n, -ln * i / n
        box(m, "licht", -0.26, 0.26, lo, hi, -halb * 0.5, halb * 0.5, "light_core")
        box(m, "licht", -0.14, 0.14, lo, hi, -halb, halb, "light_edge")
    box(m, "licht", -0.09, 0.09, -ln - 1.0, -ln, -0.20, 0.20, "light_edge")
    return m


def kugel(r: int = 9) -> tuple[list, list]:
    """Die Weltkugel in klein: Meere, Länder, Eis an den Polen, Wolken, die sich für sich drehen, ein goldener Reif und ein Mond."""
    from . import voxelnetz as V
    from .schoepfer_dinge import _rgb, _stufen, rauschen
    n = 2 * (r + 3) + 1
    g = np.arange(n) - n // 2
    x, y, z = np.meshgrid(g, g, g, indexing="ij")
    d = np.sqrt(x * x + y * y + z * z)
    hoehe, grob = rauschen((n, n, n), 9.0, 7, 3), rauschen((n, n, n), 4.0, 11, 2)
    land = hoehe > 0.53
    berg = (hoehe > 0.66) & (grob > 0.48)
    voll = d <= r + 0.3 + land * 0.8 + berg * 0.9
    breite = np.abs(y) / r
    eis = breite + (grob - 0.5) * 0.3 > 0.86
    farbe = _stufen(np.clip((hoehe - 0.28) / 0.25, 0, 1), _rgb("#0a2a66", "#124a96", "#2270c0", "#48a4dc", "#8cd8ea"))
    farbe = np.where(land[..., None], _stufen(np.clip((hoehe - 0.53) * 6 + (grob - 0.5) * 0.7, 0, 1), _rgb("#dccb88", "#86b84e", "#4f9138", "#356f2e")), farbe)
    farbe = np.where(berg[..., None], _stufen(grob, _rgb("#8d867c", "#d6d2cc", "#ffffff")), farbe)
    farbe = np.where(eis[..., None], _stufen(grob, _rgb("#c4e4f4", "#f0fafe", "#ffffff")), farbe)
    flaechen = V.gitter(voll, farbe, np.where(land | eis, 0.0, 0.34), 1.0, knochen=0)
    wolken = rauschen((n, n, n), 7.0, 23, 3)
    schale = (d > r + 1.7) & (d <= r + 2.7) & (wolken > 0.62)
    flaechen += V.gitter(schale, np.full((*schale.shape, 3), 0.97), np.zeros(schale.shape), 1.0, knochen=1, schatten=False)
    m = 2 * 16 + 1
    h = np.arange(m) - m // 2
    a, c = np.meshgrid(h, h, indexing="ij")
    q = np.hypot(a, c)
    ring = ((q > 13.2) & (q < 15.3))[:, None, :]
    gold = _stufen(np.clip((q - 13.2) / 2.1, 0, 1), _rgb("#d09026", "#ffe38c", "#c8861e"))[:, None]
    flaechen += V.gitter(ring, gold, np.full(ring.shape, 0.60), 1.0, knochen=2)
    k = np.arange(5) - 2
    a, b, c = np.meshgrid(k, k, k, indexing="ij")
    mond = a * a + b * b + c * c <= 5
    flaechen += V.gitter(mond, _stufen(rauschen((5, 5, 5), 2.0, 3, 1), _rgb("#a8a4b4", "#dcd8e4", "#ffffff")), np.full(mond.shape, 0.25), 0.8, mitte=(0.0, 0.0, -17.6), knochen=3)
    ruhe = (0.0, 0.0, 0.0, 1.0)
    return [("kugel", -1, (0, 0, 0), ruhe), ("wolken", 0, (0, 0, 0), ruhe), ("ring", -1, (0, 0, 0), ruhe), ("mond", -1, (0, 0, 0), ruhe)], flaechen


WAFFEN = {"speer": ("himmelsspeer", speer, ("speer", "lichtreif")), "klinge": ("lichtklinge", klinge, ("griff", "licht"))}


# =============================================================================================
# Ausgeben
# =============================================================================================

def _malen(m: Model, gruppen: dict, strahlen: int = 32):
    ao = occlusion(m, None, groups=gruppen, reach=3.2, rays=strahlen, hidden=())
    bild, glanz = paint_model(m, S.materials("schrolli"), S.PALETTES["schrolli"], seed=100, params=S.params(m, "schrolli"))
    return bake(bild, ao, 0.66).convert("RGBA"), glanz.convert("RGBA")


def ausgeben(m: Model, name: str, knochen: list[str], gruppen: dict | None = None):
    m.pack()
    m.resolve_coplanar()
    bild, glanz = _malen(m, gruppen or {})
    hoch = max(c.uv[1] + c.uv_size[1] for c in m.all_cubes()) * m.tex_res
    for art, b in (("", bild), ("_glow", glanz)):
        b.crop((0, 0, m.tex_w * m.tex_res, hoch)).save(TEX / f"{name}{art}.png", optimize=True)
    data, zahlen = netz(m, {1: glanz}, knochen)
    _write(ASSETS / f"creator/{name}.mesh", data)
    print(name, {k: zahlen[k] for k in ("Knochen", "Flächen", "sichtbar", "Höhe")})
    return bild, glanz


def puppe() -> Model:
    """Ein Spieler ohne alles, nur für die Vorschau."""
    m = _modell("puppe", 128, 128, 1)
    for n, ort in GLIEDER.items():
        m.bone(n, "root", pivot=ort)
    box(m, "kopf", -4, 4, -8, 0, -4, 4, "haut")
    box(m, "brust", -4, 4, 0, 12, -2, 2, "hemd")
    for s, sx in (("r", -1), ("l", 1)):
        sbox(m, f"arm_{s}", sx, -1, 3, -2, 10, -2, 2, "haut")
        box(m, f"bein_{s}", -2, 2, 0, 12, -2, 2, "hose")
    m.pack()
    return m


def schau(aus: str, teile, pose=None, blicke=((28, 8), (-38, 6), (160, 10)), breite: int = 640, abstand: float = 5.4, ziel=(0.0, 5.0, 0.0)) -> None:
    """Vorschau: ``teile`` = [(Modell, Bild, Leuchten, Ort, Drehung)]."""
    from .. import stage as st
    from pathlib import Path
    eigen = Path("/tmp/vs/schrolli/render.c")
    if eigen.exists():
        st._SRC = eigen
    bilder = []
    for yaw, pitch in blicke:
        s = Stage(breite, int(breite * 1.25), ss=2, sky=((40, 48, 80), (150, 150, 170)))
        s.camera(yaw=yaw, pitch=pitch, dist=abstand, target=ziel)
        for m, bild, glanz, at, dreh in teile:
            s.draw(Mesh(m), bild, glanz, pose=pose if m.name in ("ruestung", "puppe") else None, at=at, yaw=dreh)
        bilder.append(s.image())
    o = Image.new("RGB", (sum(b.width for b in bilder), bilder[0].height))
    x = 0
    for b in bilder:
        o.paste(b, (x, 0))
        x += b.width
    o.save(aus, quality=90)


def main(was):
    bild = next((w[6:] for w in was if w.startswith("schau=")), None)
    was = [w for w in was if not w.startswith("schau=")] or ["ruestung", "speer", "klinge", "kugel"]
    t0 = time.time()
    fertig = []
    if "ruestung" in was:
        m = ruestung()
        fertig.append((m, *ausgeben(m, "ruestung", ruestung_beweglich(m)), (0.0, 0.0), 0.0))
        p = puppe()
        haut, leer = paint_model(p, {"haut": lambda c: (186, 138, 108, 255), "hemd": lambda c: (70, 84, 96, 255), "hose": lambda c: (58, 62, 84, 255)}, {}, seed=1, params={})
        fertig.append((p, haut.convert("RGBA"), leer.convert("RGBA"), (0.0, 0.0), 0.0))
    for k, (name, bau, knochen) in WAFFEN.items():
        if k in was:
            m = bau()
            teil = ausgeben(m, name, [b for b in m.bones if b in knochen])
            fertig.append((m, *teil, (17.0 if k == "speer" else -17.0, 0.0), 90.0))
    if "kugel" in was:
        from .schoepfer_dinge import lagen
        from .voxelnetz import schau as schau_gitter, schreiben
        knochen, flaechen = kugel()
        print("kugel", schreiben("weltkugel", knochen, flaechen))
        if bild:
            schau_gitter(flaechen, bild.replace(".jpg", "_kugel.jpg"), blicke=((30, 14), (200, 8)), breite=420, abstand=3.2, lagen=lagen(knochen))
    if bild:
        schau(bild, fertig)
    print("fertig nach", round(time.time() - t0), "s")


if __name__ == "__main__":
    main(sys.argv[1:])
