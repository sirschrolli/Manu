"""
gaben.py – die Prunktruhe, in der Geschenke von Reich zu Reich getragen werden (seit 2.0, Vorschau 32): der Kasten mit seinen Beschlägen und dem, was darin liegt, der Deckel (er geht auf)
und die beiden Stangen der Träger. Vorn ist −z, 16 Punkte sind ein Block. Schreibt models/item/fair/*.json, textures/item/fair/*.png und items/fair/*.json.

    gaben.py [--schau AUS.png] [--nur NAME,NAME]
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
from form import drehkoerper, ei, gedreht, halbraum, kapsel, kasten, kugel, ohne, ring, schnitt, strang, walze  # noqa: E402
from gruppen import Gruppe, zusammen  # noqa: E402
from szene import Szene, stoff  # noqa: E402

GOLD = stoff("#e0aa3c", dunkel=0.24, hell=1.0, glanz=0.9, korn=0.1, zelle=1.4, kuehl=15)
GOLD_T = stoff("#a8742a", dunkel=0.18, hell=0.86, glanz=0.6, korn=0.15, zelle=1.3, kuehl=10)
LACK = stoff("#7c1f26", dunkel=0.16, hell=0.9, glanz=0.35, korn=0.22, zelle=1.4, kuehl=335)
HOLZ = stoff("#5a3a22", dunkel=0.14, hell=0.8, korn=0.35, zelle=1.3, kuehl=15)
SAMT = stoff("#8f1a33", dunkel=0.14, hell=0.8, korn=0.15, zelle=1.2, kuehl=330)
BLAU = stoff("#2f57a8", dunkel=0.16, hell=0.92, korn=0.16, zelle=1.3, kuehl=270)
SEIDE = stoff("#e9dfc9", dunkel=0.46, hell=1.0, korn=0.12, zelle=1.3, kuehl=280)
RUBIN = stoff("#d01f3a", dunkel=0.2, hell=1.0, glanz=1.0, korn=0.0, zelle=1.0, kuehl=330)
SAPHIR = stoff("#2f74e0", dunkel=0.2, hell=1.0, glanz=1.0, korn=0.0, zelle=1.0, kuehl=270)
SMARAGD = stoff("#25a75c", dunkel=0.2, hell=1.0, glanz=1.0, korn=0.0, zelle=1.0, kuehl=170)
PERLE = stoff("#f2ece2", dunkel=0.6, hell=1.0, glanz=0.8, korn=0.0, zelle=1.0, kuehl=260)

#: halbe Breite und Tiefe des Kastens, seine Höhe, und wo der Deckel hinten angeschlagen ist
B, T, H = 11.0, 7.0, 11.0
ANGEL = (8.0, H, 8.0 + T)
#: so hoch über dem Boden der Truhe laufen die Stangen
STANGE = 8.0


def beschlag(sz, y0, y1, z, s):
    """Goldene Bänder auf der Vorder- und Rückseite."""
    for x in (-B + 1.0, -3.6, 3.6, B - 1.0):
        sz(kasten((8 + x, (y0 + y1) / 2, z), (0.8, (y1 - y0) / 2, 0.45), 0.1), GOLD, wichtig=1)
        for y in np.arange(y0 + 1.2, y1 - 0.4, 2.6):
            sz(kugel((8 + x, y, z + s * 0.35), 0.5), GOLD_T, wichtig=1.5)


def truhe():
    sz = Szene()
    rng = random.Random(3)
    wand = ohne(kasten((8, H / 2 + 0.6, 8), (B, H / 2 - 0.6, T), 0.4), kasten((8, H, 8), (B - 1.2, H - 3.2, T - 1.2)))
    sz(wand, LACK.mit(flecken=((lambda p, n: np.abs(((p[..., 1] - 0.6) % 3.6) - 1.8) > 1.55, HOLZ), (lambda p, n: (np.abs(p[..., 0] - 8) < B - 1.1) & (np.abs(p[..., 2] - 8) < T - 1.1), SAMT))))
    for s in (-1, 1):
        beschlag(sz, 0.8, H - 0.6, 8 + s * (T + 0.15), s)
        sz(kasten((8, 1.0, 8 + s * (T + 0.1)), (B + 0.3, 0.9, 0.6), 0.2), GOLD)
        sz(kasten((8, H - 0.7, 8 + s * (T + 0.1)), (B + 0.3, 0.75, 0.6), 0.2), GOLD)
        sz(kasten((8 + s * (B + 0.1), 1.0, 8), (0.6, 0.9, T + 0.3), 0.2), GOLD)
        sz(kasten((8 + s * (B + 0.1), H - 0.7, 8), (0.6, 0.75, T + 0.3), 0.2), GOLD)
        # die Ringe an den Längsseiten, durch die die Stangen gehen
        for x in (-7.0, 7.0):
            r = (8 + x, STANGE, 8 + s * (T + 1.4))
            sz(gedreht(ring(r, 1.35, 0.55), r, z=90), GOLD_T, wichtig=1.2)
        # Tatzenfüße
        for z in (-1, 1):
            sz(ei((8 + s * (B - 0.6), 0.6, 8 + z * (T - 0.4)), (1.5, 1.0, 1.5)), GOLD, wichtig=1)
    # ein Edelstein in der Mitte jeder Seite, das Schloss vorn
    sz(drehkoerper((8, 5.4, 8 - T - 0.2), [(0, -2.1), (2.3, -2.1), (2.3, 2.1), (0, 2.1)], 0.1), GOLD)
    sz(kasten((8, 5.0, 8 - T - 1.6), (0.45, 1.0, 0.9)), HOLZ, wichtig=2)
    for s in (-1, 1):
        sz(kugel((8 + s * 7.0, 4.4, 8 - T - 0.2), 1.05), RUBIN if s < 0 else SAPHIR, wichtig=2)
        sz(gedreht(ring((8 + s * 7.0, 4.4, 8 - T - 0.1), 1.25, 0.45), (8 + s * 7.0, 4.4, 8 - T - 0.1), x=90), GOLD, wichtig=1)
    # was darin liegt: ein Berg Münzen, ein Kelch, eine Perlenkette, zwei Ballen Tuch, Edelsteine
    haufen = ei((7.0, 6.6, 8.2), (8.6, 4.6, 5.2))
    sz(schnitt(haufen, kasten((8, 9, 8), (B - 1.3, 4.5, T - 1.3))), GOLD.mit(flecken=((lambda p, n: (np.sin(p[..., 0] * 2.9 + p[..., 1] * 1.7) * np.sin(p[..., 2] * 2.6 + p[..., 1] * 2.3)) > 0.35, GOLD_T),)))
    for _ in range(26):
        w, r = rng.uniform(0, 2 * math.pi), rng.uniform(0, 1) ** 0.5
        x, z = 7.0 + math.cos(w) * r * 7.0, 8.2 + math.sin(w) * r * 4.0
        y = 6.6 + 4.6 * math.sqrt(max(0.0, 1 - ((x - 7) / 8.6) ** 2 - ((z - 8.2) / 5.2) ** 2))
        sz(gedreht(walze((x, y + 0.1, z), 1.1, 0.3, 0.1), (x, y, z), x=rng.uniform(-35, 35), z=rng.uniform(-35, 35)), GOLD.mit(hell=rng.uniform(-0.3, 0.6)), wichtig=1)
    for s, t in ((0, BLAU), (1, SEIDE)):
        sz(kapsel((15.4 + s * 1.3, 9.4 + s * 1.9, 4.0), (15.4 + s * 1.3, 9.4 + s * 1.9, 12.2), 1.7), t, wichtig=1)
    k = (3.2, 10.6, 6.4)
    sz(gedreht(drehkoerper(k, [(0, 0), (1.6, 0), (1.3, 0.5), (0.45, 1.0), (0.45, 2.4), (1.0, 2.9), (1.9, 3.6), (2.0, 5.4), (1.6, 5.4), (1.4, 3.9), (0, 3.6)], 0.05), k, z=14, x=-8), GOLD, wichtig=1.2)
    perlen = [(5.6 + 3.2 * math.cos(a), 11.3 - 0.5 * math.sin(a * 2), 5.4 + 1.9 * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 15)]
    for p in perlen[:-1]:
        sz(kugel(p, 0.62), PERLE, wichtig=2)
    for (x, y, z), t in (((9.6, 11.6, 6.6), RUBIN), ((11.4, 10.6, 9.6), SMARAGD), ((6.8, 11.5, 10.4), SAPHIR)):
        sz(gedreht(kasten((x, y, z), (0.85, 0.85, 0.85), 0.2), (x, y, z), x=35, z=40), t, wichtig=2)
    return [Gruppe(sz)]


def deckel():
    """Der gewölbte Deckel, geschlossen; seine Angel liegt im Modell bei (8, 0, 15)."""
    sz = Szene()
    m = (8.0, 0.0, 8.0)
    rund = schnitt(gedreht(walze(m, T, B, 0.3), m, z=90), halbraum((8, 0, 8), (0, -1, 0)))
    innen = gedreht(walze((8, -0.6, 8), T - 1.3, B - 1.2), (8, -0.6, 8), z=90)
    flach = lambda f: (lambda p: f(np.stack((p[..., 0], p[..., 1] * 1.35, p[..., 2]), -1)))  # noqa: E731 – etwas flacher als ein halber Kreis
    sz(ohne(flach(rund), flach(innen)), LACK.mit(flecken=((lambda p, n: np.abs(((np.arctan2(p[..., 1] * 1.35, p[..., 2] - 8) + math.pi) % 0.52) - 0.26) > 0.215, HOLZ),
                                                        (lambda p, n: (np.hypot(p[..., 1] * 1.35 + 0.6, p[..., 2] - 8) < T - 1.1) & (np.abs(p[..., 0] - 8) < B - 1.0), SAMT))))
    for x in (-B + 1.0, -3.6, 3.6, B - 1.0):
        sz(strang([(8 + x, math.sin(a) * (T + 0.2) / 1.35, 8 + math.cos(a) * (T + 0.2)) for a in np.linspace(0.06, math.pi - 0.06, 11)], 0.72), GOLD, wichtig=1)
        for a in (0.55, 1.15, 2.0, 2.6):
            sz(kugel((8 + x, math.sin(a) * (T + 0.75) / 1.35, 8 + math.cos(a) * (T + 0.75)), 0.5), GOLD_T, wichtig=1.5)
    for s in (-1, 1):
        sz(kasten((8, 0.5, 8 + s * (T + 0.1)), (B + 0.3, 0.7, 0.6), 0.2), GOLD)
        sz(kasten((8 + s * (B + 0.1), 0.5, 8), (0.6, 0.7, T + 0.3), 0.2), GOLD)
    sz(kasten((8, -0.2, 8 - T - 0.6), (1.2, 1.9, 0.5), 0.2), GOLD, wichtig=1.5)
    sz(kugel((8, 5.9, 8), 1.0), SMARAGD, wichtig=2)
    sz(ring((8, 5.3, 8), 1.3, 0.5), GOLD, wichtig=1)
    return [Gruppe(sz)]


def stange():
    """Eine Tragstange (die Hälfte von der Mitte nach außen; die Mitte liegt bei x = −8, das Ende bei x = 26)."""
    sz = Szene()
    sz(kapsel((-8, 8, 8), (24.6, 8, 8), 0.85), HOLZ)
    sz(walze((8, 8, 8), 0.1, 0.1), HOLZ)
    sz(kugel((25.4, 8, 8), 1.3), GOLD, wichtig=1)
    sz(kapsel((17.6, 8, 8), (23.0, 8, 8), 1.05), SAMT, wichtig=1)
    return [Gruppe(sz)]


TEILE = {"gift_chest": truhe, "gift_lid": deckel, "gift_pole": stange}


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else None
    a = ASSETS / "kingdomsatwar"
    bilder = []
    for n in nur or list(TEILE):
        m = zusammen(TEILE[n]())
        print(n, len(m.elemente), "Quader", sum(len(e["faces"]) for e in m.elemente), "Flächen", m.textur.size, flush=True)
        if "--schau" in sys.argv:
            import schau
            bilder.append(schau.zeige(m.elemente, m.textur, groesse=(640, 560), drehung=212, neigung=30, mass=19, mitte=(8, 6 if n == "gift_chest" else 3 if n == "gift_lid" else 8, 8), grund=(112, 120, 132)))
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
