"""Größere Bausteine: ganze Fische, Muscheln, Würste, Brote, Kuchen, Spieße, Gläser und Flaschen, dazu das Geschirr der einzelnen Welten."""
from __future__ import annotations

import math
import random

import numpy as np

from form import *  # noqa: F401,F403
from form import _v
from geschirr import *  # noqa: F401,F403
from szene import Stoff, Szene, stoff
from zutaten import *  # noqa: F401,F403
from zutaten import _achse

# ------------------------------------------------------------------ Geschirr der Welten: (Schüssel, innen, Streifen, Teller, Tellerrand)
NETHERZIEGEL = stoff("#4a262c", dunkel=0.09, hell=0.7, glanz=0.25, korn=0.5, zelle=0.8, kuehl=350)
GLUT = stoff("#ff8a2a", dunkel=0.34, hell=1.0, kuehl=15, eigen=0.8)
PURPUR = stoff("#a676ae", dunkel=0.24, hell=0.97, glanz=0.35, korn=0.35, zelle=0.9, kuehl=290)
ENDSTEIN = stoff("#e4e2a6", dunkel=0.34, hell=1.0, glanz=0.2, kuehl=70)
NACHT = stoff("#443a68", dunkel=0.12, hell=0.82, glanz=0.45, kuehl=280)
MONDSILBER = stoff("#bcc8de", dunkel=0.3, hell=1.0, glanz=0.9, kuehl=270, bunt_dunkel=1.6)
FEENROSA = stoff("#f3bdd4", dunkel=0.36, hell=1.0, glanz=0.35, kuehl=330)
FEENWEISS = stoff("#fbeff4", dunkel=0.5, hell=1.0, glanz=0.3, kuehl=320, bunt_dunkel=2.4)
TUERKIS = stoff("#4fb3ab", dunkel=0.22, hell=0.97, glanz=0.6, kuehl=210)
PERLMUTT = stoff("#f1e8de", dunkel=0.44, hell=1.0, glanz=0.6, kuehl=250, bunt_dunkel=2.0)
ABGRUND = stoff("#33224a", dunkel=0.08, hell=0.72, glanz=0.6, kuehl=300)
MAGENTA = stoff("#d0459e", dunkel=0.2, hell=0.98, glanz=0.3, kuehl=310, eigen=0.4)
EMAIL = stoff("#34506e", dunkel=0.13, hell=0.85, glanz=0.6, kuehl=270)
EMAILROT = stoff("#a5302a", dunkel=0.15, hell=0.9, glanz=0.6, kuehl=350)
STEINGUT = stoff("#8a5a3a", dunkel=0.15, hell=0.88, glanz=0.6, kuehl=10)
CREME = stoff("#eadfc4", dunkel=0.36, hell=1.0, glanz=0.5, kuehl=40)

WELTEN = {
    "oberwelt": (TON, GLASUR, GLASUR, ZINN, None),
    "nether": (NETHERZIEGEL, NETHERZIEGEL.mit(hell=0.6), GOLD, NETHERZIEGEL, GOLD),
    "end": (PURPUR, ENDSTEIN, ENDSTEIN, ENDSTEIN, PURPUR),
    "schatten": (NACHT, NACHT.mit(hell=1.0), MONDSILBER, NACHT, MONDSILBER),
    "feen": (FEENROSA, FEENWEISS, FEENWEISS, FEENWEISS, FEENROSA),
    "meer": (TUERKIS, PERLMUTT, PERLMUTT, PERLMUTT, TUERKIS),
    "abgrund": (ABGRUND, ABGRUND.mit(hell=0.8), MAGENTA, ABGRUND, MAGENTA),
}


@geschirr
def napf(sz: Szene, welt: str = "oberwelt", r: float = 5.6, h: float = 4.4, **k) -> tuple[float, float]:
    """Die Schüssel einer Welt; im Feenreich mit gewelltem Blütenrand."""
    a, i, s, _, _ = WELTEN[welt]
    if welt == "feen":
        t = Szene()
        aus = schuessel(t, r, h, a, i, s, **k)
        x = t.teile[0]
        sz(gewellt(x.form, M, 0.34, 8), x.stoff)
        return aus
    return schuessel(sz, r, h, a, i, s, **k)


@geschirr
def tell(sz: Szene, welt: str = "oberwelt", r: float = 6.6, tief: float = 0.0, **k) -> float:
    _, _, _, t, rd = WELTEN[welt]
    if welt == "feen":
        z = Szene()
        y = teller(z, r, tief, t, rd, **k)
        x = z.teile[0]
        sz(gewellt(x.form, M, 0.3, 10), x.stoff)
        return y
    if welt == "meer":
        z = Szene()
        y = teller(z, r, tief, t, rd, **k)
        x = z.teile[0]
        sz(x.form, x.stoff.mit(muster=lambda p, n: np.cos(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 14) * 0.8 * (np.hypot(p[..., 0] - 8, p[..., 2] - 8) > 3.4)))
        return y
    return teller(sz, r, tief, t, rd, **k)


@geschirr
def topf(sz: Szene, r: float = 5.6, h: float = 4.6, s: Stoff = GUSS, innen: Stoff | None = None, henkel: Stoff | None = None, m=M, voll: float = 0.8) -> tuple[float, float]:
    """Ein gerader Topf mit zwei Henkeln."""
    prof = [(0, 0), (r - 0.7, 0), (r - 0.25, 0.4), (r - 0.1, h - 0.4), (r + 0.15, h - 0.3), (r + 0.15, h), (r - 0.55, h), (r - 0.6, 0.9), (0, 0.9)]
    fl = ()
    if innen is not None:
        fl = ((lambda p, n: np.hypot(p[..., 0] - m[0], p[..., 2] - m[2]) < r - 0.5, innen),)
    sz(drehkoerper(m, prof, 0.08), s.mit(flecken=fl))
    for k in (-1, 1):
        x = m[0] + k * (r + 0.1)
        sz(strang([(x - k * 0.3, m[1] + h * 0.72, m[2] - 1.2), (x + k * 1.0, m[1] + h * 0.76, m[2] - 1.0), (x + k * 1.0, m[1] + h * 0.76, m[2] + 1.0), (x - k * 0.3, m[1] + h * 0.72, m[2] + 1.2)], 0.4), henkel or s)
    return m[1] + h * voll, r - 0.6


@geschirr
def auflauf(sz: Szene, bx: float = 6.6, bz: float = 4.6, h: float = 3.0, s: Stoff = EMAIL, innen: Stoff = CREME, m=M) -> tuple[float, float, float]:
    """Eine ovale oder eckige Auflaufform mit Griffen. Gibt Höhe der Füllung und halbe Innenmaße zurück."""
    aus = kasten((m[0], m[1] + h / 2, m[2]), (bx, h / 2, bz), 1.1)
    inn = kasten((m[0], m[1] + h / 2 + 0.9, m[2]), (bx - 0.6, h / 2, bz - 0.6), 0.9)
    sz(ohne(aus, inn), s.mit(flecken=((lambda p, n: inn(p) < 0.25, innen),)))
    for k in (-1, 1):
        sz(kasten((m[0] + k * (bx + 0.5), m[1] + h - 0.45, m[2]), (0.9, 0.35, 1.7), 0.3), s)
    return m[1] + h - 0.5, bx - 0.7, bz - 0.7


# ------------------------------------------------------------------ Meerestiere

def fisch(sz: Szene, m, l: float = 9.0, s: Stoff = LACHS, bauch: Stoff | None = None, flosse: Stoff | None = None, dreh: float = 0.0, neig: float = 0.0, dick: float = 1.0,
          marken: bool = False, auge: bool = True, hoch: float = 1.0) -> None:
    """Ein ganzer Fisch auf der Seite: Kopf links, Schwanz rechts; oben sieht man seine Flanke. {@code marken}: Grillstreifen."""
    x, y, z = m
    h = l * 0.2 * hoch
    d = l * 0.105 * dick
    um = _v(m)
    rumpf = weich(l * 0.06, ei((x - l * 0.08, y + d, z), (l * 0.36, d, h)), ei((x - l * 0.33, y + d, z), (l * 0.15, d * 0.92, h * 0.74)), kapsel((x + l * 0.15, y + d * 0.9, z), (x + l * 0.33, y + d * 0.8, z), h * 0.42 if h * 0.42 < d else d * 0.95, d * 0.42))
    schwanz = weich(0.3, vieleck((x + l * 0.42, y + d * 0.8, z), [(-l * 0.12, -h * 0.16), (l * 0.09, -h * 0.98), (l * 0.03, 0), (l * 0.09, h * 0.98), (-l * 0.12, h * 0.16)], d * 0.32, 0.12))
    ruecken = vieleck((x - l * 0.06, y + d, z - h * 0.92), [(-l * 0.17, h * 0.3), (-l * 0.08, -h * 0.42), (l * 0.1, -h * 0.3), (l * 0.2, h * 0.3)], d * 0.26, 0.1)
    bfl = vieleck((x - l * 0.02, y + d, z + h * 0.92), [(-l * 0.1, -h * 0.3), (l * 0.0, h * 0.36), (l * 0.09, -h * 0.3)], d * 0.24, 0.1)
    zu = _achse(m, neig, dreh, 0)
    fl = []
    dunkel = s.mit(hell=s.hell - 2.6)
    fl.append((lambda p, n: (np.abs(np.hypot(zu(p)[..., 0] + l * 0.12, zu(p)[..., 2] * 0.8) - l * 0.135) < 0.17) & (zu(p)[..., 0] < -l * 0.12), dunkel))
    if bauch is not None:
        fl.append((lambda p, n: zu(p)[..., 2] > h * 0.28, bauch))
    if marken:
        br = stoff("#3a1c10", dunkel=0.08, hell=0.6)
        fl.insert(0, (lambda p, n: (np.abs(((zu(p)[..., 0] + zu(p)[..., 2] * 0.55) / 1.75 + 100.25) % 1.0 - 0.5) < 0.13) & (zu(p)[..., 0] > -l * 0.17) & (zu(p)[..., 0] < l * 0.27) & (n[..., 1] > 0.35), br))
    schuppen = lambda p, n: (np.sin(zu(p)[..., 0] * 3.4) * np.sin(zu(p)[..., 2] * 3.4 + 0.6)) * 0.55
    st_ = s.mit(flecken=tuple(fl) + s.flecken, muster=schuppen if s.muster is None else s.muster)
    f2 = flosse or s.mit(hell=s.hell - 1.0)
    streif = f2.mit(muster=lambda p, n: np.sin(zu(p)[..., 2] * 5.0) * 0.8)
    for f, w in ((schwanz, streif), (ruecken, f2.mit(muster=lambda p, n: np.sin(zu(p)[..., 0] * 5.0) * 0.8)), (bfl, f2)):
        sz(gedreht(f, m, x=neig, y=dreh), w)
    sz(gedreht(rumpf, m, x=neig, y=dreh), st_)
    if auge:
        ax, az, g = x - l * 0.365, z - h * 0.16, max(0.4, l * 0.042)
        ys = np.arange(y + 2.4 * d, y, -0.05, dtype=np.float32)
        da = np.flatnonzero(rumpf(np.stack([np.full(ys.shape, ax, np.float32), ys, np.full(ys.shape, az, np.float32)], axis=-1)) < 0.0)
        ay = float(ys[da[0]]) if len(da) else y + d * 1.8
        sz(gedreht(ei((ax, ay, az), (g, g * 0.55, g)), m, x=neig, y=dreh), stoff("#f4f0e8", dunkel=0.4, glanz=0.4), wichtig=2.0)
        sz(gedreht(ei((ax, ay + g * 0.4, az), (g * 0.6, g * 0.4, g * 0.6)), m, x=neig, y=dreh), stoff("#1a1614", dunkel=0.05, hell=0.6), wichtig=3.0)


def filet(sz: Szene, m, l: float = 5.0, b: float = 2.0, dick: float = 1.1, s: Stoff = LACHS, haut: Stoff | None = None, dreh: float = 0.0, marken: bool = False) -> None:
    """Ein Stück Filet mit den hellen Linien im Fleisch."""
    zu = _achse(m, 0, dreh, 0)
    fl = []
    if marken:
        fl.append((lambda p, n: (np.abs(((zu(p)[..., 0] - zu(p)[..., 2] * 0.7) / 1.5 + 100.0) % 1.0 - 0.5) < 0.14) & (n[..., 1] > 0.4), stoff("#4a2414", dunkel=0.1, hell=0.6)))
    if haut is not None:
        fl.append((lambda p, n: zu(p)[..., 1] < dick * 0.3, haut))
    linie = lambda p, n: np.where(np.sin((zu(p)[..., 0] + np.abs(zu(p)[..., 2]) * 0.9) * 3.3) > 0.7, 1.8, 0.0)
    f = weich(0.5, ei((m[0], m[1] + dick * 0.55, m[2]), (l / 2, dick * 0.62, b / 2)), kasten((m[0] - l * 0.06, m[1] + dick * 0.5, m[2]), (l * 0.34, dick * 0.45, b * 0.42), 0.4))
    sz(gedreht(f, m, y=dreh), s.mit(muster=linie, flecken=tuple(fl)))


def garnele(sz: Szene, m, r: float = 1.25, dreh: float = 0.0, s: Stoff = GARNELE, liegend: bool = True) -> None:
    """Eine gekringelte Garnele mit Schwanzfächer."""
    x, y, z = m
    ringel = lambda p, n, a=dreh: np.where(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 7) > 0.45, 1.7, 0.0)
    f = bogen((x, y + 0.6, z), r, 20 + dreh, 290 + dreh, 0.72, n=10, r2=0.34)
    sz(f, s.mit(muster=ringel), wichtig=1.15)
    w = math.radians(290 + dreh)
    c, si = math.cos(w), math.sin(w)
    ex, ez = x + c * r, z + si * r
    for k in (-0.5, 0.5):
        sz(kapsel((ex, y + 0.6, ez), (ex - si * 1.1 + c * k, y + 0.65, ez + c * 1.1 + si * k), 0.24, 0.42), s.mit(hell=-1.6), wichtig=1.4)


def muschel(sz: Szene, m, g: float = 1.0, dreh: float = 0.0, s: Stoff | None = None, fleisch: Stoff | None = None) -> None:
    """Eine offene Miesmuschel: zwei dunkle Schalen, dazwischen das orange Fleisch."""
    s = s or stoff("#2c3548", dunkel=0.08, hell=0.82, glanz=0.7, kuehl=270)
    innen = stoff("#c9d2e4", dunkel=0.3, hell=1.0, glanz=0.4, kuehl=270)
    fleisch = fleisch or stoff("#f09a4c", dunkel=0.28, hell=0.98, glanz=0.4, kuehl=15)
    x, y, z = m
    for k in (-1, 1):
        mitte = (x, y + 0.75 * g, z + k * 0.62 * g)
        form = ei(mitte, (1.75 * g, 0.92 * g, 0.62 * g))
        hohl = ei((x, y + 1.05 * g, z + k * 0.28 * g), (1.55 * g, 0.92 * g, 0.55 * g))
        sz(gedreht(gedreht(ohne(form, hohl), mitte, x=k * 34), m, y=dreh), s.mit(flecken=((lambda p, n, h=hohl, mm=mitte, kk=k: gedreht(gedreht(h, mm, x=kk * 34), m, y=dreh)(p) < 0.12, innen),)))
    sz(gedreht(ei((x, y + 0.75 * g, z), (1.15 * g, 0.55 * g, 0.55 * g)), m, y=dreh), fleisch, wichtig=1.5)


def jakobsmuschel(sz: Szene, m, r: float = 1.1, h: float = 0.9) -> None:
    """Eine gebratene Jakobsmuschel: oben goldbraun."""
    braun = stoff("#d99a4c", dunkel=0.24, hell=0.97, glanz=0.4, kuehl=20)
    sz(walze((m[0], m[1] + h / 2, m[2]), r, h / 2, 0.3), stoff("#f3e6cc", dunkel=0.42, hell=1.0, kuehl=40).mit(flecken=((lambda p, n: (n[..., 1] > 0.5) & (np.hypot(p[..., 0] - m[0], p[..., 2] - m[2]) < r * 0.82), braun),)))


def tintenfischring(sz: Szene, m, r: float = 1.1, s: Stoff | None = None, x: float = 0.0, y: float = 0.0) -> None:
    sz(gedreht(ring((m[0], m[1] + 0.4, m[2]), r, 0.42), m, x=x, y=y), s or stoff("#f2ded6", dunkel=0.42, hell=1.0, glanz=0.3, kuehl=350), wichtig=1.2)


def krebsschere(sz: Szene, m, g: float = 1.0, dreh: float = 0.0, s: Stoff | None = None) -> None:
    s = s or stoff("#d8482e", dunkel=0.18, hell=0.95, glanz=0.6, kuehl=5)
    x, y, z = m
    arm = kapsel((x - 2.6 * g, y + 0.7 * g, z), (x - 1.0 * g, y + 0.8 * g, z), 0.5 * g, 0.62 * g)
    hand = weich(0.2 * g, ei((x + 0.1 * g, y + 0.9 * g, z), (1.45 * g, 0.85 * g, 1.3 * g)), strang([(x + 0.9 * g, y + 0.9 * g, z - 0.9 * g), (x + 2.1 * g, y + 0.9 * g, z - 1.35 * g), (x + 3.3 * g, y + 0.9 * g, z - 0.75 * g)], 0.6 * g, 0.16 * g),
                 strang([(x + 0.9 * g, y + 0.8 * g, z + 0.8 * g), (x + 2.0 * g, y + 0.8 * g, z + 1.0 * g), (x + 2.9 * g, y + 0.8 * g, z + 0.35 * g)], 0.45 * g, 0.15 * g))
    sz(gedreht(weich(0.3, arm, hand), m, y=dreh), s.mit(muster=lambda p, n: (rauschen(p, 0.8, 3) - 0.5) * 1.6))


# ------------------------------------------------------------------ Fleisch, Ei, Klöße

def wurst(sz: Szene, a, b, r: float = 0.95, s: Stoff | None = None, durchhang: float = 0.5, marken: bool = True) -> None:
    """Eine gebratene Wurst, leicht gebogen, mit Grillstreifen und Zipfeln."""
    s = s or stoff("#b8602c", dunkel=0.17, hell=0.94, glanz=0.75, kuehl=8)
    a, b = _v(a), _v(b)
    d = b - a
    l = float(np.linalg.norm(d))
    quer = np.array([-d[2], 0, d[0]]) / l * durchhang
    pts = [a + d * t + quer * (1 - (2 * t - 1) ** 2) for t in np.linspace(0, 1, 7)]
    e = d / l
    muster = (lambda p, n: np.where((np.abs((((p - a) @ e) / 1.35 + 0.15) % 1.0 - 0.5) < 0.15) & (n[..., 1] > 0.15), -2.6, 0.0)) if marken else None
    sz(strang(pts, r), s.mit(muster=muster) if muster else s)
    for q, k in ((pts[0], -1), (pts[-1], 1)):
        sz(kapsel(q + e * k * r * 0.8, q + e * k * (r + 0.35), 0.24), s.mit(hell=-1.5))


def speck(sz: Szene, m, l: float = 4.0, b: float = 1.3, dreh: float = 0.0, wellen: float = 2.2) -> None:
    """Ein gewellter Streifen Speck."""
    fett = stoff("#f3d9bc", dunkel=0.4, hell=1.0, glanz=0.4, kuehl=10)
    um = _v(m)
    zu = _achse(m, 0, dreh, 0)

    def f(p):
        q = p - um
        y = q[..., 1] - np.sin(q[..., 0] * wellen) * 0.35 - 0.4
        return np.maximum(np.maximum(np.abs(q[..., 0]) - l / 2, np.abs(q[..., 2]) - b / 2), np.abs(y) - 0.22) * 0.75
    sz(gedreht(f, m, y=dreh), stoff("#b23c2a", dunkel=0.17, hell=0.92, glanz=0.5, kuehl=0).mit(flecken=((lambda p, n: np.abs(np.abs(zu(p)[..., 2]) - b * 0.27) < b * 0.1, fett),)), wichtig=1.2)


def ei_halb(sz: Szene, m, g: float = 1.0, dreh: float = 0.0) -> None:
    """Ein halbes gekochtes Ei, der Dotter schaut nach oben."""
    weiss = stoff("#f8f4ea", dunkel=0.5, hell=1.0, glanz=0.3, kuehl=250, bunt_dunkel=2.0)
    dotter = stoff("#f6b42c", dunkel=0.34, hell=1.0, glanz=0.5, kuehl=30)
    x, y, z = m
    zu = _achse(m, 0, dreh, 0)
    f = schnitt(ei((x, y + 0.75 * g, z), (1.6 * g, 1.2 * g, 1.2 * g)), halbraum((x, y + 0.95 * g, z), (0, 1, 0)))
    sz(gedreht(f, m, y=dreh), weiss.mit(flecken=((lambda p, n: (n[..., 1] > 0.6) & (np.hypot(zu(p)[..., 0] + 0.15 * g, zu(p)[..., 2]) < 0.72 * g), dotter),)), wichtig=1.3)


def spiegelei(sz: Szene, m, r: float = 2.6) -> None:
    weiss = stoff("#fbf6ea", dunkel=0.5, hell=1.0, glanz=0.35, kuehl=60)
    dotter = stoff("#f8a91e", dunkel=0.32, hell=1.0, glanz=0.9, kuehl=25)
    x, y, z = m
    rand = stoff("#e0b070", dunkel=0.3, hell=0.98)
    f = lambda p: (np.maximum(np.hypot(p[..., 0] - x, p[..., 2] - z) - r * (1 + 0.1 * np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 5 + 1.0)), np.abs(p[..., 1] - y - 0.22) - 0.24)) * 0.8
    sz(f, weiss.mit(flecken=((lambda p, n: f(p + _v((0, 0.0, 0))) > -0.0 if False else np.hypot(p[..., 0] - x, p[..., 2] - z) > r * 0.97, rand),)))
    sz(ei((x + 0.2, y + 0.5, z - 0.1), (1.05, 0.75, 1.05)), dotter, wichtig=1.4)


def kloss(sz: Szene, m, r: float = 1.7, s: Stoff | None = None) -> None:
    """Ein Knödel mit Bröseln und Petersilie."""
    s = s or stoff("#ead6a2", dunkel=0.32, hell=1.0, glanz=0.2, korn=0.5, zelle=0.7, kuehl=40)
    gr, br = KRAUT, stoff("#b98a4e", dunkel=0.24, hell=0.9)
    sz(huckelig(kugel((m[0], m[1] + r * 0.9, m[2]), r), 0.1, 0.9, 3), s.mit(flecken=((lambda p, n: rauschen(p, 0.55, 17) > 0.83, gr), (lambda p, n: rauschen(p, 0.55, 29) > 0.84, br))))


def braten(sz: Szene, m, l: float = 7.0, h: float = 2.2, b: float = 2.4, s: Stoff = BRATEN, innen: Stoff | None = None, dreh: float = 0.0, kruste: bool = False, scheiben: int = 2) -> None:
    """Ein Braten, von dem schon Scheiben abgeschnitten sind: innen zart, außen braun; {@code kruste} mit Rauten eingeschnitten."""
    innen = innen or FLEISCH_INNEN
    x, y, z = m
    zu = _achse(m, 0, dreh, 0)
    voll = weich(0.6, ei((x + l * 0.12, y + h * 0.95, z), (l * 0.42, h, b)), kasten((x + l * 0.05, y + h * 0.7, z), (l * 0.36, h * 0.65, b * 0.8), 0.7))
    stumpf = schnitt(voll, halbraum((x - l * 0.16, y, z), (-1, 0, 0)))
    raute = (lambda p, n: np.where((n[..., 1] > 0.3) & ((np.abs(np.sin((zu(p)[..., 0] + zu(p)[..., 2]) * 2.1)) < 0.28) | (np.abs(np.sin((zu(p)[..., 0] - zu(p)[..., 2]) * 2.1)) < 0.28)), -2.4, 0.6)) if kruste else (lambda p, n: (rauschen(p, 1.4, 4) - 0.5) * 2.0)
    schnittbild = (lambda p, n: (zu(p)[..., 0] < -l * 0.16 + 0.3) & (np.hypot((zu(p)[..., 1] - h * 0.85) / h, zu(p)[..., 2] / b) < 0.8), innen)
    sz(gedreht(stumpf, m, y=dreh), s.mit(muster=raute, flecken=(schnittbild,)))
    for i in range(scheiben):
        xm = x - l * 0.27 - i * 1.25
        f = schnitt(walze((xm, y, z), 40, 40), gedreht(kasten((xm, y + h * 0.62, z), (0.36, h * 0.86, b * 0.86), 0.33), (xm, y, z), z=38 + i * 13))
        zi = _achse((xm, y, z), 0, 0, 38 + i * 13)
        kern = lambda p, n, zi=zi, xm=xm: (np.hypot((zi((p - _v(m)) @ __import__("form")._dreh(0, dreh, 0) + _v(m))[..., 1] - h * 0.62) / (h * 0.86), zi((p - _v(m)) @ __import__("form")._dreh(0, dreh, 0) + _v(m))[..., 2] / (b * 0.86)) < 0.78)
        sz(gedreht(f, m, y=dreh), s.mit(flecken=((kern, innen),)))


# ------------------------------------------------------------------ Beeren, Früchte, Pilze

def beere(sz: Szene, m, r: float = 0.75, s: Stoff | None = None, krone: bool = False) -> None:
    s = s or stoff("#3c4a9a", dunkel=0.13, hell=0.92, glanz=0.6, kuehl=280)
    sz(kugel((m[0], m[1] + r, m[2]), r), s, wichtig=1.35)
    if krone:
        sz(walze((m[0], m[1] + r * 1.95, m[2]), r * 0.4, 0.12), s.mit(hell=-2.4), wichtig=1.6, kontur=False)


def himbeere(sz: Szene, m, r: float = 0.85, s: Stoff | None = None) -> None:
    s = s or stoff("#d8325a", dunkel=0.18, hell=0.96, glanz=0.5, kuehl=345)
    knopf = lambda p, n: np.sin(p[..., 0] * 7.5) * np.sin(p[..., 1] * 7.5) * np.sin(p[..., 2] * 7.5) * 3.0
    sz(ei((m[0], m[1] + r, m[2]), (r, r * 1.15, r)), s.mit(muster=knopf), wichtig=1.3)


def erdbeere(sz: Szene, m, r: float = 1.0, halb: bool = False, dreh: float = 0.0, neig: float = 0.0) -> None:
    """Eine Erdbeere mit Kernen und grünem Kelch, oder eine halbe mit hellem Herz."""
    x, y, z = m
    kern = lambda p, n: (np.sin(p[..., 0] * 5.5 + p[..., 1] * 3) * np.sin(p[..., 1] * 5.5) * np.sin(p[..., 2] * 5.5 + 1) > 0.42)
    f = weich(0.5, kugel((x, y + r * 1.15, z), r), kapsel((x, y + r * 1.1, z), (x, y + r * 0.25, z), r * 0.8, r * 0.3)) if not halb else schnitt(weich(0.5, ei((x, y + 0.45 * r, z), (r, 0.55 * r, r)), kapsel((x, y + 0.45 * r, z), (x, y + 0.4 * r, z + r * 1.25), r * 0.6, r * 0.25)), halbraum((x, y + 0.75 * r, z), (0, 1, 0)))
    if halb:
        zu = _achse(m, neig, dreh, 0)
        sz(gedreht(f, m, y=dreh, x=neig), ERDBEERE.mit(flecken=((lambda p, n: (n[..., 1] > 0.5) & (np.hypot(zu(p)[..., 0], zu(p)[..., 2] - r * 0.15) < r * 0.55), stoff("#f6a3a0", dunkel=0.36, hell=1.0)),)), wichtig=1.3)
        return
    sz(gedreht(f, m, x=neig, y=dreh), ERDBEERE.mit(flecken=((kern, stoff("#f6dd86", dunkel=0.4, hell=1.0)),)), wichtig=1.2)
    for i in range(5):
        a = math.radians(i * 72)
        sz(gedreht(kapsel((x, y + r * 2.05, z), (x + math.cos(a) * r * 0.75, y + r * 1.95, z + math.sin(a) * r * 0.75), 0.24, 0.14), m, x=neig, y=dreh), KRAUT, wichtig=1.8)


def trauben(sz: Szene, m, n: int = 12, r: float = 0.72, s: Stoff | None = None, saat: int = 3, breit: float = 1.9) -> None:
    rng = random.Random(saat)
    s = s or stoff("#7c3c86", dunkel=0.15, hell=0.94, glanz=0.7, kuehl=290)
    for i in range(n):
        t = i / n
        rr = breit * (1 - t * 0.7)
        a = i * 2.4
        beere(sz, (m[0] + math.cos(a) * rr * 0.75, m[1] + (0.0 if t < 0.55 else 0.9 if t < 0.85 else 1.6), m[2] + math.sin(a) * rr * 0.75), r, s.mit(hell=rng.choice((-0.5, 0, 0.6))))


def pilzscheibe(sz: Szene, m, g: float = 1.0, dreh: float = 0.0, neig: float = 0.0, s: Stoff = PILZ) -> None:
    """Eine Scheibe Champignon."""
    x, y, z = m
    f = vereint(schnitt(ei((x, y + 0.3, z - 0.1 * g), (1.35 * g, 0.32, 0.95 * g)), halbraum((x, y, z + 0.15 * g), (0, 0, 1))), kasten((x, y + 0.3, z + 0.65 * g), (0.42 * g, 0.28, 0.7 * g), 0.2))
    sz(gedreht(f, m, y=dreh, x=neig), s.mit(hell=1.0), wichtig=1.2)


def pilz(sz: Szene, m, g: float = 1.0, hut: Stoff = PILZ, stiel: Stoff | None = None, neig: float = 0.0, dreh: float = 0.0, punkte: Stoff | None = None) -> None:
    x, y, z = m
    st = stiel or stoff("#efe2c8", dunkel=0.4, hell=1.0, kuehl=40)
    sz(gedreht(kapsel((x, y + 0.2, z), (x, y + 1.5 * g, z), 0.55 * g, 0.42 * g), m, x=neig, y=dreh), st)
    fl = ((lambda p, n: rauschen(p, 0.75 * g, 13) > 0.72, punkte),) if punkte else ()
    sz(gedreht(schnitt(ei((x, y + 1.5 * g, z), (1.5 * g, 1.2 * g, 1.5 * g)), halbraum((x, y + 1.35 * g, z), (0, -1, 0))), m, x=neig, y=dreh), hut.mit(flecken=fl))


def tomatenstueck(sz: Szene, m, g: float = 1.0, dreh: float = 0.0) -> None:
    """Ein Tomatenachtel."""
    x, y, z = m
    kern = stoff("#ee7a52", dunkel=0.28, hell=0.98, glanz=0.5)
    zu = _achse(m, 0, dreh, 0)
    f = schnitt(ei((x, y + 0.2 * g, z), (1.75 * g, 1.35 * g, 1.2 * g)), halbraum((x, y, z), (0, -1, 0.75)), halbraum((x, y, z), (0, -1, -0.75)))
    sz(gedreht(f, m, y=dreh), TOMATE.mit(flecken=((lambda p, n: np.hypot(zu(p)[..., 0] / 1.75, (zu(p)[..., 1] - 0.2 * g) / 1.35) < 0.72 * g, kern),)), wichtig=1.15)


def stern(sz: Szene, m, r: float = 1.4, h: float = 0.6, s: Stoff | None = None, zacken: int = 5, innen: float = 0.48, dreh: float = -90.0, x: float = 0.0, y: float = 0.0, z: float = 0.0, wichtig: float = 1.4) -> None:
    pts = [((r if i % 2 == 0 else r * innen) * math.cos(math.radians(dreh + i * 180 / zacken)), (r if i % 2 == 0 else r * innen) * math.sin(math.radians(dreh + i * 180 / zacken))) for i in range(zacken * 2)]
    sz(gedreht(vieleck(m, pts, h / 2, 0.1), m, x=x, y=y, z=z), s or stoff("#f6d24a", dunkel=0.32, hell=1.0, glanz=0.5, kuehl=35), wichtig=wichtig)


def bluete(sz: Szene, m, r: float = 1.3, s: Stoff | None = None, blaetter: int = 5, dreh: float = 0.0) -> None:
    s = s or stoff("#f3a7cd", dunkel=0.34, hell=1.0, kuehl=330)
    x, y, z = m
    for i in range(blaetter):
        a = math.radians(dreh + i * 360 / blaetter)
        sz(ei((x + math.cos(a) * r * 0.55, y + 0.3, z + math.sin(a) * r * 0.55), (r * 0.5, 0.26, r * 0.5)), s, wichtig=1.4)
    sz(kugel((x, y + 0.4, z), r * 0.28), stoff("#f8d95a", dunkel=0.36, hell=1.0), wichtig=2.0, kontur=False)


# ------------------------------------------------------------------ Brot, Kuchen, Spieße

def laib(sz: Szene, m, rx: float = 5.0, rz: float = 3.6, h: float = 3.6, s: Stoff = KRUSTE, schnitte: int = 3, art: str = "quer", mehl: bool = True, dreh: float = 0.0) -> None:
    """Ein Brotlaib mit eingeschnittener, bemehlter Kruste."""
    x, y, z = m
    zu = _achse(m, 0, dreh, 0)
    hell = KRUME.mit(hell=0.4)

    def ritz(p, n):
        q = zu(p)
        if art == "kreuz":
            return ((np.abs(q[..., 0]) < 0.42) | (np.abs(q[..., 2]) < 0.42)) & (np.hypot(q[..., 0], q[..., 2]) < rx * 0.66) & (n[..., 1] > 0.2)
        k = (q[..., 0] + q[..., 2] * 0.5) / (rx * 1.35 / schnitte)
        return (np.abs(k - np.rint(k)) < 0.14) & (np.abs(q[..., 0]) < rx * 0.72) & (np.abs(q[..., 2]) < rz * 0.72) & (n[..., 1] > 0.2)
    f = weich(0.8, ei((x, y + h * 0.42, z), (rx, h * 0.62, rz)), kasten((x, y + h * 0.3, z), (rx * 0.78, h * 0.3, rz * 0.76), 0.8))
    f = schnitt(f, halbraum((x, y, z), (0, -1, 0)))
    st = s.mit(flecken=((ritz, hell),), muster=(lambda p, n: (rauschen(p, 1.2, 8) - 0.5) * 2.0 + np.where(rauschen(p, 0.7, 31) > 0.7, 2.4, 0.0) * (n[..., 1] > 0.35)) if mehl else (lambda p, n: (rauschen(p, 1.2, 8) - 0.5) * 2.0))
    sz(gedreht(f, m, y=dreh), st)


def kuchen(sz: Szene, y: float, r: float, h: float, aussen: Stoff, innen: Stoff, lagen=(), fuellung: Stoff | None = None, weg: tuple[float, float] | None = (35.0, 85.0), decke: Stoff | None = None, m=M, rund: float = 0.4, wand: float = 0.35) -> Sdf:
    """Ein runder Kuchen, aus dem ein Stück fehlt: {@code weg} sind die Winkel, dazwischen sieht man die Lagen. Gibt das fehlende Stück zurück."""
    c = (m[0], y, m[2])
    if weg:
        a, b = math.radians(weg[0]), math.radians(weg[1])
        stueck = schnitt(halbraum(c, (math.sin(a), 0, -math.cos(a))), halbraum(c, (-math.sin(b), 0, math.cos(b))))
    else:
        stueck = kugel((0, -99, 0), 1)
    im = innen
    if lagen and fuellung is not None:
        im = innen.mit(flecken=((lambda p, n: np.any([np.abs(p[..., 1] - y - t) < d for t, d in lagen], axis=0), fuellung),))
    sz(ohne(walze((c[0], y + h / 2, c[2]), r - wand, h / 2 - wand * 0.6, 0.05), dicker(stueck, -0.02)), im)
    mantel = aussen if decke is None else aussen.mit(flecken=((lambda p, n: (n[..., 1] > 0.55) & (p[..., 1] > y + h * 0.6), decke),) + aussen.flecken)
    sz(ohne(walze((c[0], y + h / 2, c[2]), r, h / 2, rund), stueck, walze((c[0], y + h / 2 - wand, c[2]), r - wand * 1.1, h / 2 - 0.02)), mantel)
    return stueck


def tortenstueck(sz: Szene, m, r: float = 8.0, h: float = 4.0, winkel: float = 38.0, lagen=(), teig: Stoff = KRUME, creme: Stoff = SAHNE, deckel: Stoff | None = None, rueck: Stoff | None = None, dreh: float = 90.0) -> tuple[float, float]:
    """Ein einzelnes Stück Torte, die Spitze zeigt nach vorn links. Gibt die Mitte der Oberseite zurück."""
    x, y, z = m
    a, b = math.radians(dreh - winkel / 2), math.radians(dreh + winkel / 2)
    sp = (x - math.cos(math.radians(dreh)) * r * 0.62, y, z - math.sin(math.radians(dreh)) * r * 0.62)
    f = schnitt(walze((sp[0], y + h / 2, sp[2]), r, h / 2, 0.2), halbraum(sp, (math.sin(a), 0, -math.cos(a))), halbraum(sp, (-math.sin(b), 0, math.cos(b))))
    fl = []
    if rueck is not None:
        fl.append((lambda p, n: np.hypot(p[..., 0] - sp[0], p[..., 2] - sp[2]) > r - 0.55, rueck))
    if deckel is not None:
        fl.append((lambda p, n: p[..., 1] > y + h - 0.55, deckel))
    if lagen:
        fl.append((lambda p, n: np.any([np.abs(p[..., 1] - y - t) < d for t, d in lagen], axis=0), creme))
    sz(f, teig.mit(flecken=tuple(fl)))
    q = r * 0.66
    return sp[0] + math.cos(math.radians(dreh)) * q, sp[2] + math.sin(math.radians(dreh)) * q


def spiess(sz: Szene, a, b, stuecke, s: Stoff = HOLZ_HELL, r: float = 0.22) -> None:
    """Ein Holzspieß; {@code stuecke} sind Funktionen (Szene, Ort, Winkel), die der Reihe nach daraufstecken."""
    a, b = _v(a), _v(b)
    sz(kapsel(a, b, r), s, wichtig=1.3)
    w = math.degrees(math.atan2(b[2] - a[2], b[0] - a[0]))
    n = len(stuecke)
    for i, f in enumerate(stuecke):
        t = 0.17 + 0.72 * (i + 0.5) / n
        f(sz, tuple(a + (b - a) * t), w)


# ------------------------------------------------------------------ Gläser und Flaschen
KORK = stoff("#b98a55", dunkel=0.24, hell=0.92, korn=0.8, zelle=0.5, kuehl=20)


def flasche(sz: Szene, inhalt: Stoff, art: str = "bauch", m=M, voll: float = 0.72, etikett: Stoff | None = None, h: float = 11.0, verschluss: Stoff | None = None) -> tuple[float, float]:
    """Eine Glasflasche: „bauch“ (runde Karaffe), „milch“ (weite Milchflasche), „schlank“ (Limonade), „krug“ (viereckig). Gibt Mitte und Höhe des Inhalts zurück."""
    x, y, z = m
    prof = {"bauch": [(0, 0), (3.2, 0), (4.6, 1.5), (4.8, 3.6), (3.6, 6.0), (1.6, 7.4), (1.35, h - 0.6), (1.7, h - 0.5), (1.7, h), (0, h)],
            "milch": [(0, 0), (3.1, 0), (3.3, 0.4), (3.3, 6.6), (2.2, 8.6), (2.1, h - 0.7), (2.45, h - 0.6), (2.45, h), (0, h)],
            "schlank": [(0, 0), (2.5, 0), (2.7, 0.4), (2.7, 6.0), (1.35, 8.4), (1.15, h - 0.6), (1.5, h - 0.5), (1.5, h), (0, h)],
            "krug": [(0, 0), (3.6, 0), (4.0, 0.6), (4.0, 6.4), (2.6, 8.0), (1.7, 8.6), (1.7, h - 0.6), (2.05, h - 0.5), (2.05, h), (0, h)]}[art]
    glas = drehkoerper((x, y, z), prof, 0.08)
    sz.gefaess = (x, z, {"bauch": 4.8, "milch": 3.3, "schlank": 2.7, "krug": 4.0}[art])
    spiegel = y + (h - 2.6) * voll
    sz(schnitt(dicker(glas, -0.42), halbraum((x, spiegel, z), (0, 1, 0))), inhalt)
    sz(glas, GLAS)
    sz(walze((x, y + h + 0.35, z), {"bauch": 1.25, "milch": 1.9, "schlank": 1.05, "krug": 1.55}[art], 0.9, 0.2), verschluss or KORK)
    if etikett is not None:
        rr = {"bauch": 4.86, "milch": 3.36, "schlank": 2.76, "krug": 4.06}[art]
        hh = {"bauch": 2.7, "milch": 3.6, "schlank": 3.2, "krug": 3.5}[art]
        sz(schnitt(walze((x, y + hh, z), rr, 1.35), halbraum((x, y, z + rr * 0.55), (0, 0, -1))), etikett)
    return spiegel, hh if etikett is not None else spiegel / 2


def einmachglas(sz: Szene, inhalt, m=M, r: float = 4.0, h: float = 8.2, deckel: Stoff | None = None, fluss: Stoff | None = None, stoffdeckel: bool = False) -> None:
    """Ein Einmachglas; {@code inhalt(szene, r, unten, oben)} füllt es, {@code fluss} ist der Sud."""
    x, y, z = m
    sz.gefaess = (x, z, r)
    prof = [(0, 0), (r - 0.4, 0), (r, 0.5), (r, h - 1.6), (r - 0.7, h - 0.6), (r - 0.7, h), (0, h)]
    inhalt(sz, r - 0.32, y + 0.4, y + h - 1.9)
    if fluss is not None:
        sz(walze((x, y + (h - 2.0) / 2 + 0.2, z), r - 0.55, (h - 2.2) / 2, 0.2), fluss)
    sz(drehkoerper((x, y, z), prof, 0.08), GLAS)
    d = deckel or MESSING
    if stoffdeckel:
        sz(gewellt(drehkoerper((x, y + h - 0.7, z), [(0, 0.8), (r - 0.4, 0.8), (r + 0.5, -0.9), (r + 0.7, -0.8), (r - 0.1, 1.2), (0, 1.35)], 0.12), (x, 0, z), 0.24, 11), d)
        sz(ring((x, y + h - 0.35, z), r - 0.25, 0.28), stoff("#c9a25c", dunkel=0.26))
    else:
        sz(walze((x, y + h + 0.35, z), r - 0.3, 0.6, 0.2), d)


def becher(sz: Szene, inhalt: Stoff, s: Stoff = HOLZ, reif: Stoff | None = None, m=M, r: float = 3.4, h: float = 7.0, schaum: Stoff | None = None, henkel: bool = True) -> float:
    """Ein Krug mit Henkel (Bier, Met, Kakao)."""
    x, y, z = m
    prof = [(0, 0), (r + 0.2, 0), (r + 0.1, 0.5), (r, h), (r - 0.6, h), (r - 0.6, 0.9), (0, 0.9)]
    fl = ()
    if reif is not None:
        fl = ((lambda p, n: (np.abs(p[..., 1] - y - 1.3) < 0.5) | (np.abs(p[..., 1] - y - h + 1.3) < 0.5), reif),)
    dauben = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 7)) < 0.16, -2.0, 0.0) + (s.muster(p, n) * 0.5 if s.muster else 0.0)
    if henkel:
        sz(strang([(x + r - 0.1, y + h * 0.8, z), (x + r + 1.9, y + h * 0.78, z), (x + r + 2.1, y + h * 0.5, z), (x + r + 1.6, y + h * 0.24, z), (x + r, y + h * 0.2, z)], 0.52), s.mit(hell=-0.6))
    sz(drehkoerper((x, y, z), prof, 0.08), s.mit(flecken=fl, muster=dauben) if s.muster else s.mit(flecken=fl))
    sz(walze((x, y + h - 1.3, z), r - 0.6, 0.7), inhalt, kontur=False)
    if schaum is not None:
        sz(huckelig(vereint(ei((x, y + h - 0.2, z), (r - 0.3, 1.3, r - 0.3)), kugel((x - r * 0.75, y + h - 0.5, z + r * 0.45), 0.8), kugel((x + r * 0.3, y + h - 0.7, z + r * 0.85), 0.7)), 0.18, 0.9, 5), schaum)
    return y + h - 0.6


def tasse(sz: Szene, inhalt: Stoff, s: Stoff = TON, rand: Stoff | None = GLASUR, m=M, r: float = 3.3, h: float = 4.2, unter: bool = True) -> float:
    """Ein Tonbecher mit Henkel auf einem kleinen Holzteller."""
    x, y, z = m
    if unter:
        holzteller(sz, 5.0, m=m)
        y += 0.8
    prof = [(0, 0), (1.5, 0), (1.6, 0.4), (r * 0.8, h * 0.35), (r, h * 0.75), (r + 0.1, h), (r - 0.4, h), (r - 0.45, h * 0.75), (r * 0.8 - 0.5, h * 0.4), (0, 0.8)]
    fl = ((lambda p, n: (p[..., 1] > y + h * 0.7) & (p[..., 1] < y + h * 0.84), rand),) if rand else ()
    sz(strang([(x + r - 0.1, y + h * 0.82, z), (x + r + 1.3, y + h * 0.8, z), (x + r + 1.3, y + h * 0.45, z), (x + r * 0.8, y + h * 0.35, z)], 0.36), s)
    sz(drehkoerper((x, y, z), prof, 0.06), s.mit(flecken=fl))
    sz(walze((x, y + h * 0.75, z), r - 0.42, 0.35), inhalt, kontur=False)
    return y + h * 0.75 + 0.35
