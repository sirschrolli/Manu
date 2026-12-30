"""Geschirr: Teller, Schüsseln, Bretter, Pfannen, Gläser. Jede Welt hat ihr eigenes – daran erkennt man, woher ein Gericht kommt."""
from __future__ import annotations

import math

import numpy as np

from form import *  # noqa: F401,F403
from form import _v
from szene import Stoff, Szene, stoff

M = (8.0, 0.0, 8.0)


def maserung(staerke: float = 1.1, achse: int = 0, zelle: float = 0.8, saat: int = 3):
    """Holz: feine Streifen längs der Achse, leicht verzogen, und dunkle Poren."""
    def f(p, n):
        q = p.copy()
        q[..., achse] *= 0.09
        q = q / zelle
        a = rauschen(q, 1.0, saat)
        b = rauschen(q * 2.7, 1.0, saat + 1)
        return ((a - 0.5) * 1.5 + (b - 0.5) * 0.9) * staerke
    return f


def dielen(breite: float, achse: int = 0, staerke: float = 1.1, fuge: float = 0.22, versatz: float = 0.0):
    """Mehrere Bretter nebeneinander: jedes ein wenig heller oder dunkler, dazwischen eine Fuge."""
    quer = 2 if achse == 0 else 0
    mas = maserung(staerke, achse)

    def f(p, n):
        k = (p[..., quer] - versatz) / breite
        i = np.floor(k)
        rand = np.minimum(k - i, 1 + i - k) * breite
        return mas(p, n) + (((i * 7.13) % 1.0) - 0.5) * 1.6 - np.where(rand < fuge, 2.2, 0.0)
    return f


def streifen(m, innen: float, aussen: float, wer: Stoff):
    """Ein Farbring auf dem Rand (Abstand von der Achse durch m)."""
    m = _v(m)
    return (lambda p, n: (np.hypot(p[..., 0] - m[0], p[..., 2] - m[2]) > innen) & (np.hypot(p[..., 0] - m[0], p[..., 2] - m[2]) < aussen), wer)


def band(unten: float, oben: float, wer: Stoff):
    return (lambda p, n: (p[..., 1] > unten) & (p[..., 1] < oben), wer)


# ------------------------------------------------------------------ Stoffe
PORZELLAN = stoff("#dcdad2", dunkel=0.36, hell=1.0, glanz=0.35, kuehl=270, bunt_dunkel=2.6)
BLAU = stoff("#4a74b0", dunkel=0.2, glanz=0.3)
HOLZ = stoff("#a8713e", dunkel=0.2, hell=0.88, kuehl=20, muster=maserung())
HOLZ_DUNKEL = stoff("#6e4426", dunkel=0.14, hell=0.78, kuehl=10, muster=maserung())
HOLZ_HELL = stoff("#cfa061", dunkel=0.28, hell=0.95, kuehl=30, muster=maserung(0.9))
TON = stoff("#b4623a", dunkel=0.2, hell=0.9, kuehl=10, korn=0.35, zelle=0.7)
GLASUR = stoff("#d9c08c", dunkel=0.28, hell=0.98, glanz=0.6, kuehl=30)
GUSS = stoff("#3d4048", dunkel=0.1, hell=0.76, glanz=0.35, korn=0.3, zelle=0.6, kuehl=280, bunt_dunkel=1.4)
KUPFER = stoff("#c8703f", dunkel=0.2, hell=0.96, glanz=0.9, kuehl=350)
MESSING = stoff("#d3a23f", dunkel=0.22, hell=0.98, glanz=0.9, kuehl=30)
SCHIEFER = stoff("#4b505b", dunkel=0.13, hell=0.78, korn=0.6, zelle=0.9, kuehl=280, bunt_dunkel=1.3)
GLAS = stoff("#cfe6ee", dunkel=0.42, hell=1.0, glanz=1.0, kuehl=240, alpha=120)
LACK = stoff("#2b2227", dunkel=0.08, hell=0.72, glanz=0.8, kuehl=330)


# ------------------------------------------------------------------ Teller und Schüsseln

def teller(sz: Szene, r: float = 6.6, tief: float = 0.0, s: Stoff = PORZELLAN, rand: Stoff | None = BLAU, m=M) -> float:
    """Ein flacher Teller mit Fahne und Farbring; {@code tief} macht einen Suppenteller daraus. Gibt die Höhe zurück, auf der das Essen liegt."""
    b = r * 0.66
    h = 1.25 + tief
    profil = [(0, 0), (b * 0.86, 0), (b, 0.35), (r, h - 0.35), (r, h), (r - 0.55, h + 0.08), (b + 0.15, 0.95), (b - 0.3, 0.72), (0, 0.72)]
    if rand is not None:
        s = s.mit(flecken=((lambda p, n, m0=_v(m): (np.hypot(p[..., 0] - m0[0], p[..., 2] - m0[2]) > r - 0.95) & (np.hypot(p[..., 0] - m0[0], p[..., 2] - m0[2]) < r - 0.42) & (n[..., 1] > 0.2), rand),))
    sz(drehkoerper(m, profil, 0.08), s)
    return m[1] + 0.72


def platte(sz: Szene, rx: float = 7.4, rz: float = 5.2, s: Stoff = PORZELLAN, rand: Stoff | None = BLAU, m=M) -> float:
    """Eine ovale Servierplatte."""
    k = rz / rx
    um = _v(m)

    def oval(f):
        def g(p):
            q = p - um
            q = np.stack([q[..., 0], q[..., 1], q[..., 2] / k], axis=-1) + um
            return f(q) * min(1.0, k)
        return g
    b = rx * 0.7
    profil = [(0, 0), (b * 0.88, 0), (b, 0.35), (rx, 0.95), (rx, 1.3), (rx - 0.55, 1.38), (b + 0.15, 0.95), (b - 0.3, 0.72), (0, 0.72)]
    if rand is not None:
        def innen(p, n):
            q = np.hypot(p[..., 0] - um[0], (p[..., 2] - um[2]) / k)
            return (q > rx - 1.0) & (q < rx - 0.42) & (n[..., 1] > 0.2)
        s = s.mit(flecken=((innen, rand),))
    sz(oval(drehkoerper(m, profil, 0.08)), s)
    return m[1] + 0.72


def schuessel(sz: Szene, r: float = 5.6, h: float = 4.4, s: Stoff = TON, innen: Stoff | None = GLASUR, streif: Stoff | None = GLASUR, m=M, fuss: float = 2.6, rand: float = 0.55) -> tuple[float, float]:
    """Eine bauchige Schüssel. Gibt zurück, wie hoch die Suppe steht und wie weit sie dort reicht."""
    prof_a = [(0, 0), (fuss, 0), (fuss, 0.45), (fuss + 0.35, 0.6), (r * 0.8, h * 0.32), (r * 0.965, h * 0.66), (r, h)]
    prof_i = [(r - rand, h), (r * 0.965 - rand, h * 0.66), (r * 0.8 - rand * 1.05, h * 0.36 + 0.2), (fuss, 1.1), (0, 1.1)]
    fl = []
    m0 = _v(m)
    if innen is not None:
        fl.append((lambda p, n: (np.hypot(p[..., 0] - m0[0], p[..., 2] - m0[2]) < r - rand * 0.5) & (((p[..., 0] - m0[0]) * n[..., 0] + (p[..., 2] - m0[2]) * n[..., 2] < 0.05) | (n[..., 1] > 0.75)), innen))
    if streif is not None:
        fl.append((lambda p, n: (p[..., 1] - m0[1] > h * 0.7) & (p[..., 1] - m0[1] < h * 0.86), streif))
    sz(drehkoerper(m, prof_a + prof_i, 0.1), s.mit(flecken=tuple(fl) + s.flecken))
    return m[1] + h * 0.78, r - rand * 1.2


def fluessig(sz: Szene, y: float, r: float, s: Stoff, m=M, wellig: float = 0.12) -> None:
    """Die Oberfläche einer Suppe oder Soße in der Schüssel."""
    f = walze((m[0], y - 1.2, m[2]), r, 1.2, 0.05)
    sz(huckelig(f, wellig, 1.9, 5) if wellig else f, s, kontur=False)


def brett(sz: Szene, bx: float = 7.0, bz: float = 5.0, h: float = 1.1, s: Stoff = HOLZ, griff: bool = False, m=M, rund: float = 0.5) -> float:
    """Ein Holzbrett aus Leisten, auf Wunsch mit Griff und Loch."""
    holz = s.mit(muster=dielen(bz * 2 / 3, 0, versatz=m[2] - bz))
    f = kasten((m[0], m[1] + h / 2, m[2]), (bx, h / 2, bz), rund)
    if griff:
        f = ohne(weich(0.6, f, kasten((m[0] + bx + 1.0, m[1] + h / 2, m[2]), (1.9, h / 2, 1.15), rund)), walze((m[0] + bx + 1.9, m[1] + h / 2, m[2]), 0.5, 3))
    sz(f, holz)
    return m[1] + h


def rundbrett(sz: Szene, r: float = 7.0, h: float = 0.9, s: Stoff = HOLZ, griff: bool = False, m=M) -> float:
    f = walze((m[0], m[1] + h / 2, m[2]), r, h / 2, 0.25)
    if griff:
        f = ohne(weich(0.6, f, kasten((m[0] + r + 0.8, m[1] + h / 2, m[2]), (2.0, h / 2, 1.1), 0.3)), walze((m[0] + r + 1.9, m[1] + h / 2, m[2]), 0.45, 3))
    sz(f, s.mit(muster=dielen(r * 2 / 5, 0, versatz=m[2] - r)))
    return m[1] + h


def tortenplatte(sz: Szene, r: float = 6.6, h: float = 3.0, s: Stoff = PORZELLAN, rand: Stoff | None = MESSING, m=M) -> float:
    """Eine Platte auf einem Fuß."""
    prof = [(0, 0), (3.0, 0), (3.0, 0.4), (1.5, 0.9), (0.95, h * 0.5), (1.4, h - 0.7), (r - 0.4, h - 0.35), (r, h), (r, h + 0.35), (r - 0.4, h + 0.35), (r - 0.55, h + 0.05), (0, h + 0.05)]
    if rand is not None:
        m0 = _v(m)
        s = s.mit(flecken=((lambda p, n: (np.hypot(p[..., 0] - m0[0], p[..., 2] - m0[2]) > r - 0.45) & (p[..., 1] > m0[1] + h - 0.1), rand),))
    sz(drehkoerper(m, prof, 0.06), s)
    return m[1] + h + 0.05


def pfanne(sz: Szene, r: float = 5.4, h: float = 1.9, s: Stoff = GUSS, griff: Stoff | None = HOLZ_DUNKEL, m=M, winkel: float = -38.0) -> float:
    """Eine Pfanne mit Stiel nach hinten rechts."""
    prof = [(0, 0), (r - 0.9, 0), (r, h), (r - 0.5, h), (r - 1.2, 0.55), (0, 0.55)]
    sz(drehkoerper(m, prof, 0.1), s)
    w = math.radians(winkel)
    c, si = math.cos(w), math.sin(w)
    a = (m[0] + c * (r - 0.2), m[1] + h * 0.72, m[2] + si * (r - 0.2))
    b = (m[0] + c * (r + 1.6), m[1] + h * 1.0, m[2] + si * (r + 1.6))
    e = (m[0] + c * (r + 5.2), m[1] + h * 1.45, m[2] + si * (r + 5.2))
    sz(kapsel(a, b, 0.42), s)
    sz(kapsel(b, e, 0.55, 0.72), griff or s)
    return m[1] + 0.55
