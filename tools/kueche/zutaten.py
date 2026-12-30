"""Zutaten als kleine Körper: Fleisch, Fisch, Brot, Gemüse, Kräuter, Sahne – die Bausteine aller Gerichte."""
from __future__ import annotations

import math
import random

import numpy as np

from form import *  # noqa: F401,F403
from form import _v
from szene import Stoff, Szene, stoff

# ------------------------------------------------------------------ Stoffe
KNUSPER = stoff("#c27a34", dunkel=0.2, hell=0.95, glanz=0.35, korn=0.7, zelle=1.0, kuehl=15)
BRATEN = stoff("#bd6724", dunkel=0.17, hell=0.9, glanz=0.75, korn=0.6, zelle=1.6, kuehl=10, bunt_hell=0.8)
FLEISCH = stoff("#8a4a2c", dunkel=0.13, hell=0.84, glanz=0.35, korn=0.8, zelle=0.8, kuehl=5)
FLEISCH_INNEN = stoff("#d08a78", dunkel=0.26, hell=0.95, glanz=0.2, korn=0.4, zelle=0.6, kuehl=350)
KNOCHEN = stoff("#e9dcc0", dunkel=0.38, hell=1.0, glanz=0.25, kuehl=40)
KRUSTE = stoff("#c58a42", dunkel=0.22, hell=0.95, korn=0.7, zelle=1.1, kuehl=20)
KRUME = stoff("#f0d9a6", dunkel=0.4, hell=0.99, korn=0.5, zelle=0.5, kuehl=50)
TEIG = stoff("#e6c27c", dunkel=0.3, hell=0.98, korn=0.35, zelle=0.9, kuehl=40)
SAHNE = stoff("#f6efe2", dunkel=0.5, hell=1.0, glanz=0.15, kuehl=60)
BUTTER = stoff("#f3d978", dunkel=0.4, hell=1.0, glanz=0.5, kuehl=50)
KAESE = stoff("#f0b93a", dunkel=0.28, hell=0.99, glanz=0.4, kuehl=35)
KAESE_HELL = stoff("#f2d892", dunkel=0.36, hell=1.0, glanz=0.45, korn=0.35, zelle=1.2, kuehl=45)
SCHOKO = stoff("#55301f", dunkel=0.1, hell=0.8, glanz=0.65, kuehl=0)
SCHOKO_TEIG = stoff("#5e3622", dunkel=0.12, hell=0.76, korn=0.8, zelle=0.6, kuehl=5)
TOMATE = stoff("#cf3a26", dunkel=0.18, hell=0.93, glanz=0.6, kuehl=5)
TOMATENSOSSE = stoff("#bd3a1e", dunkel=0.17, hell=0.9, glanz=0.45, korn=0.7, zelle=0.9, kuehl=5)
PAPRIKA = stoff("#d8432a", dunkel=0.2, hell=0.95, glanz=0.5, kuehl=5)
KAROTTE = stoff("#ec8226", dunkel=0.24, hell=0.97, glanz=0.3, kuehl=15)
KARTOFFEL = stoff("#e8c56a", dunkel=0.3, hell=0.99, glanz=0.3, korn=0.35, zelle=0.7, kuehl=40)
ZWIEBEL = stoff("#ecdcc0", dunkel=0.38, hell=1.0, glanz=0.4, kuehl=40)
ZWIEBEL_ROT = stoff("#a84a78", dunkel=0.2, hell=0.95, glanz=0.4, kuehl=320)
KRAUT = stoff("#4f9a34", dunkel=0.2, hell=0.92, kuehl=170, warm=110)
SALAT = stoff("#7cc043", dunkel=0.26, hell=0.96, glanz=0.2, korn=0.4, zelle=0.8, kuehl=160, warm=105)
GURKE = stoff("#5f9e3c", dunkel=0.2, hell=0.94, glanz=0.3, kuehl=160)
ZITRONE = stoff("#f3d53c", dunkel=0.34, hell=1.0, glanz=0.5, kuehl=55)
REIS = stoff("#f4f0e4", dunkel=0.46, hell=1.0, korn=1.0, zelle=0.42, kuehl=250, bunt_dunkel=1.6)
NORI = stoff("#23392f", dunkel=0.09, hell=0.62, korn=0.6, zelle=0.6, kuehl=200)
LACHS = stoff("#f08050", dunkel=0.26, hell=0.97, glanz=0.5, kuehl=10)
THUN = stoff("#c23a48", dunkel=0.18, hell=0.9, glanz=0.45, kuehl=350)
GARNELE = stoff("#f0875c", dunkel=0.26, hell=0.98, glanz=0.45, kuehl=5)
PILZ = stoff("#c39a6c", dunkel=0.24, hell=0.95, glanz=0.2, kuehl=20)
KIRSCHE = stoff("#b3162c", dunkel=0.14, hell=0.92, glanz=1.0, kuehl=350)
ERDBEERE = stoff("#dd3340", dunkel=0.2, hell=0.95, glanz=0.6, kuehl=355)
STIEL = stoff("#6f8a34", dunkel=0.2, hell=0.85, kuehl=140)
SESAM = stoff("#f4e2b4", dunkel=0.42, hell=1.0, kuehl=45)
VANILLE = stoff("#f6e2a4", dunkel=0.42, hell=1.0, korn=0.55, zelle=0.7, kuehl=50)
ERDBEEREIS = stoff("#f0a0b0", dunkel=0.36, hell=1.0, korn=0.55, zelle=0.7, kuehl=340)
SCHOKOEIS = stoff("#7a4a32", dunkel=0.16, hell=0.88, korn=0.55, zelle=0.7, kuehl=5)
WAFFEL = stoff("#d79a4c", dunkel=0.24, hell=0.96, kuehl=20)
NUDEL = stoff("#f0cd70", dunkel=0.32, hell=1.0, glanz=0.35, kuehl=35)
GULASCH = stoff("#a4401c", dunkel=0.16, hell=0.88, glanz=0.55, korn=0.45, zelle=1.3, kuehl=5)


def ort(rng: random.Random, r: float, m=(8.0, 8.0), innen: float = 0.0) -> tuple[float, float]:
    """Ein zufälliger Ort auf einer Kreisscheibe (immer derselbe für dieselbe Saat)."""
    a, q = rng.random() * math.tau, math.sqrt(rng.random() * (1 - innen * innen) + innen * innen) * r
    return m[0] + math.cos(a) * q, m[1] + math.sin(a) * q


def verteilt(rng: random.Random, n: int, r: float, abstand: float, m=(8.0, 8.0), innen: float = 0.0) -> list[tuple[float, float]]:
    """n Orte, die sich nicht zu nahe kommen."""
    aus: list[tuple[float, float]] = []
    for _ in range(4000):
        if len(aus) >= n:
            break
        x, z = ort(rng, r, m, innen)
        if all((x - a) ** 2 + (z - b) ** 2 > abstand * abstand for a, b in aus):
            aus.append((x, z))
    return aus


# ------------------------------------------------------------------ Kleines obendrauf

def oben(sz: Szene, x: float, z: float, bis: float = 0.0) -> float | None:
    """Wie hoch die Oberfläche an dieser Stelle gerade liegt ({@code None}: dort ist nichts)."""
    ys = np.arange(15.5, bis, -0.12, dtype=np.float32)
    d = sz.abstand(np.stack([np.full(ys.shape, x, np.float32), ys, np.full(ys.shape, z, np.float32)], axis=-1))
    da = np.flatnonzero(d < 0.04)
    return float(ys[da[0]]) if len(da) else None


def kraeuter(sz: Szene, punkte, y: float, s: Stoff = KRAUT, gross: float = 0.52, saat: int = 1, wichtig: float = 2.2) -> None:
    """Gehackte Petersilie: kleine grüne Flecken, die wirklich auf dem liegen, was darunter ist."""
    rng = random.Random(saat)
    lage = [(x, z, oben(sz, x, z)) for x, z in punkte]
    for x, z, h in lage:
        if h is None or h < y - 2.2:
            continue
        y = h + 0.08 if h is not None else y
        g = gross * (0.8 + rng.random() * 0.5)
        sz(ei((x, y, z), (g, g * 0.45, g * 0.8)), s.mit(hell=rng.choice((-0.8, 0.2, 1.0))), wichtig=wichtig, kontur=False)


def blatt(sz: Szene, m, laenge: float = 2.6, breite: float = 1.25, dreh: float = 0.0, neig: float = 12.0, s: Stoff = KRAUT, wichtig: float = 1.6) -> None:
    """Ein Blatt (Basilikum, Minze, Lorbeer) mit Mittelrippe, leicht gewölbt."""
    um = _v(m)
    w = math.radians(dreh)
    c, si = math.cos(w), math.sin(w)

    def rippe(p, n):
        q = (p[..., 0] - um[0]) * -si + (p[..., 2] - um[2]) * c
        return np.where(np.abs(q) < 0.16, 1.6, 0.0) - np.abs(q) * 0.5
    f = ei(m, (laenge / 2, 0.3, breite / 2))
    sz(gedreht(f, m, z=neig, y=-dreh), s.mit(muster=rippe), wichtig=wichtig)


def rosette(sz: Szene, m, r: float = 1.1, h: float = 1.5, s: Stoff = SAHNE) -> None:
    """Ein Tupfen Sahne aus der Spritztülle: gedrehte Rillen, oben spitz."""
    um = _v(m)
    prof = [(0, 0), (r, 0), (r * 1.02, h * 0.28), (r * 0.72, h * 0.56), (r * 0.3, h * 0.84), (0, h)]

    def rille(p, n):
        q = p - um
        return np.sin(np.arctan2(q[..., 2], q[..., 0]) * 6 + q[..., 1] * 3.2) * 0.9
    sz(drehkoerper(m, prof, 0.12), s.mit(muster=rille))


def kirsche(sz: Szene, m, r: float = 0.85, stiel: bool = True, s: Stoff = KIRSCHE) -> None:
    sz(kugel(m, r), s, wichtig=1.4)
    if stiel:
        sz(strang([(m[0], m[1] + r * 0.8, m[2]), (m[0] + 0.25, m[1] + r * 1.6, m[2]), (m[0] + 0.8, m[1] + r * 2.3, m[2] - 0.1)], 0.17), STIEL, wichtig=1.6)


def wuerfel(sz: Szene, m, k: float, s: Stoff, dreh: float = 0.0, neig: float = 0.0, rund: float = 0.3, flach: float = 1.0) -> None:
    """Ein Stück Fleisch, Kartoffel oder Käse."""
    sz(gedreht(kasten(m, (k, k * flach, k), min(rund, k * 0.8)), m, x=neig, y=dreh, z=neig * 0.6), s)


def scheibe(sz: Szene, m, r: float, dick: float, s: Stoff, x: float = 0.0, y: float = 0.0, z: float = 0.0, rund: float = 0.12, wichtig: float = 1.0) -> None:
    sz(gedreht(walze(m, r, dick / 2, min(rund, dick / 2)), m, x=x, y=y, z=z), s, wichtig=wichtig)


def _achse(m, x: float, y: float, z: float):
    """Rechnet Weltorte zurück in das ungedrehte Teil um m (für Muster auf gedrehten Scheiben)."""
    um, r = _v(m), __import__("form")._dreh(x, y, z)
    return lambda p: (p - um) @ r


def tomatenscheibe(sz: Szene, m, r: float = 1.7, dick: float = 0.5, x: float = 0.0, y: float = 0.0, z: float = 0.0) -> None:
    zu = _achse(m, x, y, z)

    def kerne(p, n):
        q = zu(p)
        a, d = np.arctan2(q[..., 2], q[..., 0]), np.hypot(q[..., 0], q[..., 2])
        return (np.cos(a * 5) > 0.35) & (d > r * 0.3) & (d < r * 0.76)
    scheibe(sz, m, r, dick, TOMATE.mit(flecken=((kerne, TOMATE.mit(hell=2.4)),)), x, y, z)


def zitronenscheibe(sz: Szene, m, r: float = 1.6, dick: float = 0.45, x: float = 0.0, y: float = 0.0, z: float = 0.0, s: Stoff = ZITRONE) -> None:
    zu = _achse(m, x, y, z)

    def haut(p, n):
        q = zu(p)
        a, d = np.arctan2(q[..., 2], q[..., 0]), np.hypot(q[..., 0], q[..., 2])
        return (d < r * 0.84) & ((d > r * 0.72) | (np.abs(np.sin(a * 4)) * d < 0.2))
    scheibe(sz, m, r, dick, s.mit(flecken=((haut, s.mit(hell=3.0)),)), x, y, z, wichtig=1.3)


def zwiebelring(sz: Szene, m, r: float = 1.1, dick: float = 0.24, s: Stoff = ZWIEBEL_ROT, x: float = 0.0, y: float = 0.0, z: float = 0.0) -> None:
    sz(gedreht(ring(m, r, dick), m, x=x, y=y, z=z), s, wichtig=1.2)


def salatblatt(sz: Szene, m, r: float = 3.2, dick: float = 0.35, s: Stoff = SALAT, wellen: int = 7, hoch: float = 0.55, saat: float = 0.0) -> None:
    """Ein krauses Salatblatt: der Rand wellt sich auf und ab."""
    um = _v(m)

    def f(p):
        q = p - um
        a, d = np.arctan2(q[..., 2], q[..., 0]), np.hypot(q[..., 0], q[..., 2])
        rand = r * (1.0 + 0.07 * np.sin(a * wellen * 1.7 + saat))
        y = q[..., 1] - np.sin(a * wellen + saat) * hoch * np.clip(d / r, 0, 1.2) ** 2
        return np.maximum(np.abs(y) - dick / 2, d - rand) * 0.7
    sz(f, s.mit(muster=lambda p, n: np.sin(np.arctan2(p[..., 2] - um[2], p[..., 0] - um[0]) * wellen + saat) * 1.1))


# ------------------------------------------------------------------ Größeres

def haehnchen(sz: Szene, m, s: Stoff = BRATEN, g: float = 1.0, dreh: float = -18.0) -> None:
    """Ein ganzes gebratenes Huhn: Brust nach oben, die Keulen angelegt, Knochenenden hell."""
    x, y, z = m

    def w(a, b, c):
        return (x + a * g, y + b * g, z + c * g)
    glasur = s.mit(muster=lambda p, n: np.clip((p[..., 1] - y) * 0.42, -1.2, 1.6) + (rauschen(p, 1.5, 4) - 0.5) * 1.8)
    rumpf = weich(1.3 * g, ei(w(0, 2.3, 0), (4.3 * g, 2.35 * g, 2.9 * g)), ei(w(1.1, 3.3, -0.95), (2.5 * g, 1.75 * g, 1.45 * g)), ei(w(1.1, 3.3, 0.95), (2.5 * g, 1.75 * g, 1.45 * g)),
                  ei(w(3.6, 2.6, 0), (1.3 * g, 1.2 * g, 1.3 * g)))
    keulen = [weich(0.9 * g, ei(w(-2.0, 2.4, k * 2.4), (2.1 * g, 1.6 * g, 1.25 * g)), kapsel(w(-3.0, 2.5, k * 2.3), w(-5.0, 3.1, k * 1.15), 0.95 * g, 0.55 * g)) for k in (-1, 1)]
    fluegel = [weich(0.6 * g, kapsel(w(1.9, 2.4, k * 2.6), w(0.3, 1.6, k * 3.1), 0.75 * g, 0.62 * g), kapsel(w(0.3, 1.6, k * 3.1), w(1.7, 1.2, k * 3.0), 0.55 * g, 0.42 * g)) for k in (-1, 1)]
    knochen = [vereint(kapsel(w(-5.0, 3.1, k * 1.15), w(-6.1, 3.45, k * 0.95), 0.36 * g), kugel(w(-6.25, 3.75, k * 0.75), 0.48 * g), kugel(w(-6.4, 3.3, k * 1.15), 0.48 * g)) for k in (-1, 1)]
    sz(gedreht(rumpf, m, y=dreh), glasur)
    for f in keulen + fluegel:
        sz(gedreht(f, m, y=dreh), glasur)
    for f in knochen:
        sz(gedreht(f, m, y=dreh), KNOCHEN, wichtig=1.3)


def nudelnest(sz: Szene, m, r: float = 4.6, h: float = 2.4, s: Stoff = NUDEL, straenge: int = 17, dick: float = 0.46, saat: int = 5) -> None:
    """Ein Berg Spaghetti: viele Bögen, die umeinander laufen, und innen gefüllt."""
    rng = random.Random(saat)
    sz(ei((m[0], m[1] + h * 0.25, m[2]), (r * 0.92, h * 0.6, r * 0.92)), s.mit(hell=-3.4), kontur=False)
    for i in range(straenge):
        t = (i + 0.5) / straenge
        rr = r * (0.28 + 0.66 * math.sqrt(t))
        y = m[1] + h * (1.0 - t) ** 0.8 * 0.92 + 0.28
        a = rng.random() * 360
        mx, mz = m[0] + (rng.random() - 0.5) * 1.1, m[2] + (rng.random() - 0.5) * 1.1
        sz(bogen((mx, y - 0.25, mz), rr, a, a + 150 + rng.random() * 170, dick, n=12, hub=(rng.random() - 0.35) * 0.9), s.mit(hell=rng.choice((-0.6, 0.0, 0.5, 0.9))), kontur=True)


def kugeleis(sz: Szene, m, r: float, s: Stoff) -> None:
    """Eine Kugel Eis mit dem krausen Rand vom Portionierer."""
    sz(huckelig(kugel(m, r), 0.22, 1.1, 9), s)
    sz(huckelig(ring((m[0], m[1] - r * 0.55, m[2]), r * 0.86, r * 0.27, 0.8), 0.3, 0.7, 11), s.mit(hell=-0.4), kontur=False)


def brotscheibe(sz: Szene, m, b: float = 3.0, h: float = 2.7, dick: float = 0.8, x: float = 0.0, y: float = 0.0, z: float = 0.0, s: Stoff = KRUSTE, innen: Stoff = KRUME) -> None:
    """Eine Scheibe Brot, aufrecht (Kruste außen, Krume mit Poren)."""
    f = weich(0.7, kasten((m[0], m[1] - h * 0.1, m[2]), (b * 0.86, h * 0.72, dick / 2), 0.2), ei((m[0], m[1] + h * 0.42, m[2]), (b, h * 0.62, dick / 2 + 0.05)))
    zu = _achse(m, x, y, z)
    kern = weich(0.7, kasten((m[0], m[1] - h * 0.1, m[2]), (b * 0.86 - 0.42, h * 0.72 - 0.42, 9), 0.2), ei((m[0], m[1] + h * 0.42, m[2]), (b - 0.42, h * 0.62 - 0.42, 9)))
    um = _v(m)

    def krume(p, n):
        q = zu(p) + um
        return kern(np.stack([q[..., 0], q[..., 1], np.full(q[..., 0].shape, um[2], np.float32)], axis=-1)) < 0
    schnitt_ = schnitt(f, kasten(m, (b * 2, h * 2, dick / 2), 0.05))
    sz(gedreht(schnitt_, m, x=x, y=y, z=z), s.mit(flecken=((krume, innen),)))
