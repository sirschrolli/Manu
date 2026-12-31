"""Kleine Helfer für die Gestalten: rauhe Oberflächen, Moos, Pilze, Zweige, Blätter, Stacheln, Fell, Kristalle, Eiszapfen – alles aus den Formen der Küche."""
from __future__ import annotations

import math
import random

import numpy as np

import gestalt  # noqa: F401  (setzt den Suchpfad)
from form import (V, Sdf, _v, bogen, dicker, drehkoerper, ei, gedreht, geschoben, halbraum, huckelig, kapsel, kasten, kugel, ohne, rauschen, ring, schale, schnitt, skaliert,  # noqa: F401
                  strang, vereint, vieleck, walze, weich)
from szene import Stoff, Szene, stoff  # noqa: F401

SEITE = ((1, "l"), (-1, "r"))


def rau(f: Sdf, hoehe: float, zelle=(1.0, 1.0, 1.0), saat: int = 0) -> Sdf:
    """Unruhige Oberfläche mit verschieden langen Wellen je Achse (Rinde: lang in y)."""
    z = _v(zelle)
    return lambda p: f(p) - (rauschen(p / z, 1.0, saat) - 0.5) * 2.0 * hoehe


def streifen(zelle=(0.8, 4.0, 0.8), staerke: float = 1.4, saat: int = 3):
    """Muster: Fasern (Rinde längs y)."""
    z = _v(zelle)
    return lambda p, n: (rauschen(p / z, 1.0, saat) - 0.5) * 2.0 * staerke + (rauschen(p / z * 2.3, 1.0, saat + 1) - 0.5) * staerke * 0.8


def flecken(zelle: float, ab: float, wer: Stoff, saat: int = 9, wo=None):
    """Ein Stofffleck, wo das Rauschen über {@code ab} liegt (und {@code wo} gilt)."""
    return (lambda p, n: (rauschen(p, zelle, saat) > ab) & (True if wo is None else wo(p, n)), wer)


def wo(maske, wer: Stoff):
    return (maske, wer)


def fetzen(f: Sdf, dicke: float, zelle: float, ab: float, saat: int, *grenzen: Sdf) -> Sdf:
    """Ein lückiger Belag auf einer Form (Moos, Schnee, Kruste): dicker als sie, aber nur, wo das Rauschen es will."""
    def g(p: V) -> V:
        d = f(p) - dicke
        d = np.maximum(d, (ab - rauschen(p, zelle, saat)) * zelle * 1.6)
        for h in grenzen:
            d = np.maximum(d, h(p))
        return d
    return g


def rippen(f: Sdf, m, n: int, tiefe: float, dreh: float = 0.0) -> Sdf:
    """Senkrechte Rippen rings um die Achse durch m (Kaktus, Kürbis)."""
    m = _v(m)
    return lambda p: f(p) + (1.0 - np.abs(np.cos((np.arctan2(p[..., 2] - m[2], p[..., 0] - m[0]) + dreh) * n / 2.0))) * tiefe


def ueber(y: float) -> Sdf:
    """Alles über der Höhe y."""
    return lambda p: y - p[..., 1]


def unter(y: float) -> Sdf:
    return lambda p: p[..., 1] - y


def vor(z: float) -> Sdf:
    return lambda p: z - p[..., 2]


def hinter(z: float) -> Sdf:
    return lambda p: p[..., 2] - z


def pilz(sz: Szene, x, y, z, r, h, hut: Stoff, stiel: Stoff, neig=(0.0, 0.0), punkte: Stoff | None = None, unterseite: Stoff | None = None, saat=0) -> None:
    """Ein Pilz: Stiel, gewölbter Hut, Punkte darauf."""
    um = (x, y, z)
    f = lambda s: gedreht(s, um, x=neig[0], z=neig[1])  # noqa: E731
    sz(f(kapsel((x, y, z), (x, y + h, z), r * 0.34, r * 0.26)), stiel)
    prof = [(0, h - r * 0.18), (r * 0.94, h - r * 0.22), (r, h + r * 0.06), (r * 0.82, h + r * 0.42), (r * 0.42, h + r * 0.70), (0, h + r * 0.78)]
    fl = []
    if punkte is not None:
        rng = random.Random(saat)
        orte = [(rng.uniform(0, 6.28), rng.uniform(0.15, 0.8)) for _ in range(9)]
        def mask(p, n):
            q = p - _v(um)
            m = np.zeros(p.shape[:-1], bool)
            for w, a in orte:
                m |= np.hypot(q[..., 0] - math.cos(w) * a * r, q[..., 2] - math.sin(w) * a * r) < r * 0.17
            return m & (n[..., 1] > 0.1)
        fl.append((mask, punkte))
    if unterseite is not None:
        fl.append((lambda p, n: n[..., 1] < -0.3, unterseite))
    sz(f(drehkoerper((x, y, z), prof, 0.12)), hut.mit(flecken=tuple(fl) + hut.flecken))


def zweig(sz: Szene, punkte, r, s: Stoff, r2=None, aeste=(), blatt: Stoff | None = None, blaetter=0, gross=1.0, saat=0) -> None:
    """Ein Zweig mit Ästchen ({@code aeste}: (ab welchem Punkt, Versatz des Endes)) und Blättern an den Enden."""
    sz(strang(punkte, r, r * 0.55 if r2 is None else r2), s)
    enden = [punkte[-1]]
    for i, d in aeste:
        a = punkte[i]
        b = tuple(a[k] + d[k] for k in range(3))
        m = tuple((a[k] + b[k]) / 2 + (0.25 if k == 1 else 0) for k in range(3))
        sz(strang([a, m, b], r * 0.62, r * 0.32), s)
        enden.append(b)
    if blatt is not None:
        rng = random.Random(saat)
        for i in range(blaetter):
            e = enden[i % len(enden)]
            laub(sz, tuple(e[k] + rng.uniform(-0.8, 0.8) * gross for k in range(3)), gross * rng.uniform(0.85, 1.2), (rng.uniform(-50, 50), rng.uniform(0, 360), rng.uniform(-35, 35)), blatt)


def laub(sz: Szene, m, gross: float, dreh, s: Stoff) -> None:
    """Ein Blatt: flaches, spitzes Oval mit Mittelrippe."""
    x, y, z = m
    u = [(0, -1.5), (0.55, -0.9), (0.75, 0.0), (0.5, 0.9), (0, 1.7), (-0.5, 0.9), (-0.75, 0.0), (-0.55, -0.9)]
    f = gedreht(vieleck(m, [(a * gross, b * gross) for a, b in u], 0.16 * max(1.0, gross * 0.8), 0.05), m, x=dreh[0], y=dreh[1], z=dreh[2])
    sz(f, s)


def stachel(a, richtung, lang: float, r: float = 0.22) -> Sdf:
    b = tuple(a[k] + richtung[k] * lang for k in range(3))
    return kapsel(a, b, r, r * 0.35)


def zahn(a, b, r: float) -> Sdf:
    return kapsel(a, b, r, r * 0.18)


def kristall(m, richtung, lang: float, r: float, kanten: int = 6, spitze: float = 0.34) -> Sdf:
    """Ein Kristall: sechskantiger Stab mit Spitze, von m in die Richtung."""
    m = _v(m)
    d = _v(richtung)
    d = d / np.linalg.norm(d)
    h = _v((0, 1, 0)) if abs(d[1]) < 0.9 else _v((1, 0, 0))
    u = np.cross(h, d)
    u /= np.linalg.norm(u)
    w = np.cross(d, u)
    win = [math.radians(360.0 / kanten * i) for i in range(kanten)]
    ns = [u * math.cos(a) + w * math.sin(a) for a in win]
    s0 = lang * (1 - spitze)
    k = r / max(lang * spitze, 1e-6)
    kn = 1.0 / math.hypot(1.0, k)

    def f(p: V) -> V:
        q = p - m
        t = q @ d
        aussen = np.max(np.stack([q @ n for n in ns], -1), axis=-1)
        a = aussen - r
        b = (aussen - (lang - t) * k) * kn
        return np.maximum(np.maximum(np.where(t > s0, b, a), -t - r * 0.4), t - lang)
    return f


def brocken(m, h, dreh=(0, 0, 0), rau_=0.55, saat=0, rund=1.0) -> Sdf:
    """Ein kantiger Felsbrocken."""
    return rau(gedreht(kasten(m, h, rund), m, *dreh), rau_, (1.7, 1.7, 1.7), saat)


def zapfen(x, y, z, lang: float, r: float) -> Sdf:
    """Ein Eiszapfen, der von (x, y, z) herabhängt."""
    return kapsel((x, y, z), (x, y - lang, z), r, r * 0.12)


def zotteln(sz: Szene, orte, lang, r, s: Stoff, saat=0, neigung=(0.0, 0.0), streu=0.5) -> None:
    """Fellzotteln: kurze, spitze Büschel, die an den Orten herabhängen."""
    rng = random.Random(saat)
    for x, y, z in orte:
        l = lang * rng.uniform(0.75, 1.25)
        sz(kapsel((x, y, z), (x + neigung[0] + rng.uniform(-streu, streu), y - l, z + neigung[1] + rng.uniform(-streu, streu)), r * rng.uniform(0.85, 1.15), r * 0.22), s)


def auge(sz: Szene, m, r, glut: Stoff, hoehle: Stoff | None = None) -> None:
    """Ein glühendes Auge."""
    if hoehle is not None:
        sz(ei(m, (r * 1.45, r * 1.35, r * 0.9)), hoehle)
        m = (m[0], m[1], m[2] + r * 0.45)
    sz(ei(m, (r, r, r * 0.7)), glut, wichtig=2)


def bein(w, eltern: str, name: str, huefte, knie, fuss) -> tuple[Szene, Szene]:
    """Zwei Knochen für ein Bein: ober_<name> an der Hüfte, unter_<name> am Knie. Merkt sich die Gelenke fürs Gehen."""
    a = w.k("ober_" + name, eltern, huefte)
    b = w.k("unter_" + name, "ober_" + name, knie)
    w.info.setdefault("beine", {})[name] = (tuple(huefte), tuple(knie), tuple(fuss))
    return a, b
