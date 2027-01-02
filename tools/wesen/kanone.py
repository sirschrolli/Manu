"""
Die Kanone, ihre Kugel und das Pulverfass (2.0, Teil 10). Das Rohr ist aus Bronze, seine Mündung ein Drachenmaul; es liegt in einer Lafette aus Eiche auf zwei Speichenrädern.
Knochen der Kanone: lafette (steht), rohr (neigt sich um x, fährt beim Schuss zurück), rad_l und rad_r (drehen sich um x), lunte (glimmt, bis sie zündet).

    python3 kanone.py schau AUS.jpg [NAME …]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip  # noqa: E402
from form import drehkoerper, kapsel, kasten, kugel, ei, ohne, ring, schnitt, strang, vereint, vieleck, walze, weich, gedreht, dicker, bogen  # noqa: E402
from formen import flecken, stoff, wo, zahn  # noqa: E402
from gestalt import Wesen  # noqa: E402

DINGE: dict = {}

BRONZE = stoff("#b57d3a", dunkel=0.15, hell=0.97, glanz=0.85, korn=0.22, zelle=1.2, kuehl=355)
GRUENSPAN = stoff("#5f8a72", dunkel=0.2, hell=0.86, glanz=0.2, korn=0.5, zelle=0.7, kuehl=190)
DUNKEL = stoff("#6f4720", dunkel=0.1, hell=0.8, glanz=0.5, korn=0.3, kuehl=350)
SCHLUND = stoff("#1a1412", dunkel=0.04, hell=0.34, korn=0.3)
EISEN = stoff("#4a4e57", dunkel=0.11, hell=0.86, glanz=0.5, korn=0.35, zelle=0.8, kuehl=270, bunt_dunkel=1.4)
RUBIN = stoff("#c4182a", dunkel=0.18, hell=1.0, glanz=1.0, kuehl=340, eigen=0.5)
ZAHN = stoff("#f0dfb0", dunkel=0.4, hell=1.0, glanz=0.4, kuehl=40)
SEIL = stoff("#cdb382", dunkel=0.26, hell=0.95, korn=0.6, zelle=0.5, kuehl=30)
GLUT = stoff("#ff9a2e", dunkel=0.5, hell=1.0, kuehl=20, eigen=1.0, schein=(255, 150, 60, 1.0))


def faser(achse: int, zelle: float = 0.75, staerke: float = 1.7, saat: int = 5):
    """Holzfasern längs einer Achse."""
    from form import rauschen

    def f(p, n):
        q = p.copy()
        q[..., achse] *= 0.12
        return (rauschen(q, zelle, saat) - 0.5) * 2 * staerke
    return f


EICHE = stoff("#8a5a30", dunkel=0.16, hell=0.84, kuehl=15, muster=faser(2))
EICHE_X = EICHE.mit(muster=faser(0))
EICHE_Y = EICHE.mit(muster=faser(1))
EICHE_DUNKEL = stoff("#5f3b20", dunkel=0.12, hell=0.74, kuehl=10, muster=faser(2))

HOEHE = 15.0            # der Schildzapfen über dem Boden
RAD = 8.6


def liegend(m, r: float, h: float, rund: float = 0.0):
    """Eine Walze um die x-Achse."""
    return gedreht(walze(m, r, h, rund), m, z=90)


def laengs(m, r: float, h: float, rund: float = 0.0):
    """Eine Walze um die z-Achse."""
    return gedreht(walze(m, r, h, rund), m, x=90)


def rad(sz, x: float, y: float, z: float, aussen: int) -> None:
    m = (x, y, z)
    kranz = ohne(liegend(m, RAD - 0.45, 0.95, 0.15), liegend(m, RAD - 2.3, 3.0))
    stoesse = lambda p, n: np.abs(((np.arctan2(p[..., 1] - y, p[..., 2] - z) / (2 * math.pi)) * 5 + 0.5) % 1.0 - 0.5) < 0.03
    sz(kranz, EICHE.mit(muster=None, korn=0.7, zelle=0.9, flecken=((stoesse, EICHE_DUNKEL),)))
    reifen = ohne(liegend(m, RAD, 0.8, 0.1), liegend(m, RAD - 0.7, 3.0))
    sz(reifen, EISEN)
    for i in range(10):
        a = math.radians(i * 36 + 18)
        c, s = math.cos(a), math.sin(a)
        sz(kapsel((x, y + s * 1.6, z + c * 1.6), (x, y + s * (RAD - 2.0), z + c * (RAD - 2.0)), 0.74, 0.58), EICHE_Y.mit(muster=None, korn=0.5), wichtig=1)
        if i % 2 == 0:
            sz(kugel((x + aussen * 0.95, y + s * (RAD - 1.35), z + c * (RAD - 1.35)), 0.42), EISEN.mit(hell=1.4), wichtig=2)
    sz(liegend(m, 2.25, 1.55, 0.3), EICHE_DUNKEL.mit(muster=None))
    sz(liegend((x + aussen * 1.2, y, z), 2.5, 0.35, 0.1), EISEN)
    sz(liegend((x + aussen * 1.9, y, z), 1.25, 0.7, 0.3), EISEN.mit(hell=0.8), wichtig=1)


def ding(name: str):
    def f(g):
        DINGE[name] = g
        return g
    return f


@ding("kanone")
def kanone():
    w = Wesen("kanone", fein=0.5)
    # ---------------------------------------------------------------- Lafette
    l = w.k("lafette", None, (0, 0, 0))
    umriss = [(15.9, 6.5), (15.9, -3.0), (14.0, -4.4), (13.6, -9.0), (5.6, -24.5), (1.2, -27.0), (0.6, -21.5), (8.2, -4.5), (8.0, 6.5), (11.5, 8.3)]
    for v in (1, -1):
        wange = gedreht(vieleck((0, 0, 0), umriss, 1.15, 0.2), (0, 0, 0), z=90)
        # (nach der Drehung zeigt die Höhe nach oben, wenn man x und y tauscht)
        form_ = lambda p, w=wange, v=v: w(np.stack([p[..., 0] - v * 5.5, p[..., 1], p[..., 2]], axis=-1))
        fuge = lambda p, n: (np.abs(n[..., 0]) > 0.5) & (np.abs(p[..., 1] - (11.4 + np.minimum(p[..., 2] + 5.0, 0.0) * 0.47)) < 0.2)
        sz_ = EICHE.mit(flecken=((fuge, EICHE_DUNKEL.mit(hell=-1.5)),))
        l(form_, sz_)
        for z, br in ((5.2, 0.75), (-6.6, 0.8), (-14.5, 0.75), (-21.5, 0.75)):
            platte = kasten((v * 5.5, 8.0, z), (4.0, 20.0, br))
            l(schnitt(dicker(form_, 0.36), platte), EISEN, wichtig=1)
        # der Zapfendeckel mit seinen Bolzen
        l(schnitt(gedreht(ohne(walze((v * 5.5, HOEHE + 0.4, 0.8), 2.5, 1.35, 0.1), walze((v * 5.5, HOEHE + 0.4, 0.8), 1.4, 4.0)), (v * 5.5, HOEHE + 0.4, 0.8), z=90), lambda p: HOEHE + 0.2 - p[..., 1]),
          EISEN.mit(hell=0.5), wichtig=2)
        for z in (-1.7, 3.3):
            l(walze((v * 5.5, HOEHE + 1.3, z), 0.62, 0.55, 0.15), EISEN.mit(hell=1.2), wichtig=2)
        for y, z in ((10.0, 1.0), (12.6, -7.4), (6.4, -17.5)):
            l(kugel((v * 6.65, y, z), 0.6), EISEN.mit(hell=1.2), wichtig=2)
    # Querhölzer, Achse, Keil, Öse am Schwanz
    for y, z, h, t in ((9.6, 5.2, 1.5, 1.2), (9.2, -8.2, 1.4, 1.3), (5.2, -17.6, 1.2, 1.2)):
        l(kasten((0, y, z), (4.6, h, t), 0.15), EICHE_X)
    l(vereint(kasten((0, 2.9, -24.2), (4.6, 1.3, 1.5), 0.2)), EICHE_X)
    l(kasten((0, RAD, 1.0), (6.6, 1.25, 1.4), 0.2), EICHE_DUNKEL.mit(muster=faser(0)))
    l(liegend((0, RAD, 1.0), 0.95, 9.6, 0.1), EISEN)
    l(gedreht(ring((0, 2.6, -28.0), 1.5, 0.5), (0, 2.6, -28.0), z=0), EISEN.mit(hell=0.6), wichtig=2)
    l(gedreht(kasten((0, 10.9, -7.4), (2.0, 0.9, 3.0), 0.15), (0, 10.9, -7.4), x=6), EICHE_DUNKEL)
    l(kapsel((0, 11.0, -10.0), (0, 11.4, -12.4), 0.5, 0.75), EISEN)
    # die Kiste mit den Kartuschen auf dem Schwanz
    kiste = gedreht(kasten((0, 11.2, -15.0), (3.4, 2.2, 2.6), 0.2), (0, 11.2, -15.0), x=-25)
    l(kiste, EICHE_X.mit(hell=0.4))
    for v in (1, -1):
        l(schnitt(dicker(kiste, 0.3), kasten((v * 2.4, 11, -15), (0.5, 8, 8))), EISEN, wichtig=1)
    # ---------------------------------------------------------------- Räder
    for name, v in (("rad_l", 1), ("rad_r", -1)):
        rad(w.k(name, "lafette", (v * 8.7, RAD, 1.0)), v * 8.7, RAD, 1.0, v)
    # ---------------------------------------------------------------- Rohr, der Zapfen liegt in (0, HOEHE, 0.8)
    r = w.k("rohr", "lafette", (0, HOEHE, 0.8))
    m = (0.0, HOEHE, 0.8)
    profil = [(0, -12.4), (3.6, -12.4), (4.55, -11.9), (4.55, -10.6), (4.15, -10.2), (4.05, -5.4), (4.45, -5.0), (4.45, -4.0), (3.95, -3.6), (3.6, 4.0), (4.05, 4.3), (4.05, 5.3), (3.5, 5.6), (3.15, 11.0),
              (3.3, 14.0), (0, 14.0)]
    seele = laengs((0, HOEHE, 18.0), 1.95, 14.0)
    lauf = gedreht(drehkoerper(m, profil, 0.12), m, x=90)
    schuppen = lambda p, n: (p[..., 2] > 6.4) & (p[..., 2] < 12.6) & (((np.arctan2(p[..., 0], p[..., 1] - HOEHE) * 3.4 + 40 + np.floor(p[..., 2] / 1.5) % 2 * 0.8) % 1.6 < 0.42)
                                                                    | (p[..., 2] % 1.5 < 0.36))
    ring_ = lambda p, n: np.abs(np.hypot(p[..., 0], p[..., 1] - HOEHE) - 4.45) < 0.32
    metall = BRONZE.mit(flecken=((schuppen, DUNKEL), flecken(1.7, 0.70, GRUENSPAN, 5)))
    r(ohne(lauf, seele), metall)
    for z0, dick, um in ((-11.2, 0.75, 4.75), (-4.5, 0.55, 4.6), (4.8, 0.55, 4.2), (13.2, 0.6, 3.6)):
        r(ohne(laengs((0, HOEHE, 0.8 + z0), um, dick, 0.2), seele), BRONZE.mit(hell=1.0), wichtig=1)
    # Zapfen, Traube, Pfanne mit Zündloch
    r(liegend(m, 1.35, 6.9, 0.2), BRONZE.mit(hell=0.4))
    r(vereint(kugel((0, HOEHE, -14.4), 1.75), laengs((0, HOEHE, -12.6), 1.0, 1.2)), BRONZE.mit(hell=0.6))
    r(walze((0, HOEHE + 4.4, -8.6), 1.05, 0.55, 0.15), DUNKEL, wichtig=1)
    # zwei Griffe wie kleine Drachen
    for v in (1, -1):
        r(strang([(v * 1.7, HOEHE + 3.6, -1.9), (v * 1.9, HOEHE + 5.2, -1.2), (v * 1.9, HOEHE + 5.7, 0.8), (v * 1.9, HOEHE + 5.2, 2.6), (v * 1.7, HOEHE + 3.4, 3.4)], 0.62, 0.5), BRONZE.mit(hell=1.0), wichtig=1)
        r(kugel((v * 1.9, HOEHE + 5.35, 2.7), 0.85), BRONZE.mit(hell=1.0), wichtig=1)
    # ---------------------------------------------------------------- das Drachenmaul
    y = HOEHE
    schaedel = weich(1.6, ei((0, y + 0.9, 14.6), (4.0, 3.9, 4.2)), ei((0, y + 3.0, 19.4), (2.9, 1.75, 4.9)), ei((0, y - 3.1, 18.4), (2.6, 1.3, 4.4)))
    maul = laengs((0, y, 20.0), 2.35, 5.4)
    rachen = gedreht(kasten((0, y - 0.1, 21.6), (4.4, 1.45, 4.4), 0.5), (0, y, 17.0), x=0)
    r(ohne(schaedel, maul, seele, rachen), metall.mit(flecken=(flecken(1.7, 0.72, GRUENSPAN, 5),)))
    r(ohne(laengs((0, y, 17.4), 2.75, 0.9, 0.1), seele), DUNKEL)
    r(schnitt(laengs((0, y, 11.0), 1.9, 0.6), lambda p: p[..., 2] - 30.0), SCHLUND)
    for v in (1, -1):
        # Braue, Auge, Nüster, Hörner, Backenstacheln
        r(kapsel((v * 2.4, y + 4.1, 13.6), (v * 2.5, y + 3.9, 17.6), 0.85, 0.5), BRONZE.mit(hell=0.8), wichtig=1)
        r(kugel((v * 3.05, y + 2.9, 16.0), 0.78), RUBIN, wichtig=3)
        r(kugel((v * 1.35, y + 4.3, 22.6), 0.75), BRONZE.mit(hell=1.0), wichtig=1)
        r(kugel((v * 1.6, y + 4.45, 23.2), 0.38), SCHLUND, wichtig=3)
        r(strang([(v * 2.2, y + 4.2, 13.0), (v * 3.0, y + 5.8, 10.8), (v * 3.7, y + 6.6, 7.8), (v * 4.3, y + 6.4, 5.2)], 1.05, 0.3), BRONZE.mit(hell=0.5), wichtig=1)
        r(strang([(v * 3.5, y + 0.4, 13.2), (v * 5.0, y + 0.6, 11.2), (v * 5.7, y + 1.2, 9.4)], 0.8, 0.28), BRONZE.mit(hell=0.4), wichtig=1)
        r(strang([(v * 3.2, y - 2.0, 13.4), (v * 4.3, y - 2.9, 11.6), (v * 4.7, y - 3.2, 10.2)], 0.7, 0.26), BRONZE.mit(hell=0.2), wichtig=1)
        for z, lang in ((22.8, 1.9), (20.9, 1.3), (19.2, 1.1)):
            r(zahn((v * (2.0 if z > 22 else 2.4), y + 2.0, z), (v * (1.9 if z > 22 else 2.4), y + 2.0 - lang, z + 0.2), 0.55), ZAHN, wichtig=3)
        for z, lang in ((21.8, 1.7), (20.0, 1.1)):
            r(zahn((v * 2.0, y - 2.3, z), (v * 2.0, y - 2.3 + lang, z + 0.1), 0.5), ZAHN, wichtig=3)
    r(strang([(0, y + 4.8, 14.0), (0, y + 5.4, 11.8)], 0.7, 0.3), BRONZE.mit(hell=0.6), wichtig=1)
    # ---------------------------------------------------------------- Lunte (nur, solange sie brennt)
    f = w.k("lunte", "rohr", (0, HOEHE + 4.8, -7.8))
    f(strang([(0, y + 4.6, -7.9), (0.3, y + 5.6, -8.2), (-0.1, y + 6.7, -7.9)], 0.34), SEIL)
    f(kugel((-0.1, y + 7.1, -7.9), 0.7), GLUT, wichtig=3)
    return w, [Clip("ruhe", 20, True, lambda h: None)]


@ding("kanonenkugel")
def kugel_():
    w = Wesen("kanonenkugel", fein=0.5)
    k = w.k("kugel", None, (0, 3.0, 0))
    naht = lambda p, n: np.abs(p[..., 1] - 3.0) < 0.26
    k(kugel((0, 3.0, 0), 2.9), EISEN.mit(korn=0.6, flecken=((naht, EISEN.mit(hell=-1.6)),)))
    return w, [Clip("ruhe", 20, True, lambda h: None)]


@ding("pulverfass")
def pulverfass():
    """Steht aufrecht auf y = 0, 14 hoch; die Lunte oben im Spund."""
    w = Wesen("pulverfass", fein=0.5)
    k = w.k("fass", None, (0, 7.0, 0))
    bauch = lambda t: 4.6 + 1.25 * math.sin(math.pi * t)
    profil = [(0, 0.0)] + [(bauch(t), t * 13.6) for t in np.linspace(0, 1, 9)] + [(0, 13.6)]
    dauben = lambda p, n: (np.abs(n[..., 1]) < 0.7) & (((np.arctan2(p[..., 0], p[..., 2]) / (2 * math.pi)) * 14 + 0.5) % 1.0 < 0.1)
    brett = lambda p, n: (np.abs(n[..., 1]) > 0.7) & ((p[..., 0] + 20) % 2.4 < 0.32)
    fass = ohne(drehkoerper((0, 0, 0), profil, 0.1), walze((0, 13.9, 0), 3.9, 0.75), walze((0, -0.3, 0), 3.9, 0.7))
    holz = EICHE_Y.mit(flecken=((dauben, EICHE_DUNKEL.mit(muster=None, hell=-1.5)), (brett, EICHE_DUNKEL.mit(muster=None, hell=-1.5))))
    k(fass, holz)
    for t in (0.1, 0.32, 0.68, 0.9):
        h = t * 13.6
        k(ohne(walze((0, h, 0), bauch(t) + 0.34, 0.62, 0.1), walze((0, h, 0), bauch(t) - 0.6, 3.0)), EISEN, wichtig=1)
    # auf zwei Seiten das Feuerzeichen in Rot
    rot = stoff("#b8321f", dunkel=0.18, hell=0.94, korn=0.3, kuehl=345)
    flamme = weich(0.8, ei((0, 6.0, 0), (1.5, 1.5, 9)), kapsel((0.2, 6.6, -9), (0.2, 6.6, 9), 0.1), gedreht(kasten((0.1, 7.6, 0), (0.75, 1.7, 9), 0.4), (0.1, 7.6, 0), z=8))
    innen = drehkoerper((0, 0, 0), [(0, 0.0)] + [(bauch(t) + 0.22, t * 13.6) for t in np.linspace(0, 1, 9)] + [(0, 13.6)], 0.1)
    k(schnitt(flamme, innen), rot, wichtig=2)
    k(walze((0, 13.2, 0), 0.95, 0.5, 0.1), EICHE_DUNKEL.mit(muster=None), wichtig=1)
    f = w.k("lunte", "fass", (0, 13.4, 0))
    f(strang([(0, 13.4, 0), (0.4, 14.8, 0.3), (1.2, 15.7, 0.5), (1.9, 15.9, 1.0)], 0.36), SEIL)
    g = w.k("glut", "lunte", (1.9, 15.9, 1.0))
    g(kugel((2.0, 16.1, 1.1), 0.72), GLUT, wichtig=3)
    return w, [Clip("ruhe", 20, True, lambda h: None)]


def main() -> None:
    from ansehen import bogen as blatt, portrait, wiese
    from gestalt import netz
    aus, was = sys.argv[2], sys.argv[3:] or list(DINGE)
    bilder, namen, wi = [], [], wiese()
    for n in was:
        w, cl = DINGE[n]()
        nz = netz(w, w.info["fein"])
        print(n, len(nz.flaechen), "Vierecke", nz.textur.size, flush=True)
        for dreh, neig in ((35, 16), (145, 18), (-60, 30), (90, 4)):
            h = cl[0].haltung(w, 0)
            hoch = 26 if n == "kanone" else 16 if n == "pulverfass" else 6
            bilder.append(portrait(nz, (520, 420), dreh, neig, h.pose(), hoehe=hoch, dist=hoch / 16 * 1.9 + 1.6, boden=wi))
            namen.append(f"{n} {dreh}°")
    blatt(bilder, 4, aus, namen)


if __name__ == "__main__":
    main()
