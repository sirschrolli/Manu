"""
Pflanzen und Kristalle vom Grund des Urmeers als Blockmodelle aus kleinen Würfeln (Vorschau 29). Was leuchtet, leuchtet im Modell selbst (light_emission 15); wie weit es den Grund
erhellt, sagt der Block. Schreibt nach models/block/deep und textures/block/deep.

    python3 tiefsee_pflanzen.py [schau AUS.png] [NAME …]
"""
from __future__ import annotations

import json
import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gestalt  # noqa: E402,F401  (setzt den Suchpfad zur Küche)
import voxel  # noqa: E402
from formen import bogen, drehkoerper, ei, gedreht, kapsel, kasten, kristall, kugel, ohne, rauschen, schnitt, stoff, strang, vereint, weich  # noqa: E402,F401
from szene import Szene  # noqa: E402

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar"
DINGE: dict[str, tuple] = {}


def ding(name: str, fein: float = 1.0, **k):
    """``fein``: Kantenlänge der Würfel in Bildpunkten."""
    def f(g):
        DINGE[name] = (g, fein, k)
        return g
    return f


# ------------------------------------------------------------------------------------------- Farben
STIEL = stoff("#1f5a5c", dunkel=0.12, hell=0.8, glanz=0.4, korn=0.5, zelle=1.6)
STIEL_HELL = stoff("#3f8a80", dunkel=0.2, hell=0.95, glanz=0.4)
TUERKIS = stoff("#48f0d0", dunkel=0.6, hell=1.0, eigen=1.0)
GOLD = stoff("#ffcf5e", dunkel=0.62, hell=1.0, eigen=1.0)
ROSA = stoff("#ff7ac8", dunkel=0.6, hell=1.0, eigen=1.0)
VIOLETT = stoff("#a07cff", dunkel=0.6, hell=1.0, eigen=1.0)
KNOCHEN = stoff("#cfc4a6", dunkel=0.3, hell=0.98, korn=0.7, zelle=1.3)
KNOCHEN_DUNKEL = stoff("#8f8468", dunkel=0.2, hell=0.85, korn=0.8, zelle=1.2)
GEIST = stoff("#bfe8ff", dunkel=0.62, hell=1.0, eigen=1.0)
ROEHRE = stoff("#e9e2d2", dunkel=0.34, hell=1.0, korn=0.6, zelle=1.4)
FEDER = stoff("#e2332c", dunkel=0.18, hell=0.95, glanz=0.3)
FEDER_HELL = stoff("#ff6a4a", dunkel=0.3, hell=1.0)
KRISTALL = stoff("#6a4cf0", dunkel=0.16, hell=1.0, glanz=0.9, eigen=0.5)
KRISTALL_HELL = stoff("#6fd2ff", dunkel=0.22, hell=1.0, glanz=0.9, eigen=0.5)
KRISTALL_ROSA = stoff("#e85cd8", dunkel=0.20, hell=1.0, glanz=0.9, eigen=0.5)
DRUCK = stoff("#2b3350", dunkel=0.08, hell=0.8, korn=0.6, zelle=1.4)


def glocke(sz: Szene, m, r: float, h: float, aussen, innen, neig=(0.0, 0.0)) -> None:
    """Eine Blütenglocke, die nach unten offen ist: außen Haut, innen Licht, ein Klöppel hängt heraus."""
    x, y, z = m
    rippen_ = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 4)) < 0.34, 2.2, 0.0) + np.clip((y + h * 0.35 - p[..., 1]) * 0.9, 0, 2.2)  # noqa: E731
    aussen = aussen.mit(muster=rippen_)
    prof = [(0, h), (r * 0.45, h * 0.94), (r * 0.78, h * 0.70), (r * 0.86, h * 0.34), (r * 1.08, 0.0), (r * 0.86, 0.0), (r * 0.64, h * 0.34), (r * 0.52, h * 0.64), (0, h * 0.74)]
    f = lambda s: gedreht(s, (x, y + h, z), x=neig[0], z=neig[1])  # noqa: E731
    sz(f(drehkoerper((x, y, z), prof, 0.15)), aussen)
    sz(f(kapsel((x, y + h * 0.62, z), (x, y + 0.2, z), 0.42, 0.42)), innen, wichtig=3)
    sz(f(kugel((x, y - 0.4, z), 1.05)), innen, wichtig=3)


@ding("glow_bell", 1.0)
def glockenblume() -> Szene:
    """Glockenblume der Tiefe: drei geschwungene Stiele, daran leuchtende Glocken, unten breite Blätter."""
    sz = Szene()
    for i, (dx, dz, h, r, farbe) in enumerate(((4.4, 1.6, 21.0, 3.1, GOLD), (-4.8, 2.4, 15.5, 2.7, GOLD), (0.6, -5.0, 11.0, 2.4, GOLD))):
        ende = (8 + dx, h + 0.4, 8 + dz)
        sz(strang([(8 + dx * 0.08, 0, 8 + dz * 0.08), (8 - dx * 0.06, h * 0.55, 8 - dz * 0.06), (8 + dx * 0.35, h + 1.2, 8 + dz * 0.35), (8 + dx * 0.78, h + 1.9, 8 + dz * 0.78), ende], 0.92, 0.80), STIEL)
        glocke(sz, (ende[0], h + 0.4 - r * 1.9, ende[2]), r, r * 1.9, stoff(("#f08c2e", "#ffc24a", "#f0647e")[i], dunkel=0.30, hell=1.0, eigen=0.5), farbe, neig=(dz * -1.2, dx * 1.2))
    for w in range(5):
        a = math.radians(72 * w + 20)
        x, z = math.cos(a), math.sin(a)
        sz(strang([(8, 0.4, 8), (8 + x * 2.8, 3.0, 8 + z * 2.8), (8 + x * 5.8, 1.6, 8 + z * 5.8)], 1.05, 0.72), STIEL_HELL)
    return sz


@ding("spiral_fern", 1.0)
def farn() -> Szene:
    """Spiralfarn: eingerollte Wedel, deren Rollen innen leuchten."""
    sz = Szene()
    for i, (w, h, r) in enumerate(((25, 17.0, 4.9), (150, 12.0, 4.1), (270, 8.0, 3.4))):
        a = math.radians(w)
        cx, cz = math.cos(a), math.sin(a)
        m = (8 + cx * (r + 0.8), h, 8 + cz * (r + 0.8))
        rand = (m[0] - cx * r, h, m[2] - cz * r)
        sz(strang([(8, 0, 8), (8 - cx * 0.6, h * 0.5, 8 - cz * 0.6), rand], 1.0, 0.85), STIEL)
        pts = []
        for k in range(23):                                                                      # die Rolle: erst über den Rücken, dann nach innen
            t = k / 22
            b = math.pi - t * 2.75 * math.pi
            q = r * (1.0 - 0.74 * t)
            pts.append((m[0] + cx * math.cos(b) * q, h + math.sin(b) * q, m[2] + cz * math.cos(b) * q))
        licht = (TUERKIS, VIOLETT, ROSA)[i]
        sz(strang(pts[:13], 0.74, 0.66), STIEL_HELL)
        sz(strang(pts[12:], 0.62, 0.70), licht, wichtig=2)
        for k in range(1, 9, 2):                                                                 # kleine Fiedern außen an der Rolle, mit leuchtenden Spitzen
            x, y, z = pts[k]
            ax, ay, az = (x - m[0]) / r, (y - h) / r, (z - m[2]) / r
            sz(kapsel((x, y, z), (x + ax * 1.9, y + ay * 1.9, z + az * 1.9), 0.72, 0.62), licht)
        for k in range(3):
            y = h * (0.28 + 0.2 * k)
            for v in (1, -1):
                sz(kapsel((8 - cx * 0.4, y, 8 - cz * 0.4), (8 - cx * 0.4 - v * cz * 2.4, y + 1.2, 8 - cz * 0.4 + v * cx * 2.4), 0.75, 0.62), STIEL_HELL)
    return sz


def koralle(saat: int, hoch: float, aeste: int) -> Szene:
    """Knochenkoralle: bleiche Äste wie Finger und Rippen, an den Enden kalte Lichtpunkte."""
    sz, rng = Szene(), random.Random(saat)
    sz(weich(1.0, ei((8, 0.4, 8), (3.4, 1.4, 3.2)), ei((9.6, 0.2, 6.8), (2.2, 1.0, 2.0))), KNOCHEN_DUNKEL)
    for i in range(aeste):
        a = 2 * math.pi * i / aeste + rng.uniform(-0.3, 0.3)
        h = hoch * rng.uniform(0.62, 1.0)
        w = rng.uniform(3.0, 5.4)
        mitte = (8 + math.cos(a) * w * 0.75, h * 0.45, 8 + math.sin(a) * w * 0.75)
        ende = (8 + math.cos(a + 0.35) * w, h, 8 + math.sin(a + 0.35) * w)
        sz(strang([(8 + math.cos(a) * 1.4, 0.4, 8 + math.sin(a) * 1.4), mitte, ende], 1.15, 0.80), KNOCHEN)
        sz(kugel((ende[0], ende[1] + 0.2, ende[2]), 1.0), GEIST, wichtig=3)
        if h > hoch * 0.7:
            b = a + rng.choice((-1, 1)) * 1.0
            e2 = (mitte[0] + math.cos(b) * 2.6, h * 0.45 + 3.6, mitte[2] + math.sin(b) * 2.6)
            sz(strang([mitte, (mitte[0] + math.cos(b) * 1.8, h * 0.45 + 1.4, mitte[2] + math.sin(b) * 1.8), e2], 0.85, 0.72), KNOCHEN)
            sz(kugel(e2, 0.85), GEIST, wichtig=3)
    return sz


ding("bone_coral_1", 1.0)(lambda: koralle(3, 14.0, 6))
ding("bone_coral_2", 1.0)(lambda: koralle(8, 9.5, 8))
ding("bone_coral_3", 1.0)(lambda: koralle(21, 19.0, 5))


def wuermer(saat: int, zahl: int, hoch: float, zu: bool = False) -> Szene:
    """Riesenröhrenwürmer: helle Röhren, aus denen rote Federbüsche ragen (``zu``: Sie haben sich verkrochen, nur die Spitzen schauen heraus)."""
    sz, rng = Szene(), random.Random(saat)
    for i in range(zahl):
        a, d = 2 * math.pi * i / zahl + rng.uniform(-0.4, 0.4), rng.uniform(1.2, 4.6) if i else 0.0
        x, z = 8 + math.cos(a) * d, 8 + math.sin(a) * d
        h = hoch * rng.uniform(0.5, 1.0)
        ob = (x + math.cos(a) * rng.uniform(0.4, 2.0), h, z + math.sin(a) * rng.uniform(0.4, 2.0))
        ringe = lambda p, n: np.where((p[..., 1] * 0.5 % 1.0) < 0.22, -2.2, 0.0)  # noqa: E731
        sz(strang([(x, 0, z), (x - math.cos(a) * 0.5, h * 0.5, z - math.sin(a) * 0.5), ob], 1.10, 1.30), ROEHRE.mit(muster=ringe))
        if zu:
            sz(kugel((ob[0], h + 0.1, ob[2]), 0.95), FEDER, wichtig=2)
            continue
        sz(drehkoerper((ob[0], h - 0.4, ob[2]), [(0, 0), (1.0, 0.2), (1.75, 1.6), (1.55, 3.2), (0.7, 4.6), (0, 5.0)], 0.1),
           FEDER.mit(muster=lambda p, n: np.where(np.cos(np.arctan2(p[..., 2] - ob[2], p[..., 0] - ob[0]) * 6) > 0.3, 1.8, -1.2)), wichtig=2)
        sz(kugel((ob[0], h + 4.7, ob[2]), 0.62), FEDER_HELL, wichtig=3)
    return sz


ding("giant_tube_worms_1", 1.0)(lambda: wuermer(2, 6, 17.0))
ding("giant_tube_worms_2", 1.0)(lambda: wuermer(5, 8, 11.0))
ding("giant_tube_worms_1_hidden", 1.0)(lambda: wuermer(2, 6, 17.0, zu=True))
ding("giant_tube_worms_2_hidden", 1.0)(lambda: wuermer(5, 8, 11.0, zu=True))


def kristalle(saat: int, zahl: int, lang: float) -> Szene:
    """Eine Stufe aus Tiefenkristallen: eine große Spitze, darum kleinere, die nach außen stehen."""
    sz, rng = Szene(), random.Random(saat)
    sz(weich(0.8, ei((8, 0.0, 8), (4.8, 1.4, 4.6)), ei((10.0, 0.0, 9.0), (3.0, 1.0, 3.0))), DRUCK)
    for i in range(zahl):
        a = 2 * math.pi * i / max(1, zahl - 1) + rng.uniform(-0.25, 0.25)
        d = 0.0 if i == 0 else rng.uniform(1.8, 3.2)
        neig = 0.08 if i == 0 else rng.uniform(0.40, 0.85)
        l = lang if i == 0 else lang * rng.uniform(0.45, 0.78)
        r = 2.0 if i == 0 else rng.uniform(1.05, 1.5)
        m = (8 + math.cos(a) * d, -0.5, 8 + math.sin(a) * d)
        ri = (math.cos(a + 2.1) * neig if i == 0 else math.cos(a) * neig, 1.0, math.sin(a) * neig)
        s = (KRISTALL_HELL, KRISTALL, KRISTALL_ROSA)[(i * 2 + saat) % 3] if i else KRISTALL
        spitze = lambda p, n, l=l: p[..., 1] > l * 0.70  # noqa: E731
        kern = lambda p, n: np.where(rauschen(p * np.array([1.0, 0.35, 1.0]), 1.6, saat) > 0.62, 1.8, 0.0)  # noqa: E731
        sz(kristall(m, ri, l, r, 6, 0.30), s.mit(muster=kern, flecken=((spitze, s.mit(hell=2.2)),)))
    return sz


ding("deep_crystal_cluster_1", 0.5)(lambda: kristalle(1, 6, 14.0))
ding("deep_crystal_cluster_2", 0.5)(lambda: kristalle(4, 7, 10.5))


def knospe(r: float, h: float, unten: float) -> Szene:
    """Laterne des Laternentangs: eine Blase voller Licht in einem Kelch aus Blättern."""
    sz = Szene()
    m = (8, unten + h, 8)
    sz(ei(m, (r, r * 1.16, r)), stoff("#ffc24a", dunkel=0.60, hell=1.0, eigen=1.0).mit(muster=lambda p, n: np.where(np.cos(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 4) > 0.55, 2.4, 0.0)))
    for w in range(4):
        a = math.radians(90 * w + 45)
        x, z = math.cos(a), math.sin(a)
        sz(strang([(8 + x * r * 0.3, m[1] - r * 1.25, 8 + z * r * 0.3), (8 + x * (r + 0.5), m[1] - r * 0.35, 8 + z * (r + 0.5)), (8 + x * r * 0.62, m[1] + r * 1.05, 8 + z * r * 0.62)], 0.72, 0.42), STIEL_HELL, wichtig=3)
    return sz


@ding("lantern_kelp", 1.0)
def laterne_oben() -> Szene:
    """Die Spitze: der Stiel endet in einer großen Laterne."""
    sz = knospe(4.4, 8.6, 0.0)
    sz(strang([(8, 0, 8), (8.3, 1.6, 7.8), (8, 3.6, 8)], 1.15, 1.0), STIEL)
    sz(kapsel((8, 13.4, 8), (8, 15.6, 8), 0.8, 0.35), STIEL_HELL)
    return sz


def stiel(blaetter: int, saat: int, lampe: bool) -> Szene:
    sz, rng = Szene(), random.Random(saat)
    sz(strang([(8, 0, 8), (8.9, 4, 7.5), (8.3, 8, 8.6), (7.3, 12, 8.3), (8, 16, 8)], 1.1, 1.1), STIEL)
    for i in range(blaetter):
        a = rng.uniform(0, 2 * math.pi)
        y = 2.0 + 12.0 * (i + 0.5) / blaetter
        x, z = math.cos(a), math.sin(a)
        l = rng.uniform(4.6, 7.0)
        for q in range(4):                                                                       # ein langes, welliges Blatt aus vier Gliedern
            t0, t1 = q / 4, (q + 1) / 4
            p0 = (8 + x * l * t0, y + 1.8 * math.sin(t0 * 2.6), 8 + z * l * t0)
            p1 = (8 + x * l * t1, y + 1.8 * math.sin(t1 * 2.6), 8 + z * l * t1)
            sz(kapsel(p0, p1, 0.95 * (1 - t0 * 0.5), 0.95 * (1 - t1 * 0.5)), STIEL_HELL)
    if lampe:
        for a, y, r in ((0.6, 10.5, 2.5), (3.5, 5.2, 2.1)):
            x, z = math.cos(a), math.sin(a)
            o = (8 + x * 4.3, y, 8 + z * 4.3)
            sz(strang([(8, y + 1.6, 8), (8 + x * 2.6, y + r + 2.0, 8 + z * 2.6), (o[0], y + r + 0.3, o[2])], 0.55, 0.42), STIEL)
            sz(ei(o, (r, r * 1.15, r)), stoff("#ffb43e", dunkel=0.60, hell=1.0, eigen=1.0).mit(muster=lambda p, n, o=o: np.where(np.cos(np.arctan2(p[..., 2] - o[2], p[..., 0] - o[0]) * 4) > 0.5, 2.4, 0.0)))
            sz(ei((o[0], o[1] + r * 0.98, o[2]), (r * 0.62, 0.6, r * 0.62)), STIEL_HELL, wichtig=3)
    return sz


ding("lantern_kelp_plant", 1.0)(lambda: stiel(3, 5, False))
ding("lantern_kelp_plant_lamp", 1.0)(lambda: stiel(2, 9, True))


# ------------------------------------------------------------------------------------------- Ausgabe

def modell(sz: Szene, fein: float):
    """Wie voxel.modell, aber in gröberen Würfeln, mit allem, was über den Block hinausragt, und mit eigenem Licht."""
    alt, voxel.FEIN = voxel.FEIN, fein
    try:
        lo, hi = sz.raum()
        lo = np.floor(lo / fein) * fein
        lo[1] = max(lo[1], 0.0)
        n = np.ceil((hi - lo) / fein).astype(int) + 1
        g, voll = voxel._raster(sz, lo, n, sz, 0.07)
        # welche Würfel leuchten: die des Stoffs, der dort der nächste ist
        idx = np.argwhere(voll)
        p = (lo + (idx + 0.5) * fein).astype(np.float32)
        _, teil = sz.naechstes(p)
        eigen = np.array([t.stoff.eigen for t in sz.teile], np.float32)[teil]
        licht = np.zeros(voll.shape, bool)
        licht[idx[:, 0], idx[:, 1], idx[:, 2]] = eigen >= 0.5
        elemente, flicken = [], []
        for v, hell in ((voll & ~licht, False), (voll & licht, True)):
            if not v.any():
                continue
            e, f = voxel._lage(sz, v, voll, voll, lo, 1.0, 1, True)
            elemente += [(a, b, seiten, hell) for a, b, seiten in e]
            flicken += f
        tex, orte = voxel._packen(flicken)
    finally:
        voxel.FEIN = alt
    w, h = tex.size
    aus = []
    for a, b, seiten, hell in elemente:
        faces = {}
        for seite, nr in seiten.items():
            x, y, fw, fh = orte[nr]
            faces[seite] = {"uv": [round(x * 16 / w, 4), round(y * 16 / h, 4), round((x + fw) * 16 / w, 4), round((y + fh) * 16 / h, 4)], "texture": "#t"}
        q = {"from": a, "to": b, "faces": faces}
        if hell:
            q["shade"] = False
            q["light_emission"] = 15
        aus.append(q)
    return voxel.Modell(aus, tex, tuple(int(v) for v in n))


def schreibe(name: str) -> int:
    g, fein, k = DINGE[name]
    m = modell(g(), fein)
    hoch = max(e["to"][1] for e in m.elemente)
    weit = max(max(e["to"][0], e["to"][2]) for e in m.elemente), min(min(e["from"][0], e["from"][2]) for e in m.elemente)
    assert hoch <= 32 and weit[0] <= 32 and weit[1] >= -16, (name, hoch, weit)
    voxel.schreibe(m, ASSETS / f"models/block/deep/{name}.json", ASSETS / f"textures/block/deep/{name}.png", f"kingdomsatwar:block/deep/{name}", "minecraft:block/block",
                   {"ambientocclusion": False})
    print(f"{name:26s} {len(m.elemente):4d} Flächen, Bild {m.textur.size}, hoch {hoch}")
    return len(m.elemente)


def main() -> None:
    namen = [a for a in sys.argv[1:] if a in DINGE]
    for n in namen or list(DINGE):
        schreibe(n)


if __name__ == "__main__":
    main()
