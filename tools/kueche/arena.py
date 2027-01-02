"""
arena.py – was zur Großen Arena gehört (Java 2.0, Wunder der Siedlung): der vergoldete Siegerkranz, der große Gong neben dem Tor. Vorn ist −z, 16 Punkte sind ein Block.

    arena.py [--schau AUS.png] [--nur NAME,NAME]
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from bloecke import ASSETS  # noqa: E402
from form import ei, gedreht, kapsel, kasten, kugel, ring, strang, walze  # noqa: E402
from gruppen import Gruppe, zusammen  # noqa: E402
from szene import Szene, stoff  # noqa: E402

GOLD = stoff("#e6b244", dunkel=0.24, hell=1.0, glanz=0.9, korn=0.08, zelle=1.4, kuehl=15)
GOLD_H = stoff("#f5d376", dunkel=0.34, hell=1.0, glanz=1.0, korn=0.06, zelle=1.4, kuehl=25)
GOLD_T = stoff("#b07c2c", dunkel=0.18, hell=0.88, glanz=0.6, korn=0.12, zelle=1.3, kuehl=10)
BRONZE = stoff("#b0793c", dunkel=0.2, hell=0.98, glanz=0.8, korn=0.14, zelle=1.3, kuehl=20)
BRONZE_T = stoff("#7c4f27", dunkel=0.16, hell=0.86, glanz=0.6, korn=0.2, zelle=1.2, kuehl=15)
EISEN = stoff("#565c66", dunkel=0.14, hell=0.9, glanz=0.5, korn=0.3, zelle=0.9, kuehl=265)
HOLZ = stoff("#6a4526", dunkel=0.14, hell=0.86, korn=0.4, zelle=1.2, kuehl=18)
HOLZ_H = stoff("#8f6740", dunkel=0.18, hell=0.94, korn=0.4, zelle=1.2, kuehl=22)
ROT = stoff("#a3202c", dunkel=0.14, hell=0.92, korn=0.16, zelle=1.2, kuehl=335)
BEERE = stoff("#c62d3c", dunkel=0.2, hell=1.0, glanz=0.9, korn=0.0, zelle=1.0, kuehl=330)
LEDER = stoff("#7a4a2c", dunkel=0.14, hell=0.86, glanz=0.2, korn=0.3, zelle=1.1, kuehl=15)
SCHNUR = stoff("#c2a878", dunkel=0.24, hell=0.96, korn=0.5, zelle=0.7, kuehl=40)


def kranz() -> Szene:
    """Zwei vergoldete Lorbeerzweige, unten mit einem roten Band gebunden, oben offen."""
    sz = Szene()
    m = np.array((8.0, 8.4, 8.0))
    punkt = lambda a, r: m + np.array((math.sin(a) * r, -math.cos(a) * r, 0.0))  # noqa: E731
    for s in (-1, 1):
        sz(strang([tuple(punkt(s * a, 5.6)) for a in np.linspace(0.05, 2.62, 12)], 0.42, 0.26), GOLD_T, wichtig=1.4)
        for i in range(10):
            a = 0.34 + 2.30 * i / 9
            for innen in (0, 1):
                w = s * (a + 0.07 * innen)
                p = punkt(w, 5.6)
                richtung = w * s + (0.62 if innen else -0.62)                                    # die Blätter zeigen nach oben, abwechselnd nach innen und außen
                d = np.array((s * math.cos(richtung), math.sin(richtung), 0.0))
                d[2] = -0.35 if innen else 0.25
                d /= np.linalg.norm(d)
                lang = 1.75 - 0.05 * i
                c = p + d * lang * 0.9
                winkel = math.degrees(math.atan2(d[0], d[1]))
                sz(gedreht(ei(tuple(c), (0.78, lang, 0.42)), tuple(c), z=-winkel), GOLD_H if (i + innen) % 3 == 0 else GOLD, wichtig=1.1)
        for a in (0.8, 1.45, 2.1):
            p = punkt(s * a, 5.1)
            sz(kugel((p[0], p[1], 7.1), 0.55), BEERE, wichtig=2.2)
    sz(walze((8, 2.9, 8), 1.15, 0.9, 0.3), ROT, wichtig=2)
    for s in (-1, 1):
        sz(strang([(8, 2.6, 7.6), (8 + s * 1.6, 1.5, 7.3), (8 + s * 2.3, 0.4, 7.5)], 0.62, 0.5), ROT, wichtig=1.6)
    return sz


def kranz_kopf() -> Szene:
    """Derselbe Kranz auf dem Kopf: hinten gebunden, vorn offen, die Blätter zeigen nach vorn. Die Mitte des Kopfes ist 8/8, das Gesicht bei −z."""
    sz = Szene()

    def ort(s, a, mehr=0.0):                                                                     # (schmiegt sich an den Würfelkopf wie der Blumenkranz in rummel.py)
        c, q = math.cos(a), math.sin(a)
        k = (7.0 + mehr) / (abs(c) ** 4.5 + abs(q) ** 4.5) ** (1 / 4.5)
        return np.array((8 + s * q * k, 10.4 + 1.5 * (a / 2.7) ** 1.4, 8 + c * k))
    for s in (-1, 1):
        bahn = [tuple(ort(s, a)) for a in np.linspace(0.0, 2.80, 16)]
        sz(strang(bahn, 0.55, 0.34), GOLD_T, wichtig=1.4)
        for i in range(13):
            a = 0.26 + 2.44 * i / 12
            for reihe in (0, 1, 2):
                w = a + 0.05 * reihe
                p = ort(s, w)
                vor = np.array((s * math.cos(w), 0.0, -math.sin(w)))
                aus = np.array((s * math.sin(w), 0.0, math.cos(w)))
                d = vor * 1.0 + np.array((0, (0.95, -0.55, 0.25)[reihe], 0)) + aus * (0.15, 0.2, 0.55)[reihe]
                d /= np.linalg.norm(d)
                sz(kapsel(tuple(p + d * 0.4), tuple(p + d * 2.9), 0.85, 0.3), GOLD_H if (i + reihe) % 3 == 0 else GOLD, wichtig=1.1)
        for a in (0.8, 1.55, 2.25):
            sz(kugel(tuple(ort(s, a, 0.9) + np.array((0, 0.5, 0))), 0.7), BEERE, wichtig=2.2)
    sz(kasten((8, 10.3, 15.2), (1.3, 1.2, 0.7), 0.4), ROT, wichtig=2)
    for s in (-1, 1):
        sz(strang([(8 + s * 0.4, 9.8, 15.5), (8 + s * 1.5, 6.6, 16.1), (8 + s * 2.1, 2.6, 16.3)], 0.75, 0.6), ROT, wichtig=1.5)
    return sz


def gong():
    """Ein Bronzegong in einem schweren Holzrahmen mit Löwenfüßen; daneben hängt der Schlägel."""
    fest = Szene()
    for s in (-1, 1):
        x = 8 + s * 15
        fest(kasten((x, 14.0, 8), (1.7, 14.6, 1.7), 0.35), HOLZ)
        fest(kasten((x, 0.9, 8), (2.5, 1.0, 6.4), 0.5), HOLZ_H)
        for z in (2.2, 13.8):
            fest(kugel((x, 1.5, z), 1.7), GOLD_T, wichtig=1.2)
        fest(walze((x, 5.0, 8), 2.15, 0.7, 0.2), EISEN, wichtig=1.2)
        fest(kugel((x, 29.4, 8), 1.7), GOLD, wichtig=1.3)
        fest(strang([(x - s * 1.6, 20.5, 8), (x - s * 4.0, 24.2, 8), (x - s * 6.5, 26.0, 8)], 0.8), HOLZ_H)
    fest(kasten((8, 26.8, 8), (18.0, 1.5, 1.9), 0.4), HOLZ)
    fest(strang([(-10.5, 27.4, 8), (-12.6, 28.6, 8), (-12.9, 30.4, 8)], 1.3, 0.7), GOLD_T)
    fest(strang([(26.5, 27.4, 8), (28.6, 28.6, 8), (28.9, 30.4, 8)], 1.3, 0.7), GOLD_T)
    scheibe = Szene()
    for s in (-1, 1):
        scheibe(strang([(8 + s * 6.4, 25.8, 8), (8 + s * 6.2, 22.4, 8)], 0.45), SCHNUR, wichtig=1.5)

    def teller(p):
        x, y, z = p[..., 0] - 8, p[..., 1] - 13.4, p[..., 2] - 8
        r = np.sqrt(x * x + y * y)
        tief = np.where(r < 3.2, -1.1 + 0.11 * r * r, 0.05 * np.maximum(r - 3.2, 0)) + np.where(r > 9.2, (r - 9.2) * 1.2, 0)
        return np.maximum(np.abs(z - tief) - 0.62, r - 10.6) * 0.62
    scheibe(teller, BRONZE.mit(flecken=((lambda p, n: (np.abs(np.hypot(p[..., 0] - 8, p[..., 1] - 13.4) % 2.6 - 1.3) < 0.28), BRONZE_T),)))
    scheibe(kugel((8, 13.4, 6.7), 1.3), GOLD, wichtig=1.4)
    schlaegel = Szene()
    schlaegel(kapsel((22.6, 20.0, 5.2), (22.6, 10.5, 5.2), 0.5), HOLZ_H, wichtig=1.5)
    schlaegel(ei((22.6, 8.6, 5.2), (1.9, 2.3, 1.9)), ROT, wichtig=1.3)
    schlaegel(walze((22.6, 10.6, 5.2), 0.9, 0.4, 0.1), GOLD, wichtig=1.6)
    return [Gruppe(fest), Gruppe(scheibe), Gruppe(schlaegel)]


def fluegel(breit: float, hoch: float, stab: float) -> Szene:
    """Ein Flügel eines Gittertors: geschmiedete Stäbe mit Bändern, die unten gedreht sind, dazu ein Ring zum Ziehen. Die Angel steht bei x = 8 unten ist y = 0."""
    sz = Szene()
    u, o = 0.0, hoch
    r = 8.0 + breit
    for x in (8.0 + stab, r - stab):                                                             # der Rahmen
        sz(kasten((x, (u + o) / 2, 8), (stab, hoch / 2, stab), 0.3), EISEN, wichtig=1.1)
    for y in (u + 1.2, u + hoch * 0.36, u + hoch * 0.68, o - 1.2):
        sz(kasten((8 + breit / 2, y, 8), (breit / 2, stab * 1.05, stab * 0.9), 0.3), EISEN, wichtig=1.2)
    n = max(3, round(breit / 4.1))
    for i in range(1, n):
        x = 8 + breit * i / n
        sz(kasten((x, (u + o) / 2, 8), (stab * 0.72, hoch / 2 - 0.6, stab * 0.72), 0.2), EISEN)
        for k in range(6):                                                                        # gedreht wie ein Zopf
            y = u + hoch * (0.42 + 0.040 * k)
            sz(gedreht(kasten((x, y, 8), (stab * 1.15, 0.5, stab * 1.15), 0.2), (x, y, 8), y=45 * (k % 2)), EISEN)
    for y in (u + hoch * 0.36, u + hoch * 0.68):
        for i in range(n + 1):
            x = min(max(8 + breit * i / n, 8 + stab), r - stab)
            for s in (-1, 1):
                sz(kugel((x, y, 8 + s * stab * 1.1), stab * 0.72), BRONZE, wichtig=1.5)
    for y in (u + hoch * 0.18, u + hoch * 0.84):                                                  # die Angeln
        sz(walze((8.5, y, 8), stab * 1.5, 1.3, 0.3), BRONZE_T, wichtig=1.3)
    for s in (-1, 1):                                                                             # ein Ring zum Ziehen
        m = (r - stab - 2.0, u + hoch * 0.30, 8 + s * stab * 1.7)
        sz(gedreht(ring(m, 1.4, 0.34), m, x=90), GOLD_T, wichtig=1.6)
    return sz


#: die Flügel werden im Spiel größer gezeichnet (ArenaPropEntity: 1,5 und 2,1), weil ein Modell nur zwei Blöcke über seinen Boden ragen darf
TEILE = {"arena_gong": gong, "arena_fluegel": lambda: [Gruppe(fluegel(16.0, 32.0, 0.75))], "arena_torfluegel": lambda: [Gruppe(fluegel(19.0, 32.0, 0.62))]}
DINGE = {"arena_laurel": (kranz, dict(neigung=4, drehung=188))}
KOPF = {"arena_laurel_kopf": kranz_kopf}
HAND = {"thirdperson_righthand": ((0, 180, 0), (0, 3.0, 1.0), 0.55), "thirdperson_lefthand": ((0, 180, 0), (0, 3.0, 1.0), 0.55), "firstperson_righthand": ((0, 195, 0), (1.0, 3.2, 0.5), 0.6),
        "firstperson_lefthand": ((0, 165, 0), (1.0, 3.2, 0.5), 0.6), "ground": ((0, 0, 0), (0, 1, 0), 0.55), "fixed": ((0, 180, 0), (0, 0, 0), 1.0)}


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else [*TEILE, *DINGE, *KOPF]
    a = ASSETS / "kingdomsatwar"
    bilder = []
    for n in nur:
        m = zusammen(TEILE[n]()) if n in TEILE else voxel.modell(KOPF[n]() if n in KOPF else DINGE[n][0]())
        print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
        if "--schau" in sys.argv:
            import schau
            gross = n in TEILE
            bilder.append(schau.zeige(m.elemente, m.textur, groesse=(640, 560), drehung=205, neigung=14, mass=12 if gross else 26))
            continue
        extra = {"ambientocclusion": False}
        if n in DINGE:
            import bild
            bild.zeichne(DINGE[n][0](), **DINGE[n][1]).save(a / f"textures/item/{n}.png")
            extra = {"display": {k: {"rotation": list(r), "translation": list(t), "scale": [s, s, s]} for k, (r, t, s) in HAND.items()}, "gui_light": "front"}
        if n in KOPF:
            extra["display"] = {"head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]}}      # (das Band gehört in den Nacken)
        voxel.schreibe(m, a / f"models/item/fair/{n}.json", a / f"textures/item/fair/{n}.png", f"kingdomsatwar:item/fair/{n}", "minecraft:block/block", extra)
        if n in TEILE:
            (a / f"items/fair/{n}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"kingdomsatwar:item/fair/{n}"}}) + "\n", encoding="utf8")
    if bilder:
        from PIL import Image
        b = Image.new("RGB", (sum(x.width + 4 for x in bilder), max(x.height for x in bilder)))
        x = 0
        for i in bilder:
            b.paste(i, (x, 0))
            x += i.width + 4
        b.save(sys.argv[sys.argv.index("--schau") + 1])


if __name__ == "__main__":
    main()
