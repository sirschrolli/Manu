"""
gaerten.py – was man aus den Hängenden Gärten mitnimmt (Java 2.0, Wunder der Siedlung): den Blumenstrauß der Gärtnerin und die Blütenkrone für alle, die die zwanzig seltenen Blumen
zusammengetragen haben. Vorn ist −z, 16 Punkte sind ein Block.

    gaerten.py [--schau AUS.png]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import halten  # noqa: E402
import voxel  # noqa: E402
from bloecke import ASSETS  # noqa: E402
from form import ei, gedreht, kapsel, kasten, kugel, strang, walze  # noqa: E402
from szene import Szene, stoff  # noqa: E402

WEISS = stoff("#f8f4ea", dunkel=0.52, hell=1.0, kuehl=255)
ROSA = stoff("#ee8fb8", dunkel=0.30, hell=1.0, kuehl=340)
ROT = stoff("#d2304a", dunkel=0.22, hell=0.97, kuehl=345)
BLAU = stoff("#6fb0f0", dunkel=0.28, hell=1.0, kuehl=230)
LILA = stoff("#9a74d4", dunkel=0.26, hell=0.98, kuehl=270)
GELB = stoff("#f4c430", dunkel=0.34, hell=1.0, kuehl=40)
ORANGE = stoff("#f08a30", dunkel=0.28, hell=1.0, kuehl=20)
DOTTER = stoff("#f2bf2c", dunkel=0.4, hell=1.0, kuehl=35)
DUNKEL = stoff("#5a3a22", dunkel=0.2, hell=0.8, korn=0.3, kuehl=20)
BLATT = stoff("#4f8f3a", dunkel=0.2, hell=0.95, korn=0.3, zelle=0.9, kuehl=150)
STIEL = stoff("#5c8a34", dunkel=0.2, hell=0.9, korn=0.2, kuehl=140)
RINDE = stoff("#6b5a2c", dunkel=0.18, hell=0.85, korn=0.4, kuehl=60)
GOLD = stoff("#e6b244", dunkel=0.24, hell=1.0, glanz=0.9, korn=0.08, zelle=1.4, kuehl=15)
PAPIER = stoff("#f0e6cc", dunkel=0.46, hell=1.0, korn=0.12, zelle=1.6, kuehl=40)
PAPIER_D = stoff("#d6c6a0", dunkel=0.36, hell=0.94, korn=0.14, zelle=1.4, kuehl=40)
BAND = stoff("#3f8f5a", dunkel=0.2, hell=0.96, korn=0.1, zelle=1.2, kuehl=160)


def _rahmen(aus):
    """Zwei Richtungen quer zu der, in die eine Blüte schaut."""
    aus = np.asarray(aus, float)
    aus /= np.linalg.norm(aus)
    quer = np.cross((0.0, 1.0, 0.0), aus)
    if np.linalg.norm(quer) < 0.1:
        quer = np.array((1.0, 0.0, 0.0))
    quer /= np.linalg.norm(quer)
    return aus, quer, np.cross(aus, quer)


def bluete(sz, m, aus, gross, farbe, blaetter=5, mitte=DOTTER, spitz=False, dreh=0.0):
    """Eine offene Blüte: ein Kranz aus Blättern um eine Mitte, sie schaut in die Richtung {@code aus}."""
    m = np.asarray(m, float)
    aus, quer, hoch = _rahmen(aus)
    for k in range(blaetter):
        a = 2 * math.pi * k / blaetter + dreh
        d = quer * math.cos(a) + hoch * math.sin(a)
        if spitz:
            sz(kapsel(tuple(m + aus * 0.1 + d * gross * 0.3), tuple(m + aus * 0.35 + d * gross * 1.05), gross * 0.30, gross * 0.12), farbe, wichtig=1.5)
        else:
            sz(kugel(tuple(m + aus * 0.25 + d * gross * 0.62), gross * (0.50 if blaetter <= 5 else 0.36)), farbe, wichtig=1.5)
    sz(kugel(tuple(m + aus * gross * 0.42), gross * 0.40), mitte, wichtig=2.5)


def rose(sz, m, aus, gross, farbe=ROT):
    m = np.asarray(m, float)
    aus, quer, hoch = _rahmen(aus)
    sz(kugel(tuple(m), gross), farbe.mit(hell=-0.5), wichtig=1.3)
    for k in range(4):
        a = 1.57 * k + 0.5
        sz(kugel(tuple(m + aus * gross * 0.35 + (quer * math.cos(a) + hoch * math.sin(a)) * gross * 0.45), gross * 0.56), farbe, wichtig=1.5)
    sz(kugel(tuple(m + aus * gross * 0.95), gross * 0.42), farbe.mit(hell=0.7), wichtig=1.9)


def aehre(sz, unten, richtung, lang, farbe=LILA, dick=0.62):
    """Ein Stängel Lavendel: viele kleine Blüten übereinander."""
    unten = np.asarray(unten, float)
    d = np.asarray(richtung, float)
    d /= np.linalg.norm(d)
    sz(strang([tuple(unten), tuple(unten + d * lang)], 0.28), STIEL)
    _, quer, hoch = _rahmen(d)
    n = max(4, int(lang / 1.0))
    for i in range(n):
        t = 0.38 + 0.62 * i / (n - 1)
        for k in range(3):
            a = k * 2.1 + i * 1.05
            sz(kugel(tuple(unten + d * lang * t + (quer * math.cos(a) + hoch * math.sin(a)) * dick * (1.05 - 0.5 * (i / n))), dick * (0.86 - 0.35 * i / n)), farbe.mit(hell=0.4 if (i + k) % 3 == 0 else 0.0), wichtig=1.4)


def strauss() -> Szene:
    """Ein runder Strauß im Papier, mit einem grünen Band gebunden; unten schauen die Stiele heraus."""
    sz = Szene()
    rng = random.Random(7)
    for i in range(7):
        a = i * 0.9
        sz(strang([(8 + math.cos(a) * 0.9, 0.3 + 0.35 * (i % 3), 8 + math.sin(a) * 0.9), (8 + math.cos(a) * 0.45, 3.6, 8 + math.sin(a) * 0.45)], 0.34), STIEL)
    # das Papier: eine Tüte, vorn eingeschlagen, der Rand gewellt
    for i in range(14):
        a = 2 * math.pi * i / 14
        c, s = math.cos(a), math.sin(a)
        h = 9.0 + 0.7 * math.sin(i * 2.4) + (0.9 if s > 0 else -0.6)
        sz(kapsel((8 + c * 1.05, 3.4, 8 + s * 1.05), (8 + c * 4.5, h, 8 + s * 4.5), 0.95, 1.15), PAPIER if i % 2 else PAPIER_D, wichtig=0.9)
    sz(walze((8, 3.5, 8), 1.55, 0.75, 0.25), BAND, wichtig=2)
    for s in (-1, 1):
        sz(gedreht(ei((8 + s * 1.5, 3.8, 6.3), (1.35, 0.75, 0.4)), (8 + s * 1.5, 3.8, 6.3), z=s * 24), BAND, wichtig=1.8)
        sz(strang([(8 + s * 0.3, 3.4, 6.2), (8 + s * 1.1, 1.8, 5.9), (8 + s * 1.5, 0.5, 6.1)], 0.42, 0.34), BAND.mit(hell=-0.3), wichtig=1.5)
    # Blätter
    for i in range(16):
        a = 2 * math.pi * i / 16 + 0.1
        r = 4.3 + 0.7 * (i % 2)
        p = (8 + math.cos(a) * r, 9.3 + 0.8 * (i % 3), 8 + math.sin(a) * r)
        sz(gedreht(ei(p, (0.5, 1.7, 0.95)), p, x=rng.uniform(-35, 35), y=rng.uniform(0, 180), z=rng.uniform(-40, 40)), BLATT.mit(hell=rng.uniform(-0.8, 0.8)))
    sz(kugel((8, 9.4, 8), 3.9), BLATT.mit(hell=-0.7))
    m = np.array((8.0, 8.4, 8.0))

    def ort(hoch, rund, r=4.9):
        """Eine Stelle auf der Kuppel ({@code hoch} 0 am Rand, 90 oben; {@code rund} in Grad, 0 ist vorn)."""
        b, a = math.radians(hoch), math.radians(rund)
        d = np.array((math.sin(a) * math.cos(b), math.sin(b), -math.cos(a) * math.cos(b)))
        return m + d * np.array((1.0, 0.96, 1.0)) * r, d
    for (hoch, rund), was in (((84, 0), "sonne"), ((44, 8), "rose"), ((42, 78), "weiss"), ((40, 148), "rosa"), ((42, 215), "rose"), ((40, 288), "blau"), ((12, 38), "rosa"), ((10, 112), "blau"),
                              ((10, 180), "gelb"), ((12, 250), "weiss"), ((12, 322), "gelb")):
        p, d = ort(hoch, rund)
        if was == "sonne":
            bluete(sz, p, d, 2.15, GELB, 9, DUNKEL, True)
        elif was == "rose":
            rose(sz, p, d, 1.5)
        elif was == "weiss":
            bluete(sz, p, d, 1.6, WEISS, 8, DOTTER, True, 0.2)
        elif was == "rosa":
            bluete(sz, p, d, 1.55, ROSA, 5)
        elif was == "blau":
            bluete(sz, p, d, 1.5, BLAU, 5, WEISS)
        else:
            bluete(sz, p, d, 1.4, ORANGE, 6, DUNKEL, True)
    for hoch, rund in ((66, 40), (62, 130), (64, 205), (62, 320), (34, 183), (28, 345)):
        p, d = ort(hoch, rund, 3.4)
        aehre(sz, p, d + np.array((0, 0.55, 0)), 5.4)
    return sz


def _krone(m=(8.0, 9.2, 8.0), r=7.1, eckig=4.5) -> Szene:
    """Die Blütenkrone: ein Reif aus Zweigen mit einem goldenen Band, vorn die größte Blüte, zu den Seiten kleiner werdend, darüber stehen Blätter und Lavendel wie Zacken."""
    sz = Szene()
    rng = random.Random(3)
    mx, my, mz = m

    def ort(w, mehr=0.0):
        """w = 0 ist vorn (−z), im Uhrzeigersinn."""
        s, c = math.sin(w), -math.cos(w)
        k = (r + mehr) / (abs(c) ** eckig + abs(s) ** eckig) ** (1 / eckig)
        return np.array((mx + s * k, 0.0, mz + c * k))
    n = 44
    hoehe = lambda w: my + 0.9 * math.cos(w)                                                       # noqa: E731  (vorn sitzt sie etwas höher)
    for lage, stoff_, dick in ((0.0, RINDE, 0.72), (-0.95, GOLD, 0.34), (0.95, RINDE, 0.5)):
        punkte = []
        for i in range(n + 1):
            w = 2 * math.pi * i / n
            p = ort(w, 0.18 if stoff_ is GOLD else 0.0)
            punkte.append((p[0], hoehe(w) + lage + (0.28 * math.sin(i * 1.7) if stoff_ is RINDE else 0.0), p[2]))
        sz(strang(punkte, dick), stoff_, wichtig=1.6 if stoff_ is GOLD else 1.0)
    for i in range(50):
        w = 2 * math.pi * i / 50 + rng.uniform(-0.05, 0.05)
        p = ort(w, rng.uniform(0.0, 0.8))
        h = hoehe(w) + rng.uniform(-1.2, 1.4)
        q = (p[0], h, p[2])
        sz(gedreht(ei(q, (1.45, 0.34, 0.72)), q, x=rng.uniform(-50, 50), y=rng.uniform(0, 180), z=rng.uniform(-40, 40)), BLATT.mit(hell=rng.uniform(-0.9, 0.9)))
    # Zacken: aufrechte Blätter und Lavendel, vorn am höchsten
    for i in range(18):
        w = 2 * math.pi * (i + 0.5) / 18
        vorn = (1 + math.cos(w)) / 2
        p = ort(w, 0.1)
        aus = np.array((math.sin(w), 0.0, -math.cos(w)))
        lang = 2.2 + 2.2 * vorn
        u = np.array((p[0], hoehe(w) + 0.6, p[2]))
        if i % 3 == 1:
            aehre(sz, u, aus * 0.16 + np.array((0, 1, 0)), lang + 1.0, dick=0.5)
        else:
            sz(kapsel(tuple(u), tuple(u + np.array((0, lang, 0)) + aus * 0.5), 0.72, 0.22), BLATT.mit(hell=0.5 if i % 2 else -0.2), wichtig=1.1)
    # die Blüten, vorn die größte
    for w, g, was in ((0.0, 2.7, "stern"), (0.52, 1.8, "rosa"), (-0.52, 1.8, "rosa"), (0.98, 1.55, "blau"), (-0.98, 1.55, "blau"), (1.42, 1.5, "rose"), (-1.42, 1.5, "rose"), (1.9, 1.5, "gelb"),
                      (-1.9, 1.5, "gelb"), (2.36, 1.5, "weiss"), (-2.36, 1.5, "weiss"), (2.82, 1.35, "rosa"), (-2.82, 1.35, "rosa")):
        p = ort(w, 0.95)
        aus = np.array((math.sin(w), 0.18, -math.cos(w)))
        q = np.array((p[0], hoehe(w) + (0.55 if was == "stern" else 0.3 if was in ("blau", "gelb") else -0.15), p[2]))
        if was == "stern":
            bluete(sz, q, aus, g, WEISS, 8, GOLD, True, 0.2)
            bluete(sz, q + aus * 0.4, aus, g * 0.55, ROSA, 8, GOLD, True, 0.59)
        elif was == "rose":
            rose(sz, q, aus, g * 0.86)
        elif was == "rosa":
            bluete(sz, q, aus, g, ROSA, 5)
        elif was == "blau":
            bluete(sz, q, aus, g, BLAU, 5, WEISS)
        elif was == "gelb":
            bluete(sz, q, aus, g, GELB, 7, DUNKEL, True)
        else:
            bluete(sz, q, aus, g, WEISS, 7, DOTTER, True)
    # hinten hängen zwei Ranken herunter
    for s in (-1, 1):
        weg = [(mx + s * 0.9, my - 1.4, mz + r + 0.5), (mx + s * 1.9, my - 4.0, mz + r + 1.2), (mx + s * 1.6, my - 6.8, mz + r + 0.9), (mx + s * 2.4, my - 9.0, mz + r + 1.1)]
        sz(strang(weg, 0.3), STIEL)
        for k, t in enumerate(np.linspace(0.15, 1.0, 6)):
            i = min(2, int(t * 3))
            f = t * 3 - i
            p = np.array(weg[i]) * (1 - f) + np.array(weg[i + 1]) * f
            if k % 2:
                bluete(sz, p + np.array((0, 0, 0.3)), (0, 0, 1), 0.85, (ROSA, WEISS, LILA)[k // 2], 5)
            else:
                q = tuple(p + np.array((s * 0.6, 0, 0.2)))
                sz(gedreht(ei(q, (0.95, 0.5, 0.3)), q, z=s * 40), BLATT, wichtig=1.2)
    return sz


def krone_hand() -> Szene:
    return _krone((8.0, 7.6, 8.0), 6.2, 2.6)


#: liegt auf der Hand wie ein Kranz, im Rahmen schaut man von vorn darauf
KRONENHAND = {"thirdperson_righthand": ((0, 90, 0), (0, 2.0, 1.5), 0.55), "thirdperson_lefthand": ((0, 90, 0), (0, 2.0, 1.5), 0.55), "firstperson_righthand": ((14, 20, 0), (0.6, 2.4, 0.5), 0.46),
              "firstperson_lefthand": ((14, -20, 0), (0.6, 2.4, 0.5), 0.46), "ground": ((0, 0, 0), (0, 2, 0), 0.5), "fixed": ((-20, 180, 0), (0, 0, 0), 1.0), "gui": ((20, 15, 0), (0, 0, 0), 0.9)}


def heller(b):
    """Blumen sollen leuchten: die Schatten im Inventarbild etwas aufgehellt."""
    f = np.asarray(b.convert("RGBA")).astype(float)
    f[..., :3] = 255.0 * (f[..., :3] / 255.0) ** 0.74
    from PIL import Image
    return Image.fromarray(f.clip(0, 255).astype(np.uint8), "RGBA")


def main() -> None:
    a = ASSETS / "kingdomsatwar"
    bilder = []
    dinge = {"blossom_bouquet": strauss(), "blossom_crown": krone_hand(), "blossom_crown_kopf": _krone()}
    for n, sz in dinge.items():
        m = voxel.modell(sz)
        print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
        if "--schau" in sys.argv:
            import schau
            for d in (200, 20) if n != "blossom_crown" else (200,):
                bilder.append(schau.zeige(m.elemente, m.textur, groesse=(520, 520), drehung=d, neigung=16, mass=26))
            continue
        import bild
        extra = {"ambientocclusion": False, "gui_light": "front"}
        if n == "blossom_bouquet":
            heller(bild.zeichne(sz, neigung=12, drehung=190)).save(a / f"textures/item/{n}.png")
            extra["display"] = halten.display("lolli", m)
            # (aus den eigenen Augen etwas kleiner: Sonst verdeckt er das halbe Bild)
            extra["display"]["firstperson_righthand"] = {"rotation": [10.0, 0.0, 10.0], "translation": [0.2, 2.7, -0.5], "scale": [0.5, 0.5, 0.5]}
        elif n == "blossom_crown":
            heller(bild.zeichne(krone_hand(), neigung=24, drehung=188)).save(a / f"textures/item/{n}.png")
            extra["display"] = {k: {"rotation": list(r), "translation": list(t), "scale": [s, s, s]} for k, (r, t, s) in KRONENHAND.items()}
        else:
            extra["display"] = {"head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]}}
        voxel.schreibe(m, a / f"models/item/gardens/{n}.json", a / f"textures/item/gardens/{n}.png", f"kingdomsatwar:item/gardens/{n}", "minecraft:block/block", extra)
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
