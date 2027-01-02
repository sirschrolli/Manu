"""
Die Einzelheiten der Creeper je Gegend (2.0). Er hat sich entschieden (31.12.): Die Creeper behalten ihre normale Form und ihr normales Gesicht. Darum steht hier
KEIN Creeper: Es gibt nur eine graue Gliederpuppe als Maß (acht Kästen), an der die Einzelheiten hängen – Moos, Stacheln, Eiszapfen, Pilze, Kristalle … – und die Deckung,
in der er sich versteckt. Körper, Gesicht und Haut holt sich das Spiel beim Start aus dem Minecraft des Spielers (client/beast/CreeperHide) und legt sie um dieselben Knochen.

    python3 creeper.py schau AUS.jpg [ART…]          die Puppen mit ihren Einzelheiten, von vorn und von hinten
    python3 creeper.py deckung AUS.jpg [ART…]        die Verstecke

Knochen: huefte, taille, bauch, brust (je drei Bildpunkte des Leibs), kopf, vier Beine aus zwei Stücken. Maße in Bildpunkten: x links, y oben, z vorn.
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import (SEITE, V, Sdf, _v, bein, bogen, brocken, dicker, drehkoerper, ei, fetzen, flecken, gedreht, kapsel, kasten, kristall, kugel, laub, ohne, pilz, rau, rauschen, rippen,  # noqa: E402, F401
                    schnitt, stachel, stoff, strang, streifen, ueber, unter, vereint, walze, weich, wo, zapfen, zotteln, zweig)
from gestalt import Wesen  # noqa: E402

ARTEN: dict[str, tuple] = {}
TAU = 2 * math.pi
#: der Leib: Knochen, von, bis (Höhe)
WIRBEL = (("huefte", 6.0, 9.0), ("taille", 9.0, 12.0), ("bauch", 12.0, 15.0), ("brust", 15.0, 18.0))


def art(name: str, titel: str, haut: str):
    """{@code haut}: Farbe der Puppe in den Ansichten (nur ein Anhalt)."""
    def f(g):
        ARTEN[name] = (g, titel, haut)
        return g
    return f


class Puppe:
    """Das Maß: acht Kästen an ihren Knochen."""

    def __init__(self, name: str, farbe: str, weit=26, fein=0.5, gross=1.0):
        self.w = Wesen(name, weit=weit, fein=fein, verborgen=["tarnung"], stummel=True)
        grau = stoff(farbe, dunkel=0.2, hell=0.85, korn=0.4, zelle=1.0)
        self.k = {}
        eltern = None
        for n, y0, y1 in WIRBEL:
            self.k[n] = self.w.k(n, eltern, (0, y0, 0))
            self._kasten(self.k[n], (-4, y0, -2), (4, y1, 2), grau)
            eltern = n
        self.k["kopf"] = self.w.k("kopf", "brust", (0, 18, 0))
        self._kasten(self.k["kopf"], (-4, 18, -4), (4, 26, 4), grau)
        # Was in Augen und Maul glüht, liegt auf eigenen Knochen (im Spiel genau dort, wo sein Bild die dunklen Löcher hat; hier nur Anhaltspunkte)
        glut = stoff("#ffe04a", dunkel=0.7, hell=1.0, eigen=1.0)
        self.k["augen"] = self.w.k("augen", "kopf", (0, 23.0, 3.4))
        self.k["rachen"] = self.w.k("rachen", "kopf", (0, 20.0, 3.4))
        for s in (1, -1):
            self.k["augen"](kasten((s * 2.0, 23.0, 3.9), (0.6, 0.6, 0.3), 0.0), glut)
        self.k["rachen"](kasten((0, 20.0, 3.9), (0.8, 0.8, 0.3), 0.0), glut)
        self.k["augen"].puppe, self.k["rachen"].puppe = {0, 1}, {0}
        for s, q in SEITE:
            for v, r in (("v", 1), ("h", -1)):
                o, u = bein(self.w, "huefte", v + q, (2 * s, 6, 4 * r), (2 * s, 3, 4 * r), (2 * s, 0, 4 * r))
                x0, x1 = (0, 4) if s > 0 else (-4, 0)
                z0, z1 = (2, 6) if r > 0 else (-6, -2)
                self._kasten(o, (x0, 3, z0), (x1, 6, z1), grau)
                self._kasten(u, (x0, 0, z0), (x1, 3, z1), grau)
                self.k["o_" + v + q], self.k["u_" + v + q] = o, u

    @staticmethod
    def _kasten(sz, lo, hi, s) -> None:
        m = tuple((a + b) / 2 for a, b in zip(lo, hi))
        h = tuple((b - a) / 2 for a, b in zip(lo, hi))
        sz(kasten(m, h, 0.0), s)
        sz.puppe = {0}

    def __getitem__(self, n: str):
        return self.k[n]

    def neu(self, name: str, eltern: str | None, um, schwingt=None, verborgen=False):
        self.k[name] = self.w.k(name, eltern, um, schwingt)
        if verborgen:
            self.w.info["verborgen"].append(name)
        return self.k[name]

    def deckung(self, um=(0, 0, 0)):
        """Worin er sich versteckt."""
        self.k["tarnung"] = self.w.k("tarnung", None, um)
        return self.k["tarnung"]


# ------------------------------------------------------------------ Bausteine

KOPF = kasten((0, 22, 0), (4, 4, 4), 0.0)
LEIB = kasten((0, 12, 0), (4, 6, 2), 0.0)


def belag(form: Sdf, dick: float, zelle: float, ab: float, saat: int, *grenzen) -> Sdf:
    """Ein lückiger Belag, der auf dem Kasten liegt (die Haut ist bis zu 0,7 Bildpunkte erhaben: darunter bleibt nichts sichtbar)."""
    return fetzen(form, dick, zelle, ab, saat, *grenzen)


def ranke(sz, punkte, r, s, blatt=None, n=0, gross=0.9, saat=0) -> None:
    sz(strang(punkte, r, r * 0.8), s)
    if blatt is None:
        return
    rng = random.Random(saat)
    pts = [_v(p) for p in punkte]
    for i in range(n):
        t = (i + 0.6) / n * (len(pts) - 1)
        k = min(int(t), len(pts) - 2)
        m = pts[k] + (pts[k + 1] - pts[k]) * (t - k)
        laub(sz, tuple(float(m[j]) + rng.uniform(-0.5, 0.5) for j in range(3)), gross * rng.uniform(0.8, 1.2), (rng.uniform(-40, 60), rng.uniform(0, 360), rng.uniform(-40, 40)), blatt)


def bluete(sz, m, r, blatt, mitte, n=5, neig=(0, 0), auf=0.35) -> None:
    """Eine Blüte aus n Blättern."""
    f = lambda s: gedreht(s, m, x=neig[0], z=neig[1])  # noqa: E731
    for i in range(n):
        a = i / n * TAU
        p = (m[0] + math.cos(a) * r * 0.62, m[1] + r * auf, m[2] + math.sin(a) * r * 0.62)
        sz(f(gedreht(ei(p, (r * 0.55, r * 0.22, r * 0.36)), p, y=-math.degrees(a), z=20)), blatt)
    sz(f(kugel((m[0], m[1] + r * auf + 0.1, m[2]), r * 0.30)), mitte, wichtig=2)


def kelch(sz, m, r, ringe, mitte, neig=(0, 0)) -> None:
    """Eine große offene Blüte: Kränze spitzer Blätter ({@code ringe}: Zahl, Länge, wie steil, Stoff), in der Mitte Staubfäden."""
    f = lambda s: gedreht(s, m, x=neig[0], z=neig[1])  # noqa: E731
    for k, (n, lang, steil, s) in enumerate(ringe):
        for i in range(n):
            a = (i + 0.5 * (k % 2)) / n * TAU
            c, si, h = math.cos(a) * math.cos(steil), math.sin(a) * math.cos(steil), math.sin(steil)
            p, q = (m[0] + c * 0.3 * r, m[1] + 0.15 * r, m[2] + si * 0.3 * r), (m[0] + c * lang * r, m[1] + 0.1 * r + h * lang * r, m[2] + si * lang * r)
            sz(f(kapsel(p, q, 0.24 * r + 0.12, 0.10 * r + 0.10)), s if i % 2 else s.mit(hell=1.1))
    for i in range(5):
        a = i / 5 * TAU
        q = (m[0] + math.cos(a) * 0.24 * r, m[1] + 0.62 * r, m[2] + math.sin(a) * 0.24 * r)
        sz(f(kapsel(m, q, 0.16, 0.16)), mitte)
        sz(f(kugel(q, 0.30)), mitte, wichtig=2)


def buschig(sz, m, r, s, s2, saat, n=26, gross=1.6, unten=0.0) -> None:
    """Ein Laubballen: unruhige Kugel, ringsum Blätter."""
    x, y, z = m
    rx, ry, rz = r
    sz(schnitt(rau(ei(m, r), 1.1, (1.8, 1.8, 1.8), saat), ueber(unten)), s)
    rng = random.Random(saat)
    for i in range(n):
        u = 1 - 1.6 * (i + 0.5) / n
        q = math.sqrt(max(0.0, 1 - u * u))
        a = i * 2.39996
        p = (x + math.cos(a) * q * rx * 0.98, y + u * ry * 0.98, z + math.sin(a) * q * rz * 0.98)
        if p[1] < unten + 0.8:
            continue
        laub(sz, p, gross * rng.uniform(0.8, 1.2), (rng.uniform(-30, 70), math.degrees(-a) + 90 + rng.uniform(-40, 40), rng.uniform(-30, 30)), s2 if i % 3 else s.mit(hell=1.1))


def felsen(m, h, dreh=(0, 0, 0), r=0.5, saat=0, rund=0.6) -> Sdf:
    return brocken(m, h, dreh, r, saat, rund)


# ================================================================== Wald und Wiese: der normale Creeper, dazu ein wenig Grün

@art("wald", "Waldkriecher", "#5fae4c")
def _():
    p = Puppe("creeper_wald", "#5fae4c")
    moos = stoff("#6d9a34", dunkel=0.18, hell=0.92, korn=1.4, zelle=0.6, kuehl=150)
    efeu = stoff("#2f7f34", dunkel=0.14, hell=0.92, korn=0.4, kuehl=165)
    efeu2 = stoff("#6cc046", dunkel=0.24, hell=0.98, kuehl=140)
    stiel = stoff("#6b5230", dunkel=0.14, hell=0.85, kuehl=20)
    hut = stoff("#c8402c", dunkel=0.2, hell=0.98, glanz=0.4, kuehl=340)
    weiss = stoff("#f6edd8", dunkel=0.4, hell=1.0, kuehl=40)
    gras = stoff("#7cc244", dunkel=0.24, hell=1.0, kuehl=140)
    lila = stoff("#c78af0", dunkel=0.36, hell=1.0, kuehl=300)
    gelb = stoff("#ffd84a", dunkel=0.5, hell=1.0)
    k = p["kopf"]
    k(belag(KOPF, 1.0, 2.2, 0.50, 11, ueber(25.6), lambda q: -q[..., 0] * 0.9 - q[..., 2] * -0.7 - 0.4), moos)
    # ein Sprössling obenauf, ein Pilz an der Ecke
    zw = p.neu("zweig", "kopf", (-1.4, 26, 0.6), schwingt=(0.14, 0.84, 1.0))
    zw(strang([(-1.4, 25.8, 0.6), (-1.7, 28.0, 0.9), (-1.2, 29.6, 1.1)], 0.36, 0.26), stiel)
    for d, g in (((25, 60, 0), 1.35), ((-20, 200, 10), 1.25), ((10, 310, -15), 1.1)):
        laub(zw, (-1.3 + math.sin(math.radians(d[1])) * 1.1, 29.4 + g * 0.2, 1.1 + math.cos(math.radians(d[1])) * 1.1), g, (70 + d[0], d[1], d[2]), efeu2)
    pilz(k, 2.7, 25.9, -2.4, 1.35, 1.5, hut, weiss, (0, -10), weiss, None, 4)
    pilz(k, 1.0, 25.9, -3.0, 0.85, 0.9, hut, weiss, (0, 8), weiss, None, 6)
    # Efeu: vom Kopf über die Seite hinab
    ranke(k, [(4.2, 25.6, -1.0), (4.75, 23.0, -0.4), (4.75, 20.4, 0.8), (4.6, 18.4, 0.4)], 0.42, stiel, efeu, 6, 1.0, 3)
    ranke(p["brust"], [(4.4, 18.0, 0.2), (4.7, 16.6, 0.6), (4.6, 15.0, 1.4)], 0.4, stiel, efeu, 3, 0.95, 5)
    ranke(p["bauch"], [(4.6, 15.0, 1.4), (3.4, 13.4, 2.6), (1.6, 12.2, 2.7)], 0.4, stiel, efeu, 4, 0.95, 7)
    ranke(p["taille"], [(1.6, 12.0, 2.7), (-0.6, 10.8, 2.75), (-2.8, 9.4, 2.7)], 0.38, stiel, efeu2, 4, 0.85, 9)
    p["brust"](belag(LEIB, 1.0, 2.0, 0.52, 21, ueber(15.0), lambda q: q[..., 2] + 1.4), moos)
    p["huefte"](belag(LEIB, 0.95, 2.0, 0.60, 23, unter(9.0), lambda q: q[..., 2] + 0.6), moos)
    for i, (n, x, z) in enumerate((("vl", 3.9, 5.6), ("vr", -3.9, 5.2), ("hr", -4.2, -5.0), ("hl", 4.1, -4.4))):
        rng = random.Random(40 + i)
        for j in range(4):
            a = rng.uniform(-0.6, 0.6) + math.atan2(z, x)
            q = (x + math.cos(a) * 0.6 + rng.uniform(-0.8, 0.8), 0.0, z + math.sin(a) * 0.6 + rng.uniform(-0.8, 0.8))
            p["u_" + n](kapsel(q, (q[0] + math.cos(a) * 0.6, rng.uniform(1.6, 3.0), q[2] + math.sin(a) * 0.6), 0.34, 0.14), gras if j % 2 else efeu2)
    bluete(p["o_vr"], (-3.4, 6.0, 5.4), 1.2, lila, gelb, 5, (12, 14))
    # Deckung: ein Busch mit Beeren
    t = p.deckung()
    dunkelgruen = stoff("#3f8a34", dunkel=0.14, hell=0.92, korn=1.2, zelle=0.8, kuehl=165)
    hellgruen = stoff("#6cb440", dunkel=0.22, hell=1.0, korn=0.6, kuehl=140)
    buschig(t, (0, 6.0, 0), (8.6, 7.4, 8.4), dunkelgruen, hellgruen, 5, 46, 2.0)
    buschig(t, (4.4, 9.4, -2.6), (5.0, 4.4, 5.0), hellgruen, dunkelgruen, 8, 22, 1.7)
    buschig(t, (-4.6, 8.0, 3.0), (4.6, 4.2, 4.6), hellgruen, dunkelgruen, 13, 20, 1.7)
    rot = stoff("#e0344a", dunkel=0.3, hell=1.0, glanz=0.8, kuehl=340)
    rng = random.Random(3)
    for i in range(13):
        a, u = rng.uniform(0, TAU), rng.uniform(0.15, 0.8)
        q = math.sqrt(1 - u * u)
        t(kugel((math.cos(a) * q * 9.0, 6.0 + u * 7.8, math.sin(a) * q * 8.8), 0.62), rot, wichtig=2)
    return p.w


# ================================================================== Wüste: Stacheln, eine Blüte, Sand an den Füßen

@art("wueste", "Wüstenkriecher", "#d8b878")
def _():
    p = Puppe("creeper_wueste", "#d8b878")
    dorn = stoff("#fbf2d2", dunkel=0.5, hell=1.0, kuehl=40)
    spitze = stoff("#b0713a", dunkel=0.24, hell=0.95, kuehl=20)
    kaktus = stoff("#5a9a44", dunkel=0.18, hell=0.94, korn=0.5, zelle=0.7, kuehl=165)
    pink = stoff("#f0508e", dunkel=0.32, hell=1.0, kuehl=330)
    pink2 = stoff("#ff9cc0", dunkel=0.42, hell=1.0, kuehl=330)
    gelb = stoff("#ffd84a", dunkel=0.5, hell=1.0)
    frucht = stoff("#c43246", dunkel=0.22, hell=0.96, glanz=0.5, kuehl=340)
    sand = stoff("#dcbc7c", dunkel=0.3, hell=0.98, korn=1.2, zelle=0.6, kuehl=30)
    rng = random.Random(6)

    def dornen(sz, m, n, lang=2.0):
        """Ein Büschel Stacheln."""
        n = _v(n)
        for i in range(3):
            d = n + _v((rng.uniform(-0.55, 0.55), rng.uniform(-0.35, 0.55), rng.uniform(-0.55, 0.55)))
            d = d / np.linalg.norm(d)
            l = lang * rng.uniform(0.75, 1.15)
            a = _v(m)
            sz(kapsel(tuple(a), tuple(a + d * l), 0.26, 0.12), dorn.mit(flecken=(wo(lambda q, nn, a=a, l=l: np.linalg.norm(q - a, axis=-1) > l * 0.72, spitze),)))

    k = p["kopf"]
    for x, y, z, n in ((4, 25, 3.4, (1, 0.5, 0.4)), (4, 22, -0.4, (1, 0, 0)), (4, 19.4, 2.6, (1, -0.2, 0.3)), (4, 24.4, -3.0, (1, 0.4, -0.5)), (4, 19.8, -3.2, (1, 0, -0.5)), (-4, 25, 2.4, (-1, 0.5, 0.3)),
                       (-4, 21.8, 0.6, (-1, 0, 0)), (-4, 19.2, 3.0, (-1, -0.2, 0.4)), (-4, 24.6, -2.6, (-1, 0.4, -0.4)), (-4, 20.0, -3.4, (-1, 0, -0.5)), (2.4, 24.6, -4, (0.3, 0.3, -1)),
                       (-2.0, 23.0, -4, (-0.2, 0, -1)), (1.2, 20.4, -4, (0, 0, -1)), (-1.8, 26, -1.4, (-0.3, 1, -0.2)), (2.8, 26, -2.0, (0.5, 1, -0.4)), (-2.8, 26, 2.4, (-0.5, 1, 0.4))):
        dornen(k, (x, y, z), n)
    # Blüte und Knospe auf dem Kopf
    kelch(k, (0.9, 25.9, 0.6), 2.6, ((9, 1.15, 0.42, pink), (7, 0.98, 0.85, pink2)), gelb, (6, -9))
    k(kapsel((-2.5, 25.8, -1.6), (-2.8, 27.1, -1.8), 0.85, 0.45), pink)
    k(kapsel((-2.5, 25.6, -1.6), (-2.6, 26.3, -1.7), 0.95, 0.85), kaktus)
    for n, y0 in (("brust", 16.4), ("bauch", 13.4), ("taille", 10.4), ("huefte", 7.6)):
        for s in (1, -1):
            dornen(p[n], (s * 4, y0 + rng.uniform(-0.4, 0.4), rng.uniform(-1.4, 1.4)), (s, 0.1, 0), 1.7)
        dornen(p[n], (rng.uniform(-2.8, 2.8), y0, -2), (0, 0.1, -1), 1.8)
    dornen(p["brust"], (-2.9, 16.2, 2), (-0.3, 0.2, 1), 1.4)
    dornen(p["huefte"], (2.9, 7.6, 2), (0.3, 0, 1), 1.4)
    # zwei Kaktusohren am Rücken, eines mit Frucht
    b = p["bauch"]
    b(rippen(ei((-2.0, 15.2, -3.6), (1.9, 2.5, 1.5)), (-2.0, 15.2, -3.6), 7, 0.25), kaktus)
    b(rippen(ei((-0.4, 17.6, -4.3), (1.4, 1.8, 1.2)), (-0.4, 17.6, -4.3), 7, 0.2), kaktus)
    b(ei((-0.2, 19.5, -4.4), (0.8, 1.0, 0.8)), frucht)
    for m in ((-3.4, 15.8, -4.2), (-1.6, 16.6, -5.0), (-2.4, 14.0, -5.0), (0.6, 18.0, -5.2)):
        dornen(b, m, (rng.uniform(-0.4, 0.4), 0.3, -1), 1.1)
    for n, x, z in (("vl", 2, 4), ("vr", -2, 4), ("hl", 2, -4), ("hr", -2, -4)):
        p["u_" + n](schnitt(rau(ei((x, 0, z), (2.9, 1.5, 2.9)), 0.5, (1.0, 1.0, 1.0), 3), ueber(0.0)), sand)
        dornen(p["o_" + n], (x + math.copysign(2, x), 4.4, z), (math.copysign(1, x), 0.2, 0), 1.3)
    # Deckung: ein dreiarmiger Kaktus
    t = p.deckung()
    ka = stoff("#5c9c48", dunkel=0.16, hell=0.95, korn=0.5, zelle=0.7, kuehl=165)
    t(rippen(weich(0.8, kapsel((0, 2, 0), (0, 14.4, 0), 5.4, 5.0)), (0, 8, 0), 11, 0.75), ka)
    t(rippen(kapsel((8.4, 7.6, 0.6), (8.6, 13.0, 0.6), 2.5, 2.2), (8.5, 10, 0.6), 8, 0.4), ka)
    t(weich(0.6, kapsel((4.4, 7.4, 0.2), (8.2, 7.0, 0.6), 1.9)), ka)
    t(rippen(kapsel((-8.0, 9.6, -0.8), (-8.2, 15.4, -0.8), 2.3, 2.0), (-8.1, 12, -0.8), 8, 0.4), ka)
    t(weich(0.6, kapsel((-4.4, 9.2, -0.4), (-7.8, 8.8, -0.8), 1.8)), ka)
    t(schnitt(rau(ei((0, 0, 0), (8.0, 1.8, 7.6)), 0.6, (1.2, 1.2, 1.2), 8), ueber(0.0)), sand)
    for m, q in (((0.3, 19.2, 0.2), 2.8), ((8.6, 15.0, 0.6), 1.9)):
        kelch(t, m, q, ((9, 1.15, 0.42, pink), (7, 0.98, 0.85, pink2)), gelb, (0, 6))
    for i in range(46):
        u, a = rng.uniform(1.5, 17.0), rng.uniform(0, TAU)
        r = 5.0 if u < 15 else 4.0
        q = (math.cos(a) * r, u, math.sin(a) * r)
        dornen(t, q, (math.cos(a), 0.15, math.sin(a)), 1.5)
    return p.w


# ================================================================== Schnee: Schneemütze, Eiszapfen, Eiskristalle

@art("schnee", "Schneekriecher", "#d4e4ee")
def _():
    p = Puppe("creeper_schnee", "#bcd4e4")
    schnee_ = stoff("#f6fafe", dunkel=0.55, hell=1.0, korn=0.4, zelle=0.8, kuehl=250, bunt_dunkel=1.6)
    eis = stoff("#86cdf2", dunkel=0.32, hell=1.0, glanz=1.0, kuehl=240, bunt_dunkel=1.5)
    eis2 = stoff("#b6e8fc", dunkel=0.42, hell=1.0, glanz=1.0, kuehl=235)
    k = p["kopf"]
    haube = weich(0.8, kasten((0, 26.4, 0), (3.6, 0.5, 3.6), 1.0), ei((-0.6, 27.2, -0.4), (3.4, 1.7, 3.2)), kasten((0, 25.9, 0), (4.5, 0.35, 4.5), 0.5))
    k(rau(haube, 0.4, (1.7, 1.7, 1.7), 4), schnee_)
    rng = random.Random(7)
    for i in range(22):                                                             # Zapfen und Schneenasen am Rand – vorn nur über den Augen ganz kurze
        a = i / 22 * 4
        s, u = int(a), a % 1 * 9 - 4.5
        x, z = ((u, 4.55), (4.55, -u), (-u, -4.55), (-4.55, u))[s]
        lang = rng.uniform(1.6, 5.2) * (0.42 if s == 0 else 1.0)
        k(zapfen(x, 25.9, z, lang, rng.uniform(0.42, 0.75)), eis if i % 3 else eis2)
        if i % 2:
            k(ei((x, 25.6, z), (0.95, 0.75, 0.6)), schnee_)
    for x, l in ((-3.4, 2.4), (-2.1, 3.6), (-0.6, 1.9), (1.0, 3.0), (2.5, 2.2), (3.5, 3.8)):       # am Kinn
        k(zapfen(x, 18.2, 4.0 - (0.2 if l > 3 else 0), l * 0.8, 0.5), eis2 if l > 2.3 else eis)
    # Eiskristalle auf dem Rücken
    b = p["bauch"]
    for m, d, l, r in (((-1.4, 14.0, -2.0), (-0.35, 0.75, -0.8), 6.0, 1.1), ((1.2, 13.4, -2.0), (0.4, 0.55, -0.9), 4.8, 0.95), ((0.2, 15.4, -2.0), (0.1, 1.0, -0.6), 4.6, 0.85), ((2.8, 15.6, -1.8), (0.8, 0.8, -0.5), 3.4, 0.7),
                       ((-3.0, 12.8, -1.9), (-0.9, 0.4, -0.6), 3.2, 0.7)):
        b(kristall(m, d, l, r), eis if r < 1 else eis2)
    b(schnitt(rau(ei((0, 14.6, -2.4), (3.2, 1.5, 1.4)), 0.4, (1, 1, 1), 5), lambda q: q[..., 2] + 1.9), schnee_)
    for n in ("brust", "taille"):
        y = 15.4 if n == "brust" else 9.6
        for s in (1, -1):
            p[n](zapfen(s * 4.4, y + 1.6, rng.uniform(-1.2, 1.2), rng.uniform(1.8, 3.0), 0.5), eis)
    for x, l in ((-3.2, 2.0), (-1.0, 1.4), (1.4, 2.2), (3.2, 1.6)):
        p["huefte"](zapfen(x, 6.4, 2.3, l, 0.5), eis2)
    for n, x, z in (("vl", 2, 4), ("vr", -2, 4), ("hl", 2, -4), ("hr", -2, -4)):
        p["u_" + n](schnitt(rau(kasten((x, 0.9, z), (2.4, 0.9, 2.4), 0.8), 0.4, (1.2, 1.2, 1.2), int(x + z)), ueber(0.0)), schnee_)
        p["o_" + n](schnitt(rau(ei((x, 6.0, z + math.copysign(0.8, z)), (2.3, 1.0, 1.6)), 0.3, (1, 1, 1), 6), ueber(5.4)), schnee_)
    # Deckung: ein Schneehaufen, aus dem ein paar Eiszacken schauen
    t = p.deckung()
    t(schnitt(rau(weich(3.0, ei((0, 1.5, 0), (10.6, 8.6, 10.0)), ei((-3.6, 5.0, 2.0), (5.0, 5.4, 5.0)), ei((4.2, 3.4, -2.6), (6.0, 5.8, 5.6))), 0.7, (2.6, 2.0, 2.6), 9), ueber(0.0)), schnee_)
    for m, d, l, r in (((5.6, 6.2, -3.4), (0.5, 1, -0.3), 5.6, 1.1), ((3.4, 7.6, -4.2), (-0.1, 1, -0.4), 4.0, 0.9), ((-6.6, 4.6, 4.4), (-0.6, 1, 0.4), 4.0, 0.9)):
        t(kristall(m, d, l, r), eis)
    return p.w


# ================================================================== Höhle: Leuchtpilze, Wurzelfäden, Flechten

@art("hoehle", "Höhlenkriecher", "#6f8288")
def _():
    p = Puppe("creeper_hoehle", "#6f8288")
    kappe = stoff("#2a5f74", dunkel=0.12, hell=0.86, glanz=0.5, korn=0.7, zelle=0.9, kuehl=245, bunt_dunkel=1.4)
    licht = stoff("#7af6ea", dunkel=0.65, hell=1.0, eigen=1.0)
    lamelle = stoff("#3cd0d6", dunkel=0.3, hell=1.0, eigen=0.75)
    stiel = stoff("#d6d2e2", dunkel=0.36, hell=1.0, kuehl=285)
    faden = stoff("#cfc9da", dunkel=0.36, hell=1.0, kuehl=285)
    flechte = stoff("#4fa89a", dunkel=0.2, hell=0.95, korn=1.2, zelle=0.6, kuehl=200)
    stein = stoff("#6c727a", dunkel=0.14, hell=0.9, korn=0.9, zelle=0.8, kuehl=255)
    k = p["kopf"]
    hub = lambda sz, x, y, z, r, h, n=(0, 0), s=0: pilz(sz, x, y, z, r, h, kappe, stiel, n, licht, lamelle, s)  # noqa: E731
    hub(k, -1.7, 25.8, -0.6, 2.9, 3.4, (0, 6), 3)
    hub(k, 1.9, 25.8, 1.0, 1.8, 2.0, (-4, -12), 5)
    hub(k, 1.6, 25.8, -2.6, 1.35, 1.2, (8, -10), 7)
    hub(k, 4.0, 22.6, -1.6, 1.5, 1.0, (0, -62), 9)
    hub(k, 4.0, 20.2, 0.6, 1.0, 0.8, (0, -66), 11)
    k(belag(KOPF, 0.95, 2.2, 0.60, 14, lambda q: q[..., 2] - 2.0), flechte)
    for i, (x, z, l) in enumerate(((-4.3, 2.8, 4.6), (-4.4, 0.4, 3.0), (-4.3, -2.6, 5.4), (-2.4, -4.4, 4.0), (0.4, -4.4, 5.6), (3.0, -4.4, 3.6))):     # Pilzfäden hängen vom Rand
        f = p.neu(f"faden{i}", "kopf", (x, 18.6, z), schwingt=(0.10, 0.86, 1.0))
        f(strang([(x, 18.8, z), (x * 1.02, 18.6 - l * 0.5, z * 1.02), (x, 18.6 - l, z)], 0.28, 0.2), faden)
        f(kugel((x, 18.4 - l, z), 0.5), licht, wichtig=2)
    b = p["bauch"]
    hub(b, -1.6, 13.4, -2.0, 1.9, 1.8, (-64, 0), 13)
    hub(p["brust"], 1.7, 16.2, -2.0, 1.4, 1.2, (-58, 0), 15)
    hub(p["taille"], 1.6, 10.0, -2.0, 1.2, 1.0, (-66, 0), 17)
    hub(p["huefte"], -4.0, 7.4, 0.2, 1.1, 0.9, (0, 64), 19)
    p["brust"](belag(LEIB, 0.95, 2.0, 0.60, 24, ueber(15.0), lambda q: q[..., 2] - 0.6), flechte)
    p["taille"](belag(LEIB, 0.95, 2.0, 0.64, 26, ueber(9.0), unter(12.0)), flechte)
    for n, x, z in (("vl", 3.6, 5.6), ("hr", -3.6, -5.6), ("vr", -3.9, 3.0)):
        hub(p["u_" + n], x, 0.0, z, 1.0, 1.5, (0, 0), 21)
        hub(p["u_" + n], x - 1.4 * math.copysign(1, x), 0.0, z + 0.5 * math.copysign(1, z), 0.65, 0.9, (0, 0), 23)
    # Deckung: eine Gruppe großer Pilze auf Geröll
    t = p.deckung()
    t(schnitt(felsen((0, 1.0, 0), (7.4, 2.6, 6.8), (4, 20, 3), 0.7, 5, 2.0), ueber(0.0)), stein.mit(flecken=(flecken(2.4, 0.58, flechte, 4, lambda q, n: n[..., 1] > 0.2),)))
    hub(t, 0.6, 2.4, 0.2, 7.4, 9.6, (0, 3), 31)
    hub(t, -6.4, 1.6, 3.2, 3.8, 4.8, (6, 12), 33)
    hub(t, 6.6, 1.4, -2.8, 3.2, 3.6, (-8, -12), 35)
    hub(t, 4.0, 1.4, 6.0, 2.2, 2.4, (14, -4), 37)
    hub(t, -4.0, 1.4, -6.2, 2.4, 3.0, (-14, 6), 39)
    return p.w


# ================================================================== Dschungel: Blätterkragen, Lianen, eine Orchidee, Sprengsamen auf dem Rücken

@art("dschungel", "Dschungelkriecher", "#3f8f38")
def _():
    p = Puppe("creeper_dschungel", "#3f8f38")
    blatt = stoff("#2f8a3a", dunkel=0.14, hell=0.94, korn=0.4, zelle=0.9, kuehl=170, glanz=0.4)
    hell = stoff("#8ed040", dunkel=0.26, hell=1.0, korn=0.4, zelle=0.8, kuehl=130, glanz=0.4)
    liane = stoff("#6f8a34", dunkel=0.16, hell=0.9, kuehl=130)
    samen = stoff("#f58426", dunkel=0.26, hell=1.0, eigen=0.34, glanz=0.9, kuehl=10)
    huelle = stoff("#b04e16", dunkel=0.2, hell=0.94, kuehl=0)
    pink = stoff("#f06ac0", dunkel=0.32, hell=1.0, kuehl=320)
    lila = stoff("#9a44c0", dunkel=0.22, hell=0.98, kuehl=300)
    gelb = stoff("#fff06a", dunkel=0.5, hell=1.0)
    k = p["kopf"]

    def wedel(sz, a, r0, y0, lang, breit, fall, s, rippe):
        """Ein großes Blatt, das vom Hals nach außen wächst und sich neigt."""
        c, si = math.cos(a), math.sin(a)
        n = 5
        pts = [(c * (r0 + lang * t), y0 + math.sin(t * 2.4) * 1.5 - fall * t * t, si * (r0 + lang * t)) for t in [i / n for i in range(n + 1)]]
        for i in range(n):
            u = (i + 0.5) / n
            b = breit * math.sin(math.pi * (0.18 + 0.78 * u)) + 0.3
            m = tuple((pts[i][j] + pts[i + 1][j]) / 2 for j in range(3))
            neig = math.degrees(math.atan2(pts[i + 1][1] - pts[i][1], lang / n))
            sz(gedreht(gedreht(kasten(m, (lang / n * 0.62, 0.24, b), 0.2), m, z=neig), m, y=-math.degrees(a)), s)
        sz(strang(pts, 0.3, 0.2), rippe)

    # Kragen: Blätter zwischen Kopf und Leib, vorn kürzer
    for i in range(9):
        a = i / 9 * TAU + 0.2
        vorn = max(0.0, math.sin(a))
        wedel(p["brust"], a, 2.6, 17.3, 5.4 - 1.4 * vorn, 1.6, 3.4 + 0.8 * vorn, blatt if i % 2 else hell, hell if i % 2 else blatt)
    for i in range(6):                                                              # Schopf auf dem Kopf
        a = i / 6 * TAU + 0.5
        wedel(k, a, 0.4, 26.2, 4.6, 1.25, 1.6, hell if i % 2 else blatt, blatt if i % 2 else hell)
    bluete(k, (3.0, 25.6, 2.4), 1.9, pink, gelb, 5, (20, -24), 0.4)
    bluete(k, (-2.6, 26.0, -2.4), 1.5, lila, gelb, 5, (-16, 14), 0.4)
    for i, (x, z, l) in enumerate(((4.4, -2.0, 7.4), (-4.4, 1.4, 5.8), (-3.6, -4.4, 8.0), (1.6, -4.5, 6.4))):
        f = p.neu(f"liane{i}", "kopf", (x, 24.6, z), schwingt=(0.08, 0.88, 1.0))
        pts = [(x * 0.96, 25.4, z * 0.96), (x * 1.06, 24.6 - l * 0.4, z * 1.06), (x * 1.02, 24.6 - l, z * 1.02)]
        ranke(f, pts, 0.34, liane, blatt if i % 2 else hell, 5, 0.95, 50 + i)
    # die Sprengsamen: drei Kapseln am Rücken
    for i, (n, x, y, z) in enumerate((("brust", -1.8, 15.8, -3.2), ("bauch", 1.9, 13.6, -3.3), ("taille", -1.6, 10.6, -3.1))):
        s = p.neu(f"kapsel{i + 1}", n, (x, y + 1.2, -2.0))
        s(rippen(ei((x, y, z), (1.75, 1.95, 1.6)), (x, y, z), 6, 0.3), samen.mit(flecken=(wo(lambda q, nn, y=y: q[..., 1] > y + 1.0, huelle),)))
        s(kapsel((x, y + 1.6, z + 0.3), (x, y + 2.4, z + 1.2), 0.4, 0.3), liane)
        laub(s, (x + 0.9, y + 1.9, z), 1.0, (50, 90, 0), hell)
        laub(s, (x - 0.9, y + 1.9, z), 1.0, (50, 270, 0), hell)
    ranke(p["huefte"], [(-4.4, 9.0, 1.4), (-2.0, 7.4, 2.6), (1.0, 7.8, 2.7), (4.3, 6.8, 1.6)], 0.36, liane, hell, 5, 0.9, 71)
    for n, x, z in (("vl", 3.8, 5.4), ("hr", -3.8, -5.4), ("hl", 3.8, -5.0), ("vr", -3.6, 5.8)):
        for j in range(3):
            a = math.atan2(z, x) + (j - 1) * 0.7
            wedel(p["u_" + n], a, 5.4, 0.7, 2.6, 0.8, 0.8, blatt if j % 2 else hell, hell)
    # Deckung: eine große Blattrosette
    t = p.deckung()
    for ring, (n, y, lang, breit, fall) in enumerate(((9, 9.6, 11.0, 3.0, 9.0), (8, 12.0, 9.4, 2.8, 5.4), (6, 14.0, 6.6, 2.3, 1.2))):
        for i in range(n):
            wedel(t, (i + ring * 0.5) / n * TAU, 0.8, y, lang, breit, fall, blatt if (i + ring) % 2 else hell, hell if (i + ring) % 2 else blatt)
    t(schnitt(rau(ei((0, 5.0, 0), (6.4, 6.6, 6.2)), 0.9, (1.6, 1.6, 1.6), 3), ueber(0.0)), blatt)
    kelch(t, (0, 14.6, 0), 3.2, ((8, 1.2, 0.35, pink), (6, 0.95, 0.9, pink.mit(hell=1.2))), gelb, (8, 6))
    return p.w


# ================================================================== Sumpf: Seerose, Algen, Gasblasen, Schilf

@art("sumpf", "Sumpfkriecher", "#75773a")
def _():
    p = Puppe("creeper_sumpf", "#75773a")
    rose = stoff("#3f8f3e", dunkel=0.17, hell=0.94, korn=0.4, kuehl=160, glanz=0.4)
    rand = stoff("#8cc04a", dunkel=0.28, hell=1.0, kuehl=130)
    alge = stoff("#5a7a2e", dunkel=0.14, hell=0.9, glanz=0.6, korn=0.6, zelle=0.8, kuehl=150, muster=streifen((0.6, 3.0, 0.6), 1.2, 4))
    gas = stoff("#bcd63e", dunkel=0.26, hell=1.0, eigen=0.30, glanz=1.0, kuehl=120)
    schlamm = stoff("#4c3b26", dunkel=0.1, hell=0.72, glanz=0.9, korn=0.6, zelle=0.9, kuehl=30)
    rohr = stoff("#6b4526", dunkel=0.14, hell=0.84, korn=0.5, zelle=0.5)
    halm = stoff("#93a84c", dunkel=0.24, hell=0.98)
    rosa = stoff("#f8b0d0", dunkel=0.45, hell=1.0, kuehl=320)
    weiss = stoff("#fdeef5", dunkel=0.55, hell=1.0, kuehl=320)
    gelb = stoff("#ffd84a", dunkel=0.5, hell=1.0)
    k = p["kopf"]
    teller = lambda m, r, n=(0, 0): gedreht(ohne(walze(m, r, 0.3, 0.15), gedreht(kasten((m[0] + r, m[1], m[2]), (r * 0.9, 2, 0.35), 0.0), m, y=25)), m, x=n[0], z=n[1])  # noqa: E731
    k(teller((-0.8, 26.6, -0.4), 4.4, (4, -7)), rose.mit(flecken=(wo(lambda q, n: np.hypot(q[..., 0] + 0.8, q[..., 2] + 0.4) > 3.9, rand),)))
    kelch(k, (-1.4, 26.8, 0.6), 1.75, ((8, 1.2, 0.4, rosa), (6, 0.95, 0.95, weiss)), gelb, (4, -7))
    rng = random.Random(9)
    for i, (x, z, l) in enumerate(((4.4, 1.8, 6.0), (4.4, -1.6, 7.6), (-4.4, 0.4, 5.4), (-4.4, -2.8, 8.0), (-1.6, -4.4, 6.6), (2.0, -4.4, 8.4))):        # Algen, die vom Kopf hängen
        f = p.neu(f"alge{i}", "kopf", (x, 24.0, z), schwingt=(0.07, 0.88, 1.0))
        q = (0, 1) if abs(x) > 4 else (1, 0)
        for j in (-1, 0, 1):
            a = (x * 0.98 + q[0] * j * 0.8, 24.8 - abs(j) * 0.5, z * 0.98 + q[1] * j * 0.8)
            f(strang([a, (a[0] * 1.05, 24.0 - l * 0.45, a[2] * 1.05), (a[0] * 1.02, 24.0 - l + abs(j) * 1.3, a[2] * 1.02)], 0.55, 0.28), alge)
    # Gasblasen am Rücken, einzeln, damit sie pulsieren können
    for i, (n, x, y, z, r) in enumerate((("brust", -1.7, 16.2, -2.6, 1.9), ("bauch", 1.8, 14.0, -2.7, 2.2), ("bauch", -2.4, 12.8, -2.5, 1.5), ("taille", 0.2, 10.6, -2.6, 1.7), ("huefte", 2.6, 8.0, -2.4, 1.2)), 1):
        b = p.neu(f"blase{i}", n, (x, y, -2.0))
        b(kugel((x, y, z), r), gas.mit(flecken=(wo(lambda q, nn, m=(x - r * 0.4, y + r * 0.5, z - r * 0.5), r=r: np.linalg.norm(q - _v(m), axis=-1) < r * 0.5, stoff("#f6ffa0", dunkel=0.6, hell=1.0, eigen=0.6)),)))
        b(schnitt(rau(ei((x, y, -2.0), (r * 1.15, r * 1.15, 0.9)), 0.3, (0.8, 0.8, 0.8), i), lambda q: q[..., 2] + 1.8), schlamm)
    sch = p.neu("schilf", "kopf", (1.6, 26, -2.4), schwingt=(0.10, 0.86, 1.0))       # Schilf, das ihm hinten aus dem Kopf wächst
    for x, z, h, n in ((2.0, -2.8, 8.0, 5), (3.1, -1.9, 5.8, 12), (0.4, -3.3, 6.4, -4)):
        o = (x + n * 0.14, 26.0 + h, z - 0.4)
        sch(strang([(x, 25.8, z), ((x + o[0]) / 2 - 0.1, 26 + h * 0.5, z - 0.1), o], 0.32, 0.24), halm)
        sch(gedreht(kapsel((o[0], o[1] - 2.7, o[2]), (o[0], o[1] - 0.5, o[2]), 0.78), o, z=-n * 0.6), rohr)
        sch(kapsel((o[0], o[1], o[2]), (o[0] + n * 0.03, o[1] + 1.0, o[2]), 0.24, 0.16), halm)
    for x, z, h, n in ((1.2, -2.2, 5.0, -16), (2.6, -3.2, 5.4, 20)):                  # zwei schmale Blätter dazu
        sch(strang([(x, 25.8, z), (x + n * 0.05, 26 + h * 0.6, z - 0.3), (x + n * 0.14, 26 + h, z - 0.8)], 0.42, 0.18), rose)
    for n, x, z in (("vl", 2, 4), ("vr", -2, 4), ("hl", 2, -4), ("hr", -2, -4)):
        p["u_" + n](schnitt(rau(kasten((x, 0.8, z), (2.5, 1.3, 2.5), 0.7), 0.6, (1.3, 1.0, 1.3), int(x + z * 2)), ueber(0.0)), schlamm)
        for j in range(3):
            a = rng.uniform(0, TAU)
            p["u_" + n](zapfen(x + math.cos(a) * 2.3, 3.4, z + math.sin(a) * 2.3, 2.0, 0.55), schlamm)
    p["huefte"](belag(LEIB, 1.0, 1.8, 0.5, 33, unter(8.2)), schlamm)
    # Deckung: ein Schlammhügel mit Seerosen und Schilf
    t = p.deckung()
    t(schnitt(rau(weich(2.4, ei((0, 0.5, 0), (11.0, 8.2, 10.4)), ei((3.4, 4.2, -2.4), (5.4, 5.2, 5.4))), 0.8, (2.4, 1.8, 2.4), 7), ueber(0.0)), schlamm.mit(flecken=(flecken(3.0, 0.60, alge, 6, lambda q, n: n[..., 1] > 0.3),)))
    t(teller((-4.0, 7.8, 3.6), 4.2, (20, 24)), rose)
    t(teller((4.8, 9.6, -1.0), 3.4, (-6, -18)), rose.mit(hell=1.1))
    kelch(t, (4.6, 9.8, -1.2), 2.2, ((8, 1.2, 0.4, rosa), (6, 0.95, 0.95, weiss)), gelb, (-6, -18))
    for x, z, h, n in ((-6.0, -4.0, 14.0, -6), (-4.2, -5.6, 17.0, 2), (-7.6, -1.6, 11.0, -12), (7.0, 3.6, 12.0, 9)):
        o = (x + n * 0.3, h, z)
        t(kapsel((x, 2.0, z), o, 0.42, 0.34), halm)
        t(kapsel((o[0], h - 3.2, z), (o[0], h - 0.4, z), 1.05), rohr)
    for i in range(6):
        a = i / 6 * TAU + 0.4
        t(kugel((math.cos(a) * 9.6, 1.0, math.sin(a) * 9.0), 1.3), gas)
    return p.w


# ================================================================== Küste: Koralle, Muscheln, Seestern, Tangarm

@art("kueste", "Küstenkriecher", "#4f9a9a")
def _():
    p = Puppe("creeper_kueste", "#4f9a9a")
    koralle = stoff("#ff6b5e", dunkel=0.3, hell=1.0, korn=0.7, zelle=0.6, kuehl=340)
    koralle2 = stoff("#ff9ad0", dunkel=0.36, hell=1.0, korn=0.7, zelle=0.6, kuehl=320)
    koralle3 = stoff("#ffc04a", dunkel=0.36, hell=1.0, korn=0.7, zelle=0.6, kuehl=30)
    tang = stoff("#4a7a3a", dunkel=0.12, hell=0.9, glanz=0.6, korn=0.6, zelle=0.8, kuehl=185, muster=streifen((0.6, 3.6, 0.6), 1.3, 6))
    tang2 = stoff("#8a8a34", dunkel=0.18, hell=0.94, glanz=0.6, korn=0.5, zelle=0.8, kuehl=130)
    muschel = stoff("#ecd8b8", dunkel=0.32, hell=1.0, glanz=0.4, kuehl=30)
    streif = stoff("#b8744e", dunkel=0.26, hell=0.96, glanz=0.4, kuehl=10)
    innen = stoff("#f6aea6", dunkel=0.34, hell=1.0, glanz=0.9, kuehl=350)
    pocke = stoff("#e4e2d8", dunkel=0.32, hell=1.0, kuehl=230)
    dunkel = stoff("#16323a", dunkel=0.08, hell=0.4, kuehl=220)
    stern = stoff("#ffab3a", dunkel=0.34, hell=1.0, korn=0.6, zelle=0.5, kuehl=20)
    sand = stoff("#e2cc98", dunkel=0.34, hell=1.0, korn=1.1, zelle=0.6, kuehl=30)
    k = p["kopf"]

    def ast(sz, pts, r, s, aeste=()):
        sz(strang(pts, r, r * 0.75), s)
        sz(kugel(pts[-1], r * 0.95), s.mit(hell=1.12))
        for i, d in aeste:
            a = pts[i]
            b = tuple(a[j] + d[j] for j in range(3))
            sz(strang([a, tuple((a[j] + b[j]) / 2 + (0.3 if j == 1 else 0) for j in range(3)), b], r * 0.8, r * 0.6), s)
            sz(kugel(b, r * 0.8), s.mit(hell=1.12))

    ast(k, [(-1.8, 25.8, -0.8), (-2.2, 28.0, -1.0), (-1.8, 30.4, -1.4)], 0.85, koralle, ((1, (-2.0, 1.6, 0.6)), (1, (1.8, 1.4, -0.6)), (2, (1.2, 1.4, 1.0))))
    ast(k, [(1.8, 25.8, 1.2), (2.0, 27.2, 1.4), (2.6, 28.6, 1.6)], 0.7, koralle2, ((1, (-1.2, 1.4, 0.8)), (1, (0.6, 1.6, -1.2))))
    ast(k, [(1.6, 25.8, -2.6), (1.4, 27.0, -3.0)], 0.75, koralle3, ((0, (1.6, 1.2, 0.2)), (0, (-1.4, 1.0, -0.6))))

    def schnecke(sz, m, r, dreh):
        """Ein kleines Schneckenhaus."""
        for i in range(16):
            t = i / 15
            a = TAU * 1.9 * t
            q = (m[0] + math.cos(a) * r * 0.55 * (1 - t), m[1] + r * 1.5 * t, m[2] + math.sin(a) * r * 0.55 * (1 - t))
            sz(gedreht(kugel(q, r * (1 - t) * 0.72 + 0.2), m, *dreh), muschel if i % 3 else streif)

    schnecke(k, (4.2, 20.8, -1.2), 1.9, (0, 0, -80))
    for x, y, z, r in ((-4.0, 23.6, 1.8, 1.0), (-4.0, 21.8, 2.6, 0.7), (-4.0, 22.2, 0.6, 0.8), (-4.0, 19.8, 1.2, 0.9), (2.6, 23.4, -4.0, 0.9), (1.0, 22.4, -4.0, 0.7), (-1.6, 20.0, -4.0, 1.0), (4.0, 24.2, 2.4, 0.8)):          # Seepocken
        d = _v((math.copysign(1, x), 0, 0)) if abs(x) >= 4 else _v((0, 0, -1.0))
        a, b = _v((x, y, z)), _v((x, y, z)) + d * 1.25
        k(ohne(kapsel(tuple(a), tuple(b), r, r * 0.6), kugel(tuple(b + d * 0.35), r * 0.5)), pocke.mit(flecken=(wo(lambda q, n, b=b, r=r: np.linalg.norm(q - b, axis=-1) < r * 0.5, dunkel),)))
    for i, (x, z, l) in enumerate(((-4.4, -2.2, 7.6), (-3.0, -4.4, 6.0), (0.2, -4.5, 8.4), (3.6, -4.4, 6.8), (4.4, 2.2, 5.2))):       # Tang als Haar
        f = p.neu(f"tang{i}", "kopf", (x, 25.0, z), schwingt=(0.07, 0.88, 1.0))
        f(strang([(x * 0.94, 26.2, z * 0.94), (x * 1.08, 25.0 - l * 0.4, z * 1.08), (x * 1.0, 25.0 - l, z * 1.0)], 0.75, 0.35), tang if i % 2 else tang2)
        laub(f, (x * 1.08, 24.0 - l * 0.45, z * 1.08), 1.1, (20, 90 * i, 30), tang2 if i % 2 else tang)
    # der Seestern auf der Brust, noch mehr Pocken, eine Jakobsmuschel
    for i in range(5):
        a = math.radians(90 + i * 72 + 10)
        p["bauch"](kapsel((1.6, 13.2, 2.5), (1.6 + math.cos(a) * 1.9, 13.2 + math.sin(a) * 1.9, 2.5), 0.72, 0.34), stern)
    for n, x, y, r in (("huefte", -2.6, 7.6, 0.8), ("taille", -3.0, 9.8, 0.65), ("huefte", -1.4, 8.4, 0.55)):
        p[n](ohne(kapsel((x, y, 2.0), (x, y, 3.1), r, r * 0.6), kugel((x, y, 3.4), r * 0.5)), pocke)
    p["taille"](gedreht(schnitt(ei((-0.4, 10.6, -2.4), (2.2, 2.0, 0.9)), ueber(9.4)), (-0.4, 10.6, -2.4), x=-14), muschel.mit(muster=lambda q, n: np.sin(np.arctan2(q[..., 0] + 0.4, q[..., 1] - 8.6) * 16) * 1.2))
    # der Tangarm: aufgerollt an der Seite, drei Glieder (die Attacke)
    pkt = [(-4.0, 15.6, -0.6), (-6.4, 13.2, 0.6), (-7.0, 9.8, 1.6), (-6.4, 6.6, 2.8)]
    vor = "brust"
    for i in range(3):
        n = ("arm", "arm2", "arm3")[i]
        a = p.neu(n, vor, pkt[i], schwingt=(0.10, 0.86, 1.0))
        r = 1.25 - i * 0.25
        a(rau(kapsel(pkt[i], pkt[i + 1], r, r - 0.22), 0.25, (0.8, 2.0, 0.8), 3 + i), tang2)
        laub(a, (pkt[i + 1][0] - 1.0, pkt[i + 1][1] + 1.0, pkt[i + 1][2]), 1.3, (0, 90, 40), tang)
        vor = n
    for n, x, z in (("vl", 2, 4), ("vr", -2, 4), ("hl", 2, -4), ("hr", -2, -4)):
        p["u_" + n](schnitt(rau(ei((x, 0, z), (2.8, 1.2, 2.8)), 0.4, (1.0, 1.0, 1.0), 3), ueber(0.0)), sand)
    ast(p["u_hl"], [(4.2, 0.4, -5.4), (4.8, 2.4, -5.8)], 0.55, koralle2, ((0, (0.4, 1.6, 1.4)),))
    # Deckung: eine große Muschel zwischen Korallen
    t = p.deckung()
    for i in range(40):
        q = i / 39
        a = TAU * 2.6 * q
        m = (math.cos(a) * 4.0 * (1 - q) + 0.4, 5.6 + 11.0 * q, math.sin(a) * 4.0 * (1 - q))
        t(kugel(m, 5.4 * (1 - q) ** 1.1 + 0.4), muschel if (i // 3) % 2 else streif)
    t(ei((1.0, 3.8, 5.6), (4.2, 3.4, 3.2)), innen)
    t(ei((1.0, 3.6, 7.4), (3.1, 2.4, 1.8)), dunkel)
    ast(t, [(-6.6, 0.4, 3.0), (-7.4, 5.0, 3.4), (-6.6, 9.6, 3.0)], 1.3, koralle, ((1, (-2.4, 3.0, 1.0)), (1, (2.4, 3.6, 1.6)), (2, (-1.6, 2.6, -1.2))))
    ast(t, [(6.8, 0.4, -3.4), (7.4, 4.4, -3.6)], 1.1, koralle2, ((0, (1.4, 3.6, 2.0)), (1, (-1.4, 2.4, -1.4)), (1, (1.6, 2.2, 0.6))))
    for x, z, h in ((-3.0, -6.6, 13.0), (1.4, -7.2, 16.0), (4.4, -6.4, 11.0), (-6.6, -3.4, 10.0)):
        t(strang([(x, 0, z), (x + 0.8, h * 0.5, z - 0.8), (x - 0.4, h, z)], 1.0, 0.4), tang)
    t(schnitt(rau(ei((0, 0, 0), (9.6, 1.6, 9.2)), 0.4, (1.4, 1.4, 1.4), 3), ueber(0.0)), sand)
    return p.w


# ================================================================== Berge: Felsplatten, Erz, Flechten

@art("berg", "Bergkriecher", "#8a8d90")
def _():
    p = Puppe("creeper_berg", "#8a8d90")
    fels = stoff("#8f9194", dunkel=0.16, hell=0.97, korn=0.9, zelle=0.7, kuehl=260, bunt_dunkel=1.5)
    fels2 = stoff("#6c6f76", dunkel=0.13, hell=0.9, korn=0.9, zelle=0.8, kuehl=260, bunt_dunkel=1.5)
    moos = stoff("#6a8a3e", dunkel=0.18, hell=0.9, korn=1.2, zelle=0.6, kuehl=150)
    flechte = stoff("#b8bc52", dunkel=0.28, hell=0.98, korn=0.9, zelle=0.5, kuehl=130)
    eisen = stoff("#e0a884", dunkel=0.32, hell=1.0, glanz=1.0, kuehl=20)
    gold = stoff("#ffd24a", dunkel=0.36, hell=1.0, glanz=1.0, kuehl=40)
    schnee_ = stoff("#f6fafe", dunkel=0.55, hell=1.0, kuehl=250)
    k = p["kopf"]
    st = fels.mit(flecken=(flecken(2.2, 0.66, flechte, 12, lambda q, n: n[..., 1] > -0.2),))
    # ein Felshelm: Platten auf dem Kopf und am Hinterkopf
    k(felsen((-1.0, 26.8, -0.8), (3.6, 1.1, 3.2), (4, 14, -5), 0.45, 3), st)
    k(felsen((1.4, 28.2, -1.8), (2.4, 1.1, 2.0), (-6, 38, 8), 0.45, 5), fels2)
    k(felsen((2.8, 26.7, 2.4), (1.5, 0.9, 1.5), (8, 60, -6), 0.4, 7), st)
    k(felsen((0.2, 22.8, -4.5), (3.2, 2.8, 0.9), (-6, 0, 5), 0.45, 9), fels2)
    for s in (1, -1):
        k(felsen((s * 4.5, 22.0 + s * 0.4, -1.6), (0.8, 2.2, 1.9), (0, s * 6, s * 6), 0.4, 11 + s), st if s > 0 else fels2)
    k(belag(felsen((-1.0, 26.8, -0.8), (3.6, 1.1, 3.2), (4, 14, -5), 0.45, 3), 0.6, 1.8, 0.56, 17, ueber(27.4)), moos)
    for m, r, s in (((-3.6, 27.2, 1.8), 0.55, gold), ((0.6, 29.0, -0.2), 0.5, eisen), ((-1.6, 23.8, -5.5), 0.6, gold), ((1.4, 21.8, -5.4), 0.5, eisen), ((5.2, 22.8, -1.2), 0.5, eisen)):
        k(gedreht(kasten(m, (r, r, r), 0.15), m, 20, 40, 30), s, wichtig=2)
    # Rückenplatten, wie Dachziegel übereinander
    for n, y, br in (("brust", 16.4, 3.6), ("bauch", 13.4, 4.0), ("taille", 10.6, 3.8), ("huefte", 7.8, 3.4)):
        i = int(y)
        p[n](felsen((0.4 * (i % 2 * 2 - 1), y, -3.0), (br, 1.75, 0.95), (-14, (i % 3 - 1) * 5, (i % 2 * 2 - 1) * 4), 0.4, i), fels2 if i % 2 else st)
        for s in (1, -1):
            p[n](felsen((s * 4.5, y - 0.2, -0.7), (0.65, 1.3, 1.2), (0, 0, s * 8), 0.35, i + 3 * s), st if (i + s) % 3 else fels2)
    for n, x, z in (("vl", 2, 4), ("vr", -2, 4), ("hl", 2, -4), ("hr", -2, -4)):
        sx, sz_ = math.copysign(1, x), math.copysign(1, z)
        p["o_" + n](felsen((x + sx * 1.6, 4.9, z + sz_ * 0.6), (0.9, 1.4, 1.8), (0, 0, sx * 6), 0.35, int(x * 3 + z)), st)
        p["u_" + n](schnitt(felsen((x + sx * 0.4, 0.9, z + sz_ * 0.6), (2.2, 1.0, 2.1), (0, sx * 8, 0), 0.4, int(x + z * 3)), ueber(0.0)), fels2)
    # Deckung (und wenn er rollt): ein runder Felsblock
    t = p.deckung((0, 9, 0))
    rund = weich(1.2, kugel((0, 9.0, 0), 8.6), felsen((2.4, 12.0, 2.0), (5.2, 4.8, 5.0), (20, 30, 10), 0.4, 41, 2.6), felsen((-3.0, 7.0, -3.0), (5.0, 5.2, 4.8), (-14, 12, 24), 0.4, 43, 2.6),
                 felsen((0.6, 6.0, 3.4), (5.4, 4.6, 4.4), (10, -26, -12), 0.4, 45, 2.6))
    t(rau(rund, 0.7, (2.6, 2.6, 2.6), 3), fels.mit(flecken=(flecken(3.4, 0.66, fels2, 5), flecken(3.0, 0.62, flechte, 12, lambda q, n: n[..., 1] > 0.0))))
    t(belag(rund, 0.9, 3.4, 0.56, 19, ueber(13.4)), moos)
    t(belag(rund, 0.8, 3.0, 0.62, 23, ueber(16.6)), schnee_)
    for a, y, s in ((0.4, 9.0, gold), (1.9, 12.4, eisen), (3.3, 6.4, gold), (4.4, 11.0, eisen), (5.5, 7.4, eisen), (2.6, 5.0, gold)):
        q = 8.8 - abs(y - 9) * 0.25
        m = (math.cos(a) * q, y, math.sin(a) * q)
        t(gedreht(kasten(m, (0.8, 0.8, 0.8), 0.2), m, 20, 40, 30), s, wichtig=2)
    return p.w


# ================================================================== Tiefe: Kristalle

@art("tiefe", "Kristallkriecher", "#454958")
def _():
    p = Puppe("creeper_tiefe", "#454958")

    def kr(farbe, eigen):
        return stoff(farbe, dunkel=0.26, hell=1.0, glanz=1.0, eigen=eigen, kuehl=285, muster=lambda q, n: n[..., 0] * 1.5 + n[..., 1] * 1.2 + (rauschen(q, 1.2, 5) - 0.5) * 0.8)
    arten = (kr("#5af0d8", 0.55), kr("#38c4e8", 0.5), kr("#a86af0", 0.5))
    schiefer = stoff("#3e4150", dunkel=0.08, hell=0.8, korn=0.8, zelle=0.8, kuehl=275, muster=streifen((3.0, 0.7, 3.0), 1.2, 4))
    k = p["kopf"]
    for i, (m, d, l, r) in enumerate((((-1.6, 25.6, -0.6), (-0.25, 1, -0.1), 6.6, 1.35), ((0.8, 25.6, 0.8), (0.2, 1, 0.25), 4.6, 1.05), ((1.8, 25.6, -1.8), (0.5, 1, -0.4), 5.4, 1.1), ((-2.8, 25.4, 1.8), (-0.6, 1, 0.5), 3.4, 0.85),
                                     ((3.2, 25.2, 0.2), (0.9, 0.9, 0.1), 3.4, 0.8), ((-0.4, 25.6, -2.8), (-0.1, 1, -0.8), 3.6, 0.85), ((4.0, 21.8, -1.8), (1, 0.45, -0.3), 3.4, 0.9), ((-4.0, 22.6, -2.2), (-1, 0.5, -0.4), 3.0, 0.8))):
        k(kristall(m, d, l, r), arten[i % 3])
    k(belag(KOPF, 0.95, 2.4, 0.56, 31, ueber(24.6), lambda q: q[..., 2] - 2.4), schiefer)
    for i, (n, m, d, l, r) in enumerate((("brust", (-1.4, 16.4, -2), (-0.3, 0.8, -1), 5.6, 1.15), ("brust", (1.8, 16.8, -2), (0.45, 0.7, -1), 4.2, 0.95), ("bauch", (0.6, 13.8, -2), (0.1, 0.55, -1), 6.0, 1.25),
                                         ("bauch", (-2.8, 13.0, -2), (-0.7, 0.4, -1), 3.8, 0.9), ("taille", (1.9, 10.8, -2), (0.5, 0.3, -1), 4.4, 0.95), ("taille", (-0.9, 10.2, -2), (-0.2, 0.15, -1), 3.4, 0.8), ("huefte", (0.6, 7.8, -2), (0.1, -0.05, -1), 2.8, 0.75),
                                         ("bauch", (4.0, 14.0, 0.2), (1, 0.4, 0.1), 2.8, 0.75), ("taille", (-4.0, 11.0, 0.4), (-1, 0.3, 0.2), 2.6, 0.7))):
        p[n](kristall(m, d, l, r), arten[(i + 1) % 3])
    for i, (n, x, z) in enumerate((("vl", 3.6, 5.6), ("vr", -3.6, 5.6), ("hl", 3.6, -5.6), ("hr", -3.6, -5.6))):
        d = (math.copysign(0.6, x), 0.7, math.copysign(0.6, z))
        p["u_" + n](kristall((x, 0.4, z), d, 2.8, 0.75), arten[i % 3])
        p["o_" + n](kristall((x, 4.6, z * 0.96), (d[0] * 1.4, 0.5, d[2]), 2.0, 0.6), arten[(i + 1) % 3])
    # Deckung: eine Kristallgruppe im Tiefenschiefer
    t = p.deckung()
    t(schnitt(rau(weich(1.6, felsen((0, 2.6, 0), (7.6, 4.0, 7.0), (6, 20, 4), 0.5, 3, 2.0), felsen((-2.0, 6.4, -1.0), (5.0, 3.4, 4.8), (-8, 50, 10), 0.5, 5, 1.6)), 0.6, (2.0, 1.2, 2.0), 7), ueber(0.0)), schiefer)
    for i, (m, d, l, r) in enumerate((((0, 6.0, 0), (0.05, 1, 0.05), 13.0, 2.4), ((3.0, 5.4, 1.4), (0.4, 1, 0.2), 9.6, 1.8), ((-3.4, 6.4, 1.0), (-0.45, 1, 0.15), 8.8, 1.7), ((0.8, 5.4, -3.6), (0.1, 1, -0.5), 9.0, 1.7), ((5.6, 3.0, -2.0), (0.9, 0.8, -0.3), 6.4, 1.3),
                                     ((-6.0, 3.6, -2.4), (-0.9, 0.7, -0.4), 6.0, 1.2), ((1.6, 3.4, 5.6), (0.2, 0.8, 0.9), 6.4, 1.3), ((-3.4, 2.6, 5.4), (-0.4, 0.6, 0.9), 4.6, 1.0))):
        t(kristall(m, d, l, r), arten[i % 3])
    return p.w


# ================================================================== Nether: Kruste, Glut, eine Flamme

@art("glut", "Glutkriecher", "#4a352e")
def _():
    p = Puppe("creeper_glut", "#4a352e")
    kruste = stoff("#3a2c2c", dunkel=0.06, hell=0.74, korn=1.0, zelle=0.7, kuehl=330)
    kruste2 = stoff("#5a4444", dunkel=0.1, hell=0.84, korn=0.9, zelle=0.7, kuehl=340)
    lava = stoff("#f86a14", dunkel=0.42, hell=0.94, eigen=1.0, muster=lambda q, n: (rauschen(q, 1.6, 8) - 0.56) * 6.0)
    lava2 = stoff("#ffc03a", dunkel=0.56, hell=0.98, eigen=1.0)
    flamme = stoff("#ff9a24", dunkel=0.5, hell=1.0, eigen=1.0, muster=lambda q, n: (q[..., 1] - 28.5) * -0.8 + (rauschen(q, 1.2, 3) - 0.5) * 2)
    risse = lambda ab, s: wo(lambda q, n: np.abs(rauschen(q, 2.6, s) - 0.5) < ab, lava)  # noqa: E731
    k = p["kopf"]
    # Basaltzacken wie eine zersprungene Krone, in der Mitte das Feuer
    for i, (x, z, h, n) in enumerate(((-3.0, 2.8, 3.4, (12, 12)), (3.0, 2.9, 2.6, (12, -12)), (3.3, -0.6, 3.8, (0, -14)), (2.6, -3.2, 3.0, (-12, -10)), (-0.4, -3.6, 3.6, (-14, 0)), (-3.2, -2.6, 2.8, (-10, 12)), (-3.5, 0.2, 4.2, (0, 14)))):
        m = (x, 25.6 + h / 2, z)
        k(rau(gedreht(kasten(m, (0.95, h / 2 + 0.3, 0.95), 0.2), (x, 25.6, z), x=n[0], z=n[1]), 0.35, (1.0, 1.4, 1.0), i), (kruste2 if i % 2 else kruste).mit(flecken=(risse(0.05, 60 + i),)))
    k(rau(ei((0, 26.0, 0), (2.7, 0.7, 2.7)), 0.3, (1, 1, 1), 4), lava)
    for i, (pts, r) in enumerate((([(0, 26.0, 0), (0.5, 28.6, 0.2), (-0.2, 31.4, 0.0), (0.2, 33.4, 0.1)], 1.9), ([(1.0, 26.0, 0.6), (1.6, 28.2, 0.9), (1.2, 30.4, 0.8)], 1.15), ([(-1.0, 26.0, -0.6), (-1.7, 28.0, -0.8), (-1.2, 29.8, -0.7)], 1.15)), 1):
        f = p.neu(f"flamme{i}", "kopf", pts[0], schwingt=(0.20, 0.78, 1.0))
        f(weich(0.6, *[kapsel(pts[j], pts[j + 1], r * (1 - j / (len(pts) - 1)) + 0.15, r * (1 - (j + 1) / (len(pts) - 1)) + 0.12) for j in range(len(pts) - 1)]), flamme if i > 1 else flamme.mit(flecken=(wo(lambda q, n: q[..., 1] < 28.4, lava2),)))
    for s in (1, -1):
        k(belag(KOPF, 1.1, 2.2, 0.52, 41 + s, lambda q, s=s: 3.2 - q[..., 0] * s, lambda q: q[..., 2] - 2.6), kruste.mit(flecken=(risse(0.05, 71),)))
    k(belag(KOPF, 1.1, 2.4, 0.5, 45, lambda q: q[..., 2] + 3.2), kruste.mit(flecken=(risse(0.05, 73),)))
    # Schlote auf dem Rücken und Glut darin
    for n, x, y, h, r in (("brust", -1.7, 16.0, 3.2, 1.25), ("bauch", 1.7, 14.2, 3.6, 1.4), ("taille", -1.0, 10.8, 2.6, 1.15)):
        a, b = (x, y, -1.8), (x * 1.2, y + h * 0.62, -1.8 - h * 0.8)
        p[n](ohne(rau(kapsel(a, b, r, r * 0.8), 0.3, (1, 1, 1), int(y)), kugel(b, r * 0.62)), kruste2.mit(flecken=(risse(0.05, int(y)), wo(lambda q, nn, b=b, r=r: np.linalg.norm(q - _v(b), axis=-1) < r * 0.80, lava))))
        p[n](kugel((b[0], b[1] - 0.2, b[2] + 0.2), r * 0.52), lava2, wichtig=2)
    for n in ("brust", "taille", "huefte"):
        y = {"brust": 16.5, "taille": 10.5, "huefte": 7.5}[n]
        p[n](belag(LEIB, 1.0, 1.9, 0.56, int(y), ueber(y - 1.5), unter(y + 1.5), lambda q: q[..., 2] - 1.6), kruste.mit(flecken=(risse(0.05, int(y) + 80),)))
    for i, (n, x, z) in enumerate((("vl", 2, 4), ("vr", -2, 4), ("hl", 2, -4), ("hr", -2, -4))):
        p["u_" + n](schnitt(rau(kasten((x, 0.8, z), (2.5, 1.2, 2.5), 0.5), 0.5, (1.2, 1.2, 1.2), i), ueber(0.0)), kruste.mit(flecken=(risse(0.07, 90 + i),)))
    # Deckung: ein erkalteter Lavabrocken, in dem es noch glimmt
    t = p.deckung()
    br = weich(1.0, felsen((0, 4.0, 0), (7.4, 5.0, 7.0), (6, 25, 5), 0.5, 3, 2.0), felsen((-2.0, 9.4, -1.4), (4.6, 4.0, 4.4), (-10, 40, 14), 0.5, 5, 1.6), felsen((3.0, 7.4, 2.4), (4.0, 3.6, 3.6), (12, 10, -14), 0.5, 7, 1.6))
    t(schnitt(rau(br, 0.8, (1.8, 1.8, 1.8), 9), ueber(0.0)), kruste.mit(flecken=(flecken(3.0, 0.62, kruste2, 5), wo(lambda q, n: (np.abs(rauschen(q, 4.4, 77) - 0.5) < 0.018), stoff("#b8431a", dunkel=0.3, hell=0.9, eigen=0.6)))))
    return p.w


# ================================================================== Ende: Splitter, Chorus, Leere

@art("leere", "Leerenkriecher", "#d6d9a2")
def _():
    p = Puppe("creeper_leere", "#d6d9a2")
    endstein = stoff("#e0e2a4", dunkel=0.24, hell=1.0, korn=1.0, zelle=0.8, kuehl=80)
    endstein2 = stoff("#b8b67e", dunkel=0.18, hell=0.95, korn=1.0, zelle=0.8, kuehl=70)
    chorus = stoff("#8a5a9a", dunkel=0.2, hell=0.96, korn=0.6, zelle=0.7, kuehl=300)
    chorus2 = stoff("#d0a8e0", dunkel=0.34, hell=1.0, korn=0.5, zelle=0.6, kuehl=310)
    glut = stoff("#e88aff", dunkel=0.6, hell=1.0, eigen=1.0)
    sterne = stoff("#c07aff", dunkel=0.5, hell=1.0, eigen=0.9)
    kr = stoff("#a45cf0", dunkel=0.26, hell=1.0, glanz=1.0, eigen=0.6, kuehl=290, muster=lambda q, n: n[..., 0] * 1.5 + n[..., 1] * 1.2)
    k = p["kopf"]

    def zweig_(sz, pts, r, enden):
        """Ein Choruszweig: knotige Äste mit Blüten."""
        sz(strang(pts, r, r * 0.8), chorus)
        for q in pts[1:]:
            sz(kugel(q, r * 1.35), chorus)
        for i, d in enden:
            a = pts[i]
            b = tuple(a[j] + d[j] for j in range(3))
            sz(strang([a, (a[0] + d[0], a[1] + d[1] * 0.25, a[2] + d[2]), b], r * 0.85, r * 0.7), chorus)
            sz(gedreht(kasten(b, (r * 1.5, r * 1.5, r * 1.5), 0.3), b, y=20), chorus2)
            sz(kugel((b[0], b[1] + r * 1.4, b[2]), r * 0.6), glut, wichtig=2)

    zweig_(k, [(-1.4, 25.8, -0.6), (-1.6, 28.0, -0.8), (-1.2, 30.6, -0.6)], 0.62, ((1, (-2.0, 2.0, 0.4)), (2, (0.2, 1.8, 0.2)), (1, (1.9, 2.8, -0.6))))
    zweig_(k, [(2.2, 25.8, 1.4), (2.4, 27.2, 1.6)], 0.5, ((1, (0.8, 1.4, 0.4)), (1, (-0.8, 1.9, 0.2))))
    zweig_(p["brust"], [(1.6, 16.4, -2.0), (1.9, 17.2, -4.0), (1.6, 19.4, -4.8)], 0.6, ((1, (1.6, 1.2, -0.8)), (2, (-0.2, 1.8, -0.4))))
    for i, (n, m, d, l, r) in enumerate((("bauch", (-1.6, 14.0, -2), (-0.3, 0.6, -1), 4.6, 1.0), ("taille", (1.0, 11.0, -2), (0.3, 0.35, -1), 4.0, 0.9), ("huefte", (-1.8, 8.0, -2), (-0.4, 0.1, -1), 3.0, 0.75))):
        p[n](kristall(m, d, l, r), kr)
    # vier Splitter schweben um ihn her, in seiner Brust sitzt ein Stück Nacht
    for i, (x, y, z, g) in enumerate(((6.8, 21.0, 1.4, 1.25), (-7.0, 23.6, -1.0, 1.1), (6.2, 13.6, -2.6, 1.0), (-6.4, 14.4, 2.2, 1.15)), 1):
        s = p.neu(f"scherbe{i}", None, (x, y, z))
        s(rau(gedreht(kasten((x, y, z), (0.75 * g, 1.7 * g, 0.75 * g), 0.2), (x, y, z), 18, 30 * i, 14), 0.35, (1, 1, 1), i), (endstein if i % 2 else endstein2).mit(flecken=(wo(lambda q, n, i=i: np.abs(rauschen(q, 1.6, 40 + i) - 0.5) < 0.08, glut),)))
    nacht = stoff("#1c0f30", dunkel=0.05, hell=0.4, kuehl=300).mit(flecken=(wo(lambda q, n: rauschen(q, 0.55, 5) > 0.80, sterne),))
    p["bauch"](ei((0, 13.4, 2.2), (1.9, 1.9, 0.8)), nacht)
    # was in ihm ist: eine Säule aus Nacht und Sternen, die man nur sieht, wenn seine Stücke auseinandergehen
    kern = p.neu("kern", "huefte", (0, 6.5, 0), verborgen=True)
    kern(rau(kapsel((0, 7.0, 0), (0, 19.0, 0), 1.5, 1.7), 0.5, (1.2, 2.4, 1.2), 3), stoff("#7a2ad0", dunkel=0.3, hell=1.0, eigen=0.8, muster=lambda q, n: (rauschen(q, 1.5, 9) - 0.5) * 5).mit(
        flecken=(wo(lambda q, n: rauschen(q, 0.7, 15) > 0.74, sterne), wo(lambda q, n: rauschen(q, 1.4, 25) < 0.36, stoff("#1c0f30", dunkel=0.1, hell=0.5, kuehl=300)))))
    for y, r in ((9.0, 2.5), (12.0, 2.9), (15.0, 2.5), (18.0, 2.1)):
        kern(gedreht(ohne(walze((0, y, 0), r, 0.22, 0.1), walze((0, y, 0), r - 0.7, 1.0, 0.0)), (0, y, 0), x=12 * math.sin(y), z=10 * math.cos(y)), glut)
    for i in range(6):
        a = i / 6 * TAU + 0.3
        p["bauch"](gedreht(kasten((math.cos(a) * 2.2, 13.4 + math.sin(a) * 2.2, 2.6), (0.5, 0.95, 0.5), 0.15), (math.cos(a) * 2.2, 13.4 + math.sin(a) * 2.2, 2.6), z=math.degrees(a) + 90), endstein if i % 2 else endstein2)
    for i, (n, x, z) in enumerate((("vl", 2, 4), ("vr", -2, 4), ("hl", 2, -4), ("hr", -2, -4))):
        sx, sz_ = math.copysign(1, x), math.copysign(1, z)
        p["u_" + n](kristall((x + sx * 1.7, 0.6, z + sz_ * 1.7), (sx * 0.7, 0.8, sz_ * 0.7), 2.2, 0.6), kr)
    # Deckung: ein Klumpen Endstein, auf dem ein Choruszweig wächst
    t = p.deckung()
    br = weich(1.0, felsen((0, 3.6, 0), (7.6, 4.8, 7.2), (5, 15, 4), 0.5, 3, 2.0), felsen((2.2, 8.4, -1.6), (4.6, 3.8, 4.4), (-10, 30, 10), 0.5, 5, 1.6), felsen((-3.4, 7.0, 2.0), (3.8, 3.4, 3.8), (12, 60, -8), 0.5, 7, 1.6))
    t(schnitt(rau(br, 0.7, (1.6, 1.6, 1.6), 9), ueber(0.0)), endstein.mit(flecken=(flecken(2.6, 0.62, endstein2, 5),)))
    zweig_(t, [(2.0, 11.0, -1.4), (2.2, 14.6, -1.6), (1.6, 18.0, -1.2)], 1.0, ((1, (-3.2, 3.2, 0.6)), (1, (3.0, 4.2, -0.8)), (2, (0.3, 2.8, 0.2))))
    return p.w


# ================================================================== Der Riese: ein Hügel von einem Creeper, auf dem der Wald wächst

@art("riese", "Urkriecher", "#4f9a40")
def _():
    p = Puppe("creeper_riese", "#4f9a40", weit=30, fein=0.5)
    moos = stoff("#5f8f34", dunkel=0.16, hell=0.92, korn=1.5, zelle=0.6, kuehl=150)
    moos2 = stoff("#8cb23e", dunkel=0.24, hell=0.98, korn=1.3, zelle=0.6, kuehl=130)
    rinde = stoff("#6a4e34", dunkel=0.11, hell=0.86, kuehl=310, korn=0.7, zelle=0.8, muster=streifen((0.6, 3.0, 0.6), 1.4, 5))
    birke = stoff("#e4e0d4", dunkel=0.34, hell=1.0, kuehl=60, muster=lambda q, n: np.where(rauschen(q * _v((0.6, 2.4, 0.6)), 1.0, 3) > 0.74, -5.0, 0.0))
    laub1 = stoff("#3f8f3c", dunkel=0.15, hell=0.95, korn=1.5, zelle=0.6, kuehl=165)
    laub2 = stoff("#7cbc3e", dunkel=0.24, hell=1.0, korn=1.4, zelle=0.6, kuehl=140)
    laub3 = stoff("#e08a34", dunkel=0.28, hell=1.0, korn=1.3, zelle=0.6, kuehl=10)
    stein = stoff("#8b8d8c", dunkel=0.16, hell=0.96, korn=1.0, zelle=0.7, kuehl=250)
    lampe = stoff("#ffd24a", dunkel=0.55, hell=1.0, eigen=1.0)
    hut = stoff("#c8402c", dunkel=0.2, hell=0.98, glanz=0.4, kuehl=340)
    weiss = stoff("#f6edd8", dunkel=0.4, hell=1.0, kuehl=40)
    gras = stoff("#6cb440", dunkel=0.22, hell=1.0, kuehl=145)
    erde = stoff("#6b4a2e", dunkel=0.12, hell=0.8, korn=1.2, zelle=0.7, kuehl=20)
    k = p["kopf"]
    # eine Kappe aus Erde und Gras auf dem Kopf, die über den Rand hängt
    k(rau(weich(0.8, kasten((0, 26.2, 0), (3.9, 0.5, 3.9), 0.6), ei((-0.4, 26.8, -0.6), (3.6, 1.3, 3.4))), 0.35, (1.2, 1.2, 1.2), 5), moos.mit(flecken=(flecken(1.6, 0.62, moos2, 6),)))
    rng = random.Random(4)
    for i in range(24):
        a = i / 24 * 4
        s, u = int(a), a % 1 * 8.6 - 4.3
        x, z = ((u, 4.4), (4.4, -u), (-u, -4.4), (-4.4, u))[s]
        lang = rng.uniform(0.8, 3.0) * (0.35 if s == 0 else 1.0)
        k(zapfen(x, 26.2, z, lang, rng.uniform(0.35, 0.6)), moos if i % 2 else moos2)

    def baum(sz, x, y, z, h, r, stamm, blatt, blatt2, saat, neig=(0, 0)):
        """Ein kleiner Laubbaum: Stamm und drei Ballen."""
        o = (x + neig[0], y + h, z + neig[1])
        sz(strang([(x, y - 0.4, z), ((x + o[0]) / 2 + 0.15, y + h * 0.5, (z + o[2]) / 2), o], r * 0.20, r * 0.13), stamm)
        q = random.Random(saat)
        for i in range(5):
            a = i / 5 * TAU + q.uniform(-0.3, 0.3)
            m = (o[0] + math.cos(a) * r * 0.46 * (i > 0), o[1] + r * (0.62 if i == 0 else 0.12) + q.uniform(-0.15, 0.15) * r, o[2] + math.sin(a) * r * 0.46 * (i > 0))
            g = r * (0.62 if i == 0 else 0.56)
            sz(rau(ei(m, (g, g * 0.82, g)), 0.42, (0.9, 0.9, 0.9), saat + i), blatt if i % 2 else blatt2)

    baum(k, -1.4, 27.2, -0.6, 3.4, 2.9, rinde, laub1, laub2, 3, (-0.3, 0.0))
    baum(k, 1.9, 26.8, -2.2, 2.4, 1.9, birke, laub2, laub2.mit(hell=1.1), 9, (0.3, -0.2))
    baum(k, 2.0, 26.8, 1.6, 1.4, 1.2, rinde, laub3, laub3.mit(hell=1.1), 15)
    k(felsen((-2.6, 26.9, 2.0), (0.9, 0.7, 0.8), (10, 30, 5), 0.25, 3, 0.3), stein)
    pilz(k, 0.4, 26.9, 2.7, 0.7, 0.9, hut, weiss, (4, 0), weiss, None, 4)
    pilz(k, -0.6, 26.9, 2.3, 0.45, 0.6, hut, weiss, (0, 6), weiss, None, 6)
    # Ranken mit Lampensamen am Kopf
    for i, (x, z, l) in enumerate(((4.5, -1.2, 5.0), (-4.5, -0.4, 6.4), (-2.2, -4.5, 5.6), (2.4, -4.5, 7.2)), 1):
        f = p.neu(f"ranke{i}", "kopf", (x, 24.8, z), schwingt=(0.07, 0.90, 1.0))
        ranke(f, [(x * 0.97, 26.0, z * 0.97), (x * 1.05, 24.8 - l * 0.45, z * 1.05), (x * 1.02, 24.8 - l, z * 1.02)], 0.28, moos, laub2, 4, 0.7, i)
        f(ei((x * 1.02, 24.2 - l, z * 1.02), (0.75, 0.95, 0.75)), lampe, wichtig=2)
    # der Rücken: Moos, Büsche, ein umgestürzter Stein, ein Baum
    b = p["brust"]
    b(rau(schnitt(ei((0, 17.0, -2.6), (4.2, 2.2, 2.2)), lambda q: q[..., 2] + 1.7), 0.35, (1.2, 1.2, 1.2), 8), moos.mit(flecken=(flecken(1.6, 0.62, moos2, 9),)))
    baum(b, -2.2, 18.2, -3.4, 2.4, 2.0, birke, laub2, laub1, 21, (-0.5, -1.0))
    b(felsen((2.0, 17.8, -3.2), (1.5, 1.2, 1.1), (14, 20, 12), 0.3, 5, 0.3), stein.mit(flecken=(flecken(1.4, 0.6, moos, 4, lambda q, n: n[..., 1] > 0.2),)))
    for n, y in (("bauch", 13.5), ("taille", 10.5), ("huefte", 7.5)):
        p[n](belag(LEIB, 1.2, 1.8, 0.42, int(y) + 50, ueber(y - 1.6), unter(y + 1.6), lambda q: q[..., 2] + 1.2), moos.mit(flecken=(flecken(1.5, 0.62, moos2, int(y)),)))
        p[n](belag(LEIB, 0.95, 1.8, 0.62, int(y) + 60, ueber(y - 1.6), unter(y + 1.6), lambda q: 3.4 - np.abs(q[..., 0])), moos)
    pilz(p["bauch"], 2.4, 13.6, -2.8, 1.0, 0.9, hut, weiss, (-60, 0), weiss, None, 8)
    pilz(p["bauch"], 1.0, 12.6, -2.8, 0.7, 0.7, hut, weiss, (-66, 0), weiss, None, 10)
    buschig(p["taille"], (-2.2, 11.0, -3.0), (1.5, 1.3, 1.2), laub1, laub2, 5, 14, 0.7, 5.0)
    ranke(p["bauch"], [(4.3, 15.0, 1.0), (3.0, 13.6, 2.5), (0.6, 12.6, 2.6), (-1.8, 13.2, 2.6), (-4.2, 12.2, 1.4)], 0.3, rinde, laub1, 7, 0.7, 31)
    ranke(p["huefte"], [(-4.3, 8.6, 1.4), (-2.0, 7.2, 2.5), (1.4, 7.6, 2.6), (4.3, 6.6, 1.0)], 0.28, rinde, laub2, 6, 0.65, 33)
    for i, (n, x, z) in enumerate((("vl", 2, 4), ("vr", -2, 4), ("hl", 2, -4), ("hr", -2, -4))):
        sx, sz_ = math.copysign(1, x), math.copysign(1, z)
        u = p["u_" + n]
        u(schnitt(rau(kasten((x, 0.4, z), (2.5, 1.0, 2.5), 0.5), 0.45, (1.0, 1.0, 1.0), i), ueber(0.0)), moos)
        for j in range(3):                                                          # Wurzelzehen
            a = math.atan2(sz_, sx) + (j - 1) * 0.8
            u(strang([(x + math.cos(a) * 1.4, 1.9, z + math.sin(a) * 1.4), (x + math.cos(a) * 2.8, 0.9, z + math.sin(a) * 2.8), (x + math.cos(a) * 3.9, 0.2, z + math.sin(a) * 3.9)], 0.7, 0.25), rinde)
        for j in range(4):
            a = rng.uniform(0, TAU)
            u(kapsel((x + math.cos(a) * 2.5, 0, z + math.sin(a) * 2.5), (x + math.cos(a) * 2.9, rng.uniform(1.2, 2.2), z + math.sin(a) * 2.9), 0.24, 0.1), gras)
        p["o_" + n](belag(kasten((x, 4.5, z), (2, 1.5, 2), 0.0), 1.0, 1.6, 0.52, 70 + i), moos)
    # Deckung: der Erdhügel, aus dem nur sein bewachsener Kopf schaut
    t = p.deckung()
    hg = weich(3.0, ei((0, -1.0, -0.6), (12.6, 7.4, 11.8)), ei((-4.0, 2.4, 2.0), (6.4, 4.4, 6.0)), ei((4.6, 2.0, -3.4), (6.2, 4.6, 6.0)))
    t(schnitt(rau(hg, 0.6, (2.2, 1.6, 2.2), 7), ueber(-0.5)), moos.mit(flecken=(flecken(2.4, 0.60, moos2, 6), flecken(2.6, 0.72, erde, 8))))
    for i in range(34):
        a, r = rng.uniform(0, TAU), rng.uniform(5.0, 11.4)
        x, z = math.cos(a) * r, math.sin(a) * r * 0.94
        y = 6.4 * math.sqrt(max(0.0, 1 - (r / 12.4) ** 2)) - 0.6
        t(kapsel((x, y, z), (x + rng.uniform(-0.5, 0.5), y + rng.uniform(1.4, 2.6), z + rng.uniform(-0.5, 0.5)), 0.24, 0.1), gras)
    t(felsen((7.4, 2.6, 4.6), (1.8, 1.4, 1.6), (10, 20, 6), 0.3, 5, 0.4), stein)
    pilz(t, -7.6, 3.0, 4.6, 1.2, 1.4, hut, weiss, (0, 8), weiss, None, 5)
    pilz(t, -8.8, 2.2, 3.0, 0.8, 0.9, hut, weiss, (0, 12), weiss, None, 7)
    return p.w


# ------------------------------------------------------------------ Ansehen

def main() -> None:
    from ansehen import bogen, portrait, wiese
    from gestalt import netz
    was, aus, wer = sys.argv[1], sys.argv[2], sys.argv[3:] or list(ARTEN)
    bilder, namen, wi = [], [], wiese()
    for n in wer:
        f, titel, _ = ARTEN[n]
        w = f()
        nz = netz(w, w.info["fein"])
        print(n, len(nz.flaechen), "Vierecke", nz.textur.size, len(w.knochen), "Knochen", flush=True)
        ohne_ = [b for b in w.info["verborgen"]]
        if was == "schau":
            for yaw, t in ((28, titel), (208, "von hinten")):
                bilder.append(portrait(nz, (400, 470), yaw, 10, None, hoehe=31, dist=3.9, boden=wi, ss=1, ohne=ohne_))
                namen.append(t)
        else:
            alle = [b for b in w.reihe() if b != "tarnung"]
            bilder.append(portrait(nz, (400, 400), 28, 12, None, hoehe=22, dist=3.9, boden=wi, ss=1, ohne=alle))
            namen.append(titel)
    bogen(bilder, 6 if was == "schau" else 4, aus, namen)


if __name__ == "__main__":
    main()
