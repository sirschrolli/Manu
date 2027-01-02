"""
festsaal.py – der Schmuck des Thronsaals beim Hofball (seit 2.0, Vorschau 31): der hohe Kerzenleuchter mit sechs Kerzen, eine Flamme dazu und die Rosengirlande, die von Leuchter zu Leuchter
hängt (zwei Hälften). Vorn ist −z, 16 Punkte sind ein Block. Schreibt models/item/fair/*.json, textures/item/fair/*.png und items/fair/*.json.

    festsaal.py [--schau AUS.png] [--nur NAME,NAME]
"""
from __future__ import annotations

import json
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from bloecke import ASSETS  # noqa: E402
from form import drehkoerper, ei, gedreht, kapsel, kugel, ring, strang, walze, weich  # noqa: E402
from gruppen import Gruppe, zusammen  # noqa: E402
from szene import Szene, stoff  # noqa: E402

GOLD = stoff("#dfa63a", dunkel=0.22, hell=1.0, glanz=0.9, korn=0.1, zelle=1.4, kuehl=15)
GOLD_T = stoff("#a8742a", dunkel=0.18, hell=0.86, glanz=0.6, korn=0.15, zelle=1.3, kuehl=10)
WACHS = stoff("#f4e9cd", dunkel=0.55, hell=1.0, korn=0.1, zelle=1.3, kuehl=40)
DOCHT = stoff("#3b2c22", dunkel=0.1, hell=0.5, korn=0.1, zelle=1.0)
BAND = stoff("#b3202e", dunkel=0.2, hell=0.95, korn=0.12, zelle=1.4, kuehl=340)
BLATT = stoff("#4a8638", dunkel=0.2, hell=0.95, korn=0.3, zelle=0.9, kuehl=150)
RANKE = stoff("#5f5a2a", dunkel=0.18, hell=0.8, korn=0.4, zelle=0.8, kuehl=70)
ROSEN = (stoff("#c8202f", dunkel=0.2, hell=0.95, korn=0.12, zelle=1.1, kuehl=340), stoff("#f3e9da", dunkel=0.5, hell=1.0, korn=0.1, zelle=1.1, kuehl=300), stoff("#e58fa6", dunkel=0.32, hell=1.0, korn=0.1, zelle=1.1, kuehl=330))

#: wo die Kerzen enden (Punkte über dem Boden, von der Mitte aus): fünf außen, eine in der Mitte; so stehen sie auch in FairPropRenderer
ARM = 6.3
AUSSEN = 24.6
INNEN = 28.6


def rose(sz, m, aus, g, farbe):
    """Eine Rose: außen fünf Blätter, innen zwei Ringe, einer tiefer als der andere."""
    aus = np.array(aus, float)
    aus = aus / np.linalg.norm(aus)
    quer = np.cross(aus, (0.0, 1.0, 0.0) if abs(aus[1]) < 0.9 else (1.0, 0.0, 0.0))
    quer = quer / np.linalg.norm(quer)
    hoch = np.cross(quer, aus)
    m = np.array(m, float)
    for k in range(5):
        a = 2 * math.pi * k / 5
        sz(kugel(tuple(m + (quer * math.cos(a) + hoch * math.sin(a)) * g * 0.62), g * 0.55), farbe.mit(hell=-0.25 + 0.25 * (k % 2)), wichtig=1.4)
    sz(kugel(tuple(m + aus * g * 0.42), g * 0.62), farbe.mit(hell=0.35), wichtig=1.6)
    sz(kugel(tuple(m + aus * g * 0.95), g * 0.34), farbe.mit(hell=-0.9), wichtig=2.2)


def laub(sz, rng, m, n, weit, g=1.0):
    """Ein Büschel Blätter um einen Punkt."""
    for _ in range(n):
        p = tuple(np.array(m) + [rng.uniform(-weit, weit) for _ in range(3)])
        sz(gedreht(ei(p, (1.75 * g, 0.42, 0.95 * g)), p, x=rng.uniform(-60, 60), y=rng.uniform(0, 180), z=rng.uniform(-50, 50)), BLATT.mit(hell=rng.uniform(-0.8, 0.8)))


def leuchter():
    sz = Szene()
    rng = random.Random(5)
    # drei geschwungene Füße mit Tatzen
    for k in range(3):
        w = 2 * math.pi * k / 3 + math.pi / 2
        c, s = math.cos(w), math.sin(w)
        sz(strang([(8 + c * r, y, 8 + s * r) for r, y in ((0.4, 5.6), (2.0, 5.2), (3.6, 3.6), (4.5, 1.6), (5.6, 0.9))], 0.95, 0.8), GOLD)
        sz(ei((8 + c * 5.8, 0.85, 8 + s * 5.8), (1.35, 0.85, 1.35)), GOLD, wichtig=1)
    # der Schaft mit seinen Knäufen
    sz(drehkoerper((8, 0, 8), [(0, 3.6), (1.3, 4.0), (2.0, 5.2), (1.5, 6.4), (0.85, 7.2), (0.8, 10.6), (1.5, 11.4), (2.05, 12.6), (1.5, 13.8), (0.85, 14.6), (0.85, 18.6), (1.6, 19.4), (1.8, 20.6), (0.9, 21.6), (0.9, 22.2), (0, 22.2)], 0.1), GOLD)
    for y, r in ((5.2, 1.95), (12.6, 2.0), (20.2, 1.75)):
        sz(ring((8, y, 8), r, 0.42), GOLD_T, wichtig=1.2)
    # fünf Arme, außen die Schalen mit den Kerzen
    for k in range(5):
        w = 2 * math.pi * k / 5 - math.pi / 2
        c, s = math.cos(w), math.sin(w)
        sz(strang([(8 + c * r, y, 8 + s * r) for r, y in ((1.0, 18.6), (2.6, 16.6), (4.4, 16.2), (5.8, 17.2), (ARM, 19.2))], 0.68), GOLD)
        sz(kugel((8 + c * 2.7, 17.4, 8 + s * 2.7), 0.85), GOLD_T, wichtig=1)
        kerze(sz, 8 + c * ARM, 19.0, 8 + s * ARM, AUSSEN, rng)
    kerze(sz, 8, 22.0, 8, INNEN, rng)
    # Rosen und ein rotes Band um den Schaft
    laub(sz, rng, (8, 9.0, 8), 13, 1.9, 0.95)
    for k, f in enumerate((0, 1, 0, 2)):
        w = 2 * math.pi * k / 4 - math.pi / 2
        aus = (math.cos(w), 0.25, math.sin(w))
        rose(sz, (8 + aus[0] * 1.9, 9.3 + (0.9 if k % 2 else -0.5), 8 + aus[2] * 1.9), aus, 1.5, ROSEN[f])
    for s in (-1, 1):
        sz(strang([(8 + s * 0.6, 7.2, 5.6), (8 + s * 1.5, 5.6, 4.8), (8 + s * 1.3, 3.8, 4.9), (8 + s * 2.1, 2.2, 4.4)], 0.55), BAND, wichtig=1.2)
    return [Gruppe(sz)]


def kerze(sz, x, unten, z, oben, rng):
    sz(drehkoerper((x, unten, z), [(0, 0), (1.0, 0), (2.0, 0.7), (2.15, 1.15), (1.7, 1.2), (1.0, 0.8), (0, 0.8)], 0.05), GOLD)
    sz(walze((x, (unten + 0.8 + oben) / 2, z), 0.95, (oben - unten - 0.8) / 2, 0.15), WACHS)
    for _ in range(2):                                                                      # was heruntergelaufen ist
        w = rng.uniform(0, 2 * math.pi)
        tief = rng.uniform(1.4, 2.8)
        sz(kapsel((x + math.cos(w) * 0.95, oben - 0.4, z + math.sin(w) * 0.95), (x + math.cos(w) * 1.05, oben - tief, z + math.sin(w) * 1.05), 0.42), WACHS.mit(hell=0.5), wichtig=1)


def flamme():
    """Eine Kerzenflamme; unten ist sie bei y = 0 (gezeichnet wird sie so hell wie ein Licht)."""
    sz = Szene()
    aussen = stoff("#ff9b2b", dunkel=0.7, hell=1.0, eigen=1.0, korn=0.0, zelle=1.0)
    innen = stoff("#ffe58a", dunkel=0.85, hell=1.0, eigen=1.0, korn=0.0, zelle=1.0)
    sz(kapsel((8, -0.4, 8), (8, 0.7, 8), 0.28), DOCHT)
    sz(drehkoerper((8, 0.3, 8), [(0, 0), (0.75, 0.35), (1.15, 1.3), (0.9, 2.5), (0.42, 3.7), (0, 4.6)], 0.0),
       aussen.mit(flecken=((lambda p, n: (p[..., 1] < 2.3) & (p[..., 1] > 0.7), innen),)))
    return [Gruppe(sz)]


#: die Girlande: in der Mitte (x = −12) hängt sie tief, am Ende (x = 28) ist sie um so viel höher; 80 Punkte von Ende zu Ende
MITTE, ENDE, TIEF, HOCH = -12.0, 28.0, 2.4, 15.0


def durchhang(x):
    return TIEF + (HOCH - TIEF) * ((x - MITTE) / (ENDE - MITTE)) ** 2


def girlande(links=False):
    """Eine Hälfte; die linke ist gespiegelt (die Naht liegt dann bei x = 28), damit auch ihre Rosen nach vorn schauen."""
    sz = Szene()
    rng = random.Random(23)
    s = -1.0 if links else 1.0

    def quer(x):
        return 16.0 - x if links else x
    sz(strang([(quer(x), durchhang(x), 8) for x in np.linspace(MITTE - 0.5, ENDE - 0.6, 15)], 0.95), RANKE)
    n = 21
    for i in range(n):
        x = MITTE + (ENDE - MITTE) * (i + 0.5) / n
        w = i * 2.4
        p = (quer(x), durchhang(x) + math.sin(w) * 1.4, 8.0 - abs(math.cos(w)) * 1.1)
        sz(gedreht(ei(p, (2.5, 0.6, 1.3)), p, x=rng.uniform(-50, 50), y=s * rng.uniform(-40, 40), z=s * rng.uniform(-35, 35)), BLATT.mit(hell=rng.uniform(-0.8, 0.8)))
    for i, f in enumerate((0, 1, 0, 2, 0)):
        x = MITTE + 1.0 + i * 8.6
        rose(sz, (quer(x), durchhang(x) + (0.5 if i % 2 else -0.3), 6.7), (0.0, 0.15, -1.0), 2.3 if i % 2 == 0 else 1.9, ROSEN[f])
    return [Gruppe(sz)]


TEILE = {"candles": leuchter, "flame": flamme, "roses": girlande, "roses_left": lambda: girlande(True)}


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else None
    a = ASSETS / "kingdomsatwar"
    bilder = []
    for n in nur or list(TEILE):
        m = zusammen(TEILE[n]())
        flaechen = sum(len(e["faces"]) for e in m.elemente) if isinstance(m.elemente[0], dict) else 0
        print(n, len(m.elemente), "Quader", flaechen, "Flächen", m.textur.size, flush=True)
        if "--schau" in sys.argv:
            import schau
            bilder.append(schau.zeige(m.elemente, m.textur, groesse=(620, 620), drehung=205, neigung=14, mass=19 if n == "candles" else 60 if n == "flame" else 12.5, mitte=(8, 15, 8) if n == "candles" else (8, 2, 8) if n == "flame" else (10, 9, 8),
                                     grund=(70, 66, 74)))
            continue
        voxel.schreibe(m, a / f"models/item/fair/{n}.json", a / f"textures/item/fair/{n}.png", f"kingdomsatwar:item/fair/{n}", "minecraft:block/block", {"ambientocclusion": False})
        z = a / f"items/fair/{n}.json"
        z.write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"kingdomsatwar:item/fair/{n}"}}) + "\n", encoding="utf8")
    if bilder:
        from PIL import Image
        b = Image.new("RGB", (sum(x.width + 4 for x in bilder), max(x.height for x in bilder)))
        x = 0
        for i in bilder:
            b.paste(i, (x, 0)); x += i.width + 4
        b.save(sys.argv[sys.argv.index("--schau") + 1])


if __name__ == "__main__":
    main()
