"""
Geckos und Echsen (2.0, Teil 7): Sie stehen für alle Spinnen, wenn jemand keine Spinnen sehen mag (Einstellung „Spinnen“). Jede Spinnenart hat ihre Echse, die dasselbe tut: Sie
klettert an der Decke, gräbt sich ein, springt, spuckt, packt zu. Beine wie bei den Spinnen über die Beinrechnung (spinne.py), nur vier, mit Knien nach außen und Zehen mit
Haftpolstern.

    python3 echse.py schau AUS.jpg [ART…]       je Art: schräg von vorn, von hinten, von oben
    python3 echse.py nah AUS.jpg [ART…]         das Gesicht
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Haltung  # noqa: E402
from formen import (drehkoerper, ei, flecken, kapsel, kugel, ohne, rau, rauschen, schnitt, stoff, strang, vereint, weich, wo)  # noqa: E402
from gestalt import Wesen  # noqa: E402
from spinne import SEITEN, TAU, Bein, deckel, stelle  # noqa: E402

ARTEN: dict[str, tuple] = {}


def art(name: str, titel: str):
    def f(g):
        ARTEN[name] = (g, titel)
        return g
    return f


SCHWARZ = stoff("#120f12", dunkel=0.03, hell=0.8, glanz=1.0)
WEISS = stoff("#f4f6ff", dunkel=0.75, hell=1.0, eigen=0.32)
MAUL = stoff("#c8505a", dunkel=0.2, hell=0.9, glanz=0.5)
ZUNGE = stoff("#ee7f92", dunkel=0.35, hell=1.0, glanz=0.8)


def iris(farbe: str, schimmer: str | None = None, staerke: float = 0.55):
    s = schimmer or farbe
    return stoff(farbe, dunkel=0.35, hell=1.0, glanz=0.8, schein=(*(int(s[i:i + 2], 16) for i in (1, 3, 5)), staerke))


class Echse:
    """Baut den Körper: Kopf, Unterkiefer, Rumpf, Hüfte, Schwanz in Gliedern, vier Beine mit Zehen."""

    def __init__(self, name: str, y: float, haut, bauch, *, lang=1.0, breit=1.0, kopf=1.0, beine=1.0, dick=1.0, schwanz=1.0, muster=(), schwanzmuster=None, zehe=None, auge="#e8b83a",
                 schimmer=None, augen=1.0, weit=40, hochbeinig=False):
        self.y, self.lang, self.breit, self.kf, self.bn = y, lang, breit, kopf, beine
        w = self.w = Wesen(name, weit=weit, fein=0.5, verborgen=[], einzeln=[], spinne={}, pol=0.42 if hochbeinig else 0.30)
        w.info["feiner"] = {n: 2 for n in ("kopf", "kiefer", "augen", "zunge", "zungenspitze", "u_l1", "u_r1", "u_l2", "u_r2")}
        haut_, muster = haut, tuple(muster)
        unten = wo(lambda p, n: n[..., 1] < -0.45, bauch)
        b, l = breit, lang
        self.haut, self.bauch = haut, bauch
        # Rumpf und Hüfte: Der Rücken schlängelt sich zwischen ihnen
        r = self.leib = w.k("leib", None, (0, y, 0))
        r(weich(1.6, ei((0, y + 0.2, 2.4 * l), (3.5 * b, 2.7 * b, 4.6 * l)), ei((0, y, -1.6 * l), (3.6 * b, 2.8 * b, 4.0 * l)), ei((0, y + 0.3, 6.6 * l), (2.5 * b, 2.1 * b, 2.6 * l))), haut_.mit(flecken=(*muster, unten)))
        h = self.huefte = w.k("huefte", "leib", (0, y, -4.4 * l))
        h(weich(1.4, ei((0, y, -5.6 * l), (3.3 * b, 2.6 * b, 3.6 * l)), ei((0, y, -8.8 * l), (2.3 * b, 2.0 * b, 2.8 * l))), haut_.mit(flecken=(*muster, unten)))
        # Kopf
        k = self.kopf = w.k("kopf", "leib", (0, y + 0.4, 7.6 * l))
        z0, q = 7.6 * l, kopf
        self.kz = z0
        sch = weich(1.2, ei((0, y + 0.9, z0 + 3.2 * q), (3.7 * q, 2.4 * q, 3.7 * q)), ei((0, y + 0.55, z0 + 6.6 * q), (2.7 * q, 1.6 * q, 3.1 * q)), ei((0, y + 0.6, z0 + 0.4), (2.7 * q, 2.1 * q, 2.4 * q)))
        r_ = 1.42 * q * augen
        orte = [np.array([v * 2.62 * q, y + 2.15 * q, z0 + 4.0 * q]) for v in (1, -1)]
        frei = [kugel(tuple(c), r_ * 1.10) for c in orte]                          # die Augenhöhlen (sonst flimmert Haut auf Auge)
        k(ohne(schnitt(sch, lambda p, h_=y + 0.05: h_ - p[..., 1]), *frei), haut_.mit(flecken=muster))
        for v in (1, -1):
            k(kugel((v * 0.75 * q, y + 1.25 * q, z0 + 9.1 * q), 0.26 * q), SCHWARZ, wichtig=2)
        m = self.kiefer = w.k("kiefer", "kopf", (0, y + 0.2, z0 + 0.8 * q))
        ukz = weich(1.0, ei((0, y + 0.2, z0 + 3.4 * q), (3.3 * q, 1.5 * q, 3.4 * q)), ei((0, y + 0.1, z0 + 6.4 * q), (2.4 * q, 1.1 * q, 2.9 * q)))
        m(schnitt(ukz, lambda p, h_=y + 0.0: p[..., 1] - h_), bauch.mit(flecken=(wo(lambda p, n: n[..., 1] > 0.6, MAUL),)))
        z = w.k("zunge", "kiefer", (0, y - 0.1, z0 + 3.0 * q))
        z(schnitt(kapsel((0, y - 0.05, z0 + 3.0 * q), (0, y - 0.05, z0 + 8.6 * q), 0.62 * q, 0.50 * q), lambda p, e=z0 + 8.1 * q: p[..., 2] - e), ZUNGE)
        zs = w.k("zungenspitze", "zunge", (0, y - 0.05, z0 + 8.2 * q))               # (ein eigener Knochen: Er bleibt rund, wenn sich die Zunge streckt)
        zs(kugel((0, y - 0.05, z0 + 8.4 * q), 0.95 * q), ZUNGE)
        w.info["verborgen"].append("zunge")
        w.info["zunge"] = 5.2 * q
        # Augen auf einem eigenen Knochen: Er blinzelt
        a = w.k("augen", "kopf", (0, y + 2.3 * q, z0 + 3.4 * q))
        ir = iris(auge, schimmer)
        for v, c, loch in zip((1, -1), orte, frei):
            wulst = ohne(kugel(tuple(c + (v * -0.45 * q, 0.05, -0.35 * q)), r_ * 1.30), loch, lambda p, c=c, v=v: ((p[..., 0] - c[0]) * v * 0.74 + (p[..., 2] - c[2]) * 0.62) - r_ * 0.20)
            k(wulst, haut_.mit(flecken=muster))                                      # der Lidrand: rundum, nur nach vorn und außen offen
            a(kugel(tuple(c), r_), ir, wichtig=2)
            blick = np.array([v * 0.74, 0.02, 0.62])                                 # sie schauen nach vorn außen
            quer = np.array([v * 0.62, 0.0, -0.74])
            pupille = lambda p, c=c, b=blick, u=quer: np.maximum(np.hypot(((p - c) @ u) / (r_ * 0.40), (p[..., 1] - c[1]) / (r_ * 0.78)) - 1.0, 0.0) * r_ * 0.4 + np.maximum(np.abs((p - c) @ b - r_ * 0.86) - r_ * 0.22, 0.0) - 0.02  # noqa: E731
            a(pupille, SCHWARZ, wichtig=3)
            a(kugel(tuple(c + (blick * 0.92 + quer * 0.30 + np.array([0, 0.46, 0])) * r_), r_ * 0.27), WEISS, wichtig=4)
        # Schwanz
        self.glieder = []
        sm = schwanzmuster if schwanzmuster is not None else muster
        zs, dicke, n = -10.2 * l, 1.9 * b * dick, 5
        eltern, ls = "huefte", 5.2 * schwanz * l
        for i in range(n):
            um = (0, y - 0.15 * i, zs - i * ls)
            e = w.k(f"schwanz{i + 1}", eltern, um, schwingt=(0.20 - 0.02 * i, 0.80, 0.6 + 0.1 * i) if i else None)
            r0, r1 = dicke * (1 - i / n) ** 0.75 + 0.22, dicke * (1 - (i + 1) / n) ** 0.75 + 0.22
            e(kapsel((0, um[1], um[2]), (0, um[1] - 0.15, um[2] - ls), r0, r1), haut_.mit(flecken=(*sm, unten)))
            self.glieder.append((e, um, ls, r0, r1))
            eltern = f"schwanz{i + 1}"
        self.beine_(zehe or bauch, hochbeinig)

    def beine_(self, zehe, hoch) -> None:
        y, l, b, q = self.y, self.lang, self.breit, self.bn
        if hoch:
            vor = Bein((2.6 * b, y - 0.6, 3.6 * l), 58, 4.6 * q, (y * 0.62, y * 0.60, 2.2), (1.15, 0.95, 0.70, 0.60), 52)
            hin = Bein((2.6 * b, y - 0.6, -6.4 * l), 118, 4.8 * q, (y * 0.64, y * 0.62, 2.2), (1.25, 1.0, 0.72, 0.60), 52)
        else:
            vor = Bein((2.9 * b, y - 0.4, 3.8 * l), 58, 10.2 * q, (5.0 * q, 5.0 * q, 3.2 * q), (1.45, 1.05, 0.78, 0.60), 85)
            hin = Bein((2.7 * b, y - 0.4, -6.6 * l), 116, 11.0 * q, (5.8 * q, 5.7 * q, 3.5 * q), (1.75, 1.20, 0.82, 0.62), 85)
        haut = self.haut
        for nr, (bn, eltern) in enumerate(((vor, "leib"), (hin, "huefte")), 1):
            for v, n in SEITEN:
                k = f"{n}{nr}"
                x, yy, z = v * bn.huefte[0], bn.huefte[1], bn.huefte[2]
                la, lb, lc = bn.lang
                r0, r1, r2, r3 = bn.dick
                o = self.w.k("o_" + k, eltern, (x, yy, z))
                m = self.w.k("m_" + k, "o_" + k, (x + v * la, yy, z))
                u = self.w.k("u_" + k, "m_" + k, (x + v * (la + lb), yy, z))
                o(kapsel((x, yy, z), (x + v * la, yy, z), r0, r1), haut)
                m(kapsel((x + v * la, yy, z), (x + v * (la + lb), yy, z), r1 * 1.05, r2), haut)
                xe = x + v * (la + lb)
                u(kapsel((xe, yy, z), (xe + v * lc * 0.62, yy, z), r2, r3), haut)
                # fünf Zehen, am Ende runde Haftpolster (ausgestreckt nach außen, flach)
                p0 = np.array([xe + v * lc * 0.42, yy, z])
                for i, w_ in enumerate((-78, -38, 0, 38, 78)):
                    w_ = math.radians(w_)
                    lz = (2.3 if i in (1, 2, 3) else 1.9) * q
                    lz *= 1.15
                    e = p0 + np.array([v * math.cos(w_) * lz, -0.05, math.sin(w_) * lz])
                    u(kapsel(tuple(p0), tuple(e), 0.40, 0.30), haut)
                    u(ei(tuple(e + (0, -0.05, 0)), (0.66, 0.34, 0.66)), zehe, wichtig=2)
                fuss = bn.fuss()
                self.w.k("f_" + k, None, (v * fuss[0], 0.0, fuss[2]))
                self.w.info["spinne"][k] = ((x, yy, z), bn.lang, (v * fuss[0], 0.0, fuss[2]), bn.lehnt)
                self.w.info["einzeln"] += ["o_" + k, "m_" + k, "u_" + k]

    # ---- Zutaten
    def kamm(self, s, orte, hoch, dick=0.35, ziel=None, neig=0.6) -> None:
        """Eine Reihe Zacken: {@code orte}: (z, y, Größe) auf dem angegebenen Knochen."""
        for z, y, g in orte:
            (ziel or self.leib)(kapsel((0, y, z), (0, y + hoch * g, z - hoch * g * neig), dick * (0.8 + 0.4 * g), 0.14), s)

    def dornen(self, s, saat, n, lang=1.6) -> None:
        """Stacheln über Rücken, Hüfte und Schwanz."""
        rng = random.Random(saat)
        y, b, l = self.y, self.breit, self.lang
        for sz, z0, z1, rx, ry in ((self.leib, 6.4 * l, -4.0 * l, 3.5 * b, 2.8 * b), (self.huefte, -4.8 * l, -9.6 * l, 3.0 * b, 2.5 * b)):
            for i in range(n):
                t = rng.uniform(0, 1)
                w = rng.uniform(-1.25, 1.25)
                z = z0 + (z1 - z0) * t
                nx, ny = math.sin(w), math.cos(w)
                g = rng.uniform(0.7, 1.25) * lang
                sz(kapsel((nx * rx * 0.86, y + ny * ry * 0.86, z), (nx * (rx + g), y + ny * (ry + g), z - g * 0.35), 0.46, 0.14), s)
        for e, um, ls, r0, r1 in self.glieder[:4]:
            for i in range(5):
                w = (i - 2) * 0.62
                g = lang * 0.75 * (r0 / 1.9)
                z = um[2] - ls * rng.uniform(0.2, 0.9)
                e(kapsel((math.sin(w) * r0 * 0.7, um[1] + math.cos(w) * r0 * 0.7, z), (math.sin(w) * (r0 + g), um[1] + math.cos(w) * (r0 + g), z - g * 0.4), 0.36, 0.13), s)


def ringel(z0, zelle, breite, wellig=0.4, seit=-0.3):
    """Querbänder über den Rücken."""
    return lambda p, n: (((p[..., 2] - z0 + np.sin(p[..., 0] * 1.1) * wellig) % zelle) < breite) & (n[..., 1] > seit)


def laengs(x0, breite, wellig=0.0, seit=-0.1):
    """Zwei Streifen längs (x0: Abstand von der Mitte; 0: einer)."""
    return lambda p, n: (np.abs(np.abs(p[..., 0]) - x0) < breite + np.sin(p[..., 2] * 0.9) * wellig) & (n[..., 1] > seit)


def punkte(zelle, r, saat=0, seit=-0.2):
    """Verstreute runde Flecken."""
    def f(p, n):
        z = np.floor(p[..., 2] / zelle)
        x = np.floor(p[..., 0] / zelle)
        h1 = np.sin(z * 127.1 + x * 311.7 + saat) * 43758.5453
        h2 = np.sin(z * 269.5 + x * 183.3 + saat) * 43758.5453
        cx = (x + 0.5 + (h1 - np.floor(h1) - 0.5) * 0.5) * zelle
        cz = (z + 0.5 + (h2 - np.floor(h2) - 0.5) * 0.5) * zelle
        return (np.hypot(p[..., 0] - cx, p[..., 2] - cz) < r) & (n[..., 1] > seit)
    return f



# ------------------------------------------------------------------ die Arten

@art("wald", "Waldgecko (für die Wolfsspinne)")
def waldgecko() -> Wesen:
    """Rindenbraun mit Moosflecken und einem Schwanz wie ein welkes Blatt; auf dem Rücken trägt er seine Jungen."""
    braun = stoff("#8a6a48", dunkel=0.16, hell=0.92, korn=0.5, zelle=0.8)
    dunkel = stoff("#4a3524", dunkel=0.1, hell=0.76, korn=0.4, zelle=0.8)
    moos = stoff("#7f8f4a", dunkel=0.2, hell=0.92, korn=0.5, zelle=0.8)
    bauch = stoff("#d8c4a0", dunkel=0.4, hell=0.98)
    e = Echse("echse_wald", 4.0, braun, bauch, dick=1.1, muster=(flecken(3.0, 0.60, moos, 5, lambda p, n: n[..., 1] > 0.0), wo(ringel(0.0, 4.4, 1.5, 0.7), dunkel)), auge="#e6c04a", schimmer="#7fd6a8")
    # der Blattschwanz: breit und flach
    for (g, um, ls, r0, r1), br in zip(e.glieder[1:4], (2.6, 3.0, 2.0)):
        g(ei((0, um[1], um[2] - ls * 0.5), (br, 0.7, ls * 0.62)), braun.mit(flecken=(flecken(2.0, 0.55, dunkel, 8),)))
    s = e.w.k("brut", "leib", (0, e.y + 2.6, -0.5))
    hell = stoff("#c8a878", dunkel=0.24, hell=0.96, korn=0.3)
    rng = random.Random(4)
    for i, (x, z, w) in enumerate(((1.7, 2.6, 0.3), (-1.6, 1.4, -0.4), (1.5, -1.4, 0.2), (-1.7, -2.8, -0.2), (0.1, 4.4, 0.0), (0.0, -0.2, 0.6))):
        c = np.array([x, e.y + 3.1 - abs(x) * 0.25, z])
        d = np.array([math.sin(w), 0.0, math.cos(w)])
        f = hell if i % 2 else hell.mit(hell=-1.0)
        s(ei(tuple(c), (0.75, 0.6, 1.15)), f)
        s(kugel(tuple(c + d * 1.35 + (0, 0.15, 0)), 0.72), f)
        s(strang([tuple(c - d * 0.8), tuple(c - d * 2.0 + (rng.uniform(-0.4, 0.4), 0.1, 0)), tuple(c - d * 3.0)], 0.36, 0.12), f)
        for v in (1, -1):
            s(kugel(tuple(c + d * 1.6 + np.array([v * 0.5, 0.45, 0])), 0.22), SCHWARZ, wichtig=2)
            q = np.array([d[2], 0, -d[0]]) * v
            for a in (0.5, -0.6):
                s(kapsel(tuple(c + d * a), tuple(c + d * a + q * 1.3 + (0, -0.5, 0)), 0.22, 0.18), f)
    return e.w


@art("wueste", "Dornteufel (für die Vogelspinne)")
def dornteufel() -> Wesen:
    """Gedrungen und über und über voller Stacheln, sandgelb und rostrot gefleckt."""
    sand = stoff("#d6a860", dunkel=0.22, hell=0.97, korn=0.5, zelle=0.8)
    rost = stoff("#a84f28", dunkel=0.16, hell=0.88, korn=0.4, zelle=0.8)
    dunkel = stoff("#6a3a22", dunkel=0.12, hell=0.76, korn=0.4)
    horn = stoff("#f0deb4", dunkel=0.4, hell=1.0)
    bauch = stoff("#efdcb0", dunkel=0.45, hell=1.0)
    e = Echse("echse_wueste", 4.5, sand, bauch, breit=1.34, lang=0.94, kopf=0.94, dick=1.0, schwanz=0.72, beine=1.0, muster=(wo(laengs(0.0, 0.7, 0.2), horn), flecken(3.4, 0.55, rost, 7, lambda p, n: n[..., 1] > -0.1), wo(ringel(1.0, 5.2, 0.6, 0.5), dunkel)),
              auge="#f0b04a", schimmer="#ffb35a", augen=0.86)
    e.dornen(horn, 3, 44, 1.7)
    y, z = e.y, e.kz
    for v in (1, -1):
        e.kopf(kapsel((v * 1.7, y + 2.6, z + 3.0), (v * 3.0, y + 5.6, z + 1.8), 0.72, 0.16), horn)
        e.kopf(kapsel((v * 2.6, y + 1.6, z + 1.0), (v * 5.0, y + 2.6, z - 0.6), 0.56, 0.16), horn)
        e.kopf(kapsel((v * 1.0, y + 2.4, z + 5.4), (v * 1.5, y + 3.8, z + 5.2), 0.40, 0.14), horn)
    # der falsche Kopf im Nacken
    e.leib(kugel((0, y + 3.5, 5.4), 1.6), rost)
    for v in (1, -1):
        e.leib(kapsel((v * 0.9, y + 4.6, 5.4), (v * 2.0, y + 6.6, 4.9), 0.5, 0.14), horn)
    deckel(e.w)
    return e.w


@art("dschungel", "Taggecko (für die Springspinne)")
def taggecko() -> Wesen:
    """Leuchtend grün mit roten Tupfen und himmelblauem Schwanz."""
    gruen = stoff("#46c04a", dunkel=0.2, hell=0.98, korn=0.25, zelle=0.8, glanz=0.3)
    rot = stoff("#e03a2a", dunkel=0.24, hell=0.97)
    blau = stoff("#3aa8e6", dunkel=0.25, hell=0.99, glanz=0.3)
    bauch = stoff("#e8f2c8", dunkel=0.5, hell=1.0)
    e = Echse("echse_dschungel", 3.6, gruen, bauch, lang=0.86, breit=0.88, kopf=0.98, beine=0.86, muster=(wo(punkte(2.6, 0.72, 3, 0.1), rot), wo(laengs(3.0, 0.5, 0.0, -0.4), blau)),
              schwanzmuster=(wo(lambda p, n: p[..., 2] < -14.5, blau), wo(punkte(2.6, 0.6, 3, 0.1), rot)), auge="#2a2226", schimmer="#58f0c0", augen=1.12)
    y, z = e.y, e.kz
    for v in (1, -1):
        e.kopf(kapsel((v * 1.0, y + 2.6, z + 6.8), (v * 2.0, y + 2.9, z + 2.0), 0.36, 0.30), rot)
    return e.w


@art("schnee", "Schneegecko (für die Schneespinne)")
def schneegecko() -> Wesen:
    """Weiß mit eisblauen Bändern; über dem Rücken stehen Eiszapfen."""
    weiss = stoff("#eef4fa", dunkel=0.5, hell=1.0, korn=0.3, zelle=0.8)
    blau = stoff("#6cb4e4", dunkel=0.28, hell=0.97, korn=0.3)
    eis = stoff("#a8e4fb", dunkel=0.4, hell=1.0, glanz=0.8, eigen=0.12)
    bauch = stoff("#cfe2f0", dunkel=0.5, hell=1.0)
    e = Echse("echse_schnee", 4.0, weiss, bauch, muster=(wo(ringel(0.6, 4.2, 1.2, 0.4), blau),), zehe=blau, auge="#3f9ee8", schimmer="#8fe0ff", dick=1.05)
    y = e.y
    e.kamm(eis, [(5.6, y + 2.0, 0.7), (3.9, y + 2.5, 1.0), (2.1, y + 2.7, 1.25), (0.2, y + 2.6, 1.15), (-1.7, y + 2.5, 0.95), (-3.4, y + 2.4, 0.8)], 2.3, 0.55)
    e.kamm(eis, [(-5.6, y + 2.2, 0.75), (-7.6, y + 1.9, 0.6)], 2.0, 0.45, e.huefte)
    for v in (1, -1):
        e.kopf(kapsel((v * 1.9, y + 2.6, e.kz + 1.6), (v * 2.7, y + 4.6, e.kz - 0.4), 0.5, 0.14), eis)
    return e.w


@art("sumpf", "Basilisk (für die Jagdspinne)")
def basilisk() -> Wesen:
    """Grün wie Entengrütze, mit Helm und Segel auf dem Rücken; er rennt über das Wasser."""
    gruen = stoff("#6f9440", dunkel=0.16, hell=0.93, korn=0.4, zelle=0.8)
    dunkel = stoff("#33451f", dunkel=0.1, hell=0.72, korn=0.4)
    gelb = stoff("#d8d070", dunkel=0.35, hell=0.98)
    segel = stoff("#8fb84a", dunkel=0.22, hell=0.97)
    bauch = stoff("#dfe0a8", dunkel=0.45, hell=1.0)
    e = Echse("echse_sumpf", 5.0, gruen, bauch, lang=1.05, breit=0.86, kopf=0.86, beine=1.14, schwanz=1.18, dick=0.9, muster=(wo(laengs(2.5, 0.42, 0.0, -0.4), gelb), wo(ringel(0.5, 4.8, 1.0, 0.2), dunkel)), auge="#f0c23a", schimmer="#c8f07a", weit=46)
    y = e.y
    for z, h in ((5.2, 1.6), (4.0, 2.6), (2.8, 3.4), (1.6, 3.9), (0.4, 4.0), (-0.8, 3.7), (-2.0, 3.1), (-3.2, 2.4)):
        e.leib(kapsel((0, y + 1.6, z), (0, y + 1.8 + h, z - 0.5), 0.30, 0.26), segel.mit(hell=-0.8))
    e.leib(ei((0, y + 2.6, 1.0), (0.24, 3.3, 5.0)), segel)
    for (g, um, ls, r0, r1), h in zip(e.glieder[:3], (2.6, 2.3, 1.5)):
        g(ei((0, um[1] + r0 * 0.7, um[2] - ls * 0.5), (0.24, h, ls * 0.56)), segel)
    e.kopf(ei((0, y + 3.6, e.kz + 0.6), (0.5, 2.6, 2.4)), segel)
    e.kopf(ei((0, y + 2.6, e.kz + 2.0), (0.9, 1.6, 2.4)), gruen)
    return e.w


@art("wiese", "Smaragdeidechse (für die Wespenspinne)")
def smaragdeidechse() -> Wesen:
    """Schlank, smaragdgrün, die Kehle leuchtend blau, zwei gelbe Streifen."""
    gruen = stoff("#2fb45a", dunkel=0.18, hell=0.97, korn=0.45, zelle=0.6, glanz=0.35)
    dunkel = stoff("#14502e", dunkel=0.1, hell=0.7)
    gelb = stoff("#f0e05a", dunkel=0.4, hell=1.0)
    blau = stoff("#2f8fe0", dunkel=0.25, hell=0.98, glanz=0.3)
    bauch = stoff("#e6efa0", dunkel=0.5, hell=1.0)
    e = Echse("echse_wiese", 3.5, gruen, bauch, lang=1.05, breit=0.80, kopf=0.84, beine=0.92, schwanz=1.25, dick=0.95, muster=(wo(laengs(1.9, 0.34, 0.0, 0.0), gelb), flecken(1.5, 0.66, dunkel, 6, lambda p, n: n[..., 1] > -0.1)), auge="#f0a83a", schimmer="#ffe08a", weit=46, augen=0.9)
    y, z = e.y, e.kz
    e.kiefer(ei((0, y - 0.35, z + 2.6), (2.5, 1.1, 2.8)), blau)
    for v in (1, -1):
        e.kopf(ei((v * 2.2, y + 0.7, z + 3.6), (1.0, 0.9, 2.2)), blau)
    # das Fangnetz, das er aus dem Maul spannt
    from spinne import fangnetz
    fangnetz(e.w, (0, 8.4, z + 12.0), 15.8, 11.4)
    return e.w


@art("bluete", "Kronengecko (für die Krabbenspinne)")
def kronengecko() -> Wesen:
    """Rosa und weiß wie Kirschblüten, mit Wimpernkranz über den Augen."""
    rosa = stoff("#f3b6cf", dunkel=0.4, hell=1.0, korn=0.3, zelle=0.8)
    weiss = stoff("#fff4f4", dunkel=0.6, hell=1.0)
    pink = stoff("#e85a9a", dunkel=0.3, hell=0.98)
    gruen = stoff("#a8cc70", dunkel=0.35, hell=0.97)
    bauch = stoff("#ffeef0", dunkel=0.6, hell=1.0)
    e = Echse("echse_bluete", 3.8, rosa, bauch, lang=0.84, breit=0.94, kopf=1.0, beine=0.9, schwanz=0.7, muster=(wo(laengs(0.0, 1.7, 0.35, 0.2), weiss), wo(laengs(2.3, 0.36, 0.0, -0.1), pink)), zehe=pink, auge="#c0356e", schimmer="#ffd0ea", augen=1.08)
    y, z = e.y, e.kz
    for v in (1, -1):
        for i in range(6):
            t = i / 5
            a = np.array([v * (2.3 + 0.35 * math.sin(t * 3.1)), y + 3.35, z + 1.6 + 4.4 * t])
            e.kopf(kapsel(tuple(a), tuple(a + (v * 1.1, 0.9 - 0.3 * abs(t - 0.5), 0.1)), 0.30, 0.13), pink if i % 2 else gruen)
        for i in range(7):
            zz = 5.6 - i * 1.6
            e.leib(kapsel((v * 2.1, y + 2.1, zz), (v * 2.9, y + 2.9, zz - 0.3), 0.30, 0.13), pink)
    return e.w


@art("dunkel", "Chamäleon (für den Weberknecht)")
def chamaeleon() -> Wesen:
    """Hoch auf dünnen Beinen, mit Helm, Kugelaugen und eingerolltem Schwanz; seine Zunge schnellt weit hinaus."""
    gruen = stoff("#5f8a4a", dunkel=0.14, hell=0.93, korn=0.5, zelle=0.8)
    gelb = stoff("#d8b84a", dunkel=0.28, hell=0.98)
    tuerkis = stoff("#3aa08c", dunkel=0.2, hell=0.95)
    rost = stoff("#c0602c", dunkel=0.2, hell=0.95)
    bauch = stoff("#c8cf90", dunkel=0.4, hell=0.98)
    e = Echse("echse_dunkel", 15.0, gruen, bauch, lang=1.05, breit=0.86, kopf=1.06, beine=1.5, schwanz=0.62, dick=0.8, muster=(wo(ringel(0.4, 4.4, 1.3, 0.3, -0.6), tuerkis), wo(laengs(3.0, 0.55, 0.12, -0.6), gelb)), auge="#d88a3a", schimmer="#ff9a4a", augen=1.15, weit=48, hochbeinig=True)
    y, z = e.y, e.kz
    e.leib(ei((0, y + 1.0, 0.0), (2.6, 4.2, 7.0)), gruen.mit(flecken=(wo(ringel(0.4, 4.4, 1.3, 0.3, -0.9), tuerkis),)))
    e.kopf(ei((0, y + 3.8, z + 0.4), (1.5, 3.0, 2.8)), gruen.mit(flecken=(wo(lambda p, n: p[..., 1] > y + 5.4, rost),)))
    e.kamm(rost, [(5.6, y + 4.0, 0.7), (4.2, y + 4.6, 0.8), (2.8, y + 5.0, 0.85), (1.4, y + 5.2, 0.9), (0.0, y + 5.2, 0.9), (-1.4, y + 5.0, 0.85), (-2.8, y + 4.6, 0.8), (-4.2, y + 4.0, 0.7)], 1.0, 0.32, None, 0.2)
    return e.w


@art("hoehle", "Höhlengecko (für die Höhlenspinne)")
def hoehlengecko() -> Wesen:
    """Klein, nachtblau, mit leuchtenden Tupfen und riesigen Augen."""
    blau = stoff("#2f5c74", dunkel=0.1, hell=0.88, korn=0.3, zelle=0.8, glanz=0.3)
    hell = stoff("#6fb0c0", dunkel=0.25, hell=0.97)
    licht = stoff("#66f0e0", dunkel=0.55, hell=1.0, eigen=0.75)
    bauch = stoff("#a8d0d4", dunkel=0.4, hell=0.98)
    e = Echse("echse_hoehle", 3.5, blau, bauch, lang=0.92, breit=0.86, kopf=1.02, beine=0.92, muster=(wo(punkte(2.5, 0.55, 8, 0.15), licht), wo(laengs(2.9, 0.4, 0.0, -0.4), hell)), auge="#ffcf5a", schimmer="#ffcf5a", augen=1.2)
    return e.w


@art("witwe", "Feuergecko (für die Schwarze Witwe)")
def feuergecko() -> Wesen:
    """Schwarz glänzend mit roten Flammenflecken; auf dem Bauch eine rote Zeichnung."""
    schwarz = stoff("#26232b", dunkel=0.05, hell=0.80, korn=0.2, zelle=0.8, glanz=0.6)
    rot = stoff("#e2261f", dunkel=0.26, hell=0.98, glanz=0.4)
    gelb = stoff("#f6a52c", dunkel=0.35, hell=1.0, glanz=0.4)
    bauch = stoff("#d43028", dunkel=0.24, hell=0.94)
    e = Echse("echse_witwe", 3.9, schwarz, bauch, breit=0.96, dick=1.15, muster=(flecken(3.2, 0.63, gelb, 11, lambda p, n: n[..., 1] > 0.0), flecken(3.2, 0.55, rot, 11, lambda p, n: n[..., 1] > -0.2)), zehe=rot, auge="#ff5a3a", schimmer="#ff3a2a")
    return e.w


@art("tiefe", "Tiefenwaran (für die Geißelspinne)")
def tiefenwaran() -> Wesen:
    """Lang, schwer und schiefergrau; Lichtpunkte entlang der Flanken, ein Schwanz wie eine Peitsche."""
    grau = stoff("#55505c", dunkel=0.1, hell=0.84, korn=0.7, zelle=0.7)
    dunkel = stoff("#2b2831", dunkel=0.06, hell=0.62, korn=0.4)
    knochen = stoff("#b8aa90", dunkel=0.3, hell=0.95)
    licht = stoff("#49e0ff", dunkel=0.5, hell=1.0, eigen=0.8)
    bauch = stoff("#8f8a94", dunkel=0.3, hell=0.92)
    e = Echse("echse_tiefe", 4.8, grau, bauch, lang=1.22, breit=1.12, kopf=1.02, beine=1.16, schwanz=1.5, dick=1.0, muster=(wo(ringel(0.8, 4.0, 0.9, 0.6), dunkel),), auge="#49e0ff", schimmer="#49e0ff", augen=0.8, weit=62)
    y, l = e.y, 1.22
    for v in (1, -1):
        for i in range(5):
            zz = 5.6 * l - i * 2.0 * l
            e.leib(kugel((v * 3.6, y + 0.9, zz), 0.52), licht, wichtig=2)
        for i in range(2):
            e.huefte(kugel((v * 3.2, y + 0.8, -5.6 * l - i * 2.0 * l), 0.48), licht, wichtig=2)
    e.kamm(knochen, [(6.0 * l - i * 1.5, y + 2.4 + 0.3 * math.sin(i), 0.8 + 0.25 * (i % 2)) for i in range(7)], 1.7, 0.45)
    e.kamm(knochen, [(-5.4 * l - i * 1.6, y + 2.3 - 0.2 * i, 0.8) for i in range(3)], 1.5, 0.42, e.huefte)
    for g, um, ls, r0, r1 in e.glieder[:3]:
        for t in (0.2, 0.7):
            g(kapsel((0, um[1] + r0 * 0.8, um[2] - ls * t), (0, um[1] + r0 + 1.0, um[2] - ls * t - 0.8), 0.36, 0.13), knochen)
    return e.w


@art("brutling", "Junger Gecko (für die Brut)")
def junger() -> Wesen:
    """Ein winziger Gecko, einfach gebaut."""
    hell = stoff("#c8a878", dunkel=0.24, hell=0.96, korn=0.3)
    dunkel = stoff("#7a5838", dunkel=0.16, hell=0.86)
    e = Echse("echse_brutling", 4.0, hell, stoff("#efe0c4", dunkel=0.5, hell=1.0), kopf=1.15, lang=0.85, muster=(wo(ringel(0.0, 4.4, 1.6, 0.3), dunkel),), auge="#e6c04a", schimmer="#7fd6a8", augen=1.1)
    e.w.info["fein"] = 1.0
    e.w.info["feiner"] = {}
    return e.w


def schwanzstueck():
    """Der abgeworfene Schwanz (wo die Spinnen ein Bein zurücklassen): Er liegt am Boden und schlängelt sich."""
    from bewegung import Clip
    w = Wesen("echsenschwanz", weit=30, fein=0.5, verborgen=[], einzeln=[])
    gruen = stoff("#5f8a4a", dunkel=0.14, hell=0.93, korn=0.5, zelle=0.8)
    tuerkis = stoff("#3aa08c", dunkel=0.2, hell=0.95)
    rot = stoff("#b8403c", dunkel=0.2, hell=0.9)
    alt, z = None, 11.0
    for i in range(5):
        lang, r0, r1 = 5.0, 1.75 * (1 - i / 5) ** 0.8 + 0.25, 1.75 * (1 - (i + 1) / 5) ** 0.8 + 0.25
        n = f"glied{i + 1}"
        e = w.k(n, alt, (0, r0, z))
        e(kapsel((0, r0, z), (0, r1, z - lang), r0, r1), gruen.mit(flecken=(wo(ringel(0.4, 4.4, 1.3, 0.3, -0.6), tuerkis),)))
        if not i:
            e(ei((0, r0, z + 1.2), (1.2, 1.2, 0.8)), rot)
        alt, z = n, z - lang

    def zucken(h):
        u = 2 * math.pi * h.t / h.dauer
        k = 0.6 + 0.4 * math.sin(2 * u + 0.6)
        h.schieb("glied1", 0, 0.5 * abs(math.sin(5 * u)) * k, 0)
        for i in range(5):
            h.dreh(f"glied{i + 1}", 5 * math.sin(5 * u + i) * k, (30 if i else 16) * math.sin(5 * u - 1.1 * i) * k, 0)
    return w, [Clip("ruhe", 60, True, zucken)]


def ruhe(w: Wesen) -> Haltung:
    h = Haltung(w)
    stelle(h)
    return h


def main() -> None:
    from ansehen import bogen, portrait, wiese
    from gestalt import netz
    was, aus, wer = sys.argv[1], sys.argv[2], sys.argv[3:] or list(ARTEN)
    bilder, namen, wi = [], [], wiese()
    for n in wer:
        f, titel = ARTEN[n]
        w = f()
        nz = netz(w, w.info["fein"])
        h = ruhe(w)
        print(n, len(nz.flaechen), "Vierecke", nz.textur.size, len(w.knochen), "Knochen, Fuß fehlt", round(h.fehlt, 2), flush=True)
        p = h.pose()
        ohne = list(w.info["verborgen"])
        d = 1.0 if n != "dunkel" else 1.25
        for yaw, pitch, glut, dist, hoehe, t in (((32, 16, 0.0, 3.6, 5.0, titel), (205, 26, 0.0, 4.4, 4.0, ""), (0, 74, 0.0, 4.4, 3.0, "")) if was == "schau" else ((14, 8, 0.0, 2.3, 6.0, titel), (62, 12, 0.0, 2.3, 6.0, ""), (24, 8, 1.0, 2.3, 6.0, ""))):
            bilder.append(portrait(nz, (620, 460), yaw, pitch, p, hoehe=hoehe if n != "dunkel" else 14.0, dist=dist * d, boden=wi, ss=2, glut=glut, licht=1.0 if glut == 0 else 0.35, ohne=ohne))
            namen.append(t)
    bogen(bilder, 3, aus, namen)


if __name__ == "__main__":
    main()
