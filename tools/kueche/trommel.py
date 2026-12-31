"""
trommel.py – die Kriegstrommel (Block, seit 2.0, Teil 10): eine Heerpauke auf drei Füßen, rot bemalt, mit Seilen gespannt, zwei Schlägel auf dem Fell.
Schreibt models/block/war_drum.json und textures/block/war_drum.png.

    trommel.py [--schau AUS.png]
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from bloecke import ASSETS, gewendet  # noqa: E402
from form import drehkoerper, kapsel, kugel, ring, strang, vereint, walze  # noqa: E402
from geschirr import GOLD, HOLZ_DUNKEL  # noqa: E402
from szene import Szene, stoff  # noqa: E402

FELL = stoff("#e3cfa2", dunkel=0.34, hell=0.98, glanz=0.15, korn=0.5, zelle=1.3, kuehl=25)
FELL_ALT = stoff("#c4a472", dunkel=0.3, hell=0.93, korn=0.6, zelle=1.0, kuehl=20)
ROT = stoff("#9c2a24", dunkel=0.13, hell=0.86, glanz=0.35, korn=0.35, zelle=1.2, kuehl=345)
SEIL = stoff("#d8bf8c", dunkel=0.28, hell=0.96, korn=0.6, zelle=0.5, kuehl=30)
REIFEN = stoff("#5b3720", dunkel=0.12, hell=0.74, korn=0.4, zelle=0.8, kuehl=12)
FILZ = stoff("#efe6d2", dunkel=0.42, hell=1.0, korn=0.5, zelle=0.6, kuehl=40)

M = (8.0, 0.0, 8.0)
UNTEN, OBEN = 2.6, 12.6


def bauch(y: float) -> float:
    """Halbmesser des Kessels in der Höhe y."""
    t = (y - UNTEN) / (OBEN - UNTEN)
    return 4.9 + 1.75 * np.sin(np.pi * (0.12 + 0.62 * t))


def trommel() -> Szene:
    sz = Szene()
    # drei Füße, nach außen gestellt
    for i in range(3):
        a = np.radians(90 + i * 120)
        c, s = np.cos(a), np.sin(a)
        sz(kapsel((8 + c * 4.2, 4.6, 8 + s * 4.2), (8 + c * 6.4, 0.55, 8 + s * 6.4), 0.95, 0.6), HOLZ_DUNKEL)
        sz(kugel((8 + c * 6.5, 0.6, 8 + s * 6.5), 0.82), GOLD.mit(hell=0.8))
    # der Kessel
    profil = [(0.0, UNTEN)] + [(bauch(y), y) for y in np.linspace(UNTEN, OBEN - 0.6, 9)] + [(0.0, OBEN - 0.6)]
    gold = lambda p, n: np.abs(p[..., 1] - 5.2 - 0.0 * p[..., 0]) < 0.32
    sz(drehkoerper((8.0, 0.0, 8.0), profil, 0.15), ROT.mit(flecken=((gold, GOLD.mit(hell=0.7)),)))
    # das Fell, in der Mitte abgegriffen, und sein Rand
    r = bauch(OBEN - 0.6)
    abgegriffen = lambda p, n: (n[..., 1] > 0.5) & (np.hypot(p[..., 0] - 8.0, p[..., 2] - 8.0) < 2.7)
    kranz = lambda p, n: (n[..., 1] > 0.5) & (np.abs(np.hypot(p[..., 0] - 8.0, p[..., 2] - 8.0) - (r - 1.0)) < 0.3)
    sz(walze((8.0, OBEN - 0.3, 8.0), r + 0.1, 0.5, 0.2), FELL.mit(flecken=((abgegriffen, FELL_ALT), (kranz, FELL_ALT.mit(hell=0.2)))))
    # zwei Reifen
    sz(ring((8.0, OBEN - 0.75, 8.0), r + 0.45, 0.62), REIFEN)
    ru = bauch(UNTEN + 1.0)
    sz(ring((8.0, UNTEN + 1.0, 8.0), ru + 0.25, 0.55), REIFEN)
    # die Leinen: im Zickzack zwischen den Reifen
    zacken = 9
    punkte = []
    for i in range(zacken * 2 + 1):
        a = 2 * np.pi * i / (zacken * 2)
        oben_ = i % 2 == 0
        y = OBEN - 1.1 if oben_ else UNTEN + 1.35
        rr = (bauch(y) + 0.32)
        punkte.append((8 + np.cos(a) * rr, y, 8 + np.sin(a) * rr))
    for a, b in zip(punkte, punkte[1:]):
        mitte = tuple((np.array(a) + np.array(b)) / 2)
        aus = np.array([mitte[0] - 8.0, 0.0, mitte[2] - 8.0])
        aus = aus / np.linalg.norm(aus)
        rm = bauch(mitte[1]) + 0.35
        sz(strang([a, (8 + aus[0] * rm, mitte[1], 8 + aus[2] * rm), b], 0.27), SEIL, wichtig=3)
    # die Schlägel liegen gekreuzt auf dem Fell
    h = OBEN + 0.55
    for (ax, az), (bx, bz), hub in (((3.4, 6.0), (11.4, 10.2), 0.0), ((3.9, 10.8), (11.6, 5.6), 0.55)):
        sz(kapsel((ax, h + hub * 0.5, az), (bx, h + hub, bz), 0.36), HOLZ_DUNKEL.mit(hell=0.7), wichtig=3)
        sz(kugel((bx, h + hub + 0.25, bz), 0.95), FILZ, wichtig=3)
    return sz


def main() -> None:
    m = gewendet(voxel.modell(trommel()))
    voxel.schreibe(m, ASSETS / "kingdomsatwar/models/block/war_drum.json", ASSETS / "kingdomsatwar/textures/block/war_drum.png", "kingdomsatwar:block/war_drum", "minecraft:block/block",
                   {"ambientocclusion": False})
    print(len(m.elemente), "Quader, Textur", m.textur.size)
    if "--schau" in sys.argv:
        import schau
        from PIL import Image
        g = Image.new("RGB", (3 * 404, 404))
        for i, (d, n) in enumerate(((208, 32), (150, 14), (250, 55))):
            g.paste(schau.zeige(m.elemente, m.textur, groesse=(400, 400), drehung=d, neigung=n, mass=16, mitte=(8, 6.5, 8)), (i * 404, 0))
        g.save(sys.argv[sys.argv.index("--schau") + 1])


if __name__ == "__main__":
    main()
